package com.valence.app.data.health

import com.valence.app.domain.model.HealthContext

object HealthContextBackfillPolicy {
    const val DEFAULT_BACKFILL_DAYS = 3
    const val MIN_BACKFILL_INTERVAL_MILLIS = 60 * 60_000L

    fun shouldRunThrottled(
        lastRunEpochMillis: Long,
        nowEpochMillis: Long,
        force: Boolean,
        minIntervalMillis: Long = MIN_BACKFILL_INTERVAL_MILLIS
    ): Boolean {
        if (force) return true
        if (lastRunEpochMillis <= 0L) return true
        return (nowEpochMillis - lastRunEpochMillis) >= minIntervalMillis
    }

    fun isMissingGrantedMetric(
        existing: HealthContext,
        status: HealthConnectStatus
    ): Boolean {
        if (status.availability != HealthConnectAvailability.AVAILABLE) return false
        return (status.sleepGranted && existing.sleepDurationMinutes == null) ||
            (status.hrvGranted && existing.hrvRmssdMs == null) ||
            (status.restingHrGranted && existing.restingHrBpm == null) ||
            (status.stepsGranted && existing.stepsToday == null) ||
            (status.alcoholSupported && status.alcoholGranted &&
                (existing.drinksToday == null || existing.drinksYesterday == null))
    }

    fun mergeForBackfill(
        existing: HealthContext,
        fresh: HealthContext
    ): HealthContext {
        val mergedDrinksToday = when {
            existing.drinksToday == null -> fresh.drinksToday
            fresh.drinksToday != null && fresh.drinksToday > existing.drinksToday -> fresh.drinksToday
            else -> existing.drinksToday
        }
        val mergedDrinksYesterday = when {
            existing.drinksYesterday == null -> fresh.drinksYesterday
            fresh.drinksYesterday != null && fresh.drinksYesterday > existing.drinksYesterday ->
                fresh.drinksYesterday
            else -> existing.drinksYesterday
        }
        return HealthContext(
            sleepDurationMinutes = existing.sleepDurationMinutes ?: fresh.sleepDurationMinutes,
            hrvRmssdMs = existing.hrvRmssdMs ?: fresh.hrvRmssdMs,
            restingHrBpm = existing.restingHrBpm ?: fresh.restingHrBpm,
            stepsToday = existing.stepsToday ?: fresh.stepsToday,
            drinksToday = mergedDrinksToday,
            drinksYesterday = mergedDrinksYesterday
        )
    }
}
