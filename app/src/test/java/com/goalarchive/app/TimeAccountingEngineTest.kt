package com.goalarchive.app

import com.goalarchive.app.domain.TimeAccountingEngine
import com.goalarchive.app.domain.TimeSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TimeAccountingEngineTest {

    @Test
    fun overlappingIntervalsAreNotDoubleCountedAndNeverExceed24Hours() {
        val slots = listOf(
            TimeSlot(1, 5, 600, 720),
            TimeSlot(2, 7, 660, 780)
        )
        assertEquals(180, TimeAccountingEngine.calculateDailyLoggedMinutes(slots))
        assertEquals(1260, TimeAccountingEngine.calculateUnloggedMinutes(180))

        val fullDay = slots + TimeSlot(3, 1, 0, 1440)
        assertEquals(1440, TimeAccountingEngine.calculateDailyLoggedMinutes(fullDay))
        assertEquals(0, TimeAccountingEngine.calculateUnloggedMinutes(1440))
    }

    @Test
    fun sleepCrossingMidnightSplitsAcrossTwoDates() {
        val zone = ZoneId.of("Asia/Kolkata")
        val start = LocalDateTime.of(2026, 12, 12, 23, 0).atZone(zone).toInstant().toEpochMilli()
        val end = LocalDateTime.of(2026, 12, 13, 7, 0).atZone(zone).toInstant().toEpochMilli()

        val segments = TimeAccountingEngine.splitAcrossMidnight(start, end, zone)
        assertEquals(2, segments.size)
        assertEquals("2026-12-12", segments[0].date)
        assertEquals(60, segments[0].durationMinutes)
        assertEquals("2026-12-13", segments[1].date)
        assertEquals(420, segments[1].durationMinutes)
        assertTrue(segments.sumOf { it.durationMinutes } == 480)
    }
}
