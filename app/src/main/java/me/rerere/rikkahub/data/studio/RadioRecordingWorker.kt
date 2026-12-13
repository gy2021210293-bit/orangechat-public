package me.rerere.rikkahub.data.studio

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.UUID

class RadioRecordingWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params), KoinComponent {

    private val studio: StudioStore by inject()

    override suspend fun doWork(): Result {
        val jobId = inputData.getString(RECORDING_ID) ?: id.toString()
        val episode = try {
            studio.runQueuedEpisode(jobId) { completed, total ->
                setProgress(workDataOf("completed" to completed, "total" to total))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            studio.removeQueuedEpisode(jobId)
            return Result.failure(workDataOf("error" to (error.message ?: "录制失败").take(300)))
        }

        if (episode?.optString("status") == "created") {
            notifyReady(jobId, episode.optString("title"))
        }
        studio.removeQueuedEpisode(jobId)
        return Result.success(workDataOf("episode_id" to (episode?.optString("group_id")
            ?.ifBlank { episode.optJSONObject("existing_episode")?.optString("group_id").orEmpty() } ?: "")))
    }

    @SuppressLint("MissingPermission")
    private fun notifyReady(jobId: String, title: String) {
        val notifications = NotificationManagerCompat.from(applicationContext)
        if (!notifications.areNotificationsEnabled()) return
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "AI 电台录制", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("电台节目已录制完成")
            .setContentText("《$title》已保存，可在 AI 电台收听")
            .setAutoCancel(true)
            .build()
        // Notification permission can be revoked while recording is in progress.
        try {
            notifications.notify(jobId, 0, notification)
        } catch (_: SecurityException) {
        }
    }

    companion object {
        private const val CHANNEL_ID = "studio_radio_recording"

        private const val RECORDING_ID = "recording_id"

        internal fun observe(context: Context, id: UUID) = WorkManager.getInstance(context).let { manager ->
            manager.getWorkInfosForUniqueWorkFlow(workName(id.toString()))
                .combine(manager.getWorkInfoByIdFlow(id)) { attempts, original ->
                    attempts.firstOrNull { !it.state.isFinished }
                        ?: attempts.firstOrNull()
                        ?: original
                }
        }

        private fun workName(id: String) = "studio_radio_$id"

        internal fun enqueue(context: Context, id: String, retry: Boolean = false): Operation {
            val request = OneTimeWorkRequestBuilder<RadioRecordingWorker>()
                .setId(if (retry) UUID.randomUUID() else UUID.fromString(id))
                .setInputData(workDataOf(RECORDING_ID to id))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            return WorkManager.getInstance(context).enqueueUniqueWork(workName(id), ExistingWorkPolicy.REPLACE, request)
        }
    }
}
