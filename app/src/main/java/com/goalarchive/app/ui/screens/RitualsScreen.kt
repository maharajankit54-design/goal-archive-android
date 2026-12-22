package com.goalarchive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.goalarchive.app.data.db.RitualEntity
import com.goalarchive.app.domain.DevotionalDeity
import com.goalarchive.app.domain.RitualCalculator
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.DevotionalHeaderCard
import com.goalarchive.app.ui.components.EmptyStateCard
import com.goalarchive.app.ui.components.SectionCard
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun RitualsScreen(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    val rituals by vm.rituals.collectAsState()
    val allLogs by vm.allRitualLogs.collectAsState()
    val dateStr by vm.selectedDate.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    var customEntryRitual by remember { mutableStateOf<RitualEntity?>(null) }
    var selectedDeity by remember { mutableStateOf(DevotionalDeity.SHIVA) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    fun debouncedLog(ritualId: Long, count: Int, malas: Int = 0) {
        val now = System.currentTimeMillis()
        if (now - lastTapMs < 400L) return
        lastTapMs = now
        scope.launch { vm.repo.logJap(ritualId, dateStr, count, malas) }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = "नया अनुष्ठान")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item { Text("पूजा / पाठ / जाप अनुष्ठान", style = MaterialTheme.typography.headlineSmall) }

            // Devotional Gallery Switcher (All 5 Offline Paintings)
            item {
                DevotionalHeaderCard(deity = selectedDeity)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DevotionalDeity.entries) { d ->
                        FilterChip(
                            selected = selectedDeity == d,
                            onClick = { selectedDeity = d },
                            label = { Text(d.titleHi) }
                        )
                    }
                }
            }

            if (rituals.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "कोई अनुष्ठान नहीं जुड़ा",
                        subtitle = "संकल्प कुल लक्ष्य (जैसे 6,00,000) और दैनिक लक्ष्य (जैसे 700) जोड़ें।",
                        actionLabel = "अनुष्ठान जोड़ें",
                        onAction = { showAdd = true }
                    )
                }
            } else {
                items(rituals) { ritual ->
                    val rLogs = allLogs.filter { it.ritualId == ritual.id }.sortedByDescending { it.createdAt }
                    val todayActual = rLogs.filter { it.date == dateStr }.fold(0L) { acc, l -> acc + l.actualCount }
                    val p = RitualCalculator.calculateProgress(
                        ritual.totalTarget.toLong(), ritual.dailyTarget, rLogs.map { it.actualCount }, todayActual
                    )
                    SectionCard {
                        Text(ritual.name, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(progress = { p.percentage / 100f }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text("कुल: ${p.totalActual} / ${p.totalTarget} (बाकी: ${p.totalRemaining}) • ${"%.1f".format(p.percentage)}%", style = MaterialTheme.typography.bodyMedium)
                        Text("आज: ${p.todayActual} / ${p.dailyTarget} (आज बाकी: ${p.todayRemaining})", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { debouncedLog(ritual.id, ritual.countPerMala, 1) }) { Text("+1 माला") }
                            FilledTonalButton(onClick = { debouncedLog(ritual.id, 100, 0) }) { Text("+100") }
                            OutlinedButton(onClick = { customEntryRitual = ritual }) { Text("कस्टम") }
                        }
                        if (rLogs.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            rLogs.take(3).forEach { log ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${log.date}: ${log.actualCount} जाप", style = MaterialTheme.typography.bodyMedium)
                                    IconButton(onClick = { scope.launch { vm.repo.deleteRitualLog(log) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = "प्रविष्टि हटाएँ")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    customEntryRitual?.let { selectedRitual ->
        var countText by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { customEntryRitual = null },
            title = { Text("${selectedRitual.name} — जाप दर्ज करें") },
            text = {
                OutlinedTextField(
                    value = countText,
                    onValueChange = { countText = it.filter(Char::isDigit); err = null },
                    label = { Text("वास्तविक जाप संख्या") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = err != null,
                    supportingText = err?.let { { Text(it) } }
                )
            },
            confirmButton = {
                Button(onClick = {
                    val v = countText.toIntOrNull()
                    if (v == null || v < 0) err = "कृपया सही संख्या लिखें"
                    else {
                        val rId = selectedRitual.id
                        customEntryRitual = null
                        scope.launch { vm.repo.logJap(rId, dateStr, v, 0) }
                    }
                }) { Text("जोड़ें") }
            },
            dismissButton = { TextButton(onClick = { customEntryRitual = null }) { Text("रद्द करें") } }
        )
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var total by remember { mutableStateOf("600000") }
        var daily by remember { mutableStateOf("700") }
        var perMala by remember { mutableStateOf("108") }
        var nameError by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("नया अनुष्ठान / संकल्प") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; if (nameError && it.isNotBlank()) nameError = false },
                        label = { Text("अनुष्ठान / मंत्र नाम") },
                        isError = nameError,
                        supportingText = if (nameError) { { Text("कृपया अनुष्ठान/मंत्र का नाम लिखें") } } else null,
                        singleLine = true
                    )
                    OutlinedTextField(value = total, onValueChange = { total = it.filter(Char::isDigit) }, label = { Text("कुल लक्ष्य") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = daily, onValueChange = { daily = it.filter(Char::isDigit) }, label = { Text("दैनिक लक्ष्य") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = perMala, onValueChange = { perMala = it.filter(Char::isDigit) }, label = { Text("1 माला में जाप संख्या") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank()) { nameError = true; return@Button }
                    run {
                        scope.launch {
                            vm.repo.addRitual(
                                RitualEntity(
                                    name = name.trim(),
                                    totalTarget = total.toIntOrNull()?.coerceAtLeast(1) ?: 100000,
                                    dailyTarget = daily.toIntOrNull()?.coerceAtLeast(1) ?: 108,
                                    countPerMala = perMala.toIntOrNull()?.coerceAtLeast(1) ?: 108,
                                    startDate = LocalDate.now().toString()
                                )
                            )
                            showAdd = false
                        }
                    }
                }) { Text("सहेजें") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("रद्द करें") } }
        )
    }
}
