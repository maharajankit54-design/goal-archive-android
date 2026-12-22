package com.goalarchive.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.goalarchive.app.services.ReportExporter
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.SectionCard
import com.goalarchive.app.ui.theme.StatusMissedRed
import com.goalarchive.app.ui.theme.StatusOkGreen
import com.goalarchive.app.ui.theme.StatusPendingAmber
import kotlinx.coroutines.launch
import java.time.YearMonth

@Composable
fun CalendarReportScreen(
    vm: MainViewModel,
    onSelectDateAndOpenToday: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report by vm.monthlyReport.collectAsState()
    val monthStr by vm.selectedMonth.collectAsState()
    val ym = runCatching { YearMonth.parse(monthStr) }.getOrElse { YearMonth.now() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.selectedMonth.value = ym.minusMonths(1).toString() }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "पिछला महीना")
                }
                Text("कैलेंडर व रिपोर्ट (${report.monthPrefix})", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = {
                    val next = ym.plusMonths(1)
                    if (!next.isAfter(YearMonth.now())) vm.selectedMonth.value = next.toString()
                }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "अगला महीना")
                }
            }
        }

        item {
            SectionCard {
                Text("मासिक कैलेंडर (तारीख पर टैप करें)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("हरा: OK • पीला: आंशिक • लाल: छूटा • धूसर: कोई डेटा नहीं", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                report.calendarDays.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        week.forEach { day ->
                            val bg = when (day.status) {
                                "OK" -> StatusOkGreen.copy(alpha = 0.2f)
                                "MISSED" -> StatusMissedRed.copy(alpha = 0.2f)
                                "PARTIAL" -> StatusPendingAmber.copy(alpha = 0.2f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val fg = when (day.status) {
                                "OK" -> StatusOkGreen
                                "MISSED" -> StatusMissedRed
                                "PARTIAL" -> StatusPendingAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        vm.selectedDate.value = day.date
                                        onSelectDateAndOpenToday()
                                    }
                            ) {
                                Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text("${day.dayOfMonth}", color = fg, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        if (!report.hasData) {
            item { SectionCard { Text("इस महीने के लिए डेटा उपलब्ध नहीं है।", style = MaterialTheme.typography.titleMedium) } }
        } else {
            item {
                SectionCard {
                    Text("नियम पूर्ण दिन: ${report.rulesCompletedDays}", style = MaterialTheme.typography.bodyLarge)
                    Text("पाठ पूर्ण दिन: ${report.scriptureCompletedDays}", style = MaterialTheme.typography.bodyLarge)
                    Text("कुल जाप संख्या: ${report.totalJapCount}", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(6.dp))
                    Text("OK: ${report.okCount} • छूटा: ${report.missedCount} • तय नहीं: ${report.notMarkedCount}", style = MaterialTheme.typography.bodyMedium)
                }
            }
            item {
                SectionCard {
                    Text("समय विभाजन (24 घंटे/दिन सीमा के भीतर)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("कुल लॉग घंटे: ${"%.1f".format(report.totalLoggedHours)} घं", style = MaterialTheme.typography.bodyLarge)
                    Text("अनलॉगेड घंटे: ${"%.1f".format(report.totalUnloggedHours)} घं", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    report.categoryHours.forEach { (cat, hrs) ->
                        Text("• $cat: ${"%.2f".format(hrs)} घंटे", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        scope.launch {
                            runCatching {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    ReportExporter.exportCsvAndShare(context, report)
                                }
                            }.onFailure { vm.notifyUser("CSV एक्सपोर्ट विफल: ${it.localizedMessage ?: ""}") }
                        }
                    }) { Text("CSV Export") }
                    FilledTonalButton(onClick = {
                        scope.launch {
                            runCatching {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    ReportExporter.exportPdfAndShare(context, report)
                                }
                            }.onFailure { vm.notifyUser("PDF एक्सपोर्ट विफल: ${it.localizedMessage ?: ""}") }
                        }
                    }) { Text("PDF Export") }
                }
            }
        }
    }
}

@Composable
fun DailyReviewScreen(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    val dateStr by vm.selectedDate.collectAsState()
    val review by vm.dailyReview.collectAsState()
    var goodNote by remember(review) { mutableStateOf(review?.goodNote ?: "") }
    var improveNote by remember(review) { mutableStateOf(review?.improveNote ?: "") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item { Text("दिन का समापन ($dateStr)", style = MaterialTheme.typography.headlineSmall) }
        item {
            SectionCard {
                OutlinedTextField(value = goodNote, onValueChange = { goodNote = it }, label = { Text("आज क्या अच्छा हुआ?") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = improveNote, onValueChange = { improveNote = it }, label = { Text("कल क्या सुधारना है?") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    scope.launch {
                        vm.repo.saveReview(dateStr, goodNote.trim(), improveNote.trim())
                        vm.notifyUser("दैनिक समीक्षा सहेजी गई")
                    }
                }) { Text("Save Day Review") }
            }
        }
    }
}
