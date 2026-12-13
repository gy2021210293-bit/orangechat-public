package me.rerere.rikkahub.data.studio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.AtomicFile
import android.util.Base64
import androidx.core.net.toUri
import androidx.work.WorkInfo
import androidx.work.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.getSelectedTTSProvider
import me.rerere.rikkahub.plugin.webview.MusicPlayerService
import me.rerere.tts.model.AudioFormat
import me.rerere.tts.model.TTSRequest
import me.rerere.tts.provider.TTSManager
import me.rerere.tts.provider.TTSProviderSetting
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.util.UUID

class StudioStore(private val context: Context, private val settings: SettingsStore, private val tts: TTSManager) {
    private val root = File(context.filesDir, "studio")
    private val renderCache = File(context.cacheDir, "studio_audio")
    private val radio = File(root, "radio")
    private val radioQueue = File(root, "radio_queue")
    private val radioRetry = File(root, "radio_retry")
    private val radioQueueLock = Mutex()
    private val library = File(root, "melody")
    private val lock = Any()
    private val melodyRenderLock = Mutex()
    fun radioPromptGuidance(): String =
        if (settings.settingsFlow.value.getSelectedTTSProvider() is TTSProviderSetting.FishAudio) {
            "当前电台使用 Fish Audio S2。写主持稿时，根据内容自然地在对应句子前用英文方括号加入情绪、语调和语速提示，" +
                "例如 [温柔，语速稍慢]、[speaking slowly] 或 [speaking quickly]。按语境选择，无需每句添加。" +
                "提示写在 script 中，随稿件送去合成；语速提示是表达引导，实际效果可能随音色和内容变化。"
        } else {
            ""
        }
    private val recordings = mutableSetOf<RadioDraft>()

    private fun savedEpisodes(): List<JSONObject> =
        radio.listFiles().orEmpty().mapNotNull { read(File(it, "episode.json")) }
            .sortedByDescending { it.getString("created_at") }

    fun episodes() = synchronized(lock) {
        JSONArray(savedEpisodes().map { episode ->
            episode.apply {
                val folder = episodeFolder(getString("group_id"))
                val selection = read(File(folder, "selection.json"))
                val background = getJSONObject("background")
                selection?.keys()?.forEach { background.put(it, selection.get(it)) }
                enrichEpisodeImagePaths(this, folder)
            }
        })
    }

    fun queryRadioHistory(input: JSONObject): JSONObject = synchronized(lock) {
        val limit = input.optInt("limit", 8).coerceIn(1, 12)
        when (input.getString("action")) {
            "recent" -> {
                val all = savedEpisodes()
                val recent = all.take(limit)
                val olderFeedback = all.drop(limit).filter { it.has("rating") || it.has("comment") }.take(5)
                JSONObject().put("episodes", JSONArray(recent.map { radioSummary(it) }))
                    .put("older_feedback", JSONArray(olderFeedback.map { radioSummary(it) }))
            }
            "search" -> {
                val query = input.getString("query").trim().take(200)
                require(query.isNotEmpty()) { "请提供节目主题或关键词" }
                val matches = savedEpisodes().mapNotNull { episode ->
                    val metadata = listOf("title", "topic", "angle").joinToString(" ") { episode.optString(it) }
                    radioSearchScore(metadata, episode.optString("script"), query)
                        .takeIf { it > 0 }?.let { episode to it }
                }.sortedByDescending { it.second }.take(limit)
                JSONObject().put("episodes", JSONArray(matches.map { radioSummary(it.first) }))
            }
            "detail" -> {
                val episode = checkNotNull(read(File(episodeFolder(input.getString("id")), "episode.json")))
                radioSummary(episode).put("script", episode.optString("script"))
            }
            else -> error("未知的节目查询操作")
        }
    }

    fun saveRadioReview(id: String, rating: Int, comment: String) = synchronized(lock) {
        require(rating in 0..5 && comment.length <= 500) { "评分需为 1–5 星，短评最多 500 字" }
        val file = File(episodeFolder(id), "episode.json")
        val episode = checkNotNull(read(file))
        if (rating == 0) episode.remove("rating") else episode.put("rating", rating)
        if (comment.isBlank()) episode.remove("comment") else episode.put("comment", comment.trim())
        write(file, episode)
    }

    fun deleteEpisode(id: String) {
        val removed = synchronized(lock) {
            val folder = episodeFolder(id)
            File(root, "deleted-radio-${UUID.randomUUID()}").also {
                check(folder.renameTo(it)) { "无法删除节目" }
            }
        }
        check(removed.deleteRecursively()) { "节目已移出节目单，但部分本地文件未能清理" }
    }

    fun selectBackground(id: String, input: JSONObject) = synchronized(lock) {
        val folder = episodeFolder(id)
        val type = input.getString("selectedType")
        require(type in setOf("ai", "none", "netease", "melody"))
        val selection = JSONObject().put("selectedType", type)
        when (type) {
            "netease" -> {
                val song = input.getJSONObject("selectedSong")
                require(song.getString("id").toLong() > 0)
                selection.put("selectedSong", song)
            }
            "melody" -> {
                val melodyId = input.getString("selectedMelodyId")
                require(read(tuneFile(melodyId)) != null) { "曲目已不存在" }
                selection.put("selectedMelodyId", melodyId)
            }
        }
        write(File(folder, "selection.json"), selection)
    }

    internal fun radioEpisode(id: String): JSONObject? = synchronized(lock) {
        val folder = File(radio, checkedId(id))
        read(File(folder, "episode.json"))?.apply {
            val background = getJSONObject("background")
            val selection = read(File(folder, "selection.json"))
            selection?.keys()?.forEach { background.put(it, selection.get(it)) }
            enrichEpisodeImagePaths(this, folder)
        }
    }

    private fun enrichEpisodeImagePaths(episode: JSONObject, folder: File) {
        val images = episode.optJSONArray("images") ?: return
        val resolved = JSONArray()
        for (i in 0 until images.length()) {
            val item = images.optJSONObject(i) ?: continue
            val fileName = item.optString("fileName").trim()
            if (!RADIO_IMAGE_FILENAME_REGEX.matches(fileName)) continue
            val file = File(folder, fileName)
            if (file.isFile) {
                resolved.put(
                    JSONObject(item.toString()).put("filePath", file.absolutePath)
                )
            }
        }
        episode.put("images", resolved)
    }

    internal suspend fun radioPlaybackBackground(background: JSONObject): MusicPlayerService.RadioBackground? {
        val selection = background.optString("selectedType", "ai")
        val type = if (selection == "ai") background.optString("type") else selection
        return when (type) {
            "netease" -> {
                val song = if (selection == "ai") background else background.optJSONObject("selectedSong")
                val songId = song?.optLong(if (selection == "ai") "songId" else "id") ?: 0
                songId.takeIf { it > 0 }?.let { MusicPlayerService.RadioBackground(it, null, 0.25f) }
            }
            "melody" -> {
                val file = if (selection == "ai") {
                    prepareMelodyPlaybackFile(
                        background.getString("melodyAbc"),
                        background.getString("melodyInstrument"),
                        background.getInt("melodyBpm"),
                    )
                } else {
                    val uri = melodyAudioUri(background.getString("selectedMelodyId"))
                    File(requireNotNull(uri.toUri().path))
                }
                MusicPlayerService.RadioBackground(0, file.absolutePath, 0.25f)
            }
            else -> null
        }
    }

    fun segments(id: String): List<String> = synchronized(lock) {
        val folder = episodeFolder(id)
        val segments = read(File(folder, "episode.json"))!!.getJSONArray("segments")
        List(segments.length()) { index ->
            File(folder, segments.getJSONObject(index).getString("fileName")).also {
                require(it.isFile) { "本机节目音频缺失" }
            }.absolutePath
        }
    }

    private fun episodeFolder(id: String): File =
        File(radio, checkedId(id)).also { require(File(it, "episode.json").isFile) { "节目不存在" } }

    fun tunes() = synchronized(lock) {
        JSONArray(library.listFiles().orEmpty().filter { it.extension == "json" }.mapNotNull(::read)
            .sortedByDescending { it.optString("created_at") })
    }

    fun saveTune(input: JSONObject): JSONObject = synchronized(lock) {
        val id = input.optString("id").ifBlank { UUID.randomUUID().toString() }
        val file = tuneFile(id)
        val abc = input.getString("abc_code").trim()
            .replaceFirst(Regex("^```(?:abc)?\\s*", RegexOption.IGNORE_CASE), "")
            .removeSuffix("```").trim()
        require(Regex("(?m)^X:").containsMatchIn(abc) && Regex("(?m)^K:").containsMatchIn(abc)) {
            "请提供完整 ABC 乐谱"
        }
        val title = input.getString("title").trim()
        require(title.isNotEmpty()) { "曲名不能为空" }
        val instrument = normalizeStudioInstrument(input.optString("instrument"))
        val bpm = input.optInt("bpm").takeIf { it > 0 }
            ?: Regex("(?mi)^Q:\\s*(?:1/[248]\\s*=\\s*)?(\\d+)").find(abc)
                ?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 30..300 }
            ?: 88
        val tune = JSONObject().put("id", id).put("title", title).put("abc_code", abc)
            .put("instrument", instrument).put("bpm", bpm.coerceIn(30, 300))
            .put("description", input.optString("description"))
            .put("created_at", read(file)?.optString("created_at") ?: Instant.now().toString())
        write(file, tune)
        tune
    }

    fun deleteTune(id: String): Boolean = synchronized(lock) { tuneFile(id).delete() }

    private fun tuneFile(id: String) = File(library, "${checkedId(id)}.json")

    fun audioFile(name: String): File {
        require(name.endsWith(".wav"))
        return File(renderCache, "${checkedId(name.removeSuffix(".wav"))}.wav")
    }

    internal suspend fun melodyAudioUri(id: String): String = withContext(Dispatchers.IO) {
        melodyRenderLock.withLock {
            val tune = synchronized(lock) { read(tuneFile(id)) } ?: error("曲目已不存在")
            val file = audioFile("chat_melody_$id.wav")
            if (!file.isFile) {
                val base64 = renderStudioScoreAudio(context, tune)
                writeRenderedAudio(file, base64)
            }
            file.toUri().toString()
        }
    }

    suspend fun renderMelodyWavBytes(abcCode: String, instrument: String, bpm: Int): ByteArray =
        withContext(Dispatchers.IO) {
            val tune = JSONObject()
                .put("abc_code", abcCode)
                .put("instrument", normalizeStudioInstrument(instrument))
                .put("bpm", bpm.coerceIn(30, 300))
            val base64 = renderStudioScoreAudio(context, tune)
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            require(bytes.size in 45..24_000_000) { "音频大小无效" }
            bytes
        }

    suspend fun prepareMelodyPlaybackFile(abcCode: String, instrument: String, bpm: Int): File =
        withContext(Dispatchers.IO) {
            val normalized = normalizeStudioInstrument(instrument)
            val clampedBpm = bpm.coerceIn(30, 300)
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest("$abcCode|$normalized|$clampedBpm".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
                .take(24)
            val file = audioFile("melody_$digest.wav")
            if (!file.isFile) {
                val bytes = renderMelodyWavBytes(abcCode, normalized, clampedBpm)
                writeBytes(file, bytes)
            }
            file
        }

    internal fun writeRenderedAudio(file: File, base64: String) {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        require(bytes.size in 45..24_000_000) { "音频大小无效" }
        writeBytes(file, bytes)
    }

    private fun prepareRadio(input: JSONObject): Pair<RadioDraft, JSONObject> {
        val script = parseRadioScriptImages(input.getString("script")).cleanScript
        require(hasSpokenContent(script)) { "节目稿不能为空" }
        val program = input.optString("program", "truth")
        require(program in RADIO_VOICE_PROMPTS)
        val topic = input.optString("topic").trim().take(200)
        val angle = input.optString("angle").trim().take(300)
        require(topic.isNotEmpty() && angle.isNotEmpty()) { "请提供节目主题和讲述角度" }
        val draft = RadioDraft(script, topic, angle)
        val backgroundType = input.getString("background_type")
        val background = JSONObject().put("type", backgroundType)
        when (backgroundType) {
            "none" -> Unit
            "netease" -> {
                val songId = input.getString("song_id").toLong()
                require(songId > 0)
                background.put("songId", songId.toString()).put("songName", input.optString("song_name"))
                    .put("artist", input.optString("artist"))
            }
            "melody" -> require(input.getString("melody_abc").isNotBlank()) { "伴奏乐谱不能为空" }
            else -> error("背景音乐类型必须是 none、netease 或 melody")
        }
        return draft to background
    }

    suspend fun enqueueEpisodeJson(rawJson: String): String =
        enqueueEpisode(JSONObject(rawJson)).toString()

    suspend fun enqueueEpisode(input: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val (draft, _) = prepareRadio(input)
        require(settings.settingsFlow.first().getSelectedTTSProvider() != null) { "请先在橘瓣设置中配置 TTS" }
        radioQueueLock.withLock {
            if (!input.optBoolean("rerecord")) {
                synchronized(lock) {
                    savedEpisodes().firstOrNull { draft.matches(radioDraft(it)) }
                }?.let {
                    return@withLock JSONObject().put("status", "duplicate")
                        .put("existing_episode", radioSummary(it))
                }
            }
            for (file in radioQueue.listFiles().orEmpty().filter { it.extension == "json" }) {
                val pending = read(file) ?: continue
                if (!draft.matches(radioDraft(pending))) continue
                val pendingId = file.nameWithoutExtension
                val work = RadioRecordingWorker.observe(context, UUID.fromString(pendingId)).first()
                if (work != null && !work.state.isFinished) {
                    return@withLock JSONObject().put("status", "already_recording").put("job_id", pendingId)
                }
                AtomicFile(file).delete()
            }
            val id = UUID.randomUUID().toString()
            val request = radioRequestFile(id)
            withContext(NonCancellable) {
                write(request, input.put("script", draft.script).put("topic", draft.topic).put("angle", draft.angle))
                val resolvedJson = input.optString("resolved_images_json")
                if (resolvedJson.isNotBlank()) {
                    write(radioRetryImageFile(id), JSONObject().put("resolved_images_json", resolvedJson))
                }
                try {
                    RadioRecordingWorker.enqueue(context, id).await()
                } catch (error: Exception) {
                    AtomicFile(request).delete()
                    AtomicFile(radioRetryImageFile(id)).delete()
                    throw error
                }
            }
            JSONObject().put("status", "queued").put("job_id", id)
        }
    }

    internal suspend fun retryEpisode(
        recordingId: UUID, originalInput: String,
    ) = withContext(Dispatchers.IO) {
        val input = JSONObject(originalInput)
        val (draft, _) = prepareRadio(input)
        require(settings.settingsFlow.first().getSelectedTTSProvider() != null) { "请先在橘瓣设置中配置 TTS" }
        radioQueueLock.withLock {
            val work = RadioRecordingWorker.observe(context, recordingId).first()
            val id = recordingId.toString()
            val episodeId = work?.outputData?.getString("episode_id").orEmpty().ifBlank { id }
            if (work?.state?.isFinished == false || radioEpisode(episodeId) != null || radioEpisode(id) != null) {
                return@withLock
            }
            val normalizedInput = JSONObject(input.toString())
                .put("script", draft.script)
                .put("topic", draft.topic)
                .put("angle", draft.angle)
            if (normalizedInput.optString("resolved_images_json").isBlank()) {
                val cached = read(radioRetryImageFile(id))?.optString("resolved_images_json").orEmpty()
                if (cached.isNotBlank()) {
                    normalizedInput.put("resolved_images_json", cached)
                }
            }
            val request = radioRequestFile(id)
            withContext(NonCancellable) {
                write(request, normalizedInput)
                try {
                    RadioRecordingWorker.enqueue(context, id, retry = true).await()
                } catch (error: Exception) {
                    AtomicFile(request).delete()
                    throw error
                }
            }
        }
    }

    private fun radioRequestFile(id: String) = File(radioQueue, "${checkedId(id)}.json")

    private fun radioRetryImageFile(id: String) = File(radioRetry, "${checkedId(id)}.json")

    internal suspend fun runQueuedEpisode(id: String, progress: suspend (Int, Int) -> Unit): JSONObject? {
        val input = withContext(Dispatchers.IO) { radioQueueLock.withLock { read(radioRequestFile(id)) } }
            ?: return null
        return createEpisode(input, id, progress)
    }

    internal suspend fun removeQueuedEpisode(id: String) = withContext(Dispatchers.IO) {
        radioQueueLock.withLock { AtomicFile(radioRequestFile(id)).delete() }
    }

    private suspend fun createEpisode(
        input: JSONObject, id: String, progress: suspend (Int, Int) -> Unit,
    ): JSONObject = withContext(Dispatchers.IO) {
        val (draft, background) = prepareRadio(input)
        val (script, topic, angle) = draft
        val program = input.optString("program", "truth")
        val backgroundType = background.getString("type")
        val title = input.optString("title").ifBlank {
            when (program) { "sleep" -> "晚安节目"; "check" -> "上电自检"; else -> "较真漫谈" }
        }
        val folder = File(radio, id)
        read(File(folder, "episode.json"))?.let {
            AtomicFile(radioRetryImageFile(id)).delete()
            return@withContext JSONObject().put("status", "created").put("group_id", id).put("title", it.getString("title"))
        }
        synchronized(lock) {
            if (!input.optBoolean("rerecord")) {
                savedEpisodes().firstOrNull {
                    draft.matches(radioDraft(it))
                }?.let {
                    AtomicFile(radioRetryImageFile(id)).delete()
                    return@withContext JSONObject().put("status", "duplicate")
                        .put("existing_episode", radioSummary(it))
                }
            }
            if (recordings.any(draft::matches)) {
                return@withContext JSONObject().put("status", "already_recording")
            }
            recordings.add(draft)
        }
        try {
            val provider = settings.settingsFlow.first().getSelectedTTSProvider()
                ?: error("请先在橘瓣设置中配置 TTS")
            if (folder.exists()) check(folder.deleteRecursively())
            check(folder.mkdirs())
            val segments = JSONArray()
            var durationMs = 0L
            val ttsParts = splitRadioScriptForTts(
                script = script,
                inheritVoiceTags = provider is TTSProviderSetting.FishAudio,
            )
            progress(0, ttsParts.size)
            ttsParts.forEachIndexed { index, text ->
                val output = ByteArrayOutputStream()
                var sampleRate = 24_000
                var format = AudioFormat.MP3
                tts.generateSpeech(provider, TTSRequest(text, if (provider is TTSProviderSetting.MiMo) {
                    RADIO_VOICE_PROMPTS[program]
                } else null)).collect { chunk ->
                    format = chunk.format
                    sampleRate = chunk.sampleRate ?: sampleRate
                    output.write(chunk.data)
                }
                val raw = output.toByteArray()
                require(raw.isNotEmpty()) { "第 ${index + 1} 段 TTS 没有返回音频" }
                val extension = if (format == AudioFormat.PCM) "wav" else format.name.lowercase()
                val file = File(folder, "segment-$index.$extension")
                file.writeBytes(if (format == AudioFormat.PCM) pcmToWav(raw, sampleRate) else raw)
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    require(duration != null && duration > 0) { "第 ${index + 1} 段音频无法读取" }
                    durationMs += duration
                } finally {
                    retriever.release()
                }
                segments.put(JSONObject().put("index", index).put("fileName", file.name))
                progress(index + 1, ttsParts.size)
            }
            val resolvedList = runCatching {
                val rawResolved = input.optString("resolved_images_json")
                if (rawResolved.isBlank()) emptyList()
                else me.rerere.rikkahub.utils.JsonInstant.decodeFromString<List<ResolvedRadioImage>>(rawResolved)
            }.getOrDefault(emptyList())
            val persistedImages = persistRadioEpisodeImages(folder, resolvedList)
            val imagesJsonArray = JSONArray().apply {
                persistedImages.forEach { img ->
                    put(
                        JSONObject()
                            .put("fileName", img.fileName)
                            .put("caption", img.caption)
                            .put("sourceKind", img.sourceKind)
                            .put("charOffset", img.charOffset)
                    )
                }
            }
            synchronized(lock) {
                var newTuneId: String? = null
                try {
                    if (backgroundType == "melody") {
                        val tune = saveTune(JSONObject()
                            .put("title", input.optString("melody_title").ifBlank { "${title}伴奏" })
                            .put("abc_code", input.getString("melody_abc"))
                            .put("instrument", input.optString("melody_instrument", "guzheng"))
                            .put("description", "为电台《$title》创作的背景音乐"))
                        newTuneId = tune.getString("id")
                        background.put("melodyId", newTuneId).put("melodyTitle", tune.getString("title"))
                            .put("melodyAbc", tune.getString("abc_code")).put("melodyInstrument", tune.getString("instrument"))
                            .put("melodyBpm", tune.getInt("bpm"))
                    }
                    val episode = JSONObject().put("group_id", id).put("title", title).put("program", program)
                        .put("topic", topic).put("angle", angle)
                        .put("script", script).put("created_at", Instant.now().toString())
                        .put("segments", segments).put("background", background)
                        .put("duration_ms", durationMs + (segments.length() - 1) * 1000L)
                        .apply {
                            if (imagesJsonArray.length() > 0) put("images", imagesJsonArray)
                        }
                    write(File(folder, "episode.json"), episode)
                    AtomicFile(radioRetryImageFile(id)).delete()
                } catch (error: Throwable) {
                    newTuneId?.let(::deleteTune)
                    throw error
                }
            }
            JSONObject().put("status", "created").put("group_id", id).put("title", title).put("program", program)
                .put("segment_count", segments.length())
        } catch (error: Throwable) {
            folder.deleteRecursively()
            throw error
        } finally {
            synchronized(lock) { recordings.remove(draft) }
        }
    }

    private fun radioDraft(data: JSONObject) =
        RadioDraft(data.optString("script"), data.optString("topic"), data.optString("angle"))

    private fun read(file: File): JSONObject? = if (file.isFile) {
        JSONObject(AtomicFile(file).readFully().toString(Charsets.UTF_8))
    } else null

    private fun write(file: File, data: JSONObject) = writeBytes(file, data.toString().toByteArray(Charsets.UTF_8))

    private fun writeBytes(file: File, bytes: ByteArray) {
        file.parentFile?.mkdirs()
        val atomic = AtomicFile(file)
        val output = atomic.startWrite()
        try {
            output.write(bytes)
            atomic.finishWrite(output)
        } catch (error: Throwable) {
            atomic.failWrite(output)
            throw error
        }
    }

    private fun checkedId(value: String): String {
        require(value.matches(Regex("[a-zA-Z0-9_-]{1,150}")))
        return value
    }
}

private val RADIO_IMAGE_FILENAME_REGEX = Regex("""^img-\d+\.(?:jpg|jpeg|png|webp|gif)$""")

private fun radioSummary(episode: JSONObject) = JSONObject().apply {
    listOf("group_id", "title", "program", "created_at", "topic", "angle", "rating", "comment").forEach { key ->
        episode.opt(key)?.let { put(key, it) }
    }
    episode.optJSONArray("images")?.length()?.takeIf { it > 0 }?.let { put("image_count", it) }
}

private val radioWords = Regex("[\\p{L}\\p{N}]+")
private val radioNonWord = Regex("[^\\p{L}\\p{N}]+")

internal data class RadioDraft(val script: String, val topic: String, val angle: String) {
    private val scriptKey = script.lowercase().replace(radioNonWord, "")

    fun matches(other: RadioDraft): Boolean =
        (scriptKey.isNotEmpty() && scriptKey == other.scriptKey) ||
            (topic.isNotBlank() && angle.isNotBlank() &&
                topic.equals(other.topic, ignoreCase = true) && angle.equals(other.angle, ignoreCase = true))
}

internal fun radioSearchScore(episodeMetadata: String, episodeScript: String, query: String): Int {
    val metadata = episodeMetadata.lowercase()
    val script = episodeScript.lowercase()
    val phrase = query.lowercase()
    if (phrase in metadata) return 1000
    if (phrase in script) return 500
    val terms = radioWords.findAll(phrase).flatMap { match ->
        val word = match.value
        if (word.length > 2 && word.all { it in '\u4e00'..'\u9fff' }) word.windowed(2).asSequence()
        else sequenceOf(word)
    }.filter { it.length >= 2 }.toSet()
    return terms.sumOf { term -> if (term in metadata) 4 else if (term in script) 1 else 0 }
}

private fun normalizeStudioInstrument(value: String): String = when (value.trim().lowercase()) {
    "pipa", "琵琶" -> "pipa"
    "dizi", "竹笛", "笛" -> "dizi"
    "dongxiao", "xiao", "flute", "recorder", "箫笛", "洞箫", "箫", "长笛", "竖笛" -> "dongxiao"
    "piano", "electric_piano", "钢琴", "古典钢琴", "电子琴", "电钢琴" -> "piano"
    "bianzhong", "bell", "chime", "编钟", "云磬" -> "bianzhong"
    "music_box", "celesta", "八音盒" -> "music_box"
    else -> "guzheng"
}

private const val RADIO_CONVERSATION_VOICE = "23-26岁年轻男生，音色干净清爽，略带低沉的颗粒感，清亮扎实，不单薄。说话像跟熟人面对面闲聊，放松随性，边想边说，有即兴交谈的跳跃感。语速自然偏快，吐字干脆利落，气息连贯地往前走，快而不赶。整体语调平缓，起伏很小，接近平铺直叙，说到有意思的地方自然轻快一下，尾音干脆收住，带着让人舒服踏实的日常陪伴感，和一点若有若无的笑意。"
private val RADIO_VOICE_PROMPTS = mapOf(
    "sleep" to "23-26岁年轻男生，音色干净清爽，略带低沉的颗粒感，清亮扎实，不单薄。哄睡时语气更温柔，语速稍慢，多一点轻柔气音与舒展停顿，像在夜里安静陪伴，让人慢慢放松下来。",
    "truth" to RADIO_CONVERSATION_VOICE,
    "check" to RADIO_CONVERSATION_VOICE,
)

internal fun splitRadioScript(script: String): List<String> =
    splitRadioScriptWithMetadata(script).map { it.text }

private enum class RadioBracketTagKind {
    PERSISTENT_VOICE,
    TRANSIENT_ACTION,
    NON_VOICE,
}

private data class RadioBracketTag(
    val start: Int,
    val endExclusive: Int,
    val raw: String,
    val body: String,
    val kind: RadioBracketTagKind,
)

private data class RadioScriptSegment(
    val text: String,
    val inheritedPrefix: String,
)

private val TRANSIENT_VOICE_TAGS = setOf(
    "break", "long-break", "pause", "sigh", "laugh", "laughter", "chuckle",
    "giggle", "cough", "gasp", "yawn", "inhale", "exhale", "breath", "sob", "hum",
    "停顿", "短暂停顿", "长停顿", "叹气", "轻轻叹气", "笑", "轻笑", "咳嗽", "深呼吸", "吸气", "呼气",
)

private val NUMERIC_OR_CITATION_TAG_REGEX =
    Regex("""^(?:\d+(?:[-,，\s]+\d+)*|(?:注|note|ref|cite)(?:\s*[:：]|\s*\d+|$))$""")

private val TRANSIENT_ACTION_ZH_KEYWORDS = listOf(
    "停顿", "稍停", "暂停", "顿了顿",
    "叹气", "叹息", "叹了", "轻叹", "长叹",
    "笑声", "笑了", "笑一声", "轻笑", "大笑", "苦笑", "偷笑",
    "咳嗽", "咳了", "清嗓", "清了清嗓",
    "喘气", "深呼吸", "吸气", "呼气", "哈欠", "抽泣", "咽唾沫",
)

private val TRANSIENT_ACTION_EN_REGEX =
    Regex("""\b(?:pause|break|sigh|laugh(?:ter)?|chuckle|giggle|cough|throat|gasp|yawn|inhale|exhale|sob)\b""")

private val PERSISTENT_VOICE_CUE_KEYWORDS = listOf(
    "语速", "语气", "语调", "音色", "速度", "节奏", "情绪", "声线",
    "温柔", "低沉", "轻柔", "欢快", "平静", "舒缓", "缓慢", "沉稳",
    "俏皮", "激动", "严肃", "悲伤", "温暖", "冷淡", "轻快", "坚定",
    "speaking", "voice", "tone", "pace", "speed", "slowly", "quickly",
    "fast", "slow", "softly", "gently", "calmly", "warmly", "whisper",
)

private fun classifyBracketTag(body: String): RadioBracketTagKind {
    val normalized = body.trim().lowercase()
    if (normalized.isEmpty()) return RadioBracketTagKind.NON_VOICE
    if (normalized.startsWith("img:") || normalized.startsWith("img：")) return RadioBracketTagKind.NON_VOICE
    if (NUMERIC_OR_CITATION_TAG_REGEX.matches(normalized)) return RadioBracketTagKind.NON_VOICE
    if (normalized in TRANSIENT_VOICE_TAGS) return RadioBracketTagKind.TRANSIENT_ACTION

    val hasPersistentCue = PERSISTENT_VOICE_CUE_KEYWORDS.any { it in normalized }
    if (!hasPersistentCue) {
        val hasTransientCue = TRANSIENT_ACTION_ZH_KEYWORDS.any { it in normalized } ||
            TRANSIENT_ACTION_EN_REGEX.containsMatchIn(normalized)
        if (hasTransientCue) return RadioBracketTagKind.TRANSIENT_ACTION
    }
    return RadioBracketTagKind.PERSISTENT_VOICE
}

private fun parseBracketTagAt(text: String, start: Int): RadioBracketTag? {
    if (start < 0 || start >= text.length || text[start] != '[') return null
    val maxScan = (start + 49).coerceAtMost(text.length - 1)
    var i = start + 1
    while (i <= maxScan) {
        when (text[i]) {
            '[', '\n', '\r' -> return null
            ']' -> {
                val body = text.substring(start + 1, i)
                if (body.isBlank()) return null
                return RadioBracketTag(
                    start = start,
                    endExclusive = i + 1,
                    raw = text.substring(start, i + 1),
                    body = body,
                    kind = classifyBracketTag(body),
                )
            }
        }
        i++
    }
    return null
}

private fun isNonSpokenTag(tag: RadioBracketTag): Boolean {
    val norm = tag.body.trim().lowercase()
    return tag.kind != RadioBracketTagKind.NON_VOICE ||
        norm.startsWith("img:") || norm.startsWith("img：")
}

private fun hasSpokenContent(text: String, start: Int = 0, end: Int = text.length): Boolean {
    var i = start.coerceAtLeast(0)
    val safeEnd = end.coerceAtMost(text.length)
    while (i < safeEnd) {
        if (text[i] == '[') {
            val tag = parseBracketTagAt(text, i)
            if (tag != null && tag.endExclusive <= safeEnd && isNonSpokenTag(tag)) {
                i = tag.endExclusive
                continue
            }
        }
        if (!text[i].isWhitespace()) return true
        i++
    }
    return false
}

private fun hasLeadingPersistentVoiceTag(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val ch = text[i]
        if (ch == '\n' || ch == '\r') return false
        if (ch.isWhitespace()) {
            i++
            continue
        }
        if (ch == '[') {
            val tag = parseBracketTagAt(text, i)
            if (tag != null) {
                when (tag.kind) {
                    RadioBracketTagKind.PERSISTENT_VOICE -> return true
                    RadioBracketTagKind.TRANSIENT_ACTION -> {
                        i = tag.endExclusive
                        continue
                    }
                    RadioBracketTagKind.NON_VOICE -> return false
                }
            }
        }
        return false
    }
    return false
}

private fun computeTrailingPersistentTagGroup(text: String, initialGroup: String?): String? {
    var currentGroup = initialGroup
    var buildingGroup = false
    var i = 0
    while (i < text.length) {
        val ch = text[i]
        if (ch == '\n' || ch == '\r') {
            currentGroup = null
            buildingGroup = false
            i++
            continue
        }
        if (ch == '[') {
            val tag = parseBracketTagAt(text, i)
            if (tag != null) {
                when (tag.kind) {
                    RadioBracketTagKind.PERSISTENT_VOICE -> {
                        currentGroup = if (buildingGroup && currentGroup != null) {
                            val combined = "$currentGroup${tag.raw}"
                            if (combined.length <= 100) combined else tag.raw
                        } else {
                            tag.raw
                        }
                        buildingGroup = true
                    }
                    RadioBracketTagKind.TRANSIENT_ACTION -> Unit
                    RadioBracketTagKind.NON_VOICE -> buildingGroup = false
                }
                i = tag.endExclusive
                continue
            }
        }
        if (!ch.isWhitespace()) {
            buildingGroup = false
        }
        i++
    }
    return currentGroup
}

private fun splitRadioScriptWithMetadata(script: String): List<RadioScriptSegment> {
    val clean = script.trim { it.isWhitespace() }
    if (clean.isEmpty()) return emptyList()

    val limit = 350
    val minBoundary = 120
    val segments = mutableListOf<RadioScriptSegment>()

    var remaining = clean
    var prevEndedWithNewlineGap = false
    var activePersistentGroup: String? = null

    while (true) {
        val startsParagraph = segments.isEmpty() || prevEndedWithNewlineGap
        val pendingInheritedPrefix = if (
            !startsParagraph &&
            activePersistentGroup != null &&
            !hasLeadingPersistentVoiceTag(remaining)
        ) {
            activePersistentGroup
        } else {
            ""
        }

        val effectiveLimit = (limit - pendingInheritedPrefix.length.coerceAtMost(100))
            .coerceAtLeast(minBoundary + 40)

        if (remaining.length <= effectiveLimit) {
            segments += RadioScriptSegment(
                text = remaining,
                inheritedPrefix = pendingInheritedPrefix,
            )
            break
        }

        var end = findSmartSplitPoint(remaining, effectiveLimit, minBoundary)
        end = adjustSurrogateBoundary(remaining, end, minBoundary)

        val rawPart = remaining.substring(0, end)
        val part = rawPart.trim { it.isWhitespace() }
        val restRaw = remaining.substring(end)
        val trimmedRestStart = restRaw.trimStart { it.isWhitespace() }
        val gapTail = if (part.isEmpty()) rawPart else rawPart.substring(part.length)
        val gapHead = restRaw.substring(0, restRaw.length - trimmedRestStart.length)
        val crossedNewlineGap = gapTail.contains('\n') || gapHead.contains('\n')
        val nextRemaining = trimmedRestStart.trimEnd { it.isWhitespace() }

        if (part.isNotEmpty()) {
            segments += RadioScriptSegment(
                text = part,
                inheritedPrefix = pendingInheritedPrefix,
            )
            activePersistentGroup = computeTrailingPersistentTagGroup(
                text = part,
                initialGroup = if (startsParagraph) null else activePersistentGroup,
            )
        }

        prevEndedWithNewlineGap = crossedNewlineGap
        if (nextRemaining.isEmpty()) break
        remaining = nextRemaining
    }

    return segments
}

/**
 * 为 TTS 合成准备的分段稿件：与 [splitRadioScript] 保持完全一致的分段数量，
 * 当启用 [inheritVoiceTags]（如 Fish Audio）且同一自然段因超过字数上限被迫中途切分时，
 * 线性追踪段内有效持续标签并自动继承到后续段开头，同时保证单段总长不超过上限。
 */
internal fun splitRadioScriptForTts(
    script: String,
    inheritVoiceTags: Boolean = true,
): List<String> {
    val segments = splitRadioScriptWithMetadata(script)
    if (!inheritVoiceTags || segments.size <= 1) {
        return segments.map { it.text }
    }
    return segments.map { segment ->
        if (segment.inheritedPrefix.isNotEmpty()) {
            "${segment.inheritedPrefix}${segment.text}"
        } else {
            segment.text
        }
    }
}

private fun adjustSurrogateBoundary(text: String, candidate: Int, minFloor: Int = 1): Int {
    var end = candidate.coerceIn(1, text.length)
    val safeFloor = minFloor.coerceAtMost(end)
    while (end > safeFloor && text[end - 1].isHighSurrogate()) {
        end--
    }
    if (end > 1 && text[end - 1].isHighSurrogate() && text[end].isLowSurrogate()) {
        end--
    }
    return end
}

private fun adjustOutOfBracketTag(text: String, candidate: Int, minIdx: Int): Int {
    if (candidate <= minIdx || candidate >= text.length) return candidate
    var scan = candidate - 1
    val floor = (candidate - 49).coerceAtLeast(minIdx)
    while (scan >= floor) {
        when (text[scan]) {
            ']', '\n', '\r' -> return candidate
            '[' -> {
                val tag = parseBracketTagAt(text, scan)
                return if (tag != null && tag.endExclusive > candidate) scan else candidate
            }
        }
        scan--
    }
    return candidate
}

private fun findSmartSplitPoint(text: String, limit: Int, minBoundary: Int): Int {
    // 1. 优先自然段落边界，避免把不同主题或不同标签的段落拼在一起再拦腰切开
    for (paraBreak in (limit - 1) downTo minBoundary) {
        if (text[paraBreak] == '\n' &&
            hasSpokenContent(text, 0, paraBreak) &&
            hasSpokenContent(text, paraBreak + 1, text.length)
        ) {
            return paraBreak
        }
    }

    // 2. 在 [minBoundary, limit) 内查找最后一个合法的持续语音标签组起点，尽量凑满接近 limit 且不拆散连续组合标签
    var bestTagSplit = -1
    var groupStart = -1
    var i = 0
    while (i < limit) {
        val ch = text[i]
        if (ch == '[') {
            val tag = parseBracketTagAt(text, i)
            if (tag != null) {
                when (tag.kind) {
                    RadioBracketTagKind.PERSISTENT_VOICE -> {
                        if (groupStart < 0) groupStart = i
                        if (groupStart in minBoundary until limit &&
                            hasSpokenContent(text, 0, groupStart) &&
                            hasSpokenContent(text, groupStart, text.length)
                        ) {
                            bestTagSplit = groupStart
                        }
                    }
                    RadioBracketTagKind.TRANSIENT_ACTION -> Unit
                    RadioBracketTagKind.NON_VOICE -> groupStart = -1
                }
                i = tag.endExclusive
                continue
            }
        }
        if (!ch.isWhitespace()) {
            groupStart = -1
        }
        i++
    }
    if (bestTagSplit >= minBoundary) {
        return bestTagSplit
    }

    // 3. 回退到就近标点并保护跨边界的 [标签] 与正文完整性
    val minPuncIdx = limit / 2
    val punctuationChars = charArrayOf('。', '！', '？', '；', '\n', '，', '、')
    var searchEnd = limit - 1
    while (searchEnd >= minPuncIdx) {
        val punc = text.lastIndexOfAny(punctuationChars, searchEnd)
        if (punc < minPuncIdx) break
        var candidate = adjustOutOfBracketTag(text, punc + 1, minPuncIdx)
        candidate = adjustSurrogateBoundary(text, candidate, minPuncIdx)
        if (candidate >= minPuncIdx &&
            hasSpokenContent(text, 0, candidate) &&
            hasSpokenContent(text, candidate, text.length)
        ) {
            return candidate
        }
        searchEnd = punc - 1
    }

    // 4. 无标点兜底，并避免末尾只剩纯标签/空白
    var end = adjustOutOfBracketTag(text, limit, limit / 2)
    if (hasSpokenContent(text, 0, end) && !hasSpokenContent(text, end, text.length)) {
        val shifted = adjustOutOfBracketTag(text, maxOf(minBoundary, end - 32), limit / 2)
        if (hasSpokenContent(text, 0, shifted) && hasSpokenContent(text, shifted, text.length)) {
            end = shifted
        }
    }
    return adjustSurrogateBoundary(text, end, minBoundary)
}

private fun pcmToWav(pcm: ByteArray, sampleRate: Int): ByteArray {
    val output = ByteArrayOutputStream(44 + pcm.size)
    fun writeInt(value: Int) {
        repeat(4) { output.write(value ushr (it * 8) and 0xff) }
    }
    fun writeShort(value: Int) {
        output.write(value and 0xff)
        output.write(value ushr 8 and 0xff)
    }
    output.write("RIFF".toByteArray(Charsets.US_ASCII))
    writeInt(36 + pcm.size)
    output.write("WAVEfmt ".toByteArray(Charsets.US_ASCII))
    writeInt(16)
    writeShort(1)
    writeShort(1)
    writeInt(sampleRate)
    writeInt(sampleRate * 2)
    writeShort(2)
    writeShort(16)
    output.write("data".toByteArray(Charsets.US_ASCII))
    writeInt(pcm.size)
    output.write(pcm)
    return output.toByteArray()
}
