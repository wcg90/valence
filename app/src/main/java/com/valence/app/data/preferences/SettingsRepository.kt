package com.valence.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.valence.app.data.ai.GeminiModelOption
import com.valence.app.domain.nudge.NudgeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.valenceDataStore: DataStore<Preferences> by preferencesDataStore(name = "valence_settings")

enum class PickerMode {
    UNIFIED_GRID,
    QUADRANT_DRILLDOWN
}

data class UserSettings(
    val pickerMode: PickerMode = PickerMode.UNIFIED_GRID,
    val useDynamicColor: Boolean = false,
    val nudgesEnabled: Boolean = false,
    val nudgeStartMinutes: Int = 9 * 60,
    val nudgeEndMinutes: Int = 21 * 60,
    val nudgeDailyCount: Int = 3,
    val nudgeMinSpacingMinutes: Int = 120,
    val nudgeWeekdaysEnabled: Boolean = true,
    val nudgeWeekendsEnabled: Boolean = true,
    val scheduledNudgesSummary: String = "",
    val lastScheduledNudgeDate: String? = null,
    val autoBackupEnabled: Boolean = false,
    val autoBackupUri: String? = null,
    val autoBackupDisplayName: String? = null,
    val autoBackupHour: Int = 10,
    val autoBackupMinute: Int = 0,
    val lastAutoBackupAt: Long? = null,
    val lastAutoBackupError: String? = null,
    val preferredHealthSource: String? = null,
    val geminiModel: GeminiModelOption = GeminiModelOption.FLASH_LITE_3_5
) {
    val hasAutoBackupTarget: Boolean
        get() = !autoBackupUri.isNullOrBlank()

    fun toNudgeConfig(): NudgeConfig = NudgeConfig(
        enabled = nudgesEnabled,
        windowStartMinutes = nudgeStartMinutes,
        windowEndMinutes = nudgeEndMinutes,
        dailyCount = nudgeDailyCount,
        minSpacingMinutes = nudgeMinSpacingMinutes,
        enableWeekdays = nudgeWeekdaysEnabled,
        enableWeekends = nudgeWeekendsEnabled
    )
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val PICKER_MODE = stringPreferencesKey("picker_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val NUDGES_ENABLED = booleanPreferencesKey("nudges_enabled")
        val NUDGE_START_MINUTES = intPreferencesKey("nudge_start_minutes")
        val NUDGE_END_MINUTES = intPreferencesKey("nudge_end_minutes")
        val NUDGE_DAILY_COUNT = intPreferencesKey("nudge_daily_count")
        val NUDGE_MIN_SPACING = intPreferencesKey("nudge_min_spacing")
        val NUDGE_WEEKDAYS = booleanPreferencesKey("nudge_weekdays")
        val NUDGE_WEEKENDS = booleanPreferencesKey("nudge_weekends")
        val SCHEDULED_NUDGES_SUMMARY = stringPreferencesKey("scheduled_nudges_summary")
        val LAST_SCHEDULED_NUDGE_DATE = stringPreferencesKey("last_scheduled_nudge_date")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_URI = stringPreferencesKey("auto_backup_uri")
        val AUTO_BACKUP_DISPLAY_NAME = stringPreferencesKey("auto_backup_display_name")
        val AUTO_BACKUP_HOUR = intPreferencesKey("auto_backup_hour")
        val AUTO_BACKUP_MINUTE = intPreferencesKey("auto_backup_minute")
        val LAST_AUTO_BACKUP_AT = longPreferencesKey("last_auto_backup_at")
        val LAST_AUTO_BACKUP_ERROR = stringPreferencesKey("last_auto_backup_error")
        val PREFERRED_HEALTH_SOURCE = stringPreferencesKey("preferred_health_source")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
    }

    val settingsFlow: Flow<UserSettings> = context.valenceDataStore.data.map { prefs ->
        val modeName = prefs[Keys.PICKER_MODE] ?: PickerMode.UNIFIED_GRID.name
        val mode = runCatching { PickerMode.valueOf(modeName) }.getOrDefault(PickerMode.UNIFIED_GRID)
        UserSettings(
            pickerMode = mode,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            nudgesEnabled = prefs[Keys.NUDGES_ENABLED] ?: false,
            nudgeStartMinutes = prefs[Keys.NUDGE_START_MINUTES] ?: (9 * 60),
            nudgeEndMinutes = prefs[Keys.NUDGE_END_MINUTES] ?: (21 * 60),
            nudgeDailyCount = prefs[Keys.NUDGE_DAILY_COUNT] ?: 3,
            nudgeMinSpacingMinutes = prefs[Keys.NUDGE_MIN_SPACING] ?: 120,
            nudgeWeekdaysEnabled = prefs[Keys.NUDGE_WEEKDAYS] ?: true,
            nudgeWeekendsEnabled = prefs[Keys.NUDGE_WEEKENDS] ?: true,
            scheduledNudgesSummary = prefs[Keys.SCHEDULED_NUDGES_SUMMARY] ?: "",
            lastScheduledNudgeDate = prefs[Keys.LAST_SCHEDULED_NUDGE_DATE],
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            autoBackupUri = prefs[Keys.AUTO_BACKUP_URI],
            autoBackupDisplayName = prefs[Keys.AUTO_BACKUP_DISPLAY_NAME],
            autoBackupHour = (prefs[Keys.AUTO_BACKUP_HOUR] ?: 10).coerceIn(0, 23),
            autoBackupMinute = (prefs[Keys.AUTO_BACKUP_MINUTE] ?: 0).coerceIn(0, 59),
            lastAutoBackupAt = prefs[Keys.LAST_AUTO_BACKUP_AT],
            lastAutoBackupError = prefs[Keys.LAST_AUTO_BACKUP_ERROR],
            preferredHealthSource = prefs[Keys.PREFERRED_HEALTH_SOURCE],
            geminiModel = GeminiModelOption.fromModelId(prefs[Keys.GEMINI_MODEL])
                ?: GeminiModelOption.FLASH_LITE_3_5
        )
    }

    suspend fun getSnapshot(): UserSettings = settingsFlow.first()

    suspend fun setPickerMode(mode: PickerMode) {
        context.valenceDataStore.edit { it[Keys.PICKER_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.valenceDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setGeminiModel(model: GeminiModelOption) {
        context.valenceDataStore.edit { it[Keys.GEMINI_MODEL] = model.modelId }
    }

    suspend fun updateNudgeSettings(transform: (UserSettings) -> UserSettings) {
        val current = getSnapshot()
        val updated = transform(current)
        context.valenceDataStore.edit { prefs ->
            prefs[Keys.NUDGES_ENABLED] = updated.nudgesEnabled
            prefs[Keys.NUDGE_START_MINUTES] = updated.nudgeStartMinutes
            prefs[Keys.NUDGE_END_MINUTES] = updated.nudgeEndMinutes
            prefs[Keys.NUDGE_DAILY_COUNT] = updated.nudgeDailyCount
            prefs[Keys.NUDGE_MIN_SPACING] = updated.nudgeMinSpacingMinutes
            prefs[Keys.NUDGE_WEEKDAYS] = updated.nudgeWeekdaysEnabled
            prefs[Keys.NUDGE_WEEKENDS] = updated.nudgeWeekendsEnabled
        }
    }

    suspend fun setScheduledNudgesSummary(summary: String) {
        context.valenceDataStore.edit { it[Keys.SCHEDULED_NUDGES_SUMMARY] = summary }
    }

    suspend fun setLastScheduledNudgeDate(dateIso: String?) {
        context.valenceDataStore.edit { prefs ->
            if (dateIso == null) {
                prefs.remove(Keys.LAST_SCHEDULED_NUDGE_DATE)
            } else {
                prefs[Keys.LAST_SCHEDULED_NUDGE_DATE] = dateIso
            }
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.valenceDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun setAutoBackupTarget(uri: String, displayName: String, enable: Boolean = true) {
        context.valenceDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_URI] = uri
            prefs[Keys.AUTO_BACKUP_DISPLAY_NAME] = displayName
            if (enable) {
                prefs[Keys.AUTO_BACKUP_ENABLED] = true
            }
            prefs.remove(Keys.LAST_AUTO_BACKUP_ERROR)
        }
    }

    suspend fun clearAutoBackupTarget() {
        context.valenceDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = false
            prefs.remove(Keys.AUTO_BACKUP_URI)
            prefs.remove(Keys.AUTO_BACKUP_DISPLAY_NAME)
            prefs.remove(Keys.LAST_AUTO_BACKUP_ERROR)
        }
    }

    suspend fun setAutoBackupTime(hour: Int, minute: Int) {
        context.valenceDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.AUTO_BACKUP_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun recordAutoBackupSuccess(timestampMillis: Long) {
        context.valenceDataStore.edit { prefs ->
            prefs[Keys.LAST_AUTO_BACKUP_AT] = timestampMillis
            prefs.remove(Keys.LAST_AUTO_BACKUP_ERROR)
        }
    }

    suspend fun recordAutoBackupError(message: String) {
        context.valenceDataStore.edit { prefs ->
            prefs[Keys.LAST_AUTO_BACKUP_ERROR] = message
        }
    }

    suspend fun setPreferredHealthSource(packageName: String?) {
        val trimmed = packageName?.trim().orEmpty()
        context.valenceDataStore.edit { prefs ->
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.PREFERRED_HEALTH_SOURCE)
            } else {
                prefs[Keys.PREFERRED_HEALTH_SOURCE] = trimmed
            }
        }
    }
}
