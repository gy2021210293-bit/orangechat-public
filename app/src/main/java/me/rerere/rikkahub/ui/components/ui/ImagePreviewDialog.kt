/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.components.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import coil3.compose.rememberAsyncImagePainter
import com.dokar.sonner.ToastType
import com.jvziyaoyao.scale.image.pager.ImagePager
import com.jvziyaoyao.scale.zoomable.pager.rememberZoomablePagerState
import kotlinx.coroutines.launch
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Download01
import me.rerere.rikkahub.data.files.FilesManager
import me.rerere.rikkahub.data.service.StickerRepository
import me.rerere.rikkahub.data.service.isLocalStickerUrl
import me.rerere.rikkahub.ui.context.LocalToaster
import org.koin.compose.koinInject

@Composable
fun ImagePreviewDialog(
    images: List<String>,
    initialPage: Int = 0,
    onDismissRequest: () -> Unit,
) {
    if (images.isEmpty()) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onDismissRequest() }
        return
    }
    val context = LocalContext.current
    val filesManager: FilesManager = koinInject()
    val stickers: StickerRepository = koinInject()
    val catalog by stickers.stickers.collectAsState()
    val loadingCatalog by stickers.loading.collectAsState()
    val displayImages = remember(images, catalog, loadingCatalog) {
        images.map { if (isLocalStickerUrl(it)) stickers.localFile(it)?.absolutePath else it }
    }
    val state = rememberZoomablePagerState(
        initialPage = initialPage.coerceIn(0, (images.size - 1).coerceAtLeast(0)),
    ) { displayImages.size }
    val toaster = LocalToaster.current
    val lifecycleOwner = LocalLifecycleOwner.current
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box {
            ImagePager(
                modifier = Modifier.fillMaxSize(),
                pagerState = state,
                imageLoader = { index ->
                    val source = displayImages.getOrNull(index)
                    val painter = rememberAsyncImagePainter(if (source?.startsWith("/") == true) java.io.File(source) else source)
                    return@ImagePager Pair(painter, painter.intrinsicSize)
                },
            )

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(1f)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    enabled = displayImages.getOrNull(state.currentPage) != null,
                    onClick = {
                        lifecycleOwner.lifecycleScope.launch {
                            runCatching {
                                val original = images.getOrNull(state.currentPage) ?: error("图片不可用")
                                val isSticker = isLocalStickerUrl(original)
                                val imgUrl = if (isSticker) stickers.localFile(original)?.absolutePath else original
                                checkNotNull(imgUrl) { "表情包图片已删除" }
                                toaster.show("正在保存")
                                filesManager.saveMessageImage(context, imgUrl, preserveFileType = isSticker)
                                toaster.show(message = "已保存图片", type = ToastType.Success)
                            }.onFailure {
                                it.printStackTrace()
                                toaster.show(
                                    message = it.toString(),
                                    type = ToastType.Error
                                )
                            }
                        }
                    }
                ) {
                    Icon(HugeIcons.Download01, null, tint = Color.White)
                }
            }
        }
    }
}
