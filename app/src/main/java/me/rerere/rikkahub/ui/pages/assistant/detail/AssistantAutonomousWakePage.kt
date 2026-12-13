package me.rerere.rikkahub.ui.pages.assistant.detail

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.rerere.ai.provider.ModelType
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Add01
import me.rerere.hugeicons.stroke.ArrowDown01
import me.rerere.hugeicons.stroke.ArrowRight01
import me.rerere.hugeicons.stroke.ArrowUp01
import me.rerere.rikkahub.data.ai.desire.AutonomousWakeForegroundService
import me.rerere.rikkahub.data.ai.desire.AutonomousWakeScheduler
import me.rerere.rikkahub.data.ai.desire.DesireRepository
import me.rerere.rikkahub.data.ai.desire.db.AutonomousItemEntity
import me.rerere.rikkahub.data.ai.desire.db.AutonomousWakePlanEntity
import me.rerere.rikkahub.data.ai.desire.defaultAutonomousWakeActivityGuide
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.ui.components.ai.ModelSelector
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedCollapsibleTopBar
import me.rerere.rikkahub.ui.components.ui.FrostedGlassButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedLargeHeader
import me.rerere.rikkahub.ui.components.ui.FrostedModalSheet
import me.rerere.rikkahub.ui.components.ui.FrostedOverlayDialog
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedSelectChip
import me.rerere.rikkahub.ui.components.ui.FrostedSwitch
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.components.ui.chatDelicateGlassRim
import me.rerere.rikkahub.ui.components.ui.rememberRetainedState
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.ui.theme.LocalChatCrystalGlass
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf
import java.text.DateFormat
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.uuid.Uuid

@Composable
fun AssistantAutonomousWakePage(id: String) {
    val vm: AssistantDetailVM = koinViewModel(parameters = { parametersOf(id) })
    val assistant by vm.assistant.collectAsState()
    val scheduler = koinInject<AutonomousWakeScheduler>()
    val repository = koinInject<DesireRepository>()
    val settingsStore = koinInject<SettingsStore>()
    val settings by settingsStore.settingsFlow.collectAsState()
    val navController = LocalNavController.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val scrollState = rememberScrollState()
    val collapseRangePx = with(LocalDensity.current) { 64.dp.toPx() }

    var planExpanded by rememberSaveable(id) { mutableStateOf(false) }
    var diagnosticsExpanded by remember(id) { mutableStateOf(false) }
    var manageableItems by remember(id) { mutableStateOf<List<AutonomousItemEntity>>(emptyList()) }
    var wakePlan by remember { mutableStateOf<AutonomousWakePlanEntity?>(null) }
    var diagnostics by remember(id) { mutableStateOf("") }
    var currentItem by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<AutonomousItemEntity?>(null) }
    var showNewItemDialog by remember { mutableStateOf(false) }
    var activityGuideDraft by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var deletingItem by remember { mutableStateOf<AutonomousItemEntity?>(null) }

    val configuredIntervalMinutes = (
        assistant.autonomousWakeIntervalMinutes
            ?: assistant.autonomousWakeIntervalHours.coerceIn(1, 24) * 60
        ).coerceIn(30, 720)
    var savingInterval by remember(id) { mutableStateOf(false) }
    var previewIntervalMinutes by remember(id) { mutableIntStateOf(configuredIntervalMinutes) }

    suspend fun refresh() {
        currentItem = repository.getAutonomousState(id)?.currentItem.orEmpty()
        manageableItems = repository.listManageableAutonomousItems(id)
        wakePlan = repository.getWakePlan(id)
    }

    LaunchedEffect(id) {
        while (true) {
            diagnostics = scheduler.getDiagnostics(id)
            delay(1_000)
        }
    }
    LaunchedEffect(id) {
        while (true) {
            runCatching { refresh() }
            delay(2_000)
        }
    }
    LaunchedEffect(configuredIntervalMinutes) {
        previewIntervalMinutes = configuredIntervalMinutes
    }

    fun commitInterval(minutes: Int) {
        val snapped = ((minutes + 15) / 30).coerceIn(1, 24) * 30
        previewIntervalMinutes = snapped
        if (!savingInterval && snapped != configuredIntervalMinutes) {
            savingInterval = true
            scope.launch {
                var saved = false
                try {
                    settingsStore.editAssistant(assistant.id) {
                        it.copy(autonomousWakeIntervalMinutes = snapped)
                    }
                    saved = true
                    scheduler.schedule(id, intervalMinutesOverride = snapped)
                    runCatching { refresh() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!saved) previewIntervalMinutes = configuredIntervalMinutes
                    val message = if (saved) "间隔已保存，重新排程失败" else "间隔保存失败"
                    scheduler.recordDiagnostic(id, message, e)
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                } finally {
                    savingInterval = false
                }
            }
        }
    }

    val accentText = remember(isDark, tokens.accentHighlight) {
        if (isDark) lerp(tokens.accentHighlight, Color.White, 0.28f)
        else lerp(tokens.accentHighlight, Color.Black, 0.12f)
    }
    val hairline = if (isDark) Color.White.copy(alpha = 0.11f) else Color(0xFF3C3046).copy(alpha = 0.10f)
    val innerGlassColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.44f)
    val tapePrimary = tokens.accentHighlight.copy(alpha = if (isDark) 0.24f else 0.17f)
    val tapeSecondary = colors.tertiary.copy(alpha = if (isDark) 0.22f else 0.18f)

    CompositionLocalProvider(LocalChatCrystalGlass provides !isDark) {
        FrostedPageScaffold(
            topBarReservedHeight = 0.dp,
            bottomBarReservedHeight = 0.dp,
            topBar = {
                FrostedCollapsibleTopBar(
                    title = "主动唤醒",
                    scrollProgressProvider = { (scrollState.value / collapseRangePx).coerceIn(0f, 1f) },
                    onBack = { navController.popBackStack() },
                )
            },
            overlay = { overlayHazeState ->
                WakeOverlays(
                    assistantId = id,
                    overlayHazeState = overlayHazeState,
                    showNewItemDialog = showNewItemDialog,
                    editingItem = editingItem,
                    activityGuideDraft = activityGuideDraft,
                    deletingItem = deletingItem,
                    onDismissItemDialog = {
                        showNewItemDialog = false
                        editingItem = null
                    },
                    onSaveItem = { content, progress, recurrenceType, recurrenceDayOfWeek, recurrenceTime ->
                        if (editingItem == null) {
                            repository.createAutonomousItem(
                                assistantId = id,
                                id = Uuid.random().toString(),
                                content = content,
                                resumeAt = null,
                                progress = progress,
                                recurrenceType = recurrenceType,
                                recurrenceDayOfWeek = recurrenceDayOfWeek,
                                recurrenceTime = recurrenceTime,
                            )
                        } else {
                            repository.updateAutonomousItem(
                                assistantId = id,
                                id = editingItem!!.id,
                                content = content,
                                progress = progress,
                                resumeAt = null,
                                updateResumeAt = false,
                                allowPaused = true,
                                recurrenceType = recurrenceType,
                                recurrenceDayOfWeek = recurrenceDayOfWeek,
                                recurrenceTime = recurrenceTime,
                            )
                        }
                        scheduler.schedule(id, reason = "设置页事项更新后重新计算自主唤醒计划", preserveExistingPlan = true)
                        refresh()
                    },
                    onActivityGuideDraftChange = { activityGuideDraft = it },
                    onSaveActivityGuide = { draft ->
                        val guide = draft.trim().takeUnless { it == defaultAutonomousWakeActivityGuide }
                        vm.update(vm.assistant.value.copy(autonomousWakeActivityGuide = guide))
                        activityGuideDraft = null
                    },
                    onDismissActivityGuide = { activityGuideDraft = null },
                    onDismissDelete = { deletingItem = null },
                    onConfirmDelete = { itemToDelete ->
                        scope.launch {
                            runCatching {
                                repository.setAutonomousItemStatus(id, itemToDelete.id, "cancelled", allowPaused = true)
                                refresh()
                            }.onFailure {
                                scheduler.recordDiagnostic(id, "事项删除失败：${it.message}", it)
                            }
                            deletingItem = null
                        }
                    },
                )
            },
        ) { contentPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(contentPadding)
                    .padding(top = 60.dp, start = 16.dp, end = 16.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                FrostedLargeHeader(
                    title = "主动唤醒",
                    scrollProgressProvider = { (scrollState.value / collapseRangePx).coerceIn(0f, 1f) },
                )

                // 1. 实体桌面磨砂翻页台钟 + 右侧滚花表冠调间隔
                val targetEpochMs = remember(
                    assistant.autonomousWakeEnabled,
                    previewIntervalMinutes,
                    configuredIntervalMinutes,
                    wakePlan,
                ) {
                    if (!assistant.autonomousWakeEnabled) {
                        null
                    } else if (previewIntervalMinutes == configuredIntervalMinutes &&
                        wakePlan != null &&
                        wakePlan?.status != "cancelled"
                    ) {
                        wakePlan?.scheduledAt
                    } else {
                        System.currentTimeMillis() + previewIntervalMinutes * 60_000L
                    }
                }
                val (hourText, minuteText) = remember(targetEpochMs) {
                    if (targetEpochMs == null) {
                        "--" to "--"
                    } else {
                        val localTime = Instant.ofEpochMilli(targetEpochMs)
                            .atZone(ZoneId.systemDefault())
                            .toLocalTime()
                        String.format(Locale.US, "%02d", localTime.hour) to
                            String.format(Locale.US, "%02d", localTime.minute)
                    }
                }

                WakeTabletopFlipClock(
                    enabled = assistant.autonomousWakeEnabled,
                    hourText = hourText,
                    minuteText = minuteText,
                    intervalText = "每 ${formatWakeInterval(previewIntervalMinutes)}",
                    intervalMinutes = previewIntervalMinutes,
                    canAdjustInterval = assistant.autonomousWakeEnabled && !savingInterval,
                    planExpanded = planExpanded,
                    hasPlan = wakePlan != null,
                    onToggleEnabled = { enabled ->
                        scheduler.recordDiagnostic(id, if (enabled) "用户打开开关，准备保存设置" else "用户关闭开关")
                        val updateJob = vm.update(assistant.copy(autonomousWakeEnabled = enabled))
                        scope.launch(Dispatchers.IO) {
                            updateJob.join()
                            if (updateJob.isCancelled) {
                                scheduler.recordDiagnostic(id, "开关保存任务失败或被取消，未启动唤醒")
                                return@launch
                            }
                            if (enabled) {
                                runCatching {
                                    scheduler.recordDiagnostic(id, "设置保存任务已完成")
                                    val plan = scheduler.schedule(
                                        id,
                                        delayMs = 0L,
                                        enabledOverride = true,
                                        intervalMinutesOverride = configuredIntervalMinutes,
                                    )
                                    // 前台点击直接启动，双通道调度在服务启动受限时兜底。
                                    runCatching {
                                        scheduler.recordDiagnostic(id, "正在请求立即启动服务")
                                        plan?.let {
                                            AutonomousWakeForegroundService.start(context, id, it.scheduledAt, it.version)
                                        }
                                    }.onFailure {
                                        scheduler.recordDiagnostic(id, "立即启动服务失败", it)
                                        android.util.Log.w("AutonomousWakePage", "Immediate wake service start failed", it)
                                    }
                                }.onFailure {
                                    scheduler.recordDiagnostic(id, "后台调度登记失败，未执行立即启动", it)
                                }
                            } else {
                                scheduler.cancel(id)
                            }
                        }
                    },
                    onTogglePlanExpanded = { planExpanded = !planExpanded },
                    onPreviewInterval = { previewIntervalMinutes = it },
                    onCommitInterval = { commitInterval(it) },
                    modelTrigger = {
                        ModelSelector(
                            modelId = assistant.autonomousWakeModelId,
                            providers = settings.providers,
                            type = ModelType.CHAT,
                            onClear = {
                                scope.launch {
                                    settingsStore.editAssistant(assistant.id) {
                                        it.copy(autonomousWakeModelId = null)
                                    }
                                }
                            },
                            customTrigger = { model, onClick ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onClick)
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = model?.displayName ?: "跟随聊天",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = accentText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Icon(
                                        imageVector = HugeIcons.ArrowRight01,
                                        contentDescription = "选择唤醒模型",
                                        tint = accentText,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            },
                            onSelect = { model ->
                                scope.launch {
                                    settingsStore.editAssistant(assistant.id) {
                                        it.copy(autonomousWakeModelId = model.id)
                                    }
                                }
                            },
                        )
                    },
                    planDetails = {
                        wakePlan?.let { plan ->
                            val detailShape = RoundedCornerShape(12.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isDark) {
                                            Modifier
                                                .clip(detailShape)
                                                .background(innerGlassColor)
                                                .border(0.6.dp, hairline, detailShape)
                                        } else {
                                            Modifier
                                                .chatDelicateGlassRim(detailShape)
                                                .clip(detailShape)
                                                .background(innerGlassColor)
                                        }
                                    )
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                WakeMetaRow("自主候选", formatWakeTime(plan.autonomousCandidateAt))
                                plan.itemCandidateAt?.let {
                                    WakeMetaRow("事项到期", formatWakeTime(it))
                                }
                                WakeMetaRow("调度", "${plan.source} · v${plan.version}")
                                if (plan.reason.isNotBlank()) {
                                    Text(
                                        text = plan.reason,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                        lineHeight = 16.sp,
                                    )
                                }
                            }
                        }
                    },
                )

                // 2. 此刻念头（整张同倾磨砂便签）
                FrostedStickyNote(
                    tiltDegrees = 1.1f,
                    tapeTint = tapePrimary,
                ) {
                    Text(
                        text = "此刻念头",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accentText,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = currentItem.ifBlank { "暂无念头" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (currentItem.isNotBlank()) colors.onSurface else colors.onSurfaceVariant,
                        lineHeight = 21.sp,
                    )
                }

                // 3. 后台事项（磨砂便利贴墙）
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "后台事项 (${manageableItems.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                        FrostedGlassPill(
                            tone = FrostedButtonTone.Accent,
                            onClick = { showNewItemDialog = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = HugeIcons.Add01,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "添加",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    if (manageableItems.isEmpty()) {
                        FrostedStickyNote(
                            tiltDegrees = -0.7f,
                            tapeTint = tapeSecondary,
                            onClick = { showNewItemDialog = true },
                        ) {
                            Text(
                                text = "暂无后台事项",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "点击此处或右上角添加",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            manageableItems.forEachIndexed { index, autonomousItem ->
                                key(id, autonomousItem.id) {
                                    var expanded by rememberSaveable { mutableStateOf(false) }
                                    var togglePending by remember { mutableStateOf(false) }
                                    val active = autonomousItem.status == "active"
                                    val baseTilt = when (index % 3) {
                                        0 -> 1.0f
                                        1 -> -0.9f
                                        else -> 0.7f
                                    }
                                    val scheduleLabel = remember(autonomousItem) {
                                        val period = when (autonomousItem.recurrenceType) {
                                            "daily" -> "每日"
                                            "weekly" -> "每周 · 星期${autonomousItem.recurrenceDayOfWeek}"
                                            else -> "一次性"
                                        }
                                        listOfNotNull(
                                            period,
                                            autonomousItem.recurrenceTime?.takeIf { it.isNotBlank() },
                                        ).joinToString(" · ")
                                    }

                                    FrostedStickyNote(
                                        tiltDegrees = if (expanded) 0f else baseTilt,
                                        tapeTint = if (index % 2 == 0) tapeSecondary else tapePrimary,
                                        onClick = { expanded = !expanded },
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = autonomousItem.content,
                                                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = colors.onSurface.copy(alpha = if (active) 1f else 0.52f),
                                                )
                                                Text(
                                                    text = scheduleLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.onSurfaceVariant,
                                                )
                                            }
                                            FrostedSwitch(
                                                checked = active,
                                                enabled = !togglePending,
                                                onCheckedChange = { enabled ->
                                                    togglePending = true
                                                    scope.launch {
                                                        try {
                                                            repository.setAutonomousItemEnabledManually(id, autonomousItem.id, enabled)
                                                            refresh()
                                                            scheduler.schedule(
                                                                id,
                                                                reason = "设置页事项开关变更",
                                                                preserveExistingPlan = true,
                                                            )
                                                            refresh()
                                                        } catch (e: CancellationException) {
                                                            throw e
                                                        } catch (e: Exception) {
                                                            scheduler.recordDiagnostic(id, "事项开关更新失败：${e.message}", e)
                                                        } finally {
                                                            togglePending = false
                                                        }
                                                    }
                                                },
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = expanded,
                                            enter = fadeIn() + expandVertically(),
                                            exit = fadeOut() + shrinkVertically(),
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                HorizontalDivider(color = hairline)
                                                val progressShape = RoundedCornerShape(12.dp)
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .then(
                                                            if (isDark) {
                                                                Modifier
                                                                    .clip(progressShape)
                                                                    .background(innerGlassColor)
                                                                    .border(0.6.dp, hairline, progressShape)
                                                            } else {
                                                                Modifier
                                                                    .chatDelicateGlassRim(progressShape)
                                                                    .clip(progressShape)
                                                                    .background(innerGlassColor)
                                                            }
                                                        )
                                                        .padding(10.dp),
                                                ) {
                                                    Text(
                                                        text = "进展：${autonomousItem.progress.ifBlank { "暂无进展" }}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.onSurfaceVariant,
                                                        lineHeight = 18.sp,
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = "编辑",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = accentText,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable { editingItem = autonomousItem }
                                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = "删除",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colors.error,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable { deletingItem = autonomousItem }
                                                            .padding(horizontal = 10.dp, vertical = 4.dp),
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

                // 4. 底部一体化便签卡（醒来可以干什么 + 后台工具 + 调度诊断）
                FrostedStickyNote(
                    tiltDegrees = if (diagnosticsExpanded) 0f else -0.7f,
                    tapeTint = tapePrimary,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                activityGuideDraft = assistant.autonomousWakeActivityGuide ?: defaultAutonomousWakeActivityGuide
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "醒来可以干什么",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "编辑",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = accentText,
                            )
                            Icon(
                                imageVector = HugeIcons.ArrowRight01,
                                contentDescription = null,
                                tint = accentText,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    HorizontalDivider(color = hairline)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "后台工具",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface,
                        )
                        Text(
                            text = if (settings.proactiveMessageSetting.allowAllToolsAndPlugins) "已开启" else "已关闭",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }

                    if (diagnostics.isNotBlank()) {
                        HorizontalDivider(color = hairline)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { diagnosticsExpanded = !diagnosticsExpanded }
                                .padding(top = 10.dp, bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "调度诊断",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onSurface,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = if (diagnosticsExpanded) "收起" else "展开",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentText,
                                    )
                                    Icon(
                                        imageVector = if (diagnosticsExpanded) HugeIcons.ArrowUp01 else HugeIcons.ArrowDown01,
                                        contentDescription = null,
                                        tint = accentText,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = diagnosticsExpanded,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                val diagShape = RoundedCornerShape(12.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (isDark) {
                                                Modifier
                                                    .clip(diagShape)
                                                    .background(innerGlassColor)
                                                    .border(0.6.dp, hairline, diagShape)
                                            } else {
                                                Modifier
                                                    .chatDelicateGlassRim(diagShape)
                                                    .clip(diagShape)
                                                    .background(innerGlassColor)
                                            }
                                        )
                                        .padding(10.dp),
                                ) {
                                    Text(
                                        text = diagnostics,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = colors.onSurfaceVariant,
                                        lineHeight = 17.sp,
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

@Composable
private fun WakeOverlays(
    assistantId: String,
    overlayHazeState: HazeState,
    showNewItemDialog: Boolean,
    editingItem: AutonomousItemEntity?,
    activityGuideDraft: String?,
    deletingItem: AutonomousItemEntity?,
    onDismissItemDialog: () -> Unit,
    onSaveItem: suspend (content: String, progress: String, recurrenceType: String, recurrenceDayOfWeek: Int?, recurrenceTime: String?) -> Unit,
    onActivityGuideDraftChange: (String) -> Unit,
    onSaveActivityGuide: (String) -> Unit,
    onDismissActivityGuide: () -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: (AutonomousItemEntity) -> Unit,
) {
    val itemSheetVisible = showNewItemDialog || editingItem != null
    val retainedItem = rememberRetainedState(editingItem)
    AutonomousItemSheet(
        visible = itemSheetVisible,
        overlayHazeState = overlayHazeState,
        item = if (showNewItemDialog) null else retainedItem,
        onDismiss = onDismissItemDialog,
        onSave = onSaveItem,
    )

    val retainedGuide = rememberRetainedState(activityGuideDraft)
    FrostedModalSheet(
        visible = activityGuideDraft != null,
        onDismissRequest = onDismissActivityGuide,
        overlayHazeState = overlayHazeState,
        title = "醒来可以干什么",
        headerTrailing = {
            FrostedGlassPill(
                onClick = { onActivityGuideDraftChange(defaultAutonomousWakeActivityGuide) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "恢复默认",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FrostedTextField(
                value = activityGuideDraft ?: retainedGuide.orEmpty(),
                onValueChange = onActivityGuideDraftChange,
                placeholder = "留空并保存可关闭这段提示",
                singleLine = false,
                minLines = 5,
                maxLines = 9,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FrostedGlassButton(
                    text = "取消",
                    tone = FrostedButtonTone.Neutral,
                    onClick = onDismissActivityGuide,
                    modifier = Modifier.weight(1f),
                )
                FrostedGlassButton(
                    text = "保存",
                    tone = FrostedButtonTone.Accent,
                    onClick = { onSaveActivityGuide(activityGuideDraft ?: retainedGuide.orEmpty()) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    val retainedDelete = rememberRetainedState(deletingItem)
    FrostedOverlayDialog(
        visible = deletingItem != null,
        onDismissRequest = onDismissDelete,
        overlayHazeState = overlayHazeState,
    ) {
        val target = deletingItem ?: retainedDelete
        Text(
            text = "删除事项？",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "“${target?.content.orEmpty()}”将从有效事项中移除，历史记录会保留。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedGlassButton(
                text = "取消",
                tone = FrostedButtonTone.Neutral,
                onClick = onDismissDelete,
                modifier = Modifier.weight(1f),
            )
            FrostedGlassButton(
                text = "删除",
                tone = FrostedButtonTone.Destructive,
                onClick = { target?.let(onConfirmDelete) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AutonomousItemSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    item: AutonomousItemEntity?,
    onDismiss: () -> Unit,
    onSave: suspend (content: String, progress: String, recurrenceType: String, recurrenceDayOfWeek: Int?, recurrenceTime: String?) -> Unit,
) {
    var content by remember(visible, item?.id) { mutableStateOf(item?.content.orEmpty()) }
    var progress by remember(visible, item?.id) { mutableStateOf(item?.progress.orEmpty()) }
    var recurrenceType by remember(visible, item?.id) { mutableStateOf(item?.recurrenceType ?: "none") }
    var recurrenceDay by remember(visible, item?.id) { mutableStateOf((item?.recurrenceDayOfWeek ?: 1).toString()) }
    var recurrenceTime by remember(visible, item?.id) { mutableStateOf(item?.recurrenceTime.orEmpty()) }
    var error by remember(visible, item?.id) { mutableStateOf("") }
    var saving by remember(visible, item?.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val recurrenceOptions = remember {
        listOf("none" to "不重复", "daily" to "每日", "weekly" to "每周")
    }

    FrostedModalSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        overlayHazeState = overlayHazeState,
        title = if (item == null) "添加事项" else "编辑事项",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FrostedTextField(
                value = content,
                onValueChange = { content = it },
                label = "事项内容",
                placeholder = "需要持续跟进或周期性提醒的事",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
            )

            FrostedTextField(
                value = progress,
                onValueChange = { progress = it },
                label = "进展",
                placeholder = "当前进度（可选）",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                recurrenceOptions.forEach { (value, label) ->
                    FrostedSelectChip(
                        label = label,
                        selected = recurrenceType == value,
                        onClick = { recurrenceType = value },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (recurrenceType == "weekly") {
                FrostedTextField(
                    value = recurrenceDay,
                    onValueChange = { recurrenceDay = it.filter(Char::isDigit).take(1) },
                    label = "星期几（1 周一至 7 周日）",
                    placeholder = "1-7",
                    keyboardType = KeyboardType.Number,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FrostedTextField(
                    value = recurrenceTime,
                    onValueChange = { recurrenceTime = it },
                    label = when (recurrenceType) {
                        "daily" -> "每天触发时段"
                        "weekly" -> "每周指定日触发时段"
                        else -> "触发时段（可选）"
                    },
                    placeholder = "例如 19:00-20:30",
                )
                Text(
                    text = if (recurrenceType == "none") {
                        "格式：HH:mm-HH:mm，留空随自然漫游"
                    } else {
                        "格式：HH:mm-HH:mm，不支持设置具体时间点"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            if (error.isNotBlank()) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FrostedGlassButton(
                    text = "取消",
                    tone = FrostedButtonTone.Neutral,
                    enabled = !saving,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                FrostedGlassButton(
                    text = if (saving) "保存中…" else "保存",
                    tone = FrostedButtonTone.Accent,
                    enabled = !saving,
                    onClick = {
                        val normalizedContent = content.trim()
                        val parsedDay = recurrenceDay.toIntOrNull()
                        val validTime = recurrenceTime.isBlank() || run {
                            val parts = recurrenceTime.split('-', '~')
                            if (parts.size == 2) {
                                val start = runCatching { LocalTime.parse(parts[0].trim()) }.getOrNull()
                                val end = runCatching { LocalTime.parse(parts[1].trim()) }.getOrNull()
                                start != null && end != null && start != end
                            } else false
                        }
                        when {
                            normalizedContent.isBlank() -> error = "请填写事项内容"
                            recurrenceTime.isNotBlank() && !validTime ->
                                error = "事项仅支持设置时段范围（如 19:00-20:30），不支持设置具体时间点"
                            recurrenceType != "none" && recurrenceTime.isBlank() ->
                                error = "重复事项需填写触发时段（如 19:00-20:30）"
                            recurrenceType == "weekly" && (parsedDay == null || parsedDay !in 1..7) ->
                                error = "星期几应填写 1 至 7"
                            else -> scope.launch {
                                saving = true
                                error = ""
                                runCatching {
                                    onSave(
                                        normalizedContent,
                                        progress.trim(),
                                        recurrenceType,
                                        parsedDay,
                                        recurrenceTime.trim().takeIf { it.isNotBlank() },
                                    )
                                }
                                    .onSuccess { onDismiss() }
                                    .onFailure { error = it.message ?: "保存失败" }
                                saving = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun WakeMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun formatWakeInterval(minutes: Int): String = if (minutes % 60 == 0) {
    "${minutes / 60} 小时"
} else {
    "${minutes / 60} 小时 ${minutes % 60} 分钟".removePrefix("0 小时 ")
}

private fun formatWakeTime(epochMs: Long?): String =
    epochMs?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "—"
