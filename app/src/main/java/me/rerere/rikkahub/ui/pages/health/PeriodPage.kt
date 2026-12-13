/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.health

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.dokar.sonner.ToastType
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Add01
import me.rerere.hugeicons.stroke.ArrowLeft01
import me.rerere.hugeicons.stroke.ArrowRight01
import me.rerere.hugeicons.stroke.Calendar03
import me.rerere.hugeicons.stroke.CalendarAdd01
import me.rerere.hugeicons.stroke.Clock01
import me.rerere.hugeicons.stroke.Delete02
import me.rerere.hugeicons.stroke.Droplet
import me.rerere.hugeicons.stroke.Favourite
import me.rerere.hugeicons.stroke.MinusSign
import me.rerere.hugeicons.stroke.PencilEdit01
import me.rerere.hugeicons.stroke.Settings03
import me.rerere.rikkahub.data.period.PeriodCalculator
import me.rerere.rikkahub.data.period.PeriodData
import me.rerere.rikkahub.data.period.PeriodDay
import me.rerere.rikkahub.data.period.PeriodDayChoices
import me.rerere.rikkahub.data.period.PeriodPrediction
import me.rerere.rikkahub.data.period.PeriodRecord
import me.rerere.rikkahub.data.period.PeriodRepository
import me.rerere.rikkahub.data.period.PeriodSettings
import me.rerere.rikkahub.ui.components.ui.FrostedAmbientBackdrop
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCheckRow
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedDatePickerDialog
import me.rerere.rikkahub.ui.components.ui.FrostedGlassButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedModalSheet
import me.rerere.rikkahub.ui.components.ui.FrostedOverlayDialog
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedSelectChip
import me.rerere.rikkahub.ui.components.ui.FrostedSwitch
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.components.ui.FrostedTimePickerDialog
import me.rerere.rikkahub.ui.components.ui.FrostedTopBar
import me.rerere.rikkahub.ui.components.ui.rememberRetainedState
import me.rerere.rikkahub.ui.context.LocalToaster
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import org.koin.compose.koinInject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

internal fun healthInnerGlass(
    isDark: Boolean,
    lightAlpha: Float = 0.42f,
    darkAlpha: Float = 0.06f,
): Color = if (isDark) Color.White.copy(alpha = darkAlpha) else Color.White.copy(alpha = lightAlpha)

internal fun healthOuterContour(
    isDark: Boolean,
    emphasized: Boolean = false,
): Color = when {
    isDark && emphasized -> Color.White.copy(alpha = 0.24f)
    isDark -> Color.White.copy(alpha = 0.14f)
    emphasized -> Color(0xFF3C3046).copy(alpha = 0.13f)
    else -> Color(0xFF3C3046).copy(alpha = 0.08f)
}

@Immutable
internal data class PeriodPalette(
    val periodAccent: Color,
    val periodSoftFill: Color,
    val periodPredictedFill: Color,
    val ovulationAccent: Color,
    val ovulationSoftFill: Color,
    val innerGlass: Color,
)

@Composable
internal fun rememberPeriodPalette(isDark: Boolean): PeriodPalette {
    val tertiary = MaterialTheme.colorScheme.tertiary
    return remember(isDark, tertiary) {
        val period = if (isDark) Color(0xFFF48FB1) else Color(0xFFDF5A7B)
        val ovulation = if (isDark) {
            lerp(tertiary, Color(0xFF9FA8DA), 0.58f)
        } else {
            lerp(tertiary, Color(0xFF6772CE), 0.58f)
        }
        PeriodPalette(
            periodAccent = period,
            periodSoftFill = period.copy(alpha = if (isDark) 0.26f else 0.17f),
            periodPredictedFill = period.copy(alpha = if (isDark) 0.10f else 0.07f),
            ovulationAccent = ovulation,
            ovulationSoftFill = ovulation.copy(alpha = if (isDark) 0.20f else 0.13f),
            innerGlass = healthInnerGlass(isDark, lightAlpha = 0.42f, darkAlpha = 0.06f),
        )
    }
}

private data class PeriodStatusSummary(
    val badge: String,
    val headline: String,
    val subtitle: String,
    val cycleDay: Int?,
    val cycleLength: Int,
    val periodLength: Int,
    val isInPeriod: Boolean,
    val isOvulationWindow: Boolean,
    val isOverdue: Boolean,
)

private sealed interface QuickPeriodAction {
    data object MarkStart : QuickPeriodAction
    data class MarkEnd(val record: PeriodRecord) : QuickPeriodAction
    data class EditExisting(val record: PeriodRecord) : QuickPeriodAction
    data object FutureDisabled : QuickPeriodAction
}

private enum class DatePickerTarget {
    SETTINGS_INITIAL_START,
    RECORD_START,
    RECORD_END,
}

private fun formatMonthDay(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

private fun formatShortWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "周一"
    DayOfWeek.TUESDAY -> "周二"
    DayOfWeek.WEDNESDAY -> "周三"
    DayOfWeek.THURSDAY -> "周四"
    DayOfWeek.FRIDAY -> "周五"
    DayOfWeek.SATURDAY -> "周六"
    DayOfWeek.SUNDAY -> "周日"
}

private fun formatHistoryDate(iso: String): String = runCatching {
    val d = LocalDate.parse(iso)
    String.format(Locale.US, "%d.%02d.%02d", d.year, d.monthValue, d.dayOfMonth)
}.getOrDefault(iso)

private fun buildStatusSummary(
    data: PeriodData,
    prediction: PeriodPrediction,
    today: LocalDate = LocalDate.now(),
): PeriodStatusSummary {
    val cycleLen = prediction.cycleLength.coerceAtLeast(1)
    val periodLen = prediction.periodLength.coerceAtLeast(1)
    val activeRecord = data.periods
        .sortedByDescending { it.start }
        .firstOrNull { record ->
            val start = runCatching { LocalDate.parse(record.start) }.getOrNull() ?: return@firstOrNull false
            val end = record.end?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (end != null) {
                !today.isBefore(start) && !today.isAfter(end)
            } else {
                val days = ChronoUnit.DAYS.between(start, today)
                days in 0 until periodLen.toLong()
            }
        }

    val cycleDay = prediction.currentStart?.let { start ->
        val d = ChronoUnit.DAYS.between(start, today).toInt() + 1
        d.takeIf { it >= 1 }
    }

    if (activeRecord != null) {
        val start = LocalDate.parse(activeRecord.start)
        val dayIndex = ChronoUnit.DAYS.between(start, today).toInt() + 1
        val subtitle = if (activeRecord.end != null) {
            val end = LocalDate.parse(activeRecord.end)
            "已记录 ${formatMonthDay(start)} - ${formatMonthDay(end)}"
        } else {
            val estEnd = start.plusDays((periodLen - 1).toLong())
            "预计 ${formatMonthDay(estEnd)} 左右结束"
        }
        return PeriodStatusSummary(
            badge = "经期中",
            headline = "经期第 $dayIndex 天",
            subtitle = subtitle,
            cycleDay = cycleDay ?: dayIndex,
            cycleLength = cycleLen,
            periodLength = periodLen,
            isInPeriod = true,
            isOvulationWindow = false,
            isOverdue = false,
        )
    }

    val nextStart = prediction.nextStart
    if (nextStart == null) {
        return PeriodStatusSummary(
            badge = "待记录",
            headline = "尚未记录经期",
            subtitle = "点选下方日历日期，一键开始记录",
            cycleDay = null,
            cycleLength = cycleLen,
            periodLength = periodLen,
            isInPeriod = false,
            isOvulationWindow = false,
            isOverdue = false,
        )
    }

    if (prediction.overdue) {
        val overdueDays = ChronoUnit.DAYS.between(nextStart, today).toInt().coerceAtLeast(1)
        return PeriodStatusSummary(
            badge = "推迟提醒",
            headline = "已推迟 $overdueDays 天",
            subtitle = "原预计 ${formatMonthDay(nextStart)} 来潮，尚未记录",
            cycleDay = cycleDay,
            cycleLength = cycleLen,
            periodLength = periodLen,
            isInPeriod = false,
            isOvulationWindow = false,
            isOverdue = true,
        )
    }

    val daysToNext = ChronoUnit.DAYS.between(today, nextStart).toInt().coerceAtLeast(0)
    val inOvulation = prediction.ovulationStart != null &&
        prediction.ovulationEnd != null &&
        !today.isBefore(prediction.ovulationStart) &&
        !today.isAfter(prediction.ovulationEnd)
    val isOvulationDay = prediction.ovulationDay == today

    val badge = when {
        isOvulationDay -> "估算排卵日"
        inOvulation -> "预测排卵期"
        daysToNext <= 3 -> "即将来潮"
        else -> "平稳周期"
    }
    val headline = when {
        daysToNext == 0 -> "预计今日来潮"
        else -> "距下次经期 $daysToNext 天"
    }
    val subtitle = when {
        prediction.nextEnd != null -> "预计 ${formatMonthDay(nextStart)} - ${formatMonthDay(prediction.nextEnd)}"
        else -> "预计下次开始：${formatMonthDay(nextStart)}"
    }
    return PeriodStatusSummary(
        badge = badge,
        headline = headline,
        subtitle = subtitle,
        cycleDay = cycleDay,
        cycleLength = cycleLen,
        periodLength = periodLen,
        isInPeriod = false,
        isOvulationWindow = inOvulation || isOvulationDay,
        isOverdue = false,
    )
}

private fun resolveQuickPeriodAction(
    selected: LocalDate,
    today: LocalDate,
    periods: List<PeriodRecord>,
): QuickPeriodAction {
    if (selected.isAfter(today)) return QuickPeriodAction.FutureDisabled

    val containing = periods.firstOrNull { record ->
        val start = runCatching { LocalDate.parse(record.start) }.getOrNull() ?: return@firstOrNull false
        val end = record.end?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: start
        !selected.isBefore(start) && !selected.isAfter(end)
    }
    if (containing != null) return QuickPeriodAction.EditExisting(containing)

    val openBefore = periods
        .filter { it.end == null }
        .mapNotNull { record ->
            val start = runCatching { LocalDate.parse(record.start) }.getOrNull() ?: return@mapNotNull null
            val diff = ChronoUnit.DAYS.between(start, selected)
            if (diff in 1..14) record to start else null
        }
        .maxByOrNull { it.second }
    if (openBefore != null) {
        val (record, start) = openBefore
        val hasConflict = periods.any { other ->
            if (other.start == record.start) return@any false
            val otherStart = runCatching { LocalDate.parse(other.start) }.getOrNull() ?: return@any false
            otherStart.isAfter(start) && !otherStart.isAfter(selected)
        }
        if (!hasConflict) return QuickPeriodAction.MarkEnd(record)
    }

    return QuickPeriodAction.MarkStart
}

@Composable
fun PeriodOverview(onOpen: () -> Unit, repository: PeriodRepository = koinInject()) {
    val data by repository.data.collectAsState()
    LaunchedEffect(repository) { repository.load() }

    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val palette = rememberPeriodPalette(isDark)
    val today = remember { LocalDate.now() }

    val value = data
    val prediction = remember(value, today) { value?.let { PeriodCalculator.predict(it, today) } }
    val status = remember(value, prediction, today) {
        if (value != null && value.settings.initialized && prediction != null) {
            buildStatusSummary(value, prediction, today)
        } else {
            null
        }
    }

    if (status != null && prediction != null) {
        CycleStatusHeroCard(
            status = status,
            prediction = prediction,
            palette = palette,
            onClick = onOpen,
        )
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
        label = "periodOverviewScale",
    )

    FrostedGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onOpen,
            ),
        shape = RoundedCornerShape(26.dp),
        surfaceAlpha = if (isDark) 0.38f else null,
        shadowElevation = 10.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.periodSoftFill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HugeIcons.Favourite,
                    contentDescription = null,
                    tint = palette.periodAccent,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "生理周期",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Text(
                    text = if (value == null) "加载中..." else "设置经期与周期长度，开启贴心预测",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = HugeIcons.ArrowRight01,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun PeriodBackdrop(isDark: Boolean) {
    val palette = rememberPeriodPalette(isDark)
    Box(modifier = Modifier.fillMaxSize()) {
        FrostedAmbientBackdrop()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val roseGlow = Brush.radialGradient(
                        colors = listOf(
                            palette.periodAccent.copy(alpha = if (isDark) 0.16f else 0.13f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.16f, size.height * 0.14f),
                        radius = size.maxDimension * 0.58f,
                    )
                    val violetGlow = Brush.radialGradient(
                        colors = listOf(
                            palette.ovulationAccent.copy(alpha = if (isDark) 0.12f else 0.09f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.76f),
                        radius = size.maxDimension * 0.54f,
                    )
                    onDrawBehind {
                        drawRect(roseGlow)
                        drawRect(violetGlow)
                    }
                },
        )
    }
}

@Composable
fun PeriodPage(onBack: () -> Unit, repository: PeriodRepository = koinInject()) {
    val data by repository.data.collectAsState()
    val scope = rememberCoroutineScope()
    val toaster = LocalToaster.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalDarkMode.current
    val palette = rememberPeriodPalette(isDark)
    val today = remember { LocalDate.now() }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    var selected by remember { mutableStateOf(today) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var showHistory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showPeriod by remember { mutableStateOf(false) }
    var showDay by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PeriodRecord?>(null) }
    var deletingRecord by remember { mutableStateOf<PeriodRecord?>(null) }

    // 页内磨砂日期/时间选择器状态（统一挂载于 FrostedPageScaffold overlay 顶层 zIndex(30f)）
    var activeDatePicker by remember { mutableStateOf<DatePickerTarget?>(null) }
    var datePickerInitial by remember { mutableStateOf(today) }
    var onDatePicked by remember { mutableStateOf<(LocalDate) -> Unit>({}) }

    var showTimePicker by remember { mutableStateOf(false) }
    var timePickerHour by remember { mutableIntStateOf(14) }
    var timePickerMinute by remember { mutableIntStateOf(0) }
    var onTimePicked by remember { mutableStateOf<(Int, Int) -> Unit>({ _, _ -> }) }

    LaunchedEffect(repository) { repository.load() }

    val hasAnyOverlay = showHistory || showSettings || showPeriod || showDay ||
        deletingRecord != null || activeDatePicker != null || showTimePicker
    BackHandler(enabled = !hasAnyOverlay, onBack = onBack)

    fun runAction(successMessage: String? = null, action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
                if (!successMessage.isNullOrBlank()) {
                    toaster.show(successMessage, type = ToastType.Success)
                }
            } catch (e: Exception) {
                toaster.show(e.message ?: "保存失败", type = ToastType.Error)
            }
        }
    }

    val current = data
    val currentPrediction = remember(current, today) { current?.let { PeriodCalculator.predict(it, today) } }
    val currentStatus = remember(current, currentPrediction, today) {
        if (current != null && current.settings.initialized && currentPrediction != null) {
            buildStatusSummary(current, currentPrediction, today)
        } else {
            null
        }
    }

    FrostedPageScaffold(
        topBarReservedHeight = 66.dp,
        bottomBarReservedHeight = 0.dp,
        backdrop = { PeriodBackdrop(isDark) },
        topBar = {
            FrostedTopBar(
                onBack = onBack,
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "生理周期",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (currentStatus != null) {
                            Text(
                                text = currentStatus.headline,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    if (current?.settings?.initialized == true) {
                        FrostedCircleIconButton(
                            icon = HugeIcons.Clock01,
                            contentDescription = "经期历史",
                            size = 38.dp,
                            iconSize = 18.dp,
                            onClick = { showHistory = true },
                        )
                    }
                    FrostedCircleIconButton(
                        icon = HugeIcons.Settings03,
                        contentDescription = "周期设置",
                        size = 38.dp,
                        iconSize = 18.dp,
                        onClick = { showSettings = true },
                    )
                },
            )
        },
        overlay = { overlayHazeState ->
            val retainedData = rememberRetainedState(current)
            retainedData?.let { value ->
                val retainedPrediction = remember(value, today) { PeriodCalculator.predict(value, today) }
                val retainedSortedPeriods = remember(value.periods) { value.periods.sortedByDescending { it.start } }

                PeriodHistorySheet(
                    visible = showHistory,
                    overlayHazeState = overlayHazeState,
                    periods = retainedSortedPeriods,
                    prediction = retainedPrediction,
                    palette = palette,
                    onDismiss = { showHistory = false },
                    onEdit = { record ->
                        editing = record
                        showHistory = false
                        showPeriod = true
                    },
                    onDelete = { record -> deletingRecord = record },
                )

                PeriodSettingsSheet(
                    visible = showSettings,
                    overlayHazeState = overlayHazeState,
                    data = value,
                    onPickInitialStart = { initial, callback ->
                        datePickerInitial = initial
                        onDatePicked = callback
                        activeDatePicker = DatePickerTarget.SETTINGS_INITIAL_START
                    },
                    onPickReminderTime = { h, m, callback ->
                        timePickerHour = h
                        timePickerMinute = m
                        onTimePicked = callback
                        showTimePicker = true
                    },
                    onDismiss = { showSettings = false },
                    onSave = { settings, start ->
                        runAction("周期设置已保存") {
                            val actualStart = start.takeIf(String::isNotBlank)?.let(LocalDate::parse)
                            if (actualStart != null) repository.savePeriod(PeriodRecord(actualStart.toString()))
                            repository.update { it.copy(settings = settings.copy(initialized = true)) }
                            if (settings.reminderEnabled && Build.VERSION.SDK_INT >= 33) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            showSettings = false
                        }
                    },
                )

                PeriodRecordSheet(
                    visible = showPeriod,
                    overlayHazeState = overlayHazeState,
                    record = editing,
                    selected = selected,
                    today = today,
                    onPickDate = { target, initial, callback ->
                        datePickerInitial = initial
                        onDatePicked = callback
                        activeDatePicker = target
                    },
                    onDismiss = { showPeriod = false },
                    onSave = { record ->
                        runAction("经期记录已保存") {
                            repository.savePeriod(record, editing?.start)
                            showPeriod = false
                        }
                    },
                )

                val dayModel = remember(value.days, selected) {
                    value.days.firstOrNull { it.date == selected.toString() } ?: PeriodDay(selected.toString())
                }
                PeriodDaySheet(
                    visible = showDay,
                    overlayHazeState = overlayHazeState,
                    day = dayModel,
                    onDismiss = { showDay = false },
                    onSave = { day ->
                        runAction("身体状况已保存") {
                            repository.saveDay(day)
                            showDay = false
                        }
                    },
                )
            }

            val retainedDelete = rememberRetainedState(deletingRecord)
            FrostedOverlayDialog(
                visible = deletingRecord != null,
                overlayHazeState = overlayHazeState,
                onDismissRequest = { deletingRecord = null },
            ) {
                Text(
                    text = "删除经期记录",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                val rangeText = retainedDelete?.let {
                    "${formatHistoryDate(it.start)} 至 ${it.end?.let(::formatHistoryDate) ?: "未记录结束"}"
                }.orEmpty()
                Text(
                    text = "确定要删除这条记录（$rangeText）吗？删除后将重新计算周期预测。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FrostedGlassButton(
                        text = "取消",
                        tone = FrostedButtonTone.Neutral,
                        onClick = { deletingRecord = null },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 10.dp),
                    )
                    FrostedGlassButton(
                        text = "确认删除",
                        tone = FrostedButtonTone.Destructive,
                        onClick = {
                            val target = deletingRecord
                            deletingRecord = null
                            if (target != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                runAction("已删除该条记录") {
                                    repository.update {
                                        it.copy(periods = it.periods.filterNot { p -> p.start == target.start })
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 10.dp),
                    )
                }
            }

            FrostedDatePickerDialog(
                visible = activeDatePicker != null,
                initialDate = datePickerInitial,
                maxDate = today,
                onDismiss = { activeDatePicker = null },
                onConfirm = { picked ->
                    onDatePicked(picked)
                    activeDatePicker = null
                },
            )

            FrostedTimePickerDialog(
                visible = showTimePicker,
                initialHour = timePickerHour,
                initialMinute = timePickerMinute,
                onDismiss = { showTimePicker = false },
                onConfirm = { h, m ->
                    onTimePicked(h, m)
                    showTimePicker = false
                },
            )
        },
    ) { contentPadding ->
        when {
            current == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.periodAccent)
                }
            }

            !current.settings.initialized -> {
                PeriodOnboardingContent(
                    contentPadding = contentPadding,
                    palette = palette,
                    onStartSetup = { showSettings = true },
                )
            }

            else -> {
                val prediction = currentPrediction ?: PeriodCalculator.predict(current, today)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = contentPadding.calculateTopPadding() + 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 1. 连续胶囊交互月历卡（首屏置顶，支持 1:1 跟手横滑切月）
                    item(key = "calendar") {
                        PeriodCapsuleCalendarCard(
                            month = month,
                            selected = selected,
                            today = today,
                            data = current,
                            prediction = prediction,
                            palette = palette,
                            onSelectDate = { date ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selected = date
                            },
                            onChangeMonth = { nextMonth ->
                                month = nextMonth
                            },
                            onJumpToday = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selected = today
                                month = YearMonth.from(today)
                            },
                        )
                    }

                    // 2. 选中日期详情与上下文一键打卡卡
                    item(key = "selected_day") {
                        val dayRecord = current.days.firstOrNull { it.date == selected.toString() }
                        val quickAction = remember(selected, today, current.periods) {
                            resolveQuickPeriodAction(selected, today, current.periods)
                        }
                        SelectedDayDetailCard(
                            selected = selected,
                            today = today,
                            data = current,
                            prediction = prediction,
                            day = dayRecord,
                            quickAction = quickAction,
                            palette = palette,
                            onQuickPeriodAction = {
                                when (quickAction) {
                                    QuickPeriodAction.MarkStart -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                        runAction("已记录 ${formatMonthDay(selected)} 经期开始") {
                                            repository.savePeriod(PeriodRecord(selected.toString()))
                                        }
                                    }

                                    is QuickPeriodAction.MarkEnd -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                        runAction("已标记 ${formatMonthDay(selected)} 经期结束") {
                                            repository.savePeriod(
                                                quickAction.record.copy(end = selected.toString()),
                                                replaceStart = quickAction.record.start,
                                            )
                                        }
                                    }

                                    is QuickPeriodAction.EditExisting -> {
                                        editing = quickAction.record
                                        showPeriod = true
                                    }

                                    QuickPeriodAction.FutureDisabled -> Unit
                                }
                            },
                            onOpenManualPeriodSheet = {
                                editing = (quickAction as? QuickPeriodAction.EditExisting)?.record
                                showPeriod = true
                            },
                            onOpenDaySheet = { showDay = true },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodOnboardingContent(
    contentPadding: PaddingValues,
    palette: PeriodPalette,
    onStartSetup: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            surfaceAlpha = if (isDark) 0.42f else null,
            contentPadding = PaddingValues(24.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.periodSoftFill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HugeIcons.Favourite,
                    contentDescription = null,
                    tint = palette.periodAccent,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "开启生理周期记录",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "设定平时的经期与周期长度，即可在月历中直观查看经期、排卵窗口预测，并随时记录每日身体状态。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                lineHeight = 22.sp,
            )
            Spacer(Modifier.height(20.dp))
            FrostedGlassButton(
                text = "开始设置",
                tone = FrostedButtonTone.Accent,
                onClick = onStartSetup,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CycleStatusHeroCard(
    status: PeriodStatusSummary,
    prediction: PeriodPrediction,
    palette: PeriodPalette,
    onClick: (() -> Unit)? = null,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
        label = "cycleHeroScale",
    )

    val accent = when {
        status.isInPeriod || status.isOverdue -> palette.periodAccent
        status.isOvulationWindow -> palette.ovulationAccent
        else -> tokens.accentHighlight
    }

    FrostedGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        shape = RoundedCornerShape(28.dp),
        surfaceAlpha = if (isDark) 0.40f else null,
        shadowElevation = 12.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 周期阶段圆环
            Box(
                modifier = Modifier.size(86.dp),
                contentAlignment = Alignment.Center,
            ) {
                val trackColor = if (isDark) Color.White.copy(alpha = 0.09f) else colors.onSurface.copy(alpha = 0.07f)
                val periodSweep = (360f * status.periodLength / status.cycleLength).coerceIn(22f, 160f)
                val ovStartOffsetDays = if (prediction.currentStart != null && prediction.ovulationStart != null) {
                    ChronoUnit.DAYS.between(prediction.currentStart, prediction.ovulationStart).toInt()
                        .coerceIn(0, status.cycleLength)
                } else {
                    (status.cycleLength - 14 - 5).coerceAtLeast(status.periodLength)
                }
                val ovSpanDays = if (prediction.ovulationStart != null && prediction.ovulationEnd != null) {
                    (ChronoUnit.DAYS.between(prediction.ovulationStart, prediction.ovulationEnd).toInt() + 1)
                        .coerceAtLeast(1)
                } else {
                    7
                }
                val ovStartAngle = -90f + 360f * (ovStartOffsetDays / status.cycleLength.toFloat())
                val ovSweep = (360f * ovSpanDays / status.cycleLength).coerceIn(24f, 110f)
                val todayFraction = status.cycleDay?.let {
                    ((it - 1).coerceAtLeast(0).toFloat() / status.cycleLength).coerceIn(0f, 0.99f)
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 7.5.dp.toPx()
                    val pad = stroke / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    val topLeft = Offset(pad, pad)

                    // 完整底环
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke),
                    )
                    // 排卵窗口弧段
                    if (prediction.ovulationStart != null && prediction.ovulationEnd != null) {
                        drawArc(
                            color = palette.ovulationAccent.copy(alpha = if (isDark) 0.55f else 0.42f),
                            startAngle = ovStartAngle,
                            sweepAngle = ovSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                    // 经期弧段
                    drawArc(
                        color = palette.periodAccent,
                        startAngle = -90f,
                        sweepAngle = periodSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    // 当前所处位置发光圆点
                    if (todayFraction != null) {
                        val angleRad = Math.toRadians((-90.0 + 360.0 * todayFraction))
                        val radius = arcSize.width / 2f
                        val cx = center.x + (radius * cos(angleRad)).toFloat()
                        val cy = center.y + (radius * sin(angleRad)).toFloat()
                        drawCircle(
                            color = if (isDark) Color(0xFF1A1C24) else Color.White,
                            radius = 5.6.dp.toPx(),
                            center = Offset(cx, cy),
                        )
                        drawCircle(
                            color = accent,
                            radius = 3.8.dp.toPx(),
                            center = Offset(cx, cy),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = if (status.cycleDay != null) "${status.cycleDay}" else "--",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                    Text(
                        text = if (status.cycleDay != null) "周期天数" else "未开始",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "生理周期",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant,
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accent.copy(alpha = if (isDark) 0.22f else 0.14f))
                                .padding(horizontal = 9.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = status.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                            )
                        }
                    }
                    if (onClick != null) {
                        Icon(
                            imageVector = HugeIcons.ArrowRight01,
                            contentDescription = "进入生理周期日历",
                            tint = colors.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = status.headline,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                Text(
                    text = status.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = tokens.hairlineDivider)
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HeroMetricPill(
                label = "平均周期",
                value = "${prediction.cycleLength} 天",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            HeroMetricPill(
                label = "平均经期",
                value = "${prediction.periodLength} 天",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            HeroMetricPill(
                label = "估算排卵日",
                value = prediction.ovulationDay?.let(::formatMonthDay) ?: "--",
                palette = palette,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HeroMetricPill(
    label: String,
    value: String,
    palette: PeriodPalette,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.innerGlass)
            .border(0.6.dp, healthOuterContour(isDark), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun PeriodCapsuleCalendarCard(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    data: PeriodData,
    prediction: PeriodPrediction,
    palette: PeriodPalette,
    onSelectDate: (LocalDate) -> Unit,
    onChangeMonth: (YearMonth) -> Unit,
    onJumpToday: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val dragOffsetX = remember { Animatable(0f) }
    var calendarWidthPx by remember { mutableIntStateOf(900) }
    val latestMonth by rememberUpdatedState(month)
    val latestOnChangeMonth by rememberUpdatedState(onChangeMonth)

    val showJumpToday = month != YearMonth.from(today) || selected != today

    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        surfaceAlpha = if (isDark) 0.40f else null,
        shadowElevation = 10.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        // 顶部年月切换栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedContent(
                    targetState = month,
                    transitionSpec = {
                        val dir = if (targetState.isAfter(initialState)) 1 else -1
                        (slideInHorizontally(tween(200)) { dir * it / 5 } + fadeIn(tween(180)))
                            .togetherWith(slideOutHorizontally(tween(150)) { -dir * it / 5 } + fadeOut(tween(140)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "periodMonthTitle",
                ) { ym ->
                    Text(
                        text = "${ym.year}年 ${ym.monthValue}月",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                }

                AnimatedVisibility(
                    visible = showJumpToday,
                    enter = fadeIn(tween(160)),
                    exit = fadeOut(tween(130)),
                ) {
                    FrostedGlassPill(
                        onClick = onJumpToday,
                        tone = FrostedButtonTone.Accent,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "今天",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FrostedCircleIconButton(
                    icon = HugeIcons.ArrowLeft01,
                    contentDescription = "上个月",
                    useLiveBlur = false,
                    size = 32.dp,
                    iconSize = 15.dp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChangeMonth(month.minusMonths(1))
                    },
                )
                FrostedCircleIconButton(
                    icon = HugeIcons.ArrowRight01,
                    contentDescription = "下个月",
                    useLiveBlur = false,
                    size = 32.dp,
                    iconSize = 15.dp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChangeMonth(month.plusMonths(1))
                    },
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 星期头
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("日", "一", "二", "三", "四", "五", "六").forEach { weekday ->
                Text(
                    text = weekday,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurfaceVariant.copy(alpha = 0.78f),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // 支持 1:1 跟手横滑切月的日历网格
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .onSizeChanged { if (it.width > 0) calendarWidthPx = it.width }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val velocityTracker = VelocityTracker()
                        var totalDx = 0f
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            totalDx = overSlop
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            scope.launch {
                                dragOffsetX.stop()
                                dragOffsetX.snapTo(overSlop)
                            }
                        }
                        if (start != null) {
                            val finished = horizontalDrag(start.id) { change ->
                                val dx = change.positionChange().x
                                change.consume()
                                totalDx += dx
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val clamped = totalDx.coerceIn(-calendarWidthPx * 0.48f, calendarWidthPx * 0.48f)
                                scope.launch { dragOffsetX.snapTo(clamped) }
                            }
                            val vx = velocityTracker.calculateVelocity().x
                            val threshold = calendarWidthPx * 0.22f
                            val delta = when {
                                finished && (totalDx < -threshold || vx < -680f) -> 1
                                finished && (totalDx > threshold || vx > 680f) -> -1
                                else -> 0
                            }
                            if (delta != 0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnChangeMonth(latestMonth.plusMonths(delta.toLong()))
                                scope.launch {
                                    dragOffsetX.snapTo(delta * calendarWidthPx * 0.16f)
                                    dragOffsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                                    )
                                }
                            } else {
                                scope.launch {
                                    dragOffsetX.animateTo(
                                        targetValue = 0f,
                                        initialVelocity = vx,
                                        animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
                                    )
                                }
                            }
                        }
                    }
                },
        ) {
            PeriodMonthGrid(
                month = month,
                selected = selected,
                today = today,
                data = data,
                prediction = prediction,
                palette = palette,
                onSelectDate = onSelectDate,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = dragOffsetX.value
                    },
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = tokens.hairlineDivider)
        Spacer(Modifier.height(10.dp))

        PeriodCalendarLegend(palette = palette)
    }
}

private data class DayCellInfo(
    val date: LocalDate,
    val actual: Boolean,
    val predicted: Boolean,
    val ovulation: Boolean,
    val ovulationDay: Boolean,
    val hasRecord: Boolean,
)

@Composable
private fun PeriodMonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    data: PeriodData,
    prediction: PeriodPrediction,
    palette: PeriodPalette,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens

    val offset = month.atDay(1).dayOfWeek.value % 7
    val daysInMonth = month.lengthOfMonth()
    val rows = (offset + daysInMonth + 6) / 7

    val recordedDates = remember(data.days) {
        data.days.filter { it.hasRecordedContent() }.mapTo(hashSetOf()) { it.date }
    }
    val parsedPeriods = remember(data.periods) {
        data.periods.mapNotNull { record ->
            val start = runCatching { LocalDate.parse(record.start) }.getOrNull() ?: return@mapNotNull null
            val end = record.end?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: start
            start to end
        }
    }

    val cellMap = remember(month, parsedPeriods, prediction, recordedDates) {
        (1..daysInMonth).associate { day ->
            val date = month.atDay(day)
            val actual = parsedPeriods.any { (start, end) -> !date.isBefore(start) && !date.isAfter(end) }
            val predicted = !actual && projectedDateInRange(
                date,
                prediction.nextStart,
                prediction.nextEnd,
                prediction.cycleLength,
                prediction.overdue,
            )
            val ovulation = !actual && !predicted && isOvulationWindowDate(date, prediction)
            val ovulationDay = !actual && !predicted && isOvulationDayDate(date, prediction)
            day to DayCellInfo(
                date = date,
                actual = actual,
                predicted = predicted,
                ovulation = ovulation,
                ovulationDay = ovulationDay,
                hasRecord = date.toString() in recordedDates,
            )
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        repeat(rows) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(7) { col ->
                    val day = row * 7 + col - offset + 1
                    val info = cellMap[day]
                    if (info == null) {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                        )
                    } else {
                        val prevInfo = if (col > 0) cellMap[day - 1] else null
                        val nextInfo = if (col < 6) cellMap[day + 1] else null

                        val connectLeft = (info.actual && prevInfo?.actual == true) ||
                            (info.ovulation && prevInfo?.ovulation == true)
                        val connectRight = (info.actual && nextInfo?.actual == true) ||
                            (info.ovulation && nextInfo?.ovulation == true)

                        val isSelected = info.date == selected
                        val isToday = info.date == today
                        val isFuture = info.date.isAfter(today)

                        val bandShape = RoundedCornerShape(
                            topStart = if (connectLeft) 0.dp else 19.dp,
                            bottomStart = if (connectLeft) 0.dp else 19.dp,
                            topEnd = if (connectRight) 0.dp else 19.dp,
                            bottomEnd = if (connectRight) 0.dp else 19.dp,
                        )
                        val bandColor = when {
                            info.actual -> palette.periodSoftFill
                            info.ovulation -> palette.ovulationSoftFill
                            else -> Color.Transparent
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { onSelectDate(info.date) },
                            contentAlignment = Alignment.Center,
                        ) {
                            // 连续区间背景胶囊带
                            if (bandColor != Color.Transparent) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                        .padding(
                                            start = if (connectLeft) 0.dp else 4.dp,
                                            end = if (connectRight) 0.dp else 4.dp,
                                        )
                                        .clip(bandShape)
                                        .background(bandColor),
                                )
                            }

                            // 预测经期虚线圆角框 / 选中高亮外环
                            if (info.predicted || isSelected || info.ovulationDay) {
                                Canvas(
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    val strokeWidth = 1.4.dp.toPx()
                                    if (info.predicted) {
                                        drawRoundRect(
                                            color = palette.periodPredictedFill,
                                            cornerRadius = CornerRadius(size.minDimension / 2f),
                                        )
                                        drawRoundRect(
                                            color = palette.periodAccent.copy(alpha = 0.72f),
                                            topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
                                            size = Size(size.width - strokeWidth, size.height - strokeWidth),
                                            cornerRadius = CornerRadius(size.minDimension / 2f),
                                            style = Stroke(
                                                width = strokeWidth,
                                                pathEffect = PathEffect.dashPathEffect(
                                                    floatArrayOf(3.dp.toPx(), 2.8.dp.toPx()),
                                                ),
                                            ),
                                        )
                                    }
                                    if (info.ovulationDay && !info.actual && !isSelected) {
                                        drawCircle(
                                            color = palette.ovulationAccent.copy(alpha = 0.65f),
                                            radius = (size.minDimension - strokeWidth) / 2f,
                                            style = Stroke(width = 1.2.dp.toPx()),
                                        )
                                    }
                                    if (isSelected) {
                                        val ringColor = when {
                                            info.actual || info.predicted -> palette.periodAccent
                                            info.ovulation || info.ovulationDay -> palette.ovulationAccent
                                            else -> tokens.accentHighlight
                                        }
                                        drawCircle(
                                            color = ringColor.copy(alpha = if (isDark) 0.22f else 0.14f),
                                            radius = size.minDimension / 2f,
                                        )
                                        drawCircle(
                                            color = ringColor,
                                            radius = (size.minDimension - 1.8.dp.toPx()) / 2f,
                                            style = Stroke(width = 1.8.dp.toPx()),
                                        )
                                    }
                                }
                            }

                            val textColor = when {
                                info.actual || info.predicted -> palette.periodAccent
                                info.ovulation || info.ovulationDay -> palette.ovulationAccent
                                isToday -> tokens.accentHighlight
                                isFuture -> colors.onSurfaceVariant.copy(alpha = 0.68f)
                                else -> colors.onSurface
                            }

                            Text(
                                text = day.toString(),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = when {
                                    isSelected || isToday || info.actual -> FontWeight.SemiBold
                                    else -> FontWeight.Normal
                                },
                                color = textColor,
                            )

                            // 底部微标识：记录圆点 / 今日短横 / 排卵日星点（清晰不拥挤）
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isToday) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 10.dp, height = 2.2.dp)
                                            .clip(CircleShape)
                                            .background(tokens.accentHighlight),
                                    )
                                }
                                if (info.ovulationDay) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(palette.ovulationAccent),
                                    )
                                }
                                if (info.hasRecord) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (info.actual) palette.periodAccent
                                                else colors.onSurface.copy(alpha = 0.72f),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodCalendarLegend(palette: PeriodPalette) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PeriodLegendDot("经期", palette.periodAccent, dashed = false)
        PeriodLegendDot("预测经期", palette.periodAccent, dashed = true)
        PeriodLegendDot("排卵期", palette.ovulationAccent, dashed = false)
        PeriodLegendDot("有记录", colors.onSurface.copy(alpha = 0.7f), dashed = false, small = true)
    }
}

@Composable
private fun PeriodLegendDot(
    label: String,
    color: Color,
    dashed: Boolean,
    small: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Canvas(modifier = Modifier.size(if (small) 6.dp else 9.dp)) {
            if (dashed) {
                drawCircle(
                    color = color,
                    style = Stroke(
                        width = 1.3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 1.8.dp.toPx())),
                    ),
                )
            } else {
                drawCircle(color = color)
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedDayDetailCard(
    selected: LocalDate,
    today: LocalDate,
    data: PeriodData,
    prediction: PeriodPrediction,
    day: PeriodDay?,
    quickAction: QuickPeriodAction,
    palette: PeriodPalette,
    onQuickPeriodAction: () -> Unit,
    onOpenManualPeriodSheet: () -> Unit,
    onOpenDaySheet: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val isFuture = selected.isAfter(today)

    val dayTitle = buildString {
        append(formatMonthDay(selected))
        append(" · ")
        append(if (selected == today) "今天" else formatShortWeekday(selected.dayOfWeek))
    }

    val phaseTag = remember(selected, data.periods, prediction) {
        val inPeriod = data.periods.firstOrNull { r ->
            val s = runCatching { LocalDate.parse(r.start) }.getOrNull() ?: return@firstOrNull false
            val e = r.end?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: s
            !selected.isBefore(s) && !selected.isAfter(e)
        }
        val isPredicted = projectedDateInRange(
            selected,
            prediction.nextStart,
            prediction.nextEnd,
            prediction.cycleLength,
            prediction.overdue,
        )
        when {
            inPeriod != null -> {
                val n = ChronoUnit.DAYS.between(LocalDate.parse(inPeriod.start), selected).toInt() + 1
                "经期第 $n 天" to palette.periodAccent
            }

            isPredicted -> {
                "预测经期" to palette.periodAccent
            }

            isOvulationDayDate(selected, prediction) -> {
                "估算排卵日" to palette.ovulationAccent
            }

            isOvulationWindowDate(selected, prediction) -> {
                "预测排卵期" to palette.ovulationAccent
            }

            else -> null
        }
    }

    val symptomTags = remember(day) {
        if (day == null) return@remember emptyList<String>()
        buildList {
            if (day.flow.isNotBlank()) add("经量 · ${day.flow}")
            if (day.pain.isNotBlank()) add("痛经 · ${day.pain}")
            if (day.mood.isNotBlank()) add("心情 · ${day.mood}")
            if (day.symptoms.isNotBlank()) add(day.symptoms)
            addAll(day.bodySymptoms)
            addAll(day.discharge.map { "分泌物 · $it" })
            addAll(day.sexualActivity)
        }
    }
    val hasRecordedDay = day?.hasRecordedContent() == true

    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        surfaceAlpha = if (isDark) 0.40f else null,
        shadowElevation = 10.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = dayTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                if (phaseTag != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(phaseTag.second.copy(alpha = if (isDark) 0.22f else 0.13f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = phaseTag.first,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = phaseTag.second,
                        )
                    }
                }
            }

            if (!isFuture) {
                FrostedCircleIconButton(
                    icon = HugeIcons.CalendarAdd01,
                    contentDescription = "自定义经期区间",
                    useLiveBlur = false,
                    size = 32.dp,
                    iconSize = 15.dp,
                    onClick = onOpenManualPeriodSheet,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (symptomTags.isNotEmpty() || !day?.note.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.innerGlass)
                    .border(0.6.dp, healthOuterContour(isDark), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (symptomTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        symptomTags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isDark) Color.White.copy(alpha = 0.09f)
                                        else Color.White.copy(alpha = 0.72f),
                                    )
                                    .border(0.5.dp, healthOuterContour(isDark), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurface,
                                )
                            }
                        }
                    }
                }
                if (!day?.note.isNullOrBlank()) {
                    Text(
                        text = day.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        } else {
            Text(
                text = if (isFuture) "未来日期仅用于查看预测，暂不可打卡记录。" else "这一天还没有身体状况记录。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(14.dp))

        val quickButtonLabel = when (quickAction) {
            QuickPeriodAction.MarkStart -> "标记经期开始"
            is QuickPeriodAction.MarkEnd -> "标记这天结束"
            is QuickPeriodAction.EditExisting -> "编辑本次经期"
            QuickPeriodAction.FutureDisabled -> "暂不可打卡"
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedGlassPill(
                onClick = onQuickPeriodAction,
                enabled = quickAction != QuickPeriodAction.FutureDisabled,
                containerColor = if (quickAction != QuickPeriodAction.FutureDisabled) {
                    palette.periodAccent.copy(alpha = if (isDark) 0.28f else 0.18f)
                } else {
                    null
                },
                contentColor = if (quickAction != QuickPeriodAction.FutureDisabled) {
                    if (isDark) lerp(palette.periodAccent, Color.White, 0.22f)
                    else lerp(palette.periodAccent, Color.Black, 0.10f)
                } else {
                    null
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = HugeIcons.Droplet,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = quickButtonLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            FrostedGlassButton(
                text = if (hasRecordedDay) "编辑身体状况" else "记录身体状况",
                tone = FrostedButtonTone.Neutral,
                enabled = !isFuture,
                onClick = onOpenDaySheet,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun PeriodHistorySheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    periods: List<PeriodRecord>,
    prediction: PeriodPrediction,
    palette: PeriodPalette,
    onDismiss: () -> Unit,
    onEdit: (PeriodRecord) -> Unit,
    onDelete: (PeriodRecord) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val subtitle = if (periods.isEmpty()) {
        "尚未记录任何经期"
    } else {
        "共 ${periods.size} 次记录 · 平均周期 ${prediction.cycleLength} 天 · 经期 ${prediction.periodLength} 天"
    }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "经期历史",
        subtitle = subtitle,
        onDismissRequest = onDismiss,
    ) {
        if (periods.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "还没有经期记录，点选月历日期即可快速打卡",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                periods.forEachIndexed { index, record ->
                    val previousRecord = periods.getOrNull(index + 1)
                    val intervalDays = previousRecord?.let { prev ->
                        runCatching {
                            ChronoUnit.DAYS.between(
                                LocalDate.parse(prev.start),
                                LocalDate.parse(record.start),
                            ).toInt()
                        }.getOrNull()?.takeIf { it > 0 }
                    }
                    PeriodHistoryItemRow(
                        record = record,
                        intervalDays = intervalDays,
                        referenceCycleLength = prediction.cycleLength,
                        palette = palette,
                        onEdit = { onEdit(record) },
                        onDelete = { onDelete(record) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodHistoryItemRow(
    record: PeriodRecord,
    intervalDays: Int?,
    referenceCycleLength: Int,
    palette: PeriodPalette,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val durationDays = remember(record) {
        val start = runCatching { LocalDate.parse(record.start) }.getOrNull()
        val end = record.end?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (start != null && end != null) (ChronoUnit.DAYS.between(start, end).toInt() + 1).coerceAtLeast(1) else null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(healthInnerGlass(isDark))
            .border(0.6.dp, healthOuterContour(isDark), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(palette.periodAccent),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${formatHistoryDate(record.start)}  —  ${record.end?.let(::formatHistoryDate) ?: "进行中"}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.periodSoftFill)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (durationDays != null) "持续 $durationDays 天" else "未记录结束",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            color = palette.periodAccent,
                        )
                    }
                    if (intervalDays != null) {
                        Text(
                            text = if (record.excludePrevious) "间隔 ${intervalDays}天（不参与预测）" else "周期 $intervalDays 天",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FrostedCircleIconButton(
                    icon = HugeIcons.PencilEdit01,
                    contentDescription = "编辑",
                    useLiveBlur = false,
                    size = 32.dp,
                    iconSize = 15.dp,
                    onClick = onEdit,
                )
                FrostedCircleIconButton(
                    icon = HugeIcons.Delete02,
                    contentDescription = "删除",
                    useLiveBlur = false,
                    tone = FrostedButtonTone.Destructive,
                    size = 32.dp,
                    iconSize = 15.dp,
                    onClick = onDelete,
                )
            }
        }

        if (intervalDays != null && !record.excludePrevious) {
            Spacer(Modifier.height(10.dp))
            val denom = maxOf(referenceCycleLength, intervalDays, 35).toFloat()
            val totalRatio = (intervalDays / denom).coerceIn(0.18f, 1f)
            val periodRatio = ((durationDays ?: 5) / denom).coerceIn(0.06f, totalRatio)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color.White.copy(alpha = 0.07f) else colors.onSurface.copy(alpha = 0.05f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(totalRatio)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(palette.ovulationAccent.copy(alpha = if (isDark) 0.34f else 0.24f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(periodRatio)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(palette.periodAccent.copy(alpha = 0.85f)),
                )
            }
        }
    }
}

private fun isOvulationWindowDate(date: LocalDate, prediction: PeriodPrediction): Boolean =
    prediction.historicalOvulations.any { !date.isBefore(it.start) && !date.isAfter(it.end) } ||
        projectedDateInRange(
            date,
            prediction.ovulationStart,
            prediction.ovulationEnd,
            prediction.cycleLength,
            prediction.overdue,
        )

private fun isOvulationDayDate(date: LocalDate, prediction: PeriodPrediction): Boolean =
    prediction.historicalOvulations.any { it.day == date } ||
        projectedDateInRange(
            date,
            prediction.ovulationDay,
            prediction.ovulationDay,
            prediction.cycleLength,
            prediction.overdue,
        )

private fun projectedDateInRange(
    date: LocalDate,
    start: LocalDate?,
    end: LocalDate?,
    cycle: Int,
    overdue: Boolean,
): Boolean {
    if (start == null || end == null || date < start || cycle <= 0) return false
    val index = ChronoUnit.DAYS.between(start, date) / cycle
    if (overdue && index > 0) return false
    return date <= end.plusDays(index * cycle)
}

private fun PeriodDay.hasRecordedContent(): Boolean =
    listOf(flow, pain, symptoms, mood, note).any(String::isNotBlank) ||
        sexualActivity.isNotEmpty() || bodySymptoms.isNotEmpty() || discharge.isNotEmpty()

// ==================== 磨砂底部面板：周期设置 ====================

@Composable
private fun PeriodSettingsSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    data: PeriodData,
    onPickInitialStart: (LocalDate, (LocalDate) -> Unit) -> Unit,
    onPickReminderTime: (Int, Int, (Int, Int) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (PeriodSettings, String) -> Unit,
) {
    val context = LocalContext.current
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val s = data.settings

    var cycleLength by remember(visible, s.cycleLength) { mutableIntStateOf(s.cycleLength) }
    var periodLength by remember(visible, s.periodLength) { mutableIntStateOf(s.periodLength) }
    var start by remember(visible) { mutableStateOf("") }
    var automatic by remember(visible, s.automatic) { mutableStateOf(s.automatic) }
    var reminder by remember(visible, s.reminderEnabled) { mutableStateOf(s.reminderEnabled) }
    var reminderDays by remember(visible, s.reminderDays) { mutableIntStateOf(s.reminderDays) }
    var reminderHour by remember(visible, s.reminderHour) { mutableIntStateOf(s.reminderHour) }
    var reminderMinute by remember(visible, s.reminderMinute) { mutableIntStateOf(s.reminderMinute) }
    var summary by remember(visible, s.summaryEnabled) { mutableStateOf(s.summaryEnabled) }
    var error by remember(visible) { mutableStateOf("") }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "周期设置",
        subtitle = "调整默认天数、系统提醒与助手访问权限",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PeriodStepperRow(
                label = "经期长度",
                subtitle = "每次经期持续天数",
                value = periodLength,
                unit = "天",
                min = 1,
                max = (cycleLength - 1).coerceAtMost(30),
                onChange = {
                    periodLength = it
                    error = ""
                },
            )
            PeriodStepperRow(
                label = "周期长度",
                subtitle = "两次经期开始的间隔",
                value = cycleLength,
                unit = "天",
                min = (periodLength + 1).coerceAtLeast(15),
                max = 120,
                onChange = {
                    cycleLength = it
                    error = ""
                },
            )

            if (!s.initialized) {
                PeriodDateSelectorRow(
                    label = "最近开始日期（可选）",
                    value = start,
                    canClear = true,
                    onClick = {
                        val initial = start.takeIf(String::isNotBlank)
                            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                            ?: LocalDate.now()
                        onPickInitialStart(initial) { picked -> start = picked.toString() }
                    },
                    onClear = { start = "" },
                )
            }

            PeriodSwitchRow(
                label = "根据历史自动预测",
                subtitle = "累计 3 次记录后自动按中位数校准",
                checked = automatic,
                onCheckedChange = { automatic = it },
            )

            PeriodSwitchRow(
                label = "经期前系统提醒",
                subtitle = "在预计来潮前推送本地通知",
                checked = reminder,
                onCheckedChange = { reminder = it },
            )

            AnimatedVisibility(visible = reminder) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PeriodStepperRow(
                        label = "提前提醒天数",
                        subtitle = "0 表示预计当天提醒",
                        value = reminderDays,
                        unit = "天",
                        min = 0,
                        max = 14,
                        onChange = { reminderDays = it },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(healthInnerGlass(isDark))
                            .border(0.6.dp, healthOuterContour(isDark), RoundedCornerShape(16.dp))
                            .clickable {
                                onPickReminderTime(reminderHour, reminderMinute) { h, m ->
                                    reminderHour = h
                                    reminderMinute = m
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = HugeIcons.Clock01,
                                contentDescription = null,
                                tint = MaterialTheme.chatUiTokens.accentHighlight,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "提醒时间",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface,
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute),
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.chatUiTokens.accentHighlight,
                        )
                    }

                    val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                    if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
                        Text(
                            text = "系统未允许精确闹钟权限，通知时间可能会略有延迟。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                        Text(
                            text = "当前应用通知权限未开启，系统无法显示提醒。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            PeriodSwitchRow(
                label = "允许助手常驻读取周期摘要",
                subtitle = "开启后 AI 助手可在对话中主动关怀周期状态",
                checked = summary,
                onCheckedChange = { summary = it },
            )

            if (error.isNotBlank()) {
                Text(
                    text = error,
                    color = colors.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedGlassButton(
                text = "取消",
                tone = FrostedButtonTone.Neutral,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            FrostedGlassButton(
                text = "保存设置",
                tone = FrostedButtonTone.Accent,
                onClick = {
                    if (periodLength >= cycleLength ||
                        cycleLength !in 15..120 ||
                        periodLength !in 1..30 ||
                        (start.isNotBlank() && runCatching { LocalDate.parse(start) }.isFailure)
                    ) {
                        error = "请检查经期长度与周期长度是否合理"
                    } else {
                        onSave(
                            s.copy(
                                cycleLength = cycleLength,
                                periodLength = periodLength,
                                automatic = automatic,
                                reminderEnabled = reminder,
                                reminderDays = reminderDays,
                                reminderHour = reminderHour,
                                reminderMinute = reminderMinute,
                                summaryEnabled = summary,
                            ),
                            start,
                        )
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PeriodStepperRow(
    label: String,
    subtitle: String,
    value: Int,
    unit: String,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(healthInnerGlass(isDark))
            .border(0.6.dp, healthOuterContour(isDark), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedCircleIconButton(
                icon = HugeIcons.MinusSign,
                contentDescription = "减少$label",
                useLiveBlur = false,
                enabled = value > min,
                size = 30.dp,
                iconSize = 14.dp,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChange((value - 1).coerceAtLeast(min))
                },
            )
            Text(
                text = "$value $unit",
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(48.dp),
            )
            FrostedCircleIconButton(
                icon = HugeIcons.Add01,
                contentDescription = "增加$label",
                useLiveBlur = false,
                enabled = value < max,
                size = 30.dp,
                iconSize = 14.dp,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChange((value + 1).coerceAtMost(max))
                },
            )
        }
    }
}

@Composable
private fun PeriodSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(healthInnerGlass(isDark))
            .border(0.6.dp, healthOuterContour(isDark), RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
        FrostedSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// ==================== 磨砂底部面板：经期区间记录 ====================

@Composable
private fun PeriodRecordSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    record: PeriodRecord?,
    selected: LocalDate,
    today: LocalDate,
    onPickDate: (DatePickerTarget, LocalDate, (LocalDate) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (PeriodRecord) -> Unit,
) {
    var start by remember(visible, record, selected) {
        mutableStateOf(record?.start ?: minOf(selected, today).toString())
    }
    var end by remember(visible, record) { mutableStateOf(record?.end.orEmpty()) }
    var exclude by remember(visible, record) { mutableStateOf(record?.excludePrevious ?: false) }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = if (record != null) "编辑经期记录" else "记录经期区间",
        subtitle = "支持只记录开始日期，结束日期可后续补充",
        onDismissRequest = onDismiss,
    ) {
        PeriodDateSelectorRow(
            label = "开始日期",
            value = start,
            canClear = false,
            onClick = {
                val initial = runCatching { LocalDate.parse(start) }.getOrElse { minOf(selected, today) }
                onPickDate(DatePickerTarget.RECORD_START, initial) { picked ->
                    start = picked.toString()
                }
            },
            onClear = {},
        )

        PeriodDateSelectorRow(
            label = "结束日期（可留空）",
            value = end,
            canClear = true,
            onClick = {
                val initial = end.takeIf(String::isNotBlank)
                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?: runCatching { LocalDate.parse(start) }.getOrElse { today }
                onPickDate(DatePickerTarget.RECORD_END, initial) { picked ->
                    end = picked.toString()
                }
            },
            onClear = { end = "" },
        )

        FrostedCheckRow(
            checked = exclude,
            onCheckedChange = { exclude = it },
            label = "前一次间隔存在漏记，不参与预测",
            subtitle = "避免因漏记拉长自动周期估算",
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedGlassButton(
                text = "取消",
                tone = FrostedButtonTone.Neutral,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            FrostedGlassButton(
                text = "保存记录",
                tone = FrostedButtonTone.Accent,
                onClick = {
                    onSave(
                        PeriodRecord(
                            start = start.trim(),
                            end = end.trim().ifBlank { null },
                            excludePrevious = exclude,
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PeriodDateSelectorRow(
    label: String,
    value: String,
    canClear: Boolean,
    onClick: () -> Unit,
    onClear: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(healthInnerGlass(isDark))
            .border(0.6.dp, healthOuterContour(isDark), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = HugeIcons.Calendar03,
            contentDescription = null,
            tint = MaterialTheme.chatUiTokens.accentHighlight,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = value.ifBlank { "点击选择日期" },
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = if (value.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                color = if (value.isNotBlank()) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
        if (canClear && value.isNotBlank()) {
            FrostedGlassPill(
                onClick = onClear,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("清除", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

// ==================== 磨砂底部面板：每日身体状况 ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodDaySheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    day: PeriodDay,
    onDismiss: () -> Unit,
    onSave: (PeriodDay) -> Unit,
) {
    var flow by remember(visible, day) { mutableStateOf(day.flow) }
    var pain by remember(visible, day) { mutableStateOf(day.pain) }
    var symptoms by remember(visible, day) { mutableStateOf(day.symptoms) }
    var mood by remember(visible, day) { mutableStateOf(day.mood) }
    var note by remember(visible, day) { mutableStateOf(day.note) }
    var sexualActivity by remember(visible, day) { mutableStateOf(day.sexualActivity) }
    var bodySymptoms by remember(visible, day) { mutableStateOf(day.bodySymptoms) }
    var discharge by remember(visible, day) { mutableStateOf(day.discharge) }

    val formattedDate = remember(day.date) {
        runCatching { formatMonthDay(LocalDate.parse(day.date)) }.getOrDefault(day.date)
    }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "$formattedDate · 身体状况",
        subtitle = "轻点胶囊快速记录，再次点击可取消",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PeriodLevelChipSection(
                title = "经量",
                choices = listOf("少", "中", "多"),
                value = flow,
                onChange = { flow = it },
            )
            PeriodLevelChipSection(
                title = "痛经",
                choices = listOf("轻度", "中度", "重度"),
                value = pain,
                onChange = { pain = it },
            )
            PeriodFlowChipSection(
                title = "性行为",
                choices = PeriodDayChoices.sexualActivity,
                selected = sexualActivity,
                onToggle = { sexualActivity = PeriodDayChoices.toggle(sexualActivity, it, "无") },
            )
            PeriodFlowChipSection(
                title = "全身感受",
                choices = PeriodDayChoices.general,
                selected = bodySymptoms,
                onToggle = { bodySymptoms = PeriodDayChoices.toggle(bodySymptoms, it, "一切正常") },
            )
            PeriodFlowChipSection(
                title = "头部",
                choices = PeriodDayChoices.head,
                selected = bodySymptoms,
                onToggle = { bodySymptoms = PeriodDayChoices.toggle(bodySymptoms, it, "一切正常") },
            )
            PeriodFlowChipSection(
                title = "腹部",
                choices = PeriodDayChoices.abdomen,
                selected = bodySymptoms,
                onToggle = { bodySymptoms = PeriodDayChoices.toggle(bodySymptoms, it, "一切正常") },
            )
            PeriodFlowChipSection(
                title = "其他身体状况",
                choices = PeriodDayChoices.other,
                selected = bodySymptoms,
                onToggle = { bodySymptoms = PeriodDayChoices.toggle(bodySymptoms, it, "一切正常") },
            )
            PeriodFlowChipSection(
                title = "分泌物",
                choices = PeriodDayChoices.discharge,
                selected = discharge,
                onToggle = { discharge = PeriodDayChoices.toggle(discharge, it) },
            )

            HorizontalDivider(color = MaterialTheme.chatUiTokens.hairlineDivider)

            Text(
                text = "补充记录",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FrostedTextField(
                value = symptoms,
                onValueChange = { symptoms = it },
                label = "其他症状",
                placeholder = "例如：轻微畏寒、犯困",
            )
            FrostedTextField(
                value = mood,
                onValueChange = { mood = it },
                label = "心情",
                placeholder = "例如：平静、有点烦躁",
            )
            FrostedTextField(
                value = note,
                onValueChange = { note = it },
                label = "备注",
                placeholder = "记录今天想留下的备忘...",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedGlassButton(
                text = "取消",
                tone = FrostedButtonTone.Neutral,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            FrostedGlassButton(
                text = "保存记录",
                tone = FrostedButtonTone.Accent,
                onClick = {
                    onSave(
                        day.copy(
                            flow = flow,
                            pain = pain,
                            symptoms = symptoms,
                            mood = mood,
                            note = note,
                            sexualActivity = sexualActivity,
                            bodySymptoms = bodySymptoms,
                            discharge = discharge,
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PeriodLevelChipSection(
    title: String,
    choices: List<String>,
    value: String,
    onChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            choices.forEach { choice ->
                FrostedSelectChip(
                    label = choice,
                    selected = value == choice,
                    showTickWhenSelected = true,
                    onClick = { onChange(if (value == choice) "" else choice) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (value.isNotBlank() && value !in choices) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "原记录：$value",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FrostedGlassPill(
                    onClick = { onChange("") },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("清除", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodFlowChipSection(
    title: String,
    choices: List<String>,
    selected: List<String>,
    onToggle: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            choices.forEach { choice ->
                FrostedSelectChip(
                    label = choice,
                    selected = choice in selected,
                    showTickWhenSelected = true,
                    onClick = { onToggle(choice) },
                )
            }
        }
    }
}
