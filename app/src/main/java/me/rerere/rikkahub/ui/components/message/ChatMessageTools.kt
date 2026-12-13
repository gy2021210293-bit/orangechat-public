/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.components.message

import android.util.Log
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import me.rerere.common.http.jsonObjectOrNull
import me.rerere.highlight.HighlightText
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Tools
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.hugeicons.stroke.Delete01
import me.rerere.hugeicons.stroke.FileView
import me.rerere.hugeicons.stroke.Folder01
import me.rerere.hugeicons.stroke.Refresh01
import me.rerere.hugeicons.stroke.Tick01
import coil3.compose.AsyncImage
import me.rerere.hugeicons.stroke.FileDownload
import me.rerere.hugeicons.stroke.MusicNote03
import me.rerere.hugeicons.stroke.Pause
import me.rerere.hugeicons.stroke.Play
import me.rerere.hugeicons.stroke.Alert02
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.event.AppEvent
import me.rerere.rikkahub.data.event.AppEventBus
import me.rerere.rikkahub.data.ai.tools.ASK_USER_BACKGROUND_STATUS
import me.rerere.rikkahub.data.ai.tools.ASK_USER_TOOL_NAME
import me.rerere.rikkahub.data.ai.tools.ToolNaming
import me.rerere.rikkahub.data.ai.tools.WORKSPACE_DELEGATE
import me.rerere.rikkahub.data.ai.tools.WriteFilesCache
import me.rerere.rikkahub.data.music.MusicPlaybackState
import me.rerere.rikkahub.data.music.MusicSessionManager
import me.rerere.rikkahub.data.music.NeteaseMusicClient
import me.rerere.rikkahub.data.music.NeteaseSong
import me.rerere.rikkahub.data.music.PlayState
import me.rerere.rikkahub.data.repository.MemoryRepository
import me.rerere.rikkahub.ui.components.richtext.DiffAddedColor
import me.rerere.rikkahub.ui.components.richtext.DiffRemovedColor
import me.rerere.rikkahub.ui.components.richtext.DiffView
import me.rerere.rikkahub.ui.components.richtext.HighlightCodeBlock
import me.rerere.rikkahub.ui.components.richtext.MarkdownBlock
import me.rerere.rikkahub.ui.components.richtext.ZoomableAsyncImage
import me.rerere.rikkahub.ui.components.richtext.parseDiffStats
import me.rerere.rikkahub.ui.components.ui.ChainOfThoughtScope
import me.rerere.rikkahub.ui.components.ui.DotLoading
import me.rerere.rikkahub.ui.components.ui.Favicon
import me.rerere.rikkahub.ui.components.ui.FaviconRow
import me.rerere.rikkahub.ui.components.ui.FormItem
import me.rerere.rikkahub.ui.context.LocalTTSState
import me.rerere.rikkahub.ui.hooks.CustomTtsState
import me.rerere.rikkahub.ui.modifier.shimmer
import me.rerere.rikkahub.ui.theme.chatUiTokens
import me.rerere.tts.model.PlaybackStatus
import me.rerere.rikkahub.utils.JsonInstant
import me.rerere.rikkahub.utils.JsonInstantPretty
import me.rerere.rikkahub.utils.jsonPrimitiveOrNull
import me.rerere.rikkahub.utils.openUrl
import org.koin.compose.koinInject
import me.rerere.rikkahub.data.repository.WorkspaceRepository
import me.rerere.rikkahub.ui.theme.ChatFrostedAlertDialog
import me.rerere.rikkahub.ui.theme.ChatFrostedBottomSheet
import me.rerere.rikkahub.ui.theme.ChatFrostedCardSurface
import me.rerere.rikkahub.ui.theme.ChatToolCardSurface

private object ToolNames {
    const val MEMORY = "memory_tool"
    const val SEARCH_WEB = "search_web"
    const val SCRAPE_WEB = "scrape_web"
    const val GET_TIME_INFO = "get_time_info"
    const val CLIPBOARD = "clipboard_tool"
    const val TTS = "text_to_speech"
    const val USE_SKILL = "use_skill"
    const val WRITE_FILES = "write_files"
    const val ZIP_FILES = "zip_files"  // backward compat
    // 工作区 (rootfs) 工具: 走 WorkspaceRepository, 与上面的 WRITE_FILES/ZIP_FILES 完全独立
    const val WORKSPACE_READ_FILE = "workspace_read_file"
    const val WORKSPACE_LIST_FILES = "workspace_list_files"
    const val WORKSPACE_SEARCH_FILES = "workspace_search_files"
    const val WORKSPACE_WRITE_FILE = "workspace_write_file"
    const val WORKSPACE_EDIT_FILE = "workspace_edit_file"
    const val WORKSPACE_SHELL = "workspace_shell"
}

private object MemoryActions {
    const val CREATE = "create"
    const val EDIT = "edit"
    const val DELETE = "delete"
}

private fun JsonElement?.getStringContent(key: String): String? =
    this?.jsonObjectOrNull?.get(key)?.jsonPrimitiveOrNull?.contentOrNull

@Composable
fun ChainOfThoughtScope.ChatMessageToolStep(
    tool: UIMessagePart.Tool,
    loading: Boolean = false,
    allParts: List<UIMessagePart> = emptyList(),
    onToolApproval: ((toolCallId: String, approved: Boolean, reason: String) -> Unit)? = null,
    onToolAnswer: ((toolCallId: String, answer: String) -> Unit)? = null,
) {
    val isAskUser = tool.toolName == ASK_USER_TOOL_NAME
    val context = LocalContext.current

    if (isAskUser) {
        AskUserToolStep(tool = tool, loading = loading, onToolAnswer = onToolAnswer)
        return
    }
    if (tool.toolName == WORKSPACE_DELEGATE) {
        WorkspaceDelegateToolStep(tool = tool, loading = loading, onToolApproval = onToolApproval)
        return
    }
    var showResult by remember { mutableStateOf(false) }
    var showDenyDialog by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(true) }
    val eventBus: AppEventBus = koinInject()
    val scope = rememberCoroutineScope()
    val isPending = tool.approvalState is ToolApprovalState.Pending
    val isDenied = tool.approvalState is ToolApprovalState.Denied
    val arguments = tool.inputAsJson()
    val memoryAction = arguments.getStringContent("action")
    val content = if (tool.isExecuted) {
        runCatching {
            JsonInstant.parseToJsonElement(
                tool.output.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
            )
        }.getOrElse { JsonObject(emptyMap()) }
    } else {
        null
    }
    val images = tool.output.filterIsInstance<UIMessagePart.Image>()
    val audios = tool.output.filterIsInstance<UIMessagePart.Audio>()
    val musicStatus = if (tool.toolName == "netease_music") content.getStringContent("status") else null
    val isPreparedMusic = musicStatus == "ready"
    val isNeedsChoiceMusic = musicStatus == "needs_choice"
    val isMusicError = musicStatus == "error"
    val musicSessionManager = remember(context) { runCatching { org.koin.java.KoinJavaComponent.get<MusicSessionManager>(MusicSessionManager::class.java) }.getOrNull() }
    val playbackState = musicSessionManager?.state?.collectAsState()?.value
    var startingMusic by remember(content) { mutableStateOf(false) }
    var musicPlayError by remember(content) { mutableStateOf<String?>(null) }
    val neteaseMusicClient = remember(context) { NeteaseMusicClient(context.applicationContext) }
    DisposableEffect(content) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == me.rerere.rikkahub.plugin.webview.MusicPlayerService.ACTION_MUSIC_ERROR) {
                    musicPlayError = intent.getStringExtra(me.rerere.rikkahub.plugin.webview.MusicPlayerService.EXTRA_ERROR_MESSAGE) ?: "播放失败"
                }
            }
        }
        LocalBroadcastManager.getInstance(context).registerReceiver(
            receiver,
            IntentFilter(me.rerere.rikkahub.plugin.webview.MusicPlayerService.ACTION_MUSIC_ERROR),
        )
        onDispose { LocalBroadcastManager.getInstance(context).unregisterReceiver(receiver) }
    }

    // 判断是否有额外内容需要显示
    val hasExtraContent = when (tool.toolName) {
        ToolNames.MEMORY -> memoryAction in listOf(MemoryActions.CREATE, MemoryActions.EDIT) &&
            content.getStringContent("content") != null

        ToolNames.SEARCH_WEB -> content.getStringContent("answer") != null ||
            (content?.jsonObject?.get("items")?.jsonArray?.isNotEmpty() == true)

        ToolNames.SCRAPE_WEB -> arguments.getStringContent("url") != null
        ToolNames.TTS -> arguments.getStringContent("text") != null
        ToolNames.ZIP_FILES, ToolNames.WRITE_FILES -> tool.isExecuted && content != null
        ToolNames.WORKSPACE_READ_FILE -> content.getStringContent("text") != null
        ToolNames.WORKSPACE_LIST_FILES -> content?.jsonObjectOrNull?.get("entries") != null
        ToolNames.WORKSPACE_SEARCH_FILES -> content?.jsonObjectOrNull?.get("matches") != null
        ToolNames.WORKSPACE_WRITE_FILE -> arguments.getStringContent("text") != null
        ToolNames.WORKSPACE_EDIT_FILE -> workspaceEditDiffOf(tool) != null
        ToolNames.WORKSPACE_SHELL -> content != null
        "netease_music" -> isPreparedMusic || isNeedsChoiceMusic || isMusicError
        else -> false
    } || isDenied || images.isNotEmpty() || audios.isNotEmpty()

    ControlledChainOfThoughtStep(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        icon = {
            if (loading) {
                DotLoading(
                    size = 10.dp
                )
            } else {
                Icon(
                    imageVector = HugeIcons.Tools,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
        },
        label = {
            Text(
                text = tool.toolName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.shimmer(isLoading = loading),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        extra = if (isPending && onToolApproval != null) {
            {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalIconButton(
                        onClick = { showDenyDialog = true },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = HugeIcons.Cancel01,
                            contentDescription = stringResource(R.string.chat_message_tool_deny),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { onToolApproval(tool.toolCallId, true, "") },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = HugeIcons.Tick01,
                            contentDescription = stringResource(R.string.chat_message_tool_approve),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        } else {
            null
        },
        onClick = if (content != null || isPending || images.isNotEmpty() || audios.isNotEmpty() ||
            tool.toolName == ToolNames.WORKSPACE_EDIT_FILE ||
            tool.toolName == ToolNames.WORKSPACE_WRITE_FILE ||
            tool.toolName == ToolNames.WORKSPACE_READ_FILE
        ) {
            { showResult = true }
        } else {
            null
        },
        content = if (hasExtraContent) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (tool.toolName == ToolNames.MEMORY &&
                        memoryAction in listOf(MemoryActions.CREATE, MemoryActions.EDIT)
                    ) {
                        content.getStringContent("content")?.let { memoryContent ->
                            Text(
                                text = memoryContent,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.shimmer(isLoading = loading),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (tool.toolName == ToolNames.SEARCH_WEB) {
                        content.getStringContent("answer")?.let { answer ->
                            Text(
                                text = answer,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.shimmer(isLoading = loading),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val items = content?.jsonObject?.get("items")?.jsonArray ?: emptyList()
                        if (items.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FaviconRow(
                                    urls = items.mapNotNull { it.getStringContent("url") },
                                    size = 18.dp,
                                )
                                Text(
                                    text = stringResource(R.string.chat_message_tool_search_results_count, items.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                    if (tool.toolName == ToolNames.SCRAPE_WEB) {
                        val url = arguments.getStringContent("url") ?: ""
                        Text(
                            text = url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                    if (tool.toolName == ToolNames.TTS) {
                        val text = arguments.getStringContent("text") ?: ""
                        TtsVoiceBar(
                            text = text,
                            onReplay = { scope.launch { eventBus.emit(AppEvent.Speak(text)) } }
                        )
                    }
                    if (isPreparedMusic && content != null) {
                        val neteaseSong = content.jsonObject["song"]?.jsonObject?.let(::parseNeteaseSong)
                        if (neteaseSong != null) {
                            NeteasePreparedSongCard(
                                song = neteaseSong,
                                playbackState = playbackState,
                                isLoading = startingMusic,
                                errorMessage = musicPlayError,
                                onPlayClick = {
                                    scope.launch {
                                        startingMusic = true
                                        musicPlayError = null
                                        try {
                                            triggerNeteaseSongPlayback(
                                                context = context,
                                                song = neteaseSong,
                                                actor = "companion",
                                                playbackState = playbackState,
                                                musicSessionManager = musicSessionManager,
                                                neteaseMusicClient = neteaseMusicClient,
                                            )
                                        } catch (error: Exception) {
                                            musicPlayError = error.message ?: "播放失败"
                                        } finally {
                                            startingMusic = false
                                        }
                                    }
                                },
                            )
                        }
                    }
                    if (isNeedsChoiceMusic && content != null) {
                        val candidates = content.jsonObject["candidates"]?.jsonArray
                            .orEmpty()
                            .mapNotNull { runCatching { parseNeteaseSong(it.jsonObject) }.getOrNull() }
                        if (candidates.isNotEmpty()) {
                            NeteaseCandidatesCard(
                                candidates = candidates,
                                playbackState = playbackState,
                                isLoading = startingMusic,
                                errorMessage = musicPlayError,
                                onSelectSong = { candidateSong ->
                                    scope.launch {
                                        startingMusic = true
                                        musicPlayError = null
                                        try {
                                            triggerNeteaseSongPlayback(
                                                context = context,
                                                song = candidateSong,
                                                actor = "user",
                                                playbackState = playbackState,
                                                musicSessionManager = musicSessionManager,
                                                neteaseMusicClient = neteaseMusicClient,
                                            )
                                        } catch (e: Exception) {
                                            musicPlayError = e.message ?: "播放失败"
                                        } finally {
                                            startingMusic = false
                                        }
                                    }
                                },
                            )
                        }
                    }
                    if (isMusicError && content != null) {
                        val errorMsg = content.jsonObject["user_message"]?.jsonPrimitiveOrNull?.contentOrNull
                            ?: content.jsonObject["message"]?.jsonPrimitiveOrNull?.contentOrNull
                            ?: "点歌失败"
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = HugeIcons.Alert02,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = errorMsg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                    if ((tool.toolName == ToolNames.ZIP_FILES || tool.toolName == ToolNames.WRITE_FILES) && tool.isExecuted && content != null) {
                        val context = LocalContext.current
                        val zipName = content.getStringContent("zip_name") ?: "files.zip"
                        val totalFiles = content.jsonObject.get("total_files")?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                            ?: content.jsonObject.get("files")?.jsonArray?.size ?: 0

                        // 从工具执行结果中读取确切文件内容（不再猜数据源）
                        // write_files 工具现在在输出 JSON 中包含 files_content 字段
                        val fileContents = remember(content) {
                            val filesContentObj = content.jsonObject["files_content"]?.jsonObject
                            if (filesContentObj != null) {
                                filesContentObj.entries.mapNotNull { (name, element) ->
                                    runCatching {
                                        name to (element as kotlinx.serialization.json.JsonPrimitive).content
                                    }.getOrNull()
                                }
                            } else {
                                // 向后兼容: 如果工具结果中没有 files_content, 尝试从 arguments 提取 (full write 模式)
                                arguments.jsonObject.get("files")?.jsonArray?.mapNotNull { fileElement ->
                                    runCatching {
                                        val obj = fileElement.jsonObject
                                        val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                                        val fileContent = obj["content"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                                        name to fileContent
                                    }.getOrNull()
                                } ?: emptyList()
                            }
                        }

                        val scope = rememberCoroutineScope()
                        val createZipLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.CreateDocument("application/zip")
                        ) { uri ->
                            uri?.let { destination ->
                                scope.launch(Dispatchers.IO) {
                                    runCatching {
                                        context.contentResolver.openOutputStream(destination)?.use { stream ->
                                            val zipOut = java.util.zip.ZipOutputStream(stream)
                                            fileContents.forEach { (name, content) ->
                                                zipOut.putNextEntry(java.util.zip.ZipEntry(name))
                                                zipOut.write(content.toByteArray(Charsets.UTF_8))
                                                zipOut.closeEntry()
                                            }
                                            zipOut.finish()
                                        }
                                    }.onFailure {
                                        withContext(Dispatchers.Main) {
                                            android.widget.Toast.makeText(context, "Export failed: ${it.message}", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "$totalFiles files",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            FilledTonalButton(
                                onClick = { createZipLauncher.launch(zipName) },
                                enabled = fileContents.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = HugeIcons.FileDownload,
                                    contentDescription = "Download ZIP",
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Download",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                    if (tool.toolName == ToolNames.WORKSPACE_READ_FILE) {
                        val text = content.getStringContent("text")
                        if (text != null) {
                            WorkspaceFileContentSummary(
                                text = text,
                                path = arguments.getStringContent("path"),
                                loading = loading,
                            )
                        }
                    }
                    if (tool.toolName == ToolNames.WORKSPACE_LIST_FILES && content != null) {
                        val entries = content.jsonObjectOrNull?.get("entries")?.jsonArray.orEmpty()
                        val truncated = content.jsonObjectOrNull?.get("truncated")?.jsonPrimitiveOrNull?.booleanOrNull == true
                        Text(
                            text = if (truncated) "共 ${entries.size}+ 项" else "共 ${entries.size} 项",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        )
                    }
                    if (tool.toolName == ToolNames.WORKSPACE_SEARCH_FILES && content != null) {
                        val matches = content.jsonObjectOrNull?.get("matches")?.jsonArray.orEmpty()
                        val truncated = content.jsonObjectOrNull?.get("truncated")?.jsonPrimitiveOrNull?.booleanOrNull == true
                        Text(
                            text = if (truncated) "找到 ${matches.size}+ 处匹配" else "找到 ${matches.size} 处匹配",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        )
                    }
                    if (tool.toolName == ToolNames.WORKSPACE_WRITE_FILE) {
                        val text = arguments.getStringContent("text")
                        if (text != null) {
                            WorkspaceFileContentSummary(
                                text = text,
                                path = arguments.getStringContent("path"),
                                loading = loading,
                            )
                        }
                    }
                    if (tool.toolName == ToolNames.WORKSPACE_EDIT_FILE) {
                        val diff = workspaceEditDiffOf(tool)
                        if (diff != null) {
                            val stats = remember(diff) { parseDiffStats(diff) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "+${stats.additions}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DiffAddedColor,
                                )
                                Text(
                                    text = "-${stats.deletions}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DiffRemovedColor,
                                )
                            }
                            DiffView(
                                diff = diff,
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 10,
                                showFileHeader = false,
                            )
                        }
                    }
                    if (tool.toolName == ToolNames.WORKSPACE_SHELL) {
                        WorkspaceShellSummary(
                            arguments = arguments,
                            content = content,
                            loading = loading,
                        )
                    }
                    if (images.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.wrapContentWidth(),
                        ) {
                            items(images) { image ->
                                ZoomableAsyncImage(
                                    model = image.url,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .height(64.dp)
                                        .wrapContentWidth(),
                                )
                            }
                        }
                    }
                    if (audios.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            audios.fastForEach { audio ->
                                AudioPlayerBubble(url = audio.url)
                            }
                        }
                    }
                    if (isDenied) {
                        val reason = (tool.approvalState as ToolApprovalState.Denied).reason
                        Text(
                            text = stringResource(R.string.chat_message_tool_denied) +
                                if (reason.isNotBlank()) ": $reason" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        } else {
            null
        },
    )

    if (showDenyDialog && onToolApproval != null) {
        ToolDenyReasonDialog(
            onDismiss = { showDenyDialog = false },
            onConfirm = { reason ->
                showDenyDialog = false
                onToolApproval(tool.toolCallId, false, reason)
            }
        )
    }

    if (showResult) {
        ToolCallPreviewSheet(
            toolName = ToolNaming.toDisplayName(tool.toolName),
            arguments = arguments,
            content = content,
            output = tool.output,
            onDismissRequest = { showResult = false }
        )
    }
}

@Composable
private fun ToolCallPreviewSheet(
    toolName: String,
    arguments: JsonElement,
    content: JsonElement?,
    output: List<UIMessagePart>,
    onDismissRequest: () -> Unit = {}
) {
    val memoryRepo: MemoryRepository = koinInject()
    val scope = rememberCoroutineScope()

    val memoryAction = arguments.getStringContent("action")
    val isMemoryOperation = toolName == ToolNames.MEMORY &&
        memoryAction in listOf(MemoryActions.CREATE, MemoryActions.EDIT)
    val memoryId = (content as? JsonObject)?.get("id")?.jsonPrimitiveOrNull?.intOrNull

    ChatFrostedBottomSheet(
        useFullCrystalSurface = true,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismissRequest,
        content = {
            when {
                // workspace_write_file / workspace_edit_file 即使未执行 (content == null)
                // 也能基于入参预览内容/diff, 先于 null 兜底分支处理
                toolName == ToolNames.WORKSPACE_WRITE_FILE -> WorkspaceFileContentPreview(
                    path = arguments.getStringContent("path"),
                    code = arguments.getStringContent("text"),
                )

                toolName == ToolNames.WORKSPACE_EDIT_FILE -> WorkspaceEditFilePreview(
                    arguments = arguments,
                    toolName = toolName,
                    output = output,
                    memoryRepo = memoryRepo,
                    scope = scope,
                    onDismissRequest = onDismissRequest,
                )

                content == null -> GenericToolPreview(
                    toolName = toolName,
                    arguments = arguments,
                    output = emptyList(),
                    isMemoryOperation = false,
                    memoryId = null,
                    memoryRepo = memoryRepo,
                    scope = scope,
                    onDismissRequest = onDismissRequest
                )

                toolName == ToolNames.SEARCH_WEB -> SearchWebPreview(
                    arguments = arguments,
                    content = content,
                )

                toolName == ToolNames.SCRAPE_WEB -> ScrapeWebPreview(content = content)

                toolName == ToolNames.WORKSPACE_READ_FILE -> WorkspaceFileContentPreview(
                    path = arguments.getStringContent("path"),
                    code = content.getStringContent("text"),
                )

                toolName == ToolNames.WORKSPACE_LIST_FILES -> WorkspaceListFilesPreview(
                    content = content,
                )

                toolName == ToolNames.WORKSPACE_SEARCH_FILES -> WorkspaceSearchFilesPreview(
                    content = content,
                )

                toolName == ToolNames.WORKSPACE_SHELL -> WorkspaceShellPreview(
                    arguments = arguments,
                    content = content,
                )

                else -> GenericToolPreview(
                    toolName = toolName,
                    arguments = arguments,
                    output = output,
                    isMemoryOperation = isMemoryOperation,
                    memoryId = memoryId,
                    memoryRepo = memoryRepo,
                    scope = scope,
                    onDismissRequest = onDismissRequest
                )
            }
        },
    )
}

@Composable
private fun WorkspaceListFilesPreview(content: JsonElement) {
    val path = content.getStringContent("path") ?: "/workspace"
    val entries = content.jsonObjectOrNull?.get("entries")?.jsonArray.orEmpty()
    val truncated = content.jsonObjectOrNull?.get("truncated")?.jsonPrimitiveOrNull?.booleanOrNull == true
    LazyColumn(
        modifier = Modifier
            .fillMaxHeight(0.8f)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Text(
                text = if (truncated) "$path (${entries.size}+ 项)" else "$path (${entries.size} 项)",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(entries) { entry ->
            val obj = entry.jsonObjectOrNull ?: return@items
            val entryPath = obj["path"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
            val isDir = obj["type"]?.jsonPrimitiveOrNull?.contentOrNull == "dir"
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isDir) HugeIcons.Folder01 else HugeIcons.FileView,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = entryPath,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WorkspaceSearchFilesPreview(content: JsonElement) {
    val query = content.getStringContent("query").orEmpty()
    val matches = content.jsonObjectOrNull?.get("matches")?.jsonArray.orEmpty()
    val truncated = content.jsonObjectOrNull?.get("truncated")?.jsonPrimitiveOrNull?.booleanOrNull == true
    LazyColumn(
        modifier = Modifier
            .fillMaxHeight(0.8f)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = if (truncated) "搜索 \"$query\" (${matches.size}+ 处)" else "搜索 \"$query\" (${matches.size} 处)",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(matches) { item ->
            val obj = item.jsonObjectOrNull ?: return@items
            val filePath = obj["path"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
            val lineNum = obj["line"]?.jsonPrimitiveOrNull?.intOrNull ?: 0
            val text = obj["text"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
            ChatToolCardSurface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "$filePath:$lineNum",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchWebPreview(
    arguments: JsonElement,
    content: JsonElement,
) {
    val context = LocalContext.current
    val items = content.jsonObject["items"]?.jsonArray ?: emptyList()
    val answer = content.getStringContent("answer")
    val query = arguments.getStringContent("query") ?: ""

    LazyColumn(
        modifier = Modifier
            .fillMaxHeight(0.8f)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(stringResource(R.string.chat_message_tool_search_prefix, query))
        }

        if (answer != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    MarkdownBlock(
                        content = answer,
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (items.isNotEmpty()) {
            items(items) { item ->
                val url = item.getStringContent("url") ?: return@items
                val title = item.getStringContent("title") ?: return@items
                val text = item.getStringContent("text") ?: return@items

                Card(
                    onClick = { context.openUrl(url) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Favicon(
                            url = url,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(text = title, maxLines = 1)
                            Text(
                                text = text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = url,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }
        } else {
            item {
                HighlightText(
                    code = JsonInstantPretty.encodeToString(content),
                    language = "json",
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun ScrapeWebPreview(content: JsonElement) {
    val urls = content.jsonObject["urls"]?.jsonArray ?: emptyList()

    LazyColumn(
        modifier = Modifier
            .fillMaxHeight(0.8f)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = stringResource(
                    R.string.chat_message_tool_scrape_prefix,
                    urls.joinToString(", ") { it.getStringContent("url") ?: "" }
                )
            )
        }

        items(urls) { url ->
            val urlObject = url.jsonObject
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = urlObject["url"]?.jsonPrimitive?.content ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.fillMaxWidth()
                )
                Card {
                    MarkdownBlock(
                        content = urlObject["content"]?.jsonPrimitive?.content ?: "",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GenericToolPreview(
    toolName: String,
    arguments: JsonElement,
    output: List<UIMessagePart>,
    isMemoryOperation: Boolean,
    memoryId: Int?,
    memoryRepo: MemoryRepository,
    scope: kotlinx.coroutines.CoroutineScope,
    onDismissRequest: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight(0.8f)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.chat_message_tool_call_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )

            if (isMemoryOperation && memoryId != null) {
                IconButton(
                    onClick = {
                        scope.launch {
                            memoryRepo.deleteMemory(memoryId)
                            onDismissRequest()
                        }
                    }
                ) {
                    Icon(
                        imageVector = HugeIcons.Delete01,
                        contentDescription = "Delete memory"
                    )
                }
            }
        }
        FormItem(
            label = {
                Text(stringResource(R.string.chat_message_tool_call_label, toolName))
            }
        ) {
            HighlightCodeBlock(
                code = JsonInstantPretty.encodeToString(arguments),
                language = "json",
                style = TextStyle(fontSize = 10.sp, lineHeight = 12.sp)
            )
        }
        if (output.isNotEmpty()) {
            FormItem(
                label = {
                    Text(stringResource(R.string.chat_message_tool_call_result))
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    output.fastForEach { part ->
                        when (part) {
                            is UIMessagePart.Text -> HighlightCodeBlock(
                                code = runCatching {
                                    JsonInstantPretty.encodeToString(
                                        JsonInstant.parseToJsonElement(part.text)
                                    )
                                }.getOrElse { part.text },
                                language = "json",
                                style = TextStyle(fontSize = 10.sp, lineHeight = 12.sp)
                            )

                            is UIMessagePart.Image -> ZoomableAsyncImage(
                                model = part.url,
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            is UIMessagePart.Audio -> AudioPlayerBubble(url = part.url)

                            else -> {}
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChainOfThoughtScope.AskUserToolStep(
    tool: UIMessagePart.Tool,
    loading: Boolean,
    onToolAnswer: ((toolCallId: String, answer: String) -> Unit)?,
) {
    val isPending = tool.approvalState is ToolApprovalState.Pending
    val isAnswered = tool.approvalState is ToolApprovalState.Answered
    val arguments = tool.inputAsJson()
    val backgroundReason = remember(tool.output, tool.approvalState) {
        val result = tool.output.filterIsInstance<UIMessagePart.Text>().firstOrNull()?.text
            ?.let { runCatching { JsonInstant.parseToJsonElement(it) as? JsonObject }.getOrNull() }
        when {
            result?.get("status") == JsonPrimitive(ASK_USER_BACKGROUND_STATUS) ->
                (result["reason"] as? JsonPrimitive)?.contentOrNull
            (tool.approvalState as? ToolApprovalState.Denied)?.reason == "Proactive mode: requires approval" ->
                "当前后台运行无法显示答题卡。"
            else -> null
        }
    }

    // Parse questions from arguments
    val questions = remember(arguments) {
        runCatching {
            arguments.jsonObject["questions"]?.jsonArray?.map { q ->
                val obj = q.jsonObject
                AskUserQuestion(
                    id = obj["id"]?.jsonPrimitive?.contentOrNull ?: "",
                    question = obj["question"]?.jsonPrimitive?.contentOrNull ?: "",
                    options = obj["options"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                    selectionType = obj["selection_type"]?.jsonPrimitive?.contentOrNull ?: "text"
                )
            } ?: emptyList()
        }.getOrElse { emptyList() }
    }

    // Track answers for text/single questions
    val answers = remember { mutableStateMapOf<String, String>() }
    // Track selected options for multi questions
    val multiAnswers = remember { mutableStateMapOf<String, Set<String>>() }

    var expanded by remember { mutableStateOf(true) }

    ControlledChainOfThoughtStep(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        icon = {
            if (loading) {
                DotLoading(size = 10.dp)
            } else {
                Icon(
                    imageVector = HugeIcons.Tools,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
        },
        label = {
            Text(
                text = tool.toolName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.shimmer(isLoading = loading),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        content = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (backgroundReason != null) {
                    Text(
                        text = backgroundReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                questions.forEach { q ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = q.question,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        if (isPending && onToolAnswer != null) {
                            when (q.selectionType) {
                                "single" -> {
                                    // Single select: chips only, no text input
                                    if (q.options.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            q.options.forEach { option ->
                                                FilterChip(
                                                    selected = answers[q.id] == option,
                                                    onClick = { answers[q.id] = option },
                                                    label = {
                                                        Text(
                                                            text = option,
                                                            style = MaterialTheme.typography.labelSmall,
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                                "multi" -> {
                                    // Multi select: chips only, multiple can be selected
                                    if (q.options.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            q.options.forEach { option ->
                                                val selectedSet = multiAnswers[q.id] ?: emptySet()
                                                FilterChip(
                                                    selected = selectedSet.contains(option),
                                                    onClick = {
                                                        val current = selectedSet.toMutableSet()
                                                        if (current.contains(option)) current.remove(option)
                                                        else current.add(option)
                                                        multiAnswers[q.id] = current
                                                    },
                                                    label = {
                                                        Text(
                                                            text = option,
                                                            style = MaterialTheme.typography.labelSmall,
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    // Text (default): optional option chips + free text input
                                    if (q.options.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            q.options.forEach { option ->
                                                FilterChip(
                                                    selected = answers[q.id] == option,
                                                    onClick = { answers[q.id] = option },
                                                    label = {
                                                        Text(
                                                            text = option,
                                                            style = MaterialTheme.typography.labelSmall,
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }

                                    // Free text input
                                    OutlinedTextField(
                                        value = answers[q.id] ?: "",
                                        onValueChange = { answers[q.id] = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        singleLine = false,
                                        minLines = 1,
                                        maxLines = 3,
                                    )
                                }
                            }
                        } else if (isAnswered) {
                            // Show the user's answer
                            val answeredState = tool.approvalState as ToolApprovalState.Answered
                            val answerJson = runCatching {
                                JsonInstant.parseToJsonElement(answeredState.answer)
                            }.getOrNull()
                            val answerText = answerJson?.jsonObject?.get("answers")
                                ?.jsonObject?.get(q.id)?.jsonPrimitive?.contentOrNull
                                ?: answeredState.answer
                            Text(
                                text = answerText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                // Submit button
                if (isPending && onToolAnswer != null) {
                    FilledTonalButton(
                        onClick = {
                            val answerPayload = buildJsonObject {
                                put("answers", buildJsonObject {
                                    questions.forEach { q ->
                                        when (q.selectionType) {
                                            "multi" -> put(q.id, JsonPrimitive(multiAnswers[q.id]?.joinToString(", ") ?: ""))
                                            else -> put(q.id, JsonPrimitive(answers[q.id] ?: ""))
                                        }
                                    }
                                })
                            }
                            onToolAnswer(tool.toolCallId, answerPayload.toString())
                        },
                        enabled = questions.all { q ->
                            when (q.selectionType) {
                                "multi" -> !multiAnswers[q.id].isNullOrEmpty()
                                else -> !answers[q.id].isNullOrBlank()
                            }
                        },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Icon(
                            imageVector = HugeIcons.Tick01,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.chat_message_tool_submit),
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
            }
        },
    )
}

private data class AskUserQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val selectionType: String = "text", // "text" | "single" | "multi"
)

@Composable
private fun TtsVoiceBar(
    text: String,
    onReplay: () -> Unit
) {
    val ttsState = LocalTTSState.current
    val playbackState by ttsState.playbackState.collectAsState()
    val isSpeaking by ttsState.isSpeaking.collectAsState()
    val tokens = MaterialTheme.chatUiTokens

    val progress = if (playbackState.durationMs > 0) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f)
    } else 0f

    val waveformBars = remember(text) {
        val rnd = java.util.Random(text.hashCode().toLong())
        List(28) { 0.22f + rnd.nextFloat() * 0.78f }
    }

    val activeColor = tokens.accentHighlight
    val inactiveColor = tokens.waveInactive
    var transcriptExpanded by remember(text) { mutableStateOf(false) }

    ChatToolCardSurface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.cardInnerSurface,
        border = BorderStroke(0.5.dp, tokens.hairlineDivider),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable {
                            when (playbackState.status) {
                                PlaybackStatus.Playing -> ttsState.pause()
                                else -> if (isSpeaking) ttsState.resume() else onReplay()
                            }
                        },
                    shape = CircleShape,
                    color = tokens.accentButtonBg,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playbackState.status == PlaybackStatus.Playing) HugeIcons.Pause else HugeIcons.Play,
                            contentDescription = null,
                            tint = tokens.accentButtonFg,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(18.dp)
                ) {
                    val barCount = waveformBars.size
                    val barWidth = 2.dp.toPx()
                    val gap = ((size.width - barWidth * barCount) / (barCount - 1).coerceAtLeast(1)).coerceAtLeast(1f)
                    val playedBarCount = (progress * barCount).toInt()

                    waveformBars.forEachIndexed { index, barRatio ->
                        val barHeight = size.height * barRatio.coerceIn(0.22f, 1f)
                        val x = index * (barWidth + gap)
                        val y = (size.height - barHeight) / 2f
                        drawRoundRect(
                            color = if (index < playedBarCount) activeColor else inactiveColor,
                            topLeft = androidx.compose.ui.geometry.Offset(x, y),
                            size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                    }
                }

                val remainingSec = if (isSpeaking && playbackState.durationMs > 0) {
                    ((playbackState.durationMs - playbackState.positionMs) / 1000).toInt().coerceAtLeast(0)
                } else {
                    (text.length / 5).coerceAtLeast(1)
                }
                Text(
                    text = String.format(java.util.Locale.US, "%d:%02d", remainingSec / 60, remainingSec % 60),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = tokens.subtleAction,
                    textAlign = TextAlign.End
                )
                if (text.isNotBlank()) {
                    VoiceTranscriptToggleButton(
                        expanded = transcriptExpanded,
                        onClick = { transcriptExpanded = !transcriptExpanded },
                    )
                }
            }
            VoiceTranscriptSection(
                transcript = text,
                expanded = transcriptExpanded,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ToolDenyReasonDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }

    ChatFrostedAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.chat_message_tool_deny_dialog_title))
        },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text(stringResource(R.string.chat_message_tool_deny_dialog_hint)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                minLines = 2,
                maxLines = 4
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }) {
                Text(stringResource(R.string.chat_message_tool_deny))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}

// ==================== 工作区 (workspace_*) 工具 UI ====================
// 以下组件服务 workspace_read_file / workspace_write_file / workspace_edit_file /
// workspace_shell 四个走 WorkspaceRepository (rootfs) 的工具, 与上面的 write_files/
// zip_files (ZipFilesTool) 完全独立, 两套并存互不影响。

private const val WORKSPACE_FILE_SUMMARY_MAX_LINES = 10
private const val WORKSPACE_SHELL_SUMMARY_MAX_LINES = 8

/**
 * 从 workspace_edit_file 输出部件的 metadata 读取全文件 diff。
 * workspace_edit_file 执行后会把 unified diff 放在输出 Text part 的
 * metadata["diff"] 里 (见 WorkspaceTools.kt), 不会随工具结果发给 API。
 */
internal fun workspaceEditDiffOf(tool: UIMessagePart.Tool): String? =
    tool.output.firstOrNull()?.metadata?.get("diff")?.jsonPrimitiveOrNull?.contentOrNull

/** 由文件扩展名推断语法高亮语言 */
internal fun languageOf(path: String?): String = when (
    path?.substringAfterLast('.', "")?.lowercase().orEmpty()
) {
    "kt", "kts" -> "kotlin"
    "java" -> "java"
    "js", "mjs", "cjs" -> "javascript"
    "ts" -> "typescript"
    "tsx" -> "tsx"
    "jsx" -> "jsx"
    "py" -> "python"
    "rb" -> "ruby"
    "go" -> "go"
    "rs" -> "rust"
    "c", "h" -> "c"
    "cpp", "cc", "cxx", "hpp", "hxx" -> "cpp"
    "cs" -> "csharp"
    "swift" -> "swift"
    "php" -> "php"
    "sh", "bash", "zsh" -> "bash"
    "json" -> "json"
    "xml" -> "xml"
    "html", "htm" -> "html"
    "css" -> "css"
    "scss" -> "scss"
    "yaml", "yml" -> "yaml"
    "toml" -> "toml"
    "md", "markdown" -> "markdown"
    "sql" -> "sql"
    "gradle" -> "groovy"
    else -> "plaintext"
}

/** 内联摘要: 按扩展名语法高亮展示文件内容首部若干行 */
@Composable
private fun WorkspaceFileContentSummary(text: String, path: String?, loading: Boolean) {
    val preview = remember(text) {
        text.lineSequence().take(WORKSPACE_FILE_SUMMARY_MAX_LINES).joinToString("\n")
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .shimmer(isLoading = loading),
    ) {
        HighlightText(
            code = preview,
            language = languageOf(path),
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = WORKSPACE_FILE_SUMMARY_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** BottomSheet 详情: 文件路径 + 按扩展名语法高亮的完整内容 */
@Composable
private fun WorkspaceFileContentPreview(path: String?, code: String?) {
    Column(
        modifier = Modifier
            .fillMaxHeight(0.8f)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = path ?: stringResource(R.string.tool_ui_file),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        if (code != null) {
            HighlightCodeBlock(
                code = code,
                language = languageOf(path),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** workspace_edit_file 详情: 路径 + 增删统计 + 完整 diff view; 无 diff 时回退到通用预览 */
@Composable
private fun WorkspaceEditFilePreview(
    arguments: JsonElement,
    toolName: String,
    output: List<UIMessagePart>,
    memoryRepo: MemoryRepository,
    scope: kotlinx.coroutines.CoroutineScope,
    onDismissRequest: () -> Unit,
) {
    val diff = output.firstOrNull()?.metadata?.get("diff")?.jsonPrimitiveOrNull?.contentOrNull
    if (diff == null) {
        GenericToolPreview(
            toolName = toolName,
            arguments = arguments,
            output = output,
            isMemoryOperation = false,
            memoryId = null,
            memoryRepo = memoryRepo,
            scope = scope,
            onDismissRequest = onDismissRequest,
        )
        return
    }
    val stats = remember(diff) { parseDiffStats(diff) }
    val path = arguments.getStringContent("path")
    Column(
        modifier = Modifier
            .fillMaxHeight(0.8f)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = path ?: toolName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "+${stats.additions}",
                style = MaterialTheme.typography.labelMedium,
                color = DiffAddedColor,
            )
            Text(
                text = "-${stats.deletions}",
                style = MaterialTheme.typography.labelMedium,
                color = DiffRemovedColor,
            )
        }
        DiffView(
            diff = diff,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** workspace_shell 内联摘要: 退出状态 + stdout/stderr 首部若干行 */
@Composable
private fun WorkspaceShellSummary(
    arguments: JsonElement,
    content: JsonElement?,
    loading: Boolean,
) {
    if (content == null) return
    content.getStringContent("task_id")?.let { task ->
        Text("后台任务 $task", style = MaterialTheme.typography.labelSmall)
        return
    }
    val combined = remember(content) {
        listOf(content.getStringContent("stdout"), content.getStringContent("stderr"))
            .filterNot { it.isNullOrBlank() }
            .joinToString("\n")
            .trim()
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WorkspaceShellExitStatus(content, MaterialTheme.typography.labelSmall)
        if (combined.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .shimmer(isLoading = loading),
            ) {
                Text(
                    text = combined.lineSequence().take(WORKSPACE_SHELL_SUMMARY_MAX_LINES).joinToString("\n"),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = WORKSPACE_SHELL_SUMMARY_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** workspace_shell BottomSheet 详情: 命令 + cwd + stdout/stderr */
@Composable
private fun WorkspaceShellPreview(
    arguments: JsonElement,
    content: JsonElement?,
) {
    if (content == null) return
    val command = arguments.getStringContent("command").orEmpty()
    val cwd = arguments.getStringContent("cwd")
    val stdout = content.getStringContent("stdout").orEmpty()
    val stderr = content.getStringContent("stderr").orEmpty()
    Column(
        modifier = Modifier
            .fillMaxHeight(0.8f)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.tool_ui_shell_default),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (content.getStringContent("task_id") == null) {
                WorkspaceShellExitStatus(content, MaterialTheme.typography.labelMedium)
            }
        }
        HighlightCodeBlock(
            code = if (cwd.isNullOrBlank()) command else "# cwd: $cwd\n$command",
            language = "bash",
            modifier = Modifier.fillMaxWidth(),
        )
        content.getStringContent("task_id")?.let { task ->
            Text("后台任务 $task", style = MaterialTheme.typography.labelMedium)
            content.getStringContent("workspace_id")?.let { workspace ->
                WorkspaceBackgroundDetails(workspace, task)
            }
        }
        if (stdout.isNotEmpty()) {
            Text(text = "stdout", style = MaterialTheme.typography.labelMedium)
            HighlightCodeBlock(
                code = stdout,
                language = "plaintext",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (stderr.isNotEmpty()) {
            Text(
                text = "stderr",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
            HighlightCodeBlock(
                code = stderr,
                language = "plaintext",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Shell 退出状态文本: exit code 为 0 显示绿色, 超时或非零显示错误色 */
@Composable
internal fun WorkspaceBackgroundDetails(workspaceId: String, taskId: String) {
    val repository: WorkspaceRepository = koinInject()
    val scope = rememberCoroutineScope()
    var offset by remember(taskId) { mutableStateOf(0L) }
    var refresh by remember(taskId) { mutableStateOf(0) }
    var stopping by remember(taskId) { mutableStateOf(false) }
    var stopError by remember(taskId) { mutableStateOf<String?>(null) }
    val log by produceState<Result<Pair<ByteArray, Int?>>?>(null, workspaceId, taskId, offset, refresh) {
        value = try {
            Result.success(repository.backgroundOutput(workspaceId, taskId, offset))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    val current = log
    val result = current?.getOrNull()
    Text(when {
        current == null -> "读取任务中…"
        result == null -> current.exceptionOrNull()?.message ?: "任务不可用"
        result.second == null -> "后台运行中"
        else -> "任务已结束 · 退出码 ${result.second}"
    })
    if (result != null && result.first.isNotEmpty()) {
        HighlightCodeBlock(code = result.first.decodeToString(), language = "plaintext", modifier = Modifier.fillMaxWidth())
    }
    stopError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { refresh++ }) { Text("刷新") }
        TextButton(
            enabled = result != null && result.first.size == 16_384,
            onClick = { offset += result?.first?.size ?: 0 },
        ) { Text("下一段") }
        TextButton(
            enabled = result != null && result.second == null && !stopping,
            onClick = {
                stopping = true
                stopError = null
                scope.launch {
                    try {
                        repository.stopBackground(workspaceId, taskId)
                        refresh++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        stopError = e.message ?: "停止任务失败"
                    } finally {
                        stopping = false
                    }
                }
            },
        ) { Text("停止任务") }
    }
}

@Composable
internal fun WorkspaceShellExitStatus(content: JsonElement, style: TextStyle) {
    val exitCode = content.jsonObjectOrNull?.get("exitCode")?.jsonPrimitiveOrNull?.intOrNull
    val timedOut = content.jsonObjectOrNull?.get("timedOut")?.jsonPrimitiveOrNull?.booleanOrNull ?: false
    val ok = !timedOut && exitCode == 0
    Text(
        text = when {
            timedOut -> stringResource(R.string.tool_ui_shell_timeout)
            else -> stringResource(R.string.tool_ui_shell_exit, exitCode?.toString() ?: "?")
        },
        style = style,
        color = if (ok) DiffAddedColor else MaterialTheme.colorScheme.error,
    )
}

private fun parseNeteaseSong(song: JsonObject): NeteaseSong? {
    val id = song["id"]?.jsonPrimitiveOrNull?.contentOrNull?.toLongOrNull() ?: return null
    return NeteaseSong(
        id = id,
        name = song["name"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty(),
        artists = song["artists"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty(),
        album = song["album"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty(),
        coverUrl = song["cover_url"]?.jsonPrimitiveOrNull?.contentOrNull
            ?: song["cover"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty(),
    )
}

private fun NeteaseSong.subtitleText(): String = listOfNotNull(
    artists.takeIf { it.isNotBlank() },
    album.takeIf { it.isNotBlank() },
).joinToString(" · ")

private suspend fun triggerNeteaseSongPlayback(
    context: Context,
    song: NeteaseSong,
    actor: String,
    playbackState: MusicPlaybackState?,
    musicSessionManager: MusicSessionManager?,
    neteaseMusicClient: NeteaseMusicClient,
) {
    if (musicSessionManager != null) {
        val isCurrent = playbackState?.currentSong?.id == song.id
        when {
            isCurrent && (playbackState.playState == PlayState.PLAYING || playbackState.playState == PlayState.BUFFERING) ->
                musicSessionManager.pause()
            isCurrent && playbackState.playState == PlayState.PAUSED ->
                musicSessionManager.resume()
            else ->
                musicSessionManager.playDirect(song, actor = actor)
        }
    } else {
        val audioUrl = neteaseMusicClient.getPlayableUrl(song.id)
        me.rerere.rikkahub.plugin.webview.MusicPlayerService.playUri(
            context,
            audioUrl,
            song.name,
            song.artists,
        )
    }
}

@Composable
private fun NeteaseSongCover(
    coverUrl: String,
    size: Dp,
    cornerRadius: Dp,
) {
    val colorScheme = MaterialTheme.colorScheme
    var loadFailed by remember(coverUrl) { mutableStateOf(false) }
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = Modifier.size(size),
        shape = shape,
        color = colorScheme.tertiaryContainer,
        border = BorderStroke(0.8.dp, colorScheme.outlineVariant.copy(alpha = 0.75f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = HugeIcons.MusicNote03,
                contentDescription = null,
                modifier = Modifier.size(size * 0.44f),
                tint = colorScheme.tertiary,
            )
            if (coverUrl.isNotBlank() && !loadFailed) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onSuccess = { loadFailed = false },
                    onError = { loadFailed = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(shape),
                )
            }
        }
    }
}

@Composable
private fun NeteasePlayActionButton(
    isCurrentPlaying: Boolean,
    isLoading: Boolean,
    isHighlighted: Boolean,
    size: Dp,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val containerColor = if (isHighlighted) colorScheme.primary else colorScheme.secondaryContainer
    val contentColor = if (isHighlighted) colorScheme.onPrimary else colorScheme.primary
    val border = if (isHighlighted) null else BorderStroke(0.8.dp, colorScheme.outlineVariant.copy(alpha = 0.8f))
    Surface(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(enabled = !isLoading, onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        border = border,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(size * 0.46f),
                    color = contentColor,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = if (isCurrentPlaying) HugeIcons.Pause else HugeIcons.Play,
                    contentDescription = if (isCurrentPlaying) "Pause" else "Play",
                    tint = contentColor,
                    modifier = Modifier.size(size * 0.46f),
                )
            }
        }
    }
}

@Composable
private fun NeteasePreparedSongCard(
    song: NeteaseSong,
    playbackState: MusicPlaybackState?,
    isLoading: Boolean,
    errorMessage: String?,
    onPlayClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isCurrentSong = playbackState?.currentSong?.id == song.id
    val playState = if (isCurrentSong) playbackState.playState else null
    val isPlaying = playState == PlayState.PLAYING
    val isBuffering = playState == PlayState.BUFFERING
    val isPaused = playState == PlayState.PAUSED
    val durationMs = if (isCurrentSong) playbackState.durationMs else 0L
    val currentPosMs = if (isCurrentSong) playbackState.currentPositionMs else 0L
    val progress = if (durationMs > 0L) {
        (currentPosMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else {
        null
    }

    ChatFrostedCardSurface(
        useFullCrystalSurface = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NeteaseSongCover(
                    coverUrl = song.coverUrl,
                    size = 48.dp,
                    cornerRadius = 12.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = song.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        val statusLabel = when {
                            isPlaying -> "播放中"
                            isPaused -> "已暂停"
                            isBuffering -> "缓冲中"
                            else -> null
                        }
                        if (statusLabel != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isPlaying) colorScheme.tertiaryContainer else colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPlaying) colorScheme.tertiary else colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    val subtitle = song.subtitleText()
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                NeteasePlayActionButton(
                    isCurrentPlaying = isPlaying,
                    isLoading = isLoading || isBuffering,
                    isHighlighted = true,
                    size = 38.dp,
                    onClick = onPlayClick,
                )
            }
            if (progress != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colorScheme.onSurface.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(colorScheme.primary),
                    )
                }
            }
            errorMessage?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun NeteaseCandidatesCard(
    candidates: List<NeteaseSong>,
    playbackState: MusicPlaybackState?,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectSong: (NeteaseSong) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    ChatFrostedCardSurface(
        useFullCrystalSurface = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "找到多个版本，点击播放",
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.onSurface,
            )
            candidates.forEachIndexed { index, candidateSong ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                }
                val isCurrentSong = playbackState?.currentSong?.id == candidateSong.id
                val playState = if (isCurrentSong) playbackState.playState else null
                val isPlaying = playState == PlayState.PLAYING
                val isBuffering = playState == PlayState.BUFFERING
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isLoading) { onSelectSong(candidateSong) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NeteaseSongCover(
                        coverUrl = candidateSong.coverUrl,
                        size = 38.dp,
                        cornerRadius = 8.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = candidateSong.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = candidateSong.subtitleText()
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    NeteasePlayActionButton(
                        isCurrentPlaying = isPlaying,
                        isLoading = isLoading || (isCurrentSong && isBuffering),
                        isHighlighted = isCurrentSong && (isPlaying || isBuffering),
                        size = 32.dp,
                        onClick = { onSelectSong(candidateSong) },
                    )
                }
            }
            errorMessage?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.error,
                )
            }
        }
    }
}
