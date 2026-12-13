package com.goalarchive.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goalarchive.app.domain.DevotionalDeity
import com.goalarchive.app.domain.TaskStatus
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import com.goalarchive.app.ui.theme.StatusMissedRed
import com.goalarchive.app.ui.theme.StatusOkGreen
import com.goalarchive.app.ui.theme.StatusPendingAmber
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private val HINDI_MONTHS = listOf(
    "जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून",
    "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर"
)

private val HINDI_WEEKDAYS_SHORT = listOf("सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि", "रवि")

fun formatHindiMonthYear(date: LocalDate): String {
    val monthName = HINDI_MONTHS.getOrElse(date.monthValue - 1) { "" }
    return "$monthName ${date.year}"
}

fun formatHindiFullDate(date: LocalDate): String {
    val dayName = HINDI_WEEKDAYS_SHORT.getOrElse(date.dayOfWeek.value - 1) { "" }
    val monthName = HINDI_MONTHS.getOrElse(date.monthValue - 1) { "" }
    return "$dayName, ${date.dayOfMonth} $monthName"
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalGoalArchiveTokens.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardRadiusDp.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, tokens.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = if (tokens.isRoyalDark) 0.dp else 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun TopCalendarStrip(
    selectedDateIso: String,
    onSelectDate: (String) -> Unit,
    completedDates: Set<String> = emptySet(),
    partialDates: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val tokens = LocalGoalArchiveTokens.current
    val today = remember { LocalDate.now() }
    val selectedDate = remember(selectedDateIso) {
        runCatching { LocalDate.parse(selectedDateIso) }.getOrElse { today }
    }
    var showFullMonth by remember { mutableStateOf(false) }

    val weekStart = remember(selectedDate) {
        val diff = selectedDate.dayOfWeek.value - DayOfWeek.MONDAY.value
        selectedDate.minusDays(diff.toLong())
    }
    val weekDays = remember(weekStart) { (0L..6L).map { weekStart.plusDays(it) } }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardRadiusDp.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onSelectDate(selectedDate.minusWeeks(1).toString()) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "पिछला सप्ताह", modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = formatHindiMonthYear(selectedDate),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accentGold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showFullMonth = true }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    IconButton(
                        onClick = { onSelectDate(selectedDate.plusWeeks(1).toString()) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "अगला सप्ताह", modifier = Modifier.size(20.dp))
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selectedDate != today) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = tokens.accentGold.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectDate(today.toString()) }
                        ) {
                            Text(
                                text = "आज",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.accentGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { showFullMonth = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = "पूरा कैलेंडर",
                            tint = tokens.accentGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                weekDays.forEach { day ->
                    val iso = day.toString()
                    val isSelected = day == selectedDate
                    val isToday = day == today
                    val dotColor = when {
                        iso in completedDates -> StatusOkGreen
                        iso in partialDates -> StatusPendingAmber
                        else -> Color.Transparent
                    }

                    val bgColor = when {
                        isSelected -> tokens.accentGold
                        isToday -> tokens.accentGold.copy(alpha = 0.12f)
                        else -> Color.Transparent
                    }
                    val textColor = when {
                        isSelected -> MaterialTheme.colorScheme.onPrimary
                        isToday -> tokens.accentGold
                        else -> MaterialTheme.colorScheme.onSurface
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bgColor)
                            .then(
                                if (isToday && !isSelected) Modifier.border(1.dp, tokens.accentGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                else Modifier
                            )
                            .clickable { onSelectDate(iso) }
                            .padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = HINDI_WEEKDAYS_SHORT[day.dayOfWeek.value - 1],
                            fontSize = 11.sp,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = day.dayOfMonth.toString(),
                            fontSize = 15.sp,
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                            color = textColor
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (isSelected && dotColor != Color.Transparent) MaterialTheme.colorScheme.onPrimary else dotColor)
                        )
                    }
                }
            }
        }
    }

    if (showFullMonth) {
        FullMonthCalendarDialog(
            initialDate = selectedDate,
            completedDates = completedDates,
            partialDates = partialDates,
            onSelectDate = {
                onSelectDate(it)
                showFullMonth = false
            },
            onDismiss = { showFullMonth = false }
        )
    }
}

@Composable
fun FullMonthCalendarDialog(
    initialDate: LocalDate,
    completedDates: Set<String>,
    partialDates: Set<String>,
    onSelectDate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGoalArchiveTokens.current
    var currentMonth by remember { mutableStateOf(YearMonth.from(initialDate)) }
    val today = remember { LocalDate.now() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "पिछला माह")
                }
                Text(
                    text = "${HINDI_MONTHS[currentMonth.monthValue - 1]} ${currentMonth.year}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.accentGold
                )
                IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "अगला माह")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    HINDI_WEEKDAYS_SHORT.forEach { d ->
                        Text(
                            text = d,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val firstDay = currentMonth.atDay(1)
                val leadEmpty = firstDay.dayOfWeek.value - 1
                val totalDays = currentMonth.lengthOfMonth()
                val cells = leadEmpty + totalDays
                val rows = (cells + 6) / 7
                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (c in 0 until 7) {
                            val idx = r * 7 + c - leadEmpty + 1
                            if (idx < 1 || idx > totalDays) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                val d = currentMonth.atDay(idx)
                                val iso = d.toString()
                                val isSelected = d == initialDate
                                val isToday = d == today
                                val dotColor = when {
                                    iso in completedDates -> StatusOkGreen
                                    iso in partialDates -> StatusPendingAmber
                                    else -> Color.Transparent
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                isSelected -> tokens.accentGold
                                                isToday -> tokens.accentGold.copy(alpha = 0.16f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable { onSelectDate(iso) }
                                        .padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = idx.toString(),
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected && dotColor != Color.Transparent) MaterialTheme.colorScheme.onPrimary else dotColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelectDate(today.toString()) }) {
                Text("आज पर जाएं")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("बंद करें") }
        }
    )
}

@Composable
fun AnimatedDisciplineRing(
    progress: Float,
    label: String = "पूर्ण",
    size: Dp = 84.dp,
    strokeWidth: Dp = 8.dp
) {
    val tokens = LocalGoalArchiveTokens.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "disciplineRing"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = if (animatedProgress >= 0.8f) StatusOkGreen else tokens.accentGold

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = stroke
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${(animatedProgress * 100).toInt()}%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = activeColor
            )
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StatPillTile(
    value: String,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CompactDevotionalBanner(
    deity: DevotionalDeity,
    subtitleOverride: String? = null,
    onSwitchDeity: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGoalArchiveTokens.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardRadiusDp.dp),
        border = BorderStroke(1.dp, tokens.accentGold.copy(alpha = 0.45f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            Image(
                painter = painterResource(id = deity.drawableRes),
                contentDescription = deity.titleHi,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.12f),
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
            if (onSwitchDeity != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.48f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onSwitchDeity() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFFE5C97B), modifier = Modifier.size(13.dp))
                        Text("बदलें", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = deity.titleHi,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE5C97B)
                )
                Text(
                    text = subtitleOverride ?: deity.greetingHi,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.92f)
                )
            }
        }
    }
}

@Composable
fun DevotionalHeaderCard(
    deity: DevotionalDeity,
    subtitleOverride: String? = null,
    modifier: Modifier = Modifier
) {
    CompactDevotionalBanner(deity = deity, subtitleOverride = subtitleOverride, modifier = modifier)
}

@Composable
fun StatusBadge(status: TaskStatus) {
    val (bg, fg) = when (status) {
        TaskStatus.OK -> StatusOkGreen.copy(alpha = 0.16f) to StatusOkGreen
        TaskStatus.MISSED -> StatusMissedRed.copy(alpha = 0.16f) to StatusMissedRed
        TaskStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) to MaterialTheme.colorScheme.primary
        TaskStatus.PENDING -> StatusPendingAmber.copy(alpha = 0.16f) to StatusPendingAmber
        TaskStatus.NOT_MARKED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = status.labelHi,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun QuickStatusButtons(
    current: TaskStatus,
    onSelect: (TaskStatus) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(
            onClick = { onSelect(if (current == TaskStatus.OK) TaskStatus.PENDING else TaskStatus.OK) },
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = if (current == TaskStatus.OK) StatusOkGreen else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (current == TaskStatus.OK) Color.White else MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Check, contentDescription = "पूर्ण", modifier = Modifier.size(18.dp))
        }
        FilledTonalIconButton(
            onClick = { onSelect(if (current == TaskStatus.MISSED) TaskStatus.PENDING else TaskStatus.MISSED) },
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = if (current == TaskStatus.MISSED) StatusMissedRed else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (current == TaskStatus.MISSED) Color.White else MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Close, contentDescription = "छूटा", modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    SectionCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onAction, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}
