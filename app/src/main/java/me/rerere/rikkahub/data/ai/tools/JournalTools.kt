/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.tools

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.ai.ChatImageAssetService
import me.rerere.rikkahub.data.diet.DietRepository
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.rikkahub.data.repository.ConversationRepository
import java.time.LocalDate

fun buildJournalTools(
    service: MemoryImageService,
    assistant: Assistant,
    callerConversationId: String?,
    modelCanSeeImages: Boolean,
    conversationRepository: ConversationRepository?,
    context: Context?,
    healthDbPath: String,
    dietRepository: DietRepository?,
    json: Json,
    chatImageAssetService: ChatImageAssetService? = null,
): List<Tool> {
    fun text(value: JsonElement) = listOf(UIMessagePart.Text(json.encodeToString(JsonElement.serializer(), value)))
    fun date(params: JsonElement): String {
        val value = params.jsonObject["date"]?.jsonPrimitive?.contentOrNull.orEmpty()
        require(runCatching { LocalDate.parse(value) }.isSuccess) { "date must be a valid YYYY-MM-DD" }
        return value
    }
    fun schema(description: String) = InputSchema.Obj(
        properties = buildJsonObject {
            put("date", buildJsonObject { put("type", "string"); put("description", description) })
        },
        required = listOf("date"),
    )

    val readDayTool = Tool(
        name = "journal_read_day",
        description = "读取指定日期的台历日记内容（标题、正文、当日摘录与天气）。只读工具，不会修改日记。",
        parameters = { schema("完整日期 YYYY-MM-DD") },
        execute = { params ->
            val day = date(params)
            text(buildJsonObject {
                put("date", day)
                put("day", service.getDocument("day", day) ?: JsonNull)
                put("page", service.getDocument("page", day) ?: JsonNull)
                put("weather", service.getDocument("wx", day) ?: JsonNull)
            })
        },
    )

    val searchImagesTool = Tool(
        name = "journal_search_images",
        description = "按文字查找已索引的聊天图片、AI 生成图片和台历照片。普通图片索引不会自动进入上下文；本工具只搜索当前助手的聊天图片及所有助手共享的台历照片。描述是模型观察。如需把找到的图片发给用户看，请调用 send_image 并传入结果中的 image_ref 或 image_id。",
        parameters = {
            InputSchema.Obj(
                properties = buildJsonObject {
                    put("query", buildJsonObject { put("type", "string"); put("description", "图片主题、可读文字或场景关键词") })
                    put("limit", buildJsonObject { put("type", "integer"); put("description", "结果数，1 到 10") })
                },
                required = listOf("query"),
            )
        },
        execute = { params ->
            val query = params.jsonObject["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val limit = params.jsonObject["limit"]?.jsonPrimitive?.intOrNull?.coerceIn(1, 10) ?: 5
            if (query.isBlank()) {
                text(buildJsonObject { put("success", false); put("error", "query is required") })
            } else {
                val hits = service.search(query, assistant, limit)
                val response = buildJsonObject {
                    put("query", query)
                    put("results", buildJsonArray {
                        hits.forEach { hit ->
                            val imageRef = callerConversationId?.takeIf { it.isNotBlank() }?.let { convId ->
                                runCatching { chatImageAssetService?.registerMemoryImage(convId, hit.asset.id) }.getOrNull()
                            }
                            add(buildJsonObject {
                                put("image_id", hit.asset.id)
                                if (imageRef != null) put("image_ref", imageRef)
                                put("description", hit.asset.description ?: "")
                                put("recognized_text", hit.asset.recognizedText ?: "")
                                put("analysis_status", hit.asset.analysisStatus)
                                put("analysis_model", hit.asset.analysisModelName ?: hit.asset.analysisModelId ?: "")
                                put("date", hit.source.sourceDate)
                                put("source", hit.source.sourceKind.lowercase())
                                put("message_id", hit.source.messageId ?: "")
                                put("score", hit.score)
                                put("url", "https://journal.local/_blob/${hit.asset.id}")
                            })
                        }
                    })
                }
                text(response)
            }
        },
    )

    return listOf(readDayTool, searchImagesTool)
}
