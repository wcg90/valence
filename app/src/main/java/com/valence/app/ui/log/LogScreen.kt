package com.valence.app.ui.log

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valence.app.data.preferences.PickerMode
import com.valence.app.domain.catalog.EmotionCatalog
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.Quadrant
import com.valence.app.ui.theme.AmoledBlack
import com.valence.app.ui.theme.AmoledBorder
import com.valence.app.ui.theme.AmoledSurface
import com.valence.app.ui.theme.QuadrantColors

@Composable
fun LogScreen(
    viewModel: LogViewModel,
    onCheckInLogged: (CheckIn) -> Unit,
    hasGeminiKey: Boolean = false,
    onOpenQuickVent: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var inspectedEmotion by remember { mutableStateOf<Emotion?>(null) }

    if (state.selectedQuadrant != null) {
        BackHandler {
            viewModel.selectQuadrant(null)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            val activeQuadrant = state.selectedQuadrant
            if (activeQuadrant != null) {
                QuadrantDrilldownGrid(
                    quadrant = activeQuadrant,
                    onBack = { viewModel.selectQuadrant(null) },
                    onSwitchQuadrant = { viewModel.selectQuadrant(it) },
                    onEmotionTap = { emotion ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.logEmotion(emotion, onLogged = onCheckInLogged)
                    },
                    onEmotionLongPress = { emotion ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        inspectedEmotion = emotion
                    },
                    modifier = Modifier.weight(1f)
                )
            } else when (state.pickerMode) {
                PickerMode.UNIFIED_GRID -> {
                    UnifiedMoodMeterGrid(
                        onEmotionTap = { emotion ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.logEmotion(emotion, onLogged = onCheckInLogged)
                        },
                        onEmotionLongPress = { emotion ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            inspectedEmotion = emotion
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                PickerMode.QUADRANT_DRILLDOWN -> {
                    QuadrantSelectorGrid(
                        onSelectQuadrant = { quadrant ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectQuadrant(quadrant)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (hasGeminiKey) {
                Surface(
                    color = AmoledSurface,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, AmoledBorder, RoundedCornerShape(999.dp))
                        .clickable { onOpenQuickVent() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Write or dictate how you're feeling…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    inspectedEmotion?.let { emotion ->
        val palette = QuadrantColors.palette(emotion.quadrant)
        AlertDialog(
            onDismissRequest = { inspectedEmotion = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(palette.primary)
                    )
                    Text(
                        text = emotion.name,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${emotion.quadrant.label} • Pleasantness ${emotion.pleasantness}/6 • Energy ${emotion.energy}/6",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.vibrant
                    )
                    if (emotion.description.isNotBlank()) {
                        Text(
                            text = emotion.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        inspectedEmotion = null
                        viewModel.logEmotion(emotion, onLogged = onCheckInLogged)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onTile
                    )
                ) {
                    Text("Log ${emotion.name}", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedEmotion = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun UnifiedMoodMeterGrid(
    onEmotionTap: (Emotion) -> Unit,
    onEmotionLongPress: (Emotion) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = EmotionCatalog.unifiedGridRows

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "HIGH ENERGY",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 4.dp)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            rows.forEachIndexed { rowIndex, rowEmotions ->
                if (rowIndex == 3) {
                    // Crisp horizontal divider between High Energy (E 4..6) and Low Energy (E 1..3)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.16f))
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    rowEmotions.forEachIndexed { colIndex, emotion ->
                        if (colIndex == 3) {
                            // Crisp vertical divider between Unpleasant (P 1..3) and Pleasant (P 4..6)
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(1.dp)
                                        .background(Color.White.copy(alpha = 0.16f))
                                )
                            }
                        }

                        EmotionTile(
                            emotion = emotion,
                            compact = true,
                            onClick = { onEmotionTap(emotion) },
                            onLongClick = { onEmotionLongPress(emotion) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "← UNPLEASANT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Text(
                text = "LOW ENERGY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Text(
                text = "PLEASANT →",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun QuadrantSelectorGrid(
    onSelectQuadrant: (Quadrant) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuadrantCard(
                quadrant = Quadrant.HIGH_UNPLEASANT,
                title = "High Energy\nUnpleasant",
                sample = "Enraged • Anxious • Stressed",
                onClick = { onSelectQuadrant(Quadrant.HIGH_UNPLEASANT) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            QuadrantCard(
                quadrant = Quadrant.HIGH_PLEASANT,
                title = "High Energy\nPleasant",
                sample = "Energized • Happy • Focused",
                onClick = { onSelectQuadrant(Quadrant.HIGH_PLEASANT) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuadrantCard(
                quadrant = Quadrant.LOW_UNPLEASANT,
                title = "Low Energy\nUnpleasant",
                sample = "Tired • Down • Burned Out",
                onClick = { onSelectQuadrant(Quadrant.LOW_UNPLEASANT) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            QuadrantCard(
                quadrant = Quadrant.LOW_PLEASANT,
                title = "Low Energy\nPleasant",
                sample = "Calm • Content • Peaceful",
                onClick = { onSelectQuadrant(Quadrant.LOW_PLEASANT) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun QuadrantCard(
    quadrant: Quadrant,
    title: String,
    sample: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = QuadrantColors.palette(quadrant)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.primary,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onTile
            )
            Text(
                text = sample,
                style = MaterialTheme.typography.bodySmall,
                color = palette.onTile.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun QuadrantDrilldownGrid(
    quadrant: Quadrant,
    onBack: () -> Unit,
    onSwitchQuadrant: (Quadrant) -> Unit,
    onEmotionTap: (Emotion) -> Unit,
    onEmotionLongPress: (Emotion) -> Unit,
    modifier: Modifier = Modifier
) {
    val emotions = remember(quadrant) { EmotionCatalog.forQuadrant(quadrant) }
    val rows = remember(emotions) { emotions.chunked(3) }
    val palette = QuadrantColors.palette(quadrant)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "All quadrants",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = quadrant.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.vibrant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Quadrant.entries.forEach { q ->
                    val qPalette = QuadrantColors.palette(q)
                    val isCurrent = q == quadrant
                    Box(
                        modifier = Modifier
                            .size(if (isCurrent) 24.dp else 18.dp)
                            .clip(CircleShape)
                            .background(qPalette.primary)
                            .border(
                                width = if (isCurrent) 2.dp else 0.dp,
                                color = Color.White,
                                shape = CircleShape
                            )
                            .clickable { onSwitchQuadrant(q) }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rows.forEach { rowEmotions ->
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowEmotions.forEach { emotion ->
                        EmotionTile(
                            emotion = emotion,
                            compact = false,
                            onClick = { onEmotionTap(emotion) },
                            onLongClick = { onEmotionLongPress(emotion) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmotionTile(
    emotion: Emotion,
    compact: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "tileScale"
    )
    val bgColor = remember(emotion) { QuadrantColors.tileBackground(emotion) }
    val textColor = remember(emotion) { QuadrantColors.tileTextColor(emotion) }
    val shape = RoundedCornerShape(if (compact) 8.dp else 16.dp)

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(bgColor)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = if (compact) 2.dp else 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = emotion.name,
            color = textColor,
            fontSize = if (compact) 10.5.sp else 16.sp,
            lineHeight = if (compact) 12.sp else 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
