package com.valence.app.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.valence.app.domain.model.HealthContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class HealthConnectAvailability {
    AVAILABLE,
    PROVIDER_UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthConnectStatus(
    val availability: HealthConnectAvailability,
    val grantedPermissions: Set<String> = emptySet(),
    val sleepGranted: Boolean = false,
    val hrvGranted: Boolean = false,
    val restingHrGranted: Boolean = false,
    val stepsGranted: Boolean = false
) {
    val allGranted: Boolean
        get() = sleepGranted && hrvGranted && restingHrGranted && stepsGranted
    val anyGranted: Boolean
        get() = sleepGranted || hrvGranted || restingHrGranted || stepsGranted
}

class HealthConnectManager(private val context: Context) {

    companion object {
        val SLEEP_PERMISSION: String =
            HealthPermission.getReadPermission(SleepSessionRecord::class)
        val HRV_PERMISSION: String =
            HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class)
        val RESTING_HR_PERMISSION: String =
            HealthPermission.getReadPermission(RestingHeartRateRecord::class)
        val STEPS_PERMISSION: String =
            HealthPermission.getReadPermission(StepsRecord::class)

        val requiredPermissions: Set<String> = setOf(
            SLEEP_PERMISSION,
            HRV_PERMISSION,
            RESTING_HR_PERMISSION,
            STEPS_PERMISSION
        )
    }

    fun getAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    private fun getClientOrNull(): HealthConnectClient? {
        return if (getAvailability() == HealthConnectAvailability.AVAILABLE) {
            runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
        } else {
            null
        }
    }

    suspend fun getStatus(): HealthConnectStatus {
        val availability = getAvailability()
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return HealthConnectStatus(availability = availability)
        }
        val client = getClientOrNull() ?: return HealthConnectStatus(availability = HealthConnectAvailability.UNAVAILABLE)
        val granted = runCatching {
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())

        return HealthConnectStatus(
            availability = availability,
            grantedPermissions = granted,
            sleepGranted = SLEEP_PERMISSION in granted,
            hrvGranted = HRV_PERMISSION in granted,
            restingHrGranted = RESTING_HR_PERMISSION in granted,
            stepsGranted = STEPS_PERMISSION in granted
        )
    }

    suspend fun captureSnapshot(checkInInstant: Instant = Instant.now()): HealthContext {
        val client = getClientOrNull() ?: return HealthContext()
        val granted = runCatching {
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())

        if (granted.isEmpty()) return HealthContext()

        val sleepMinutes = if (SLEEP_PERMISSION in granted) {
            readLatestSleepMinutes(client, checkInInstant)
        } else null

        val hrvMs = if (HRV_PERMISSION in granted) {
            readLatestHrvMs(client, checkInInstant)
        } else null

        val restingHr = if (RESTING_HR_PERMISSION in granted) {
            readLatestRestingHrBpm(client, checkInInstant)
        } else null

        val stepsToday = if (STEPS_PERMISSION in granted) {
            readStepsToday(client, checkInInstant)
        } else null

        return HealthContext(
            sleepDurationMinutes = sleepMinutes,
            hrvRmssdMs = hrvMs,
            restingHrBpm = restingHr,
            stepsToday = stepsToday
        )
    }

    private suspend fun readLatestSleepMinutes(
        client: HealthConnectClient,
        checkInInstant: Instant
    ): Int? = runCatching {
        val start = checkInInstant.minus(24, ChronoUnit.HOURS)
        val response = client.readRecords(
            ReadRecordsRequest(
                recordType = SleepSessionRecord::class,
                timeRangeFilter = TimeRangeFilter.between(start, checkInInstant)
            )
        )
        val latest = response.records
            .filter { !it.endTime.isAfter(checkInInstant) }
            .maxByOrNull { it.endTime }
            ?: return@runCatching null
        Duration.between(latest.startTime, latest.endTime).toMinutes().toInt().takeIf { it > 0 }
    }.getOrNull()

    private suspend fun readLatestHrvMs(
        client: HealthConnectClient,
        checkInInstant: Instant
    ): Double? = runCatching {
        val start = checkInInstant.minus(24, ChronoUnit.HOURS)
        val response = client.readRecords(
            ReadRecordsRequest(
                recordType = HeartRateVariabilityRmssdRecord::class,
                timeRangeFilter = TimeRangeFilter.between(start, checkInInstant)
            )
        )
        val latest = response.records.maxByOrNull { it.time } ?: return@runCatching null
        latest.heartRateVariabilityMillis
    }.getOrNull()

    private suspend fun readLatestRestingHrBpm(
        client: HealthConnectClient,
        checkInInstant: Instant
    ): Int? = runCatching {
        val start = checkInInstant.minus(24, ChronoUnit.HOURS)
        val response = client.readRecords(
            ReadRecordsRequest(
                recordType = RestingHeartRateRecord::class,
                timeRangeFilter = TimeRangeFilter.between(start, checkInInstant)
            )
        )
        val latest = response.records.maxByOrNull { it.time } ?: return@runCatching null
        latest.beatsPerMinute.toInt()
    }.getOrNull()

    private suspend fun readStepsToday(
        client: HealthConnectClient,
        checkInInstant: Instant
    ): Int? = runCatching {
        val zone = ZoneId.systemDefault()
        val startOfDay = checkInInstant.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
        if (!checkInInstant.isAfter(startOfDay)) return@runCatching 0
        val aggregate = client.aggregate(
            AggregateRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(startOfDay, checkInInstant)
            )
        )
        aggregate[StepsRecord.COUNT_TOTAL]?.toInt()
    }.getOrNull()
}
