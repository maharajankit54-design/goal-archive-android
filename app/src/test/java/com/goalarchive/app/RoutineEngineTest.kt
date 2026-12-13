package com.goalarchive.app

import com.goalarchive.app.domain.RoutineEngine
import org.junit.Assert.*
import org.junit.Test

class RoutineEngineTest {
    @Test
    fun partialTimerPercentageIsStrictlyAccurate() {
        assertEquals(33, RoutineEngine.calculateItemPercent(20 * 60L, 60))
        assertEquals(66, RoutineEngine.calculateItemPercent(40 * 60L, 60))
        assertEquals(100, RoutineEngine.calculateItemPercent(60 * 60L, 60))
        assertEquals(100, RoutineEngine.calculateItemPercent(75 * 60L, 60))
    }

    @Test
    fun overtimeBonusAndRemainingSecondsAreExact() {
        assertEquals(40 * 60L, RoutineEngine.calculateRemainingSeconds(20 * 60L, 60))
        assertEquals(0L, RoutineEngine.calculateRemainingSeconds(75 * 60L, 60))
        assertEquals(15 * 60L, RoutineEngine.calculateOvertimeBonusSeconds(75 * 60L, 60))
    }

    @Test
    fun dailyLoadingAnd24HourBreakdownSumTo1440() {
        assertEquals(74, RoutineEngine.calculateDailyLoadingPercent(444 * 60L, 600))
        val b = RoutineEngine.calculate24HourBreakdown(workMinutes = 600, sleepMinutes = 480, idleMinutes = 180)
        assertEquals(1440, b.workMinutes + b.sleepMinutes + b.idleMinutes + b.unaccountedMinutes)
        assertEquals(180, b.unaccountedMinutes)
    }

    @Test
    fun idleNotificationRespectsActiveTimerQuietHoursAndAntiSpam() {
        // Active timer suppresses idle ping
        assertFalse(RoutineEngine.shouldFireIdleNotification(true, 14, 23, 6, 60, 0))
        // Quiet hours (2 AM) suppresses idle ping
        assertFalse(RoutineEngine.shouldFireIdleNotification(false, 2, 23, 6, 60, 0))
        // 2 unanswered pings triggers anti-spam pause
        assertFalse(RoutineEngine.shouldFireIdleNotification(false, 14, 23, 6, 60, 2))
        // Daytime idle with <2 unanswered fires cleanly
        assertTrue(RoutineEngine.shouldFireIdleNotification(false, 14, 23, 6, 60, 1))
    }
}
