package com.goalarchive.app.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE isArchived = 0 ORDER BY priority ASC, createdAt DESC")
    fun observeActiveGoals(): Flow<List<GoalEntity>>

    @Insert
    suspend fun insertGoal(goal: GoalEntity): Long

    @Update
    suspend fun updateGoal(goal: GoalEntity)

    @Delete
    suspend fun deleteGoal(goal: GoalEntity)

    @Query("SELECT * FROM goal_milestones ORDER BY id ASC")
    fun observeAllMilestones(): Flow<List<GoalMilestoneEntity>>

    @Query("SELECT * FROM goal_milestones WHERE goalId = :goalId ORDER BY id ASC")
    suspend fun getMilestonesForGoalOnce(goalId: Long): List<GoalMilestoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestone(milestone: GoalMilestoneEntity): Long

    @Update
    suspend fun updateMilestone(milestone: GoalMilestoneEntity)

    @Delete
    suspend fun deleteMilestone(milestone: GoalMilestoneEntity)
}

@Dao
interface DailyRuleDao {
    @Query("SELECT * FROM daily_rules WHERE isArchived = 0 ORDER BY createdAt ASC")
    fun observeActiveRules(): Flow<List<DailyRuleEntity>>

    @Insert
    suspend fun insertRule(rule: DailyRuleEntity): Long

    @Update
    suspend fun updateRule(rule: DailyRuleEntity)

    @Query("SELECT * FROM daily_rule_logs WHERE date = :date")
    fun observeLogsForDate(date: String): Flow<List<DailyRuleLogEntity>>

    @Query("SELECT * FROM daily_rule_logs WHERE date = :date")
    suspend fun getLogsForDateOnce(date: String): List<DailyRuleLogEntity>

    @Query("SELECT * FROM daily_rule_logs WHERE date LIKE :monthPrefix || '%'")
    fun observeLogsForMonth(monthPrefix: String): Flow<List<DailyRuleLogEntity>>

    @Query("SELECT * FROM daily_rule_logs WHERE ruleId = :ruleId AND date = :date LIMIT 1")
    suspend fun getLog(ruleId: Long, date: String): DailyRuleLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: DailyRuleLogEntity): Long

    @Delete
    suspend fun deleteRule(rule: DailyRuleEntity)

    @Query("SELECT * FROM daily_rule_logs ORDER BY date DESC")
    fun observeAllRuleLogs(): Flow<List<DailyRuleLogEntity>>

    @Query("SELECT * FROM rule_check_items ORDER BY sortOrder ASC, id ASC")
    fun observeAllCheckItems(): Flow<List<RuleCheckItemEntity>>

    @Query("SELECT * FROM rule_check_items WHERE ruleId = :ruleId ORDER BY sortOrder ASC, id ASC")
    suspend fun getCheckItemsForRuleOnce(ruleId: Long): List<RuleCheckItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCheckItem(item: RuleCheckItemEntity): Long

    @Update
    suspend fun updateCheckItem(item: RuleCheckItemEntity)

    @Delete
    suspend fun deleteCheckItem(item: RuleCheckItemEntity)

    @Query("SELECT * FROM rule_check_logs WHERE date = :date")
    fun observeCheckLogsForDate(date: String): Flow<List<RuleCheckLogEntity>>

    @Query("SELECT * FROM rule_check_logs WHERE ruleId = :ruleId AND date = :date")
    suspend fun getCheckLogsForRuleDateOnce(ruleId: Long, date: String): List<RuleCheckLogEntity>

    @Query("SELECT * FROM rule_check_logs WHERE itemId = :itemId AND date = :date LIMIT 1")
    suspend fun getCheckLog(itemId: Long, date: String): RuleCheckLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckLog(log: RuleCheckLogEntity): Long
}

@Dao
interface ScriptureDao {
    @Query("SELECT * FROM scriptures WHERE isArchived = 0 ORDER BY isFavorite DESC, title ASC")
    fun observeScriptures(): Flow<List<ScriptureEntity>>

    @Insert
    suspend fun insertScripture(scripture: ScriptureEntity): Long

    @Update
    suspend fun updateScripture(scripture: ScriptureEntity)

    @Delete
    suspend fun deleteScripture(scripture: ScriptureEntity)

    @Query("SELECT * FROM scripture_logs WHERE date = :date")
    fun observeLogsForDate(date: String): Flow<List<ScriptureLogEntity>>

    @Query("SELECT * FROM scripture_logs WHERE date LIKE :monthPrefix || '%'")
    fun observeLogsForMonth(monthPrefix: String): Flow<List<ScriptureLogEntity>>

    @Query("SELECT * FROM scripture_logs WHERE scriptureId = :scriptureId AND date = :date LIMIT 1")
    suspend fun getLog(scriptureId: Long, date: String): ScriptureLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: ScriptureLogEntity): Long
}

@Dao
interface RitualDao {
    @Query("SELECT * FROM rituals WHERE isArchived = 0 ORDER BY isCompleted ASC, createdAt DESC")
    fun observeRituals(): Flow<List<RitualEntity>>

    @Insert
    suspend fun insertRitual(ritual: RitualEntity): Long

    @Update
    suspend fun updateRitual(ritual: RitualEntity)

    @Query("SELECT * FROM ritual_logs")
    fun observeAllLogs(): Flow<List<RitualLogEntity>>

    @Query("SELECT * FROM ritual_logs WHERE date = :date")
    suspend fun getLogsForDateOnce(date: String): List<RitualLogEntity>

    @Insert
    suspend fun insertLog(log: RitualLogEntity): Long

    @Update
    suspend fun updateLog(log: RitualLogEntity)

    @Delete
    suspend fun deleteLog(log: RitualLogEntity)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE isArchived = 0 ORDER BY priority ASC, createdAt DESC")
    fun observeActiveTasks(): Flow<List<TaskEntity>>

    @Insert
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("SELECT * FROM task_logs WHERE date = :date")
    fun observeLogsForDate(date: String): Flow<List<TaskLogEntity>>

    @Query("SELECT * FROM task_logs WHERE date = :date")
    suspend fun getLogsForDateOnce(date: String): List<TaskLogEntity>

    @Query("SELECT * FROM task_logs WHERE date LIKE :monthPrefix || '%'")
    fun observeLogsForMonth(monthPrefix: String): Flow<List<TaskLogEntity>>

    @Query("SELECT * FROM task_logs WHERE taskId = :taskId AND date = :date LIMIT 1")
    suspend fun getLog(taskId: Long, date: String): TaskLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: TaskLogEntity): Long
}

@Dao
interface TimeDao {
    @Query("SELECT * FROM time_categories WHERE isArchived = 0 ORDER BY sortOrder ASC")
    fun observeCategories(): Flow<List<TimeCategoryEntity>>

    @Query("SELECT * FROM time_categories WHERE isArchived = 0 ORDER BY sortOrder ASC")
    suspend fun getCategoriesOnce(): List<TimeCategoryEntity>

    @Insert
    suspend fun insertCategory(category: TimeCategoryEntity): Long

    @Query("SELECT * FROM time_entries WHERE date = :date ORDER BY startMinutesFromMidnight ASC")
    fun observeEntriesForDate(date: String): Flow<List<TimeEntryEntity>>

    @Query("SELECT * FROM time_entries WHERE date = :date ORDER BY startMinutesFromMidnight ASC")
    suspend fun getEntriesForDateOnce(date: String): List<TimeEntryEntity>

    @Query("SELECT * FROM time_entries WHERE date LIKE :monthPrefix || '%'")
    fun observeEntriesForMonth(monthPrefix: String): Flow<List<TimeEntryEntity>>

    @Insert
    suspend fun insertEntry(entry: TimeEntryEntity): Long

    @Update
    suspend fun updateEntry(entry: TimeEntryEntity)

    @Delete
    suspend fun deleteEntry(entry: TimeEntryEntity)

    @Query("SELECT * FROM active_timers WHERE id = 1 LIMIT 1")
    fun observeActiveTimer(): Flow<ActiveTimerEntity?>

    @Query("SELECT * FROM active_timers WHERE id = 1 LIMIT 1")
    suspend fun getActiveTimerOnce(): ActiveTimerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveActiveTimer(timer: ActiveTimerEntity)

    @Query("DELETE FROM active_timers WHERE id = 1")
    suspend fun clearActiveTimer()
}

@Dao
interface ReviewAndSettingsDao {
    @Query("SELECT * FROM daily_reviews WHERE date = :date LIMIT 1")
    fun observeReview(date: String): Flow<DailyReviewEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveReview(review: DailyReviewEntity)

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettingsEntity)

    @Insert
    suspend fun insertAuditLog(log: AuditLogEntity)
}


@Dao
interface RoutineDao {
    @Query("SELECT * FROM routine_items WHERE isArchived = 0 ORDER BY sortOrder ASC, id ASC")
    fun observeActiveRoutines(): Flow<List<RoutineItemEntity>>

    @Query("SELECT * FROM routine_items WHERE isArchived = 0 ORDER BY sortOrder ASC, id ASC")
    suspend fun getActiveRoutinesOnce(): List<RoutineItemEntity>

    @Query("SELECT * FROM routine_items WHERE id = :id LIMIT 1")
    suspend fun getRoutineById(id: Long): RoutineItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(item: RoutineItemEntity): Long

    @Update
    suspend fun updateRoutine(item: RoutineItemEntity)

    @Delete
    suspend fun deleteRoutine(item: RoutineItemEntity)

    @Query("SELECT * FROM routine_daily_logs WHERE date = :date")
    fun observeLogsForDate(date: String): Flow<List<RoutineDailyLogEntity>>

    @Query("SELECT * FROM routine_daily_logs WHERE date = :date")
    suspend fun getLogsForDateOnce(date: String): List<RoutineDailyLogEntity>

    @Query("SELECT * FROM routine_daily_logs ORDER BY date DESC")
    fun observeAllLogs(): Flow<List<RoutineDailyLogEntity>>

    @Query("SELECT * FROM routine_daily_logs WHERE routineItemId = :itemId AND date = :date LIMIT 1")
    suspend fun getLogOnce(itemId: Long, date: String): RoutineDailyLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: RoutineDailyLogEntity): Long

    @Query("SELECT * FROM active_routine_timer WHERE id = 1 LIMIT 1")
    fun observeActiveTimer(): Flow<ActiveRoutineTimerEntity?>

    @Query("SELECT * FROM active_routine_timer WHERE id = 1 LIMIT 1")
    suspend fun getActiveTimerOnce(): ActiveRoutineTimerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveActiveTimer(timer: ActiveRoutineTimerEntity)

    @Query("DELETE FROM active_routine_timer")
    suspend fun clearActiveTimer()

    @Query("SELECT * FROM idle_checkin_logs WHERE date = :date ORDER BY timestampMillis DESC")
    fun observeIdleLogsForDate(date: String): Flow<List<IdleCheckInLogEntity>>

    @Query("SELECT * FROM idle_checkin_logs ORDER BY timestampMillis DESC")
    fun observeAllIdleLogs(): Flow<List<IdleCheckInLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIdleLog(log: IdleCheckInLogEntity): Long

    @Delete
    suspend fun deleteIdleLog(log: IdleCheckInLogEntity)
}
