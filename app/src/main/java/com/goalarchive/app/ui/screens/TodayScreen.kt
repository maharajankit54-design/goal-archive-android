package com.goalarchive.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goalarchive.app.R
import com.goalarchive.app.data.db.TaskEntity
import com.goalarchive.app.domain.*
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.*
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import com.goalarchive.app.ui.theme.StatusMissedRed
import com.goalarchive.app.ui.theme.StatusOkGreen
import com.goalarchive.app.ui.theme.StatusPendingAmber
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    vm: MainViewModel,
    onOpenDrawer: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenRoutine: () -> Unit,
    onOpenSadhana: () -> Unit,
    onOpenAnalytics: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val tokens = LocalGoalArchiveTokens.current

    val selectedDate by vm.selectedDate.collectAsState()
    val settings by vm.settings.collectAsState()
    val routines by vm.activeRoutines.collectAsState()
    val todayRoutineLogs by vm.routineLogsForSelectedDate.collectAsState()
    val activeRoutineTimer by vm.activeRoutineTimer.collectAsState()
    val tasks by vm.activeTasks.collectAsState()
    val taskLogs by vm.taskLogsForSelectedDate.collectAsState()

    var showIdleCatchUpDialog by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }

    val committedTargetMins = settings?.dailyCommittedTargetMinutes ?: 600
    val routineLogById = remember(todayRoutineLogs) { todayRoutineLogs.associateBy { it.routineItemId } }
    val taskLogById = remember(taskLogs) { taskLogs.associateBy { it.taskId } }

    val totalActualSecsToday = remember(todayRoutineLogs) { todayRoutineLogs.sumOf { it.actualSeconds } }
    val totalBonusSecsToday = remember(todayRoutineLogs) { todayRoutineLogs.sumOf { it.bonusSeconds } }
    val actualMins = (totalActualSecsToday / 60L).toInt()
    val remMins = (committedTargetMins - actualMins).coerceAtLeast(0)
    val bonusMins = (totalBonusSecsToday / 60L).toInt()
    val dailyPct = RoutineEngine.calculateDailyLoadingPercent(totalActualSecsToday, committedTargetMins)

    val activeRoutinesList = remember(routines) { routines.filter { !it.isPaused } }
    val nextUpRoutine = remember(activeRoutinesList, routineLogById) {
        activeRoutinesList.firstOrNull { item ->
            val log = routineLogById[item.id]
            if (item.mode == "QUICK_TICK") log?.isQuickTickDone != true
            else RoutineEngine.calculateItemPercent(log?.actualSeconds ?: 0L, item.targetMinutes) < 100
        }
    }

    val greeting = remember {
        when (LocalTime.now().hour) {
            in 4..11 -> "सुप्रभात"
            in 12..16 -> "शुभ दोपहर"
            in 17..20 -> "शुभ संध्या"
            else -> "शुभ रात्रि"
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddTaskDialog = true },
                containerColor = tokens.accentGold,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "नया कार्य")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
        ) {
            // 1. Clean VIP Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = onOpenDrawer, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Default.Menu, contentDescription = "मेन्यू", tint = tokens.accentGold)
                        }
                        Image(
                            painter = painterResource(
                                id = if (tokens.isRoyalDark) R.drawable.goal_archive_logo_dark else R.drawable.goal_archive_logo_light
                            ),
                            contentDescription = BrandIdentity.APP_NAME,
                            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Column {
                            Text(
                                text = BrandIdentity.APP_NAME,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.accentGold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "$greeting, ${BrandIdentity.FOUNDER_NAME}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onOpenSearch, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Default.Search, contentDescription = "खोजें", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.toggleThemeQuick() }, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = if (tokens.isRoyalDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "थीम बदलें",
                                tint = tokens.accentGold
                            )
                        }
                    }
                }
            }

            // 2. Compact Date Strip
            item {
                TopCalendarStrip(
                    selectedDateIso = selectedDate,
                    onSelectDate = { vm.selectedDate.value = it }
                )
            }

            // 3. Live Running Timer Banner (Always on Top when active)
            activeRoutineTimer?.let { timer ->
                item {
                    LiveActiveTimerBanner(
                        timer = timer,
                        onPauseResume = { vm.pauseResumeRoutineTimer() },
                        onStopSave = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.stopAndSaveRoutineTimer()
                        }
                    )
                }
            }

            // 4. Anti-Spam Idle Catch-Up Banner
            if ((settings?.unansweredIdlePingCount ?: 0) >= 2 && activeRoutineTimer == null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = StatusPendingAmber.copy(alpha = 0.14f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("पिछले ${settings?.unansweredIdlePingCount ?: 2} घंटे क्या किया?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("1 टैप में 24h हिसाब अपडेट करें", style = MaterialTheme.typography.labelSmall)
                            }
                            FilledTonalButton(onClick = { showIdleCatchUpDialog = true }) { Text("दर्ज करें") }
                        }
                    }
                }
            }

            // 5. Today's Clean Loading Bar Summary Card
            item {
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("आज का लक्ष्य लोड", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "$dailyPct% पूर्ण",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (dailyPct >= 90) StatusOkGreen else tokens.accentGold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (dailyPct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(11.dp).clip(RoundedCornerShape(6.dp)),
                            color = if (dailyPct >= 90) StatusOkGreen else tokens.accentGold,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatPillTile(RoutineEngine.formatMinutesToHrMin(actualMins), "पूर्ण काम", StatusOkGreen, Modifier.weight(1f).clickable { onOpenAnalytics() })
                            StatPillTile(RoutineEngine.formatMinutesToHrMin(remMins), "शेष लक्ष्य", StatusPendingAmber, Modifier.weight(1f).clickable { onOpenRoutine() })
                            StatPillTile("+${bonusMins} मि", "⭐ बोनस", tokens.accentGold, Modifier.weight(1f).clickable { onOpenAnalytics() })
                        }
                    }
                }
            }

            // 6. 100% Celebration OR "अभी क्या करें?" Next-Up 1-Tap Action Card
            if (dailyPct >= 100) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = StatusOkGreen.copy(alpha = 0.14f)),
                        border = BorderStroke(1.dp, StatusOkGreen.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Celebration, contentDescription = null, tint = StatusOkGreen, modifier = Modifier.size(28.dp))
                            Column(Modifier.weight(1f)) {
                                Text("अद्भुत! आज का 100% लक्ष्य पूर्ण!", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StatusOkGreen)
                                Text("अब जो भी अतिरिक्त करेंगे, वह ⭐ एक्स्ट्रा बोनस में जुड़ेगा।", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            } else if (nextUpRoutine != null && activeRoutineTimer == null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = tokens.accentGold.copy(alpha = 0.12f)),
                        border = BorderStroke(1.dp, tokens.accentGold.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("अभी अगला कार्य", style = MaterialTheme.typography.labelSmall, color = tokens.accentGold, fontWeight = FontWeight.Bold)
                                Text(nextUpRoutine.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    when { nextUpRoutine.mode != "TIMER" -> "1-टैप क्विक टिक"; nextUpRoutine.targetMinutes <= 0 -> "∞ अनलिमिटेड टाइमर • 1 टैप में शुरू करें"; else -> "लक्ष्य: ${nextUpRoutine.targetMinutes} मि. • 1 टैप में शुरू करें" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (nextUpRoutine.mode == "QUICK_TICK") {
                                        scope.launch { vm.repo.toggleQuickTickRoutine(nextUpRoutine, selectedDate, true) }
                                    } else {
                                        vm.startRoutineTimer(nextUpRoutine, selectedDate, isCarryOver = false)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.accentGold, contentColor = Color.Black),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(if (nextUpRoutine.mode == "QUICK_TICK") Icons.Default.Check else Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (nextUpRoutine.mode == "QUICK_TICK") "टिक" else "शुरू", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 7. Compact Daily Routines Quick List
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("आज के डेली रूटीन (${activeRoutinesList.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onOpenRoutine) { Text("पूरा रूटीन →") }
                }
            }

            if (activeRoutinesList.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "अपना डेली रूटीन जोड़ें",
                        subtitle = "रियाज़, जप, अध्ययन या काम के लिए 1-टैप टाइमर या टिक रूटीन बनाएँ।",
                        actionLabel = "रूटीन खोलें",
                        onAction = onOpenRoutine
                    )
                }
            } else {
                items(activeRoutinesList.take(5), key = { "home_rt_${it.id}" }) { item ->
                    val log = routineLogById[item.id]
                    val isRunningThis = activeRoutineTimer?.routineItemId == item.id && activeRoutineTimer?.targetDate == selectedDate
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
                        onEdit = onOpenRoutine,
                        onDelete = {
                            scope.launch {
                                vm.repo.deleteRoutineItem(item)
                                vm.uiMessage.emit("रूटीन हटाया गया")
                            }
                        }
                    )
                }
            }

            // 8. Today's Special Tasks
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("आज के विशेष कार्य (${tasks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showAddTaskDialog = true }) { Text("+ जोड़ें") }
                }
            }

            if (tasks.isEmpty()) {
                item {
                    SectionCard {
                        Text("आज का कोई विशेष कार्य नहीं। '+' दबाकर नया कार्य जोड़ें।", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(tasks, key = { "home_task_${it.id}" }) { task ->
                    val status = TaskStatus.fromString(taskLogById[task.id]?.status)
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                StatusBadge(status)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                QuickStatusButtons(current = status) { newSt ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch { vm.repo.setTaskStatus(task.id, selectedDate, newSt) }
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val tomorrow = runCatching { LocalDate.parse(selectedDate).plusDays(1).toString() }.getOrElse { LocalDate.now().plusDays(1).toString() }
                                            vm.repo.updateTask(task.copy(startDate = tomorrow))
                                            vm.uiMessage.emit("'${task.title}' कल ($tomorrow) पर शिफ्ट किया गया")
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.FastForward, contentDescription = "कल पर टालें", modifier = Modifier.size(18.dp), tint = tokens.accentGold)
                                }
                                IconButton(onClick = { editingTask = task }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "संपादित करें", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { scope.launch { vm.repo.deleteTask(task) } }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "हटाएं", modifier = Modifier.size(18.dp), tint = StatusMissedRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTaskDialog) {
        var title by remember { mutableStateOf("") }
        var titleErr by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddTaskDialog = false },
            title = { Text("नया कार्य जोड़ें") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; if (titleErr && it.isNotBlank()) titleErr = false },
                    label = { Text("कार्य का नाम") },
                    isError = titleErr,
                    supportingText = if (titleErr) { { Text("कृपया कार्य का नाम लिखें") } } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = title.trim()
                    if (clean.isEmpty()) {
                        titleErr = true
                        return@Button
                    }
                    vm.safeDbAction(
                        successMsg = "✅ कार्य जोड़ा गया",
                        onDone = { showAddTaskDialog = false }
                    ) {
                        vm.repo.addTask(TaskEntity(title = clean, startDate = selectedDate))
                    }
                }) { Text("जोड़ें") }
            },
            dismissButton = { TextButton(onClick = { showAddTaskDialog = false }) { Text("रद्द करें") } }
        )
    }

    editingTask?.let { t ->
        var editedTitle by remember(t.id) { mutableStateOf(t.title) }
        var editErr by remember(t.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editingTask = null },
            title = { Text("कार्य संपादित करें") },
            text = {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it; if (editErr && it.isNotBlank()) editErr = false },
                    label = { Text("कार्य का नाम") },
                    isError = editErr,
                    supportingText = if (editErr) { { Text("कृपया कार्य का नाम लिखें") } } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = editedTitle.trim()
                    if (clean.isEmpty()) {
                        editErr = true
                        return@Button
                    }
                    vm.safeDbAction(
                        successMsg = "✅ कार्य अपडेट किया गया",
                        onDone = { editingTask = null }
                    ) {
                        vm.repo.updateTask(t.copy(title = clean))
                    }
                }) { Text("सेव करें") }
            },
            dismissButton = { TextButton(onClick = { editingTask = null }) { Text("रद्द") } }
        )
    }

    if (showIdleCatchUpDialog) {
        IdleCheckInDialog(
            onDismiss = { showIdleCatchUpDialog = false },
            onSave = { tag, mins, note ->
                scope.launch {
                    vm.repo.logIdleActivity(selectedDate, mins, tag, note)
                    vm.uiMessage.emit("$tag ($mins मि.) दर्ज हुआ ✓")
                    showIdleCatchUpDialog = false
                }
            }
        )
    }
}
