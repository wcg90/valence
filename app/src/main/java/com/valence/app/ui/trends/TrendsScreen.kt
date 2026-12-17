package com.valence.app.ui.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valence.app.domain.analytics.CalendarDaySummary
import com.valence.app.domain.analytics.DailyAveragePoint
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.analytics.QuadrantBreakdown
import com.valence.app.domain.analytics.TagCorrelation
import com.valence.app.domain.analytics.TimeOfDayStats
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.Quadrant
import com.valence.app.ui.components.GeminiExportDialog
import com.valence.app.ui.history.CheckInHistoryCard
import com.valence.app.ui.theme.AmoledBlack
import com.valence.app.ui.theme.AmoledBorder
import com.valence.app.ui.theme.AmoledSurface
import com.valence.app.ui.theme.AmoledSurfaceHigh
import com.valence.app.ui.theme.QuadrantColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendsScreen(
    viewModel: TrendsViewModel,
    onEditCheckIn: (CheckIn) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showGeminiDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Trends",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            OutlinedButton(
                onClick = { showGeminiDialog = true },
                enabled = state.allCheckIns.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Analyze in Gemini", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Date Range Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DateRangeOption.entries.forEach { range ->
                val selected = state.selectedRange == range
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectRange(range) },
                    label = { Text(range.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "calendar_heatmap") {
                CalendarHeatmapCard(
                    month = state.selectedMonth,
                    daySummaries = state.calendarDays,
                    onPreviousMonth = { viewModel.previousMonth() },
                    onNextMonth = { viewModel.nextMonth() },
                    onDayTap = { date -> viewModel.selectCalendarDay(date) }
                )
            }

            item(key = "quadrant_breakdown") {
                QuadrantBreakdownCard(
                    breakdown = state.quadrantBreakdown,
                    rangeLabel = state.selectedRange.label
                )
            }

            item(key = "trend_chart") {
                EnergyPleasantnessChartCard(
                    points = state.dailyAverages
                )
            }

            item(key = "time_of_day") {
                TimeOfDayCard(stats = state.timeOfDayStats)
            }

            item(key = "tag_correlations") {
                TagCorrelationsCard(correlations = state.tagCorrelations)
            }
        }
    }

    state.selectedCalendarDay?.let { daySummary ->
        val dayFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy") }
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectCalendarDay(null) },
            containerColor = AmoledSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = daySummary.date.format(dayFormatter),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${daySummary.checkIns.size} check-in(s) • Tap to edit",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                daySummary.checkIns.forEach { entry ->
                    CheckInHistoryCard(
                        checkIn = entry,
                        onClick = {
                            viewModel.selectCalendarDay(null)
                            onEditCheckIn(entry)
                        }
                    )
                }
            }
        }
    }

    if (showGeminiDialog) {
        GeminiExportDialog(
            allCheckIns = state.allCheckIns,
            initialRange = state.selectedRange,
            onDismiss = { showGeminiDialog = false }
        )
    }
}

@Composable
private fun TrendsSectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AmoledSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun CalendarHeatmapCard(
    month: YearMonth,
    daySummaries: Map<LocalDate, CalendarDaySummary>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayTap: (LocalDate) -> Unit
) {
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy") }
    val firstDay = month.atDay(1)
    // Sunday-start calendar column offset (0 = Sun .. 6 = Sat)
    val leadingBlanks = firstDay.dayOfWeek.value % 7
    val totalDays = month.lengthOfMonth()
    val totalCells = ((leadingBlanks + totalDays + 6) / 7) * 7
    val weeks = totalCells / 7
    val today = LocalDate.now()

    TrendsSectionCard(title = "Calendar Heatmap") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onPreviousMonth) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            Text(
                text = month.format(monthFormatter),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = onNextMonth) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next month")
            }
        }

        // Day-of-week header
        val weekdayLabels = listOf(
            DayOfWeek.SUNDAY,
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            weekdayLabels.forEach { dow ->
                Text(
                    text = dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (week in 0 until weeks) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = week * 7 + col
                        val dayNum = cellIndex - leadingBlanks + 1
                        if (dayNum in 1..totalDays) {
                            val date = month.atDay(dayNum)
                            val summary = daySummaries[date]
                            CalendarDayCell(
                                dayNum = dayNum,
                                isToday = date == today,
                                summary = summary,
                                onClick = { if (summary != null) onDayTap(date) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNum: Int,
    isToday: Boolean,
    summary: CalendarDaySummary?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val borderColor = if (isToday) Color.White.copy(alpha = 0.7f) else AmoledBorder

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(AmoledSurfaceHigh)
            .border(if (isToday) 1.5.dp else 0.5.dp, borderColor, shape)
            .clickable(enabled = summary != null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (summary != null) {
            val total = summary.checkIns.size.coerceAtLeast(1)
            val orderedSlices = summary.quadrantCounts.entries
                .sortedByDescending { it.value }

            Canvas(modifier = Modifier.fillMaxSize()) {
                var startX = 0f
                orderedSlices.forEachIndexed { idx, (quadrant, count) ->
                    val width = if (idx == orderedSlices.lastIndex) {
                        size.width - startX
                    } else {
                        size.width * (count.toFloat() / total.toFloat())
                    }
                    drawRect(
                        color = QuadrantColors.palette(quadrant).primary.copy(alpha = 0.85f),
                        topLeft = Offset(startX, 0f),
                        size = Size(width, size.height)
                    )
                    startX += width
                }
            }
        }

        val textColor = when {
            summary == null -> MaterialTheme.colorScheme.onSurfaceVariant
            summary.dominantQuadrant == Quadrant.HIGH_PLEASANT && summary.quadrantCounts.size == 1 ->
                Color(0xFF111111)
            else -> Color.White
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = dayNum.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (summary != null) FontWeight.Bold else FontWeight.Normal,
                color = textColor
            )
            if (summary != null && summary.checkIns.size > 1) {
                Text(
                    text = "${summary.checkIns.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun QuadrantBreakdownCard(
    breakdown: QuadrantBreakdown,
    rangeLabel: String
) {
    TrendsSectionCard(
        title = "Quadrant Breakdown",
        subtitle = "${breakdown.totalCount} check-ins ($rangeLabel)"
    ) {
        if (breakdown.totalCount == 0) {
            EmptyAnalyticsMessage("Log check-ins to see your quadrant distribution.")
            return@TrendsSectionCard
        }

        // Stacked horizontal bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(AmoledSurfaceHigh),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            breakdown.slices
                .filter { it.count > 0 }
                .forEach { slice ->
                    Box(
                        modifier = Modifier
                            .weight(slice.count.toFloat())
                            .fillMaxHeight()
                            .background(QuadrantColors.palette(slice.quadrant).primary)
                    )
                }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            breakdown.slices.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { slice ->
                        val palette = QuadrantColors.palette(slice.quadrant)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AmoledSurfaceHigh)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(palette.primary)
                                )
                                Text(
                                    text = slice.quadrant.shortLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Text(
                                text = String.format(Locale.US, "%.0f%% (%d)", slice.percentage, slice.count),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EnergyPleasantnessChartCard(
    points: List<DailyAveragePoint>
) {
    val energyColor = Color(0xFFFFB300)
    val pleasantnessColor = Color(0xFF29B6F6)
    val dateFmt = remember { DateTimeFormatter.ofPattern("M/d") }

    TrendsSectionCard(
        title = "Energy & Pleasantness",
        subtitle = "Daily average scores (1–6)"
    ) {
        if (points.isEmpty()) {
            EmptyAnalyticsMessage("Not enough data points in this range.")
            return@TrendsSectionCard
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(color = pleasantnessColor, label = "Pleasantness")
            LegendDot(color = energyColor, label = "Energy")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("6", "4", "2", "1").forEach { tick ->
                    Text(
                        text = tick,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 6.dp)
            ) {
                val w = size.width
                val h = size.height

                // Horizontal reference gridlines at 1, 2, 4, 6
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                listOf(1f, 2f, 4f, 6f).forEach { score ->
                    val y = h - ((score - 1f) / 5f) * h
                    drawLine(
                        color = Color.White.copy(alpha = 0.12f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                fun xFor(index: Int): Float {
                    return if (points.size == 1) w / 2f else (index.toFloat() / (points.size - 1)) * w
                }

                fun yFor(score: Float): Float {
                    return h - ((score.coerceIn(1f, 6f) - 1f) / 5f) * h
                }

                if (points.size >= 2) {
                    val pleasantPath = Path()
                    val energyPath = Path()
                    points.forEachIndexed { idx, pt ->
                        val x = xFor(idx)
                        val py = yFor(pt.avgPleasantness)
                        val ey = yFor(pt.avgEnergy)
                        if (idx == 0) {
                            pleasantPath.moveTo(x, py)
                            energyPath.moveTo(x, ey)
                        } else {
                            pleasantPath.lineTo(x, py)
                            energyPath.lineTo(x, ey)
                        }
                    }

                    drawPath(
                        path = pleasantPath,
                        color = pleasantnessColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawPath(
                        path = energyPath,
                        color = energyColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // Draw dots at each daily point
                points.forEachIndexed { idx, pt ->
                    val x = xFor(idx)
                    drawCircle(
                        color = pleasantnessColor,
                        radius = 3.5.dp.toPx(),
                        center = Offset(x, yFor(pt.avgPleasantness))
                    )
                    drawCircle(
                        color = energyColor,
                        radius = 3.5.dp.toPx(),
                        center = Offset(x, yFor(pt.avgEnergy))
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = points.first().date.format(dateFmt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (points.size >= 3) {
                Text(
                    text = points[points.size / 2].date.format(dateFmt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = points.last().date.format(dateFmt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TimeOfDayCard(stats: List<TimeOfDayStats>) {
    TrendsSectionCard(title = "Time of Day") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.forEach { item ->
                val dotColor = item.dominantQuadrant?.let { QuadrantColors.palette(it).primary }
                    ?: MaterialTheme.colorScheme.outline
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmoledSurfaceHigh)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Column {
                            Text(
                                text = item.bucket.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = item.bucket.rangeDescription,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (item.count == 0) {
                        Text(
                            text = "—",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = String.format(
                                Locale.US,
                                "%d • P %.1f • E %.1f",
                                item.count,
                                item.avgPleasantness,
                                item.avgEnergy
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TagCorrelationsCard(correlations: List<TagCorrelation>) {
    TrendsSectionCard(
        title = "Tag Correlations",
        subtitle = "Most frequent Who / Where / Activity tags"
    ) {
        if (correlations.isEmpty()) {
            EmptyAnalyticsMessage("Add context tags to check-ins to reveal mood correlations.")
            return@TrendsSectionCard
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            correlations.forEach { corr ->
                val palette = QuadrantColors.palette(corr.dominantQuadrant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmoledSurfaceHigh)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(palette.primary)
                        )
                        Column {
                            Text(
                                text = corr.tag,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${corr.category.label} • ${corr.count}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.container
                    ) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "P %.1f  E %.1f",
                                corr.avgPleasantness,
                                corr.avgEnergy
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.vibrant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyAnalyticsMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}
