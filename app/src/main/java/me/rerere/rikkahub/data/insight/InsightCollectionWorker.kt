package me.rerere.rikkahub.data.insight

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.repository.ConversationRepository
import me.rerere.rikkahub.service.ChatService
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

class InsightCollectionWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
    private val store: SettingsStore by inject()
    private val dao: InsightDao by inject()
    private val collector: InsightCollector by inject()
    private val curator: InsightCurator by inject()
    private val service: InsightPoolService by inject()

    override suspend fun doWork(): Result {
        if (inputData.getBoolean(KEY_EVENT_ONLY, false)) {
            return runCatching { service.withCollectionLock { deliverPendingEvent() } }.fold(
                { if (it) Result.success() else Result.retry() },
                { error -> if (error is kotlinx.coroutines.CancellationException) throw error else Result.retry() },
            )
        }
        return runCatching {
            service.withCollectionLock { runCollection() }
        }.fold({ Result.success() }, { error ->
            if (error is kotlinx.coroutines.CancellationException) throw error
            android.util.Log.e("InsightPool", "collection failed", error)
            val assistantId = inputData.getString(KEY_ASSISTANT_ID)
                ?: runCatching { store.settingsFlow.first().assistantId.toString() }.getOrNull()
            assistantId?.let { persistFailure(it, error) }
            Result.retry()
        })
    }

    private suspend fun runCollection() {
        val now = System.currentTimeMillis()
        service.cleanup(now)
        val requestedAssistant = inputData.getString(KEY_ASSISTANT_ID)
        val recoveringSource = inputData.getString(KEY_RECOVERY_SOURCE)
        val settings = store.settingsFlow.first()
        val assistantId = requestedAssistant ?: settings.assistantId.toString()
        val assistant = settings.assistants.firstOrNull { it.id.toString() == assistantId } ?: return
        getKoin().get<ChatService>().pruneExpiredInsightEvents(assistantId)
        var config = dao.getConfig(assistantId) ?: InsightConfigEntity(assistantId).also { dao.saveConfig(it) }
        if (requestedAssistant == null && now - config.lastCollectedAt < config.intervalHours.coerceAtLeast(1) * 60L * 60L * 1000L) {
            scheduleNext(applicationContext, config)
            return
        }
        if (recoveringSource != null && recoveringSource !in retryableSources(config.sources)) return
        val plan = if (recoveringSource != null) {
            decodePlan(inputData.getString(KEY_RECOVERY_PLAN).orEmpty()) ?: service.planDirections(config)
        } else {
            decodePlan(config.lastRunPlan) ?: service.planDirections(config).also { fresh ->
                config = config.copy(directionCursor = fresh.nextCursor, lastRunPlan = fresh.encode())
                dao.saveConfig(config)
            }
        }
        config = config.copy(lastRunStartedAt = now, lastRunStatus = "running", lastRunSummary = "正在采集来源并筛选候选", lastError = "")
        dao.saveConfig(config)

        // A previous attempt may have stored the batch and failed only while writing its chat event.
        if (config.pendingEventBatchId.isNotBlank()) {
            val pending = service.batch(assistantId, config.pendingEventBatchId)
            if (pending.isEmpty() || recordBatchEvent(assistantId, pending)) {
                config = config.copy(pendingEventBatchId = "")
                dao.saveConfig(config)
            } else {
                enqueueEventRetry(applicationContext, assistantId, config.pendingEventBatchId)
            }
        }

        val sourceConfig = recoveringSource?.let { config.copy(sources = it) } ?: config
        val (rawCandidates, collectionFailures) = collector.collect(sourceConfig, plan)
        val prepared = service.prepareCandidates(assistantId, rawCandidates)
        val (candidates, readmeFailures) = collector.enrichGitHub(prepared, config)
        for (source in retryableSources(sourceConfig.sources)) {
            collector.sourceRetryAt(source)?.let { enqueueSourceRetry(applicationContext, assistantId, source, plan, it) }
        }
        val sourceFailures = (collectionFailures + readmeFailures).distinct()
        val blocklist = InsightBlocklist(config)
        val feedback = service.feedbackEntries(assistantId).filterNot {
            blocklist.blocksText(it.keyword, it.topicSnapshot, it.categorySnapshot, it.factsSnapshot)
        }
        val curation = curator.curate(config, candidates, feedback, plan)
        val finishedAt = System.currentTimeMillis()
        val allowedTopics = curation.topics.filterNot {
            blocklist.blocksText(it.factSummary, it.hook, it.category, it.selectionReason, it.feedbackEffect) ||
                it.matchedInterests.any { interest -> blocklist.blocksText(interest) }
        }
        val rows = service.publish(assistantId, allowedTopics, candidates, finishedAt, batchSize = config.batchSize)
        var eventError = ""
        if (rows.isNotEmpty()) {
            config = config.copy(pendingEventBatchId = rows.first().batchId)
            dao.saveConfig(config)
            if (!recordBatchEvent(assistantId, rows)) eventError = "见闻已保存，聊天提示待补投"
            else config = config.copy(pendingEventBatchId = "")
        }
        val hasInterestBaseline = plan.interests.isNotEmpty() || feedback.any { it.action == "more" }
        val requiredNovel = if (hasInterestBaseline) kotlin.math.ceil(config.batchSize * 0.2).toInt() else 0
        val novelShortfall = rows.isNotEmpty() && hasInterestBaseline && rows.count { it.isNovel } < requiredNovel
        val diagnostics = buildList {
            if (curation.diagnostic.isNotBlank()) add(curation.diagnostic)
            if ("tavily" in sourceConfig.sources && !blocklist.isConfigured) add("Tavily：黑名单为空，已跳过采集")
            if (curation.mode == "model" && curation.topics.isEmpty() && candidates.isNotEmpty()) add("模型合法空选择")
            val sourceCounts = candidates.groupingBy { it.source }.eachCount()
            if (!hasInterestBaseline) add("暂无明确兴趣基准，未判定陌生比例")
            else if (curation.mode == "model" && novelShortfall) add("发布的陌生话题未达到 20%")
            add("触发=${inputData.getString(KEY_TRIGGER) ?: if (requestedAssistant == null) "周期" else "手动"}；方向=${(plan.interests + plan.exploration).joinToString("、")}")
            add("采集=${rawCandidates.size}；去重=${prepared.size}；入模=${curation.modelCandidateCount}；筛选=${curation.mode}；发布=${rows.size}")
            val repositories = prepared.count { it.source == "GitHub" }
            if (repositories > 0) add("GitHub：${sourceCounts["GitHub"] ?: 0} 条可用于筛选，共 $repositories 个去重后仓库")
            if (curation.modelImageCount > 0) add("小红书入模图片=${curation.modelImageCount} 张")
            if ("netease" in sourceConfig.sources) {
                val collected = rawCandidates.count { it.source == "网易云每日推荐" }
                val retained = sourceCounts["网易云每日推荐"] ?: 0
                add("网易云每日推荐：采集 $collected 条，去重后 $retained 条")
            } else {
                add("网易云每日推荐：来源未启用")
            }
            if (sourceCounts.isNotEmpty()) add("来源候选数=${sourceCounts.entries.joinToString("、") { "${it.key}:${it.value}" }}")
            if (rows.isNotEmpty()) {
                val publishedCounts = rows.groupingBy { it.source }.eachCount()
                add("来源发布数=${publishedCounts.entries.joinToString("、") { "${it.key}:${it.value}" }}")
            }
        }
        val status = when {
            rows.isNotEmpty() && (sourceFailures.isNotEmpty() || curation.mode != "model" || eventError.isNotBlank()) -> "partial"
            sourceFailures.isNotEmpty() && candidates.isEmpty() -> "failed"
            else -> "success"
        }
        val summary = when {
            candidates.isEmpty() && sourceFailures.isNotEmpty() -> "采集失败，没有可筛选候选"
            rows.isEmpty() && candidates.isNotEmpty() -> "筛选后没有新的合格见闻"
            rows.isEmpty() -> "本次没有新的合格见闻"
            else -> "新增 ${rows.size} 条见闻"
        }
        dao.saveConfig(config.copy(
            lastCollectedAt = if (recoveringSource == null) finishedAt else config.lastCollectedAt,
            lastRunCompletedAt = finishedAt, lastRunStatus = status,
            lastRunSummary = summary,
            lastError = (sourceFailures + listOfNotNull(eventError.takeIf(String::isNotBlank))).joinToString("\n").take(2000),
            lastRunDiagnostics = diagnostics.joinToString("\n").take(2000),
            lastRunPlan = if (recoveringSource == null) "" else config.lastRunPlan,
        ))
        if (eventError.isNotBlank()) enqueueEventRetry(applicationContext, assistantId, config.pendingEventBatchId)
        if (recoveringSource == null) scheduleNext(applicationContext, config.copy(lastCollectedAt = finishedAt))
    }

    private suspend fun deliverPendingEvent(): Boolean {
        val assistantId = inputData.getString(KEY_ASSISTANT_ID) ?: return true
        val config = dao.getConfig(assistantId) ?: return true
        val batchId = inputData.getString(KEY_EVENT_BATCH_ID) ?: config.pendingEventBatchId
        if (batchId.isBlank()) return true
        val rows = service.batch(assistantId, batchId)
        if (rows.isNotEmpty() && !recordBatchEvent(assistantId, rows)) return false
        if (config.pendingEventBatchId == batchId) dao.saveConfig(config.copy(pendingEventBatchId = ""))
        return true
    }

    private suspend fun decodePlan(raw: String): InsightDirectionPlan? = runCatching {
        val json = raw.lineSequence().first().let(kotlinx.serialization.json.Json::parseToJsonElement).jsonObject
        InsightDirectionPlan(
            interests = json["interests"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
            exploration = json["exploration"]?.jsonPrimitive?.content.orEmpty(),
            nextCursor = json["next_cursor"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
        )
    }.getOrNull()

    private suspend fun recordBatchEvent(assistantId: String, rows: List<InsightItemEntity>): Boolean = runCatching {
        val conversation = getKoin().get<ConversationRepository>()
            .getRecentConversations(kotlin.uuid.Uuid.parse(assistantId), 1).firstOrNull() ?: return false
        getKoin().get<ChatService>().recordPluginActionEvent(
            conversation.id.toString(), "orangechat.insight", "insight_publish",
            "${rows.size}|${rows.first().batchId}", eventOccurredAt = rows.first().createdAt,
        )
    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrDefault(false)

    private suspend fun persistFailure(assistantId: String, error: Throwable) {
        runCatching {
            val failureDao = getKoin().get<me.rerere.rikkahub.data.db.AppDatabase>().insightDao()
            val config = failureDao.getConfig(assistantId) ?: InsightConfigEntity(assistantId)
            failureDao.saveConfig(config.copy(
                lastRunCompletedAt = System.currentTimeMillis(), lastRunStatus = "failed",
                lastRunSummary = "采集失败，等待重试",
                lastError = generateSequence(error) { it.cause }.take(8)
                    .joinToString("\n") { "${it.javaClass.simpleName}: ${it.message.orEmpty()}" }.take(2000),
            ))
        }.onFailure { android.util.Log.e("InsightPool", "Failed to persist collection error", it) }
    }

    companion object {
        private const val UNIQUE = "insight_collection"
        private const val KEY_ASSISTANT_ID = "assistant_id"
        private const val KEY_EVENT_ONLY = "event_only"
        private const val KEY_EVENT_BATCH_ID = "event_batch_id"
        private const val KEY_RECOVERY_SOURCE = "recovery_source"
        private const val KEY_RECOVERY_PLAN = "recovery_plan"
        private const val KEY_TRIGGER = "trigger"
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<InsightCollectionWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.UPDATE, request)
            WorkManager.getInstance(context).enqueueUniqueWork(
                "${UNIQUE}_catch_up", androidx.work.ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<InsightCollectionWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build(),
            )
        }
        private fun scheduleNext(context: Context, config: InsightConfigEntity) {
            val intervalMs = config.intervalHours.coerceIn(1, 168) * 60L * 60L * 1000L
            val delayMs = (config.lastCollectedAt + intervalMs - System.currentTimeMillis()).coerceAtLeast(0L)
            val request = OneTimeWorkRequestBuilder<InsightCollectionWorker>().setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(context).enqueueUniqueWork("insight_next", androidx.work.ExistingWorkPolicy.REPLACE, request)
        }
        fun reschedule(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork("insight_next")
            WorkManager.getInstance(context).enqueueUniqueWork(
                "${UNIQUE}_catch_up", androidx.work.ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<InsightCollectionWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build(),
            )
        }
        fun collectNow(context: Context, assistantId: String) {
            val request = OneTimeWorkRequestBuilder<InsightCollectionWorker>()
                .setInputData(androidx.work.workDataOf(KEY_ASSISTANT_ID to assistantId, KEY_TRIGGER to "手动")).build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "${UNIQUE}_manual_$assistantId", androidx.work.ExistingWorkPolicy.REPLACE, request,
            )
        }
        private fun retryableSources(sources: String): List<String> =
            sources.split(',', '，', '\n').map(String::trim).filter { it == "arxiv" || it == "github" }.distinct()

        private fun enqueueSourceRetry(
            context: Context,
            assistantId: String,
            source: String,
            plan: InsightDirectionPlan,
            retryAt: Long,
        ) {
            // A newly returned deadline can enqueue another run without replacing the currently running worker.
            val encodedPlan = plan.encode().takeIf { it.toByteArray().size <= 4_096 }
            val request = OneTimeWorkRequestBuilder<InsightCollectionWorker>()
                .setInputData(androidx.work.workDataOf(
                    KEY_ASSISTANT_ID to assistantId,
                    KEY_RECOVERY_SOURCE to source,
                    KEY_RECOVERY_PLAN to encodedPlan,
                    KEY_TRIGGER to "限流后补采",
                ))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay((retryAt - System.currentTimeMillis()).coerceAtLeast(0L), TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "${UNIQUE}_recovery_${assistantId}_${source}_$retryAt", androidx.work.ExistingWorkPolicy.KEEP, request,
            )
        }

        private fun enqueueEventRetry(context: Context, assistantId: String, batchId: String) {
            val request = OneTimeWorkRequestBuilder<InsightCollectionWorker>()
                .setInputData(androidx.work.workDataOf(
                    KEY_ASSISTANT_ID to assistantId, KEY_EVENT_ONLY to true, KEY_EVENT_BATCH_ID to batchId,
                ))
                .setInitialDelay(5, TimeUnit.MINUTES)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("${UNIQUE}_event_${assistantId}_$batchId", androidx.work.ExistingWorkPolicy.KEEP, request)
        }
    }
}
