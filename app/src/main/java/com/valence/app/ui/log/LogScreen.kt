package com.valence.app.ui.log

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.valence.app.ui.theme.AmoledSurfaceHigh
import com.valence.app.ui.theme.QuadrantColors
import kotlinx.coroutines.launch

@Composable
fun LogScreen(
    viewModel: LogViewModel,
    onOpenContextEditor: (CheckIn) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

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
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Minimal Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Valence",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        color = AmoledSurface,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(1.dp, AmoledBorder, RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            text = "${state.todayCount} today",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { viewModel.togglePickerMode() },
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmoledSurface)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = if (state.pickerMode == PickerMode.UNIFIED_GRID) {
                            Icons.Outlined.GridView
                        } else {
                            Icons.Outlined.GridOn
                        },
                        contentDescription = "Switch grid mode",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            when (state.pickerMode) {
                PickerMode.UNIFIED_GRID -> {
                    UnifiedMoodMeterGrid(
                        onEmotionTap = { emotion ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.logEmotion(emotion)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                PickerMode.QUADRANT_DRILLDOWN -> {
                    val activeQuadrant = state.selectedQuadrant
                    if (activeQuadrant == null) {
                        QuadrantSelectorGrid(
                            onSelectQuadrant = { quadrant ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectQuadrant(quadrant)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        QuadrantDrilldownGrid(
                            quadrant = activeQuadrant,
                            onBack = { viewModel.selectQuadrant(null) },
                            onSwitchQuadrant = { viewModel.selectQuadrant(it) },
                            onEmotionTap = { emotion ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.logEmotion(emotion)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Non-blocking 5-second floating confirmation bar
        AnimatedVisibility(
            visible = state.banner != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            state.banner?.let { banner ->
                LoggedFloatingBar(
                    banner = banner,
                    onAddContext = {
                        viewModel.dismissBanner()
                        scope.launch {
                            val fresh = viewModel.getFreshCheckIn(banner.checkIn.id) ?: banner.checkIn
                            onOpenContextEditor(fresh)
                        }
                    },
                    onUndo = { viewModel.undoBanner() }
                )
            }
        }
    }
}

@Composable
private fun UnifiedMoodMeterGrid(
    onEmotionTap: (Emotion) -> Unit,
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

@Composable
private fun EmotionTile(
    emotion: Emotion,
    compact: Boolean,
    onClick: () -> Unit,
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
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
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

@Composable
private fun LoggedFloatingBar(
    banner: LoggedBannerState,
    onAddContext: () -> Unit,
    onUndo: () -> Unit
) {
    val palette = QuadrantColors.palette(banner.checkIn.quadrant)
    val progress = remember(banner.bannerId) { Animatable(1f) }

    LaunchedEffect(banner.bannerId) {
        progress.snapTo(1f)
        progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 5_000, easing = LinearEasing)
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AmoledSurfaceHigh,
        tonalElevation = 0.dp,
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(palette.primary)
                    )
                    Text(
                        text = "Logged: ${banner.checkIn.emotionName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onAddContext) {
                        Text(
                            text = "Add Context",
                            color = palette.vibrant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(onClick = onUndo) {
                        Text(
                            text = "Undo",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = palette.primary,
                trackColor = Color.Transparent
            )
        }
    }
}
