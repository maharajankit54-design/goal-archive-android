package com.goalarchive.app.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.goalarchive.app.MainActivity
import com.goalarchive.app.R
import com.goalarchive.app.data.db.ActiveRoutineTimerEntity
import com.goalarchive.app.data.db.AppDatabase
import com.goalarchive.app.data.repository.DisciplineRepository
import com.goalarchive.app.domain.RoutineEngine
import kotlinx.coroutines.*

class RoutineTimerForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tickerJob: Job? = null
    private var completionAlertSent = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels()
        when (intent?.action) {
            ACTION_START -> {
                val routineId = intent.getLongExtra(EXTRA_ROUTINE_ID, -1L)
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "डेली रूटीन"
                val targetDate = intent.getStringExtra(EXTRA_TARGET_DATE) ?: java.time.LocalDate.now().toString()
                val targetSeconds = intent.getLongExtra(EXTRA_TARGET_SECONDS, 3600L)
                val isCarryOver = intent.getBooleanExtra(EXTRA_IS_CARRYOVER, false)
                completionAlertSent = false

                // Immediately enter foreground so Android never throws ForegroundServiceDidNotStartInTimeException
                startForegroundCompat(buildLiveNotification(title, 0L, targetSeconds, isPaused = false, isCarryOver = isCarryOver))

                serviceScope.launch {
                    val repo = DisciplineRepository(applicationContext)
                    repo.startRoutineTimerInternal(routineId, title, targetDate, targetSeconds, isCarryOver)
                    startTickerLoop()
                }
            }
            ACTION_PAUSE_RESUME -> {
                serviceScope.launch {
                    val repo = DisciplineRepository(applicationContext)
                    val updated = repo.togglePauseRoutineTimerInternal()
                    if (updated != null) {
                        val elapsed = currentElapsedSeconds(updated)
                        notifyLive(buildLiveNotification(updated.routineTitle, elapsed, updated.targetSeconds, updated.isPaused, updated.isCarryOverMode))
                    } else {
                        stopSelfSafely()
                    }
                }
            }
            ACTION_STOP_SAVE -> {
                serviceScope.launch {
                    val repo = DisciplineRepository(applicationContext)
                    repo.stopAndCommitRoutineTimerInternal()
                    stopSelfSafely()
                }
            }
            else -> {
                serviceScope.launch {
                    val active = AppDatabase.getInstance(applicationContext).routineDao().getActiveTimerOnce()
                    if (active != null) {
                        val elapsed = currentElapsedSeconds(active)
                        startForegroundCompat(buildLiveNotification(active.routineTitle, elapsed, active.targetSeconds, active.isPaused, active.isCarryOverMode))
                        startTickerLoop()
                    } else {
                        stopSelfSafely()
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun startTickerLoop() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                val timer = AppDatabase.getInstance(applicationContext).routineDao().getActiveTimerOnce()
                if (timer == null) {
                    stopSelfSafely()
                    break
                }
                val elapsed = currentElapsedSeconds(timer)
                notifyLive(buildLiveNotification(timer.routineTitle, elapsed, timer.targetSeconds, timer.isPaused, timer.isCarryOverMode))

                if (!timer.isPaused && timer.targetSeconds > 0 && elapsed >= timer.targetSeconds && !completionAlertSent) {
                    completionAlertSent = true
                    sendCompletionAlert(timer.routineTitle, (timer.targetSeconds / 60L).toInt())
                }
                delay(1000L)
            }
        }
    }

    private fun currentElapsedSeconds(timer: ActiveRoutineTimerEntity): Long {
        if (timer.isPaused) return timer.accumulatedSeconds
        val delta = ((System.currentTimeMillis() - timer.startedAtEpochMillis) / 1000L).coerceAtLeast(0L)
        return timer.accumulatedSeconds + delta
    }

    private fun startForegroundCompat(notification: android.app.Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, LIVE_NOTIF_ID, notification, type)
    }

    private fun notifyLive(notification: android.app.Notification) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(LIVE_NOTIF_ID, notification)
    }

    private fun buildLiveNotification(
        title: String,
        elapsedSeconds: Long,
        targetSeconds: Long,
        isPaused: Boolean,
        isCarryOver: Boolean
    ): android.app.Notification {
        val openIntent = PendingIntent.getActivity(
            this, 10,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseIntent = PendingIntent.getService(
            this, 11,
            Intent(this, RoutineTimerForegroundService::class.java).apply { action = ACTION_PAUSE_RESUME },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 12,
            Intent(this, RoutineTimerForegroundService::class.java).apply { action = ACTION_STOP_SAVE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val targetMins = (targetSeconds / 60L).toInt().coerceAtLeast(1)
        val pct = RoutineEngine.calculateItemPercent(elapsedSeconds, targetMins)
        val remSec = RoutineEngine.calculateRemainingSeconds(elapsedSeconds, targetMins)
        val bonusSec = RoutineEngine.calculateOvertimeBonusSeconds(elapsedSeconds, targetMins)

        val prefix = when {
            isPaused -> "⏸ विराम: "
            isCarryOver -> "⏱️ कल का शेष: "
            else -> "⏱️ चल रहा है: "
        }
        val body = if (bonusSec > 0) {
            "हो चुका: ${RoutineEngine.formatDurationMmSs(elapsedSeconds)} • 100% पूर्ण (+${RoutineEngine.formatDurationMmSs(bonusSec)} बोनस!)"
        } else {
            "हो चुका: ${RoutineEngine.formatDurationMmSs(elapsedSeconds)} • शेष: ${RoutineEngine.formatDurationMmSs(remSec)} • $pct%"
        }

        val maxProgress = targetSeconds.coerceAtLeast(1L).toInt()
        val curProgress = elapsedSeconds.coerceIn(0L, targetSeconds.coerceAtLeast(1L)).toInt()

        return NotificationCompat.Builder(this, LIVE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_goal_archive_mark)
            .setContentTitle("$prefix$title")
            .setContentText(body)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(maxProgress, curProgress, false)
            .addAction(0, if (isPaused) "▶ जारी रखें" else "⏸ विराम", pauseIntent)
            .addAction(0, "⏹ रोकें व सेव", stopIntent)
            .build()
    }

    private fun sendCompletionAlert(title: String, targetMins: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = PendingIntent.getActivity(
            this, 15,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, COMPLETE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_goal_archive_mark)
            .setContentTitle("🎉 $title — 100% पूर्ण!")
            .setContentText("लक्ष्य ($targetMins मि.) पूरा हुआ! चाहें तो एक्स्ट्रा बोनस जारी रखें या टाइमर रोकें।")
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        nm.notify(COMPLETE_NOTIF_ID, notif)
    }

    private fun ensureChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(LIVE_CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(LIVE_CHANNEL_ID, "लाइव रूटीन टाइमर", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "चालू कार्य का लाइव समय नोटिफिकेशन बार में दिखाता है"
                    setShowBadge(false)
                }
            )
        }
        if (nm.getNotificationChannel(COMPLETE_CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(COMPLETE_CHANNEL_ID, "टाइमर पूर्ण अलर्ट", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "रूटीन टाइमर 100% पूरा होने पर सूचित करता है"
                }
            )
        }
    }

    private fun stopSelfSafely() {
        tickerJob?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val LIVE_CHANNEL_ID = "routine_live_timer_channel"
        const val COMPLETE_CHANNEL_ID = "routine_timer_complete_channel"
        const val LIVE_NOTIF_ID = 5001
        const val COMPLETE_NOTIF_ID = 5002

        const val ACTION_START = "com.goalarchive.app.ACTION_START_ROUTINE_TIMER"
        const val ACTION_PAUSE_RESUME = "com.goalarchive.app.ACTION_PAUSE_RESUME_ROUTINE_TIMER"
        const val ACTION_STOP_SAVE = "com.goalarchive.app.ACTION_STOP_SAVE_ROUTINE_TIMER"

        const val EXTRA_ROUTINE_ID = "extra_routine_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TARGET_DATE = "extra_target_date"
        const val EXTRA_TARGET_SECONDS = "extra_target_seconds"
        const val EXTRA_IS_CARRYOVER = "extra_is_carryover"

        fun startTimer(
            context: Context,
            routineId: Long,
            title: String,
            targetDate: String,
            targetSeconds: Long,
            isCarryOver: Boolean
        ) {
            val intent = Intent(context, RoutineTimerForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ROUTINE_ID, routineId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_TARGET_DATE, targetDate)
                putExtra(EXTRA_TARGET_SECONDS, targetSeconds)
                putExtra(EXTRA_IS_CARRYOVER, isCarryOver)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun togglePauseResume(context: Context) {
            val intent = Intent(context, RoutineTimerForegroundService::class.java).apply {
                action = ACTION_PAUSE_RESUME
            }
            context.startService(intent)
        }

        fun stopAndSave(context: Context) {
            val intent = Intent(context, RoutineTimerForegroundService::class.java).apply {
                action = ACTION_STOP_SAVE
            }
            context.startService(intent)
        }
    }
}
