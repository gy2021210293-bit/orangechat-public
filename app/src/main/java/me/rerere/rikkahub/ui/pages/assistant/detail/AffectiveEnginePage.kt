package me.rerere.rikkahub.ui.pages.assistant.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.dokar.sonner.ToastType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Copy01
import me.rerere.hugeicons.stroke.FullScreen
import me.rerere.hugeicons.stroke.InLove
import me.rerere.rikkahub.data.ai.affect.AffectiveRepository
import me.rerere.rikkahub.data.ai.affect.CompanionConflictPhase
import me.rerere.rikkahub.data.ai.affect.CompanionDefaultPrompts
import me.rerere.rikkahub.data.ai.affect.CompanionSentinel
import me.rerere.rikkahub.data.ai.affect.CompanionState
import me.rerere.rikkahub.data.ai.affect.JevKeyCipher
import me.rerere.rikkahub.ui.components.nav.BackButton
import me.rerere.rikkahub.ui.components.ui.FeatureHeroCard
import me.rerere.rikkahub.ui.components.ui.FeatureSectionCard
import me.rerere.rikkahub.ui.context.LocalToaster
import me.rerere.rikkahub.ui.theme.CustomColors
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AffectiveEnginePage(id: String) {
    val vm: AssistantDetailVM = koinViewModel(parameters = { parametersOf(id) })
    val assistant by vm.assistant.collectAsState()
    val settings by vm.settings.collectAsState()
    val repository = koinInject<AffectiveRepository>()
    val clipboard = LocalClipboardManager.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    var state by remember(id) { mutableStateOf<CompanionState?>(null) }
    var lastUserMessageAt by remember(id) { mutableStateOf(0L) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var ready by remember(id) { mutableStateOf(false) }
    var longing by remember(id) { mutableStateOf("") }
    var intimacy by remember(id) { mutableStateOf("") }
    var intimacyAction by remember(id) { mutableStateOf("") }
    var phase1 by remember(id) { mutableStateOf("") }
    var phase2 by remember(id) { mutableStateOf("") }
    var heartSharing by remember(id) { mutableStateOf("") }
    var casual by remember(id) { mutableStateOf("") }
    var askOnce by remember(id) { mutableStateOf("") }
    var initiateTopic by remember(id) { mutableStateOf("") }
    var start by remember(id) { mutableStateOf("21") }
    var end by remember(id) { mutableStateOf("4") }
    var url by remember(id) { mutableStateOf("") }
    var apiKey by remember(id) { mutableStateOf("") }
    var model by remember(id) { mutableStateOf("") }

    LaunchedEffect(assistant.id, id) {
        if (!ready && assistant.id.toString() == id) {
            longing = assistant.companionLongingPrompt
            intimacy = assistant.companionIntimacyPrompt
            intimacyAction = assistant.companionIntimacyActionPrompt
            phase1 = assistant.companionRepairPhase1Prompt
            phase2 = assistant.companionRepairPhase2Prompt
            heartSharing = assistant.companionHeartSharingPrompt
            casual = assistant.companionCasualPrompt
            askOnce = assistant.companionAskOncePrompt
            initiateTopic = assistant.companionInitiateTopicPrompt
            start = assistant.companionIntimacyNightStartHour.toString()
            end = assistant.companionIntimacyNightEndHour.toString()
            url = assistant.affectiveJevUrl
            apiKey = JevKeyCipher.decrypt(assistant.affectiveJevApiKey)
            model = assistant.affectiveJevModel
            ready = true
        }
    }
    LaunchedEffect(id, assistant.id, assistant.isCompanionEnabled) {
        var lastTimeRefresh = 0L
        var previousMessageId: String? = null
        while (assistant.id.toString() == id) {
            now = System.currentTimeMillis()
            state = repository.state(assistant)
            if (lastTimeRefresh == 0L || now - lastTimeRefresh >= 10_000L || state?.lastMessageId != previousMessageId) {
                lastUserMessageAt = if (assistant.isCompanionEnabled) repository.lastUserMessageAt(assistant) else 0L
                lastTimeRefresh = now
                previousMessageId = state?.lastMessageId
            }
            delay(2_000)
        }
    }

    val startHour = start.toIntOrNull()?.takeIf { it in 0..23 }
    val endHour = end.toIntOrNull()?.takeIf { it in 0..23 }
    val draft = assistant.copy(
        companionLongingPrompt = longing,
        companionIntimacyPrompt = intimacy,
        companionIntimacyActionPrompt = intimacyAction,
        companionRepairPhase1Prompt = phase1,
        companionRepairPhase2Prompt = phase2,
        companionHeartSharingPrompt = heartSharing,
        companionCasualPrompt = casual,
        companionAskOncePrompt = askOnce,
        companionInitiateTopicPrompt = initiateTopic,
        companionIntimacyNightStartHour = startHour ?: assistant.companionIntimacyNightStartHour,
        companionIntimacyNightEndHour = endHour ?: assistant.companionIntimacyNightEndHour,
    )
    val currentState = state
    val preview = currentState?.let { CompanionSentinel.buildContext(draft, it, settings.displaySetting.userNickname, now, lastUserMessageAt) }.orEmpty()
    val status = when {
        !assistant.isCompanionEnabled -> "已关闭"
        currentState == null -> "正在读取"
        currentState.conflictPhase != CompanionConflictPhase.NONE -> "冲突接管中"
        currentState.intimacyPaused -> "亲密互动已暂停"
        currentState.intimacyActionActive -> if (draft.companionIntimacyActionPrompt.isNotBlank()) "亲密第二阶段 · 动作指导" else "亲密第一阶段 · 动作手册未填写"
        CompanionSentinel.shouldTriggerIntimacy(currentState, now, draft.companionIntimacyNightStartHour, draft.companionIntimacyNightEndHour) -> "亲密激发中"
        else -> "常态陪伴"
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("陪伴引擎") },
                navigationIcon = { BackButton() },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors,
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 启用开关与紧凑状态指示
            FeatureHeroCard(
                icon = HugeIcons.InLove,
                title = "启用陪伴引擎",
                statusText = "当前状态：$status",
                active = assistant.isCompanionEnabled,
                trailing = {
                    Switch(
                        checked = assistant.isCompanionEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) repository.invalidatePending(assistant)
                            vm.editCompanionSentinel(assistant.id) { it.copy(companionEnabled = enabled, affectiveEnabled = enabled) }
                        }
                    )
                }
            )

            // 动态牵挂与想念
            CompanionSectionCard(title = "动态牵挂与想念") {
                SectionDescription("支持 {userName}（动态昵称）、{elapsedTime}（离线时长）与 {elapsedHours}（小时）。留空使用内置梯度。")
                CompanionPromptTextField(
                    value = longing,
                    onValueChange = { longing = it },
                    label = "牵挂引导词",
                    minLines = 4,
                    maxLines = 7,
                    maxHeight = 170.dp
                )
            }

            // 成人亲密互动指导
            CompanionSectionCard(title = "成人亲密互动指导") {
                SectionDescription("夜晚时段开始（含）至结束（不含）；跨午夜时自动衔接。小时范围 0–23，相同数值表示不区分夜晚时段。")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it.filter(Char::isDigit).take(2) },
                        modifier = Modifier.weight(1f),
                        label = { Text("开始小时") },
                        isError = startHour == null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it.filter(Char::isDigit).take(2) },
                        modifier = Modifier.weight(1f),
                        label = { Text("结束小时") },
                        isError = endHour == null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                CompanionPromptTextField(
                    value = intimacy,
                    onValueChange = { intimacy = it },
                    label = "第一阶段：亲密引导",
                    minLines = 4,
                    maxLines = 7,
                    maxHeight = 170.dp,
                    onResetToTemplate = { intimacy = CompanionDefaultPrompts.DEFAULT_INTIMACY_PROMPT }
                )
                CompanionPromptTextField(
                    value = intimacyAction,
                    onValueChange = { intimacyAction = it },
                    label = "第二阶段：动作指导（填写亲密手册）",
                    minLines = 4,
                    maxLines = 7,
                    maxHeight = 170.dp
                )
                SectionDescription("对话明确进入进一步的亲密互动时启用第二阶段；留空时继续使用第一阶段。结束、拒绝或冲突时暂停，重新表达亲近意愿后恢复。")
            }

            // 关系修复协议
            CompanionSectionCard(title = "关系修复协议（顺序执行）") {
                SectionDescription("留空时使用内置模板。在发生分歧或冲突时，系统会按阶段依序介入引导修复。")
                CompanionPromptTextField(
                    value = phase1,
                    onValueChange = { phase1 = it },
                    label = "阶段一：冲突在场与情绪接管",
                    minLines = 4,
                    maxLines = 7,
                    maxHeight = 170.dp,
                    onResetToTemplate = { phase1 = CompanionDefaultPrompts.DEFAULT_REPAIR_PHASE_1 }
                )
                CompanionPromptTextField(
                    value = phase2,
                    onValueChange = { phase2 = it },
                    label = "阶段二：实质解决与主动哄回",
                    minLines = 4,
                    maxLines = 7,
                    maxHeight = 170.dp,
                    onResetToTemplate = { phase2 = CompanionDefaultPrompts.DEFAULT_REPAIR_PHASE_2 }
                )
            }

            // 共情避风港
            CompanionSectionCard(title = "共情避风港（外部心事）") {
                SectionDescription("当她在外部生活/工作中受挫、迷茫或拿不准并向你倾诉时触发。留空使用内置第一人称模板。")
                CompanionPromptTextField(
                    value = heartSharing,
                    onValueChange = { heartSharing = it },
                    label = "参与心事（P003）",
                    minLines = 4,
                    maxLines = 7,
                    maxHeight = 170.dp,
                    onResetToTemplate = { heartSharing = CompanionDefaultPrompts.DEFAULT_HEART_SHARING }
                )
            }

            // 日常相处质量调节（反 AI 病）
            CompanionSectionCard(title = "日常相处质量调节（反 AI 病）") {
                SectionDescription("依托 pilulier 针对长期相处常见 AI 病（大作文、查岗、等喂饭）的调节药丸。留空使用内置第一人称模板。")
                CompanionPromptTextField(
                    value = casual,
                    onValueChange = { casual = it },
                    label = "闲聊归位（P014 · 恢复呼吸感）",
                    minLines = 4,
                    maxLines = 7,
                    maxHeight = 170.dp,
                    onResetToTemplate = { casual = CompanionDefaultPrompts.DEFAULT_CASUAL }
                )
                CompanionPromptTextField(
                    value = askOnce,
                    onValueChange = { askOnce = it },
                    label = "问过即放（P017 · 琐事不查岗）",
                    minLines = 4,
                    maxLines = 7,
                    maxHeight = 170.dp,
                    onResetToTemplate = { askOnce = CompanionDefaultPrompts.DEFAULT_ASK_ONCE }
                )
                CompanionPromptTextField(
                    value = initiateTopic,
                    onValueChange = { initiateTopic = it },
                    label = "主动起题（P010 · 摆脱等喂饭）",
                    minLines = 4,
                    maxLines = 7,
                    maxHeight = 170.dp,
                    onResetToTemplate = { initiateTopic = CompanionDefaultPrompts.DEFAULT_INITIATE_TOPIC }
                )
            }

            CompanionSectionCard(title = "分类方式") {
                SectionDescription("切换即时生效。本地规则在设备上分类。Jev 会发送当前消息和最近最多六条对话文字片段，无法完成分类时回退到本地规则。")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(false to "本地规则", true to "Jev").forEachIndexed { index, (useJev, label) ->
                        SegmentedButton(
                            selected = assistant.usesJevClassifier == useJev,
                            enabled = ready,
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                            onClick = {
                                vm.editCompanionSentinel(assistant.id) {
                                    it.copy(companionUseJev = useJev)
                                }
                            },
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            if (assistant.usesJevClassifier) CompanionSectionCard(title = "Jev 配置") {
                SectionDescription("修改后，请点击下方「保存配置」。")
                if (assistant.affectiveJevApiKey.isBlank() && assistant.affectiveJevProviderId == null) {
                    SectionDescription("请填写并保存 API Key。配置前将使用本地规则。")
                }
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("API URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("模型 ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                if (assistant.affectiveJevProviderId != null) {
                    SectionDescription("当前也配置了共享服务商；保存非空密钥将改用此处密钥。")
                }
            }

            // 保存配置按钮
            Button(
                enabled = ready && startHour != null && endHour != null,
                onClick = {
                    val key = JevKeyCipher.encrypt(apiKey.trim())
                    val savedDraft = draft
                    val savedUrl = url.trim()
                    val savedModel = model.trim()
                    vm.editCompanionSentinel(assistant.id) { current ->
                        val updated = current.copy(
                            companionLongingPrompt = savedDraft.companionLongingPrompt,
                            companionIntimacyPrompt = savedDraft.companionIntimacyPrompt,
                            companionIntimacyActionPrompt = savedDraft.companionIntimacyActionPrompt,
                            companionRepairPhase1Prompt = savedDraft.companionRepairPhase1Prompt,
                            companionRepairPhase2Prompt = savedDraft.companionRepairPhase2Prompt,
                            companionHeartSharingPrompt = savedDraft.companionHeartSharingPrompt,
                            companionCasualPrompt = savedDraft.companionCasualPrompt,
                            companionAskOncePrompt = savedDraft.companionAskOncePrompt,
                            companionInitiateTopicPrompt = savedDraft.companionInitiateTopicPrompt,
                            companionIntimacyNightStartHour = savedDraft.companionIntimacyNightStartHour,
                            companionIntimacyNightEndHour = savedDraft.companionIntimacyNightEndHour,
                        )
                        if (!current.usesJevClassifier) return@editCompanionSentinel updated
                        updated.copy(
                            companionUseJev = true,
                            affectiveJevUrl = savedUrl,
                            affectiveJevApiKey = key,
                            affectiveJevModel = savedModel,
                            affectiveJevProviderId = if (key.isNotBlank()) null else current.affectiveJevProviderId,
                        )
                    }
                    toaster.show("配置已保存", type = ToastType.Success)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "保存配置",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // 实时注入预览
            CompanionSectionCard(title = "实时注入预览") {
                SectionDescription("以下是按当前状态和上方编辑内容生成的预览；本行说明不会注入。保存后生效，实际请求会按当时的状态和时间重新计算。")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = preview.ifBlank { "当前没有注入内容" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (preview.isBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        enabled = preview.isNotBlank(),
                        onClick = {
                            clipboard.setText(AnnotatedString(preview))
                            toaster.show("已复制到剪贴板", type = ToastType.Success)
                        }
                    ) {
                        Icon(
                            imageVector = HugeIcons.Copy01,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("复制预览")
                    }
                }
            }

            // 重置状态
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(
                    enabled = assistant.isCompanionEnabled,
                    onClick = {
                        scope.launch {
                            repository.reset(assistant)
                            state = repository.state(assistant)
                            toaster.show("已重置状态", type = ToastType.Success)
                        }
                    }
                ) {
                    Text(
                        text = "重置陪伴状态",
                        color = if (assistant.isCompanionEnabled) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        }
                    )
                }
            }
        }
    }
}

/**
 * 陪伴引擎分块卡片容器
 */
@Composable
private fun CompanionSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = FeatureSectionCard(
    title = title,
    modifier = modifier,
    action = action,
    content = content,
)

/**
 * 模块小字浅色说明
 */
@Composable
private fun SectionDescription(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = 16.sp,
        modifier = modifier
    )
}

/**
 * 引导词多行输入组件：
 * 限制最大高度与固定长度，长文本内部滚动编辑，支持全屏展开与内置模板快速载入。
 */
@Composable
private fun CompanionPromptTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    minLines: Int = 4,
    maxLines: Int = 7,
    maxHeight: Dp = 170.dp,
    onResetToTemplate: (() -> Unit)? = null,
    templateButtonText: String = "载入内置模板"
) {
    var isFullscreen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onResetToTemplate != null) {
                    TextButton(
                        onClick = onResetToTemplate,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = templateButtonText,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                IconButton(
                    onClick = { isFullscreen = true },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = HugeIcons.FullScreen,
                        contentDescription = "全屏编辑",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 100.dp, max = maxHeight),
            minLines = minLines,
            maxLines = maxLines,
            textStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
            shape = RoundedCornerShape(12.dp)
        )
    }

    if (isFullscreen) {
        PromptFullScreenDialog(
            title = label,
            initialValue = value,
            onSave = onValueChange,
            onDismiss = { isFullscreen = false }
        )
    }
}

/**
 * 引导词全屏沉浸式编辑弹窗
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PromptFullScreenDialog(
    title: String,
    initialValue: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.85f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text("取消")
                        }
                        Button(onClick = {
                            onSave(text)
                            onDismiss()
                        }) {
                            Text("确定")
                        }
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .imePadding(),
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp)
                )
            }
        }
    }
}
