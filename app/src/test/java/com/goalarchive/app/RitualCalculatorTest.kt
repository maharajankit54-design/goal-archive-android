package com.goalarchive.app

import com.goalarchive.app.domain.RitualCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class RitualCalculatorTest {

    @Test
    fun ritualCalculatesActualOnlyAndRemainingCorrectly() {
        val p = RitualCalculator.calculateProgress(
            totalTarget = 600_000L,
            dailyTarget = 700,
            allActualCounts = listOf(700, 400),
            todayActualCount = 400L
        )
        assertEquals(1100L, p.totalActual)
        assertEquals(598_900L, p.totalRemaining)
        assertEquals(300L, p.todayRemaining)
    }

    @Test
    fun negativeInputsIgnoredAndLargeMalaDoesNotOverflowInt() {
        assertEquals(0L, RitualCalculator.malaToJap(-5, 108))
        assertEquals(216_000_000_000L, RitualCalculator.malaToJap(2_000_000_000, 108))
    }
}
