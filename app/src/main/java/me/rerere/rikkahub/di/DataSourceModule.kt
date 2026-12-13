/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.di

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import me.rerere.rikkahub.data.sync.LocalBackup
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.HttpHeaders
import io.pebbletemplates.pebble.PebbleEngine
import io.requery.android.database.sqlite.RequerySQLiteOpenHelperFactory
import io.requery.android.database.sqlite.SQLiteCustomExtension
import kotlinx.serialization.json.Json
import me.rerere.ai.provider.ProviderManager
import me.rerere.common.http.AcceptLanguageBuilder
import me.rerere.rikkahub.BuildConfig
import me.rerere.rikkahub.data.ai.AIRequestInterceptor
import me.rerere.rikkahub.data.ai.RequestLoggingInterceptor
import me.rerere.rikkahub.data.ai.transformers.AssistantTemplateLoader
import me.rerere.rikkahub.data.ai.GenerationHandler
import me.rerere.rikkahub.data.ai.UsageRecorder
import me.rerere.rikkahub.data.ai.transformers.TemplateTransformer
import me.rerere.rikkahub.data.api.RikkaHubAPI
import me.rerere.rikkahub.data.api.SponsorAPI
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.db.AppDatabase
import me.rerere.rikkahub.data.db.fts.MessageFtsManager
import me.rerere.rikkahub.data.db.fts.SimpleDictManager
import me.rerere.rikkahub.data.db.migrations.Migration_6_7
import me.rerere.rikkahub.data.db.migrations.Migration_11_12
import me.rerere.rikkahub.data.db.migrations.Migration_13_14
import me.rerere.rikkahub.data.db.migrations.Migration_14_15
import me.rerere.rikkahub.data.db.migrations.Migration_15_16
import me.rerere.rikkahub.data.db.migrations.Migration_19_20
import me.rerere.rikkahub.data.db.migrations.Migration_20_21
import me.rerere.rikkahub.data.db.migrations.Migration_21_22
import me.rerere.rikkahub.data.db.migrations.Migration_23_24
import me.rerere.rikkahub.data.db.migrations.Migration_24_25
import me.rerere.rikkahub.data.db.migrations.Migration_25_26
import me.rerere.rikkahub.data.db.migrations.Migration_29_30
import me.rerere.rikkahub.data.db.migrations.Migration_30_31
import me.rerere.rikkahub.data.db.migrations.Migration_31_32
import me.rerere.rikkahub.data.db.migrations.Migration_32_33
import me.rerere.rikkahub.data.db.migrations.Migration_33_34
import me.rerere.rikkahub.data.db.migrations.Migration_34_35
import me.rerere.rikkahub.data.db.migrations.Migration_35_36
import me.rerere.rikkahub.data.db.migrations.Migration_36_37
import me.rerere.rikkahub.data.db.migrations.Migration_37_38
import me.rerere.rikkahub.data.db.migrations.Migration_38_39
import me.rerere.rikkahub.data.db.migrations.Migration_39_40
import me.rerere.rikkahub.data.db.migrations.Migration_40_41
import me.rerere.rikkahub.data.db.migrations.Migration_41_42
import me.rerere.rikkahub.data.db.migrations.Migration_42_43
import me.rerere.rikkahub.data.db.migrations.Migration_43_44
import me.rerere.rikkahub.data.db.migrations.Migration_45_46
import me.rerere.rikkahub.data.db.migrations.Migration_46_47
import me.rerere.rikkahub.data.db.migrations.Migration_47_48
import me.rerere.rikkahub.data.db.migrations.Migration_48_49
import me.rerere.rikkahub.data.db.migrations.Migration_49_50
import me.rerere.rikkahub.data.db.migrations.Migration_50_51
import me.rerere.rikkahub.data.db.migrations.Migration_51_52
import me.rerere.rikkahub.data.db.migrations.Migration_52_53
import me.rerere.rikkahub.data.db.migrations.Migration_53_54
import me.rerere.rikkahub.data.db.migrations.Migration_54_55
import me.rerere.rikkahub.data.db.migrations.Migration_55_56
import me.rerere.rikkahub.data.db.migrations.Migration_56_57
import me.rerere.rikkahub.data.db.migrations.Migration_57_58
import me.rerere.rikkahub.data.db.migrations.Migration_58_59
import me.rerere.rikkahub.data.db.migrations.Migration_59_60
import me.rerere.rikkahub.data.db.migrations.Migration_60_61
import me.rerere.rikkahub.data.db.migrations.Migration_61_62
import me.rerere.rikkahub.data.db.migrations.Migration_62_63
import me.rerere.rikkahub.data.db.migrations.Migration_63_64
import me.rerere.rikkahub.data.ai.affect.AffectiveRepository
import me.rerere.rikkahub.data.ai.affect.JevEventClassifier
import me.rerere.rikkahub.data.ai.desire.DesireRepository
import me.rerere.rikkahub.data.memory.v1.MemoryRepositoryV1
import me.rerere.rikkahub.data.memory.v1.MemoryEmbeddingService
import me.rerere.rikkahub.data.memory.v1.MemoryRecallService
import me.rerere.rikkahub.data.memory.v1.ManualMemoryConsolidation
import me.rerere.rikkahub.data.memory.v1.MemoryConsolidationService
import me.rerere.rikkahub.data.memory.v1.MemoryMetabolismInspector
import me.rerere.rikkahub.data.repository.ConversationRepository
import me.rerere.rikkahub.data.ai.mcp.McpManager
import me.rerere.rikkahub.data.service.MemoryBankService
import me.rerere.rikkahub.data.service.StickerRepository
import me.rerere.rikkahub.data.sync.webdav.WebDavSync
import me.rerere.search.SearchService
import me.rerere.rikkahub.data.sync.S3Sync
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.Locale
import java.util.concurrent.TimeUnit

val dataSourceModule = module {
    single { AffectiveRepository(get(), get()) }
    single { JevEventClassifier() }
    single {
        SettingsStore(context = get(), scope = get())
    }

    single(createdAtStart = true) {
        StickerRepository(settingsStore = get(), context = get(), providerManager = get(), usageRecorder = get())
    }

    single {
        val context: Context = get()
        openAppDatabase(context)
    }

    single { LocalBackup(get(), get(), get(), get()) }

    single {
        AssistantTemplateLoader(settingsStore = get())
    }

    single {
        PebbleEngine.Builder()
            .loader(get<AssistantTemplateLoader>())
            .defaultLocale(Locale.getDefault())
            .autoEscaping(false)
            .build()
    }

    single { TemplateTransformer(engine = get(), settingsStore = get()) }

    single {
        get<AppDatabase>().conversationDao()
    }

    single {
        get<AppDatabase>().memoryDao()
    }

    single {
        get<AppDatabase>().genMediaDao()
    }

    single {
        get<AppDatabase>().messageNodeDao()
    }

    single {
        get<AppDatabase>().usageRecordDao()
    }

    single { UsageRecorder() }

    single {
        get<AppDatabase>().managedFileDao()
    }

    single {
        get<AppDatabase>().favoriteDao()
    }

    single {
        get<AppDatabase>().memoryBankDao()
    }

    single {
        get<AppDatabase>().memoryV1Dao()
    }

    single {
        MemoryRepositoryV1(
            database = get(),
            dao = get(),
            memoryImageDao = get<AppDatabase>().memoryImageDao(),
            imageFilesDirectory = get<android.content.Context>().filesDir,
        )
    }

    single {
        MemoryEmbeddingService(
            repository = get(),
            providerManager = get(),
        )
    }

    single {
        MemoryRecallService(
            repository = get<MemoryRepositoryV1>(),
            embeddingService = get<MemoryEmbeddingService>(),
            conversationRepository = get<ConversationRepository>(),
            messageFtsManager = get<MessageFtsManager>(),
        )
    }

    single {
        MemoryMetabolismInspector(dao = get<AppDatabase>().memoryV1Dao())
    }

    single {
        MemoryConsolidationService(
            repository = get(),
            conversationRepository = get(),
            providerManager = get(),
            settingsStore = get(),
            embeddingService = get(),
            metabolismInspector = get(),
            memoryImageService = get(),
            usageRecorder = get(),
        ).apply {
            onDailyNoteCreated = { assistantId, memoryDate ->
                val desireRepo = getKoin().getOrNull<DesireRepository>()
                if (desireRepo != null) {
                    val eventId = "${assistantId}_daily_note_${memoryDate}"
                    desireRepo.applyEventOnce(
                        assistantId = assistantId,
                        eventId = eventId,
                        eventName = "diary_written",
                        sourceType = "memory_consolidation",
                    )
                }
            }
        }
    }

    single { ManualMemoryConsolidation(get<MemoryConsolidationService>()::consolidateDate) }

    single {
        get<AppDatabase>().workspaceDao()
    }

    single {
        get<AppDatabase>().folderDao()
    }

    single {
        get<AppDatabase>().desireDao()
    }

    single {
        get<AppDatabase>().musicDao()
    }

    single {
        DesireRepository(
            desireDao = get(),
            json = get(),
        )
    }

    single {
        me.rerere.rikkahub.data.ai.desire.DesireScheduler(
            context = get(),
            desireRepository = get(),
            conversationRepository = get(),
            settingsStore = get(),
        )
    }

    single {
        me.rerere.rikkahub.data.ai.desire.AutonomousWakeScheduler(
            context = get(),
            settingsStore = get(),
            desireRepository = get(),
            workflowRepository = get(),
        )
    }

    single {
        MessageFtsManager(get())
    }

    single { McpManager(settingsStore = get(), appScope = get(), filesManager = get(), appEventBus = get()) }

    single {
        MemoryBankService(
            memoryBankDAO = get(),
            okHttpClient = get(),
            context = get()
        )
    }

    single {
        GenerationHandler(
            context = get(),
            providerManager = get(),
            json = get(),
            memoryRepo = get(),
            conversationRepo = get(),
            aiLoggingManager = get(),
            memoryBankService = get(),
            dynamicContextProvider = get(),
            memoryRepositoryV1 = get(),
            memoryRecallService = get(),
            memoryEmbeddingService = get(),
            desireRepository = getOrNull(),
            affectiveRepository = get(),
            musicDao = getOrNull(),
            musicSessionManager = getOrNull(),
            periodRepository = getOrNull(),
            stickerRepository = get(),
            insightPoolService = getOrNull(),
            usageRecorder = get(),
            chatImageAssetService = getOrNull(),
        )
    }

    single<OkHttpClient> {
        val acceptLang = AcceptLanguageBuilder.fromAndroid(get())
            .build()

        // 自定义 Dispatcher：OkHttp 默认 maxRequestsPerHost 只有 5。
        // 这个 OkHttpClient 是全局共享单例，AI 对话（含流式 SSE 长连接）、标题生成、
        // 建议生成、语音通话挂断反馈等所有走 Provider 的请求都共用它。
        // 一旦某个 provider 的 host 短时间内有多个请求叠加，很容易撞上默认的 5 并发上限，
        // 导致请求在客户端本地排队 —— 这种排队不会返回 429（服务器根本没收到请求），
        // 只会表现为"发出去了但等很久才有响应"，且等待时长随当时并发量变化、没有规律。
        // 调大上限从根本上避免这种客户端侧的隐性排队。
        val dispatcher = Dispatcher().apply {
            maxRequests = 128
            maxRequestsPerHost = 32
        }

        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.MINUTES)
            .writeTimeout(120, TimeUnit.SECONDS)
            // WebSocket 保活: 每 10s 发 PING 帧, 防止 ASR Realtime 连接被空闲断开
            // (pingInterval 只对 WebSocket/HTTP2 连接生效, 不影响普通短连接 HTTP 请求)
            .pingInterval(10, TimeUnit.SECONDS)
            .followSslRedirects(true)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val originalRequest = chain.request()
                val requestBuilder = originalRequest.newBuilder()
                    .addHeader(HttpHeaders.AcceptLanguage, acceptLang)

                if (originalRequest.header(HttpHeaders.UserAgent) == null) {
                    requestBuilder.addHeader(HttpHeaders.UserAgent, "RikkaHub-Android/${BuildConfig.VERSION_NAME}")
                }

                chain.proceed(requestBuilder.build())
            }
            .addNetworkInterceptor { chain ->
                val request = chain.request()
                val contentTypeHeader = request.header("Content-Type")
                if (
                    contentTypeHeader != null &&
                    contentTypeHeader.contains(";") &&
                    contentTypeHeader.substringBefore(";").trim().equals("application/json", ignoreCase = true)
                ) {
                    chain.proceed(
                        request.newBuilder()
                            .header("Content-Type", contentTypeHeader.substringBefore(";").trim())
                            .build()
                    )
                } else {
                    chain.proceed(request)
                }
            }
            .addNetworkInterceptor(RequestLoggingInterceptor())
            .addInterceptor(AIRequestInterceptor())
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.HEADERS
            })
            .build().also { SearchService.init(it, get()) }
    }

    single {
        SponsorAPI.create(get())
    }

    single {
        ProviderManager(client = get(), context = get())
    }

    single {
        WebDavSync(
            settingsStore = get(),
            json = get(),
            context = get(),
            httpClient = get(),
            pluginRepository = get(),
            memoryImageService = get(),
        )
    }

    single<HttpClient> {
        HttpClient(OkHttp) {
            engine {
                config {
                    connectTimeout(20, TimeUnit.SECONDS)
                    readTimeout(10, TimeUnit.MINUTES)
                    writeTimeout(120, TimeUnit.SECONDS)
                    followSslRedirects(true)
                    followRedirects(true)
                    retryOnConnectionFailure(true)
                }
            }
        }
    }

    single {
        S3Sync(
            settingsStore = get(),
            json = get(),
            context = get(),
            httpClient = get()
        )
    }

    single<Retrofit> {
        Retrofit.Builder()
            .baseUrl("https://api.rikka-ai.com")
            .addConverterFactory(get<Json>().asConverterFactory("application/json; charset=UTF8".toMediaType()))
            .build()
    }

    single<RikkaHubAPI> {
        get<Retrofit>().create(RikkaHubAPI::class.java)
    }
}

internal fun openAppDatabase(context: Context, name: String = "rikka_hub"): AppDatabase =
    Room.databaseBuilder(context, AppDatabase::class.java, name)
        .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
        .addMigrations(Migration_6_7, Migration_11_12, Migration_13_14, Migration_14_15, Migration_15_16, Migration_19_20, Migration_20_21, Migration_21_22, Migration_23_24, Migration_24_25, Migration_25_26, Migration_29_30, Migration_30_31, Migration_31_32, Migration_32_33, Migration_33_34, Migration_34_35, Migration_35_36, Migration_36_37, Migration_37_38, Migration_38_39, Migration_39_40, Migration_40_41, Migration_41_42, Migration_42_43, Migration_43_44, Migration_45_46, Migration_46_47, Migration_47_48, Migration_48_49, Migration_49_50, Migration_50_51, Migration_51_52, Migration_52_53, Migration_53_54, Migration_54_55, Migration_55_56, Migration_56_57, Migration_57_58, Migration_58_59, Migration_59_60, Migration_60_61, Migration_61_62, Migration_62_63, Migration_63_64)
        .addCallback(object : RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                val dictDir = SimpleDictManager.extractDict(context)
                val cursor = db.query("SELECT jieba_dict(?)", arrayOf(dictDir.absolutePath))
                cursor.use {
                    if (it.moveToFirst()) {
                        val result = it.getString(0)
                        val success = result?.trimEnd('/') == dictDir.absolutePath.trimEnd('/')
                        if (!success) {
                            android.util.Log.e(
                                "DataSourceModule",
                                "jieba_dict failed: $result, path=${dictDir.absolutePath}"
                            )
                        }
                    }
                }
                db.execSQL(
                    """
                    CREATE VIRTUAL TABLE IF NOT EXISTS message_fts USING fts5(
                        text,
                        node_id UNINDEXED,
                        message_id UNINDEXED,
                        conversation_id UNINDEXED,
                        title UNINDEXED,
                        update_at UNINDEXED,
                        tokenize = 'simple'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE VIRTUAL TABLE IF NOT EXISTS memory_card_fts USING fts5(
                        content,
                        card_id UNINDEXED,
                        owner_type UNINDEXED,
                        owner_id UNINDEXED,
                        category UNINDEXED,
                        fact_key UNINDEXED,
                        tokenize = 'simple'
                    )
                    """.trimIndent()
                )
            }
        })
        .openHelperFactory(
            RequerySQLiteOpenHelperFactory(
                listOf(
            RequerySQLiteOpenHelperFactory.ConfigurationOptions { options ->
                options.customExtensions.add(
                    SQLiteCustomExtension(
                        context.applicationInfo.nativeLibraryDir + "/libsimple",
                        null
                    )
                )
                options
            }
        )))
        .build()
