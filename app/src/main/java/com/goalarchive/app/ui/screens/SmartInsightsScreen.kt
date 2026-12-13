package com.goalarchive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.goalarchive.app.domain.TaskStatus
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.AnimatedDisciplineRing
import com.goalarchive.app.ui.components.SectionCard
import com.goalarchive.app.ui.components.StatPillTile
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import com.goalarchive.app.ui.theme.StatusMissedRed
import com.goalarchive.app.ui.theme.StatusOkGreen
import com.goalarchive.app.ui.theme.StatusPendingAmber
import java.time.LocalDate

private val WEEKDAY_HINDI = listOf("सोमवार", "मंगलवार", "बुधवार", "गुरुवार", "शुक्रवार", "शनिवार", "रविवार")

@Composable
fun SmartInsightsScreen(vm: MainViewModel) {
    val tokens = LocalGoalArchiveTokens.current
    val rules by vm.activeRules.collectAsState()
    val allLogs by vm.allRuleLogs.collectAsState()
    val goals by vm.activeGoals.collectAsState()
    val allRitualLogs by vm.allRitualLogs.collectAsState()

    val today = remember { LocalDate.now() }
    val last30Dates = remember(today) { (0L..29L).map { today.minusDays(it).toString() }.toSet() }
    val activeCount = rules.count { !it.isPaused }.coerceAtLeast(1)

    val logs30 = remember(allLogs, last30Dates) { allLogs.filter { it.date in last30Dates } }
    val ok30 = logs30.count { it.status == TaskStatus.OK.name }
    val missed30 = logs30.count { it.status == TaskStatus.MISSED.name }
    val consistency30 = ((ok30 * 100) / (activeCount * 30)).coerceIn(0, 100)
    val consistency7 = vm.calculateSevenDayConsistency(today.toString())

    val okByWeekday = remember(logs30) {
        logs30.filter { it.status == TaskStatus.OK.name }
            .mapNotNull { runCatching { LocalDate.parse(it.date).dayOfWeek.value }.getOrNull() }
            .groupingBy { it }.eachCount()
    }
    val bestWeekday = okByWeekday.maxByOrNull { it.value }?.key?.let { WEEKDAY_HINDI[it - 1] } ?: "पर्याप्त डेटा नहीं"

    val missedByWeekday = remember(logs30) {
        logs30.filter { it.status == TaskStatus.MISSED.name }
            .mapNotNull { runCatching { LocalDate.parse(it.date).dayOfWeek.value }.getOrNull() }
            .groupingBy { it }.eachCount()
    }
    val weakWeekday = missedByWeekday.maxByOrNull { it.value }?.key?.let { WEEKDAY_HINDI[it - 1] } ?: "कोई नहीं ✓"

    val topReason = remember(logs30) {
        logs30.filter { it.status == TaskStatus.MISSED.name && it.note.isNotBlank() }
            .groupingBy { it.note.trim() }.eachCount()
            .maxByOrNull { it.value }?.key ?: "अभी कोई कारण दर्ज नहीं"
    }

    val totalJap30 = remember(allRitualLogs, last30Dates) {
        allRitualLogs.filter { it.date in last30Dates }.sumOf { it.actualCount.toLong() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Insights, contentDescription = null, tint = tokens.accentGold)
                Text("स्मार्ट इनसाइट्स (30 दिन)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Text(
                "आपके ऑफ़लाइन डेटा से स्वचालित पैटर्न विश्लेषण — क्या चल रहा है और कहाँ सुधार चाहिए।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AnimatedDisciplineRing(progress = consistency30 / 100f, label = "30-दिन स्कोर", size = 88.dp)
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatPillTile("$consistency7%", "7-दिन", tokens.accentGold, Modifier.weight(1f))
                        StatPillTile("$ok30", "पूर्ण ✓", StatusOkGreen, Modifier.weight(1f))
                        StatPillTile("$missed30", "छूटे ✗", StatusMissedRed, Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("पैटर्न विश्लेषण", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.accentGold)
                    Text("• सबसे मजबूत दिन: $bestWeekday", style = MaterialTheme.typography.bodyMedium)
                    Text("• सबसे ज़्यादा छूटने वाला दिन: $weakWeekday", style = MaterialTheme.typography.bodyMedium)
                    Text("• छूटने का प्रमुख कारण: $topReason", style = MaterialTheme.typography.bodyMedium)
                    Text("• पिछले 30 दिन का कुल जप: $totalJap30", style = MaterialTheme.typography.bodyMedium)
                    Text("• सक्रिय लक्ष्य: ${goals.size} (पूर्ण: ${goals.count { it.isCompleted || it.progressPercent >= 100 }})", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
