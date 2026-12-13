/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.checkin

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.rerere.rikkahub.R
import me.rerere.rikkahub.RouteActivity
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object DailyCheckinReminder {
    private const val WORK = "daily_checkin_reminder"
    private const val CHANNEL = "daily_checkin_reminders"
    private const val REQUEST_CODE = 74189
    private const val NOTIFICATION_ID = 74189
    private const val PREFS = "daily_checkin_reminder"
    private const val PREF_DELIVERED_DATE = "delivered_date"
    private val deliveryMutex = Mutex()

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, DailyCheckinReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun schedule(context: Context, settings: CheckinReminderSettings) {
        val work = WorkManager.getInstance(context)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = alarmIntent(context)
        alarm.cancel(pending)

        if (!settings.enabled) {
            work.cancelUniqueWork(WORK)
            return
        }

        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        var targetDateTime = today.atTime(settings.hour.coerceIn(0, 23), settings.minute.coerceIn(0, 59))
        val deliveredToday = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(PREF_DELIVERED_DATE, null) == today.toString()

        if (!targetDateTime.isAfter(now) && deliveredToday) {
            targetDateTime = targetDateTime.plusDays(1)
        } else if (!targetDateTime.isAfter(now)) {
            // 若今天时间刚过且尚未触发，顺延到明天（避免用户调时间立即弹窗干扰，或按每日固定点触发）
            targetDateTime = targetDateTime.plusDays(1)
        }

        val targetInstant = targetDateTime.atZone(ZoneId.systemDefault()).toInstant()
        val delayMs = Duration.between(Instant.now(), targetInstant).toMillis().coerceAtLeast(1_000L)

        if (Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()) {
            try {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetInstant.toEpochMilli(), pending)
            } catch (_: SecurityException) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetInstant.toEpochMilli(), pending)
            }
        } else {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetInstant.toEpochMilli(), pending)
        }

        val request = OneTimeWorkRequestBuilder<DailyCheckinReminderWorker>()
            .setInitialDelay(delayMs + TimeUnit.MINUTES.toMillis(5), TimeUnit.MILLISECONDS)
            .build()
        work.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }

    suspend fun deliver(context: Context, repository: DailyCheckinRepository) = deliveryMutex.withLock {
        val data = repository.load()
        val settings = data.settings
        if (!settings.enabled) {
            schedule(context, settings)
            return@withLock
        }

        val today = LocalDate.now()
        val todayStr = today.toString()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(PREF_DELIVERED_DATE, null) == todayStr) {
            schedule(context, settings)
            return@withLock
        }

        val now = LocalDateTime.now()
        val targetTime = today.atTime(settings.hour.coerceIn(0, 23), settings.minute.coerceIn(0, 59))
        if (now.isBefore(targetTime)) {
            schedule(context, settings)
            return@withLock
        }

        val summary = repository.dueReminderItems(today)
        if (!summary.isEmpty) {
            val hasPermission = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

            if (hasPermission) {
                val contentParts = buildList {
                    val overdueCount = summary.dueTodos.count { it.isOverdue }
                    val todayCount = summary.dueTodos.count { it.isToday }
                    if (overdueCount > 0) add("逾期待办 $overdueCount 项")
                    if (todayCount > 0) add("今日待办 $todayCount 项")
                    if (summary.dueLifeEvents.isNotEmpty()) {
                        val preview = summary.dueLifeEvents.take(2).joinToString("、") { it.event.name }
                        val extra = if (summary.dueLifeEvents.size > 2) "等" else ""
                        add("生活足迹：$preview$extra")
                    }
                }
                val body = contentParts.joinToString(" · ")
                val manager = NotificationManagerCompat.from(context)
                manager.createNotificationChannel(
                    NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                        .setName("朝暮笺到期提醒")
                        .build(),
                )
                val openIntent = PendingIntent.getActivity(
                    context,
                    REQUEST_CODE,
                    Intent(context, RouteActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val notification = NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("朝暮笺 · 到期与超期提醒")
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setContentIntent(openIntent)
                    .setAutoCancel(true)
                    .build()
                manager.notify(NOTIFICATION_ID, notification)
            }
        }

        prefs.edit().putString(PREF_DELIVERED_DATE, todayStr).apply()
        schedule(context, settings)
    }
}

class DailyCheckinReminderReceiver : BroadcastReceiver(), KoinComponent {
    private val repository: DailyCheckinRepository by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                DailyCheckinReminder.deliver(context.applicationContext, repository)
            } finally {
                pending.finish()
            }
        }
    }
}

class DailyCheckinReminderBootReceiver : BroadcastReceiver(), KoinComponent {
    private val repository: DailyCheckinRepository by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val data = repository.load()
                DailyCheckinReminder.schedule(context.applicationContext, data.settings)
            } finally {
                pending.finish()
            }
        }
    }
}

class DailyCheckinReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {
    private val repository: DailyCheckinRepository by inject()

    override suspend fun doWork(): Result {
        DailyCheckinReminder.deliver(applicationContext, repository)
        return Result.success()
    }
}
