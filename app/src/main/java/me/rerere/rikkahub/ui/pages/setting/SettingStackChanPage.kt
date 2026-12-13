/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.setting

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.AlertCircle
import me.rerere.hugeicons.stroke.ArrowRight01
import me.rerere.hugeicons.stroke.CheckmarkCircle02
import me.rerere.hugeicons.stroke.Clock02
import me.rerere.hugeicons.stroke.Eye
import me.rerere.hugeicons.stroke.Robot01
import me.rerere.hugeicons.stroke.SlidersHorizontal
import me.rerere.hugeicons.stroke.View
import me.rerere.hugeicons.stroke.ViewOff
import me.rerere.rikkahub.data.datastore.ReplyRhythm
import me.rerere.rikkahub.data.datastore.ReplyRhythmRule
import me.rerere.rikkahub.data.datastore.getCurrentAssistant
import me.rerere.rikkahub.data.service.DynamicCalendarEntry
import me.rerere.rikkahub.data.service.DynamicContextProvider
import me.rerere.rikkahub.data.stackchan.StackChanClient
import me.rerere.rikkahub.ui.components.nav.BackButton
import me.rerere.rikkahub.ui.components.ui.CardGroup
import me.rerere.rikkahub.ui.components.ui.FeatureHeroCard
import me.rerere.rikkahub.ui.components.ui.FeatureSectionCard
import me.rerere.rikkahub.ui.components.ui.permission.PermissionReadCalendar
import me.rerere.rikkahub.ui.components.ui.permission.rememberPermissionState
import me.rerere.rikkahub.ui.theme.CustomColors
import me.rerere.rikkahub.utils.plus
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * M5Stack CoreS3 桌面机器人（Stack-chan）设置页面.
 */
@Composable
fun SettingStackChanPage(assistantId: String, vm: SettingVM = koinViewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val config = settings.stackChanSetting
    var deviceIp by rememberSaveable { mutableStateOf("") }
    var deviceToken by rememberSaveable { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    LaunchedEffect(config.deviceIp, config.deviceToken) {
        deviceIp = config.deviceIp
        deviceToken = config.deviceToken
    }
    var panel by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<String?>(null) }
    var loadingPreview by remember { mutableStateOf(false) }
    val provider = koinInject<DynamicContextProvider>()
    val assistant = settings.assistants.firstOrNull { it.id.toString() == assistantId }
        ?: if (!settings.init) settings.getCurrentAssistant() else null

    fun saveImmediate(showToast: Boolean = false) {
        val ip = deviceIp.trim()
        val token = deviceToken.trim()
        vm.editStackChanSetting { it.copy(deviceIp = ip, deviceToken = token) }
        if (showToast) {
            Toast.makeText(context, "连接设置已保存", Toast.LENGTH_SHORT).show()
        }
    }

    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf<Boolean?>(null) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("CoreS3 桌面机器人") },
                navigationIcon = { BackButton() },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors,
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor,
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding + PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                val statusText = when {
                    !config.activityEnabled -> "已关闭 · 暂停接收桌面观察"
                    config.deviceIp.isNotBlank() -> "已开启 · 设备 ${config.deviceIp}"
                    else -> "已开启 · 未填写设备 IP"
                }
                FeatureHeroCard(
                    icon = HugeIcons.Robot01,
                    title = "桌面观察总开关",
                    statusText = statusText,
                    active = config.activityEnabled,
                    description = "与 Stack-chan 联动桌面观察、日程节奏与实时表情反馈。",
                    trailing = {
                        Switch(
                            checked = config.activityEnabled,
                            enabled = !settings.init,
                            onCheckedChange = { enabled ->
                                vm.editStackChanSetting { it.copy(activityEnabled = enabled) }
                            },
                        )
                    },
                )
            }

            item {
                CardGroup(title = { Text("陪伴上下文") }) {
                    item(
                        headlineContent = { Text("助手 · ${assistant?.name?.ifBlank { "未命名助手" } ?: "加载中"}") },
                        supportingContent = { Text("允许当前聊天助手接收桌面观察") },
                        trailingContent = {
                            Switch(
                                checked = assistant?.stackChanCompanionEnabled == true,
                                enabled = !settings.init && assistant != null,
                                onCheckedChange = { enabled ->
                                    assistant?.let { vm.setAssistantCompanionEnabled(it, enabled) }
                                },
                            )
                        },
                    )
                    item(
                        leadingContent = {
                            Icon(
                                imageVector = HugeIcons.Eye,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        headlineContent = { Text("预览注入内容") },
                        supportingContent = {
                            Text(if (loadingPreview) "正在更新桌面观察…" else "查看当前聊天助手收到的内容")
                        },
                        trailingContent = {
                            Icon(HugeIcons.ArrowRight01, contentDescription = null)
                        },
                        onClick = {
                            if (!loadingPreview) {
                                panel = "预览注入内容"
                                val currentAssistant = assistant ?: if (!settings.init) settings.getCurrentAssistant() else null
                                if (currentAssistant == null) {
                                    preview = "设置正在加载，请稍后重试。"
                                } else {
                                    preview = "正在读取动态环境和桌面观察…"
                                    scope.launch {
                                        loadingPreview = true
                                        try {
                                            preview = provider.buildPreview(settings, currentAssistant)
                                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                            throw cancelled
                                        } catch (error: Exception) {
                                            android.util.Log.e("SettingStackChanPage", "Preview failed", error)
                                            preview = "预览读取失败，请稍后重试。"
                                        } finally {
                                            loadingPreview = false
                                        }
                                    }
                                }
                            }
                        },
                    )
                    item(
                        leadingContent = {
                            Icon(
                                imageVector = HugeIcons.Clock02,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        headlineContent = { Text("事项配档") },
                        supportingContent = {
                            val countSuffix = if (config.eventRhythms.isNotEmpty()) {
                                " · 已配置 ${config.eventRhythms.size} 项"
                            } else {
                                ""
                            }
                            Text("批量设置系统日历中的事项$countSuffix")
                        },
                        trailingContent = {
                            Icon(HugeIcons.ArrowRight01, contentDescription = null)
                        },
                        onClick = { panel = "事项配档" },
                    )
                    item(
                        leadingContent = {
                            Icon(
                                imageVector = HugeIcons.SlidersHorizontal,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        headlineContent = { Text("回复节奏映射") },
                        supportingContent = {
                            val countSuffix = if (config.replyRules.isNotEmpty()) {
                                " · 共 ${config.replyRules.size} 条规则"
                            } else {
                                ""
                            }
                            Text("按日历标题自动匹配档位$countSuffix")
                        },
                        trailingContent = {
                            Icon(HugeIcons.ArrowRight01, contentDescription = null)
                        },
                        onClick = { panel = "回复节奏映射" },
                    )
                }
            }

            item {
                FeatureSectionCard(title = "设备连接与测试") {
                    OutlinedTextField(
                        value = deviceIp,
                        onValueChange = { deviceIp = it },
                        label = { Text("局域网 IP") },
                        placeholder = { Text("例如 192.168.1.3") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = deviceToken,
                        onValueChange = { deviceToken = it },
                        label = { Text("通信密钥 (X-Device-Token)") },
                        placeholder = { Text("设备通信密钥（保存在本地）") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showToken) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(
                                    imageVector = if (showToken) HugeIcons.ViewOff else HugeIcons.View,
                                    contentDescription = if (showToken) "隐藏密钥" else "显示密钥",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { saveImmediate(showToast = true) },
                            enabled = !settings.init,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("保存配置")
                        }
                        Button(
                            onClick = {
                                val cleanIp = deviceIp.trim()
                                if (cleanIp.isBlank()) {
                                    Toast.makeText(context, "请先填写局域网 IP", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                saveImmediate()
                                isTesting = true
                                testResult = null
                                isSuccess = null
                                scope.launch {
                                    val result = StackChanClient.sendExpression(
                                        ip = cleanIp,
                                        token = deviceToken.trim(),
                                        emotion = "happy",
                                        durationMs = 3000,
                                        timeoutMs = 5000,
                                    )
                                    isTesting = false
                                    result.fold(
                                        onSuccess = { res ->
                                            isSuccess = true
                                            testResult = "表情接口连接成功，设备响应：$res"
                                            Toast.makeText(context, "连接成功！", Toast.LENGTH_SHORT).show()
                                        },
                                        onFailure = { err ->
                                            isSuccess = false
                                            testResult = "连接失败：${err.message}"
                                            Toast.makeText(context, "连接失败，请检查 IP 和密钥", Toast.LENGTH_LONG).show()
                                        },
                                    )
                                }
                            },
                            enabled = !isTesting && deviceIp.isNotBlank(),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("正在连接...")
                            } else {
                                Text("测试表情 (开心)")
                            }
                        }
                    }

                    testResult?.let { text ->
                        val ok = isSuccess == true
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (ok) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = if (ok) HugeIcons.CheckmarkCircle02 else HugeIcons.AlertCircle,
                                    contentDescription = null,
                                    tint = if (ok) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(16.dp),
                                )
                                Text(
                                    text = text,
                                    color = if (ok) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (panel == "回复节奏映射") {
        ReplyRhythmDialog(config.replyRules, onDismiss = { panel = null }) { edit ->
            vm.editStackChanSetting { it.copy(replyRules = edit(it.replyRules)) }
        }
    }
    panel?.takeUnless { it == "回复节奏映射" }?.let { title ->
        AlertDialog(
            onDismissRequest = { panel = null },
            title = { Text(title) },
            text = {
                Column(
                    modifier = if (title == "事项配档") {
                        Modifier
                    } else {
                        Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState())
                    },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (title) {
                        "预览注入内容" -> Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            SelectionContainer {
                                Text(
                                    text = preview.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                        "事项配档" -> CalendarRhythmEditor(config.eventRhythms) { selected, rhythm ->
                            vm.editStackChanSetting {
                                val values = if (rhythm == null) it.eventRhythms - selected
                                else it.eventRhythms + selected.associateWith { rhythm }
                                it.copy(eventRhythms = values)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { panel = null }) { Text("完成") } },
        )
    }
}

private fun ReplyRhythmRule.hasSameCondition(other: ReplyRhythmRule): Boolean =
    exact == other.exact && title.equals(other.title, ignoreCase = true)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReplyRhythmDialog(
    rules: List<ReplyRhythmRule>,
    onDismiss: () -> Unit,
    onChange: ((List<ReplyRhythmRule>) -> List<ReplyRhythmRule>) -> Unit,
) {
    var formOpen by remember { mutableStateOf(false) }
    var original by remember { mutableStateOf<ReplyRhythmRule?>(null) }
    var phrase by remember { mutableStateOf("") }
    var exact by remember { mutableStateOf(false) }
    var rhythm by remember { mutableStateOf<ReplyRhythm?>(null) }

    fun openForm(rule: ReplyRhythmRule?) {
        original = rule
        phrase = rule?.title.orEmpty()
        exact = rule?.exact ?: false
        rhythm = rule?.rhythm
        formOpen = true
    }

    val title = phrase.trim()
    val duplicate = formOpen && rules.any {
        original?.hasSameCondition(it) != true && it.exact == exact && it.title.equals(title, ignoreCase = true)
    }
    val selectedRhythm = rhythm

    AlertDialog(
        onDismissRequest = { if (formOpen) formOpen = false else onDismiss() },
        title = { Text(if (!formOpen) "回复节奏映射" else if (original == null) "新增规则" else "编辑规则") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!formOpen) {
                    if (rules.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = "还没有映射规则，点击下方「新增规则」创建。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                    rules.forEach { rule ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "标题${if (rule.exact) "等于" else "包含"}「${rule.title}」",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                        ) {
                                            Text(
                                                text = rule.rhythm.display,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = rule.enabled,
                                        onCheckedChange = { enabled ->
                                            onChange { current ->
                                                current.map { if (it.hasSameCondition(rule)) it.copy(enabled = enabled) else it }
                                            }
                                        },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        onClick = { openForm(rule) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("编辑规则")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(false to "标题包含", true to "完全匹配").forEachIndexed { index, (isExact, label) ->
                            SegmentedButton(
                                selected = exact == isExact,
                                onClick = { exact = isExact },
                                shape = SegmentedButtonDefaults.itemShape(index, 2),
                            ) {
                                Text(label)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = phrase,
                        onValueChange = { phrase = it },
                        label = { Text("日历标题或短语") },
                        isError = duplicate,
                        supportingText = if (duplicate) ({ Text("已有相同匹配条件的规则") }) else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Text(
                        text = "对应回复档位",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ReplyRhythm.entries.forEach { option ->
                            FilterChip(
                                selected = rhythm == option,
                                onClick = { rhythm = option },
                                label = { Text(option.display) },
                            )
                        }
                    }
                    if (title.isNotBlank()) ReplyRhythmMatchPreview(title, exact)
                    original?.let { rule ->
                        TextButton(onClick = {
                            onChange { current -> current.filterNot { it.hasSameCondition(rule) } }
                            formOpen = false
                        }) {
                            Text("删除规则", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!formOpen) {
                Button(onClick = { openForm(null) }) { Text("新增规则") }
            } else {
                Button(
                    enabled = title.isNotBlank() && selectedRhythm != null && !duplicate,
                    onClick = {
                        val previous = original
                        val updated = ReplyRhythmRule(title, checkNotNull(selectedRhythm), exact)
                        onChange { current ->
                            if (previous == null) current + updated
                            else current.map {
                                if (it.hasSameCondition(previous)) updated.copy(enabled = it.enabled) else it
                            }
                        }
                        formOpen = false
                    },
                ) { Text("保存") }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (formOpen) formOpen = false else onDismiss() }) {
                Text(if (formOpen) "取消" else "完成")
            }
        },
    )
}

@Composable
private fun ReplyRhythmMatchPreview(title: String, exact: Boolean) {
    val provider = koinInject<DynamicContextProvider>()
    val permission = rememberPermissionState(permissions = setOf(PermissionReadCalendar))
    if (!permission.allPermissionsGranted) {
        Text(
            text = "未授权读取系统日历。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    key(title, exact) {
        val message by produceState("正在读取系统日历…") {
            delay(250)
            val matches = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                val draft = ReplyRhythmRule(title, ReplyRhythm.CHAT, exact)
                provider.queryCalendar(now, now + 7 * 86_400_000L)
                    ?.filterNot { it.allDay }
                    ?.map { it.title }
                    ?.distinct()
                    ?.filter(draft::matches)
                    ?.take(5)
            }
            value = when {
                matches == null -> "系统日历读取失败，请稍后重试。"
                matches.isEmpty() -> "未来 7 天内没有匹配的日程。"
                else -> "近期匹配：${matches.joinToString("、")}"
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarRhythmEditor(
    values: Map<String, ReplyRhythm>,
    onChange: (Set<String>, ReplyRhythm?) -> Unit,
) {
    val provider = koinInject<DynamicContextProvider>()
    val permission = rememberPermissionState(permissions = setOf(PermissionReadCalendar))
    var loading by remember { mutableStateOf(true) }
    val events by produceState<List<DynamicCalendarEntry>?>(
        null, provider, permission.allPermissionsGranted
    ) {
        if (permission.allPermissionsGranted) {
            loading = true
            value = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                provider.queryCalendar(now, now + 7 * 86_400_000L)
            }
            loading = false
        }
    }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var single by remember { mutableStateOf(false) }

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf(false to "整个重复事项", true to "仅本次").forEachIndexed { index, (isSingle, label) ->
            SegmentedButton(
                selected = single == isSingle,
                onClick = {
                    single = isSingle
                    selected = emptySet()
                },
                shape = SegmentedButtonDefaults.itemShape(index, 2),
            ) {
                Text(label)
            }
        }
    }

    if (!permission.allPermissionsGranted) {
        FilledTonalButton(
            onClick = { permission.requestPermissions() },
            shape = RoundedCornerShape(10.dp),
        ) {
            Text("授权读取系统日历")
        }
    } else if (loading) {
        Text(
            text = "正在读取系统日历…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else if (events == null) {
        Text(
            text = "系统日历读取失败，请稍后重试。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    } else if (events.orEmpty().isEmpty()) {
        Text(
            text = "近期没有日程，可先在系统日历录入",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    val formatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    Column(
        modifier = Modifier
            .heightIn(max = 220.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        events.orEmpty().distinctBy { if (single) it.instanceKey else it.seriesKey }.forEach { event ->
            val key = if (single) event.instanceKey else event.seriesKey
            val isSelected = key in selected
            val rhythm = values[key]?.display
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { selected = if (isSelected) selected - key else selected + key },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = if (isSelected) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatter.format(Date(event.startMs)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (rhythm != null) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            text = rhythm ?: "未设置",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rhythm != null) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }

    Text(
        text = if (selected.isEmpty()) "先选择日程，再点击下方档位" else "为选中的 ${selected.size} 项设置档位",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ReplyRhythm.entries.forEach { rhythm ->
            FilledTonalButton(
                enabled = selected.isNotEmpty(),
                onClick = {
                    onChange(selected, rhythm)
                    selected = emptySet()
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(rhythm.display, style = MaterialTheme.typography.labelMedium)
            }
        }
        TextButton(
            enabled = selected.isNotEmpty(),
            onClick = {
                onChange(selected, null)
                selected = emptySet()
            },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text("清除设置", style = MaterialTheme.typography.labelMedium)
        }
    }
}
