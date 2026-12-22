package com.goalarchive.app.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.goalarchive.app.MainActivity
import com.goalarchive.app.R
import com.goalarchive.app.data.db.AppDatabase
import com.goalarchive.app.data.db.AppSettingsEntity
import com.goalarchive.app.domain.BrandIdentity
import com.goalarchive.app.domain.ReminderFrequency
import com.goalarchive.app.domain.TaskStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object ReminderPolicy {
    fun isQuietHour(hour: Int, start: Int, end: Int): Boolean {
        return if (start <= end) hour in start until end else (hour >= start || hour < end)
    }

    fun isRuleActiveOnDay(activeDaysMask: Int, dayOfWeek: DayOfWeek): Boolean {
        val bitIndex = dayOfWeek.value - 1
        return (activeDaysMask and (1 shl bitIndex)) != 0
    }
}

object ReminderScheduler {
    const val CHANNEL_ID = "goal_archive_reminders"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "GOAL ARCHIVE दैनिक अनुस्मारक",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "शेष लक्ष्य, नित्य नियम, जाप और कार्यों के सौम्य अनुस्मारक"
        }
        manager.createNotificationChannel(channel)
    }

    fun scheduleAll(context: Context, settings: AppSettingsEntity) {
        ensureChannel(context)
        val wm = WorkManager.getInstance(context)
        wm.cancelAllWorkByTag("daily_reminder")

        val freq = runCatching { ReminderFrequency.valueOf(settings.reminderFrequency) }
            .getOrDefault(ReminderFrequency.THREE_TIMES)
        if (freq == ReminderFrequency.OFF) return

        val hours = when (freq) {
            ReminderFrequency.ONCE -> listOf(settings.eveningHour)
            ReminderFrequency.TWICE -> listOf(settings.middayHour, settings.nightReviewHour)
            ReminderFrequency.THREE_TIMES -> listOf(settings.middayHour, settings.eveningHour, settings.nightReviewHour)
            ReminderFrequency.OFF -> emptyList()
        }

        hours.forEachIndexed { index, hour ->
            scheduleDailyAtHour(wm, hour, "reminder_slot_$index")
        }
    }

    private fun scheduleDailyAtHour(wm: WorkManager, targetHour: Int, uniqueName: String) {
        val now = LocalTime.now()
        val target = LocalTime.of(targetHour.coerceIn(0, 23), 0)
        var delayMinutes = Duration.between(now, target).toMinutes()
        if (delayMinutes <= 0) delayMinutes += 24 * 60

        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .addTag("daily_reminder")
            .build()

        wm.enqueueUniquePeriodicWork(uniqueName, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

class ReminderWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val db = AppDatabase.getInstance(appContext)
        val settings = db.settingsDao().getSettingsOnce() ?: AppSettingsEntity()
        val zone = runCatching { ZoneId.of(settings.timezoneId) }.getOrDefault(ZoneId.of("Asia/Kolkata"))
        val currentHour = LocalTime.now(zone).hour

        if (ReminderPolicy.isQuietHour(currentHour, settings.quietStartHour, settings.quietEndHour)) {
            return Result.success()
        }

        val todayDate = LocalDate.now(zone)
        val today = todayDate.toString()
        val activeRules = db.dailyRuleDao().observeActiveRules().first()
            .filter { !it.isPaused && ReminderPolicy.isRuleActiveOnDay(it.activeDaysMask, todayDate.dayOfWeek) }
        val ruleLogs = db.dailyRuleDao().getLogsForDateOnce(today).associateBy { it.ruleId }
        val pendingRules = activeRules.count { rule ->
            val st = ruleLogs[rule.id]?.status
            st == null || st == TaskStatus.PENDING.name || st == TaskStatus.IN_PROGRESS.name
        }

        val rituals = db.ritualDao().observeRituals().first().filter { !it.isCompleted }
        val todayRitualLogs = db.ritualDao().getLogsForDateOnce(today)
        val ritualRemainingParts = rituals.mapNotNull { ritual ->
            val actual = todayRitualLogs.filter { it.ritualId == ritual.id }.sumOf { it.actualCount }
            val rem = (ritual.dailyTarget - actual).coerceAtLeast(0)
            if (rem > 0) "${ritual.name}: $rem जाप बाकी" else null
        }

        val tasks = db.taskDao().observeActiveTasks().first()
        val taskLogs = db.taskDao().getLogsForDateOnce(today).associateBy { it.taskId }
        val pendingTasks = tasks.count { task ->
            val st = taskLogs[task.id]?.status
            st == null || st == TaskStatus.PENDING.name || st == TaskStatus.IN_PROGRESS.name
        }

        if (pendingRules == 0 && ritualRemainingParts.isEmpty() && pendingTasks == 0) {
            return Result.success()
        }

        val lines = buildList {
            if (pendingRules > 0) add("$pendingRules नित्य नियम बाकी")
            if (pendingTasks > 0) add("$pendingTasks कार्य बाकी")
            addAll(ritualRemainingParts.take(2))
        }

        val bodyText = lines.joinToString(" • ")
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            appContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        ReminderScheduler.ensureChannel(appContext)
        val notification = NotificationCompat.Builder(appContext, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_goal_archive_mark)
            .setContentTitle("${BrandIdentity.APP_NAME} — आज के शेष संकल्प")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(2001, notification)
        return Result.success()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    runCatching {
                        val db = AppDatabase.getInstance(context.applicationContext)
                        val settings = db.settingsDao().getSettingsOnce()
                        if (settings != null) {
                            ReminderScheduler.scheduleAll(context.applicationContext, settings)
                            IdleAccountabilityWorker.schedule(context.applicationContext, settings)
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
