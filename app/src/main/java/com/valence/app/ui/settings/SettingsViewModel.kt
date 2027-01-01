package com.valence.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.valence.app.data.ai.GeminiApiKeyStore
import com.valence.app.data.ai.GeminiModelOption
import com.valence.app.data.ai.ValenceAiRepository
import com.valence.app.data.backup.DailyAutoBackupPolicy
import com.valence.app.data.backup.DailyAutoBackupScheduler
import com.valence.app.data.backup.SafBackupManager
import com.valence.app.data.health.HealthConnectAvailability
import com.valence.app.data.health.HealthConnectManager
import com.valence.app.data.health.HealthConnectStatus
import com.valence.app.data.health.HealthContextBackfillPolicy
import com.valence.app.data.notifications.NudgeScheduler
import com.valence.app.data.preferences.PickerMode
import com.valence.app.data.preferences.SettingsRepository
import com.valence.app.data.preferences.UserSettings
import com.valence.app.data.repository.CheckInRepository
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.TagCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val tags: List<CustomTag> = emptyList(),
    val allCheckIns: List<CheckIn> = emptyList(),
    val healthStatus: HealthConnectStatus = HealthConnectStatus(HealthConnectAvailability.UNAVAILABLE),
    val canScheduleExactAlarms: Boolean = true,
    val isBackupRunning: Boolean = false,
    val isHealthBackfillRunning: Boolean = false,
    val transientMessage: String? = null,
    val hasGeminiApiKey: Boolean = false,
    val geminiKeyMessage: String? = null,
    val geminiKeyError: String? = null
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val checkInRepository: CheckInRepository,
    private val healthConnectManager: HealthConnectManager,
    private val safBackupManager: SafBackupManager,
    private val dailyAutoBackupScheduler: DailyAutoBackupScheduler,
    private val nudgeScheduler: NudgeScheduler,
    private val geminiApiKeyStore: GeminiApiKeyStore? = null,
    private val aiRepository: ValenceAiRepository? = null
) : ViewModel() {

    private val healthStatus = MutableStateFlow(
        HealthConnectStatus(healthConnectManager.getAvailability())
    )
    private val isBackupRunning = MutableStateFlow(false)
    private val isHealthBackfillRunning = MutableStateFlow(false)
    private val transientMessage = MutableStateFlow<String?>(null)
    private val canExactAlarms = MutableStateFlow(nudgeScheduler.canScheduleExactAlarms())
    private val geminiKeyMessage = MutableStateFlow<String?>(null)
    private val geminiKeyError = MutableStateFlow<String?>(null)
    private val fallbackHasGeminiKey = MutableStateFlow(false)

    private val geminiExtrasFlow = combine(
        geminiApiKeyStore?.hasKeyFlow ?: fallbackHasGeminiKey,
        geminiKeyMessage,
        geminiKeyError
    ) { hasKey, msg, err -> Triple(hasKey, msg, err) }

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsFlow,
        checkInRepository.customTagsFlow,
        checkInRepository.allCheckInsFlow,
        healthStatus,
        combine(
            combine(
                canExactAlarms,
                isBackupRunning,
                isHealthBackfillRunning,
                transientMessage
            ) { exact, running, healthRunning, msg ->
                SettingsExtras(exact, running, healthRunning, msg)
            },
            geminiExtrasFlow
        ) { extras, gemini -> extras to gemini }
    ) { settings, tags, checkIns, hc, tail ->
        val extras = tail.first
        val gemini = tail.second
        SettingsUiState(
            settings = settings,
            tags = tags,
            allCheckIns = checkIns,
            healthStatus = hc,
            canScheduleExactAlarms = extras.canScheduleExactAlarms,
            isBackupRunning = extras.isBackupRunning,
            isHealthBackfillRunning = extras.isHealthBackfillRunning,
            transientMessage = extras.transientMessage,
            hasGeminiApiKey = gemini.first,
            geminiKeyMessage = gemini.second,
            geminiKeyError = gemini.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    private data class SettingsExtras(
        val canScheduleExactAlarms: Boolean,
        val isBackupRunning: Boolean,
        val isHealthBackfillRunning: Boolean,
        val transientMessage: String?
    )

    init {
        refreshSystemStatuses()
    }

    fun refreshSystemStatuses() {
        viewModelScope.launch {
            healthStatus.value = healthConnectManager.getStatus()
            canExactAlarms.value = nudgeScheduler.canScheduleExactAlarms()
        }
    }

    fun clearMessage() {
        transientMessage.value = null
    }

    fun runManualHealthRefresh(daysBack: Int = HealthContextBackfillPolicy.DEFAULT_REFRESH_DAYS) {
        if (isHealthBackfillRunning.value) return
        viewModelScope.launch {
            isHealthBackfillRunning.value = true
            try {
                val updated = checkInRepository.refreshHealthContext(
                    daysBack = daysBack,
                    limit = 500
                )
                transientMessage.value = if (updated > 0) {
                    "Refreshed health context on $updated check-in(s)"
                } else {
                    "Health context from the last ${daysBack}d is already up to date"
                }
            } catch (err: Exception) {
                transientMessage.value = "Health sync failed: ${err.message ?: "Unknown error"}"
            } finally {
                isHealthBackfillRunning.value = false
            }
        }
    }

    fun setPreferredHealthSource(packageName: String?) {
        viewModelScope.launch {
            settingsRepository.setPreferredHealthSource(packageName)
        }
    }

    fun setPickerMode(mode: PickerMode) {
        viewModelScope.launch {
            settingsRepository.setPickerMode(mode)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setUseDynamicColor(enabled)
        }
    }

    fun setNudgesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateNudgeSettings { it.copy(nudgesEnabled = enabled) }
            nudgeScheduler.rescheduleAll()
        }
    }

    fun setNudgeWindow(startMinutes: Int, endMinutes: Int) {
        viewModelScope.launch {
            val clampedStart = startMinutes.coerceIn(0, 23 * 60 + 30)
            val clampedEnd = endMinutes.coerceIn(clampedStart + 30, 23 * 60 + 59)
            settingsRepository.updateNudgeSettings {
                it.copy(nudgeStartMinutes = clampedStart, nudgeEndMinutes = clampedEnd)
            }
            nudgeScheduler.rescheduleAll()
        }
    }

    fun setNudgeDailyCount(count: Int) {
        viewModelScope.launch {
            settingsRepository.updateNudgeSettings {
                it.copy(nudgeDailyCount = count.coerceIn(1, 6))
            }
            nudgeScheduler.rescheduleAll()
        }
    }

    fun setNudgeMinSpacing(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.updateNudgeSettings {
                it.copy(nudgeMinSpacingMinutes = minutes.coerceAtLeast(15))
            }
            nudgeScheduler.rescheduleAll()
        }
    }

    fun setNudgeDays(weekdays: Boolean, weekends: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateNudgeSettings {
                it.copy(nudgeWeekdaysEnabled = weekdays, nudgeWeekendsEnabled = weekends)
            }
            nudgeScheduler.rescheduleAll()
        }
    }

    fun addCustomTag(category: TagCategory, name: String) {
        viewModelScope.launch {
            val added = checkInRepository.addCustomTag(category, name)
            if (!added) {
                transientMessage.value = "Tag could not be added (empty or duplicate)."
            }
        }
    }

    fun renameCustomTag(id: Long, newName: String) {
        viewModelScope.launch {
            val renamed = checkInRepository.renameCustomTag(id, newName)
            if (!renamed) {
                transientMessage.value = "Tag could not be renamed (empty or duplicate)."
            }
        }
    }

    fun deleteCustomTag(id: Long) {
        viewModelScope.launch {
            checkInRepository.deleteCustomTag(id)
        }
    }

    fun exportBackupToUri(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            isBackupRunning.value = true
            try {
                safBackupManager.exportToUri(uri)
                    .onSuccess { res ->
                        transientMessage.value = "Exported ${res.checkInCount} entries"
                    }
                    .onFailure { err ->
                        transientMessage.value = "Export failed: ${err.message ?: "Unknown error"}"
                    }
            } finally {
                isBackupRunning.value = false
            }
        }
    }

    fun importBackupFromUri(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            isBackupRunning.value = true
            try {
                safBackupManager.restoreFromUri(uri)
                    .onSuccess { res ->
                        transientMessage.value = formatRestoreMessage(res.restoredCount, res.skippedCount)
                    }
                    .onFailure { err ->
                        transientMessage.value = "Restore failed: ${err.message ?: "Unknown error"}"
                    }
            } finally {
                isBackupRunning.value = false
            }
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoBackupEnabled(enabled)
            dailyAutoBackupScheduler.syncSchedule()
        }
    }

    fun onAutoBackupFileSelected(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val persisted = safBackupManager.persistSafUriPermission(uri)
            if (!persisted) {
                transientMessage.value = "Could not persist write access for the selected file."
                return@launch
            }

            isBackupRunning.value = true
            try {
                val displayName = safBackupManager.resolveDisplayName(uri)
                settingsRepository.setAutoBackupTarget(
                    uri = uri.toString(),
                    displayName = displayName,
                    enable = true
                )
                safBackupManager.exportToUri(uri)
                    .onSuccess { res ->
                        settingsRepository.recordAutoBackupSuccess(System.currentTimeMillis())
                        dailyAutoBackupScheduler.syncSchedule(forceNextDay = true)
                        transientMessage.value = "Auto-backup set ($displayName) — saved ${res.checkInCount} entries"
                    }
                    .onFailure { err ->
                        val msg = if (err is SecurityException) {
                            DailyAutoBackupPolicy.ACCESS_EXPIRED_ERROR
                        } else {
                            "Auto-backup failed: ${err.message ?: "Unknown error"}"
                        }
                        settingsRepository.recordAutoBackupError(msg)
                        dailyAutoBackupScheduler.syncSchedule()
                        transientMessage.value = msg
                    }
            } finally {
                isBackupRunning.value = false
            }
        }
    }

    fun setAutoBackupTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepository.setAutoBackupTime(hour, minute)
            dailyAutoBackupScheduler.syncSchedule()
        }
    }

    fun runAutoBackupNow() {
        viewModelScope.launch {
            val settings = settingsRepository.getSnapshot()
            val uriString = settings.autoBackupUri
            if (uriString.isNullOrBlank()) {
                transientMessage.value = "No auto-backup file selected."
                return@launch
            }
            if (!safBackupManager.hasPersistedWritePermission(uriString)) {
                settingsRepository.recordAutoBackupError(DailyAutoBackupPolicy.ACCESS_EXPIRED_ERROR)
                dailyAutoBackupScheduler.cancel()
                transientMessage.value = DailyAutoBackupPolicy.ACCESS_EXPIRED_ERROR
                return@launch
            }

            isBackupRunning.value = true
            try {
                safBackupManager.exportToUri(Uri.parse(uriString))
                    .onSuccess { res ->
                        settingsRepository.recordAutoBackupSuccess(System.currentTimeMillis())
                        dailyAutoBackupScheduler.syncSchedule(forceNextDay = true)
                        transientMessage.value = "Backed up ${res.checkInCount} entries"
                    }
                    .onFailure { err ->
                        val msg = if (err is SecurityException) {
                            DailyAutoBackupPolicy.ACCESS_EXPIRED_ERROR
                        } else {
                            "Auto-backup failed: ${err.message ?: "Unknown error"}"
                        }
                        settingsRepository.recordAutoBackupError(msg)
                        if (err is SecurityException) {
                            dailyAutoBackupScheduler.cancel()
                        } else {
                            dailyAutoBackupScheduler.syncSchedule()
                        }
                        transientMessage.value = msg
                    }
            } finally {
                isBackupRunning.value = false
            }
        }
    }

    fun clearAutoBackupFile() {
        viewModelScope.launch {
            settingsRepository.clearAutoBackupTarget()
            dailyAutoBackupScheduler.cancel()
            transientMessage.value = "Auto-backup file cleared"
        }
    }

    fun saveGeminiApiKey(rawKey: String) {
        val store = geminiApiKeyStore ?: return
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            geminiKeyError.value = "Enter a valid Gemini API key."
            geminiKeyMessage.value = null
            return
        }
        val ok = store.saveKey(trimmed)
        if (ok) {
            geminiKeyError.value = null
            geminiKeyMessage.value = "Saved encrypted on this device."
        } else {
            geminiKeyMessage.value = null
            geminiKeyError.value = "Could not save key in Android Keystore."
        }
    }

    fun clearGeminiApiKey() {
        geminiApiKeyStore?.clearKey()
        geminiKeyError.value = null
        geminiKeyMessage.value = "Gemini API key removed."
    }

    fun setGeminiModel(model: GeminiModelOption) {
        viewModelScope.launch {
            settingsRepository.setGeminiModel(model)
        }
    }

    fun clearAiCache() {
        viewModelScope.launch {
            aiRepository?.clearAllCache()
            geminiKeyError.value = null
            geminiKeyMessage.value = "Local AI cache cleared."
        }
    }

    private fun formatRestoreMessage(restoredCount: Int, skippedCount: Int): String {
        return if (skippedCount > 0) {
            "Restored $restoredCount check-ins ($skippedCount skipped)"
        } else {
            "Restored $restoredCount check-ins"
        }
    }

    companion object {
        fun factory(
            settingsRepository: SettingsRepository,
            checkInRepository: CheckInRepository,
            healthConnectManager: HealthConnectManager,
            safBackupManager: SafBackupManager,
            dailyAutoBackupScheduler: DailyAutoBackupScheduler,
            nudgeScheduler: NudgeScheduler,
            geminiApiKeyStore: GeminiApiKeyStore? = null,
            aiRepository: ValenceAiRepository? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(
                    settingsRepository = settingsRepository,
                    checkInRepository = checkInRepository,
                    healthConnectManager = healthConnectManager,
                    safBackupManager = safBackupManager,
                    dailyAutoBackupScheduler = dailyAutoBackupScheduler,
                    nudgeScheduler = nudgeScheduler,
                    geminiApiKeyStore = geminiApiKeyStore,
                    aiRepository = aiRepository
                ) as T
            }
        }
    }
}
