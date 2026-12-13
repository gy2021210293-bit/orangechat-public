/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.checkin

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import java.time.Instant
import java.time.LocalDate
import kotlin.uuid.Uuid

class DailyCheckinRepository(
    private val images: MemoryImageService,
    private val context: Context,
) {
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val state = MutableStateFlow<DailyCheckinStoreData?>(null)

    suspend fun load(): DailyCheckinStoreData = mutex.withLock {
        loadLocked()
    }

    fun observe(): Flow<DailyCheckinStoreData> = state.map { cached ->
        cached ?: load()
    }

    suspend fun overview(today: LocalDate = LocalDate.now()): DailyCheckinOverview {
        val data = load()
        return buildOverview(data, today)
    }

    suspend fun createHabit(
        name: String,
        periodType: HabitPeriod,
        trackingMode: HabitTrackingMode,
        targetValue: Double,
        unit: String,
        note: String = "",
    ): DailyHabit = mutex.withLock {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "习惯名称不能为空" }
        val cleanTarget = targetValue.coerceAtLeast(0.1)
        val cleanUnit = unit.trim().ifEmpty { if (trackingMode == HabitTrackingMode.COUNT) "次" else "" }
        val now = Instant.now().toString()
        val habit = DailyHabit(
            id = Uuid.random().toString(),
            name = cleanName,
            periodType = periodType,
            trackingMode = trackingMode,
            targetValue = cleanTarget,
            unit = cleanUnit,
            note = note.trim(),
            createdAt = now,
            updatedAt = now,
        )
        val current = loadLocked()
        saveLocked(current.copy(habits = current.habits + habit))
        habit
    }

    suspend fun checkinHabit(
        habitId: String,
        deltaValue: Double = 1.0,
        date: LocalDate = LocalDate.now(),
    ): DailyHabit? = mutex.withLock {
        val current = loadLocked()
        val habit = current.habits.firstOrNull { it.id == habitId } ?: return@withLock null
        val dateStr = date.toString()
        val now = Instant.now().toString()
        val step = deltaValue.coerceAtLeast(0.1)
        val existing = current.completions.firstOrNull { it.habitId == habitId && it.date == dateStr }
        val updatedCompletions = if (existing != null) {
            current.completions.map { item ->
                if (item.id == existing.id) {
                    item.copy(
                        value = item.value + step,
                        checkinCount = item.checkinCount + 1,
                    )
                } else {
                    item
                }
            }
        } else {
            current.completions + HabitCompletion(
                id = Uuid.random().toString(),
                habitId = habit.id,
                date = dateStr,
                value = step,
                checkinCount = 1,
                createdAt = now,
            )
        }
        saveLocked(current.copy(completions = updatedCompletions))
        habit
    }

    suspend fun undoHabitForDate(
        habitId: String,
        date: LocalDate = LocalDate.now(),
    ): DailyHabit? = mutex.withLock {
        val current = loadLocked()
        val habit = current.habits.firstOrNull { it.id == habitId } ?: return@withLock null
        val dateStr = date.toString()
        val updated = current.completions.filterNot { it.habitId == habitId && it.date == dateStr }
        if (updated.size == current.completions.size) return@withLock null
        saveLocked(current.copy(completions = updated))
        habit
    }

    suspend fun deleteHabit(habitId: String): DailyHabit? = mutex.withLock {
        val current = loadLocked()
        val habit = current.habits.firstOrNull { it.id == habitId } ?: return@withLock null
        saveLocked(
            current.copy(
                habits = current.habits.filterNot { it.id == habitId },
                completions = current.completions.filterNot { it.habitId == habitId },
            ),
        )
        habit
    }

    suspend fun addTodo(
        title: String,
        dueDate: LocalDate? = LocalDate.now(),
        priority: TodoPriority = TodoPriority.MEDIUM,
        note: String = "",
    ): DailyTodo = mutex.withLock {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "待办内容不能为空" }
        val now = Instant.now().toString()
        val todo = DailyTodo(
            id = Uuid.random().toString(),
            title = cleanTitle,
            dueDate = dueDate?.toString().orEmpty(),
            priority = priority,
            completed = false,
            completedAt = null,
            note = note.trim(),
            createdAt = now,
            updatedAt = now,
        )
        val current = loadLocked()
        saveLocked(current.copy(todos = current.todos + todo))
        todo
    }

    suspend fun toggleTodo(todoId: String): DailyTodo? = mutex.withLock {
        val current = loadLocked()
        val todo = current.todos.firstOrNull { it.id == todoId } ?: return@withLock null
        val now = Instant.now().toString()
        val nextDone = !todo.completed
        val updated = todo.copy(
            completed = nextDone,
            completedAt = if (nextDone) now else null,
            updatedAt = now,
        )
        saveLocked(current.copy(todos = current.todos.map { if (it.id == todoId) updated else it }))
        updated
    }

    suspend fun deleteTodo(todoId: String): DailyTodo? = mutex.withLock {
        val current = loadLocked()
        val todo = current.todos.firstOrNull { it.id == todoId } ?: return@withLock null
        saveLocked(current.copy(todos = current.todos.filterNot { it.id == todoId }))
        todo
    }

    suspend fun clearCompletedTodos(): Int = mutex.withLock {
        val current = loadLocked()
        val remaining = current.todos.filterNot { it.completed }
        val removedCount = current.todos.size - remaining.size
        if (removedCount > 0) saveLocked(current.copy(todos = remaining))
        removedCount
    }

    suspend fun upsertLifeEvent(
        name: String,
        occurredDate: LocalDate = LocalDate.now(),
        thresholdDays: Int? = null,
        note: String = "",
    ): LifeEvent = mutex.withLock {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "足迹名称不能为空" }
        val current = loadLocked()
        val existing = current.lifeEvents.firstOrNull { it.name == cleanName }
        val now = Instant.now().toString()
        val resolvedThreshold = thresholdDays?.takeIf { it > 0 }
            ?: DailyCheckinDefaults.resolveThresholdDays(cleanName, note)
        val updatedEvent = if (existing != null) {
            existing.copy(
                lastOccurredDate = occurredDate.toString(),
                thresholdDays = thresholdDays?.takeIf { it > 0 } ?: existing.thresholdDays,
                totalCount = existing.totalCount + 1,
                note = note.trim().ifEmpty { existing.note },
                updatedAt = now,
            )
        } else {
            LifeEvent(
                id = Uuid.random().toString(),
                name = cleanName,
                lastOccurredDate = occurredDate.toString(),
                thresholdDays = resolvedThreshold,
                totalCount = 1,
                note = note.trim(),
                createdAt = now,
                updatedAt = now,
            )
        }
        val nextEvents = if (existing != null) {
            current.lifeEvents.map { if (it.id == existing.id) updatedEvent else it }
        } else {
            current.lifeEvents + updatedEvent
        }
        saveLocked(current.copy(lifeEvents = nextEvents))
        updatedEvent
    }

    suspend fun markLifeEventToday(
        eventId: String,
        today: LocalDate = LocalDate.now(),
    ): LifeEvent? = mutex.withLock {
        val current = loadLocked()
        val event = current.lifeEvents.firstOrNull { it.id == eventId } ?: return@withLock null
        val updated = event.copy(
            lastOccurredDate = today.toString(),
            totalCount = event.totalCount + 1,
            updatedAt = Instant.now().toString(),
        )
        saveLocked(current.copy(lifeEvents = current.lifeEvents.map { if (it.id == eventId) updated else it }))
        updated
    }

    suspend fun deleteLifeEvent(eventId: String): LifeEvent? = mutex.withLock {
        val current = loadLocked()
        val event = current.lifeEvents.firstOrNull { it.id == eventId } ?: return@withLock null
        saveLocked(current.copy(lifeEvents = current.lifeEvents.filterNot { it.id == eventId }))
        event
    }

    suspend fun updateReminderSettings(settings: CheckinReminderSettings): DailyCheckinStoreData = mutex.withLock {
        val clean = settings.copy(
            hour = settings.hour.coerceIn(0, 23),
            minute = settings.minute.coerceIn(0, 59),
        )
        val current = loadLocked()
        val saved = saveLocked(current.copy(settings = clean))
        DailyCheckinReminder.schedule(context, saved.settings)
        saved
    }

    suspend fun dueReminderItems(today: LocalDate = LocalDate.now()): DueReminderSummary {
        val overview = overview(today)
        return DueReminderSummary(
            dueTodos = overview.overdueTodos + overview.todayTodos,
            dueLifeEvents = overview.lifeEvents.filter { it.isDueOrOverdue },
        )
    }

    suspend fun buildReadResult(
        scope: String,
        days: Int,
        query: String?,
        today: LocalDate = LocalDate.now(),
    ): JsonObject {
        val data = load()
        val overview = buildOverview(data, today)
        val filter = query?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

        return when (scope.lowercase()) {
            "life_events" -> {
                val filtered = overview.lifeEvents.filter { item ->
                    filter == null || item.event.name.lowercase().contains(filter) ||
                        item.event.note.lowercase().contains(filter)
                }
                buildJsonObject {
                    put("scope", "life_events")
                    put("date", today.toString())
                    put("total", filtered.size)
                    put("events", buildLifeEventsJson(filtered))
                }
            }

            "history" -> {
                val clampedDays = days.coerceIn(1, 90)
                val startDate = today.minusDays((clampedDays - 1).toLong())
                val startStr = startDate.toString()
                val endStr = today.toString()
                val habitById = data.habits.associateBy { it.id }

                val filteredCompletions = data.completions.filter { comp ->
                    if (comp.date < startStr || comp.date > endStr) return@filter false
                    val habitName = habitById[comp.habitId]?.name.orEmpty()
                    filter == null || habitName.lowercase().contains(filter)
                }.sortedByDescending { it.date }

                val grouped = filteredCompletions.groupBy { it.habitId }.mapNotNull { (habitId, items) ->
                    val habit = habitById[habitId] ?: return@mapNotNull null
                    val totalVal = if (habit.trackingMode == HabitTrackingMode.COUNT) {
                        items.sumOf { it.checkinCount }.toDouble()
                    } else {
                        items.sumOf { it.value }
                    }
                    buildJsonObject {
                        put("habit_name", habit.name)
                        put("days_checked", items.map { it.date }.distinct().size)
                        put("total_value", DailyCheckinDefaults.formatNumber(totalVal))
                        put("unit", habit.unit)
                    }
                }

                buildJsonObject {
                    put("scope", "history")
                    put("start_date", startStr)
                    put("end_date", endStr)
                    put("days", clampedDays)
                    put("streak_days", overview.streakDays)
                    put("habit_stats", JsonArray(grouped))
                    put("records", buildJsonArray {
                        filteredCompletions.forEach { comp ->
                            val habit = habitById[comp.habitId]
                            add(buildJsonObject {
                                put("date", comp.date)
                                put("habit_name", habit?.name ?: comp.note)
                                put("value", comp.value)
                                put("checkin_count", comp.checkinCount)
                                put("unit", habit?.unit.orEmpty())
                            })
                        }
                    })
                }
            }

            else -> {
                val habitsFiltered = overview.habits.filter {
                    filter == null || it.habit.name.lowercase().contains(filter)
                }
                val overdueFiltered = overview.overdueTodos.filter {
                    filter == null || it.todo.title.lowercase().contains(filter)
                }
                val todayFiltered = overview.todayTodos.filter {
                    filter == null || it.todo.title.lowercase().contains(filter)
                }
                val upcomingFiltered = overview.upcomingTodos.filter {
                    filter == null || it.todo.title.lowercase().contains(filter)
                }
                val eventsFiltered = overview.lifeEvents.filter {
                    filter == null || it.event.name.lowercase().contains(filter)
                }

                buildJsonObject {
                    put("scope", "overview")
                    put("date", today.toString())
                    put("streak_days", overview.streakDays)
                    put("habits", buildJsonObject {
                        put("total", habitsFiltered.size)
                        put("completed", habitsFiltered.count { it.isCompleted })
                        put("items", buildJsonArray {
                            habitsFiltered.forEach { item ->
                                add(buildJsonObject {
                                    put("name", item.habit.name)
                                    put("period", item.habit.periodType.label)
                                    put("current", item.currentValue)
                                    put("target", item.habit.targetValue)
                                    put("unit", item.habit.unit)
                                    put("is_completed", item.isCompleted)
                                })
                            }
                        })
                    })
                    put("todos", buildJsonObject {
                        put("pending_count", overdueFiltered.size + todayFiltered.size + upcomingFiltered.size)
                        put("overdue", buildTodoJsonArray(overdueFiltered))
                        put("today", buildTodoJsonArray(todayFiltered))
                        put("upcoming", buildTodoJsonArray(upcomingFiltered))
                        put("completed_count", overview.completedTodos.size)
                    })
                    put("life_events", buildLifeEventsJson(eventsFiltered))
                }
            }
        }
    }

    private fun buildTodoJsonArray(list: List<TodoItemView>): JsonArray = buildJsonArray {
        list.forEach { item ->
            add(buildJsonObject {
                put("title", item.todo.title)
                if (item.todo.dueDate.isNotBlank()) put("due_date", item.todo.dueDate)
                put("priority", item.todo.priority.name.lowercase())
                if (item.isOverdue) put("overdue_days", item.overdueDays)
                if (item.todo.note.isNotBlank()) put("note", item.todo.note)
            })
        }
    }

    private fun buildLifeEventsJson(list: List<LifeEventView>): JsonArray = buildJsonArray {
        list.forEach { item ->
            add(buildJsonObject {
                put("name", item.event.name)
                put("last_occurred_date", item.event.lastOccurredDate)
                put("relative_time", DailyCheckinDefaults.formatRelativeDays(item.daysAgo))
                put("days_ago", item.daysAgo)
                put("threshold_days", item.event.thresholdDays)
                put("is_due_or_overdue", item.isDueOrOverdue)
                put("total_count", item.event.totalCount)
                if (item.event.note.isNotBlank()) put("note", item.event.note)
            })
        }
    }

    fun buildOverview(data: DailyCheckinStoreData, today: LocalDate = LocalDate.now()): DailyCheckinOverview {
        val todayStr = today.toString()

        // 1. 周期习惯进度
        val habitItems = data.habits.map { habit ->
            val (start, end) = DailyCheckinDefaults.periodRange(habit.periodType, today)
            val startStr = start.toString()
            val endStr = end.toString()
            val periodCompletions = data.completions.filter {
                it.habitId == habit.id && it.date >= startStr && it.date <= endStr
            }
            val currentVal = if (habit.trackingMode == HabitTrackingMode.COUNT) {
                periodCompletions.sumOf { it.checkinCount }.toDouble()
            } else {
                periodCompletions.sumOf { it.value }
            }
            val todayDone = periodCompletions.any { it.date == todayStr }
            HabitProgressItem(
                habit = habit,
                currentValue = currentVal,
                isCompleted = currentVal >= habit.targetValue,
                todayCompleted = todayDone,
            )
        }

        // 2. 待办分类
        val pendingViews = data.todos.filter { !it.completed }.map { todo ->
            TodoItemView(
                todo = todo,
                overdueDays = DailyCheckinDefaults.daysBetween(todo.dueDate, today),
            )
        }
        val overdueTodos = pendingViews.filter { it.isOverdue }
            .sortedWith(compareByDescending<TodoItemView> { it.overdueDays }.thenBy { it.todo.priority.sortRank })
        val todayTodos = pendingViews.filter { it.isToday }
            .sortedBy { it.todo.priority.sortRank }
        val upcomingTodos = pendingViews.filter { it.isUpcoming }
            .sortedWith(
                compareBy<TodoItemView> { it.todo.dueDate.ifBlank { "9999-99-99" } }
                    .thenBy { it.todo.priority.sortRank },
            )
        val completedTodos = data.todos.filter { it.completed }
            .sortedByDescending { it.completedAt ?: it.updatedAt }
        val todayCompletedTodos = completedTodos.filter {
            (it.completedAt?.take(10) ?: it.updatedAt.take(10)) == todayStr
        }

        // 3. 生活足迹（超期/到期优先，按周期消耗比例降序，刚记录今天自然沉降）
        val lifeEventViews = data.lifeEvents.map { ev ->
            LifeEventView(
                event = ev,
                daysAgo = DailyCheckinDefaults.daysBetween(ev.lastOccurredDate, today),
            )
        }.sortedWith(
            compareByDescending<LifeEventView> { it.isDueOrOverdue }
                .thenByDescending { it.daysAgo.toDouble() / it.event.thresholdDays.coerceAtLeast(1) }
                .thenByDescending { it.daysAgo },
        )

        // 4. 连续打卡天数（按日统计任意习惯打卡或当天完成待办）
        val activeDates = buildSet {
            data.completions.forEach { add(it.date) }
            data.todos.filter { it.completed }.forEach { todo ->
                todo.completedAt?.take(10)?.let(::add)
            }
        }
        var streak = 0
        var probe = if (todayStr in activeDates) today else today.minusDays(1)
        while (probe.toString() in activeDates) {
            streak++
            probe = probe.minusDays(1)
        }

        // 5. 近 28 天热力格
        val countsByDate = data.completions.groupingBy { it.date }.fold(0) { acc, item ->
            acc + item.checkinCount.coerceAtLeast(1)
        }
        val heatmap = (27 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            HeatmapDayCell(date = d, count = countsByDate[d.toString()] ?: 0)
        }

        return DailyCheckinOverview(
            date = today,
            streakDays = streak,
            habits = habitItems,
            completedHabitsCount = habitItems.count { it.isCompleted },
            overdueTodos = overdueTodos,
            todayTodos = todayTodos,
            upcomingTodos = upcomingTodos,
            todayCompletedTodos = todayCompletedTodos,
            completedTodos = completedTodos,
            lifeEvents = lifeEventViews,
            heatmap28Days = heatmap,
            settings = data.settings,
        )
    }

    private suspend fun loadLocked(): DailyCheckinStoreData {
        state.value?.let { return it }
        val element = images.getDocument(COLLECTION, STORE_ID)
        val parsed = if (element != null) {
            runCatching { json.decodeFromJsonElement<DailyCheckinStoreData>(element) }
                .getOrElse { DailyCheckinStoreData() }
        } else {
            DailyCheckinStoreData()
        }
        state.value = parsed
        return parsed
    }

    private suspend fun saveLocked(next: DailyCheckinStoreData): DailyCheckinStoreData {
        images.setDocument(COLLECTION, STORE_ID, json.encodeToJsonElement(next))
        state.value = next
        return next
    }

    private companion object {
        const val COLLECTION = "daily_checkin"
        const val STORE_ID = "store"
    }
}
