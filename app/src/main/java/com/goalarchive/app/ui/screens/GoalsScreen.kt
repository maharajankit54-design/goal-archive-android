package com.goalarchive.app.ui.screens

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goalarchive.app.data.db.GoalEntity
import com.goalarchive.app.data.db.GoalMilestoneEntity
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.AnimatedDisciplineRing
import com.goalarchive.app.ui.components.EmptyStateCard
import com.goalarchive.app.ui.components.SectionCard
import com.goalarchive.app.ui.components.StatPillTile
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import com.goalarchive.app.ui.theme.StatusMissedRed
import com.goalarchive.app.ui.theme.StatusOkGreen
import com.goalarchive.app.ui.theme.StatusPendingAmber
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val GOAL_CATEGORIES = listOf("आध्यात्मिक", "करियर", "स्वास्थ्य", "अध्ययन", "आर्थिक", "व्यक्तिगत")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsScreen(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val tokens = LocalGoalArchiveTokens.current
    val goals by vm.activeGoals.collectAsState()
    val allMilestones by vm.allMilestones.collectAsState()

    var showSheet by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var selectedCategory by remember { mutableStateOf("सभी") }

    val milestonesByGoal = remember(allMilestones) { allMilestones.groupBy { it.goalId } }
    val completedGoals = goals.count { it.isCompleted || it.progressPercent >= 100 }
    val avgProgress = if (goals.isEmpty()) 0f else goals.map { it.progressPercent }.average().toFloat() / 100f

    val filteredGoals = remember(goals, selectedCategory) {
        if (selectedCategory == "सभी") goals else goals.filter { it.category == selectedCategory }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editingGoal = null; showSheet = true },
                containerColor = tokens.accentGold,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("नया लक्ष्य", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
        ) {
            item {
                Text("लक्ष्य व माइलस्टोन (Goals)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }

            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AnimatedDisciplineRing(progress = avgProgress, label = "औसत प्रगति", size = 80.dp)
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatPillTile("${goals.size}", "कुल लक्ष्य", tokens.accentGold, Modifier.weight(1f))
                            StatPillTile("$completedGoals", "पूर्ण ✓", StatusOkGreen, Modifier.weight(1f))
                            StatPillTile("${goals.size - completedGoals}", "सक्रिय", StatusPendingAmber, Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                val cats = listOf("सभी") + GOAL_CATEGORIES
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(cats) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            if (filteredGoals.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "कोई लक्ष्य नहीं मिला",
                        subtitle = "अपने बड़े लक्ष्यों को छोटे माइलस्टोन (कदमों) में बाँटकर आसानी से पूरा करें।",
                        actionLabel = "लक्ष्य जोड़ें"
                    ) { editingGoal = null; showSheet = true }
                }
            } else {
                items(filteredGoals, key = { it.id }) { goal ->
                    GoalExpandableCard(
                        goal = goal,
                        milestones = milestonesByGoal[goal.id].orEmpty(),
                        onAddMilestone = { title -> scope.launch { vm.repo.addMilestone(goal, title) } },
                        onToggleMilestone = { ms, done ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { vm.repo.toggleMilestone(goal, ms, done) }
                        },
                        onDeleteMilestone = { ms -> scope.launch { vm.repo.deleteMilestone(goal, ms) } },
                        onManualProgress = { pct ->
                            scope.launch { vm.repo.updateGoal(goal.copy(progressPercent = pct, isCompleted = pct >= 100)) }
                        },
                        onEdit = { editingGoal = goal; showSheet = true },
                        onDelete = {
                            scope.launch {
                                vm.repo.deleteGoal(goal)
                                vm.uiMessage.emit("लक्ष्य हटाया गया")
                            }
                        }
                    )
                }
            }
        }
    }

    if (showSheet) {
        GoalAddEditSheet(
            initialGoal = editingGoal,
            onDismiss = { showSheet = false },
            onSave = { g ->
                scope.launch {
                    if (editingGoal == null) {
                        vm.repo.addGoal(g)
                        vm.uiMessage.emit("नया लक्ष्य जोड़ा गया")
                    } else {
                        vm.repo.updateGoal(g)
                        vm.uiMessage.emit("लक्ष्य अपडेट किया गया")
                    }
                    showSheet = false
                }
            }
        )
    }
}

@Composable
private fun GoalExpandableCard(
    goal: GoalEntity,
    milestones: List<GoalMilestoneEntity>,
    onAddMilestone: (String) -> Unit,
    onToggleMilestone: (GoalMilestoneEntity, Boolean) -> Unit,
    onDeleteMilestone: (GoalMilestoneEntity) -> Unit,
    onManualProgress: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalGoalArchiveTokens.current
    var expanded by remember { mutableStateOf(milestones.isNotEmpty()) }
    var showAddMs by remember { mutableStateOf(false) }
    var msDraft by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }

    val daysLeftText = remember(goal.targetDate) {
        if (goal.targetDate.isNullOrBlank()) null
        else runCatching {
            val d = LocalDate.parse(goal.targetDate)
            val diff = ChronoUnit.DAYS.between(LocalDate.now(), d)
            when {
                diff > 0 -> "$diff दिन शेष"
                diff == 0L -> "आज अंतिम दिन"
                else -> "${-diff} दिन अतिरिक्त"
            }
        }.getOrNull()
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardRadiusDp.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (goal.progressPercent >= 100) StatusOkGreen.copy(alpha = 0.5f) else tokens.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).clickable { expanded = !expanded }) {
                    Text(goal.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(goal.category, fontSize = 11.sp, color = tokens.accentGold, fontWeight = FontWeight.SemiBold)
                        val prLabel = when (goal.priority) {
                            1 -> "उच्च प्राथमिकता"
                            3 -> "सामान्य"
                            else -> "मध्यम"
                        }
                        Text("• $prLabel", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (daysLeftText != null) {
                            Text("• ⏳ $daysLeftText", fontSize = 11.sp, color = StatusPendingAmber, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${goal.progressPercent}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (goal.progressPercent >= 100) StatusOkGreen else tokens.accentGold
                    )
                    Box {
                        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.MoreVert, contentDescription = "विकल्प", modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("माइलस्टोन जोड़ें") },
                                leadingIcon = { Icon(Icons.Default.Flag, null) },
                                onClick = { showMenu = false; expanded = true; showAddMs = true }
                            )
                            DropdownMenuItem(
                                text = { Text("संपादित करें (Edit)") },
                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                onClick = { showMenu = false; onEdit() }
                            )
                            DropdownMenuItem(
                                text = { Text("हटाएं (Delete)", color = StatusMissedRed) },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = StatusMissedRed) },
                                onClick = { showMenu = false; onDelete() }
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (goal.progressPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                color = if (goal.progressPercent >= 100) StatusOkGreen else tokens.accentGold,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (goal.description.isNotBlank()) {
                        Text(goal.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (milestones.isEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onManualProgress((goal.progressPercent + 10).coerceAtMost(100)) }) {
                                Text("+10% प्रगति")
                            }
                            OutlinedButton(onClick = { onManualProgress(100) }) {
                                Text("पूर्ण ✓")
                            }
                        }
                    } else {
                        Text("माइलस्टोन कदम (${milestones.count { it.isCompleted }}/${milestones.size}):", style = MaterialTheme.typography.labelMedium, color = tokens.accentGold)
                        milestones.forEach { ms ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onToggleMilestone(ms, !ms.isCompleted) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = ms.isCompleted, onCheckedChange = { onToggleMilestone(ms, it) }, modifier = Modifier.size(32.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = ms.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (ms.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onDeleteMilestone(ms) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "हटाएं", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    if (showAddMs) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = msDraft,
                                onValueChange = { msDraft = it },
                                placeholder = { Text("नया माइलस्टोन कदम...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledIconButton(onClick = {
                                if (msDraft.isNotBlank()) {
                                    onAddMilestone(msDraft.trim())
                                    msDraft = ""
                                    showAddMs = false
                                }
                            }) { Icon(Icons.Default.Check, contentDescription = "जोड़ें") }
                        }
                    } else {
                        TextButton(onClick = { showAddMs = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("माइलस्टोन कदम जोड़ें", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalAddEditSheet(
    initialGoal: GoalEntity?,
    onDismiss: () -> Unit,
    onSave: (GoalEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initialGoal?.id) { mutableStateOf(initialGoal?.title ?: "") }
    var description by remember(initialGoal?.id) { mutableStateOf(initialGoal?.description ?: "") }
    var category by remember(initialGoal?.id) { mutableStateOf(initialGoal?.category ?: GOAL_CATEGORIES.first()) }
    var priority by remember(initialGoal?.id) { mutableIntStateOf(initialGoal?.priority ?: 2) }
    var targetDate by remember(initialGoal?.id) { mutableStateOf(initialGoal?.targetDate ?: "") }
    var showTitleError by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (initialGoal == null) "नया लक्ष्य जोड़ें" else "लक्ष्य संपादित करें",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; if (showTitleError && it.isNotBlank()) showTitleError = false },
                label = { Text("लक्ष्य का नाम") },
                isError = showTitleError,
                supportingText = if (showTitleError) { { Text("कृपया लक्ष्य का नाम लिखें") } } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("विवरण / क्यों ज़रूरी है?") }, modifier = Modifier.fillMaxWidth())
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(GOAL_CATEGORIES) { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "उच्च", 2 to "मध्यम", 3 to "सामान्य").forEach { (p, lbl) ->
                    FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(lbl) })
                }
            }
            OutlinedTextField(
                value = targetDate,
                onValueChange = { targetDate = it },
                label = { Text("लक्ष्य तिथि YYYY-MM-DD (वैकल्पिक)") },
                placeholder = { Text(LocalDate.now().plusDays(30).toString()) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (title.isBlank()) { showTitleError = true; return@Button }
                    run {
                        val cleanDate = targetDate.trim().takeIf { it.isNotEmpty() }
                        val g = initialGoal?.copy(
                            title = title.trim(),
                            description = description.trim(),
                            category = category,
                            priority = priority,
                            targetDate = cleanDate
                        ) ?: GoalEntity(
                            title = title.trim(),
                            description = description.trim(),
                            category = category,
                            priority = priority,
                            startDate = LocalDate.now().toString(),
                            targetDate = cleanDate
                        )
                        onSave(g)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (initialGoal == null) "लक्ष्य सेव करें" else "बदलाव सेव करें", fontWeight = FontWeight.Bold)
            }
        }
    }
}
