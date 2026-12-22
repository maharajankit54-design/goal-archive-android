package com.goalarchive.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.goalarchive.app.BuildConfig
import com.goalarchive.app.GoalArchiveApp
import com.goalarchive.app.data.db.*
import com.goalarchive.app.domain.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GoalArchiveApp
    val repo = app.repository

    private var lastKnownTodayIso: String = LocalDate.now().toString()
    val selectedDate = MutableStateFlow(lastKnownTodayIso)
    val selectedMonth = MutableStateFlow(YearMonth.now().toString())
    private val dbGeneration = MutableStateFlow(0)

    fun reloadDatabaseFlows() {
        dbGeneration.value = dbGeneration.value + 1
    }

    fun refreshDateIfDayRolledOver() {
        val currentToday = LocalDate.now().toString()
        if (currentToday != lastKnownTodayIso) {
            if (selectedDate.value == lastKnownTodayIso) {
                selectedDate.value = currentToday
                selectedMonth.value = YearMonth.now().toString()
            }
            lastKnownTodayIso = currentToday
        }
    }

    val settings = dbGeneration.flatMapLatest { repo.observeSettings() }.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettingsEntity())
    val activeGoals = dbGeneration.flatMapLatest { repo.observeActiveGoals() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val allMilestones = dbGeneration.flatMapLatest { repo.observeAllMilestones() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val activeRules = dbGeneration.flatMapLatest { repo.observeActiveRules() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val activeRoutines = dbGeneration.flatMapLatest { repo.observeActiveRoutines() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val allRoutineLogs = dbGeneration.flatMapLatest { repo.observeAllRoutineLogs() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val routineLogsForSelectedDate = combine(dbGeneration, selectedDate) { _, d -> d }.flatMapLatest { repo.observeRoutineLogsForDate(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val activeRoutineTimer = dbGeneration.flatMapLatest { repo.observeActiveRoutineTimer() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val idleLogsForSelectedDate = combine(dbGeneration, selectedDate) { _, d -> d }.flatMapLatest { repo.observeIdleLogsForDate(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val allIdleLogs = dbGeneration.flatMapLatest { repo.observeAllIdleLogs() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun safeDbAction(
        successMsg: String? = null,
        onDone: () -> Unit = {},
        block: suspend () -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = runCatching { block() }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                if (res.isSuccess) {
                    onDone()
                    if (!successMsg.isNullOrBlank()) uiMessage.tryEmit(successMsg)
                } else {
                    uiMessage.tryEmit("सेव नहीं हो सका: ${res.exceptionOrNull()?.localizedMessage ?: "पुनः प्रयास करें"}")
                }
            }
        }
    }

    fun saveRoutineItem(item: RoutineItemEntity, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val result = runCatching {
                if (isEdit) {
                    repo.updateRoutineItem(item)
                } else {
                    repo.addRoutineItem(item)
                }
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                if (result.isSuccess) {
                    onDone()
                    uiMessage.tryEmit(if (isEdit) "✅ रूटीन अपडेट हो गया" else "✅ नया डेली रूटीन सेव हो गया")
                } else {
                    uiMessage.tryEmit("रूटीन सेव नहीं हो सका: ${result.exceptionOrNull()?.localizedMessage ?: "पुनः प्रयास करें"}")
                }
            }
        }
    }

    fun startRoutineTimer(item: RoutineItemEntity, targetDate: String, isCarryOver: Boolean = false) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val targetSecs = if (item.targetMinutes <= 0) 0L else item.targetMinutes.toLong() * 60L
            runCatching {
                repo.startRoutineTimerInternal(
                    routineId = item.id,
                    title = item.title,
                    targetDate = targetDate,
                    targetSeconds = targetSecs,
                    isCarryOver = isCarryOver
                )
            }
            com.goalarchive.app.services.RoutineTimerForegroundService.startTimer(
                context = getApplication(),
                routineId = item.id,
                title = item.title,
                targetDate = targetDate,
                targetSeconds = targetSecs,
                isCarryOver = isCarryOver
            )
        }
    }

    fun pauseResumeRoutineTimer() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { repo.togglePauseRoutineTimerInternal() }
        }
    }

    fun stopAndSaveRoutineTimer() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val savedSecs = runCatching { repo.stopAndCommitRoutineTimerInternal() }.getOrDefault(0L)
            com.goalarchive.app.services.RoutineTimerForegroundService.stopServiceOnly(getApplication())
            uiMessage.tryEmit(
                if (savedSecs > 0L) "✅ रूटीन समय सेव हो गया (${RoutineEngine.formatDurationMmSs(savedSecs)})"
                else "✅ टाइमर रोक दिया गया"
            )
        }
    }

    fun saveRoutineSettings(committedMins: Int, sleepMins: Int, idleIntervalMins: Int) {
        viewModelScope.launch {
            val cur = settings.value ?: AppSettingsEntity()
            val updated = cur.copy(
                dailyCommittedTargetMinutes = committedMins.coerceIn(60, 1440),
                dailySleepTargetMinutes = sleepMins.coerceIn(0, 1440),
                idleCheckInIntervalMinutes = idleIntervalMins
            )
            repo.updateSettings(updated)
            com.goalarchive.app.services.IdleAccountabilityWorker.schedule(getApplication(), updated)
            uiMessage.emit("दैनिक लक्ष्य व आइडल नोटिफिकेशन सेव हुए ✓")
        }
    }
    val scriptures = dbGeneration.flatMapLatest { repo.observeScriptures() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val rituals = dbGeneration.flatMapLatest { repo.observeRituals() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val allRitualLogs = dbGeneration.flatMapLatest { repo.observeAllRitualLogs() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val activeTasks = dbGeneration.flatMapLatest { repo.observeActiveTasks() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val timeCategories = dbGeneration.flatMapLatest { repo.observeCategories() }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val activeTimer = dbGeneration.flatMapLatest { repo.observeActiveTimer() }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    val ruleLogsForSelectedDate = combine(dbGeneration, selectedDate) { _, d -> d }.flatMapLatest { repo.observeRuleLogsForDate(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val allRuleLogs = dbGeneration.flatMapLatest { repo.observeAllRuleLogs() }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val allRuleCheckItems = dbGeneration.flatMapLatest { repo.observeAllRuleCheckItems() }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val ruleCheckLogsForSelectedDate = combine(dbGeneration, selectedDate) { _, d -> d }.flatMapLatest { repo.observeRuleCheckLogsForDate(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun toggleThemeQuick() {
        viewModelScope.launch {
            val cur = settings.value ?: AppSettingsEntity()
            val next = if (cur.themeMode == "ROYAL_LIGHT") "ROYAL_DARK" else "ROYAL_LIGHT"
            repo.updateSettings(cur.copy(themeMode = next))
            uiMessage.emit(if (next == "ROYAL_DARK") "Royal Dark थीम सक्रिय" else "Royal Light थीम सक्रिय")
        }
    }

    fun calculateSevenDayConsistency(upToDate: String): Int {
        val active = activeRules.value.filter { !it.isPaused }
        if (active.isEmpty()) return 0
        val end = runCatching { LocalDate.parse(upToDate) }.getOrElse { LocalDate.now() }
        val dates = (0L..6L).map { end.minusDays(it).toString() }.toSet()
        val okCount = allRuleLogs.value.count { it.date in dates && it.status == TaskStatus.OK.name }
        return ((okCount * 100) / (active.size * 7)).coerceIn(0, 100)
    }

    fun getLast7DayStatusesForRule(ruleId: Long, upToDate: String): List<Pair<String, TaskStatus>> {
        val end = runCatching { LocalDate.parse(upToDate) }.getOrElse { LocalDate.now() }
        val logsMap = allRuleLogs.value.filter { it.ruleId == ruleId }.associateBy { it.date }
        return (6L downTo 0L).map { offset ->
            val d = end.minusDays(offset).toString()
            d to TaskStatus.fromString(logsMap[d]?.status)
        }
    }

    fun calculateRuleStreak(ruleId: Long, upToDate: String): Int {
        val okDates = allRuleLogs.value
            .filter { it.ruleId == ruleId && it.status == TaskStatus.OK.name }
            .map { it.date }
            .toSet()
        var streak = 0
        var cursor = runCatching { LocalDate.parse(upToDate) }.getOrElse { LocalDate.now() }
        if (cursor.toString() !in okDates) {
            cursor = cursor.minusDays(1)
        }
        while (cursor.toString() in okDates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
    val scriptureLogsForSelectedDate = combine(dbGeneration, selectedDate) { _, d -> d }.flatMapLatest { repo.observeScriptureLogsForDate(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val taskLogsForSelectedDate = combine(dbGeneration, selectedDate) { _, d -> d }.flatMapLatest { repo.observeTaskLogsForDate(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val timeEntriesForSelectedDate = combine(dbGeneration, selectedDate) { _, d -> d }.flatMapLatest { repo.observeTimeEntriesForDate(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val dailyReview = combine(dbGeneration, selectedDate) { _, d -> d }.flatMapLatest { repo.observeReview(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val uiMessage = MutableSharedFlow<String>(extraBufferCapacity = 32)

    val monthlyReport: StateFlow<MonthlyReportSummary> = combine(
        selectedMonth,
        combine(dbGeneration, selectedMonth) { _, m -> m }.flatMapLatest { repo.observeRuleLogsForMonth(it) },
        combine(dbGeneration, selectedMonth) { _, m -> m }.flatMapLatest { repo.observeScriptureLogsForMonth(it) },
        combine(dbGeneration, selectedMonth) { _, m -> m }.flatMapLatest { repo.observeTaskLogsForMonth(it) },
        combine(dbGeneration, selectedMonth) { _, m -> m }.flatMapLatest { repo.observeTimeEntriesForMonth(it) },
        allRitualLogs,
        timeCategories
    ) { values ->
        val month = values[0] as String
        @Suppress("UNCHECKED_CAST")
        val rLogs = values[1] as List<DailyRuleLogEntity>
        @Suppress("UNCHECKED_CAST")
        val sLogs = values[2] as List<ScriptureLogEntity>
        @Suppress("UNCHECKED_CAST")
        val tLogs = values[3] as List<TaskLogEntity>
        @Suppress("UNCHECKED_CAST")
        val timeEntries = values[4] as List<TimeEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val ritLogs = values[5] as List<RitualLogEntity>
        @Suppress("UNCHECKED_CAST")
        val cats = values[6] as List<TimeCategoryEntity>

        val monthRitLogs = ritLogs.filter { it.date.startsWith(month) }
        val hasData = rLogs.isNotEmpty() || sLogs.isNotEmpty() || tLogs.isNotEmpty() || timeEntries.isNotEmpty() || monthRitLogs.isNotEmpty()

        val catMap = cats.associateBy { it.id }
        val catHours = mutableMapOf<String, Float>()
        timeEntries.groupBy { it.categoryId }.forEach { (catId, list) ->
            val name = catMap[catId]?.name ?: "अन्य"
            catHours[name] = list.sumOf { it.durationMinutes } / 60f
        }

        val loggedByDay = timeEntries.groupBy { it.date }.mapValues { (_, list) ->
            TimeAccountingEngine.calculateDailyLoggedMinutes(
                list.map { TimeSlot(it.id, it.categoryId, it.startMinutesFromMidnight, it.endMinutesFromMidnight) }
            )
        }
        val totalLoggedMins = loggedByDay.values.sum()
        val daysWithTime = loggedByDay.size.coerceAtLeast(1)
        val totalUnloggedMins = (daysWithTime * 1440) - totalLoggedMins

        val ym = runCatching { YearMonth.parse(month) }.getOrElse { YearMonth.now() }
        val today = LocalDate.now()
        val calendarDays = (1..ym.lengthOfMonth()).map { day ->
            val d = ym.atDay(day)
            val dStr = d.toString()
            if (d.isAfter(today)) {
                CalendarDayStatus(dStr, day, "NONE")
            } else {
                val dayStatuses = rLogs.filter { it.date == dStr }.map { it.status } +
                    sLogs.filter { it.date == dStr }.map { it.status } +
                    tLogs.filter { it.date == dStr }.map { it.status }
                val st = when {
                    dayStatuses.isEmpty() -> "NONE"
                    dayStatuses.all { it == TaskStatus.OK.name } -> "OK"
                    dayStatuses.any { it == TaskStatus.MISSED.name } && dayStatuses.none { it == TaskStatus.OK.name } -> "MISSED"
                    else -> "PARTIAL"
                }
                CalendarDayStatus(dStr, day, st)
            }
        }

        val allStatuses = rLogs.map { it.status } + sLogs.map { it.status } + tLogs.map { it.status }
        MonthlyReportSummary(
            monthPrefix = month,
            hasData = hasData,
            rulesCompletedDays = rLogs.filter { it.status == TaskStatus.OK.name }.map { it.date }.distinct().size,
            scriptureCompletedDays = sLogs.filter { it.status == TaskStatus.OK.name }.map { it.date }.distinct().size,
            totalJapCount = monthRitLogs.fold(0L) { acc, l -> acc + l.actualCount.toLong() },
            okCount = allStatuses.count { it == TaskStatus.OK.name },
            missedCount = allStatuses.count { it == TaskStatus.MISSED.name },
            notMarkedCount = allStatuses.count { it == TaskStatus.NOT_MARKED.name || it == TaskStatus.PENDING.name },
            categoryHours = catHours,
            totalLoggedHours = totalLoggedMins / 60f,
            totalUnloggedHours = totalUnloggedMins.coerceAtLeast(0) / 60f,
            calendarDays = calendarDays
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        MonthlyReportSummary(YearMonth.now().toString(), false, 0, 0, 0L, 0, 0, 0, emptyMap(), 0f, 0f)
    )

    fun notifyUser(msg: String) {
        viewModelScope.launch { uiMessage.emit(msg) }
    }

    fun copyAttachmentToPersistentStorage(uri: Uri): Triple<String, String, String>? {
        return runCatching {
            val cr = app.contentResolver
            val mime = cr.getType(uri) ?: "application/pdf"
            var displayName = "document_${System.currentTimeMillis()}"
            cr.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) displayName = cursor.getString(idx)
            }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._\\-\u0900-\u097F]"), "_")
            val dir = File(app.filesDir, "attachments").apply { mkdirs() }
            val dest = File(dir, "${System.currentTimeMillis()}_$safeName")
            cr.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            Triple(dest.absolutePath, displayName, mime)
        }.getOrNull()
    }

    fun openAttachment(path: String, mime: String?) {
        val file = File(path)
        if (!file.exists()) {
            notifyUser("संलग्न फ़ाइल नहीं मिली।")
            return
        }
        val uri = FileProvider.getUriForFile(app, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { app.startActivity(intent) }.onFailure {
            notifyUser("इस फ़ाइल को खोलने के लिए उपयुक्त viewer नहीं मिला।")
        }
    }
}
