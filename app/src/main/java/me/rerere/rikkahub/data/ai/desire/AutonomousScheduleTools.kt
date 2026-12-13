package me.rerere.rikkahub.data.ai.desire

import java.time.ZonedDateTime
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart

object AutonomousScheduleTools {
    const val SCHEDULE_TOOL_NAME = "schedule_next_wake"
    const val THOUGHT_TOOL_NAME = "update_next_thought"

    fun build(assistantId: String, repository: DesireRepository, scheduler: AutonomousWakeScheduler): List<Tool> = listOf(
        Tool(
            name = SCHEDULE_TOOL_NAME,
            description = "调整当前助手的下一次自主唤醒目标时间，仅在确有明确必要时调用。本次调整只作用于下一次计划，不修改常态间隔。",
            parameters = {
                InputSchema.Obj(properties = buildJsonObject {
                    put("wake_time", buildJsonObject { put("type", "string"); put("description", "设备本地时刻，格式 HH:mm；距现在15至180分钟，或至少7小时且不足24小时") })
                    put("reason", buildJsonObject { put("type", "string"); put("description", "调整时间的具体理由") })
                }, required = listOf("wake_time", "reason"))
            },
            execute = { args ->
                val fields = args.jsonObject
                require(fields["wake_time"]?.jsonPrimitive?.isString == true) { "wake_time 必须是字符串" }
                require(fields["reason"]?.jsonPrimitive?.isString == true) { "reason 必须是字符串" }
                val time = requireNotNull(fields["wake_time"]?.jsonPrimitive?.contentOrNull) { "缺少 wake_time" }
                val reason = fields["reason"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                require(reason.isNotEmpty()) { "请提供调整理由" }
                val callId = fields["_tool_call_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val output = scheduler.executeWakeToolOnce(assistantId, callId) {
                    val target = runCatching { resolveWakeTimeTarget(time, ZonedDateTime.now()).toInstant().toEpochMilli() }
                        .getOrElse { error ->
                            return@executeWakeToolOnce buildJsonObject { put("success", false); put("reason", error.message.orEmpty()) }.toString()
                        }
                    val plan = scheduler.schedule(
                        assistantId = assistantId,
                        autonomousCandidateAt = target,
                        reason = reason,
                        sourceOverride = "ai_schedule",
                    )
                    if (plan == null) {
                        buildJsonObject { put("success", false); put("reason", "自主唤醒未开启") }.toString()
                    } else {
                        buildJsonObject {
                            put("success", true)
                            put("status", "plan_saved_scheduling_requested")
                            put("target_epoch_ms", target)
                            put("scheduled_epoch_ms", plan.scheduledAt)
                            val zone = java.time.ZoneId.systemDefault()
                            val format = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                            put("target_local_time", java.time.Instant.ofEpochMilli(target).atZone(zone).format(format))
                            put("scheduled_local_time", java.time.Instant.ofEpochMilli(plan.scheduledAt).atZone(zone).format(format))
                            put("reason", plan.reason)
                        }.toString()
                    }
                }
                listOf(UIMessagePart.Text(output))
            },
        ),
        Tool(
            name = THOUGHT_TOOL_NAME,
            description = "记录、更新或清空当前助手的接续念头。传入空字符串即可清空。",
            parameters = {
                InputSchema.Obj(properties = buildJsonObject {
                    put("thought", buildJsonObject { put("type", "string"); put("description", "完整的念头内容；空字符串表示清空") })
                }, required = listOf("thought"))
            },
            execute = { args ->
                val fields = args.jsonObject
                require(fields["thought"]?.jsonPrimitive?.isString == true) { "thought 必须是字符串" }
                val thought = requireNotNull(fields["thought"]?.jsonPrimitive?.contentOrNull) { "缺少 thought" }
                val callId = fields["_tool_call_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val output = scheduler.executeWakeToolOnce(assistantId, callId) {
                    repository.setAutonomousThought(assistantId, thought)
                    buildJsonObject { put("success", true); put("thought", thought) }.toString()
                }
                listOf(UIMessagePart.Text(output))
            },
        ),
    )
}
