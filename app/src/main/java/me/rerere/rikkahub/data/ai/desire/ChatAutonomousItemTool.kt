package me.rerere.rikkahub.data.ai.desire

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

fun buildChatAutonomousItemTool(
    assistantId: String,
    repository: DesireRepository,
    scheduler: AutonomousWakeScheduler? = null,
) = Tool(
    name = "autonomous_item_manage",
    description = "管理当前助手的自主唤醒事项。先用 list 查看活动事项及 item_id；create 新增，update 修改，complete 完成，delete 取消事项。普通聊天根据当前对话需要使用，自主唤醒可根据本轮活动自行使用。delete 是取消记录，不会抹除历史。事项不支持具体时间点或准点提醒，仅可选周期 recurrence_type=none/daily/weekly 与时段范围 recurrence_time=HH:mm-HH:mm（如 19:00-20:30），每周事项需 recurrence_day_of_week=1..7；无时段则随正常漫游自然推进。",
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                listOf(
                    "action", "item_id", "content", "progress",
                    "recurrence_type", "recurrence_time",
                ).forEach { name ->
                    put(name, buildJsonObject { put("type", "string") })
                }
                put("recurrence_day_of_week", buildJsonObject { put("type", "integer") })
            },
            required = listOf("action"),
        )
    },
    execute = { args ->
        val fields = args.jsonObject
        fun string(name: String) = fields[name]?.jsonPrimitive?.contentOrNull
        val result = when (string("action")) {
            "list" -> buildJsonObject {
                put("items", kotlinx.serialization.json.JsonArray(repository.listAutonomousItems(assistantId).map(::itemJson)))
            }
            "create" -> {
                val recurrenceType = string("recurrence_type") ?: "none"
                val recurrenceDayOfWeek = fields["recurrence_day_of_week"]?.jsonPrimitive?.intOrNull
                val recurrenceTime = string("recurrence_time")
                val (item, alreadyExists) = repository.createChatAutonomousItem(
                    assistantId = assistantId,
                    content = string("content").orEmpty(),
                    resumeAt = null,
                    recurrenceType = recurrenceType,
                    recurrenceDayOfWeek = recurrenceDayOfWeek,
                    recurrenceTime = recurrenceTime,
                )
                buildJsonObject {
                    put("item", itemJson(item))
                    put("already_exists", alreadyExists)
                }
            }
            "update" -> {
                val item = repository.updateAutonomousItem(
                    assistantId = assistantId,
                    id = requireNotNull(string("item_id")) { "缺少 item_id" },
                    content = string("content"),
                    progress = string("progress"),
                    resumeAt = null,
                    updateResumeAt = false,
                    recurrenceType = string("recurrence_type"),
                    recurrenceDayOfWeek = fields["recurrence_day_of_week"]?.jsonPrimitive?.intOrNull,
                    recurrenceTime = string("recurrence_time"),
                )
                itemJson(item)
            }
            "complete", "delete" -> {
                val itemId = requireNotNull(string("item_id")) { "缺少 item_id" }
                val status = if (string("action") == "complete") "completed" else "cancelled"
                repository.setAutonomousItemStatus(assistantId, itemId, status)
                buildJsonObject { put("item_id", itemId); put("status", status) }
            }
            else -> error("action 必须为 list、create、update、complete 或 delete")
        }
        if (string("action") != "list") {
            scheduler?.schedule(assistantId, reason = "聊天事项更新后重新计算自主唤醒计划", preserveExistingPlan = true)
        }
        listOf(UIMessagePart.Text(result.toString()))
    },
)

private fun itemJson(item: AutonomousItemEntity) = buildJsonObject {
    put("item_id", item.id)
    put("content", item.content)
    put("progress", item.progress)
    put("status", item.status)
    item.resumeAt?.let { put("resume_at", it) }
    put("recurrence_type", item.recurrenceType)
    item.recurrenceDayOfWeek?.let { put("recurrence_day_of_week", it) }
    item.recurrenceTime?.let { put("recurrence_time", it) }
}
