/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.datastore.ChatFontFamily
import java.io.File

// Set of Material typography styles to start with
val Typography = Typography()

@OptIn(ExperimentalTextApi::class)
val JetbrainsMono = FontFamily(
    Font(
        resId = R.font.jetbrains_mono,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(FontWeight.Normal.weight),
        )
    )
)

private val LocalBaseChatTypography = compositionLocalOf<Typography?> { null }
private val LocalBaseChatDensity = compositionLocalOf<Density?> { null }

@Composable
internal fun ProvideChatFontScale(ratio: Float, font: ChatFontFamily, fontPath: String, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val chatDensity = remember(density, ratio) {
        Density(density = density.density, fontScale = density.fontScale * ratio)
    }
    val base = MaterialTheme.typography
    val family = remember(font, fontPath) {
        when (font) {
            ChatFontFamily.DEFAULT -> FontFamily.Default
            ChatFontFamily.SERIF -> FontFamily.Serif
            ChatFontFamily.MONOSPACE -> FontFamily.Monospace
            ChatFontFamily.CUSTOM -> if (fontPath.isNotBlank() && File(fontPath).exists()) {
                runCatching { FontFamily(Font(File(fontPath))) }.getOrDefault(FontFamily.Default)
            } else FontFamily.Default
        }
    }
    val chatTypography = remember(base, family) {
        Typography(
            displayLarge = base.displayLarge.copy(fontFamily = family),
            displayMedium = base.displayMedium.copy(fontFamily = family),
            displaySmall = base.displaySmall.copy(fontFamily = family),
            headlineLarge = base.headlineLarge.copy(fontFamily = family),
            headlineMedium = base.headlineMedium.copy(fontFamily = family),
            headlineSmall = base.headlineSmall.copy(fontFamily = family),
            titleLarge = base.titleLarge.copy(fontFamily = family),
            titleMedium = base.titleMedium.copy(fontFamily = family),
            titleSmall = base.titleSmall.copy(fontFamily = family),
            bodyLarge = base.bodyLarge.copy(fontFamily = family),
            bodyMedium = base.bodyMedium.copy(fontFamily = family),
            bodySmall = base.bodySmall.copy(fontFamily = family),
            labelLarge = base.labelLarge.copy(fontFamily = family),
            labelMedium = base.labelMedium.copy(fontFamily = family),
            labelSmall = base.labelSmall.copy(fontFamily = family),
        )
    }
    CompositionLocalProvider(
        LocalBaseChatTypography provides base,
        LocalBaseChatDensity provides density,
        LocalDensity provides chatDensity,
    ) {
        MaterialTheme(typography = chatTypography, content = content)
    }
}

@Composable
internal fun ProvideThinkingFontScale(ratio: Float, content: @Composable () -> Unit) {
    val density = LocalBaseChatDensity.current ?: LocalDensity.current
    val thinkingDensity = remember(density, ratio) {
        Density(density = density.density, fontScale = density.fontScale * ratio)
    }
    val typography = LocalBaseChatTypography.current ?: MaterialTheme.typography
    CompositionLocalProvider(LocalDensity provides thinkingDensity) {
        MaterialTheme(typography = typography, content = content)
    }
}
