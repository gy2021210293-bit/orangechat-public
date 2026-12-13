/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.aisay

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import me.rerere.rikkahub.data.datastore.SettingsStore
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val TAG = "AiSayPollReceiver"

class AiSayPollReceiver : BroadcastReceiver(), KoinComponent {

    companion object {
        const val ACTION_AISAY_POLL = "me.rerere.orangechat.AISAY_POLL"
        private const val REQUEST_CODE = 0x4159_5341 // 'AYSA'

        private val scheduleLock = Any()
        val schedulingStatus = kotlinx.coroutines.flow.MutableStateFlow("尚未注册定时检测")

        fun canScheduleExact(context: Context): Boolean {
            val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
            return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        }

        fun schedule(context: Context, intervalMinutes: Int, reset: Boolean = false) = synchronized(scheduleLock) {
            val prefs = context.getSharedPreferences("aisay_poll_schedule", Context.MODE_PRIVATE)
            val intervalMs = intervalMinutes.coerceAtLeast(1) * 60_000L
            val triggerAt = nextAiSayPollAt(
                System.currentTimeMillis(), prefs.getLong("next_at", 0),
                prefs.getLong("interval_ms", 0), intervalMs, reset,
            )
            // 同一目标同时注册 WorkManager；Alarm 注册失败也不会阻断补偿通道。
            val backupRegistered = runCatching { AiSayPollWorker.schedule(context, triggerAt) }
                .onFailure { Log.e(TAG, "Failed to register AISay recovery worker", it) }.isSuccess
            val backupStatus = if (backupRegistered) "WorkManager 补偿已请求" else "WorkManager 补偿注册失败"
            runCatching {
                val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val exact = canScheduleExact(context)
                if (exact) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent(context))
                } else {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent(context))
                }
                prefs.edit().putLong("next_at", triggerAt).putLong("interval_ms", intervalMs).commit()
                schedulingStatus.value = if (exact) "精确闹钟已注册；$backupStatus" else
                    "精确闹钟权限未开启：当前使用非精确闹钟，可能延迟；$backupStatus"
                Log.d(TAG, "AISay poll registered: exact=$exact, target=$triggerAt")
            }.onFailure {
                schedulingStatus.value = "闹钟注册失败：${it.message}；$backupStatus"
                Log.e(TAG, "Failed to schedule AISay poll", it)
            }
        }

        fun cancel(context: Context) = synchronized(scheduleLock) {
            runCatching {
                val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                manager?.cancel(pendingIntent(context))
                context.getSharedPreferences("aisay_poll_schedule", Context.MODE_PRIVATE).edit().clear().commit()
            }.onFailure { Log.e(TAG, "Failed to cancel AISay alarm", it) }
            runCatching { AiSayPollWorker.cancel(context) }
                .onFailure { Log.e(TAG, "Failed to cancel AISay recovery worker", it) }
            schedulingStatus.value = "已停止定时检测"
        }

        suspend fun pollAndReschedule(context: Context, store: SettingsStore) {
            val cfg = store.settingsFlowRaw.first().aiSaySetting
            if (!cfg.enabled || cfg.mcpToken.isBlank() || cfg.assistantId.isBlank()) {
                cancel(context)
                return
            }
            // 先注册下一轮，进程在联网期间被杀也保留下一次唤醒机会。
            schedule(context, cfg.pollIntervalMinutes)
            val events = runPollCycle(context, cfg)
            Log.d(TAG, "AISay: ${events.size} wake event(s) detected")
        }

        private fun pendingIntent(context: Context) = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, AiSayPollReceiver::class.java).apply { action = ACTION_AISAY_POLL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private val settingsStore: SettingsStore by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_AISAY_POLL &&
            intent.action != AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        ) return
        val pendingResult = goAsync()

        // 申请带有超时保护的 PARTIAL_WAKE_LOCK，避免 CPU 在网络请求返回前休眠冻结 Socket
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "OrangeChat:AiSayPollWakeLock"
        )?.apply {
            setReferenceCounted(false)
        }
        wakeLock?.acquire(25_000L) // 25 秒自动超时防无限耗电

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 限制最长执行 20 秒，防范触发系统 AMS 广播 ANR
                withTimeoutOrNull(20_000L) {
                    pollAndReschedule(context, settingsStore)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Poll error", e)
            } finally {
                try {
                    if (wakeLock?.isHeld == true) {
                        wakeLock.release()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to release wake lock", e)
                }
                pendingResult.finish()
            }
        }
    }

}
