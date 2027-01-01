package com.valence.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.valence.app.data.ai.ReflectionNoteFormatter
import com.valence.app.data.ai.UnpackPromptResult
import com.valence.app.data.ai.ValenceAiRepository
import com.valence.app.data.ai.ValenceAiResult
import com.valence.app.domain.catalog.EmotionCatalog
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.Quadrant
import com.valence.app.domain.model.TagCategory
import com.valence.app.ui.theme.AmoledBorder
import com.valence.app.ui.theme.AmoledSurface
import com.valence.app.ui.theme.AmoledSurfaceHigh
import com.valence.app.ui.theme.QuadrantColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CheckInContextSheet(
    checkIn: CheckIn,
    allTags: List<CustomTag>,
    isJustLogged: Boolean = false,
    aiRepository: ValenceAiRepository? = null,
    hasGeminiKey: Boolean = false,
    onDismiss: () -> Unit,
    onAddTag: suspend (TagCategory, String) -> String? = { _, name -> name.trim().takeIf { it.isNotEmpty() } },
    onSave: (
        id: String,
        emotion: Emotion,
        timestampMillis: Long,
        tagsWho: List<String>,
        tagsWhere: List<String>,
        tagsActivity: List<String>,
        note: String?
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedEmotion by remember(checkIn.id) {
        mutableStateOf(
            EmotionCatalog.byName(checkIn.emotionName)
                ?: Emotion(
                    name = checkIn.emotionName,
                    quadrant = checkIn.quadrant,
                    pleasantness = checkIn.pleasantnessScore,
                    energy = checkIn.energyScore
                )
        )
    }
    var showEmotionPicker by remember { mutableStateOf(false) }
    var timestampMillis by remember(checkIn.id) { mutableLongStateOf(checkIn.epochMillis) }
    var selectedWho by remember(checkIn.id) { mutableStateOf(checkIn.tagsWho.toSet()) }
    var selectedWhere by remember(checkIn.id) { mutableStateOf(checkIn.tagsWhere.toSet()) }
    var selectedActivity by remember(checkIn.id) { mutableStateOf(checkIn.tagsActivity.toSet()) }
    var note by remember(checkIn.id) { mutableStateOf(checkIn.note.orEmpty()) }
    val unpackScope = rememberCoroutineScope()
    var unpackPrompt by remember(checkIn.id) { mutableStateOf<UnpackPromptResult?>(null) }
    var unpackReply by remember(checkIn.id) { mutableStateOf("") }
    var isUnpacking by remember(checkIn.id) { mutableStateOf(false) }
    var unpackError by remember(checkIn.id) { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var addingTagCategory by remember { mutableStateOf<TagCategory?>(null) }
    var newTagInput by remember { mutableStateOf("") }
    val sheetScope = rememberCoroutineScope()

    val zone = ZoneId.systemDefault()
    val zoned = Instant.ofEpochMilli(timestampMillis).atZone(zone)
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a") }

    val palette = QuadrantColors.palette(selectedEmotion.quadrant)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AmoledSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header with emotion badge + instant Skip/Undo (just logged) or Delete button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.container,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .border(1.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .clickable { showEmotionPicker = !showEmotionPicker }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary)
                            )
                            Column {
                                Text(
                                    text = selectedEmotion.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isJustLogged) {
                                        "Logged • Tap to change"
                                    } else {
                                        "P:${selectedEmotion.pleasantness}  E:${selectedEmotion.energy} • Tap to change"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (isJustLogged) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onDelete(checkIn.id) }) {
                                Text(
                                    text = "Undo",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = "Skip",
                                    color = palette.vibrant,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    } else {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete check-in",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

            if (showEmotionPicker) {
                Surface(
                    color = AmoledSurfaceHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmoledBorder, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Quadrant.entries.forEach { quadrant ->
                            val qPalette = QuadrantColors.palette(quadrant)
                            Text(
                                text = quadrant.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = qPalette.vibrant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EmotionCatalog.forQuadrant(quadrant).forEach { emotion ->
                                    val isChosen = emotion.name == selectedEmotion.name
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = {
                                            selectedEmotion = emotion
                                            showEmotionPicker = false
                                        },
                                        label = { Text(emotion.name) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = qPalette.primary,
                                            selectedLabelColor = qPalette.onTile
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Timestamp override controls (backfill support)
            Surface(
                color = AmoledSurfaceHigh,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AmoledBorder, RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Timestamp",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showDatePicker = true }) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(zoned.format(dateFormatter))
                        }
                        TextButton(onClick = { showTimePicker = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(zoned.format(timeFormatter))
                        }
                    }
                }
            }

            // Categorized Quick Tags
            TagCategorySection(
                title = "Who",
                tags = mergeAvailableTags(allTags, TagCategory.WHO, selectedWho),
                selected = selectedWho,
                accentColor = palette.vibrant,
                onToggle = { tag ->
                    selectedWho = if (tag in selectedWho) selectedWho - tag else selectedWho + tag
                },
                onAddClick = {
                    newTagInput = ""
                    addingTagCategory = TagCategory.WHO
                }
            )
            TagCategorySection(
                title = "Where",
                tags = mergeAvailableTags(allTags, TagCategory.WHERE, selectedWhere),
                selected = selectedWhere,
                accentColor = palette.vibrant,
                onToggle = { tag ->
                    selectedWhere = if (tag in selectedWhere) selectedWhere - tag else selectedWhere + tag
                },
                onAddClick = {
                    newTagInput = ""
                    addingTagCategory = TagCategory.WHERE
                }
            )
            TagCategorySection(
                title = "Activity",
                tags = mergeAvailableTags(allTags, TagCategory.ACTIVITY, selectedActivity),
                selected = selectedActivity,
                accentColor = palette.vibrant,
                onToggle = { tag ->
                    selectedActivity = if (tag in selectedActivity) selectedActivity - tag else selectedActivity + tag
                },
                onAddClick = {
                    newTagInput = ""
                    addingTagCategory = TagCategory.ACTIVITY
                }
            )

            // Single-field plain text note
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("Brief context or trigger...") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.vibrant,
                    unfocusedBorderColor = AmoledBorder
                )
            )

            // Optional 1-question "Unpack this" prompt
            if (hasGeminiKey && aiRepository != null) {
                Surface(
                    color = AmoledSurfaceHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmoledBorder, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = unpackPrompt?.angleTag ?: "Optional Reflection",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.vibrant
                            )
                            TextButton(
                                onClick = {
                                    unpackScope.launch {
                                        isUnpacking = true
                                        unpackError = null
                                        when (
                                            val res = aiRepository.generateUnpackQuestion(
                                                emotion = selectedEmotion,
                                                tagsWho = selectedWho.toList(),
                                                tagsWhere = selectedWhere.toList(),
                                                tagsActivity = selectedActivity.toList(),
                                                note = note,
                                                healthContext = checkIn.healthContext
                                            )
                                        ) {
                                            is ValenceAiResult.Error -> unpackError = res.message
                                            is ValenceAiResult.Success -> {
                                                unpackPrompt = res.data
                                                unpackReply = ""
                                            }
                                        }
                                        isUnpacking = false
                                    }
                                },
                                enabled = !isUnpacking
                            ) {
                                if (isUnpacking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Thinking…")
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (unpackPrompt == null) "Unpack this" else "Different question")
                                }
                            }
                        }

                        unpackError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        unpackPrompt?.let { prompt ->
                            Text(
                                text = prompt.question,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            OutlinedTextField(
                                value = unpackReply,
                                onValueChange = { unpackReply = it },
                                placeholder = { Text("Short reply…") },
                                minLines = 1,
                                maxLines = 3,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        note = ReflectionNoteFormatter.appendReflection(
                                            existingNote = note,
                                            question = prompt.question,
                                            answer = unpackReply
                                        )
                                        unpackReply = ""
                                        unpackPrompt = null
                                    },
                                    enabled = unpackReply.isNotBlank()
                                ) {
                                    Text("Add to note")
                                }
                            }
                        }
                    }
                }
            }

            }

            // Pinned bottom action bar — always visible without scrolling
            HorizontalDivider(color = AmoledBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isJustLogged) "Skip" else "Cancel")
                }
                Button(
                    onClick = {
                        onSave(
                            checkIn.id,
                            selectedEmotion,
                            timestampMillis,
                            selectedWho.toList(),
                            selectedWhere.toList(),
                            selectedActivity.toList(),
                            note
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onTile
                    )
                ) {
                    Text(
                        text = if (isJustLogged) "Save Details" else "Save Context",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialUtcMillis = zoned.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedMillis = datePickerState.selectedDateMillis
                        if (pickedMillis != null) {
                            val newDate = Instant.ofEpochMilli(pickedMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            val newZoned = ZonedDateTime.of(newDate, zoned.toLocalTime(), zone)
                            timestampMillis = newZoned.toInstant().toEpochMilli()
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = zoned.hour,
            initialMinute = zoned.minute
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Set Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val newTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        val newZoned = ZonedDateTime.of(zoned.toLocalDate(), newTime, zone)
                        timestampMillis = newZoned.toInstant().toEpochMilli()
                        showTimePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Check-in?") },
            text = { Text("This removes \"${selectedEmotion.name}\" permanently from your local database.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(checkIn.id)
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }

    addingTagCategory?.let { category ->
        AlertDialog(
            onDismissRequest = { addingTagCategory = null },
            title = { Text("Add ${category.label} Tag") },
            text = {
                OutlinedTextField(
                    value = newTagInput,
                    onValueChange = { newTagInput = it },
                    placeholder = { Text("Tag name...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val candidate = newTagInput
                        addingTagCategory = null
                        sheetScope.launch {
                            val savedName = onAddTag(category, candidate)
                            if (!savedName.isNullOrBlank()) {
                                when (category) {
                                    TagCategory.WHO -> selectedWho = selectedWho + savedName
                                    TagCategory.WHERE -> selectedWhere = selectedWhere + savedName
                                    TagCategory.ACTIVITY -> selectedActivity = selectedActivity + savedName
                                }
                            }
                        }
                    },
                    enabled = newTagInput.isNotBlank()
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { addingTagCategory = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagCategorySection(
    title: String,
    tags: List<String>,
    selected: Set<String>,
    accentColor: androidx.compose.ui.graphics.Color,
    onToggle: (String) -> Unit,
    onAddClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tags.forEach { tag ->
                val isSelected = tag in selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggle(tag) },
                    label = { Text(tag) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor.copy(alpha = 0.24f),
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = AmoledBorder,
                        selectedBorderColor = accentColor
                    )
                )
            }
            AssistChip(
                onClick = onAddClick,
                label = { Text("Add") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add $title tag",
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    leadingIconContentColor = accentColor
                ),
                border = AssistChipDefaults.assistChipBorder(
                    enabled = true,
                    borderColor = AmoledBorder
                )
            )
        }
    }
}

private fun mergeAvailableTags(
    allTags: List<CustomTag>,
    category: TagCategory,
    selected: Set<String>
): List<String> {
    val configured = allTags.filter { it.category == category }.map { it.name }
    return (configured + selected).distinct()
}
