package com.goalarchive.app

import com.goalarchive.app.services.ReminderPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class ReminderPolicyTest {

    @Test
    fun quietHoursCrossingMidnightHandledCorrectly() {
        assertTrue(ReminderPolicy.isQuietHour(23, 23, 6))
        assertTrue(ReminderPolicy.isQuietHour(2, 23, 6))
        assertFalse(ReminderPolicy.isQuietHour(6, 23, 6))
    }

    @Test
    fun activeDaysMaskMatchesDayOfWeek() {
        val monWedFri = (1 shl 0) or (1 shl 2) or (1 shl 4)
        assertTrue(ReminderPolicy.isRuleActiveOnDay(monWedFri, DayOfWeek.MONDAY))
        assertFalse(ReminderPolicy.isRuleActiveOnDay(monWedFri, DayOfWeek.TUESDAY))
    }
}
