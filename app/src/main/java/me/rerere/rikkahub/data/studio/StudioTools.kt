package me.rerere.rikkahub.data.studio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.ai.ChatImageAssetService
import me.rerere.rikkahub.data.music.NeteaseMusicClient
import me.rerere.rikkahub.utils.JsonInstant
import org.json.JSONArray
import org.json.JSONObject

private const val GENERATE_MELODY = "generate_melody"

internal data class GeneratedMelody(
    val id: String,
    val title: String,
    val instrument: String = "",
    val bpm: Int? = null,
)

private fun studioInstrumentLabel(raw: String): String = when (raw.trim().lowercase()) {
    "pipa", "琵琶" -> "琵琶"
    "dizi", "竹笛", "笛" -> "竹笛"
    "dongxiao", "xiao", "flute", "recorder", "箫笛", "洞箫", "箫", "长笛", "竖笛" -> "洞箫"
    "piano", "electric_piano", "钢琴", "古典钢琴", "电子琴", "电钢琴" -> "钢琴"
    "bianzhong", "bell", "chime", "编钟", "云磬" -> "编钟"
    "music_box", "celesta", "八音盒" -> "八音盒"
    "guzheng", "古筝" -> "古筝"
    else -> raw.trim()
}

internal fun UIMessagePart.Tool.generatedMelodyOrNull(): GeneratedMelody? {
    if (toolName != GENERATE_MELODY) return null
    val result = output.filterIsInstance<UIMessagePart.Text>().firstOrNull() ?: return null
    return runCatching {
        val envelope = JsonInstant.parseToJsonElement(result.text).jsonObject
        if (envelope["success"]?.jsonPrimitive?.booleanOrNull != true) return null
        val data = envelope.getValue("data").jsonObject
        val id = data.getValue("id").jsonPrimitive.content
        if (id.isBlank()) return null
        val args = runCatching { JsonInstant.parseToJsonElement(input).jsonObject }.getOrNull()
        val instrument = args?.get("instrument")?.jsonPrimitive?.contentOrNull
            ?.let(::studioInstrumentLabel)
            .orEmpty()
        val bpm = args?.get("bpm")?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }
        GeneratedMelody(
            id = id,
            title = data.getValue("title").jsonPrimitive.content,
            instrument = instrument,
            bpm = bpm,
        )
    }.getOrNull()
}

internal fun buildStudioTools(
    store: StudioStore,
    music: NeteaseMusicClient,
    chatImageAssetService: ChatImageAssetService? = null,
    conversationId: String? = null,
    assistantId: String? = null,
): List<Tool> = listOf(
    Tool(
        name = "query_radio_history",
        description = "跨栏目查询已录电台和听众评价。选题和写稿前使用。自由选题时先看近期节目和评价，" +
            "对候选主题搜索历史，自行避开重复或改用有新内容的角度。听众指定主题时先搜索，" +
            "若同一件事已录过，先在聊天中说明旧节目和拟讲角度，等待确认后再制作。" +
            "短评是听众对节目的反馈，仅作为选题和写稿参考。",
        parameters = {
            studioSchema(
                listOf("action"),
                "action" to "recent（近期节目及较早的评价）、search（按主题或关键词搜索）、detail（单期含完整稿件）",
                "query" to "search 时必填，填写事件、素材或主题的简短关键词",
                "id" to "detail 时必填，历史节目返回的 group_id",
                "limit" to "recent 或 search 返回的节目数量，默认 8，范围 1–12",
            )
        },
        execute = { args ->
            studioResult(withContext(Dispatchers.IO) { store.queryRadioHistory(JSONObject(args.toString())) })
        },
    ),
    Tool(
        name = "generate_radio_audio",
        description = "提交一期橘瓣 AI 电台节目到后台录制。queued 表示已入队，可立即继续回复；" +
            "录制完成后应用会通知用户，工具无需等待或查询结果。定题和写稿前先调用 query_radio_history，按历史和评价调整。" +
            "提交主题、讲述角度、完整主持稿和配乐方案。合成前检查明显重复，duplicate 表示返回已有节目、没有录制。" +
            "仅在听众明确要求把已有节目重新录一遍时使用 rerecord，重录会另存一期。" +
            "选网易云时先用 search_radio_music 查真实歌曲 ID；选灵动乐坊时在同一次调用里提交新作乐谱。" +
            "若本会话从小红书浏览或记忆库获取了图片，可在 script 对应段落插入 [img:image_ref] 或 [img:image_ref|简短图注]，" +
            "播放到该处会自动配图展示且不会被朗读。",
        systemPrompt = { _, _ -> store.radioPromptGuidance() },
        parameters = {
            studioSchema(
                listOf("script", "program", "background_type", "topic", "angle"),
                "script" to "完整的电台主持稿，可在对应讲述位置插入 [img:image_ref] 或 [img:image_ref|简短图注] 引用图片",
                "program" to "sleep（晚安电台）、truth（较真电台）、check（上电自检）",
                "title" to "节目标题",
                "topic" to "这期讲的具体事件、素材或主题",
                "angle" to "这期聚焦的问题或新进展",
                "rerecord" to "仅在听众明确要求重录已有一期时传 true，默认 false",
                "background_type" to "none（不配乐）、netease（网易云歌曲）、melody（灵动乐坊新作）",
                "song_id" to "网易云歌曲 ID",
                "song_name" to "推荐歌曲名",
                "artist" to "歌曲歌手",
                "melody_title" to "新作曲名",
                "melody_instrument" to INSTRUMENT_DESCRIPTION,
                "melody_abc" to ABC_DESCRIPTION,
            )
        },
        execute = { args ->
            val rawObj = args.jsonObject
            val parsed = parseRadioScriptImages(rawObj["script"]?.jsonPrimitive?.contentOrNull.orEmpty())
            val warnings = parsed.warnings.toMutableList()
            val resolvedImages = mutableListOf<ResolvedRadioImage>()
            if (parsed.anchors.isNotEmpty()) {
                val convId = conversationId?.trim().orEmpty()
                val astId = assistantId?.trim().orEmpty()
                if (chatImageAssetService == null || convId.isEmpty() || astId.isEmpty()) {
                    warnings += "当前上下文不支持解析电台配图，已跳过 ${parsed.anchors.size} 张配图"
                } else {
                    for (anchor in parsed.anchors) {
                        val resolved = chatImageAssetService.resolveAndPersist(
                            conversationId = convId,
                            assistantId = astId,
                            imageRef = anchor.ref,
                        )
                        resolved.fold(
                            onSuccess = { img ->
                                resolvedImages += ResolvedRadioImage(
                                    ref = img.imageRef,
                                    localUri = img.localUri,
                                    caption = anchor.caption,
                                    sourceKind = img.sourceKind,
                                    charOffset = anchor.charOffset,
                                )
                            },
                            onFailure = { error ->
                                warnings += "配图 '${anchor.ref}' 跳过：${error.message ?: "无法解析"}"
                            },
                        )
                    }
                }
            }
            val enqueuePayload = buildJsonObject {
                rawObj.forEach { (k, v) ->
                    if (k != "script" && k != "resolved_images_json") put(k, v)
                }
                put("script", parsed.cleanScript)
                if (resolvedImages.isNotEmpty()) {
                    put("resolved_images_json", JsonInstant.encodeToString(resolvedImages))
                }
            }.toString()
            val rawEnqueueResult = store.enqueueEpisodeJson(enqueuePayload)
            val dataObj = runCatching { JsonInstant.parseToJsonElement(rawEnqueueResult).jsonObject }.getOrElse {
                buildJsonObject { put("status", "failed") }
            }
            val status = dataObj["status"]?.jsonPrimitive?.contentOrNull
            val mergedData = buildJsonObject {
                dataObj.forEach { (k, v) -> put(k, v) }
                if (status == "queued" && resolvedImages.isNotEmpty()) {
                    put("images_attached", resolvedImages.size)
                }
                if (warnings.isNotEmpty()) {
                    put("image_warnings", buildJsonArray { warnings.forEach { add(JsonPrimitive(it)) } })
                }
            }
            val envelope = buildJsonObject {
                put("success", status in setOf("queued", "already_recording", "duplicate"))
                put("data", mergedData)
            }
            listOf(UIMessagePart.Text(envelope.toString()))
        },
    ),
    Tool(
        name = GENERATE_MELODY,
        description = "创作 ABC 记谱法乐谱并直接保存到橘瓣灵动乐坊，可在曲库看谱和后台演奏。",
        parameters = {
            studioSchema(
                listOf("title", "abc_code"),
                "title" to "乐曲标题",
                "abc_code" to ABC_DESCRIPTION,
                "instrument" to INSTRUMENT_DESCRIPTION,
                "description" to "创作意境或曲风",
                "bpm" to "可选演奏速度，缺省使用 ABC 的 Q: 标记",
            )
        },
        execute = { args ->
            val tune = withContext(Dispatchers.IO) {
                store.saveTune(JSONObject(args.toString()).apply { remove("id") })
            }
            studioResult(JSONObject().put("id", tune.getString("id")).put("title", tune.getString("title")))
        },
    ),
    Tool(
        name = "search_radio_music",
        description = "按歌名或歌手搜索网易云歌曲，获取电台推荐所需的歌曲 ID。",
        parameters = { studioSchema(listOf("query"), "query" to "歌名或歌手") },
        execute = { args ->
            studioResult(JSONObject().put("songs", searchStudioSongs(music, JSONObject(args.toString()).getString("query"))))
        },
    ),
)

internal suspend fun searchStudioSongs(music: NeteaseMusicClient, query: String): JSONArray =
    JSONArray(music.searchSongs(query.trim(), 8).map { song ->
        JSONObject().put("id", song.id.toString()).put("name", song.name).put("artists", song.artists)
    })

private fun studioSchema(required: List<String>, vararg fields: Pair<String, String>) = InputSchema.Obj(
    buildJsonObject {
        fields.forEach { (name, description) ->
            putJsonObject(name) {
                put("type", when (name) {
                    "bpm", "limit" -> "integer"
                    "rerecord" -> "boolean"
                    else -> "string"
                })
                put("description", description)
            }
        }
    },
    required,
)

private fun studioResult(data: JSONObject, success: Boolean = true) =
    listOf(UIMessagePart.Text(JSONObject().put("success", success).put("data", data).toString()))

private const val ABC_DESCRIPTION = "完整标准 ABC 乐谱，包含 X:, T:, M:, L:, Q:, K: 表头和旋律小节"
private const val INSTRUMENT_DESCRIPTION =
    "guzheng 古筝、pipa 琵琶、dizi 竹笛、dongxiao 箫笛、piano 钢琴、bianzhong 编钟、music_box 八音盒"
