/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.health

import android.os.Build
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Activity01
import me.rerere.hugeicons.stroke.ArrowDown01
import me.rerere.hugeicons.stroke.ArrowLeft01
import me.rerere.hugeicons.stroke.ArrowUp01
import me.rerere.hugeicons.stroke.Droplet
import me.rerere.hugeicons.stroke.Fire
import me.rerere.hugeicons.stroke.Moon02
import me.rerere.hugeicons.stroke.Pulse01
import me.rerere.hugeicons.stroke.Refresh01
import me.rerere.hugeicons.stroke.SmartWatch01
import me.rerere.hugeicons.stroke.Walking
import me.rerere.rikkahub.data.gadgetbridge.DailySummary
import me.rerere.rikkahub.data.gadgetbridge.HealthUiState
import me.rerere.rikkahub.data.gadgetbridge.SleepSummary
import me.rerere.rikkahub.data.gadgetbridge.StepsRange
import me.rerere.rikkahub.ui.components.ui.FrostedAmbientBackdrop
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedCollapsibleTopBar
import me.rerere.rikkahub.ui.components.ui.FrostedGlassButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.FrostedLargeHeader
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedSegmentedControl
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HealthPage(vm: HealthVM = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val navController = LocalNavController.current
    var showPeriod by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        vm.onPermissionResult(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else {
                true
            },
        )
    }

    AnimatedContent(
        targetState = showPeriod,
        transitionSpec = {
            if (targetState) {
                (slideInHorizontally(tween(220)) { it / 6 } + fadeIn(tween(200)))
                    .togetherWith(slideOutHorizontally(tween(160)) { -it / 10 } + fadeOut(tween(150)))
            } else {
                (slideInHorizontally(tween(220)) { -it / 8 } + fadeIn(tween(200)))
                    .togetherWith(slideOutHorizontally(tween(160)) { it / 6 } + fadeOut(tween(150)))
            }
        },
        label = "healthPageTransition",
    ) { viewingPeriod ->
        if (viewingPeriod) {
            PeriodPage(onBack = { showPeriod = false })
        } else {
            HealthDashboardScaffold(
                state = state,
                hasPermission = vm.hasManageStoragePermission(),
                onBack = { navController.popBackStack() },
                onRefresh = { vm.checkAndLoad() },
                onRequestPermission = {
                    vm.requestStoragePermissionIntent()?.let { permissionLauncher.launch(it) }
                },
                onOpenGadgetbridgeSettings = { vm.openGadgetbridgeExportSettings() },
                onStepsRangeChange = { vm.setStepsRange(it) },
                onOpenPeriod = { showPeriod = true },
            )
        }
    }
}

@Composable
private fun HealthDashboardScaffold(
    state: HealthUiState,
    hasPermission: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenGadgetbridgeSettings: () -> Unit,
    onStepsRangeChange: (StepsRange) -> Unit,
    onOpenPeriod: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val collapseRangePx = with(density) { 64.dp.toPx() }

    val scrollProgress by remember(listState, collapseRangePx) {
        derivedStateOf {
            val raw = if (listState.firstVisibleItemIndex > 0) {
                collapseRangePx
            } else {
                listState.firstVisibleItemScrollOffset.toFloat()
            }
            (raw / collapseRangePx).coerceIn(0f, 1f)
        }
    }

    val isDataReady = !state.isLoading && hasPermission && state.dbFileExists && state.error == null

    FrostedPageScaffold(
        topBarReservedHeight = 0.dp,
        bottomBarReservedHeight = 0.dp,
        backdrop = { FrostedAmbientBackdrop() },
        topBar = {
            FrostedCollapsibleTopBar(
                title = "健康数据",
                scrollProgressProvider = { scrollProgress },
                onBack = onBack,
            ) {
                FrostedCircleIconButton(
                    icon = HugeIcons.Refresh01,
                    contentDescription = "刷新健康数据",
                    useLiveBlur = true,
                    size = 38.dp,
                    iconSize = 17.dp,
                    onClick = onRefresh,
                )
            }
        },
    ) { contentPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 62.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 可折叠大标题头
            item(key = "large_header") {
                FrostedLargeHeader(
                    title = "健康数据",
                    scrollProgressProvider = { scrollProgress },
                )
            }

            if (isDataReady) {
                item(key = "vitals_hero") {
                    VitalsHeroCard(
                        heartRate = state.currentHeartRate,
                        steps = state.todaySteps,
                        calories = state.todayCalories,
                        spo2 = state.latestSpo2,
                        stress = state.latestStress,
                    )
                }

                item(key = "period_overview") {
                    PeriodOverview(onOpen = onOpenPeriod)
                }

                item(key = "steps_chart") {
                    StepsBarChartCard(
                        summaries = if (state.stepsRange == StepsRange.SEVEN_DAYS) {
                            state.dailySummaries7
                        } else {
                            state.dailySummaries30
                        },
                        range = state.stepsRange,
                        onRangeChange = onStepsRangeChange,
                    )
                }

                item(key = "hr_chart") {
                    HeartRateLineChartCard(summaries = state.dailySummaries7)
                }

                if (state.sleepSummaries.isNotEmpty()) {
                    item(key = "sleep_summary") {
                        SleepSummaryCard(summaries = state.sleepSummaries)
                    }
                }
            } else {
                // 未连接手环或加载中时，生理周期概览卡置顶呈现，不被手环提示压在下方
                item(key = "period_overview") {
                    PeriodOverview(onOpen = onOpenPeriod)
                }

                item(key = "gadgetbridge_status") {
                    when {
                        state.isLoading -> HealthLoadingCard()
                        !hasPermission -> GadgetbridgePermissionCard(onRequestPermission = onRequestPermission)
                        !state.dbFileExists -> GadgetbridgeNotFoundCard(
                            diagnosticInfo = state.error,
                            onRetry = onRefresh,
                            onOpenSettings = onOpenGadgetbridgeSettings,
                        )
                        else -> HealthErrorCard(
                            error = state.error.orEmpty(),
                            onRetry = onRefresh,
                        )
                    }
                }
            }
        }
    }
}

// ==================== 手环连接与引导卡片（温和降噪） ====================

@Composable
private fun HealthLoadingCard() {
    val isDark = LocalDarkMode.current
    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        surfaceAlpha = if (isDark) 0.38f else null,
        contentPadding = PaddingValues(24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.4.dp,
                color = MaterialTheme.chatUiTokens.accentHighlight,
            )
            Text(
                text = "正在同步手环健康数据...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GadgetbridgePermissionCard(onRequestPermission: () -> Unit) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val accent = MaterialTheme.chatUiTokens.accentHighlight

    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        surfaceAlpha = if (isDark) 0.38f else null,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = if (isDark) 0.20f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HugeIcons.SmartWatch01,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "连接手环健康数据",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Text(
                    text = "需授予存储权限以读取 Gadgetbridge 导出的数据库",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        FrostedGlassButton(
            text = "授予存储权限",
            tone = FrostedButtonTone.Accent,
            onClick = onRequestPermission,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun GadgetbridgeNotFoundCard(
    diagnosticInfo: String?,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val accent = MaterialTheme.chatUiTokens.accentHighlight
    var showDiagnostics by remember { mutableStateOf(false) }

    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        surfaceAlpha = if (isDark) 0.38f else null,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = if (isDark) 0.18f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HugeIcons.SmartWatch01,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "未检测到手环数据库",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Text(
                    text = "如使用 Gadgetbridge，开启自动导出后即可同步心率、步数与睡眠",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(healthInnerGlass(isDark))
                .border(0.6.dp, healthOuterContour(isDark), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = "预期路径：/sdcard/Download/手环/Gadgetbridge.db",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = colors.onSurfaceVariant,
            )
        }

        if (!diagnosticInfo.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showDiagnostics = !showDiagnostics }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (showDiagnostics) "收起路径诊断详情" else "查看路径诊断详情",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                Icon(
                    imageVector = if (showDiagnostics) HugeIcons.ArrowUp01 else HugeIcons.ArrowDown01,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            AnimatedVisibility(
                visible = showDiagnostics,
                enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(140)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(healthInnerGlass(isDark, lightAlpha = 0.34f, darkAlpha = 0.05f))
                        .border(0.6.dp, healthOuterContour(isDark), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                ) {
                    Text(
                        text = diagnosticInfo.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        lineHeight = 18.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedGlassButton(
                text = "重试读取",
                tone = FrostedButtonTone.Accent,
                onClick = onRetry,
                modifier = Modifier.weight(1f),
            )
            FrostedGlassButton(
                text = "手环设置",
                tone = FrostedButtonTone.Neutral,
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HealthErrorCard(error: String, onRetry: () -> Unit) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        surfaceAlpha = if (isDark) 0.38f else null,
        contentPadding = PaddingValues(18.dp),
    ) {
        Text(
            text = "读取健康数据失败",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = error,
            style = MaterialTheme.typography.bodySmall,
            color = colors.error,
        )
        Spacer(Modifier.height(14.dp))
        FrostedGlassButton(
            text = "重试",
            tone = FrostedButtonTone.Accent,
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ==================== 生命体征英雄卡（心率 + 今日四项核心体征） ====================

@Composable
private fun VitalsHeroCard(
    heartRate: Int?,
    steps: Int,
    calories: Int?,
    spo2: Int?,
    stress: Int?,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens

    val hrAccent = if (isDark) Color(0xFFF48FB1) else Color(0xFFDF5A7B)
    val stepsAccent = tokens.accentHighlight
    val calAccent = if (isDark) Color(0xFFF2B36B) else Color(0xFFD98A3E)
    val spo2Accent = if (isDark) Color(0xFF8FA8FF) else Color(0xFF5C7AEA)
    val stressAccent = if (isDark) Color(0xFFB39DDB) else Color(0xFF7E6BC4)

    val hasHr = heartRate != null && heartRate > 0

    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        surfaceAlpha = if (isDark) 0.40f else null,
        shadowElevation = 12.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        // 顶部实时心率区
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(hrAccent.copy(alpha = if (isDark) 0.22f else 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HugeIcons.Pulse01,
                    contentDescription = null,
                    tint = hrAccent,
                    modifier = Modifier.size(24.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "实时心率",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurfaceVariant,
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (hasHr) hrAccent.copy(alpha = if (isDark) 0.22f else 0.14f)
                                else healthInnerGlass(isDark),
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (hasHr) "监测中" else "暂无数据",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (hasHr) hrAccent else colors.onSurfaceVariant,
                        )
                    }
                }
                if (hasHr) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "$heartRate",
                            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                        )
                        Text(
                            text = "BPM",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 7.dp),
                        )
                    }
                } else {
                    Text(
                        text = "-- BPM",
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = tokens.hairlineDivider)
        Spacer(Modifier.height(14.dp))

        // 2x2 清透体征微卡片（整合步数/卡路里/血氧/压力，去除重复卡片）
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VitalMetricTile(
                    icon = HugeIcons.Walking,
                    label = "今日步数",
                    value = String.format(Locale.US, "%,d", steps),
                    subLabel = "目标 8,000",
                    progress = (steps / 8000f).coerceIn(0f, 1f),
                    accent = stepsAccent,
                    modifier = Modifier.weight(1f),
                )
                VitalMetricTile(
                    icon = HugeIcons.Fire,
                    label = "活动热量",
                    value = calories?.let { "$it" } ?: "--",
                    subLabel = if (calories != null) "kcal" else "暂无",
                    progress = calories?.let { (it / 500f).coerceIn(0f, 1f) },
                    accent = calAccent,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val spo2Status = when {
                    spo2 == null -> "暂无"
                    spo2 >= 95 -> "正常"
                    else -> "偏低"
                }
                VitalMetricTile(
                    icon = HugeIcons.Droplet,
                    label = "血氧饱和度",
                    value = spo2?.let { "$it%" } ?: "--",
                    subLabel = spo2Status,
                    progress = spo2?.let { ((it - 85f) / 15f).coerceIn(0f, 1f) },
                    accent = spo2Accent,
                    modifier = Modifier.weight(1f),
                )
                val stressStatus = when {
                    stress == null -> "暂无"
                    stress < 40 -> "放松"
                    stress < 70 -> "正常"
                    else -> "偏高"
                }
                VitalMetricTile(
                    icon = HugeIcons.Activity01,
                    label = "压力指数",
                    value = stress?.toString() ?: "--",
                    subLabel = stressStatus,
                    progress = stress?.let { (it / 100f).coerceIn(0f, 1f) },
                    accent = stressAccent,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun VitalMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    subLabel: String,
    progress: Float?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(healthInnerGlass(isDark))
            .border(0.6.dp, healthOuterContour(isDark), RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (isDark) 0.22f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1,
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(if (isDark) Color.White.copy(alpha = 0.08f) else colors.onSurface.copy(alpha = 0.06f)),
        ) {
            if (progress != null && progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceAtLeast(0.05f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.85f)),
                )
            }
        }
    }
}

// ==================== 步数统计胶囊柱状图 ====================

@Composable
private fun StepsBarChartCard(
    summaries: List<DailySummary>,
    range: StepsRange,
    onRangeChange: (StepsRange) -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val accent = MaterialTheme.chatUiTokens.accentHighlight
    val avgSteps = remember(summaries) {
        if (summaries.isEmpty()) 0 else (summaries.sumOf { it.steps } / summaries.size)
    }

    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        surfaceAlpha = if (isDark) 0.40f else null,
        shadowElevation = 10.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = HugeIcons.Walking,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "步数统计",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                }
                if (summaries.isNotEmpty()) {
                    Text(
                        text = "日均 ${String.format(Locale.US, "%,d", avgSteps)} 步",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            FrostedSegmentedControl(
                options = listOf(StepsRange.SEVEN_DAYS, StepsRange.THIRTY_DAYS),
                selectedOption = range,
                labelOf = { if (it == StepsRange.SEVEN_DAYS) "7天" else "30天" },
                onSelect = onRangeChange,
                modifier = Modifier.width(124.dp),
            )
        }

        Spacer(Modifier.height(14.dp))

        if (summaries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("暂无步数记录", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        } else {
            StepsBarChart(
                summaries = summaries,
                avgSteps = avgSteps,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp),
            )
        }
    }
}

@Composable
private fun StepsBarChart(
    summaries: List<DailySummary>,
    avgSteps: Int,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val barColor = MaterialTheme.chatUiTokens.accentHighlight
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dateFormatter = remember { DateTimeFormatter.ofPattern("M/d") }
    val maxSteps = summaries.maxOfOrNull { it.steps }?.coerceAtLeast(1) ?: 1

    Canvas(modifier = modifier) {
        val topPad = 18.dp.toPx()
        val bottomPad = 22.dp.toPx()
        val barAreaHeight = (size.height - topPad - bottomPad).coerceAtLeast(24f)
        val count = summaries.size.coerceAtLeast(1)
        val slotWidth = size.width / count
        val barWidth = (slotWidth * if (count <= 10) 0.48f else 0.62f).coerceIn(4.dp.toPx(), 24.dp.toPx())

        // 平均值虚线参考线
        if (avgSteps > 0) {
            val avgY = topPad + barAreaHeight * (1f - (avgSteps.toFloat() / maxSteps).coerceIn(0f, 1f))
            drawLine(
                color = barColor.copy(alpha = 0.35f),
                start = Offset(0f, avgY),
                end = Offset(size.width, avgY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            )
        }

        // 决定哪些索引绘制底部日期刻度，避免 30 天模式重叠
        val labelStep = if (count <= 10) 1 else (count / 5).coerceAtLeast(1)

        summaries.forEachIndexed { index, summary ->
            val centerX = slotWidth * (index + 0.5f)
            val left = centerX - barWidth / 2f
            val ratio = (summary.steps.toFloat() / maxSteps).coerceIn(0f, 1f)
            val barHeight = (ratio * barAreaHeight).coerceAtLeast(if (summary.steps > 0) 4.dp.toPx() else 0f)
            val topY = topPad + barAreaHeight - barHeight

            if (barHeight > 0f) {
                val radius = (barWidth / 2f).coerceAtMost(8.dp.toPx())
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(barColor, barColor.copy(alpha = 0.45f)),
                        startY = topY,
                        endY = topPad + barAreaHeight,
                    ),
                    topLeft = Offset(left, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(radius, radius),
                )
            }

            // 7天模式在柱顶标注数值
            if (count <= 10 && summary.steps > 0) {
                val stepText = if (summary.steps >= 1000) {
                    "${(summary.steps / 100f).roundToInt() / 10f}k"
                } else {
                    summary.steps.toString()
                }
                val stepLayout = textMeasurer.measure(
                    stepText,
                    style = TextStyle(color = labelColor, fontSize = 9.sp, fontFeatureSettings = "tnum"),
                )
                drawText(
                    stepLayout,
                    topLeft = Offset(
                        (centerX - stepLayout.size.width / 2f).coerceIn(0f, size.width - stepLayout.size.width),
                        (topY - stepLayout.size.height - 3.dp.toPx()).coerceAtLeast(0f),
                    ),
                )
            }

            // 底部日期刻度（首尾与采样点）
            val shouldShowDate = count <= 10 || index == 0 || index == count - 1 ||
                (index % labelStep == 0 && count - 1 - index >= labelStep / 2)
            if (shouldShowDate) {
                val dateText = summary.date.format(dateFormatter)
                val dateLayout = textMeasurer.measure(
                    dateText,
                    style = TextStyle(color = labelColor, fontSize = 10.sp, fontFeatureSettings = "tnum"),
                )
                val textX = (centerX - dateLayout.size.width / 2f)
                    .coerceIn(0f, (size.width - dateLayout.size.width).coerceAtLeast(0f))
                drawText(
                    dateLayout,
                    topLeft = Offset(textX, topPad + barAreaHeight + 6.dp.toPx()),
                )
            }
        }
    }
}

// ==================== 心率平滑趋势与区间带图 ====================

@Composable
private fun HeartRateLineChartCard(summaries: List<DailySummary>) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val hrAccent = if (isDark) Color(0xFFF48FB1) else Color(0xFFDF5A7B)
    val hasData = summaries.any { it.hrMax != null || it.hrAvg != null || it.hrMin != null }

    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        surfaceAlpha = if (isDark) 0.40f else null,
        shadowElevation = 10.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = HugeIcons.Pulse01,
                    contentDescription = null,
                    tint = hrAccent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "心率趋势（近7天）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HealthLegendChip(color = hrAccent, label = "均值")
                HealthLegendChip(color = hrAccent.copy(alpha = 0.28f), label = "高低区间")
            }
        }

        Spacer(Modifier.height(14.dp))

        if (!hasData) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("暂无心率趋势数据", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        } else {
            HeartRateTrendChart(
                summaries = summaries,
                accentColor = hrAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp),
            )
        }
    }
}

@Composable
private fun HealthLegendChip(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HeartRateTrendChart(
    summaries: List<DailySummary>,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val dateFormatter = remember { DateTimeFormatter.ofPattern("M/d") }
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceDotBg = MaterialTheme.colorScheme.surface

    val hrValues = summaries.flatMap { listOfNotNull(it.hrMax, it.hrAvg, it.hrMin) }.filter { it > 0 }
    val minHr = ((hrValues.minOrNull() ?: 50) - 8).coerceAtLeast(35)
    val maxHr = ((hrValues.maxOrNull() ?: 110) + 8).coerceAtLeast(minHr + 20)
    val hrRange = (maxHr - minHr).coerceAtLeast(1)

    Canvas(modifier = modifier) {
        val leftPad = 14.dp.toPx()
        val rightPad = 32.dp.toPx()
        val topPad = 10.dp.toPx()
        val bottomPad = 22.dp.toPx()
        val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(24f)
        val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(24f)
        val stepX = if (summaries.size > 1) chartWidth / (summaries.size - 1) else 0f

        fun hrToY(hr: Int): Float =
            topPad + chartHeight * (1f - ((hr - minHr).toFloat() / hrRange).coerceIn(0f, 1f))

        // 水平参考网格与右侧刻度
        val gridLabels = listOf(maxHr, (maxHr + minHr) / 2, minHr)
        gridLabels.forEach { value ->
            val y = hrToY(value)
            drawLine(
                color = labelColor.copy(alpha = 0.14f),
                start = Offset(leftPad, y),
                end = Offset(leftPad + chartWidth, y),
                strokeWidth = 0.8.dp.toPx(),
            )
            val layout = textMeasurer.measure(
                value.toString(),
                style = TextStyle(color = labelColor.copy(alpha = 0.75f), fontSize = 9.sp, fontFeatureSettings = "tnum"),
            )
            drawText(
                layout,
                topLeft = Offset(leftPad + chartWidth + 6.dp.toPx(), y - layout.size.height / 2f),
            )
        }

        // 每日最高-最低心率柔和胶囊区间柱
        val rangeBarWidth = 8.dp.toPx()
        summaries.forEachIndexed { index, summary ->
            val x = if (summaries.size > 1) leftPad + index * stepX else leftPad + chartWidth / 2f
            val hi = summary.hrMax?.takeIf { it > 0 }
            val lo = summary.hrMin?.takeIf { it > 0 }
            if (hi != null && lo != null && hi >= lo) {
                val topY = hrToY(hi)
                val bottomY = hrToY(lo)
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.22f),
                    topLeft = Offset(x - rangeBarWidth / 2f, topY),
                    size = Size(rangeBarWidth, (bottomY - topY).coerceAtLeast(4.dp.toPx())),
                    cornerRadius = CornerRadius(rangeBarWidth / 2f),
                )
            }
        }

        // 平均心率平滑三次贝塞尔曲线 + 柔光底部渐变填充
        val avgPoints = summaries.mapIndexedNotNull { index, summary ->
            val avg = summary.hrAvg?.takeIf { it > 0 } ?: return@mapIndexedNotNull null
            val x = if (summaries.size > 1) leftPad + index * stepX else leftPad + chartWidth / 2f
            Offset(x, hrToY(avg))
        }

        if (avgPoints.size >= 2) {
            val linePath = Path().apply {
                moveTo(avgPoints.first().x, avgPoints.first().y)
                for (i in 0 until avgPoints.size - 1) {
                    val p0 = avgPoints[i]
                    val p1 = avgPoints[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(avgPoints.last().x, topPad + chartHeight)
                lineTo(avgPoints.first().x, topPad + chartHeight)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.24f), Color.Transparent),
                    startY = topPad,
                    endY = topPad + chartHeight,
                ),
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        avgPoints.forEach { pt ->
            drawCircle(color = surfaceDotBg, radius = 4.6.dp.toPx(), center = pt)
            drawCircle(color = accentColor, radius = 3.0.dp.toPx(), center = pt)
        }

        // 底部日期刻度
        summaries.forEachIndexed { index, summary ->
            val x = if (summaries.size > 1) leftPad + index * stepX else leftPad + chartWidth / 2f
            val layout = textMeasurer.measure(
                summary.date.format(dateFormatter),
                style = TextStyle(color = labelColor, fontSize = 10.sp, fontFeatureSettings = "tnum"),
            )
            val tx = (x - layout.size.width / 2f).coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
            drawText(layout, topLeft = Offset(tx, topPad + chartHeight + 6.dp.toPx()))
        }
    }
}

// ==================== 最近睡眠卡片（带深睡/浅睡/REM 比例彩条） ====================

@Composable
private fun SleepSummaryCard(summaries: List<SleepSummary>) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens

    val deepColor = if (isDark) Color(0xFF7986CB) else Color(0xFF4C5FD5)
    val lightColor = if (isDark) Color(0xFF90CAF9) else Color(0xFF5FA8E8)
    val remColor = if (isDark) Color(0xFFB39DDB) else Color(0xFF8A75D6)

    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("M/d") }
    val recentList = remember(summaries) { summaries.take(7) }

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
            ) {
                Icon(
                    imageVector = HugeIcons.Moon02,
                    contentDescription = null,
                    tint = remColor,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "最近睡眠",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HealthLegendChip(color = deepColor, label = "深睡")
                HealthLegendChip(color = lightColor, label = "浅睡")
                HealthLegendChip(color = remColor, label = "REM")
            }
        }

        Spacer(Modifier.height(12.dp))

        recentList.forEachIndexed { index, summary ->
            val startZdt = Instant.ofEpochMilli(summary.timestamp).atZone(ZoneId.systemDefault())
            val endZdt = Instant.ofEpochMilli(summary.wakeupTime).atZone(ZoneId.systemDefault())
            val startDate = startZdt.toLocalDate().format(dateFormatter)
            val timeRange = "${startZdt.toLocalTime().format(timeFormatter)} - ${endZdt.toLocalTime().format(timeFormatter)}"
            val hours = summary.totalDuration / 60
            val mins = summary.totalDuration % 60

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = startDate,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            Text(
                                text = if (summary.isNap) "小憩" else "夜间睡眠",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = timeRange,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.onSurfaceVariant,
                        )
                    }

                    Text(
                        text = "${hours}h ${mins}m",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                }

                if (!summary.isNap && summary.totalDuration > 0) {
                    val stageTotal = (summary.deepSleep + summary.lightSleep + summary.remSleep).coerceAtLeast(1)
                    val deepWeight = (summary.deepSleep.toFloat() / stageTotal).coerceAtLeast(0f)
                    val lightWeight = (summary.lightSleep.toFloat() / stageTotal).coerceAtLeast(0f)
                    val remWeight = (summary.remSleep.toFloat() / stageTotal).coerceAtLeast(0f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (deepWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(deepWeight)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(deepColor),
                            )
                        }
                        if (lightWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(lightWeight)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(lightColor),
                            )
                        }
                        if (remWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(remWeight)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(remColor),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SleepStageText("深睡 ${summary.deepSleep}m", deepColor)
                        SleepStageText("浅睡 ${summary.lightSleep}m", lightColor)
                        SleepStageText("REM ${summary.remSleep}m", remColor)
                    }
                }
            }

            if (index < recentList.size - 1) {
                HorizontalDivider(color = tokens.hairlineDivider)
            }
        }
    }
}

@Composable
private fun SleepStageText(text: String, tint: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = tint,
    )
}
