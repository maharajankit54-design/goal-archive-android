package com.goalarchive.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.goalarchive.app.data.db.TaskEntity
import com.goalarchive.app.domain.TaskStatus
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.SectionCard
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import com.goalarchive.app.ui.theme.StatusMissedRed
import com.goalarchive.app.ui.theme.StatusOkGreen
import java.time.LocalDate

private val PENDING_CATEGORIES = listOf(
    "कुंडली/मुहूर्त",
    "बाज़ार/सामान",
    "कॉल/मैसेज",
    "देना/लेना",
    "अन्य"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingWorkScreen(vm: MainViewModel) {
    val haptic = LocalHapticFeedback.current
    val tokens = LocalGoalArchiveTokens.current
    val tasks by vm.activeTasks.collectAsState()

    var quickText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PENDING_CATEGORIES.first()) }
    var activeFilter by remember { mutableStateOf("सभी") }
    var inputError by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }

    val pendingList = remember(tasks, activeFilter) {
        tasks.filter { it.endDate.isNullOrBlank() }.filter { task ->
            when (activeFilter) {
                "सभी", "बकाया" -> true
                "पूर्ण" -> false
                else -> task.category == activeFilter
            }
        }
    }
    val completedList = remember(tasks, activeFilter) {
        tasks.filter { !it.endDate.isNullOrBlank() }.filter { task ->
            when (activeFilter) {
                "सभी", "पूर्ण" -> true
                "बकाया" -> false
                else -> task.category == activeFilter
            }
        }
    }
    val totalPendingCount = remember(tasks) { tasks.count { it.endDate.isNullOrBlank() } }
    val totalDoneCount = remember(tasks) { tasks.count { !it.endDate.isNullOrBlank() } }

    fun addQuickTask() {
        val clean = quickText.trim()
        if (clean.isEmpty()) {
            inputError = true
            return
        }
        val cat = selectedCategory
        val today = LocalDate.now().toString()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        vm.safeDbAction(
            successMsg = "✅ पेंडिंग काम जोड़ा गया",
            onDone = {
                quickText = ""
                inputError = false
            }
        ) {
            vm.repo.addTask(
                TaskEntity(
                    title = clean,
                    category = cat,
                    startDate = today,
                    endDate = null
                )
            )
        }
    }

    fun toggleTaskDone(task: TaskEntity) {
        val nowDone = task.endDate.isNullOrBlank()
        val today = LocalDate.now().toString()
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        vm.safeDbAction(
            successMsg = if (nowDone) "✅ पूर्ण: ${task.title}" else "↩ वापस पेंडिंग में रखा गया"
        ) {
            vm.repo.updateTask(task.copy(endDate = if (nowDone) today else null))
            vm.repo.setTaskStatus(
                taskId = task.id,
                date = today,
                newStatus = if (nowDone) TaskStatus.OK else TaskStatus.PENDING
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
    ) {
        // 1. Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("पेंडिंग काम (रोज़ के काम)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "कुंडली, मुहूर्त, बाज़ार या कोई भी काम लिखें और 1 टैप में टिक करें",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.accentGold.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$totalPendingCount बाकी",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accentGold
                    )
                }
            }
        }

        // 2. Ultra-Fast 1-Second Inline Add Card
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = quickText,
                            onValueChange = {
                                quickText = it
                                if (inputError && it.isNotBlank()) inputError = false
                            },
                            placeholder = { Text("जैसे: शर्मा जी की कुंडली देखना, बाज़ार से सामान...") },
                            isError = inputError,
                            supportingText = if (inputError) {
                                { Text("कृपया पहले काम लिखें") }
                            } else null,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { addQuickTask() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.accentGold,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "जोड़ें", modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("जोड़ें", fontWeight = FontWeight.Bold)
                        }
                    }

                    // 1-Tap Category Chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PENDING_CATEGORIES) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Quick Filter Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val filters = listOf("सभी", "बकाया") + PENDING_CATEGORIES + listOf("पूर्ण")
                items(filters) { f ->
                    FilterChip(
                        selected = activeFilter == f,
                        onClick = { activeFilter = f },
                        label = {
                            val lbl = when (f) {
                                "बकाया" -> "बकाया ($totalPendingCount)"
                                "पूर्ण" -> "पूर्ण ($totalDoneCount)"
                                else -> f
                            }
                            Text(lbl, fontSize = 12.sp)
                        }
                    )
                }
            }
        }

        // 4. Pending Items List
        if (pendingList.isEmpty() && activeFilter != "पूर्ण") {
            item {
                SectionCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = StatusOkGreen, modifier = Modifier.size(34.dp))
                        Text("कोई पेंडिंग काम बाकी नहीं!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("ऊपर बॉक्स में लिखकर तुरंत नया काम जोड़ें।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else if (pendingList.isNotEmpty()) {
            item {
                Text(
                    "बकाया काम (${pendingList.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.accentGold
                )
            }
            items(pendingList, key = { "pw_p_${it.id}" }) { task ->
                PendingWorkRowCard(
                    task = task,
                    isDone = false,
                    onToggle = { toggleTaskDone(task) },
                    onEdit = { editingTask = task },
                    onDelete = {
                        vm.safeDbAction(successMsg = "काम हटाया गया") {
                            vm.repo.deleteTask(task)
                        }
                    }
                )
            }
        }

        // 5. Completed Items Section
        if (completedList.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "पूर्ण हुए काम (${completedList.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = StatusOkGreen
                    )
                    TextButton(
                        onClick = {
                            val toClear = completedList.toList()
                            vm.safeDbAction(successMsg = "✅ सभी पूर्ण काम साफ किए गए") {
                                toClear.forEach { vm.repo.deleteTask(it) }
                            }
                        }
                    ) {
                        Text("पूर्ण साफ करें", color = StatusMissedRed, fontSize = 12.sp)
                    }
                }
            }
            items(completedList, key = { "pw_d_${it.id}" }) { task ->
                PendingWorkRowCard(
                    task = task,
                    isDone = true,
                    onToggle = { toggleTaskDone(task) },
                    onEdit = { editingTask = task },
                    onDelete = {
                        vm.safeDbAction(successMsg = "काम हटाया गया") {
                            vm.repo.deleteTask(task)
                        }
                    }
                )
            }
        }
    }

    // Edit Dialog (Scrollable + Validation)
    editingTask?.let { t ->
        var editTitle by remember(t.id) { mutableStateOf(t.title) }
        var editNote by remember(t.id) { mutableStateOf(t.description) }
        var editCat by remember(t.id) { mutableStateOf(t.category.ifBlank { PENDING_CATEGORIES.first() }) }
        var err by remember(t.id) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { editingTask = null },
            title = { Text("काम संपादित करें") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it; if (err && it.isNotBlank()) err = false },
                        label = { Text("काम का नाम") },
                        isError = err,
                        supportingText = if (err) { { Text("कृपया काम का नाम लिखें") } } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNote,
                        onValueChange = { editNote = it },
                        label = { Text("अतिरिक्त नोट / नाम / मोबाइल (वैकल्पिक)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PENDING_CATEGORIES) { c ->
                            FilterChip(selected = editCat == c, onClick = { editCat = c }, label = { Text(c, fontSize = 12.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val clean = editTitle.trim()
                    if (clean.isEmpty()) {
                        err = true
                        return@Button
                    }
                    vm.safeDbAction(
                        successMsg = "✅ काम अपडेट हो गया",
                        onDone = { editingTask = null }
                    ) {
                        vm.repo.updateTask(t.copy(title = clean, description = editNote.trim(), category = editCat))
                    }
                }) { Text("सेव करें") }
            },
            dismissButton = { TextButton(onClick = { editingTask = null }) { Text("रद्द") } }
        )
    }
}

@Composable
fun PendingWorkRowCard(
    task: TaskEntity,
    isDone: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalGoalArchiveTokens.current
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onToggle() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDone) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            if (isDone) StatusOkGreen.copy(alpha = 0.4f) else tokens.cardBorder
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onToggle, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (isDone) "पूर्ण" else "टिक करें",
                    tint = if (isDone) StatusOkGreen else tokens.accentGold,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isDone) FontWeight.Normal else FontWeight.SemiBold,
                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val meta = if (isDone) {
                    "${task.category} • पूर्ण ✓ (${task.endDate ?: ""})"
                } else {
                    "${task.category} • जोड़ा: ${task.startDate}"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDone) StatusOkGreen else tokens.accentGold
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Edit, contentDescription = "संपादित करें", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "हटाएं", modifier = Modifier.size(18.dp), tint = StatusMissedRed)
            }
        }
    }
}
