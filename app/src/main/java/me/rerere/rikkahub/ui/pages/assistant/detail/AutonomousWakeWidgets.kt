package me.rerere.rikkahub.ui.pages.assistant.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.ArrowDown01
import me.rerere.hugeicons.stroke.ArrowUp01
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.FrostedSwitch
import me.rerere.rikkahub.ui.components.ui.chatDelicateGlassRim
import me.rerere.rikkahub.ui.components.ui.crystalGlassOuterRim
import me.rerere.rikkahub.ui.components.ui.crystalGlassSheen
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/**
 * 磨砂玻璃便利贴容器：胶带、边框与内部文字随整张卡片同角度倾斜。
 */
@Composable
internal fun FrostedStickyNote(
    modifier: Modifier = Modifier,
    tiltDegrees: Float = 0f,
    tapeTint: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val animatedTilt by animateFloatAsState(
        targetValue = tiltDegrees,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "stickyNoteTilt",
    )
    val resolvedTapeTint = tapeTint ?: tokens.accentHighlight.copy(alpha = if (isDark) 0.24f else 0.17f)
    val tapeBorder = Color.White.copy(alpha = 0.14f)
    val tapeShape = RoundedCornerShape(3.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .graphicsLayer {
                rotationZ = animatedTilt
                transformOrigin = TransformOrigin(0.5f, 0.08f)
            },
    ) {
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            surfaceAlpha = if (isDark) 0.14f else null,
            sheenAlphaScale = if (isDark) 1.15f else null,
            shadowElevation = 0.dp,
            contentPadding = PaddingValues(0.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
                content = content,
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-5).dp)
                .size(width = 46.dp, height = 11.dp)
                .then(
                    if (isDark) {
                        Modifier
                            .clip(tapeShape)
                            .background(resolvedTapeTint)
                            .border(0.6.dp, tapeBorder, tapeShape)
                    } else {
                        Modifier
                            .chatDelicateGlassRim(tapeShape)
                            .clip(tapeShape)
                            .background(resolvedTapeTint)
                    }
                ),
        )
    }
}

/**
 * 居中摆放的实体磨砂桌面翻页台钟，配右侧可搓动滚花表冠旋钮调节唤醒间隔。
 */
@Composable
internal fun WakeTabletopFlipClock(
    enabled: Boolean,
    hourText: String,
    minuteText: String,
    intervalText: String,
    intervalMinutes: Int,
    canAdjustInterval: Boolean,
    planExpanded: Boolean,
    hasPlan: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onTogglePlanExpanded: () -> Unit,
    onPreviewInterval: (Int) -> Unit,
    onCommitInterval: (Int) -> Unit,
    modelTrigger: @Composable () -> Unit,
    planDetails: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val accentText = if (isDark) lerp(tokens.accentHighlight, Color.White, 0.28f) else lerp(tokens.accentHighlight, Color.Black, 0.12f)
    val hairline = if (isDark) Color.White.copy(alpha = 0.11f) else Color(0xFF3C3046).copy(alpha = 0.10f)
    val footColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFF3C3046).copy(alpha = 0.20f)
    val collarColor = tokens.accentHighlight.copy(alpha = if (isDark) 0.34f else 0.28f)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        // 外框宽 304.dp：机身 246.dp 居中（左右各 29.dp），右侧 44.dp 触控区完全处于父级命中测试区域内
        Box(modifier = Modifier.width(304.dp)) {
            // 表冠金属短轴
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 50.dp, end = 25.dp)
                    .size(width = 7.dp, height = 42.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(collarColor),
            )

            // 右侧边滚花发条表冠（上下搓动调节 30m..12h，扩展拇指热区避免与开关/滚动冲突）
            WakeSideCrownKnob(
                enabled = canAdjustInterval,
                intervalMinutes = intervalMinutes,
                onPreviewInterval = onPreviewInterval,
                onCommitInterval = onCommitInterval,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 30.dp),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .width(246.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FrostedGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    surfaceAlpha = if (isDark) 0.16f else null,
                    sheenAlphaScale = if (isDark) 1.15f else null,
                    shadowElevation = 0.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    // 顶行：极简「下次唤醒 ▾」+ 磨砂开关
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (hasPlan) {
                                        Modifier.clickable(onClick = onTogglePlanExpanded)
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = if (enabled) "下次唤醒" else "已暂停",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            if (hasPlan) {
                                Icon(
                                    imageVector = if (planExpanded) HugeIcons.ArrowUp01 else HugeIcons.ArrowDown01,
                                    contentDescription = if (planExpanded) "收起" else "展开",
                                    tint = tokens.accentHighlight,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }

                        FrostedSwitch(
                            checked = enabled,
                            onCheckedChange = onToggleEnabled,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // 主角：近方形双格翻页数字
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FlipClockDigitTile(
                            digits = hourText,
                            enabled = enabled,
                            hairline = hairline,
                        )

                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val dotColor = (if (enabled) tokens.accentHighlight else colors.onSurfaceVariant).copy(alpha = 0.65f)
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        }

                        FlipClockDigitTile(
                            digits = minuteText,
                            enabled = enabled,
                            hairline = hairline,
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = hairline)
                    Spacer(Modifier.height(8.dp))

                    // 底栏：左间隔读数 + 右唤醒模型选择
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "间隔",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                            )
                            Text(
                                text = intervalText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = accentText,
                                maxLines = 1,
                            )
                        }
                        Box(
                            modifier = Modifier.weight(1f, fill = false),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            modelTrigger()
                        }
                    }

                    AnimatedVisibility(
                        visible = planExpanded && hasPlan,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            planDetails()
                        }
                    }
                }

                // 机身底部两只小圆垫脚
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .size(width = 20.dp, height = 6.dp)
                                .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                                .background(footColor),
                        )
                    }
                }
            }
        }
    }
}

private val TopHalfShape = GenericShape { size, _ ->
    addRect(Rect(0f, 0f, size.width, size.height * 0.5f))
}

private val BottomHalfShape = GenericShape { size, _ ->
    addRect(Rect(0f, size.height * 0.5f, size.width, size.height))
}

@Composable
private fun FlipClockDigitTile(
    digits: String,
    enabled: Boolean,
    hairline: Color,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val shape = RoundedCornerShape(16.dp)
    val shadowTint = remember(colors.onSurface, colors.primary) {
        lerp(colors.onSurface, colors.primary, 0.22f)
    }

    var previousDigits by remember { mutableStateOf(digits) }
    var currentDigits by remember { mutableStateOf(digits) }
    val flipProgress = remember { Animatable(1f) }

    LaunchedEffect(digits) {
        if (digits != currentDigits) {
            previousDigits = currentDigits
            currentDigits = digits
            flipProgress.snapTo(0f)
            flipProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            )
            previousDigits = currentDigits
        }
    }

    val tileBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                0f to Color(0xFF3A3448).copy(alpha = 0.88f),
                0.49f to Color(0xFF2B2638).copy(alpha = 0.82f),
                0.51f to Color(0xFF1D1926).copy(alpha = 0.90f),
                1f to Color(0xFF302A3D).copy(alpha = 0.84f),
            )
        } else {
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.82f),
                0.49f to Color.White.copy(alpha = 0.54f),
                0.51f to Color(0xFFF3ECE6).copy(alpha = 0.64f),
                1f to Color.White.copy(alpha = 0.68f),
            )
        }
    }

    Box(
        modifier = Modifier
            .size(width = 70.dp, height = 72.dp)
            .then(if (isDark) Modifier else Modifier.crystalGlassOuterRim(shape, shadowTint)),
    ) {
        val progress = flipProgress.value
        if (progress >= 0.999f) {
            FlipCardFace(
                digits = currentDigits,
                enabled = enabled,
                shape = shape,
                tileBrush = tileBrush,
                isDark = isDark,
                glassBorderBrush = tokens.glassBorderBrush,
                textColor = colors.onSurface,
            )
        } else {
            // 1. 静态上半页：显示新数字（旧上半页翻落后露出）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(TopHalfShape),
            ) {
                FlipCardFace(
                    digits = currentDigits,
                    enabled = enabled,
                    shape = shape,
                    tileBrush = tileBrush,
                    isDark = isDark,
                    glassBorderBrush = tokens.glassBorderBrush,
                    textColor = colors.onSurface,
                )
            }

            // 2. 静态下半页：显示旧数字（等待新下半页盖上）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(BottomHalfShape),
            ) {
                FlipCardFace(
                    digits = previousDigits,
                    enabled = enabled,
                    shape = shape,
                    tileBrush = tileBrush,
                    isDark = isDark,
                    glassBorderBrush = tokens.glassBorderBrush,
                    textColor = colors.onSurface,
                )
            }

            // 3. 翻页动作：前半程旧上半页围绕中轴向下合拢；后半程新下半页从垂直展开落平
            if (progress < 0.5f) {
                val t = (progress / 0.5f).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationX = -90f * t
                            cameraDistance = 12f * density
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        }
                        .clip(TopHalfShape),
                ) {
                    FlipCardFace(
                        digits = previousDigits,
                        enabled = enabled,
                        shape = shape,
                        tileBrush = tileBrush,
                        isDark = isDark,
                        glassBorderBrush = tokens.glassBorderBrush,
                        textColor = colors.onSurface,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(shape)
                            .background(Color.Black.copy(alpha = 0.20f * t)),
                    )
                }
            } else {
                val t = ((progress - 0.5f) / 0.5f).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationX = 90f * (1f - t)
                            cameraDistance = 12f * density
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        }
                        .clip(BottomHalfShape),
                ) {
                    FlipCardFace(
                        digits = currentDigits,
                        enabled = enabled,
                        shape = shape,
                        tileBrush = tileBrush,
                        isDark = isDark,
                        glassBorderBrush = tokens.glassBorderBrush,
                        textColor = colors.onSurface,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(shape)
                            .background(Color.Black.copy(alpha = 0.18f * (1f - t))),
                    )
                }
            }
        }

        // 机械翻页中缝折痕与左右小轴销（始终压在合页最上层）
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(1.2.dp)
                .background(hairline),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 5.dp)
                .size(width = 3.dp, height = 8.dp)
                .clip(CircleShape)
                .background(hairline),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 5.dp)
                .size(width = 3.dp, height = 8.dp)
                .clip(CircleShape)
                .background(hairline),
        )
    }
}

@Composable
private fun FlipCardFace(
    digits: String,
    enabled: Boolean,
    shape: Shape,
    tileBrush: Brush,
    isDark: Boolean,
    glassBorderBrush: Brush,
    textColor: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(tileBrush)
            .crystalGlassSheen(isDark = isDark, scale = if (isDark) 0.9f else 0.14f)
            .then(if (isDark) Modifier.border(0.85.dp, glassBorderBrush, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = digits,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontFamily = FontFamily.Serif,
                fontSize = 38.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = textColor.copy(alpha = if (enabled) 1f else 0.30f),
            maxLines = 1,
        )
    }
}

/**
 * 右侧边立体滚花发条表冠：上下搓动实时以 30 分钟为单位调间隔，轻点上下半区也可微调一档。
 */
@Composable
private fun WakeSideCrownKnob(
    enabled: Boolean,
    intervalMinutes: Int,
    onPreviewInterval: (Int) -> Unit,
    onCommitInterval: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val stepPx = with(density) { 14.dp.toPx() }
    val shadowTint = remember(colors.onSurface, colors.primary) {
        lerp(colors.onSurface, colors.primary, 0.22f)
    }

    var ridgeScrollPx by remember { mutableFloatStateOf(0f) }
    val currentEnabled by rememberUpdatedState(enabled)
    val currentInterval by rememberUpdatedState(intervalMinutes)
    val currentPreview by rememberUpdatedState(onPreviewInterval)
    val currentCommit by rememberUpdatedState(onCommitInterval)

    val shape = RoundedCornerShape(topEnd = 9.dp, bottomEnd = 9.dp)
    val bodyBrush = remember(isDark) {
        if (isDark) {
            Brush.horizontalGradient(
                0f to Color(0xFF2E283A).copy(alpha = 0.96f),
                0.40f to Color(0xFF605674).copy(alpha = 0.96f),
                0.75f to Color(0xFF403850).copy(alpha = 0.94f),
                1f to Color(0xFF24202E).copy(alpha = 0.96f),
            )
        } else {
            Brush.horizontalGradient(
                0f to Color(0xFFD6CBE0).copy(alpha = 0.86f),
                0.38f to Color.White.copy(alpha = 0.96f),
                0.72f to Color(0xFFEBE4F2).copy(alpha = 0.88f),
                1f to Color(0xFFC8BCD6).copy(alpha = 0.88f),
            )
        }
    }

    // 外层扩大至 44×82dp 拇指热区，视觉旋钮保持精致 22×70dp 紧贴机身右侧
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 82.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentEnabled) return@awaitEachGesture
                    var workingMinutes = currentInterval
                    var accumDragPx = 0f

                    val dragStart = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                        change.consume()
                        ridgeScrollPx += overSlop
                        accumDragPx += -overSlop
                    }

                    if (dragStart == null) {
                        if (!down.isConsumed) {
                            val delta = if (down.position.y < size.height / 2f) 30 else -30
                            val next = (currentInterval + delta).coerceIn(30, 720)
                            if (next != currentInterval) {
                                ridgeScrollPx += if (delta > 0) -stepPx * 0.6f else stepPx * 0.6f
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentPreview(next)
                                currentCommit(next)
                            }
                        }
                        return@awaitEachGesture
                    }

                    val finished = verticalDrag(dragStart.id) { change ->
                        val dy = change.positionChange().y
                        change.consume()
                        ridgeScrollPx += dy
                        accumDragPx += -dy
                        if (abs(accumDragPx) >= stepPx) {
                            val steps = (accumDragPx / stepPx).toInt()
                            accumDragPx -= steps * stepPx
                            val next = (workingMinutes + steps * 30).coerceIn(30, 720)
                            if (next != workingMinutes) {
                                workingMinutes = next
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentPreview(next)
                            }
                        }
                    }
                    if (finished || workingMinutes != currentInterval) {
                        currentCommit(workingMinutes)
                    }
                }
            },
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            modifier = Modifier
                .padding(end = 6.dp)
                .size(width = 22.dp, height = 70.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
                .then(if (isDark) Modifier else Modifier.crystalGlassOuterRim(shape, shadowTint)),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(bodyBrush)
                    .then(if (isDark) Modifier.border(0.9.dp, tokens.glassBorderBrush, shape) else Modifier),
            ) {
                val spacing = 6.5.dp.toPx()
                val modOffset = ((ridgeScrollPx % spacing) + spacing) % spacing
                val halfH = size.height / 2f
                val insetX = 2.5.dp.toPx()
                val grooveH = 1.8.dp.toPx()
                val sheenH = 0.9.dp.toPx()

                var y = modOffset - spacing
                while (y < size.height + spacing) {
                    val norm = (y - halfH) / halfH
                    if (abs(norm) < 0.94f) {
                        val alpha = cos(norm * (PI.toFloat() * 0.46f)).coerceIn(0f, 1f)
                        drawRect(
                            color = tokens.accentHighlight.copy(alpha = alpha * if (enabled) 0.88f else 0.35f),
                            topLeft = Offset(insetX, y),
                            size = androidx.compose.ui.geometry.Size(size.width - insetX * 2, grooveH),
                        )
                        drawRect(
                            color = Color.White.copy(alpha = alpha * 0.70f),
                            topLeft = Offset(insetX, y + grooveH),
                            size = androidx.compose.ui.geometry.Size(size.width - insetX * 2, sheenH),
                        )
                    }
                    y += spacing
                }
            }
        }
    }
}
