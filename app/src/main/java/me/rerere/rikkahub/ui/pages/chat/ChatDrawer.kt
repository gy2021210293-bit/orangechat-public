/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.chat

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateListOf
import me.rerere.rikkahub.plugin.webview.PluginWebViewPool
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.AlarmClock
import me.rerere.hugeicons.stroke.Brain02
import me.rerere.hugeicons.stroke.ChartColumn
import me.rerere.hugeicons.stroke.CheckList
import me.rerere.hugeicons.stroke.Image02
import me.rerere.hugeicons.stroke.InLove
import me.rerere.hugeicons.stroke.LookTop
import me.rerere.hugeicons.stroke.McpServer
import me.rerere.hugeicons.stroke.MessageMultiple01
import me.rerere.hugeicons.stroke.PencilEdit01
import me.rerere.hugeicons.stroke.Pulse01
import me.rerere.hugeicons.stroke.MusicNote03
import me.rerere.hugeicons.stroke.Radio01
import me.rerere.hugeicons.stroke.AudioWave01
import me.rerere.hugeicons.stroke.Rocket01
import me.rerere.hugeicons.stroke.Robot01
import me.rerere.hugeicons.stroke.SpoonAndFork
import me.rerere.hugeicons.stroke.ServerStack01
import me.rerere.hugeicons.stroke.Settings03
import me.rerere.hugeicons.stroke.Zap
import me.rerere.hugeicons.stroke.Earth
import me.rerere.hugeicons.stroke.Search01
import me.rerere.rikkahub.R
import me.rerere.rikkahub.Screen
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.memory.v1.MemoryConstants
import me.rerere.rikkahub.data.repository.ConversationRepository
import me.rerere.rikkahub.plugin.manager.PluginManager
import me.rerere.rikkahub.plugin.model.PluginQuickEntry
import me.rerere.rikkahub.plugin.model.PluginQuickEntryTarget
import me.rerere.rikkahub.plugin.model.toQuickEntryOrNull
import me.rerere.rikkahub.ui.components.ai.AssistantPicker
import me.rerere.rikkahub.ui.components.ui.BackupReminderCard
import me.rerere.rikkahub.ui.components.ui.Greeting
import me.rerere.rikkahub.ui.components.ui.Tooltip
import me.rerere.rikkahub.ui.components.ui.UIAvatar
import me.rerere.rikkahub.ui.components.ui.UpdateCard
import me.rerere.rikkahub.ui.context.Navigator
import me.rerere.rikkahub.ui.hooks.EditStateContent
import me.rerere.rikkahub.ui.hooks.readBooleanPreference
import me.rerere.rikkahub.ui.hooks.rememberIsPlayStoreVersion
import me.rerere.rikkahub.ui.hooks.useEditState
import me.rerere.rikkahub.ui.modifier.onClick
import me.rerere.rikkahub.utils.navigateToChatPage
import me.rerere.rikkahub.utils.toDp
import org.koin.compose.koinInject
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import kotlin.uuid.Uuid
import me.rerere.rikkahub.ui.theme.ChatFrostedAlertDialog
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.components.ui.crystalGlassInnerLight
import me.rerere.rikkahub.ui.components.ui.crystalGlassOuterRim
import me.rerere.rikkahub.ui.components.ui.crystalGlassSheen
import me.rerere.rikkahub.ui.theme.chatUiTokens

@Composable
fun ChatDrawerContent(
    navController: Navigator,
    vm: ChatVM,
    settings: Settings,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val isPlayStore = rememberIsPlayStoreVersion()
    val repo = koinInject<ConversationRepository>()
    val conversation by vm.conversation.collectAsStateWithLifecycle()

    // 昵称编辑状态
    val nicknameEditState = useEditState<String> { newNickname ->
        vm.updateSettings(
            settings.copy(
                displaySetting = settings.displaySetting.copy(
                    userNickname = newNickname
                )
            )
        )
    }

    val chatTokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val crystal = !LocalDarkMode.current
    val drawerShape = DrawerDefaults.shape
    val shadowTint = lerp(colors.onSurface, colors.primary, 0.22f)
    ModalDrawerSheet(
        modifier = Modifier.width(300.dp)
            .then(if (crystal) Modifier.crystalGlassOuterRim(drawerShape, shadowTint) else Modifier),
        drawerShape = drawerShape,
        drawerContainerColor = colors.surface.copy(alpha = 1f),
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 侧边栏背景图（最底层）
            val drawerBgPath = settings.displaySetting.drawerBackgroundPath
            if (drawerBgPath.isNotEmpty()) {
                val bgFile = java.io.File(drawerBgPath)
                if (bgFile.exists()) {
                    val bgBitmap = remember(drawerBgPath) {
                        BitmapFactory.decodeFile(drawerBgPath)
                    }
                    if (bgBitmap != null) {
                        Image(
                            bitmap = bgBitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.22f),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }

            if (crystal) {
                Box(
                    Modifier.matchParentSize()
                        .crystalGlassSheen()
                        .crystalGlassInnerLight(colors.primary, shadowTint),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .windowInsetsPadding(DrawerDefaults.windowInsets)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (settings.displaySetting.showUpdates && !isPlayStore) {
                    UpdateCard(vm)
                }

                BackupReminderCard(
                    settings = settings,
                    onClick = { navController.navigate(Screen.Backup) },
                )

                // 用户头像和昵称自定义区域
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    UIAvatar(
                        name = settings.displaySetting.userNickname.ifBlank { stringResource(R.string.user_default_name) },
                        value = settings.displaySetting.userAvatar,
                        onUpdate = { newAvatar ->
                            vm.updateSettings(
                                settings.copy(
                                    displaySetting = settings.displaySetting.copy(
                                        userAvatar = newAvatar
                                    )
                                )
                            )
                        },
                        modifier = Modifier.size(50.dp),
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = settings.displaySetting.userNickname.ifBlank { stringResource(R.string.user_default_name) },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    nicknameEditState.open(settings.displaySetting.userNickname)
                                }
                            )

                            Icon(
                                imageVector = HugeIcons.PencilEdit01,
                                contentDescription = "Edit",
                                modifier = Modifier
                                    .onClick {
                                        nicknameEditState.open(settings.displaySetting.userNickname)
                                    }
                                    .size(LocalTextStyle.current.fontSize.toDp())
                            )
                        }
                        Greeting(
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                DrawerAppGrid(
                    navController = navController,
                    settings = settings,
                    conversationId = conversation.id.toString(),
                    vm = vm,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .alpha(settings.displaySetting.drawerItemAlpha),
                )

                // 助手选择器
                AssistantPicker(
                    settings = settings,
                    onUpdateSettings = {
                        vm.updateSettings(it)
                        scope.launch {
                            val id = if (context.readBooleanPreference("create_new_conversation_on_start", true)) {
                                Uuid.random()
                            } else {
                                repo.getConversationsOfAssistant(it.assistantId)
                                    .first()
                                    .firstOrNull()
                                    ?.id ?: Uuid.random()
                            }
                            navigateToChatPage(navigator = navController, chatId = id)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    onClickSetting = {
                        val currentAssistantId = settings.assistantId
                        navController.navigate(Screen.AssistantDetail(id = currentAssistantId.toString()))
                    }
                )

                Row(
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .alpha(settings.displaySetting.drawerItemAlpha),
                ) {
                    DrawerAction(
                        icon = {
                            Icon(
                                imageVector = HugeIcons.LookTop,
                                contentDescription = stringResource(R.string.assistant_page_title)
                            )
                        },
                        label = {
                            Text(stringResource(R.string.assistant_page_title))
                        },
                        onClick = {
                            navController.navigate(Screen.Assistant)
                        },
                    )

                    DrawerAction(
                        icon = {
                            Icon(
                                imageVector = HugeIcons.MessageMultiple01,
                                contentDescription = stringResource(R.string.history_page_title)
                            )
                        },
                        label = {
                            Text(stringResource(R.string.history_page_title))
                        },
                        onClick = {
                            navController.navigate(Screen.History)
                        },
                    )

                    DrawerAction(
                        icon = {
                            Icon(
                                imageVector = HugeIcons.Image02,
                                contentDescription = stringResource(R.string.chat_page_menu_image_generation)
                            )
                        },
                        label = {
                            Text(stringResource(R.string.chat_page_menu_image_generation))
                        },
                        onClick = {
                            navController.navigate(Screen.ImageGen)
                        },
                    )

                    DrawerAction(
                        icon = {
                            Icon(
                                imageVector = HugeIcons.ChartColumn,
                                contentDescription = stringResource(R.string.stats_page_title)
                            )
                        },
                        label = {
                            Text(stringResource(R.string.stats_page_title))
                        },
                        onClick = {
                            navController.navigate(Screen.Stats)
                        },
                    )

                    DrawerAction(
                        icon = {
                            Icon(
                                imageVector = HugeIcons.Settings03,
                                contentDescription = stringResource(R.string.settings),
                            )
                        },
                        label = { Text(stringResource(R.string.settings)) },
                        onClick = {
                            navController.navigate(Screen.Setting)
                        },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(0.75.dp)
                    .background(chatTokens.glassBorderBrush),
            )
        }
    }

    // 昵称编辑对话框
    nicknameEditState.EditStateContent { nickname, onUpdate ->
        ChatFrostedAlertDialog(
            onDismissRequest = {
                nicknameEditState.dismiss()
            },
            title = {
                Text(stringResource(R.string.chat_page_edit_nickname))
            },
            text = {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = onUpdate,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.chat_page_nickname_placeholder)) }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        nicknameEditState.confirm()
                    }
                ) {
                    Text(stringResource(R.string.chat_page_save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        nicknameEditState.dismiss()
                    }
                ) {
                    Text(stringResource(R.string.chat_page_cancel))
                }
            }
        )
    }
}

@Composable
private fun DrawerAppGrid(
    navController: Navigator,
    settings: Settings,
    conversationId: String? = null,
    vm: ChatVM,
    modifier: Modifier = Modifier,
) {
    val pluginManager: PluginManager = koinInject()
    val settingsStore: SettingsStore = koinInject()
    val scope = rememberCoroutineScope()
    val plugins by pluginManager.plugins.collectAsStateWithLifecycle()
    val entries = remember(plugins) {
        plugins.mapNotNull { it.toQuickEntryOrNull() }
            .sortedBy { it.pluginName.lowercase() }
    }

    val context = LocalContext.current
    LaunchedEffect(entries) {
        if (entries.any { it.target is PluginQuickEntryTarget.WebView }) {
            PluginWebViewPool.ensurePreheated(context)
        }
    }

    val defaultItems = remember(entries) {
        entries.map { DrawerGridEntry("plugin_${it.pluginId}", it) } +
            DRAWER_SYSTEM_KEYS.map { DrawerGridEntry(it) }
    }
    val gridItems = remember(defaultItems, settings.displaySetting.drawerEntryOrder) {
        val byKey = defaultItems.associateBy { it.key }
        val saved = settings.displaySetting.drawerEntryOrder.mapNotNull(byKey::get).distinctBy { it.key }
        val savedKeys = saved.mapTo(mutableSetOf()) { it.key }
        mutableStateListOf<DrawerGridEntry>().apply {
            addAll(saved)
            addAll(defaultItems.filter { it.key !in savedKeys })
        }
    }
    val gridState = rememberLazyGridState()
    val reorderableState = rememberReorderableLazyGridState(gridState) { from, to ->
        if (from.index in gridItems.indices && to.index in gridItems.indices) {
            gridItems.add(to.index, gridItems.removeAt(from.index))
        }
    }
    val saveOrder: () -> Unit = {
        val order = gridItems.map { it.key }
        scope.launch {
            settingsStore.update { current ->
                current.copy(displaySetting = current.displaySetting.copy(drawerEntryOrder = order))
            }
        }
        Unit
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val topFadePx = 10.dp.toPx()
                val bottomFadePx = 12.dp.toPx()
                val height = size.height
                val fadeBrush = if (height > topFadePx + bottomFadePx && height > 0f) {
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        (topFadePx / height) to Color.Black,
                        ((height - bottomFadePx) / height) to Color.Black,
                        1f to Color.Transparent,
                    )
                } else {
                    null
                }
                onDrawWithContent {
                    drawContent()
                    if (fadeBrush != null) {
                        drawRect(brush = fadeBrush, blendMode = BlendMode.DstIn)
                    }
                }
            },
        state = gridState,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 8.dp),
    ) {
        items(
            items = gridItems,
            key = DrawerGridEntry::key,
        ) { item ->
            ReorderableItem(reorderableState, key = item.key) { isDragging ->
                val dragModifier = Modifier
                    .scale(if (isDragging) 1.08f else 1f)
                    .longPressDraggableHandle(onDragStopped = saveOrder)
                val entry = item.plugin
                if (entry != null) {
                    DrawerPluginGridItem(
                        entry = entry,
                        modifier = dragModifier,
                        onClick = { navigateToPluginQuickEntry(navController, entry, conversationId) },
                    )
                } else if (item.key == "sys_journal") {
                    DrawerSystemGridItem(
                        label = "台历",
                        modifier = dragModifier,
                        onClick = {
                            conversationId?.let { navController.navigate(Screen.DeskCalendar(it)) }
                        },
                        iconContent = { DynamicDeskCalendarIcon() },
                    )
                } else {
                    val (icon, label, onClick) = when (item.key) {
                        "sys_stackchan" -> Triple(HugeIcons.Robot01, "桌面机器人") {
                            navController.navigate(Screen.SettingStackChan(settings.assistantId.toString()))
                        }
                        "sys_health" -> Triple(HugeIcons.Pulse01, "健康数据") { navController.navigate(Screen.Health) }
                        "sys_desire" -> Triple(HugeIcons.AlarmClock, "主动唤醒") {
                            navController.navigate(Screen.AssistantDesire(settings.assistantId.toString()))
                        }
                        "sys_affective" -> Triple(HugeIcons.InLove, "陪伴哨兵") {
                            navController.navigate(Screen.AssistantAffective(settings.assistantId.toString()))
                        }
                        "sys_memory" -> Triple(HugeIcons.Brain02, "长期记忆") {
                            navController.navigate(Screen.LocalMemoryManager(
                                ownerType = MemoryConstants.OWNER_TYPE_ASSISTANT,
                                ownerId = settings.assistantId.toString(),
                            ))
                        }
                        "sys_diet" -> Triple(HugeIcons.SpoonAndFork, "食记") {
                            conversationId?.let { navController.navigate(Screen.Diet(it)) }
                            Unit
                        }
                        "sys_checkin" -> Triple(HugeIcons.CheckList, "朝暮笺") {
                            navController.navigate(Screen.DailyCheckin(conversationId))
                        }
                        "sys_miniapp" -> Triple(HugeIcons.Rocket01, "Mini Apps") {
                            navController.navigate(Screen.MiniAppManager)
                        }
                        "sys_mcp" -> Triple(HugeIcons.McpServer, "MCP") {
                            navController.navigate(Screen.SettingMcp)
                        }
                        "sys_workflows" -> Triple(HugeIcons.Zap, "工作流") {
                            navController.navigate(Screen.Workflows)
                        }
                        "sys_workspaces" -> Triple(HugeIcons.ServerStack01, "工作区") {
                            navController.navigate(Screen.Workspaces)
                        }
                        "sys_radio" -> Triple(HugeIcons.Radio01, "AI 电台") {
                            conversationId?.let { navController.navigate(Screen.Studio(true, it)) }
                            Unit
                        }
                        "sys_melody" -> Triple(HugeIcons.AudioWave01, "灵动乐坊") {
                            conversationId?.let { navController.navigate(Screen.Studio(false, it)) }
                            Unit
                        }
                        "sys_music" -> Triple(HugeIcons.MusicNote03, "一起听歌") {
                            navController.navigate(Screen.Music)
                        }
                        "sys_insight" -> Triple(HugeIcons.Search01, "见闻池") {
                            navController.navigate(Screen.InsightPool(settings.assistantId.toString()))
                        }
                        "sys_together_browse" -> Triple(HugeIcons.Earth, "一起刷") {
                            conversationId?.let { navController.navigate(Screen.TogetherBrowse(it)) }
                            Unit
                        }
                        else -> error("Unknown drawer entry: ${item.key}")
                    }
                    DrawerSystemGridItem(icon, label, modifier = dragModifier, onClick = onClick)
                }
            }
        }
    }
}

private data class DrawerGridEntry(val key: String, val plugin: PluginQuickEntry? = null)

private val DRAWER_SYSTEM_KEYS = listOf(
    "sys_stackchan", "sys_health", "sys_desire", "sys_affective", "sys_memory", "sys_journal", "sys_diet", "sys_checkin",
    "sys_miniapp", "sys_mcp", "sys_workflows", "sys_workspaces", "sys_music", "sys_radio", "sys_melody", "sys_insight", "sys_together_browse",
)

@Composable
private fun DrawerPluginGridItem(
    entry: PluginQuickEntry,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .then(modifier)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .fillMaxWidth()
            .alpha(if (entry.isEnabled) 1f else 0.5f),
    ) {
        val hostIcon = when (entry.pluginId) {
            else -> null
        }
        val isUrl = entry.icon.startsWith("http://") || entry.icon.startsWith("https://")
        DrawerGridIconTile {
            if (hostIcon != null) {
                Icon(
                    imageVector = hostIcon,
                    contentDescription = entry.pluginName,
                    modifier = Modifier.fillMaxSize().padding(11.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            } else if (isUrl) {
                AsyncImage(
                    model = entry.icon,
                    contentDescription = entry.pluginName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = entry.icon.ifBlank { "🧩" },
                        fontSize = 22.sp,
                    )
                }
            }
        }
        Text(
            text = entry.pluginName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DrawerSystemGridItem(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    DrawerSystemGridItem(
        label = label,
        modifier = modifier,
        onClick = onClick,
        iconContent = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        },
    )
}

@Composable
private fun DrawerSystemGridItem(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    iconContent: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .then(modifier)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .fillMaxWidth(),
    ) {
        DrawerGridIconTile {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                iconContent()
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DynamicDeskCalendarIcon() {
    val tint = MaterialTheme.colorScheme.onSurface
    val dayOfMonth = java.time.LocalDate.now().dayOfMonth.toString()
    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 1.6.dp.toPx()
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            val left = 3.dp.toPx()
            val top = 4.2.dp.toPx()
            val width = 18.dp.toPx()
            val height = 17.3.dp.toPx()
            val corner = 4.5.dp.toPx()

            drawLine(
                color = tint,
                start = Offset(8.dp.toPx(), 2.4.dp.toPx()),
                end = Offset(8.dp.toPx(), 5.8.dp.toPx()),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(16.dp.toPx(), 2.4.dp.toPx()),
                end = Offset(16.dp.toPx(), 5.8.dp.toPx()),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(corner, corner),
                style = stroke,
            )
            drawLine(
                color = tint,
                start = Offset(3.4.dp.toPx(), 9.2.dp.toPx()),
                end = Offset(20.6.dp.toPx(), 9.2.dp.toPx()),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        Text(
            text = dayOfMonth,
            fontSize = 9.5.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(top = 5.5.dp),
        )
    }
}

private fun navigateToPluginQuickEntry(
    navController: Navigator,
    entry: PluginQuickEntry,
    conversationId: String? = null,
) {
    when (val target = entry.target) {
        PluginQuickEntryTarget.DeclarativeUi -> {
            navController.navigate(Screen.PluginDeclarativeUI(entry.pluginId))
        }

        is PluginQuickEntryTarget.WebView -> {
            navController.navigate(Screen.PluginWebView(entry.pluginId, target.entryPath, conversationId))
        }

        PluginQuickEntryTarget.MemoryBank -> {
            navController.navigate(Screen.MemoryBank)
        }
    }
}

@Composable
private fun DrawerGridIconTile(
    content: @Composable () -> Unit,
) {
    val chatTokens = MaterialTheme.chatUiTokens
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.36f),
        border = BorderStroke(0.75.dp, chatTokens.glassBorderBrush),
        modifier = Modifier.size(48.dp),
        content = content,
    )
}

@Composable
private fun DrawerAction(
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
    label: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val chatTokens = MaterialTheme.chatUiTokens
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = MaterialTheme.colorScheme.primaryContainer.copy(
            alpha = if (LocalDarkMode.current) 0.40f else 0.56f,
        ),
        border = BorderStroke(0.75.dp, chatTokens.glassBorderBrush),
        shape = CircleShape,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Tooltip(
            tooltip = {
                label()
            }
        ) {
            Box(
                modifier = Modifier
                    .padding(10.dp)
                    .size(20.dp),
            ) {
                icon()
            }
        }
    }
}
