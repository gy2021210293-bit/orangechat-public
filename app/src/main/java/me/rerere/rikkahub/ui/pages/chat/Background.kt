/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.getAssistantById
import me.rerere.rikkahub.ui.components.ui.toComposeColor
import me.rerere.rikkahub.data.datastore.getCurrentAssistant
import me.rerere.rikkahub.ui.theme.WallpaperBlurBackdropState
import me.rerere.rikkahub.ui.theme.buildPreBlurredWallpaper
import kotlin.uuid.Uuid

@Composable
fun AssistantBackground(
    setting: Settings,
    assistantId: Uuid? = null,
    blurBackdropState: WallpaperBlurBackdropState? = null,
) {
    val context = LocalContext.current
    val assistant = assistantId?.let { setting.getAssistantById(it) } ?: setting.getCurrentAssistant()
    val chatBackgroundColor = setting.displaySetting.chatBackgroundColor?.let { it.toComposeColor() }
    val backgroundColor = chatBackgroundColor ?: MaterialTheme.colorScheme.background
    val backgroundOpacity = assistant.backgroundOpacity.coerceIn(0f, 1f)

    if (blurBackdropState != null) {
        val blurRadiusPx = with(LocalDensity.current) { 14.dp.toPx() }
        LaunchedEffect(
            assistant.background,
            backgroundOpacity,
            backgroundColor,
            blurBackdropState.rootSize,
            blurRadiusPx,
        ) {
            val model = assistant.background
            if (model != null && blurBackdropState.rootSize.width > 0 && blurBackdropState.rootSize.height > 0) {
                blurBackdropState.blurredBitmap = buildPreBlurredWallpaper(
                    context = context,
                    model = model,
                    rootSize = blurBackdropState.rootSize,
                    backgroundColor = backgroundColor,
                    backgroundOpacity = backgroundOpacity,
                    blurRadiusPx = blurRadiusPx,
                )
            } else {
                blurBackdropState.blurredBitmap = null
            }
        }
    }

    when {
        assistant.background != null -> {
            // 用户手动为助手设置的背景图，优先级最高
            AsyncImage(
                model = assistant.background,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (chatBackgroundColor != null) Modifier.background(chatBackgroundColor) else Modifier)
                    .alpha(backgroundOpacity),
            )
        }

        chatBackgroundColor != null -> {
            // 用户设置了自定义纯色背景
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(chatBackgroundColor)
            )
        }
    }
}
