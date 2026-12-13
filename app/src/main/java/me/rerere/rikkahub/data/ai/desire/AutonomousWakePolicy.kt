package me.rerere.rikkahub.data.ai.desire

import java.time.Instant
import java.time.ZonedDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private val itemReasonPrefix = Regex(
    """^(?:自主漫游融合时段事项（.*?）；|时段事项执行：[^；]+；)自主计划：""",
    RegexOption.DOT_MATCHES_ALL,
)
private val wakeDeferralPrefix = Regex("""^(?:用户发消息仅避让15分钟|工作流唤醒前后15分钟避让)；""")
private val wakeDeferralSuffix = Regex("""；(?:用户消息避让中|避开工作流唤醒前后15分钟|工作流唤醒结束后避让\d+分钟)$""")

internal fun normalizeWakePlanReason(reason: String, keepCurrentItem: Boolean = true): String {
    var remaining = reason
    val prefixes = linkedSetOf<String>()
    var seenItem = false
    while (true) {
        val deferral = wakeDeferralPrefix.find(remaining)
        if (deferral != null) {
            prefixes.add(deferral.value)
            remaining = remaining.substring(deferral.value.length)
            continue
        }
        val item = itemReasonPrefix.find(remaining) ?: break
        if (keepCurrentItem && !seenItem) prefixes.add(item.value)
        seenItem = true
        remaining = remaining.substring(item.value.length)
    }

    val suffixes = linkedSetOf<String>()
    while (true) {
        val deferral = wakeDeferralSuffix.find(remaining) ?: break
        suffixes.add(deferral.value)
        remaining = remaining.substring(0, deferral.range.first)
    }
    return prefixes.joinToString("") + remaining + suffixes.toList().asReversed().joinToString("")
}

data class ItemWindowSpec(
    val startMs: Long,
    val endMs: Long,
    val description: String = "",
)

data class WakeDecision(
    val autonomousCandidateAt: Long,
    val itemCandidateAt: Long?,
    val scheduledAt: Long,
    val source: String,
    val reason: String,
    val chosenDelayMinutes: Int,
    val adjustmentReason: String,
)

object AutonomousWakePolicy {
    const val MIN_DELAY_MINUTES = 15
    const val MAX_DELAY_MINUTES = 24 * 60
    private const val MINUTE_MS = 60_000L
    const val COOLDOWN_MINUTES = 30
    private const val COOLDOWN_MS = COOLDOWN_MINUTES * MINUTE_MS

    fun defaultWakeReference(now: ZonedDateTime, defaultDelayMinutes: Int): ZonedDateTime =
        now.plusMinutes(defaultDelayMinutes.coerceIn(MIN_DELAY_MINUTES, MAX_DELAY_MINUTES).toLong())

    fun decide(
        endedAt: Long,
        defaultDelayMinutes: Int,
        suggestedDelayMinutes: Int?,
        suggestedReason: String?,
        itemDueAt: List<Long>,
        suggestionAdjustmentReason: String? = null,
        itemWindows: List<ItemWindowSpec> = emptyList(),
        exactAutonomousAt: Long? = null,
        autonomousSource: String = "autonomous",
    ): WakeDecision {
        val rawDelay = suggestedDelayMinutes ?: defaultDelayMinutes
        val chosenDelay = rawDelay.coerceIn(MIN_DELAY_MINUTES, MAX_DELAY_MINUTES)
        val boundaryAdjustment = if (exactAutonomousAt == null && rawDelay != chosenDelay) {
            "建议为${rawDelay}分钟，已限制为${chosenDelay}分钟（允许范围${MIN_DELAY_MINUTES}分钟至24小时）"
        } else ""
        val adjustment = listOf(suggestionAdjustmentReason, boundaryAdjustment)
            .filterNotNull().filter { it.isNotBlank() }.joinToString("；")

        var autonomousAt = exactAutonomousAt ?: (endedAt + chosenDelay * MINUTE_MS)

        // 处理时段区间事项融合（原则 1：顺水推舟；原则 3：30分钟防打架阈值）
        val futureWindows = itemWindows.filter { it.endMs > endedAt }.sortedBy { it.startMs }
        val coalescedWindow = futureWindows.firstOrNull { window ->
            (autonomousAt in window.startMs..window.endMs) ||
                (autonomousAt < window.startMs && window.startMs - autonomousAt <= COOLDOWN_MS) ||
                (autonomousAt > window.endMs && autonomousAt - window.endMs <= COOLDOWN_MS)
        }

        val piggybacked = coalescedWindow != null
        if (coalescedWindow != null && autonomousAt < coalescedWindow.startMs) {
            // 距离区间起点不足 30 分钟，顺延至区间起点直接进入区间合流
            autonomousAt = coalescedWindow.startMs
        }

        val coalescedWindowRange = coalescedWindow?.let { (it.startMs - COOLDOWN_MS)..(it.endMs + COOLDOWN_MS) }
        val effectiveItemDueAt = if (coalescedWindowRange != null) {
            itemDueAt.filter { it > endedAt && it !in coalescedWindowRange }
        } else {
            itemDueAt.filter { it > endedAt }
        }

        val windowDueCandidates = futureWindows.filter { it != coalescedWindow }.mapNotNull { window ->
            if (effectiveItemDueAt.any { it in window.startMs..window.endMs }) {
                null
            } else {
                val earliestMs = maxOf(endedAt + 60_000L, window.startMs)
                val earliestMin = ((earliestMs + MINUTE_MS - 1) / MINUTE_MS) * MINUTE_MS
                val endMin = (window.endMs / MINUTE_MS) * MINUTE_MS
                if (earliestMin > endMin) null
                else {
                    val diffMin = (endMin - earliestMin) / MINUTE_MS
                    val sampled = if (diffMin <= 0) earliestMin else earliestMin + (0..diffMin).random() * MINUTE_MS
                    if (kotlin.math.abs(sampled - autonomousAt) < COOLDOWN_MS) {
                        if (sampled < autonomousAt && autonomousAt - COOLDOWN_MS >= earliestMin) {
                            autonomousAt - COOLDOWN_MS
                        } else if (sampled > autonomousAt && autonomousAt + COOLDOWN_MS <= endMin) {
                            autonomousAt + COOLDOWN_MS
                        } else sampled
                    } else sampled
                }
            }
        }

        val allItemCandidates = effectiveItemDueAt + windowDueCandidates
        val nextItemAt = if (piggybacked && windowDueCandidates.isEmpty() && (effectiveItemDueAt.minOrNull() ?: Long.MAX_VALUE) >= autonomousAt) {
            null
        } else {
            allItemCandidates.minOrNull()
        }

        val scheduledAt = minOf(autonomousAt, nextItemAt ?: Long.MAX_VALUE)
        val source = if (nextItemAt != null && nextItemAt < autonomousAt) "item" else autonomousSource
        val baseReason = normalizeWakePlanReason(suggestedReason.orEmpty(), keepCurrentItem = false)
            .ifBlank { "默认等待${chosenDelay}分钟" }
        val reason = when {
            source == "item" -> "时段事项执行：${Instant.ofEpochMilli(nextItemAt!!)}；自主计划：$baseReason"
            coalescedWindow != null -> "自主漫游融合时段事项（${coalescedWindow.description.ifBlank { "顺水推舟" }}）；自主计划：$baseReason"
            else -> baseReason
        }
        return WakeDecision(autonomousAt, nextItemAt, scheduledAt, source, reason, chosenDelay, adjustment)
    }
}

data class AutonomousWakeScheduleItem(
    val content: String,
    val recurrenceType: String = "none",
    val recurrenceTime: String? = null,
    val recurrenceDayOfWeek: Int? = null,
)

data class AutonomousWakeResult(
    val nextStep: String = "",
    val nextWakeDelayMinutes: Int? = null,
    val nextWakeReason: String? = null,
    val wakeDelayAdjustmentReason: String? = null,
    val formatValid: Boolean = true,
    val scheduleItem: AutonomousWakeScheduleItem? = null,
)

object AutonomousWakeResultParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(raw: String): AutonomousWakeResult {
        val jsonStart = raw.indexOf('{')
        val jsonEnd = raw.lastIndexOf('}')
        val jsonText = if (jsonStart >= 0 && jsonEnd > jsonStart) {
            raw.substring(jsonStart, jsonEnd + 1)
        } else ""
        val parsed = runCatching { json.parseToJsonElement(jsonText).jsonObject }.getOrNull()
        fun text(name: String): String? {
            val value = parsed?.get(name) ?: return null
            return if (value is JsonPrimitive) value.contentOrNull else value.toString()
        }
        val rawDelay = parsed?.get("next_wake_delay_minutes")
        val parsedDelay = runCatching { rawDelay?.jsonPrimitive?.intOrNull }.getOrNull()
        val textFields = listOf("next_step", "next_wake_reason")
        val formatValid = parsed != null &&
            textFields.all { name -> parsed[name]?.let { (it as? JsonPrimitive)?.isString == true } ?: true } &&
            (rawDelay == null || rawDelay.toString() == "null" || parsedDelay != null)
        val reasonText = text("next_wake_reason")?.trim()?.takeIf { it.isNotBlank() }
        val hasDelay = parsedDelay != null

        val effectiveDelay = if (formatValid && hasDelay) {
            if (reasonText != null) {
                parsedDelay
            } else {
                null
            }
        } else null

        val delayAdjustment = when {
            !formatValid -> "自主输出为空、JSON无效或字段类型不符；已保留原文，使用默认等待时间"
            hasDelay && reasonText == null ->
                "建议了自定义间隔（${parsedDelay}分钟）但未提供理由 next_wake_reason，已忽略并恢复系统默认间隔"
            else -> null
        }
        val scheduleItemObj = parsed?.get("schedule_item")?.let { elem ->
            runCatching { elem.jsonObject }.getOrNull()
        }
        val scheduleItem = if (formatValid && scheduleItemObj != null) {
            val content = (scheduleItemObj["content"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (content.isNotBlank()) {
                val recurrenceType = (scheduleItemObj["recurrence_type"] as? JsonPrimitive)?.contentOrNull?.trim() ?: "none"
                val recurrenceTime = (scheduleItemObj["recurrence_time"] as? JsonPrimitive)?.contentOrNull?.trim()
                val recurrenceDayOfWeek = (scheduleItemObj["recurrence_day_of_week"] as? JsonPrimitive)?.let {
                    it.intOrNull ?: it.contentOrNull?.toIntOrNull()
                }
                AutonomousWakeScheduleItem(
                    content = content,
                    recurrenceType = recurrenceType,
                    recurrenceTime = recurrenceTime,
                    recurrenceDayOfWeek = recurrenceDayOfWeek,
                )
            } else null
        } else null
        return AutonomousWakeResult(
            nextStep = if (formatValid) text("next_step").orEmpty() else "",
            nextWakeDelayMinutes = effectiveDelay,
            nextWakeReason = if (effectiveDelay != null) reasonText else null,
            wakeDelayAdjustmentReason = delayAdjustment,
            formatValid = formatValid,
            scheduleItem = scheduleItem,
        )
    }
}
