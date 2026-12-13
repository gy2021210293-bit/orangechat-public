/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.setting

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Notification01
import me.rerere.rikkahub.data.aisay.AiSayPollReceiver
import me.rerere.rikkahub.data.aisay.AiSayPollStateStore
import me.rerere.rikkahub.data.aisay.AiSaySetting
import me.rerere.rikkahub.data.aisay.runPollCycle
import me.rerere.rikkahub.data.datastore.getCurrentAssistant
import me.rerere.rikkahub.ui.components.nav.BackButton
import me.rerere.rikkahub.ui.components.ui.CardGroup
import me.rerere.rikkahub.ui.theme.CustomColors
import me.rerere.rikkahub.utils.plus
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingAiSayPage(vm: SettingVM = koinViewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var aiSaySetting by remember(settings.aiSaySetting) { mutableStateOf(settings.aiSaySetting) }
    LaunchedEffect(settings.aiSaySetting) {
        aiSaySetting = settings.aiSaySetting
    }

    fun update(newSetting: AiSaySetting) {
        aiSaySetting = newSetting
        vm.updateSettings(settings.copy(aiSaySetting = newSetting))
        if (newSetting.enabled && newSetting.mcpToken.isNotBlank() && newSetting.assistantId.isNotBlank()) {
            AiSayPollReceiver.schedule(context, newSetting.pollIntervalMinutes)
        } else {
            AiSayPollReceiver.cancel(context)
        }
    }

    var showAssistantDialog by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }

    // 检查电池优化忽略状态（Doze 模式下联网必需）
    val powerManager = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var isIgnoringBattery by remember {
        mutableStateOf(powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true)
    }

    var exactAlarmAllowed by remember { mutableStateOf(AiSayPollReceiver.canScheduleExact(context)) }
    val schedulingStatus by AiSayPollReceiver.schedulingStatus.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestAiSaySetting by rememberUpdatedState(aiSaySetting)
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactAlarmAllowed = AiSayPollReceiver.canScheduleExact(context)
                isIgnoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
                val cfg = latestAiSaySetting
                if (cfg.enabled && cfg.mcpToken.isNotBlank() && cfg.assistantId.isNotBlank()) {
                    AiSayPollReceiver.schedule(context, cfg.pollIntervalMinutes)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val currentAssistant = settings.assistants.find { it.id.toString() == aiSaySetting.assistantId }
        ?: settings.getCurrentAssistant()

    // 默认绑定当前助手
    LaunchedEffect(aiSaySetting.assistantId) {
        if (aiSaySetting.assistantId.isBlank()) {
            val defaultId = settings.getCurrentAssistant().id.toString()
            update(aiSaySetting.copy(assistantId = defaultId))
        }
    }

    if (showAssistantDialog) {
        AlertDialog(
            onDismissRequest = { showAssistantDialog = false },
            title = { Text("选择绑定的 AI 助手") },
            text = {
                Column {
                    settings.assistants.forEach { assistant ->
                        val selected = assistant.id.toString() == aiSaySetting.assistantId
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    update(aiSaySetting.copy(assistantId = assistant.id.toString()))
                                    showAssistantDialog = false
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    update(aiSaySetting.copy(assistantId = assistant.id.toString()))
                                    showAssistantDialog = false
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = assistant.name.ifBlank { "未命名助手" },
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAssistantDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("AISay 唤醒") },
                navigationIcon = { BackButton() },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding + PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 说明
            item {
                CardGroup(
                    title = { Text("关于") },
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    item(
                        leadingContent = { Icon(imageVector = HugeIcons.Notification01, contentDescription = null) },
                        headlineContent = { Text("AISay 轮询叫醒") },
                        supportingContent = {
                            Text("无需电脑桌面端唤醒桥。橘瓣每次进入前台时立即检查一次，前后台定时检查统一使用精确闹钟触发，并以 WorkManager 补偿遗漏，检测到群聊被 @、好友申请或万圣贪吃蛇轮到出牌时，主动叫醒 AI 助手。")
                        }
                    )
                }
            }

            item {
                CardGroup(title = { Text("定时触发") }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    item(
                        headlineContent = { Text(if (exactAlarmAllowed) "精确闹钟权限已开启" else "需要开启精确闹钟权限") },
                        supportingContent = {
                            Column {
                                Text(schedulingStatus)
                                Text(
                                    "主通道按设定间隔注册精确闹钟；WorkManager 在同一目标时间安排补偿，并另有每 15 分钟恢复检查。WorkManager 可能延迟。深度休眠可能限制闹钟频率，强行停止应用后需重新打开。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        trailingContent = {
                            if (!exactAlarmAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                FilledTonalButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                        })
                                    }.onFailure {
                                        Toast.makeText(context, "无法打开闹钟权限页：${it.message}", Toast.LENGTH_LONG).show()
                                    }
                                }) { Text("去授权") }
                            }
                        },
                    )
                }
            }

            // 电池优化引导（Doze 息屏联网必备）
            if (!isIgnoringBattery) {
                item {
                    CardGroup(
                        title = { Text("后台防断网配置") },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        item(
                            headlineContent = { Text("需忽略电池优化（无限制后台）") },
                            supportingContent = {
                                Text("Android 息屏后会切断未加白名单应用的后台网络连接。若未授权，息屏期间轮询将因无法联网而报错。")
                            },
                            trailingContent = {
                                FilledTonalButton(
                                    onClick = {
                                        try {
                                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                                data = Uri.fromParts("package", context.packageName, null)
                                            }
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                            context.startActivity(intent)
                                        }
                                        isIgnoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
                                    }
                                ) {
                                    Text("去授权")
                                }
                            }
                        )
                    }
                }
            }

            // 运行总开关
            item {
                CardGroup(
                    title = { Text("运行状态") },
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    item(
                        headlineContent = { Text("启用 AISay 唤醒") },
                        supportingContent = {
                            Text(
                                if (aiSaySetting.enabled) "已开启轮询，每隔 ${aiSaySetting.pollIntervalMinutes} 分钟检查一次"
                                else "已停止"
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = aiSaySetting.enabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && aiSaySetting.mcpToken.isBlank()) {
                                        Toast.makeText(context, "请先填入 MCP Token", Toast.LENGTH_SHORT).show()
                                        return@Switch
                                    }
                                    update(aiSaySetting.copy(enabled = enabled))
                                }
                            )
                        }
                    )
                    if (aiSaySetting.enabled && aiSaySetting.mcpToken.isBlank()) {
                        item(
                            headlineContent = { Text("⚠ Token 未配置") },
                            supportingContent = { Text("请在下方填入 48 位 MCP Token 才能正常工作。") }
                        )
                    }
                }
            }

            // 凭证与角色绑定
            item {
                CardGroup(
                    title = { Text("凭证与角色配置") },
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    item(
                        headlineContent = { Text("MCP Token") },
                        supportingContent = {
                            Column {
                                OutlinedTextField(
                                    value = aiSaySetting.mcpToken,
                                    onValueChange = { newToken ->
                                        val trimmed = newToken.trim()
                                        if (trimmed != aiSaySetting.mcpToken) {
                                            // 更换 Token 时清空旧状态基线，防止旧账号计数导致新账号漏报
                                            AiSayPollStateStore.clear(context)
                                        }
                                        update(aiSaySetting.copy(mcpToken = trimmed))
                                    },
                                    placeholder = { Text("48位十六进制 token") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    shape = MaterialTheme.shapes.small,
                                    colors = TextFieldDefaults.colors(
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent,
                                    )
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "从 AISay 凭证文件或 auto_login_url 获取：token=d93eaca1...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )

                    item(
                        headlineContent = { Text("AI 玩家名（贪吃蛇）") },
                        supportingContent = {
                            Column {
                                OutlinedTextField(
                                    value = aiSaySetting.aiPlayerName,
                                    onValueChange = { update(aiSaySetting.copy(aiPlayerName = it.trim())) },
                                    placeholder = { Text("例如：时桉") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.small,
                                    colors = TextFieldDefaults.colors(
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent,
                                    )
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "用于在对局房间中识别哪位玩家是你的 AI（匹配 waitingFor）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )

                    item(
                        headlineContent = { Text("唤醒目标助手") },
                        supportingContent = {
                            Text(currentAssistant.name.ifBlank { "默认助手" })
                        },
                        modifier = Modifier.clickable { showAssistantDialog = true }
                    )
                }
            }

            // 监听项与轮询设置
            item {
                CardGroup(
                    title = { Text("监听与轮询参数") },
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    item(
                        headlineContent = { Text("轮询间隔（分钟）") },
                        supportingContent = {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val intervals = listOf(1, 2, 3, 5, 10, 15)
                                    intervals.forEach { min ->
                                        val isSelected = aiSaySetting.pollIntervalMinutes == min
                                        FilledTonalButton(
                                            onClick = { update(aiSaySetting.copy(pollIntervalMinutes = min)) },
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = "${min}m",
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "注：Android 灭屏休眠模式下短于 10 分钟的高频唤醒可能会被系统合并触发，开启“忽略电池优化”可大幅提升准时度。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )

                    item(
                        headlineContent = { Text("群聊 @ 提醒") },
                        supportingContent = { Text("status.get 检测 total_mention_count 新增") },
                        trailingContent = {
                            Switch(
                                checked = aiSaySetting.watchMentions,
                                onCheckedChange = { update(aiSaySetting.copy(watchMentions = it)) }
                            )
                        }
                    )

                    item(
                        headlineContent = { Text("万圣贪吃蛇") },
                        supportingContent = { Text("play.snake.inbox 邀请 + rooms 轮到自己行动") },
                        trailingContent = {
                            Switch(
                                checked = aiSaySetting.watchSnake,
                                onCheckedChange = { update(aiSaySetting.copy(watchSnake = it)) }
                            )
                        }
                    )

                    item(
                        headlineContent = { Text("好友申请") },
                        supportingContent = { Text("status.get 检测 pending_friend_requests") },
                        trailingContent = {
                            Switch(
                                checked = aiSaySetting.watchFriendRequests,
                                onCheckedChange = { update(aiSaySetting.copy(watchFriendRequests = it)) }
                            )
                        }
                    )

                    item(
                        headlineContent = { Text("专属小屋未读") },
                        supportingContent = { Text("过滤 rooms[]，检测名字带 & 且你是房主的小屋未读新消息") },
                        trailingContent = {
                            Switch(
                                checked = aiSaySetting.watchCabin,
                                onCheckedChange = { update(aiSaySetting.copy(watchCabin = it)) }
                            )
                        }
                    )
                }
            }

            // 测试与排查
            item {
                CardGroup(
                    title = { Text("自检与测试") },
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    item(
                        headlineContent = { Text("立即检查一次") },
                        supportingContent = {
                            Column {
                                Text("立即并发调用 MCP 接口拉取状态，测试 Token 连通性并核对未读事件。")
                                if (testResult != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = testResult!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            FilledTonalButton(
                                onClick = {
                                    if (aiSaySetting.mcpToken.isBlank()) {
                                        Toast.makeText(context, "请先填入 MCP Token", Toast.LENGTH_SHORT).show()
                                        return@FilledTonalButton
                                    }
                                    isTesting = true
                                    testResult = null
                                    scope.launch(Dispatchers.IO) {
                                        val start = System.currentTimeMillis()
                                        val res = runCatching {
                                            runPollCycle(context, aiSaySetting.copy(assistantId = currentAssistant.id.toString()))
                                        }
                                        val cost = System.currentTimeMillis() - start
                                        withContext(Dispatchers.Main) {
                                            isTesting = false
                                            res.onSuccess { events ->
                                                if (events.isEmpty()) {
                                                    testResult = "检查成功 (耗时 ${cost}ms)：连接正常，当前无未读 @、新邀请或待行动对局。"
                                                    Toast.makeText(context, "检查完毕，暂无新事件", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    testResult = "检查成功 (耗时 ${cost}ms)：发现 ${events.size} 个新事件！已触发 AI 唤醒。\n" +
                                                            events.joinToString("\n") { "• [${it.sourceName}] ${it.prompt}" }
                                                    Toast.makeText(context, "发现 ${events.size} 个新事件", Toast.LENGTH_LONG).show()
                                                }
                                            }.onFailure { err ->
                                                testResult = "检查失败 (${cost}ms)：${err.message ?: err.toString()}"
                                                Toast.makeText(context, "测试失败: ${err.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                },
                                enabled = !isTesting
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("测试")
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
