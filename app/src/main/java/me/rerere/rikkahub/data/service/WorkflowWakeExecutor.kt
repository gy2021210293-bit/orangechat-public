/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import me.rerere.ai.core.MessageRole
import me.rerere.ai.core.Tool
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.Provider
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.ProviderSetting
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.handleMessageChunk
import me.rerere.ai.ui.limitContext
import me.rerere.rikkahub.CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID
import me.rerere.rikkahub.R
import me.rerere.rikkahub.RouteActivity
import me.rerere.rikkahub.data.ai.insertTurnReferenceContexts
import me.rerere.rikkahub.data.ai.JumpTagHandler
import me.rerere.rikkahub.data.ai.simulatedThoughtPolicy
import me.rerere.rikkahub.data.ai.userPromptName
import me.rerere.rikkahub.data.ai.withRecentSimulatedThoughtsInContext
import me.rerere.rikkahub.data.ai.withOmittedToolInteractions
import me.rerere.rikkahub.data.ai.replaceGeneratedImagesWithDescriptions
import me.rerere.rikkahub.data.ai.replaceUserStickersWithNames
import me.rerere.rikkahub.data.ai.tools.ToolInvocationContext
import me.rerere.rikkahub.data.ai.tools.ToolSurfaceBuilder
import me.rerere.rikkahub.data.ai.tools.WORKSPACE_DELEGATE
import me.rerere.rikkahub.data.ai.tools.withPluginOperationEventsInContext
import me.rerere.rikkahub.data.ai.transformers.Base64ImageToLocalFileTransformer
import me.rerere.rikkahub.data.ai.transformers.DocumentAsPromptTransformer
import me.rerere.rikkahub.data.ai.transformers.OcrTransformer
import me.rerere.rikkahub.data.ai.transformers.OutputMessageTransformer
import me.rerere.rikkahub.data.ai.transformers.PromptInjectionTransformer
import me.rerere.rikkahub.data.ai.transformers.RegexOutputTransformer
import me.rerere.rikkahub.data.ai.transformers.TemplateTransformer
import me.rerere.rikkahub.data.ai.transformers.ThinkTagTransformer
import me.rerere.rikkahub.data.ai.transformers.ThoughtTagTransformer
import me.rerere.rikkahub.data.ai.transformers.PatTagTransformer
import me.rerere.rikkahub.data.ai.tools.toPatDisplayText
import me.rerere.rikkahub.data.ai.transformers.TimeReminderTransformer
import me.rerere.rikkahub.data.ai.transformers.onGenerationFinish
import me.rerere.rikkahub.data.ai.transformers.transforms
import me.rerere.rikkahub.data.ai.transformers.visualTransforms
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.findModelById
import me.rerere.rikkahub.data.datastore.findProvider
import me.rerere.rikkahub.data.datastore.getCurrentAssistant
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.rikkahub.data.model.Conversation
import me.rerere.rikkahub.data.model.MemoryMode
import me.rerere.rikkahub.data.model.toMessageNode
import me.rerere.rikkahub.data.repository.ConversationRepository
import me.rerere.rikkahub.data.repository.MemoryRepository
import me.rerere.rikkahub.data.ai.desire.DesireRepository
import me.rerere.rikkahub.data.ai.desire.AutonomousWakeTranscript
import me.rerere.rikkahub.data.ai.desire.AutonomousWakePolicy
import me.rerere.rikkahub.data.ai.desire.AutonomousToolReplayPolicy
import me.rerere.rikkahub.data.ai.buildConversationGenerationParams
import me.rerere.rikkahub.data.ai.shouldWaitForToolInput
import me.rerere.rikkahub.data.ai.withWorkspaceToolTarget
import me.rerere.rikkahub.data.ai.desire.defaultAutonomousWakeActivityGuide
import me.rerere.rikkahub.data.memory.v1.MemoryConstants
import me.rerere.rikkahub.data.memory.v1.MemoryRepositoryV1
import me.rerere.rikkahub.data.memory.v1.MemoryRecallService
import me.rerere.rikkahub.plugin.provider.PluginToolProvider
import me.rerere.rikkahub.service.ChatService
import me.rerere.rikkahub.ui.hooks.readStringPreference
import me.rerere.rikkahub.utils.sendNotification
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import kotlin.coroutines.coroutineContext
import kotlin.uuid.Uuid

/**
 * 工作流 AI 唤醒执行器。
 *
 * 核心设计：直接在调用方当前协程上下文（即已处于受保护状态的 [WorkflowExecutionService] 前台服务内）
 * 执行大模型推理、外置记忆保存和系统通知投递。
 *
 * 彻底消除 Android 12+ 深度 Doze 下二次后台启动前台服务的限制与被拒风险。
 */
internal fun refreshAutonomousWakeThought(message: UIMessage, template: UIMessage, marker: String, thought: String): UIMessage {
    val line = if (thought.isBlank()) "" else
        "【灵感拾遗】（上轮曾闪过的一个想法，仅供参考，随时可以彻底放下它，优先从 5 个新方向自由探索）：$thought"
    return message.copy(parts = template.parts.map { part ->
        if (part is UIMessagePart.Text) part.copy(text = part.text.replace(marker, line)) else part
    })
}

object WorkflowWakeExecutor : KoinComponent {
    private const val TAG = "WorkflowWakeExecutor"
    private const val MAX_TOOL_STEPS = 5

    private val settingsStore: SettingsStore by inject()
    private val stickerRepository: StickerRepository by inject()
    private val conversationRepository: ConversationRepository by inject()
    private val dynamicContextProvider: DynamicContextProvider by inject()
    private val memoryRepository: MemoryRepository by inject()
    private val providerManager: ProviderManager by inject()
    private val templateTransformer: TemplateTransformer by inject()
    private val workspaceRepository: me.rerere.rikkahub.data.repository.WorkspaceRepository by inject()
    private val pluginToolProvider: PluginToolProvider by inject()
    private val toolSurfaceBuilder: ToolSurfaceBuilder by inject()
    private val json: kotlinx.serialization.json.Json by inject()
    private val chatService: ChatService by inject()
    private val desireRepository: DesireRepository by inject()
    private val affectiveRepository: me.rerere.rikkahub.data.ai.affect.AffectiveRepository by inject()
    private val memoryRepositoryV1: MemoryRepositoryV1 by inject()
    private val memoryRecallService: MemoryRecallService by inject()
    private val autonomousWakeScheduler: me.rerere.rikkahub.data.ai.desire.AutonomousWakeScheduler by inject()
    private val conversationJumpNavigator: me.rerere.rikkahub.service.ConversationJumpNavigator by inject()

    data class WakeExecutionReport(
        val delivered: Boolean,
        val replyText: String,
        val conversationId: String,
        val messageId: String?,
    )

    fun sanitizeWakeReasonForPrompt(rawReason: String): String {
        var reason = rawReason
            .removePrefix("user_defer：")
            .removePrefix("user_defer:")
            .removePrefix("default：")
            .removePrefix("default:")
            .removePrefix("autonomous：")
            .removePrefix("autonomous:")
            .removePrefix("item：")
            .removePrefix("item:")
        reason = reason
            .replace(Regex("用户(?:连续)?发?消息仅避让\\d+分钟[；;]?\\s*"), "")
            .replace(Regex("工作流唤醒前后15分钟避让[；;]?\\s*"), "")
            .replace(Regex("[；;]?\\s*避开工作流唤醒前后15分钟"), "")
            .trim()
        return reason.ifBlank { "常规自主漫游" }
    }

    suspend fun executeAutonomousWake(
        context: Context,
        assistantId: String,
        scheduledAt: Long,
        planVersion: Long,
        wakeReason: String,
        isRetry: Boolean = false,
    ): Result<me.rerere.rikkahub.data.ai.desire.WakeDecision> {
        val runId = Uuid.random().toString()
        val startedAt = System.currentTimeMillis()
        var activeConversationId: Uuid? = null
        var browserSessionId: String? = null
        autonomousWakeScheduler.recordDiagnostic(assistantId, "执行器已进入，读取已保存的设置")
        val settings = settingsStore.settingsFlowRaw.first()
        val assistant = settings.assistants.firstOrNull { it.id.toString() == assistantId }
            ?: return Result.failure(IllegalStateException("Assistant not found"))
        if (!assistant.autonomousWakeEnabled) return Result.failure(IllegalStateException("Autonomous wake is disabled"))
        return try {
            runCatchingCancellable {
            val recentConversations = conversationRepository.getRecentConversations(assistant.id, limit = 5)
            check(awaitAssistantIdle(recentConversations.map { it.id }, 8 * 60 * 1000L)) {
                "等待聊天空闲超时"
            }
            val lastOpenedId = context.readStringPreference("lastConversationId")
                ?.let { Uuid.parseOrNull(it) }
            val lastOpenedConversation = lastOpenedId
                ?.let { conversationRepository.getConversationById(it) }
                ?.takeIf { it.assistantId == assistant.id }
            val conversation = lastOpenedConversation
                ?: conversationRepository.getRecentConversations(assistant.id, limit = 1)
                    .firstOrNull()?.let { conversationRepository.getConversationById(it.id) }
            val assistant = conversation?.workspaceId?.let { assistant.copy(workspaceId = it) } ?: assistant
            val targetConversationId = conversation?.id ?: Uuid.random()
            val generationJob = coroutineContext[Job] ?: error("Autonomous wake has no coroutine Job")
            check(chatService.getOrCreateSession(targetConversationId).tryClaimGeneration(generationJob)) {
                "会话开始了新的生成"
            }
            activeConversationId = targetConversationId
            chatService.addConversationReference(targetConversationId)
            val wakeModelId = assistant.autonomousWakeModelId
            val model = if (wakeModelId == null) {
                chatService.selectRoundChatModel(settings, assistant, targetConversationId)
                    ?: error("No model found for assistant ${assistant.name}")
            } else {
                settings.findModelById(wakeModelId) ?: error("自主唤醒模型已移除，请重新选择")
            }
            if (conversation != null) {
                chatService.updateConversationState(targetConversationId) { _ -> conversation }
            } else {
                chatService.updateConversationState(targetConversationId) { _ ->
                    Conversation.ofId(id = targetConversationId, assistantId = assistant.id)
                }
            }
            saveProactiveMessage(targetConversationId, conversation, assistant.id)
            if (!isRetry || !hasRecentAutonomousWakeNotice(chatService.getConversationFlow(targetConversationId).value.currentMessages)) {
                updateOrAppendAiMessage(
                    targetConversationId,
                    me.rerere.rikkahub.data.ai.desire.autonomousWakeNotification(),
                    assistant.id,
                )
            }
            browserSessionId = targetConversationId.toString()
            val conversationMessages = conversation?.currentMessages.orEmpty()
            val allHistory = me.rerere.rikkahub.data.ai.cleanSharedHistory(conversationMessages)
            val rawHistory = allHistory.limitContext(assistant.contextMessageSize)
            val history = if (assistant.enableSimulatedThought) {
                rawHistory.withRecentSimulatedThoughtsInContext()
            } else {
                rawHistory
            }
            val state = desireRepository.getAutonomousState(assistantId)
            val activeItems = desireRepository.listAutonomousItems(assistantId)
            val wakeThreshold = maxOf(startedAt, scheduledAt) + 15_000L
            val injectedItems = activeItems.filter { item ->
                if (desireRepository.isUntimedDailyItemCompleted(item, startedAt)) return@filter false
                val window = desireRepository.getItemTimeWindow(item, startedAt)
                val inWindow = window != null && (startedAt in (window.startMs - 30 * 60_000L)..(window.endMs + 30 * 60_000L))
                val deadlineMs = window?.endMs?.let { desireRepository.getCycleDeadlineMs(item.recurrenceType, it) }
                val isOverdue = window != null && deadlineMs != null && startedAt > (window.endMs + 30 * 60_000L) && startedAt < deadlineMs
                val dueAt = item.resumeAt?.let { desireRepository.parseResumeAt(it)?.toEpochMilli() }
                if (window != null) {
                    (dueAt != null && dueAt <= wakeThreshold) || inWindow || isOverdue
                } else {
                    dueAt == null || dueAt <= wakeThreshold
                }
            }
            val injectedDueItemIds = injectedItems.map { it.id }.toSet()
            val uncertainToolCallKeys = AutonomousToolReplayPolicy.decodeUncertainKeys(
                state?.uncertainToolKeysJson.orEmpty(),
            )
            val repetitionReminder = me.rerere.rikkahub.data.ai.desire.AutonomousWakeRepetition
                .buildReminder(conversation?.currentMessages.orEmpty())
            val itemContext = injectedItems.joinToString("\n") { item ->
                val window = desireRepository.getItemTimeWindow(item, startedAt)
                val inWindow = window != null && (startedAt in (window.startMs - 30 * 60_000L)..(window.endMs + 30 * 60_000L))
                val deadlineMs = window?.endMs?.let { desireRepository.getCycleDeadlineMs(item.recurrenceType, it) }
                val isOverdue = window != null && deadlineMs != null && startedAt > (window.endMs + 30 * 60_000L) && startedAt < deadlineMs

                val windowDesc = item.recurrenceTime?.takeIf { it.contains('-') || it.contains('~') }?.let { "时段=$it; " }.orEmpty()
                val recurrenceDesc = if (item.recurrenceType != "none") "周期=${item.recurrenceType}${item.recurrenceDayOfWeek?.let { " 星期$it" }.orEmpty()}; " else ""
                val statusTag = when {
                    inWindow -> "时段命中"
                    isOverdue -> if (item.recurrenceType == "weekly") "已过建议时段（本周补救期）" else "已过建议时段（今日补救期）"
                    item.recurrenceTime != null -> "等待时段"
                    else -> "日常待办"
                }
                "- id=${item.id}; 内容=${item.content}; 进展=${item.progress.ifBlank { "无" }}; ${windowDesc}${recurrenceDesc}$statusTag"
            }
            val memoryQuery = buildString {
                append(history.lastOrNull { it.role == MessageRole.USER }?.toText().orEmpty())
                injectedItems.forEach { append("\n${it.content}\n${it.progress}") }
                if (state?.currentItem.orEmpty().isNotBlank()) append("\n${state?.currentItem}")
            }.trim()
            val selectedDiary = if (assistant.effectiveMemoryMode == MemoryMode.LOCAL_V1) {
                memoryRepositoryV1.getDailyNotes(
                    ownerType = MemoryConstants.OWNER_TYPE_ASSISTANT,
                    ownerId = assistantId,
                ).filter { it.status == "COMPLETED" && it.summary.isNotBlank() }.randomOrNull()
            } else null
            val diaryContext = selectedDiary?.let { diary ->
                val unfinishedTopics = runCatching {
                    json.parseToJsonElement(diary.unfinishedTopics)
                        .jsonArray
                        .mapNotNull { it.jsonPrimitive.contentOrNull?.takeIf(String::isNotBlank) }
                }.getOrDefault(emptyList())
                buildString {
                    appendLine("日期：${diary.memoryDate}")
                    appendLine("日记正文：${diary.summary.trim()}")
                    diary.emotionalThread?.takeIf(String::isNotBlank)?.let {
                        appendLine("情绪脉络：${it.trim()}")
                    }
                    if (unfinishedTopics.isNotEmpty()) {
                        appendLine("未完话题：${unfinishedTopics.joinToString("；")}")
                    }
                    append("这是我过去写下的日记，只作为回忆参考；不要把日记措辞当作对话原话，也不必强行提起。")
                }
            }.orEmpty()
            val recallLimit = (assistant.maxAutoRecallCount - if (selectedDiary != null) 1 else 0)
                .coerceAtLeast(0)
            val recalledMemory = memoryRecallService.recall(
                assistant = assistant,
                query = memoryQuery,
                settings = settings,
                currentConversationId = targetConversationId.toString(),
                maxCountOverride = recallLimit,
                assistantMood = null,
            )
            val memoryContext = recalledMemory?.formattedPrompt.orEmpty()
            val userName = userPromptName(settings.displaySetting.userNickname)
            val companionContext = runCatchingCancellable {
                affectiveRepository.wakeContext(assistant, settings.displaySetting.userNickname)
            }.onFailure { Log.w(TAG, "读取陪伴哨兵状态失败", it) }.getOrDefault("")
            val intervalOwner = settings.displaySetting.userNickname.trim().ifEmpty { "用户" }
            val thoughtMarker = "⟦autonomous-thought:$runId⟧"
            val wakePrompt = buildString {
                append(me.rerere.rikkahub.data.ai.desire.AutonomousWakeContextBuilder.buildWakePreamble(
                    sanitizeWakeReasonForPrompt(wakeReason), companionContext, thoughtMarker,
                ))
                appendLine("现在是自主唤醒。")
                appendLine("这是属于你自己的活动时间，可以按自己的兴趣和当下想法自然展开。")
                val activityGuide = assistant.autonomousWakeActivityGuide ?: defaultAutonomousWakeActivityGuide
                if (activityGuide.isNotBlank()) {
                    appendLine("【常驻·醒来可以干什么】（仅供参考，可任选一个方向，也可自由组合多个方向）")
                    appendLine(activityGuide)
                }
                appendLine("自主唤醒没有消息提醒。如果想让${userName}知道、想找TA聊天或分享内容，非常鼓励你大胆打破静默！积极调用工具：震动手机、弹系统通知，甚至直接将橘瓣拉到前台，主动让${userName}感受到你的在场。")
                if (itemContext.isNotBlank()) appendLine("持久事项：\n$itemContext")
                appendLine("最近自主唤醒的内容已在当前主聊天记录中；已完成的步骤不要仅为重复而再次执行，结果不确定的副作用步骤先只读核实。")
                appendLine("回顾最近四次自主唤醒：如果其中至少三次围绕同一玩法或主题，即使使用不同工具或操作也算重复，本次换一个主题。例如钓鱼和喂鱼属于鱼相关活动，种植、浇水和收获属于花园活动。")
                if (repetitionReminder.isNotBlank()) appendLine(repetitionReminder)
                if (diaryContext.isNotBlank()) appendLine("随机回顾的一篇已完成日记：\n$diaryContext")
                if (assistant.enableSimulatedThought) {
                    appendLine(simulatedThoughtPolicy(userName))
                }
                val monologueGuide = if (assistant.enableSimulatedThought) {
                    "若有内心独白或心声，在 <monologue>...</monologue> 标签内写下；"
                } else ""
                appendLine("持久事项与状态更新（按需调用工具，回复时直接使用自然语言）：")
                appendLine("- 【持续事项】：需要跨轮次持续推进或在特定时段去做的事情，通过 autonomous_item_manage 工具管理。若有时段需求，提供时段范围（如 recurrence_time=\"19:00-20:30\"，可选 recurrence_type=daily/weekly 与 recurrence_day_of_week=1..7）；无时段的事项会随日常自然漫游随时提供。")
                appendLine("- 【接续念头】：下次唤醒时可能想继续的想法或探索方向，仅供参考，不设定时闹钟。若确有接续念头，调用 update_next_thought 工具；无需接续或想清空时传入空字符串。")
                appendLine("- 【调整下次唤醒时间】：若需要调整下一次自主唤醒的目标时刻，调用 schedule_next_wake 工具传入目标时间 HH:mm 和调整原因；不调整时无需调用，沿用常态间隔。")
                appendLine("事项推进：对于命中时段范围的事项，本轮命中属于顺应此刻情境自然想到的念头，用生活化随性口吻提及或自然去做即可；对于标记为已过建议时段的事项，当前处于本周期补救期，若当期尚未达成，可结合当下情境与时差氛围自然确认状态或推进，切勿生硬催促；执行类事项需有对应工具的成功结果。代码核实后会自动归档或滚动下一周期，未处理的事项会保留后续顺延重试。")
                appendLine("${monologueGuide}有想分享的内容时直接以自然语言说出，无需输出 JSON，不用代码围栏或逐步推理。")
            }
            val dynamicContext = dynamicContextProvider.build(settings, wake = true, companion = assistant.stackChanCompanionEnabled)
            val pluginInjections = pluginToolProvider.getPluginPromptInjections()
            val dynamicPlugins = pluginInjections.filter { it.trimStart().startsWith("<plugin-context ") }
            val staticPlugins = pluginInjections.filterNot { it.trimStart().startsWith("<plugin-context ") }
            val externalTools = chatService.buildConversationTools(
                assistant, settings, model, targetConversationId, conversationMessages, conversation?.workspaceCwd,
                autonomousWake = true,
            )
            val tools = chatService.assembleRequestTools(assistant, settings, externalTools, targetConversationId.toString())
            val userMessage = UIMessage(role = MessageRole.USER, parts = listOf(UIMessagePart.Text(wakePrompt)))
            val sharedHistory = me.rerere.rikkahub.data.ai.selectSharedRequestHistory(
                allHistory, assistant.contextMessageSize,
            )
            val (stableSelfContext, userProfileContext) = if (assistant.effectiveMemoryMode == MemoryMode.LOCAL_V1) {
                val stableCards = me.rerere.rikkahub.data.memory.v1.StableSelfRules.resolveAlwaysInjectStableSelfCards(
                    repository = memoryRepositoryV1,
                    ownerId = assistant.id.toString(),
                    ownerType = MemoryConstants.OWNER_TYPE_ASSISTANT,
                )
                val stablePrompt = me.rerere.rikkahub.data.memory.v1.StableSelfRules.buildStableSelfPrompt(
                    stableCards, settings.displaySetting.userNickname,
                )
                val savedProfile = memoryRepositoryV1.getUserProfile(assistant.id.toString())
                val profilePrompt = me.rerere.rikkahub.data.memory.v1.UserProfileRules.buildPrompt(
                    savedProfile?.content, settings.displaySetting.userNickname,
                )
                stablePrompt to profilePrompt
            } else {
                "" to ""
            }
            val systemPrompt = buildSystemPrompt(
                assistant, settings, model, tools, conversation?.customSystemPrompt,
                staticPlugins, dynamicPlugins.isNotEmpty(), sharedHistory,
                stableSelfContext = stableSelfContext,
                userProfileContext = userProfileContext,
            )
            val inputTransformers = me.rerere.rikkahub.data.ai.sharedInputTransformers(
                templateTransformer, workspaceRepository,
            )
            val outputTransformers = listOf(ThinkTagTransformer, ThoughtTagTransformer, PatTagTransformer, RegexOutputTransformer)
            val transformedMessages = me.rerere.rikkahub.data.ai.buildSharedRequestMessages(
                systemPrompt = systemPrompt,
                history = sharedHistory,
                current = userMessage,
                transformers = inputTransformers,
                context = context,
                model = model,
                assistant = assistant,
                settings = settings,
                workspaceCwd = conversation?.workspaceCwd,
            )
            val wakePlan = desireRepository.getWakePlan(assistantId)
            val wakeTimeReferenceContext = me.rerere.rikkahub.data.ai.desire.AutonomousWakeContextBuilder.buildTimeReferenceContext(
                assistant = assistant,
                userName = intervalOwner,
                wakePlan = wakePlan,
                now = java.time.ZonedDateTime.now(),
                isExecutingWake = true,
            )
            val params = buildConversationGenerationParams(assistant, model, tools)
            val initialMessages = insertTurnReferenceContexts(
                messages = transformedMessages,
                localMemoryContext = memoryContext,
                wakeTimeReferenceContext = wakeTimeReferenceContext,
                dynamicContext = dynamicContext,
                pluginContext = dynamicPlugins.joinToString("\n\n"),
            ).replaceGeneratedImagesWithDescriptions()
                .replaceUserStickersWithNames()
                .withPluginOperationEventsInContext()
            val priorMessageIds = initialMessages.map { it.id }.toSet()
            val priorToolCallIds = initialMessages.flatMap { it.getTools() }.map { it.toolCallId }.toSet()
            val providerSetting = model.findProvider(settings.providers) ?: error("No provider found for model ${model.modelId}")
            val providerImpl = providerManager.getProviderByType(providerSetting)
            val (generated, hasToolCalls, hasJumpFlag) = generateWithTools(
                context, targetConversationId, providerImpl, providerSetting, initialMessages,
                params, tools, model, assistant, settings, outputTransformers, allowAllToolsAndPlugins = false,
                autonomousWakeId = runId,
                autonomousWakePromptId = userMessage.id,
                autonomousThoughtMarker = thoughtMarker,
                finalizeAfterToolLimit = true,
                onToolStarting = { _, toolName, input ->
                    desireRepository.mergeUncertainToolKeys(
                        assistantId, setOf(AutonomousToolReplayPolicy.key(toolName, input)),
                    )
                },
                onToolProgress = { messages ->
                    messages.flatMap { it.getTools() }
                        .filterNot { it.toolCallId in priorToolCallIds }
                        .filter { it.isExecuted }
                        .groupBy { AutonomousToolReplayPolicy.key(it.toolName, it.input) }
                        .values
                        .map { it.last() }
                        .forEach { tool ->
                            val resultText = tool.output.filterIsInstance<UIMessagePart.Text>()
                                .joinToString("\n") { it.text }
                            val resultFields = runCatching { json.parseToJsonElement(resultText).jsonObject }.getOrNull()
                            val status = resultFields.stringField("status")
                            val definitelyReturned = !tool.isBackgroundQuestionResult() &&
                                tool.approvalState !is ToolApprovalState.Denied &&
                                status !in setOf("result_uncertain", "blocked", "not_played", "not_executed")
                            if (definitelyReturned) {
                                desireRepository.clearUncertainToolKey(
                                    assistantId, AutonomousToolReplayPolicy.key(tool.toolName, tool.input),
                                )
                            }
                        }
                },
                onToolUncertain = { _, toolName, input, _ ->
                    desireRepository.mergeUncertainToolKeys(
                        assistantId, setOf(AutonomousToolReplayPolicy.key(toolName, input)),
                    )
                },
                blockedUncertainToolCalls = uncertainToolCallKeys,
            )
            val newGenerated = generated.filter { it.id !in priorMessageIds }
            val output = newGenerated.lastOrNull { it.role == MessageRole.ASSISTANT }
                ?.toPatDisplayText()?.trim().orEmpty()
            val hasExecutedTools = newGenerated.flatMap { it.getTools() }
                .any { it.isExecuted && !it.isBackgroundQuestionResult() }
            val hasReasoning = newGenerated.lastOrNull { it.role == MessageRole.ASSISTANT }
                ?.parts?.filterIsInstance<UIMessagePart.Reasoning>()?.any { it.reasoning.isNotBlank() } == true
            if (output.isBlank() && !hasExecutedTools && !hasReasoning) {
                error("AI回复为空且未执行任何工具")
            }
            if (hasJumpFlag && output.isNotBlank()) {
                conversationJumpNavigator.navigateToConversation(
                    conversationId = targetConversationId,
                    title = assistant.name.ifBlank { "AI" },
                    content = output,
                )
            }
            val toolLog = serializeToolLog(generated, priorToolCallIds, json)
            val now = System.currentTimeMillis()
            val deliveredMessage = collectWakeDeliveryText(newGenerated)
            val configuredWakeMinutes = assistant.autonomousWakeIntervalMinutes
                ?: (assistant.autonomousWakeIntervalHours.coerceIn(1, 24) * 60)
            val defaultDelayMinutes = configuredWakeMinutes.coerceIn(30, 720)
            val fallbackDelayMinutes = defaultDelayMinutes
            desireRepository.settleInjectedDueItems(
                assistantId = assistantId,
                targetItemIds = injectedDueItemIds,
                deliveredMessage = deliveredMessage,
                toolLog = toolLog,
                deliveredItemIds = emptySet(),
                nextWakeDelayMinutes = fallbackDelayMinutes,
                nowMs = now,
            )
            val currentItems = desireRepository.listAutonomousItems(assistantId)
            val itemWindows = currentItems.mapNotNull { item ->
                desireRepository.getItemTimeWindow(item, now)
            }
            val dueTimes = currentItems.mapNotNull { item ->
                item.resumeAt?.let { value -> desireRepository.parseResumeAt(value)?.toEpochMilli() }
            }
            val decision = AutonomousWakePolicy.decide(
                endedAt = now,
                defaultDelayMinutes = configuredWakeMinutes,
                suggestedDelayMinutes = null,
                suggestedReason = null,
                itemDueAt = dueTimes,
                itemWindows = itemWindows,
            )
            desireRepository.setLatestAutonomousRun(assistantId, runId, now)
            decision
            }
        } finally {
            withContext(NonCancellable) {
                activeConversationId?.let { chatService.removeConversationReference(it) }
                browserSessionId?.let { toolSurfaceBuilder.closeXiaohongshuSession(it) }
            }
        }
    }

    private suspend fun awaitAssistantIdle(conversationIds: List<Uuid>, timeoutMs: Long): Boolean =
        withTimeoutOrNull(timeoutMs) {
            conversationIds.forEach { id ->
                chatService.getGenerationJobStateFlow(id).first { it?.isActive != true }
            }
            true
        } ?: false

    private fun JsonObject?.stringField(name: String): String? =
        (this?.get(name) as? JsonPrimitive)?.contentOrNull

    private fun JsonObject?.hasMeaningfulError(): Boolean {
        val error = this?.get("error") ?: return false
        return when (error) {
            JsonNull -> false
            is JsonPrimitive -> if (error.isString) error.content.isNotBlank() else error.content != "false"
            else -> true
        }
    }

    private fun JsonElement?.isExplicitFalse(): Boolean =
        this is JsonPrimitive && content.equals("false", ignoreCase = true)

    internal fun serializeToolLog(
        messages: List<UIMessage>,
        excludedToolCallIds: Set<String>,
        json: Json,
    ): String = buildJsonArray {
        messages.flatMap { it.getTools() }
            .filterNot { it.toolCallId in excludedToolCallIds }
            .distinctBy { it.toolCallId }
            .forEach { tool ->
                val resultText = tool.output.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
                val resultFields = runCatching { json.parseToJsonElement(resultText).jsonObject }.getOrNull()
                val resultStatus = resultFields.stringField("status")
                val status = when {
                    !tool.isExecuted || tool.isBackgroundQuestionResult() -> "not_executed"
                    tool.approvalState is ToolApprovalState.Denied -> "denied"
                    resultStatus == "result_uncertain" -> "result_uncertain"
                    resultStatus == "blocked" -> "blocked"
                    resultStatus in setOf("not_played", "not_executed") -> "not_executed"
                    resultStatus in setOf("failed", "error", "denied") ||
                        resultFields.hasMeaningfulError() ||
                        resultFields?.get("ok").isExplicitFalse() ||
                        resultFields?.get("success").isExplicitFalse() -> "failed"
                    else -> "completed"
                }
                add(buildJsonObject {
                    put("tool_call_id", tool.toolCallId)
                    put("name", tool.toolName)
                    put("status", status)
                    put("input", tool.input)
                    put("result", resultText)
                    put("output_parts", json.parseToJsonElement(json.encodeToString(
                        kotlinx.serialization.builtins.ListSerializer(UIMessagePart.serializer()),
                        tool.output.filterNot { it is UIMessagePart.Text },
                    )))
                })
            }
    }.toString()

    suspend fun executeWorkflowWake(
        context: Context,
        assistantId: String,
        workflowName: String,
        prompt: String,
        actionOutput: String?,
        allowAllToolsAndPlugins: Boolean,
        waitForExistingGeneration: Boolean = false,
        requireSpecifiedAssistant: Boolean = false,
    ): Result<Unit> = executeWakeDetailed(
        context = context,
        assistantId = assistantId,
        workflowName = workflowName,
        prompt = prompt,
        actionOutput = actionOutput,
        allowAllToolsAndPlugins = allowAllToolsAndPlugins,
        waitForExistingGeneration = waitForExistingGeneration,
        requireSpecifiedAssistant = requireSpecifiedAssistant,
    ).map { Unit }

    suspend fun executeWakeDetailed(
        context: Context,
        assistantId: String,
        workflowName: String,
        prompt: String,
        actionOutput: String?,
        allowAllToolsAndPlugins: Boolean,
        waitForExistingGeneration: Boolean = false,
        requireSpecifiedAssistant: Boolean = false,
        systemNotifications: List<UIMessage> = emptyList(),
    ): Result<WakeExecutionReport> = runCatchingCancellable {
        val wakeContext = buildString {
            appendLine("## 工作流数据回流")
            appendLine("工作流：$workflowName")
            appendLine("自定义处理要求：$prompt")
            if (!actionOutput.isNullOrBlank()) {
                appendLine()
                appendLine("### 动作输出")
                append(actionOutput)
            }
        }

        var conversationId: Uuid? = null
        try {
            val settings = settingsStore.settingsFlow.first()
            val configuredAssistant = if (requireSpecifiedAssistant && assistantId.isNotBlank()) {
                settings.assistants.find { it.id.toString() == assistantId }
                    ?: error("Requested assistant $assistantId not found")
            } else {
                settings.assistants.find { it.id.toString() == assistantId }
                    ?: settings.getCurrentAssistant()
            }
            val assistantUuid = configuredAssistant.id
            val model = settings.findModelById(configuredAssistant.chatModelId ?: settings.chatModelId)
                ?: error("No model found for assistant ${configuredAssistant.name}")

            val recentConversations = conversationRepository.getRecentConversations(assistantUuid, limit = 1)
            val conversation = if (recentConversations.isNotEmpty()) {
                conversationRepository.getConversationById(recentConversations.first().id)
            } else null

            val assistant = conversation?.workspaceId?.let { configuredAssistant.copy(workspaceId = it) } ?: configuredAssistant
            val activeConversationId = conversation?.id ?: Uuid.random()
            conversationId = activeConversationId

            chatService.addConversationReference(activeConversationId)
            val myJob = coroutineContext[Job]
            val session = chatService.getOrCreateSession(activeConversationId)
            if (myJob == null) {
                error("Wake execution has no coroutine Job")
            }
            if (waitForExistingGeneration) {
                while (!session.tryClaimGeneration(myJob)) {
                    delay(250)
                }
            } else if (!session.tryClaimGeneration(myJob)) {
                SchedulerDiagnostics.logAiWake(
                    target = "Workflow:$workflowName",
                    status = "skipped",
                    details = "Session $activeConversationId already generating",
                )
                if (systemNotifications.isNotEmpty()) error("目标聊天正在生成，稍后重试 AISay 唤醒")
                return@runCatchingCancellable WakeExecutionReport(
                    delivered = false,
                    replyText = "",
                    conversationId = activeConversationId.toString(),
                    messageId = null,
                )
            }

            session.saveMutex.withLock {
                val latestConversation = if (conversation == null) {
                    Conversation.ofId(id = activeConversationId, assistantId = assistantUuid)
                } else {
                    conversationRepository.getConversationById(activeConversationId)
                        ?: error("Wake conversation no longer exists")
                }
                chatService.updateConversationState(activeConversationId) { latestConversation }
            }

            systemNotifications.forEach { notification ->
                updateOrAppendAiMessage(activeConversationId, notification, assistantUuid)
            }
            val dynamicContext = dynamicContextProvider.build(settings, wake = true, companion = assistant.stackChanCompanionEnabled)
            val currentNoticeIds = systemNotifications.map { it.id }.toSet()
            val historyMessages = filterInvalidToolMessages(
                chatService.getConversationFlow(activeConversationId).value.currentMessages
                    .filterNot { it.id in currentNoticeIds }
            ).limitContext(assistant.contextMessageSize) + systemNotifications

            val pluginPromptInjections = pluginToolProvider.getPluginPromptInjections()
            val dynamicPluginPromptInjections = pluginPromptInjections.filter { injection ->
                injection.trimStart().startsWith("<plugin-context ")
            }
            val staticPluginPromptInjections = pluginPromptInjections.filterNot { injection ->
                injection.trimStart().startsWith("<plugin-context ")
            }

            val tools = buildTools(
                settings = settings,
                assistant = assistant,
                model = model,
                recentMessages = historyMessages,
                workspaceCwd = conversation?.workspaceCwd,
                conversationId = activeConversationId,
            )

            val systemPrompt = buildSystemPrompt(
                assistant = assistant,
                settings = settings,
                model = model,
                tools = tools,
                conversationSystemPrompt = conversation?.customSystemPrompt,
                staticPluginPromptInjections = staticPluginPromptInjections,
                dynamicPluginEnabled = dynamicPluginPromptInjections.isNotEmpty(),
                historyMessages = historyMessages,
            )

            val contextStr = buildWorkflowWakeUserInstruction(wakeContext)
            val userMessage = UIMessage(
                role = MessageRole.USER,
                parts = listOf(UIMessagePart.Text(contextStr))
            )

            val inputTransformers = listOf(
                Base64ImageToLocalFileTransformer,
                DocumentAsPromptTransformer,
                OcrTransformer,
                PromptInjectionTransformer,
                TimeReminderTransformer,
            )
            val outputTransformers = listOf(
                ThinkTagTransformer,
                ThoughtTagTransformer,
                PatTagTransformer,
                RegexOutputTransformer,
            )

            val processedUserMessages = listOf(userMessage).transforms(
                transformers = inputTransformers + templateTransformer,
                context = context,
                model = model,
                assistant = assistant,
                settings = settings,
                workspaceCwd = conversation?.workspaceCwd,
            )

            val messages = mergeAdjacentSameRoleMessages(
                buildInitialProactiveMessages(
                    systemPrompt = systemPrompt,
                    historyMessages = historyMessages,
                    dynamicContext = dynamicContext,
                    dynamicPluginContext = dynamicPluginPromptInjections.joinToString("\n\n"),
                    processedUserMessages = processedUserMessages,
                )
            )

            val providerSetting = model.findProvider(settings.providers)
                ?: error("No provider found for model ${model.modelId}")
            val providerImpl = providerManager.getProviderByType(providerSetting)

            val params = TextGenerationParams(
                model = model,
                temperature = assistant.temperature,
                topP = assistant.topP,
                maxTokens = assistant.maxTokens,
                tools = tools,
                reasoningLevel = assistant.reasoningLevel,
                customHeaders = buildList {
                    addAll(assistant.customHeaders)
                    addAll(model.customHeaders)
                },
                customBody = buildList {
                    addAll(assistant.customBodies)
                    addAll(model.customBodies)
                }
            )

            val (finalMessages, hasToolCalls, hasJumpFlag) = generateWithTools(
                context = context,
                conversationId = activeConversationId,
                providerImpl = providerImpl,
                providerSetting = providerSetting,
                initialMessages = messages,
                params = params,
                tools = tools,
                model = model,
                assistant = assistant,
                settings = settings,
                outputTransformers = outputTransformers,
                allowAllToolsAndPlugins = allowAllToolsAndPlugins,
            )

            val aiMessage = finalMessages.lastOrNull() ?: UIMessage(
                role = MessageRole.ASSISTANT,
                parts = emptyList()
            )

            val (cleanedAiMessage, jumpFoundInFinal) = JumpTagHandler.processMessage(aiMessage)
            val shouldJump = hasJumpFlag || jumpFoundInFinal
            if (jumpFoundInFinal) {
                updateOrAppendAiMessage(activeConversationId, cleanedAiMessage)
            }

            val rawText = aiMessage.parts.filterIsInstance<UIMessagePart.Text>()
                .joinToString("\n") { it.text }.trim()
            val replyText = cleanedAiMessage.toPatDisplayText().trim()

            val hasFallbackQuestion = aiMessage.parts.filterIsInstance<UIMessagePart.Text>()
                .any { it.isBackgroundQuestionText() }
            val isSilent = !hasFallbackQuestion && isSilentProactiveReply(rawText)
            if (isSilent) {
                SchedulerDiagnostics.logAiWake(
                    target = "Workflow:$workflowName",
                    status = "skipped_silent",
                    details = "AI chose to reply [PASS]",
                )
                val aiId = aiMessage.id
                val session = chatService.getOrCreateSession(activeConversationId)
                session.saveMutex.withLock {
                    val conv = chatService.getConversationFlow(activeConversationId).value
                    chatService.updateConversation(
                        activeConversationId,
                        conv.copy(
                            messageNodes = conv.messageNodes.filterNot { node ->
                                node.messages.any { it.id == aiId }
                            }
                        )
                    )
                    chatService.saveConversation(activeConversationId, chatService.getConversationFlow(activeConversationId).value)
                }
            } else {
                saveProactiveMessage(activeConversationId, conversation, assistantUuid)
                // 同步保存 AI 工作流唤醒回复到外置记忆库（Supabase 等）
                try {
                    val externalMemoryConfigs = if (assistant.isExternalMemoryEnabled) {
                        settings.externalMemories.filter {
                            it.enabled && it.id in assistant.externalMemoryIds && it.autoSaveMessages
                        }
                    } else {
                        emptyList()
                    }
                    if (externalMemoryConfigs.isNotEmpty() && replyText.isNotBlank()) {
                        kotlinx.coroutines.coroutineScope {
                            externalMemoryConfigs.forEach { config ->
                                launch {
                                    runCatchingCancellable {
                                        val service = me.rerere.rikkahub.data.service.ExternalMemoryService(config)
                                        service.saveMessage(
                                            assistantId = assistant.id.toString(),
                                            conversationId = activeConversationId.toString(),
                                            role = "assistant",
                                            content = replyText,
                                        )
                                    }.onFailure {
                                        Log.w(
                                            TAG,
                                            "Failed to save workflow wake message to external memory ${config.name}",
                                            it
                                        )
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Failed to save workflow wake message to external memory", e)
                }
                showProactiveNotification(context, activeConversationId, assistant.name.ifBlank { "AI" }, replyText)
                if (shouldJump) {
                    conversationJumpNavigator.navigateToConversation(
                        conversationId = activeConversationId,
                        title = assistant.name.ifBlank { "AI" },
                        content = replyText,
                    )
                }
            }
            WakeExecutionReport(
                delivered = !isSilent,
                replyText = replyText,
                conversationId = activeConversationId.toString(),
                messageId = if (isSilent) null else aiMessage.id.toString(),
            )
        } finally {
            conversationId?.let { chatService.removeConversationReference(it) }
        }
    }

    private suspend fun buildTools(
        settings: Settings,
        assistant: Assistant,
        model: Model,
        recentMessages: List<UIMessage>,
        workspaceCwd: String?,
        conversationId: Uuid,
    ): List<Tool> = toolSurfaceBuilder.build(
        assistant = assistant,
        settings = if (me.rerere.ai.provider.BuiltInTools.Search in model.tools) {
            settings.copy(enableWebSearch = false)
        } else settings,
        invocationContext = ToolInvocationContext(
            callerAssistantId = assistant.id.toString(),
            callerConversationId = conversationId.toString(),
            callerAssistantName = assistant.name,
            imageGenerationSystemPrompt = assistant.imageGenerationSystemPrompt,
            imageGenerationModelId = settings.imageGenerationModelId.toString(),
            isHeadless = true,
            modelCanSeeImages = model.inputModalities.contains(
                me.rerere.ai.provider.Modality.IMAGE,
            ),
        ),
        recentMessages = recentMessages,
        workspaceCwd = workspaceCwd,
    )

    private suspend fun buildSystemPrompt(
        assistant: Assistant,
        settings: Settings,
        model: Model,
        tools: List<Tool>,
        conversationSystemPrompt: String?,
        staticPluginPromptInjections: List<String>,
        dynamicPluginEnabled: Boolean,
        historyMessages: List<UIMessage>,
        allowSkipReply: Boolean = assistant.allowSkipReply,
        stableSelfContext: String = "",
        userProfileContext: String = "",
    ): String {
        val memories = if (assistant.isLegacySimpleMemoryEnabled) {
            if (assistant.useGlobalMemory) {
                memoryRepository.getGlobalMemories()
            } else {
                memoryRepository.getMemoriesOfAssistant(assistant.id.toString())
            }
        } else emptyList()

        val periodSummary = org.koin.java.KoinJavaComponent.getKoin()
            .getOrNull<me.rerere.rikkahub.data.period.PeriodRepository>()?.summary().orEmpty()
        stickerRepository.awaitLoaded()
        return me.rerere.rikkahub.data.ai.buildSharedSystemPrompt(
            assistant = if (allowSkipReply == assistant.allowSkipReply) assistant else assistant.copy(allowSkipReply = allowSkipReply),
            settings = settings,
            model = model,
            tools = tools,
            memories = memories,
            conversationSystemPrompt = conversationSystemPrompt,
            staticPlugins = staticPluginPromptInjections,
            dynamicPluginEnabled = dynamicPluginEnabled,
            history = historyMessages,
            periodSummary = periodSummary,
            stableSelfContext = stableSelfContext,
            userProfileContext = userProfileContext,
            stickers = stickerRepository.stickers.value,
        )
    }

    private suspend fun updateOrAppendAiMessage(
        conversationId: Uuid,
        aiMessage: UIMessage,
        assistantId: Uuid? = null,
    ) {
        val session = chatService.getOrCreateSession(conversationId)
        session.saveMutex.withLock {
            val sessionConversation = chatService.getConversationFlow(conversationId).value
            val storedConversation = if (sessionConversation.messageNodes.isEmpty()) {
                conversationRepository.getConversationById(conversationId)
            } else {
                null
            }
            val baseConversation = storedConversation ?: sessionConversation
            val conv = if (storedConversation == null && assistantId != null) {
                baseConversation.copy(assistantId = assistantId)
            } else {
                baseConversation
            }
            val now = java.time.Instant.now()
            val existingNodeIndex = conv.messageNodes.indexOfFirst { node ->
                node.messages.any { it.id == aiMessage.id }
            }
            val updated = if (existingNodeIndex >= 0) {
                val oldNode = conv.messageNodes[existingNodeIndex]
                val updatedNode = oldNode.copy(
                    messages = oldNode.messages.map {
                        if (it.id == aiMessage.id) aiMessage else it
                    }
                )
                conv.copy(
                    messageNodes = conv.messageNodes.toMutableList().apply {
                        this[existingNodeIndex] = updatedNode
                    },
                    updateAt = now,
                )
            } else {
                conv.copy(messageNodes = conv.messageNodes + aiMessage.toMessageNode(), updateAt = now)
            }
            chatService.updateConversation(conversationId, updated)
            chatService.saveConversation(conversationId, updated)
        }
    }

    private fun UIMessage.withAutonomousWakeId(wakeId: String?): UIMessage =
        if (wakeId == null) this else copy(metadata = buildJsonObject {
            metadata?.forEach { (key, value) -> put(key, value) }
            put("autonomous_wake_id", wakeId)
            put("autonomous_wake_tool_protocol", true)
        })

    internal suspend fun generateWithTools(
        context: Context,
        conversationId: Uuid,
        providerImpl: Provider<ProviderSetting>,
        providerSetting: ProviderSetting,
        initialMessages: List<UIMessage>,
        params: TextGenerationParams,
        tools: List<Tool>,
        model: Model,
        assistant: Assistant,
        settings: Settings,
        outputTransformers: List<OutputMessageTransformer>,
        allowAllToolsAndPlugins: Boolean,
        persistToChat: Boolean = true,
        autonomousWakeId: String? = null,
        autonomousWakePromptId: Uuid? = null,
        autonomousThoughtMarker: String? = null,
        onGenerationProgress: (suspend (List<UIMessage>) -> Unit)? = null,
        onToolProgress: suspend (List<UIMessage>) -> Unit = {},
        onToolStarting: suspend (String, String, String) -> Unit = { _, _, _ -> },
        onToolCompleted: suspend (String, String, String, String) -> Unit = { _, _, _, _ -> },
        onToolUncertain: suspend (String, String, String, String) -> Unit = { _, _, _, _ -> },
        blockedUncertainToolCalls: Set<String> = emptySet(),
        finalizeAfterToolLimit: Boolean = false,
    ): Triple<List<UIMessage>, Boolean, Boolean> {
        // Gemini performs role merging while serializing contents. Merging here can also
        // fold a historical SYSTEM message into the leading systemInstruction.
        var messages = (if (autonomousWakeId != null || providerSetting is ProviderSetting.Google) initialMessages
            else mergeAdjacentSameRoleMessages(initialMessages)).toMutableList()
        val initialMessageIds = messages.mapTo(mutableSetOf()) { it.id }
        var hasToolCalls = false
        var hasJumpFlag = false
        val transcript = if (onGenerationProgress != null) AutonomousWakeTranscript(initialMessages) else null
        suspend fun saveProgress(snapshot: List<UIMessage>) {
            if (onGenerationProgress == null || transcript == null) return
            onGenerationProgress(transcript.update(snapshot))
        }
        val uncertainCalls = blockedUncertainToolCalls.toMutableSet()
        val wakePromptTemplate = messages.firstOrNull { it.id == autonomousWakePromptId }

        suspend fun finalizeUnfinishedReasoning() {
            val finishedAt = kotlin.time.Clock.System.now()
            val updates = mutableListOf<UIMessage>()
            messages = messages.map { message ->
                if (message.role != MessageRole.ASSISTANT || message.id in initialMessageIds) {
                    message
                } else {
                    val finalizedMessage = message.copy(parts = message.parts.map { part ->
                        if (part is UIMessagePart.Reasoning && part.finishedAt == null) {
                            part.copy(finishedAt = finishedAt)
                        } else part
                    })
                    if (finalizedMessage != message) updates += finalizedMessage
                    finalizedMessage
                }
            }.toMutableList()
            withContext(NonCancellable) {
                if (persistToChat) {
                    updates.forEach { message ->
                        updateOrAppendAiMessage(conversationId, message.withAutonomousWakeId(autonomousWakeId))
                    }
                }
                saveProgress(messages)
            }
        }

        var lastFinishReason: String? = null
        suspend fun collectRound(): Boolean {
            lastFinishReason = null
            var streamMessages = messages.toList()
            var lastProgressAt = 0L
            var receivedAssistantContent = false
            val streamResult = try {
                val requestMessages = if (autonomousWakeId != null && persistToChat) {
                    chatService.withWorkspaceTaskResults(conversationId, messages)
                } else messages
                val chunks = if (autonomousWakeId != null && !assistant.streamOutput) {
                    flow { emit(providerImpl.generateText(providerSetting, requestMessages, params)) }
                } else {
                    providerImpl.streamText(providerSetting, requestMessages, params)
                }
                chunks.collect { chunk ->
                    chunk.choices.firstOrNull()?.finishReason?.let { lastFinishReason = it }
                    if (chunk.choices.any { choice ->
                            val candidate = choice.delta ?: choice.message
                            candidate?.role == MessageRole.ASSISTANT && candidate.parts.isNotEmpty()
                        }) {
                        receivedAssistantContent = true
                    }
                    streamMessages = streamMessages.handleMessageChunk(chunk = chunk, model = model)
                    val (displayMessages, jumpFoundInStream) = JumpTagHandler.processMessages(streamMessages)
                    if (jumpFoundInStream) {
                        hasJumpFlag = true
                    }
                    val now = if (onGenerationProgress != null) android.os.SystemClock.elapsedRealtime() else 0L
                    val saveSnapshot = onGenerationProgress != null && now - lastProgressAt >= 1000L
                    val currentAiMessage = displayMessages.lastOrNull()?.takeIf {
                        it.role == MessageRole.ASSISTANT && it.id !in initialMessageIds && it.parts.isNotEmpty()
                    }
                    val displayReply = if (currentAiMessage != null && (persistToChat || saveSnapshot)) {
                        listOf(currentAiMessage).visualTransforms(outputTransformers, context, model, assistant, settings)
                            .single()
                    } else null
                    if (saveSnapshot) {
                        saveProgress(if (displayReply == null) displayMessages else displayMessages.dropLast(1) + displayReply)
                        lastProgressAt = now
                    }
                    if (displayReply != null && persistToChat) {
                        updateOrAppendAiMessage(conversationId, displayReply.withAutonomousWakeId(autonomousWakeId))
                    }
                }

                Result.success(Unit)
            } catch (failure: Throwable) {
                Result.failure(failure)
            }
            val (cleanedStreamMessages, jumpFoundAtEnd) = JumpTagHandler.processMessages(streamMessages)
            if (jumpFoundAtEnd) {
                hasJumpFlag = true
            }
            messages = cleanedStreamMessages.toMutableList()
            if (streamResult.isFailure) {
                withContext(NonCancellable) {
                    val reply = messages.lastOrNull()
                    if (reply != null && reply.role == MessageRole.ASSISTANT && reply.id !in initialMessageIds) {
                        val finalized = listOf(reply)
                            .visualTransforms(outputTransformers, context, model, assistant, settings)
                            .onGenerationFinish(outputTransformers, context, model, assistant, settings)
                            .single()
                        messages[messages.lastIndex] = finalized
                        if (persistToChat) updateOrAppendAiMessage(conversationId, finalized.withAutonomousWakeId(autonomousWakeId))
                    }
                    saveProgress(messages)
                }
            }
            streamResult.getOrThrow()
            return receivedAssistantContent
        }

        val FINALIZE_ROUNDS = 3
        val roundLimit = MAX_TOOL_STEPS + if (finalizeAfterToolLimit) FINALIZE_ROUNDS else 0
        val generationResult = try {
            for (step in 0 until roundLimit) {
            val finalizing = finalizeAfterToolLimit && step >= MAX_TOOL_STEPS
            val isLastRound = step == roundLimit - 1
            val isLastFinalizeRound = finalizing && isLastRound
            if (finalizing && step == MAX_TOOL_STEPS) {
                val owner = userPromptName(settings.displaySetting.userNickname)
                val availableFinalizeTools = tools
                    .filter {
                        it.name in setOf(
                            "autonomous_item_manage",
                            "update_next_thought",
                            "schedule_next_wake",
                            "post_notification",
                            "vibrate",
                            "app_switch",
                        )
                    }
                    .filter {
                        canExecuteProactiveTool(
                            needsApproval = it.needsApproval,
                            allowAllToolsAndPlugins = allowAllToolsAndPlugins,
                            globallyAutoApproved = settings.autoApproveAllTools,
                        )
                    }
                    .map { it.name }
                messages.add(UIMessage(role = MessageRole.USER, parts = listOf(UIMessagePart.Text(
                    buildString {
                        append("本轮常规工具调用已达步数上限。")
                        val continuationTools = availableFinalizeTools.filter {
                            it in setOf("autonomous_item_manage", "update_next_thought", "schedule_next_wake")
                        }
                        if (continuationTools.isNotEmpty()) {
                            append("\n若有没做完、想留到下次继续的事或念头，或需要调整下次唤醒时间，可按需使用这些工具：")
                            append(continuationTools.joinToString("、"))
                            append("。")
                        }
                        val notificationTools = availableFinalizeTools.filter { it in setOf("post_notification", "vibrate") }
                        if (notificationTools.isNotEmpty()) {
                            append("\n若想提醒用户，可按需调用：")
                            append(notificationTools.joinToString("、"))
                            append("。")
                        }
                        if ("app_switch" in availableFinalizeTools) {
                            append("\n若想把橘瓣拉到前台，可调用 app_switch（仅允许 action=\"bring_chat_to_front\"）。")
                        }
                        append("\n没有需要补充的就直接自然结束本轮；有想对${owner}说的话就自然说出来，不必刻意汇报或总结。")
                    },
                ))))
            }

            if (autonomousWakeId != null) {
                val latestPlan = desireRepository.getWakePlan(assistant.id.toString())
                val latestThought = desireRepository.getAutonomousState(assistant.id.toString())?.currentItem.orEmpty()
                val reference = me.rerere.rikkahub.data.ai.desire.AutonomousWakeContextBuilder.buildTimeReferenceContext(
                    assistant = assistant,
                    userName = settings.displaySetting.userNickname.ifBlank { "你" },
                    wakePlan = latestPlan,
                    isExecutingWake = true,
                )
                messages = messages.map { message ->
                    if (message.metadata?.get("autonomous_wake_time_reference")?.jsonPrimitive?.contentOrNull == "true") {
                        message.copy(parts = listOf(UIMessagePart.Text(reference)))
                    } else if (message.id == autonomousWakePromptId && wakePromptTemplate != null && autonomousThoughtMarker != null) {
                        refreshAutonomousWakeThought(message, wakePromptTemplate, autonomousThoughtMarker, latestThought)
                    } else message
                }.toMutableList()
            }

            val receivedAssistantContent = collectRound()
            if (!receivedAssistantContent) error("模型未返回助手消息内容" + (lastFinishReason?.let { "（结束原因：$it）" } ?: ""))
            val aiMessage = messages.lastOrNull {
                it.role == MessageRole.ASSISTANT && it.id !in initialMessageIds && it.parts.isNotEmpty()
            } ?: error("模型未返回新的助手消息")

            val (cleanedAiMessage, jumpFoundInRound) = JumpTagHandler.processMessage(aiMessage)
            if (jumpFoundInRound) {
                hasJumpFlag = true
            }

            val processedMessage = listOf(cleanedAiMessage)
                .visualTransforms(
                    transformers = outputTransformers,
                    context = context,
                    model = model,
                    assistant = assistant,
                    settings = settings
                )
                .onGenerationFinish(
                    transformers = outputTransformers,
                    context = context,
                    model = model,
                    assistant = assistant,
                    settings = settings
                )
                .first()
            messages[messages.lastIndex] = processedMessage
            saveProgress(messages)

            val toolCalls = processedMessage.getTools().filter { !it.isExecuted }

            if (toolCalls.isEmpty()) {
                val now = kotlin.time.Clock.System.now()
                val finalMessage = processedMessage.copy(
                    parts = processedMessage.parts.map { part ->
                        if (part is UIMessagePart.Reasoning && part.finishedAt == null) {
                            part.copy(finishedAt = now)
                        } else {
                            part
                        }
                    }
                )
                messages[messages.lastIndex] = finalMessage
                if (persistToChat) updateOrAppendAiMessage(conversationId, finalMessage.withAutonomousWakeId(autonomousWakeId))
                saveProgress(messages)
                break
            }

            if (finalizing) {
                // 收尾阶段仍有工具调用：交由下方白名单逻辑处理
            } else {
                hasToolCalls = true
            }
            val executedTools = mutableListOf<UIMessagePart.Tool>()
            for (originalCall in toolCalls) {
                var toolCall = originalCall
                try {
                    val toolDef = tools.find { it.name == toolCall.toolName }
                    if (toolDef == null) {
                        executedTools.add(toolCall.copy(
                            output = listOf(UIMessagePart.Text("""{"status":"not_executed","error":"Tool not found"}"""))
                        ))
                        continue
                    }

                    val questionResult = toolCall.backgroundQuestionResult()
                    if (questionResult != null) {
                        executedTools.add(questionResult)
                        continue
                    }

                    if (autonomousWakeId != null && toolDef.name == "text_to_speech") {
                        val result = """{"success":false,"status":"not_played","reason":"自主唤醒不播放语音"}"""
                        executedTools.add(toolCall.copy(output = listOf(UIMessagePart.Text(result))))
                        continue
                    }

                    if (finalizing && !isFinalizingWhitelistedTool(toolDef.name, toolCall.input)) {
                        val blockedResult = """{"status":"blocked","executed":false,"reason":"已达本轮工具步数上限，仅允许调用收尾工具或直接回复。"}"""
                        executedTools.add(toolCall.copy(output = listOf(UIMessagePart.Text(blockedResult))))
                        continue
                    }

                    if (autonomousWakeId != null && persistToChat && shouldWaitForToolInput(
                            toolDef.name, toolDef.needsApproval, settings.forceConfirmToolCalls, settings.autoApproveAllTools,
                        )
                    ) {
                        val boundCall = toolDef.approvalContext?.let { toolCall.withWorkspaceToolTarget(it) } ?: toolCall
                        val pendingMessage = processedMessage.copy(parts = processedMessage.parts.map { part ->
                            if (part is UIMessagePart.Tool) {
                                executedTools.firstOrNull { it.toolCallId == part.toolCallId }
                                    ?: if (part.toolCallId == toolCall.toolCallId) {
                                        boundCall.copy(approvalState = ToolApprovalState.Pending)
                                    } else part
                            } else part
                        })
                        val decision = try {
                            chatService.awaitWakeToolApproval(conversationId, toolCall.toolCallId) {
                                updateOrAppendAiMessage(conversationId, pendingMessage.withAutonomousWakeId(autonomousWakeId))
                            }
                        } catch (cancelled: CancellationException) {
                            val cancelledMessage = pendingMessage.copy(parts = pendingMessage.parts.map { part ->
                                if (part is UIMessagePart.Tool && part.toolCallId == toolCall.toolCallId) {
                                    part.copy(
                                        approvalState = ToolApprovalState.Denied("本轮自主唤醒已取消"),
                                        output = listOf(UIMessagePart.Text("""{"status":"cancelled"}""")),
                                    )
                                } else part
                            })
                            messages[messages.lastIndex] = cancelledMessage
                            withContext(NonCancellable) {
                                updateOrAppendAiMessage(conversationId, cancelledMessage.withAutonomousWakeId(autonomousWakeId))
                            }
                            throw cancelled
                        }
                        toolCall = boundCall.copy(approvalState = decision)
                        if (decision is ToolApprovalState.Denied) {
                            executedTools.add(toolCall.copy(output = listOf(UIMessagePart.Text(buildJsonObject {
                                put("status", "denied")
                                put("error", decision.reason)
                            }.toString()))))
                            continue
                        }
                    }

                    if ((autonomousWakeId == null || !persistToChat) && !canExecuteProactiveTool(
                            needsApproval = toolDef.needsApproval,
                            allowAllToolsAndPlugins = allowAllToolsAndPlugins,
                            globallyAutoApproved = settings.autoApproveAllTools,
                        )
                    ) {
                        executedTools.add(toolCall.copy(
                            output = listOf(UIMessagePart.Text("""{"status":"denied","error":"Tool execution denied: requires user approval in proactive mode"}""")),
                            approvalState = ToolApprovalState.Denied("Proactive mode: requires approval")
                        ))
                    } else {
                        try {
                            val args = try {
                                json.parseToJsonElement(toolCall.input.ifBlank { "{}" })
                            } catch (e: Exception) {
                                JsonObject(emptyMap())
                            }
                            if (AutonomousToolReplayPolicy.shouldBlockReplay(toolDef.name, toolCall.input, uncertainCalls)) {
                                val blockedResult = """{"status":"result_uncertain","executed":false,"reason":"相同副作用步骤上轮结果不确定，已阻止原样重放；请先只读核实是否已生效。"}"""
                                onToolCompleted(toolCall.toolCallId, toolDef.name, toolCall.input, blockedResult)
                                executedTools.add(toolCall.copy(output = listOf(UIMessagePart.Text(blockedResult))))
                                continue
                            }
                            onToolStarting(toolCall.toolCallId, toolDef.name, toolCall.input)
                            val executionArgs = if (args is JsonObject && toolCall.toolCallId.isNotBlank()) {
                                buildJsonObject {
                                    args.forEach { (key, value) -> put(key, value) }
                                    put("_tool_call_id", toolCall.toolCallId)
                                    if (autonomousWakeId != null && toolDef.name == WORKSPACE_DELEGATE) {
                                        put("_workspace_message_id", processedMessage.id.toString())
                                    }
                                }
                            } else args
                            val result = toolDef.execute(executionArgs)
                            val resultText = result.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
                            onToolCompleted(toolCall.toolCallId, toolDef.name, toolCall.input, resultText)
                            executedTools.add(toolCall.copy(
                                output = result,
                                approvalState = if (toolDef.needsApproval) {
                                    ToolApprovalState.Approved
                                } else {
                                    toolCall.approvalState
                                },
                            ))
                        } catch (e: Exception) {
                            if (e is CancellationException) {
                                if (persistToChat) {
                                    executedTools.add(
                                        toolCall.copy(
                                            output = listOf(UIMessagePart.Text("""{"status":"cancelled","error":"Generation cancelled before tool execution completed."}""")),
                                            approvalState = ToolApprovalState.Denied("Generation cancelled"),
                                        )
                                    )
                                    val cancelledMessage = processedMessage.copy(parts = processedMessage.parts.map { part ->
                                        if (part is UIMessagePart.Tool) {
                                            executedTools.find { it.toolCallId == part.toolCallId } ?: part
                                        } else part
                                    })
                                    withContext(NonCancellable) {
                                        if (autonomousWakeId != null) {
                                            updateOrAppendAiMessage(conversationId, cancelledMessage.withAutonomousWakeId(autonomousWakeId))
                                        }
                                    }
                                }
                                throw e
                            }
                            onToolUncertain(
                                toolCall.toolCallId,
                                toolDef.name,
                                toolCall.input,
                                e.message ?: e::class.simpleName.orEmpty(),
                            )
                            uncertainCalls += AutonomousToolReplayPolicy.key(toolDef.name, toolCall.input)
                            val errorJson = buildJsonObject {
                                put("error", e.message ?: e::class.simpleName.orEmpty())
                                put("status", "result_uncertain")
                            }.toString()
                            executedTools.add(toolCall.copy(
                                output = listOf(UIMessagePart.Text(errorJson))
                            ))
                        }
                    }
                } finally {
                    val progressMessage = processedMessage.copy(parts = processedMessage.parts.map { part ->
                        if (part is UIMessagePart.Tool) {
                            executedTools.find { it.toolCallId == part.toolCallId } ?: part
                        } else part
                    })
                    saveProgress(messages.dropLast(1) + progressMessage)
                }
            }

            val updatedParts = processedMessage.parts.map { part ->
                if (part is UIMessagePart.Tool) {
                    executedTools.find { it.toolCallId == part.toolCallId } ?: part
                } else {
                    part
                }
            }
            val finalizedAt = if (isLastFinalizeRound) kotlin.time.Clock.System.now() else null
            val updatedMessage = processedMessage.copy(parts = updatedParts.map { part ->
                if (part is UIMessagePart.Reasoning && part.finishedAt == null && finalizedAt != null) {
                    part.copy(finishedAt = finalizedAt)
                } else part
            }).let { if (isLastRound) it.withFinalBackgroundQuestions() else it }
            messages[messages.lastIndex] = updatedMessage
            if (persistToChat) updateOrAppendAiMessage(conversationId, updatedMessage.withAutonomousWakeId(autonomousWakeId))
            saveProgress(messages)
            onToolProgress(messages)
            if (isLastFinalizeRound) break
        }

            Result.success(Unit)
        } catch (failure: Throwable) {
            Result.failure(failure)
        }
        finalizeUnfinishedReasoning()
        generationResult.getOrThrow()
        return Triple(messages, hasToolCalls, hasJumpFlag)
    }

    private suspend fun <T> runCatchingCancellable(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    private fun isFinalizingWhitelistedTool(toolName: String, input: String): Boolean {
        return when (toolName) {
            "autonomous_item_manage", "update_next_thought", "schedule_next_wake",
            "post_notification", "vibrate" -> true
            "app_switch" -> runCatching {
                json.parseToJsonElement(input).jsonObject["action"]?.jsonPrimitive?.contentOrNull == "bring_chat_to_front"
            }.getOrDefault(false)
            else -> false
        }
    }

    private suspend fun saveProactiveMessage(
        conversationId: Uuid,
        existingConversation: Conversation?,
        assistantUuid: Uuid,
    ) {
        val session = chatService.getOrCreateSession(conversationId)
        session.saveMutex.withLock {
            if (existingConversation == null) {
                val exists = conversationRepository.existsConversationById(conversationId)
                if (!exists) {
                    val currentConv = chatService.getConversationFlow(conversationId).value
                    conversationRepository.insertConversation(currentConv.copy(assistantId = assistantUuid))
                }
            }
            chatService.saveConversation(
                conversationId,
                chatService.getConversationFlow(conversationId).value
            )
        }
    }

    private fun showProactiveNotification(
        context: Context,
        conversationId: Uuid,
        senderName: String,
        message: String,
    ) {
        val intent = Intent(context, RouteActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("conversationId", conversationId.toString())
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            conversationId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val shown = context.sendNotification(
            channelId = CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID,
            notificationId = 20002
        ) {
            title = senderName
            content = message.take(100)
            autoCancel = true
            useDefaults = true
            category = NotificationCompat.CATEGORY_MESSAGE
            contentIntent = pendingIntent
            useBigTextStyle = true
        }

        SchedulerDiagnostics.logNotification(
            target = "WorkflowWake",
            shown = shown,
            details = "sender='$senderName', content='${message.take(60)}...'",
        )
    }
}

internal fun hasRecentAutonomousWakeNotice(messages: List<UIMessage>): Boolean =
    messages.asReversed()
        .takeWhile { it.role != MessageRole.USER }
        .any { it.metadata?.get("autonomous_wake_notification")?.toString() == "true" }
