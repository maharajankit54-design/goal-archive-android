package com.goalarchive.app.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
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
    private var autoStopRingJob: Job? = null
    private var completionAlertSent = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        runCatching { ensureChannels() }
        when (intent?.action) {
            ACTION_START -> {
                val routineId = intent.getLongExtra(EXTRA_ROUTINE_ID, -1L)
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "डेली रूटीन"
                val targetDate = intent.getStringExtra(EXTRA_TARGET_DATE) ?: java.time.LocalDate.now().toString()
                val rawTarget = intent.getLongExtra(EXTRA_TARGET_SECONDS, 3600L)
                val targetSeconds = if (rawTarget <= 0L) 0L else rawTarget.coerceAtLeast(60L)
                val isCarryOver = intent.getBooleanExtra(EXTRA_IS_CARRYOVER, false)
                completionAlertSent = false
                snoozeUntilEpochMillis = 0L
                stopAlarmSound()

                startForegroundCompat(buildLiveNotification(title, 0L, targetSeconds, isPaused = false, isCarryOver = isCarryOver))

                serviceScope.launch {
                    runCatching {
                        if (routineId > 0L) {
                            val repo = DisciplineRepository(applicationContext)
                            repo.startRoutineTimerInternal(routineId, title, targetDate, targetSeconds, isCarryOver)
                        }
                    }
                    startTickerLoop()
                }
            }
            ACTION_PAUSE_RESUME -> {
                stopAlarmSound()
                serviceScope.launch {
                    val updated = runCatching {
                        val repo = DisciplineRepository(applicationContext)
                        repo.togglePauseRoutineTimerInternal()
                    }.getOrNull()
                    if (updated != null) {
                        val elapsed = currentElapsedSeconds(updated)
                        notifyLive(buildLiveNotification(updated.routineTitle, elapsed, updated.targetSeconds, updated.isPaused, updated.isCarryOverMode))
                    } else {
                        withContext(Dispatchers.Main) { stopSelfSafely() }
                    }
                }
            }
            ACTION_DISMISS_ALARM -> {
                stopAlarmSound()
                snoozeUntilEpochMillis = 0L
                completionAlertSent = true
                cancelCompletionAlert()
            }
            ACTION_SNOOZE_ALARM -> {
                stopAlarmSound()
                cancelCompletionAlert()
                // Ring once more after 5 minutes, then stay silent
                snoozeUntilEpochMillis = System.currentTimeMillis() + 5 * 60_000L
                completionAlertSent = true
            }
            ACTION_STOP_SAVE -> {
                tickerJob?.cancel()
                stopAlarmSound()
                cancelCompletionAlert()
                serviceScope.launch {
                    runCatching {
                        val repo = DisciplineRepository(applicationContext)
                        repo.stopAndCommitRoutineTimerInternal()
                    }
                    withContext(Dispatchers.Main) { stopSelfSafely() }
                }
            }
            else -> {
                serviceScope.launch {
                    val active = runCatching {
                        AppDatabase.getInstance(applicationContext).routineDao().getActiveTimerOnce()
                    }.getOrNull()
                    if (active != null) {
                        val elapsed = currentElapsedSeconds(active)
                        withContext(Dispatchers.Main) {
                            startForegroundCompat(buildLiveNotification(active.routineTitle, elapsed, active.targetSeconds, active.isPaused, active.isCarryOverMode))
                        }
                        startTickerLoop()
                    } else {
                        withContext(Dispatchers.Main) { stopSelfSafely() }
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startTickerLoop() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                val timer = runCatching {
                    AppDatabase.getInstance(applicationContext).routineDao().getActiveTimerOnce()
                }.getOrNull()
                if (timer == null) {
                    withContext(Dispatchers.Main) { stopSelfSafely() }
                    break
                }
                val elapsed = currentElapsedSeconds(timer)
                notifyLive(buildLiveNotification(timer.routineTitle, elapsed, timer.targetSeconds, timer.isPaused, timer.isCarryOverMode))

                val nowMs = System.currentTimeMillis()
                val shouldTriggerInitial = !timer.isPaused && timer.targetSeconds > 0 && elapsed >= timer.targetSeconds && !completionAlertSent
                val shouldTriggerSnooze = !timer.isPaused && snoozeUntilEpochMillis > 0L && nowMs >= snoozeUntilEpochMillis

                if (shouldTriggerInitial || shouldTriggerSnooze) {
                    completionAlertSent = true
                    snoozeUntilEpochMillis = 0L
                    playAlarmSoundOnce()
                    sendCompletionAlert(timer.routineTitle, (timer.targetSeconds / 60L).toInt())
                }
                delay(1000L)
            }
        }
    }

    private fun playAlarmSoundOnce() {
        runCatching {
            stopAlarmSound()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val rt = RingtoneManager.getRingtone(applicationContext, uri)
            if (rt != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    rt.isLooping = false
                }
                rt.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                activeRingtone = rt
                rt.play()
                // Auto-silence after 15 seconds so it never rings endlessly
                autoStopRingJob?.cancel()
                autoStopRingJob = serviceScope.launch {
                    delay(15_000L)
                    stopAlarmSound()
                }
            }
        }
    }

    private fun cancelCompletionAlert() {
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(COMPLETE_NOTIF_ID)
        }
    }

    private fun currentElapsedSeconds(timer: ActiveRoutineTimerEntity): Long {
        if (timer.isPaused) return timer.accumulatedSeconds
        val delta = ((System.currentTimeMillis() - timer.startedAtEpochMillis) / 1000L).coerceAtLeast(0L)
        return timer.accumulatedSeconds + delta
    }

    private fun startForegroundCompat(notification: android.app.Notification) {
        runCatching {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, LIVE_NOTIF_ID, notification, type)
        }
    }

    private fun notifyLive(notification: android.app.Notification) {
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(LIVE_NOTIF_ID, notification)
        }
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

        val isUnlimited = targetSeconds <= 0L
        val targetMins = if (isUnlimited) 0 else (targetSeconds / 60L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
        val pct = if (isUnlimited) 0 else RoutineEngine.calculateItemPercent(elapsedSeconds, targetMins)
        val remSec = if (isUnlimited) 0L else RoutineEngine.calculateRemainingSeconds(elapsedSeconds, targetMins)
        val bonusSec = if (isUnlimited) 0L else RoutineEngine.calculateOvertimeBonusSeconds(elapsedSeconds, targetMins)

        val prefix = when {
            isPaused -> "⏸ विराम: "
            isCarryOver -> "⏱️ कल का शेष: "
            else -> "⏱️ चल रहा है: "
        }
        val body = when {
            isUnlimited -> "हो चुका: ${RoutineEngine.formatDurationMmSs(elapsedSeconds)} • ∞ अनलिमिटेड टाइमर"
            bonusSec > 0 -> "हो चुका: ${RoutineEngine.formatDurationMmSs(elapsedSeconds)} • 100% पूर्ण (+${RoutineEngine.formatDurationMmSs(bonusSec)} बोनस!)"
            else -> "हो चुका: ${RoutineEngine.formatDurationMmSs(elapsedSeconds)} • शेष: ${RoutineEngine.formatDurationMmSs(remSec)} • $pct%"
        }

        val maxProgress = if (isUnlimited) 0 else 100
        val curProgress = if (isUnlimited) 0 else pct.coerceIn(0, 100)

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
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val openIntent = PendingIntent.getActivity(
                this, 15,
                Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val dismissIntent = PendingIntent.getService(
                this, 16,
                Intent(this, RoutineTimerForegroundService::class.java).apply { action = ACTION_DISMISS_ALARM },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val snoozeIntent = PendingIntent.getService(
                this, 17,
                Intent(this, RoutineTimerForegroundService::class.java).apply { action = ACTION_SNOOZE_ALARM },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val stopIntent = PendingIntent.getService(
                this, 18,
                Intent(this, RoutineTimerForegroundService::class.java).apply { action = ACTION_STOP_SAVE },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(this, COMPLETE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_goal_archive_mark)
                .setContentTitle("🔔 $title — समय पूरा हुआ (100%)!")
                .setContentText("लक्ष्य ($targetMins मि.) पूरा हुआ! आवाज़ बंद करें, 5 मि. स्नूज़ करें या रोककर सेव करें।")
                .setContentIntent(openIntent)
                .setDeleteIntent(dismissIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .addAction(0, "🔇 बंद करें", dismissIntent)
                .addAction(0, "⏰ 5 मि. स्नूज़", snoozeIntent)
                .addAction(0, "⏹ सेव करें", stopIntent)
                .build()
            nm.notify(COMPLETE_NOTIF_ID, notif)
        }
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
                NotificationChannel(COMPLETE_CHANNEL_ID, "टाइमर पूर्ण अलर्ट व अलार्म", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "रूटीन टाइमर 100% पूरा होने पर घंटी व सूचना देता है"
                    enableVibration(true)
                }
            )
        }
    }

    private fun stopSelfSafely() {
        tickerJob?.cancel()
        autoStopRingJob?.cancel()
        stopAlarmSound()
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(LIVE_NOTIF_ID)
            nm.cancel(COMPLETE_NOTIF_ID)
        }
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        runCatching { stopSelf() }
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        autoStopRingJob?.cancel()
        stopAlarmSound()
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
        const val ACTION_DISMISS_ALARM = "com.goalarchive.app.ACTION_DISMISS_ROUTINE_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.goalarchive.app.ACTION_SNOOZE_ROUTINE_ALARM"

        const val EXTRA_ROUTINE_ID = "extra_routine_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TARGET_DATE = "extra_target_date"
        const val EXTRA_TARGET_SECONDS = "extra_target_seconds"
        const val EXTRA_IS_CARRYOVER = "extra_is_carryover"

        @Volatile
        private var activeRingtone: Ringtone? = null

        @Volatile
        internal var snoozeUntilEpochMillis: Long = 0L

        fun stopAlarmSound() {
            runCatching {
                activeRingtone?.stop()
                activeRingtone = null
            }
        }

        fun startTimer(
            context: Context,
            routineId: Long,
            title: String,
            targetDate: String,
            targetSeconds: Long,
            isCarryOver: Boolean
        ) {
            runCatching {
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
        }

        fun stopServiceOnly(context: Context) {
            snoozeUntilEpochMillis = 0L
            stopAlarmSound()
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(LIVE_NOTIF_ID)
                nm?.cancel(COMPLETE_NOTIF_ID)
            }
            runCatching {
                context.stopService(Intent(context, RoutineTimerForegroundService::class.java))
            }
        }

        fun dismissAlarm(context: Context) {
            snoozeUntilEpochMillis = 0L
            stopAlarmSound()
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(COMPLETE_NOTIF_ID)
            }
        }

        fun togglePauseResume(context: Context) {
            stopAlarmSound()
            runCatching {
                val intent = Intent(context, RoutineTimerForegroundService::class.java).apply {
                    action = ACTION_PAUSE_RESUME
                }
                context.startService(intent)
            }
        }

        fun stopAndSave(context: Context) {
            stopServiceOnly(context)
        }
    }
}
