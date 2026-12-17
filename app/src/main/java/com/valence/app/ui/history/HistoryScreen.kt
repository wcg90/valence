package com.valence.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valence.app.domain.model.CheckIn
import com.valence.app.ui.theme.AmoledBlack
import com.valence.app.ui.theme.AmoledBorder
import com.valence.app.ui.theme.AmoledSurface
import com.valence.app.ui.theme.AmoledSurfaceHigh
import com.valence.app.ui.theme.QuadrantColors
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onEditCheckIn: (CheckIn) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "History",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${state.totalCount} check-ins",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.groups.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "No check-ins yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap any emotion on the Log tab for an instant check-in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.groups.forEach { group ->
                    item(key = "header_${group.logicalDate}") {
                        Text(
                            text = group.displayHeader,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(
                        items = group.entries,
                        key = { it.id }
                    ) { checkIn ->
                        CheckInHistoryCard(
                            checkIn = checkIn,
                            onClick = { onEditCheckIn(checkIn) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheckInHistoryCard(
    checkIn: CheckIn,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = QuadrantColors.palette(checkIn.quadrant)
    val timeText = remember(checkIn.timestampUtc, checkIn.timezoneOffset) {
        formatLocalTime(checkIn)
    }
    val allTags = remember(checkIn.tagsWho, checkIn.tagsWhere, checkIn.tagsActivity) {
        buildList {
            checkIn.tagsWho.forEach { add(it) }
            checkIn.tagsWhere.forEach { add(it) }
            checkIn.tagsActivity.forEach { add(it) }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AmoledSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(palette.primary)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            text = checkIn.emotionName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "P${checkIn.pleasantnessScore} • E${checkIn.energyScore}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (allTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allTags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AmoledSurfaceHigh
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                if (!checkIn.note.isNullOrBlank()) {
                    Text(
                        text = checkIn.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (checkIn.healthContext.hasAnyMetric) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        checkIn.healthContext.sleepDurationMinutes?.let { mins ->
                            val hours = mins / 60
                            val rem = mins % 60
                            HealthMetricPill("Sleep ${hours}h${rem}m")
                        }
                        checkIn.healthContext.hrvRmssdMs?.let { hrv ->
                            HealthMetricPill(String.format(Locale.US, "HRV %.0f ms", hrv))
                        }
                        checkIn.healthContext.restingHrBpm?.let { rhr ->
                            HealthMetricPill("RHR $rhr bpm")
                        }
                        checkIn.healthContext.stepsToday?.let { steps ->
                            HealthMetricPill("%,d steps".format(steps))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthMetricPill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = AmoledSurfaceHigh,
        modifier = Modifier.border(1.dp, AmoledBorder, RoundedCornerShape(999.dp))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

private fun formatLocalTime(checkIn: CheckIn): String {
    val formatter = DateTimeFormatter.ofPattern("h:mm a")
    return runCatching {
        val instant = Instant.parse(checkIn.timestampUtc)
        val offset = ZoneOffset.of(checkIn.timezoneOffset)
        instant.atOffset(offset).format(formatter)
    }.getOrElse { "" }
}
