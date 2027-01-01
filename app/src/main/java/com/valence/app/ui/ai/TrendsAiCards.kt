package com.valence.app.ui.ai

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valence.app.data.ai.GeminiModelOption
import com.valence.app.data.ai.ValenceAiPromptBuilder
import com.valence.app.data.ai.ValenceAiRepository
import com.valence.app.data.ai.ValenceAiResult
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.model.CheckIn
import com.valence.app.ui.theme.AmoledBorder
import com.valence.app.ui.theme.AmoledSurface
import com.valence.app.ui.theme.AmoledSurfaceHigh
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun WeeklyWeatherRecapCard(
    allCheckIns: List<CheckIn>,
    today: LocalDate,
    aiRepository: ValenceAiRepository,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val cached by remember {
        aiRepository.observeWeeklyWeather()
    }.collectAsStateWithLifecycle(initialValue = null)

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val currentWindowCount = remember(allCheckIns, today) {
        ValenceAiPromptBuilder.filterLast7Days(allCheckIns, today).size
    }
    val isStale = cached != null && cached!!.sourceCheckInCount != currentWindowCount

    AiCardContainer(
        title = "Weekly Emotional Weather",
        subtitle = "Last 7 days · $currentWindowCount check-in${if (currentWindowCount == 1) "" else "s"}",
        modelBadge = cached?.let { GeminiModelOption.badgeLabel(it.model) },
        modifier = modifier
    ) {
        if (isStale) {
            Surface(
                color = AmoledSurfaceHigh,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
            ) {
                Text(
                    text = "New check-ins logged since this recap — tap Refresh to update.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        cached?.let { recap ->
            Text(
                text = recap.headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = recap.weatherSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (recap.energyBoosters.isNotEmpty()) {
                Text(
                    text = "Energy Boosters",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                recap.energyBoosters.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (recap.energyDrainers.isNotEmpty()) {
                Text(
                    text = "Energy Drainers",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
                recap.energyDrainers.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (recap.takeaways.isNotEmpty()) {
                Text(
                    text = "Takeaways",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                recap.takeaways.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        errorMessage?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = {
                scope.launch {
                    isLoading = true
                    errorMessage = null
                    when (val res = aiRepository.generateWeeklyWeather(allCheckIns, today, forceRefresh = cached != null)) {
                        is ValenceAiResult.Error -> errorMessage = res.message
                        is ValenceAiResult.Success -> Unit
                    }
                    isLoading = false
                }
            },
            enabled = !isLoading && currentWindowCount >= ValenceAiPromptBuilder.MIN_WEEKLY_CHECKINS,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text("Summarizing week…")
            } else {
                Icon(
                    imageVector = if (cached != null) Icons.Outlined.Refresh else Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (cached != null) "Refresh Weekly Recap" else "Generate Weekly Recap")
            }
        }
    }
}

@Composable
fun NoteThemesCard(
    allCheckIns: List<CheckIn>,
    selectedRange: DateRangeOption,
    today: LocalDate,
    aiRepository: ValenceAiRepository,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val cached by remember(selectedRange) {
        aiRepository.observeNoteThemes(selectedRange)
    }.collectAsStateWithLifecycle(initialValue = null)

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedCount = remember(allCheckIns, selectedRange, today) {
        ValenceAiPromptBuilder.selectCheckInsForThemes(allCheckIns, selectedRange, today).size
    }
    val notedCount = remember(allCheckIns, selectedRange, today) {
        ValenceAiPromptBuilder.selectCheckInsForThemes(allCheckIns, selectedRange, today)
            .count { !it.note.isNullOrBlank() }
    }

    AiCardContainer(
        title = "Note & Trigger Themes",
        subtitle = "${selectedRange.label} · $selectedCount check-ins ($notedCount with notes)",
        modelBadge = cached?.let { GeminiModelOption.badgeLabel(it.model) },
        modifier = modifier
    ) {
        cached?.let { synthesis ->
            Text(
                text = synthesis.headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            synthesis.narrativeTriggers.forEach { trigger ->
                Surface(
                    color = AmoledSurfaceHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmoledBorder, RoundedCornerShape(10.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = trigger.theme,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = trigger.pattern,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (trigger.evidence.isNotBlank()) {
                            Text(
                                text = trigger.evidence,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (synthesis.bodyMindLinks.isNotEmpty()) {
                Text(
                    text = "Body-Mind Links",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                synthesis.bodyMindLinks.forEach { link ->
                    Text("• $link", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (synthesis.experimentIdea.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Try Next",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = synthesis.experimentIdea,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        errorMessage?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = {
                scope.launch {
                    isLoading = true
                    errorMessage = null
                    when (
                        val res = aiRepository.generateNoteThemes(
                            checkIns = allCheckIns,
                            range = selectedRange,
                            today = today,
                            forceRefresh = cached != null
                        )
                    ) {
                        is ValenceAiResult.Error -> errorMessage = res.message
                        is ValenceAiResult.Success -> Unit
                    }
                    isLoading = false
                }
            },
            enabled = !isLoading && selectedCount >= ValenceAiPromptBuilder.MIN_THEMES_CHECKINS,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text("Analyzing notes & triggers…")
            } else {
                Icon(
                    imageVector = if (cached != null) Icons.Outlined.Refresh else Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (cached != null) "Refresh Themes" else "Analyze Notes & Triggers")
            }
        }
    }
}

@Composable
private fun AiCardContainer(
    title: String,
    subtitle: String,
    modelBadge: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        color = AmoledSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (modelBadge != null) {
                    Surface(
                        color = AmoledSurfaceHigh,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(1.dp, AmoledBorder, RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            text = modelBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            content()
        }
    }
}
