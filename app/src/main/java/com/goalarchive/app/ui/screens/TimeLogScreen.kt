package com.goalarchive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.goalarchive.app.domain.TimeAccountingEngine
import com.goalarchive.app.domain.TimeSlot
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.SectionCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TimeLogScreen(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    val dateStr by vm.selectedDate.collectAsState()
    val categories by vm.timeCategories.collectAsState()
    val entries by vm.timeEntriesForSelectedDate.collectAsState()
    val activeTimer by vm.activeTimer.collectAsState()

    var selectedCategoryId by remember(categories) { mutableStateOf(categories.firstOrNull()?.id ?: 1L) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var overlapWarning by remember { mutableStateOf<String?>(null) }
    var pendingOverlapEntry by remember { mutableStateOf<Triple<Long, Int, Int>?>(null) }

    LaunchedEffect(activeTimer) {
        val t = activeTimer
        if (t == null) {
            elapsedSec = 0L
        } else {
            while (true) {
                val ms = t.elapsedAccumulatedMillis + if (!t.isPaused) (System.currentTimeMillis() - t.startedAtEpochMillis).coerceAtLeast(0L) else 0L
                elapsedSec = ms / 1000L
                delay(1000)
            }
        }
    }

    val loggedMinutes = TimeAccountingEngine.calculateDailyLoggedMinutes(
        entries.map { TimeSlot(it.id, it.categoryId, it.startMinutesFromMidnight, it.endMinutesFromMidnight) }
    )
    val unloggedMinutes = TimeAccountingEngine.calculateUnloggedMinutes(loggedMinutes)
    val catMap = categories.associateBy { it.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item { Text("24-घंटे समय हिसाब ($dateStr)", style = MaterialTheme.typography.headlineSmall) }

        item {
            SectionCard {
                Text("लॉग: ${TimeAccountingEngine.formatMinutesHi(loggedMinutes)} / 24 घंटे", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { (loggedMinutes / 1440f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text("अनलॉगेड समय: ${TimeAccountingEngine.formatMinutesHi(unloggedMinutes)}", style = MaterialTheme.typography.bodyMedium)
            }
        }

        item {
            SectionCard {
                Text("त्वरित मैन्युअल समय जोड़ें", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val runningTimer = activeTimer
                if (runningTimer != null) {
                    val catName = catMap[runningTimer.categoryId]?.name ?: "गतिविधि"
                    val h = elapsedSec / 3600
                    val m = (elapsedSec % 3600) / 60
                    val s = elapsedSec % 60
                    Text("$catName — %02d:%02d:%02d".format(h, m, s), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            scope.launch {
                                if (runningTimer.isPaused) vm.repo.resumeActiveTimer() else vm.repo.pauseActiveTimer()
                            }
                        }) {
                            Icon(if (runningTimer.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (runningTimer.isPaused) "जारी रखें" else "रोकें")
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        val saved = vm.repo.stopAndSaveActiveTimer()
                                        vm.notifyUser("✅ ${saved} मिनट सहेजे गए")
                                    }.onFailure {
                                        vm.notifyUser("टाइमर सेव करने में त्रुटि हुई")
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("समाप्त")
                        }
                    }
                } else {
                    var expanded by remember { mutableStateOf(false) }
                    val currentCat = catMap[selectedCategoryId] ?: categories.firstOrNull()
                    Box {
                        OutlinedButton(onClick = { expanded = true }) { Text(currentCat?.name ?: "श्रेणी चुनें") }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            categories.forEach { cat ->
                                DropdownMenuItem(text = { Text(cat.name) }, onClick = { selectedCategoryId = cat.id; expanded = false })
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            scope.launch {
                                if (!vm.repo.startTimer(selectedCategoryId)) {
                                    overlapWarning = "दूसरा timer शुरू करने से पहले पहला रोकें या activity को tag के रूप में जोड़ें।"
                                }
                            }
                        }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("शुरू करें")
                        }
                        FilledTonalButton(onClick = {
                            scope.launch {
                                overlapWarning = null
                                val start = entries.maxOfOrNull { it.endMinutesFromMidnight } ?: 0
                                if (start >= 1440) { overlapWarning = "आज के पूरे 24 घंटे लॉग हो चुके हैं।"; return@launch }
                                val end = (start + 15).coerceAtMost(1440)
                                vm.repo.addManualTimeEntry(dateStr, selectedCategoryId, start, end).onFailure {
                                    if (it.message?.startsWith("OVERLAP") == true) pendingOverlapEntry = Triple(selectedCategoryId, start, end)
                                    else overlapWarning = it.message
                                }
                            }
                        }) { Text("+15 मि") }
                        FilledTonalButton(onClick = {
                            scope.launch {
                                overlapWarning = null
                                val start = entries.maxOfOrNull { it.endMinutesFromMidnight } ?: 0
                                if (start >= 1440) { overlapWarning = "आज के पूरे 24 घंटे लॉग हो चुके हैं।"; return@launch }
                                val end = (start + 30).coerceAtMost(1440)
                                vm.repo.addManualTimeEntry(dateStr, selectedCategoryId, start, end).onFailure {
                                    if (it.message?.startsWith("OVERLAP") == true) pendingOverlapEntry = Triple(selectedCategoryId, start, end)
                                    else overlapWarning = it.message
                                }
                            }
                        }) { Text("+30 मि") }
                    }
                }
            }
        }

        overlapWarning?.let { warnText ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(warnText, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }

        item { Text("आज की प्रविष्टियाँ", style = MaterialTheme.typography.titleMedium) }
        items(entries, key = { it.id }) { entry ->
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(catMap[entry.categoryId]?.name ?: "श्रेणी", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${TimeAccountingEngine.formatClockFromMinutes(entry.startMinutesFromMidnight)}–${TimeAccountingEngine.formatClockFromMinutes(entry.endMinutesFromMidnight)} (${TimeAccountingEngine.formatMinutesHi(entry.durationMinutes)})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (entry.secondaryTagCategoryIdsCsv.isNotBlank()) {
                            val tagNames = entry.secondaryTagCategoryIdsCsv.split(",")
                                .mapNotNull { it.toLongOrNull() }
                                .mapNotNull { catMap[it]?.name }
                                .joinToString(", ")
                            if (tagNames.isNotBlank()) {
                                Text("सह-गतिविधि (Tag): $tagNames", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    IconButton(onClick = { scope.launch { vm.repo.deleteTimeEntry(entry) } }) {
                        Icon(Icons.Default.Delete, contentDescription = "हटाएँ")
                    }
                }
            }
        }
    }

    pendingOverlapEntry?.let { entryTriple ->
        val (catId, sMin, eMin) = entryTriple
        AlertDialog(
            onDismissRequest = { pendingOverlapEntry = null },
            title = { Text("समय टकराव (Overlap)") },
            text = { Text("यह समय पहले से दर्ज गतिविधि से टकरा रहा है। 24 घंटे की सीमा बनाए रखने के लिए विकल्प चुनें:") },
            confirmButton = {
                Button(onClick = {
                    pendingOverlapEntry = null
                    scope.launch { vm.repo.addManualTimeEntry(dateStr, catId, sMin, eMin, attachAsSecondaryTagIfOverlap = true) }
                }) { Text("Tag के रूप में जोड़ें") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        pendingOverlapEntry = null
                        scope.launch { vm.repo.addManualTimeEntry(dateStr, catId, sMin, eMin, replaceOverlaps = true) }
                    }) { Text("बदलें") }
                    TextButton(onClick = { pendingOverlapEntry = null }) { Text("रद्द") }
                }
            }
        )
    }
}
