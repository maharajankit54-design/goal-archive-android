package com.goalarchive.app.domain

enum class TaskStatus(val labelHi: String) {
    PENDING("बाकी"),
    IN_PROGRESS("चल रहा है"),
    OK("पूरा"),
    MISSED("छूटा"),
    NOT_MARKED("तय नहीं");

    companion object {
        fun fromString(raw: String?): TaskStatus = entries.firstOrNull { it.name == raw } ?: NOT_MARKED
    }
}

enum class ReminderFrequency(val labelHi: String, val slotsPerDay: Int) {
    OFF("बंद", 0),
    ONCE("दिन में 1 बार", 1),
    TWICE("दिन में 2 बार", 2),
    THREE_TIMES("दिन में 3 बार", 3)
}

enum class AppThemeMode(val key: String, val label: String) {
    ROYAL_DARK("ROYAL_DARK", "Royal Dark"),
    ROYAL_LIGHT("ROYAL_LIGHT", "Royal Light"),
    SYSTEM("SYSTEM", "System Default")
}

data class TimeSlot(
    val id: Long,
    val categoryId: Long,
    val startMinutesFromMidnight: Int,
    val endMinutesFromMidnight: Int
)

data class RitualProgress(
    val totalTarget: Long,
    val totalActual: Long,
    val totalRemaining: Long,
    val dailyTarget: Int,
    val todayActual: Long,
    val todayRemaining: Long,
    val percentage: Float
)

data class CalendarDayStatus(
    val date: String,
    val dayOfMonth: Int,
    val status: String
)

data class MonthlyReportSummary(
    val monthPrefix: String,
    val hasData: Boolean,
    val rulesCompletedDays: Int,
    val scriptureCompletedDays: Int,
    val totalJapCount: Long,
    val okCount: Int,
    val missedCount: Int,
    val notMarkedCount: Int,
    val categoryHours: Map<String, Float>,
    val totalLoggedHours: Float,
    val totalUnloggedHours: Float,
    val calendarDays: List<CalendarDayStatus> = emptyList()
)
