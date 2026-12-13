package me.rerere.rikkahub.data.insight

import android.content.Context
import android.util.Xml
import android.util.AtomicFile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.search.SearchCommonOptions
import me.rerere.search.SearchServiceOptions
import me.rerere.search.TavilySearchService
import me.rerere.rikkahub.data.music.NeteaseMusicClient
import me.rerere.rikkahub.data.ai.tools.XiaohongshuBackgroundBrowser
import java.util.UUID

/** Collects public feeds and search results. Account-only sources are left to their existing logged-in clients. */
class InsightCollector(
    private val client: OkHttpClient,
    private val settingsStore: SettingsStore,
    private val musicClient: NeteaseMusicClient,
    private val xiaohongshuBrowser: XiaohongshuBackgroundBrowser,
    context: Context,
) {
    private val cooldowns = context.getSharedPreferences("insight_source_cooldowns", Context.MODE_PRIVATE)
    private val cacheDir = File(context.cacheDir, "insight_documents")

    private fun cacheFile(url: String): File {
        val name = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(cacheDir, name)
    }

    private fun cachedDocument(url: String, maxAgeMs: Long): String? {
        val file = cacheFile(url)
        val writtenAt = file.lastModified()
        if (writtenAt == 0L || System.currentTimeMillis() - writtenAt !in 0 until maxAgeMs) return null
        return runCatching { AtomicFile(file).readFully().toString(Charsets.UTF_8) }.getOrNull()
    }

    private fun cacheDocument(url: String, body: String) {
        runCatching {
            cacheDir.mkdirs()
            val file = AtomicFile(cacheFile(url))
            val bytes = body.toByteArray()
            if (bytes.size > 512 * 1024) return
            val stream = file.startWrite()
            try {
                stream.write(bytes)
                file.finishWrite(stream)
            } catch (error: Exception) {
                file.failWrite(stream)
            }
            cacheDir.listFiles()?.filter { it.name.length == 64 }
                ?.sortedByDescending(File::lastModified)?.drop(32)?.forEach { it.delete() }
        }
    }

    internal fun sourceRetryAt(source: String): Long? {
        val until = when (source) {
            "arxiv" -> cooldownUntil("arXiv")
            "github" -> maxOf(githubCooldownUntil("search"), githubCooldownUntil("core"))
            else -> return null
        }
        return until.takeIf { it > System.currentTimeMillis() }
    }

    suspend fun collect(config: InsightConfigEntity, plan: InsightDirectionPlan): Pair<List<InsightCandidate>, List<String>> = withContext(Dispatchers.IO) {
        val out = mutableListOf<InsightCandidate>()
        val failures = mutableListOf<String>()
        val blocklist = InsightBlocklist(config)
        val queries = (plan.interests + plan.exploration).distinct().filterNot { blocklist.blocksText(it) }
        fun add(item: InsightCandidate, direction: String = "") {
            if (blocklist.blocks(item)) return
            out += item.copy(candidateId = UUID.randomUUID().toString(), direction = direction)
        }
        suspend fun get(source: String, url: String, headers: Map<String, String> = emptyMap()): String = runCatching {
            val request = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (source == "GitHub") recordGitHubCooldown(response, "search")
                    error(if (source == "GitHub") {
                        githubCooldownMessage("search", "HTTP ${response.code}") ?: "HTTP ${response.code}"
                    } else "HTTP ${response.code}")
                }
                response.body.string()
            }
        }.onFailure { failures += "$source: ${it.message ?: "请求失败"}" }.getOrDefault("")

        if ("tavily" in config.sources && blocklist.isConfigured && queries.isNotEmpty()) {
            val options = settingsStore.settingsFlow.first().searchServices
                .filterIsInstance<SearchServiceOptions.TavilyOptions>().firstOrNull()
            if (options == null) failures += "Tavily: 请先在搜索设置中配置 Tavily API Key"
            else queries.forEach { query ->
                TavilySearchService.search(
                    buildJsonObject { put("query", query); put("topic", "news") },
                    SearchCommonOptions(8),
                    options,
                ).onSuccess { result ->
                    result.items.forEach { add(InsightCandidate(it.title, it.text, "Tavily", it.url), query) }
                }.onFailure { failures += "Tavily: ${it.message ?: "搜索失败"}" }
            }
        }
        if ("github" in config.sources) for (query in queries) {
            val url = "https://api.github.com/search/repositories?q=${enc(query)}&sort=updated&order=desc&per_page=8"
            val body = cachedDocument(url, SEARCH_CACHE_MS) ?: run {
                val cooling = githubCooldownMessage("search")
                if (cooling != null) {
                    failures += cooling
                    cachedDocument(url, FALLBACK_CACHE_MS)
                } else {
                    get("GitHub", url, mapOf("Accept" to "application/vnd.github+json"))
                        .takeIf(String::isNotBlank)?.also { cacheDocument(url, it) }
                        ?: cachedDocument(url, FALLBACK_CACHE_MS)
                }
            } ?: continue
            runCatching {
                val root = kotlinx.serialization.json.Json.parseToJsonElement(body).jsonObject
                root["items"]!!.jsonArray.forEach { raw ->
                    val item = raw.jsonObject
                    add(InsightCandidate(item["full_name"]!!.jsonPrimitive.content, item["description"]?.jsonPrimitive?.contentOrNull.orEmpty(), "GitHub", item["html_url"]!!.jsonPrimitive.content, item["id"]!!.jsonPrimitive.content), query)
                }
            }.onFailure { failures += "GitHub: ${it.message}" }
        }
        if ("arxiv" in config.sources) for (query in queries) {
            val request = Request.Builder()
                .url("https://export.arxiv.org/api/query?search_query=all:${enc(query)}&start=0&max_results=8&sortBy=submittedDate&sortOrder=descending")
                .build()
            val url = request.url.toString()
            val body = cachedDocument(url, SEARCH_CACHE_MS) ?: run {
                val result = try {
                    arxivRequestMutex.withLock {
                        if (cooldownUntil("arXiv") > System.currentTimeMillis()) return@withLock null
                        val elapsed = (System.nanoTime() - lastArxivRequestNanos) / 1_000_000
                        if (lastArxivRequestNanos != 0L && elapsed < ARXIV_REQUEST_INTERVAL_MS) {
                            delay(ARXIV_REQUEST_INTERVAL_MS - elapsed)
                        }
                        lastArxivRequestNanos = System.nanoTime()
                        client.newCall(request).execute().use { response ->
                            if (response.code == 429) recordCooldown("arXiv", response, 15 * 60)
                            response.code to if (response.isSuccessful) response.body.string() else ""
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failures += "arXiv: ${e.message ?: "请求失败"}"
                    null
                }
                when {
                    result == null || result.first == 429 -> {
                        val reason = if (result == null) "限流冷却中" else "HTTP 429"
                        cooldownMessage("arXiv", reason)?.let { failures += it }
                        cachedDocument(url, FALLBACK_CACHE_MS)
                    }
                    result.first !in 200..299 -> {
                        failures += "arXiv: HTTP ${result.first}"
                        cachedDocument(url, FALLBACK_CACHE_MS)
                    }
                    else -> result.second.also { cacheDocument(url, it) }
                }
            } ?: continue
            runCatching {
                val parser = Xml.newPullParser().apply { setInput(body.reader()) }
                var title = ""; var summary = ""; var id = ""; var published = ""; var currentTag = ""
                while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                    when (parser.eventType) {
                        XmlPullParser.START_TAG -> {
                            currentTag = parser.name
                            if (currentTag == "entry") {
                                title = ""; summary = ""; id = ""; published = ""
                            }
                        }
                        XmlPullParser.TEXT -> {
                            val text = parser.text.orEmpty()
                            if (text.isNotBlank()) when (currentTag) {
                                "title" -> title += text
                                "summary" -> summary += text
                                "id" -> id += text
                                "published" -> published += text
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            val endTag = parser.name
                            if (endTag == "entry" && id.isNotBlank()) {
                                val cleanTitle = title.replace(Regex("\\s+"), " ").trim()
                                val cleanSummary = summary.replace(Regex("\\s+"), " ").trim()
                                val cleanId = id.trim()
                                if (cleanTitle.isNotBlank() && cleanId.isNotBlank()) {
                                    add(InsightCandidate(cleanTitle, cleanSummary, "arXiv", cleanId, cleanId.substringAfterLast('/'), publishedAt = parsePublishedAt(published.trim())), query)
                                }
                                title = ""; summary = ""; id = ""; published = ""
                            }
                            if (endTag == currentTag) currentTag = ""
                        }
                    }
                    parser.next()
                }
            }.onFailure { failures += "arXiv: ${it.message}" }
        }
        val feeds = config.sources.split('\n', ',', '，')
            .map(String::trim)
            .filter { it.startsWith("rss=") }
            .map { it.substringAfter('=').trim() }
            .filter(String::isNotBlank)
            .filterNot(blocklist::blocksUrl)
        feeds.forEach { feed ->
            val body = get("RSS $feed", feed)
            runCatching {
                val parser = Xml.newPullParser().apply { setInput(body.reader()) }
                var title = ""; var summary = ""; var link = ""; var published = ""; var currentTag = ""
                while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                    when (parser.eventType) {
                        XmlPullParser.START_TAG -> {
                            currentTag = parser.name
                            if (currentTag == "link") {
                                val href = parser.getAttributeValue(null, "href")?.trim().orEmpty()
                                if (href.isNotBlank()) link = href
                            } else if (currentTag == "enclosure") {
                                val enclosureUrl = parser.getAttributeValue(null, "url")?.trim().orEmpty()
                                if (enclosureUrl.isNotBlank() && link.isBlank()) link = enclosureUrl
                            }
                        }
                        XmlPullParser.TEXT -> {
                            val text = parser.text.orEmpty()
                            if (text.isNotBlank()) when (currentTag) {
                                "title" -> title += text
                                "description", "summary" -> summary += text
                                "link" -> if (link.isBlank()) link = text.trim()
                                "guid" -> if (link.isBlank() && (text.trim().startsWith("http://") || text.trim().startsWith("https://"))) link = text.trim()
                                "pubDate", "published", "updated" -> published += text
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            val endTag = parser.name
                            val effectiveLink = link.trim().ifBlank { feed }
                            if (endTag in setOf("item", "entry") && effectiveLink.isNotBlank()) {
                                val cleanTitle = title.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                                val cleanSummary = summary.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim().take(700)
                                if (cleanTitle.isNotBlank()) {
                                    add(InsightCandidate(cleanTitle, cleanSummary, "RSS", effectiveLink, publishedAt = parsePublishedAt(published.trim())), "RSS订阅")
                                }
                                title = ""; summary = ""; link = ""; published = ""
                            }
                            if (endTag == currentTag) currentTag = ""
                        }
                    }
                    parser.next()
                }
            }.onFailure { failures += "RSS $feed: ${it.message}" }
        }
        if ("netease" in config.sources) runCatching {
            musicClient.getAccountDailyRecommendations().forEach { song ->
                add(InsightCandidate(song.name, "${song.artists} · ${song.album}", "网易云每日推荐", "https://music.163.com/#/song?id=${song.id}", song.id.toString(), listOf("音乐", song.artists, song.album), category = "音乐"), "网易云每日推荐")
            }
        }.onFailure { failures += "网易云每日推荐: ${it.message ?: "日推请求失败"}" }
        if ("xiaohongshu" in config.sources) queries.forEach { query ->
            runCatching { xiaohongshuBrowser.collectInsightCandidates(query, "insight-${UUID.randomUUID()}") }
                .onSuccess { found -> found.forEach { add(it, query) } }
                .onFailure { failures += "小红书: ${it.message ?: "浏览失败"}" }
        }
        out to failures
    }

    suspend fun enrichGitHub(
        candidates: List<InsightCandidate>,
        config: InsightConfigEntity,
    ): Pair<List<InsightCandidate>, List<String>> = withContext(Dispatchers.IO) {
        val repositories = candidates.filter { it.source == "GitHub" }
            .groupBy { it.direction }.values
            .flatMap { rows -> rows.mapIndexed { index, row -> index to row } }
            .sortedBy { it.first }.take(9)
        val enriched = mutableMapOf<String, InsightCandidate>()
        val failures = mutableListOf<String>()
        val blocklist = InsightBlocklist(config)
        var networkFailure = false
        for ((_, candidate) in repositories) {
            if (!GITHUB_REPO_NAME.matches(candidate.title)) continue
            val url = "https://api.github.com/repos/${candidate.title}/readme"
            if (blocklist.blocksUrl(url)) continue
            var useDescription = networkFailure
            val readme = cachedDocument(url, FALLBACK_CACHE_MS) ?: run {
                val cooling = githubCooldownMessage("core")
                if (cooling != null) {
                    failures += cooling
                    useDescription = true
                    null
                } else if (networkFailure) {
                    null
                } else {
                    val request = Request.Builder().url(url).header("Accept", "application/vnd.github.raw+json").build()
                    try {
                        client.newCall(request).execute().use { response ->
                            if (response.isSuccessful) {
                                response.peekBody(32 * 1024L).string().also { cacheDocument(url, it) }
                            } else {
                                if (response.code != 404) {
                                    recordGitHubCooldown(response, "core")
                                    useDescription = response.code == 403 || response.code == 429
                                    failures += githubCooldownMessage("core", "README HTTP ${response.code}")
                                        ?: "GitHub README：HTTP ${response.code}"
                                }
                                null
                            }
                        }
                    } catch (_: java.io.IOException) {
                        failures += "GitHub README：请求失败"
                        networkFailure = true
                        useDescription = true
                        null
                    }
                }
            }
            val summary = githubEvidence(candidate.summary, readme, useDescription, blocklist) ?: continue
            enriched[candidate.candidateId] = candidate.copy(summary = summary)
        }
        candidates.mapNotNull { if (it.source == "GitHub") enriched[it.candidateId] else it } to failures.distinct()
    }

    private fun cooldownUntil(source: String): Long = cooldowns.getLong(source, 0L)

    private fun cooldownMessage(source: String, reason: String = "限流冷却中"): String? =
        formatCooldown(source, reason, cooldownUntil(source))

    private fun githubCooldownUntil(resource: String): Long =
        maxOf(cooldownUntil("github:$resource"), cooldownUntil("github:secondary"))

    private fun githubCooldownMessage(resource: String, reason: String = "限流冷却中"): String? =
        formatCooldown(if (resource == "search") "GitHub 搜索" else "GitHub README", reason, githubCooldownUntil(resource))

    private fun formatCooldown(source: String, reason: String, until: Long): String? {
        if (until <= System.currentTimeMillis()) return null
        val time = java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm")
            .withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochMilli(until))
        return "$source：$reason，$time 后可重试"
    }

    private fun recordGitHubCooldown(response: Response, resource: String) {
        if (response.code != 403 && response.code != 429) return
        val exhausted = response.header("X-RateLimit-Remaining") == "0"
        val reset = response.header("X-RateLimit-Reset")?.toLongOrNull()
            ?.takeIf { exhausted && it in 1..Long.MAX_VALUE / 1_000L }
            ?.let { it * 1_000L }
        val message = runCatching { response.peekBody(4096).string() }.getOrDefault("")
        val key = githubCooldownKey(response.code, resource, exhausted, message)
            ?: if (response.header("Retry-After") != null) "github:$resource" else return
        recordCooldown(key, response, 60, reset)
    }

    private fun recordCooldown(source: String, response: Response, fallbackSeconds: Long, resetAt: Long? = null) {
        val now = System.currentTimeMillis()
        val retryAfter = response.header("Retry-After")
        val retryAt = retryAfter?.toLongOrNull()?.takeIf { it in 0..(Long.MAX_VALUE - now) / 1_000L }
            ?.let { now + it * 1_000L }
            ?: retryAfter?.let(::parsePublishedAt)
        val until = maxOf(retryAt ?: 0, resetAt ?: 0).takeIf { it > now } ?: (now + fallbackSeconds * 1_000L)
        cooldowns.edit().putLong(source, maxOf(until, cooldownUntil(source))).apply()
    }

    private fun parsePublishedAt(raw: String): Long? = runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrNull()
        ?: runCatching { java.time.ZonedDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { java.time.OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { java.time.ZonedDateTime.parse(raw, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull()
    private fun enc(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())

    private companion object {
        const val SEARCH_CACHE_MS = 15 * 60 * 1_000L
        const val FALLBACK_CACHE_MS = 24 * 60 * 60 * 1_000L
        const val ARXIV_REQUEST_INTERVAL_MS = 3_000L
        val arxivRequestMutex = Mutex()
        var lastArxivRequestNanos = 0L
        val GITHUB_REPO_NAME = Regex("[A-Za-z0-9-]+/[A-Za-z0-9_.-]+")
    }
}

internal fun githubReadmeExcerpt(markdown: String): String = markdown.lineSequence()
    .map(String::trim)
    .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("![") && !it.startsWith("[![") }
    .joinToString("\n")
    .take(2400)

internal fun githubEvidence(
    description: String,
    readme: String?,
    useDescription: Boolean,
    blocklist: InsightBlocklist,
): String? {
    if (readme != null) {
        if (blocklist.blocksText(readme)) return null
        return githubReadmeExcerpt(readme).takeIf(String::isNotBlank)
    }
    return description.trim().takeIf { useDescription && it.isNotEmpty() && !blocklist.blocksText(it) }
        ?.let { "仓库简介：$it" }
}

internal fun githubCooldownKey(code: Int, resource: String, exhausted: Boolean, message: String): String? = when {
    exhausted -> "github:$resource"
    message.contains("secondary rate limit", ignoreCase = true) -> "github:secondary"
    code == 429 || message.contains("rate limit", ignoreCase = true) -> "github:$resource"
    else -> null
}
