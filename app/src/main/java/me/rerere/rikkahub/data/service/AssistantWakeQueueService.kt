package me.rerere.rikkahub.data.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import me.rerere.rikkahub.CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.ai.desire.AutonomousWakeScheduler
import me.rerere.rikkahub.data.datastore.SettingsStore
import org.koin.android.ext.android.inject
import java.util.concurrent.atomic.AtomicBoolean

class AssistantWakeQueueService : Service() {
    private val autonomousScheduler: AutonomousWakeScheduler by inject()
    private val settingsStore: SettingsStore by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val draining = AtomicBoolean(false)
    @Volatile private var latestStartId = 0

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        startForeground(
            20005,
            NotificationCompat.Builder(this, CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID)
                .setContentTitle("正在处理 AI 唤醒…")
                .setSmallIcon(R.drawable.small_icon)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .build(),
        )
        if (draining.compareAndSet(false, true)) drain()
        return START_REDELIVER_INTENT
    }

    private fun drain() = scope.launch {
        try {
            while (true) {
                val claimed = AssistantWakeQueue.claimBatch(this@AssistantWakeQueueService)
                if (claimed.isEmpty()) break
                val active = claimed.filter { request -> isStillActive(request) }
                val staleIds = claimed.map { it.id }.toSet() - active.map { it.id }.toSet()
                if (staleIds.isNotEmpty()) {
                    AssistantWakeQueue.complete(this@AssistantWakeQueueService, staleIds)
                    val staleAssistantIds = claimed.filter { it.id in staleIds }
                        .map { it.assistantId }
                        .filter { it.isNotBlank() }
                        .distinct()
                    staleAssistantIds.forEach { assistantId ->
                        if (active.none { it.assistantId == assistantId }) {
                            runCatching { autonomousScheduler.restorePendingPlan(assistantId) }
                                .onFailure { android.util.Log.w("AssistantWakeQueueService", "Failed to restore pending plan for $assistantId", it) }
                        }
                    }
                }
                if (active.isEmpty()) {
                    AssistantWakeQueue.complete(this@AssistantWakeQueueService, claimed.map { it.id })
                    continue
                }
                // Generation ownership must belong to this batch, not the long-lived drain coroutine.
                val result = scope.async {
                    WorkflowWakeExecutor.executeWakeDetailed(
                        context = this@AssistantWakeQueueService,
                        assistantId = active.first().assistantId,
                        workflowName = "合并后台唤醒",
                        prompt = AssistantWakeQueue.buildCombinedPrompt(active),
                        actionOutput = null,
                        allowAllToolsAndPlugins = active.any { it.allowAllToolsAndPlugins },
                        waitForExistingGeneration = false,
                        requireSpecifiedAssistant = true,
                        systemNotifications = active.mapNotNull { it.toAiSaySystemNotification() },
                    )
                }.await()
                if (result.isFailure) {
                    AssistantWakeQueue.defer(this@AssistantWakeQueueService, claimed.map { it.id })
                    AssistantWakeQueueRecoveryWorker.schedule(this@AssistantWakeQueueService)
                    claimed.map { it.assistantId }.filter { it.isNotBlank() }.distinct().forEach { assistantId ->
                        runCatching { autonomousScheduler.restorePendingPlan(assistantId) }
                            .onFailure { android.util.Log.w("AssistantWakeQueueService", "Failed to restore pending plan after failure", it) }
                    }
                    break
                }
                val report = result.getOrThrow()
                val hasActionSources = claimed.any { it.source in setOf("aisay", "workflow", "plugin") }
                if (!hasActionSources && !report.delivered && report.replyText.isBlank()) {
                    AssistantWakeQueue.deferFor(this@AssistantWakeQueueService, claimed.map { it.id }, 15 * 60_000L)
                    AssistantWakeQueueRecoveryWorker.schedule(this@AssistantWakeQueueService)
                    claimed.map { it.assistantId }.filter { it.isNotBlank() }.distinct().forEach { assistantId ->
                        runCatching { autonomousScheduler.restorePendingPlan(assistantId) }
                            .onFailure { android.util.Log.w("AssistantWakeQueueService", "Failed to restore pending plan after empty report", it) }
                    }
                    break
                }
                AssistantWakeQueue.complete(this@AssistantWakeQueueService, claimed.map { it.id })
                active.map { it.assistantId }.filter { it.isNotBlank() }.distinct().forEach { assistantId ->
                    runCatching {
                        autonomousScheduler.onWakeQueueFinished(assistantId)
                    }
                        .onFailure { android.util.Log.w("AssistantWakeQueueService", "Failed to reschedule autonomous wake", it) }
                }
            }
        } finally {
            draining.set(false)
            if (AssistantWakeQueue.hasPending(this@AssistantWakeQueueService)) {
                AssistantWakeQueueRecoveryWorker.schedule(this@AssistantWakeQueueService)
            }
            stopSelfResult(latestStartId)
        }
    }

    private suspend fun isStillActive(request: AssistantWakeRequest): Boolean {
        return request.source != "desire" && (request.assistantId.isBlank() || settingsStore.settingsFlow.value.assistants
            .any { it.id.toString() == request.assistantId })
    }

    override fun onDestroy() {
        if (AssistantWakeQueue.hasPending(this)) AssistantWakeQueueRecoveryWorker.schedule(this)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun start(context: Context) {
            context.startForegroundService(Intent(context, AssistantWakeQueueService::class.java))
        }
    }
}
