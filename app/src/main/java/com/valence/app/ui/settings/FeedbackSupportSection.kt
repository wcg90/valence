package com.valence.app.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.valence.app.feedback.FeedbackDiagnostics
import com.valence.app.feedback.FeedbackLauncher
import com.valence.app.feedback.LocalCrashReporter

@Composable
internal fun FeedbackSupportContent(
    showHeaderTitle: Boolean = true,
    appName: String = "Valence",
    repoName: String = "valence",
) {
    val context = LocalContext.current
    val metadata = remember(context, appName) {
        LocalCrashReporter.collectMetadata(context = context, appName = appName)
    }
    var lastCrashLog by remember(context) {
        mutableStateOf(LocalCrashReporter.readLastCrash(context))
    }
    var showBugDialog by remember { mutableStateOf(false) }
    var showFeatureDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showHeaderTitle) {
            Text("Feedback & Support", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            text = "v${metadata.versionName} (build ${metadata.versionCode})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Share bugs or feature ideas via GitHub or email. Diagnostics never include personal data.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!lastCrashLog.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Recent crash log saved locally",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            LocalCrashReporter.clearLastCrash(context)
                            lastCrashLog = null
                        },
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        Button(
            onClick = {
                lastCrashLog = LocalCrashReporter.readLastCrash(context)
                showBugDialog = true
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Outlined.BugReport,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Report a Bug")
        }

        OutlinedButton(
            onClick = { showFeatureDialog = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Outlined.Lightbulb,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Request a Feature")
        }

        TextButton(
            onClick = {
                val latestCrash = LocalCrashReporter.readLastCrash(context)
                val diagnostics = FeedbackDiagnostics.buildDiagnosticsText(
                    metadata = metadata,
                    lastCrashLog = latestCrash,
                    includeCrashLog = !latestCrash.isNullOrBlank(),
                )
                FeedbackLauncher.copyToClipboard(
                    context = context,
                    label = "$appName Diagnostics",
                    text = diagnostics,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Copy Diagnostics")
        }
    }

    if (showBugDialog) {
        var includeCrashLog by remember(lastCrashLog) {
            mutableStateOf(!lastCrashLog.isNullOrBlank())
        }
        var showPreview by remember { mutableStateOf(false) }
        val diagnosticsText = remember(metadata, lastCrashLog, includeCrashLog) {
            FeedbackDiagnostics.buildDiagnosticsText(
                metadata = metadata,
                lastCrashLog = lastCrashLog,
                includeCrashLog = includeCrashLog,
            )
        }

        AlertDialog(
            onDismissRequest = { showBugDialog = false },
            title = { Text("Report a Bug") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Only app/device metadata and an optional sanitized stack trace (no exception messages or personal data) are included.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (!lastCrashLog.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = includeCrashLog,
                                onCheckedChange = { includeCrashLog = it },
                            )
                            Text(
                                text = "Include local crash log",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    TextButton(onClick = { showPreview = !showPreview }) {
                        Text(if (showPreview) "Hide preview" else "Preview diagnostics")
                    }

                    if (showPreview) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = diagnosticsText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val url = FeedbackDiagnostics.buildBugReportGitHubUrl(
                                repoName = repoName,
                                metadata = metadata,
                                lastCrashLog = lastCrashLog,
                                includeCrashLog = includeCrashLog,
                            )
                            showBugDialog = false
                            FeedbackLauncher.openUrl(context, url)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("GitHub Issue")
                    }

                    OutlinedButton(
                        onClick = {
                            val mailto = FeedbackDiagnostics.buildBugReportMailtoUri(
                                metadata = metadata,
                                lastCrashLog = lastCrashLog,
                                includeCrashLog = includeCrashLog,
                            )
                            showBugDialog = false
                            FeedbackLauncher.openEmail(
                                context = context,
                                mailtoUri = mailto,
                                fallbackCopyText = diagnosticsText,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Send Email")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        FeedbackLauncher.copyToClipboard(
                            context = context,
                            label = "$appName Diagnostics",
                            text = diagnosticsText,
                        )
                    },
                ) {
                    Text("Copy Diagnostics")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBugDialog = false }) {
                    Text("Close")
                }
            },
        )
    }

    if (showFeatureDialog) {
        val infoText = remember(metadata) {
            FeedbackDiagnostics.buildDiagnosticsText(
                metadata = metadata,
                lastCrashLog = null,
                includeCrashLog = false,
            )
        }

        AlertDialog(
            onDismissRequest = { showFeatureDialog = false },
            title = { Text("Request a Feature") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Have an idea to make $appName better? Open a GitHub Issue or send an email.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            val url = FeedbackDiagnostics.buildFeatureRequestGitHubUrl(
                                repoName = repoName,
                                metadata = metadata,
                            )
                            showFeatureDialog = false
                            FeedbackLauncher.openUrl(context, url)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("GitHub Issue")
                    }
                    OutlinedButton(
                        onClick = {
                            val mailto = FeedbackDiagnostics.buildFeatureRequestMailtoUri(
                                metadata = metadata,
                            )
                            showFeatureDialog = false
                            FeedbackLauncher.openEmail(
                                context = context,
                                mailtoUri = mailto,
                                fallbackCopyText = infoText,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Send Email")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFeatureDialog = false }) {
                    Text("Close")
                }
            },
        )
    }
}
