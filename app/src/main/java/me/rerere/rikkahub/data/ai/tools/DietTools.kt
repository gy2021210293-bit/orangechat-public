/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.tools

import kotlinx.serialization.json.*
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.MessageRole
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.diet.DietRepository
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.data.model.Assistant
import java.time.LocalDate

fun buildDietTools(
    repository: DietRepository,
    imageService: MemoryImageService,
    assistant: Assistant,
    healthDbPath: String,
    conversationId: String?,
    recentMessages: List<UIMessage>,
): List<Tool> {
    fun text(value: JsonElement) = listOf(UIMessagePart.Text(value.toString()))
    fun schema(properties: JsonObject, required: List<String> = emptyList()) = InputSchema.Obj(properties, required)

    val record = Tool(
        name = "record_diet",
        description = "记录一餐到本地食记。按用户提供内容填写营养值；估算须标明。保存后返回当日累计与目标进度。个人资料和目标只在食记页面设置。",
        parameters = {
            schema(buildJsonObject {
                putJsonObject("meal_type") {
                    put("type", "string"); put("enum", buildJsonArray {
                        listOf("breakfast", "lunch", "dinner", "snack").forEach { add(JsonPrimitive(it)) }
                    }); put("description", "早餐、午餐、晚餐或加餐")
                }
                putJsonObject("food_name") { put("type", "string"); put("description", "餐食名称") }
                putJsonObject("food_items") {
                    put("type", "array")
                    put("description", "可选分项，含名称和估算份量")
                    putJsonObject("items") {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("name") { put("type", "string"); put("description", "食物名称") }
                            putJsonObject("amount") { put("type", "string"); put("description", "估算份量，如 150 g") }
                        }
                        putJsonArray("required") { add(JsonPrimitive("name")) }
                    }
                }
                listOf("calories", "protein", "carbs", "fat", "fiber").forEach { field ->
                    putJsonObject(field) { put("type", "number"); put("description", if (field == "calories") "热量，kcal" else "$field，g") }
                }
                putJsonObject("date") { put("type", "string"); put("description", "日期 YYYY-MM-DD；默认今天") }
                putJsonObject("restaurant") { put("type", "string"); put("description", "可选餐馆或地点") }
                putJsonObject("rating") {
                    put("type", "integer"); put("minimum", 1); put("maximum", 5)
                    put("description", "可选口味评分，1 到 5")
                }
                putJsonObject("note") { put("type", "string"); put("description", "可选备注") }
                putJsonObject("image_ids") {
                    put("type", "array"); put("items", buildJsonObject { put("type", "string") })
                    put("description", "仅传用户明确选用且当前助手可访问的图片 ID")
                }
            }, listOf("meal_type", "food_name", "calories", "protein", "carbs", "fat"))
        },
        execute = { args ->
            val p = args.jsonObject
            val pageRequestId = recentMessages.lastOrNull { it.role == MessageRole.USER }
                ?.parts?.filterIsInstance<UIMessagePart.Text>()
                ?.firstNotNullOfOrNull { it.metadata?.get("diet_request_id")?.jsonPrimitive?.contentOrNull }
            val pageRequest = pageRequestId?.let { repository.aiRequest(it) }
            require(pageRequestId == null || pageRequest != null) { "食记请求已失效，未保存记录" }
            require(pageRequest == null ||
                (pageRequest["conversation_id"]?.jsonPrimitive?.contentOrNull == conversationId &&
                    pageRequest["assistant_id"]?.jsonPrimitive?.contentOrNull == assistant.id.toString())) {
                "食记请求不属于当前聊天，未保存记录"
            }
            val date = pageRequest?.get("date")?.jsonPrimitive?.contentOrNull ?: p["date"]?.jsonPrimitive?.contentOrNull?.takeIf {
                runCatching { LocalDate.parse(it) }.isSuccess
            } ?: LocalDate.now().toString()
            val requestedImages = ((pageRequest?.get("image_ids") ?: p["image_ids"]) as? JsonArray).orEmpty()
                .mapNotNull { it.jsonPrimitive.contentOrNull }.distinct()
            if (requestedImages.isNotEmpty()) {
                val latestUserImage = recentMessages.lastOrNull { message ->
                    message.role == MessageRole.USER && message.parts.any { it is UIMessagePart.Image }
                }
                if (conversationId != null && latestUserImage != null) {
                    imageService.indexChatMessage(
                        assistant.id.toString(),
                        conversationId,
                        latestUserImage,
                        generateEmbeddings = false,
                    )
                }
                // 重录时图片 source 可能已被 GC，主动触发分析重试以补建索引
                val existingImages = requestedImages.filter { imageService.imageFileUri(it) != null }
                if (existingImages.isNotEmpty()) {
                    imageService.processPendingImagesNow(existingImages)
                }
            }
            val availableImageIds = if (pageRequest != null) {
                // aiRequest 模式：先用 photosByIds 校验 source 可见性，
                // 降级到文件存在检查兜底刚上传尚未建立 source 的图片
                val verified = imageService.photosByIds(requestedImages, assistant.id.toString()).jsonArray
                    .mapNotNull { (it as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull }
                if (verified.size == requestedImages.size) verified
                else requestedImages.filter { imageService.imageFileUri(it) != null }
            } else {
                imageService.photosByIds(requestedImages, assistant.id.toString()).jsonArray
                    .mapNotNull { (it as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull }
            }
            val missingImageIds = requestedImages.toSet() - availableImageIds.toSet()
            require(missingImageIds.isEmpty()) {
                "餐食图片尚未建立索引或当前助手不可访问，未保存记录；请稍后重试或在食记页面重新选择图片。"
            }
            val record = buildJsonObject {
                listOf("meal_type", "food_name", "food_items", "calories", "protein", "carbs", "fat", "fiber", "restaurant", "rating", "note")
                    .forEach { key -> p[key]?.let { put(key, it) } }
                if (pageRequestId != null) put("id", pageRequestId)
                put("image_ids", buildJsonArray { availableImageIds.forEach { add(JsonPrimitive(it)) } })
            }
            val saved = repository.save(date, record)
            if (pageRequestId != null) repository.updateAiRequest(pageRequestId, "done", recordId = pageRequestId)
            val snapshot = repository.snapshot(date, healthDbPath)
            text(buildJsonObject {
                put("success", true); put("record", saved); put("summary", snapshot)
            })
        },
    )

    val read = Tool(
        name = "get_diet_records",
        description = "查询食记某日餐食、营养累计与目标进度；日期默认今天。",
        parameters = {
            schema(buildJsonObject {
                putJsonObject("date") { put("type", "string"); put("description", "日期 YYYY-MM-DD") }
            })
        },
        execute = { args ->
            val date = args.jsonObject["date"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { runCatching { LocalDate.parse(it) }.isSuccess } ?: LocalDate.now().toString()
            text(repository.snapshot(date, healthDbPath))
        },
    )

    val delete = Tool(
        name = "delete_diet_record",
        description = "按记录 ID 删除一条餐食；成功返回已删除记录，未找到时不改数据。",
        parameters = {
            schema(buildJsonObject {
                putJsonObject("record_id") { put("type", "string"); put("description", "餐食记录 ID") }
                putJsonObject("date") { put("type", "string"); put("description", "可选日期 YYYY-MM-DD") }
            }, listOf("record_id"))
        },
        execute = { args ->
            val p = args.jsonObject
            val date = p["date"]?.jsonPrimitive?.contentOrNull?.takeIf { runCatching { LocalDate.parse(it) }.isSuccess }
            val removed = repository.delete(p["record_id"]?.jsonPrimitive?.contentOrNull.orEmpty(), date)
            text(buildJsonObject {
                put("success", removed != null)
                if (removed != null) put("deleted_record", removed) else put("error", "找不到这条餐食记录")
            })
        },
    )

    val ratings = Tool(
        name = "query_food_ratings",
        description = "按关键词查询食记里的餐馆和餐食评分，或推荐高分餐食、查询低分记录。",
        parameters = {
            schema(buildJsonObject {
                putJsonObject("keyword") { put("type", "string"); put("description", "可选菜名或餐馆关键词") }
                putJsonObject("mode") {
                    put("type", "string"); put("enum", buildJsonArray {
                        listOf("recommend", "blacklist", "search").forEach { add(JsonPrimitive(it)) }
                    }); put("description", "recommend 高分推荐，blacklist 低分，search 普通搜索")
                }
                putJsonObject("min_rating") { put("type", "integer"); put("description", "可选最低评分 1 到 5") }
                putJsonObject("limit") { put("type", "integer"); put("description", "返回条数，最多 20") }
            })
        },
        execute = { args ->
            val p = args.jsonObject
            val mode = p["mode"]?.jsonPrimitive?.contentOrNull ?: "recommend"
            val minRating = p["min_rating"]?.jsonPrimitive?.intOrNull
            val rows = repository.ratings(
                p["keyword"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                mode,
                p["limit"]?.jsonPrimitive?.intOrNull ?: 6,
                minRating,
            )
            text(buildJsonObject { put("records", JsonArray(rows)) })
        },
    )
    return listOf(record, read, delete, ratings)
}

