/*
 * 橘瓣 OrangeChat
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.insight

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokar.sonner.ToastType
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.ai.provider.ModelType
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Clock01
import me.rerere.hugeicons.stroke.Delete02
import me.rerere.hugeicons.stroke.Refresh01
import me.rerere.hugeicons.stroke.Search01
import me.rerere.hugeicons.stroke.Settings03
import me.rerere.rikkahub.data.insight.InsightCollectionWorker
import me.rerere.rikkahub.data.insight.InsightConfigEntity
import me.rerere.rikkahub.data.insight.InsightItemEntity
import me.rerere.rikkahub.data.insight.InsightPoolService
import me.rerere.rikkahub.ui.components.ai.ModelSelector
import me.rerere.rikkahub.ui.components.ui.FrostedAmbientBackdrop
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedCollapsibleTopBar
import me.rerere.rikkahub.ui.components.ui.FrostedGlassButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedLargeHeader
import me.rerere.rikkahub.ui.components.ui.FrostedModalSheet
import me.rerere.rikkahub.ui.components.ui.FrostedOverlayDialog
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.components.ui.rememberRetainedState
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.ui.context.LocalToaster
import me.rerere.rikkahub.ui.hooks.rememberUserSettingsState
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import org.koin.compose.koinInject
import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlin.uuid.Uuid

private data class InsightDirectoryEntry(
    val item: InsightItemEntity,
    val dayLabel: String,
    val showDayHeader: Boolean,
    val indexNumber: Int,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightPoolPage(assistantId: String, batchId: String? = null) {
    val service: InsightPoolService = koinInject()
    val navController = LocalNavController.current
    val toaster = LocalToaster.current
    val haptic = LocalHapticFeedback.current
    val settings by rememberUserSettingsState()
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val isDark = LocalDarkMode.current
    val density = LocalDensity.current
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme

    val config by remember(service, assistantId) { service.observeConfig(assistantId) }
        .collectAsStateWithLifecycle(null)
    val feedback by remember(service, assistantId) { service.observeFeedback(assistantId) }
        .collectAsStateWithLifecycle(emptyList())
    val globalConfig by remember(service) { service.observeGlobalSettings() }
        .collectAsStateWithLifecycle(null)
    val retained by remember(assistantId) { service.observe(assistantId, System.currentTimeMillis()) }
        .collectAsStateWithLifecycle(emptyList())

    var keywords by remember(assistantId, config?.keywords) { mutableStateOf(config?.keywords.orEmpty()) }
    var sources by remember(assistantId, config?.sources) {
        mutableStateOf((config ?: InsightConfigEntity(assistantId)).sources)
    }
    var blockedUrls by remember(config?.blockedUrls, assistantId) { mutableStateOf(config?.blockedUrls.orEmpty()) }
    var blockedKeywords by remember(config?.blockedKeywords, assistantId) {
        mutableStateOf(config?.blockedKeywords.orEmpty())
    }
    var interval by remember(assistantId, config?.intervalHours) {
        mutableStateOf((config?.intervalHours ?: 12).toString())
    }
    var size by remember(assistantId, config?.batchSize) {
        mutableStateOf((config?.batchSize ?: 5).toString())
    }

    var target by remember(batchId) { mutableStateOf(batchId) }
    var selectedCategory by rememberSaveable(assistantId) { mutableStateOf<String?>(null) }
    var expandedId by rememberSaveable(assistantId) { mutableStateOf<String?>(null) }
    var pendingDeleteItem by remember(assistantId) { mutableStateOf<InsightItemEntity?>(null) }
    var wallClock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showSettings by remember(assistantId) { mutableStateOf(false) }
    var showDetails by remember(assistantId) { mutableStateOf(false) }
    var showCollectConfirm by remember(assistantId) { mutableStateOf(false) }

    val batchFiltered = remember(retained, target) {
        retained.filter { target == null || it.batchId == target }
    }
    val categories = remember(batchFiltered) {
        batchFiltered.mapNotNull { it.category.trim().takeIf { c -> c.isNotEmpty() } }.distinct()
    }
    LaunchedEffect(categories, selectedCategory) {
        if (selectedCategory != null && selectedCategory !in categories) {
            selectedCategory = null
        }
    }
    val displayed = remember(batchFiltered, selectedCategory) {
        if (selectedCategory == null) batchFiltered
        else batchFiltered.filter { it.category.trim() == selectedCategory }
    }
    LaunchedEffect(displayed, expandedId) {
        if (expandedId != null && displayed.none { it.id == expandedId }) {
            expandedId = null
        }
    }

    val today = remember { LocalDate.now() }
    val directoryEntries = remember(displayed, today) {
        var lastDay: String? = null
        displayed.mapIndexed { idx, item ->
            val label = formatInsightDayGroup(item.publishedAt ?: item.createdAt, today)
            val isNewDay = label != lastDay
            lastDay = label
            InsightDirectoryEntry(
                item = item,
                dayLabel = label,
                showDayHeader = isNewDay,
                indexNumber = idx + 1,
            )
        }
    }

    val currentRun = config
    val queued = currentRun?.lastRunStatus == "queued"
    val queuedAt = currentRun?.lastRunStartedAt ?: 0L
    val queueStalled = queued && (queuedAt <= 0 || wallClock - queuedAt >= 120_000L)
    val isCollecting = currentRun?.lastRunStatus == "running" || (queued && !queueStalled)

    LaunchedEffect(queued, queuedAt) {
        if (queued && queuedAt > 0) {
            delay((queuedAt + 120_000L - System.currentTimeMillis()).coerceAtLeast(0))
            wallClock = System.currentTimeMillis()
        }
    }

    val triggerCollect: () -> Unit = {
        if (!isCollecting) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
                service.markCollectionQueued(assistantId)
                InsightCollectionWorker.collectNow(context, assistantId)
            }
        }
    }

    // 朝暮笺同款滚动折叠状态（纯 draw 阶段读取，避免滚动期频繁重组）
    val listState = rememberLazyListState()
    val collapseRangePx = with(density) { 68.dp.toPx() }
    val collapseProgressProvider: () -> Float = {
        when {
            listState.firstVisibleItemIndex > 0 -> 1f
            else -> (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
        }
    }

    val spinAngle by if (isCollecting) {
        val transition = rememberInfiniteTransition(label = "insightSpin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "insightSpinAngle",
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    FrostedPageScaffold(
        topBarReservedHeight = 0.dp,
        bottomBarReservedHeight = 0.dp,
        backdrop = { FrostedAmbientBackdrop() },
        topBar = {
            FrostedCollapsibleTopBar(
                title = "见闻池",
                scrollProgressProvider = collapseProgressProvider,
                onBack = { navController.popBackStack() },
                buttonSize = 36.dp,
            ) {
                FrostedCircleIconButton(
                    icon = HugeIcons.Refresh01,
                    contentDescription = if (isCollecting) "正在寻找见闻" else "寻找见闻",
                    useLiveBlur = true,
                    enabled = !isCollecting,
                    size = 36.dp,
                    iconSize = 17.dp,
                    onClick = { showCollectConfirm = true },
                    modifier = Modifier.graphicsLayer {
                        rotationZ = spinAngle
                    },
                )
                FrostedCircleIconButton(
                    icon = HugeIcons.Clock01,
                    contentDescription = "最近采集记录",
                    useLiveBlur = true,
                    size = 36.dp,
                    iconSize = 17.dp,
                    onClick = { showDetails = true },
                )
                FrostedCircleIconButton(
                    icon = HugeIcons.Settings03,
                    contentDescription = "采集设置",
                    useLiveBlur = true,
                    size = 36.dp,
                    iconSize = 17.dp,
                    onClick = { showSettings = true },
                )
            }
        },
        overlay = { overlayHazeState ->
            FrostedOverlayDialog(
                visible = showCollectConfirm,
                overlayHazeState = overlayHazeState,
                onDismissRequest = { showCollectConfirm = false },
            ) {
                Text(
                    text = if (queueStalled) "重新尝试收集见闻？" else "立即收集新见闻？",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FrostedGlassButton(
                        text = "取消",
                        tone = FrostedButtonTone.Neutral,
                        onClick = { showCollectConfirm = false },
                        modifier = Modifier.weight(1f),
                    )
                    FrostedGlassButton(
                        text = if (queueStalled) "重试收集" else "开始收集",
                        tone = FrostedButtonTone.Accent,
                        onClick = {
                            showCollectConfirm = false
                            triggerCollect()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            val retainedDelete = rememberRetainedState(pendingDeleteItem)
            FrostedOverlayDialog(
                visible = pendingDeleteItem != null,
                overlayHazeState = overlayHazeState,
                onDismissRequest = { pendingDeleteItem = null },
            ) {
                Text(
                    text = "删除这条见闻？",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "删除后会从见闻池移除，并保留去重记录，避免再次推送。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FrostedGlassButton(
                        text = "取消",
                        tone = FrostedButtonTone.Neutral,
                        onClick = { pendingDeleteItem = null },
                        modifier = Modifier.weight(1f),
                    )
                    FrostedGlassButton(
                        text = "确认删除",
                        tone = FrostedButtonTone.Destructive,
                        onClick = {
                            val targetItem = retainedDelete ?: return@FrostedGlassButton
                            pendingDeleteItem = null
                            if (expandedId == targetItem.id) expandedId = null
                            scope.launch {
                                try {
                                    service.delete(assistantId, targetItem.id)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toaster.show("已删除见闻")
                                } catch (error: Exception) {
                                    if (error is CancellationException) throw error
                                    toaster.show("删除失败，请重试", type = ToastType.Error)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            InsightRecentRunDialog(
                visible = showDetails,
                overlayHazeState = overlayHazeState,
                run = currentRun,
                isCollecting = isCollecting,
                queueStalled = queueStalled,
                onDismiss = { showDetails = false },
            )

            InsightSettingsSheet(
                visible = showSettings,
                overlayHazeState = overlayHazeState,
                globalCurationModelId = globalConfig?.curationModelId,
                providers = settings.providers,
                keywords = keywords,
                sources = sources,
                blockedUrls = blockedUrls,
                blockedKeywords = blockedKeywords,
                interval = interval,
                size = size,
                onSelectGlobalModel = { modelId ->
                    scope.launch { service.saveGlobalCurationModel(modelId) }
                },
                onKeywordsChange = { keywords = it },
                onSourcesChange = { sources = it },
                onBlockedUrlsChange = { blockedUrls = it },
                onBlockedKeywordsChange = { blockedKeywords = it },
                onIntervalChange = { interval = it.filter(Char::isDigit) },
                onSizeChange = { size = it.filter(Char::isDigit) },
                onSave = {
                    scope.launch {
                        val updatedConfig = (config ?: InsightConfigEntity(assistantId)).copy(
                            keywords = keywords,
                            sources = sources,
                            blockedUrls = blockedUrls,
                            blockedKeywords = blockedKeywords,
                            intervalHours = interval.toIntOrNull() ?: 12,
                            batchSize = size.toIntOrNull() ?: 5,
                        )
                        service.saveConfig(updatedConfig)
                        InsightCollectionWorker.reschedule(context)
                        showSettings = false
                        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        toaster.show("已保存采集设置", type = ToastType.Success)
                    }
                },
                onDismiss = { showSettings = false },
            )
        },
    ) { contentPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + 60.dp,
                bottom = contentPadding.calculateBottomPadding() + 32.dp,
                start = 18.dp,
                end = 18.dp,
            ),
        ) {
            // 内容流顶部：大号「见闻池」（向上滑动时淡出并吸附到顶栏）
            item(key = "insight_large_title") {
                val inlineStatus = when {
                    isCollecting -> "搜集中…"
                    queueStalled -> "未启动"
                    currentRun?.lastRunStatus == "failed" -> "上次未能更新"
                    else -> null
                }
                FrostedLargeHeader(
                    title = "见闻池",
                    scrollProgressProvider = collapseProgressProvider,
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                    titleTrailing = inlineStatus?.let { status ->
                        {
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (queueStalled || currentRun?.lastRunStatus == "failed") {
                                    colors.error
                                } else {
                                    tokens.accentHighlight
                                },
                                modifier = Modifier.padding(bottom = 5.dp),
                            )
                        }
                    },
                )
            }

            // 同批筛选轻量行（无外框，保持纯排版风格）
            if (target != null) {
                item(key = "insight_batch_filter") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "同批见闻 · ${batchFiltered.size}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = colors.onSurfaceVariant,
                        )
                        Text(
                            text = "查看全部",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = tokens.accentHighlight,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { target = null }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            // 无胶囊栏目下划线 Tab
            if (categories.size >= 2) {
                item(key = "insight_category_tabs") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            item(key = "cat_all") {
                                InsightUnderlineTab(
                                    label = "全部",
                                    selected = selectedCategory == null,
                                    onClick = {
                                        selectedCategory = null
                                        expandedId = null
                                    },
                                )
                            }
                            items(categories, key = { it }) { cat ->
                                InsightUnderlineTab(
                                    label = cat,
                                    selected = selectedCategory == cat,
                                    onClick = {
                                        selectedCategory = if (selectedCategory == cat) null else cat
                                        expandedId = null
                                    },
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = tokens.hairlineDivider)
                    }
                }
            }

            // 空状态
            if (directoryEntries.isEmpty()) {
                item(key = "insight_empty") {
                    InsightEmptyState(
                        isBatchFiltered = target != null,
                        isCategoryFiltered = selectedCategory != null,
                        isCollecting = isCollecting,
                        onAction = {
                            when {
                                selectedCategory != null -> selectedCategory = null
                                target != null -> target = null
                                else -> triggerCollect()
                            }
                        },
                    )
                }
            } else {
                // 极简纯文字目录 + 原地浮起晶莹磨砂卡（点击任意条目平滑浮起，自动收起上一条）
                itemsIndexed(directoryEntries, key = { _, entry -> entry.item.id }) { idx, entry ->
                    val item = entry.item
                    val isExpanded = expandedId == item.id
                    val prevExpanded = idx > 0 && directoryEntries[idx - 1].item.id == expandedId
                    val feedbackKey = item.id
                    val action = feedback.firstOrNull {
                        it.topicId == feedbackKey || (it.topicId.isBlank() && it.keyword == item.title.take(60))
                    }?.action
                    val isValid = item.expiresAt > wallClock
                    val sourceLinks = remember(item.sourceRefs, item.url, item.source) {
                        val extra = runCatching {
                            Json.parseToJsonElement(item.sourceRefs).jsonArray.mapNotNull { raw ->
                                val obj = raw.jsonObject
                                val source = obj["source"]?.jsonPrimitive?.content.orEmpty()
                                val url = obj["url"]?.jsonPrimitive?.content.orEmpty()
                                (source to url).takeIf { url.startsWith("http") }
                            }
                        }.getOrDefault(emptyList())
                        buildList {
                            if (item.url.startsWith("http")) add(item.source to item.url)
                            extra.filterNot { it.second == item.url }.forEach(::add)
                        }.distinctBy { it.second }
                    }

                    val onFeedback: (String) -> Unit = { value ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            try {
                                service.feedback(assistantId, feedbackKey, value, item)
                                toaster.show(
                                    if (value == "less") "已标记少推" else "已标记多推",
                                    type = ToastType.Success,
                                )
                            } catch (error: Exception) {
                                if (error is CancellationException) throw error
                                toaster.show("反馈保存失败", type = ToastType.Error)
                            }
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        // 按真实日期自然分隔的静谧日期眉标
                        if (entry.showDayHeader) {
                            if (idx > 0 && !prevExpanded) {
                                HorizontalDivider(
                                    thickness = 0.6.dp,
                                    color = tokens.hairlineDivider,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                            Text(
                                text = entry.dayLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.2.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurfaceVariant.copy(alpha = 0.56f),
                                modifier = Modifier.padding(
                                    top = if (idx == 0) 14.dp else 18.dp,
                                    bottom = 6.dp,
                                    start = 2.dp,
                                ),
                            )
                        } else if (!isExpanded && !prevExpanded) {
                            HorizontalDivider(
                                thickness = 0.6.dp,
                                color = tokens.hairlineDivider,
                            )
                        }

                        InsightSwipeDeleteWrapper(
                            onDelete = { pendingDeleteItem = item },
                        ) { isRevealed, closeMenu ->
                            AnimatedContent(
                                targetState = isExpanded,
                                transitionSpec = {
                                    (fadeIn(tween(200)) + scaleIn(
                                        initialScale = if (targetState) 0.985f else 0.995f,
                                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 400f),
                                    )) togetherWith fadeOut(tween(130)) using SizeTransform(
                                        clip = false,
                                        sizeAnimationSpec = { _, _ ->
                                            spring(dampingRatio = 0.88f, stiffness = 380f)
                                        },
                                    )
                                },
                                label = "insightLift_${item.id}",
                            ) { lifted ->
                                if (lifted) {
                                    InsightLiftedCrystalCard(
                                        entry = entry,
                                        isValid = isValid,
                                        action = action,
                                        links = sourceLinks,
                                        showSameBatch = target == null && item.batchId.isNotBlank(),
                                        onCollapse = {
                                            if (isRevealed) closeMenu()
                                            else {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                expandedId = null
                                            }
                                        },
                                        onOpenUrl = { url ->
                                            if (isRevealed) closeMenu()
                                            else runCatching { uriHandler.openUri(url) }
                                        },
                                        onFeedback = { value ->
                                            if (isRevealed) closeMenu() else onFeedback(value)
                                        },
                                        onFilterBatch = {
                                            if (isRevealed) closeMenu() else target = item.batchId
                                        },
                                    )
                                } else {
                                    InsightDirectoryRow(
                                        entry = entry,
                                        isValid = isValid,
                                        action = action,
                                        onClick = {
                                            if (isRevealed) {
                                                closeMenu()
                                            } else {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                expandedId = item.id
                                            }
                                        },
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
private fun InsightUnderlineTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.72f),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Box(
            modifier = Modifier
                .width(if (selected) 20.dp else 0.dp)
                .height(1.8.dp)
                .clip(CircleShape)
                .background(tokens.accentHighlight),
        )
    }
}

/**
 * 一级极简纯文字目录行：零外框、零胶囊、一眼扫清所有条目
 */
@Composable
private fun InsightDirectoryRow(
    entry: InsightDirectoryEntry,
    isValid: Boolean,
    action: String?,
    onClick: () -> Unit,
) {
    val item = entry.item
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val timeText = remember(item.publishedAt, item.createdAt) {
        formatInsightClockTime(item.publishedAt ?: item.createdAt)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = entry.indexNumber.toString().padStart(2, '0'),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum",
            ),
            color = colors.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.padding(top = 4.dp),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = 15.5.sp,
                    lineHeight = 23.sp,
                ),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (item.category.isNotBlank()) {
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.accentHighlight.copy(alpha = 0.90f),
                        maxLines = 1,
                    )
                }
                val restMeta = listOfNotNull(
                    item.source.takeIf { it.isNotBlank() },
                    timeText.takeIf { it.isNotBlank() },
                    if (!isValid) "已过期" else null,
                ).joinToString(" · ")
                if (restMeta.isNotBlank()) {
                    Text(
                        text = if (item.category.isNotBlank()) "· $restMeta" else restMeta,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (action == "more" || action == "less") {
                    Text(
                        text = if (action == "more") "· 已多推" else "· 已少推",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (action == "more") tokens.accentHighlight else colors.error,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 原地浮起晶莹细边磨砂阅读卡：完全沿用朝暮笺 CheckinGlassSectionCard 的光学玻璃参数
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InsightLiftedCrystalCard(
    entry: InsightDirectoryEntry,
    isValid: Boolean,
    action: String?,
    links: List<Pair<String, String>>,
    showSameBatch: Boolean,
    onCollapse: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onFeedback: (String) -> Unit,
    onFilterBatch: () -> Unit,
) {
    val item = entry.item
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val cornerRadius = if (isDark) 20.dp else 24.dp
    val timeText = remember(item.publishedAt, item.createdAt) {
        formatInsightClockTime(item.publishedAt ?: item.createdAt)
    }

    FrostedGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(cornerRadius),
        surfaceAlpha = if (isDark) 0.14f else null,
        sheenAlphaScale = if (isDark) 1.15f else null,
        shadowElevation = 0.dp,
        contentPadding = PaddingValues(0.dp),
    ) {
        // 内部包裹 animateContentSize，避免裁切 FrostedGlassCard 的晶莹细边外侧柔影
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(spring(dampingRatio = 0.88f, stiffness = 380f))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部点击区：再点标题可平滑落回纯文字目录
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCollapse),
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
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = entry.indexNumber.toString().padStart(2, '0'),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum",
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accentHighlight,
                        )
                        if (item.category.isNotBlank()) {
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.accentHighlight,
                            )
                        }
                        val meta = listOfNotNull(
                            item.source.takeIf { it.isNotBlank() },
                            timeText.takeIf { it.isNotBlank() },
                            if (!isValid) "已过期" else null,
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = "· $meta",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.onSurfaceVariant.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Text(
                        text = "收起",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.56f),
                    )
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.sp,
                        lineHeight = 26.sp,
                        letterSpacing = (-0.2).sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
            }

            if (item.summary.isNotBlank()) {
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 22.sp,
                    ),
                    color = colors.onSurfaceVariant,
                )
            }

            // 可聊角度：清透纯白微玻璃便签块（禁用发脏的 cardInnerSurface，不使用竖线套路）
            if (item.hook.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.06f)
                            else Color.White.copy(alpha = 0.42f),
                        )
                        .border(0.6.dp, tokens.hairlineDivider, RoundedCornerShape(14.dp))
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "可聊角度",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.62f),
                    )
                    Text(
                        text = item.hook,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        ),
                        color = colors.onSurface.copy(alpha = 0.92f),
                    )
                }
            }

            // 底部互动栏：左域名外链，右同批 + 多推/少推
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val primaryLink = links.firstOrNull()
                if (primaryLink != null) {
                    Text(
                        text = "${extractDomainLabel(primaryLink.second, primaryLink.first)} ↗",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.accentHighlight,
                        textDecoration = TextDecoration.Underline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenUrl(primaryLink.second) }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (showSameBatch) {
                        Text(
                            text = "同批",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onFilterBatch)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        )
                    }
                    InsightFeedbackChip(
                        label = if (action == "more") "已多推" else "多推",
                        selected = action == "more",
                        destructive = false,
                        onClick = { onFeedback("more") },
                    )
                    InsightFeedbackChip(
                        label = if (action == "less") "已少推" else "少推",
                        selected = action == "less",
                        destructive = true,
                        onClick = { onFeedback("less") },
                    )
                }
            }

            if (links.size > 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    links.drop(1).forEach { (source, url) ->
                        Text(
                            text = "${extractDomainLabel(url, source)} ↗",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accentHighlight.copy(alpha = 0.88f),
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onOpenUrl(url) }
                                .padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightFeedbackChip(
    label: String,
    selected: Boolean,
    destructive: Boolean,
    onClick: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val activeColor = if (destructive) colors.error else tokens.accentHighlight
    val bg = when {
        selected -> activeColor.copy(alpha = if (isDark) 0.28f else 0.16f)
        isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.White.copy(alpha = 0.44f)
    }
    val border = if (selected) activeColor.copy(alpha = 0.44f) else tokens.hairlineDivider
    val fg = when {
        selected && isDark -> lerp(activeColor, Color.White, 0.24f)
        selected -> activeColor
        else -> colors.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(0.65.dp, border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun InsightEmptyState(
    isBatchFiltered: Boolean,
    isCategoryFiltered: Boolean,
    isCollecting: Boolean,
    onAction: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(tokens.accentHighlight.copy(alpha = if (isDark) 0.18f else 0.11f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = HugeIcons.Search01,
                contentDescription = null,
                tint = tokens.accentHighlight,
                modifier = Modifier.size(19.dp),
            )
        }
        Text(
            text = when {
                isCategoryFiltered -> "该分类下暂无见闻"
                isBatchFiltered -> "这个批次暂无见闻"
                else -> "还没有见闻"
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FrostedGlassPill(
            emphasized = true,
            enabled = !isCollecting || isBatchFiltered || isCategoryFiltered,
            onClick = onAction,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = when {
                    isCategoryFiltered || isBatchFiltered -> "查看全部"
                    isCollecting -> "搜集中…"
                    else -> "寻找见闻"
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun InsightSwipeDeleteWrapper(
    onDelete: () -> Unit,
    content: @Composable (isRevealed: Boolean, closeMenu: () -> Unit) -> Unit,
) {
    val density = LocalDensity.current
    val maxRevealPx = with(density) { 58.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latestMaxPx by rememberUpdatedState(maxRevealPx)
    val errorColor = MaterialTheme.colorScheme.error
    val isDark = LocalDarkMode.current

    val closeMenu: () -> Unit = {
        scope.launch {
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
            )
        }
    }

    val isSwiping = offsetX.value < -0.5f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // 静止态不裁切外侧阴影，保护晶莹细边柔影完整
            .then(if (isSwiping) Modifier.clipToBounds() else Modifier),
    ) {
        val revealedPx = (-offsetX.value).coerceAtLeast(0f)
        if (revealedPx > 0.5f) {
            val revealedWidthDp = with(density) { revealedPx.toDp() }
            val actionAlpha = (revealedPx / (maxRevealPx * 0.65f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(revealedWidthDp)
                    .matchParentSize()
                    .clipToBounds()
                    .alpha(actionAlpha),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(errorColor.copy(alpha = if (isDark) 0.24f else 0.14f))
                        .clickable {
                            closeMenu()
                            onDelete()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = HugeIcons.Delete02,
                        contentDescription = "删除见闻",
                        tint = if (isDark) lerp(errorColor, Color.White, 0.25f) else errorColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(latestMaxPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val velocityTracker = VelocityTracker()
                        var accepted = false
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            if (offsetX.value >= -0.5f && overSlop > 0f) {
                                return@awaitHorizontalTouchSlopOrCancellation
                            }
                            accepted = true
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val initialTarget = (offsetX.value + overSlop).coerceIn(-latestMaxPx * 1.15f, 14f)
                            scope.launch {
                                offsetX.stop()
                                offsetX.snapTo(initialTarget)
                            }
                        }
                        if (start != null && accepted) {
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
private fun InsightRecentRunDialog(
    visible: Boolean,
    overlayHazeState: HazeState,
    run: InsightConfigEntity?,
    isCollecting: Boolean,
    queueStalled: Boolean,
    onDismiss: () -> Unit,
) {
    val retainedRun = rememberRetainedState(run)
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens

    FrostedOverlayDialog(
        visible = visible,
        overlayHazeState = overlayHazeState,
        onDismissRequest = onDismiss,
    ) {
        Text(
            text = "最近采集",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        val currentRun = retainedRun
        if (currentRun == null || currentRun.lastRunStatus.isBlank()) {
            Text(
                text = "暂无采集记录",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = currentRun.lastRunSummary.ifBlank { "暂无摘要" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val timestamp = if (isCollecting || queueStalled) {
                    currentRun.lastRunStartedAt
                } else {
                    currentRun.lastRunCompletedAt
                }
                if (timestamp > 0) {
                    Text(
                        text = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                            .withZone(ZoneId.systemDefault())
                            .format(Instant.ofEpochMilli(timestamp)),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (currentRun.lastError.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.error.copy(alpha = if (isDark) 0.18f else 0.10f))
                            .border(0.6.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = currentRun.lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isDark) lerp(MaterialTheme.colorScheme.error, Color.White, 0.28f) else MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (currentRun.lastRunDiagnostics.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.42f))
                            .border(0.6.dp, tokens.hairlineDivider, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = currentRun.lastRunDiagnostics,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        FrostedGlassButton(
            text = "关闭",
            tone = FrostedButtonTone.Neutral,
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun InsightSettingsSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    globalCurationModelId: String?,
    providers: List<me.rerere.ai.provider.ProviderSetting>,
    keywords: String,
    sources: String,
    blockedUrls: String,
    blockedKeywords: String,
    interval: String,
    size: String,
    onSelectGlobalModel: (String?) -> Unit,
    onKeywordsChange: (String) -> Unit,
    onSourcesChange: (String) -> Unit,
    onBlockedUrlsChange: (String) -> Unit,
    onBlockedKeywordsChange: (String) -> Unit,
    onIntervalChange: (String) -> Unit,
    onSizeChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "采集设置",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.42f))
                    .border(0.65.dp, tokens.hairlineDivider, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "全局筛选模型",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                ModelSelector(
                    modelId = globalCurationModelId?.let { runCatching { Uuid.parse(it) }.getOrNull() },
                    providers = providers,
                    type = ModelType.CHAT,
                    allowClear = true,
                    onSelect = { model ->
                        onSelectGlobalModel(model.id.toString().takeIf { model.modelId.isNotBlank() })
                    },
                )
            }

            FrostedTextField(
                value = keywords,
                onValueChange = onKeywordsChange,
                label = "推荐关键词",
                placeholder = "逗号或换行分隔，留空推送通用话题",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            FrostedTextField(
                value = sources,
                onValueChange = onSourcesChange,
                label = "采集来源",
                placeholder = "github, arxiv, xiaohongshu, netease, tavily 或 rss=https://…",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            FrostedTextField(
                value = blockedUrls,
                onValueChange = onBlockedUrlsChange,
                label = "网址黑名单",
                placeholder = "域名或网址，逗号或换行分隔",
                modifier = Modifier.fillMaxWidth(),
            )
            FrostedTextField(
                value = blockedKeywords,
                onValueChange = onBlockedKeywordsChange,
                label = "关键词黑名单",
                placeholder = "匹配标题和摘要，逗号或换行分隔",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FrostedTextField(
                    value = interval,
                    onValueChange = onIntervalChange,
                    label = "间隔小时",
                    placeholder = "12",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                FrostedTextField(
                    value = size,
                    onValueChange = onSizeChange,
                    label = "每批数量",
                    placeholder = "5",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
            }
            FrostedGlassButton(
                text = "保存设置",
                tone = FrostedButtonTone.Accent,
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

private fun extractDomainLabel(url: String, fallbackSource: String = ""): String {
    val host = runCatching { URI(url).host.orEmpty() }
        .getOrDefault("")
        .removePrefix("www.")
        .removePrefix("m.")
    return host.ifBlank { fallbackSource.ifBlank { "原文链接" } }
}

private fun formatInsightDayGroup(timestampMs: Long, today: LocalDate): String {
    if (timestampMs <= 0L) return "更早"
    val date = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (date) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> if (date.year == today.year) {
            "${date.monthValue}月${date.dayOfMonth}日"
        } else {
            "${date.year}/${date.monthValue}/${date.dayOfMonth}"
        }
    }
}

private fun formatInsightClockTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    return DateTimeFormatter.ofPattern("HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(timestampMs))
}
