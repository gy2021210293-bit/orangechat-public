package me.rerere.rikkahub.data.period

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
import androidx.work.workDataOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object PeriodReminder {
    private const val WORK = "period_reminder"
    private const val CHANNEL = "period_reminders"
    const val DATE = "period_date"
    private val deliveryMutex = Mutex()

    private fun alarmIntent(context: Context, date: String = ""): PendingIntent = PendingIntent.getBroadcast(
        context, 74123, Intent(context, PeriodReminderReceiver::class.java).putExtra(DATE, date),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun schedule(context: Context, data: PeriodData) {
        val work = WorkManager.getInstance(context)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(alarmIntent(context))
        val settings = data.settings
        val prediction = PeriodCalculator.predict(data)
        val next = prediction.nextStart
        if (!settings.initialized || !settings.reminderEnabled || next == null || prediction.overdue) {
            work.cancelUniqueWork(WORK)
            return
        }
        val target = next.minusDays(settings.reminderDays.toLong()).atTime(settings.reminderHour, settings.reminderMinute)
            .atZone(ZoneId.systemDefault()).toInstant()
        val delay = Duration.between(Instant.now(), target).toMillis()
        if (delay < 0) {
            return
        }
        val pending = alarmIntent(context, next.toString())
        if (Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()) {
            try { alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.toEpochMilli(), pending) }
            catch (_: SecurityException) { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.toEpochMilli(), pending) }
        } else {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.toEpochMilli(), pending)
        }
        val request = OneTimeWorkRequestBuilder<PeriodReminderWorker>()
            .setInitialDelay(delay + TimeUnit.MINUTES.toMillis(15), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(DATE to next.toString()))
            .build()
        work.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }

    suspend fun deliver(context: Context, repository: PeriodRepository, date: String) = deliveryMutex.withLock {
        val data = repository.load()
        val prediction = PeriodCalculator.predict(data)
        if (!data.settings.reminderEnabled || prediction.nextStart?.toString() != date || prediction.overdue) return@withLock
        val target = prediction.nextStart.minusDays(data.settings.reminderDays.toLong())
            .atTime(data.settings.reminderHour, data.settings.reminderMinute).atZone(ZoneId.systemDefault()).toInstant()
        if (Instant.now() < target) return@withLock
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return@withLock
        val prefs = context.getSharedPreferences("period_reminder", Context.MODE_PRIVATE)
        if (prefs.getString("delivered", null) == date) return@withLock
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName("生理周期提醒").build())
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("生理周期提醒")
            .setContentText("预计经期将于 $date 开始")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true).build()
        manager.notify(74123, notification)
        prefs.edit().putString("delivered", date).apply()
    }
}

class PeriodReminderReceiver : BroadcastReceiver(), KoinComponent {
    private val repository: PeriodRepository by inject()
    override fun onReceive(context: Context, intent: Intent) {
        val date = intent.getStringExtra(PeriodReminder.DATE) ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { PeriodReminder.deliver(context.applicationContext, repository, date) } finally { pending.finish() }
        }
    }
}

class PeriodReminderBootReceiver : BroadcastReceiver(), KoinComponent {
    private val repository: PeriodRepository by inject()
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { PeriodReminder.schedule(context.applicationContext, repository.load()) } finally { pending.finish() }
        }
    }
}

class PeriodReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
    private val repository: PeriodRepository by inject()
    override suspend fun doWork(): Result {
        val date = inputData.getString(PeriodReminder.DATE) ?: return Result.failure()
        PeriodReminder.deliver(applicationContext, repository, date)
        return Result.success()
    }
}
