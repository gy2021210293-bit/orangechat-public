package me.rerere.rikkahub.data.aisay

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import me.rerere.rikkahub.data.datastore.SettingsStore
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

/** 独立于 AlarmManager 的持久化补偿通道；WorkManager 不提供精确触发保证。 */
class AiSayPollWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
    private val settingsStore: SettingsStore by inject()

    override suspend fun doWork(): Result {
        return try {
            AiSayPollReceiver.pollAndReschedule(applicationContext, settingsStore)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("AiSayPollWorker", "AISay recovery poll failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "aisay_poll_recovery"
        private const val WORK_TAG = "aisay_poll"
        fun schedule(context: Context, triggerAt: Long) {
            val manager = WorkManager.getInstance(context)
            // 使用目标时间作为唯一名称：重注册不取消正在执行的 Worker，也不推迟已有任务。
            manager.enqueueUniqueWork(
                "aisay_poll_at_$triggerAt",
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<AiSayPollWorker>()
                    .setInitialDelay((triggerAt - System.currentTimeMillis()).coerceAtLeast(0L), TimeUnit.MILLISECONDS)
                    .addTag(WORK_TAG)
                    .build(),
            )
            manager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<AiSayPollWorker>(15, TimeUnit.MINUTES).addTag(WORK_TAG).build(),
            )
        }
        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelAllWorkByTag(WORK_TAG)
        }
    }
}

/** 重复恢复注册不推迟已存在的未来目标；间隔修改或系统时间改变时重算。 */
internal fun nextAiSayPollAt(now: Long, savedTarget: Long, savedInterval: Long, interval: Long, reset: Boolean): Long =
    if (!reset && savedInterval == interval && savedTarget > now) savedTarget else now + interval
