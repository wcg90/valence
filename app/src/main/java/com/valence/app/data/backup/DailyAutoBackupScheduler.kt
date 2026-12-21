package com.valence.app.data.backup

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.valence.app.data.preferences.SettingsRepository
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class DailyAutoBackupScheduler(
    context: Context,
    private val settingsRepository: SettingsRepository,
    private val safBackupManager: SafBackupManager
) {
    private val appContext = context.applicationContext

    fun scheduleNext(
        hour: Int,
        minute: Int,
        forceNextDay: Boolean = false,
        now: ZonedDateTime = ZonedDateTime.now()
    ) {
        val delayMillis = DailyAutoBackupPolicy.computeInitialDelayMillis(
            now = now,
            hour = hour,
            minute = minute,
            forceNextDay = forceNextDay
        )

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<DailyAutoBackupWorker>()
            .setConstraints(constraints)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(appContext).enqueueUniqueWork(
            DailyAutoBackupPolicy.WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel() {
        WorkManager.getInstance(appContext).cancelUniqueWork(DailyAutoBackupPolicy.WORK_NAME)
    }

    suspend fun syncSchedule(forceNextDay: Boolean = false) {
        val settings = settingsRepository.getSnapshot()
        val uri = settings.autoBackupUri
        if (!settings.autoBackupEnabled || uri.isNullOrBlank()) {
            cancel()
            return
        }

        if (!safBackupManager.hasPersistedWritePermission(uri)) {
            settingsRepository.recordAutoBackupError(DailyAutoBackupPolicy.ACCESS_EXPIRED_ERROR)
            cancel()
            return
        }

        scheduleNext(
            hour = settings.autoBackupHour,
            minute = settings.autoBackupMinute,
            forceNextDay = forceNextDay
        )
    }
}
