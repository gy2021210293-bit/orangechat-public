package me.rerere.rikkahub.data.period

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

@Serializable
data class PeriodSettings(
    val initialized: Boolean = false,
    val cycleLength: Int = 28,
    val periodLength: Int = 6,
    val automatic: Boolean = true,
    val reminderEnabled: Boolean = false,
    val reminderDays: Int = 3,
    val reminderHour: Int = 14,
    val reminderMinute: Int = 0,
    val summaryEnabled: Boolean = false,
)

@Serializable
data class PeriodRecord(val start: String, val end: String? = null, val excludePrevious: Boolean = false)

@Serializable
data class PeriodDay(
    val date: String,
    val flow: String = "",
    val pain: String = "",
    val symptoms: String = "",
    val mood: String = "",
    val note: String = "",
    val sexualActivity: List<String> = emptyList(),
    val bodySymptoms: List<String> = emptyList(),
    val discharge: List<String> = emptyList(),
)

object PeriodDayChoices {
    val sexualActivity = listOf("无", "保护性行为", "无保护性行为", "自慰")
    val general = listOf("一切正常", "抽筋", "疲劳", "浮肿")
    val head = listOf("头痛", "呕吐", "失眠", "眩晕")
    val abdomen = listOf("腹部胀痛", "腹部绞痛", "腹泻", "小腹坠痛")
    val other = listOf("乳房胀痛", "腰背酸痛", "潮热", "点滴出血")
    val bodySymptoms = general + head + abdomen + other
    val discharge = listOf("干燥", "粘稠", "蛋清状", "水状", "乳液状")

    fun toggle(selected: List<String>, choice: String, exclusive: String? = null): List<String> {
        if (choice in selected) return selected - choice
        if (choice == exclusive) return listOf(choice)
        return selected.filterNot { it == exclusive } + choice
    }

    fun merge(selected: List<String>, added: List<String>, exclusive: String? = null): List<String> {
        require(exclusive == null || exclusive !in added || added.distinct().size == 1) { "选项相互冲突" }
        if (exclusive != null && exclusive in added) return listOf(exclusive)
        return (selected.filterNot { exclusive != null && it == exclusive && added.isNotEmpty() } + added).distinct()
    }

    fun edit(selected: List<String>, values: List<String>, operation: String, exclusive: String? = null): List<String> =
        when (operation) {
            "add" -> merge(selected, values, exclusive)
            "replace" -> merge(emptyList(), values, exclusive)
            "remove" -> selected.filterNot { it in values }
            else -> throw IllegalArgumentException("不支持的选项操作")
        }
}

@Serializable
data class PeriodData(
    val settings: PeriodSettings = PeriodSettings(),
    val periods: List<PeriodRecord> = emptyList(),
    val days: List<PeriodDay> = emptyList(),
)

data class OvulationWindow(
    val start: LocalDate,
    val end: LocalDate,
    val day: LocalDate?,
)

data class PeriodPrediction(
    val nextStart: LocalDate?, val nextEnd: LocalDate?,
    val ovulationStart: LocalDate?, val ovulationEnd: LocalDate?, val ovulationDay: LocalDate?,
    val overdue: Boolean, val currentStart: LocalDate?, val currentEnd: LocalDate?,
    val cycleLength: Int, val periodLength: Int,
    val historicalOvulations: List<OvulationWindow> = emptyList(),
)

object PeriodCalculator {
    private fun median(values: List<Int>): Int {
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else ((sorted[middle - 1] + sorted[middle]) / 2.0).roundToInt()
    }

    private fun buildOvulationWindow(
        cycleStart: LocalDate,
        periodEnd: LocalDate?,
        nextStart: LocalDate,
    ): OvulationWindow? {
        val estimatedDay = nextStart.minusDays(14)
        val rawStart = estimatedDay.minusDays(5)
        val rawEnd = estimatedDay.plusDays(1)
        val minStart = periodEnd?.plusDays(1) ?: cycleStart
        val windowStart = maxOf(rawStart, minStart, cycleStart)
        if (windowStart > rawEnd) return null
        val markedDay = estimatedDay.takeIf { it >= windowStart && it <= rawEnd }
        return OvulationWindow(windowStart, rawEnd, markedDay)
    }

    fun predict(data: PeriodData, today: LocalDate = LocalDate.now()): PeriodPrediction {
        val settings = data.settings
        val records = data.periods.filter { runCatching { LocalDate.parse(it.start) }.isSuccess }
            .sortedBy { it.start }.filter { LocalDate.parse(it.start) <= today }
        val observedIntervals = records.zipWithNext()
        val lengths = observedIntervals.mapNotNull { (a, b) ->
            val days = ChronoUnit.DAYS.between(LocalDate.parse(a.start), LocalDate.parse(b.start)).toInt()
            days.takeIf { !b.excludePrevious && it > 0 }
        }.takeLast(6)
        val durations = records.mapNotNull { record ->
            val end = record.end?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@mapNotNull null
            val count = ChronoUnit.DAYS.between(LocalDate.parse(record.start), end).toInt() + 1
            count.takeIf { it > 0 }
        }.takeLast(6)
        val cycle = if (settings.automatic && lengths.size >= 3) median(lengths) else settings.cycleLength
        val duration = if (settings.automatic && durations.size >= 3) median(durations) else settings.periodLength
        val latest = records.lastOrNull()
        val start = latest?.start?.let(LocalDate::parse)
        val actualEnd = latest?.end?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val next = start?.plusDays(cycle.toLong())
        val effectiveCurrentEnd = start?.let { actualEnd ?: it.plusDays((duration - 1).toLong()) }
        val currentWindow = if (start != null && next != null) {
            buildOvulationWindow(start, effectiveCurrentEnd, next)
        } else {
            null
        }
        val historicalOvulations = observedIntervals.mapNotNull { (a, b) ->
            if (b.excludePrevious) return@mapNotNull null
            val aStart = LocalDate.parse(a.start)
            val bStart = LocalDate.parse(b.start)
            val days = ChronoUnit.DAYS.between(aStart, bStart).toInt()
            if (days <= 14 || days > 120) return@mapNotNull null
            val aEnd = a.end?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: aStart
            buildOvulationWindow(aStart, aEnd, bStart)
        }
        return PeriodPrediction(
            nextStart = next,
            nextEnd = next?.plusDays((duration - 1).toLong()),
            ovulationStart = currentWindow?.start,
            ovulationEnd = currentWindow?.end,
            ovulationDay = currentWindow?.day,
            overdue = next != null && today > next,
            currentStart = start,
            currentEnd = actualEnd,
            cycleLength = cycle,
            periodLength = duration,
            historicalOvulations = historicalOvulations,
        )
    }
}
