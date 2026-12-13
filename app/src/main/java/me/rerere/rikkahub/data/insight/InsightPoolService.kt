/* 橘瓣 OrangeChat */
package me.rerere.rikkahub.data.insight

import java.net.URI
import java.text.Normalizer
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart

data class InsightCandidate(
    val title: String,
    val summary: String,
    val source: String,
    val url: String,
    val sourceId: String = "",
    val topics: List<String> = emptyList(),
    val aliasDedupeKeys: List<String> = emptyList(),
    val candidateId: String = UUID.randomUUID().toString(),
    val direction: String = "",
    val publishedAt: Long? = null,
    val category: String = "",
    val sourceReferences: List<InsightSourceReference> = emptyList(),
    val images: List<UIMessagePart.Image> = emptyList(),
)

@kotlinx.serialization.Serializable
data class InsightSourceReference(val source: String, val sourceId: String, val title: String, val url: String, val publishedAt: Long?)

private fun diversifyInsightTopics(
    ranked: List<Pair<InsightTopic, List<InsightCandidate>>>,
    limit: Int,
): List<Pair<InsightTopic, List<InsightCandidate>>> {
    val selected = ranked.filter { it.first.isNovel }.take(kotlin.math.ceil(limit * 0.2).toInt()).toMutableList()
    val remaining = (ranked - selected.toSet()).toMutableList()
    val sourceCounts = selected.groupingBy { it.second.first().source }.eachCount().toMutableMap()
    while (selected.size < limit && remaining.isNotEmpty()) {
        // Equal source counts retain the original quality ranking.
        val index = remaining.indices.minBy { sourceCounts[remaining[it].second.first().source] ?: 0 }
        val next = remaining.removeAt(index)
        val source = next.second.first().source
        sourceCounts[source] = (sourceCounts[source] ?: 0) + 1
        selected += next
    }
    return selected
}

data class InsightTopic(
    val candidateIds: List<String>,
    val factSummary: String,
    val hook: String = "",
    val category: String = "",
    val matchedInterests: List<String> = emptyList(),
    val isNovel: Boolean = false,
    val feedbackEffect: String = "",
    val selectionReason: String = "",
    val curationMode: String = "local",
    val title: String = "",
)

data class InsightDirectionPlan(val interests: List<String>, val exploration: String, val nextCursor: Int) {
    fun encode(): String = buildJsonObject {
        put("interests", buildJsonArray { interests.forEach { add(JsonPrimitive(it)) } })
        put("exploration", exploration)
        put("next_cursor", nextCursor)
    }.toString()
}

class InsightPoolService(private val dao: InsightDao) {
    private val collectionMutex = Mutex()
    suspend fun <T> withCollectionLock(block: suspend () -> T): T = collectionMutex.withLock { block() }

    fun planDirections(config: InsightConfigEntity): InsightDirectionPlan {
        val directions = config.keywords.split(',', '\n', '，').map(String::trim).filter(String::isNotBlank)
        val explorationPool = listOf("科学自然", "艺术设计", "文化历史", "工程开源", "生活趣闻", "音乐")
        val exploration = explorationPool[Math.floorMod(config.directionCursor / 2, explorationPool.size)]
        if (directions.isEmpty()) return InsightDirectionPlan(emptyList(), exploration, config.directionCursor + 2)
        val count = minOf(2, directions.size)
        val selected = (0 until count).map { directions[Math.floorMod(config.directionCursor + it, directions.size)] }
        return InsightDirectionPlan(selected, exploration, config.directionCursor + count)
    }

    fun observeGlobalSettings(): Flow<InsightConfigEntity?> = dao.observeConfig(GLOBAL_CONFIG_ID)
    suspend fun saveGlobalCurationModel(modelId: String?) {
        val config = dao.getConfig(GLOBAL_CONFIG_ID) ?: InsightConfigEntity(GLOBAL_CONFIG_ID)
        dao.saveConfig(config.copy(curationModelId = modelId))
    }
    suspend fun globalCurationModelId(): String? = dao.getConfig(GLOBAL_CONFIG_ID)?.curationModelId

    fun createReadTool(assistantId: String): Tool = Tool(
        name = "insight_pool_read",
        description = "按需查看当前有效的见闻推荐。初始只会看到见闻数量提示；只有用户提及或当前对话确实相关时才调用。",
        parameters = { InputSchema.Obj(properties = buildJsonObject {
            putJsonObject("limit") {
                put("type", "integer")
                put("description", "最多返回的见闻数量，范围 1 到 20，默认 20")
            }
        }) },
        execute = { args ->
            val limit = ((args.jsonObject["limit"] as? JsonPrimitive)?.intOrNull ?: 20).coerceIn(1, 20)
            val items = active(assistantId).take(limit)
            listOf(me.rerere.ai.ui.UIMessagePart.Text(buildJsonObject {
                put("count", items.size)
                put("items", JsonArray(items.map { item -> buildJsonObject {
                    put("title", item.title); put("summary", item.summary); put("hook", item.hook)
                    put("category", item.category); put("source", item.source); put("url", item.url)
                    put("sources", runCatching { Json.parseToJsonElement(item.sourceRefs) }.getOrDefault(JsonArray(emptyList())))
                } }))
            }.toString()))
        },
    )

    fun observe(assistantId: String, now: Long): Flow<List<InsightItemEntity>> = dao.observeItems(assistantId, now)
    fun observeConfig(assistantId: String): Flow<InsightConfigEntity?> = dao.observeConfig(assistantId)
    suspend fun saveConfig(config: InsightConfigEntity) = withCollectionLock {
        val current = dao.getConfig(config.assistantId) ?: config
        dao.saveConfig(current.copy(
            keywords = config.keywords,
            sources = config.sources,
            intervalHours = config.intervalHours.coerceIn(1, 168),
            batchSize = config.batchSize.coerceIn(1, 30),
            blockedUrls = config.blockedUrls,
            blockedKeywords = config.blockedKeywords,
        ))
    }
    suspend fun markCollectionQueued(assistantId: String) = withCollectionLock {
        val config = dao.getConfig(assistantId) ?: InsightConfigEntity(assistantId)
        dao.saveConfig(config.copy(
            lastRunStartedAt = System.currentTimeMillis(), lastRunStatus = "queued",
            lastRunSummary = "已提交，等待任务启动", lastError = "", lastRunPlan = "",
        ))
    }
    suspend fun feedback(assistantId: String, keyword: String, action: String, item: InsightItemEntity? = null, now: Long = System.currentTimeMillis()) {
        require(action == "more" || action == "less")
        val clean = keyword.trim().take(80)
        if (clean.isNotEmpty()) dao.replaceFeedback(InsightFeedbackEntity(
            id = UUID.randomUUID().toString(), assistantId = assistantId,
            keyword = item?.title?.take(80) ?: clean, action = action, createdAt = now,
            topicSnapshot = item?.title.orEmpty(), categorySnapshot = item?.category.orEmpty(), factsSnapshot = item?.summary.orEmpty(),
            topicId = item?.id.orEmpty(),
        ))
    }
    suspend fun active(assistantId: String, now: Long = System.currentTimeMillis()): List<InsightItemEntity> = dao.getActiveItems(assistantId, now)
    suspend fun retained(assistantId: String, now: Long = System.currentTimeMillis()): List<InsightItemEntity> = dao.getRetainedItems(assistantId, now)
    suspend fun batch(assistantId: String, batchId: String): List<InsightItemEntity> = dao.getBatch(assistantId, batchId)
    suspend fun delete(assistantId: String, itemId: String) = dao.removeItem(assistantId, itemId)
    suspend fun feedbackEntries(assistantId: String): List<InsightFeedbackEntity> = dao.getFeedback(assistantId)
    fun observeFeedback(assistantId: String): Flow<List<InsightFeedbackEntity>> = dao.observeFeedback(assistantId)
    suspend fun cleanup(now: Long = System.currentTimeMillis()) = dao.deleteExpired(now)

    suspend fun prepareCandidates(assistantId: String, candidates: List<InsightCandidate>, now: Long = System.currentTimeMillis()): List<InsightCandidate> {
        cleanup(now)
        val retained = dao.getRetainedItems(assistantId, now)
        val seen = seenDedupeKeys(assistantId, retained)
        val seenEvents = retained.map { it.eventKey }.toSet()
        val unique = linkedMapOf<String, InsightCandidate>()
        val repositoryGroups = mutableMapOf<String, String>()
        candidates.forEach { item ->
            if (item.title.isBlank() || item.url.isBlank()) return@forEach
            val key = dedupeKey(item)
            val keys = dedupeKeys(item)
            if (keys.any { it in seen } || eventKey(item) in seenEvents) return@forEach
            val canonicalUrl = normalizeUrl(item.url)
            val sourceName = item.source.lowercase(Locale.ROOT)
            val stableIdentity = item.sourceId.takeIf { it.isNotBlank() &&
                (sourceName.contains("github") || sourceName.contains("arxiv") || sourceName.contains("网易云") || sourceName.contains("小红书"))
            }?.let { "$sourceName:$it" }
            val repositoryKeys = keys.filter { it.startsWith("github:") }
            val groupKey = repositoryKeys.firstNotNullOfOrNull(repositoryGroups::get)
                ?: stableIdentity ?: canonicalUrl.ifBlank { key }
            repositoryKeys.forEach { repositoryGroups[it] = groupKey }
            val previous = unique[groupKey]
            val primary = if (previous == null || item.source == "GitHub" && previous.source != "GitHub") {
                item
            } else {
                previous
            }
            unique[groupKey] = if (previous == null) item else primary.copy(
                summary = listOf(previous.summary, item.summary).filter(String::isNotBlank).distinct().joinToString(" · ").take(700),
                aliasDedupeKeys = (dedupeKeys(previous) + keys).distinct(),
                sourceReferences = (previous.sourceReferences.ifEmpty { listOf(previous.asSourceReference()) } +
                    item.sourceReferences.ifEmpty { listOf(item.asSourceReference()) }).distinctBy { it.source to it.url },
            )
        }
        return unique.values.toList()
    }

    suspend fun publish(
        assistantId: String,
        topics: List<InsightTopic>,
        candidates: List<InsightCandidate>,
        now: Long = System.currentTimeMillis(),
        batchSize: Int = 30,
    ): List<InsightItemEntity> {
        cleanup(now)
        val retained = dao.getRetainedItems(assistantId, now)
        val seen = seenDedupeKeys(assistantId, retained)
        val seenEvents = retained.map { it.eventKey }
        val byId = candidates.associateBy { it.candidateId }
        val batchId = UUID.randomUUID().toString()
        val selected = mutableListOf<Pair<InsightTopic, List<InsightCandidate>>>()
        val usedIds = mutableSetOf<String>()
        val selectedDedupeKeys = mutableSetOf<String>()
        val selectedEvents = mutableListOf<String>()
        topics.forEach { topic ->
            val topicKeys = mutableSetOf<String>()
            val refs = topic.candidateIds.distinct().mapNotNull(byId::get).filter { candidate ->
                val keys = dedupeKeys(candidate)
                val event = eventKey(candidate)
                val eligible = candidate.candidateId !in usedIds &&
                    keys.none { it in seen || it in selectedDedupeKeys || it in topicKeys } &&
                    seenEvents.none { sameEvent(it, event) } && selectedEvents.none { sameEvent(it, event) }
                if (eligible) topicKeys += keys
                eligible
            }
            if (refs.isEmpty() || topic.factSummary.isBlank()) return@forEach
            usedIds += refs.map { it.candidateId }
            selectedDedupeKeys += topicKeys
            selectedEvents += refs.map(::eventKey)
            selected += topic to refs
        }
        val published = diversifyInsightTopics(selected, batchSize.coerceIn(1, 30))
        val rows = published.map { (topic, refs) ->
            val primary = refs.first()
            InsightItemEntity(
                id = UUID.randomUUID().toString(), assistantId = assistantId, batchId = batchId,
                title = primary.title.take(240), summary = topic.factSummary.take(700),
                source = refs.map { it.source }.distinct().joinToString(" / ").take(60), url = primary.url.take(2048),
                dedupeKey = dedupeKey(primary), eventKey = eventKey(primary), isNovel = topic.isNovel,
                createdAt = now, expiresAt = now + 3 * DAY, deleteAt = now + 7 * DAY,
                hook = topic.hook.take(400), category = topic.category.take(80),
                sourceRefs = Json.encodeToString(refs.flatMap { ref -> ref.sourceReferences.ifEmpty { listOf(ref.asSourceReference()) } }.distinctBy { it.source to it.url }),
                publishedAt = refs.mapNotNull { it.publishedAt }.maxOrNull(),
                matchedInterests = topic.matchedInterests.distinct().joinToString("|"),
                feedbackEffect = topic.feedbackEffect.take(240), selectionReason = topic.selectionReason.take(240),
                curationMode = topic.curationMode,
            )
        }
        dao.publishBatch(rows, published.flatMap { (_, refs) -> refs.flatMap(::dedupeKeys) }.distinct().map {
            InsightDedupeEntity(assistantId, it, now)
        })
        return rows
    }

    private suspend fun seenDedupeKeys(assistantId: String, retained: List<InsightItemEntity>): Set<String> = buildSet {
        dao.getPersistentDedupeKeys(assistantId).forEach { key ->
            add(key)
            if (key.startsWith("url:github.com/")) {
                githubRepositoryKey("https://${key.removePrefix("url:")}")?.let(::add)
            }
        }
        retained.forEach { item ->
            add(item.dedupeKey)
            githubRepositoryKey(item.url)?.let(::add)
            if (item.sourceRefs.contains("github.com", ignoreCase = true)) {
                val refs = runCatching { Json.decodeFromString<List<InsightSourceReference>>(item.sourceRefs) }.getOrDefault(emptyList())
                refs.mapNotNullTo(this) { githubRepositoryKey(it.url) }
            }
        }
    }

    private fun dedupeKeys(item: InsightCandidate): List<String> =
        listOfNotNull(dedupeKey(item), githubRepositoryKey(item.url)) + item.aliasDedupeKeys

    private fun githubRepositoryKey(url: String): String? {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.")
        if (host != "github.com") return null
        val parts = uri.path.orEmpty().trim('/').lowercase(Locale.ROOT).split('/')
        val owner = parts.first()
        val repo = parts.getOrNull(1)?.removeSuffix(".git") ?: return null
        if (owner.isBlank() || repo.isBlank() || owner in setOf("topics", "orgs", "users", "marketplace", "features", "sponsors")) {
            return null
        }
        if (parts.size > 2 && parts[2] !in setOf("tree", "blob", "releases", "wiki")) return null
        return "github:repo:$owner/$repo"
    }

    private fun dedupeKey(item: InsightCandidate): String {
        val source = item.source.lowercase(Locale.ROOT)
        val identity = when {
            source.contains("网易云") -> item.sourceId.ifBlank { normalizeUrl(item.url) }
            source.contains("github") -> item.sourceId.substringBefore(':').ifBlank { normalizeUrl(item.url) }
            source.contains("arxiv") -> item.sourceId.ifBlank { normalizeUrl(item.url) }
            source.contains("小红书") -> item.sourceId.ifBlank { normalizeUrl(item.url) }
            else -> item.sourceId.ifBlank { normalizeUrl(item.url).ifBlank { normalize(item.title) } }
        }
        return if (identity == normalizeUrl(item.url)) "url:$identity" else "$source:$identity"
    }

    private fun InsightCandidate.asSourceReference() = InsightSourceReference(source, sourceId, title, url, publishedAt)

    private fun eventKey(item: InsightCandidate): String = normalize(item.title).split(' ').filter(String::isNotBlank).sorted().take(12).joinToString(" ")
    private fun sameEvent(left: String, right: String): Boolean {
        if (left == right) return true
        val a = left.split(' ').filter(String::isNotBlank).toSet()
        val b = right.split(' ').filter(String::isNotBlank).toSet()
        if (minOf(a.size, b.size) < 3) return false
        return a.intersect(b).size.toDouble() / minOf(a.size, b.size) >= 0.72
    }
    private fun normalizeUrl(url: String): String = runCatching {
        val uri = URI(url.trim())
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.").orEmpty()
        val path = uri.path.orEmpty().trimEnd('/')
        val query = uri.rawQuery.orEmpty().split('&').filterNot { part ->
            val key = part.substringBefore('=').lowercase(Locale.ROOT)
            key.startsWith("utm_") || key in setOf("fbclid", "gclid", "mc_cid", "mc_eid")
        }.sorted().joinToString("&")
        if (host.isBlank()) "" else "$host$path" + query.takeIf(String::isNotBlank)?.let { "?$it" }.orEmpty()
    }.getOrDefault("")
    private fun normalize(text: String): String = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFKC)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    companion object {
        const val GLOBAL_CONFIG_ID = "__global_insight_settings__"
        private const val DAY = 24L * 60 * 60 * 1000
    }
}
