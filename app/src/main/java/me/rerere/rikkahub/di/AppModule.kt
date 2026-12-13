/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.di

import kotlinx.serialization.json.Json
import me.rerere.highlight.Highlighter
import me.rerere.rikkahub.AppScope
import me.rerere.rikkahub.data.ai.AILoggingManager
import me.rerere.rikkahub.data.ai.tools.LocalTools
import me.rerere.rikkahub.data.event.AppEventBus
import me.rerere.rikkahub.data.service.MemoryBankService
import me.rerere.rikkahub.service.ChatService
import me.rerere.rikkahub.utils.EmojiData
import me.rerere.rikkahub.utils.EmojiUtils
import me.rerere.rikkahub.utils.JsonInstant
import me.rerere.rikkahub.utils.SoundEffectPlayer
import me.rerere.rikkahub.utils.UpdateChecker
import me.rerere.rikkahub.web.WebServerManager
import me.rerere.tts.provider.TTSManager
import org.koin.dsl.module

val appModule = module {
    single<Json> { JsonInstant }
    single { get<me.rerere.rikkahub.data.db.AppDatabase>().insightDao() }
    single { me.rerere.rikkahub.data.insight.InsightPoolService(get<me.rerere.rikkahub.data.db.AppDatabase>().insightDao()) }
    single { me.rerere.rikkahub.data.insight.InsightCollector(get(), get(), get(), get(), get()) }
    single { me.rerere.rikkahub.data.insight.InsightCurator(get(), get(), get(), get(), get()) }

    single {
        Highlighter(get())
    }

    single {
        AppEventBus()
    }

    single { me.rerere.rikkahub.service.ConversationJumpNavigator(get(), get()) }

    single { me.rerere.rikkahub.data.service.DynamicContextMonitor(get()) }
    single { me.rerere.rikkahub.data.service.DynamicContextProvider(get(), get(), get()) }
    single { me.rerere.rikkahub.data.service.ChatImageGenerationService(get(), get(), get(), get()) }

    // Workflows: AgentRun ledger (no-op stub), repository, engine, trigger registry.
    single { me.rerere.rikkahub.data.agentrun.AgentRunRepository() }
    single {
        me.rerere.rikkahub.data.repository.SshHostRepository(
            get<me.rerere.rikkahub.data.db.AppDatabase>().sshHostDao()
        )
    }
    single {
        me.rerere.rikkahub.workflow.repository.WorkflowRepository(
            workflowDao = get<me.rerere.rikkahub.data.db.AppDatabase>().workflowDao(),
            workflowRunDao = get<me.rerere.rikkahub.data.db.AppDatabase>().workflowRunDao(),
            workflowFireClaimDao = get<me.rerere.rikkahub.data.db.AppDatabase>().workflowFireClaimDao(),
        )
    }
    single { me.rerere.rikkahub.workflow.condition.ContextProvider(get(), get(), get()) }
    single { me.rerere.rikkahub.workflow.execution.WorkflowActionRunner() }
    single {
        me.rerere.rikkahub.workflow.execution.WorkflowEngine(
            context = get(),
            repository = get(),
            settingsStore = get(),
            contextProvider = get(),
            actionRunner = get(),
            auditRepo = get(),
        ).also { engine ->
            get<me.rerere.rikkahub.workflow.repository.WorkflowRepository>().bindEngine(engine)
        }
    }
    single {
        me.rerere.rikkahub.workflow.trigger.TriggerRegistry(
            context = get(),
            appScope = get(),
            workflowRepository = get(),
        )
    }

    single {
        LocalTools(get(), get(), get(), get(), get(), get(), get())
    }

    // 微信 Bot (iLink 协议) HTTP 客户端
    single { me.rerere.rikkahub.data.weixin.WeixinBotClient(get()) }

    // QQ Bot (API v2) HTTP 客户端 + WebSocket 共用同一个 OkHttpClient
    single { me.rerere.rikkahub.data.qq.QqBotClient(get()) }

    // 网易云音乐客户端与共听会话管理器
    single { me.rerere.rikkahub.data.music.NeteaseMusicClient(get()) }
    single { me.rerere.rikkahub.data.studio.StudioStore(get(), get(), get()) }
    single {
        me.rerere.rikkahub.data.music.MusicSessionManager(
            context = get(),
            musicDao = get(),
            client = get(),
            settingsStore = get(),
            scope = get<AppScope>(),
        )
    }
    single {
        me.rerere.rikkahub.data.music.DailyDiscoveryService(
            musicDao = get(),
            musicClient = get(),
            json = get(),
            settingsStore = get(),
            providerManager = get(),
        )
    }

    single {
        me.rerere.rikkahub.data.ai.ChatImageAssetService.create(
            context = get(),
            memoryImageService = get(),
            imageDownloader = me.rerere.rikkahub.ui.pages.share.handler.SharedPostImageDownloader(get()),
        )
    }

    single {
        me.rerere.rikkahub.data.ai.tools.XiaohongshuBackgroundBrowser(
            context = get(),
            imageDownloader = me.rerere.rikkahub.ui.pages.share.handler.SharedPostImageDownloader(get()),
            filesManager = get(),
            chatImageAssetService = get(),
        )
    }

    single {
        me.rerere.rikkahub.data.ai.tools.ToolSurfaceBuilder(
            context = get(),
            localTools = get(),
            mcpManager = get(),
            filesManager = get(),
            skillManager = get(),
            pluginToolProvider = get(),
            workspaceRepository = get(),
            json = get(),
            memoryRepository = get(),
            memoryRepositoryV1 = get(),
            memoryEmbeddingService = get(),
            conversationRepository = getOrNull(),
            desireRepository = getOrNull(),
            autonomousWakeScheduler = getOrNull(),
            xiaohongshuBrowser = get(),
            memoryImageService = get(),
            dietRepository = get(),
            periodRepository = get(),
            dailyCheckinRepository = get(),
            journalWeatherService = get(),
            insightPoolService = get(),
            studioStore = get(),
            studioMusic = get(),
            chatImageAssetService = get(),
        )
    }

    single {
        me.rerere.rikkahub.data.journal.JournalWeatherService(
            client = get(),
            json = get(),
        )
    }

    single {
        me.rerere.rikkahub.data.memory.v1.MemoryImageService(
            context = get(),
            dao = get<me.rerere.rikkahub.data.db.AppDatabase>().memoryImageDao(),
            settingsStore = get(),
            providerManager = get(),
            embeddingService = get(),
            appScope = get<AppScope>(),
            json = get(),
        )
    }

    single { me.rerere.rikkahub.data.diet.DietRepository(get()) }
    single { me.rerere.rikkahub.data.period.PeriodRepository(get(), get()) }
    single { me.rerere.rikkahub.data.checkin.DailyCheckinRepository(get(), get()) }

    single {
        UpdateChecker(get())
    }

    single {
        AppScope()
    }

    single<EmojiData> {
        EmojiUtils.loadEmoji(get())
    }

    single {
        TTSManager(get())
    }

    single {
        SoundEffectPlayer(get())
    }

    single {
        AILoggingManager()
    }

    single {
        MemoryBankService(
            memoryBankDAO = get(),
            okHttpClient = get(),
            context = get()
        )
    }

    single { me.rerere.rikkahub.data.ai.tools.WorkspaceAgent(get(), get(), get(), get(), get(), get()) }

    single {
        ChatService(
            context = get(),
            appScope = get(),
            settingsStore = get(),
            conversationRepo = get(),
            memoryRepository = get(),
            generationHandler = get(),
            templateTransformer = get(),
            providerManager = get(),
            localTools = get(),
            mcpManager = get(),
            filesManager = get(),
            skillManager = get(),
            pluginToolProvider = get(),
            pluginLoader = get(),
            workspaceRepository = get(),
            workspaceAgent = get(),
            memoryBankService = get(),
            folderRepository = get(),
            toolSurfaceBuilder = get(),
            desireRepository = getOrNull(),
            affectiveRepository = getOrNull(),
            jevEventClassifier = getOrNull(),
            desireScheduler = getOrNull(),
            autonomousWakeScheduler = getOrNull(),
            memoryImageService = get(),
            usageRecorder = get(),
            conversationJumpNavigator = get(),
        )
    }

    single {
        WebServerManager(
            context = get(),
            appScope = get(),
            chatService = get(),
            conversationRepo = get(),
            settingsStore = get(),
            filesManager = get()
        )
    }

}
