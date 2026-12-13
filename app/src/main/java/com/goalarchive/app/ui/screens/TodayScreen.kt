package com.goalarchive.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    vm: MainViewModel,
    onOpenDrawer: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenRules: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenRituals: () -> Unit,
    onOpenTimeLog: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val tokens = LocalGoalArchiveTokens.current

    val selectedDate by vm.selectedDate.collectAsState()
    val settings by vm.settings.collectAsState()
    val rules by vm.activeRules.collectAsState()
    val ruleLogs by vm.ruleLogsForSelectedDate.collectAsState()
    val allRuleLogs by vm.allRuleLogs.collectAsState()
    val allCheckItems by vm.allRuleCheckItems.collectAsState()
    val checkLogs by vm.ruleCheckLogsForSelectedDate.collectAsState()
    val tasks by vm.activeTasks.collectAsState()
    val taskLogs by vm.taskLogsForSelectedDate.collectAsState()
    val rituals by vm.rituals.collectAsState()
    val allRitualLogs by vm.allRitualLogs.collectAsState()
    val timeEntries by vm.timeEntriesForSelectedDate.collectAsState()
    val goals by vm.activeGoals.collectAsState()
    val activeRoutineTimer by vm.activeRoutineTimer.collectAsState()
    val todayRoutineLogs by vm.routineLogsForSelectedDate.collectAsState()
    var showIdleCatchUpDialog by remember { mutableStateOf(false) }
    val review by vm.dailyReview.collectAsState()
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }

    var showQuickAddSheet by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddRuleSheet by remember { mutableStateOf(false) }

    val parsedDate = remember(selectedDate) {
        runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() }
    }
    val deity = remember(settings?.preferredDeity, parsedDate) {
        DevotionalDeity.resolve(settings?.preferredDeity ?: "AUTO", parsedDate)
    }

    val ruleLogById = remember(ruleLogs) { ruleLogs.associateBy { it.ruleId } }
    val itemsByRuleId = remember(allCheckItems) { allCheckItems.groupBy { it.ruleId } }
    val checkedItemIds = remember(checkLogs) { checkLogs.filter { it.isChecked }.map { it.itemId }.toSet() }
    val taskLogById = remember(taskLogs) { taskLogs.associateBy { it.taskId } }

    val activeRules = remember(rules) { rules.filter { !it.isPaused } }
    val rulesDone = activeRules.count { ruleLogById[it.id]?.status == TaskStatus.OK.name }
    val rulesMissed = activeRules.count { ruleLogById[it.id]?.status == TaskStatus.MISSED.name }
    val tasksDone = tasks.count { taskLogById[it.id]?.status == TaskStatus.OK.name }
    val totalItems = activeRules.size + tasks.size
    val totalDone = rulesDone + tasksDone
    val overallProgress = if (totalItems == 0) 0f else totalDone.toFloat() / totalItems.toFloat()

    val loggedMinutes = remember(timeEntries) {
        TimeAccountingEngine.calculateDailyLoggedMinutes(
            timeEntries.map { TimeSlot(it.id, it.categoryId, it.startMinutesFromMidnight, it.endMinutesFromMidnight) }
        )
    }
    val todayJapTotal = remember(allRitualLogs, selectedDate) {
        allRitualLogs.filter { it.date == selectedDate }.sumOf { it.actualCount.toLong() }
    }

    // Calendar completion dots
    val ruleTarget = activeRules.size.coerceAtLeast(1)
    val (completedDates, partialDates) = remember(allRuleLogs, ruleTarget) {
        val byDate = allRuleLogs.filter { it.status == TaskStatus.OK.name }.groupBy { it.date }
        val full = mutableSetOf<String>()
        val partial = mutableSetOf<String>()
        byDate.forEach { (d, list) ->
            if (list.size >= ruleTarget) full.add(d) else if (list.isNotEmpty()) partial.add(d)
        }
        full to partial
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showQuickAddSheet = true },
                containerColor = tokens.accentGold,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "त्वरित जोड़ें")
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
            // 1. Compact VIP Branded Header + 1-Tap Theme Toggle
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = onOpenDrawer, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Default.Menu, contentDescription = "साइड मेन्यू", tint = tokens.accentGold)
                        }
                        Image(
                            painter = painterResource(
                                id = if (tokens.isRoyalDark) R.drawable.goal_archive_logo_dark else R.drawable.goal_archive_logo_light
                            ),
                            contentDescription = BrandIdentity.APP_NAME,
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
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
                                text = BrandIdentity.FOUNDER_NAME,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onOpenSearch) {
                            Icon(Icons.Default.Search, contentDescription = "खोजें", tint = tokens.accentGold)
                        }
                        IconButton(onClick = { vm.toggleThemeQuick() }) {
                            Icon(
                                imageVector = if (tokens.isRoyalDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "थीम बदलें",
                                tint = tokens.accentGold
                            )
                        }
                    }
                }
            }

            // 2. TOP INTERACTIVE 7-DAY CALENDAR STRIP
            item {
                TopCalendarStrip(
                    selectedDateIso = selectedDate,
                    onSelectDate = { vm.selectedDate.value = it },
                    completedDates = completedDates,
                    partialDates = partialDates
                )
            }

            // 2.2 Live Active Routine Timer Banner on Home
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

            // 2.3 Anti-Spam Idle Catch-Up Banner (when 2+ idle notifications went unanswered)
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

            // 2.5 Quick Daily Mood / Energy Check-in
            item {
                val moods = listOf("😊 प्रसन्न", "🧘 शांत", "🙂 सामान्य", "😴 थका", "🌪️ विचलित")
                val currentGood = review?.goodNote.orEmpty()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(moods) { mood ->
                        val isPicked = currentGood.startsWith(mood)
                        FilterChip(
                            selected = isPicked,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    val cleaned = moods.fold(currentGood) { acc, m -> acc.removePrefix(m).trim() }
                                    val updated = if (cleaned.isEmpty()) mood else "$mood • $cleaned"
                                    vm.repo.saveReview(
                                        date = selectedDate,
                                        good = updated,
                                        improve = review?.improveNote.orEmpty()
                                    )
                                    vm.uiMessage.emit("आज की मनोदशा: $mood सेव हुई")
                                }
                            },
                            label = { Text(mood, fontSize = 12.sp) }
                        )
                    }
                }
            }

            // 3. Compact Devotional Welcome Banner (1-tap deity cycle)
            item {
                CompactDevotionalBanner(
                    deity = deity,
                    onSwitchDeity = {
                        scope.launch {
                            val list = DevotionalDeity.entries
                            val nextIdx = (list.indexOf(deity) + 1) % list.size
                            val cur = settings ?: com.goalarchive.app.data.db.AppSettingsEntity()
                            vm.repo.updateSettings(cur.copy(preferredDeity = list[nextIdx].key))
                        }
                    }
                )
            }

            // 4. Daily Command Center Card (Progress Ring + Rules + Tasks + 24h Time)
            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AnimatedDisciplineRing(progress = overallProgress, label = "अनुशासन", size = 86.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatPillTile("$rulesDone/${activeRules.size}", "नित्य नियम", StatusOkGreen, Modifier.weight(1f).clickable { onOpenRules() })
                                StatPillTile("$rulesMissed", "छूटे", StatusMissedRed, Modifier.weight(1f).clickable { onOpenRules() })
                                StatPillTile("${loggedMinutes / 60}h", "24h समय", tokens.accentGold, Modifier.weight(1f).clickable { onOpenTimeLog() })
                            }
                            LinearProgressIndicator(
                                progress = { (loggedMinutes / 1440f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                color = tokens.accentGold,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                text = "समय दर्ज: ${loggedMinutes / 60} घं ${loggedMinutes % 60} मि / 24 घं • आज जप: $todayJapTotal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable { onOpenTimeLog() }
                            )
                        }
                    }
                }
            }

            // 4.5 Royal 100% Celebration Banner
            if (activeRules.isNotEmpty() && rulesDone == activeRules.size) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = StatusOkGreen.copy(alpha = 0.14f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Celebration, contentDescription = null, tint = StatusOkGreen, modifier = Modifier.size(28.dp))
                            Column {
                                Text("अद्भुत! आज का 100% संकल्प पूर्ण!", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StatusOkGreen)
                                Text("सभी ${activeRules.size} नित्य नियम आज सफलतापूर्वक पूरे हुए।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // 5. Quick Access Pills Row
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        AssistChip(
                            onClick = onOpenRules,
                            label = { Text("नित्य नियम") },
                            leadingIcon = { Icon(Icons.Default.Checklist, null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenTimeLog,
                            label = { Text("24h समय") },
                            leadingIcon = { Icon(Icons.Default.Schedule, null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenRituals,
                            label = { Text("जप / साधना (${rituals.size})") },
                            leadingIcon = { Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenGoals,
                            label = { Text("लक्ष्य (${goals.size})") },
                            leadingIcon = { Icon(Icons.Default.Flag, null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }

            // 6. TODAY'S NITYA NIYAM (Interactive Expandable Cards with Tickable Sub-Options!)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("आज के नित्य नियम", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onOpenRules) { Text("सभी देखें →") }
                }
            }

            if (activeRules.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "कोई नित्य नियम नहीं जोड़ा गया",
                        subtitle = "टिक वाले सब-ऑप्शन सहित अपने रोज़ के नियम जोड़ें।",
                        actionLabel = "नियम जोड़ें",
                        onAction = { showAddRuleSheet = true }
                    )
                }
            } else {
                items(activeRules, key = { "home_rule_${it.id}" }) { rule ->
                    val status = TaskStatus.fromString(ruleLogById[rule.id]?.status)
                    val subItems = itemsByRuleId[rule.id].orEmpty()
                    val streak = vm.calculateRuleStreak(rule.id, selectedDate)
                    RuleExpandableCard(
                        rule = rule,
                        status = status,
                        subItems = subItems,
                        checkedItemIds = checkedItemIds,
                        streak = streak,
                        last7Days = vm.getLast7DayStatusesForRule(rule.id, selectedDate),
                        onSetStatus = { newSt ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch { vm.repo.setRuleStatusWithSubItems(rule.id, selectedDate, newSt) }
                        },
                        onToggleSubItem = { item, checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { vm.repo.toggleRuleCheckItem(rule.id, item.id, selectedDate, checked) }
                        },
                        onAddSubItem = { title -> scope.launch { vm.repo.addRuleCheckItem(rule.id, title) } },
                        onDeleteSubItem = { item -> scope.launch { vm.repo.deleteRuleCheckItem(item) } },
                        onTogglePause = { scope.launch { vm.repo.updateRule(rule.copy(isPaused = !rule.isPaused)) } },
                        onEdit = onOpenRules,
                        onDelete = { scope.launch { vm.repo.deleteRule(rule) } }
                    )
                }
            }

            // 7. TODAY'S TASKS SECTION
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("आज के कार्य ($tasksDone/${tasks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showAddTaskDialog = true }) { Text("+ नया कार्य") }
                }
            }

            if (tasks.isEmpty()) {
                item {
                    SectionCard {
                        Text(
                            "आज कोई अतिरिक्त कार्य नहीं है। '+' बटन से तुरंत कार्य जोड़ें।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                                Text(task.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                                StatusBadge(status)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                QuickStatusButtons(current = status) { newSt ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    scope.launch { vm.repo.setTaskStatus(task.id, selectedDate, newSt) }
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val tomorrow = parsedDate.plusDays(1).toString()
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

    // QUICK ADD BOTTOM SHEET
    if (showQuickAddSheet) {
        ModalBottomSheet(onDismissRequest = { showQuickAddSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("त्वरित जोड़ें (Quick Add)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                ListItem(
                    headlineContent = { Text("नया नित्य नियम (टिक सब-ऑप्शन सहित)", fontWeight = FontWeight.SemiBold) },
                    leadingContent = { Icon(Icons.Default.Checklist, null, tint = tokens.accentGold) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                        showQuickAddSheet = false
                        showAddRuleSheet = true
                    }
                )
                ListItem(
                    headlineContent = { Text("नया कार्य (Task)", fontWeight = FontWeight.SemiBold) },
                    leadingContent = { Icon(Icons.Default.TaskAlt, null, tint = StatusOkGreen) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                        showQuickAddSheet = false
                        showAddTaskDialog = true
                    }
                )
                ListItem(
                    headlineContent = { Text("जप / माला दर्ज करें", fontWeight = FontWeight.SemiBold) },
                    leadingContent = { Icon(Icons.Default.AutoAwesome, null, tint = StatusPendingAmber) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                        showQuickAddSheet = false
                        onOpenRituals()
                    }
                )
                ListItem(
                    headlineContent = { Text("24-घंटे समय प्रविष्टि / टाइमर", fontWeight = FontWeight.SemiBold) },
                    leadingContent = { Icon(Icons.Default.Schedule, null, tint = tokens.accentGold) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                        showQuickAddSheet = false
                        onOpenTimeLog()
                    }
                )
                ListItem(
                    headlineContent = { Text("नया लक्ष्य (Goal)", fontWeight = FontWeight.SemiBold) },
                    leadingContent = { Icon(Icons.Default.Flag, null, tint = tokens.accentGold) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                        showQuickAddSheet = false
                        onOpenGoals()
                    }
                )
            }
        }
    }

    if (showAddRuleSheet) {
        AddOrEditRuleSheet(
            initialRule = null,
            selectedDate = selectedDate,
            onDismiss = { showAddRuleSheet = false },
            onSaveNew = { rule, subItems ->
                scope.launch {
                    vm.repo.addRuleWithCheckItems(rule, subItems)
                    vm.uiMessage.emit("नया नित्य नियम जोड़ा गया")
                    showAddRuleSheet = false
                }
            },
            onSaveEdit = {}
        )
    }

    if (showAddTaskDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTaskDialog = false },
            title = { Text("नया कार्य जोड़ें") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("कार्य का नाम") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        scope.launch {
                            vm.repo.addTask(TaskEntity(title = title.trim(), startDate = selectedDate))
                            vm.uiMessage.emit("कार्य जोड़ा गया")
                            showAddTaskDialog = false
                        }
                    }
                }) { Text("जोड़ें") }
            },
            dismissButton = { TextButton(onClick = { showAddTaskDialog = false }) { Text("रद्द") } }
        )
    }

    editingTask?.let { t ->
        var editedTitle by remember(t.id) { mutableStateOf(t.title) }
        AlertDialog(
            onDismissRequest = { editingTask = null },
            title = { Text("कार्य संपादित करें") },
            text = { OutlinedTextField(value = editedTitle, onValueChange = { editedTitle = it }, label = { Text("कार्य का नाम") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (editedTitle.isNotBlank()) {
                        scope.launch {
                            vm.repo.updateTask(t.copy(title = editedTitle.trim()))
                            editingTask = null
                        }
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