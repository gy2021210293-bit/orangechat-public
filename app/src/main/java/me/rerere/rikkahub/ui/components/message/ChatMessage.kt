/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.components.message
 
import android.content.Intent
import android.media.MediaPlayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.foundation.Canvas
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachIndexed
import androidx.core.content.FileProvider
import androidx.core.net.toFile
import androidx.core.net.toUri
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.ai.core.MessageRole
import me.rerere.ai.provider.Model
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessageAnnotation
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.isEmptyUIMessage
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Calendar03
import me.rerere.hugeicons.stroke.ArrowRight01
import me.rerere.hugeicons.stroke.AudioWave01
import me.rerere.hugeicons.stroke.BookOpen01
import me.rerere.hugeicons.stroke.Clock02
import me.rerere.hugeicons.stroke.Favourite
import me.rerere.hugeicons.stroke.File02
import me.rerere.hugeicons.stroke.MusicNote03
import me.rerere.hugeicons.stroke.Notification02
import me.rerere.hugeicons.stroke.Pause
import me.rerere.hugeicons.stroke.Play
import me.rerere.hugeicons.stroke.Sparkles
import me.rerere.hugeicons.stroke.Stop
import me.rerere.hugeicons.stroke.Subtitle
import me.rerere.hugeicons.stroke.Tick01
import me.rerere.hugeicons.stroke.Video01
import me.rerere.rikkahub.R
import me.rerere.rikkahub.Screen
import me.rerere.rikkahub.data.ai.GeneratedImageStatus
import me.rerere.rikkahub.data.ai.desire.AutonomousWakeResultParser
import me.rerere.rikkahub.data.ai.generatedImageRequestOrNull
import me.rerere.rikkahub.data.ai.generatedImageStatus
import me.rerere.rikkahub.data.ai.sentImageOrNull
import me.rerere.rikkahub.data.ai.tools.ASK_USER_TOOL_NAME
import me.rerere.rikkahub.data.ai.tools.CALENDAR_DAY_EVENT_SOURCE
import me.rerere.rikkahub.data.ai.tools.DAILY_CHECKIN_PLUGIN_ID
import me.rerere.rikkahub.data.ai.tools.STAR_GARDEN_PLUGIN_ID
import me.rerere.rikkahub.data.ai.tools.ToolNaming
import me.rerere.rikkahub.data.ai.tools.patDisplayTextOrNull
import me.rerere.rikkahub.data.ai.tools.pluginOperationEventDisplayTextOrNull
import me.rerere.rikkahub.data.ai.tools.pluginOperationEvents
import me.rerere.rikkahub.data.ai.tools.toDisplayText
import me.rerere.rikkahub.data.event.AppEvent
import me.rerere.rikkahub.data.event.AppEventBus
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.rikkahub.data.model.AssistantAffectScope
import me.rerere.rikkahub.data.model.MessageNode
import me.rerere.rikkahub.data.model.replaceRegexes
import me.rerere.rikkahub.data.studio.StudioStore
import me.rerere.rikkahub.data.studio.generatedMelodyOrNull
import me.rerere.rikkahub.ui.components.richtext.MarkdownBlock
import me.rerere.rikkahub.ui.components.richtext.ZoomableAsyncImage
import me.rerere.rikkahub.ui.components.richtext.buildMarkdownPreviewHtml
import me.rerere.rikkahub.ui.components.ui.ChainOfThought
import me.rerere.rikkahub.ui.components.ui.Favicon
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.ui.modifier.shimmer
import me.rerere.rikkahub.ui.components.ui.toComposeColor
import me.rerere.rikkahub.ui.context.LocalDisplaySettings
import me.rerere.rikkahub.ui.context.LocalTTSState
import me.rerere.rikkahub.ui.theme.chatUiTokens
import me.rerere.rikkahub.ui.theme.extendColors
import me.rerere.rikkahub.ui.theme.wallpaperFrostedSurface
import me.rerere.tts.model.PlaybackStatus
import me.rerere.rikkahub.data.datastore.ChatFontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.Image
import me.rerere.rikkahub.utils.JsonInstant
import me.rerere.rikkahub.utils.base64Encode
import me.rerere.rikkahub.utils.openUrl
import coil3.compose.AsyncImage
import me.rerere.rikkahub.utils.splitIntoBubbleSegments
import me.rerere.rikkahub.utils.urlDecode
import java.util.Locale
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds
import me.rerere.rikkahub.ui.theme.ChatFrostedCardSurface
 
@Composable
fun ChatMessage(
    node: MessageNode,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    model: Model? = null,
    assistant: Assistant? = null,
    lastMessage: Boolean = false,
    onFork: () -> Unit,
    onRegenerate: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onUpdate: (MessageNode) -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onTranslate: ((UIMessage, Locale) -> Unit)? = null,
    onClearTranslation: (UIMessage) -> Unit = {},
    onToolApproval: ((toolCallId: String, approved: Boolean, reason: String) -> Unit)? = null,
    onToolAnswer: ((toolCallId: String, answer: String) -> Unit)? = null,
    onPatAssistant: (() -> Unit)? = null,
    onGeneratedImageRetry: (() -> Unit)? = null,
    onOpenInsightBatch: ((String?) -> Unit)? = null,
    supersededRadioIds: Set<java.util.UUID> = emptySet(),
    bubbleSpacing: Dp? = null,
) {
    val message = node.messages[node.selectIndex]
    if (message.role == MessageRole.SYSTEM &&
        (message.metadata?.get("aisay_wake_notification")?.toString() == "true" ||
            message.metadata?.get("autonomous_wake_notification")?.toString() == "true")
    ) {
        val isAutonomousWake = message.metadata?.get("autonomous_wake_notification")?.toString() == "true"
        val wakeText = if (isAutonomousWake) {
            "TA 来找你了"
        } else {
            message.parts.filterIsInstance<UIMessagePart.Text>()
                .joinToString("\n") { it.text }
                .removePrefix("🔔")
                .trim()
        }
        EventNoticeBadge(
            text = wakeText,
            icon = if (isAutonomousWake) HugeIcons.Sparkles else HugeIcons.Notification02,
            tone = EventNoticeTone.WAKE,
            modifier = modifier.fillMaxWidth(),
        )
        return
    }
    val patDisplayText = (message.parts.singleOrNull() as? UIMessagePart.Text)?.patDisplayTextOrNull()
    if (patDisplayText != null) {
        EventNoticeBadge(
            text = patDisplayText,
            icon = HugeIcons.Favourite,
            tone = EventNoticeTone.PAT,
            modifier = modifier.fillMaxWidth(),
        )
        return
    }
    val assistantName = assistant?.name?.trim()?.ifEmpty { "助手" } ?: "助手"
    val pluginEventPart = message.parts
        .filterIsInstance<UIMessagePart.Text>()
        .singleOrNull()
    val pluginEventText = pluginEventPart?.pluginOperationEventDisplayTextOrNull()
    if (pluginEventText != null) {
        val pluginId = pluginEventPart.metadata?.get("plugin_id")?.jsonPrimitive?.contentOrNull.orEmpty()
        val action = pluginEventPart.metadata?.get("action")?.jsonPrimitive?.contentOrNull.orEmpty()
        val taskName = pluginEventPart.metadata?.get("task_name")?.jsonPrimitive?.contentOrNull.orEmpty()
        if (pluginId == "orangechat.insight") {
            val countText = taskName.substringBefore('|').trim()
            val batchId = taskName.substringAfter('|', "").trim().ifEmpty { null }
            val subtitle = if (countText.isNotEmpty()) {
                "发现 $countText 条新话题，点击查看"
            } else {
                pluginEventText
            }
            InsightNoticeCard(
                title = "今日见闻",
                subtitle = subtitle,
                onClick = if (batchId != null && onOpenInsightBatch != null) {
                    { onOpenInsightBatch(batchId) }
                } else {
                    null
                },
                modifier = modifier.fillMaxWidth(),
            )
            return
        }
        val displayText = if (assistantName != "助手" && pluginEventText.startsWith("助手")) {
            pluginEventText.replaceFirst("助手", assistantName)
        } else {
            pluginEventText
        }
        EventNoticeBadge(
            text = displayText,
            icon = pluginEventIcon(pluginId, action),
            tone = EventNoticeTone.PLUGIN,
            modifier = modifier.fillMaxWidth(),
        )
        return
    }
    val inlinePluginEvents = remember(message.parts) {
        if (message.role == MessageRole.ASSISTANT) {
            message.parts.filterIsInstance<UIMessagePart.Tool>()
                .flatMap { it.pluginOperationEvents() }
        } else {
            emptyList()
        }
    }
    val settings = LocalDisplaySettings.current
    val hasDisplayableSentImage = remember(message.parts) {
        message.role == MessageRole.ASSISTANT && message.parts.any { (it as? UIMessagePart.Tool)?.sentImageOrNull() != null }
    }
    val hasDisplayableContent = !message.parts.isEmptyUIMessage() || hasDisplayableSentImage
    val showMessageHeader = hasDisplayableContent && (
        bubbleSpacing == null || when (message.role) {
            MessageRole.USER -> settings.showUserAvatar
            MessageRole.ASSISTANT -> (model != null || assistant?.useAssistantAvatar == true) &&
                (settings.showModelIcon || settings.showModelName)
            else -> false
        }
    )
    val textStyle = LocalTextStyle.current.copy(
        color = settings.chatTextColor?.let { it.toComposeColor() } ?: Color.Unspecified,

    )
    var showActionsSheet by remember { mutableStateOf(false) }
    var showSelectCopySheet by remember { mutableStateOf(false) }
    var revealActions by remember(message.id) { mutableStateOf(false) }
    val navController = LocalNavController.current
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (message.role == MessageRole.USER) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        inlinePluginEvents.forEach { event ->
            key(event.eventId) {
                EventNoticeBadge(
                    text = event.toDisplayText(assistantName),
                    icon = pluginEventIcon(event.pluginId, event.action),
                    tone = EventNoticeTone.PLUGIN,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (showMessageHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                ChatMessageAssistantAvatar(
                    message = message,
                    model = model,
                    assistant = assistant,
                    loading = loading,
                    modifier = Modifier.weight(1f),
                    onPatAssistant = onPatAssistant,
                )
                ChatMessageUserAvatar(
                    message = message,
                    avatar = settings.userAvatar,
                    nickname = settings.userNickname,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        val toggleHistoryActions: (() -> Unit)? = if (!lastMessage) {
            { revealActions = !revealActions }
        } else {
            null
        }
        ProvideTextStyle(textStyle) {
            MessagePartsBlock(
                assistant = assistant,
                role = message.role,
                isAutonomousWake = message.metadata?.containsKey("autonomous_wake_id") == true &&
                    message.metadata?.get("autonomous_wake_tool_protocol")?.toString() != "true",
                parts = message.parts,
                annotations = message.annotations,
                splitBubbleSpacing = bubbleSpacing ?: 4.dp,
                loading = loading,
                model = model,
                onToolApproval = onToolApproval,
                onToolAnswer = onToolAnswer,
                onUserMessageClick = if (message.role == MessageRole.USER) {
                    toggleHistoryActions ?: onEdit
                } else {
                    null
                },
                onAssistantBubbleClick = if (message.role != MessageRole.USER) toggleHistoryActions else null,
                onGeneratedImageRetry = onGeneratedImageRetry,
                supersededRadioIds = supersededRadioIds,
            )

            message.translation?.let { translation ->
                CollapsibleTranslationText(
                    content = translation,
                    onClickCitation = {}
                )
            }
        }

        val showActions = if (lastMessage) {
            !loading
        } else {
            hasDisplayableContent && revealActions
        }
 
        AnimatedVisibility(
            visible = showActions,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut()
        ) {
            Column(
                modifier = Modifier.animateContentSize()
            ) {
                ChatMessageActionButtons(
                    message = message,
                    onRegenerate = onRegenerate,
                    node = node,
                    onUpdate = onUpdate,
                    onOpenActionSheet = {
                        showActionsSheet = true
                    },
                    onTranslate = onTranslate,
                    onClearTranslation = onClearTranslation
                )
            }
        }
 
        ProvideTextStyle(textStyle) {
            ChatMessageNerdLine(message = message)
        }
    }
    if (showActionsSheet) {
        ChatMessageActionsSheet(
            message = message,
            onEdit = onEdit,
            onDelete = onDelete,
            onShare = onShare,
            onFork = onFork,
            model = model,
            onSelectAndCopy = {
                showSelectCopySheet = true
            },
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            onWebViewPreview = {
                val textContent = message.parts
                    .filterIsInstance<UIMessagePart.Text>()
                    .joinToString("\n\n") { it.text }
                    .trim()
                if (textContent.isNotBlank()) {
                    val htmlContent = buildMarkdownPreviewHtml(
                        context = context,
                        markdown = textContent,
                        colorScheme = colorScheme
                    )
                    navController.navigate(Screen.WebView(content = htmlContent.base64Encode()))
                }
            },
            onDismissRequest = {
                showActionsSheet = false
            }
        )
    }
 
    if (showSelectCopySheet) {
        ChatMessageCopySheet(
            message = message,
            onDismissRequest = {
                showSelectCopySheet = false
            }
        )
    }
}
 
private data class AutonomousWakeDisplayContent(
    val text: String,
    val summary: AutonomousWakeSummary,
)

private fun String.toAutonomousWakeDisplayContent(): AutonomousWakeDisplayContent? {
    val text = trimEnd()
    if (!text.endsWith('}')) return null

    var start = text.indexOf('{')
    while (start >= 0) {
        val result = AutonomousWakeResultParser.parse(text.substring(start))
        if (result.formatValid) {
            return AutonomousWakeDisplayContent(
                text = text.substring(0, start).trimEnd(),
                summary = AutonomousWakeSummary(
                    nextStep = result.nextStep.trim().takeIf(String::isNotEmpty),
                    wakeDelayMinutes = result.nextWakeDelayMinutes,
                    wakeReason = result.nextWakeReason?.trim()?.takeIf(String::isNotEmpty),
                ),
            )
        }
        start = text.indexOf('{', start + 1)
    }
    return null
}

@OptIn(FlowPreview::class)
@Composable
private fun MessagePartsBlock(
    assistant: Assistant?,
    role: MessageRole,
    isAutonomousWake: Boolean,
    model: Model?,
    parts: List<UIMessagePart>,
    annotations: List<UIMessageAnnotation>,
    splitBubbleSpacing: Dp,
    loading: Boolean,
    onToolApproval: ((toolCallId: String, approved: Boolean, reason: String) -> Unit)? = null,
    onToolAnswer: ((toolCallId: String, answer: String) -> Unit)? = null,
    onUserMessageClick: (() -> Unit)? = null,
    onAssistantBubbleClick: (() -> Unit)? = null,
    onGeneratedImageRetry: (() -> Unit)? = null,
    supersededRadioIds: Set<java.util.UUID>,
) {
    val context = LocalContext.current
    val contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
 
    // 消息输出HapticFeedback
    val hapticFeedback = LocalHapticFeedback.current
    val displaySettings = LocalDisplaySettings.current
    val bubbleAlpha = 1f - displaySettings.chatBubbleTransparency / 100f
    val partsState by rememberUpdatedState(parts)
 
    val handleClickCitation: (String) -> Unit = remember {
        handler@{ citationId ->
            partsState.forEach { part ->
                if (part is UIMessagePart.Tool && part.toolName == "search_web" && part.isExecuted) {
                    val outputText = part.output.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
                    val items =
                        runCatching { JsonInstant.parseToJsonElement(outputText).jsonObject["items"]?.jsonArray }.getOrNull()
                            ?: return@forEach
                    items.forEach { item ->
                        val id = item.jsonObject["id"]?.jsonPrimitive?.content ?: return@forEach
                        val url = item.jsonObject["url"]?.jsonPrimitive?.content ?: return@forEach
                        if (citationId == id) {
                            context.openUrl(url)
                            return@handler
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(displaySettings) {
        snapshotFlow { partsState }
            .debounce(50.milliseconds)
            .collect { parts ->
                if (parts.isNotEmpty() && loading && displaySettings.enableMessageGenerationHapticEffect) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                }
            }
    }
 
    // Render parts in original order (group thinking/tool as chain-of-thought)
    val groupedParts = remember(parts) { parts.groupMessageParts() }
    groupedParts.fastForEach { block ->
        when (block) {
            is MessagePartBlock.ThoughtBlock -> key(block.index) {
                ChatMessageFloatingThought(
                    reasoning = block.thought,
                )
            }

            is MessagePartBlock.ThinkingBlock -> {
                if (block.steps.isNotEmpty()) {
                    val isReasoningOnlyBlock = block.steps.fastAll { it is ThinkingStep.ReasoningStep }
                    val toolSteps = block.steps.filterIsInstance<ThinkingStep.ToolStep>()
                    val hasInteractivePending = toolSteps.any {
                        it.tool.approvalState is ToolApprovalState.Pending || it.tool.toolName == ASK_USER_TOOL_NAME
                    }
                    val anyRunning = loading && toolSteps.any {
                        !it.tool.isExecuted && it.tool.approvalState !is ToolApprovalState.Denied
                    }
                    val capsuleSummary = if (!isReasoningOnlyBlock) {
                        val activeStep = toolSteps.lastOrNull {
                            !it.tool.isExecuted && it.tool.approvalState !is ToolApprovalState.Denied
                        } ?: toolSteps.firstOrNull()
                        val firstLabel = activeStep?.let {
                            ToolNaming.toNaturalSummary(it.tool.toolName, it.tool.inputAsJson())
                        } ?: "处理任务"
                        when {
                            anyRunning -> "正在${firstLabel}…"
                            toolSteps.size <= 1 -> "已完成 · $firstLabel"
                            else -> "已完成 ${toolSteps.size} 项操作 · ${firstLabel}等"
                        }
                    } else {
                        null
                    }
                    ChainOfThought(
                        modifier = Modifier.chatBubbleWidthLimit().animateContentSize(),
                        steps = block.steps,
                        collapsedAdaptiveWidth = isReasoningOnlyBlock,
                        collapsibleCapsule = !isReasoningOnlyBlock,
                        capsuleTitle = capsuleSummary,
                        capsuleRunning = anyRunning,
                        defaultExpanded = isReasoningOnlyBlock || hasInteractivePending,
                    ) { step ->
                        when (step) {
                            is ThinkingStep.ReasoningStep -> {
                                key(step.reasoning.createdAt) {
                                    ChatMessageReasoningStep(
                                        reasoning = step.reasoning,
                                        model = model,
                                        assistant = assistant,
                                        collapsedAdaptiveWidth = isReasoningOnlyBlock,
                                    )
                                }
                            }
 
                            is ThinkingStep.ToolStep -> {
                                key(step.tool.toolCallId.ifBlank { step.hashCode().toString() }) {
                                    ChatMessageToolStep(
                                        tool = step.tool,
                                        loading = loading && !step.tool.isExecuted,
                                        allParts = parts,
                                        onToolApproval = onToolApproval,
                                        onToolAnswer = onToolAnswer,
                                    )
                                }
                            }
                        }
                    }
                    if (role == MessageRole.ASSISTANT) {
                        val sentImages = remember(toolSteps) {
                            toolSteps.mapNotNull { it.tool.sentImageOrNull() }
                                .distinctBy { it.toolCallId }
                        }
                        sentImages.forEach { sentImage ->
                            key("sent_img_${sentImage.toolCallId}") {
                                ZoomableAsyncImage(
                                    model = sentImage.localUri,
                                    contentDescription = sentImage.description.ifBlank { null },
                                    onLongClick = onAssistantBubbleClick,
                                    modifier = Modifier
                                        .widthIn(max = 240.dp)
                                        .heightIn(max = 280.dp)
                                        .clip(MaterialTheme.shapes.large),
                                )
                            }
                        }
                    }
                }
            }
 
            is MessagePartBlock.ContentBlock -> key(block.index) {
                val patDisplay = (block.part as? UIMessagePart.Text)?.patDisplayTextOrNull()
                when (val part = block.part) {
                    is UIMessagePart.Text if patDisplay != null -> {
                        EventNoticeBadge(
                            text = patDisplay,
                            icon = HugeIcons.Favourite,
                            tone = EventNoticeTone.PAT,
                        )
                    }

                    is UIMessagePart.Text -> {
                        // 从显示文本中移除[zip:...]标记
                        val displayText = remember(part.text, isAutonomousWake) {
                            part.text.replace(Regex("\\[zip:[^\\]]+\\]", RegexOption.IGNORE_CASE), "")
                        }
                        val autonomousWakeContent = remember(displayText, isAutonomousWake) {
                            if (isAutonomousWake) displayText.toAutonomousWakeDisplayContent() else null
                        }
                        
                        SelectionContainer {
                            Column {
                                if (role != MessageRole.USER && autonomousWakeContent != null) {
                                    val content = autonomousWakeContent
                                    if (content.text.isNotBlank()) {
                                        val renderAssistantText: @Composable () -> Unit = {
                                            MarkdownBlock(
                                                content = content.text.replaceRegexes(
                                                    assistant = assistant,
                                                    scope = AssistantAffectScope.ASSISTANT,
                                                    visual = true,
                                                ),
                                                onClickCitation = handleClickCitation,
                                            )
                                        }
                                        if (displaySettings.showAssistantBubble) {
                                            BubbleSurface(
                                                imagePath = displaySettings.assistantBubbleImagePath,
                                                cornerRadius = displaySettings.bubbleCornerRadius.dp,
                                                color = displaySettings.assistantBubbleColor?.let { it.toComposeColor() }
                                                    ?: MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f),
                                                overlayEnabled = displaySettings.bubbleImageOverlayEnabled,
                                                bubbleAlpha = bubbleAlpha,
                                                isUser = false,
                                                onClick = onAssistantBubbleClick,
                                            ) {
                                                renderAssistantText()
                                            }
                                        } else {
                                            Box(
                                                modifier = if (onAssistantBubbleClick != null) {
                                                    Modifier.clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onClick = onAssistantBubbleClick,
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            ) {
                                                renderAssistantText()
                                            }
                                        }
                                    }
                                    if (content.summary.hasContent) {
                                        BubbleSurface(
                                            imagePath = displaySettings.assistantBubbleImagePath,
                                            cornerRadius = displaySettings.bubbleCornerRadius.dp,
                                            color = displaySettings.assistantBubbleColor?.let { it.toComposeColor() }
                                                ?: MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f),
                                            overlayEnabled = displaySettings.bubbleImageOverlayEnabled,
                                            bubbleAlpha = bubbleAlpha,
                                            isUser = false,
                                            onClick = onAssistantBubbleClick,
                                        ) {
                                            AutonomousWakeSummaryBlock(summary = content.summary)
                                        }
                                    }
                                } else if (role == MessageRole.USER) {
                                    val userTextToRender = displayText
                                    if (assistant?.splitUserBubbleByLine == true) {
                                        // 分气泡: 按用户输入的换行 (\n) 拆成多个独立气泡,
                                        // 拆分逻辑见 splitIntoBubbleSegments (会保护代码块/表格内部的换行)
                                        val bubbleSegments = remember(userTextToRender) {
                                            userTextToRender.splitIntoBubbleSegments()
                                        }
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(splitBubbleSpacing),
                                            horizontalAlignment = Alignment.End,
                                        ) {
                                            if (userTextToRender.isNotBlank()) {
                                                bubbleSegments.fastForEachIndexed { segIndex, segment ->
                                                    key(segIndex) {
                                                        BubbleSurface(
                                                            imagePath = displaySettings.userBubbleImagePath,
                                                            cornerRadius = displaySettings.bubbleCornerRadius.dp,
                                                            color = displaySettings.userBubbleColor?.let { it.toComposeColor() } ?: MaterialTheme.chatUiTokens.userBubbleBg,
                                                            overlayEnabled = displaySettings.bubbleImageOverlayEnabled,
                                                            bubbleAlpha = bubbleAlpha,
                                                            isUser = true,
                                                            onClick = { onUserMessageClick?.invoke() },
                                                        ) {
                                                            MarkdownBlock(
                                                                content = segment.replaceRegexes(
                                                                    assistant = assistant,
                                                                    scope = AssistantAffectScope.USER,
                                                                    visual = true,
                                                                ),
                                                                onClickCitation = handleClickCitation
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            horizontalAlignment = Alignment.End,
                                        ) {
                                            if (userTextToRender.isNotBlank()) {
                                                BubbleSurface(
                                                    imagePath = displaySettings.userBubbleImagePath,
                                                    cornerRadius = displaySettings.bubbleCornerRadius.dp,
                                                    color = displaySettings.userBubbleColor?.let { it.toComposeColor() } ?: MaterialTheme.chatUiTokens.userBubbleBg,
                                                    overlayEnabled = displaySettings.bubbleImageOverlayEnabled,
                                                    bubbleAlpha = bubbleAlpha,
                                                    isUser = true,
                                                    onClick = { onUserMessageClick?.invoke() },
                                                ) {
                                                    MarkdownBlock(
                                                        content = userTextToRender.replaceRegexes(
                                                            assistant = assistant,
                                                            scope = AssistantAffectScope.USER,
                                                            visual = true,
                                                        ),
                                                        onClickCitation = handleClickCitation
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else if (assistant?.splitBubbleByLine == true) {
                                    // 分气泡: 按模型自己写的换行 (\n) 拆成多个独立气泡,
                                    // 拆分逻辑见 splitIntoBubbleSegments (会保护代码块/表格内部的换行)
                                    val bubbleSegments = remember(displayText, assistant) {
                                        displayText.replaceRegexes(
                                            assistant = assistant,
                                            scope = AssistantAffectScope.ASSISTANT,
                                            visual = true,
                                        ).splitIntoBubbleSegments()
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(
                                            if (displaySettings.showAssistantBubble) splitBubbleSpacing else 4.dp,
                                        ),
                                    ) {
                                        bubbleSegments.fastForEachIndexed { segIndex, segment ->
                                            key(segIndex) {
                                                if (displaySettings.showAssistantBubble) {
                                                    BubbleSurface(
                                                        imagePath = displaySettings.assistantBubbleImagePath,
                                                        cornerRadius = displaySettings.bubbleCornerRadius.dp,
                                                        color = displaySettings.assistantBubbleColor?.let { it.toComposeColor() } ?: MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f),
                                                        overlayEnabled = displaySettings.bubbleImageOverlayEnabled,
                                                        bubbleAlpha = bubbleAlpha,
                                                        isUser = false,
                                                        onClick = onAssistantBubbleClick,
                                                    ) {
                                                        MarkdownBlock(
                                                            content = segment,
                                                            onClickCitation = handleClickCitation,
                                                        )
                                                    }
                                                } else {
                                                    MarkdownBlock(
                                                        content = segment,
                                                        onClickCitation = handleClickCitation,
                                                        modifier = Modifier
                                                            .animateContentSize()
                                                            .then(
                                                                if (onAssistantBubbleClick != null) {
                                                                    Modifier.clickable(
                                                                        interactionSource = remember { MutableInteractionSource() },
                                                                        indication = null,
                                                                        onClick = onAssistantBubbleClick,
                                                                    )
                                                                } else {
                                                                    Modifier
                                                                }
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (displaySettings.showAssistantBubble) {
                                        BubbleSurface(
                                            imagePath = displaySettings.assistantBubbleImagePath,
                                            cornerRadius = displaySettings.bubbleCornerRadius.dp,
                                            color = displaySettings.assistantBubbleColor?.let { it.toComposeColor() } ?: MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f),
                                            overlayEnabled = displaySettings.bubbleImageOverlayEnabled,
                                            bubbleAlpha = bubbleAlpha,
                                            isUser = false,
                                            onClick = onAssistantBubbleClick,
                                        ) {
                                            MarkdownBlock(
                                                content = displayText.replaceRegexes(
                                                    assistant = assistant,
                                                    scope = AssistantAffectScope.ASSISTANT,
                                                    visual = true,
                                                ),
                                                onClickCitation = handleClickCitation,
                                            )
                                        }
                                    } else {
                                        MarkdownBlock(
                                            content = displayText.replaceRegexes(
                                                assistant = assistant,
                                                scope = AssistantAffectScope.ASSISTANT,
                                                visual = true,
                                            ),
                                            onClickCitation = handleClickCitation,
                                            modifier = Modifier
                                                .animateContentSize()
                                                .then(
                                                    if (onAssistantBubbleClick != null) {
                                                        Modifier.clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null,
                                                            onClick = onAssistantBubbleClick,
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        )
                                    }
                                }
                                
                            }
                        }
                    }
 
                    is UIMessagePart.Video -> {
                        Surface(
                            tonalElevation = 2.dp,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW)
                                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                intent.data = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    part.url.toUri().toFile()
                                )
                                val chooserIndent = Intent.createChooser(intent, null)
                                context.startActivity(chooserIndent)
                            },
                            modifier = Modifier,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                                Icon(HugeIcons.Video01, null)
                            }
                        }
                    }
 
                    is UIMessagePart.Audio -> {
                        AudioPlayerBubble(url = part.url)
                    }
 
                    is UIMessagePart.VoiceMessage -> {
                        VoiceMessageBubble(
                            voiceMessage = part,
                            isUser = role == MessageRole.USER,
                        )
                    }
 
                    is UIMessagePart.Image -> {
                        val generatedRequest = part.generatedImageRequestOrNull()
                        if (generatedRequest != null) {
                            GeneratedImageCard(
                                image = part,
                                description = generatedRequest.description,
                                status = part.generatedImageStatus() ?: GeneratedImageStatus.PENDING,
                                error = part.metadata?.get("error")?.jsonPrimitive?.content.orEmpty(),
                                onRetry = onGeneratedImageRetry,
                            )
                        } else {
                            val isImageLoading =
                                part.url.isBlank() || part.url.matches(Regex("^data:image/[^;]*;base64,\\s*$"))
                            if (isImageLoading) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .shimmer(isLoading = true)
                                )
                            } else {
                                ZoomableAsyncImage(
                                    model = part.url,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.medium)
                                        .height(72.dp)
                                )
                            }
                        }
                    }
 
                    is UIMessagePart.Document -> {
                        Surface(
                            tonalElevation = 2.dp,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW)
                                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                intent.data = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    part.url.toUri().toFile()
                                )
                                val chooserIndent = Intent.createChooser(intent, null)
                                context.startActivity(chooserIndent)
                            },
                            modifier = Modifier,
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            ProvideTextStyle(MaterialTheme.typography.labelSmall) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    when (part.mime) {
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> {
                                            Icon(
                                                painter = painterResource(R.drawable.docx),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
 
                                        "application/pdf" -> {
                                            Icon(
                                                painter = painterResource(R.drawable.pdf),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
 
                                        else -> {
                                            Icon(
                                                imageVector = HugeIcons.File02,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
 
                                    Text(
                                        text = part.fileName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 200.dp)
                                    )
                                }
                            }
                        }
                    }

                    is UIMessagePart.Tool -> {
                        val patText = part.patDisplayTextOrNull()
                        val ttsText = part.ttsTextOrNull()
                        when {
                            patText != null -> {
                                EventNoticeBadge(
                                    text = patText,
                                    icon = HugeIcons.Favourite,
                                    tone = EventNoticeTone.PAT,
                                )
                            }

                            ttsText != null -> {
                                AiVoiceBubble(
                                    text = ttsText,
                                    cornerRadius = displaySettings.bubbleCornerRadius.dp,
                                    color = displaySettings.assistantBubbleColor?.let { it.toComposeColor() }
                                        ?: MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f),
                                    bubbleAlpha = bubbleAlpha,
                                    onBubbleClick = onAssistantBubbleClick,
                                )
                            }
                        }
                    }

                    else -> {
                        // Skip unknown part types (e.g., deprecated ToolCall, ToolResult, Search)
                    }
                }
            }
        }
    }
 
    if (role == MessageRole.ASSISTANT) {
        val radioRecordings = remember(parts) {
            parts.filterIsInstance<UIMessagePart.Tool>().mapNotNull { it.radioRecordingOrNull() }
                .distinctBy { it.id }
        }
        radioRecordings.forEach { recording ->
            key(recording.id) { RadioRecordingCard(recording, recording.id in supersededRadioIds) }
        }
        val melodies = remember(parts) {
            parts.filterIsInstance<UIMessagePart.Tool>().mapNotNull { it.generatedMelodyOrNull() }.distinctBy { it.id }
        }
        if (melodies.isNotEmpty()) {
            val studio = koinInject<StudioStore>()
            melodies.forEach { melody ->
                key(melody.id) {
                    val subtitle = listOfNotNull(
                        melody.instrument.takeIf { it.isNotBlank() },
                        melody.bpm?.let { "$it BPM" },
                        "灵动乐坊",
                    ).joinToString(" · ")
                    AudioPlayerBubble(
                        url = melody.id,
                        resolveUrl = { studio.melodyAudioUri(melody.id) },
                        title = melody.title,
                        subtitle = subtitle,
                        headerIcon = HugeIcons.AudioWave01,
                    )
                }
            }
        }
    }

    // Annotations (always rendered at the end; 压缩摘要标记不参与引用展示)
    val displayedAnnotations = annotations.filter { it !is UIMessageAnnotation.CompressionSummary }
    if (displayedAnnotations.isNotEmpty()) {
        Column(
            modifier = Modifier.animateContentSize(),
        ) {
            var expand by remember { mutableStateOf(false) }
            if (expand) {
                ProvideTextStyle(
                    MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.extendColors.gray8.copy(alpha = 0.65f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .drawWithContent {
                                drawContent()
                                drawRoundRect(
                                    color = contentColor.copy(alpha = 0.2f),
                                    size = Size(width = 10f, height = size.height),
                                )
                            }
                            .padding(start = 16.dp)
                            .padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        displayedAnnotations.fastForEachIndexed { index, annotation ->
                            when (annotation) {
                                is UIMessageAnnotation.UrlCitation -> {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Favicon(annotation.url, modifier = Modifier.size(20.dp))
                                        Text(
                                            text = buildAnnotatedString {
                                                append("${index + 1}. ")
                                                withLink(LinkAnnotation.Url(annotation.url)) {
                                                    append(annotation.title.urlDecode())
                                                }
                                            }
                                        )
                                    }
                                }

                                // 引用展示块不会包含压缩摘要标记, 此分支仅为 when 穷尽性
                                is UIMessageAnnotation.CompressionSummary -> {}
                            }
                        }
                    }
                }
            }
            TextButton(
                onClick = {
                    expand = !expand
                }
            ) {
                Text(stringResource(R.string.citations_count, displayedAnnotations.size))
            }
        }
    }
 
    // 工作区文件 chip: assistant 消息下方展示被 workspace_write_file/
    // workspace_edit_file 写入/编辑的文件, 点击可导出/分享。
    // 仅在归属工作区的 assistant 消息中渲染, 不影响用户消息和其它布局。
    if (role == MessageRole.ASSISTANT) {
        EditedFilesList(parts = parts, assistant = assistant)
    }
}

@Composable
private fun GeneratedImageCard(
    image: UIMessagePart.Image,
    description: String,
    status: GeneratedImageStatus,
    error: String,
    onRetry: (() -> Unit)?,
) {
    ChatFrostedCardSurface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (status == GeneratedImageStatus.SUCCEEDED && image.url.isNotBlank()) {
                ZoomableAsyncImage(
                    model = image.url,
                    contentDescription = description,
                    modifier = Modifier.clip(MaterialTheme.shapes.medium).height(240.dp),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .shimmer(isLoading = status == GeneratedImageStatus.PENDING),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (status == GeneratedImageStatus.PENDING) "正在生成图片…" else "图片生成失败")
                }
            }
            Text(description, style = MaterialTheme.typography.bodyMedium)
            if (status == GeneratedImageStatus.FAILED && error.isNotBlank()) {
                Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (status == GeneratedImageStatus.FAILED && onRetry != null) {
                TextButton(onClick = onRetry) { Text("重试") }
            }
        }
    }
}

private enum class EventNoticeTone {
    WAKE,
    PAT,
    PLUGIN,
}

private data class EventNoticeColors(
    val container: Color,
    val border: Color,
    val icon: Color,
    val text: Color,
)

private fun pluginEventIcon(pluginId: String, action: String): ImageVector = when (pluginId) {
    CALENDAR_DAY_EVENT_SOURCE -> HugeIcons.Calendar03
    DAILY_CHECKIN_PLUGIN_ID -> HugeIcons.Tick01
    STAR_GARDEN_PLUGIN_ID -> when (action) {
        "focus_start", "focus_pause", "focus_resume", "focus_stop" -> HugeIcons.Clock02
        else -> HugeIcons.Sparkles
    }
    else -> HugeIcons.Sparkles
}

@Composable
private fun EventNoticeBadge(
    text: String,
    icon: ImageVector,
    tone: EventNoticeTone,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val colors = when (tone) {
        EventNoticeTone.WAKE -> EventNoticeColors(
            container = tokens.sysPillBg,
            border = tokens.hairlineBorder,
            icon = tokens.accentHighlight,
            text = colorScheme.onSurfaceVariant,
        )
        EventNoticeTone.PAT -> EventNoticeColors(
            container = colorScheme.secondaryContainer.copy(alpha = 0.65f),
            border = tokens.hairlineBorder,
            icon = tokens.accentHighlight,
            text = colorScheme.onSurfaceVariant,
        )
        EventNoticeTone.PLUGIN -> EventNoticeColors(
            container = tokens.sysPillBg,
            border = tokens.hairlineBorder,
            icon = tokens.accentHighlight,
            text = colorScheme.onSurfaceVariant,
        )
    }
    Box(
        modifier = modifier.padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        val pillShape = RoundedCornerShape(50)
        Box(
            modifier = Modifier.wallpaperFrostedSurface(
                shape = pillShape,
                tintColor = colors.container,
                borderBrush = tokens.glassBorderBrush,
                shadowColor = tokens.glassShadowColor,
                borderWidth = 0.75.dp,
                shadowElevation = 2.dp,
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = colors.icon,
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun InsightNoticeCard(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier.padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 220.dp, max = 320.dp)
                .wallpaperFrostedSurface(
                    shape = shape,
                    tintColor = tokens.cardSurface,
                    borderBrush = tokens.glassBorderBrush,
                    shadowColor = tokens.glassShadowColor,
                    borderWidth = 0.85.dp,
                    shadowElevation = 3.dp,
                )
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier = Modifier.size(34.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.coverBg,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = HugeIcons.BookOpen01,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = tokens.coverFg,
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onClick != null) {
                    Icon(
                        imageVector = HugeIcons.ArrowRight01,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = tokens.subtleAction,
                    )
                }
            }
        }
    }
}

private fun directionalBubbleShape(
    isUser: Boolean,
    cornerRadius: Dp,
): RoundedCornerShape {
    val directionCorner = (cornerRadius * 0.25f).coerceIn(2.dp, 4.dp).coerceAtMost(cornerRadius)
    return if (isUser) {
        RoundedCornerShape(
            topStart = cornerRadius,
            topEnd = directionCorner,
            bottomEnd = cornerRadius,
            bottomStart = cornerRadius,
        )
    } else {
        RoundedCornerShape(
            topStart = directionCorner,
            topEnd = cornerRadius,
            bottomEnd = cornerRadius,
            bottomStart = cornerRadius,
        )
    }
}

private fun Modifier.chatBubbleWidthLimit(): Modifier =
    widthIn(max = 640.dp).layout { measurable, constraints ->
        val maxWidth = (constraints.maxWidth * 0.88f).toInt().coerceAtLeast(constraints.minWidth)
        val bubble = measurable.measure(constraints.copy(maxWidth = maxWidth))
        layout(bubble.width, bubble.height) {
            bubble.placeRelative(0, 0)
        }
    }

@Composable
private fun BubbleSurface(
    imagePath: String,
    cornerRadius: Dp,
    color: Color,
    overlayEnabled: Boolean,
    bubbleAlpha: Float,
    isUser: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val shape = directionalBubbleShape(isUser = isUser, cornerRadius = cornerRadius)
    val effectiveTint = color.copy(alpha = color.alpha * bubbleAlpha)
    val contentColor = contentColorFor(color.copy(alpha = 1f))
    val hasImage = imagePath.isNotBlank() && java.io.File(imagePath).exists()
    if (hasImage) {
        Box(
            modifier = Modifier
                .chatBubbleWidthLimit()
                .animateContentSize()
                .shadow(
                    elevation = 3.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = tokens.glassShadowColor,
                    spotColor = tokens.glassShadowColor,
                )
                .clip(shape)
                .border(0.75.dp, tokens.glassBorderBrush, shape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        ) {
            AsyncImage(
                model = imagePath,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            if (overlayEnabled) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(effectiveTint)
                )
            }
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Column(modifier = Modifier.padding(8.dp)) { content() }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .chatBubbleWidthLimit()
                .animateContentSize()
                .wallpaperFrostedSurface(
                    shape = shape,
                    tintColor = color,
                    transparency = 1f - bubbleAlpha,
                    borderBrush = tokens.glassBorderBrush,
                    shadowColor = tokens.glassShadowColor,
                    borderWidth = 0.75.dp,
                    shadowElevation = 3.dp,
                )
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Column(modifier = Modifier.padding(8.dp)) { content() }
            }
        }
    }
}
 
private fun formatAudioDuration(seconds: Int): String {
    val safeSec = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", safeSec / 60, safeSec % 60)
}

@Composable
private fun AudioWaveformBar(
    bars: List<Float>,
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    minBarHeightRatio: Float = 0.16f,
    onSeekFraction: ((Float) -> Unit)? = null,
) {
    val latestSeek by rememberUpdatedState(onSeekFraction)
    Canvas(
        modifier = modifier
            .then(
                if (onSeekFraction != null) {
                    Modifier
                        .pointerInput(bars.size) {
                            detectTapGestures { offset ->
                                if (size.width > 0) {
                                    latestSeek?.invoke((offset.x / size.width).coerceIn(0f, 1f))
                                }
                            }
                        }
                        .pointerInput(bars.size) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                if (size.width > 0) {
                                    latestSeek?.invoke((change.position.x / size.width).coerceIn(0f, 1f))
                                }
                            }
                        }
                } else {
                    Modifier
                }
            )
    ) {
        val barCount = bars.size
        if (barCount == 0) return@Canvas
        val barWidth = 2.dp.toPx()
        val gap = ((size.width - barWidth * barCount) / (barCount - 1).coerceAtLeast(1)).coerceAtLeast(1f)
        val clampedProgress = progress.coerceIn(0f, 1f)
        val playedBarCount = (clampedProgress * barCount).toInt()

        bars.forEachIndexed { index, barRatio ->
            val barHeight = size.height * barRatio.coerceIn(minBarHeightRatio, 1f)
            val x = index * (barWidth + gap)
            val y = (size.height - barHeight) / 2f
            drawRoundRect(
                color = if (index < playedBarCount) activeColor else inactiveColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
private fun SlimAudioProgressBar(
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    onSeekFraction: ((Float) -> Unit)? = null,
) {
    val latestSeek by rememberUpdatedState(onSeekFraction)
    Canvas(
        modifier = modifier.then(
            if (onSeekFraction != null) {
                Modifier
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            if (size.width > 0) {
                                latestSeek?.invoke((offset.x / size.width).coerceIn(0f, 1f))
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (size.width > 0) {
                                latestSeek?.invoke((change.position.x / size.width).coerceIn(0f, 1f))
                            }
                        }
                    }
            } else {
                Modifier
            }
        )
    ) {
        val trackHeight = 3.dp.toPx()
        val top = (size.height - trackHeight) / 2f
        val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
        drawRoundRect(
            color = inactiveColor,
            topLeft = Offset(0f, top),
            size = Size(size.width, trackHeight),
            cornerRadius = radius,
        )
        val fillWidth = size.width * progress.coerceIn(0f, 1f)
        if (fillWidth > 0f) {
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, top),
                size = Size(fillWidth, trackHeight),
                cornerRadius = radius,
            )
        }
    }
}

internal class AudioPlaybackControls(
    val playing: Boolean,
    val loading: Boolean,
    val position: Int,
    val duration: Int,
    val error: String?,
    val toggle: () -> Unit,
    val seek: ((Float) -> Unit)?,
)

@Composable
@Suppress("UnusedCrossTarget")
internal fun AudioPlayerBubble(
    url: String,
    resolveUrl: (suspend () -> String)? = null,
    title: String? = null,
    subtitle: String? = null,
    headerIcon: ImageVector? = null,
    controls: AudioPlaybackControls? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    var isPlaying by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var durationMs by remember { mutableIntStateOf(0) }
    var currentMs by remember { mutableIntStateOf(0) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }

    val waveformBars = remember(url) {
        val rnd = java.util.Random(url.hashCode().toLong())
        List(32) { 0.20f + rnd.nextFloat() * 0.80f }
    }

    val progress = if (durationMs > 0) (currentMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    DisposableEffect(url) {
        onDispose {
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            mediaPlayer?.let {
                if (it.isPlaying) {
                    currentMs = it.currentPosition
                }
            }
            kotlinx.coroutines.delay(60)
        }
    }

    val hasHeader = !title.isNullOrBlank()
    val seekToFraction: ((Float) -> Unit)? = if (isPrepared && durationMs > 0) {
        { fraction ->
            val targetMs = (fraction * durationMs).toInt().coerceIn(0, durationMs)
            currentMs = targetMs
            runCatching { mediaPlayer?.seekTo(targetMs) }
        }
    } else {
        null
    }

    val onPlayPauseClick: () -> Unit = {
        if (isPlaying) {
            mediaPlayer?.pause()
            isPlaying = false
        } else if (mediaPlayer == null || !isPrepared) {
            isLoading = true
            playbackError = null
            scope.launch {
                try {
                    val source = resolveUrl?.invoke() ?: url
                    val mp = MediaPlayer()
                    try {
                        mp.setDataSource(context, source.toUri())
                        mp.prepare()
                        durationMs = mp.duration
                        mp.setOnCompletionListener {
                            isPlaying = false
                            currentMs = 0
                        }
                        mp.start()
                        mediaPlayer = mp
                        isPrepared = true
                        isPlaying = true
                    } catch (error: Exception) {
                        mp.release()
                        throw error
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    if (resolveUrl != null) playbackError = error.message ?: "无法播放乐曲"
                } finally {
                    isLoading = false
                }
            }
        } else {
            mediaPlayer?.start()
            isPlaying = true
        }
    }

    val displayPlaying = controls?.playing ?: isPlaying
    val displayLoading = controls?.loading ?: isLoading
    val displayPosition = controls?.position ?: currentMs
    val displayDuration = controls?.duration ?: durationMs
    val displayProgress = if (controls == null) progress else
        (displayPosition.toFloat() / displayDuration.coerceAtLeast(1)).coerceIn(0f, 1f)
    val displayError = if (controls == null) playbackError else controls.error
    val displayPrepared = controls != null || isPrepared
    val displaySeek = if (controls == null) seekToFraction else controls.seek
    val displayToggle = controls?.toggle ?: onPlayPauseClick

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val cardShape = RoundedCornerShape(18.dp)
        Box(
            modifier = Modifier
                .width(252.dp)
                .wallpaperFrostedSurface(
                    shape = cardShape,
                    tintColor = tokens.cardSurface,
                    borderBrush = tokens.glassBorderBrush,
                    shadowColor = tokens.glassShadowColor,
                    borderWidth = 0.75.dp,
                    shadowElevation = 3.dp,
                ),
        ) {
            if (hasHeader) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.coverBg,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = headerIcon ?: HugeIcons.AudioWave01,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = tokens.coverFg,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = title.orEmpty(),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !displayLoading, onClick = displayToggle),
                            shape = CircleShape,
                            color = tokens.accentButtonBg,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (displayLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = tokens.accentButtonFg,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (displayPlaying) HugeIcons.Pause else HugeIcons.Play,
                                        contentDescription = if (displayPlaying) "Pause" else "Play",
                                        tint = tokens.accentButtonFg,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SlimAudioProgressBar(
                            progress = displayProgress,
                            activeColor = tokens.accentHighlight,
                            inactiveColor = tokens.waveInactive,
                            modifier = Modifier
                                .weight(1f)
                                .height(14.dp),
                            onSeekFraction = displaySeek,
                        )
                        Text(
                            text = "${formatAudioDuration(displayPosition / 1000)} / ${formatAudioDuration(displayDuration / 1000)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = tokens.subtleAction,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !displayLoading, onClick = displayToggle),
                        shape = CircleShape,
                        color = tokens.accentButtonBg,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (displayLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = tokens.accentButtonFg,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = if (displayPlaying) HugeIcons.Pause else HugeIcons.Play,
                                    contentDescription = if (displayPlaying) "Pause" else "Play",
                                    tint = tokens.accentButtonFg,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    AudioWaveformBar(
                        bars = waveformBars,
                        progress = displayProgress,
                        activeColor = tokens.accentHighlight,
                        inactiveColor = tokens.waveInactive,
                        modifier = Modifier
                            .weight(1f)
                            .height(20.dp),
                        onSeekFraction = displaySeek,
                    )
                    val displaySec = if (displayPrepared && (displayPlaying || displayPosition > 0)) {
                        displayPosition / 1000
                    } else {
                        displayDuration / 1000
                    }
                    Text(
                        text = formatAudioDuration(displaySec),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = tokens.subtleAction,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
        displayError?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.error,
            )
        }
    }
}

@Composable
private fun AiVoiceBubble(
    text: String,
    cornerRadius: Dp,
    color: Color,
    bubbleAlpha: Float,
    onBubbleClick: (() -> Unit)? = null,
) {
    val ttsState = LocalTTSState.current
    val eventBus: AppEventBus = koinInject()
    val scope = rememberCoroutineScope()
    val playbackState by ttsState.playbackState.collectAsState()
    val isSpeaking by ttsState.isSpeaking.collectAsState()
    val tokens = MaterialTheme.chatUiTokens
    var isThisBubbleActive by remember(text) { mutableStateOf(false) }
    var transcriptExpanded by remember(text) { mutableStateOf(false) }

    LaunchedEffect(playbackState.status, isSpeaking) {
        if (!isSpeaking && playbackState.status == PlaybackStatus.Idle) {
            isThisBubbleActive = false
        }
    }

    val isPlaying = isThisBubbleActive && playbackState.status == PlaybackStatus.Playing
    val progress = if (isThisBubbleActive && playbackState.durationMs > 0) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    val waveformBars = remember(text) {
        val rnd = java.util.Random(text.hashCode().toLong())
        List(36) { 0.22f + rnd.nextFloat() * 0.78f }
    }
    val remainingSec = if (isThisBubbleActive && isSpeaking && playbackState.durationMs > 0) {
        ((playbackState.durationMs - playbackState.positionMs) / 1000).toInt().coerceAtLeast(0)
    } else {
        (text.length / 5).coerceAtLeast(1)
    }

    val shape = directionalBubbleShape(isUser = false, cornerRadius = cornerRadius)

    Box(
        modifier = Modifier
            .chatBubbleWidthLimit()
            .animateContentSize()
            .wallpaperFrostedSurface(
                shape = shape,
                tintColor = color,
                transparency = 1f - bubbleAlpha,
                borderBrush = tokens.glassBorderBrush,
                shadowColor = tokens.glassShadowColor,
                borderWidth = 0.75.dp,
                shadowElevation = 3.dp,
            )
            .then(if (onBubbleClick != null) Modifier.clickable(onClick = onBubbleClick) else Modifier),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (isThisBubbleActive) {
                                when (playbackState.status) {
                                    PlaybackStatus.Playing -> ttsState.pause()
                                    else -> if (isSpeaking) ttsState.resume() else scope.launch {
                                        eventBus.emit(AppEvent.Speak(text))
                                    }
                                }
                            } else {
                                isThisBubbleActive = true
                                scope.launch { eventBus.emit(AppEvent.Speak(text)) }
                            }
                        },
                    shape = CircleShape,
                    color = tokens.accentButtonBg,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) HugeIcons.Pause else HugeIcons.Play,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = tokens.accentButtonFg,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                AudioWaveformBar(
                    bars = waveformBars,
                    progress = progress,
                    activeColor = tokens.accentHighlight,
                    inactiveColor = tokens.waveInactive,
                    minBarHeightRatio = 0.22f,
                    modifier = Modifier
                        .weight(1f)
                        .height(20.dp),
                )
                Text(
                    text = formatAudioDuration(remainingSec),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = tokens.subtleAction,
                    textAlign = TextAlign.End,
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
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun VoiceMessageBubble(
    voiceMessage: UIMessagePart.VoiceMessage,
    isUser: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val displaySettings = LocalDisplaySettings.current
    val bubbleAlpha = 1f - displaySettings.chatBubbleTransparency / 100f
    var currentMs by remember(voiceMessage.url) { mutableIntStateOf(0) }
    var totalMs by remember(voiceMessage.url) { mutableIntStateOf(0) }
    var mediaPlayer by remember(voiceMessage.url) { mutableStateOf<MediaPlayer?>(null) }
    var transcriptExpanded by remember(voiceMessage.transcript) { mutableStateOf(false) }
    val isPlaying = mediaPlayer != null

    val durationSec = (voiceMessage.duration / 1000).coerceAtLeast(1)
    val waveformBars = remember(voiceMessage.url) {
        val rnd = java.util.Random(voiceMessage.url.hashCode().toLong())
        List(20) { 0.22f + rnd.nextFloat() * 0.78f }
    }
    val progress = if (isPlaying && totalMs > 0) (currentMs.toFloat() / totalMs).coerceIn(0f, 1f) else 0f

    fun stopPlayback(player: MediaPlayer) {
        if (mediaPlayer !== player) return
        mediaPlayer = null
        currentMs = 0
        player.release()
    }

    DisposableEffect(voiceMessage.url) {
        onDispose { mediaPlayer?.let(::stopPlayback) }
    }

    LaunchedEffect(mediaPlayer) {
        val player = mediaPlayer ?: return@LaunchedEffect
        while (mediaPlayer === player) {
            currentMs = player.currentPosition
            kotlinx.coroutines.delay(50)
        }
    }

    val rawContainerColor = if (isUser) {
        displaySettings.userBubbleColor?.let { it.toComposeColor() } ?: tokens.userBubbleBg
    } else {
        displaySettings.assistantBubbleColor?.let { it.toComposeColor() } ?: colorScheme.surfaceContainerHigh.copy(alpha = 0.62f)
    }
    val contentColor = if (isUser) colorScheme.onPrimaryContainer else colorScheme.onSurface
    val playBtnBg = if (isUser) tokens.userVoiceBtnBg else tokens.accentButtonBg
    val playBtnFg = if (isUser) tokens.userVoiceBtnFg else tokens.accentButtonFg
    val playBtnBorder = if (isUser) BorderStroke(0.9.dp, tokens.glassBorderBrush) else null
    val shape = directionalBubbleShape(isUser = isUser, cornerRadius = displaySettings.bubbleCornerRadius.dp)

    Box(
        modifier = Modifier
            .chatBubbleWidthLimit()
            .animateContentSize()
            .wallpaperFrostedSurface(
                shape = shape,
                tintColor = rawContainerColor,
                transparency = 1f - bubbleAlpha,
                borderBrush = tokens.glassBorderBrush,
                shadowColor = tokens.glassShadowColor,
                borderWidth = 0.75.dp,
                shadowElevation = 3.dp,
            ),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.clickable {
                        val player = mediaPlayer
                        if (player != null) {
                            stopPlayback(player)
                        } else {
                            val newPlayer = MediaPlayer()
                            try {
                                newPlayer.setDataSource(voiceMessage.url)
                                newPlayer.prepare()
                                totalMs = newPlayer.duration
                                newPlayer.setOnCompletionListener(::stopPlayback)
                                newPlayer.setOnErrorListener { failedPlayer, _, _ ->
                                    stopPlayback(failedPlayer)
                                    true
                                }
                                newPlayer.start()
                                mediaPlayer = newPlayer
                            } catch (_: Exception) {
                                newPlayer.release()
                            }
                        }
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(30.dp),
                        shape = CircleShape,
                        color = playBtnBg,
                        border = playBtnBorder,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) HugeIcons.Stop else HugeIcons.Play,
                                contentDescription = if (isPlaying) "Stop" else "Play",
                                tint = playBtnFg,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    AudioWaveformBar(
                        bars = waveformBars,
                        progress = progress,
                        activeColor = tokens.accentHighlight,
                        inactiveColor = tokens.waveInactive,
                        minBarHeightRatio = 0.22f,
                        onSeekFraction = if (isPlaying && totalMs > 0) {
                            { fraction ->
                                val targetMs = (fraction * totalMs).toInt()
                                mediaPlayer?.seekTo(targetMs.toLong(), MediaPlayer.SEEK_CLOSEST)
                            }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .width(84.dp)
                            .height(20.dp),
                    )
                    Text(
                        text = "${durationSec}″",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = tokens.subtleAction,
                    )
                }
                if (voiceMessage.transcript.isNotBlank()) {
                    VoiceTranscriptToggleButton(
                        expanded = transcriptExpanded,
                        onClick = { transcriptExpanded = !transcriptExpanded },
                    )
                }
            }
            VoiceTranscriptSection(
                transcript = voiceMessage.transcript,
                expanded = transcriptExpanded,
                contentColor = contentColor.copy(alpha = 0.84f),
            )
        }
    }
}


@Composable
internal fun VoiceTranscriptToggleButton(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.chatUiTokens
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessHigh),
        label = "transcriptToggleScale",
    )
    val bgColor by animateColorAsState(
        targetValue = if (expanded) {
            tokens.accentHighlight.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "transcriptToggleBg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (expanded) tokens.accentHighlight else tokens.subtleAction,
        animationSpec = tween(durationMillis = 180),
        label = "transcriptToggleTint",
    )

    Box(
        modifier = modifier
            .size(26.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = HugeIcons.Subtitle,
            contentDescription = if (expanded) "收起转写" else "展开转写",
            tint = iconTint,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
internal fun VoiceTranscriptSection(
    transcript: String,
    expanded: Boolean,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    if (transcript.isBlank()) return
    val tokens = MaterialTheme.chatUiTokens
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180, delayMillis = 40)),
        exit = shrinkVertically(tween(180, easing = FastOutSlowInEasing)) + fadeOut(tween(120)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(7.dp))
            HorizontalDivider(
                thickness = 0.6.dp,
                color = tokens.hairlineDivider,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = transcript,
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 19.sp,
                color = contentColor,
            )
        }
    }
}
