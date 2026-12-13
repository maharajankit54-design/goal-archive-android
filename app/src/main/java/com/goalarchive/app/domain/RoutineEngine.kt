package com.goalarchive.app.domain

data class Day24hBreakdown(
    val workMinutes: Int,
    val sleepMinutes: Int,
    val idleMinutes: Int,
    val unaccountedMinutes: Int
)

object RoutineEngine {
    fun calculateItemPercent(actualSeconds: Long, targetMinutes: Int): Int {
        if (targetMinutes <= 0) return if (actualSeconds > 0) 100 else 0
        val targetSec = targetMinutes * 60L
        return ((actualSeconds.coerceAtLeast(0L) * 100L) / targetSec).toInt().coerceIn(0, 100)
    }

    fun calculateRemainingSeconds(actualSeconds: Long, targetMinutes: Int): Long {
        val targetSec = targetMinutes.coerceAtLeast(0) * 60L
        return (targetSec - actualSeconds.coerceAtLeast(0L)).coerceAtLeast(0L)
    }

    fun calculateOvertimeBonusSeconds(actualSeconds: Long, targetMinutes: Int): Long {
        val targetSec = targetMinutes.coerceAtLeast(0) * 60L
        return (actualSeconds - targetSec).coerceAtLeast(0L)
    }

    fun calculateDailyLoadingPercent(totalActualSeconds: Long, dailyCommittedTargetMinutes: Int): Int {
        if (dailyCommittedTargetMinutes <= 0) return 0
        val targetSec = dailyCommittedTargetMinutes * 60L
        return ((totalActualSeconds.coerceAtLeast(0L) * 100L) / targetSec).toInt().coerceIn(0, 100)
    }

    fun calculate24HourBreakdown(workMinutes: Int, sleepMinutes: Int, idleMinutes: Int): Day24hBreakdown {
        val w = workMinutes.coerceIn(0, 1440)
        val s = sleepMinutes.coerceIn(0, 1440 - w)
        val i = idleMinutes.coerceIn(0, 1440 - w - s)
        val u = (1440 - w - s - i).coerceAtLeast(0)
        return Day24hBreakdown(workMinutes = w, sleepMinutes = s, idleMinutes = i, unaccountedMinutes = u)
    }

    fun shouldFireIdleNotification(
        isTimerRunning: Boolean,
        currentHour: Int,
        quietStartHour: Int,
        quietEndHour: Int,
        intervalMinutes: Int,
        unansweredCount: Int
    ): Boolean {
        if (intervalMinutes <= 0) return false
        if (isTimerRunning) return false
        if (unansweredCount >= 2) return false
        val inQuiet = if (quietStartHour > quietEndHour) {
            currentHour >= quietStartHour || currentHour < quietEndHour
        } else {
            currentHour in quietStartHour until quietEndHour
        }
        return !inQuiet
    }

    fun formatDurationMmSs(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0L)
        val hrs = s / 3600
        val mins = (s % 3600) / 60
        val secs = s % 60
        return if (hrs > 0) String.format("%d:%02d:%02d", hrs, mins, secs)
        else String.format("%02d:%02d", mins, secs)
    }

    fun formatMinutesToHrMin(totalMinutes: Int): String {
        val m = totalMinutes.coerceAtLeast(0)
        val hrs = m / 60
        val rem = m % 60
        return when {
            hrs > 0 && rem > 0 -> "${hrs} घं ${rem} मि"
            hrs > 0 -> "${hrs} घं"
            else -> "${rem} मि"
        }
    }
}
