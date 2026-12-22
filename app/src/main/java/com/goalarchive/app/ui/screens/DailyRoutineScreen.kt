package com.goalarchive.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goalarchive.app.data.db.ActiveRoutineTimerEntity
import com.goalarchive.app.data.db.RoutineDailyLogEntity
import com.goalarchive.app.data.db.RoutineItemEntity
import com.goalarchive.app.domain.RoutineEngine
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.EmptyStateCard
import com.goalarchive.app.ui.components.SectionCard
import com.goalarchive.app.ui.components.StatPillTile
import com.goalarchive.app.ui.components.TopCalendarStrip
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import com.goalarchive.app.ui.theme.StatusMissedRed
import com.goalarchive.app.ui.theme.StatusOkGreen
import com.goalarchive.app.ui.theme.StatusPendingAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class StarterRoutineTpl(
    val title: String,
    val category: String,
    val mode: String,
    val minutes: Int
)

private val STARTER_ROUTINES = listOf(
    StarterRoutineTpl("संगीत / गायन रियाज़", "संगीत/रियाज़", "TIMER", 60),
    StarterRoutineTpl("संध्या व जप / अनुष्ठान", "साधना", "TIMER", 45),
    StarterRoutineTpl("ज्योतिष अध्ययन व स्वाध्याय", "अध्ययन", "TIMER", 120),
    StarterRoutineTpl("YouTube / कंटेंट निर्माण", "काम", "TIMER", 120),
    StarterRoutineTpl("स्नान, तिलक व दीप प्रज्वलन", "नित्यकर्म", "QUICK_TICK", 15)
)

@Composable
fun LiveActiveTimerBanner(
    timer: ActiveRoutineTimerEntity,
    onPauseResume: () -> Unit,
    onStopSave: () -> Unit
) {
    val tokens = LocalGoalArchiveTokens.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(timer.id, timer.isPaused, timer.startedAtEpochMillis) {
        while (!timer.isPaused) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val elapsed = if (timer.isPaused) timer.accumulatedSeconds
    else timer.accumulatedSeconds + ((nowMillis - timer.startedAtEpochMillis) / 1000L).coerceAtLeast(0L)
    val isUnlimited = timer.targetSeconds <= 0L
    val targetMins = if (isUnlimited) 0 else (timer.targetSeconds / 60L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
    val pct = if (isUnlimited) 0 else RoutineEngine.calculateItemPercent(elapsed, targetMins)
    val rem = if (isUnlimited) 0L else RoutineEngine.calculateRemainingSeconds(elapsed, targetMins)
    val bonus = if (isUnlimited) 0L else RoutineEngine.calculateOvertimeBonusSeconds(elapsed, targetMins)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = tokens.accentGold.copy(alpha = 0.14f)),
        border = BorderStroke(1.5.dp, tokens.accentGold)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (timer.isCarryOverMode) "⏱️ कल का शेष चल रहा है" else if (timer.isPaused) "⏸ टाइमर विराम पर" else "⏱️ लाइव टाइमर (नोटिफिकेशन बार सक्रिय)",
                        fontSize = 11.sp,
                        color = tokens.accentGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(timer.routineTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = RoutineEngine.formatDurationMmSs(elapsed),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (bonus > 0) StatusOkGreen else tokens.accentGold
                )
            }
            LinearProgressIndicator(
                progress = { (pct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                color = if (bonus > 0) StatusOkGreen else tokens.accentGold,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isUnlimited -> "∞ अनलिमिटेड मोड • समय सीमा नहीं"
                        bonus > 0 -> "100% पूर्ण! +${RoutineEngine.formatDurationMmSs(bonus)} एक्स्ट्रा बोनस"
                        else -> "$pct% पूर्ण • शेष: ${RoutineEngine.formatDurationMmSs(rem)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!isUnlimited && pct >= 100) {
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        OutlinedButton(
                            onClick = { com.goalarchive.app.services.RoutineTimerForegroundService.dismissAlarm(ctx) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("🔇 चुप", fontSize = 12.sp)
                        }
                    }
                    FilledTonalButton(onClick = onPauseResume, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Icon(if (timer.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (timer.isPaused) "जारी" else "विराम", fontSize = 12.sp)
                    }
                    Button(
                        onClick = onStopSave,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusOkGreen),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("रोकें व सेव", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyRoutineScreen(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val tokens = LocalGoalArchiveTokens.current

    val selectedDate by vm.selectedDate.collectAsState()
    val settings by vm.settings.collectAsState()
    val routines by vm.activeRoutines.collectAsState()
    val todayLogs by vm.routineLogsForSelectedDate.collectAsState()
    val allLogs by vm.allRoutineLogs.collectAsState()
    val activeTimer by vm.activeRoutineTimer.collectAsState()

    var showAddSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<RoutineItemEntity?>(null) }
    var showTargetDialog by remember { mutableStateOf(false) }

    val committedTargetMins = settings?.dailyCommittedTargetMinutes ?: 600
    val logByItemId = remember(todayLogs) { todayLogs.associateBy { it.routineItemId } }
    val plannedTimerMins = remember(routines) { routines.filter { !it.isPaused && it.mode == "TIMER" }.sumOf { it.targetMinutes } }
    val totalActualSecsToday = remember(todayLogs) { todayLogs.sumOf { it.actualSeconds } }
    val totalBonusSecsToday = remember(todayLogs) { todayLogs.sumOf { it.bonusSeconds } }
    val dailyLoadingPct = RoutineEngine.calculateDailyLoadingPercent(totalActualSecsToday, committedTargetMins)

    // Yesterday's 1-day Carry-Over Backlog
    val yesterdayIso = remember(selectedDate) {
        runCatching { LocalDate.parse(selectedDate).minusDays(1).toString() }
            .getOrElse { LocalDate.now().minusDays(1).toString() }
    }
    val yesterdayLogsByItem = remember(allLogs, yesterdayIso) {
        allLogs.filter { it.date == yesterdayIso }.associateBy { it.routineItemId }
    }
    val carryOverItems = remember(routines, yesterdayLogsByItem) {
        routines.filter { !it.isPaused && it.mode == "TIMER" && it.targetMinutes > 0 }.mapNotNull { item ->
            val yLog = yesterdayLogsByItem[item.id]
            val doneSec = (yLog?.actualSeconds ?: 0L) + (yLog?.carryOverCompletedSeconds ?: 0L)
            val targetSec = item.targetMinutes * 60L
            if (yLog != null && doneSec < targetSec) {
                Triple(item, doneSec, targetSec - doneSec)
            } else null
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editingItem = null; showAddSheet = true },
                containerColor = tokens.accentGold,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("नया रूटीन", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("डेली रूटीन व लाइव टाइमर", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "24 घंटे में से तय काम का सख्त टाइमर हिसाब",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { showTargetDialog = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("लक्ष्य: ${RoutineEngine.formatMinutesToHrMin(committedTargetMins)}", fontSize = 12.sp)
                    }
                }
            }

            // TOP CALENDAR STRIP
            item {
                TopCalendarStrip(
                    selectedDateIso = selectedDate,
                    onSelectDate = { vm.selectedDate.value = it }
                )
            }

            // LIVE ACTIVE TIMER BANNER
            activeTimer?.let { t ->
                item {
                    LiveActiveTimerBanner(
                        timer = t,
                        onPauseResume = { vm.pauseResumeRoutineTimer() },
                        onStopSave = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.stopAndSaveRoutineTimer()
                        }
                    )
                }
            }

            // DAILY LOADING-BAR PERCENTAGE & TARGET VS PLANNED CARD
            item {
                val actualMins = (totalActualSecsToday / 60L).toInt()
                val remMins = (committedTargetMins - actualMins).coerceAtLeast(0)
                val bonusMins = (totalBonusSecsToday / 60L).toInt()
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("आज का लोडिंग बार", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "$dailyLoadingPct% लोड",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (dailyLoadingPct >= 90) StatusOkGreen else tokens.accentGold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (dailyLoadingPct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)),
                            color = if (dailyLoadingPct >= 90) StatusOkGreen else tokens.accentGold,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatPillTile(RoutineEngine.formatMinutesToHrMin(actualMins), "पूर्ण काम", StatusOkGreen, Modifier.weight(1f))
                            StatPillTile(RoutineEngine.formatMinutesToHrMin(remMins), "शेष लक्ष्य", StatusPendingAmber, Modifier.weight(1f))
                            StatPillTile("+${bonusMins} मि", "⭐ बोनस", tokens.accentGold, Modifier.weight(1f))
                        }
                        val freeSlotMins = (committedTargetMins - plannedTimerMins).coerceAtLeast(0)
                        Text(
                            text = "दैनिक लक्ष्य: ${RoutineEngine.formatMinutesToHrMin(committedTargetMins)} • आवंटित: ${RoutineEngine.formatMinutesToHrMin(plannedTimerMins)} • खाली: ${RoutineEngine.formatMinutesToHrMin(freeSlotMins)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // YESTERDAY'S 1-DAY CARRY-OVER / EXTRA BONUS STRIP
            if (carryOverItems.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = StatusPendingAmber.copy(alpha = 0.12f)),
                        border = BorderStroke(1.dp, StatusPendingAmber.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("⭐ कल का शेष कार्य (Carry-Over / एक्स्ट्रा बोनस)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StatusPendingAmber)
                            carryOverItems.forEach { (item, doneSec, remSec) ->
                                val remMins = ((remSec + 59L) / 60L).toInt().coerceAtLeast(1)
                                val yPct = RoutineEngine.calculateItemPercent(doneSec, item.targetMinutes)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text("कल $yPct% हुआ था • $remMins मि. शेष", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            vm.startRoutineTimer(item, yesterdayIso, isCarryOver = true)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("$remMins मि. पूरा करें", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // EMPTY STATE WITH 1-TAP STARTER TEMPLATES
            if (routines.isEmpty()) {
                item {
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("अपना डेली रूटीन 1 टैप में शुरू करें", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("नीचे किसी भी काम पर टैप करके सीधे जोड़ें, या '+ नया रूटीन' से अपना कस्टम रूटीन बनाएं:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            STARTER_ROUTINES.forEach { tpl ->
                                OutlinedCard(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        scope.launch {
                                            vm.repo.addRoutineItem(
                                                RoutineItemEntity(
                                                    title = tpl.title,
                                                    category = tpl.category,
                                                    mode = tpl.mode,
                                                    targetMinutes = tpl.minutes
                                                )
                                            )
                                            vm.uiMessage.emit("'${tpl.title}' रूटीन में जोड़ा गया")
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(tpl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                if (tpl.mode == "TIMER") "⏱️ टाइमर मोड • लक्ष्य: ${tpl.minutes} मि." else "✅ क्विक-टिक मोड",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.accentGold
                                            )
                                        }
                                        Icon(Icons.Default.AddCircleOutline, contentDescription = "जोड़ें", tint = tokens.accentGold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(routines, key = { it.id }) { item ->
                    val log = logByItemId[item.id]
                    val isRunningThis = activeTimer?.routineItemId == item.id && activeTimer?.targetDate == selectedDate
                    RoutineItemCard(
                        item = item,
                        log = log,
                        isRunningThis = isRunningThis,
                        onStartTimer = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.startRoutineTimer(item, selectedDate, isCarryOver = false)
                        },
                        onStopTimer = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.stopAndSaveRoutineTimer()
                        },
                        onQuickTick = { done ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { vm.repo.toggleQuickTickRoutine(item, selectedDate, done) }
                        },
                        onEdit = { editingItem = item; showAddSheet = true },
                        onDelete = {
                            scope.launch {
                                vm.repo.deleteRoutineItem(item)
                                vm.uiMessage.emit("रूटीन हटाया गया")
                            }
                        }
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        AddOrEditRoutineSheet(
            initial = editingItem,
            onDismiss = { showAddSheet = false },
            onSave = { entity ->
                vm.saveRoutineItem(entity, isEdit = editingItem != null) {
                    showAddSheet = false
                }
            }
        )
    }

    if (showTargetDialog) {
        var hoursText by remember { mutableStateOf((committedTargetMins / 60).toString()) }
        var sleepText by remember { mutableStateOf(((settings?.dailySleepTargetMinutes ?: 480) / 60).toString()) }
        var idleInterval by remember { mutableIntStateOf(settings?.idleCheckInIntervalMinutes ?: 60) }
        AlertDialog(
            onDismissRequest = { showTargetDialog = false },
            title = { Text("दैनिक लक्ष्य व आइडल चेक-इन") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { hoursText = it.filter(Char::isDigit) },
                        label = { Text("रोज़ काम के तय घंटे (जैसे: 10)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = sleepText,
                        onValueChange = { sleepText = it.filter(Char::isDigit) },
                        label = { Text("नींद के घंटे (जैसे: 8)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Text("टाइमर बंद होने पर 'क्या कर रहे हैं?' नोटिफिकेशन:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(60 to "1 घंटा", 30 to "30 मि.", 0 to "बंद").forEach { (mins, lbl) ->
                            FilterChip(selected = idleInterval == mins, onClick = { idleInterval = mins }, label = { Text(lbl) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val h = (hoursText.toIntOrNull() ?: 10).coerceIn(1, 24)
                    val s = (sleepText.toIntOrNull() ?: 8).coerceIn(0, 24)
                    vm.saveRoutineSettings(h * 60, s * 60, idleInterval)
                    showTargetDialog = false
                }) { Text("सेव करें") }
            },
            dismissButton = { TextButton(onClick = { showTargetDialog = false }) { Text("रद्द") } }
        )
    }
}

@Composable
fun RoutineItemCard(
    item: RoutineItemEntity,
    log: RoutineDailyLogEntity?,
    isRunningThis: Boolean,
    onStartTimer: () -> Unit,
    onStopTimer: () -> Unit,
    onQuickTick: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalGoalArchiveTokens.current
    var showMenu by remember { mutableStateOf(false) }

    val actualSec = log?.actualSeconds ?: 0L
    val isUnlimited = item.mode == "TIMER" && item.targetMinutes <= 0
    val pct = when {
        item.mode == "QUICK_TICK" -> if (log?.isQuickTickDone == true) 100 else 0
        isUnlimited -> if (actualSec > 0L) 100 else 0
        else -> RoutineEngine.calculateItemPercent(actualSec, item.targetMinutes)
    }
    val doneMins = (actualSec / 60L).toInt()
    val remMins = if (isUnlimited) 0 else (item.targetMinutes - doneMins).coerceAtLeast(0)
    val isCompleted = if (isUnlimited) actualSec > 0L else pct >= 100

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardRadiusDp.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isRunningThis) 1.5.dp else 1.dp,
            color = when {
                isRunningThis -> tokens.accentGold
                isCompleted -> StatusOkGreen.copy(alpha = 0.55f)
                else -> tokens.cardBorder
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (item.mode == "QUICK_TICK") {
                    IconButton(onClick = { onQuickTick(!isCompleted) }, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = "टिक",
                            tint = if (isCompleted) StatusOkGreen else tokens.accentGold,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else {
                    FilledIconButton(
                        onClick = { if (isRunningThis) onStopTimer() else onStartTimer() },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isRunningThis) StatusMissedRed else if (isCompleted) StatusOkGreen else tokens.accentGold,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = if (isRunningThis) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = if (isRunningThis) "रोकें" else "टाइमर शुरू करें"
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (isCompleted && item.mode == "QUICK_TICK") TextDecoration.LineThrough else TextDecoration.None
                    )
                    val subtitle = when {
                        item.mode == "QUICK_TICK" -> "${item.category} • क्विक-टिक • ${if (isCompleted) "पूर्ण ✓" else "बाकी"}"
                        isUnlimited && actualSec > 0L -> "${item.category} • ∞ अनलिमिटेड • दर्ज: ${RoutineEngine.formatDurationMmSs(actualSec)}"
                        isUnlimited -> "${item.category} • ∞ अनलिमिटेड टाइमर (शुरू नहीं)"
                        isCompleted -> "${item.category} • 100% पूर्ण (${RoutineEngine.formatDurationMmSs(actualSec)} / ${item.targetMinutes} मि.)"
                        actualSec > 0L -> "${item.category} • $pct% पूर्ण (${RoutineEngine.formatDurationMmSs(actualSec)} / ${item.targetMinutes} मि. • $remMins मि. शेष)"
                        else -> "${item.category} • लक्ष्य: ${item.targetMinutes} मि. • 0% (शुरू नहीं)"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCompleted) StatusOkGreen else if (doneMins > 0) tokens.accentGold else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "विकल्प", modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(text = { Text("संपादित करें") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { showMenu = false; onEdit() })
                        DropdownMenuItem(text = { Text("हटाएं", color = StatusMissedRed) }, leadingIcon = { Icon(Icons.Default.Delete, null, tint = StatusMissedRed) }, onClick = { showMenu = false; onDelete() })
                    }
                }
            }

            if (item.mode == "TIMER") {
                LinearProgressIndicator(
                    progress = { (pct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = if (isCompleted) StatusOkGreen else tokens.accentGold,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddOrEditRoutineSheet(
    initial: RoutineItemEntity?,
    onDismiss: () -> Unit,
    onSave: (RoutineItemEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initial?.id) { mutableStateOf(initial?.title ?: "") }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "साधना") }
    var mode by remember(initial?.id) { mutableStateOf(initial?.mode ?: "TIMER") }
    var isUnlimited by remember(initial?.id) { mutableStateOf(initial != null && initial.mode == "TIMER" && initial.targetMinutes <= 0) }
    var targetMinsText by remember(initial?.id) {
        mutableStateOf(
            if (initial != null && initial.targetMinutes > 0) initial.targetMinutes.toString() else "30"
        )
    }
    var showTitleError by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (initial == null) "नया डेली रूटीन आइटम" else "रूटीन संपादित करें",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (showTitleError && it.isNotBlank()) showTitleError = false
                },
                label = { Text("कार्य का नाम (जैसे: संगीत रियाज़, गीता पाठ)") },
                isError = showTitleError,
                supportingText = if (showTitleError) {
                    { Text("कृपया पहले कार्य का नाम लिखें") }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "TIMER", onClick = { mode = "TIMER" }, label = { Text("⏱️ टाइमर मोड") })
                FilterChip(selected = mode == "QUICK_TICK", onClick = { mode = "QUICK_TICK" }, label = { Text("✅ 1-टैप टिक मोड") })
            }
            if (mode == "TIMER") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("समय सीमा (1 मिनट से अनलिमिटेड)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FilterChip(
                        selected = isUnlimited,
                        onClick = { isUnlimited = !isUnlimited },
                        label = { Text("∞ अनलिमिटेड") }
                    )
                }
                if (!isUnlimited) {
                    OutlinedTextField(
                        value = targetMinsText,
                        onValueChange = { targetMinsText = it.filter(Char::isDigit).take(6) },
                        label = { Text("समय (मिनट में — 1 से जितना चाहें)") },
                        placeholder = { Text("उदा. 1, 15, 60, 180, 1000...") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(1, 5, 15, 30, 60, 120, 180)) { m ->
                            AssistChip(
                                onClick = {
                                    isUnlimited = false
                                    targetMinsText = m.toString()
                                },
                                label = { Text("${m} मि.") }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { isUnlimited = true },
                                label = { Text("∞ अनलिमिटेड") }
                            )
                        }
                    }
                } else {
                    Text(
                        "∞ अनलिमिटेड मोड सक्रिय — टाइमर बिना रुके चलता रहेगा, जब चाहें रोककर पूरा समय सेव करें।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("साधना", "संगीत/रियाज़", "अध्ययन", "काम", "स्वास्थ्य", "नित्यकर्म")) { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                }
            }
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        showTitleError = true
                        return@Button
                    }
                    val mins = when {
                        mode != "TIMER" -> 15
                        isUnlimited -> 0
                        else -> (targetMinsText.toIntOrNull() ?: 1).coerceIn(1, 999999)
                    }
                    val entity = initial?.copy(
                        title = cleanTitle,
                        category = category,
                        mode = mode,
                        targetMinutes = mins
                    ) ?: RoutineItemEntity(
                        title = cleanTitle,
                        category = category,
                        mode = mode,
                        targetMinutes = mins
                    )
                    onSave(entity)
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (initial == null) "रूटीन सेव करें" else "बदलाव सेव करें", fontWeight = FontWeight.Bold)
            }
        }
    }
}
