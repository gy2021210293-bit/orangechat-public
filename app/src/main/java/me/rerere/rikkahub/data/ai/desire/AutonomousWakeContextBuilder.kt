package me.rerere.rikkahub.data.ai.desire

import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import me.rerere.rikkahub.data.ai.desire.db.AutonomousWakePlanEntity
import me.rerere.rikkahub.data.model.Assistant

object AutonomousWakeContextBuilder {
    fun buildWakePreamble(reason: String, companionContext: String, thoughtMarker: String): String = buildString {
        appendLine("本轮实际唤醒原因：$reason")
        if (companionContext.isNotBlank()) appendLine(companionContext)
        appendLine(thoughtMarker)
    }

    fun buildMindAndThoughtContext(feelings: String, thought: String, isAutonomousWake: Boolean): String =
        buildString {
            if (feelings.isNotBlank()) appendLine(feelings)
            if (thought.isNotBlank()) {
                if (isAutonomousWake) {
                    appendLine("【灵感拾遗】（上轮曾闪过的一个想法，仅供参考，随时可以彻底放下它，优先从 5 个新方向自由探索）：$thought")
                } else {
                    appendLine("[当前念头]\n$thought")
                }
            }
        }.trim()

    fun buildTimeReferenceContext(
        assistant: Assistant,
        userName: String,
        wakePlan: AutonomousWakePlanEntity?,
        now: ZonedDateTime = ZonedDateTime.now(),
        isExecutingWake: Boolean,
    ): String = buildString {
        val full = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        val short = DateTimeFormatter.ofPattern("MM-dd HH:mm")
        appendLine("[自主唤醒时间参考]")
        if (!isExecutingWake) appendLine("本轮正在回应${userName.trim().ifEmpty { "你" }}主动发来的消息。以下为后台自主唤醒排期参考。")
        appendLine("当前时间：${now.format(full)}（${now.zone.id}）")
        val minutes = assistant.autonomousWakeIntervalMinutes ?: assistant.autonomousWakeIntervalHours.coerceIn(1, 24) * 60
        val name = userName.trim().ifEmpty { "你" }
        appendLine("${name}设定的常态间隔：${minutes}分钟")
        if (!assistant.autonomousWakeEnabled) {
            append("自主唤醒已关闭。")
            return@buildString
        }
        // 计划状态只描述后台任务；本轮身份由调用入口决定。
        val backgroundRunning = wakePlan?.runningVersion != null || wakePlan?.status == "running"
        if (isExecutingWake) appendLine("本次正在执行自主唤醒。")
        else if (backgroundRunning) appendLine("后台自主唤醒任务仍处于运行状态。")
        val hasNextPlan = wakePlan != null && wakePlan.status == "scheduled" &&
            (wakePlan.runningVersion == null ||
                (wakePlan.version != wakePlan.runningVersion && wakePlan.source != "user_defer"))
        if (!hasNextPlan) {
            append(when {
                isExecutingWake -> "结束时若仍无新计划，将按常态间隔安排下一次。"
                backgroundRunning -> "后台任务结束后将更新下次唤醒计划。"
                else -> "下次唤醒尚未排定。"
            })
            return@buildString
        }
        val plan = requireNotNull(wakePlan)
        val scheduled = Instant.ofEpochMilli(plan.scheduledAt).atZone(now.zone)
        if (plan.scheduledAt <= now.toInstant().toEpochMilli()) {
            appendLine("下次唤醒：${scheduled.format(short)}，已到期，尚未执行。")
        } else {
            val remaining = (plan.scheduledAt - now.toInstant().toEpochMilli() + 59_999L) / 60_000L
            appendLine("下次唤醒：${scheduled.format(short)}，约${remaining}分钟后")
        }
        val originalScheduledAt = minOf(plan.autonomousCandidateAt, plan.itemCandidateAt ?: Long.MAX_VALUE)
        val userDeferred = plan.userNotBeforeAt == plan.scheduledAt && plan.scheduledAt > originalScheduledAt
        val requested = plan.requestedAutonomousAt
        if (requested != null && requested != plan.scheduledAt && plan.reason.isNotBlank()) {
            val reason = plan.reason
                .replace("用户发消息仅避让15分钟", "${name}发消息仅避让15分钟")
                .replace("用户消息避让中", "${name}的消息避让中")
                .replace("用户默认间隔", "${name}设定的常态间隔")
                .replace("用户开启自主唤醒", "${name}开启自主唤醒")
            append("原定目标：${Instant.ofEpochMilli(requested).atZone(now.zone).format(short)}；调整原因：$reason")
        } else if (requested == null && userDeferred) {
            append("原定目标：${Instant.ofEpochMilli(originalScheduledAt).atZone(now.zone).format(short)}；调整原因：${name}发消息仅避让15分钟")
        }
    }.trim()
}
