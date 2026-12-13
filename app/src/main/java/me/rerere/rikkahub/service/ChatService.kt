/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.service

import me.rerere.rikkahub.data.ai.markToolContextOmitted

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.MessageRole
import me.rerere.ai.core.ReasoningLevel
import me.rerere.ai.core.Tool
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelAbility
import me.rerere.rikkahub.data.service.MemoryBankService
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessageAnnotation
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.canResumeToolExecution
import me.rerere.ai.ui.finishPendingTools
import me.rerere.ai.ui.finishReasoning
import me.rerere.ai.ui.isEmptyInputMessage
import me.rerere.ai.ui.limitContext
import me.rerere.rikkahub.data.ai.ChatModelSelection
import me.rerere.rikkahub.data.ai.LimitedChatModelSelector
import me.rerere.common.android.Logging
import me.rerere.rikkahub.AppScope
import me.rerere.rikkahub.CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID
import me.rerere.rikkahub.CHAT_LIVE_UPDATE_NOTIFICATION_CHANNEL_ID
import me.rerere.rikkahub.R
import me.rerere.rikkahub.RouteActivity
import me.rerere.rikkahub.data.ai.JumpTagHandler
import me.rerere.rikkahub.data.ai.GenerationChunk
import me.rerere.rikkahub.data.ai.GenerationHandler
import me.rerere.rikkahub.data.ai.GENERATED_IMAGE_TOOL_NAME
import me.rerere.rikkahub.data.ai.GeneratedImageStatus
import me.rerere.rikkahub.data.ai.buildCompressPrompt
import me.rerere.rikkahub.data.ai.buildPreviousSummaryBlock
import me.rerere.rikkahub.data.ai.extractCompressionSummaries
import me.rerere.rikkahub.data.ai.generatedImageRequestOrNull
import me.rerere.rikkahub.data.ai.generatedImageStatus
import me.rerere.rikkahub.data.ai.splitMessagesForCompression
import me.rerere.rikkahub.data.ai.toCardMessage
import me.rerere.rikkahub.data.ai.toGeneratedImageRequestOrNull
import me.rerere.rikkahub.data.ai.mcp.McpManager
import me.rerere.rikkahub.data.ai.tools.LocalTools
import me.rerere.rikkahub.data.ai.tools.PluginEventActor
import me.rerere.rikkahub.data.ai.tools.PluginOperationEvent
import me.rerere.rikkahub.data.ai.tools.isExpiredInsightEvent
import me.rerere.rikkahub.data.ai.tools.CALENDAR_DAY_EVENT_SOURCE
import me.rerere.rikkahub.data.ai.tools.calendarDayEventText
import me.rerere.rikkahub.data.ai.tools.isSupportedPluginAction
import me.rerere.rikkahub.data.ai.tools.toMessageNode
import me.rerere.rikkahub.data.ai.tools.SystemTools
import me.rerere.rikkahub.data.ai.tools.ToolNaming
import me.rerere.rikkahub.data.ai.tools.createSearchTools
import me.rerere.rikkahub.data.ai.tools.createSkillTools
import me.rerere.rikkahub.data.ai.tools.createWorkspaceTools
import me.rerere.rikkahub.data.ai.tools.WorkspaceAgent
import me.rerere.rikkahub.data.ai.tools.workspaceAgentToolNames
import me.rerere.rikkahub.data.ai.tools.withoutDelegatedWorkspaceTools
import me.rerere.rikkahub.data.files.SkillManager
import me.rerere.rikkahub.plugin.loader.PluginLoader
import me.rerere.rikkahub.plugin.provider.PluginToolProvider
import me.rerere.rikkahub.data.ai.transformers.Base64ImageToLocalFileTransformer
import me.rerere.rikkahub.data.ai.transformers.RegexOutputTransformer
import me.rerere.rikkahub.data.ai.transformers.TemplateTransformer
import me.rerere.rikkahub.data.ai.transformers.ThinkTagTransformer
import me.rerere.rikkahub.data.ai.transformers.ThoughtTagTransformer
import me.rerere.rikkahub.data.ai.transformers.PatTagTransformer
import me.rerere.rikkahub.data.ai.tools.toPatDisplayText
import me.rerere.rikkahub.data.ai.transformers.buildWorkspacePrompt
import me.rerere.rikkahub.data.repository.WorkspaceRepository
import me.rerere.workspace.WorkspaceShellStatus
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.findModelById
import me.rerere.rikkahub.data.datastore.findProvider
import me.rerere.rikkahub.data.datastore.getAssistantById
import me.rerere.rikkahub.data.datastore.getCurrentAssistant
import me.rerere.rikkahub.data.datastore.getCurrentChatModel
import me.rerere.rikkahub.data.files.FilesManager
import me.rerere.rikkahub.data.model.Conversation
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.rikkahub.data.model.MemoryMode
import me.rerere.rikkahub.data.memory.v1.MemoryDateUtils
import me.rerere.rikkahub.data.memory.v1.MemoryConstants
import me.rerere.rikkahub.data.memory.v1.MemoryRepositoryV1
import me.rerere.rikkahub.data.model.AssistantAffectScope
import me.rerere.rikkahub.data.model.replaceRegexes
import me.rerere.rikkahub.data.model.toMessageNode
import me.rerere.rikkahub.data.model.removeUnresumableToolCalls
import me.rerere.rikkahub.data.repository.ConversationRepository
import me.rerere.rikkahub.data.repository.FolderRepository
import me.rerere.rikkahub.data.repository.MemoryRepository
import me.rerere.rikkahub.data.service.ChatImageGenerationWorker
import me.rerere.rikkahub.web.BadRequestException
import me.rerere.rikkahub.web.NotFoundException
import me.rerere.rikkahub.utils.applyPlaceholders
import me.rerere.rikkahub.utils.sendNotification
import me.rerere.rikkahub.utils.cancelNotification
import java.time.Instant
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.uuid.Uuid

private const val TAG = "ChatService"

data class ChatError(
    val id: Uuid = Uuid.random(),
    val title: String? = null,
    val error: Throwable,
    val conversationId: Uuid? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val solution: ChatErrorSolution? = null,
)

enum class ChatErrorSolution {
    CheckTitleModelSettings,
}

private val outputTransformers by lazy {
    listOf(
        ThinkTagTransformer,
        ThoughtTagTransformer,
        PatTagTransformer,
        Base64ImageToLocalFileTransformer,
        RegexOutputTransformer,
    )
}

class ChatService(
    private val context: Application,
    private val appScope: AppScope,
    private val settingsStore: SettingsStore,
    private val conversationRepo: ConversationRepository,
    private val memoryRepository: MemoryRepository,
    private val generationHandler: GenerationHandler,
    private val templateTransformer: TemplateTransformer,
    private val providerManager: ProviderManager,
    private val localTools: LocalTools,
    val mcpManager: McpManager,
    private val filesManager: FilesManager,
    private val skillManager: SkillManager,
    private val pluginToolProvider: PluginToolProvider,
    private val pluginLoader: PluginLoader,
    private val workspaceRepository: WorkspaceRepository,
    private val workspaceAgent: WorkspaceAgent,
    private val memoryBankService: MemoryBankService,
    private val folderRepository: FolderRepository,
    private val toolSurfaceBuilder: me.rerere.rikkahub.data.ai.tools.ToolSurfaceBuilder,
    private val desireRepository: me.rerere.rikkahub.data.ai.desire.DesireRepository? = null,
    private val affectiveRepository: me.rerere.rikkahub.data.ai.affect.AffectiveRepository? = null,
    private val jevEventClassifier: me.rerere.rikkahub.data.ai.affect.JevEventClassifier? = null,
    private val desireScheduler: me.rerere.rikkahub.data.ai.desire.DesireScheduler? = null,
    private val autonomousWakeScheduler: me.rerere.rikkahub.data.ai.desire.AutonomousWakeScheduler? = null,
    private val memoryImageService: me.rerere.rikkahub.data.memory.v1.MemoryImageService? = null,
    private val usageRecorder: me.rerere.rikkahub.data.ai.UsageRecorder? = null,
    private val conversationJumpNavigator: ConversationJumpNavigator? = null,
) {
    private val navigator: ConversationJumpNavigator by lazy {
        conversationJumpNavigator ?: ConversationJumpNavigator(
            context = context,
            appEventBus = org.koin.java.KoinJavaComponent.get(me.rerere.rikkahub.data.event.AppEventBus::class.java)
        )
    }

    // 统一会话管理
    private val sessions = ConcurrentHashMap<Uuid, ConversationSession>()
    private val _sessionsVersion = MutableStateFlow(0L)
    private val limitedChatModelSelector = LimitedChatModelSelector { provider ->
        providerManager.getProviderByType(provider).listModels(provider).mapTo(mutableSetOf()) { it.modelId }
    }

    // 错误状态
    private val _errors = MutableStateFlow<List<ChatError>>(emptyList())
    val errors: StateFlow<List<ChatError>> = _errors.asStateFlow()

    fun addError(
        error: Throwable,
        conversationId: Uuid? = null,
        title: String? = null,
        solution: ChatErrorSolution? = null,
    ) {
        if (error is CancellationException) return
        _errors.update {
            it + ChatError(title = title, error = error, conversationId = conversationId, solution = solution)
        }
    }

    fun dismissError(id: Uuid) {
        _errors.update { list -> list.filter { it.id != id } }
    }

    fun clearAllErrors() {
        _errors.value = emptyList()
    }

    // 生成完成流
    private val _generationDoneFlow = MutableSharedFlow<Uuid>()
    val generationDoneFlow: SharedFlow<Uuid> = _generationDoneFlow.asSharedFlow()

    // 前台状态管理
    private val _isForeground = MutableStateFlow(false)
    val isForeground: StateFlow<Boolean> = _isForeground.asStateFlow()

    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_START -> _isForeground.value = true
            Lifecycle.Event.ON_STOP -> _isForeground.value = false
            else -> {}
        }
    }

    // 标记 lifecycleObserver 是否已真正 addObserver 成功。
    // 用于规避 init 的 post 任务还没执行就被 cleanup() 的竞态:
    // 若 addObserver 是异步派发到主线程, cleanup 可能在它之前执行 removeObserver,
    // 此时 observer 实际没挂上(后续 ON_START/ON_STOP 回调丢失, 前后台状态失效)。
    private val observerAdded = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    // 真正执行 addObserver 的 Runnable, 保存引用供 cleanup 精确取消 pending 的 post,
    // 避免用 removeCallbacksAndMessages(null) 误删同 handler 上其它任务。
    private val addObserverRunnable = Runnable {
        try {
            ProcessLifecycleOwner.get().lifecycle.addObserver(lifecycleObserver)
            observerAdded.set(true)
            Log.i(TAG, "Lifecycle observer added")
        } catch (e: Exception) {
            // 例如 ProcessLifecycleOwner 尚未就绪等异常边界, 记日志不崩
            Log.e(TAG, "Failed to add lifecycle observer", e)
        }
    }

    init {
        // 添加生命周期观察者。ProcessLifecycleOwner.get().lifecycle.addObserver
        // 强制要求主线程调用。正常情况下 ChatService 由 RikkaHubApp.onCreate 的
        // 预热调用在主线程构造, 这里直接执行即可。这里加线程判断 + 派发, 是给
        // "万一未来又出现一个在后台线程首次访问 ChatService 的新入口"兜底:
        // 不让它直接崩, 而是把 addObserver 派发到主线程异步执行。
        if (Looper.myLooper() == Looper.getMainLooper()) {
            addObserverRunnable.run()
        } else {
            Log.w(TAG, "ChatService constructed off main thread; dispatching addObserver to main thread")
            mainHandler.post(addObserverRunnable)
        }
    }

    fun cleanup() = runCatching {
        // 同样在主线程操作 observer, 与 addObserver 的执行线程保持一致,
        // 规避"post 中的 add 还没执行, 这里先 remove"导致 observer 实际没挂上的竞态。
        val removeObserverRunnable = Runnable {
            try {
                if (observerAdded.get()) {
                    ProcessLifecycleOwner.get().lifecycle.removeObserver(lifecycleObserver)
                    observerAdded.set(false)
                    Log.i(TAG, "Lifecycle observer removed")
                } else {
                    // observer 还没成功 add, 说明 init 的 post 任务可能尚未执行;
                    // 精确取消 pending 的 add, 避免它在 cleanup 之后才跑导致 observer 残留挂载。
                    // 注: Handler.removeCallbacks 返回 void, 无法据返回值判断是否真有任务被取消,
                    // 这里只是尽力取消, 取消不到也无害(任务里会因 observerAdded 仍为 false 而照常 add)。
                    mainHandler.removeCallbacks(addObserverRunnable)
                    Log.i(TAG, "Cancelled pending lifecycle observer add (cleanup before add)")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to remove lifecycle observer", e)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            removeObserverRunnable.run()
        } else {
            mainHandler.post(removeObserverRunnable)
            Unit
        }
        sessions.values.forEach { it.cleanup() }
        sessions.clear()
    }

    // ---- Session 管理 ----

    internal fun getOrCreateSession(conversationId: Uuid): ConversationSession {
        return sessions.computeIfAbsent(conversationId) { id ->
            val settings = settingsStore.settingsFlow.value
            ConversationSession(
                id = id,
                initial = Conversation.ofId(
                    id = id,
                    assistantId = settings.getCurrentAssistant().id
                ),
                scope = appScope,
                onIdle = { removeSession(it) }
            ).also {
                _sessionsVersion.value++
                Log.i(TAG, "createSession: $id (total: ${sessions.size + 1})")
            }
        }
    }

    private fun removeSession(conversationId: Uuid) {
        val session = sessions[conversationId] ?: return
        if (session.isInUse) {
            Log.d(TAG, "removeSession: skipped $conversationId (still in use)")
            return
        }
        if (sessions.remove(conversationId, session)) {
            session.cleanup()
            _sessionsVersion.value++
            Log.i(TAG, "removeSession: $conversationId (remaining: ${sessions.size})")
        }
    }

    // ---- 引用管理 ----

    fun addConversationReference(conversationId: Uuid) {
        getOrCreateSession(conversationId).acquire()
    }

    fun removeConversationReference(conversationId: Uuid) {
        sessions[conversationId]?.release()
    }

    private fun launchWithConversationReference(
        conversationId: Uuid,
        block: suspend () -> Unit
    ): Job = appScope.launch {
        addConversationReference(conversationId)
        try {
            block()
        } finally {
            removeConversationReference(conversationId)
        }
    }

    // ---- 对话状态访问 ----

    fun getConversationFlow(conversationId: Uuid): StateFlow<Conversation> {
        return getOrCreateSession(conversationId).state
    }

    suspend fun recordCalendarDay(conversationId: Uuid, day: java.time.LocalDate) {
        val journal = memoryImageService ?: return
        val documents = journal.listDocuments("calendar_anniversary") as? JsonArray
        val eventText = calendarDayEventText(day, documents ?: JsonArray(emptyList())) ?: return
        recordPluginActionEvent(conversationId.toString(), CALENDAR_DAY_EVENT_SOURCE, "calendar_day", eventText)
    }

    suspend fun recordPluginActionEvent(
        conversationId: String?,
        pluginId: String,
        action: String,
        taskName: String,
        eventOccurredAt: Long = System.currentTimeMillis(),
    ): Boolean {
        val id = conversationId?.let { runCatching { Uuid.parse(it) }.getOrNull() } ?: return false
        if (!isSupportedPluginAction(pluginId, action) || taskName.isBlank()) return false
        val occurredAt = eventOccurredAt

        val session = getOrCreateSession(id)
        while (true) {
            val generationJob = session.getJob()
            if (generationJob?.isActive != true) break
            generationJob.join()
        }

        return session.saveMutex.withLock {
            val persisted = conversationRepo.getConversationById(id)
            val live = session.state.value
            val liveNodeIds = live.messageNodes.map { it.id.toString() }.toSet()
            val current = if (persisted != null &&
                persisted.messageNodes.all { it.id.toString() in liveNodeIds }
            ) {
                persisted.copy(
                    messageNodes = live.messageNodes,
                    missingMessageNodeIds =
                        (persisted.missingMessageNodeIds + live.missingMessageNodeIds) - liveNodeIds,
                )
            } else {
                persisted ?: live
            }
            if (pluginId in setOf("orangechat.insight", CALENDAR_DAY_EVENT_SOURCE) &&
                current.messageNodes.any { node ->
                node.currentMessage.parts.filterIsInstance<UIMessagePart.Text>().any { part ->
                    val storedName = part.metadata?.get("task_name")?.toString()?.trim('"')
                    part.metadata?.get("plugin_id")?.toString()?.trim('"') == pluginId &&
                        if (pluginId == CALENDAR_DAY_EVENT_SOURCE) {
                            storedName?.substringBefore(" · ") == taskName.substringBefore(" · ")
                        } else {
                            storedName == taskName
                        }
                }
            }) return@withLock true
            val event = PluginOperationEvent(
                eventId = "manual:${Uuid.random()}",
                pluginId = pluginId,
                action = action,
                taskName = taskName,
                actor = if (pluginId in setOf("orangechat.insight", CALENDAR_DAY_EVENT_SOURCE)) {
                    PluginEventActor.SYSTEM
                } else {
                    PluginEventActor.USER
                },
                timestamp = occurredAt,
            )
            val updated = current.copy(
                messageNodes = current.messageNodes + event.toMessageNode(),
                updateAt = Instant.now(),
            )
            conversationRepo.appendMessageNodes(updated, listOf(updated.messageNodes.last()))
            session.state.value = updated
            true
        }
    }

    suspend fun pruneExpiredInsightEvents(assistantId: String) {
        val parsedAssistantId = runCatching { Uuid.parse(assistantId) }.getOrNull() ?: return
        conversationRepo.getConversationsOfAssistant(parsedAssistantId).first().forEach { listed ->
            val session = sessions[listed.id]
            if (session == null) {
                val persisted = conversationRepo.getConversationById(listed.id) ?: return@forEach
                val retained = persisted.messageNodes.filterNot { it.currentMessage.isExpiredInsightEvent(7) }
                if (retained.size != persisted.messageNodes.size) {
                    val removed = persisted.messageNodes.filterNot { it in retained }.map { it.id.toString() }.toSet()
                    conversationRepo.updateConversation(persisted.copy(
                        messageNodes = retained,
                        missingMessageNodeIds = persisted.missingMessageNodeIds - removed,
                    ))
                }
                return@forEach
            }
            while (true) {
                val generationJob = session.getJob()
                if (generationJob?.isActive != true) break
                generationJob.join()
            }
            session.saveMutex.withLock {
                val persisted = conversationRepo.getConversationById(listed.id) ?: return@withLock
                val live = session.state.value
                val liveIds = live.messageNodes.map { it.id.toString() }.toSet()
                val current = if (persisted.messageNodes.all { it.id.toString() in liveIds }) {
                    persisted.copy(
                        messageNodes = live.messageNodes,
                        missingMessageNodeIds = (persisted.missingMessageNodeIds + live.missingMessageNodeIds) - liveIds,
                    )
                } else persisted
                val retained = current.messageNodes.filterNot { it.currentMessage.isExpiredInsightEvent(7) }
                if (retained.size == current.messageNodes.size) return@withLock
                val removed = current.messageNodes.filterNot { it in retained }.map { it.id.toString() }.toSet()
                val updated = current.copy(
                    messageNodes = retained,
                    missingMessageNodeIds = current.missingMessageNodeIds - removed,
                )
                conversationRepo.updateConversation(updated)
                session.state.value = updated
            }
        }
    }

    fun getGenerationJobStateFlow(conversationId: Uuid): Flow<Job?> {
        val session = sessions[conversationId] ?: return flowOf(null)
        return session.generationJob
    }

    fun getProcessingStatusFlow(conversationId: Uuid): StateFlow<String?> {
        val session = sessions[conversationId] ?: return MutableStateFlow(null)
        return session.processingStatus
    }

    internal fun getChatModelSelection(conversationId: Uuid): StateFlow<ChatModelSelection?> =
        getOrCreateSession(conversationId).chatModelSelection.asStateFlow()

    internal suspend fun selectRoundChatModel(
        settings: Settings,
        assistant: Assistant,
        conversationId: Uuid,
        resumedModelId: Uuid? = null,
    ): Model? {
        val configuredModelId = assistant.chatModelId ?: settings.chatModelId
        val session = getOrCreateSession(conversationId)
        val previous = session.chatModelSelection.value?.takeIf { it.model.id == resumedModelId }
        val config = settings.limitedChatModels
        val selection = if (resumedModelId != null &&
            (config.enabled || previous?.isLimited == true || resumedModelId in config.candidateIds)
        ) {
            settings.findModelById(resumedModelId)?.let { model ->
                ChatModelSelection(
                    model,
                    configuredModelId,
                    previous?.isLimited ?: (resumedModelId != configuredModelId &&
                        resumedModelId in config.candidateIds),
                )
            } ?: error("原回复使用的模型已移除，请重新生成消息")
        } else {
            limitedChatModelSelector.select(settings, configuredModelId)
        }
        currentCoroutineContext().ensureActive()
        session.chatModelSelection.value = selection
        return selection?.model
    }

    fun getConversationJobs(): Flow<Map<Uuid, Job?>> {
        return _sessionsVersion.flatMapLatest {
            val currentSessions = sessions.values.toList()
            if (currentSessions.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(currentSessions.map { s ->
                    s.generationJob.map { job -> s.id to job }
                }) { pairs ->
                    pairs.filter { it.second != null }.toMap()
                }
            }
        }
    }

    // ---- 初始化对话 ----

    suspend fun initializeConversation(conversationId: Uuid) {
        val session = getOrCreateSession(conversationId) // 确保 session 存在
        if (session.getJob()?.isActive == true && session.state.value.messageNodes.isNotEmpty()) {
            // 当前生成已基于内存中的完整会话开始，不能用可能较旧的数据库快照覆盖流式状态。
            return
        }
        // 总是从数据库重新加载最新数据，确保能显示主动消息等新内容
        val conversation = conversationRepo.getConversationById(conversationId)
        if (conversation != null) {
            updateConversation(conversationId, conversation)
            enqueuePendingGeneratedImages(conversation)
            // 只有当前选中助手与该对话的助手不一致时才写 DataStore，
            // 避免每次打开/切换对话都无条件写入 SELECT_ASSISTANT 触发 settingsFlow 全量重组
            val currentSettings = settingsStore.settingsFlow.value
            if (currentSettings.assistantId != conversation.assistantId) {
                settingsStore.updateAssistant(conversation.assistantId)
            }
        } else {
            // 新建对话, 并添加预设消息
            val currentSettings = settingsStore.settingsFlowRaw.first()
            val assistant = currentSettings.getCurrentAssistant()
            val newConversation = Conversation.ofId(
                id = conversationId,
                assistantId = assistant.id,
                newConversation = true
            ).updateCurrentMessages(assistant.presetMessages)
            updateConversation(conversationId, newConversation)
        }
    }

    // ---- 发送消息 ----

    fun sendMessage(
        conversationId: Uuid,
        content: List<UIMessagePart>,
        answer: Boolean = true,
        onMessagePersisted: ((Result<Unit>) -> Unit)? = null,
    ) {
        if (content.isEmptyInputMessage()) return

        val session = getOrCreateSession(conversationId)
        val autonomousJobToFinish = session.requestStopAfterCurrentAutonomousStep()

        val job = appScope.launch {
            var messagePersisted = false
            try {
                val (settings, message) = session.messageSendMutex.withLock {
                    if (autonomousJobToFinish != null) autonomousJobToFinish.join()
                    else session.getJob()?.cancel()
                    val settings = settingsStore.settingsFlow.first()

                    // Persist each queued user message before claiming the generation slot. A later send can
                    // cancel this generation only after its own message has been safely appended.
                    val (assistant, processedContent, userMsgId) = session.saveMutex.withLock {
                        val latestConversation = session.state.value
                        val assistant = settings.getAssistantById(latestConversation.assistantId)
                            ?: settings.getCurrentAssistant()
                        val processedContent = preprocessUserInputParts(content, assistant)

                        val userMessage = UIMessage(
                            role = MessageRole.USER,
                            parts = processedContent,
                        )
                        val newConversation = latestConversation.copy(
                            messageNodes = latestConversation.messageNodes + userMessage.toMessageNode(),
                        )
                        saveConversation(conversationId, newConversation)
                        Triple(assistant, processedContent, userMessage.id)
                    }
                    messagePersisted = true
                    onMessagePersisted?.invoke(Result.success(Unit))
                    if (!assistant.storyModeEnabled && assistant.isCompanionEnabled) {
                        val text = processedContent.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
                        val receivedAt = System.currentTimeMillis()
                        val generation = affectiveRepository?.generation(assistant) ?: 0L
                        withContext(NonCancellable) {
                            try {
                                affectiveRepository?.onUserMessage(assistant, userMsgId.toString(), text, receivedAt, generation) {
                                    if (text.isNotBlank() && assistant.usesJevClassifier) {
                                        val recentConversation = session.state.value.currentMessages
                                            .filter { it.id != userMsgId && (it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT) }
                                            .takeLast(6).mapNotNull { message ->
                                                message.toText().trim().takeIf { it.isNotEmpty() }
                                                    ?.let { "${if (message.role == MessageRole.USER) "用户" else "助手"}：$it" }
                                            }.joinToString("\n")
                                        runCatching { jevEventClassifier?.classify(settings, assistant, text, recentConversation) }
                                            .onFailure { Log.w(TAG, "Failed to classify companion event", it) }.getOrNull()
                                    } else null
                                }
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed to record companion message", e)
                            }
                        }
                    }
                    session.setJob(currentCoroutineContext()[Job])
                    settings to Triple(assistant, processedContent, userMsgId)
                }
                val (assistant, processedContent, userMsgId) = message

                val persistedUserMessage = UIMessage(
                    id = userMsgId,
                    role = MessageRole.USER,
                    parts = processedContent,
                )
                appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        memoryImageService?.indexChatMessage(
                            assistant.id.toString(), conversationId.toString(), persistedUserMessage
                        )
                    }.onFailure { Log.w(TAG, "Failed to index user chat images", it) }
                }

                // 用户发送消息时重置主动消息计时器（异步执行，不阻塞发消息主流程）
                try {
                    val proactiveSetting = settings.proactiveMessageSetting
                    if (proactiveSetting.enabled) {
                        me.rerere.rikkahub.data.service.ProactiveMessageService.resetTimer(context, proactiveSetting)
                    }
                } catch (e: Exception) {
                    android.util.Log.w("ChatService", "Failed to reset proactive timer", e)
                }

                if (assistant.autonomousWakeEnabled) {
                    try {
                        autonomousWakeScheduler?.deferForUserMessage(
                            assistant.id.toString(),
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to defer autonomous wake after user message", e)
                    }
                }

                // 触发自动 master_message（真实用户消息成功持久化后）
                // 关键: 在进入当轮 AI 生成上下文构造前串行完成 applyEventOnce，保证当轮依恋/亲密度状态即时更新并注入当轮 prompt
                if (me.rerere.rikkahub.data.ai.desire.LegacyDesireFeature.enabled && assistant.desireSystemEnabled && desireRepository != null) {
                    runCatching {
                        val eventId = "${assistant.id}_${conversationId}_${userMsgId}_master_message"
                        desireRepository.applyMasterMessageOnce(
                            assistantId = assistant.id.toString(),
                            eventId = eventId,
                            sourceId = userMsgId.toString(),
                        )
                    }.onFailure { e ->
                        Log.w(TAG, "Failed to apply master_message desire event", e)
                    }
                    // 重新排期下一检查放在后台协程执行，不阻塞主流程
                    appScope.launch {
                        runCatching {
                            desireScheduler?.scheduleNextCheck(assistant.id.toString())
                        }.onFailure { e ->
                            Log.w(TAG, "Failed to schedule next desire check", e)
                        }
                    }
                }

                // 触发 message_sent 事件钩子
                // 关键: 这里用 appScope.launch 提交独立协程, 而不是直接 await callEvent。
                // 原因: callEvent 内部对订阅插件的 handler 在单线程 pluginDispatcher 上串行执行,
                // supabase_memory 等插件会同步 fetch 网络请求 (最长 15s 超时)。若直接 await,
                // 用户点发送后会卡在这里直到所有插件 handler 跑完才继续走 sendMessage 后续逻辑。
                // 改为 fire-and-forget 提交到 AppScope (SupervisorJob) 上, 不挂在当前 sendMessage
                // 的 job 下 —— 这样用户连续发消息触发 session.getJob()?.cancel() 取消上一条消息 job 时,
                // 不会把这次插件同步也连累取消掉 (Supabase 记录保持完整)。
                runCatching {
                    val eventData = JsonObject(
                        mapOf(
                            "assistant_id" to JsonPrimitive(assistant.id.toString()),
                            "conversation_id" to JsonPrimitive(conversationId.toString()),
                            "message" to JsonPrimitive(processedContent.mapNotNull { part ->
                                if (part is UIMessagePart.Text) part.text else null
                            }.joinToString("\n")),
                            "role" to JsonPrimitive("user"),
                            "timestamp" to JsonPrimitive(System.currentTimeMillis())
                        )
                    )
                    appScope.launch {
                        try {
                            pluginLoader.callEvent("message_sent", eventData)
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to trigger message_sent event", e)
                        }
                    }
                }.onFailure { e ->
                    Log.w(TAG, "Failed to trigger message_sent event", e)
                }

                // 保存用户消息到外置记忆库（fire-and-forget，不阻塞后续生成流程）
                try {
                    val settingsRaw = settingsStore.settingsFlowRaw.first()
                    val externalMemoryConfigs = if (assistant.isExternalMemoryEnabled) {
                        settingsRaw.externalMemories.filter {
                            it.enabled && it.id in assistant.externalMemoryIds && it.autoSaveMessages
                        }
                    } else {
                        emptyList()
                    }
                    if (externalMemoryConfigs.isNotEmpty()) {
                        val messageText = processedContent.mapNotNull { part ->
                            if (part is UIMessagePart.Text) part.text else null
                        }.joinToString("\n")
                        externalMemoryConfigs.forEach { config ->
                            appScope.launch {
                                runCatching {
                                    val service = me.rerere.rikkahub.data.service.ExternalMemoryService(config)
                                    service.saveMessage(
                                        assistantId = assistant.id.toString(),
                                        conversationId = conversationId.toString(),
                                        role = "user",
                                        content = messageText,
                                    )
                                }.onFailure {
                                    Log.w(TAG, "Failed to save user message to external memory ${config.name}", it)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to save user message to external memory", e)
                }

                // 开始补全
                if (answer) {
                    handleMessageComplete(conversationId)
                }

                _generationDoneFlow.emit(conversationId)
            } catch (e: Exception) {
                if (!messagePersisted) {
                    onMessagePersisted?.invoke(Result.failure(e))
                }
                e.printStackTrace()
                Log.e(TAG, "sendMessage failed, conversationId=$conversationId", e)
                addError(e, conversationId, title = context.getString(R.string.error_title_send_message))
            }
        }
        job.invokeOnCompletion { cause ->
            if (cause != null) {
                onMessagePersisted?.invoke(Result.failure(cause))
            }
        }
    }

    suspend fun sendMessageAndAwaitPersistence(
        conversationId: Uuid,
        content: List<UIMessagePart>,
        answer: Boolean = true,
    ) {
        val persisted = CompletableDeferred<Unit>()
        sendMessage(conversationId, content, answer) { result ->
            result.fold(persisted::complete) { persisted.completeExceptionally(it) }
        }
        persisted.await()
    }

    // ---- 添加主动消息 ----

    fun addProactiveMessage(conversationId: Uuid, aiMessage: UIMessage) {
        launchWithConversationReference(conversationId) {
            try {
                appendProactiveAiMessageUnderLock(conversationId, aiMessage)
            } catch (e: Exception) {
                Log.e(TAG, "addProactiveMessage failed, conversationId=$conversationId", e)
            }
        }
    }

    /**
     * 在 saveMutex 保护下，把 AI 主动生成的消息追加到对话并落库。
     * 与 sendMessage/regenerate 等共享同一把锁，避免 read-modify-write 竞态导致消息被覆盖。
     */
    private suspend fun appendProactiveAiMessageUnderLock(
        conversationId: Uuid,
        aiMessage: UIMessage,
    ) {
        val session = getOrCreateSession(conversationId)

        // 等待当前正在进行的生成任务（如果有）先完全结束，再追加这条主动消息。
        // 原因：主生成流程会按 index 位置往它自己的消息节点写入流式增量内容
        // (Conversation.updateCurrentMessages 是按位置对齐的，不认节点归属)。
        // 如果不等待，这里基于当下状态追加的新节点会占据下一个 index 位置，
        // 导致主生成流程后续到达的 chunk 被错误地合并进这条主动消息节点里，
        // 表现为消息分支 <2/2> 错乱、内容被覆盖。
        session.getJob()?.let { job ->
            if (job.isActive) {
                Log.i(TAG, "appendProactiveAiMessageUnderLock: waiting for ongoing generation to finish, conversationId=$conversationId")
                job.join()
            }
        }

        session.saveMutex.withLock {
            // 优先从数据库读取完整对话，避免 session 被 idle 清除后用空对话覆盖数据库已有数据
            val currentConversation = conversationRepo.getConversationById(conversationId)
                ?: session.state.value
            val updated = currentConversation.copy(
                messageNodes = currentConversation.messageNodes + aiMessage.toMessageNode(),
                updateAt = java.time.Instant.now()
            )
            updateConversation(conversationId, updated)
            saveConversation(conversationId, updated)
        }
    }

    // ---- 语音通话被拒接通知 ----

    /**
     * AI 主动发起的语音通话被用户拒接时, 另起一轮轻量文本生成,
     * 把"电话被挂断"作为新的一条独立 assistant 消息追加进对话.
     * 不走工具调用循环 / 插件事件钩子 / 外置记忆库 / 标题建议生成,
     * 参考 generateTitle / generateSuggestion 的轻量调用方式.
     */
    fun notifyVoiceCallDeclined(conversationId: Uuid) {
        appScope.launch(Dispatchers.IO) {
            try {
                val session = getOrCreateSession(conversationId)

                // 等待当前正在进行的主生成任务（如果有）先完全结束，再读取历史、生成反馈。
                // 1) 保证读到的对话历史是完整、最新的，不会读到 AI 还没说完那半句话的旧状态；
                // 2) 保证后面 addProactiveMessage 追加反馈时不会跟还在跑的流式生成发生位置错位。
                session.getJob()?.let { job ->
                    if (job.isActive) {
                        Log.i(TAG, "notifyVoiceCallDeclined: waiting for ongoing generation to finish, conversationId=$conversationId")
                        job.join()
                    }
                }

                val settings = settingsStore.settingsFlow.first()
                // 优先从数据库取完整对话, 避免 session 被 idle 清除后用空对话覆盖
                val currentConversation = conversationRepo.getConversationById(conversationId)
                    ?: getConversationFlow(conversationId).value
                val assistant = settings.getAssistantById(currentConversation.assistantId)
                    ?: settings.getCurrentAssistant()
                val model = settings.findModelById(assistant.chatModelId ?: settings.chatModelId)
                if (model == null) {
                    Log.e(TAG, "notifyVoiceCallDeclined: no model found, conversationId=$conversationId")
                    return@launch
                }
                val provider = model.findProvider(settings.providers)
                if (provider == null) {
                    Log.e(TAG, "notifyVoiceCallDeclined: no provider found, conversationId=$conversationId, modelId=${model.id}")
                    return@launch
                }
                val providerHandler = providerManager.getProviderByType(provider)

                val historyMessages = currentConversation.currentMessages
                    .limitContext(assistant.contextMessageSize)

                // 记录生成开始前的消息节点数量，作为"生成期间是否有新消息插入"的判断基准
                val nodeCountBeforeGeneration = currentConversation.messageNodes.size

                val eventDescription = "[系统事件] 你刚刚主动发起的语音通话邀请被用户直接挂断了（拒接，未接听）。请用你自己的语气自然地回应这件事，简短即可，不要提及\"系统事件\"\"工具\"等技术词汇，不要用引号或标注包裹，就当作正常聊天说一句话。"

                val messages = buildList {
                    if (assistant.systemPrompt.isNotEmpty()) {
                        add(UIMessage(role = MessageRole.SYSTEM, parts = listOf(UIMessagePart.Text(assistant.systemPrompt))))
                    }
                    addAll(historyMessages)
                    add(UIMessage.user(eventDescription))
                }

                val result = providerHandler.generateText(
                    providerSetting = provider,
                    messages = messages,
                    params = TextGenerationParams(
                        model = model,
                        temperature = assistant.temperature ?: 0.8f,
                        topP = assistant.topP,
                        maxTokens = assistant.maxTokens,
                        reasoningLevel = ReasoningLevel.OFF,
                        customHeaders = buildList {
                            addAll(assistant.customHeaders)
                            addAll(model.customHeaders)
                        },
                        customBody = buildList {
                            addAll(assistant.customBodies)
                            addAll(model.customBodies)
                        },
                    ),
                )

                val replyText = result.choices[0].message?.toText()?.trim().orEmpty()
                if (replyText.isBlank()) {
                    Log.w(TAG, "notifyVoiceCallDeclined: empty reply, conversationId=$conversationId")
                    return@launch
                }

                // 生成耗时期间，用户可能已经发了新消息 —— 这种情况下这句"被挂断了"的抱怨已经不合语境，直接放弃写入
                val latestConversation = conversationRepo.getConversationById(conversationId)
                    ?: getConversationFlow(conversationId).value
                val newNodesSinceStart = if (latestConversation.messageNodes.size > nodeCountBeforeGeneration) {
                    latestConversation.messageNodes.subList(nodeCountBeforeGeneration, latestConversation.messageNodes.size)
                } else {
                    emptyList()
                }
                val userSentNewMessage = newNodesSinceStart.any { node ->
                    node.messages.any { it.role == MessageRole.USER }
                }
                if (userSentNewMessage) {
                    Log.i(TAG, "notifyVoiceCallDeclined: user already sent a new message during generation, skip. conversationId=$conversationId")
                    return@launch
                }

                val aiMessage = UIMessage(
                    role = MessageRole.ASSISTANT,
                    parts = listOf(UIMessagePart.Text(replyText))
                )
                addProactiveMessage(conversationId, aiMessage)

                if (!isForeground.value) {
                    val senderName = if (assistant.useAssistantAvatar) {
                        assistant.name.ifEmpty { context.getString(R.string.assistant_page_default_assistant) }
                    } else {
                        model.displayName
                    }
                    sendGenerationDoneNotification(conversationId, senderName)
                }
            } catch (e: Exception) {
                Log.e(TAG, "notifyVoiceCallDeclined failed, conversationId=$conversationId", e)
            }
        }
    }

    private fun preprocessUserInputParts(parts: List<UIMessagePart>, assistant: Assistant): List<UIMessagePart> {
        return parts.map { part ->
            when (part) {
                is UIMessagePart.Text -> {
                    part.copy(
                        text = part.text.replaceRegexes(
                            assistant = assistant,
                            scope = AssistantAffectScope.USER,
                            visual = false
                        )
                    )
                }

                else -> part
            }
        }
    }

    // ---- 重新生成消息 ----

    fun regenerateAtMessage(
        conversationId: Uuid,
        message: UIMessage,
        regenerateAssistantMsg: Boolean = true
    ) {
        val session = getOrCreateSession(conversationId)
        session.getJob()?.cancel()

        val job = appScope.launch {
            try {
                if (message.role == MessageRole.USER) {
                    // 如果是用户消息，则截止到当前消息
                    session.saveMutex.withLock {
                        val conversation = session.state.value
                        val node = conversation.getMessageNodeByMessage(message)
                        val indexAt = conversation.messageNodes.indexOf(node)
                        val newConversation = conversation.copy(
                            messageNodes = conversation.messageNodes.subList(0, indexAt + 1)
                        )
                        saveConversation(conversationId, newConversation)
                    }
                    handleMessageComplete(conversationId, includeLiveContext = false)
                } else {
                    if (regenerateAssistantMsg) {
                        val conversation = session.state.value
                        val node = conversation.getMessageNodeByMessage(message)
                        val nodeIndex = conversation.messageNodes.indexOf(node)
                        handleMessageComplete(conversationId, messageRange = 0..<nodeIndex, includeLiveContext = false)
                    } else {
                        session.saveMutex.withLock {
                            saveConversation(conversationId, session.state.value)
                        }
                    }
                }

                _generationDoneFlow.emit(conversationId)
            } catch (e: Exception) {
                Log.e(TAG, "regenerateAtMessage failed, conversationId=$conversationId", e)
                addError(e, conversationId, title = context.getString(R.string.error_title_regenerate_message))
            }
        }

        session.setJob(job)
    }

    // ---- 处理工具调用审批 ----

    private val wakeToolApprovals = ConcurrentHashMap<Pair<Uuid, String>, CompletableDeferred<ToolApprovalState>>()

    internal suspend fun awaitWakeToolApproval(
        conversationId: Uuid,
        toolCallId: String,
        publish: suspend () -> Unit,
    ): ToolApprovalState {
        val key = conversationId to toolCallId
        val decision = CompletableDeferred<ToolApprovalState>()
        check(wakeToolApprovals.putIfAbsent(key, decision) == null)
        return try {
            publish()
            decision.await()
        } finally {
            wakeToolApprovals.remove(key, decision)
        }
    }

    internal suspend fun withWorkspaceTaskResults(conversationId: Uuid, messages: List<UIMessage>): List<UIMessage> =
        workspaceAgent.withTaskResults(conversationId, messages)

    fun handleToolApproval(
        conversationId: Uuid,
        toolCallId: String,
        approved: Boolean,
        reason: String = "",
        answer: String? = null,
    ) {
        val newApprovalState = when {
            answer != null -> ToolApprovalState.Answered(answer)
            approved -> ToolApprovalState.Approved
            else -> ToolApprovalState.Denied(reason)
        }
        wakeToolApprovals[conversationId to toolCallId]?.let {
            it.complete(newApprovalState)
            return
        }
        val session = getOrCreateSession(conversationId)
        if (answer == null && session.state.value.currentMessages.any { message ->
                message.metadata?.containsKey("autonomous_wake_tool_protocol") == true &&
                    message.getTools().any { it.toolCallId == toolCallId }
            }
        ) return
        session.getJob()?.cancel()

        val job = appScope.launch {
            try {
                val updatedNodes = session.saveMutex.withLock {
                    val conversation = session.state.value
                    val updatedNodes = conversation.messageNodes.map { node ->
                        node.copy(
                            messages = node.messages.map { msg ->
                                msg.copy(
                                    parts = msg.parts.map { part ->
                                        when {
                                            part is UIMessagePart.Tool && part.toolCallId == toolCallId -> {
                                                part.copy(approvalState = newApprovalState)
                                            }

                                            else -> part
                                        }
                                    }
                                )
                            }
                        )
                    }
                    val updatedConversation = conversation.copy(messageNodes = updatedNodes)
                    saveConversation(conversationId, updatedConversation)
                    updatedNodes
                }

                // Check if there are still pending tools
                val hasPendingTools = updatedNodes.any { node ->
                    node.currentMessage.parts.any { part ->
                        part is UIMessagePart.Tool && part.isPending
                    }
                }

                // Only continue generation when all pending tools are handled
                if (!hasPendingTools) {
                    val resumesSkill = updatedNodes.lastOrNull()?.currentMessage?.getTools()?.any {
                        it.toolCallId == toolCallId && it.toolName == "use_skill"
                    } == true
                    val modelId = updatedNodes.lastOrNull()?.currentMessage
                        ?.takeIf { message -> message.getTools().any { it.toolCallId == toolCallId } }
                        ?.modelId
                    handleMessageComplete(
                        conversationId,
                        resumeStorySkillBatch = resumesSkill,
                        resumedModelId = modelId,
                    )
                }

                _generationDoneFlow.emit(conversationId)
            } catch (e: Exception) {
                Log.e(TAG, "handleToolApproval failed, conversationId=$conversationId, toolCallId=$toolCallId", e)
                addError(e, conversationId, title = context.getString(R.string.error_title_tool_approval))
            }
        }

        session.setJob(job)
    }

    // ---- 处理消息补全 ----

    internal fun assembleRequestTools(
        assistant: Assistant,
        settings: Settings,
        tools: List<Tool>,
        conversationId: String?,
    ): List<Tool> = generationHandler.assembleRequestTools(assistant, settings, tools, conversationId, false)

    internal suspend fun buildConversationTools(
        assistant: Assistant,
        settings: Settings,
        model: Model,
        conversationId: Uuid,
        recentMessages: List<UIMessage>,
        workspaceCwd: String?,
        autonomousWake: Boolean = false,
    ): List<Tool> = toolSurfaceBuilder.build(
        assistant = assistant,
        settings = if (me.rerere.ai.provider.BuiltInTools.Search in model.tools) {
            settings.copy(enableWebSearch = false)
        } else {
            settings
        },
        invocationContext = me.rerere.rikkahub.data.ai.tools.ToolInvocationContext(
            callerAssistantId = assistant.id.toString(),
            callerConversationId = conversationId.toString(),
            callerAssistantName = assistant.name,
            imageGenerationSystemPrompt = assistant.imageGenerationSystemPrompt,
            imageGenerationModelId = settings.imageGenerationModelId.toString(),
            modelCanSeeImages = model.inputModalities.contains(
                me.rerere.ai.provider.Modality.IMAGE,
            ),
        ),
        recentMessages = recentMessages,
        workspaceCwd = workspaceCwd,
        autonomousWake = autonomousWake,
    ).let { tools ->
        withWorkspaceDelegate(tools, assistant, settings, conversationId, workspaceCwd)
    }

    internal suspend fun withWorkspaceDelegate(
        tools: List<Tool>,
        assistant: Assistant,
        settings: Settings,
        conversationId: Uuid,
        workspaceCwd: String?,
    ): List<Tool> {
        val workspaceTools = tools.filter { it.name in workspaceAgentToolNames && it.approvalContext != null }
        val delegateModel = assistant.workspaceAgentModelId?.let(settings::findModelById)
            ?.takeIf { ModelAbility.TOOL in it.abilities }
        val workspace = assistant.workspaceId?.toString()?.let { workspaceRepository.getById(it) }
        if (workspace == null || workspaceTools.isEmpty() || delegateModel == null) {
            return tools
        }
        return buildList {
            addAll(tools.withoutDelegatedWorkspaceTools())
            add(workspaceAgent.tool(
                conversationId = conversationId,
                assistantId = assistant.id,
                model = delegateModel,
                stream = assistant.streamOutput,
                tools = workspaceTools,
                workspaceName = workspace.name,
                cwd = workspaceCwd,
                workspacePrompt = buildWorkspacePrompt(workspace, workspaceCwd),
                resolveCurrentTools = {
                    val current = getConversationFlow(conversationId).value
                    val latest = settingsStore.settingsFlow.first { !it.init }.getAssistantById(current.assistantId)
                    if (latest?.id != assistant.id) {
                        emptyList()
                    } else {
                        val workspaceId = current.workspaceId ?: latest.workspaceId
                        createWorkspaceToolsIfReady(workspaceId?.toString(), current.workspaceCwd)
                    }
                },
            ))
        }
    }

    private suspend fun handleMessageComplete(
        conversationId: Uuid,
        messageRange: ClosedRange<Int>? = null,
        includeLiveContext: Boolean = true,
        resumeStorySkillBatch: Boolean = false,
        resumedModelId: Uuid? = null,
    ) {
        val settings = settingsStore.settingsFlow.first()
        val initialConversation = getConversationFlow(conversationId).value
        val baseAssistant = settings.getAssistantById(initialConversation.assistantId)
            ?: settings.getCurrentAssistant()
        val assistant = initialConversation.workspaceId?.let { baseAssistant.copy(workspaceId = it) }
            ?: baseAssistant

        run {
            val model = selectRoundChatModel(settings, assistant, conversationId, resumedModelId) ?: return

            val senderName = if (assistant.useAssistantAvatar) {
                assistant.name.ifEmpty { context.getString(R.string.assistant_page_default_assistant) }
            } else {
                model.displayName
            }

            // session 需要在 runCatching 外声明，以便 .onSuccess 中也能访问 saveMutex
            val session = getOrCreateSession(conversationId)
            var companionInputId: String? = null
            var roundHasJump = false

            runCatching {

            // reset suggestions
            updateConversation(conversationId, initialConversation.copy(chatSuggestions = emptyList()))

            // memory tool
            if (!assistant.storyModeEnabled && !model.abilities.contains(ModelAbility.TOOL)) {
                if (settings.enableWebSearch || mcpManager.getAllAvailableTools().isNotEmpty()) {
                    addError(
                        IllegalStateException(context.getString(R.string.tools_warning)),
                        conversationId,
                        title = context.getString(R.string.error_title_tool_unavailable)
                    )
                }
            }

            // check invalid messages
            if (!assistant.storyModeEnabled) checkInvalidMessages(conversationId)
            val conversation = getConversationFlow(conversationId).value

            // start generating
            generationHandler.generateText(
                includeLiveContext = includeLiveContext,
                resumeStorySkillBatch = resumeStorySkillBatch,
                settings = settings,
                model = model,
                processingStatus = session.processingStatus,
                messages = conversation.currentMessages.let {
                    if (messageRange != null) {
                        it.subList(messageRange.start, messageRange.endInclusive + 1)
                    } else {
                        it
                    }
                }.also { companionInputId = it.lastOrNull { message -> message.role == MessageRole.USER }?.id?.toString() },
                assistant = assistant,
                conversationSystemPrompt = conversation.customSystemPrompt,
                workspaceCwd = conversation.workspaceCwd,
                memories = if (!assistant.storyModeEnabled && assistant.isLegacySimpleMemoryEnabled) {
                    if (assistant.useGlobalMemory) {
                        memoryRepository.getGlobalMemories()
                    } else {
                        memoryRepository.getMemoriesOfAssistant(assistant.id.toString())
                    }
                } else {
                    emptyList()
                },
                inputTransformers = me.rerere.rikkahub.data.ai.sharedInputTransformers(
                    templateTransformer, workspaceRepository,
                ),
                currentTurnTransform = { messages -> withWorkspaceTaskResults(conversationId, messages) },
                outputTransformers = outputTransformers,
                tools = if (assistant.storyModeEnabled) {
                    if (assistant.enabledSkills.isEmpty() || ModelAbility.TOOL !in model.abilities) emptyList() else {
                        me.rerere.rikkahub.data.ai.tools.createSkillTools(
                            assistant.enabledSkills, skillManager.listSkills(), skillManager,
                        )
                    }
                } else buildConversationTools(
                    assistant, settings, model, conversationId, conversation.currentMessages, conversation.workspaceCwd,
                ),
                pluginPromptInjections = if (assistant.storyModeEnabled) emptyList() else {
                    pluginToolProvider.getPluginPromptInjections()
                },
                conversationId = conversationId.toString(),
                enableZipTool = false,
            ).onCompletion {
                // 取消 Live Update 通知
                cancelLiveUpdateNotification(conversationId)

                // 可能被取消了，或者意外结束，兜底更新
                val updatedConversation = getConversationFlow(conversationId).value.copy(
                    messageNodes = getConversationFlow(conversationId).value.messageNodes.map { node ->
                        node.copy(messages = node.messages.map { it.finishReasoning() })
                    },
                    updateAt = Instant.now()
                )
                updateConversation(conversationId, updatedConversation)

                // Show notification if app is not in foreground
                if (!isForeground.value && settings.displaySetting.enableNotificationOnMessageGeneration) {
                    sendGenerationDoneNotification(conversationId, senderName)
                }
            }.collect { chunk ->
                when (chunk) {
                    is GenerationChunk.Messages -> {
                        val (cleanedMessages, jumpFound) = if (assistant.storyModeEnabled) {
                            chunk.messages to false
                        } else {
                            JumpTagHandler.processMessages(chunk.messages)
                        }
                        if (jumpFound) {
                            roundHasJump = true
                        }
                        val updatedConversation = getConversationFlow(conversationId).value
                            .updateCurrentMessages(cleanedMessages)
                        updateConversation(conversationId, updatedConversation)

                        // 如果应用不在前台，发送 Live Update 通知
                        if (!isForeground.value && settings.displaySetting.enableNotificationOnMessageGeneration && settings.displaySetting.enableLiveUpdateNotification) {
                            sendLiveUpdateNotification(conversationId, cleanedMessages, senderName)
                        }
                    }
                }
            }
        }.onFailure {
            // 取消 Live Update 通知
            cancelLiveUpdateNotification(conversationId)

            it.printStackTrace()
            addError(it, conversationId, title = context.getString(R.string.error_title_generation))
            Logging.log(TAG, "handleMessageComplete: $it")
            Logging.log(TAG, it.stackTraceToString())
        }.onSuccess {
            val finalConversation = session.saveMutex.withLock {
                var latest = getConversationFlow(conversationId).value
                val existingJobIds = latest.messageNodes.flatMap { node ->
                    node.messages.flatMap { message ->
                        message.parts.filterIsInstance<UIMessagePart.Image>()
                            .mapNotNull { it.generatedImageRequestOrNull()?.jobId }
                    }
                }.toSet()
                val requests = latest.currentMessages.flatMap { message ->
                    message.getTools().filter { it.toolName == GENERATED_IMAGE_TOOL_NAME && it.isExecuted }
                        .flatMap { tool -> tool.output.filterIsInstance<UIMessagePart.Text>() }
                        .mapNotNull { output ->
                            runCatching {
                                me.rerere.rikkahub.utils.JsonInstant.parseToJsonElement(output.text)
                                    .jsonObject.toGeneratedImageRequestOrNull()
                            }.getOrNull()
                        }
                }.distinctBy { it.jobId }.filterNot { it.jobId in existingJobIds }
                val cards = requests.map { it to it.toCardMessage() }
                if (cards.isNotEmpty()) {
                    latest = latest.copy(
                        messageNodes = latest.messageNodes + cards.map { it.second.toMessageNode() },
                        updateAt = Instant.now(),
                    )
                    updateConversation(conversationId, latest)
                }
                // 生成完成后，若本次成功写入手账，将 journal_sources 的大块原料返回替换为摘要，
                // 避免大块 JSON 长期占用上下文 token，同时保持后续轮次前缀缓存的稳定性。
                latest = squashHistoricalJournalSources(latest)
                if (latest !== getConversationFlow(conversationId).value) {
                    updateConversation(conversationId, latest)
                }
                saveConversation(conversationId, latest)
                latest.currentMessages.filter { it.role == MessageRole.ASSISTANT }.forEach { assistantMessage ->
                    appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching {
                            memoryImageService?.indexChatMessage(
                                assistant.id.toString(), conversationId.toString(), assistantMessage
                            )
                        }.onFailure { Log.w(TAG, "Failed to index generated chat images", it) }
                    }
                }
                cards.forEach { (request, message) ->
                    ChatImageGenerationWorker.enqueue(
                        context, conversationId, message.id, request.jobId
                    )
                }
                latest
            }

            val lastUserIndex = finalConversation.currentMessages.indexOfLast { it.role == MessageRole.USER }
            val replyExists = lastUserIndex >= 0 && finalConversation.currentMessages.drop(lastUserIndex + 1)
                .any { it.role == MessageRole.ASSISTANT && it.toText().isNotBlank() }
            if (!assistant.storyModeEnabled && replyExists && companionInputId != null) {
                runCatching { affectiveRepository?.onAssistantReply(assistant, companionInputId) }
                    .onFailure { Log.w(TAG, "Failed to record companion reply", it) }
            }

            // 自动唤起网易云音乐：扫描刚完成的 assistant 文本中的 orpheus:// scheme
            try {
                val lastAssistantMessage = finalConversation.currentMessages.lastOrNull { it.role == MessageRole.ASSISTANT }
                val messageText = lastAssistantMessage?.toText() ?: ""
                if (!assistant.storyModeEnabled) launchNeteaseCloudMusic(messageText)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to launch NetEase Cloud Music", e)
            }

            // 检测并执行 [JUMP] 标记 - 正常聊天中的切屏（AI总是可以跳转，不需要开关）
            try {
                val lastAssistantMessage = finalConversation.currentMessages.lastOrNull { it.role == MessageRole.ASSISTANT }
                val (cleanedMessage, finalJumpFound) = if (assistant.storyModeEnabled || lastAssistantMessage == null) {
                    lastAssistantMessage to false
                } else {
                    JumpTagHandler.processMessage(lastAssistantMessage)
                }
                val shouldJump = roundHasJump || finalJumpFound
                if (cleanedMessage != null && finalJumpFound) {
                    val cleanedConversation = finalConversation.copy(
                        messageNodes = finalConversation.messageNodes.map { node ->
                            node.copy(
                                messages = node.messages.map { msg ->
                                    if (msg.id == cleanedMessage.id) cleanedMessage else msg
                                }
                            )
                        }
                    )
                    updateConversation(conversationId, cleanedConversation)
                    saveConversation(conversationId, cleanedConversation)
                }
                if (shouldJump) {
                    val replyContent = cleanedMessage?.toPatDisplayText()?.take(100) ?: ""
                    navigator.navigateToConversation(
                        conversationId = conversationId,
                        title = senderName,
                        content = replyContent,
                    )
                    Log.d(TAG, "[JUMP] detected in normal chat, force jump to conversation $conversationId")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to handle [JUMP] in normal chat", e)
            }

            // 触发 message_received 事件钩子
            // 同 message_sent: 用 appScope.launch 提交独立协程, 不阻塞 handleMessageComplete
            // 后续的标题生成/建议生成等流程, 也不随上一条消息的 job 取消而中断。
            runCatching {
                val lastAssistantMessage = finalConversation.currentMessages.lastOrNull { it.role == MessageRole.ASSISTANT }
                val eventData = JsonObject(
                    mapOf(
                        "assistant_id" to JsonPrimitive(assistant.id.toString()),
                        "conversation_id" to JsonPrimitive(conversationId.toString()),
                        "message" to JsonPrimitive(lastAssistantMessage?.toText() ?: ""),
                        "role" to JsonPrimitive("assistant"),
                        "timestamp" to JsonPrimitive(System.currentTimeMillis())
                    )
                )
                appScope.launch {
                    try {
                        pluginLoader.callEvent("message_received", eventData)
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to trigger message_received event", e)
                    }
                }
            }.onFailure { e ->
                Log.w(TAG, "Failed to trigger message_received event", e)
            }

            if (!assistant.storyModeEnabled) {
                launchWithConversationReference(conversationId) {
                    generateTitle(conversationId, finalConversation)
                }
                launchWithConversationReference(conversationId) {
                    generateSuggestion(conversationId, finalConversation)
                }
            }

            // 保存 AI 回复到外置记忆库
            try {
                val externalMemoryConfigs = if (assistant.isExternalMemoryEnabled) {
                    settings.externalMemories.filter {
                        it.enabled && it.id in assistant.externalMemoryIds && it.autoSaveMessages
                    }
                } else {
                    emptyList()
                }
                if (externalMemoryConfigs.isNotEmpty()) {
                    val lastAssistantMessage = finalConversation.currentMessages.lastOrNull { it.role == MessageRole.ASSISTANT }
                    val messageText = lastAssistantMessage?.toText() ?: ""
                    if (messageText.isNotBlank()) {
                        kotlinx.coroutines.coroutineScope {
                            externalMemoryConfigs.forEach { config ->
                                launch {
                                    runCatching {
                                        val service = me.rerere.rikkahub.data.service.ExternalMemoryService(config)
                                        service.saveMessage(
                                            assistantId = assistant.id.toString(),
                                            conversationId = conversationId.toString(),
                                            role = "assistant",
                                            content = messageText,
                                        )
                                    }.onFailure {
                                        Log.w(TAG, "Failed to save assistant message to external memory ${config.name}", it)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save assistant message to external memory", e)
            }

            // 标记 LOCAL_V1 每日整理待处理状态
            try {
                if (assistant.effectiveMemoryMode == MemoryMode.LOCAL_V1 && assistant.dailyConsolidationEnabled) {
                    val lastAssistantMessage = finalConversation.currentMessages.lastOrNull { it.role == MessageRole.ASSISTANT }
                    val hasUserMessage = finalConversation.currentMessages.any { it.role == MessageRole.USER }
                    val isNotFailed = lastAssistantMessage != null && lastAssistantMessage.toText().isNotBlank()
                    val noPendingTools = lastAssistantMessage?.parts?.filterIsInstance<UIMessagePart.Tool>()?.none { it.isPending || it.canResumeExecution } ?: true

                    if (hasUserMessage && isNotFailed && noPendingTools) {
                        appScope.launch {
                            try {
                                val todayMemoryDate = MemoryDateUtils.getTodayMemoryDate()
                                val memoryV1Repo = org.koin.core.context.GlobalContext.get().getOrNull<MemoryRepositoryV1>()
                                memoryV1Repo?.markDatePendingConsolidation(
                                    ownerType = MemoryConstants.OWNER_TYPE_ASSISTANT,
                                    ownerId = assistant.id.toString(),
                                    memoryDate = todayMemoryDate,
                                )
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed to mark memory date pending consolidation", e)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to check local v1 daily consolidation condition", e)
            }
        }
        }
    }

    suspend fun updateGeneratedImageCard(
        conversationId: Uuid,
        messageId: Uuid,
        jobId: String,
        status: GeneratedImageStatus,
        imageUrl: String,
        error: String,
    ): Boolean {
        val session = sessions[conversationId]
        val mutex = session?.saveMutex ?: kotlinx.coroutines.sync.Mutex()
        return mutex.withLock {
            val current = session?.state?.value ?: conversationRepo.getConversationById(conversationId)
                ?: return@withLock false
            var changed = false
            val updatedNodes = current.messageNodes.map { node ->
                node.copy(messages = node.messages.map { message ->
                    if (message.id != messageId) return@map message
                    message.copy(parts = message.parts.map { part ->
                        if (part !is UIMessagePart.Image || part.generatedImageRequestOrNull()?.jobId != jobId) {
                            return@map part
                        }
                        changed = true
                        val metadata = buildJsonObject {
                            part.metadata?.forEach { (key, value) -> put(key, value) }
                            put("status", status.wireValue)
                            if (error.isNotBlank()) put("error", error) else put("error", "")
                        }
                        part.copy(url = imageUrl.ifBlank { part.url }, metadata = metadata)
                    })
                })
            }
            if (!changed) return@withLock false
            val updated = current.copy(messageNodes = updatedNodes, updateAt = Instant.now())
            session?.state?.value = updated
            conversationRepo.updateConversation(updated)
            if (status == GeneratedImageStatus.SUCCEEDED) {
                val updatedMessage = updated.messageNodes.asSequence().flatMap { it.messages.asSequence() }
                    .firstOrNull { it.id == messageId }
                if (updatedMessage != null) {
                    appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching {
                            memoryImageService?.indexChatMessage(
                                current.assistantId.toString(), conversationId.toString(), updatedMessage
                            )
                        }.onFailure { Log.w(TAG, "Failed to index generated image card", it) }
                    }
                }
            }
            true
        }
    }

    suspend fun retryGeneratedImage(conversationId: Uuid, messageId: Uuid) {
        val conversation = sessions[conversationId]?.state?.value
            ?: conversationRepo.getConversationById(conversationId) ?: return
        val image = conversation.messageNodes.asSequence().flatMap { it.messages.asSequence() }
            .firstOrNull { it.id == messageId }?.parts
            ?.filterIsInstance<UIMessagePart.Image>()?.singleOrNull() ?: return
        val request = image.generatedImageRequestOrNull() ?: return
        if (image.generatedImageStatus() != GeneratedImageStatus.FAILED) return
        if (updateGeneratedImageCard(
                conversationId, messageId, request.jobId, GeneratedImageStatus.PENDING, "", ""
            )
        ) {
            ChatImageGenerationWorker.retry(context, conversationId, messageId, request.jobId)
        }
    }

    private fun enqueuePendingGeneratedImages(conversation: Conversation) {
        conversation.messageNodes.asSequence().map { it.currentMessage }.forEach { message ->
            message.parts.filterIsInstance<UIMessagePart.Image>().forEach { image ->
                val request = image.generatedImageRequestOrNull() ?: return@forEach
                if (image.generatedImageStatus() == GeneratedImageStatus.PENDING) {
                    ChatImageGenerationWorker.enqueue(
                        context, conversation.id, message.id, request.jobId
                    )
                }
            }
        }
    }

    private suspend fun createWorkspaceToolsIfReady(workspaceId: String?, cwd: String? = null): List<Tool> {
        if (workspaceId.isNullOrBlank()) return emptyList()
        val workspace = workspaceRepository.getById(workspaceId) ?: return emptyList()
        if (workspace.shellStatus != WorkspaceShellStatus.READY.name) {
            Log.d(
                TAG,
                "createWorkspaceToolsIfReady: skip workspace tools, workspace=$workspaceId, status=${workspace.shellStatus}"
            )
            return emptyList()
        }
        return createWorkspaceTools(workspaceId, workspaceRepository, cwd)
    }

    // ---- 检查无效消息 ----

    private fun checkInvalidMessages(conversationId: Uuid) {
        val conversation = getConversationFlow(conversationId).value
        updateConversation(conversationId, conversation.removeUnresumableToolCalls())
    }

    private fun cancelToolByUser(tool: UIMessagePart.Tool): UIMessagePart.Tool {
        return tool.copy(
            output = listOf(
                UIMessagePart.Text(
                    """{"status":"cancelled","error":"Generation cancelled by user before tool execution completed."}"""
                )
            ),
            approvalState = ToolApprovalState.Denied("Generation cancelled by user")
        )
    }

    // ---- 生成标题 ----

    suspend fun generateTitle(
        conversationId: Uuid,
        conversation: Conversation,
        force: Boolean = false
    ) {
        val shouldGenerate = when {
            force -> true
            conversation.title.isBlank() -> true
            else -> false
        }
        if (!shouldGenerate) return

        runCatching {
            val settings = settingsStore.settingsFlow.first()
            val model = settings.findModelById(settings.titleModelId) ?: return
            val provider = model.findProvider(settings.providers) ?: return

            val providerHandler = usageRecorder?.wrap(
                providerManager.getProviderByType(provider),
                me.rerere.rikkahub.data.ai.UsageTag(
                    source = me.rerere.rikkahub.data.ai.UsageSource.TITLE,
                    assistantId = conversation.assistantId,
                    conversationId = conversationId,
                ),
            ) ?: providerManager.getProviderByType(provider)
            val result = providerHandler.generateText(
                providerSetting = provider,
                messages = listOf(
                    UIMessage.user(
                        prompt = settings.titlePrompt.applyPlaceholders(
                            "locale" to Locale.getDefault().displayName,
                            "content" to conversation.currentMessages
                                .takeLast(4).joinToString("\n\n") { it.summaryAsText() })
                    ),
                ),
                params = TextGenerationParams(
                    model = model,
                    reasoningLevel = ReasoningLevel.OFF,
                ),
            )

            val session = getOrCreateSession(conversationId)
            session.saveMutex.withLock {
                // 生成完，conversation可能不是最新了，因此需要重新获取
                conversationRepo.getConversationById(conversation.id)?.let {
                    saveConversation(
                        conversationId,
                        it.copy(title = result.choices[0].message?.toText()?.trim() ?: "")
                    )
                }
            }
        }.onFailure {
            it.printStackTrace()
            Log.e(TAG, "generateTitle failed, conversationId=$conversationId", it)
            addError(
                error = it,
                conversationId = conversationId,
                title = context.getString(R.string.error_title_generate_title),
                solution = ChatErrorSolution.CheckTitleModelSettings,
            )
        }
    }

    // ---- 生成建议 ----

    suspend fun generateSuggestion(conversationId: Uuid, conversation: Conversation) {
        runCatching {
            val settings = settingsStore.settingsFlow.first()
            val model = settings.findModelById(settings.suggestionModelId) ?: return
            val provider = model.findProvider(settings.providers) ?: return

            val session = getOrCreateSession(conversationId)
            session.saveMutex.withLock {
                updateConversation(
                    conversationId,
                    session.state.value.copy(chatSuggestions = emptyList())
                )
            }

            val providerHandler = usageRecorder?.wrap(
                providerManager.getProviderByType(provider),
                me.rerere.rikkahub.data.ai.UsageTag(
                    source = me.rerere.rikkahub.data.ai.UsageSource.SUGGESTION,
                    assistantId = conversation.assistantId,
                    conversationId = conversationId,
                ),
            ) ?: providerManager.getProviderByType(provider)
            val result = providerHandler.generateText(
                providerSetting = provider,
                messages = listOf(
                    UIMessage.user(
                        settings.suggestionPrompt.applyPlaceholders(
                            "locale" to Locale.getDefault().displayName,
                            "content" to conversation.currentMessages
                                .takeLast(8).joinToString("\n\n") { it.summaryAsText() }),
                    )
                ),
                params = TextGenerationParams(
                    model = model,
                    reasoningLevel = ReasoningLevel.OFF,
                ),
            )
            val suggestions =
                result.choices[0].message?.toText()?.split("\n")?.map { it.trim() }
                    ?.filter { it.isNotBlank() } ?: emptyList()

            session.saveMutex.withLock {
                val latestConversation = conversationRepo.getConversationById(conversationId)
                    ?: session.state.value
                saveConversation(
                    conversationId,
                    latestConversation.copy(
                        chatSuggestions = suggestions.take(10)
                    )
                )
            }
        }.onFailure {
            it.printStackTrace()
            Log.e(TAG, "generateSuggestion failed, conversationId=$conversationId", it)
        }
    }

    // ---- 压缩对话历史 ----

    suspend fun omitToolInteractions(conversationId: Uuid, keepRecentGroups: Int) {
        val session = getOrCreateSession(conversationId)
        session.messageSendMutex.withLock {
            session.saveMutex.withLock {
                check(!session.isGenerating) { "请等待当前生成结束后再省略工具结果" }
                val conversation = session.state.value
                val selected = conversation.currentMessages
                val marked = selected.markToolContextOmitted(keepRecentGroups)
                val byId = marked.associateBy { it.id }
                val updated = conversation.copy(messageNodes = conversation.messageNodes.map { node ->
                    node.copy(messages = node.messages.map { byId[it.id] ?: it })
                })
                saveConversation(conversationId, updated)
            }
        }
    }

    suspend fun compressConversation(
        conversationId: Uuid,
        conversation: Conversation,
        additionalPrompt: String,
        targetTokens: Int,
        keepRecentMessages: Int = 32
    ): Result<Unit> = runCatching {
        val settings = settingsStore.settingsFlow.first()
        val model = settings.findModelById(settings.compressModelId)
            ?: settings.getCurrentChatModel()
            ?: throw IllegalStateException("No model available for compression")
        val provider = model.findProvider(settings.providers)
            ?: throw IllegalStateException("Provider not found")

        val providerHandler = usageRecorder?.wrap(
            providerManager.getProviderByType(provider),
            me.rerere.rikkahub.data.ai.UsageTag(
                source = me.rerere.rikkahub.data.ai.UsageSource.COMPRESSION,
                assistantId = conversation.assistantId,
                conversationId = conversationId,
            ),
        ) ?: providerManager.getProviderByType(provider)
        val assistant = settings.getAssistantById(conversation.assistantId) ?: settings.getCurrentAssistant()
        val effectiveSystemPrompt = if (
            assistant.allowConversationSystemPrompt && !conversation.customSystemPrompt.isNullOrBlank()
        ) {
            conversation.customSystemPrompt
        } else {
            assistant.systemPrompt
        }

        val maxMessagesPerChunk = 256
        val allMessages = conversation.currentMessages

        // 摘出上次压缩生成的摘要消息, 作为上次摘要注入第一块, 不再混在聊天记录里被重新提炼
        val (previousSummaries, remainingMessages) = allMessages.extractCompressionSummaries()

        // Split messages into those to compress and those to keep
        val messagesToCompress: List<UIMessage>
        val messagesToKeep: List<UIMessage>

        if (keepRecentMessages > 0 && remainingMessages.size > keepRecentMessages) {
            messagesToCompress = remainingMessages.dropLast(keepRecentMessages)
            messagesToKeep = remainingMessages.takeLast(keepRecentMessages)
        } else if (keepRecentMessages > 0) {
            // Not enough messages to compress while keeping recent ones
            throw IllegalStateException(context.getString(R.string.chat_page_compress_not_enough_messages))
        } else {
            messagesToCompress = remainingMessages
            messagesToKeep = emptyList()
        }
        if (messagesToCompress.isEmpty()) {
            throw IllegalStateException(context.getString(R.string.chat_page_compress_not_enough_messages))
        }

        val previousSummaryBlock = buildPreviousSummaryBlock(previousSummaries, targetTokens)

        suspend fun compressMessages(messages: List<UIMessage>, includePreviousSummary: Boolean): String {
            val contentToCompress = messages.joinToString("\n\n") { it.summaryAsText() }
            val prompt = buildCompressPrompt(
                template = settings.compressPrompt,
                content = contentToCompress,
                targetTokens = targetTokens,
                additionalPrompt = additionalPrompt,
                locale = Locale.getDefault().displayName,
                previousSummaryBlock = if (includePreviousSummary) previousSummaryBlock else "",
            )

            val result = providerHandler.generateText(
                providerSetting = provider,
                messages = buildList {
                    if (effectiveSystemPrompt.isNotBlank()) add(UIMessage.system(effectiveSystemPrompt))
                    add(UIMessage.user(prompt))
                },
                params = TextGenerationParams(
                    model = model,
                ),
            )

            return result.choices[0].message?.toText()?.trim()
                ?: throw IllegalStateException("Failed to generate compressed summary")
        }

        val compressedSummaries = coroutineScope {
            splitMessagesForCompression(messagesToCompress, maxMessagesPerChunk)
                .mapIndexed { index, chunk ->
                    async { compressMessages(chunk, includePreviousSummary = index == 0) }
                }
                .awaitAll()
        }

        // Create new conversation with compressed history as assistant messages + kept messages
        val newMessageNodes = buildList {
            compressedSummaries.forEach { summary ->
                add(
                    UIMessage(
                        role = MessageRole.ASSISTANT,
                        parts = listOf(UIMessagePart.Text(summary)),
                        annotations = listOf(UIMessageAnnotation.CompressionSummary),
                    ).toMessageNode()
                )
            }
            addAll(messagesToKeep.map { it.toMessageNode() })
        }
        val newConversation = conversation.copy(
            messageNodes = newMessageNodes,
            chatSuggestions = emptyList(),
        )

        saveConversation(conversationId, newConversation)
    }

    // ---- 通知 ----

    private fun sendGenerationDoneNotification(conversationId: Uuid, senderName: String) {
        // 先取消 Live Update 通知
        cancelLiveUpdateNotification(conversationId)

        val conversation = getConversationFlow(conversationId).value
        context.sendNotification(
            channelId = CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID,
            notificationId = 1
        ) {
            title = senderName
            content = conversation.currentMessages.lastOrNull()?.toText()?.take(50)?.trim() ?: ""
            autoCancel = true
            useDefaults = true
            category = NotificationCompat.CATEGORY_MESSAGE
            contentIntent = getPendingIntent(context, conversationId)
        }
    }

    private fun getLiveUpdateNotificationId(conversationId: Uuid): Int {
        return conversationId.hashCode() + 10000
    }

    private fun sendLiveUpdateNotification(
        conversationId: Uuid,
        messages: List<UIMessage>,
        senderName: String
    ) {
        val lastMessage = messages.lastOrNull() ?: return
        val parts = lastMessage.parts

        // 确定当前状态
        val (chipText, statusText, contentText) = determineNotificationContent(parts)

        context.sendNotification(
            channelId = CHAT_LIVE_UPDATE_NOTIFICATION_CHANNEL_ID,
            notificationId = getLiveUpdateNotificationId(conversationId)
        ) {
            title = senderName
            content = contentText
            subText = statusText
            ongoing = true
            onlyAlertOnce = true
            category = NotificationCompat.CATEGORY_PROGRESS
            useBigTextStyle = true
            contentIntent = getPendingIntent(context, conversationId)
            requestPromotedOngoing = true
            shortCriticalText = chipText
        }
    }

    private fun determineNotificationContent(parts: List<UIMessagePart>): Triple<String, String, String> {
        // 检查最近的 part 来确定状态
        val lastReasoning = parts.filterIsInstance<UIMessagePart.Reasoning>().lastOrNull()
        val lastTool = parts.filterIsInstance<UIMessagePart.Tool>().lastOrNull()
        val lastText = parts.filterIsInstance<UIMessagePart.Text>().lastOrNull()

        return when {
            // 正在执行工具
            lastTool != null && !lastTool.isExecuted -> {
                val toolName = ToolNaming.toDisplayName(lastTool.toolName)
                Triple(
                    context.getString(R.string.notification_live_update_chip_tool),
                    context.getString(R.string.notification_live_update_tool, toolName),
                    lastTool.input.take(100)
                )
            }
            // 正在思考（Reasoning 未结束）
            lastReasoning != null && lastReasoning.finishedAt == null -> {
                Triple(
                    context.getString(R.string.notification_live_update_chip_thinking),
                    context.getString(R.string.notification_live_update_thinking),
                    lastReasoning.reasoning.takeLast(200)
                )
            }
            // 正在写回复
            lastText != null -> {
                Triple(
                    context.getString(R.string.notification_live_update_chip_writing),
                    context.getString(R.string.notification_live_update_writing),
                    lastText.text.takeLast(200)
                )
            }
            // 默认状态
            else -> {
                Triple(
                    context.getString(R.string.notification_live_update_chip_writing),
                    context.getString(R.string.notification_live_update_title),
                    ""
                )
            }
        }
    }

    private fun cancelLiveUpdateNotification(conversationId: Uuid) {
        context.cancelNotification(getLiveUpdateNotificationId(conversationId))
    }

    private fun getPendingIntent(context: Context, conversationId: Uuid): PendingIntent {
        val intent = Intent(context, RouteActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("conversationId", conversationId.toString())
        }
        return PendingIntent.getActivity(
            context,
            conversationId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    // ---- 对话状态更新 ----

    internal fun updateConversation(conversationId: Uuid, conversation: Conversation) {
        if (conversation.id != conversationId) return
        val session = getOrCreateSession(conversationId)
        checkFilesDelete(conversation, session.state.value)
        session.state.value = conversation
    }

    fun setConversationWorkspace(conversationId: Uuid, workspaceId: Uuid?, cwd: String?) {
        val session = getOrCreateSession(conversationId)
        appScope.launch {
            try {
                session.saveMutex.withLock {
                    val current = session.state.value
                    if (current.workspaceId == workspaceId && current.workspaceCwd == cwd) return@withLock
                    check(session.getJob()?.isActive != true) { "请等当前回复结束后再切换工作区。" }
                    check(current.currentMessages.none { message ->
                        message.parts.any { part ->
                            part is UIMessagePart.Tool && part.toolName.startsWith("workspace_") &&
                                (part.isPending || part.canResumeExecution)
                        }
                    }) { "请先处理待审批的工作区操作，再切换工作区或目录。" }
                    val next = current.copy(workspaceId = workspaceId, workspaceCwd = cwd)
                    updateConversation(conversationId, next)
                    try {
                        if (conversationRepo.existsConversationById(conversationId)) {
                            conversationRepo.updateWorkspace(conversationId, workspaceId, cwd)
                        } else if (workspaceId != null || cwd != null) {
                            conversationRepo.insertConversation(next)
                        }
                    } catch (e: Exception) {
                        updateConversationState(conversationId) {
                            it.copy(workspaceId = current.workspaceId, workspaceCwd = current.workspaceCwd)
                        }
                        throw e
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                addError(e, conversationId, title = "切换工作区失败")
            }
        }
    }

    fun updateConversationState(conversationId: Uuid, update: (Conversation) -> Conversation) {
        val current = getConversationFlow(conversationId).value
        updateConversation(conversationId, update(current))
    }

    /**
     * 移动会话到文件夹（folderId 为 null 表示移出到未归类）。
     *
     * 若该会话当前有活跃 session（正在查看或后台生成），先同步内存态再落库：
     * 否则仅改数据库 folder_id，而内存里那份 Conversation 仍是旧 folderId，
     * 后续任意 saveConversation(id, state.value) 会用整对象把 folder_id 覆盖回旧值，导致移动丢失。
     * 先改内存可确保这段窗口内的整对象保存也带上新 folderId。
     */
    suspend fun moveConversationToFolder(conversationId: Uuid, folderId: Uuid?) {
        if (sessions.containsKey(conversationId)) {
            updateConversationState(conversationId) { it.copy(folderId = folderId) }
        }
        conversationRepo.updateConversationFolderId(conversationId, folderId)
    }

    /**
     * 文件夹内是否存在正在生成回复的会话。
     * 仅活跃 session 可能在生成；内存态 folderId 为权威（移动会先同步内存态）。
     */
    fun hasGeneratingConversationInFolder(folderId: Uuid): Boolean {
        return sessions.values.any { it.isGenerating && it.state.value.folderId == folderId }
    }

    /**
     * 删除文件夹（folder_id 归属会被清空，会话本身保留）。
     *
     * 先把内存中归属该文件夹的活跃 session folderId 置空，再删库：
     * 否则 clearFolder 只改了数据库，而活跃 session 内存态仍指向该文件夹，
     * 后续整对象保存会写回一个已被删除的 folder_id，导致会话在列表中悬空。
     */
    suspend fun deleteFolder(folderId: Uuid) {
        sessions.values
            .filter { it.state.value.folderId == folderId }
            .forEach { updateConversationState(it.id) { c -> c.copy(folderId = null) } }
        folderRepository.deleteFolder(folderId)
    }

    private fun checkFilesDelete(newConversation: Conversation, oldConversation: Conversation) {
        val newFiles = newConversation.files
        val oldFiles = oldConversation.files
        val deletedFiles = oldFiles.filter { file ->
            newFiles.none { it == file }
        }
        val survivingMessageIds = newConversation.messageNodes.flatMap { it.messages }.map { it.id.toString() }.toSet()
        val removedMessageIds = oldConversation.messageNodes.flatMap { it.messages }
            .map { it.id.toString() }.filterNot { it in survivingMessageIds }.distinct()
        if (removedMessageIds.isNotEmpty()) {
            appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                removedMessageIds.forEach { messageId ->
                    runCatching { memoryImageService?.deleteMessageImages(newConversation.id.toString(), messageId) }
                        .onFailure { Log.w(TAG, "Failed to delete removed message image index", it) }
                }
            }
        }
        if (deletedFiles.isNotEmpty()) {
            filesManager.deleteChatFiles(deletedFiles)
            Log.w(TAG, "checkFilesDelete: $deletedFiles")
        }
    }

    suspend fun saveConversation(conversationId: Uuid, conversation: Conversation) {
        val exists = conversationRepo.existsConversationById(conversation.id)
        if (!exists && conversation.title.isBlank() && conversation.messageNodes.isEmpty()) {
            return // 新会话且为空时不保存
        }

        val updatedConversation = conversation.copy()
        updateConversation(conversationId, updatedConversation)

        if (!exists) {
            conversationRepo.insertConversation(updatedConversation)
        } else {
            conversationRepo.updateConversation(updatedConversation)
        }
    }

    // ---- 翻译消息 ----

    fun translateMessage(
        conversationId: Uuid,
        message: UIMessage,
        targetLanguage: Locale
    ) {
        appScope.launch(Dispatchers.IO) {
            try {
                val settings = settingsStore.settingsFlow.first()

                val messageText = message.parts.filterIsInstance<UIMessagePart.Text>()
                    .joinToString("\n\n") { it.text }
                    .trim()

                if (messageText.isBlank()) return@launch

                // Set loading state for translation
                val loadingText = context.getString(R.string.translating)
                updateTranslationField(conversationId, message.id, loadingText)

                generationHandler.translateText(
                    settings = settings,
                    sourceText = messageText,
                    targetLanguage = targetLanguage,
                    onStreamUpdate = { translatedText: String ->
                        // Update translation field in real-time
                        updateTranslationField(conversationId, message.id, translatedText)
                    }
                ).collect { /* Final translation already handled in onStreamUpdate */ }

                // Save the conversation after translation is complete
                saveConversation(conversationId, getConversationFlow(conversationId).value)
            } catch (e: Exception) {
                // Clear translation field on error
                clearTranslationField(conversationId, message.id)
                addError(e, conversationId, title = context.getString(R.string.error_title_translate_message))
            }
        }
    }

    private fun updateTranslationField(
        conversationId: Uuid,
        messageId: Uuid,
        translationText: String
    ) {
        val currentConversation = getConversationFlow(conversationId).value
        val updatedNodes = currentConversation.messageNodes.map { node ->
            if (node.messages.any { it.id == messageId }) {
                val updatedMessages = node.messages.map { msg ->
                    if (msg.id == messageId) {
                        msg.copy(translation = translationText)
                    } else {
                        msg
                    }
                }
                node.copy(messages = updatedMessages)
            } else {
                node
            }
        }

        updateConversation(conversationId, currentConversation.copy(messageNodes = updatedNodes))
    }

    // ---- 消息操作 ----

    suspend fun editMessage(
        conversationId: Uuid,
        messageId: Uuid,
        parts: List<UIMessagePart>
    ) {
        if (parts.isEmptyInputMessage()) return

        val currentConversation = getConversationFlow(conversationId).value
        val settings = settingsStore.settingsFlow.first()
        val assistant = settings.getAssistantById(currentConversation.assistantId)
            ?: settings.getCurrentAssistant()
        val processedParts = preprocessUserInputParts(parts, assistant)
        var edited = false

        val updatedNodes = currentConversation.messageNodes.map { node ->
            if (!node.messages.any { it.id == messageId }) {
                return@map node
            }
            edited = true

            node.copy(
                messages = node.messages + UIMessage(
                    role = node.role,
                    parts = processedParts,
                ),
                selectIndex = node.messages.size
            )
        }

        if (!edited) return

        saveConversation(conversationId, currentConversation.copy(messageNodes = updatedNodes))
    }

    suspend fun forkConversationAtMessage(
        conversationId: Uuid,
        messageId: Uuid
    ): Conversation {
        val currentConversation = getConversationFlow(conversationId).value
        val targetNodeIndex = currentConversation.messageNodes.indexOfFirst { node ->
            node.messages.any { it.id == messageId }
        }
        if (targetNodeIndex == -1) {
            throw NotFoundException("Message not found")
        }

        val copiedNodes = currentConversation.messageNodes
            .subList(0, targetNodeIndex + 1)
            .map { node ->
                node.copy(
                    id = Uuid.random(),
                    messages = node.messages.map { message ->
                        message.copy(
                            parts = message.parts.map { part ->
                                part.copyWithForkedFileUrl()
                            }
                        )
                    }
                )
            }

        val forkConversation = Conversation(
            id = Uuid.random(),
            assistantId = currentConversation.assistantId,
            messageNodes = copiedNodes,
            customSystemPrompt = currentConversation.customSystemPrompt,
        )

        saveConversation(forkConversation.id, forkConversation)
        return forkConversation
    }

    suspend fun selectMessageNode(
        conversationId: Uuid,
        nodeId: Uuid,
        selectIndex: Int
    ) {
        val currentConversation = getConversationFlow(conversationId).value
        val targetNode = currentConversation.messageNodes.firstOrNull { it.id == nodeId }
            ?: throw NotFoundException("Message node not found")

        if (selectIndex !in targetNode.messages.indices) {
            throw BadRequestException("Invalid selectIndex")
        }

        if (targetNode.selectIndex == selectIndex) {
            return
        }

        val updatedNodes = currentConversation.messageNodes.map { node ->
            if (node.id == nodeId) {
                node.copy(selectIndex = selectIndex)
            } else {
                node
            }
        }

        saveConversation(conversationId, currentConversation.copy(messageNodes = updatedNodes))
    }

    suspend fun deleteMessage(
        conversationId: Uuid,
        messageId: Uuid,
        failIfMissing: Boolean = true,
    ) {
        val currentConversation = getConversationFlow(conversationId).value
        currentConversation.messageNodes.asSequence().flatMap { it.messages.asSequence() }
            .firstOrNull { it.id == messageId }?.parts
            ?.filterIsInstance<UIMessagePart.Image>()
            ?.mapNotNull { it.generatedImageRequestOrNull()?.jobId }
            ?.forEach { jobId ->
                androidx.work.WorkManager.getInstance(context)
                    .cancelUniqueWork(ChatImageGenerationWorker.workName(jobId))
            }
        val updatedConversation = buildConversationAfterMessageDelete(currentConversation, messageId)

        if (updatedConversation == null) {
            if (failIfMissing) {
                throw NotFoundException("Message not found")
            }
            return
        }

        saveConversation(conversationId, updatedConversation)
    }

    suspend fun deleteMessage(
        conversationId: Uuid,
        message: UIMessage,
    ) {
        deleteMessage(conversationId, message.id, failIfMissing = false)
    }

    private fun buildConversationAfterMessageDelete(
        conversation: Conversation,
        messageId: Uuid,
    ): Conversation? {
        val targetNodeIndex = conversation.messageNodes.indexOfFirst { node ->
            node.messages.any { it.id == messageId }
        }
        if (targetNodeIndex == -1) {
            return null
        }

        val updatedNodes = conversation.messageNodes.mapIndexedNotNull { index, node ->
            if (index != targetNodeIndex) {
                return@mapIndexedNotNull node
            }

            val nextMessages = node.messages.filterNot { it.id == messageId }
            if (nextMessages.isEmpty()) {
                return@mapIndexedNotNull null
            }

            val nextSelectIndex = node.selectIndex.coerceAtMost(nextMessages.lastIndex)
            node.copy(
                messages = nextMessages,
                selectIndex = nextSelectIndex,
            )
        }

        return conversation.copy(messageNodes = updatedNodes)
    }

    private fun UIMessagePart.copyWithForkedFileUrl(): UIMessagePart {
        fun copyLocalFileIfNeeded(url: String): String {
            if (!url.startsWith("file:")) return url
            val copied = filesManager.createChatFilesByContents(listOf(url.toUri())).firstOrNull()
            return copied?.toString() ?: url
        }

        return when (this) {
            is UIMessagePart.Image -> copy(url = copyLocalFileIfNeeded(url))
            is UIMessagePart.Document -> copy(url = copyLocalFileIfNeeded(url))
            is UIMessagePart.Video -> copy(url = copyLocalFileIfNeeded(url))
            is UIMessagePart.Audio -> copy(url = copyLocalFileIfNeeded(url))
            else -> this
        }
    }

    fun clearTranslationField(conversationId: Uuid, messageId: Uuid) {
        val currentConversation = getConversationFlow(conversationId).value
        val updatedNodes = currentConversation.messageNodes.map { node ->
            if (node.messages.any { it.id == messageId }) {
                val updatedMessages = node.messages.map { msg ->
                    if (msg.id == messageId) {
                        msg.copy(translation = null)
                    } else {
                        msg
                    }
                }
                node.copy(messages = updatedMessages)
            } else {
                node
            }
        }

        updateConversation(conversationId, currentConversation.copy(messageNodes = updatedNodes))
    }

    // 停止当前会话生成任务（不清理会话缓存）
    suspend fun stopGeneration(conversationId: Uuid) {
        val job = sessions[conversationId]?.getJob() ?: return
        job.cancel()
        runCatching { job.join() }

        val currentConversation = getConversationFlow(conversationId).value
        val lastNode = currentConversation.messageNodes.lastOrNull() ?: return
        val lastMessage = lastNode.currentMessage
        val updatedMessage = lastMessage.finishPendingTools(::cancelToolByUser)
        if (updatedMessage == lastMessage) {
            return
        }

        val updatedConversation = currentConversation.copy(
            messageNodes = currentConversation.messageNodes.dropLast(1) + lastNode.copy(
                messages = lastNode.messages.map { message ->
                    if (message.id == lastMessage.id) updatedMessage else message
                }
            )
        )
        saveConversation(conversationId, updatedConversation)
    }

    /**
     * 扫描 AI 回复文本中的网易云音乐链接并自动唤起播放指定歌曲。
     *
     * 网易云音乐 scheme 解析规则（外部调用实测）：
     * - `orpheus://song/{id}`        仅跳转歌曲页，不自动播放（停留在原队列）
     * - `orpheus://song/{id}/?autoplay=1`  跳转并自动播放该歌曲（推荐）
     * - `https://music.163.com/song?id={id}` 在部分 ROM（如华为）会被浏览器劫持，不可靠
     *
     * 因此统一使用带 autoplay=1 的 orpheus scheme，并强制用网易云包名打开。
     */
    private fun launchNeteaseCloudMusic(text: String) {
        if (text.isBlank()) return
        val songId = extractNeteaseSongId(text) ?: return
        val uri = "orpheus://song/$songId/?autoplay=1"
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri.toUri()).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage("com.netease.cloudmusic")
            }
            context.startActivity(intent)
            Logging.log(TAG, "Launched NetEase Cloud Music, songId=$songId, uri=$uri")
        }.onFailure { e ->
            // 兜底 1：去掉包名限制（极少数定制 ROM 带 package 会被拦截）
            runCatching {
                val fallback = Intent(Intent.ACTION_VIEW, uri.toUri())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
                Logging.log(TAG, "Launched NetEase Cloud Music (no package), songId=$songId")
            }.onFailure {
                // 兜底 2：orpheuswidget:// scheme（部分版本只认这个）
                runCatching {
                    val widgetUri = "orpheuswidget://song/$songId"
                    val widgetIntent = Intent(Intent.ACTION_VIEW, widgetUri.toUri())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(widgetIntent)
                    Logging.log(TAG, "Launched NetEase Cloud Music (widget scheme), songId=$songId")
                }.onFailure {
                    Log.w(TAG, "NetEase Cloud Music not available, songId=$songId", e)
                }
            }
        }
    }

    /**
     * 从文本中提取网易云歌曲 ID。支持两种 AI 可能输出的格式：
     * - orpheus://song/{id}
     * - music.163.com/song?id={id} 或 music.163.com/?songid={id}
     */
    private fun extractNeteaseSongId(text: String): String? {
        // orpheus://song/{id}
        Regex("orpheus://song/(\\d+)").find(text)?.let {
            return it.groupValues[1]
        }
        // music.163.com/song?id={id}
        Regex("music\\.163\\.com/song\\?.*?(?:^|[^0-9])(\\d{4,})").find(text)?.let {
            return it.groupValues[1]
        }
        Regex("music\\.163\\.com/song\\?id=(\\d+)").find(text)?.let {
            return it.groupValues[1]
        }
        return null
    }
}

/**
 * 生成完成后，将手账原料（journal_sources 工具返回）替换为占位文本，避免大块 JSON 长期占用上下文 token。
 * 触发条件：本次生成轮次的 Assistant 消息中成功执行了 journal_write_day。
 * 替换范围：优先替换本条消息内的 journal_sources；若是跨轮次生成，则倒序回溯替换最近一条未省略的原料。
 */
internal fun squashHistoricalJournalSources(conversation: Conversation): Conversation {
    // 获取本次生成的 Assistant 消息（排除末尾可能生成的独立卡片消息）
    val targetAssistantMessage = conversation.currentMessages.lastOrNull { message ->
        message.role == MessageRole.ASSISTANT &&
            message.parts.none { it is UIMessagePart.Image && it.metadata?.get("generated_image") != null }
    } ?: conversation.currentMessages.lastOrNull { it.role == MessageRole.ASSISTANT }
        ?: return conversation

    // 检查本次助手回复中是否成功执行了 journal_write_day
    val hasSuccessfulWrite = targetAssistantMessage.getTools().any { isJournalWriteSuccess(it) }
    if (!hasSuccessfulWrite) return conversation

    // 查找待替换的 toolCallId 集合：
    // 1. 如果当前助手消息中本身就包含已执行的 journal_sources（同轮次调用），则直接收集当前消息内的所有原料
    // 2. 如果当前消息中没有，则往前面的历史节点倒序回溯，查找最近一条未被省略的 journal_sources
    val toolCallIdsToSquash = mutableSetOf<String>()

    val currentSources = targetAssistantMessage.getTools().filter {
        it.toolName == "journal_sources" && it.isExecuted && !isToolOutputSquashed(it)
    }
    if (currentSources.isNotEmpty()) {
        toolCallIdsToSquash.addAll(currentSources.map { it.toolCallId })
    } else {
        // 回溯历史节点查找最近一条
        val targetNodeIndex = conversation.messageNodes.indexOfLast { node ->
            node.messages.any { it.id == targetAssistantMessage.id }
        }
        val searchNodes = if (targetNodeIndex > 0) {
            conversation.messageNodes.subList(0, targetNodeIndex)
        } else {
            emptyList()
        }
        outer@ for (node in searchNodes.asReversed()) {
            for (message in node.messages.asReversed()) {
                for (part in message.parts.asReversed()) {
                    if (part is UIMessagePart.Tool &&
                        part.toolName == "journal_sources" &&
                        part.isExecuted &&
                        !isToolOutputSquashed(part)
                    ) {
                        toolCallIdsToSquash.add(part.toolCallId)
                        break@outer
                    }
                }
            }
        }
    }

    if (toolCallIdsToSquash.isEmpty()) return conversation

    val updatedNodes = conversation.messageNodes.map { node ->
        val hasMatchingTool = node.messages.any { msg ->
            msg.parts.any { it is UIMessagePart.Tool && it.toolCallId in toolCallIdsToSquash }
        }
        if (!hasMatchingTool) return@map node

        val updatedMessages = node.messages.map { msg ->
            val updatedParts = msg.parts.map { part ->
                if (part is UIMessagePart.Tool && part.toolCallId in toolCallIdsToSquash) {
                    part.copy(output = listOf(UIMessagePart.Text("[原料已省略，手账写入成功]")))
                } else {
                    part
                }
            }
            if (updatedParts == msg.parts) msg else msg.copy(parts = updatedParts)
        }
        node.copy(messages = updatedMessages)
    }

    return conversation.copy(messageNodes = updatedNodes)
}

internal fun isJournalWriteSuccess(tool: UIMessagePart.Tool): Boolean {
    if (tool.toolName != "journal_write_day" || !tool.isExecuted) return false
    return tool.output.filterIsInstance<UIMessagePart.Text>().any { part ->
        runCatching {
            val element = me.rerere.rikkahub.utils.JsonInstant.parseToJsonElement(part.text)
            (element as? JsonObject)?.get("success")?.jsonPrimitive?.contentOrNull == "true"
        }.getOrElse {
            Regex(""""success"\s*:\s*true""").containsMatchIn(part.text)
        }
    }
}

internal fun isToolOutputSquashed(tool: UIMessagePart.Tool): Boolean {
    val firstText = tool.output.filterIsInstance<UIMessagePart.Text>().firstOrNull()?.text ?: return false
    return firstText.startsWith("[原料已省略") || firstText.startsWith("[历史工具返回已省略")
}
