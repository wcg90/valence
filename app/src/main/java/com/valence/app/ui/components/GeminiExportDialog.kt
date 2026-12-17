package com.valence.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.valence.app.domain.analytics.AnalyticsCalculator
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.export.GeminiExportFormat
import com.valence.app.domain.export.GeminiExportFormatter
import com.valence.app.domain.model.CheckIn

@Composable
fun GeminiExportDialog(
    allCheckIns: List<CheckIn>,
    initialRange: DateRangeOption = DateRangeOption.DAYS_30,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val exportRanges = remember {
        listOf(DateRangeOption.DAYS_7, DateRangeOption.DAYS_30, DateRangeOption.DAYS_90)
    }
    var selectedRange by remember {
        mutableStateOf(
            if (initialRange in exportRanges) initialRange else DateRangeOption.DAYS_30
        )
    }
    var selectedFormat by remember { mutableStateOf(GeminiExportFormat.CSV) }

    val filteredCheckIns = remember(allCheckIns, selectedRange) {
        AnalyticsCalculator.filterByDateRange(allCheckIns, selectedRange)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Analyze in Gemini") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Exports ${filteredCheckIns.size} check-ins with tags and Health Connect context wrapped in an analytical prompt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Date Range", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    exportRanges.forEach { range ->
                        FilterChip(
                            selected = selectedRange == range,
                            onClick = { selectedRange = range },
                            label = { Text(range.label) }
                        )
                    }
                }

                Text("Format", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GeminiExportFormat.entries.forEach { format ->
                        FilterChip(
                            selected = selectedFormat == format,
                            onClick = { selectedFormat = format },
                            label = { Text(format.label) }
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val prompt = GeminiExportFormatter.buildPrompt(
                                checkIns = filteredCheckIns,
                                range = selectedRange,
                                format = selectedFormat
                            )
                            copyPromptToClipboard(context, prompt)
                            onDismiss()
                        },
                        enabled = filteredCheckIns.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Copy")
                    }

                    Button(
                        onClick = {
                            val prompt = GeminiExportFormatter.buildPrompt(
                                checkIns = filteredCheckIns,
                                range = selectedRange,
                                format = selectedFormat
                            )
                            sharePrompt(context, prompt)
                            onDismiss()
                        },
                        enabled = filteredCheckIns.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Share")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun copyPromptToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Valence Gemini Export", text))
    Toast.makeText(context, "Prompt copied to clipboard", Toast.LENGTH_SHORT).show()
}

private fun sharePrompt(context: Context, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Valence Mood & Health Analysis")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, "Send to Gemini or share")
    context.startActivity(chooser)
}
