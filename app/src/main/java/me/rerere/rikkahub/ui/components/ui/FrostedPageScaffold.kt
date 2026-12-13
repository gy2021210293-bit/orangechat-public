/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.components.ui

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.ArrowLeft01
import me.rerere.rikkahub.ui.context.LocalSettings
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import java.time.LocalTime

/** 覆盖整页滚动内容的 HazeState（供顶栏、底栏虚化下方卡片与文字）。 */
val LocalFrostedHazeState = compositionLocalOf<HazeState?> { null }

/** 仅绑定背景光影底布的 HazeState（供 Pager/列表内的玻璃主卡实时虚化背景而不互相嵌套）。 */
val LocalBackdropHazeState = compositionLocalOf<HazeState?> { null }

/** 覆盖整页（含顶栏与底栏）的 HazeState（供页内磨砂弹窗与浮层实时虚化下方页面）。 */
val LocalFrostedOverlayHazeState = compositionLocalOf<HazeState?> { null }

internal const val FROSTED_LIGHT_CARD_ALPHA = 0.22f
internal const val FROSTED_LIGHT_CARD_FALLBACK_ALPHA = 0.56f
internal const val FROSTED_LIGHT_MODAL_ALPHA = 0.78f

internal fun crystalGlassHazeStyle(
    surfaceColor: Color = Color.White,
    surfaceAlpha: Float = FROSTED_LIGHT_CARD_ALPHA,
    fallbackAlpha: Float = FROSTED_LIGHT_CARD_FALLBACK_ALPHA,
    blurRadius: Dp = 19.dp,
    noiseFactor: Float = 0f,
) = HazeStyle(
    backgroundColor = surfaceColor,
    tint = HazeTint(surfaceColor.copy(alpha = surfaceAlpha)),
    blurRadius = blurRadius,
    noiseFactor = noiseFactor,
    fallbackTint = HazeTint(surfaceColor.copy(alpha = fallbackAlpha)),
)

enum class FrostedButtonTone {
    Neutral,
    Accent,
    Destructive,
}

internal fun frostedOuterContour(isDark: Boolean, emphasized: Boolean = false): Color = when {
    isDark && emphasized -> Color.White.copy(alpha = 0.26f)
    isDark -> Color.White.copy(alpha = 0.16f)
    emphasized -> Color(0xFF3C3046).copy(alpha = 0.12f)
    else -> Color(0xFF3C3046).copy(alpha = 0.08f)
}

internal fun Modifier.frostedPressOverlay(
    pressBoost: Float,
    pressAlpha: Float,
): Modifier = if (pressBoost > 0f) {
    drawWithCache {
        onDrawBehind {
            drawRect(Color.White.copy(alpha = pressBoost * pressAlpha))
        }
    }
} else {
    this
}

@Composable
fun shouldEnableFrostedBlur(): Boolean {
    val settings = LocalSettings.current
    return settings.displaySetting.enableBlurEffect || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}

internal fun warmGoldFromTertiary(tertiary: Color, tertiaryContainer: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(tertiary.toArgb(), hsv)
    val lifted = if (hsv[1] < 0.04f) {
        Color.hsv(0f, 0f, 0.94f)
    } else {
        val hue = if (hsv[0] in 32f..62f) (hsv[0] - 8f).coerceAtLeast(26f) else hsv[0]
        val sat = (hsv[1] * 0.42f).coerceIn(0.18f, 0.30f)
        Color.hsv(hue, sat, 0.94f)
    }
    return lerp(lifted, tertiaryContainer.copy(alpha = 1f), 0.22f)
}

/**
 * 干净且具呼吸感与纵深的主题自适应磨砂底布：
 * - 深色模式：保持原有多点柔光光晕
 * - 浅色模式：右上角高明度主题暖金 + 中段暖金柔过渡 + 左下角收小半径主题主色（零硬编码色号）
 */
@Composable
fun FrostedAmbientBackdrop(
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    if (!isDark) {
        val opaqueBg = if (colors.background.alpha > 0f) {
            colors.background.copy(alpha = 1f)
        } else {
            colors.surfaceContainerLowest.copy(alpha = 1f)
        }
        val midSurface = lerp(opaqueBg, colors.surfaceContainer.copy(alpha = 1f), 0.35f)
        val topRightWarmGold = remember(colors.tertiary, colors.tertiaryContainer) {
            warmGoldFromTertiary(colors.tertiary, colors.tertiaryContainer)
        }
        val midWarmGold = remember(topRightWarmGold, colors.tertiaryContainer) {
            lerp(topRightWarmGold, colors.tertiaryContainer.copy(alpha = 1f), 0.35f)
        }
        val bottomLeftPrimaryGlow = lerp(colors.primary, colors.primaryContainer.copy(alpha = 1f), 0.16f)
        val hour = remember { LocalTime.now().hour }
        val morningBias = hour in 5..14

        Box(
            modifier = modifier
                .fillMaxSize()
                .drawWithCache {
                    val baseWash = Brush.verticalGradient(
                        colors = listOf(opaqueBg, midSurface, opaqueBg),
                    )
                    val topRightCenter = if (morningBias) {
                        Offset(size.width * 0.86f, size.height * 0.12f)
                    } else {
                        Offset(size.width * 0.82f, size.height * 0.18f)
                    }
                    val topRightGlow = Brush.radialGradient(
                        0.00f to topRightWarmGold.copy(alpha = 0.34f),
                        0.50f to topRightWarmGold.copy(alpha = 0.15f),
                        1.00f to Color.Transparent,
                        center = topRightCenter,
                        radius = size.maxDimension * 0.62f,
                    )
                    val warmBridgeVeil = Brush.radialGradient(
                        0.00f to midWarmGold.copy(alpha = 0.22f),
                        0.55f to midWarmGold.copy(alpha = 0.08f),
                        1.00f to Color.Transparent,
                        center = Offset(size.width * 0.56f, size.height * 0.44f),
                        radius = size.maxDimension * 0.52f,
                    )
                    val bottomLeftGlow = Brush.radialGradient(
                        0.00f to bottomLeftPrimaryGlow.copy(alpha = 0.20f),
                        0.48f to bottomLeftPrimaryGlow.copy(alpha = 0.08f),
                        1.00f to Color.Transparent,
                        center = Offset(size.width * 0.08f, size.height * 0.85f),
                        radius = size.maxDimension * 0.46f,
                    )
                    onDrawBehind {
                        drawRect(baseWash)
                        drawRect(topRightGlow)
                        drawRect(warmBridgeVeil)
                        drawRect(bottomLeftGlow)
                    }
                },
        )
        return
    }

    val baseColor = colors.background
    val bgAlpha = baseColor.alpha
    val primaryGlow = colors.primary
    val lightTertiaryGlow = lerp(
        start = colors.tertiary,
        stop = colors.tertiaryContainer,
        fraction = 0.35f,
    )
    val secondaryGlow = colors.secondary

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val topAlpha = 0.28f
                val bottomAlpha = 0.20f
                val midAlpha = 0.12f

                val baseWash = if (bgAlpha > 0f) {
                    Brush.verticalGradient(
                        colors = listOf(
                            baseColor,
                            colors.surfaceContainerLow.copy(alpha = bgAlpha),
                            baseColor,
                        ),
                    )
                } else null

                val topRightGlow = Brush.radialGradient(
                    colors = listOf(primaryGlow.copy(alpha = topAlpha), Color.Transparent),
                    center = Offset(size.width * 0.86f, size.height * 0.14f),
                    radius = size.maxDimension * 0.62f,
                )
                val bottomLeftGlow = Brush.radialGradient(
                    colors = listOf(lightTertiaryGlow.copy(alpha = bottomAlpha), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.82f),
                    radius = size.maxDimension * 0.65f,
                )
                val centerMist = Brush.radialGradient(
                    colors = listOf(secondaryGlow.copy(alpha = midAlpha), Color.Transparent),
                    center = Offset(size.width * 0.52f, size.height * 0.44f),
                    radius = size.maxDimension * 0.52f,
                )

                onDrawBehind {
                    baseWash?.let { drawRect(it) }
                    drawRect(topRightGlow)
                    drawRect(bottomLeftGlow)
                    drawRect(centerMist)
                }
            },
    )
}

@Composable
internal fun FrostedCrystalBackdrop() {
    FrostedAmbientBackdrop()
}

/**
 * 统一的清透磨砂玻璃二级页面脚手架。
 */
@Composable
fun FrostedPageScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    topBarReservedHeight: Dp = 66.dp,
    bottomBarReservedHeight: Dp = 0.dp,
    overlay: @Composable BoxScope.(HazeState) -> Unit = {},
    backdrop: @Composable () -> Unit = { FrostedAmbientBackdrop() },
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val contentHazeState = rememberHazeState()
    val backdropHazeState = rememberHazeState()
    val overlayHazeState = rememberHazeState()
    val statusInsets = WindowInsets.statusBars.asPaddingValues()
    val navInsets = WindowInsets.navigationBars.asPaddingValues()
    val contentPadding = PaddingValues(
        top = statusInsets.calculateTopPadding() + topBarReservedHeight,
        bottom = navInsets.calculateBottomPadding() + bottomBarReservedHeight,
    )

    CompositionLocalProvider(
        LocalFrostedHazeState provides contentHazeState,
        LocalBackdropHazeState provides backdropHazeState,
        LocalFrostedOverlayHazeState provides overlayHazeState,
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = overlayHazeState, zIndex = 0f),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = contentHazeState, zIndex = 0f),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(state = backdropHazeState, zIndex = 0f),
                    ) {
                        backdrop()
                    }
                    content(contentPadding)
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                ) {
                    topBar()
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    bottomBar()
                }
            }

            overlay(overlayHazeState)
        }
    }
}

/**
 * 悬浮玻璃顶栏：增强顶部遮罩过渡，避免滚动文字与返回按钮重叠发灰。
 */
@Composable
fun FrostedTopBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    centerTitleInGap: Boolean = false,
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val hazeState = LocalFrostedHazeState.current
    val blurEnabled = shouldEnableFrostedBlur() && hazeState != null
    val isDark = LocalDarkMode.current
    val barColor = MaterialTheme.colorScheme.surface
    val backdrop = if (blurEnabled) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = barColor,
                tint = HazeTint(barColor.copy(alpha = if (isDark) 0.42f else 0.52f)),
                blurRadius = 18.dp,
                fallbackTint = HazeTint(barColor.copy(alpha = 0.78f)),
            ),
        )
    } else {
        Modifier.background(barColor.copy(alpha = 0.82f))
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithCache {
                    val fadeHeight = 22.dp.toPx()
                    val fade = Brush.verticalGradient(
                        colors = listOf(Color.Black, Color.Black.copy(alpha = 0.85f), Color.Transparent),
                        startY = 0f,
                        endY = size.height,
                    )
                    val softFade = Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.96f), Color.Transparent),
                        startY = (size.height - fadeHeight).coerceAtLeast(0f),
                        endY = size.height,
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(brush = fade, blendMode = BlendMode.DstIn)
                        drawRect(brush = softFade, blendMode = BlendMode.DstIn)
                    }
                }
                .then(backdrop),
        )
        if (centerTitleInGap) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FrostedCircleIconButton(
                    icon = HugeIcons.ArrowLeft01,
                    contentDescription = "返回",
                    onClick = onBack,
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    title()
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                FrostedCircleIconButton(
                    icon = HugeIcons.ArrowLeft01,
                    contentDescription = "返回",
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                Box(modifier = Modifier.align(Alignment.Center)) {
                    title()
                }
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

/**
 * 信息流页面的可折叠渐变顶栏：首屏保持纯悬浮圆钮，上滑后柔和渐显渐变底与无胶囊 18sp 标题。
 */
@Composable
fun FrostedCollapsibleTopBar(
    title: String,
    scrollProgressProvider: () -> Float,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 38.dp,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val isDark = LocalDarkMode.current
    val barSurface = MaterialTheme.colorScheme.surface
    val barColor = MaterialTheme.colorScheme.onSurface

    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = scrollProgressProvider() }
                .background(
                    Brush.verticalGradient(
                        0f to barSurface.copy(alpha = if (isDark) 0.90f else 0.92f),
                        0.72f to barSurface.copy(alpha = if (isDark) 0.72f else 0.76f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedCircleIconButton(
                icon = HugeIcons.ArrowLeft01,
                contentDescription = "返回",
                useLiveBlur = true,
                size = buttonSize,
                iconSize = 18.dp,
                onClick = onBack,
            )

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                ),
                fontWeight = FontWeight.SemiBold,
                color = barColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .graphicsLayer {
                        val raw = scrollProgressProvider()
                        val titleProgress = ((raw - 0.35f) / 0.65f).coerceIn(0f, 1f)
                        alpha = titleProgress
                        translationY = (1f - titleProgress) * 10.dp.toPx()
                    },
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

/**
 * 信息流页面的吸顶前大标题头：30sp 粗体标题（按需扩展右侧/内联状态），随上滑渐隐并轻微上移。
 */
@Composable
fun FrostedLargeHeader(
    title: String,
    scrollProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
    titleInlineBadge: (@Composable RowScope.() -> Unit)? = null,
    titleTrailing: (@Composable RowScope.() -> Unit)? = null,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .graphicsLayer {
                val p = scrollProgressProvider()
                alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                translationY = -p * 8.dp.toPx()
            },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 30.sp,
                        lineHeight = 38.sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                if (titleInlineBadge != null) {
                    titleInlineBadge()
                }
            }
            if (titleTrailing != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    content = titleTrailing,
                )
            }
        }
        if (extraContent != null) {
            extraContent()
        }
    }
}

/**
 * 清透光学玻璃主卡：
 * - 优先虚化背景光影层（[LocalBackdropHazeState]）以保证高透亮度与滑动顺滑
 * - 浅色卡片叠加晶莹细边、外侧柔影和内容下方的光晕
 */
@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    containerColor: Color? = null,
    surfaceAlpha: Float? = null,
    sheenAlphaScale: Float? = null,
    noiseFactor: Float? = null,
    blurRadius: Dp = if (LocalDarkMode.current) 24.dp else 19.dp,
    rim: BorderStroke? = null,
    glassSurfaceModifier: Modifier = Modifier,
    hazeStateOverride: HazeState? = LocalBackdropHazeState.current,
    useLiveBlur: Boolean = true,
    shadowElevation: Dp = 10.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val blurEnabled = useLiveBlur && shouldEnableFrostedBlur() && hazeStateOverride != null

    val glassSurfaceColor = containerColor ?: if (isDark) Color(0xFF1A1C24) else Color.White
    val tintAlpha = surfaceAlpha ?: if (blurEnabled) {
        if (isDark) 0.34f else FROSTED_LIGHT_CARD_ALPHA
    } else {
        if (isDark) 0.68f else FROSTED_LIGHT_CARD_FALLBACK_ALPHA
    }
    val sheenScale = sheenAlphaScale ?: if (isDark) 1f else 0.12f

    val darkBorder = if (isDark) {
        val brush = remember(tokens.glassBorderColor) {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.34f),
                0.45f to Color.White.copy(alpha = 0.08f),
                1f to tokens.glassBorderColor.copy(alpha = 0.28f),
            )
        }
        rim ?: BorderStroke(0.9.dp, brush)
    } else null

    val blurModifier = if (blurEnabled) {
        Modifier.hazeEffect(
            state = hazeStateOverride,
            style = if (isDark) HazeStyle(
                backgroundColor = glassSurfaceColor,
                tint = HazeTint(glassSurfaceColor.copy(alpha = tintAlpha)),
                blurRadius = blurRadius,
                noiseFactor = noiseFactor ?: HazeStyle.Unspecified.noiseFactor,
                fallbackTint = HazeTint(glassSurfaceColor.copy(alpha = 0.66f)),
            ) else crystalGlassHazeStyle(
                surfaceColor = glassSurfaceColor,
                surfaceAlpha = tintAlpha,
                fallbackAlpha = surfaceAlpha ?: FROSTED_LIGHT_CARD_FALLBACK_ALPHA,
                blurRadius = blurRadius,
                noiseFactor = noiseFactor ?: 0f,
            ),
        )
    } else {
        Modifier.background(glassSurfaceColor.copy(alpha = tintAlpha))
    }

    val shadowTint = lerp(colors.onSurface, colors.primary, 0.22f)
    val outerModifier = if (isDark) {
        Modifier.shadow(
            elevation = shadowElevation,
            shape = shape,
            clip = false,
            ambientColor = tokens.glassShadowColor,
            spotColor = tokens.glassShadowColor,
        )
    } else {
        Modifier.crystalGlassOuterRim(shape, shadowTint)
    }

    Surface(
        modifier = modifier.then(outerModifier),
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        border = darkBorder,
        contentColor = colors.onSurface,
    ) {
        Box(
            modifier = Modifier
                .then(blurModifier)
                .crystalGlassSheen(isDark, sheenScale)
                .then(if (isDark) Modifier else Modifier.crystalGlassInnerLight(colors.primary, shadowTint))
                .then(glassSurfaceModifier),
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    }
}

internal fun Modifier.crystalGlassSheen(isDark: Boolean = false, scale: Float = 0.12f): Modifier = drawWithCache {
    val sheen = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.12f * scale),
                Color.White.copy(alpha = 0.02f * scale),
                Color.White.copy(alpha = 0.06f * scale),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.46f * scale),
                Color.White.copy(alpha = 0.10f * scale),
                Color.White.copy(alpha = 0.24f * scale),
            )
        },
        start = Offset.Zero,
        end = Offset(size.width, size.height),
    )
    onDrawBehind { drawRect(sheen) }
}

private fun Outline.toPath(): Path = when (this) {
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Generic -> path
}

private fun CacheDrawScope.insetShadowPath(
    outline: Path,
    sideInset: Float,
    top: Float,
    bottom: Float,
): android.graphics.Path {
    val inset = sideInset.coerceAtMost(size.width * 0.49f)
    val matrix = Matrix().apply {
        setRectToRect(
            RectF(0f, 0f, size.width, size.height),
            RectF(inset, top, size.width - inset, bottom),
            Matrix.ScaleToFit.FILL,
        )
    }
    return android.graphics.Path().also { outline.asAndroidPath().transform(matrix, it) }
}

private fun CacheDrawScope.featheredShadow(
    outline: Path,
    sideInset: Dp,
    top: Dp,
    bottomOffset: Dp,
    radius: Dp,
    tint: Color,
): DrawScope.() -> Unit {
    val shadowPath = insetShadowPath(outline, sideInset.toPx(), top.toPx(), size.height + bottomOffset.toPx())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tint.toArgb()
        maskFilter = BlurMaskFilter(radius.toPx(), BlurMaskFilter.Blur.NORMAL)
    }
    return {
        clipPath(outline, ClipOp.Difference) {
            drawIntoCanvas { it.nativeCanvas.drawPath(shadowPath, paint) }
        }
    }
}

private fun CacheDrawScope.crystalGlassRimImpl(
    shape: Shape,
    shadowTint: Color?,
    rimWidth: Dp,
    shadowAlpha: Float,
    rimBrush: Brush,
): DrawResult {
    if (size.width <= 0f || size.height <= 0f) return onDrawWithContent { drawContent() }

    val cardPath = shape.createOutline(size, layoutDirection, this).toPath()
    val strokePx = rimWidth.toPx()
    // Remove half a stroke from the contour so its center line follows the real shape inside the edge.
    val edge = android.graphics.Path()
    Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
    }.getFillPath(cardPath.asAndroidPath(), edge)
    val rimPath = Path.combine(PathOperation.Difference, cardPath, edge.asComposePath())
    val rimStroke = Stroke(width = strokePx)
    val drawShadow: (DrawScope.() -> Unit)? = when {
        shadowTint == null -> null
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ->
            featheredShadow(cardPath, 4.dp, 4.dp, 4.dp, 12.dp, shadowTint.copy(alpha = shadowAlpha))
        else -> {
            val scale = shadowAlpha / 0.085f
            val layers = listOf(6.dp to 0.004f * scale, 4.dp to 0.008f * scale, 2.dp to 0.012f * scale).map { (offset, alpha) ->
                val dy = offset.toPx()
                insetShadowPath(cardPath, 4.dp.toPx(), dy, size.height + dy).asComposePath() to
                    shadowTint.copy(alpha = alpha)
            }
            val drawLayers: DrawScope.() -> Unit = {
                clipPath(cardPath, ClipOp.Difference) {
                    layers.forEach { (path, tint) -> drawPath(path, tint) }
                }
            }
            drawLayers
        }
    }

    return onDrawWithContent {
        drawShadow?.invoke(this)
        drawContent()
        drawPath(rimPath, rimBrush, style = rimStroke)
    }
}

internal fun Modifier.crystalGlassOuterRim(shape: Shape, shadowTint: Color? = null): Modifier = drawWithCache {
    crystalGlassRimImpl(
        shape = shape,
        shadowTint = shadowTint,
        rimWidth = 0.95.dp,
        shadowAlpha = 0.085f,
        rimBrush = Brush.sweepGradient(
            0.00f to Color.White.copy(alpha = 0.36f),
            0.12f to Color.White.copy(alpha = 0.52f),
            0.25f to Color.White.copy(alpha = 0.56f),
            0.38f to Color.White.copy(alpha = 0.46f),
            0.50f to Color.White.copy(alpha = 0.36f),
            0.63f to Color.White.copy(alpha = 0.86f),
            0.75f to Color.White.copy(alpha = 0.98f),
            0.88f to Color.White.copy(alpha = 0.78f),
            1.00f to Color.White.copy(alpha = 0.36f),
            center = Offset(size.width / 2f, size.height / 2f),
        ),
    )
}

/**
 * 聊天页专用轻盈细边（用于壁纸上的气泡与输入框）：
 * - 0.65dp 极细微光边，顶部柔和淡白并沿着两侧顺滑消隐，下半周完全透明融入壁纸
 */
internal fun Modifier.chatDelicateGlassRim(shape: Shape, shadowTint: Color? = null): Modifier = drawWithCache {
    crystalGlassRimImpl(
        shape = shape,
        shadowTint = shadowTint,
        rimWidth = 0.65.dp,
        shadowAlpha = 0.055f,
        rimBrush = Brush.verticalGradient(
            0.00f to Color.White.copy(alpha = 0.44f),
            0.22f to Color.White.copy(alpha = 0.22f),
            0.48f to Color.White.copy(alpha = 0.06f),
            0.74f to Color.White.copy(alpha = 0.015f),
            0.88f to Color.Transparent,
            1.00f to Color.Transparent,
        ),
    )
}

internal fun Modifier.crystalGlassInnerLight(
    accent: Color,
    shadowTint: Color,
    delicate: Boolean = false,
): Modifier = drawWithCache {
    val crystalAccent = lerp(accent, Color.White, 0.35f)
    val plusGlow = Brush.radialGradient(
        0f to crystalAccent.copy(alpha = if (delicate) 0.040f else 0.085f),
        0.55f to crystalAccent.copy(alpha = if (delicate) 0.015f else 0.030f),
        1f to Color.Transparent,
        center = Offset(size.width * 0.42f, -size.height * 0.05f),
        radius = (size.width * 0.88f).coerceAtLeast(1f),
    )
    val whiteGlow = Brush.radialGradient(
        0f to Color.White.copy(alpha = if (delicate) 0.08f else 0.22f),
        1f to Color.Transparent,
        center = Offset(size.width * 0.48f, -size.height * 0.08f),
        radius = (size.width * 0.65f).coerceAtLeast(1f),
    )
    val bottomBevel = if (delicate) null else Brush.verticalGradient(
        0f to Color.Transparent,
        1f to shadowTint.copy(alpha = 0.026f),
        startY = (size.height - 8.dp.toPx()).coerceAtLeast(0f),
        endY = size.height,
    )
    onDrawBehind {
        drawRect(plusGlow, blendMode = BlendMode.Plus)
        drawRect(whiteGlow)
        bottomBevel?.let { drawRect(it) }
    }
}

/**
 * 纯正光学磨砂玻璃胶囊按钮：无内部脏阴影，闭合高光白边 + 极微弱中性轮廓，禁用态呈清透淡玻璃。
 */
@Composable
fun FrostedGlassPill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    tone: FrostedButtonTone = if (emphasized) FrostedButtonTone.Accent else FrostedButtonTone.Neutral,
    useLiveBlur: Boolean = false,
    hazeStateOverride: HazeState? = LocalFrostedHazeState.current,
    containerColor: Color? = null,
    contentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val blurEnabled = useLiveBlur && shouldEnableFrostedBlur() && hazeStateOverride != null
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null && enabled) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 500f,
        ),
        label = "pillScale",
    )
    val pressSheenBoost by animateFloatAsState(
        targetValue = if (pressed && onClick != null && enabled) 1f else 0f,
        animationSpec = tween(durationMillis = 110),
        label = "pillPressBoost",
    )

    val effectiveTone = if (enabled) tone else FrostedButtonTone.Neutral
    val resolvedFg = when {
        !enabled -> colors.onSurface.copy(alpha = 0.40f)
        contentColor != null -> contentColor
        else -> when (effectiveTone) {
            FrostedButtonTone.Accent -> if (isDark) {
                lerp(tokens.accentHighlight, Color.White, 0.26f)
            } else {
                lerp(tokens.accentHighlight, Color.Black, 0.10f)
            }
            FrostedButtonTone.Destructive -> if (isDark) lerp(colors.error, Color.White, 0.28f) else colors.error
            FrostedButtonTone.Neutral -> colors.onSurface
        }
    }
    val outerContour = when {
        !enabled -> frostedOuterContour(isDark)
        effectiveTone == FrostedButtonTone.Destructive -> colors.error.copy(alpha = if (isDark) 0.30f else 0.20f)
        else -> frostedOuterContour(isDark)
    }

    val shape = CircleShape
    val fillModifier = when {
        !enabled -> Modifier.background(
            if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.46f),
        )
        blurEnabled && containerColor == null -> {
            val blurTint = when (effectiveTone) {
                FrostedButtonTone.Accent -> tokens.accentHighlight.copy(alpha = if (isDark) 0.28f else 0.18f)
                FrostedButtonTone.Destructive -> colors.error.copy(alpha = if (isDark) 0.22f else 0.12f)
                FrostedButtonTone.Neutral -> if (isDark) Color(0xFF1F2330).copy(alpha = 0.46f) else Color.White.copy(alpha = 0.56f)
            }
            Modifier.hazeEffect(
                state = hazeStateOverride,
                style = HazeStyle(
                    backgroundColor = colors.surfaceContainerLowest,
                    tint = HazeTint(blurTint),
                    blurRadius = 18.dp,
                    fallbackTint = HazeTint(blurTint.copy(alpha = 0.88f)),
                ),
            )
        }
        containerColor != null -> Modifier.background(containerColor)
        effectiveTone == FrostedButtonTone.Accent -> Modifier.background(
            tokens.accentHighlight.copy(alpha = if (isDark) 0.28f else 0.18f),
        )
        effectiveTone == FrostedButtonTone.Destructive -> Modifier.background(
            colors.error.copy(alpha = if (isDark) 0.20f else 0.12f),
        )
        else -> Modifier.background(
            if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.56f),
        )
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        border = BorderStroke(0.75.dp, outerContour),
        contentColor = resolvedFg,
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .then(fillModifier)
                .frostedPressOverlay(
                    pressBoost = pressSheenBoost,
                    pressAlpha = if (isDark) 0.10f else 0.18f,
                )
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            enabled = enabled,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(contentPadding),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides resolvedFg) {
                content()
            }
        }
    }
}

/**
 * 纯正圆形光学磨砂玻璃图标按钮：去脏阴影，保留闭合亮边与顶部内高光。
 */
@Composable
fun FrostedCircleIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useLiveBlur: Boolean = true,
    tone: FrostedButtonTone = FrostedButtonTone.Neutral,
    hazeStateOverride: HazeState? = LocalFrostedHazeState.current,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    tint: Color? = null,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val blurEnabled = useLiveBlur && shouldEnableFrostedBlur() && hazeStateOverride != null
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = 0.70f,
            stiffness = 520f,
        ),
        label = "circleBtnScale",
    )
    val pressSheenBoost by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = tween(durationMillis = 100),
        label = "circleBtnPressBoost",
    )

    val effectiveTone = if (enabled) tone else FrostedButtonTone.Neutral
    val baseBg = when (effectiveTone) {
        FrostedButtonTone.Accent -> tokens.accentHighlight
        FrostedButtonTone.Destructive -> colors.error
        FrostedButtonTone.Neutral -> if (isDark) Color(0xFF1F2330) else Color.White
    }
    val bgColor = when {
        !enabled -> if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.44f)
        effectiveTone == FrostedButtonTone.Accent -> baseBg.copy(alpha = if (isDark) 0.28f else 0.18f)
        effectiveTone == FrostedButtonTone.Destructive -> baseBg.copy(alpha = if (isDark) 0.20f else 0.12f)
        blurEnabled -> baseBg.copy(alpha = if (isDark) 0.46f else 0.56f)
        else -> if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.56f)
    }
    val resolvedTint = when {
        !enabled -> colors.onSurface.copy(alpha = 0.36f)
        tint != null -> tint
        else -> when (effectiveTone) {
            FrostedButtonTone.Accent -> if (isDark) {
                lerp(tokens.accentHighlight, Color.White, 0.26f)
            } else {
                lerp(tokens.accentHighlight, Color.Black, 0.10f)
            }
            FrostedButtonTone.Destructive -> if (isDark) lerp(colors.error, Color.White, 0.28f) else colors.error
            FrostedButtonTone.Neutral -> tokens.toolbarIconTint
        }
    }
    val crystalButton = !isDark && effectiveTone != FrostedButtonTone.Destructive
    val border = if (crystalButton) null else {
        val contour = if (effectiveTone == FrostedButtonTone.Destructive) {
            colors.error.copy(alpha = if (isDark) 0.30f else 0.20f)
        } else {
            frostedOuterContour(isDark)
        }
        BorderStroke(0.75.dp, contour)
    }
    val backdrop = if (blurEnabled && enabled) {
        Modifier.hazeEffect(
            state = hazeStateOverride,
            style = HazeStyle(
                backgroundColor = colors.surfaceContainerLowest,
                tint = HazeTint(bgColor),
                blurRadius = 18.dp,
                fallbackTint = HazeTint(baseBg.copy(alpha = 0.84f)),
            ),
        )
    } else {
        Modifier.background(bgColor)
    }

    val highlight = if (crystalButton) {
        Modifier.background(
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.24f),
                0.55f to Color.White.copy(alpha = 0.04f),
                1f to Color.Transparent,
            ),
        )
    } else Modifier

    val shadow = if (crystalButton && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val shadowTint = lerp(colors.onSurface, colors.primary, 0.22f)
        Modifier.drawWithCache {
            val outline = CircleShape.createOutline(this.size, layoutDirection, this).toPath()
            val drawShadow = featheredShadow(outline, 1.5.dp, 3.5.dp, 0.5.dp, 6.dp, shadowTint.copy(alpha = 0.06f))
            onDrawBehind { drawShadow() }
        }
    } else Modifier

    Surface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(shadow),
        shape = CircleShape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        border = border,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .then(backdrop)
                .then(highlight)
                .frostedPressOverlay(
                    pressBoost = pressSheenBoost,
                    pressAlpha = if (isDark) 0.10f else 0.20f,
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = resolvedTint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * 底部悬浮玻璃药丸栏容器。
 */
@Composable
fun FrostedFloatingDock(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val isDark = LocalDarkMode.current
    val hazeState = LocalFrostedHazeState.current
    val blurEnabled = shouldEnableFrostedBlur() && hazeState != null
    val baseColor = if (isDark) Color(0xFF1C1F28) else Color.White
    val fillAlpha = if (blurEnabled) (if (isDark) 0.50f else 0.56f) else (if (isDark) 0.86f else 0.88f)
    val backdrop = if (blurEnabled) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = baseColor,
                tint = HazeTint(baseColor.copy(alpha = fillAlpha)),
                blurRadius = 24.dp,
                fallbackTint = HazeTint(baseColor.copy(alpha = 0.86f)),
            ),
        )
    } else {
        Modifier.background(baseColor.copy(alpha = fillAlpha))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.shadow(
                elevation = 10.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = tokens.glassShadowColor,
                spotColor = tokens.glassShadowColor,
            ),
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(0.85.dp, tokens.glassBorderBrush),
        ) {
            Row(
                modifier = Modifier
                    .then(backdrop)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}
