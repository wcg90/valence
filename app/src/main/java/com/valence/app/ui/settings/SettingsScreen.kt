package com.valence.app.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.RadioButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.valence.app.data.ai.GeminiModelOption
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valence.app.BuildConfig
import com.valence.app.data.backup.SafBackupManager
import com.valence.app.data.health.HealthConnectAvailability
import com.valence.app.data.health.HealthConnectManager
import com.valence.app.data.health.HealthConnectSourcePolicy
import com.valence.app.data.preferences.PickerMode
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.TagCategory
import com.valence.app.ui.components.GeminiExportDialog
import com.valence.app.ui.theme.AmoledBlack
import com.valence.app.ui.theme.AmoledBorder
import com.valence.app.ui.theme.AmoledSurface
import com.valence.app.ui.theme.AmoledSurfaceHigh
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private class CreatePersistableJsonDocumentContract : ActivityResultContract<String, Uri?>() {
    override fun createIntent(context: Context, input: String): Intent {
        return Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, input)
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}

private class OpenPersistableJsonDocumentContract : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("application/json", "text/plain", "application/octet-stream")
            )
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemStatuses()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var editingStartTime by remember { mutableStateOf(false) }
    var editingEndTime by remember { mutableStateOf(false) }
    var editingAutoBackupTime by remember { mutableStateOf(false) }
    var selectedTagCategory by remember { mutableStateOf(TagCategory.WHO) }
    var newTagName by remember { mutableStateOf("") }
    var tagToRename by remember { mutableStateOf<CustomTag?>(null) }
    var tagToDelete by remember { mutableStateOf<CustomTag?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showGeminiDialog by remember { mutableStateOf(false) }
    var showPreferredSourceDialog by remember { mutableStateOf(false) }
    var customSourceText by remember { mutableStateOf("") }

    LaunchedEffect(state.transientMessage) {
        state.transientMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        viewModel.refreshSystemStatuses()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setNudgesEnabled(true)
        } else {
            Toast.makeText(context, "Notification permission required for nudges", Toast.LENGTH_SHORT).show()
        }
    }

    val createAutoBackupFileLauncher = rememberLauncherForActivityResult(
        contract = CreatePersistableJsonDocumentContract()
    ) { uri: Uri? ->
        viewModel.onAutoBackupFileSelected(uri)
    }

    val linkAutoBackupFileLauncher = rememberLauncherForActivityResult(
        contract = OpenPersistableJsonDocumentContract()
    ) { uri: Uri? ->
        viewModel.onAutoBackupFileSelected(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        viewModel.importBackupFromUri(uri)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        viewModel.exportBackupToUri(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(horizontal = 16.dp)
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Logging UX & Appearance
            item(key = "logging_ux") {
                SettingsCard(title = "Logging & Appearance") {
                    Text(
                        text = "Emotion Picker Layout",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = state.settings.pickerMode == PickerMode.UNIFIED_GRID,
                            onClick = { viewModel.setPickerMode(PickerMode.UNIFIED_GRID) },
                            label = { Text("Unified 6×6 (1-Tap)") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = state.settings.pickerMode == PickerMode.QUADRANT_DRILLDOWN,
                            onClick = { viewModel.setPickerMode(PickerMode.QUADRANT_DRILLDOWN) },
                            label = { Text("Quadrant → 3×3") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = AmoledBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Material You Dynamic Accents",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Keeps pure AMOLED #000000 background",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.settings.useDynamicColor,
                            onCheckedChange = { viewModel.setDynamicColor(it) }
                        )
                    }
                }
            }

            // 2. Health Connect Status Card
            item(key = "health_connect") {
                val hc = state.healthStatus
                SettingsCard(title = "Health Connect") {
                    val totalMetrics = if (hc.alcoholSupported) 5 else 4
                    val statusHeadline = when (hc.availability) {
                        HealthConnectAvailability.AVAILABLE -> when {
                            hc.allGranted -> "Connected — all $totalMetrics metrics enabled"
                            hc.anyGranted -> "Partially connected"
                            else -> "Available — permissions not granted"
                        }
                        HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED ->
                            "Health Connect update required"
                        HealthConnectAvailability.UNAVAILABLE ->
                            "Health Connect unavailable on this device"
                    }
                    Text(
                        text = statusHeadline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HealthPermissionBadge("Sleep", hc.sleepGranted)
                        HealthPermissionBadge("HRV", hc.hrvGranted)
                        HealthPermissionBadge("Resting HR", hc.restingHrGranted)
                        HealthPermissionBadge("Steps", hc.stepsGranted)
                        if (hc.alcoholSupported) {
                            HealthPermissionBadge("Alcohol", hc.alcoholGranted)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (hc.availability == HealthConnectAvailability.AVAILABLE && !hc.allGranted) {
                                    healthPermissionLauncher.launch(HealthConnectManager.requiredPermissions())
                                } else {
                                    val manageIntent = Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS").apply {
                                        putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName)
                                    }
                                    val opened = runCatching { context.startActivity(manageIntent) }.isSuccess
                                    if (!opened) {
                                        val fallbackIntent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
                                        runCatching { context.startActivity(fallbackIntent) }
                                    }
                                }
                            },
                            enabled = hc.availability != HealthConnectAvailability.UNAVAILABLE,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (hc.allGranted) "Review Permissions" else "Grant Permissions")
                        }
                    }

                    if (hc.availability == HealthConnectAvailability.AVAILABLE && hc.anyGranted) {
                        val currentSource = state.settings.preferredHealthSource?.trim()
                        val isFitbitDefault = currentSource.isNullOrEmpty() ||
                            currentSource == HealthConnectSourcePolicy.FITBIT_PACKAGE
                        val isAutoSource = currentSource.equals(
                            HealthConnectSourcePolicy.AUTO_SOURCE_PREFERENCE,
                            ignoreCase = true
                        )
                        val isCustomSource = !isFitbitDefault && !isAutoSource

                        HorizontalDivider(color = AmoledBorder)

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Preferred Biometrics Source",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = isFitbitDefault,
                                    onClick = { viewModel.setPreferredHealthSource(null) },
                                    label = { Text("Fitbit (Default)") }
                                )
                                FilterChip(
                                    selected = isAutoSource,
                                    onClick = {
                                        viewModel.setPreferredHealthSource(
                                            HealthConnectSourcePolicy.AUTO_SOURCE_PREFERENCE
                                        )
                                    },
                                    label = { Text("Auto (Latest)") }
                                )
                                FilterChip(
                                    selected = isCustomSource,
                                    onClick = {
                                        customSourceText = if (isCustomSource) currentSource.orEmpty() else ""
                                        showPreferredSourceDialog = true
                                    },
                                    label = {
                                        Text(
                                            if (isCustomSource) {
                                                currentSource.orEmpty()
                                            } else {
                                                "Custom"
                                            }
                                        )
                                    }
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.runManualHealthRefresh(daysBack = 30) },
                                enabled = !state.isHealthBackfillRunning,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (state.isHealthBackfillRunning) {
                                        "Refreshing Health Context..."
                                    } else {
                                        "Refresh Health Context (30d)"
                                    }
                                )
                            }
                            Text(
                                text = "Re-reads Health Connect metrics for check-ins from the last 30 days without changing your mood, tags, or notes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 3. Randomized Nudges
            item(key = "nudges") {
                val s = state.settings
                SettingsCard(title = "Randomized Nudges") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Daily Nudges",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = s.scheduledNudgesSummary.ifEmpty { "Randomized check-in reminders" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = s.nudgesEnabled,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@Switch
                                    }
                                }
                                viewModel.setNudgesEnabled(wantEnable)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { editingStartTime = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Start: ${formatMinutes(s.nudgeStartMinutes)}")
                        }
                        OutlinedButton(
                            onClick = { editingEndTime = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("End: ${formatMinutes(s.nudgeEndMinutes)}")
                        }
                    }

                    Column {
                        var sliderCount by remember(s.nudgeDailyCount) {
                            mutableFloatStateOf(s.nudgeDailyCount.toFloat())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Daily nudges", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${sliderCount.roundToInt()} / day",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = sliderCount,
                            onValueChange = { sliderCount = it },
                            onValueChangeFinished = {
                                val rounded = sliderCount.roundToInt()
                                if (rounded != s.nudgeDailyCount) {
                                    viewModel.setNudgeDailyCount(rounded)
                                }
                            },
                            valueRange = 1f..6f,
                            steps = 4
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Minimum spacing",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(60, 90, 120, 180, 240).forEach { mins ->
                                FilterChip(
                                    selected = s.nudgeMinSpacingMinutes == mins,
                                    onClick = { viewModel.setNudgeMinSpacing(mins) },
                                    label = { Text("${mins}m") }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = s.nudgeWeekdaysEnabled,
                            onClick = {
                                viewModel.setNudgeDays(!s.nudgeWeekdaysEnabled, s.nudgeWeekendsEnabled)
                            },
                            label = { Text("Weekdays") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = s.nudgeWeekendsEnabled,
                            onClick = {
                                viewModel.setNudgeDays(s.nudgeWeekdaysEnabled, !s.nudgeWeekendsEnabled)
                            },
                            label = { Text("Weekends") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (!state.canScheduleExactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Allow Exact Alarms (Optional)")
                        }
                    }
                }
            }

            // 4. Custom Quick Tags Editor
            item(key = "custom_tags") {
                val categoryTags = state.tags.filter { it.category == selectedTagCategory }
                SettingsCard(title = "Custom Quick Tags") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TagCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedTagCategory == cat,
                                onClick = { selectedTagCategory = cat },
                                label = { Text(cat.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newTagName,
                            onValueChange = { newTagName = it },
                            placeholder = { Text("Add ${selectedTagCategory.label} tag...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                viewModel.addCustomTag(selectedTagCategory, newTagName)
                                newTagName = ""
                            },
                            enabled = newTagName.isNotBlank()
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add tag")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categoryTags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AmoledSurfaceHigh,
                                modifier = Modifier.border(1.dp, AmoledBorder, RoundedCornerShape(10.dp))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                ) {
                                    Text(
                                        text = tag.name,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    IconButton(
                                        onClick = {
                                            tagToRename = tag
                                            renameText = tag.name
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Rename tag",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { tagToDelete = tag },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Delete tag",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Optional Gemini AI (BYOK)
            item(key = "gemini_ai") {
                GeminiAiSettingsCard(
                    hasKey = state.hasGeminiApiKey,
                    selectedModel = state.settings.geminiModel,
                    message = state.geminiKeyMessage,
                    error = state.geminiKeyError,
                    onSave = viewModel::saveGeminiApiKey,
                    onClear = viewModel::clearGeminiApiKey,
                    onSelectModel = viewModel::setGeminiModel,
                    onClearCache = viewModel::clearAiCache
                )
            }

            // 5. Backups & Portability (Single-File Google Drive SAF + Manual Export/Import)
            item(key = "backups_export") {
                val s = state.settings
                SettingsCard(title = "Backups & Portability") {
                    Text(
                        text = "Export or restore your check-ins and custom tags as readable JSON.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                exportBackupLauncher.launch(SafBackupManager.defaultManualExportFilename())
                            },
                            enabled = !state.isBackupRunning,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export Backup")
                        }

                        OutlinedButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            enabled = !state.isBackupRunning,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import Backup")
                        }
                    }

                    OutlinedButton(
                        onClick = { showGeminiDialog = true },
                        enabled = state.allCheckIns.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Analyze in Gemini")
                    }

                    HorizontalDivider(color = AmoledBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Auto-Backup (Google Drive)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Pick a file in Google Drive once — Valence updates it daily and Drive keeps 30-day version history.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = s.autoBackupEnabled && s.hasAutoBackupTarget,
                            onCheckedChange = { enable ->
                                if (enable && !s.hasAutoBackupTarget) {
                                    createAutoBackupFileLauncher.launch(
                                        SafBackupManager.DEFAULT_AUTO_BACKUP_FILENAME
                                    )
                                } else {
                                    viewModel.setAutoBackupEnabled(enable)
                                }
                            }
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Backup File",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = s.autoBackupDisplayName ?: "Not selected",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    createAutoBackupFileLauncher.launch(
                                        SafBackupManager.DEFAULT_AUTO_BACKUP_FILENAME
                                    )
                                },
                                enabled = !state.isBackupRunning
                            ) {
                                Text(if (s.hasAutoBackupTarget) "New File" else "Create New File")
                            }
                            TextButton(
                                onClick = { linkAutoBackupFileLauncher.launch(Unit) },
                                enabled = !state.isBackupRunning
                            ) {
                                Text("Link Existing")
                            }
                            if (s.hasAutoBackupTarget) {
                                TextButton(
                                    onClick = { viewModel.clearAutoBackupFile() },
                                    enabled = !state.isBackupRunning
                                ) {
                                    Text("Clear")
                                }
                            }
                        }
                    }

                    val autoBackupActive = s.autoBackupEnabled && s.hasAutoBackupTarget
                    val formattedAutoBackupTime = formatMinutes(s.autoBackupHour * 60 + s.autoBackupMinute)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = autoBackupActive) {
                                editingAutoBackupTime = true
                            }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Backup Time",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (autoBackupActive) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = formattedAutoBackupTime,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (autoBackupActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    if (s.hasAutoBackupTarget) {
                        OutlinedButton(
                            onClick = { viewModel.runAutoBackupNow() },
                            enabled = !state.isBackupRunning,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isBackupRunning) "Saving..." else "Back Up Now")
                        }
                    }

                    s.lastAutoBackupError?.let { errorMsg ->
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } ?: s.lastAutoBackupAt?.let { backedUpAt ->
                        Text(
                            text = "Last auto-backup: ${formatEpochMillis(backedUpAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "feedback_support") {
                SettingsCard(title = "Feedback & Support") {
                    FeedbackSupportContent(showHeaderTitle = false)
                }
            }

            item(key = "app_footer") {
                Text(
                    text = "Valence v${BuildConfig.VERSION_NAME} • ${state.allCheckIns.size} check-ins",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
            }
        }
    }

    if (editingStartTime) {
        val current = state.settings.nudgeStartMinutes
        val pickerState = rememberTimePickerState(
            initialHour = current / 60,
            initialMinute = current % 60
        )
        AlertDialog(
            onDismissRequest = { editingStartTime = false },
            title = { Text("Window Start Time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setNudgeWindow(
                            startMinutes = pickerState.hour * 60 + pickerState.minute,
                            endMinutes = state.settings.nudgeEndMinutes
                        )
                        editingStartTime = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingStartTime = false }) { Text("Cancel") }
            }
        )
    }

    if (editingEndTime) {
        val current = state.settings.nudgeEndMinutes
        val pickerState = rememberTimePickerState(
            initialHour = current / 60,
            initialMinute = current % 60
        )
        AlertDialog(
            onDismissRequest = { editingEndTime = false },
            title = { Text("Window End Time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setNudgeWindow(
                            startMinutes = state.settings.nudgeStartMinutes,
                            endMinutes = pickerState.hour * 60 + pickerState.minute
                        )
                        editingEndTime = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingEndTime = false }) { Text("Cancel") }
            }
        )
    }

    if (editingAutoBackupTime) {
        val pickerState = rememberTimePickerState(
            initialHour = state.settings.autoBackupHour,
            initialMinute = state.settings.autoBackupMinute
        )
        AlertDialog(
            onDismissRequest = { editingAutoBackupTime = false },
            title = { Text("Daily Auto-Backup Time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setAutoBackupTime(pickerState.hour, pickerState.minute)
                        editingAutoBackupTime = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingAutoBackupTime = false }) { Text("Cancel") }
            }
        )
    }

    tagToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { tagToRename = null },
            title = { Text("Rename Tag") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameCustomTag(target.id, renameText)
                        tagToRename = null
                    },
                    enabled = renameText.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { tagToRename = null }) { Text("Cancel") }
            }
        )
    }

    tagToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { tagToDelete = null },
            title = { Text("Delete Tag?") },
            text = {
                Text(
                    "Remove \"${target.name}\" from your ${target.category.label} quick tags? Existing check-ins will keep this tag in their history."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCustomTag(target.id)
                        tagToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { tagToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showPreferredSourceDialog) {
        AlertDialog(
            onDismissRequest = { showPreferredSourceDialog = false },
            title = { Text("Preferred Biometrics Source") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter the Health Connect package name to prefer for Sleep, HRV, and Resting HR (e.g., com.ouraring.oura or com.sec.android.app.shealth).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customSourceText,
                        onValueChange = { customSourceText = it },
                        placeholder = { Text("com.example.healthapp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setPreferredHealthSource(customSourceText.trim())
                        showPreferredSourceDialog = false
                    },
                    enabled = customSourceText.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showPreferredSourceDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showGeminiDialog) {
        GeminiExportDialog(
            allCheckIns = state.allCheckIns,
            onDismiss = { showGeminiDialog = false }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            content()
        }
    }
}

@Composable
private fun HealthPermissionBadge(label: String, granted: Boolean) {
    val dotColor = if (granted) Color(0xFF43A047) else Color(0xFF6E6E6E)
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = AmoledSurfaceHigh,
        modifier = Modifier.border(1.dp, AmoledBorder, RoundedCornerShape(999.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (granted) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = dotColor,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun GeminiAiSettingsCard(
    hasKey: Boolean,
    selectedModel: GeminiModelOption,
    message: String?,
    error: String?,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onSelectModel: (GeminiModelOption) -> Unit,
    onClearCache: () -> Unit
) {
    var keyDraft by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }

    SettingsCard(title = "Gemini AI (Optional)") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Powers optional Quick Vent check-ins, 1-question Unpack prompts, and in-app Trends reflections (store=false, on-demand only). Your key is encrypted with Android Keystore on this device and excluded from backups.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (hasKey) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Gemini API key configured",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        OutlinedTextField(
            value = keyDraft,
            onValueChange = { keyDraft = it },
            label = { Text("Gemini API Key") },
            placeholder = { Text(if (hasKey) "Enter new key to replace" else "AIza…") },
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                    Icon(
                        imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showKey) "Hide API key" else "Show API key"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val value = keyDraft
                    onSave(value)
                    if (value.isNotBlank()) keyDraft = ""
                },
                enabled = keyDraft.isNotBlank()
            ) {
                Text(if (hasKey) "Replace Key" else "Save Key")
            }
            if (hasKey) {
                OutlinedButton(onClick = onClear) {
                    Text("Clear")
                }
            }
        }

        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showModelDialog = true }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Gemini Model",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${selectedModel.label} · ${selectedModel.subtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Choose Gemini model",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onClearCache) {
                Text("Clear AI cache")
            }
        }
    }

    if (showModelDialog) {
        AlertDialog(
            onDismissRequest = { showModelDialog = false },
            containerColor = AmoledSurface,
            title = { Text("Gemini Model") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    GeminiModelOption.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectModel(option)
                                    showModelDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedModel == option,
                                onClick = {
                                    onSelectModel(option)
                                    showModelDialog = false
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(option.label, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showModelDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

private fun formatMinutes(totalMinutes: Int): String {
    val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
    val time = LocalTime.of(clamped / 60, clamped % 60)
    return time.format(DateTimeFormatter.ofPattern("h:mm a"))
}

private fun formatEpochMillis(epochMillis: Long): String {
    val local = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    return local.format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
}
