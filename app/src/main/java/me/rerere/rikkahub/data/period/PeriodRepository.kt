package me.rerere.rikkahub.data.period

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import java.time.LocalDate

class PeriodRepository(private val images: MemoryImageService, private val context: Context) {
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val state = MutableStateFlow<PeriodData?>(null)
    val data = state.asStateFlow()

    suspend fun load(): PeriodData = mutex.withLock { readLocked() }
    private suspend fun readLocked(): PeriodData {
        state.value?.let { return it }
        val stored = images.getDocument("period_tracker", "data")
        val value = if (stored == null) PeriodData() else json.decodeFromJsonElement<PeriodData>(stored)
        state.value = value
        return value
    }

    suspend fun update(change: (PeriodData) -> PeriodData): PeriodData {
        val updated = mutex.withLock {
            val next = change(readLocked())
            validate(next)
            images.setDocument("period_tracker", "data", json.encodeToJsonElement(next))
            state.value = next
            next
        }
        PeriodReminder.schedule(context, updated)
        return updated
    }

    suspend fun savePeriod(record: PeriodRecord, replaceStart: String? = null): PeriodData = update { data ->
        val start = LocalDate.parse(record.start)
        require(start <= LocalDate.now()) { "开始日期不能晚于今天" }
        record.end?.let { require(LocalDate.parse(it) >= start && LocalDate.parse(it) <= LocalDate.now()) { "结束日期无效" } }
        val existing = data.periods.firstOrNull { it.start == record.start }
        require(replaceStart != null || existing == null || existing == record) { "该日期已有经期记录，请编辑已有记录" }
        require(replaceStart == null || data.periods.any { it.start == replaceStart }) { "原经期记录已变化，请重新打开" }
        require(replaceStart == null || replaceStart == record.start || existing == null) { "该日期已有经期记录" }
        val remaining = data.periods.filterNot { it.start == (replaceStart ?: record.start) || it.start == record.start }
        require(remaining.none { other ->
            val otherStart = LocalDate.parse(other.start)
            val otherEnd = other.end?.let(LocalDate::parse) ?: otherStart
            val end = record.end?.let(LocalDate::parse) ?: start
            start <= otherEnd && otherStart <= end
        }) { "经期与已有记录重叠，请修改已有记录" }
        data.copy(periods = (remaining + record).sortedBy { it.start })
    }

    suspend fun saveDay(day: PeriodDay): PeriodData = update { data ->
        require(LocalDate.parse(day.date) <= LocalDate.now()) { "身体状况日期不能晚于今天" }
        data.copy(days = (data.days.filterNot { it.date == day.date } + day).sortedBy { it.date })
    }

    suspend fun summary(): String {
        val data = load()
        if (!data.settings.initialized || !data.settings.summaryEnabled) return ""
        val p = PeriodCalculator.predict(data)
        return buildString {
            append("## 生理周期（预测仅供参考）\n")
            p.currentStart?.let { append("最近实际开始：$it。") }
            p.currentEnd?.let { append("实际结束：$it。") }
            p.nextStart?.let { append("预计下次开始：$it。") }
            if (p.overdue) append("预计日期已过，尚未记录新的开始。")
            if (p.ovulationStart != null && p.ovulationEnd != null) append("预测排卵期：${p.ovulationStart}至${p.ovulationEnd}。")
            p.ovulationDay?.let { append("估算排卵日：$it。") }
        }
    }

    private fun validate(data: PeriodData) {
        val s = data.settings
        require(s.cycleLength in 15..120 && s.periodLength in 1..30 && s.periodLength < s.cycleLength) { "请检查经期和周期长度" }
        require(s.reminderDays in 0..14 && s.reminderHour in 0..23 && s.reminderMinute in 0..59) { "提醒时间无效" }
        require(data.periods.map { it.start }.distinct().size == data.periods.size) { "开始日期重复" }
    }
}
