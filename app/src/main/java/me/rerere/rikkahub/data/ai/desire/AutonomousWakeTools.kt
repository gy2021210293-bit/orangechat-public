package me.rerere.rikkahub.data.ai.desire

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.ai.desire.db.AutonomousItemEntity
import kotlin.uuid.Uuid

fun buildAutonomousWakeTools(
    assistantId: String,
    repository: DesireRepository,
): List<Tool> = listOf(
    Tool(
        name = "autonomous_item_create",
        description = "创建需要跨轮次续接的事项。事项用于自然推进或在特定时段做的事，不支持设置具体时间点或准点提醒。可选 recurrence_type=none/daily/weekly；若有时段限定必须使用时段范围 recurrence_time=HH:mm-HH:mm（如 19:00-20:30），每周事项需 recurrence_day_of_week=1..7。不设时段则随日常漫游自然发生。",
        parameters = {
            schema(
                mapOf("content" to "string", "recurrence_type" to "string", "recurrence_day_of_week" to "integer", "recurrence_time" to "string"),
                listOf("content"),
            )
        },
        execute = { args ->
            val fields = args.jsonObject
            val item = repository.createAutonomousItem(
                assistantId = assistantId,
                id = Uuid.random().toString(),
                content = fields.string("content").orEmpty(),
                resumeAt = null,
                recurrenceType = fields.string("recurrence_type") ?: "none",
                recurrenceDayOfWeek = fields["recurrence_day_of_week"]?.jsonPrimitive?.intOrNull,
                recurrenceTime = fields.string("recurrence_time"),
            )
            jsonText(itemJson(item))
        },
    ),
    Tool(
        name = "autonomous_item_update",
        description = "更新同一事项的内容、进展、时段或重复规则；不要为同一事项创建新 ID。时段需使用范围 HH:mm-HH:mm（如 19:00-20:30），不支持设置具体时间点。",
        parameters = {
            schema(
                mapOf("item_id" to "string", "content" to "string", "progress" to "string", "recurrence_type" to "string", "recurrence_day_of_week" to "integer", "recurrence_time" to "string"),
                listOf("item_id"),
            )
        },
        execute = { args ->
            val fields = args.jsonObject
            val item = repository.updateAutonomousItem(
                assistantId = assistantId,
                id = fields.string("item_id").orEmpty(),
                content = fields.string("content"),
                progress = fields.string("progress"),
                resumeAt = null,
                updateResumeAt = false,
                recurrenceType = fields.string("recurrence_type"),
                recurrenceDayOfWeek = fields["recurrence_day_of_week"]?.jsonPrimitive?.intOrNull,
                recurrenceTime = fields.string("recurrence_time"),
            )
            jsonText(itemJson(item))
        },
    ),
    itemStatusTool(assistantId, repository, "autonomous_item_complete", "completed"),
    itemStatusTool(assistantId, repository, "autonomous_item_cancel", "cancelled"),
)

private fun itemStatusTool(assistantId: String, repository: DesireRepository, toolName: String, status: String) = Tool(
    name = toolName,
    description = "将指定活动事项标记为${if (status == "completed") "完成" else "取消"}。",
    parameters = { schema(mapOf("item_id" to "string"), listOf("item_id")) },
    execute = { args ->
        val itemId = args.jsonObject.string("item_id").orEmpty()
        repository.setAutonomousItemStatus(assistantId, itemId, status)
        jsonText(buildJsonObject {
            put("success", true)
            put("item_id", itemId)
            put("status", status)
        })
    },
)

private fun schema(properties: Map<String, String>, required: List<String>) = InputSchema.Obj(
    properties = buildJsonObject {
        properties.forEach { (name, type) ->
            put(name, buildJsonObject {
                put("type", type)
                put("description", name)
            })
        }
    },
    required = required,
)

private fun JsonElement.string(name: String) = this.jsonObject[name]?.jsonPrimitive?.contentOrNull

private fun itemJson(item: AutonomousItemEntity) = buildJsonObject {
    put("id", item.id)
    put("content", item.content)
    put("progress", item.progress)
    put("status", item.status)
    item.resumeAt?.let { put("resume_at", it) }
    put("recurrence_type", item.recurrenceType)
    item.recurrenceDayOfWeek?.let { put("recurrence_day_of_week", it) }
    item.recurrenceTime?.let { put("recurrence_time", it) }
}

private fun jsonText(json: kotlinx.serialization.json.JsonElement) = listOf(UIMessagePart.Text(json.toString()))
