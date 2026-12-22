package com.goalarchive.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goalarchive.app.data.db.DailyRuleEntity
import com.goalarchive.app.data.db.RuleCheckItemEntity
import com.goalarchive.app.data.db.ScriptureEntity
import com.goalarchive.app.domain.DevotionalDeity
import com.goalarchive.app.domain.TaskStatus
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.*
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import com.goalarchive.app.ui.theme.StatusMissedRed
import com.goalarchive.app.ui.theme.StatusOkGreen
import com.goalarchive.app.ui.theme.StatusPendingAmber
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class RuleTemplate(
    val title: String,
    val timeSlot: String,
    val subItems: List<String>
)

private val STARTER_RULE_TEMPLATES = listOf(
    RuleTemplate(
        "प्रातःकाल नित्यकर्म",
        "MORNING",
        listOf("ब्रह्ममुहूर्त जागरण", "स्नान व तिलक", "संध्या वंदन", "सूर्य अर्घ्य")
    ),
    RuleTemplate(
        "स्वाध्याय व पाठ",
        "MORNING",
        listOf("श्रीमद्भगवद्गीता पाठ", "हनुमान चालीसा", "ज्योतिष अध्ययन (30 मि.)")
    ),
    RuleTemplate(
        "स्वास्थ्य व योग",
        "MORNING",
        listOf("प्राणायाम / अनुलोम-विलोम", "सूर्य नमस्कार", "सात्विक आहार")
    ),
    RuleTemplate(
        "सायंकाल व रात्रि नियम",
        "NIGHT",
        listOf("सायंकाल दीप प्रज्वलन", "दिन की समीक्षा लिखना", "कल की योजना", "समय पर शयन")
    )
)

fun timeSlotLabelHi(slot: String): String = when (slot) {
    "MORNING" -> "प्रातःकाल"
    "AFTERNOON" -> "मध्याह्न"
    "EVENING" -> "सायंकाल"
    "NIGHT" -> "रात्रि"
    else -> "कभी भी"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val tokens = LocalGoalArchiveTokens.current

    val selectedDate by vm.selectedDate.collectAsState()
    val rules by vm.activeRules.collectAsState()
    val ruleLogs by vm.ruleLogsForSelectedDate.collectAsState()
    val allRuleLogs by vm.allRuleLogs.collectAsState()
    val allCheckItems by vm.allRuleCheckItems.collectAsState()
    val checkLogs by vm.ruleCheckLogsForSelectedDate.collectAsState()

    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, PENDING, DONE, MISSED
    var showAddSheet by remember { mutableStateOf(false) }
    var showQuickCheckIn by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<DailyRuleEntity?>(null) }

    val logByRuleId = remember(ruleLogs) { ruleLogs.associateBy { it.ruleId } }
    val itemsByRuleId = remember(allCheckItems) { allCheckItems.groupBy { it.ruleId } }
    val checkedItemIds = remember(checkLogs) { checkLogs.filter { it.isChecked }.map { it.itemId }.toSet() }

    val activeNonPaused = remember(rules) { rules.filter { !it.isPaused } }
    val doneCount = activeNonPaused.count { logByRuleId[it.id]?.status == TaskStatus.OK.name }
    val missedCount = activeNonPaused.count { logByRuleId[it.id]?.status == TaskStatus.MISSED.name }
    val pendingCount = (activeNonPaused.size - doneCount - missedCount).coerceAtLeast(0)
    val progressRatio = if (activeNonPaused.isEmpty()) 0f else doneCount.toFloat() / activeNonPaused.size.toFloat()
    val sevenDayScore = vm.calculateSevenDayConsistency(selectedDate)

    // Calendar indicator sets
    val activeRuleCount = activeNonPaused.size.coerceAtLeast(1)
    val (completedDates, partialDates) = remember(allRuleLogs, activeRuleCount) {
        val byDate = allRuleLogs.filter { it.status == TaskStatus.OK.name }.groupBy { it.date }
        val full = mutableSetOf<String>()
        val partial = mutableSetOf<String>()
        byDate.forEach { (d, list) ->
            if (list.size >= activeRuleCount) full.add(d) else if (list.isNotEmpty()) partial.add(d)
        }
        full to partial
    }

    val slotOrder = remember { mapOf("MORNING" to 0, "AFTERNOON" to 1, "EVENING" to 2, "NIGHT" to 3, "ANYTIME" to 4) }
    val filteredRules = remember(rules, logByRuleId, selectedFilter) {
        rules.sortedBy { slotOrder[it.timeSlot] ?: 5 }.filter { rule ->
            val st = TaskStatus.fromString(logByRuleId[rule.id]?.status)
            when (selectedFilter) {
                "DONE" -> st == TaskStatus.OK
                "MISSED" -> st == TaskStatus.MISSED
                "PENDING" -> !rule.isPaused && st != TaskStatus.OK && st != TaskStatus.MISSED
                else -> true
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = tokens.accentGold,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("नया नियम", fontWeight = FontWeight.Bold) }
            )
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
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("नित्य नियम ट्रैकर", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = formatHindiFullDate(runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() }),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = tokens.accentGold.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "$doneCount / ${activeNonPaused.size} पूर्ण",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accentGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // TOP CALENDAR STRIP
            item {
                TopCalendarStrip(
                    selectedDateIso = selectedDate,
                    onSelectDate = { vm.selectedDate.value = it },
                    completedDates = completedDates,
                    partialDates = partialDates
                )
            }

            // DAILY SUMMARY DASHBOARD CARD (Done / Pending / Missed / Progress Ring)
            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AnimatedDisciplineRing(progress = progressRatio, label = "आज पूर्ण", size = 82.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatPillTile("$doneCount", "पूर्ण ✓", StatusOkGreen, Modifier.weight(1f))
                                StatPillTile("$pendingCount", "बाकी", StatusPendingAmber, Modifier.weight(1f))
                                StatPillTile("$missedCount", "छूटे ✗", StatusMissedRed, Modifier.weight(1f))
                            }
                            Text("7-दिवसीय नियमितता स्कोर: $sevenDayScore%", style = MaterialTheme.typography.labelMedium, color = tokens.accentGold, fontWeight = FontWeight.SemiBold)
                            if (pendingCount > 0) {
                                FilledTonalButton(
                                    onClick = { showQuickCheckIn = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("30-सेकंड चेक-इन ($pendingCount बाकी)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (pendingCount > 0 || missedCount > 0) {
                                Text(
                                    text = if (missedCount > 0) "आज $missedCount नियम छूटे और $pendingCount बाकी हैं"
                                    else "आज $pendingCount नियम अभी पूरे करने बाकी हैं",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (activeNonPaused.isNotEmpty()) {
                                Text(
                                    text = "अद्भुत! आज के सभी नित्य नियम पूर्ण हो चुके हैं।",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusOkGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // FILTER CHIPS
            item {
                val filters = listOf(
                    "ALL" to "सभी (${rules.size})",
                    "PENDING" to "बाकी ($pendingCount)",
                    "DONE" to "पूर्ण ($doneCount)",
                    "MISSED" to "छूटे ($missedCount)"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters) { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label, fontWeight = if (selectedFilter == key) FontWeight.Bold else FontWeight.Normal) }
                        )
                    }
                }
            }

            // EMPTY STATE OR RULES LIST
            if (rules.isEmpty()) {
                item {
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("अपने नित्य नियम शुरू करें", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "नीचे किसी भी रेडीमेड टेम्पलेट पर 1 टैप करके टिक वाले सब-ऑप्शन सहित नियम जोड़ें, या 'नया नियम' बटन से अपना खुद का नियम बनाएं:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            STARTER_RULE_TEMPLATES.forEach { tpl ->
                                OutlinedCard(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        scope.launch {
                                            vm.repo.addRuleWithCheckItems(
                                                DailyRuleEntity(
                                                    title = tpl.title,
                                                    timeSlot = tpl.timeSlot,
                                                    startDate = selectedDate
                                                ),
                                                tpl.subItems
                                            )
                                            vm.uiMessage.emit("'${tpl.title}' जोड़ा गया")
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
                                                tpl.subItems.joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(Icons.Default.AddCircleOutline, contentDescription = "जोड़ें", tint = tokens.accentGold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (filteredRules.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "इस फ़िल्टर में कोई नियम नहीं",
                        subtitle = "अन्य नियम देखने के लिए ऊपर 'सभी' चुनें।"
                    )
                }
            } else {
                items(filteredRules, key = { it.id }) { rule ->
                    val status = TaskStatus.fromString(logByRuleId[rule.id]?.status)
                    val subItems = itemsByRuleId[rule.id].orEmpty()
                    val streak = vm.calculateRuleStreak(rule.id, selectedDate)
                    RuleExpandableCard(
                        rule = rule,
                        status = status,
                        subItems = subItems,
                        checkedItemIds = checkedItemIds,
                        streak = streak,
                        last7Days = vm.getLast7DayStatusesForRule(rule.id, selectedDate),
                        missedNote = logByRuleId[rule.id]?.note.orEmpty(),
                        onSetMissedReason = { reason -> scope.launch { vm.repo.setRuleMissedNote(rule.id, selectedDate, reason) } },
                        onEditSubItem = { item, newTitle -> scope.launch { vm.repo.updateRuleCheckItem(item, newTitle) } },
                        onSetStatus = { newStatus ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch { vm.repo.setRuleStatusWithSubItems(rule.id, selectedDate, newStatus) }
                        },
                        onToggleSubItem = { item, checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { vm.repo.toggleRuleCheckItem(rule.id, item.id, selectedDate, checked) }
                        },
                        onAddSubItem = { title ->
                            scope.launch { vm.repo.addRuleCheckItem(rule.id, title) }
                        },
                        onDeleteSubItem = { item ->
                            scope.launch { vm.repo.deleteRuleCheckItem(item) }
                        },
                        onTogglePause = {
                            scope.launch { vm.repo.updateRule(rule.copy(isPaused = !rule.isPaused)) }
                        },
                        onEdit = { editingRule = rule },
                        onDelete = {
                            scope.launch {
                                vm.repo.deleteRule(rule)
                                vm.uiMessage.emit("नियम हटाया गया")
                            }
                        }
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        AddOrEditRuleSheet(
            initialRule = null,
            selectedDate = selectedDate,
            onDismiss = { showAddSheet = false },
            onSaveNew = { rule, subItems ->
                scope.launch {
                    vm.repo.addRuleWithCheckItems(rule, subItems)
                    vm.uiMessage.emit("नया नित्य नियम जोड़ा गया")
                    showAddSheet = false
                }
            },
            onSaveEdit = {}
        )
    }

    if (showQuickCheckIn) {
        val pendingList = activeNonPaused.filter {
            val st = TaskStatus.fromString(logByRuleId[it.id]?.status)
            st != TaskStatus.OK && st != TaskStatus.MISSED
        }
        QuickCheckInDialog(
            pendingRules = pendingList,
            onMark = { rule, status ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch { vm.repo.setRuleStatusWithSubItems(rule.id, selectedDate, status) }
            },
            onDismiss = { showQuickCheckIn = false }
        )
    }

    editingRule?.let { ruleToEdit ->
        AddOrEditRuleSheet(
            initialRule = ruleToEdit,
            selectedDate = selectedDate,
            onDismiss = { editingRule = null },
            onSaveNew = { _, _ -> },
            onSaveEdit = { updated ->
                scope.launch {
                    vm.repo.updateRule(updated)
                    vm.uiMessage.emit("नियम अपडेट किया गया")
                    editingRule = null
                }
            }
        )
    }
}

@Composable
fun RuleExpandableCard(
    rule: DailyRuleEntity,
    status: TaskStatus,
    subItems: List<RuleCheckItemEntity>,
    checkedItemIds: Set<Long>,
    streak: Int,
    last7Days: List<Pair<String, TaskStatus>> = emptyList(),
    missedNote: String = "",
    onSetMissedReason: ((String) -> Unit)? = null,
    onEditSubItem: ((RuleCheckItemEntity, String) -> Unit)? = null,
    onSetStatus: (TaskStatus) -> Unit,
    onToggleSubItem: (RuleCheckItemEntity, Boolean) -> Unit,
    onAddSubItem: (String) -> Unit,
    onDeleteSubItem: (RuleCheckItemEntity) -> Unit,
    onTogglePause: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalGoalArchiveTokens.current
    var expanded by remember { mutableStateOf(subItems.isNotEmpty()) }
    var showInlineAdd by remember { mutableStateOf(false) }
    var newSubTitle by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }

    val subDone = subItems.count { it.id in checkedItemIds }
    val borderColor = when (status) {
        TaskStatus.OK -> StatusOkGreen.copy(alpha = 0.55f)
        TaskStatus.MISSED -> StatusMissedRed.copy(alpha = 0.50f)
        else -> tokens.cardBorder
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardRadiusDp.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Big 1-Tap Main Checkbox
                IconButton(
                    onClick = { onSetStatus(if (status == TaskStatus.OK) TaskStatus.PENDING else TaskStatus.OK) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (status == TaskStatus.OK) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = "पूर्ण करें",
                        tint = if (status == TaskStatus.OK) StatusOkGreen else tokens.accentGold,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { expanded = !expanded }
                ) {
                    Text(
                        text = rule.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (status == TaskStatus.OK) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (status == TaskStatus.OK) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeSlotLabelHi(rule.timeSlot),
                            fontSize = 11.sp,
                            color = tokens.accentGold
                        )
                        if (subItems.isNotEmpty()) {
                            Text(
                                text = "• $subDone/${subItems.size} टिक",
                                fontSize = 11.sp,
                                color = if (subDone == subItems.size) StatusOkGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (streak > 0) {
                            Text(
                                text = "• 🔥 ${streak} दिन",
                                fontSize = 11.sp,
                                color = StatusPendingAmber,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (rule.isPaused) {
                            Text("• विराम", fontSize = 11.sp, color = StatusMissedRed)
                        }
                    }
                }

                // Missed quick button + Menu
                IconButton(
                    onClick = { onSetStatus(if (status == TaskStatus.MISSED) TaskStatus.PENDING else TaskStatus.MISSED) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Cancel,
                        contentDescription = "छूटा मार्क करें",
                        tint = if (status == TaskStatus.MISSED) StatusMissedRed else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "विकल्प", modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("सब-ऑप्शन जोड़ें") },
                            leadingIcon = { Icon(Icons.Default.Checklist, null) },
                            onClick = {
                                showMenu = false
                                expanded = true
                                showInlineAdd = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("संपादित करें (Edit)") },
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = { showMenu = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text(if (rule.isPaused) "पुनः सक्रिय करें" else "विराम (Pause)") },
                            leadingIcon = { Icon(if (rule.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, null) },
                            onClick = { showMenu = false; onTogglePause() }
                        )
                        DropdownMenuItem(
                            text = { Text("हटाएं (Delete)", color = StatusMissedRed) },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = StatusMissedRed) },
                            onClick = { showMenu = false; onDelete() }
                        )
                    }
                }
            }

            // 7-Day Mini Visual Heatmap (Green=OK, Red=Missed, Amber=In-Progress)
            if (last7Days.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 42.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("7 दिन:", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    last7Days.forEach { (_, st) ->
                        val cellColor = when (st) {
                            TaskStatus.OK -> StatusOkGreen
                            TaskStatus.MISSED -> StatusMissedRed
                            TaskStatus.IN_PROGRESS -> StatusPendingAmber
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Surface(
                            modifier = Modifier.size(14.dp),
                            shape = RoundedCornerShape(4.dp),
                            color = cellColor
                        ) {}
                    }
                    if (status == TaskStatus.MISSED && missedNote.isNotBlank()) {
                        Text("• कारण: $missedNote", fontSize = 10.sp, color = StatusMissedRed)
                    }
                }
            }

            // 1-Tap Missed Reason Chips when marked Missed
            if (status == TaskStatus.MISSED && onSetMissedReason != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 42.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("यात्रा", "स्वास्थ्य", "व्यस्तता", "अन्य").forEach { reason ->
                        AssistChip(
                            onClick = { onSetMissedReason(reason) },
                            label = { Text(reason, fontSize = 11.sp) }
                        )
                    }
                }
            }

            // Sub-items progress bar when sub-items exist
            if (subItems.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { subDone.toFloat() / subItems.size.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                    color = if (subDone == subItems.size) StatusOkGreen else tokens.accentGold,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            // Expandable Sub-Checklist Options
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (rule.details.isNotBlank()) {
                        Text(
                            text = rule.details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    subItems.forEach { item ->
                        val isChecked = item.id in checkedItemIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSubItem(item, !isChecked) }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { onToggleSubItem(item, it) },
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteSubItem(item) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "हटाएं",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }

                    if (showInlineAdd) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = newSubTitle,
                                onValueChange = { newSubTitle = it },
                                placeholder = { Text("नया टिक ऑप्शन लिखें...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledIconButton(
                                onClick = {
                                    if (newSubTitle.isNotBlank()) {
                                        onAddSubItem(newSubTitle.trim())
                                        newSubTitle = ""
                                        showInlineAdd = false
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "जोड़ें")
                            }
                        }
                    } else {
                        TextButton(
                            onClick = { showInlineAdd = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("टिक वाला सब-ऑप्शन जोड़ें", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditRuleSheet(
    initialRule: DailyRuleEntity?,
    selectedDate: String,
    onDismiss: () -> Unit,
    onSaveNew: (DailyRuleEntity, List<String>) -> Unit,
    onSaveEdit: (DailyRuleEntity) -> Unit
) {
    val tokens = LocalGoalArchiveTokens.current
    var title by remember { mutableStateOf(initialRule?.title ?: "") }
    var details by remember { mutableStateOf(initialRule?.details ?: "") }
    var timeSlot by remember { mutableStateOf(initialRule?.timeSlot ?: "MORNING") }
    var subItemDraft by remember { mutableStateOf("") }
    val subItems = remember { mutableStateListOf<String>() }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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
                text = if (initialRule == null) "नया नित्य नियम जोड़ें" else "नियम संपादित करें",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (initialRule == null) {
                Text("1-टैप रेडीमेड टेम्पलेट:", style = MaterialTheme.typography.labelMedium, color = tokens.accentGold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(STARTER_RULE_TEMPLATES) { tpl ->
                        AssistChip(
                            onClick = {
                                title = tpl.title
                                timeSlot = tpl.timeSlot
                                subItems.clear()
                                subItems.addAll(tpl.subItems)
                            },
                            label = { Text(tpl.title) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("नियम का नाम (जैसे: प्रातःकाल संध्या)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Time-slot selector chips
            val slots = listOf("MORNING" to "प्रातः", "AFTERNOON" to "दोपहर", "EVENING" to "संध्या", "NIGHT" to "रात्रि", "ANYTIME" to "कभी भी")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(slots) { (key, label) ->
                    FilterChip(
                        selected = timeSlot == key,
                        onClick = { timeSlot = key },
                        label = { Text(label) }
                    )
                }
            }

            OutlinedTextField(
                value = details,
                onValueChange = { details = it },
                label = { Text("संक्षिप्त विवरण / संकल्प (वैकल्पिक)") },
                modifier = Modifier.fillMaxWidth()
            )

            if (initialRule == null) {
                Text("अंदर के टिक वाले सब-ऑप्शन (Checklist):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = subItemDraft,
                        onValueChange = { subItemDraft = it },
                        placeholder = { Text("जैसे: स्नान, गीता पाठ, सूर्य अर्घ्य...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(onClick = {
                        if (subItemDraft.isNotBlank()) {
                            subItems.add(subItemDraft.trim())
                            subItemDraft = ""
                        }
                    }) {
                        Text("+ जोड़ें")
                    }
                }
                if (subItems.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        subItems.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("☑  $item", style = MaterialTheme.typography.bodyMedium)
                                IconButton(onClick = { subItems.removeAt(idx) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "हटाएं", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        if (initialRule == null) {
                            val finalSubs = subItems.toMutableList()
                            if (subItemDraft.isNotBlank()) finalSubs.add(subItemDraft.trim())
                            onSaveNew(
                                DailyRuleEntity(
                                    title = title.trim(),
                                    details = details.trim(),
                                    timeSlot = timeSlot,
                                    startDate = selectedDate
                                ),
                                finalSubs
                            )
                        } else {
                            onSaveEdit(
                                initialRule.copy(
                                    title = title.trim(),
                                    details = details.trim(),
                                    timeSlot = timeSlot
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (initialRule == null) "नियम सेव करें" else "बदलाव सेव करें", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ScriptureScreen(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    val scriptures by vm.scriptures.collectAsState()
    val selectedDate by vm.selectedDate.collectAsState()
    val scriptureLogs by vm.scriptureLogsForSelectedDate.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    var pendingTitle by remember { mutableStateOf("") }
    var pendingCategory by remember { mutableStateOf("स्तोत्र / पाठ") }
    var pendingFilePath by remember { mutableStateOf<String?>(null) }
    var pendingFileName by remember { mutableStateOf<String?>(null) }
    var pendingMime by remember { mutableStateOf<String?>(null) }

    val logById = remember(scriptureLogs) { scriptureLogs.associateBy { it.scriptureId } }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = vm.copyAttachmentToPersistentStorage(uri)
                if (imported != null) {
                    pendingFilePath = imported.first
                    pendingFileName = imported.second
                    pendingMime = imported.third
                }
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = "नया ग्रंथ")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp)
        ) {
            item {
                CompactDevotionalBanner(
                    deity = DevotionalDeity.RAM_DARBAR,
                    subtitleOverride = "ग्रंथ, स्तोत्र, चालीसा व नित्य स्वाध्याय पुस्तकालय"
                )
            }
            if (scriptures.isEmpty()) {
                item { EmptyStateCard("कोई ग्रंथ/पाठ नहीं", "गीता, हनुमान चालीसा, स्तोत्र या PDF जोड़ें।", "ग्रंथ जोड़ें") { showAdd = true } }
            } else {
                items(scriptures, key = { it.id }) { sc ->
                    val status = TaskStatus.fromString(logById[sc.id]?.status)
                    SectionCard {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(sc.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "श्रेणी: ${sc.category} • ${sc.attachmentName ?: if (sc.attachmentPath != null) "फ़ाइल संलग्न" else "ऑफ़लाइन पाठ"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            QuickStatusButtons(current = status) { newSt ->
                                scope.launch { vm.repo.setScriptureStatus(sc.id, selectedDate, newSt) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (sc.attachmentPath != null) {
                                OutlinedButton(onClick = { vm.openAttachment(sc.attachmentPath, sc.attachmentMimeType) }) {
                                    Text("खोलें")
                                }
                            }
                            TextButton(onClick = {
                                scope.launch { vm.repo.deleteScriptureWithAttachment(sc, true) }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusMissedRed)
                                Spacer(Modifier.width(4.dp))
                                Text("हटाएं", color = StatusMissedRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var scrTitleErr by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("नया ग्रंथ / पाठ जोड़ें") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pendingTitle,
                        onValueChange = { pendingTitle = it; if (scrTitleErr && it.isNotBlank()) scrTitleErr = false },
                        label = { Text("नाम (जैसे: श्रीमद्भगवद्गीता)") },
                        isError = scrTitleErr,
                        supportingText = if (scrTitleErr) { { Text("कृपया ग्रंथ/पाठ का नाम लिखें") } } else null,
                        singleLine = true
                    )
                    OutlinedTextField(value = pendingCategory, onValueChange = { pendingCategory = it }, label = { Text("श्रेणी (स्तोत्र / गीता / चालीसा / अध्ययन)") }, singleLine = true)
                    OutlinedButton(onClick = { filePicker.launch(arrayOf("application/pdf", "image/*", "text/plain")) }) {
                        Icon(Icons.Default.AttachFile, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (pendingFilePath != null) "फ़ाइल चुनी गई ✓" else "PDF / इमेज संलग्न करें")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val clean = pendingTitle.trim()
                    if (clean.isEmpty()) {
                        scrTitleErr = true
                        return@Button
                    }
                    val cat = pendingCategory.trim().ifBlank { "स्तोत्र / पाठ" }
                    val fp = pendingFilePath
                    val fn = pendingFileName
                    val fm = pendingMime
                    vm.safeDbAction(
                        successMsg = "✅ ग्रंथ / पाठ जोड़ा गया",
                        onDone = {
                            pendingTitle = ""
                            pendingFilePath = null
                            showAdd = false
                        }
                    ) {
                        vm.repo.addScripture(
                            ScriptureEntity(
                                title = clean,
                                category = cat,
                                attachmentPath = fp,
                                attachmentName = fn,
                                attachmentMimeType = fm
                            )
                        )
                    }
                }) { Text("जोड़ें") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("रद्द") } }
        )
    }
}


@Composable
fun QuickCheckInDialog(
    pendingRules: List<DailyRuleEntity>,
    onMark: (DailyRuleEntity, TaskStatus) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGoalArchiveTokens.current
    val current = pendingRules.firstOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (current != null) "30-सेकंड चेक-इन (${pendingRules.size} शेष)" else "🎉 सभी नियम पूर्ण!",
                fontWeight = FontWeight.Bold,
                color = tokens.accentGold
            )
        },
        text = {
            if (current == null) {
                Text("अद्भुत! आज के सभी बाकी नियम अपडेट हो चुके हैं।", style = MaterialTheme.typography.bodyLarge)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(timeSlotLabelHi(current.timeSlot), fontSize = 11.sp, color = tokens.accentGold, fontWeight = FontWeight.Bold)
                            Text(current.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (current.details.isNotBlank()) {
                                Text(current.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onMark(current, TaskStatus.MISSED) },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusMissedRed),
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("छूटा", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onMark(current, TaskStatus.OK) },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusOkGreen),
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("हो गया", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("बंद करें") }
        }
    )
}
