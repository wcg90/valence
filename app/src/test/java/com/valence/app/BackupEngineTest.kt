package com.valence.app

import com.valence.app.data.backup.BackupWorkerOutcome
import com.valence.app.data.backup.DailyAutoBackupPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

class BackupEngineTest {

    @Test
    fun computeInitialDelaySchedulesTodayWhenTargetTimeIsAhead() {
        val now = ZonedDateTime.of(2026, 12, 20, 8, 30, 0, 0, ZoneId.of("UTC"))
        val delayMillis = DailyAutoBackupPolicy.computeInitialDelayMillis(
            now = now,
            hour = 10,
            minute = 0,
            forceNextDay = false
        )
        assertEquals(Duration.ofMinutes(90).toMillis(), delayMillis)
    }

    @Test
    fun computeInitialDelaySchedulesTomorrowWhenPassedOrForced() {
        val now = ZonedDateTime.of(2026, 12, 20, 11, 0, 0, 0, ZoneId.of("UTC"))
        val passedDelay = DailyAutoBackupPolicy.computeInitialDelayMillis(
            now = now,
            hour = 10,
            minute = 0,
            forceNextDay = false
        )
        assertEquals(Duration.ofHours(23).toMillis(), passedDelay)

        val morningNow = ZonedDateTime.of(2026, 12, 20, 8, 0, 0, 0, ZoneId.of("UTC"))
        val forcedDelay = DailyAutoBackupPolicy.computeInitialDelayMillis(
            now = morningNow,
            hour = 10,
            minute = 0,
            forceNextDay = true
        )
        assertEquals(Duration.ofHours(26).toMillis(), forcedDelay)
    }

    @Test
    fun onSuccessSchedulesTomorrowAndRecordsTimestamp() {
        val decision = DailyAutoBackupPolicy.onSuccess()
        assertEquals(BackupWorkerOutcome.SUCCESS, decision.outcome)
        assertTrue(decision.shouldScheduleTomorrow)
        assertTrue(decision.recordSuccessTimestamp)
        assertTrue(decision.clearError)
        assertNull(decision.errorToRecord)
    }

    @Test
    fun onFailureStopsSchedulingOnDirectOrWrappedSecurityException() {
        val direct = DailyAutoBackupPolicy.onFailure(SecurityException("Revoked"), runAttemptCount = 0)
        assertEquals(BackupWorkerOutcome.FAILURE, direct.outcome)
        assertFalse(direct.shouldScheduleTomorrow)
        assertFalse(direct.recordSuccessTimestamp)
        assertEquals(DailyAutoBackupPolicy.ACCESS_EXPIRED_ERROR, direct.errorToRecord)

        val wrapped = DailyAutoBackupPolicy.onFailure(
            IOException("Write failed", SecurityException("Expired")),
            runAttemptCount = 0
        )
        assertEquals(BackupWorkerOutcome.FAILURE, wrapped.outcome)
        assertFalse(wrapped.shouldScheduleTomorrow)
        assertEquals(DailyAutoBackupPolicy.ACCESS_EXPIRED_ERROR, wrapped.errorToRecord)
    }

    @Test
    fun onFailureRetriesTransientErrorsUntilMaxAttempts() {
        val retry = DailyAutoBackupPolicy.onFailure(IOException("Drive offline"), runAttemptCount = 1)
        assertEquals(BackupWorkerOutcome.RETRY, retry.outcome)
        assertFalse(retry.shouldScheduleTomorrow)
        assertNull(retry.errorToRecord)

        val exhausted = DailyAutoBackupPolicy.onFailure(
            IOException("Drive offline"),
            runAttemptCount = DailyAutoBackupPolicy.MAX_RETRY_ATTEMPTS
        )
        assertEquals(BackupWorkerOutcome.FAILURE, exhausted.outcome)
        assertTrue(exhausted.shouldScheduleTomorrow)
        assertEquals("Auto-backup failed: Drive offline", exhausted.errorToRecord)
    }
}
