/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.tools

import android.content.Context
import kotlinx.serialization.json.Json
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessage
import kotlinx.serialization.json.jsonObject
import me.rerere.rikkahub.data.ai.ChatImageAssetService
import me.rerere.rikkahub.data.ai.mcp.McpManager
import me.rerere.rikkahub.data.ai.desire.buildChatAutonomousItemTool
import me.rerere.rikkahub.data.ai.desire.AutonomousScheduleTools
import me.rerere.ai.provider.Modality
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.findModelById
import me.rerere.rikkahub.data.files.FilesManager
import me.rerere.rikkahub.data.files.SkillManager
import me.rerere.rikkahub.data.memory.v1.MemoryEmbeddingService
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.data.journal.JournalWeatherService
import me.rerere.rikkahub.data.memory.v1.MemoryRepositoryV1
import me.rerere.rikkahub.data.model.MemoryMode
import me.rerere.rikkahub.data.repository.ConversationRepository
import me.rerere.rikkahub.data.repository.MemoryRepository
import me.rerere.rikkahub.data.repository.WorkspaceRepository
import me.rerere.rikkahub.data.studio.StudioStore
import me.rerere.rikkahub.data.studio.buildStudioTools
import me.rerere.rikkahub.data.music.NeteaseMusicClient
import me.rerere.rikkahub.plugin.provider.PluginToolProvider

/**
 * Builds the full tool surface for an assistant: search + local + system + workspace + skill
 * + MCP + plugin tools. This is the single source of truth shared by [me.rerere.rikkahub.service.ChatService]
 * (interactive) and [me.rerere.rikkahub.workflow.execution.WorkflowEngine] (headless fire), so a
 * workflow action can reference any tool the assistant actually has registered - not just the
 * local-tool subset. Without this, workflow_create would reject system/MCP/plugin tool names as
 * "unknown_tool" and the engine couldn't execute them at fire time.
 *
 * Headless callers (workflow fire) pass an empty [recentMessages] list and a null/assistant-default
 * [workspaceCwd]; the read-only context tools that consult recent messages simply see no history.
 */
class ToolSurfaceBuilder(
    private val context: Context? = null,
    private val localTools: LocalTools? = null,
    private val mcpManager: McpManager? = null,
    private val filesManager: FilesManager? = null,
    private val skillManager: SkillManager? = null,
    private val pluginToolProvider: PluginToolProvider? = null,
    private val workspaceRepository: WorkspaceRepository? = null,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val memoryRepository: MemoryRepository? = null,
    private val memoryRepositoryV1: MemoryRepositoryV1? = null,
    private val memoryEmbeddingService: MemoryEmbeddingService? = null,
    private val conversationRepository: ConversationRepository? = null,
    private val desireRepository: me.rerere.rikkahub.data.ai.desire.DesireRepository? = null,
    private val autonomousWakeScheduler: me.rerere.rikkahub.data.ai.desire.AutonomousWakeScheduler? = null,
    private val xiaohongshuBrowser: XiaohongshuBackgroundBrowser? = null,
    private val memoryImageService: MemoryImageService? = null,
    private val dietRepository: me.rerere.rikkahub.data.diet.DietRepository? = null,
    private val periodRepository: me.rerere.rikkahub.data.period.PeriodRepository? = null,
    private val dailyCheckinRepository: me.rerere.rikkahub.data.checkin.DailyCheckinRepository? = null,
    private val journalWeatherService: JournalWeatherService? = null,
    private val insightPoolService: me.rerere.rikkahub.data.insight.InsightPoolService? = null,
    private val studioStore: StudioStore? = null,
    private val studioMusic: NeteaseMusicClient? = null,
    private val chatImageAssetService: ChatImageAssetService? = null,
) {
    suspend fun closeXiaohongshuSession(sessionId: String) {
        xiaohongshuBrowser?.closeSession(sessionId)
    }

    suspend fun build(
        assistant: me.rerere.rikkahub.data.model.Assistant,
        settings: Settings,
        invocationContext: ToolInvocationContext,
        recentMessages: List<UIMessage> = emptyList(),
        workspaceCwd: String? = null,
        autonomousWake: Boolean = false,
    ): List<Tool> = buildList {
        insightPoolService?.let { service ->
            if (invocationContext.callerAssistantId == assistant.id.toString()) {
                add(service.createReadTool(assistant.id.toString()))
            }
        }

        if ((!invocationContext.isHeadless || autonomousWake) && invocationContext.callerAssistantId == assistant.id.toString()) {
            if (desireRepository != null && autonomousWakeScheduler != null) {
                add(buildChatAutonomousItemTool(assistant.id.toString(), desireRepository, if (autonomousWake) null else autonomousWakeScheduler))
                addAll(AutonomousScheduleTools.build(assistant.id.toString(), desireRepository, autonomousWakeScheduler))
            }
        }
        if ((!invocationContext.isHeadless || invocationContext.enableXiaohongshuBrowse) &&
            !invocationContext.callerConversationId.isNullOrBlank()
        ) {
            xiaohongshuBrowser?.let { browser ->
                add(browser.createTool(invocationContext.callerConversationId, invocationContext.modelCanSeeImages))
            }
        }

        if ((!invocationContext.isHeadless || autonomousWake) && studioStore != null && studioMusic != null) {
            addAll(
                buildStudioTools(
                    store = studioStore,
                    music = studioMusic,
                    chatImageAssetService = chatImageAssetService,
                    conversationId = invocationContext.callerConversationId,
                    assistantId = invocationContext.callerAssistantId,
                )
            )
        }

        if (chatImageAssetService != null &&
            !invocationContext.callerConversationId.isNullOrBlank() &&
            !invocationContext.callerAssistantId.isNullOrBlank()
        ) {
            add(
                buildSendImageTool(
                    assetService = chatImageAssetService,
                    conversationId = invocationContext.callerConversationId,
                    assistantId = invocationContext.callerAssistantId,
                )
            )
        }

        // Write files tool
        add(buildWriteFilesTool(invocationContext.callerConversationId))

        journalWeatherService?.let { addAll(buildWeatherTools(it, json)) }
        periodRepository?.let { addAll(buildPeriodTools(it)) }
        dailyCheckinRepository?.let { addAll(buildDailyCheckinTools(it)) }

        memoryImageService?.let { imageService ->
            val calendarConversation = invocationContext.callerConversationId
            if (context != null && calendarConversation != null && (!invocationContext.isHeadless || autonomousWake)) {
                add(buildCalendarNoteTool(context, imageService, calendarConversation, assistant.name.ifBlank { "AI" }))
            }
            addAll(
                buildJournalTools(
                    service = imageService,
                    assistant = assistant,
                    callerConversationId = invocationContext.callerConversationId,
                    modelCanSeeImages = invocationContext.modelCanSeeImages,
                    conversationRepository = conversationRepository,
                    context = context,
                    healthDbPath = settings.systemToolsSetting.gadgetbridgeDbPath,
                    dietRepository = dietRepository,
                    json = json,
                    chatImageAssetService = chatImageAssetService,
                )
            )
        }

        if (memoryImageService != null && dietRepository != null) {
            addAll(
                buildDietTools(
                    repository = dietRepository,
                    imageService = memoryImageService,
                    assistant = assistant,
                    healthDbPath = settings.systemToolsSetting.gadgetbridgeDbPath,
                    conversationId = invocationContext.callerConversationId,
                    recentMessages = recentMessages,
                )
            )
        }

        // Memory tools - mutually exclusive by effectiveMemoryMode
        if (assistant.effectiveMemoryMode == MemoryMode.LOCAL_V1) {
            memoryRepositoryV1?.let { repo ->
                addAll(
                    buildMemoryV1Tools(
                        repository = repo,
                        assistant = assistant,
                        callerConversationId = invocationContext.callerConversationId,
                        embeddingService = memoryEmbeddingService,
                        settings = settings,
                        conversationRepository = conversationRepository,
                        enableChatHistorySearch = true,
                        json = json,
                    )
                )
            }
        } else if (assistant.isLegacySimpleMemoryEnabled) {
            memoryRepository?.let { repo ->
                val memoryAssistantId = if (assistant.useGlobalMemory) {
                    MemoryRepository.GLOBAL_MEMORY_ID
                } else {
                    assistant.id.toString()
                }
                addAll(buildMemoryTools(
                    json = json,
                    onCreation = { content -> repo.addMemory(memoryAssistantId, content) },
                    onUpdate = { id, content -> repo.updateContent(id, content) },
                    onDelete = { id -> repo.deleteMemory(id) },
                ))
            }
        }
        if (settings.enableWebSearch) {
            addAll(createSearchTools(settings))
        }
        localTools?.let {
            addAll(
                it.getTools(
                    assistant.localTools,
                    invocationContext.copy(
                        callerAssistantName = assistant.name,
                    ),
                )
            )
        }
        val systemToolsOptions = settings.systemToolsSetting.getEnabledOptions().toMutableSet()
        if (settings.externalMemories.any { it.enabled }) {
            systemToolsOptions.add(SystemToolOption.SupabaseQuery)
        }
        if (systemToolsOptions.isNotEmpty() && context != null && filesManager != null) {
            addAll(SystemTools(context, settings).getTools(systemToolsOptions, recentMessages, filesManager))
        }
        workspaceRepository?.let {
            addAll(createWorkspaceTools(assistant.workspaceId?.toString(), it, workspaceCwd))
        }
        if (assistant.enabledSkills.isNotEmpty() && skillManager != null) {
            addAll(createSkillTools(assistant.enabledSkills, skillManager.listSkills(), skillManager))
        }
        mcpManager?.getAllAvailableTools()?.forEach { (serverId, tool) ->
            add(
                Tool(
                    name = ToolNaming.buildMcpToolName(serverId, tool.name),
                    description = tool.description ?: "",
                    parameters = { tool.inputSchema },
                    needsApproval = tool.needsApproval,
                    execute = {
                        mcpManager.callTool(serverId, tool.name, it.jsonObject)
                    },
                )
            )
        }
        pluginToolProvider?.let {
            val effectiveContext = if (invocationContext.callerAssistantId == null) {
                val effectiveModel = assistant.chatModelId?.let { settings.findModelById(it) }
                    ?: settings.findModelById(settings.chatModelId)
                invocationContext.copy(
                    callerAssistantId = assistant.id.toString(),
                    callerAssistantName = assistant.name,
                    modelCanSeeImages = effectiveModel?.inputModalities?.contains(Modality.IMAGE) == true,
                )
            } else {
                invocationContext
            }
            addAll(it.getTools(effectiveContext))
        }
    }
}
