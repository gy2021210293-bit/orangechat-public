/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */
package me.rerere.rikkahub.ui.pages.setting

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.findModelById
import me.rerere.rikkahub.data.model.Sticker
import me.rerere.rikkahub.data.service.STICKER_DESCRIPTION_LIMIT
import me.rerere.rikkahub.data.service.StickerDescribeState
import me.rerere.rikkahub.data.service.StickerRepository
import me.rerere.rikkahub.ui.components.ai.StickerThumbnail
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedTopBar
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.ui.theme.ChatFrostedAlertDialog
import org.koin.compose.koinInject

@Composable
fun SettingStickersPage() {
    val repository: StickerRepository = koinInject()
    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle()
    val stickers by repository.stickers.collectAsStateWithLifecycle()
    val describe by repository.describeState.collectAsStateWithLifecycle()
    val loading by repository.loading.collectAsStateWithLifecycle()
    val loadError by repository.loadError.collectAsStateWithLifecycle()
    val navController = LocalNavController.current
    val scope = rememberCoroutineScope()
    var selectedUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        importing = true
        importMessage = null
        scope.launch {
            try {
                val result = repository.importFromUris(uris)
                importMessage = (listOf("已导入 ${result.imported.size} 张") + result.errors).joinToString("\n")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                importMessage = e.message ?: "导入失败"
            } finally {
                importing = false
            }
        }
    }
    val ocrAvailable = settings.findModelById(settings.ocrModelId) != null
    val missing = stickers.filter { it.name.isBlank() }
    val needsDescription = missing.filterNot { it.url in describe.pendingUrls }

    FrostedPageScaffold(
        topBar = {
            FrostedTopBar(onBack = { navController.popBackStack() }, title = { Text("表情包") })
        },
    ) { contentPadding ->
        Box(Modifier.fillMaxSize().padding(contentPadding)) {
            if (loading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(102.dp),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = { picker.launch(arrayOf("image/*")) },
                                    enabled = !importing && loadError == null,
                                ) {
                                    Text(if (importing) "正在导入…" else "批量上传")
                                }
                                if (missing.isNotEmpty()) {
                                    TextButton(
                                        onClick = { repository.describeStickers(needsDescription.map { it.url }) },
                                        enabled = ocrAvailable && needsDescription.isNotEmpty(),
                                    ) { Text("一键补全描述") }
                                }
                            }
                            if (!settings.init && !ocrAvailable) {
                                Text(
                                    "可在设置 → 模型配置 OCR 模型，也可以手动填写描述。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (describe.pendingUrls.isNotEmpty()) {
                                Text("正在识图生成描述 ${describe.completed}/${describe.total}")
                                LinearProgressIndicator(
                                    progress = { describe.completed.toFloat() / describe.total },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            importMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            if (loadError != null) {
                                Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error)
                            } else if (stickers.isEmpty() && !importing) {
                                Text("点击「批量上传」添加图片或动图，支持 PNG、JPG、GIF 和 WebP。")
                            }
                        }
                    }
                    items(stickers, key = { it.url }) { sticker ->
                        Column(
                            modifier = Modifier.clip(MaterialTheme.shapes.medium)
                                .clickable { selectedUrl = sticker.url },
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val file = remember(sticker.url) { repository.localFile(sticker.url) }
                            StickerThumbnail(file, sticker.name.ifBlank { "表情包" })
                            val label = when {
                                sticker.url == describe.currentUrl -> "正在识图…"
                                sticker.url in describe.pendingUrls -> "等待识图…"
                                else -> sticker.name.ifBlank { "待填写描述" }
                            }
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (sticker.url in describe.errors) {
                                Text(
                                    "识图失败 · 点开重试",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    stickers.firstOrNull { it.url == selectedUrl }?.let { sticker ->
        StickerEditDialog(sticker, repository, describe, ocrAvailable) { selectedUrl = null }
    }
}

@Composable
private fun StickerEditDialog(
    sticker: Sticker,
    repository: StickerRepository,
    describe: StickerDescribeState,
    ocrAvailable: Boolean,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable(sticker.url) { mutableStateOf<String?>(null) }
    var error by remember(sticker.url) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var confirmRemove by rememberSaveable(sticker.url) { mutableStateOf(false) }
    val currentText = draft ?: sticker.name
    val pending = sticker.url in describe.pendingUrls
    val file = remember(sticker.url) { repository.localFile(sticker.url) }

    fun applyChange(change: suspend () -> Unit) {
        saving = true
        error = null
        scope.launch {
            try {
                change()
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "操作失败"
            } finally {
                saving = false
            }
        }
    }

    ChatFrostedAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (confirmRemove) "移出当前库？" else "编辑表情包") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (confirmRemove) {
                    Text("移出后，旧聊天仍可显示这张表情。")
                } else {
                    AsyncImage(
                        model = file,
                        contentDescription = sticker.name.ifBlank { "表情包预览" },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp, max = 180.dp),
                        contentScale = ContentScale.Fit,
                    )
                    OutlinedTextField(
                        value = currentText,
                        onValueChange = {
                            if (it.codePointCount(0, it.length) <= STICKER_DESCRIPTION_LIMIT) draft = it
                        },
                        label = { Text("描述") },
                        supportingText = { Text("最多 20 字") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        onClick = {
                            draft = null
                            repository.describeStickers(listOf(sticker.url))
                        },
                        enabled = ocrAvailable && !pending && !saving,
                    ) { Text(if (pending) "识图处理中…" else "AI 重新生成描述") }
                    describe.errors[sticker.url]?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { confirmRemove = true }, enabled = !saving) {
                        Text("移出当前库", color = MaterialTheme.colorScheme.error)
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && (confirmRemove || draft != null),
                onClick = {
                    applyChange {
                        if (confirmRemove) repository.removeFromLibrary(sticker.url)
                        else repository.updateDescription(sticker.url, currentText)
                    }
                },
            ) { Text(if (confirmRemove) "移出" else "保存") }
        },
        dismissButton = {
            TextButton(
                enabled = !saving,
                onClick = { if (confirmRemove) confirmRemove = false else onDismiss() },
            ) { Text("取消") }
        },
    )
}
