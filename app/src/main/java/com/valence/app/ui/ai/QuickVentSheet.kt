package com.valence.app.ui.ai

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.valence.app.data.ai.GeminiModelOption
import com.valence.app.data.ai.QuickVentParsedResult
import com.valence.app.data.ai.SuggestedNewTag
import com.valence.app.data.ai.ValenceAiRepository
import com.valence.app.data.ai.ValenceAiResult
import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.TagCategory
import com.valence.app.ui.theme.AmoledBorder
import com.valence.app.ui.theme.AmoledSurface
import com.valence.app.ui.theme.AmoledSurfaceHigh
import com.valence.app.ui.theme.QuadrantColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickVentSheet(
    aiRepository: ValenceAiRepository,
    onAddTag: suspend (TagCategory, String) -> String?,
    onSaveCheckIn: suspend (
        emotion: Emotion,
        tagsWho: List<String>,
        tagsWhere: List<String>,
        tagsActivity: List<String>,
        note: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var rawText by remember { mutableStateOf("") }
    var isAnalyzing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var parsed by remember { mutableStateOf<QuickVentParsedResult?>(null) }

    var selectedEmotion by remember { mutableStateOf<Emotion?>(null) }
    var selectedWho by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedWhere by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedActivity by remember { mutableStateOf<Set<String>>(emptySet()) }
    var acceptedNewTags by remember { mutableStateOf<Set<SuggestedNewTag>>(emptySet()) }
    var editableNote by remember { mutableStateOf("") }

    fun applyParsedResult(result: QuickVentParsedResult, originalNote: String) {
        parsed = result
        selectedEmotion = result.primaryEmotion
        selectedWho = result.matchedWho.toSet()
        selectedWhere = result.matchedWhere.toSet()
        selectedActivity = result.matchedActivity.toSet()
        acceptedNewTags = emptySet()
        editableNote = originalNote.trim()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AmoledSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Quick Vent",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                parsed?.let { p ->
                    Surface(
                        color = AmoledSurfaceHigh,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(1.dp, AmoledBorder, RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            text = GeminiModelOption.badgeLabel(p.model),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (parsed == null) {
                Text(
                    text = "Drop 1–3 rough sentences (or use keyboard dictation). Gemini maps it to an emotion and your existing tags for you to review before saving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = rawText,
                    onValueChange = {
                        rawText = it
                        errorMessage = null
                    },
                    label = { Text("How's your head right now?") },
                    placeholder = { Text("e.g., fried after back-to-back meetings at the office, grabbed coffee with Sarah") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = AmoledBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                isAnalyzing = true
                                errorMessage = null
                                when (val res = aiRepository.parseQuickVent(rawText)) {
                                    is ValenceAiResult.Error -> errorMessage = res.message
                                    is ValenceAiResult.Success -> applyParsedResult(res.data, rawText)
                                }
                                isAnalyzing = false
                            }
                        },
                        enabled = rawText.isNotBlank() && !isAnalyzing
                    ) {
                        if (isAnalyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Analyzing…")
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Analyze")
                        }
                    }
                }
            } else {
                val result = parsed!!
                val activeEmotion = selectedEmotion ?: result.primaryEmotion

                Surface(
                    color = AmoledSurfaceHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmoledBorder, RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = result.summary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Text(
                    text = "Emotion (tap to swap)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val emotionChoices = remember(result) {
                    listOf(result.primaryEmotion) + result.runnerUpEmotions
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    emotionChoices.forEach { emotion ->
                        val palette = QuadrantColors.palette(emotion.quadrant)
                        val isSelected = activeEmotion.name == emotion.name
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedEmotion = emotion },
                            label = {
                                Text(
                                    text = "${emotion.name} (${emotion.pleasantness}/${emotion.energy})",
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = palette.onTile
                            )
                        )
                    }
                }

                val hasMatchedTags = result.matchedWho.isNotEmpty() ||
                    result.matchedWhere.isNotEmpty() ||
                    result.matchedActivity.isNotEmpty()
                if (hasMatchedTags) {
                    Text(
                        text = "Matched tags",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        result.matchedWho.forEach { tag ->
                            FilterChip(
                                selected = tag in selectedWho,
                                onClick = {
                                    selectedWho = if (tag in selectedWho) selectedWho - tag else selectedWho + tag
                                },
                                label = { Text("Who: $tag") }
                            )
                        }
                        result.matchedWhere.forEach { tag ->
                            FilterChip(
                                selected = tag in selectedWhere,
                                onClick = {
                                    selectedWhere = if (tag in selectedWhere) selectedWhere - tag else selectedWhere + tag
                                },
                                label = { Text("Where: $tag") }
                            )
                        }
                        result.matchedActivity.forEach { tag ->
                            FilterChip(
                                selected = tag in selectedActivity,
                                onClick = {
                                    selectedActivity = if (tag in selectedActivity) selectedActivity - tag else selectedActivity + tag
                                },
                                label = { Text(tag) }
                            )
                        }
                    }
                }

                if (result.suggestedNewTags.isNotEmpty()) {
                    Text(
                        text = "Add new tags to your catalog? (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        result.suggestedNewTags.forEach { suggestion ->
                            val isAccepted = suggestion in acceptedNewTags
                            FilterChip(
                                selected = isAccepted,
                                onClick = {
                                    acceptedNewTags = if (isAccepted) {
                                        acceptedNewTags - suggestion
                                    } else {
                                        acceptedNewTags + suggestion
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isAccepted) Icons.Outlined.Check else Icons.Outlined.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("${suggestion.name} (${suggestion.category.label})") }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = editableNote,
                    onValueChange = { editableNote = it },
                    label = { Text("Note") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { parsed = null },
                        enabled = !isSaving
                    ) {
                        Text("Edit Text")
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                isSaving = true
                                val finalWho = selectedWho.toMutableList()
                                val finalWhere = selectedWhere.toMutableList()
                                val finalActivity = selectedActivity.toMutableList()

                                acceptedNewTags.forEach { suggestion ->
                                    val savedName = onAddTag(suggestion.category, suggestion.name)
                                    if (!savedName.isNullOrBlank()) {
                                        when (suggestion.category) {
                                            TagCategory.WHO -> if (savedName !in finalWho) finalWho.add(savedName)
                                            TagCategory.WHERE -> if (savedName !in finalWhere) finalWhere.add(savedName)
                                            TagCategory.ACTIVITY -> if (savedName !in finalActivity) finalActivity.add(savedName)
                                        }
                                    }
                                }

                                onSaveCheckIn(
                                    activeEmotion,
                                    finalWho,
                                    finalWhere,
                                    finalActivity,
                                    editableNote
                                )
                                isSaving = false
                                onDismiss()
                            }
                        },
                        enabled = !isSaving
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Saving…")
                        } else {
                            Text("Save Check-In")
                        }
                    }
                }
            }
        }
    }
}
