/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.data.memory.v1.MemoryImageStatusRow
import me.rerere.rikkahub.ui.components.nav.BackButton
import org.koin.compose.koinInject

@Composable
fun SettingImageMemoryPage(onBack: () -> Unit, imageService: MemoryImageService = koinInject()) {
    val scope = rememberCoroutineScope()
    var refreshKey by remember { mutableStateOf(0) }
    var selectedSource by remember { mutableStateOf("全部") }
    var selectedStatus by remember { mutableStateOf("全部") }
    var dateQuery by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<MemoryImageStatusRow?>(null) }
    val rows by produceState(emptyList(), refreshKey) {
        value = imageService.statusesForAssistant("*", limit = 500)
    }
    val filteredRows = rows.filter { row ->
        (selectedSource == "全部" || row.sources.any { it.startsWith(selectedSource) }) &&
            (selectedStatus == "全部" || row.status == selectedStatus) &&
            (dateQuery.isBlank() || row.sources.any { dateQuery in it })
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            refreshKey++
        }
    }

    pendingDelete?.let { row ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除图片索引？") },
            text = { Text("将移除这张图片的索引、来源和长期记忆关联。聊天或手账中的原始内容不会被删除。") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        imageService.deleteImageIndex(row.imageId)
                        pendingDelete = null
                        refreshKey++
                    }
                }) { Text("删除索引") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } },
        )
    }

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("图片记忆管理") },
                navigationIcon = { BackButton() },
                actions = {
                    TextButton(onClick = { refreshKey++ }) { Text("刷新") }
                },
                scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "聊天图片和手账照片按内容共用索引，来源会分别列出。图片凑满 4 张会合批识别；应用运行到 21:00 时会处理剩余图片，若当时应用关闭，下次打开时补处理。手账任务需要时会优先处理。删除索引不会删除原聊天或手账内容。",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("全部", "聊天", "手账").forEach { source ->
                    FilterChip(
                        selected = selectedSource == source,
                        onClick = { selectedSource = source },
                        label = { Text(source) },
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 12.dp)) {
                listOf("全部", "PENDING", "PROCESSING", "READY", "FAILED").forEach { status ->
                    item {
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = status },
                            label = { Text(if (status == "全部") status else rowStatus(status)) },
                        )
                    }
                }
            }
            OutlinedTextField(
                value = dateQuery,
                onValueChange = { dateQuery = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                label = { Text("按日期筛选") },
                singleLine = true,
            )
            if (filteredRows.isEmpty()) {
                Text("没有符合条件的图片", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredRows, key = { it.imageId }) { row ->
                        ImageIndexCard(
                            row = row,
                            imageUri = row.imageUri,
                            onRetry = {
                                scope.launch {
                                    imageService.retry(row.imageId)
                                    refreshKey++
                                }
                            },
                            onDelete = { pendingDelete = row },
                        )
                    }
                    item { androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = 12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ImageIndexCard(
    row: MemoryImageStatusRow,
    imageUri: String?,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            AsyncImage(
                model = imageUri,
                contentDescription = "图片索引预览",
                modifier = Modifier.weight(0.32f).aspectRatio(1f),
                contentScale = ContentScale.Crop,
            )
            Column(Modifier.weight(0.68f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${rowStatus(row.status)} · ${row.imageId.take(12)}",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(row.sources.joinToString("\n"), style = MaterialTheme.typography.bodySmall)
                Text("模型：${row.modelName ?: "待配置"}", style = MaterialTheme.typography.bodySmall)
                row.description?.takeIf(String::isNotBlank)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Row {
                    if (row.status == "FAILED" || row.status == "PENDING") {
                        TextButton(onClick = onRetry) { Text("加入批次重试") }
                    }
                    TextButton(onClick = onDelete) { Text("删除索引") }
                }
            }
        }
    }
}

private fun rowStatus(status: String): String = when (status) {
    "PENDING" -> "待识别"
    "PROCESSING" -> "识别中"
    "READY" -> "已建立索引"
    "FAILED" -> "识别失败"
    else -> status
}
