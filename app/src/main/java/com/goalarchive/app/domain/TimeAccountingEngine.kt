package com.goalarchive.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

object TimeAccountingEngine {

    const val MINUTES_PER_DAY = 1440

    fun findOverlaps(
        candidateStartMin: Int,
        candidateEndMin: Int,
        existingSlots: List<TimeSlot>
    ): List<TimeSlot> {
        if (candidateEndMin <= candidateStartMin) return emptyList()
        return existingSlots.filter { slot ->
            candidateStartMin < slot.endMinutesFromMidnight &&
                candidateEndMin > slot.startMinutesFromMidnight
        }
    }

    fun calculateDailyLoggedMinutes(slots: List<TimeSlot>): Int {
        if (slots.isEmpty()) return 0
        val clamped = slots.mapNotNull {
            val s = it.startMinutesFromMidnight.coerceIn(0, MINUTES_PER_DAY)
            val e = it.endMinutesFromMidnight.coerceIn(0, MINUTES_PER_DAY)
            if (e > s) s to e else null
        }.sortedBy { it.first }

        if (clamped.isEmpty()) return 0
        var total = 0
        var curStart = clamped[0].first
        var curEnd = clamped[0].second

        for (i in 1 until clamped.size) {
            val (s, e) = clamped[i]
            if (s <= curEnd) {
                curEnd = max(curEnd, e)
            } else {
                total += (curEnd - curStart)
                curStart = s
                curEnd = e
            }
        }
        total += (curEnd - curStart)
        return min(total, MINUTES_PER_DAY)
    }

    fun calculateUnloggedMinutes(loggedMinutes: Int): Int {
        return max(0, MINUTES_PER_DAY - loggedMinutes.coerceIn(0, MINUTES_PER_DAY))
    }

    data class SplitDaySegment(
        val date: String,
        val startMinutesFromMidnight: Int,
        val endMinutesFromMidnight: Int,
        val durationMinutes: Int
    )

    fun splitAcrossMidnight(
        startMillis: Long,
        endMillis: Long,
        zoneId: ZoneId = ZoneId.of("Asia/Kolkata")
    ): List<SplitDaySegment> {
        if (endMillis <= startMillis) return emptyList()
        val result = mutableListOf<SplitDaySegment>()
        var cursor = startMillis

        while (cursor < endMillis) {
            val zdt = Instant.ofEpochMilli(cursor).atZone(zoneId)
            val currentDate: LocalDate = zdt.toLocalDate()
            val nextMidnightMillis = currentDate.plusDays(1)
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()
            val segmentEnd = min(endMillis, nextMidnightMillis)
            val dayStartMillis = currentDate.atStartOfDay(zoneId).toInstant().toEpochMilli()

            val startMin = ((cursor - dayStartMillis) / 60_000L).toInt().coerceIn(0, MINUTES_PER_DAY)
            val endMin = ((segmentEnd - dayStartMillis) / 60_000L).toInt().coerceIn(0, MINUTES_PER_DAY)
            val duration = max(0, endMin - startMin)

            if (duration > 0) {
                result.add(
                    SplitDaySegment(
                        date = currentDate.toString(),
                        startMinutesFromMidnight = startMin,
                        endMinutesFromMidnight = endMin,
                        durationMinutes = duration
                    )
                )
            }
            cursor = segmentEnd
        }
        return result
    }

    fun formatMinutesHi(minutes: Int): String {
        val safe = max(0, minutes)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h} घं ${m} मि"
            h > 0 -> "${h} घंटे"
            else -> "${m} मिनट"
        }
    }

    fun formatClockFromMinutes(minutesFromMidnight: Int): String {
        val clamped = minutesFromMidnight.coerceIn(0, MINUTES_PER_DAY)
        val h = (clamped / 60) % 24
        val m = clamped % 60
        return "%02d:%02d".format(h, m)
    }
}
