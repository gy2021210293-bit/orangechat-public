/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Immutable
data class ChatUiTokens(
    val cardSurface: Color,
    val cardInnerSurface: Color,
    val hairlineBorder: Color,
    val hairlineDivider: Color,
    val glassBorderColor: Color,
    val glassShadowColor: Color,
    val userBubbleBg: Color,
    val accentButtonBg: Color,
    val accentButtonFg: Color,
    val accentHighlight: Color,
    val subtleAction: Color,
    val toolbarIconTint: Color,
    val sysPillBg: Color,
    val userVoiceBtnBg: Color,
    val userVoiceBtnFg: Color,
    val coverBg: Color,
    val coverFg: Color,
    val waveInactive: Color,
) {
    val glassBorderBrush: Brush
        get() = Brush.linearGradient(
            0f to hairlineBorder,
            0.52f to hairlineBorder.copy(alpha = hairlineBorder.alpha * 0.18f),
            1f to glassBorderColor.copy(alpha = glassBorderColor.alpha * 0.55f),
        )
}

fun deriveChatUiTokens(
    colorScheme: ColorScheme,
    isDark: Boolean,
): ChatUiTokens = ChatUiTokens(
    cardSurface = colorScheme.surfaceContainerLowest.copy(alpha = 0.58f),
    cardInnerSurface = colorScheme.surfaceContainerHigh.copy(alpha = 0.42f),
    hairlineBorder = if (isDark) {
        colorScheme.outlineVariant.copy(alpha = 0.35f)
    } else {
        Color.White.copy(alpha = 0.65f)
    },
    hairlineDivider = colorScheme.outlineVariant.copy(alpha = 0.25f),
    glassBorderColor = colorScheme.outlineVariant.copy(alpha = if (isDark) 0.30f else 0.36f),
    glassShadowColor = colorScheme.primary.copy(alpha = if (isDark) 0.11f else 0.07f),
    userBubbleBg = colorScheme.primaryContainer.copy(alpha = 0.66f),
    accentButtonBg = colorScheme.primaryContainer,
    accentButtonFg = colorScheme.onPrimaryContainer,
    accentHighlight = colorScheme.primary,
    subtleAction = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
    toolbarIconTint = colorScheme.onSurface.copy(alpha = 0.80f),
    sysPillBg = colorScheme.surfaceContainerLowest.copy(alpha = 0.48f),
    userVoiceBtnBg = colorScheme.surface.copy(alpha = 0.68f),
    userVoiceBtnFg = colorScheme.primary,
    coverBg = colorScheme.secondaryContainer,
    coverFg = colorScheme.onSecondaryContainer,
    waveInactive = colorScheme.onSurfaceVariant.copy(alpha = 0.22f),
)

private val FallbackChatUiTokens = ChatUiTokens(
    cardSurface = Color(0x94FFFFFF),
    cardInnerSurface = Color(0x6BEAE2D8),
    hairlineBorder = Color(0xA6FFFFFF),
    hairlineDivider = Color(0x40C4BCB4),
    glassBorderColor = Color(0x6BE0D8CE),
    glassShadowColor = Color(0x2E000000),
    userBubbleBg = Color(0xA8EDE4F5),
    accentButtonBg = Color(0xFFEDE4F5),
    accentButtonFg = Color(0xFF2E143E),
    accentHighlight = Color(0xFF755288),
    subtleAction = Color(0x8C554C59),
    toolbarIconTint = Color(0xB8554C59),
    sysPillBg = Color(0x7AFFFFFF),
    userVoiceBtnBg = Color(0xADFAF6F0),
    userVoiceBtnFg = Color(0xFF755288),
    coverBg = Color(0xFFF4EDF8),
    coverFg = Color(0xFF3B254A),
    waveInactive = Color(0x38554C59),
)

val LocalChatUiTokens = compositionLocalOf { FallbackChatUiTokens }

val MaterialTheme.chatUiTokens: ChatUiTokens
    @Composable
    @ReadOnlyComposable
    get() = LocalChatUiTokens.current

internal fun chatGlassTintAlpha(baseAlpha: Float, transparency: Float): Float =
    baseAlpha * (0.64f - 0.30f * transparency.coerceIn(0f, 1f))
