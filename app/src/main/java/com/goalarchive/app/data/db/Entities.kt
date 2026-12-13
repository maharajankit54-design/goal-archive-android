package com.goalarchive.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: String = "सामान्य",
    val startDate: String,
    val targetDate: String? = null,
    val priority: Int = 2,
    val progressPercent: Int = 0,
    val notes: String = "",
    val isCompleted: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "goal_milestones",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("goalId")]
)
data class GoalMilestoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val title: String,
    val type: String = "MONTHLY",
    val targetDate: String? = null,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_rules")
data class DailyRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val details: String = "",
    val category: String = "नित्य नियम",
    val timeSlot: String = "MORNING",
    val targetDurationMinutes: Int? = null,
    val targetCount: Int? = null,
    val startDate: String,
    val activeDaysMask: Int = 127,
    val reminderEnabled: Boolean = true,
    val isPaused: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "daily_rule_logs",
    foreignKeys = [
        ForeignKey(
            entity = DailyRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["ruleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ruleId", "date"], unique = true)]
)
data class DailyRuleLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleId: Long,
    val date: String,
    val status: String,
    val actualDurationMinutes: Int = 0,
    val actualCount: Int = 0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "scriptures")
data class ScriptureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: String = "स्तोत्र / पाठ",
    val recurrenceDaily: Boolean = true,
    val linkedRuleId: Long? = null,
    val attachmentPath: String? = null,
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "scripture_logs",
    foreignKeys = [
        ForeignKey(
            entity = ScriptureEntity::class,
            parentColumns = ["id"],
            childColumns = ["scriptureId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["scriptureId", "date"], unique = true)]
)
data class ScriptureLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scriptureId: Long,
    val date: String,
    val status: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "rituals")
data class RitualEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mantraText: String = "",
    val totalTarget: Int,
    val dailyTarget: Int,
    val countPerMala: Int = 108,
    val quickAddOptionsCsv: String = "108,540,100,500",
    val startDate: String,
    val endDate: String? = null,
    val isCompleted: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ritual_logs",
    foreignKeys = [
        ForeignKey(
            entity = RitualEntity::class,
            parentColumns = ["id"],
            childColumns = ["ritualId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ritualId", "date"])]
)
data class RitualLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ritualId: Long,
    val date: String,
    val actualCount: Int,
    val malasEntered: Int = 0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: String = "दैनिक कार्य",
    val isRecurring: Boolean = false,
    val targetDurationMinutes: Int = 0,
    val startDate: String,
    val endDate: String? = null,
    val priority: Int = 2,
    val goalId: Long? = null,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "task_logs",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["taskId", "date"], unique = true)]
)
data class TaskLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val date: String,
    val status: String,
    val actualDurationMinutes: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "time_categories")
data class TimeCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long,
    val sortOrder: Int,
    val isSleepCategory: Boolean = false,
    val isArchived: Boolean = false
)

@Entity(
    tableName = "time_entries",
    foreignKeys = [
        ForeignKey(
            entity = TimeCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("date"), Index("categoryId")]
)
data class TimeEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val categoryId: Long,
    val secondaryTagCategoryIdsCsv: String = "",
    val startMinutesFromMidnight: Int,
    val endMinutesFromMidnight: Int,
    val durationMinutes: Int,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "active_timers")
data class ActiveTimerEntity(
    @PrimaryKey val id: Int = 1,
    val categoryId: Long,
    val secondaryTagCategoryIdsCsv: String = "",
    val startedAtEpochMillis: Long,
    val elapsedAccumulatedMillis: Long = 0L,
    val isPaused: Boolean = false,
    val note: String = ""
)

@Entity(tableName = "daily_reviews")
data class DailyReviewEntity(
    @PrimaryKey val date: String,
    val goodNote: String = "",
    val improveNote: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val reminderFrequency: String = "THREE_TIMES",
    val middayHour: Int = 13,
    val eveningHour: Int = 18,
    val nightReviewHour: Int = 21,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 6,
    val defaultCountPerMala: Int = 108,
    val timezoneId: String = "Asia/Kolkata",
    val themeMode: String = "ROYAL_DARK", // ROYAL_DARK, ROYAL_LIGHT, SYSTEM
    val preferredDeity: String = "AUTO", // AUTO, GANESHA, SHIVA, HANUMAN, RAM_DARBAR, KRISHNA
    val fontScale: Float = 1.0f,
    val githubRepoOwner: String = "",
    val githubRepoName: String = "",
    val lastBackupTimestamp: Long = 0L,
    val dailyCommittedTargetMinutes: Int = 600,
    val dailySleepTargetMinutes: Int = 480,
    val idleCheckInIntervalMinutes: Int = 60,
    val unansweredIdlePingCount: Int = 0,
    val upcomingRoutineAlertEnabled: Boolean = true
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String,
    val entityId: Long,
    val targetDate: String,
    val oldValue: String,
    val newValue: String,
    val changedAt: Long = System.currentTimeMillis()
)


@Entity(
    tableName = "rule_check_items",
    foreignKeys = [
        ForeignKey(
            entity = DailyRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["ruleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ruleId"])]
)
data class RuleCheckItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleId: Long,
    val title: String,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rule_check_logs",
    foreignKeys = [
        ForeignKey(
            entity = RuleCheckItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["itemId", "date"], unique = true),
        Index(value = ["ruleId", "date"])
    ]
)
data class RuleCheckLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val ruleId: Long,
    val date: String,
    val isChecked: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)


@Entity(tableName = "routine_items")
data class RoutineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String = "साधना / कार्य",
    val mode: String = "TIMER", // TIMER or QUICK_TICK
    val colorHex: Long = 0xFFD4AF37,
    val targetMinutes: Int = 60,
    val preferredStartMinute: Int? = null, // Minutes from midnight (e.g., 360 = 6:00 AM)
    val activeDaysMask: Int = 127,
    val sortOrder: Int = 0,
    val isPaused: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "routine_daily_logs",
    foreignKeys = [
        ForeignKey(
            entity = RoutineItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["routineItemId", "date"], unique = true),
        Index(value = ["date"])
    ]
)
data class RoutineDailyLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineItemId: Long,
    val date: String,
    val targetMinutesSnapshot: Int = 60,
    val actualSeconds: Long = 0L,
    val bonusSeconds: Long = 0L,
    val carryOverCompletedSeconds: Long = 0L,
    val isQuickTickDone: Boolean = false,
    val status: String = "PENDING", // PENDING, PARTIAL, COMPLETED, MISSED
    val missedReason: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "active_routine_timer")
data class ActiveRoutineTimerEntity(
    @PrimaryKey val id: Int = 1,
    val routineItemId: Long,
    val routineTitle: String,
    val targetDate: String,
    val targetSeconds: Long,
    val isCarryOverMode: Boolean = false,
    val startedAtEpochMillis: Long = System.currentTimeMillis(),
    val accumulatedSeconds: Long = 0L,
    val isPaused: Boolean = false
)

@Entity(
    tableName = "idle_checkin_logs",
    indices = [Index(value = ["date"])]
)
data class IdleCheckInLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val durationMinutes: Int = 60,
    val activityTag: String,
    val note: String = ""
)
