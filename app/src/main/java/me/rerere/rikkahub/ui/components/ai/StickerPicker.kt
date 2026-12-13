/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */
package me.rerere.rikkahub.ui.components.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import me.rerere.rikkahub.Screen
import me.rerere.rikkahub.data.model.Sticker
import me.rerere.rikkahub.data.service.StickerRepository
import me.rerere.rikkahub.ui.context.LocalNavController
import java.io.File
import org.koin.compose.koinInject

@Composable
internal fun StickerPicker(
    onSelect: (Sticker) -> Unit,
    onDismiss: () -> Unit,
) {
    val repository: StickerRepository = koinInject()
    val navController = LocalNavController.current
    val stickers by repository.stickers.collectAsStateWithLifecycle()
    val loading by repository.loading.collectAsStateWithLifecycle()
    val loadError by repository.loadError.collectAsStateWithLifecycle()
    val openLibrary = {
        onDismiss()
        navController.navigate(Screen.SettingStickers)
    }

    ChatPickerSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("表情包", style = MaterialTheme.typography.titleLarge)
                if (stickers.isNotEmpty()) {
                    TextButton(onClick = openLibrary) { Text("管理 / 添加") }
                }
            }
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                loadError != null -> Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error)
                stickers.isEmpty() -> {
                    Text("本地表情包库为空")
                    TextButton(onClick = openLibrary) { Text("前往上传表情包") }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(82.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(stickers, key = { it.url }) { sticker ->
                        val file = remember(sticker.url) { repository.localFile(sticker.url) }
                        StickerThumbnail(
                            file = file,
                            description = sticker.name.ifBlank { "表情包" },
                            modifier = Modifier.clip(MaterialTheme.shapes.medium)
                                .clickable(enabled = file != null) { onSelect(sticker) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StickerThumbnail(file: File?, description: String, modifier: Modifier = Modifier) {
    var failed by remember(file) { mutableStateOf(false) }
    Box(
        modifier = modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = file,
            contentDescription = description,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(4.dp),
            onSuccess = { failed = false },
            onError = { failed = true },
        )
        if (failed || file == null) Text("图片不可用", style = MaterialTheme.typography.labelSmall)
    }
}
