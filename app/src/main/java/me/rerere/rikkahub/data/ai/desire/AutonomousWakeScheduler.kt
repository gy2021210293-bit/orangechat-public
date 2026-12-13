package me.rerere.rikkahub.data.ai.desire

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import androidx.work.await
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import me.rerere.rikkahub.data.ai.desire.db.AutonomousWakePlanEntity
import me.rerere.rikkahub.data.ai.desire.db.wakeFinishUsesProposedTarget
import me.rerere.rikkahub.data.ai.desire.db.effectiveAutonomousSource
import android.content.SharedPreferences
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.service.WorkflowWakeExecutor
import me.rerere.rikkahub.workflow.model.TriggerSpec
import me.rerere.rikkahub.workflow.repository.WorkflowRepository
import me.rerere.rikkahub.workflow.trigger.TimeCronTriggerFamily
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class AutonomousWakeScheduler(
    private val context: Context,
    private val settingsStore: SettingsStore? = null,
    private val desireRepository: DesireRepository,
    private val workflowRepository: WorkflowRepository? = null,
    private val alarmScheduler: ((assistantId: String, triggerAtMs: Long, planVersion: Long) -> Boolean)? = null,
    private val alarmCanceller: ((assistantId: String) -> Unit)? = null,
    private val workEnqueuer: (suspend (workName: String, policy: ExistingWorkPolicy, dueAt: Long, planVersion: Long) -> Result<Unit>)? = null,
    private val workCanceller: ((workName: String) -> Unit)? = null,
    private val sharedPreferences: SharedPreferences? = null,
    private val assistantsProvider: (suspend () -> List<Assistant>)? = null,
    private val workflowEnabledProvider: (suspend () -> List<WorkflowRepository.Loaded>)? = null,
) {
    companion object {
        private const val TAG = "AutonomousWakeScheduler"
        private const val PREFS_NAME = "autonomous_wake_prefs"
        private const val KEY_SCHEDULED_AT_PREFIX = "scheduled_at_"
        private const val KEY_VERSION_PREFIX = "plan_version_"
        private const val RETRY_DELAY_MS = 15 * 60 * 1000L
    }

    private val wakeExecutionLocks = ConcurrentHashMap<String, Mutex>()
    private val planLocks = ConcurrentHashMap<String, Mutex>()
    private val toolLocks = ConcurrentHashMap<String, Mutex>()
    private val prefs by lazy { sharedPreferences ?: context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    private suspend fun getAssistants(): List<Assistant> {
        return assistantsProvider?.invoke() ?: settingsStore?.settingsFlowRaw?.first()?.assistants.orEmpty()
    }

    private suspend fun getAssistant(assistantId: String): Assistant? {
        return getAssistants().firstOrNull { it.id.toString() == assistantId }
    }
    private val diagnosticsLock = Any()
    private val recoveryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private sealed interface ClaimResult {
        data class Proceed(val plan: AutonomousWakePlanEntity) : ClaimResult
        data object Discard : ClaimResult
        data object Disabled : ClaimResult
    }

    init {
        // USER_PRESENT comes from SystemUI; receive it while the application process is alive.
        // A new process also recovers persisted plans through rescheduleAll() at startup.
        if (alarmScheduler == null && workEnqueuer == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action != Intent.ACTION_USER_PRESENT) return
                    recoveryScope.launch {
                        runCatching { rescheduleAll() }.onFailure {
                            Log.e(TAG, "Unlock recovery failed", it)
                        }
                    }
                }
            }
            runCatching {
                ContextCompat.registerReceiver(
                    context.applicationContext, receiver, IntentFilter(Intent.ACTION_USER_PRESENT),
                    ContextCompat.RECEIVER_EXPORTED,
                )
            }.onFailure { Log.e(TAG, "Unlock recovery receiver registration failed", it) }
        }
    }

    fun recordDiagnostic(assistantId: String, message: String, error: Throwable? = null) {
        val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        val line = "$time $message" + (error?.let { "：${it.javaClass.simpleName}: ${it.message}" } ?: "")
        synchronized(diagnosticsLock) {
            val key = "diagnostics_$assistantId"
            val lines = (prefs.getString(key, "").orEmpty().lines().filter { it.isNotBlank() } + line).takeLast(30)
            prefs.edit().putString(key, lines.joinToString("\n")).apply()
        }
        me.rerere.rikkahub.data.service.SchedulerDiagnostics.log("AutonomousWake", message, error)
    }

    fun getDiagnostics(assistantId: String): String = prefs.getString("diagnostics_$assistantId", "").orEmpty()

    /** Persist a call receipt before execution, so a retried call never shifts its time. */
    suspend fun executeWakeToolOnce(assistantId: String, callId: String, action: suspend () -> String): String {
        require(callId.isNotBlank()) { "缺少工具调用 ID" }
        return toolLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
            val key = "wake_tool_${assistantId}_$callId"
            val stored = prefs.getString(key, null)
            if (stored != null) return@withLock stored
            check(prefs.edit().putString(key, """{"success":false,"status":"result_uncertain","reason":"操作结果尚未确认，请先核实当前状态"}""").commit()) { "无法保存工具调用记录" }
            val result = action()
            check(prefs.edit().putString(key, result).commit()) { "状态已处理，但无法保存工具结果" }
            result
        }
    }

    suspend fun deferForUserMessage(
        assistantId: String,
        quietMinutes: Int = 15,
    ): AutonomousWakePlanEntity? = planLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
        val now = System.currentTimeMillis()
        val quietUntil = now + quietMinutes * 60_000L
        val previousPlan = desireRepository.getWakePlan(assistantId)
        val plan = desireRepository.deferWakePlanForUserMessage(
            assistantId = assistantId,
            notBeforeAt = quietUntil,
            nowMs = now,
        ) ?: return@withLock null

        if (previousPlan != null && plan.version == previousPlan.version && plan.scheduledAt == previousPlan.scheduledAt) {
            recordDiagnostic(assistantId, "用户消息在避让窗（${quietMinutes}分钟）外，保留原唤醒计划时间=${plan.scheduledAt}")
            return@withLock plan
        }

        val activeVersion = plan.runningVersion
        if (activeVersion == null) {
            cancelWorkManagerLocked(baseWorkName(assistantId))
            previousPlan?.let { cancelWorkManagerLocked(versionedWorkName(assistantId, it.version)) }
        } else {
            previousPlan?.takeIf { it.version != activeVersion }?.let {
                cancelWorkManagerLocked(versionedWorkName(assistantId, it.version))
            }
        }
        val workName = if (activeVersion != null) versionedWorkName(assistantId, plan.version) else baseWorkName(assistantId)
        schedulePlanLocked(plan, ExistingWorkPolicy.REPLACE, workName)
        recordDiagnostic(assistantId, "用户消息仅避让${quietMinutes}分钟，保留原唤醒候选时间=${plan.autonomousCandidateAt}")
        plan
    }

    suspend fun schedule(
        assistantId: String,
        delayMs: Long? = null,
        enabledOverride: Boolean? = null,
        intervalHoursOverride: Int? = null,
        intervalMinutesOverride: Int? = null,
        autonomousCandidateAt: Long? = null,
        notBeforeAt: Long? = null,
        reason: String? = null,
        sourceOverride: String? = null,
        preserveExistingPlan: Boolean = false,
    ): AutonomousWakePlanEntity? = planLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
        scheduleLocked(
            assistantId = assistantId,
            delayMs = delayMs,
            enabledOverride = enabledOverride,
            intervalHoursOverride = intervalHoursOverride,
            intervalMinutesOverride = intervalMinutesOverride,
            autonomousCandidateAt = autonomousCandidateAt,
            notBeforeAt = notBeforeAt,
            reason = reason,
            sourceOverride = sourceOverride,
            preserveExistingPlan = preserveExistingPlan,
        )
    }

    private suspend fun scheduleLocked(
        assistantId: String,
        delayMs: Long? = null,
        enabledOverride: Boolean? = null,
        intervalHoursOverride: Int? = null,
        intervalMinutesOverride: Int? = null,
        autonomousCandidateAt: Long? = null,
        notBeforeAt: Long? = null,
        reason: String? = null,
        sourceOverride: String? = null,
        preserveExistingPlan: Boolean = false,
    ): AutonomousWakePlanEntity? {
        val assistant = getAssistant(assistantId)
        if (assistant == null || !(enabledOverride ?: assistant.autonomousWakeEnabled)) {
            cancelLocked(assistantId)
            return null
        }
        val now = System.currentTimeMillis()
        val previousPlan = desireRepository.getWakePlan(assistantId)
        if (previousPlan != null && previousPlan.status == "scheduled" && previousPlan.scheduledAt > now) {
            if (delayMs == 0L || sourceOverride == "retry") {
                recordDiagnostic(assistantId, "已有未来有效计划v${previousPlan.version}，恢复操作停止覆盖")
                return previousPlan
            }
        }
        val preserved = previousPlan?.takeIf { preserveExistingPlan && it.status != "cancelled" }
        if (preserved != null && (preserved.status == "running" ||
                (preserved.runningVersion != null && preserved.source == "user_defer"))) {
            return preserved
        }
        val intervalMinutes = intervalMinutesOverride
            ?: assistant.autonomousWakeIntervalMinutes
            ?: assistant.autonomousWakeIntervalHours.coerceIn(1, 24) * 60
        val delay = delayMs ?: intervalMinutes.coerceIn(30, 720) * 60_000L
        val proposedAutoAt = preserved?.autonomousCandidateAt ?: autonomousCandidateAt ?: now + delay
        val autoAt = deferFromWorkflowWakeWindow(assistantId, proposedAutoAt, now)
        val planReason = (preserved?.reason ?: reason ?: when {
            delayMs == 0L -> "用户开启自主唤醒，立即执行"
            delayMs != null -> "失败或恢复后的重试等待${delay / 60_000}分钟"
            else -> "用户默认间隔${intervalMinutes}分钟"
        }) + if (autoAt != proposedAutoAt) "；避开工作流唤醒前后15分钟" else ""
        val source = sourceOverride ?: preserved?.effectiveAutonomousSource ?: when {
            delayMs == 0L -> "enabled"
            delayMs != null -> "retry"
            else -> "default"
        }
        val activeVersion = previousPlan?.runningVersion
            ?: previousPlan?.takeIf { it.status == "running" }?.version

        // 先持久化到数据库！数据库成功后才撤销旧任务并注册新任务，防止写入失败时调度被提前撤除
        val plan = desireRepository.replaceWakePlan(
            assistantId = assistantId,
            autonomousAt = autoAt,
            source = source,
            reason = planReason + if ((previousPlan?.userNotBeforeAt ?: now) > now) "；用户消息避让中" else "",
            nowMs = now,
            notBeforeAt = maxOf(notBeforeAt ?: now, previousPlan?.userNotBeforeAt ?: now),
            itemNotBeforeAt = workflowItemFloor(assistantId, autoAt, now),
            requestedAutonomousAt = preserved?.requestedAutonomousAt ?: proposedAutoAt.takeIf { sourceOverride == "ai_schedule" },
        )
        recordDiagnostic(assistantId, "计划v${plan.version}已保存，目标时间=${plan.scheduledAt}，来源=${plan.source}")

        if (activeVersion == null) {
            cancelWorkManagerLocked(baseWorkName(assistantId))
            previousPlan?.let { cancelWorkManagerLocked(versionedWorkName(assistantId, it.version)) }
        } else {
            previousPlan?.takeIf { it.version != activeVersion }?.let {
                cancelWorkManagerLocked(versionedWorkName(assistantId, it.version))
            }
        }
        val workName = if (activeVersion != null) versionedWorkName(assistantId, plan.version) else baseWorkName(assistantId)
        schedulePlanLocked(plan, ExistingWorkPolicy.REPLACE, workName)
        return plan
    }

    suspend fun onWakeQueueFinished(assistantId: String, quietMinutes: Int = 15) {
        val now = System.currentTimeMillis()
        planLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
            val assistant = getAssistant(assistantId)
            // 情况 4：功能关闭，不创建计划
            if (assistant == null || !assistant.autonomousWakeEnabled) return@withLock

            val plan = desireRepository.getWakePlan(assistantId)
            val quietFloor = now + quietMinutes * 60_000L

            when {
                // 情况 2：自主唤醒正在运行
                plan != null && (plan.status == "running" || plan.runningVersion != null) -> {
                    // 若已有后续计划（主聊在运行中生成了新计划），保留它并仅更新避让下限
                    if (plan.runningVersion != null && plan.version != plan.runningVersion && plan.status == "scheduled") {
                        val effectiveFloor = maxOf(quietFloor, plan.userNotBeforeAt ?: now)
                        if (plan.scheduledAt < effectiveFloor) {
                            val autoAt = deferFromWorkflowWakeWindow(assistantId, plan.autonomousCandidateAt, now)
                            val updated = desireRepository.replaceWakePlan(
                                assistantId = assistantId,
                                autonomousAt = autoAt,
                                source = plan.effectiveAutonomousSource,
                                reason = plan.reason + "；工作流唤醒结束后避让${quietMinutes}分钟",
                                nowMs = now,
                                notBeforeAt = effectiveFloor,
                                itemNotBeforeAt = workflowItemFloor(assistantId, autoAt, now),
                                requestedAutonomousAt = plan.requestedAutonomousAt,
                            )
                            val workName = versionedWorkName(assistantId, updated.version)
                            schedulePlanLocked(updated, ExistingWorkPolicy.REPLACE, workName)
                            recordDiagnostic(assistantId, "队列结束：更新运行期后续计划排期至=${updated.scheduledAt}")
                        }
                    } else {
                        // 尚无后续计划则由正常收尾安排，此处不抢先创建计划
                        recordDiagnostic(assistantId, "工作流队列结束时自主唤醒正在运行，保留当前运行归属由正常收尾安排")
                    }
                }
                // 情况 1：有有效自主计划
                plan != null && plan.status == "scheduled" -> {
                    // 保留其目标和原因，只重新计算事项与避让
                    val autoAt = deferFromWorkflowWakeWindow(assistantId, plan.autonomousCandidateAt, now)
                    val effectiveFloor = maxOf(quietFloor, plan.userNotBeforeAt ?: now)
                    val newPlan = desireRepository.replaceWakePlan(
                        assistantId = assistantId,
                        autonomousAt = autoAt,
                        source = plan.effectiveAutonomousSource,
                        reason = plan.reason + "；工作流唤醒结束后避让${quietMinutes}分钟",
                        nowMs = now,
                        notBeforeAt = effectiveFloor,
                        itemNotBeforeAt = workflowItemFloor(assistantId, autoAt, now),
                        requestedAutonomousAt = plan.requestedAutonomousAt,
                    )
                    schedulePlanLocked(newPlan, ExistingWorkPolicy.REPLACE, baseWorkName(assistantId))
                    recordDiagnostic(assistantId, "队列结束：保留原目标=${newPlan.autonomousCandidateAt}，重算排期至=${newPlan.scheduledAt}")
                }
                // 情况 3：没有有效计划但功能开启：按现有恢复规则建立常态计划
                else -> {
                    scheduleLocked(
                        assistantId = assistantId,
                        notBeforeAt = quietFloor,
                        reason = "工作流唤醒结束后建立常态计划并避让${quietMinutes}分钟",
                    )
                }
            }
        }
    }

    private suspend fun deferFromWorkflowWakeWindow(assistantId: String, candidateAt: Long, nowMs: Long): Long {
        val windowMs = 15 * 60 * 1000L
        val loadedWorkflows = workflowEnabledProvider?.invoke() ?: workflowRepository?.listEnabled().orEmpty()
        val relevant = loadedWorkflows.mapNotNull { loaded ->
            val definition = loaded.definition
            val trigger = definition.trigger as? TriggerSpec.TimeCron ?: return@mapNotNull null
            if (definition.aiWake == null ||
                (definition.authoringAssistantId != null && definition.authoringAssistantId != assistantId)
            ) return@mapNotNull null
            val zone = trigger.timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
            trigger to zone
        }
        var adjustedAt = maxOf(candidateAt, nowMs)
        for ((trigger, zone) in relevant) {
            var cursor = adjustedAt - windowMs - 1L
            for (iteration in 0 until 2_000) {
                val fireAt = TimeCronTriggerFamily.computeNextFireMs(trigger, zone, cursor)
                if (fireAt > adjustedAt + windowMs) break
                if (adjustedAt in (fireAt - windowMs)..(fireAt + windowMs)) {
                    adjustedAt = fireAt + windowMs
                }
                cursor = fireAt + 1L
            }
        }
        return adjustedAt
    }

    private suspend fun workflowItemFloor(assistantId: String, autonomousAt: Long, nowMs: Long): Long {
        val itemAt = desireRepository.listAutonomousItems(assistantId).mapNotNull { item ->
            item.resumeAt?.let {
                runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull()
            }
        }.minOrNull() ?: return nowMs
        if (itemAt >= autonomousAt) return nowMs
        val itemCandidate = maxOf(itemAt, nowMs)
        val deferredItemAt = deferFromWorkflowWakeWindow(assistantId, itemCandidate, nowMs)
        return if (deferredItemAt > itemCandidate) deferredItemAt else nowMs
    }

    private suspend fun schedulePlanLocked(
        plan: AutonomousWakePlanEntity,
        policy: ExistingWorkPolicy,
        workName: String = baseWorkName(plan.assistantId),
    ) {
        val assistantId = plan.assistantId
        val dueAt = plan.scheduledAt
        val version = plan.version

        val current = desireRepository.getWakePlan(assistantId)
        if (current != null && (current.version != plan.version || current.status != "scheduled")) {
            recordDiagnostic(assistantId, "计划v${plan.version}非最新有效调度(当前v${current.version}, 状态=${current.status})，停止系统注册")
            return
        }
        val assistant = getAssistant(assistantId)
        if (assistant == null || !assistant.autonomousWakeEnabled) {
            recordDiagnostic(assistantId, "助手功能已关闭，停止系统注册v${plan.version}")
            return
        }

        // 1. Alarm 注册
        var alarmSuccess = false
        var alarmError: Throwable? = null
        try {
            alarmSuccess = scheduleAlarmLocked(assistantId, dueAt, version)
        } catch (t: Throwable) {
            alarmError = t
        }

        // 2. WorkManager 注册并观察 Operation 异步持久化结果
        var workSuccess = false
        var workError: Throwable? = null
        try {
            if (workEnqueuer != null) {
                val res = workEnqueuer.invoke(workName, policy, dueAt, version)
                workSuccess = res.isSuccess
                workError = res.exceptionOrNull()
            } else {
                val request = OneTimeWorkRequestBuilder<AutonomousWakeWorker>()
                    .setInitialDelay((dueAt - System.currentTimeMillis()).coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf(
                        "assistant_id" to assistantId,
                        "scheduled_at" to dueAt,
                        "plan_version" to version,
                    ))
                    .build()
                val operation = WorkManager.getInstance(context).enqueueUniqueWork(workName, policy, request)
                runCatching {
                    withTimeout(5_000L) {
                        operation.await()
                    }
                }.onSuccess {
                    workSuccess = true
                }.onFailure { t ->
                    workError = t
                }
            }
        } catch (t: Throwable) {
            workError = t
        }

        // 3. 诊断记录与双通道容错保护
        when {
            alarmSuccess && workSuccess -> {
                Log.d(TAG, "Scheduled autonomous wake for $assistantId at $dueAt version=$version")
            }
            alarmSuccess && !workSuccess -> {
                recordDiagnostic(assistantId, "Alarm注册成功，但WorkManager未确认可用(v$version): ${workError?.message}")
            }
            !alarmSuccess && workSuccess -> {
                recordDiagnostic(assistantId, "WorkManager注册成功，但Alarm注册未确认可用(v$version): ${alarmError?.message}")
            }
            else -> {
                val failureReason = "双通道注册均未确认可用：Alarm=${alarmError?.message.orEmpty()}；WorkManager=${workError?.message.orEmpty()}"
                recordDiagnostic(assistantId, failureReason)
                // 安排带退避的恢复检查重试，必须针对当前新版本进行
                recoveryScope.launch {
                    delay(RETRY_DELAY_MS)
                    planLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
                        val current = desireRepository.getWakePlan(assistantId)
                        if (current != null && current.version == version && current.status == "scheduled") {
                            recordDiagnostic(assistantId, "双通道均不可用后触发恢复重试v$version")
                            schedulePlanLocked(current, ExistingWorkPolicy.REPLACE, workName)
                        }
                    }
                }
            }
        }
    }

    private fun baseWorkName(assistantId: String) = "autonomous_wake_$assistantId"

    private fun versionedWorkName(assistantId: String, version: Long) = "autonomous_wake_${assistantId}_v$version"

    private suspend fun finishAndScheduleLocked(
        assistantId: String,
        expectedVersion: Long,
        proposedAt: Long,
        source: String,
        reason: String,
        retryAt: Long?,
        now: Long,
        triggerSource: String,
    ): AutonomousWakePlanEntity? {
        val current = desireRepository.getWakePlan(assistantId) ?: return null
        val ownsRunningPlan = current.runningVersion == expectedVersion ||
            (current.runningVersion == null && current.version == expectedVersion && current.status == "running")
        if (!ownsRunningPlan) {
            recordDiagnostic(assistantId, "忽略失效的收尾请求：当前计划归属v${current.runningVersion ?: current.version}，期望v$expectedVersion")
            return null
        }
        val effectiveTarget = if (wakeFinishUsesProposedTarget(current, expectedVersion)) {
            retryAt ?: proposedAt
        } else {
            current.autonomousCandidateAt
        }
        val autoSource = if (wakeFinishUsesProposedTarget(current, expectedVersion)) source else current.effectiveAutonomousSource
        val plan = desireRepository.finishWakePlan(
            assistantId = assistantId,
            expectedVersion = expectedVersion,
            proposedAutonomousAt = proposedAt,
            source = source,
            reason = reason,
            retryAt = retryAt,
            nowMs = now,
            notBeforeAt = workflowItemFloor(assistantId, effectiveTarget, now),
            autonomousSource = autoSource,
        ) ?: return null
        val workName = if (triggerSource == "worker") versionedWorkName(assistantId, plan.version) else baseWorkName(assistantId)
        schedulePlanLocked(plan, ExistingWorkPolicy.REPLACE, workName)
        return plan
    }

    private fun scheduleAlarmLocked(assistantId: String, triggerAtMs: Long, planVersion: Long): Boolean {
        val customScheduler = alarmScheduler
        if (customScheduler != null) {
            val success = runCatching { customScheduler.invoke(assistantId, triggerAtMs, planVersion) }.getOrDefault(false)
            if (success) {
                prefs.edit()
                    .putLong(KEY_SCHEDULED_AT_PREFIX + assistantId, triggerAtMs)
                    .putLong(KEY_VERSION_PREFIX + assistantId, planVersion)
                    .apply()
            }
            return success
        }
        return try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
            val intent = Intent(context, AutonomousWakeAlarmReceiver::class.java).apply {
                action = AutonomousWakeAlarmReceiver.ACTION_AUTONOMOUS_WAKE
                putExtra(AutonomousWakeAlarmReceiver.EXTRA_ASSISTANT_ID, assistantId)
                putExtra(AutonomousWakeAlarmReceiver.EXTRA_SCHEDULED_AT, triggerAtMs)
                putExtra(AutonomousWakeAlarmReceiver.EXTRA_PLAN_VERSION, planVersion)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                ("autonomous_wake_$assistantId").hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            }
            prefs.edit()
                .putLong(KEY_SCHEDULED_AT_PREFIX + assistantId, triggerAtMs)
                .putLong(KEY_VERSION_PREFIX + assistantId, planVersion)
                .apply()
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to schedule alarm for $assistantId v$planVersion", t)
            false
        }
    }

    suspend fun cancel(assistantId: String, expectedVersion: Long? = null) {
        planLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
            cancelLocked(assistantId, expectedVersion)
        }
    }

    private suspend fun cancelLocked(assistantId: String, expectedVersion: Long? = null) {
        val assistant = getAssistant(assistantId)
        if (assistant?.autonomousWakeEnabled == true && expectedVersion == null) {
            recordDiagnostic(assistantId, "助手当前处于开启状态，忽略旧的无版本取消请求")
            return
        }
        val plan = desireRepository.getWakePlan(assistantId)
        if (expectedVersion != null && plan != null && plan.version != expectedVersion) {
            recordDiagnostic(assistantId, "取消请求版本v${expectedVersion}已落后于当前v${plan.version}，停止取消")
            return
        }
        val activeVersion = plan?.runningVersion ?: plan?.takeIf { it.status == "running" }?.version
        cancelAlarmLocked(assistantId, expectedVersion ?: plan?.version)
        if (activeVersion == null) {
            cancelWorkManagerLocked(baseWorkName(assistantId))
            plan?.let { cancelWorkManagerLocked(versionedWorkName(assistantId, it.version)) }
        } else {
            plan?.takeIf { it.version != activeVersion }?.let {
                cancelWorkManagerLocked(versionedWorkName(assistantId, it.version))
            }
        }
        desireRepository.cancelWakePlan(assistantId)
        prefs.edit()
            .remove(KEY_SCHEDULED_AT_PREFIX + assistantId)
            .remove(KEY_VERSION_PREFIX + assistantId)
            .apply()
        Log.d(TAG, "Cancelled autonomous wake for $assistantId")
    }

    private fun cancelAlarmLocked(assistantId: String, expectedVersion: Long? = null) {
        val registeredVersion = prefs.getLong(KEY_VERSION_PREFIX + assistantId, -1L)
        if (expectedVersion != null && registeredVersion > expectedVersion) {
            Log.d(TAG, "Alarm v$registeredVersion is newer than v$expectedVersion, keeping alarm")
            return
        }
        if (alarmCanceller != null) {
            alarmCanceller.invoke(assistantId)
            return
        }
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, AutonomousWakeAlarmReceiver::class.java).apply {
                action = AutonomousWakeAlarmReceiver.ACTION_AUTONOMOUS_WAKE
                putExtra(AutonomousWakeAlarmReceiver.EXTRA_ASSISTANT_ID, assistantId)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                ("autonomous_wake_$assistantId").hashCode(),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to cancel alarm for $assistantId", t)
        }
    }

    private fun cancelWorkManagerLocked(workName: String) {
        if (workCanceller != null) {
            workCanceller.invoke(workName)
        } else {
            WorkManager.getInstance(context).cancelUniqueWork(workName)
        }
    }

    suspend fun executeWake(
        assistantId: String,
        scheduledAt: Long,
        planVersion: Long,
        triggerSource: String,
    ): Boolean {
        recordDiagnostic(assistantId, "执行入口已到达（$triggerSource），回调版本=$planVersion")
        val execMutex = wakeExecutionLocks.computeIfAbsent(assistantId) { Mutex() }
        if (!execMutex.tryLock()) {
            recordDiagnostic(assistantId, "同一助手已有唤醒运行，保留当前计划等待运行结束重排")
            return true
        }
        try {
            // 校验、避让、领取与通道清理全在短时锁内完成
            val claimResult = planLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
                val plan = desireRepository.getWakePlan(assistantId)
                if (plan == null || plan.version != planVersion || plan.status != "scheduled" || plan.scheduledAt != scheduledAt) {
                    recordDiagnostic(assistantId, "忽略过期或重复回调：当前计划=${plan?.version}/${plan?.status}/${plan?.scheduledAt}")
                    return@withLock ClaimResult.Discard
                }
                if (me.rerere.rikkahub.data.service.AssistantWakeQueue.hasPendingForAssistant(context, assistantId)) {
                    recordDiagnostic(assistantId, "工作流或插件唤醒正在排队，保留自主计划等待队列结束")
                    me.rerere.rikkahub.data.service.AssistantWakeQueueService.start(context)
                    return@withLock ClaimResult.Discard
                }
                val checkAt = System.currentTimeMillis()
                val workflowDeferredUntil = deferFromWorkflowWakeWindow(assistantId, checkAt, checkAt)
                if (workflowDeferredUntil > checkAt) {
                    val current = desireRepository.getWakePlan(assistantId)
                    if (current == null || current.version != planVersion || current.status != "scheduled") {
                        recordDiagnostic(assistantId, "旧唤醒入口版本v${planVersion}已被新计划覆盖(当前v${current?.version})，停止避让覆盖")
                        return@withLock ClaimResult.Discard
                    }
                    val deferredPlan = desireRepository.replaceWakePlan(
                        assistantId = assistantId,
                        autonomousAt = plan.autonomousCandidateAt,
                        source = plan.effectiveAutonomousSource,
                        reason = "工作流唤醒前后15分钟避让；${plan.reason}",
                        nowMs = checkAt,
                        notBeforeAt = workflowDeferredUntil,
                        itemNotBeforeAt = workflowItemFloor(assistantId, plan.autonomousCandidateAt, checkAt),
                        requestedAutonomousAt = plan.requestedAutonomousAt,
                    )
                    recordDiagnostic(assistantId, "执行前发现定时工作流避让窗，推迟至${deferredPlan.scheduledAt}")
                    schedulePlanLocked(deferredPlan, ExistingWorkPolicy.REPLACE, versionedWorkName(assistantId, deferredPlan.version))
                    return@withLock ClaimResult.Discard
                }
                if (!desireRepository.claimWakePlan(assistantId, planVersion, System.currentTimeMillis())) {
                    recordDiagnostic(assistantId, "计划未领取：已被另一通道领取或尚未到期")
                    return@withLock ClaimResult.Discard
                }
                // 成功领取后仅清理属于该版本的另一任务通道，不撤销共享或更高版本的调度
                if (triggerSource == "alarm") {
                    cancelWorkManagerLocked(versionedWorkName(assistantId, planVersion))
                } else {
                    cancelAlarmLocked(assistantId, planVersion)
                }
                val assistant = getAssistant(assistantId)
                if (assistant == null || !assistant.autonomousWakeEnabled) {
                    desireRepository.finishWakePlan(
                        assistantId, planVersion, plan.autonomousCandidateAt,
                        "cancelled", "自主唤醒已关闭或助手不存在", nowMs = System.currentTimeMillis(),
                        autonomousSource = plan.effectiveAutonomousSource,
                    )
                    cancelLocked(assistantId)
                    return@withLock ClaimResult.Disabled
                }
                recordDiagnostic(assistantId, "计划v${planVersion}已原子领取，原因=${plan.reason}")
                ClaimResult.Proceed(plan)
            }

            val claimedPlan = when (claimResult) {
                is ClaimResult.Proceed -> claimResult.plan
                ClaimResult.Discard -> return true
                ClaimResult.Disabled -> return false
            }

            // 耗时推理：在短时锁外部执行，主聊发消息或工具调整绝不会被长时间阻塞
            val result = WorkflowWakeExecutor.executeAutonomousWake(
                context = context,
                assistantId = assistantId,
                scheduledAt = claimedPlan.scheduledAt,
                planVersion = planVersion,
                wakeReason = "${claimedPlan.source}：${claimedPlan.reason}",
                isRetry = claimedPlan.source == "retry",
            )

            // 推理结束：收尾（在短时锁内执行）
            return finishAfterWake(assistantId, planVersion, result, triggerSource)
        } catch (error: Exception) {
            recordDiagnostic(assistantId, "执行入口异常，安排恢复检查", error)
            handleExecutionFailure(assistantId, planVersion, error, triggerSource)
            return false
        } finally {
            execMutex.unlock()
        }
    }

    private suspend fun finishAfterWake(
        assistantId: String,
        planVersion: Long,
        result: Result<me.rerere.rikkahub.data.ai.desire.WakeDecision>,
        triggerSource: String,
    ): Boolean = planLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
        val stillEnabled = getAssistant(assistantId)?.autonomousWakeEnabled == true
        if (!stillEnabled) {
            val current = desireRepository.getWakePlan(assistantId)
            desireRepository.finishWakePlan(
                assistantId, planVersion, current?.autonomousCandidateAt ?: System.currentTimeMillis(),
                "cancelled", "自主唤醒在本轮运行期间关闭", nowMs = System.currentTimeMillis(),
            )
            cancelLocked(assistantId)
            return@withLock false
        }
        val now = System.currentTimeMillis()
        val nextPlan = if (result.isSuccess) {
            val decision = result.getOrThrow()
            val adjustedAutonomousAt = deferFromWorkflowWakeWindow(assistantId, decision.autonomousCandidateAt, now)
            val adjustedReason = decision.reason + if (adjustedAutonomousAt != decision.autonomousCandidateAt) "；避开工作流唤醒前后15分钟" else ""
            finishAndScheduleLocked(assistantId, planVersion, adjustedAutonomousAt,
                decision.source, adjustedReason, null, now, triggerSource)
        } else {
            val retryAt = now + RETRY_DELAY_MS
            val adjustedRetryAt = deferFromWorkflowWakeWindow(assistantId, retryAt, now)
            val baseReason = "本轮失败，15分钟后重试：${result.exceptionOrNull()?.message.orEmpty()}"
            val adjustedReason = baseReason + if (adjustedRetryAt != retryAt) "；避开工作流唤醒前后15分钟" else ""
            finishAndScheduleLocked(assistantId, planVersion, adjustedRetryAt,
                "retry", adjustedReason, adjustedRetryAt, now, triggerSource)
        }
        if (nextPlan != null) {
            recordDiagnostic(assistantId, "本轮${if (result.isSuccess) "完成" else "失败"}，下一计划v${nextPlan.version}=${nextPlan.scheduledAt}", result.exceptionOrNull())
        }
        result.isSuccess
    }

    suspend fun handleExecutionFailure(
        assistantId: String,
        planVersion: Long,
        error: Throwable,
        triggerSource: String = "alarm",
    ) {
        planLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
            val current = desireRepository.getWakePlan(assistantId) ?: return@withLock
            val ownsRunningPlan = current.runningVersion == planVersion ||
                (current.runningVersion == null && current.version == planVersion && current.status == "running")
            if (!ownsRunningPlan) {
                recordDiagnostic(assistantId, "运行异常但当前计划已由新版本v${current.version}接管，不覆盖新计划", error)
                return@withLock
            }
            val now = System.currentTimeMillis()
            val retryAt = now + RETRY_DELAY_MS
            val adjustedRetryAt = deferFromWorkflowWakeWindow(assistantId, retryAt, now)
            val baseReason = "执行入口异常，15分钟后恢复检查：${error.message.orEmpty()}"
            val adjustedReason = baseReason + if (adjustedRetryAt != retryAt) "；避开工作流唤醒前后15分钟" else ""
            finishAndScheduleLocked(assistantId, planVersion, adjustedRetryAt, "retry", adjustedReason,
                adjustedRetryAt, now, triggerSource)
        }
    }

    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        val assistants = getAssistants()
        for (assistant in assistants) {
            val assistantId = assistant.id.toString()
            planLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
                val currentSettings = getAssistant(assistantId)
                if (currentSettings == null || !currentSettings.autonomousWakeEnabled) {
                    val current = desireRepository.getWakePlan(assistantId)
                    if (current != null && current.status != "cancelled") {
                        if (current.runningVersion != null || current.status == "running") {
                            val runningVersion = current.runningVersion ?: current.version
                            desireRepository.finishWakePlan(
                                assistantId, runningVersion, now, "cancelled", "自主唤醒已关闭", nowMs = now,
                            )
                        }
                        cancelLocked(assistantId)
                    }
                    return@withLock
                }

                val plan = desireRepository.getWakePlan(assistantId)
                when {
                    plan == null || plan.status == "cancelled" -> {
                        val legacyAt = prefs.getLong(KEY_SCHEDULED_AT_PREFIX + assistantId, 0L)
                        if (legacyAt > now) {
                            scheduleLocked(assistantId, autonomousCandidateAt = legacyAt, reason = "恢复旧版本保存的计划")
                        } else if (legacyAt > 0L) {
                            scheduleLocked(assistantId, delayMs = 0L, reason = "恢复旧版本中已过期计划，补执行一轮")
                        } else {
                            scheduleLocked(assistantId, reason = "恢复缺失的自主计划")
                        }
                    }
                    plan.status == "running" || plan.runningVersion != null -> {
                        if (wakeExecutionLocks[assistantId]?.isLocked == true) {
                            recordDiagnostic(assistantId, "当前进程仍在执行自主唤醒，跳过解锁恢复")
                            return@withLock
                        }
                        val runningVersion = plan.runningVersion ?: plan.version
                        val retryAt = now
                        val recovered = desireRepository.finishWakePlan(
                            assistantId, runningVersion, plan.autonomousCandidateAt,
                            "recovery", "恢复被系统中断的计划，补执行一轮",
                            retryAt = retryAt, nowMs = now,
                            autonomousSource = plan.effectiveAutonomousSource,
                        )
                        if (recovered != null) {
                            schedulePlanLocked(recovered, ExistingWorkPolicy.REPLACE)
                        }
                    }
                    plan.scheduledAt <= now -> {
                        scheduleLocked(assistantId, delayMs = 0L, reason = "恢复已过期计划，补执行一轮", preserveExistingPlan = true)
                    }
                    else -> {
                        schedulePlanLocked(plan, ExistingWorkPolicy.REPLACE)
                    }
                }
            }
        }
    }

    suspend fun restorePendingPlan(assistantId: String) {
        val now = System.currentTimeMillis()
        planLocks.computeIfAbsent(assistantId) { Mutex() }.withLock {
            val assistant = getAssistant(assistantId) ?: return@withLock
            if (!assistant.autonomousWakeEnabled) return@withLock
            val plan = desireRepository.getWakePlan(assistantId) ?: return@withLock
            if (plan.status != "scheduled") return@withLock
            if (plan.scheduledAt <= now) {
                scheduleLocked(assistantId, delayMs = 0L, reason = "排队请求失效后补执行到期计划", preserveExistingPlan = true)
            } else {
                schedulePlanLocked(plan, ExistingWorkPolicy.REPLACE)
            }
        }
    }
}
