package com.goalarchive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.AnimatedDisciplineRing
import com.goalarchive.app.ui.components.SectionCard
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import com.goalarchive.app.ui.theme.StatusOkGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private val FOCUS_PRESETS = listOf(10, 15, 25, 45, 60)
private val FOCUS_TAGS = listOf("ध्यान व साधना", "स्वाध्याय", "ज्योतिष अध्ययन", "YouTube काम", "गहन कार्य")

@Composable
fun FocusTimerScreen(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val tokens = LocalGoalArchiveTokens.current
    val categories by vm.timeCategories.collectAsState()

    var selectedMinutes by remember { mutableIntStateOf(25) }
    var remainingSeconds by remember { mutableIntStateOf(25 * 60) }
    var isRunning by remember { mutableStateOf(false) }
    var selectedTag by remember { mutableStateOf(FOCUS_TAGS.first()) }

    LaunchedEffect(isRunning, remainingSeconds) {
        if (isRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds == 0) {
                isRunning = false
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                runCatching {
                    val uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                    android.media.RingtoneManager.getRingtone(context, uri)?.play()
                }
                vm.uiMessage.emit("🔔 फोकस सत्र पूर्ण हुआ! अब इसे 24h समय लॉग में सेव कर सकते हैं।")
            }
        }
    }

    val totalSeconds = (selectedMinutes * 60).coerceAtLeast(1)
    val elapsedSeconds = (totalSeconds - remainingSeconds).coerceAtLeast(0)
    val progress = elapsedSeconds.toFloat() / totalSeconds.toFloat()
    val mm = remainingSeconds / 60
    val ss = remainingSeconds % 60

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
    ) {
        item {
            Text("फोकस / साधना टाइमर", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "बिना भटकाव के ध्यान, जप, स्वाध्याय या काम के लिए गहन सत्र चलाएं।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FOCUS_TAGS) { tag ->
                    FilterChip(
                        selected = selectedTag == tag,
                        onClick = { selectedTag = tag },
                        label = { Text(tag) }
                    )
                }
            }
        }

        item {
            SectionCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(selectedTag, style = MaterialTheme.typography.titleMedium, color = tokens.accentGold, fontWeight = FontWeight.Bold)
                    AnimatedDisciplineRing(
                        progress = progress,
                        label = String.format("%02d:%02d", mm, ss),
                        size = 168.dp,
                        strokeWidth = 12.dp
                    )
                    Text(
                        text = String.format("%02d:%02d शेष", mm, ss),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Preset duration pills
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(FOCUS_PRESETS) { mins ->
                            FilterChip(
                                selected = selectedMinutes == mins,
                                onClick = {
                                    isRunning = false
                                    selectedMinutes = mins
                                    remainingSeconds = mins * 60
                                },
                                label = { Text("${mins} मि.") }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isRunning = !isRunning
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRunning) "विराम (Pause)" else "शुरू करें", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                isRunning = false
                                remainingSeconds = selectedMinutes * 60
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("रीसेट")
                        }
                    }

                    if (elapsedSeconds >= 60) {
                        val minsDone = (elapsedSeconds / 60).coerceAtLeast(1)
                        FilledTonalButton(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        val nowMins = (LocalTime.now().hour * 60 + LocalTime.now().minute).coerceIn(1, 1440)
                                        val startMins = (nowMins - minsDone).coerceAtLeast(0)
                                        val endMins = nowMins.coerceAtLeast(startMins + 1).coerceAtMost(1440)
                                        val cat = categories.firstOrNull { it.name.contains("पूजा") || it.name.contains("स्वाध्याय") } ?: categories.firstOrNull()
                                        if (cat != null) {
                                            val res = vm.repo.addManualTimeEntry(
                                                date = LocalDate.now().toString(),
                                                categoryId = cat.id,
                                                startMin = startMins,
                                                endMin = endMins,
                                                note = "फोकस सत्र: $selectedTag ($minsDone मि.)",
                                                attachAsSecondaryTagIfOverlap = true
                                            )
                                            if (res.isSuccess) {
                                                isRunning = false
                                                remainingSeconds = selectedMinutes * 60
                                                vm.uiMessage.emit("✅ $minsDone मिनट 24h समय लॉग में सेव हुए")
                                            } else {
                                                vm.uiMessage.emit(res.exceptionOrNull()?.message ?: "समय सेव नहीं हो सका")
                                            }
                                        } else {
                                            vm.uiMessage.emit("कोई समय श्रेणी उपलब्ध नहीं है")
                                        }
                                    }.onFailure {
                                        vm.uiMessage.emit("सेव करने में त्रुटि: ${it.localizedMessage ?: "पुनः प्रयास करें"}")
                                    }
                                }
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = StatusOkGreen.copy(alpha = 0.16f), contentColor = StatusOkGreen)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("$minsDone मि. को 24h समय लॉग में सेव करें")
                        }
                    }
                }
            }
        }
    }
}
