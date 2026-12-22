package com.goalarchive.app.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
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
import com.goalarchive.app.domain.RoutineEngine
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class IdleAccountabilityWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return@runCatching Result.success()
        }

        val db = AppDatabase.getInstance(applicationContext)
        val settings = db.settingsDao().getSettingsOnce() ?: AppSettingsEntity()
        val activeTimer = db.routineDao().getActiveTimerOnce()
        val isTimerRunning = activeTimer != null && !activeTimer.isPaused
        val nowHour = LocalTime.now().hour

        val shouldFire = RoutineEngine.shouldFireIdleNotification(
            isTimerRunning = isTimerRunning,
            currentHour = nowHour,
            quietStartHour = settings.quietStartHour,
            quietEndHour = settings.quietEndHour,
            intervalMinutes = settings.idleCheckInIntervalMinutes,
            unansweredCount = settings.unansweredIdlePingCount
        )
        if (!shouldFire) return@runCatching Result.success()

        // Increment anti-spam counter (stops after 2 unanswered pings)
        db.settingsDao().saveSettings(settings.copy(unansweredIdlePingCount = settings.unansweredIdlePingCount + 1))

        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "आइडल समय चेक-इन", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "जब कार्य टाइमर बंद हो तब समय का हिसाब पूछता है"
                }
            )
        }

        val openIntent = PendingIntent.getActivity(
            applicationContext, 30,
            Intent(applicationContext, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_goal_archive_mark)
            .setContentTitle("⏱️ GOAL ARCHIVE — आप अभी क्या कर रहे हैं?")
            .setContentText("अभी कोई कार्य टाइमर चालू नहीं है। 1 टैप में दर्ज करें या अगला रूटीन शुरू करें।")
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()

        nm.notify(NOTIF_ID, notif)
        Result.success()
    }.getOrElse { Result.success() }

    companion object {
        const val CHANNEL_ID = "idle_checkin_channel"
        const val NOTIF_ID = 5020
        const val UNIQUE_WORK_NAME = "goal_archive_idle_checkin_work"

        fun schedule(context: Context, settings: AppSettingsEntity) {
            runCatching {
                val wm = WorkManager.getInstance(context)
                val interval = settings.idleCheckInIntervalMinutes
                if (interval <= 0) {
                    wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                    return
                }
                val safeMinutes = interval.coerceAtLeast(30).toLong()
                val req = PeriodicWorkRequestBuilder<IdleAccountabilityWorker>(safeMinutes, TimeUnit.MINUTES)
                    .build()
                wm.enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    req
                )
            }
        }
    }
}
