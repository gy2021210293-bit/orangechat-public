/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.components.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.launch
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.ArrowDown01
import me.rerere.hugeicons.stroke.ArrowLeft01
import me.rerere.hugeicons.stroke.ArrowRight01
import me.rerere.hugeicons.stroke.ArrowUp01
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.hugeicons.stroke.Tick01
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 保留最后一次非空状态以便弹窗在关闭退场动画期间保持内容不闪白。
 */
@Composable
fun <T : Any> rememberRetainedState(value: T?): T? {
    var retained by remember { mutableStateOf(value) }
    if (value != null) {
        retained = value
    }
    return retained
}

/**
 * 纯正页内光学磨砂玻璃底部浮层弹窗：
 * - 基于 [LocalFrostedOverlayHazeState] 对底层页面进行真实实时虚化
 * - 支持拖动手柄 1:1 跟手下滑关闭（含速度与位移阈值、越界橡皮筋与弹簧回弹）
 * - 自动处理系统返回键与导航栏/输入法避让
 */
@Composable
fun FrostedModalSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    overlayHazeState: HazeState? = LocalFrostedOverlayHazeState.current,
    title: String? = null,
    subtitle: String? = null,
    showCloseButton: Boolean = true,
    headerTrailing: @Composable RowScope.() -> Unit = {},
    onHidden: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val blurEnabled = shouldEnableFrostedBlur() && overlayHazeState != null
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    val dragOffsetY = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            dragOffsetY.snapTo(0f)
        }
    }

    BackHandler(enabled = visible) {
        onDismissRequest()
    }

    val baseScrimAlpha = if (isDark) {
        if (blurEnabled) 0.24f else 0.38f
    } else {
        if (blurEnabled) 0.14f else 0.24f
    }
    val dragFadeFactor = (1f - (dragOffsetY.value / (dismissThresholdPx * 2.4f)).coerceIn(0f, 0.7f))
    val scrimColor = (if (isDark) Color.Black else colors.scrim).copy(alpha = baseScrimAlpha * dragFadeFactor)

    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = visible
    if (onHidden != null && !visible && !visibility.currentState && visibility.isIdle) {
        LaunchedEffect(visibility) { onHidden() }
    }
    AnimatedVisibility(
        visibleState = visibility,
        enter = fadeIn(tween(210)),
        exit = fadeOut(tween(160)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(24f),
    ) {
        val backdropModifier = if (blurEnabled) {
            Modifier.hazeEffect(
                state = checkNotNull(overlayHazeState),
                style = HazeStyle(
                    backgroundColor = Color.Transparent,
                    tint = HazeTint(scrimColor),
                    blurRadius = 8.dp,
                    fallbackTint = HazeTint(scrimColor),
                ),
            )
        } else {
            Modifier.background(scrimColor)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                )
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier.animateEnterExit(
                    enter = fadeIn(tween(220)) +
                        slideInVertically(
                            initialOffsetY = { (it * 0.32f).toInt().coerceAtLeast(56) },
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
                        ) +
                        scaleIn(
                            initialScale = 0.95f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
                        ),
                    exit = fadeOut(tween(150)) +
                        slideOutVertically(
                            targetOffsetY = { (it * 0.22f).toInt().coerceAtLeast(36) },
                            animationSpec = tween(150, easing = FastOutSlowInEasing),
                        ) +
                        scaleOut(
                            targetScale = 0.97f,
                            animationSpec = tween(150),
                        ),
                ),
            ) {
                FrostedGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .graphicsLayer {
                            translationY = dragOffsetY.value
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    shape = RoundedCornerShape(28.dp),
                    hazeStateOverride = overlayHazeState,
                    useLiveBlur = true,
                    containerColor = if (isDark) Color(0xFF191C24) else Color.White,
                    surfaceAlpha = when {
                        !isDark -> FROSTED_LIGHT_MODAL_ALPHA
                        blurEnabled -> 0.52f
                        else -> 0.88f
                    },
                    shadowElevation = 22.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    // 顶部抓手与标题区：支持 1:1 跟手下滑关闭
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val velocityTracker = VelocityTracker()
                                    scope.launch { dragOffsetY.stop() }
                                    val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        val next = if (overSlop >= 0f) overSlop else overSlop * 0.22f
                                        scope.launch { dragOffsetY.snapTo(next) }
                                    }
                                    if (start != null) {
                                        val finished = verticalDrag(start.id) { change ->
                                            val dy = change.positionChange().y
                                            change.consume()
                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                            val cur = dragOffsetY.value
                                            val delta = if (cur + dy >= 0f) dy else dy * 0.22f
                                            scope.launch {
                                                dragOffsetY.snapTo((cur + delta).coerceAtLeast(-36f))
                                            }
                                        }
                                        val velocityY = velocityTracker.calculateVelocity().y
                                        if (finished && (dragOffsetY.value > dismissThresholdPx || velocityY > 950f)) {
                                            onDismissRequest()
                                        } else {
                                            scope.launch {
                                                dragOffsetY.animateTo(
                                                    targetValue = 0f,
                                                    initialVelocity = velocityY,
                                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            .padding(top = 10.dp, start = 20.dp, end = 20.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .size(width = 36.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isDark) Color.White.copy(alpha = 0.24f)
                                    else colors.onSurface.copy(alpha = 0.16f),
                                ),
                        )

                        if (title != null || showCloseButton) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    if (title != null) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface,
                                        )
                                    }
                                    if (!subtitle.isNullOrBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    headerTrailing()
                                    if (showCloseButton) {
                                        FrostedCircleIconButton(
                                            icon = HugeIcons.Cancel01,
                                            contentDescription = "关闭",
                                            useLiveBlur = false,
                                            size = 32.dp,
                                            iconSize = 14.dp,
                                            onClick = onDismissRequest,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        content = content,
                    )
                }
            }
        }
    }
}

/**
 * 纯正居中光学磨砂玻璃弹窗容器（用于提示窗、日期选择、时间选择等）。
 */
@Composable
fun FrostedOverlayDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    overlayHazeState: HazeState? = LocalFrostedOverlayHazeState.current,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val blurEnabled = shouldEnableFrostedBlur() && overlayHazeState != null

    BackHandler(enabled = visible) {
        onDismissRequest()
    }

    val scrimColor = if (isDark) {
        Color.Black.copy(alpha = if (blurEnabled) 0.26f else 0.40f)
    } else {
        colors.scrim.copy(alpha = if (blurEnabled) 0.15f else 0.24f)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(150)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(30f),
    ) {
        val backdropModifier = if (blurEnabled) {
            Modifier.hazeEffect(
                state = checkNotNull(overlayHazeState),
                style = HazeStyle(
                    backgroundColor = Color.Transparent,
                    tint = HazeTint(scrimColor),
                    blurRadius = 8.dp,
                    fallbackTint = HazeTint(scrimColor),
                ),
            )
        } else {
            Modifier.background(scrimColor)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                )
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(210)) +
                    scaleIn(
                        initialScale = 0.94f,
                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                    ),
                exit = fadeOut(tween(150)) +
                    scaleOut(
                        targetScale = 0.96f,
                        animationSpec = tween(150),
                    ),
            ) {
                FrostedGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    shape = RoundedCornerShape(28.dp),
                    hazeStateOverride = overlayHazeState,
                    useLiveBlur = true,
                    containerColor = if (isDark) Color(0xFF191C24) else Color.White,
                    surfaceAlpha = when {
                        !isDark -> FROSTED_LIGHT_MODAL_ALPHA
                        blurEnabled -> 0.54f
                        else -> 0.90f
                    },
                    shadowElevation = 22.dp,
                    contentPadding = contentPadding,
                    content = content,
                )
            }
        }
    }
}

/**
 * 纯正磨砂玻璃矩形/圆角主交互按钮（替代不透明实色主按钮与生硬 TextButton）。
 */
@Composable
fun FrostedGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: FrostedButtonTone = FrostedButtonTone.Accent,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    leading: (@Composable () -> Unit)? = null,
) {
    FrostedGlassPill(
        modifier = modifier,
        onClick = onClick,
        enabled = enabled,
        tone = tone,
        useLiveBlur = false,
        contentPadding = contentPadding,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (tone == FrostedButtonTone.Accent) FontWeight.SemiBold else FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 纯正磨砂玻璃复选框：未勾选为凹陷透光玻璃槽，勾选为带高光斜射与微弹动效的晶莹主题色玻璃块。
 */
@Composable
fun FrostedCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 22.dp,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val haptic = LocalHapticFeedback.current

    val popScale = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        if (checked) {
            popScale.snapTo(0.82f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 540f),
            )
        } else {
            popScale.snapTo(0.92f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
            )
        }
    }

    val checkedBg = tokens.accentHighlight.copy(alpha = if (isDark) 0.30f else 0.20f)
    val uncheckedBg = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.56f)
    val shape = RoundedCornerShape(7.5.dp)

    Surface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
                alpha = if (enabled) 1f else 0.50f
            },
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        border = BorderStroke(0.75.dp, frostedOuterContour(isDark)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(if (checked) checkedBg else uncheckedBg)
                .then(
                    if (onCheckedChange != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = enabled,
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCheckedChange(!checked)
                        }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = checked,
                enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.65f, animationSpec = tween(150)),
                exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.7f, animationSpec = tween(90)),
            ) {
                Icon(
                    imageVector = HugeIcons.Tick01,
                    contentDescription = null,
                    tint = if (isDark) lerp(tokens.accentHighlight, Color.White, 0.26f) else lerp(tokens.accentHighlight, Color.Black, 0.10f),
                    modifier = Modifier.size(size * 0.62f),
                )
            }
        }
    }
}

/**
 * 整行可点击的磨砂玻璃勾选项，带按压回弹与勾选态微亮玻璃底。
 */
@Composable
fun FrostedCheckRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
        label = "checkRowScale",
    )
    val rowBg by animateColorAsState(
        targetValue = when {
            checked -> tokens.accentHighlight.copy(alpha = if (isDark) 0.16f else 0.10f)
            isDark -> Color.White.copy(alpha = 0.06f)
            else -> Color.White.copy(alpha = 0.46f)
        },
        animationSpec = tween(160),
        label = "checkRowBg",
    )
    val shape = RoundedCornerShape(16.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.52f
            },
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        border = BorderStroke(0.75.dp, frostedOuterContour(isDark)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(rowBg)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FrostedCheckbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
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
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * 纯正磨砂玻璃开关：透亮玻璃轨道 + 悬浮晶莹圆钮（带弹簧位移与按压微缩）。
 */
@Composable
fun FrostedSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = MaterialTheme.chatUiTokens
    val isDark = LocalDarkMode.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val trackWidth = 48.dp
    val trackHeight = 28.dp
    val thumbSize = 22.dp
    val thumbPadding = 3.dp

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) trackWidth - thumbSize - thumbPadding * 2 else 0.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 480f),
        label = "frostedSwitchOffset",
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 520f),
        label = "frostedSwitchThumbScale",
    )
    val trackBg by animateColorAsState(
        targetValue = when {
            checked -> tokens.accentHighlight.copy(alpha = if (isDark) 0.74f else 0.80f)
            isDark -> Color.White.copy(alpha = 0.10f)
            else -> Color.White.copy(alpha = 0.48f)
        },
        animationSpec = tween(180),
        label = "frostedSwitchTrackBg",
    )
    val trackContour = if (checked) {
        Color.White.copy(alpha = if (isDark) 0.32f else 0.52f)
    } else {
        frostedOuterContour(isDark)
    }

    Surface(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .graphicsLayer { alpha = if (enabled) 1f else 0.48f },
        shape = CircleShape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        border = BorderStroke(0.75.dp, trackContour),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(trackBg)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                }
                .padding(thumbPadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            Surface(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(thumbSize)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .shadow(
                        elevation = 3.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.20f),
                        spotColor = Color.Black.copy(alpha = 0.20f),
                    ),
                shape = CircleShape,
                color = if (isDark && !checked) Color.White.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.96f),
                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.9f)),
            ) {}
        }
    }
}

/**
 * 纯正磨砂玻璃选项胶囊：未选呈清透玻璃，选中呈半透明主题色调发光晶体玻璃，告别实心闷色块。
 */
@Composable
fun FrostedSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTickWhenSelected: Boolean = false,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "chipScale",
    )

    val chipBg by animateColorAsState(
        targetValue = when {
            selected -> tokens.accentHighlight.copy(alpha = if (isDark) 0.26f else 0.18f)
            isDark -> Color.White.copy(alpha = 0.08f)
            else -> Color.White.copy(alpha = 0.56f)
        },
        animationSpec = tween(160),
        label = "chipBg",
    )
    val textColor = when {
        selected && isDark -> lerp(tokens.accentHighlight, Color.White, 0.24f)
        selected -> lerp(tokens.accentHighlight, Color.Black, 0.08f)
        else -> colors.onSurface
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = CircleShape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        border = BorderStroke(0.75.dp, frostedOuterContour(isDark)),
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(chipBg)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
                .padding(horizontal = 13.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected && showTickWhenSelected) {
                Icon(
                    imageVector = HugeIcons.Tick01,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 带弹簧滑块指示器的纯正磨砂玻璃分段选择器。
 */
@Composable
fun <T> FrostedSegmentedControl(
    options: List<T>,
    selectedOption: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val haptic = LocalHapticFeedback.current
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        tonalElevation = 0.dp,
        border = BorderStroke(0.6.dp, frostedOuterContour(isDark)),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (isDark) Color.White.copy(alpha = 0.06f)
                    else Color.White.copy(alpha = 0.40f),
                )
                .padding(4.dp),
        ) {
            val count = options.size.coerceAtLeast(1)
            val segmentWidth = maxWidth / count
            val thumbOffset by animateDpAsState(
                targetValue = segmentWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
                label = "segmentThumbX",
            )

            // 滑动晶莹玻璃滑块
            val thumbShape = RoundedCornerShape(12.dp)
            Surface(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(segmentWidth)
                    .height(34.dp),
                shape = thumbShape,
                color = Color.Transparent,
                tonalElevation = 0.dp,
                border = BorderStroke(0.75.dp, frostedOuterContour(isDark)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(thumbShape)
                        .background(
                            if (isDark) tokens.accentHighlight.copy(alpha = 0.24f)
                            else Color.White.copy(alpha = 0.82f),
                        ),
                )
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                options.forEach { option ->
                    val selected = option == selectedOption
                    val textColor = when {
                        selected && isDark -> lerp(tokens.accentHighlight, Color.White, 0.24f)
                        selected -> tokens.accentHighlight
                        else -> colors.onSurfaceVariant
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(option)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = labelOf(option),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 纯正磨砂玻璃输入框：支持单行/多行、聚焦呼吸边框与高光亮化、可选顶部标签与清空按钮。
 */
@Composable
fun FrostedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 8,
    keyboardType: KeyboardType = KeyboardType.Text,
    textAlign: TextAlign = TextAlign.Start,
    showClearButton: Boolean = singleLine,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    var focused by remember { mutableStateOf(false) }

    val fillBg by animateColorAsState(
        targetValue = when {
            focused && isDark -> Color.White.copy(alpha = 0.13f)
            focused -> Color.White.copy(alpha = 0.80f)
            isDark -> Color.White.copy(alpha = 0.07f)
            else -> Color.White.copy(alpha = 0.52f)
        },
        animationSpec = tween(160),
        label = "frostedInputBg",
    )
    val outerContour by animateColorAsState(
        targetValue = frostedOuterContour(isDark, emphasized = focused),
        animationSpec = tween(160),
        label = "frostedInputContour",
    )

    val shape = RoundedCornerShape(if (singleLine) 16.dp else 18.dp)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (focused) tokens.accentHighlight else colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = if (enabled) 1f else 0.55f },
            shape = shape,
            color = Color.Transparent,
            tonalElevation = 0.dp,
            border = BorderStroke(if (focused) 0.9.dp else 0.75.dp, outerContour),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(fillBg)
                    .padding(
                        start = 14.dp,
                        end = if (showClearButton && value.isNotEmpty() && enabled) 8.dp else 14.dp,
                        top = 12.dp,
                        bottom = 12.dp,
                    ),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = if (singleLine && textAlign == TextAlign.Center) {
                        Alignment.Center
                    } else {
                        Alignment.TopStart
                    },
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant.copy(alpha = 0.62f),
                            textAlign = textAlign,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = enabled,
                        singleLine = singleLine,
                        minLines = minLines,
                        maxLines = maxLines,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        cursorBrush = SolidColor(tokens.accentHighlight),
                        textStyle = LocalTextStyle.current.copy(
                            color = colors.onSurface,
                            fontSize = 14.5.sp,
                            lineHeight = 22.sp,
                            textAlign = textAlign,
                            fontFeatureSettings = if (keyboardType == KeyboardType.Number || keyboardType == KeyboardType.Decimal) "tnum" else null,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused },
                    )
                }

                if (showClearButton && value.isNotEmpty() && enabled) {
                    FrostedCircleIconButton(
                        icon = HugeIcons.Cancel01,
                        contentDescription = "清除",
                        useLiveBlur = false,
                        size = 22.dp,
                        iconSize = 11.dp,
                        onClick = { onValueChange("") },
                    )
                }
            }
        }
    }
}

/**
 * 纯正磨砂玻璃日期选择弹窗（替代系统原生 DatePickerDialog）。
 */
@Composable
fun FrostedDatePickerDialog(
    visible: Boolean,
    initialDate: LocalDate,
    maxDate: LocalDate? = null,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val haptic = LocalHapticFeedback.current

    var displayedMonth by remember(visible, initialDate) { mutableStateOf(YearMonth.from(initialDate)) }
    var pickedDate by remember(visible, initialDate) { mutableStateOf(initialDate) }

    FrostedOverlayDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AnimatedContent(
                targetState = displayedMonth,
                transitionSpec = {
                    val dir = if (targetState.isAfter(initialState)) 1 else -1
                    (slideInHorizontally(tween(200)) { dir * it / 4 } + fadeIn(tween(180)))
                        .togetherWith(slideOutHorizontally(tween(150)) { -dir * it / 4 } + fadeOut(tween(140)))
                        .using(SizeTransform(clip = false))
                },
                label = "pickerMonthHeader",
            ) { ym ->
                Text(
                    text = "${ym.year} 年 ${ym.monthValue} 月",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FrostedCircleIconButton(
                    icon = HugeIcons.ArrowLeft01,
                    contentDescription = "上个月",
                    useLiveBlur = false,
                    size = 32.dp,
                    iconSize = 15.dp,
                    onClick = { displayedMonth = displayedMonth.minusMonths(1) },
                )
                val nextMonth = displayedMonth.plusMonths(1)
                val canGoNext = maxDate == null || !nextMonth.atDay(1).isAfter(maxDate)
                FrostedCircleIconButton(
                    icon = HugeIcons.ArrowRight01,
                    contentDescription = "下个月",
                    useLiveBlur = false,
                    enabled = canGoNext,
                    size = 32.dp,
                    iconSize = 15.dp,
                    onClick = { displayedMonth = nextMonth },
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth()) {
            listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                Text(
                    text = w,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        val firstDayOfMonth = displayedMonth.atDay(1)
        val leadingEmpty = firstDayOfMonth.dayOfWeek.value % 7
        val daysInMonth = displayedMonth.lengthOfMonth()
        val totalCells = leadingEmpty + daysInMonth
        val rows = (totalCells + 6) / 7

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (c in 0 until 7) {
                        val idx = r * 7 + c
                        val dayNum = idx - leadingEmpty + 1
                        if (dayNum < 1 || dayNum > daysInMonth) {
                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val cellDate = displayedMonth.atDay(dayNum)
                            val disabled = maxDate != null && cellDate.isAfter(maxDate)
                            val selected = cellDate == pickedDate
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            selected -> tokens.accentHighlight.copy(alpha = if (isDark) 0.34f else 0.18f)
                                            else -> Color.Transparent
                                        },
                                    )
                                    .clickable(enabled = !disabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        pickedDate = cellDate
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    border = if (selected) {
                                        BorderStroke(0.75.dp, frostedOuterContour(isDark))
                                    } else {
                                        null
                                    },
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = when {
                                                disabled -> colors.onSurfaceVariant.copy(alpha = 0.32f)
                                                selected && isDark -> lerp(tokens.accentHighlight, Color.White, 0.24f)
                                                selected -> lerp(tokens.accentHighlight, Color.Black, 0.08f)
                                                else -> colors.onSurface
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

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedGlassButton(
                text = "取消",
                tone = FrostedButtonTone.Neutral,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 10.dp),
            )
            FrostedGlassButton(
                text = "确定",
                tone = FrostedButtonTone.Accent,
                onClick = { onConfirm(pickedDate) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 10.dp),
            )
        }
    }
}

/**
 * 纯正磨砂玻璃时间选择弹窗（替代系统原生 TimePickerDialog）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrostedTimePickerDialog(
    visible: Boolean,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val haptic = LocalHapticFeedback.current

    var hour by remember(visible, initialHour) { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember(visible, initialMinute) { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }

    FrostedOverlayDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text(
            text = "选择提醒时间",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeStepperColumn(
                valueText = String.format(Locale.US, "%02d", hour),
                label = "时",
                onIncrement = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    hour = (hour + 1) % 24
                },
                onDecrement = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    hour = (hour + 23) % 24
                },
            )
            Text(
                text = ":",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.accentHighlight,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
            TimeStepperColumn(
                valueText = String.format(Locale.US, "%02d", minute),
                label = "分",
                onIncrement = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    minute = (minute + 1) % 60
                },
                onDecrement = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    minute = (minute + 59) % 60
                },
            )
        }

        Spacer(Modifier.height(12.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(0, 15, 30, 45).forEach { m ->
                FrostedSelectChip(
                    label = String.format(Locale.US, ":%02d", m),
                    selected = minute == m,
                    onClick = { minute = m },
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedGlassButton(
                text = "取消",
                tone = FrostedButtonTone.Neutral,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 10.dp),
            )
            FrostedGlassButton(
                text = "确定",
                tone = FrostedButtonTone.Accent,
                onClick = { onConfirm(hour, minute) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun TimeStepperColumn(
    valueText: String,
    label: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FrostedCircleIconButton(
            icon = HugeIcons.ArrowUp01,
            contentDescription = "增加$label",
            useLiveBlur = false,
            size = 34.dp,
            iconSize = 16.dp,
            onClick = onIncrement,
        )
        Surface(
            modifier = Modifier.size(width = 76.dp, height = 58.dp),
            shape = RoundedCornerShape(18.dp),
            color = if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.58f),
            border = BorderStroke(0.75.dp, frostedOuterContour(isDark)),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }
        }
        FrostedCircleIconButton(
            icon = HugeIcons.ArrowDown01,
            contentDescription = "减少$label",
            useLiveBlur = false,
            size = 34.dp,
            iconSize = 16.dp,
            onClick = onDecrement,
        )
    }
}
