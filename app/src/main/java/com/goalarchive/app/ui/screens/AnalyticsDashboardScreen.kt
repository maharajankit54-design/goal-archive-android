package com.goalarchive.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.goalarchive.app.domain.RoutineEngine
import com.goalarchive.app.services.ReportExporter
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.SectionCard
import com.goalarchive.app.ui.components.StatPillTile
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import com.goalarchive.app.ui.theme.StatusMissedRed
import com.goalarchive.app.ui.theme.StatusOkGreen
import com.goalarchive.app.ui.theme.StatusPendingAmber
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

private val IDLE_TAGS = listOf("फालतू समय / Reels", "आराम / विश्राम", "घर का काम", "यात्रा / बाहर", "भोजन / व्यक्तिगत", "अन्य")

@Composable
fun AnalyticsDashboardScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val monthlyReport by vm.monthlyReport.collectAsState()
    val tokens = LocalGoalArchiveTokens.current
    val selectedDate by vm.selectedDate.collectAsState()
    val settings by vm.settings.collectAsState()
    val allLogs by vm.allRoutineLogs.collectAsState()
    val idleLogsToday by vm.idleLogsForSelectedDate.collectAsState()

    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var showIdleDialog by remember { mutableStateOf(false) }

    val committedTargetMins = settings?.dailyCommittedTargetMinutes ?: 600
    val sleepTargetMins = settings?.dailySleepTargetMinutes ?: 480
    val logsByDate = remember(allLogs) { allLogs.groupBy { it.date } }

    // Daily %
    val selSecs = logsByDate[selectedDate]?.sumOf { it.actualSeconds } ?: 0L
    val selMins = (selSecs / 60L).toInt()
    val dailyPct = RoutineEngine.calculateDailyLoadingPercent(selSecs, committedTargetMins)

    // Weekly % (last 7 days ending at selectedDate)
    val endDate = remember(selectedDate) { runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() } }
    val last7 = remember(endDate, logsByDate, committedTargetMins) {
        (6L downTo 0L).map { off ->
            val d = endDate.minusDays(off)
            val secs = logsByDate[d.toString()]?.sumOf { it.actualSeconds + it.carryOverCompletedSeconds } ?: 0L
            d to RoutineEngine.calculateDailyLoadingPercent(secs, committedTargetMins)
        }
    }
    val weeklyAvgPct = if (last7.isEmpty()) 0 else last7.map { it.second }.average().toInt()

    // Monthly %
    val monthPrefix = currentMonth.toString()
    val daysInMonth = currentMonth.lengthOfMonth()
    val monthDayPcts = remember(currentMonth, logsByDate, committedTargetMins) {
        (1..daysInMonth).associate { day ->
            val iso = currentMonth.atDay(day).toString()
            val list = logsByDate[iso].orEmpty()
            val secs = list.sumOf { it.actualSeconds + it.carryOverCompletedSeconds }
            val hasCarry = list.any { it.carryOverCompletedSeconds > 0L }
            day to (RoutineEngine.calculateDailyLoadingPercent(secs, committedTargetMins) to hasCarry)
        }
    }
    val activeMonthDays = monthDayPcts.values.filter { it.first > 0 }
    val monthlyAvgPct = if (activeMonthDays.isEmpty()) 0 else activeMonthDays.map { it.first }.average().toInt()

    // 24-Hour Accountability Breakdown
    val idleMinsToday = remember(idleLogsToday) { idleLogsToday.sumOf { it.durationMinutes } }
    val breakdown = remember(selMins, sleepTargetMins, idleMinsToday) {
        RoutineEngine.calculate24HourBreakdown(selMins, sleepTargetMins, idleMinsToday)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            Text("दैनिक / साप्ताहिक / मासिक विश्लेषण", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // 1. THREE LOADING BARS (DAILY / WEEKLY / MONTHLY)
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LoadingBarRow("दैनिक लोड ($selectedDate)", dailyPct, "${RoutineEngine.formatMinutesToHrMin(selMins)} / ${RoutineEngine.formatMinutesToHrMin(committedTargetMins)}", tokens.accentGold)
                    LoadingBarRow("साप्ताहिक औसत (7 दिन)", weeklyAvgPct, "पिछले 7 दिन का औसत", StatusOkGreen)
                    LoadingBarRow("मासिक औसत ($monthPrefix)", monthlyAvgPct, "${activeMonthDays.size} सक्रिय दिन", StatusPendingAmber)
                }
            }
        }

        // 2. 7-DAY BAR CHART
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("साप्ताहिक प्रदर्शन (7 दिन)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(92.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        last7.forEach { (date, pct) ->
                            val barColor = when {
                                pct >= 85 -> StatusOkGreen
                                pct >= 50 -> tokens.accentGold
                                pct > 0 -> StatusPendingAmber
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            Column(
                                modifier = Modifier.weight(1f).clickable { vm.selectedDate.value = date.toString() },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text("$pct%", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .height(((pct / 100f) * 52f).coerceAtLeast(6f).dp)
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(barColor)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("${date.dayOfMonth}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // 3. MONTHLY COLOR-CODED % CALENDAR
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "पिछला माह")
                        }
                        Text("मासिक % कैलेंडर ($monthPrefix)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.accentGold)
                        IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "अगला माह")
                        }
                    }
                    val firstDay = currentMonth.atDay(1)
                    val leadEmpty = firstDay.dayOfWeek.value - 1
                    val rows = (leadEmpty + daysInMonth + 6) / 7
                    for (r in 0 until rows) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 0 until 7) {
                                val dayNum = r * 7 + c - leadEmpty + 1
                                if (dayNum < 1 || dayNum > daysInMonth) {
                                    Spacer(Modifier.weight(1f))
                                } else {
                                    val (pct, hasCarry) = monthDayPcts[dayNum] ?: (0 to false)
                                    val iso = currentMonth.atDay(dayNum).toString()
                                    val bg = when {
                                        pct >= 90 -> StatusOkGreen.copy(alpha = 0.25f)
                                        pct >= 65 -> tokens.accentGold.copy(alpha = 0.25f)
                                        pct >= 35 -> StatusPendingAmber.copy(alpha = 0.25f)
                                        pct > 0 -> StatusMissedRed.copy(alpha = 0.22f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bg)
                                            .clickable { vm.selectedDate.value = iso }
                                            .padding(vertical = 5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("$dayNum", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = if (pct > 0) "${pct}%${if (hasCarry) "✓" else ""}" else "-",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. 24-HOUR ACCOUNTABILITY BREAKDOWN + IDLE CHECK-IN LOGS
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("24-घंटे का पूरा हिसाब", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FilledTonalButton(onClick = { showIdleDialog = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("खाली समय दर्ज करें", fontSize = 12.sp)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatPillTile(RoutineEngine.formatMinutesToHrMin(breakdown.workMinutes), "काम", StatusOkGreen, Modifier.weight(1f))
                        StatPillTile(RoutineEngine.formatMinutesToHrMin(breakdown.sleepMinutes), "नींद", tokens.accentGold, Modifier.weight(1f))
                        StatPillTile(RoutineEngine.formatMinutesToHrMin(breakdown.idleMinutes), "अन्य/फालतू", StatusMissedRed, Modifier.weight(1f))
                        StatPillTile(RoutineEngine.formatMinutesToHrMin(breakdown.unaccountedMinutes), "अज्ञात", StatusPendingAmber, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            ReportExporter.exportCsvAndShare(context, monthlyReport)
                                        }
                                    }.onFailure { vm.notifyUser("CSV एक्सपोर्ट विफल") }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("CSV रिपोर्ट") }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            ReportExporter.exportPdfAndShare(context, monthlyReport)
                                        }
                                    }.onFailure { vm.notifyUser("PDF एक्सपोर्ट विफल") }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("PDF रिपोर्ट") }
                    }
                    if (idleLogsToday.isNotEmpty()) {
                        HorizontalDivider()
                        Text("आज दर्ज खाली/अन्य समय:", style = MaterialTheme.typography.labelMedium, color = tokens.accentGold)
                        idleLogsToday.forEach { log ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${log.activityTag} • ${log.durationMinutes} मि.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    if (log.note.isNotBlank()) {
                                        Text(log.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { scope.launch { vm.repo.deleteIdleLog(log) } }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "हटाएं", modifier = Modifier.size(16.dp), tint = StatusMissedRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showIdleDialog) {
        IdleCheckInDialog(
            onDismiss = { showIdleDialog = false },
            onSave = { tag, mins, note ->
                scope.launch {
                    vm.repo.logIdleActivity(selectedDate, mins, tag, note)
                    vm.uiMessage.emit("$tag ($mins मि.) 24h हिसाब में दर्ज हुआ")
                    showIdleDialog = false
                }
            }
        )
    }
}

@Composable
private fun LoadingBarRow(title: String, pct: Int, sub: String, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text("$pct%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
        }
        LinearProgressIndicator(
            progress = { (pct / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun IdleCheckInDialog(
    onDismiss: () -> Unit,
    onSave: (String, Int, String) -> Unit
) {
    var selectedTag by remember { mutableStateOf(IDLE_TAGS.first()) }
    var durationMins by remember { mutableIntStateOf(60) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("आप अभी क्या कर रहे थे?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(IDLE_TAGS) { tag ->
                        FilterChip(selected = selectedTag == tag, onClick = { selectedTag = tag }, label = { Text(tag, fontSize = 12.sp) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 60, 90, 120).forEach { m ->
                        FilterChip(selected = durationMins == m, onClick = { durationMins = m }, label = { Text("${m} मि.") })
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("संक्षिप्त नोट (वैकल्पिक)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedTag, durationMins, note) }) { Text("दर्ज करें") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("रद्द") } }
    )
}
