package com.valence.app.ui.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valence.app.data.ai.ValenceAiRepository
import com.valence.app.domain.analytics.CalendarDaySummary
import com.valence.app.domain.analytics.DailyAveragePoint
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.analytics.DayOfWeekStats
import com.valence.app.domain.analytics.EmotionFrequency
import com.valence.app.domain.analytics.HealthBucketStats
import com.valence.app.domain.analytics.HealthMoodComparison
import com.valence.app.domain.analytics.QuadrantBreakdown
import com.valence.app.domain.analytics.RollingAveragePoint
import com.valence.app.domain.analytics.TagCorrelation
import com.valence.app.domain.analytics.TimeOfDayStats
import com.valence.app.domain.analytics.WeekdayWeekendSummary
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.Quadrant
import com.valence.app.ui.ai.NoteThemesCard
import com.valence.app.ui.ai.WeeklyWeatherRecapCard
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
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendsScreen(
    viewModel: TrendsViewModel,
    onEditCheckIn: (CheckIn) -> Unit,
    onOpenGeminiExport: () -> Unit,
    onDrillDownToHistory: (
        quadrant: Quadrant?,
        emotionName: String?,
        tag: String?,
        range: DateRangeOption
    ) -> Unit = { _, _, _, _ -> },
    aiRepository: ValenceAiRepository? = null,
    hasGeminiKey: Boolean = false,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(horizontal = 16.dp)
    ) {
        // Date Range Selector + Gemini Export
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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

            OutlinedButton(
                onClick = onOpenGeminiExport,
                enabled = state.allCheckIns.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Gemini", style = MaterialTheme.typography.labelMedium)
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
                    today = state.today,
                    canGoNextMonth = state.canGoNextMonth,
                    daySummaries = state.calendarDays,
                    onPreviousMonth = { viewModel.previousMonth() },
                    onNextMonth = { viewModel.nextMonth() },
                    onDayTap = { date -> viewModel.selectCalendarDay(date) }
                )
            }

            if (hasGeminiKey && aiRepository != null) {
                item(key = "ai_weekly_weather") {
                    WeeklyWeatherRecapCard(
                        allCheckIns = state.allCheckIns,
                        today = state.today,
                        aiRepository = aiRepository
                    )
                }

                item(key = "ai_note_themes") {
                    NoteThemesCard(
                        allCheckIns = state.allCheckIns,
                        selectedRange = state.selectedRange,
                        today = state.today,
                        aiRepository = aiRepository
                    )
                }
            }

            item(key = "quadrant_breakdown") {
                QuadrantBreakdownCard(
                    breakdown = state.quadrantBreakdown,
                    rangeLabel = state.selectedRange.label,
                    onQuadrantTap = { quadrant ->
                        onDrillDownToHistory(quadrant, null, null, state.selectedRange)
                    }
                )
            }

            item(key = "trend_chart") {
                EnergyPleasantnessChartCard(
                    points = state.dailyAverages,
                    rollingPoints = state.rollingAverages
                )
            }

            item(key = "health_correlations") {
                HealthMoodCorrelationsCard(
                    comparisons = state.healthCorrelations,
                    rangeLabel = state.selectedRange.label
                )
            }

            item(key = "top_emotions") {
                TopEmotionsCard(
                    emotions = state.topEmotions,
                    rangeLabel = state.selectedRange.label,
                    onEmotionTap = { emotionName ->
                        onDrillDownToHistory(null, emotionName, null, state.selectedRange)
                    }
                )
            }

            item(key = "day_of_week") {
                DayOfWeekCard(
                    stats = state.dayOfWeekStats,
                    summary = state.weekdayWeekendSummary
                )
            }

            item(key = "time_of_day") {
                TimeOfDayCard(stats = state.timeOfDayStats)
            }

            item(key = "tag_correlations") {
                TagCorrelationsCard(
                    correlations = state.tagCorrelations,
                    onTagTap = { tag ->
                        onDrillDownToHistory(null, null, tag, state.selectedRange)
                    }
                )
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
                    .verticalScroll(rememberScrollState())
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
    today: LocalDate,
    canGoNextMonth: Boolean,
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
            IconButton(onClick = onNextMonth, enabled = canGoNextMonth) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "Next month"
                )
            }
        }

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
    rangeLabel: String,
    onQuadrantTap: (Quadrant) -> Unit
) {
    TrendsSectionCard(
        title = "Quadrant Breakdown",
        subtitle = if (breakdown.totalCount > 0) {
            "${breakdown.totalCount} check-ins ($rangeLabel) • Tap a quadrant to filter"
        } else {
            "${breakdown.totalCount} check-ins ($rangeLabel)"
        }
    ) {
        if (breakdown.totalCount == 0) {
            EmptyAnalyticsMessage("Log check-ins to see your quadrant distribution.")
            return@TrendsSectionCard
        }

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
                            .clickable { onQuadrantTap(slice.quadrant) }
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
                                .clickable(enabled = slice.count > 0) { onQuadrantTap(slice.quadrant) }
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
    points: List<DailyAveragePoint>,
    rollingPoints: List<RollingAveragePoint>
) {
    val energyColor = Color(0xFFFFB300)
    val pleasantnessColor = Color(0xFF29B6F6)
    val dateFmt = remember { DateTimeFormatter.ofPattern("M/d") }
    val detailDateFmt = remember { DateTimeFormatter.ofPattern("MMM d") }
    var showRollingAvg by remember { mutableStateOf(false) }
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }

    TrendsSectionCard(
        title = "Energy & Pleasantness",
        subtitle = "Calendar-spaced daily averages (1–6) • Tap chart to inspect"
    ) {
        if (points.isEmpty()) {
            EmptyAnalyticsMessage("Not enough data points in this range.")
            return@TrendsSectionCard
        }

        val firstDate = points.first().date
        val lastDate = points.last().date
        val totalSpanDays = ChronoUnit.DAYS.between(firstDate, lastDate).coerceAtLeast(1L)

        fun fractionForDate(date: LocalDate): Float {
            return if (points.size == 1) {
                0.5f
            } else {
                ChronoUnit.DAYS.between(firstDate, date).toFloat() / totalSpanDays.toFloat()
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(color = pleasantnessColor, label = "Pleasantness")
                LegendDot(color = energyColor, label = "Energy")
            }
            FilterChip(
                selected = showRollingAvg,
                onClick = { showRollingAvg = !showRollingAvg },
                label = { Text("7D Avg", style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }

        val activeIdx = selectedIndex?.takeIf { it in points.indices }
        if (activeIdx != null) {
            val pt = points[activeIdx]
            val rolling = rollingPoints.getOrNull(activeIdx)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = AmoledSurfaceHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AmoledBorder, RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = String.format(
                                Locale.US,
                                "%s • P %.1f • E %.1f (%d)",
                                pt.date.format(detailDateFmt),
                                pt.avgPleasantness,
                                pt.avgEnergy,
                                pt.count
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (showRollingAvg && rolling != null) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "7D avg: P %.1f • E %.1f (%dd)",
                                    rolling.avgPleasantness,
                                    rolling.avgEnergy,
                                    rolling.dayCount
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = { selectedIndex = null },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear selection",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp),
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

            fun findNearestIndex(touchX: Float, widthPx: Float): Int {
                if (points.size <= 1 || widthPx <= 0f) return 0
                var bestIdx = 0
                var bestDist = Float.MAX_VALUE
                points.forEachIndexed { idx, pt ->
                    val px = fractionForDate(pt.date) * widthPx
                    val dist = abs(touchX - px)
                    if (dist < bestDist) {
                        bestDist = dist
                        bestIdx = idx
                    }
                }
                return bestIdx
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 6.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val nearest = findNearestIndex(offset.x, size.width.toFloat())
                            selectedIndex = if (selectedIndex == nearest) null else nearest
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures { change, _ ->
                            val nearest = findNearestIndex(change.position.x, size.width.toFloat())
                            selectedIndex = nearest
                        }
                    }
            ) {
                val w = size.width
                val h = size.height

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

                fun xFor(date: LocalDate): Float = fractionForDate(date) * w

                fun yFor(score: Float): Float {
                    return h - ((score.coerceIn(1f, 6f) - 1f) / 5f) * h
                }

                // Vertical selection hairline
                activeIdx?.let { idx ->
                    val selX = xFor(points[idx].date)
                    drawLine(
                        color = Color.White.copy(alpha = 0.35f),
                        start = Offset(selX, 0f),
                        end = Offset(selX, h),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }

                val dailyAlpha = if (showRollingAvg && rollingPoints.size >= 2) 0.35f else 1f
                val dailyStrokeWidth = if (showRollingAvg && rollingPoints.size >= 2) 1.75.dp.toPx() else 2.5.dp.toPx()

                if (points.size >= 2) {
                    val pleasantPath = Path()
                    val energyPath = Path()
                    points.forEachIndexed { idx, pt ->
                        val x = xFor(pt.date)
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
                        color = pleasantnessColor.copy(alpha = dailyAlpha),
                        style = Stroke(
                            width = dailyStrokeWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawPath(
                        path = energyPath,
                        color = energyColor.copy(alpha = dailyAlpha),
                        style = Stroke(
                            width = dailyStrokeWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // 7D rolling trendline overlay
                if (showRollingAvg && rollingPoints.size >= 2) {
                    val rollingPleasant = Path()
                    val rollingEnergy = Path()
                    rollingPoints.forEachIndexed { idx, rpt ->
                        val x = xFor(rpt.date)
                        val py = yFor(rpt.avgPleasantness)
                        val ey = yFor(rpt.avgEnergy)
                        if (idx == 0) {
                            rollingPleasant.moveTo(x, py)
                            rollingEnergy.moveTo(x, ey)
                        } else {
                            rollingPleasant.lineTo(x, py)
                            rollingEnergy.lineTo(x, ey)
                        }
                    }
                    drawPath(
                        path = rollingPleasant,
                        color = pleasantnessColor,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawPath(
                        path = rollingEnergy,
                        color = energyColor,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                points.forEachIndexed { idx, pt ->
                    val x = xFor(pt.date)
                    val py = yFor(pt.avgPleasantness)
                    val ey = yFor(pt.avgEnergy)
                    val isSelected = idx == activeIdx
                    val baseRadius = if (isSelected) 5.5.dp.toPx() else 3.2.dp.toPx()
                    if (isSelected) {
                        drawCircle(
                            color = Color.White,
                            radius = baseRadius + 2.dp.toPx(),
                            center = Offset(x, py)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = baseRadius + 2.dp.toPx(),
                            center = Offset(x, ey)
                        )
                    }
                    drawCircle(
                        color = pleasantnessColor.copy(alpha = if (isSelected) 1f else dailyAlpha),
                        radius = baseRadius,
                        center = Offset(x, py)
                    )
                    drawCircle(
                        color = energyColor.copy(alpha = if (isSelected) 1f else dailyAlpha),
                        radius = baseRadius,
                        center = Offset(x, ey)
                    )
                }
            }
        }

        val midDate = firstDate.plusDays(totalSpanDays / 2L)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = firstDate.format(dateFmt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (points.size >= 2 && totalSpanDays >= 2L) {
                Text(
                    text = midDate.format(dateFmt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = lastDate.format(dateFmt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HealthMoodCorrelationsCard(
    comparisons: List<HealthMoodComparison>,
    rangeLabel: String
) {
    TrendsSectionCard(
        title = "Health & Mood",
        subtitle = "Day-averaged Pleasantness & Energy by biometric split ($rangeLabel)"
    ) {
        if (comparisons.isEmpty()) {
            EmptyAnalyticsMessage(
                "Connect Health Connect in Settings and log on at least 3 days with biometric data to see sleep, alcohol, steps, HRV, and RHR comparisons."
            )
            return@TrendsSectionCard
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            comparisons.forEach { comparison ->
                val deltaP = comparison.pleasantnessDelta

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AmoledSurfaceHigh)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = comparison.metricTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${comparison.totalSamples} days",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (deltaP != null) {
                            val positive = deltaP >= 0f
                            val badgeBg = if (positive) {
                                Color(0xFF1B5E20).copy(alpha = 0.55f)
                            } else {
                                Color(0xFFB71C1C).copy(alpha = 0.45f)
                            }
                            val badgeText = if (positive) Color(0xFFA5D6A7) else Color(0xFFEF9A9A)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeBg
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%+.1f P", deltaP),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AmoledSurface,
                                modifier = Modifier.border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                            ) {
                                Text(
                                    text = "Need ${comparison.minBucketSamples}d+ each",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HealthBucketTile(
                            bucket = comparison.lowBucket,
                            modifier = Modifier.weight(1f)
                        )
                        HealthBucketTile(
                            bucket = comparison.highBucket,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthBucketTile(
    bucket: HealthBucketStats,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(AmoledSurface)
            .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = bucket.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${bucket.count}d",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = if (bucket.count > 0) {
                String.format(Locale.US, "P %.1f · E %.1f", bucket.avgPleasantness, bucket.avgEnergy)
            } else {
                "—"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (bucket.count > 0) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun TopEmotionsCard(
    emotions: List<EmotionFrequency>,
    rangeLabel: String,
    onEmotionTap: (String) -> Unit
) {
    TrendsSectionCard(
        title = "Top Emotions",
        subtitle = "Most frequent emotions ($rangeLabel) • Tap to filter"
    ) {
        if (emotions.isEmpty()) {
            EmptyAnalyticsMessage("Log check-ins to see your most frequent emotions.")
            return@TrendsSectionCard
        }

        val maxCount = emotions.maxOf { it.count }.coerceAtLeast(1).toFloat()
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            emotions.forEach { item ->
                val palette = QuadrantColors.palette(item.quadrant)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmoledSurfaceHigh)
                        .clickable { onEmotionTap(item.emotionName) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary)
                            )
                            Text(
                                text = item.emotionName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "%d (%.0f%%)", item.count, item.percentage),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(AmoledSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = (item.count.toFloat() / maxCount).coerceIn(0.04f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.primary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayOfWeekCard(
    stats: List<DayOfWeekStats>,
    summary: WeekdayWeekendSummary
) {
    val subtitle = when {
        summary.weekdayCount > 0 && summary.weekendCount > 0 -> String.format(
            Locale.US,
            "Weekdays P %.1f · E %.1f  |  Weekends P %.1f · E %.1f",
            summary.weekdayAvgP,
            summary.weekdayAvgE,
            summary.weekendAvgP,
            summary.weekendAvgE
        )
        summary.weekdayCount > 0 -> String.format(
            Locale.US,
            "Weekdays P %.1f · E %.1f (%d)",
            summary.weekdayAvgP,
            summary.weekdayAvgE,
            summary.weekdayCount
        )
        summary.weekendCount > 0 -> String.format(
            Locale.US,
            "Weekends P %.1f · E %.1f (%d)",
            summary.weekendAvgP,
            summary.weekendAvgE,
            summary.weekendCount
        )
        else -> "Average Pleasantness by day of week"
    }

    TrendsSectionCard(
        title = "Day of Week",
        subtitle = subtitle
    ) {
        if (stats.all { it.count == 0 }) {
            EmptyAnalyticsMessage("Log check-ins to reveal day-of-week patterns.")
            return@TrendsSectionCard
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            stats.forEach { dayStat ->
                val dayLabel = dayStat.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3)
                val barColor = dayStat.dominantQuadrant?.let { QuadrantColors.palette(it).primary }
                    ?: AmoledSurfaceHigh
                val barFraction = if (dayStat.count > 0) {
                    (dayStat.avgPleasantness / 6f).coerceIn(0.12f, 1f)
                } else 0.04f

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = if (dayStat.count > 0) {
                            String.format(Locale.US, "%.1f", dayStat.avgPleasantness)
                        } else "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (dayStat.count > 0) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(AmoledSurfaceHigh),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction = barFraction)
                                .clip(RoundedCornerShape(8.dp))
                                .background(barColor)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${dayStat.count}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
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
private fun TagCorrelationsCard(
    correlations: List<TagCorrelation>,
    onTagTap: (String) -> Unit
) {
    TrendsSectionCard(
        title = "Tag Correlations",
        subtitle = "Most frequent Who / Where / Activity tags • Tap to filter"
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
                        .clickable { onTagTap(corr.tag) }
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
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
