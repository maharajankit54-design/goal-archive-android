package com.goalarchive.app.domain

import kotlin.math.max

object RitualCalculator {

    fun malaToJap(malas: Int, countPerMala: Int): Long {
        if (malas <= 0 || countPerMala <= 0) return 0L
        return malas.toLong() * countPerMala.toLong()
    }

    fun calculateProgress(
        totalTarget: Long,
        dailyTarget: Int,
        allActualCounts: List<Int>,
        todayActualCount: Long
    ): RitualProgress {
        val safeTotalTarget = max(0L, totalTarget)
        val safeDailyTarget = max(0, dailyTarget)
        val totalActual = allActualCounts.fold(0L) { acc, v -> acc + max(0, v).toLong() }
        val totalRemaining = max(0L, safeTotalTarget - totalActual)
        val safeTodayActual = max(0L, todayActualCount)
        val todayRemaining = max(0L, safeDailyTarget.toLong() - safeTodayActual)
        val percentage = if (safeTotalTarget > 0L) {
            ((totalActual.toDouble() / safeTotalTarget.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)
        } else 0f

        return RitualProgress(
            totalTarget = safeTotalTarget,
            totalActual = totalActual,
            totalRemaining = totalRemaining,
            dailyTarget = safeDailyTarget,
            todayActual = safeTodayActual,
            todayRemaining = todayRemaining,
            percentage = percentage
        )
    }
}
