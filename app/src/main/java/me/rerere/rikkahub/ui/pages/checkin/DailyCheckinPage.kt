/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.checkin

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nlf.calendar.Solar
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Add01
import me.rerere.hugeicons.stroke.Archive02
import me.rerere.hugeicons.stroke.ArrowReloadHorizontal
import me.rerere.hugeicons.stroke.BarChart
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.hugeicons.stroke.Delete02
import me.rerere.hugeicons.stroke.Notification01
import me.rerere.hugeicons.stroke.Settings01
import me.rerere.hugeicons.stroke.Tick01
import me.rerere.rikkahub.AppScope
import me.rerere.rikkahub.data.ai.tools.DAILY_CHECKIN_PLUGIN_ID
import me.rerere.rikkahub.data.checkin.CheckinReminderSettings
import me.rerere.rikkahub.data.checkin.DailyCheckinDefaults
import me.rerere.rikkahub.data.checkin.DailyCheckinOverview
import me.rerere.rikkahub.data.checkin.DailyCheckinRepository
import me.rerere.rikkahub.data.checkin.DailyCheckinStoreData
import me.rerere.rikkahub.data.checkin.DailyTodo
import me.rerere.rikkahub.data.checkin.HabitPeriod
import me.rerere.rikkahub.data.checkin.HabitProgressItem
import me.rerere.rikkahub.data.checkin.HabitTrackingMode
import me.rerere.rikkahub.data.checkin.HeatmapDayCell
import me.rerere.rikkahub.data.checkin.LifeEventView
import me.rerere.rikkahub.data.checkin.TodoItemView
import me.rerere.rikkahub.data.checkin.TodoPriority
import me.rerere.rikkahub.service.ChatService
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedCollapsibleTopBar
import me.rerere.rikkahub.ui.components.ui.FrostedCrystalBackdrop
import me.rerere.rikkahub.ui.components.ui.FrostedDatePickerDialog
import me.rerere.rikkahub.ui.components.ui.FrostedGlassButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedLargeHeader
import me.rerere.rikkahub.ui.components.ui.FrostedModalSheet
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedSegmentedControl
import me.rerere.rikkahub.ui.components.ui.FrostedSelectChip
import me.rerere.rikkahub.ui.components.ui.FrostedSwitch
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.components.ui.FrostedTimePickerDialog
import me.rerere.rikkahub.ui.components.ui.rememberRetainedState
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import org.koin.compose.koinInject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

private enum class CheckinCreateMode {
    HABIT,
    TODO,
    LIFE_EVENT,
}

private sealed interface TodoDisplayItem {
    val keyId: String

    data class Pending(val view: TodoItemView) : TodoDisplayItem {
        override val keyId: String = view.todo.id
    }

    data class CompletedToday(val todo: DailyTodo) : TodoDisplayItem {
        override val keyId: String = todo.id
    }
}

private val UNIFIED_ROW_HEIGHT = 56.dp

@Composable
private fun clearGlassTint(isDark: Boolean, lightAlpha: Float = 0.42f, darkAlpha: Float = 0.07f): Color =
    if (isDark) Color.White.copy(alpha = darkAlpha) else Color.White.copy(alpha = lightAlpha)

@Composable
private fun softCheckinAccent(isDark: Boolean): Color {
    val primary = MaterialTheme.chatUiTokens.accentHighlight
    return if (isDark) lerp(primary, Color.White, 0.14f) else primary
}

@Composable
private fun softCheckinTrackColor(isDark: Boolean): Color {
    val primary = MaterialTheme.chatUiTokens.accentHighlight
    return if (isDark) Color.White.copy(alpha = 0.09f) else primary.copy(alpha = 0.16f)
}

@Composable
fun DailyCheckinPage(
    onBack: () -> Unit,
    conversationId: String? = null,
    repository: DailyCheckinRepository = koinInject(),
) {
    val today = remember { LocalDate.now() }
    val storeData by remember(repository) { repository.observe() }
        .collectAsStateWithLifecycle(DailyCheckinStoreData())
    val overview = remember(storeData, today) {
        repository.buildOverview(storeData, today)
    }

    val scope = rememberCoroutineScope()
    val appScope = koinInject<AppScope>()
    val chatService = koinInject<ChatService>()

    fun recordOperation(action: String, name: String) {
        val targetConversation = conversationId ?: return
        val occurredAt = System.currentTimeMillis()
        appScope.launch {
            chatService.recordPluginActionEvent(targetConversation, DAILY_CHECKIN_PLUGIN_ID, action, name, occurredAt)
        }
    }

    suspend fun toggleTodo(id: String) {
        val todo = repository.toggleTodo(id) ?: return
        recordOperation(if (todo.completed) "todo_complete" else "todo_reopen", todo.title)
    }

    suspend fun deleteTodo(id: String) {
        val todo = repository.deleteTodo(id) ?: return
        recordOperation("todo_delete", todo.title)
    }

    val haptic = LocalHapticFeedback.current
    val isDark = LocalDarkMode.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val collapseRangePx = with(density) { 68.dp.toPx() }
    val collapsedTitleText = "朝暮笺"

    val hour = remember { LocalTime.now().hour }
    var showStatsSheet by rememberSaveable { mutableStateOf(false) }
    var showArchiveSheet by rememberSaveable { mutableStateOf(false) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var activeCreateMode by rememberSaveable { mutableStateOf<CheckinCreateMode?>(null) }
    var activeHabitForValue by remember { mutableStateOf<HabitProgressItem?>(null) }
    var activeHabitForActions by remember { mutableStateOf<HabitProgressItem?>(null) }
    var activeLifeForActions by remember { mutableStateOf<LifeEventView?>(null) }

    FrostedPageScaffold(
        topBarReservedHeight = 0.dp,
        bottomBarReservedHeight = 0.dp,
        backdrop = { ZhaomuMomentBackdrop(hour = hour) },
        overlay = { overlayHazeState ->
            val retainedCreateMode = rememberRetainedState(activeCreateMode)
            CreateCheckinItemSheet(
                visible = activeCreateMode != null,
                overlayHazeState = overlayHazeState,
                mode = retainedCreateMode ?: CheckinCreateMode.HABIT,
                today = today,
                onDismiss = { activeCreateMode = null },
                onCreateHabit = { name, period, trackingMode, target, unit ->
                    scope.launch {
                        val item = repository.createHabit(name, period, trackingMode, target, unit)
                        recordOperation("habit_create", item.name)
                        activeCreateMode = null
                    }
                },
                onCreateTodo = { title, dueDate, priority ->
                    scope.launch {
                        val item = repository.addTodo(title, dueDate, priority)
                        recordOperation("todo_add", item.title)
                        activeCreateMode = null
                    }
                },
                onCreateLifeEvent = { name, occurredDate, thresholdDays, note ->
                    scope.launch {
                        val item = repository.upsertLifeEvent(name, occurredDate, thresholdDays, note)
                        recordOperation("life_event_log", item.name)
                        activeCreateMode = null
                    }
                },
            )

            val retainedHabitTarget = rememberRetainedState(activeHabitForValue)
            retainedHabitTarget?.let { targetHabit ->
                val latestHabit = overview.habits.firstOrNull { it.habit.id == targetHabit.habit.id } ?: targetHabit
                HabitValueAdjustSheet(
                    visible = activeHabitForValue != null,
                    overlayHazeState = overlayHazeState,
                    item = latestHabit,
                    onDismiss = { activeHabitForValue = null },
                    onAddDelta = { delta ->
                        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        scope.launch {
                            val saved = repository.checkinHabit(latestHabit.habit.id, delta, today)
                            if (saved != null) recordOperation("habit_checkin", saved.name)
                        }
                    },
                    onUndoToday = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            val habit = repository.undoHabitForDate(latestHabit.habit.id, today)
                            if (habit != null) recordOperation("habit_undo", habit.name)
                            activeHabitForValue = null
                        }
                    },
                )
            }

            DailyCheckinStatsSheet(
                visible = showStatsSheet,
                overlayHazeState = overlayHazeState,
                overview = overview,
                onDismiss = { showStatsSheet = false },
            )

            TodoArchiveSheet(
                visible = showArchiveSheet,
                overlayHazeState = overlayHazeState,
                completedTodos = overview.completedTodos,
                onRestore = { id ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch { toggleTodo(id) }
                },
                onDelete = { id ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch { deleteTodo(id) }
                },
                onClearAll = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch {
                        val count = repository.clearCompletedTodos()
                        if (count > 0) recordOperation("todo_clear_completed", "已完成归档 · ${count} 项")
                    }
                },
                onDismiss = { showArchiveSheet = false },
            )

            ReminderSettingsSheet(
                visible = showSettingsSheet,
                overlayHazeState = overlayHazeState,
                settings = overview.settings,
                onSave = { nextSettings ->
                    scope.launch {
                        repository.updateReminderSettings(nextSettings)
                        showSettingsSheet = false
                    }
                },
                onDismiss = { showSettingsSheet = false },
            )

            val retainedHabitAction = rememberRetainedState(activeHabitForActions)
            retainedHabitAction?.let { targetHabit ->
                val latestHabit = overview.habits.firstOrNull { it.habit.id == targetHabit.habit.id } ?: targetHabit
                HabitActionSheet(
                    visible = activeHabitForActions != null,
                    overlayHazeState = overlayHazeState,
                    item = latestHabit,
                    onDismiss = { activeHabitForActions = null },
                    onAdjustValue = {
                        activeHabitForActions = null
                        activeHabitForValue = latestHabit
                    },
                    onUndoToday = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            val saved = repository.undoHabitForDate(latestHabit.habit.id, today)
                            if (saved != null) recordOperation("habit_undo", saved.name)
                            activeHabitForActions = null
                        }
                    },
                    onDelete = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            val saved = repository.deleteHabit(latestHabit.habit.id)
                            if (saved != null) recordOperation("habit_delete", saved.name)
                            activeHabitForActions = null
                        }
                    },
                )
            }

            val retainedLifeAction = rememberRetainedState(activeLifeForActions)
            retainedLifeAction?.let { targetLife ->
                val latestLife = overview.lifeEvents.firstOrNull { it.event.id == targetLife.event.id } ?: targetLife
                LifeEventActionSheet(
                    visible = activeLifeForActions != null,
                    overlayHazeState = overlayHazeState,
                    item = latestLife,
                    onDismiss = { activeLifeForActions = null },
                    onMarkToday = {
                        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        scope.launch {
                            val saved = repository.markLifeEventToday(latestLife.event.id, today)
                            if (saved != null) recordOperation("life_event_log", saved.name)
                            activeLifeForActions = null
                        }
                    },
                    onDelete = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            val saved = repository.deleteLifeEvent(latestLife.event.id)
                            if (saved != null) recordOperation("life_event_delete", saved.name)
                            activeLifeForActions = null
                        }
                    },
                )
            }
        },
        topBar = {
            FrostedCollapsibleTopBar(
                title = collapsedTitleText,
                scrollProgressProvider = { (scrollState.value / collapseRangePx).coerceIn(0f, 1f) },
                onBack = onBack,
                buttonSize = 36.dp,
            ) {
                FrostedCircleIconButton(
                    icon = HugeIcons.BarChart,
                    contentDescription = "打卡统计",
                    useLiveBlur = true,
                    size = 36.dp,
                    iconSize = 17.dp,
                    onClick = { showStatsSheet = true },
                )
                FrostedCircleIconButton(
                    icon = HugeIcons.Archive02,
                    contentDescription = "待办归档箱",
                    useLiveBlur = true,
                    size = 36.dp,
                    iconSize = 17.dp,
                    onClick = { showArchiveSheet = true },
                )
                FrostedCircleIconButton(
                    icon = if (overview.settings.enabled) HugeIcons.Notification01 else HugeIcons.Settings01,
                    contentDescription = "提醒设置",
                    useLiveBlur = true,
                    size = 36.dp,
                    iconSize = 17.dp,
                    onClick = { showSettingsSheet = true },
                )
            }
        },
    ) { contentPadding ->
        val todoItems = remember(
            overview.overdueTodos,
            overview.todayTodos,
            overview.upcomingTodos,
            overview.todayCompletedTodos,
        ) {
            buildList {
                (overview.overdueTodos + overview.todayTodos + overview.upcomingTodos).forEach {
                    add(TodoDisplayItem.Pending(it))
                }
                overview.todayCompletedTodos.forEach {
                    add(TodoDisplayItem.CompletedToday(it))
                }
            }
        }
        val dueLifeCount = remember(overview.lifeEvents) {
            overview.lifeEvents.count { it.isDueOrOverdue }
        }
        var openedSwipeKey by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(scrollState.isScrollInProgress) {
            if (scrollState.isScrollInProgress && openedSwipeKey != null) {
                openedSwipeKey = null
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(contentPadding)
                .padding(top = 60.dp, start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CheckinTodayAnchor(
                today = today,
                overview = overview,
                dueLifeCount = dueLifeCount,
                collapseProgressProvider = { (scrollState.value / collapseRangePx).coerceIn(0f, 1f) },
            )

            // 1) 今日习惯：2 列琉璃充能磁贴 + 圆弧进度印记
            val allHabitsDone = overview.habits.isNotEmpty() && overview.completedHabitsCount == overview.habits.size
            CheckinGlassSectionCard(
                title = "今日习惯",
                countText = "${overview.completedHabitsCount}/${overview.habits.size}",
                isDark = isDark,
                highlightComplete = allHabitsDone,
                onAdd = { activeCreateMode = CheckinCreateMode.HABIT },
            ) {
                if (overview.habits.isEmpty()) {
                    EmptySectionLine("暂无习惯，点右上角 + 记下一件每天坚持的小事。")
                } else {
                    HabitBentoGrid(
                        habits = overview.habits,
                        onPunch = { item ->
                            if (openedSwipeKey != null) {
                                openedSwipeKey = null
                            } else if (item.habit.trackingMode == HabitTrackingMode.VALUE) {
                                activeHabitForValue = item
                            } else if (!item.isCompleted) {
                                haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                scope.launch {
                                    val saved = repository.checkinHabit(item.habit.id, 1.0, today)
                                    if (saved != null) recordOperation("habit_checkin", saved.name)
                                }
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onLongPress = { item ->
                            openedSwipeKey = null
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            activeHabitForActions = item
                        },
                    )
                }
            }

            // 2) 待办清单：逾期 > 今天 > 未来 > 无截止日 > 当日已完成沉底
            CheckinGlassSectionCard(
                title = "待办清单",
                countText = "${overview.activeTodoCount}",
                isDark = isDark,
                onAdd = { activeCreateMode = CheckinCreateMode.TODO },
            ) {
                if (todoItems.isEmpty()) {
                    EmptySectionLine("待办已清空，有想法随时点 + 记下来。")
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(UNIFIED_ROW_HEIGHT * todoItems.size),
                    ) {
                        todoItems.forEachIndexed { index, displayItem ->
                            key(displayItem.keyId) {
                                val offsetY by animateDpAsState(
                                    targetValue = UNIFIED_ROW_HEIGHT * index,
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                                    label = "todoOrderY",
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset { IntOffset(0, offsetY.roundToPx()) },
                                ) {
                                    when (displayItem) {
                                        is TodoDisplayItem.Pending -> TodoRow(
                                            todo = displayItem.view.todo,
                                            pendingView = displayItem.view,
                                            rowKey = "todo_${displayItem.view.todo.id}",
                                            openedSwipeKey = openedSwipeKey,
                                            onSwipeOpenChange = { openedSwipeKey = it },
                                            hasDivider = index < todoItems.lastIndex,
                                            onToggle = {
                                                haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                                scope.launch { toggleTodo(displayItem.view.todo.id) }
                                            },
                                            onDelete = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                scope.launch { deleteTodo(displayItem.view.todo.id) }
                                            },
                                        )

                                        is TodoDisplayItem.CompletedToday -> TodoRow(
                                            todo = displayItem.todo,
                                            pendingView = null,
                                            rowKey = "todo_${displayItem.todo.id}",
                                            openedSwipeKey = openedSwipeKey,
                                            onSwipeOpenChange = { openedSwipeKey = it },
                                            hasDivider = index < todoItems.lastIndex,
                                            onToggle = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                scope.launch { toggleTodo(displayItem.todo.id) }
                                            },
                                            onDelete = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                scope.launch { deleteTodo(displayItem.todo.id) }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3) 生活足迹：2 列周期倒计时小卡，轻点重置周期、长按管理
            val hasOverdueLife = remember(overview.lifeEvents) {
                overview.lifeEvents.any { it.daysAgo > it.event.thresholdDays.coerceAtLeast(1) }
            }
            CheckinGlassSectionCard(
                title = "生活足迹",
                countText = if (dueLifeCount > 0) "$dueLifeCount 到期" else "${overview.lifeEvents.size}",
                countTextColor = when {
                    hasOverdueLife -> MaterialTheme.colorScheme.error.copy(alpha = 0.86f)
                    dueLifeCount > 0 -> softCheckinAccent(isDark)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                isDark = isDark,
                onAdd = { activeCreateMode = CheckinCreateMode.LIFE_EVENT },
            ) {
                if (overview.lifeEvents.isEmpty()) {
                    EmptySectionLine("洗头、换床单、浇花这类周期小事，记在这里到点提醒你。")
                } else {
                    LifeEventBentoGrid(
                        events = overview.lifeEvents,
                        onMarkToday = { ev ->
                            if (openedSwipeKey != null) {
                                openedSwipeKey = null
                            } else if (ev.daysAgo > 0L) {
                                haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                scope.launch {
                                    val saved = repository.markLifeEventToday(ev.event.id, today)
                                    if (saved != null) recordOperation("life_event_log", saved.name)
                                }
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onLongPress = { ev ->
                            openedSwipeKey = null
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            activeLifeForActions = ev
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckinTodayAnchor(
    today: LocalDate,
    overview: DailyCheckinOverview,
    dueLifeCount: Int,
    collapseProgressProvider: () -> Float = { 0f },
) {
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val hour = remember { LocalTime.now().hour }
    val momentTag = remember(hour) {
        when (hour) {
            in 5..10 -> "晨光"
            in 11..16 -> "日午"
            in 17..20 -> "暮色"
            else -> "夜阑"
        }
    }
    val dateTag = remember(today, momentTag) {
        "${today.monthValue}月${today.dayOfMonth}日 · $momentTag"
    }
    val lunarLabel = remember(today) {
        val weekday = today.format(DateTimeFormatter.ofPattern("EEEE", Locale.SIMPLIFIED_CHINESE))
        val lunar = Solar.fromYmd(today.year, today.monthValue, today.dayOfMonth).lunar
        val jieQi = lunar.jieQi.takeIf(String::isNotBlank)
        buildString {
            append(weekday)
            append(" · 农历${lunar.monthInChinese}月${lunar.dayInChinese}")
            if (jieQi != null) append(" · $jieQi")
        }
    }
    val remainingHabits = (overview.habits.size - overview.completedHabitsCount).coerceAtLeast(0)
    val rhythmHint = when {
        overview.habits.isEmpty() && overview.activeTodoCount == 0 && dueLifeCount == 0 -> "留白的一天，慢慢来"
        remainingHabits == 0 && overview.activeTodoCount == 0 && dueLifeCount == 0 -> "今日小事已安放"
        else -> buildList {
            if (remainingHabits > 0) add("余 $remainingHabits 项习惯")
            if (overview.activeTodoCount > 0) add("${overview.activeTodoCount} 件待办")
            if (dueLifeCount > 0) add("$dueLifeCount 项足迹到期")
        }.joinToString(" · ")
    }

    FrostedLargeHeader(
        title = "朝暮笺",
        scrollProgressProvider = collapseProgressProvider,
        modifier = Modifier.padding(vertical = 4.dp),
        titleInlineBadge = {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(tokens.accentHighlight.copy(alpha = 0.13f))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    text = dateTag,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                    color = tokens.accentHighlight,
                )
            }
        },
        extraContent = {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = lunarLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant.copy(alpha = 0.84f),
                )
                Text(
                    text = rhythmHint,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = colors.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    )
}

@Composable
private fun ZhaomuMomentBackdrop(hour: Int) {
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    Box(modifier = Modifier.fillMaxSize()) {
        FrostedCrystalBackdrop()
        // 基于主题色 primary / secondary / tertiary 的轻柔时辰光斑微调，绝不写死外部色值
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val primary = colors.primary
                    val secondary = colors.secondary
                    val tertiary = colors.tertiary
                    val primaryAlpha = if (isDark) 0.11f else 0.09f
                    val secondaryAlpha = if (isDark) 0.08f else 0.07f

                    val (glowA, glowB) = when (hour) {
                        in 5..10 -> {
                            // 晨光：左上高处清透主色光晕 + 右下微弱次色
                            Brush.radialGradient(
                                colors = listOf(primary.copy(alpha = primaryAlpha), Color.Transparent),
                                center = Offset(size.width * 0.16f, size.height * 0.10f),
                                radius = size.maxDimension * 0.56f,
                            ) to Brush.radialGradient(
                                colors = listOf(secondary.copy(alpha = secondaryAlpha), Color.Transparent),
                                center = Offset(size.width * 0.86f, size.height * 0.72f),
                                radius = size.maxDimension * 0.46f,
                            )
                        }

                        in 11..16 -> {
                            // 日午：顶部居中清朗铺展
                            Brush.radialGradient(
                                colors = listOf(secondary.copy(alpha = primaryAlpha * 0.92f), Color.Transparent),
                                center = Offset(size.width * 0.52f, size.height * 0.08f),
                                radius = size.maxDimension * 0.58f,
                            ) to Brush.radialGradient(
                                colors = listOf(primary.copy(alpha = secondaryAlpha), Color.Transparent),
                                center = Offset(size.width * 0.88f, size.height * 0.36f),
                                radius = size.maxDimension * 0.48f,
                            )
                        }

                        in 17..20 -> {
                            // 暮色：主色与第三色柔和交融
                            Brush.radialGradient(
                                colors = listOf(primary.copy(alpha = primaryAlpha * 1.05f), Color.Transparent),
                                center = Offset(size.width * 0.84f, size.height * 0.16f),
                                radius = size.maxDimension * 0.58f,
                            ) to Brush.radialGradient(
                                colors = listOf(tertiary.copy(alpha = secondaryAlpha * 1.15f), Color.Transparent),
                                center = Offset(size.width * 0.14f, size.height * 0.48f),
                                radius = size.maxDimension * 0.52f,
                            )
                        }

                        else -> {
                            // 夜阑：第三色沉静内收
                            Brush.radialGradient(
                                colors = listOf(tertiary.copy(alpha = primaryAlpha * 0.95f), Color.Transparent),
                                center = Offset(size.width * 0.22f, size.height * 0.18f),
                                radius = size.maxDimension * 0.48f,
                            ) to Brush.radialGradient(
                                colors = listOf(primary.copy(alpha = secondaryAlpha * 0.80f), Color.Transparent),
                                center = Offset(size.width * 0.78f, size.height * 0.84f),
                                radius = size.maxDimension * 0.44f,
                            )
                        }
                    }

                    onDrawBehind {
                        drawRect(glowA)
                        drawRect(glowB)
                    }
                },
        )
    }
}

@Composable
private fun CheckinGlassSectionCard(
    title: String,
    countText: String,
    isDark: Boolean,
    countTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    highlightComplete: Boolean = false,
    onAdd: () -> Unit,
    content: @Composable () -> Unit,
) {
    val cornerRadius = if (isDark) 20.dp else 24.dp
    val accent = softCheckinAccent(isDark)
    val glowAlpha by animateFloatAsState(
        targetValue = if (highlightComplete) (if (isDark) 0.10f else 0.08f) else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "sectionCompleteGlow",
    )
    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        surfaceAlpha = if (isDark) 0.14f else null,
        sheenAlphaScale = if (isDark) 1.15f else null,
        shadowElevation = 0.dp,
        contentPadding = PaddingValues(0.dp),
    ) {
        // animateContentSize 自带 clipToBounds，放在卡片内部包裹内容，避免把卡片外侧柔影裁成底部左右三角灰影
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(spring(dampingRatio = 0.88f, stiffness = 380f)),
        ) {
            if (glowAlpha > 0.001f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accent.copy(alpha = glowAlpha),
                                    Color.Transparent,
                                    accent.copy(alpha = glowAlpha * 0.65f),
                                ),
                            ),
                        ),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = countText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = countTextColor,
                        )
                    }
                    FrostedCircleIconButton(
                        icon = HugeIcons.Add01,
                        contentDescription = "添加$title",
                        useLiveBlur = false,
                        size = 30.dp,
                        iconSize = 15.dp,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                        onClick = onAdd,
                    )
                }
                content()
            }
        }
    }
}

@Composable
private fun EmptySectionLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
        lineHeight = 20.sp,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
    )
}

@Composable
private fun rememberPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    targetScale: Float = 0.96f,
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) targetScale else 1f,
        animationSpec = if (pressed) {
            tween(durationMillis = 100, easing = FastOutSlowInEasing)
        } else {
            spring(dampingRatio = 0.78f, stiffness = 520f)
        },
        label = "checkinPressScale",
    )
    return scale
}

/**
 * 零透底 1:1 跟手左滑容器：
 * 静止时底层操作区完全不渲染且裁剪宽度为 0，确保半透明卡片绝不透出下方删除按钮。
 */
@Composable
private fun SwipeRevealRow(
    rowKey: String,
    openedRowKey: String?,
    onOpenChange: (String?) -> Unit,
    actionsWidthDp: Int = 44,
    actions: @Composable (closeMenu: () -> Unit) -> Unit,
    content: @Composable (isRevealed: Boolean, closeMenu: () -> Unit) -> Unit,
) {
    val density = LocalDensity.current
    val maxRevealPx = with(density) { actionsWidthDp.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latestMaxPx by rememberUpdatedState(maxRevealPx)
    val latestOnOpenChange by rememberUpdatedState(onOpenChange)

    LaunchedEffect(openedRowKey) {
        if (openedRowKey != rowKey && offsetX.value < -0.5f) {
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
            )
        }
    }

    val closeMenu: () -> Unit = {
        if (openedRowKey == rowKey) {
            latestOnOpenChange(null)
        }
        scope.launch {
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(UNIFIED_ROW_HEIGHT)
            .clipToBounds(),
    ) {
        val revealedPx = (-offsetX.value).coerceAtLeast(0f)
        if (revealedPx > 0.5f) {
            val revealedWidthDp = with(density) { revealedPx.toDp() }
            val actionAlpha = (revealedPx / (maxRevealPx * 0.65f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(revealedWidthDp)
                    .fillMaxHeight()
                    .clipToBounds()
                    .alpha(actionAlpha),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Row(
                    modifier = Modifier.padding(end = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    actions(closeMenu)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(latestMaxPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val velocityTracker = VelocityTracker()
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val initialTarget = (offsetX.value + overSlop).coerceIn(-latestMaxPx * 1.15f, 14f)
                            scope.launch {
                                offsetX.stop()
                                offsetX.snapTo(initialTarget)
                            }
                        }
                        if (start != null) {
                            latestOnOpenChange(rowKey)
                            val finished = horizontalDrag(start.id) { change ->
                                val dx = change.positionChange().x
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val raw = offsetX.value + dx
                                val bounded = when {
                                    raw > 0f -> raw * 0.22f
                                    raw < -latestMaxPx -> -latestMaxPx + (raw + latestMaxPx) * 0.22f
                                    else -> raw
                                }
                                scope.launch { offsetX.snapTo(bounded) }
                            }
                            val vx = velocityTracker.calculateVelocity().x
                            val shouldReveal = finished && (offsetX.value < -latestMaxPx * 0.45f || vx < -480f)
                            val target = if (shouldReveal) -latestMaxPx else 0f
                            latestOnOpenChange(if (shouldReveal) rowKey else null)
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = target,
                                    initialVelocity = vx,
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                                )
                            }
                        }
                    }
                },
        ) {
            content(offsetX.value < -latestMaxPx * 0.2f, closeMenu)
        }
    }
}

@Composable
private fun SwipeActionIconPill(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    backgroundColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(backgroundColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun HabitBentoGrid(
    habits: List<HabitProgressItem>,
    onPunch: (HabitProgressItem) -> Unit,
    onLongPress: (HabitProgressItem) -> Unit,
) {
    if (habits.size == 1) {
        val single = habits.first()
        key(single.habit.id) {
            HabitBentoTile(
                item = single,
                modifier = Modifier.fillMaxWidth(),
                onPunch = { onPunch(single) },
                onLongPress = { onLongPress(single) },
            )
        }
        return
    }

    val rows = remember(habits) { habits.chunked(2) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { item ->
                    key(item.habit.id) {
                        HabitBentoTile(
                            item = item,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onPunch = { onPunch(item) },
                            onLongPress = { onLongPress(item) },
                        )
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private data class HabitFloatToast(
    val id: Long,
    val text: String,
    val isDone: Boolean,
    val jitterDp: Float,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HabitBentoTile(
    item: HabitProgressItem,
    modifier: Modifier = Modifier,
    onPunch: () -> Unit,
    onLongPress: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val softAccent = softCheckinAccent(isDark)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, targetScale = 0.965f)

    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
        label = "habitTileProgress",
    )
    val stampPopScale = remember { Animatable(1f) }
    val rippleProgress = remember { Animatable(0f) }
    val floatToasts = remember(item.habit.id) { mutableStateListOf<HabitFloatToast>() }
    var nextToastId by remember(item.habit.id) { mutableLongStateOf(0L) }
    var previousValue by remember(item.habit.id) { mutableStateOf(item.currentValue) }
    var previousCompleted by remember(item.habit.id) { mutableStateOf(item.isCompleted) }

    LaunchedEffect(item.currentValue, item.isCompleted) {
        if (item.currentValue > previousValue) {
            val delta = item.currentValue - previousValue
            val becameDone = item.isCompleted && !previousCompleted
            val toastId = ++nextToastId
            val toastText = if (becameDone) {
                "月满今朝"
            } else {
                "日积 +${DailyCheckinDefaults.formatNumber(delta)}"
            }
            val jitter = ((toastId % 5L).toInt() - 2) * 3.5f
            floatToasts.add(
                HabitFloatToast(
                    id = toastId,
                    text = toastText,
                    isDone = becameDone,
                    jitterDp = jitter,
                ),
            )

            stampPopScale.snapTo(0.80f)
            launch {
                stampPopScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.52f, stiffness = 520f),
                )
            }
            rippleProgress.snapTo(0f)
            launch {
                rippleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = if (becameDone) 540 else 440,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
        }
        previousValue = item.currentValue
        previousCompleted = item.isCompleted
    }

    val tileShape = RoundedCornerShape(18.dp)
    val tileSurface = clearGlassTint(isDark, lightAlpha = 0.48f, darkAlpha = 0.06f)
    val tileBorder = if (item.isCompleted) {
        softAccent.copy(alpha = if (isDark) 0.42f else 0.36f)
    } else {
        Color.White.copy(alpha = if (isDark) 0.11f else 0.76f)
    }
    val fillAlpha = when {
        item.isCompleted -> if (isDark) 0.22f else 0.17f
        else -> if (isDark) 0.14f else 0.12f
    }

    Box(
        modifier = modifier
            .heightIn(min = 90.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(tileShape)
                .background(tileSurface)
                .border(width = 0.85.dp, color = tileBorder, shape = tileShape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onPunch,
                    onLongClick = onLongPress,
                ),
        ) {
            // 整卡底层琉璃流光充能层
            if (animatedProgress > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedProgress)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    softAccent.copy(alpha = fillAlpha * 0.62f),
                                    softAccent.copy(alpha = fillAlpha),
                                ),
                            ),
                        ),
                ) {
                    if (animatedProgress < 0.99f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .width(0.75.dp)
                                .background(softAccent.copy(alpha = if (isDark) 0.30f else 0.24f)),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = item.habit.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = item.habit.periodType.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = colors.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1,
                        )
                    }

                    HabitInkMoonBadge(
                        progress = animatedProgress,
                        isCompleted = item.isCompleted,
                        accentColor = softAccent,
                        isDark = isDark,
                        popScale = stampPopScale.value,
                        rippleProgress = rippleProgress.value,
                    )
                }

                Spacer(Modifier.height(12.dp))

                val curText = DailyCheckinDefaults.formatNumber(item.currentValue)
                val tarText = DailyCheckinDefaults.formatNumber(item.habit.targetValue)
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = curText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.Bold,
                        color = if (item.isCompleted) softAccent else colors.onSurface,
                    )
                    Text(
                        text = "/$tarText ${item.habit.unit}".trimEnd(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = colors.onSurfaceVariant.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 1.dp),
                    )
                }
            }
        }

        // 无裁剪诗意飘字层：紧贴月相上方飘出（日积 +1 / 月满今朝）
        floatToasts.forEach { toast ->
            key(toast.id) {
                HabitFloatingMeritToast(
                    toast = toast,
                    accentColor = softAccent,
                    isDark = isDark,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp),
                    onFinished = { floatToasts.removeAll { it.id == toast.id } },
                )
            }
        }
    }
}

@Composable
private fun HabitFloatingMeritToast(
    toast: HabitFloatToast,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(toast.id) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 780, easing = FastOutSlowInEasing),
        )
        onFinished()
    }

    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.88f)
    Text(
        text = toast.text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = if (toast.isDone) 12.5.sp else 11.5.sp,
            fontFeatureSettings = "tnum",
            shadow = Shadow(
                color = shadowColor,
                offset = Offset(0f, 1f),
                blurRadius = 6f,
            ),
        ),
        fontWeight = FontWeight.SemiBold,
        color = accentColor,
        maxLines = 1,
        modifier = modifier.graphicsLayer {
            val t = progress.value
            translationX = toast.jitterDp.dp.toPx()
            translationY = (4.dp - 34.dp * t).toPx()
            val scale = when {
                t < 0.20f -> 0.84f + (t / 0.20f) * 0.20f
                else -> 1.04f - ((t - 0.20f) / 0.80f) * 0.08f
            }
            scaleX = scale
            scaleY = scale
            alpha = when {
                t < 0.16f -> t / 0.16f
                t < 0.62f -> 1f
                else -> (1f - t) / 0.38f
            }.coerceIn(0f, 1f)
        },
    )
}

private data class LunarMariaPaths(
    val inkVeil: Path,
    val leftMaria: Path,
    val rightMaria: Path,
    val crisium: Path,
    val southSea: Path,
)

private fun buildLunarMariaPaths(): LunarMariaPaths {
    val inkVeil = Path().apply {
        moveTo(6.0f, 11.5f)
        cubicTo(9.5f, 9.2f, 14.2f, 10.4f, 17.6f, 12.4f)
        cubicTo(20.2f, 14.0f, 21.2f, 17.6f, 18.5f, 20.4f)
        cubicTo(14.5f, 22.0f, 8.2f, 20.5f, 6.2f, 16.2f)
        close()
    }
    val leftMaria = Path().apply {
        moveTo(8.2f, 9.4f)
        cubicTo(9.6f, 7.8f, 12.1f, 7.6f, 13.0f, 9.0f)
        cubicTo(13.5f, 9.8f, 12.6f, 11.1f, 13.2f, 12.0f)
        cubicTo(13.8f, 12.9f, 12.2f, 14.3f, 11.4f, 14.8f)
        cubicTo(10.7f, 15.2f, 11.2f, 16.5f, 10.1f, 17.2f)
        cubicTo(8.8f, 18.0f, 6.8f, 16.8f, 6.4f, 14.8f)
        cubicTo(6.0f, 12.8f, 6.9f, 10.8f, 8.2f, 9.4f)
        close()
    }
    val rightMaria = Path().apply {
        moveTo(14.4f, 9.5f)
        cubicTo(15.6f, 8.6f, 17.6f, 9.0f, 18.2f, 10.4f)
        cubicTo(18.7f, 11.5f, 17.8f, 12.3f, 18.6f, 13.3f)
        cubicTo(19.4f, 14.3f, 18.5f, 16.0f, 17.0f, 16.1f)
        cubicTo(15.8f, 16.2f, 15.6f, 14.8f, 14.6f, 14.3f)
        cubicTo(13.7f, 13.8f, 13.6f, 12.5f, 14.3f, 11.7f)
        cubicTo(14.9f, 11.0f, 13.5f, 10.2f, 14.4f, 9.5f)
        close()
    }
    val crisium = Path().apply {
        moveTo(19.5f, 10.6f)
        cubicTo(20.3f, 10.3f, 21.1f, 11.0f, 20.9f, 11.9f)
        cubicTo(20.7f, 12.6f, 19.7f, 12.7f, 19.2f, 12.1f)
        cubicTo(18.8f, 11.5f, 18.9f, 10.8f, 19.5f, 10.6f)
        close()
    }
    val southSea = Path().apply {
        moveTo(11.4f, 16.8f)
        cubicTo(12.5f, 16.2f, 14.2f, 16.6f, 14.6f, 17.6f)
        cubicTo(14.9f, 18.5f, 13.6f, 19.3f, 12.3f, 18.9f)
        cubicTo(11.1f, 18.5f, 10.6f, 17.3f, 11.4f, 16.8f)
        close()
    }
    return LunarMariaPaths(inkVeil, leftMaria, rightMaria, crisium, southSea)
}

@Composable
private fun HabitInkMoonBadge(
    progress: Float,
    isCompleted: Boolean,
    accentColor: Color,
    isDark: Boolean,
    popScale: Float,
    rippleProgress: Float,
) {
    val p = if (isCompleted) 1f else progress.coerceIn(0f, 1f)
    val trackBg = accentColor.copy(alpha = if (isDark) 0.14f else 0.13f)
    val trackStroke = if (isDark) Color.White.copy(alpha = 0.20f) else accentColor.copy(alpha = 0.30f)
    val mariaBase = if (isDark) Color(0xFF121016) else Color(0xFF161218)
    val mariaColor = mariaBase.copy(alpha = if (isDark) 0.24f else 0.19f)
    val mariaSoftColor = mariaBase.copy(alpha = if (isDark) 0.15f else 0.13f)
    val mariaPaths = remember { buildLunarMariaPaths() }
    val phasePath = remember { Path() }

    Box(
        modifier = Modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = popScale
                scaleY = popScale
            },
        contentAlignment = Alignment.Center,
    ) {
        if (rippleProgress in 0.001f..0.999f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 0.82f + rippleProgress * 0.96f
                        scaleX = s
                        scaleY = s
                        alpha = (1f - rippleProgress) * if (isCompleted) 0.62f else 0.42f
                    }
                    .border(width = 1.3.dp, color = accentColor, shape = CircleShape),
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val unit = size.minDimension / 28f
            val cx = size.width / 2f
            val cy = size.height / 2f
            val moonR = 8.5f * unit

            // D3 满月外圈柔晕
            if (p >= 0.999f) {
                drawCircle(
                    color = accentColor.copy(alpha = if (isDark) 0.16f else 0.12f),
                    radius = moonR + 2.6f * unit,
                    center = Offset(cx, cy),
                )
            }

            if (p <= 0.01f) {
                // 新月未始：细虚线圆环
                drawCircle(
                    color = trackStroke,
                    radius = moonR,
                    center = Offset(cx, cy),
                    style = Stroke(
                        width = 1.3f * unit,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.4f * unit, 2.2f * unit)),
                    ),
                )
            } else {
                // 月盘底色
                drawCircle(
                    color = trackBg,
                    radius = moonR,
                    center = Offset(cx, cy),
                )

                // 构建真实几何月相裁剪路径
                phasePath.reset()
                if (p >= 0.999f) {
                    phasePath.addOval(Rect(cx - moonR, cy - moonR, cx + moonR, cy + moonR))
                } else {
                    phasePath.moveTo(cx, cy - moonR)
                    phasePath.arcTo(
                        rect = Rect(cx - moonR, cy - moonR, cx + moonR, cy + moonR),
                        startAngleDegrees = -90f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false,
                    )
                    val termRx = kotlin.math.abs(1f - 2f * p) * moonR
                    if (termRx < 0.15f) {
                        phasePath.lineTo(cx, cy - moonR)
                    } else {
                        val sweepInner = if (p < 0.5f) -180f else 180f
                        phasePath.arcTo(
                            rect = Rect(cx - termRx, cy - moonR, cx + termRx, cy + moonR),
                            startAngleDegrees = 90f,
                            sweepAngleDegrees = sweepInner,
                            forceMoveTo = false,
                        )
                    }
                    phasePath.close()
                }

                // 渲染亮面与水墨叠韵月海
                drawPath(path = phasePath, color = accentColor)
                clipPath(phasePath) {
                    withTransform({
                        translate(left = cx - 14f * unit, top = cy - 14f * unit)
                        scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero)
                    }) {
                        drawPath(path = mariaPaths.inkVeil, color = mariaSoftColor)
                        drawPath(path = mariaPaths.leftMaria, color = mariaColor)
                        drawPath(path = mariaPaths.rightMaria, color = mariaColor)
                        drawPath(path = mariaPaths.crisium, color = mariaColor)
                        drawPath(path = mariaPaths.southSea, color = mariaSoftColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitActionSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    item: HabitProgressItem,
    onDismiss: () -> Unit,
    onAdjustValue: () -> Unit,
    onUndoToday: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var confirmDelete by remember(item.habit.id, visible) { mutableStateOf(false) }

    val curText = DailyCheckinDefaults.formatNumber(item.currentValue)
    val tarText = DailyCheckinDefaults.formatNumber(item.habit.targetValue)
    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = item.habit.name,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "${item.habit.periodType.label}目标 · 当前 $curText/$tarText ${item.habit.unit}".trim(),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = colors.onSurfaceVariant,
            )

            if (item.habit.trackingMode == HabitTrackingMode.VALUE) {
                FrostedGlassButton(
                    text = "记录进度数值",
                    onClick = onAdjustValue,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (item.todayCompleted) {
                FrostedGlassButton(
                    text = "撤销今日打卡",
                    tone = FrostedButtonTone.Neutral,
                    onClick = onUndoToday,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            FrostedGlassButton(
                text = if (confirmDelete) "再点一次确认删除" else "删除该习惯",
                tone = FrostedButtonTone.Destructive,
                onClick = {
                    if (!confirmDelete) {
                        confirmDelete = true
                    } else {
                        confirmDelete = false
                        onDelete()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun LifeEventActionSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    item: LifeEventView,
    onDismiss: () -> Unit,
    onMarkToday: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var confirmDelete by remember(item.event.id, visible) { mutableStateOf(false) }
    val threshold = item.event.thresholdDays.coerceAtLeast(1)

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = item.event.name,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "每 $threshold 天提醒 · 上次记录距今 ${item.daysAgo} 天",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = colors.onSurfaceVariant,
            )

            if (item.daysAgo > 0L) {
                FrostedGlassButton(
                    text = "记录今天发生（重置周期）",
                    onClick = onMarkToday,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            FrostedGlassButton(
                text = if (confirmDelete) "再点一次确认删除" else "删除该足迹",
                tone = FrostedButtonTone.Destructive,
                onClick = {
                    if (!confirmDelete) {
                        confirmDelete = true
                    } else {
                        confirmDelete = false
                        onDelete()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TodoRow(
    todo: DailyTodo,
    pendingView: TodoItemView?,
    rowKey: String,
    openedSwipeKey: String?,
    onSwipeOpenChange: (String?) -> Unit,
    hasDivider: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val softAccent = softCheckinAccent(isDark)
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, targetScale = 0.97f)
    val checkScale by animateFloatAsState(
        targetValue = if (todo.completed) 1f else 0.96f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "todoCheckScale",
    )

    val dueLabel = when {
        todo.completed || pendingView == null -> ""
        pendingView.isOverdue -> "逾期 ${pendingView.overdueDays} 天"
        pendingView.isToday -> "今天"
        !pendingView.hasDueDate -> ""
        else -> {
            val daysUntil = (-pendingView.overdueDays).coerceAtLeast(1L)
            if (daysUntil <= 7L) {
                "${daysUntil}天后"
            } else {
                DailyCheckinDefaults.parseLocalDateOrNull(todo.dueDate)
                    ?.format(DateTimeFormatter.ofPattern("MM/dd"))
                    ?: todo.dueDate
            }
        }
    }
    val dueColor = when {
        pendingView?.isOverdue == true -> colors.error.copy(alpha = 0.82f)
        pendingView?.isToday == true -> softAccent
        else -> colors.onSurfaceVariant
    }
    val ringBorderColor = when {
        pendingView?.isOverdue == true -> colors.error.copy(alpha = 0.58f)
        else -> softAccent.copy(alpha = 0.46f)
    }

    SwipeRevealRow(
        rowKey = rowKey,
        openedRowKey = openedSwipeKey,
        onOpenChange = onSwipeOpenChange,
        actionsWidthDp = 40,
        actions = { close ->
            SwipeActionIconPill(
                icon = HugeIcons.Delete02,
                contentDescription = "删除待办",
                tint = colors.error,
                backgroundColor = colors.error.copy(alpha = 0.14f),
                onClick = {
                    close()
                    onDelete()
                },
            )
        },
    ) { isRevealed, close ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = {
                        if (isRevealed) close() else onToggle()
                    },
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!todo.completed && pendingView?.isOverdue == true) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(16.dp)
                            .clip(CircleShape)
                            .background(colors.error.copy(alpha = 0.72f)),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                        }
                        .clip(CircleShape)
                        .background(
                            if (todo.completed) softAccent.copy(alpha = if (isDark) 0.72f else 0.76f) else Color.Transparent,
                        )
                        .then(
                            if (!todo.completed) {
                                Modifier.border(1.4.dp, ringBorderColor, CircleShape)
                            } else {
                                Modifier.border(
                                    0.75.dp,
                                    Color.White.copy(alpha = if (isDark) 0.30f else 0.65f),
                                    CircleShape,
                                )
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (todo.completed) {
                        Icon(
                            imageVector = HugeIcons.Tick01,
                            contentDescription = null,
                            tint = if (isDark) colors.onPrimary else Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }

                Text(
                    text = todo.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDecoration = if (todo.completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    fontWeight = if (todo.completed) FontWeight.Normal else FontWeight.Medium,
                    color = colors.onSurface.copy(alpha = if (todo.completed) 0.42f else 1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                if (dueLabel.isNotEmpty()) {
                    Text(
                        text = dueLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.Medium,
                        color = dueColor,
                    )
                }
            }

            if (hasDivider) {
                HorizontalDivider(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 32.dp),
                    thickness = 0.5.dp,
                    color = tokens.hairlineDivider,
                )
            }
        }
    }
}

@Composable
private fun LifeEventBentoGrid(
    events: List<LifeEventView>,
    onMarkToday: (LifeEventView) -> Unit,
    onLongPress: (LifeEventView) -> Unit,
) {
    if (events.size == 1) {
        val single = events.first()
        key(single.event.id) {
            LifeEventBentoTile(
                item = single,
                modifier = Modifier.fillMaxWidth(),
                onMarkToday = { onMarkToday(single) },
                onLongPress = { onLongPress(single) },
            )
        }
        return
    }

    val rows = remember(events) { events.chunked(2) }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                rowItems.forEach { ev ->
                    key(ev.event.id) {
                        LifeEventBentoTile(
                            item = ev,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onMarkToday = { onMarkToday(ev) },
                            onLongPress = { onLongPress(ev) },
                        )
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LifeEventBentoTile(
    item: LifeEventView,
    modifier: Modifier = Modifier,
    onMarkToday: () -> Unit,
    onLongPress: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val softAccent = softCheckinAccent(isDark)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, targetScale = 0.965f)

    val threshold = item.event.thresholdDays.coerceAtLeast(1)
    val ratio = (item.daysAgo.toFloat() / threshold.toFloat()).coerceIn(0f, 1f)
    val recordedToday = item.daysAgo <= 0L
    val isOverdue = item.daysAgo > threshold
    val isDue = item.daysAgo == threshold.toLong()
    val isNear = !isOverdue && !isDue && ratio >= 0.75f

    val resetPopScale = remember { Animatable(1f) }
    var previousDaysAgo by remember(item.event.id) { mutableStateOf(item.daysAgo) }
    LaunchedEffect(item.daysAgo) {
        if (item.daysAgo == 0L && previousDaysAgo > 0L) {
            resetPopScale.snapTo(0.92f)
            resetPopScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 480f),
            )
        }
        previousDaysAgo = item.daysAgo
    }

    val statusText = when {
        recordedToday -> "今天已记"
        isOverdue -> "超期 ${item.daysAgo - threshold} 天"
        isDue -> "今天到期"
        else -> "还剩 ${threshold - item.daysAgo} 天"
    }
    val statusColor = when {
        recordedToday -> colors.onSurfaceVariant.copy(alpha = 0.70f)
        isOverdue -> colors.error.copy(alpha = 0.88f)
        isDue || isNear -> softAccent
        else -> colors.onSurfaceVariant
    }
    val tileSurface = when {
        isOverdue -> colors.error.copy(alpha = if (isDark) 0.14f else 0.08f)
        isDue -> softAccent.copy(alpha = if (isDark) 0.14f else 0.10f)
        else -> clearGlassTint(isDark, lightAlpha = 0.46f, darkAlpha = 0.06f)
    }
    val tileBorder = when {
        isOverdue -> colors.error.copy(alpha = if (isDark) 0.36f else 0.28f)
        isDue -> softAccent.copy(alpha = if (isDark) 0.36f else 0.30f)
        else -> Color.White.copy(alpha = if (isDark) 0.10f else 0.74f)
    }
    val tileShape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .heightIn(min = 74.dp)
            .graphicsLayer {
                val s = pressScale * resetPopScale.value
                scaleX = s
                scaleY = s
            }
            .clip(tileShape)
            .background(tileSurface)
            .border(width = 0.85.dp, color = tileBorder, shape = tileShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onMarkToday,
                onLongClick = onLongPress,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = item.event.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                )
                Text(
                    text = "/${threshold}天",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = colors.onSurfaceVariant.copy(alpha = 0.65f),
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor,
                    maxLines = 1,
                )
                Icon(
                    imageVector = if (recordedToday) HugeIcons.Tick01 else HugeIcons.ArrowReloadHorizontal,
                    contentDescription = if (recordedToday) "今日已记录" else "重置周期为今天",
                    tint = if (recordedToday) {
                        colors.onSurfaceVariant.copy(alpha = 0.45f)
                    } else {
                        statusColor.copy(alpha = 0.82f)
                    },
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyCheckinStatsSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    overview: DailyCheckinOverview,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current

    val active28Days = remember(overview.heatmap28Days) {
        overview.heatmap28Days.count { it.count > 0 }
    }
    val totalHabits = overview.habits.size
    val targetRate = if (totalHabits == 0) 0f else overview.completedHabitsCount.toFloat() / totalHabits
    var revealStarted by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        revealStarted = visible
    }

    val animatedRate by animateFloatAsState(
        targetValue = if (revealStarted) targetRate else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "statsRateBar",
    )

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "打卡统计",
        onDismissRequest = onDismiss,
    ) {
        // 顶部左右两张统计卡：近 28 天活跃 + 今日习惯达成（强制等高对齐）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(18.dp),
                color = clearGlassTint(isDark, lightAlpha = 0.56f, darkAlpha = 0.08f),
                border = BorderStroke(0.8.dp, tokens.glassBorderBrush),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "近 28 天活跃",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = active28Days.toString(),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "天",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(18.dp),
                color = clearGlassTint(isDark, lightAlpha = 0.56f, darkAlpha = 0.08f),
                border = BorderStroke(0.8.dp, tokens.glassBorderBrush),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "今日习惯",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                        Text(
                            text = "${(targetRate * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accentHighlight,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(softCheckinTrackColor(isDark)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedRate)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(softCheckinAccent(isDark).copy(alpha = 0.80f)),
                        )
                    }
                }
            }
        }

        // 按真实星期一至星期日对齐的近 28 天热力网格（支持轻点查看单日详情）
        var selectedCell by remember(visible) { mutableStateOf<HeatmapDayCell?>(null) }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = clearGlassTint(isDark, lightAlpha = 0.56f, darkAlpha = 0.08f),
            border = BorderStroke(0.8.dp, tokens.glassBorderBrush),
        ) {
            val weekdays = remember { listOf("一", "二", "三", "四", "五", "六", "日") }
            val maxCount = (overview.heatmap28Days.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
            val emptyTileBg = if (isDark) Color.White.copy(alpha = 0.05f) else colors.onSurface.copy(alpha = 0.05f)

            val alignedWeeks = remember(overview.heatmap28Days) {
                val list = overview.heatmap28Days
                if (list.isEmpty()) {
                    emptyList()
                } else {
                    val leadingEmpty = (list.first().date.dayOfWeek.value - 1).coerceIn(0, 6)
                    val padded = buildList<HeatmapDayCell?> {
                        repeat(leadingEmpty) { add(null) }
                        addAll(list)
                        val trailing = (7 - size % 7) % 7
                        repeat(trailing) { add(null) }
                    }
                    padded.chunked(7)
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    weekdays.forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                alignedWeeks.forEachIndexed { rowIdx, week ->
                    var rowVisible by remember(visible) { mutableStateOf(false) }
                    LaunchedEffect(visible) {
                        if (visible) {
                            delay(rowIdx * 16L)
                            rowVisible = true
                        }
                    }
                    val rowAlpha by animateFloatAsState(
                        targetValue = if (rowVisible) 1f else 0f,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        label = "heatmapRowAlpha",
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = rowAlpha },
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        week.forEach { cell ->
                            if (cell == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f),
                                )
                            } else {
                                val levelAlpha = when {
                                    cell.count <= 0 -> 0f
                                    else -> {
                                        val ratio = cell.count.toFloat() / maxCount.toFloat()
                                        when {
                                            ratio <= 0.25f -> 0.20f
                                            ratio <= 0.50f -> 0.40f
                                            ratio <= 0.75f -> 0.62f
                                            else -> 0.86f
                                        }
                                    }
                                }
                                val cellBg = if (cell.count == 0) {
                                    emptyTileBg
                                } else {
                                    tokens.accentHighlight.copy(alpha = levelAlpha)
                                }
                                val isToday = cell.date == overview.date
                                val isSelected = selectedCell?.date == cell.date
                                val isMonthStart = cell.date.dayOfMonth == 1

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(cellBg)
                                        .then(
                                            when {
                                                isSelected -> Modifier.border(
                                                    width = 1.6.dp,
                                                    color = colors.onSurface.copy(alpha = 0.72f),
                                                    shape = RoundedCornerShape(9.dp),
                                                )
                                                isToday -> Modifier.border(
                                                    width = 1.4.dp,
                                                    color = tokens.accentHighlight,
                                                    shape = RoundedCornerShape(9.dp),
                                                )
                                                else -> Modifier
                                            },
                                        )
                                        .clickable {
                                            selectedCell = if (isSelected) null else cell
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val cellLabel = when {
                                        isMonthStart -> "${cell.date.monthValue}/1"
                                        isToday -> "今"
                                        else -> ""
                                    }
                                    if (cellLabel.isNotEmpty()) {
                                        Text(
                                            text = cellLabel,
                                            fontSize = 10.sp,
                                            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Medium,
                                            color = when {
                                                levelAlpha >= 0.6f -> colors.onPrimary
                                                isToday -> tokens.accentHighlight
                                                else -> colors.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                selectedCell?.let { picked ->
                    val weekText = picked.date.format(DateTimeFormatter.ofPattern("E", Locale.SIMPLIFIED_CHINESE))
                    val detailText = if (picked.count > 0) {
                        "${picked.date.monthValue} 月 ${picked.date.dayOfMonth} 日（$weekText）· 打卡 ${picked.count} 次"
                    } else {
                        "${picked.date.monthValue} 月 ${picked.date.dayOfMonth} 日（$weekText）· 暂无打卡记录"
                    }
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCheckinItemSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    mode: CheckinCreateMode,
    today: LocalDate,
    onDismiss: () -> Unit,
    onCreateHabit: (String, HabitPeriod, HabitTrackingMode, Double, String) -> Unit,
    onCreateTodo: (String, LocalDate?, TodoPriority) -> Unit,
    onCreateLifeEvent: (String, LocalDate, Int, String) -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme

    var habitName by remember { mutableStateOf("") }
    var habitPeriod by remember { mutableStateOf(HabitPeriod.DAY) }
    var habitTrackingMode by remember { mutableStateOf(HabitTrackingMode.COUNT) }
    var habitTargetText by remember { mutableStateOf("1") }
    var habitUnit by remember { mutableStateOf("次") }

    var todoTitle by remember { mutableStateOf("") }
    var todoDueDate by remember { mutableStateOf<LocalDate?>(today) }
    var todoCustomDateMode by remember { mutableStateOf(false) }

    var eventName by remember { mutableStateOf("") }
    var eventOccurredDate by remember { mutableStateOf(today) }
    var eventCustomDateMode by remember { mutableStateOf(false) }
    var eventThresholdOverride by remember { mutableStateOf<Int?>(null) }
    var eventCustomThresholdMode by remember { mutableStateOf(false) }
    var eventCustomThresholdInput by remember { mutableStateOf("") }
    var eventNote by remember { mutableStateOf("") }

    var showTodoDatePicker by remember { mutableStateOf(false) }
    var showEventDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(visible, mode) {
        if (visible) {
            habitName = ""
            habitPeriod = HabitPeriod.DAY
            habitTrackingMode = HabitTrackingMode.COUNT
            habitTargetText = "1"
            habitUnit = "次"

            todoTitle = ""
            todoDueDate = today
            todoCustomDateMode = false

            eventName = ""
            eventOccurredDate = today
            eventCustomDateMode = false
            eventThresholdOverride = null
            eventCustomThresholdMode = false
            eventCustomThresholdInput = ""
            eventNote = ""

            showTodoDatePicker = false
            showEventDatePicker = false
        }
    }

    val resolvedThreshold = (eventThresholdOverride ?: DailyCheckinDefaults.resolveThresholdDays(eventName, eventNote))
        .coerceIn(1, 365)

    val sheetTitle = when (mode) {
        CheckinCreateMode.HABIT -> "新建习惯"
        CheckinCreateMode.TODO -> "新建待办"
        CheckinCreateMode.LIFE_EVENT -> "记下生活足迹"
    }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = sheetTitle,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (mode) {
                CheckinCreateMode.HABIT -> {
                    FrostedTextField(
                        value = habitName,
                        onValueChange = { habitName = it },
                        placeholder = "例如：早起喝温水、阅读技术文档",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "打卡周期",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                        FrostedSegmentedControl(
                            options = HabitPeriod.entries,
                            selectedOption = habitPeriod,
                            labelOf = { it.label },
                            onSelect = { habitPeriod = it },
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FrostedSelectChip(
                            label = "按次数",
                            selected = habitTrackingMode == HabitTrackingMode.COUNT,
                            showTickWhenSelected = true,
                            onClick = {
                                habitTrackingMode = HabitTrackingMode.COUNT
                                if (habitUnit.isBlank() || habitUnit == "分钟") habitUnit = "次"
                            },
                        )
                        FrostedSelectChip(
                            label = "按数值",
                            selected = habitTrackingMode == HabitTrackingMode.VALUE,
                            showTickWhenSelected = true,
                            onClick = {
                                habitTrackingMode = HabitTrackingMode.VALUE
                                if (habitUnit == "次") habitUnit = "分钟"
                            },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FrostedTextField(
                            value = habitTargetText,
                            onValueChange = { habitTargetText = it },
                            label = "目标量",
                            placeholder = "1",
                            keyboardType = KeyboardType.Decimal,
                            showClearButton = false,
                            modifier = Modifier.weight(1f),
                        )
                        FrostedTextField(
                            value = habitUnit,
                            onValueChange = { habitUnit = it },
                            label = "单位",
                            placeholder = "次/杯/分钟",
                            showClearButton = false,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(Modifier.height(2.dp))
                    FrostedGlassButton(
                        text = "添加到今日习惯",
                        enabled = habitName.isNotBlank(),
                        onClick = {
                            val target = habitTargetText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
                            onCreateHabit(habitName, habitPeriod, habitTrackingMode, target, habitUnit)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                CheckinCreateMode.TODO -> {
                    FrostedTextField(
                        value = todoTitle,
                        onValueChange = { todoTitle = it },
                        placeholder = "准备做什么？例如：核对滤波电容参数",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val todoPresets = remember(today) {
                        listOf(
                            today to "今天",
                            today.plusDays(1) to "明天",
                            today.plusDays(3) to "3天后",
                            today.plusDays(7) to "一周后",
                            null to "无截止日",
                        )
                    }
                    val dueStatusText = todoDueDate?.let { date ->
                        val diff = ChronoUnit.DAYS.between(today, date)
                        val formatted = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                        when {
                            diff == 0L -> "今天（$formatted）"
                            diff > 0L -> "$formatted（${diff}天后）"
                            else -> "$formatted（已过去${-diff}天）"
                        }
                    } ?: "无截止日"

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "截止时间",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            Text(
                                text = dueStatusText,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                color = tokens.accentHighlight,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            todoPresets.forEach { (dateOption, label) ->
                                val selected = !todoCustomDateMode && todoDueDate == dateOption
                                FrostedSelectChip(
                                    label = label,
                                    selected = selected,
                                    onClick = {
                                        todoDueDate = dateOption
                                        todoCustomDateMode = false
                                    },
                                )
                            }
                            val customSelected = todoCustomDateMode ||
                                todoPresets.none { (dateOption, _) -> dateOption == todoDueDate }
                            FrostedSelectChip(
                                label = "自定义日期",
                                selected = customSelected,
                                onClick = { showTodoDatePicker = true },
                            )
                        }
                    }

                    Spacer(Modifier.height(2.dp))
                    FrostedGlassButton(
                        text = "添加到待办清单",
                        enabled = todoTitle.isNotBlank(),
                        onClick = { onCreateTodo(todoTitle, todoDueDate, TodoPriority.MEDIUM) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                CheckinCreateMode.LIFE_EVENT -> {
                    FrostedTextField(
                        value = eventName,
                        onValueChange = { eventName = it },
                        placeholder = "例如：洗头、换床单、换牙刷头",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val cyclePresets = remember {
                        listOf(
                            1 to "每天",
                            2 to "2天",
                            3 to "3天",
                            7 to "每周",
                            14 to "两周",
                            30 to "每月",
                        )
                    }
                    val isPresetCycle = !eventCustomThresholdMode && cyclePresets.any { it.first == resolvedThreshold }

                    // 周期选择：高频快选 + 自定义输入
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "提醒周期",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            Text(
                                text = "每 $resolvedThreshold 天",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                color = tokens.accentHighlight,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            cyclePresets.forEach { (days, label) ->
                                FrostedSelectChip(
                                    label = label,
                                    selected = isPresetCycle && resolvedThreshold == days,
                                    onClick = {
                                        eventThresholdOverride = days
                                        eventCustomThresholdMode = false
                                    },
                                )
                            }
                            FrostedSelectChip(
                                label = "自定义",
                                selected = !isPresetCycle,
                                onClick = {
                                    eventCustomThresholdMode = true
                                    eventCustomThresholdInput = resolvedThreshold.toString()
                                },
                            )
                        }

                        if (!isPresetCycle) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "每",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                                FrostedTextField(
                                    value = eventCustomThresholdInput,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(3)
                                        eventCustomThresholdInput = digits
                                        digits.toIntOrNull()?.takeIf { it > 0 }?.let {
                                            eventThresholdOverride = it.coerceIn(1, 365)
                                        }
                                    },
                                    placeholder = "90",
                                    keyboardType = KeyboardType.Number,
                                    textAlign = TextAlign.Center,
                                    showClearButton = false,
                                    modifier = Modifier.width(88.dp),
                                )
                                Text(
                                    text = "天提醒一次（如 90 天换刷头）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // 最近一次发生：快选 + 自定义日期选择
                    val daysAgo = ChronoUnit.DAYS.between(eventOccurredDate, today).coerceAtLeast(0L)
                    val datePresets = remember(today) {
                        listOf(
                            today to "今天",
                            today.minusDays(1) to "昨天",
                            today.minusDays(2) to "前天",
                        )
                    }
                    val occurredSummary = buildString {
                        append(if (daysAgo == 0L) "今天" else "${daysAgo} 天前")
                        append("（${eventOccurredDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}）")
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "最近一次发生",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            Text(
                                text = occurredSummary,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                color = tokens.accentHighlight,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            datePresets.forEach { (presetDate, label) ->
                                val selected = !eventCustomDateMode && eventOccurredDate == presetDate
                                FrostedSelectChip(
                                    label = label,
                                    selected = selected,
                                    onClick = {
                                        eventOccurredDate = presetDate
                                        eventCustomDateMode = false
                                    },
                                )
                            }
                            val customDateSelected = eventCustomDateMode ||
                                datePresets.none { (presetDate, _) -> presetDate == eventOccurredDate }
                            FrostedSelectChip(
                                label = "自定义日期",
                                selected = customDateSelected,
                                onClick = { showEventDatePicker = true },
                            )
                        }
                    }

                    FrostedTextField(
                        value = eventNote,
                        onValueChange = { eventNote = it },
                        placeholder = "备注（选填）",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(2.dp))
                    FrostedGlassButton(
                        text = "保存足迹",
                        enabled = eventName.isNotBlank(),
                        onClick = {
                            onCreateLifeEvent(eventName, eventOccurredDate, resolvedThreshold, eventNote)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    FrostedDatePickerDialog(
        visible = visible && showTodoDatePicker,
        initialDate = todoDueDate ?: today,
        onDismiss = { showTodoDatePicker = false },
        onConfirm = { picked ->
            todoDueDate = picked
            todoCustomDateMode = true
            showTodoDatePicker = false
        },
    )

    FrostedDatePickerDialog(
        visible = visible && showEventDatePicker,
        initialDate = eventOccurredDate,
        maxDate = today,
        onDismiss = { showEventDatePicker = false },
        onConfirm = { picked ->
            eventOccurredDate = if (picked.isAfter(today)) today else picked
            eventCustomDateMode = true
            showEventDatePicker = false
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitValueAdjustSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    item: HabitProgressItem,
    onDismiss: () -> Unit,
    onAddDelta: (Double) -> Unit,
    onUndoToday: () -> Unit,
) {
    var customInput by remember { mutableStateOf("") }
    LaunchedEffect(visible, item.habit.id) {
        if (visible) {
            customInput = ""
        }
    }

    val cur = DailyCheckinDefaults.formatNumber(item.currentValue)
    val target = DailyCheckinDefaults.formatNumber(item.habit.targetValue)

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "${item.habit.name}（$cur/$target ${item.habit.unit}）".trim(),
        onDismissRequest = onDismiss,
    ) {
        val quickSteps = remember(item.habit.targetValue) {
            val t = item.habit.targetValue
            when {
                t <= 10.0 -> listOf(1.0, 2.0, 5.0, 10.0)
                t <= 100.0 -> listOf(1.0, 5.0, 10.0, 20.0)
                t <= 1000.0 -> listOf(10.0, 50.0, 100.0, 250.0)
                else -> listOf(100.0, 250.0, 500.0, 1000.0)
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            quickSteps.forEachIndexed { idx, step ->
                val label = "+${DailyCheckinDefaults.formatNumber(step)} ${item.habit.unit}".trim()
                FrostedGlassPill(
                    emphasized = idx == 0,
                    onClick = { onAddDelta(step) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedTextField(
                value = customInput,
                onValueChange = { customInput = it },
                placeholder = "输入本次数值 (${item.habit.unit})",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
            FrostedGlassPill(
                emphasized = true,
                enabled = (customInput.toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                    customInput.toDoubleOrNull()?.takeIf { it > 0.0 }?.let {
                        onAddDelta(it)
                        customInput = ""
                    }
                },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text("记录", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }

        if (item.todayCompleted) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                FrostedGlassPill(
                    onClick = onUndoToday,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text("撤销今日打卡", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun TodoArchiveSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    completedTodos: List<DailyTodo>,
    onRestore: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current

    var confirmClear by remember { mutableStateOf(false) }
    LaunchedEffect(confirmClear, visible) {
        if (!visible) {
            confirmClear = false
        } else if (confirmClear) {
            delay(2500L)
            confirmClear = false
        }
    }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "已完成归档（${completedTodos.size}）",
        headerTrailing = {
            if (completedTodos.isNotEmpty()) {
                FrostedGlassPill(
                    tone = if (confirmClear) FrostedButtonTone.Destructive else FrostedButtonTone.Neutral,
                    onClick = {
                        if (!confirmClear) {
                            confirmClear = true
                        } else {
                            confirmClear = false
                            onClearAll()
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (confirmClear) "确认清空" else "清空归档",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        },
        onDismissRequest = onDismiss,
    ) {
        if (completedTodos.isEmpty()) {
            Text(
                text = "归档箱已清空，已完成的待办会集中存放在这里。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 18.dp),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                completedTodos.forEach { todo ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = clearGlassTint(isDark, lightAlpha = 0.56f, darkAlpha = 0.08f),
                        border = BorderStroke(0.8.dp, tokens.glassBorderBrush),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = todo.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurface.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val doneDate = (todo.completedAt?.take(10) ?: todo.dueDate).ifBlank { "已完成" }
                                Text(
                                    text = if (doneDate == "已完成") doneDate else "完成于 $doneDate",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            FrostedGlassPill(
                                onClick = { onRestore(todo.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text("恢复", style = MaterialTheme.typography.labelSmall)
                            }
                            FrostedCircleIconButton(
                                icon = HugeIcons.Delete02,
                                contentDescription = "删除",
                                useLiveBlur = false,
                                tone = FrostedButtonTone.Destructive,
                                size = 30.dp,
                                iconSize = 14.dp,
                                onClick = { onDelete(todo.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderSettingsSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    settings: CheckinReminderSettings,
    onSave: (CheckinReminderSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    var enabled by remember { mutableStateOf(settings.enabled) }
    var hour by remember { mutableIntStateOf(settings.hour) }
    var minute by remember { mutableIntStateOf(settings.minute) }
    var showTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(visible, settings) {
        if (visible) {
            enabled = settings.enabled
            hour = settings.hour
            minute = settings.minute
            showTimePicker = false
        }
    }

    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        enabled = granted
    }
    fun toggleEnabled(next: Boolean) {
        if (next && Build.VERSION.SDK_INT >= 33 && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            enabled = next
        }
    }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "到期与超期提醒",
        onDismissRequest = onDismiss,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = clearGlassTint(isDark, lightAlpha = 0.56f, darkAlpha = 0.08f),
            border = BorderStroke(0.8.dp, tokens.glassBorderBrush),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { toggleEnabled(!enabled) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "每日定时提醒",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "汇总今日到期与已超期的待办和生活足迹",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                FrostedSwitch(
                    checked = enabled,
                    onCheckedChange = { checked -> toggleEnabled(checked) },
                )
            }
        }

        if (enabled) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = clearGlassTint(isDark, lightAlpha = 0.56f, darkAlpha = 0.08f),
                border = BorderStroke(0.8.dp, tokens.glassBorderBrush),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "提醒时间",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        FrostedGlassPill(
                            onClick = { showTimePicker = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", hour, minute),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.accentHighlight,
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val timePresets = listOf(8 to 30, 9 to 0, 12 to 0, 18 to 0, 21 to 0)
                        timePresets.forEach { (h, m) ->
                            val label = String.format(Locale.US, "%02d:%02d", h, m)
                            FrostedSelectChip(
                                label = label,
                                selected = hour == h && minute == m,
                                onClick = {
                                    hour = h
                                    minute = m
                                },
                            )
                        }
                        FrostedSelectChip(
                            label = "自定义时间",
                            selected = timePresets.none { it.first == hour && it.second == minute },
                            onClick = { showTimePicker = true },
                        )
                    }
                }
            }
        }

        FrostedGlassButton(
            text = "保存设置",
            tone = FrostedButtonTone.Accent,
            onClick = { onSave(CheckinReminderSettings(enabled, hour, minute)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    FrostedTimePickerDialog(
        visible = visible && showTimePicker,
        initialHour = hour,
        initialMinute = minute,
        onDismiss = { showTimePicker = false },
        onConfirm = { pickedHour, pickedMinute ->
            hour = pickedHour
            minute = pickedMinute
            showTimePicker = false
        },
    )
}
