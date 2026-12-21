package com.valence.app.data.backup

import java.time.Duration
import java.time.ZonedDateTime

enum class BackupWorkerOutcome {
    SUCCESS,
    RETRY,
    FAILURE
}

data class BackupAttemptDecision(
    val outcome: BackupWorkerOutcome,
    val shouldScheduleTomorrow: Boolean,
    val errorToRecord: String?,
    val clearError: Boolean,
    val recordSuccessTimestamp: Boolean
)

object DailyAutoBackupPolicy {
    const val WORK_NAME = "valence_daily_auto_backup_work"
    const val MAX_RETRY_ATTEMPTS = 3
    const val ACCESS_EXPIRED_ERROR =
        "Backup file access expired. Re-select your Drive file in Settings."

    fun computeInitialDelayMillis(
        now: ZonedDateTime,
        hour: Int,
        minute: Int,
        forceNextDay: Boolean = false
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)

        var target = now.toLocalDate()
            .atTime(safeHour, safeMinute)
            .atZone(now.zone)

        if (forceNextDay || !target.isAfter(now)) {
            target = now.toLocalDate()
                .plusDays(1)
                .atTime(safeHour, safeMinute)
                .atZone(now.zone)
        }

        return Duration.between(now, target).toMillis().coerceAtLeast(1_000L)
    }

    fun onSuccess(): BackupAttemptDecision {
        return BackupAttemptDecision(
            outcome = BackupWorkerOutcome.SUCCESS,
            shouldScheduleTomorrow = true,
            errorToRecord = null,
            clearError = true,
            recordSuccessTimestamp = true
        )
    }

    fun onFailure(throwable: Throwable, runAttemptCount: Int): BackupAttemptDecision {
        if (containsSecurityException(throwable)) {
            return BackupAttemptDecision(
                outcome = BackupWorkerOutcome.FAILURE,
                shouldScheduleTomorrow = false,
                errorToRecord = ACCESS_EXPIRED_ERROR,
                clearError = false,
                recordSuccessTimestamp = false
            )
        }

        if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
            return BackupAttemptDecision(
                outcome = BackupWorkerOutcome.RETRY,
                shouldScheduleTomorrow = false,
                errorToRecord = null,
                clearError = false,
                recordSuccessTimestamp = false
            )
        }

        val reason = throwable.message?.takeIf { it.isNotBlank() } ?: "Unknown error"
        return BackupAttemptDecision(
            outcome = BackupWorkerOutcome.FAILURE,
            shouldScheduleTomorrow = true,
            errorToRecord = "Auto-backup failed: $reason",
            clearError = false,
            recordSuccessTimestamp = false
        )
    }

    private fun containsSecurityException(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        val visited = HashSet<Throwable>()
        while (current != null && visited.add(current)) {
            if (current is SecurityException) return true
            current = current.cause
        }
        return false
    }
}
