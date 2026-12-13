/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.checkin

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Serializable
enum class HabitPeriod {
    DAY,
    WEEK,
    MONTH;

    val label: String
        get() = when (this) {
            DAY -> "每日"
            WEEK -> "每周"
            MONTH -> "每月"
        }

    val currentRangeLabel: String
        get() = when (this) {
            DAY -> "今日"
            WEEK -> "本周"
            MONTH -> "本月"
        }
}

@Serializable
enum class HabitTrackingMode {
    COUNT,
    VALUE,
}

@Serializable
enum class TodoPriority(val label: String, val sortRank: Int) {
    HIGH("高", 0),
    MEDIUM("中", 1),
    LOW("低", 2),
}

@Serializable
data class DailyHabit(
    val id: String,
    val name: String,
    val periodType: HabitPeriod = HabitPeriod.DAY,
    val trackingMode: HabitTrackingMode = HabitTrackingMode.COUNT,
    val targetValue: Double = 1.0,
    val unit: String = "次",
    val note: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class HabitCompletion(
    val id: String,
    val habitId: String,
    val date: String,
    val value: Double = 1.0,
    val checkinCount: Int = 1,
    val note: String = "",
    val createdAt: String = "",
)

@Serializable
data class DailyTodo(
    val id: String,
    val title: String,
    val dueDate: String = "",
    val priority: TodoPriority = TodoPriority.MEDIUM,
    val completed: Boolean = false,
    val completedAt: String? = null,
    val note: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class LifeEvent(
    val id: String,
    val name: String,
    val lastOccurredDate: String,
    val thresholdDays: Int = 7,
    val totalCount: Int = 1,
    val note: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class CheckinReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = 9,
    val minute: Int = 0,
)

@Serializable
data class DailyCheckinStoreData(
    val habits: List<DailyHabit> = emptyList(),
    val completions: List<HabitCompletion> = emptyList(),
    val todos: List<DailyTodo> = emptyList(),
    val lifeEvents: List<LifeEvent> = emptyList(),
    val settings: CheckinReminderSettings = CheckinReminderSettings(),
)

data class HabitProgressItem(
    val habit: DailyHabit,
    val currentValue: Double,
    val isCompleted: Boolean,
    val todayCompleted: Boolean,
) {
    val progressFraction: Float
        get() = if (habit.targetValue <= 0.0) 1f else (currentValue / habit.targetValue).toFloat().coerceIn(0f, 1f)
}

data class TodoItemView(
    val todo: DailyTodo,
    val overdueDays: Long,
) {
    val hasDueDate: Boolean get() = DailyCheckinDefaults.parseLocalDateOrNull(todo.dueDate) != null
    val isOverdue: Boolean get() = !todo.completed && hasDueDate && overdueDays > 0
    val isToday: Boolean get() = !todo.completed && hasDueDate && overdueDays == 0L
    val isUpcoming: Boolean get() = !todo.completed && (!hasDueDate || overdueDays < 0)
}

data class LifeEventView(
    val event: LifeEvent,
    val daysAgo: Long,
) {
    val isDueOrOverdue: Boolean get() = daysAgo >= event.thresholdDays.coerceAtLeast(1)
}

data class HeatmapDayCell(
    val date: LocalDate,
    val count: Int,
)

data class DailyCheckinOverview(
    val date: LocalDate,
    val streakDays: Int,
    val habits: List<HabitProgressItem>,
    val completedHabitsCount: Int,
    val overdueTodos: List<TodoItemView>,
    val todayTodos: List<TodoItemView>,
    val upcomingTodos: List<TodoItemView>,
    val todayCompletedTodos: List<DailyTodo> = emptyList(),
    val completedTodos: List<DailyTodo>,
    val lifeEvents: List<LifeEventView>,
    val heatmap28Days: List<HeatmapDayCell>,
    val settings: CheckinReminderSettings,
) {
    val activeTodoCount: Int get() = overdueTodos.size + todayTodos.size + upcomingTodos.size
}

data class DueReminderSummary(
    val dueTodos: List<TodoItemView>,
    val dueLifeEvents: List<LifeEventView>,
) {
    val isEmpty: Boolean get() = dueTodos.isEmpty() && dueLifeEvents.isEmpty()
}

object DailyCheckinDefaults {
    private val defaultThresholds = listOf(
        "换电动牙刷头" to 90,
        "电动牙刷" to 90,
        "牙刷头" to 90,
        "换牙刷" to 90,
        "换床单" to 20,
        "换被套" to 20,
        "四件套" to 20,
        "床单" to 20,
        "洗头" to 3,
        "浇花" to 7,
        "浇水" to 7,
        "大扫除" to 14,
        "扫除" to 14,
        "剪指甲" to 14,
        "换隐形眼镜" to 30,
        "隐形眼镜" to 30,
        "换毛巾" to 60,
        "毛巾" to 60,
        "洗窗帘" to 180,
        "窗帘" to 180,
        "晒被子" to 30,
        "换滤芯" to 180,
        "净水器" to 180,
        "驱虫" to 30,
        "敷面膜" to 4,
        "面膜" to 4,
        "理发" to 30,
        "剪头发" to 30,
        "剪发" to 30,
        "洗车" to 30,
        "体检" to 365,
    )

    private val customDaysRegex = Regex("""(\d+)\s*(天|day|days)""", RegexOption.IGNORE_CASE)

    fun resolveThresholdDays(name: String, note: String = ""): Int {
        val combined = "$name $note"
        customDaysRegex.find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let {
            return it
        }
        val clean = name.trim()
        if (clean.isNotEmpty()) {
            defaultThresholds.firstOrNull { (key, _) ->
                clean.contains(key) || key.contains(clean)
            }?.let { return it.second }
        }
        return 7
    }

    fun formatRelativeDays(daysAgo: Long): String = when {
        daysAgo == 0L -> "今天"
        daysAgo == 1L -> "昨天"
        daysAgo == 2L -> "前天"
        daysAgo < 0L -> "${-daysAgo} 天后"
        else -> "$daysAgo 天前"
    }

    fun formatNumber(value: Double): String {
        val rounded = value.toLong()
        return if (value == rounded.toDouble()) rounded.toString() else String.format(java.util.Locale.US, "%.1f", value)
    }

    fun periodRange(period: HabitPeriod, today: LocalDate): Pair<LocalDate, LocalDate> = when (period) {
        HabitPeriod.DAY -> today to today
        HabitPeriod.WEEK -> {
            val start = today.minusDays((today.dayOfWeek.value - 1).toLong())
            start to start.plusDays(6)
        }
        HabitPeriod.MONTH -> {
            val start = today.withDayOfMonth(1)
            start to today.withDayOfMonth(today.lengthOfMonth())
        }
    }

    fun parseLocalDateOrNull(raw: String?): LocalDate? = raw?.take(10)?.let {
        runCatching { LocalDate.parse(it) }.getOrNull()
    }

    fun daysBetween(fromDateStr: String, toDate: LocalDate): Long {
        val parsed = parseLocalDateOrNull(fromDateStr) ?: return 0L
        return ChronoUnit.DAYS.between(parsed, toDate)
    }
}
