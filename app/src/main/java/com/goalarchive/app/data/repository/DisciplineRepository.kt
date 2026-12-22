package com.goalarchive.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.goalarchive.app.data.db.*
import com.goalarchive.app.domain.TaskStatus
import com.goalarchive.app.domain.TimeAccountingEngine
import com.goalarchive.app.domain.TimeSlot
import java.io.File
import java.time.ZoneId

class DisciplineRepository(private val context: Context) {
    private val db: AppDatabase
        get() = AppDatabase.getInstance(context)

    fun observeActiveGoals() = db.goalDao().observeActiveGoals()
    suspend fun addGoal(goal: GoalEntity) = db.goalDao().insertGoal(goal)
    suspend fun updateGoal(goal: GoalEntity) = db.goalDao().updateGoal(goal.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteGoal(goal: GoalEntity) = db.goalDao().deleteGoal(goal)
    fun observeAllMilestones() = db.goalDao().observeAllMilestones()

    suspend fun addMilestone(goal: GoalEntity, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        db.withTransaction {
            db.goalDao().insertMilestone(GoalMilestoneEntity(goalId = goal.id, title = clean))
            recalculateGoalProgressLocked(goal)
        }
    }

    suspend fun toggleMilestone(goal: GoalEntity, milestone: GoalMilestoneEntity, completed: Boolean) {
        db.withTransaction {
            db.goalDao().updateMilestone(milestone.copy(isCompleted = completed, updatedAt = System.currentTimeMillis()))
            recalculateGoalProgressLocked(goal)
        }
    }

    suspend fun deleteMilestone(goal: GoalEntity, milestone: GoalMilestoneEntity) {
        db.withTransaction {
            db.goalDao().deleteMilestone(milestone)
            recalculateGoalProgressLocked(goal)
        }
    }

    private suspend fun recalculateGoalProgressLocked(goal: GoalEntity) {
        val list = db.goalDao().getMilestonesForGoalOnce(goal.id)
        if (list.isNotEmpty()) {
            val pct = (list.count { it.isCompleted } * 100) / list.size
            db.goalDao().updateGoal(
                goal.copy(progressPercent = pct, isCompleted = pct == 100, updatedAt = System.currentTimeMillis())
            )
        }
    }

    fun observeActiveRules() = db.dailyRuleDao().observeActiveRules()
    fun observeRuleLogsForDate(date: String) = db.dailyRuleDao().observeLogsForDate(date)
    fun observeRuleLogsForMonth(monthPrefix: String) = db.dailyRuleDao().observeLogsForMonth(monthPrefix)
    suspend fun addRule(rule: DailyRuleEntity) = db.dailyRuleDao().insertRule(rule)
    suspend fun updateRule(rule: DailyRuleEntity) = db.dailyRuleDao().updateRule(rule.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteRule(rule: DailyRuleEntity) = db.dailyRuleDao().deleteRule(rule)
    fun observeAllRuleLogs() = db.dailyRuleDao().observeAllRuleLogs()
    fun observeAllRuleCheckItems() = db.dailyRuleDao().observeAllCheckItems()
    fun observeRuleCheckLogsForDate(date: String) = db.dailyRuleDao().observeCheckLogsForDate(date)

    suspend fun addRuleWithCheckItems(rule: DailyRuleEntity, subItems: List<String>): Long {
        return db.withTransaction {
            val ruleId = db.dailyRuleDao().insertRule(rule)
            subItems.map { it.trim() }.filter { it.isNotEmpty() }.forEachIndexed { idx, title ->
                db.dailyRuleDao().insertCheckItem(
                    RuleCheckItemEntity(ruleId = ruleId, title = title, sortOrder = idx)
                )
            }
            ruleId
        }
    }

    suspend fun addRuleCheckItem(ruleId: Long, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val existing = db.dailyRuleDao().getCheckItemsForRuleOnce(ruleId)
        db.dailyRuleDao().insertCheckItem(
            RuleCheckItemEntity(ruleId = ruleId, title = clean, sortOrder = existing.size)
        )
    }

    suspend fun updateRuleCheckItem(item: RuleCheckItemEntity, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) db.dailyRuleDao().updateCheckItem(item.copy(title = clean))
    }

    suspend fun deleteRuleCheckItem(item: RuleCheckItemEntity) {
        db.dailyRuleDao().deleteCheckItem(item)
    }

    suspend fun toggleRuleCheckItem(ruleId: Long, itemId: Long, date: String, checked: Boolean) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            val existing = db.dailyRuleDao().getCheckLog(itemId, date)
            if (existing != null) {
                db.dailyRuleDao().upsertCheckLog(existing.copy(isChecked = checked, updatedAt = now))
            } else {
                db.dailyRuleDao().upsertCheckLog(
                    RuleCheckLogEntity(itemId = itemId, ruleId = ruleId, date = date, isChecked = checked, updatedAt = now)
                )
            }
            val items = db.dailyRuleDao().getCheckItemsForRuleOnce(ruleId)
            if (items.isNotEmpty()) {
                val logs = db.dailyRuleDao().getCheckLogsForRuleDateOnce(ruleId, date)
                val checkedIds = logs.filter { it.isChecked }.map { it.itemId }.toSet()
                val doneCount = items.count { it.id in checkedIds }
                val parentStatus = when {
                    doneCount == items.size -> TaskStatus.OK
                    doneCount > 0 -> TaskStatus.IN_PROGRESS
                    else -> TaskStatus.PENDING
                }
                val parentExisting = db.dailyRuleDao().getLog(ruleId, date)
                if (parentExisting != null) {
                    db.dailyRuleDao().upsertLog(parentExisting.copy(status = parentStatus.name, updatedAt = now))
                } else {
                    db.dailyRuleDao().upsertLog(
                        DailyRuleLogEntity(ruleId = ruleId, date = date, status = parentStatus.name, createdAt = now, updatedAt = now)
                    )
                }
            }
        }
    }

    suspend fun setRuleMissedNote(ruleId: Long, date: String, reason: String) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            val existing = db.dailyRuleDao().getLog(ruleId, date)
            if (existing != null) {
                db.dailyRuleDao().upsertLog(existing.copy(status = TaskStatus.MISSED.name, note = reason, updatedAt = now))
            } else {
                db.dailyRuleDao().upsertLog(
                    DailyRuleLogEntity(ruleId = ruleId, date = date, status = TaskStatus.MISSED.name, note = reason, createdAt = now, updatedAt = now)
                )
            }
        }
    }

    suspend fun setRuleStatusWithSubItems(ruleId: Long, date: String, newStatus: TaskStatus) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            val existing = db.dailyRuleDao().getLog(ruleId, date)
            if (existing != null) {
                if (existing.status != newStatus.name) {
                    db.settingsDao().insertAuditLog(
                        AuditLogEntity(entityType = "DAILY_RULE", entityId = ruleId, targetDate = date, oldValue = existing.status, newValue = newStatus.name)
                    )
                }
                db.dailyRuleDao().upsertLog(existing.copy(status = newStatus.name, updatedAt = now))
            } else {
                db.dailyRuleDao().upsertLog(
                    DailyRuleLogEntity(ruleId = ruleId, date = date, status = newStatus.name, createdAt = now, updatedAt = now)
                )
            }
            if (newStatus == TaskStatus.OK || newStatus == TaskStatus.PENDING) {
                val targetChecked = newStatus == TaskStatus.OK
                val items = db.dailyRuleDao().getCheckItemsForRuleOnce(ruleId)
                items.forEach { item ->
                    val log = db.dailyRuleDao().getCheckLog(item.id, date)
                    if (log != null) {
                        db.dailyRuleDao().upsertCheckLog(log.copy(isChecked = targetChecked, updatedAt = now))
                    } else {
                        db.dailyRuleDao().upsertCheckLog(
                            RuleCheckLogEntity(itemId = item.id, ruleId = ruleId, date = date, isChecked = targetChecked, updatedAt = now)
                        )
                    }
                }
            }
        }
    }

    suspend fun setRuleStatus(ruleId: Long, date: String, newStatus: TaskStatus) {
        db.withTransaction {
            val existing = db.dailyRuleDao().getLog(ruleId, date)
            val now = System.currentTimeMillis()
            if (existing != null) {
                if (existing.status != newStatus.name) {
                    db.settingsDao().insertAuditLog(
                        AuditLogEntity(entityType = "DAILY_RULE", entityId = ruleId, targetDate = date, oldValue = existing.status, newValue = newStatus.name)
                    )
                }
                db.dailyRuleDao().upsertLog(existing.copy(status = newStatus.name, updatedAt = now))
            } else {
                db.dailyRuleDao().upsertLog(
                    DailyRuleLogEntity(ruleId = ruleId, date = date, status = newStatus.name, createdAt = now, updatedAt = now)
                )
            }
        }
    }

    fun observeScriptures() = db.scriptureDao().observeScriptures()
    fun observeScriptureLogsForDate(date: String) = db.scriptureDao().observeLogsForDate(date)
    fun observeScriptureLogsForMonth(monthPrefix: String) = db.scriptureDao().observeLogsForMonth(monthPrefix)
    suspend fun addScripture(scripture: ScriptureEntity) = db.scriptureDao().insertScripture(scripture)
    suspend fun deleteScriptureWithAttachment(scripture: ScriptureEntity, deleteFile: Boolean) {
        db.scriptureDao().deleteScripture(scripture)
        if (deleteFile && !scripture.attachmentPath.isNullOrBlank()) {
            runCatching { File(scripture.attachmentPath).delete() }
        }
    }

    suspend fun setScriptureStatus(scriptureId: Long, date: String, newStatus: TaskStatus) {
        db.withTransaction {
            val existing = db.scriptureDao().getLog(scriptureId, date)
            val now = System.currentTimeMillis()
            if (existing != null) {
                db.scriptureDao().upsertLog(existing.copy(status = newStatus.name, updatedAt = now))
            } else {
                db.scriptureDao().upsertLog(
                    ScriptureLogEntity(scriptureId = scriptureId, date = date, status = newStatus.name, createdAt = now, updatedAt = now)
                )
            }
        }
    }

    fun observeRituals() = db.ritualDao().observeRituals()
    fun observeAllRitualLogs() = db.ritualDao().observeAllLogs()
    suspend fun addRitual(ritual: RitualEntity) = db.ritualDao().insertRitual(ritual)
    suspend fun logJap(ritualId: Long, date: String, count: Int, malas: Int = 0, note: String = "") {
        if (count < 0) return
        db.ritualDao().insertLog(RitualLogEntity(ritualId = ritualId, date = date, actualCount = count, malasEntered = malas, note = note))
    }
    suspend fun deleteRitualLog(log: RitualLogEntity) = db.ritualDao().deleteLog(log)

    fun observeActiveTasks() = db.taskDao().observeActiveTasks()
    fun observeTaskLogsForDate(date: String) = db.taskDao().observeLogsForDate(date)
    fun observeTaskLogsForMonth(monthPrefix: String) = db.taskDao().observeLogsForMonth(monthPrefix)
    suspend fun addTask(task: TaskEntity) = db.taskDao().insertTask(task)
    suspend fun updateTask(task: TaskEntity) = db.taskDao().updateTask(task.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteTask(task: TaskEntity) = db.taskDao().deleteTask(task)

    suspend fun setTaskStatus(taskId: Long, date: String, newStatus: TaskStatus, actualMinutes: Int? = null) {
        db.withTransaction {
            val existing = db.taskDao().getLog(taskId, date)
            val now = System.currentTimeMillis()
            val mins = actualMinutes ?: existing?.actualDurationMinutes ?: 0
            if (existing != null) {
                db.taskDao().upsertLog(existing.copy(status = newStatus.name, actualDurationMinutes = mins, updatedAt = now))
            } else {
                db.taskDao().upsertLog(
                    TaskLogEntity(taskId = taskId, date = date, status = newStatus.name, actualDurationMinutes = mins, createdAt = now, updatedAt = now)
                )
            }
        }
    }

    fun observeCategories() = db.timeDao().observeCategories()
    fun observeTimeEntriesForDate(date: String) = db.timeDao().observeEntriesForDate(date)
    fun observeTimeEntriesForMonth(monthPrefix: String) = db.timeDao().observeEntriesForMonth(monthPrefix)
    fun observeActiveTimer() = db.timeDao().observeActiveTimer()

    suspend fun startTimer(categoryId: Long, secondaryIdsCsv: String = ""): Boolean {
        if (db.timeDao().getActiveTimerOnce() != null) return false
        db.timeDao().saveActiveTimer(
            ActiveTimerEntity(id = 1, categoryId = categoryId, secondaryTagCategoryIdsCsv = secondaryIdsCsv, startedAtEpochMillis = System.currentTimeMillis())
        )
        return true
    }

    suspend fun pauseActiveTimer() {
        val timer = db.timeDao().getActiveTimerOnce() ?: return
        if (timer.isPaused) return
        val delta = (System.currentTimeMillis() - timer.startedAtEpochMillis).coerceAtLeast(0L)
        db.timeDao().saveActiveTimer(timer.copy(elapsedAccumulatedMillis = timer.elapsedAccumulatedMillis + delta, isPaused = true))
    }

    suspend fun resumeActiveTimer() {
        val timer = db.timeDao().getActiveTimerOnce() ?: return
        if (!timer.isPaused) return
        db.timeDao().saveActiveTimer(timer.copy(startedAtEpochMillis = System.currentTimeMillis(), isPaused = false))
    }

    suspend fun stopAndSaveActiveTimer(zoneId: ZoneId = ZoneId.of("Asia/Kolkata")): Int {
        val timer = db.timeDao().getActiveTimerOnce() ?: return 0
        val now = System.currentTimeMillis()
        val totalMillis = timer.elapsedAccumulatedMillis + if (!timer.isPaused) (now - timer.startedAtEpochMillis).coerceAtLeast(0L) else 0L
        if (totalMillis < 60_000L) {
            db.timeDao().clearActiveTimer()
            return 0
        }
        val segments = TimeAccountingEngine.splitAcrossMidnight(now - totalMillis, now, zoneId)
        var totalSaved = 0
        db.withTransaction {
            for (seg in segments) {
                val existing = db.timeDao().getEntriesForDateOnce(seg.date)
                    .map { TimeSlot(it.id, it.categoryId, it.startMinutesFromMidnight, it.endMinutesFromMidnight) }
                val remainingCap = TimeAccountingEngine.calculateUnloggedMinutes(TimeAccountingEngine.calculateDailyLoggedMinutes(existing))
                val capped = minOf(seg.durationMinutes, remainingCap)
                if (capped > 0) {
                    db.timeDao().insertEntry(
                        TimeEntryEntity(
                            date = seg.date,
                            categoryId = timer.categoryId,
                            secondaryTagCategoryIdsCsv = timer.secondaryTagCategoryIdsCsv,
                            startMinutesFromMidnight = seg.startMinutesFromMidnight,
                            endMinutesFromMidnight = minOf(1440, seg.startMinutesFromMidnight + capped),
                            durationMinutes = capped,
                            note = timer.note
                        )
                    )
                    totalSaved += capped
                }
            }
            db.timeDao().clearActiveTimer()
        }
        return totalSaved
    }

    suspend fun addManualTimeEntry(
        date: String,
        categoryId: Long,
        startMin: Int,
        endMin: Int,
        secondaryTagIdsCsv: String = "",
        note: String = "",
        replaceOverlaps: Boolean = false,
        attachAsSecondaryTagIfOverlap: Boolean = false
    ): Result<Unit> {
        if (startMin < 0 || endMin > 1440 || endMin <= startMin) {
            return Result.failure(IllegalArgumentException("अमान्य समय सीमा (00:00 से 24:00 के बीच चुनें)।"))
        }
        return db.withTransaction {
            val existingEntities = db.timeDao().getEntriesForDateOnce(date)
            val existingSlots = existingEntities.map { TimeSlot(it.id, it.categoryId, it.startMinutesFromMidnight, it.endMinutesFromMidnight) }
            val overlaps = TimeAccountingEngine.findOverlaps(startMin, endMin, existingSlots)

            if (overlaps.isNotEmpty()) {
                if (attachAsSecondaryTagIfOverlap) {
                    val overlapIds = overlaps.map { it.id }.toSet()
                    existingEntities.filter { it.id in overlapIds }.forEach { ent ->
                        val tags = ent.secondaryTagCategoryIdsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
                        tags.add(categoryId.toString())
                        db.timeDao().updateEntry(ent.copy(secondaryTagCategoryIdsCsv = tags.joinToString(","), updatedAt = System.currentTimeMillis()))
                    }
                    return@withTransaction Result.success(Unit)
                }
                if (!replaceOverlaps) {
                    return@withTransaction Result.failure(IllegalStateException("OVERLAP: यह समय पहले से दर्ज गतिविधि से टकराता है।"))
                }
                val overlapIds = overlaps.map { it.id }.toSet()
                existingEntities.filter { it.id in overlapIds }.forEach { db.timeDao().deleteEntry(it) }
            }

            val updatedEntities = db.timeDao().getEntriesForDateOnce(date)
            val remaining = TimeAccountingEngine.calculateUnloggedMinutes(
                TimeAccountingEngine.calculateDailyLoggedMinutes(
                    updatedEntities.map { TimeSlot(it.id, it.categoryId, it.startMinutesFromMidnight, it.endMinutesFromMidnight) }
                )
            )
            val reqDur = endMin - startMin
            if (reqDur > remaining) {
                return@withTransaction Result.failure(IllegalStateException("24 घंटे से अधिक समय नहीं जोड़ा जा सकता। शेष: ${TimeAccountingEngine.formatMinutesHi(remaining)}"))
            }
            db.timeDao().insertEntry(
                TimeEntryEntity(
                    date = date,
                    categoryId = categoryId,
                    secondaryTagCategoryIdsCsv = secondaryTagIdsCsv,
                    startMinutesFromMidnight = startMin,
                    endMinutesFromMidnight = endMin,
                    durationMinutes = reqDur,
                    note = note
                )
            )
            Result.success(Unit)
        }
    }

    suspend fun deleteTimeEntry(entry: TimeEntryEntity) = db.timeDao().deleteEntry(entry)

    fun observeReview(date: String) = db.settingsDao().observeReview(date)
    suspend fun saveReview(date: String, good: String, improve: String) {
        db.settingsDao().saveReview(DailyReviewEntity(date = date, goodNote = good, improveNote = improve, updatedAt = System.currentTimeMillis()))
    }

    fun observeSettings() = db.settingsDao().observeSettings()
    suspend fun updateSettings(settings: AppSettingsEntity) = db.settingsDao().saveSettings(settings)


    // ---------------- v5.0 UNIFIED DAILY ROUTINE, LIVE TIMER & IDLE CHECK-IN ----------------
    fun observeActiveRoutines() = db.routineDao().observeActiveRoutines()
    fun observeRoutineLogsForDate(date: String) = db.routineDao().observeLogsForDate(date)
    fun observeAllRoutineLogs() = db.routineDao().observeAllLogs()
    fun observeActiveRoutineTimer() = db.routineDao().observeActiveTimer()
    fun observeIdleLogsForDate(date: String) = db.routineDao().observeIdleLogsForDate(date)
    fun observeAllIdleLogs() = db.routineDao().observeAllIdleLogs()

    suspend fun addRoutineItem(item: RoutineItemEntity): Long = db.routineDao().insertRoutine(item)
    suspend fun updateRoutineItem(item: RoutineItemEntity) = db.routineDao().updateRoutine(item.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteRoutineItem(item: RoutineItemEntity) {
        val active = db.routineDao().getActiveTimerOnce()
        if (active != null && active.routineItemId == item.id) {
            db.routineDao().clearActiveTimer()
            com.goalarchive.app.services.RoutineTimerForegroundService.stopServiceOnly(context)
        }
        db.routineDao().deleteRoutine(item)
    }

    suspend fun toggleQuickTickRoutine(item: RoutineItemEntity, date: String, done: Boolean) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            val existing = db.routineDao().getLogOnce(item.id, date)
            val secs = if (done) item.targetMinutes * 60L else 0L
            val status = if (done) "COMPLETED" else "PENDING"
            if (existing != null) {
                db.routineDao().upsertLog(
                    existing.copy(
                        isQuickTickDone = done,
                        actualSeconds = secs,
                        status = status,
                        updatedAt = now
                    )
                )
            } else {
                db.routineDao().upsertLog(
                    RoutineDailyLogEntity(
                        routineItemId = item.id,
                        date = date,
                        targetMinutesSnapshot = item.targetMinutes,
                        actualSeconds = secs,
                        isQuickTickDone = done,
                        status = status,
                        updatedAt = now
                    )
                )
            }
        }
    }

    suspend fun startRoutineTimerInternal(
        routineId: Long,
        title: String,
        targetDate: String,
        targetSeconds: Long,
        isCarryOver: Boolean
    ) {
        if (routineId <= 0L) return
        val existingActive = db.routineDao().getActiveTimerOnce()
        // If the exact same routine timer is already active and running, keep it without resetting
        if (existingActive != null && existingActive.routineItemId == routineId && existingActive.targetDate == targetDate && existingActive.isCarryOverMode == isCarryOver) {
            return
        }
        // Strict single-timer rule: commit any other existing active timer first
        if (existingActive != null) {
            stopAndCommitRoutineTimerInternal()
        }
        val existingLog = db.routineDao().getLogOnce(routineId, targetDate)
        val alreadyLoggedSec = if (isCarryOver) {
            (existingLog?.actualSeconds ?: 0L) + (existingLog?.carryOverCompletedSeconds ?: 0L)
        } else {
            existingLog?.actualSeconds ?: 0L
        }
        db.routineDao().saveActiveTimer(
            ActiveRoutineTimerEntity(
                id = 1,
                routineItemId = routineId,
                routineTitle = title,
                targetDate = targetDate,
                targetSeconds = if (targetSeconds <= 0L) 0L else targetSeconds.coerceAtLeast(60L),
                isCarryOverMode = isCarryOver,
                startedAtEpochMillis = System.currentTimeMillis(),
                accumulatedSeconds = alreadyLoggedSec,
                isPaused = false
            )
        )
        // Reset unanswered idle ping count when user starts working
        runCatching {
            val settings = db.settingsDao().getSettingsOnce()
            if (settings != null && settings.unansweredIdlePingCount > 0) {
                db.settingsDao().saveSettings(settings.copy(unansweredIdlePingCount = 0))
            }
        }
    }

    suspend fun togglePauseRoutineTimerInternal(): ActiveRoutineTimerEntity? {
        val timer = db.routineDao().getActiveTimerOnce() ?: return null
        val now = System.currentTimeMillis()
        val updated = if (timer.isPaused) {
            timer.copy(startedAtEpochMillis = now, isPaused = false)
        } else {
            val delta = ((now - timer.startedAtEpochMillis) / 1000L).coerceAtLeast(0L)
            timer.copy(accumulatedSeconds = timer.accumulatedSeconds + delta, isPaused = true)
        }
        db.routineDao().saveActiveTimer(updated)
        return updated
    }

    suspend fun stopAndCommitRoutineTimerInternal(): Long {
        val timer = db.routineDao().getActiveTimerOnce() ?: return 0L
        val now = System.currentTimeMillis()
        val sessionDelta = if (timer.isPaused) 0L else ((now - timer.startedAtEpochMillis) / 1000L).coerceAtLeast(0L)
        val totalElapsedSec = (timer.accumulatedSeconds + sessionDelta).coerceAtLeast(0L)
        var newlyAddedSec = sessionDelta

        runCatching {
            db.withTransaction {
                val itemExists = db.routineDao().getRoutineById(timer.routineItemId) != null
                if (itemExists) {
                    val todayIso = java.time.LocalDate.now().toString()
                    val targetMins = if (timer.targetSeconds <= 0L) 0 else (timer.targetSeconds / 60L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
                    val existing = db.routineDao().getLogOnce(timer.routineItemId, timer.targetDate)
                    val prevSec = if (timer.isCarryOverMode) {
                        (existing?.actualSeconds ?: 0L) + (existing?.carryOverCompletedSeconds ?: 0L)
                    } else {
                        existing?.actualSeconds ?: 0L
                    }
                    newlyAddedSec = (totalElapsedSec - prevSec).coerceAtLeast(sessionDelta).coerceAtLeast(0L)

                    if (timer.isCarryOverMode) {
                        val baseActual = existing?.actualSeconds ?: 0L
                        val recoveredTotal = (totalElapsedSec - baseActual).coerceAtLeast(0L)
                        val newCombined = baseActual + recoveredTotal
                        val status = if (newCombined >= timer.targetSeconds) "COMPLETED" else if (newCombined > 0) "PARTIAL" else "PENDING"
                        if (existing != null) {
                            db.routineDao().upsertLog(
                                existing.copy(
                                    carryOverCompletedSeconds = recoveredTotal,
                                    status = status,
                                    updatedAt = now
                                )
                            )
                        } else {
                            db.routineDao().upsertLog(
                                RoutineDailyLogEntity(
                                    routineItemId = timer.routineItemId,
                                    date = timer.targetDate,
                                    targetMinutesSnapshot = targetMins,
                                    actualSeconds = 0L,
                                    carryOverCompletedSeconds = recoveredTotal,
                                    status = status,
                                    updatedAt = now
                                )
                            )
                        }
                        // Also credit recovered seconds as today's Extra Bonus!
                        val todayExisting = db.routineDao().getLogOnce(timer.routineItemId, todayIso)
                        if (todayExisting != null) {
                            db.routineDao().upsertLog(
                                todayExisting.copy(bonusSeconds = todayExisting.bonusSeconds + newlyAddedSec, updatedAt = now)
                            )
                        } else {
                            db.routineDao().upsertLog(
                                RoutineDailyLogEntity(
                                    routineItemId = timer.routineItemId,
                                    date = todayIso,
                                    targetMinutesSnapshot = targetMins,
                                    actualSeconds = 0L,
                                    bonusSeconds = newlyAddedSec,
                                    status = "PENDING",
                                    updatedAt = now
                                )
                            )
                        }
                    } else {
                        val isUnlimited = timer.targetSeconds <= 0L
                        val overtimeBonus = if (isUnlimited) 0L else (totalElapsedSec - timer.targetSeconds).coerceAtLeast(0L)
                        val status = when {
                            isUnlimited && totalElapsedSec > 0L -> "COMPLETED"
                            !isUnlimited && totalElapsedSec >= timer.targetSeconds -> "COMPLETED"
                            totalElapsedSec > 0L -> "PARTIAL"
                            else -> "PENDING"
                        }
                        if (existing != null) {
                            db.routineDao().upsertLog(
                                existing.copy(
                                    actualSeconds = totalElapsedSec,
                                    bonusSeconds = existing.bonusSeconds.coerceAtLeast(overtimeBonus),
                                    status = status,
                                    updatedAt = now
                                )
                            )
                        } else {
                            db.routineDao().upsertLog(
                                RoutineDailyLogEntity(
                                    routineItemId = timer.routineItemId,
                                    date = timer.targetDate,
                                    targetMinutesSnapshot = targetMins,
                                    actualSeconds = totalElapsedSec,
                                    bonusSeconds = overtimeBonus,
                                    status = status,
                                    updatedAt = now
                                )
                            )
                        }
                    }
                }
                db.routineDao().clearActiveTimer()
            }
        }.onFailure {
            // Even if transaction fails, always clear stuck active timer so user is never blocked
            runCatching { db.routineDao().clearActiveTimer() }
        }

        // Auto-sync newly completed session minutes to 24-hour Time Chart (best effort, never crashes)
        val sessionMins = ((newlyAddedSec + 30L) / 60L).toInt()
        if (sessionMins >= 1) {
            runCatching {
                val nowTime = java.time.LocalTime.now()
                val endMin = (nowTime.hour * 60 + nowTime.minute).coerceIn(1, 1440)
                val startMin = (endMin - sessionMins).coerceAtLeast(0)
                val cats = db.timeDao().getCategoriesOnce()
                val cat = cats.firstOrNull { it.name.contains("पूजा") || it.name.contains("स्वाध्याय") } ?: cats.firstOrNull()
                if (cat != null && endMin > startMin) {
                    addManualTimeEntry(
                        date = java.time.LocalDate.now().toString(),
                        categoryId = cat.id,
                        startMin = startMin,
                        endMin = endMin,
                        note = "डेली रूटीन: ${timer.routineTitle} (${sessionMins} मि.)",
                        attachAsSecondaryTagIfOverlap = true
                    )
                }
            }
        }
        return totalElapsedSec
    }

    suspend fun logIdleActivity(date: String, durationMinutes: Int, tag: String, note: String = "") {
        db.withTransaction {
            db.routineDao().insertIdleLog(
                IdleCheckInLogEntity(
                    date = date,
                    durationMinutes = durationMinutes.coerceAtLeast(5),
                    activityTag = tag,
                    note = note.trim()
                )
            )
            val settings = db.settingsDao().getSettingsOnce()
            if (settings != null && settings.unansweredIdlePingCount > 0) {
                db.settingsDao().saveSettings(settings.copy(unansweredIdlePingCount = 0))
            }
        }
    }

    suspend fun deleteIdleLog(log: IdleCheckInLogEntity) = db.routineDao().deleteIdleLog(log)

}
