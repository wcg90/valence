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
    val backupTreeUri: String? = null,
    val backupFolderName: String? = null,
    val rollingDailyBackupEnabled: Boolean = true,
    val lastBackupUtc: String? = null,
    val lastBackupStatus: String? = null,
    val lastAutoBackupEpochMillis: Long = 0L,
    val backupDirty: Boolean = false
) {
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
        val BACKUP_TREE_URI = stringPreferencesKey("backup_tree_uri")
        val BACKUP_FOLDER_NAME = stringPreferencesKey("backup_folder_name")
        val ROLLING_DAILY_BACKUP = booleanPreferencesKey("rolling_daily_backup")
        val LAST_BACKUP_UTC = stringPreferencesKey("last_backup_utc")
        val LAST_BACKUP_STATUS = stringPreferencesKey("last_backup_status")
        val LAST_AUTO_BACKUP_EPOCH = longPreferencesKey("last_auto_backup_epoch")
        val BACKUP_DIRTY = booleanPreferencesKey("backup_dirty")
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
            backupTreeUri = prefs[Keys.BACKUP_TREE_URI],
            backupFolderName = prefs[Keys.BACKUP_FOLDER_NAME],
            rollingDailyBackupEnabled = prefs[Keys.ROLLING_DAILY_BACKUP] ?: true,
            lastBackupUtc = prefs[Keys.LAST_BACKUP_UTC],
            lastBackupStatus = prefs[Keys.LAST_BACKUP_STATUS],
            lastAutoBackupEpochMillis = prefs[Keys.LAST_AUTO_BACKUP_EPOCH] ?: 0L,
            backupDirty = prefs[Keys.BACKUP_DIRTY] ?: false
        )
    }

    suspend fun getSnapshot(): UserSettings = settingsFlow.first()

    suspend fun setPickerMode(mode: PickerMode) {
        context.valenceDataStore.edit { it[Keys.PICKER_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.valenceDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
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

    suspend fun setBackupFolder(uriString: String?, folderName: String?) {
        context.valenceDataStore.edit { prefs ->
            if (uriString == null) {
                prefs.remove(Keys.BACKUP_TREE_URI)
                prefs.remove(Keys.BACKUP_FOLDER_NAME)
            } else {
                prefs[Keys.BACKUP_TREE_URI] = uriString
                if (folderName != null) {
                    prefs[Keys.BACKUP_FOLDER_NAME] = folderName
                } else {
                    prefs.remove(Keys.BACKUP_FOLDER_NAME)
                }
            }
        }
    }

    suspend fun setRollingDailyBackupEnabled(enabled: Boolean) {
        context.valenceDataStore.edit { it[Keys.ROLLING_DAILY_BACKUP] = enabled }
    }

    suspend fun markBackupDirty() {
        context.valenceDataStore.edit { it[Keys.BACKUP_DIRTY] = true }
    }

    suspend fun recordBackupOutcome(
        timestampUtc: String?,
        statusMessage: String,
        clearDirty: Boolean,
        autoBackupMillis: Long? = null
    ) {
        context.valenceDataStore.edit { prefs ->
            if (timestampUtc != null) {
                prefs[Keys.LAST_BACKUP_UTC] = timestampUtc
            }
            prefs[Keys.LAST_BACKUP_STATUS] = statusMessage
            if (clearDirty) {
                prefs[Keys.BACKUP_DIRTY] = false
            }
            if (autoBackupMillis != null) {
                prefs[Keys.LAST_AUTO_BACKUP_EPOCH] = autoBackupMillis
            }
        }
    }
}
