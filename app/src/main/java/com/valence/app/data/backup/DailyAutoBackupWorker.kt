package com.valence.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.valence.app.ValenceApplication

class DailyAutoBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as ValenceApplication).container
        val settingsRepository = container.settingsRepository
        val safBackupManager = container.safBackupManager
        val scheduler = container.dailyAutoBackupScheduler

        val settings = settingsRepository.getSnapshot()
        val uriString = settings.autoBackupUri
        if (!settings.autoBackupEnabled || uriString.isNullOrBlank()) {
            return Result.success()
        }

        val decision = if (!safBackupManager.hasPersistedWritePermission(uriString)) {
            DailyAutoBackupPolicy.onFailure(
                throwable = SecurityException("Persisted write permission missing for $uriString"),
                runAttemptCount = runAttemptCount
            )
        } else {
            // Best-effort backfill before writing backup JSON so newly synced Health Connect metrics are included.
            runCatching {
                container.checkInRepository.backfillMissingHealthContext(daysBack = 3, force = true)
            }
            safBackupManager.exportToUri(Uri.parse(uriString)).fold(
                onSuccess = { DailyAutoBackupPolicy.onSuccess() },
                onFailure = { error -> DailyAutoBackupPolicy.onFailure(error, runAttemptCount) }
            )
        }

        if (decision.recordSuccessTimestamp) {
            settingsRepository.recordAutoBackupSuccess(System.currentTimeMillis())
        } else if (decision.errorToRecord != null) {
            settingsRepository.recordAutoBackupError(decision.errorToRecord)
        }

        if (decision.shouldScheduleTomorrow) {
            scheduler.scheduleNext(
                hour = settings.autoBackupHour,
                minute = settings.autoBackupMinute,
                forceNextDay = true
            )
        }

        return when (decision.outcome) {
            BackupWorkerOutcome.SUCCESS -> Result.success()
            BackupWorkerOutcome.RETRY -> Result.retry()
            BackupWorkerOutcome.FAILURE -> Result.failure()
        }
    }
}
