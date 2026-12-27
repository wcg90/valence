package com.valence.app.data.health

import android.content.Context
import android.content.pm.PackageManager
import android.health.connect.HealthConnectException
import android.health.connect.LocalTimeRangeFilter
import android.health.connect.ReadRecordsRequestUsingFilters
import android.health.connect.datatypes.AlcoholConsumptionRecord
import android.os.Build
import android.os.OutcomeReceiver
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.valence.app.domain.model.HealthContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.reflect.KClass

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
    val stepsGranted: Boolean = false,
    val alcoholSupported: Boolean = Build.VERSION.SDK_INT >= HealthConnectManager.MIN_ALCOHOL_API,
    val alcoholGranted: Boolean = false
) {
    val allGranted: Boolean
        get() = sleepGranted &&
            hrvGranted &&
            restingHrGranted &&
            stepsGranted &&
            (!alcoholSupported || alcoholGranted)

    val anyGranted: Boolean
        get() = sleepGranted ||
            hrvGranted ||
            restingHrGranted ||
            stepsGranted ||
            (alcoholSupported && alcoholGranted)
}

class HealthConnectManager(
    private val context: Context,
    private val preferredBiometricSourceProvider: suspend () -> String? = { null }
) {

    companion object {
        const val MIN_ALCOHOL_API = 37
        const val READ_ALCOHOL_PERMISSION = "android.permission.health.READ_ALCOHOL_CONSUMPTION"

        val SLEEP_PERMISSION: String =
            HealthPermission.getReadPermission(SleepSessionRecord::class)
        val HRV_PERMISSION: String =
            HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class)
        val RESTING_HR_PERMISSION: String =
            HealthPermission.getReadPermission(RestingHeartRateRecord::class)
        val STEPS_PERMISSION: String =
            HealthPermission.getReadPermission(StepsRecord::class)

        fun requiredPermissions(): Set<String> = buildSet {
            add(SLEEP_PERMISSION)
            add(HRV_PERMISSION)
            add(RESTING_HR_PERMISSION)
            add(STEPS_PERMISSION)
            if (Build.VERSION.SDK_INT >= MIN_ALCOHOL_API) {
                add(READ_ALCOHOL_PERMISSION)
            }
        }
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

    private fun isAlcoholPermissionGranted(grantedSet: Set<String>): Boolean {
        if (Build.VERSION.SDK_INT < MIN_ALCOHOL_API) return false
        return READ_ALCOHOL_PERMISSION in grantedSet ||
            ContextCompat.checkSelfPermission(
                context,
                READ_ALCOHOL_PERMISSION
            ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun getStatus(): HealthConnectStatus {
        val availability = getAvailability()
        val alcoholSupported = Build.VERSION.SDK_INT >= MIN_ALCOHOL_API
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return HealthConnectStatus(
                availability = availability,
                alcoholSupported = alcoholSupported
            )
        }
        val client = getClientOrNull()
            ?: return HealthConnectStatus(
                availability = HealthConnectAvailability.UNAVAILABLE,
                alcoholSupported = alcoholSupported
            )
        val granted = runCatching {
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())

        return HealthConnectStatus(
            availability = availability,
            grantedPermissions = granted,
            sleepGranted = SLEEP_PERMISSION in granted,
            hrvGranted = HRV_PERMISSION in granted,
            restingHrGranted = RESTING_HR_PERMISSION in granted,
            stepsGranted = STEPS_PERMISSION in granted,
            alcoholSupported = alcoholSupported,
            alcoholGranted = isAlcoholPermissionGranted(granted)
        )
    }

    suspend fun captureSnapshot(checkInInstant: Instant = Instant.now()): HealthContext {
        val client = getClientOrNull() ?: return HealthContext()
        val granted = runCatching {
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())

        val alcoholGranted = isAlcoholPermissionGranted(granted)
        if (granted.isEmpty() && !alcoholGranted) return HealthContext()

        val biometricSourcePriority = HealthConnectSourcePolicy.buildBiometricSourcePriority(
            runCatching { preferredBiometricSourceProvider() }.getOrNull()
        )

        val sleepMinutes = if (SLEEP_PERMISSION in granted) {
            readLatestSleepMinutes(client, checkInInstant, biometricSourcePriority)
        } else null

        val hrvMs = if (HRV_PERMISSION in granted) {
            readLatestHrvMs(client, checkInInstant, biometricSourcePriority)
        } else null

        val restingHr = if (RESTING_HR_PERMISSION in granted) {
            readLatestRestingHrBpm(client, checkInInstant, biometricSourcePriority)
        } else null

        val stepsToday = if (STEPS_PERMISSION in granted) {
            readStepsToday(client, checkInInstant)
        } else null

        val (drinksToday, drinksYesterday) = if (
            Build.VERSION.SDK_INT >= MIN_ALCOHOL_API && alcoholGranted
        ) {
            readDrinksTodayAndYesterday(checkInInstant)
        } else {
            null to null
        }

        return HealthContext(
            sleepDurationMinutes = sleepMinutes,
            hrvRmssdMs = hrvMs,
            restingHrBpm = restingHr,
            stepsToday = stepsToday,
            drinksToday = drinksToday,
            drinksYesterday = drinksYesterday
        )
    }

    private suspend fun <T : Record> readRecordsPaginated(
        client: HealthConnectClient,
        recordType: KClass<T>,
        timeRangeFilter: TimeRangeFilter,
        maxPages: Int = 10
    ): List<T> {
        val allRecords = ArrayList<T>()
        var pageToken: String? = null
        var pages = 0
        while (pages < maxPages) {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = recordType,
                    timeRangeFilter = timeRangeFilter,
                    pageSize = 500,
                    pageToken = pageToken
                )
            )
            allRecords.addAll(response.records)
            pages += 1
            val next = response.pageToken
            if (next.isNullOrEmpty() || next == pageToken) break
            pageToken = next
        }
        return allRecords
    }

    private suspend fun readLatestSleepMinutes(
        client: HealthConnectClient,
        checkInInstant: Instant,
        biometricSourcePriority: List<String>
    ): Int? = runCatching {
        val start = checkInInstant.minus(24, ChronoUnit.HOURS)
        val filter = TimeRangeFilter.between(start, checkInInstant)
        val records = readRecordsPaginated(
            client = client,
            recordType = SleepSessionRecord::class,
            timeRangeFilter = filter
        )
        val samples = records.map { record ->
            SleepSessionSample(
                startTime = record.startTime,
                endTime = record.endTime,
                sourcePackage = record.metadata.dataOrigin.packageName
            )
        }
        val winningPackage = HealthConnectSourcePolicy.selectSleepSourcePackage(
            sessions = samples,
            windowStart = start,
            windowEnd = checkInInstant,
            preferredPackages = biometricSourcePriority
        ) ?: return@runCatching null

        val aggregatedMinutes = if (winningPackage.isNotBlank()) {
            runCatching {
                val aggregate = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL),
                        timeRangeFilter = filter,
                        dataOriginFilter = setOf(DataOrigin(winningPackage))
                    )
                )
                aggregate[SleepSessionRecord.SLEEP_DURATION_TOTAL]
                    ?.toMinutes()
                    ?.toInt()
                    ?.takeIf { it > 0 }
            }.getOrNull()
        } else {
            null
        }

        aggregatedMinutes ?: HealthConnectSourcePolicy.calculateSleepMinutesFromPreferredSource(
            sessions = samples,
            windowStart = start,
            windowEnd = checkInInstant,
            preferredPackages = biometricSourcePriority
        )
    }.getOrNull()

    private suspend fun readLatestHrvMs(
        client: HealthConnectClient,
        checkInInstant: Instant,
        biometricSourcePriority: List<String>
    ): Double? = runCatching {
        val start = checkInInstant.minus(24, ChronoUnit.HOURS)
        val records = readRecordsPaginated(
            client = client,
            recordType = HeartRateVariabilityRmssdRecord::class,
            timeRangeFilter = TimeRangeFilter.between(start, checkInInstant)
        )
        val samples = records.map { record ->
            TimestampedMetricSample(
                value = record.heartRateVariabilityMillis,
                time = record.time,
                sourcePackage = record.metadata.dataOrigin.packageName
            )
        }
        HealthConnectSourcePolicy.selectLatestFromPreferredSource(
            samples = samples,
            preferredPackages = biometricSourcePriority
        )
    }.getOrNull()

    private suspend fun readLatestRestingHrBpm(
        client: HealthConnectClient,
        checkInInstant: Instant,
        biometricSourcePriority: List<String>
    ): Int? = runCatching {
        val start = checkInInstant.minus(24, ChronoUnit.HOURS)
        val records = readRecordsPaginated(
            client = client,
            recordType = RestingHeartRateRecord::class,
            timeRangeFilter = TimeRangeFilter.between(start, checkInInstant)
        )
        val samples = records.map { record ->
            TimestampedMetricSample(
                value = record.beatsPerMinute.toInt(),
                time = record.time,
                sourcePackage = record.metadata.dataOrigin.packageName
            )
        }
        HealthConnectSourcePolicy.selectLatestFromPreferredSource(
            samples = samples,
            preferredPackages = biometricSourcePriority
        )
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

    @RequiresApi(MIN_ALCOHOL_API)
    private suspend fun readDrinksTodayAndYesterday(
        checkInInstant: Instant
    ): Pair<Int?, Int?> = runCatching {
        val platformManager = context.getSystemService(android.health.connect.HealthConnectManager::class.java)
            ?: return@runCatching (null to null)

        val zone = ZoneId.systemDefault()
        val today = checkInInstant.atZone(zone).toLocalDate()
        val yesterday = today.minusDays(1)
        val timeFilter = LocalTimeRangeFilter.Builder()
            .setStartTime(yesterday.atStartOfDay())
            .setEndTime(today.plusDays(1).atStartOfDay())
            .build()

        val executor = Dispatchers.IO.asExecutor()
        val records = ArrayList<AlcoholConsumptionRecord>()
        var pageToken: Long? = null
        var pages = 0
        while (pages < 20) {
            val reqBuilder = ReadRecordsRequestUsingFilters.Builder(AlcoholConsumptionRecord::class.java)
                .setTimeRangeFilter(timeFilter)
                .setPageSize(500)
            if (pageToken == null) {
                reqBuilder.setAscending(true)
            } else {
                reqBuilder.setPageToken(pageToken)
            }
            val response = awaitPlatformOutcome { receiver ->
                platformManager.readRecords(reqBuilder.build(), executor, receiver)
            }
            records.addAll(response.records)
            pages += 1
            val next = response.nextPageToken
            if (next <= 0L || next == pageToken) break
            pageToken = next
        }

        val entries = records.mapNotNull { record ->
            val recordDate = resolveAlcoholRecordDate(record, zone) ?: return@mapNotNull null
            AlcoholEntry(
                date = recordDate,
                sourcePackage = runCatching { record.metadata.dataOrigin.packageName }.getOrDefault(""),
                lastModifiedTime = runCatching { record.metadata.lastModifiedTime }.getOrNull()
            )
        }
        HealthConnectSourcePolicy.countDrinksTodayAndYesterday(
            entries = entries,
            today = today,
            preferredPackages = HealthConnectSourcePolicy.DEFAULT_ALCOHOL_SOURCE_PRIORITY
        )
    }.getOrDefault(null to null)

    @RequiresApi(MIN_ALCOHOL_API)
    private fun resolveAlcoholRecordDate(
        record: AlcoholConsumptionRecord,
        zone: ZoneId
    ): LocalDate? {
        if (record.temporalType == AlcoholConsumptionRecord.RECORD_TEMPORAL_TYPE_LOCAL_DATE) {
            return runCatching { record.date }.getOrNull()
        }
        return runCatching { record.date }.getOrNull()
            ?: runCatching { record.startTime.atZone(zone).toLocalDate() }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun <T> awaitPlatformOutcome(
        block: (OutcomeReceiver<T, HealthConnectException>) -> Unit
    ): T = suspendCancellableCoroutine { continuation ->
        val receiver = object : OutcomeReceiver<T, HealthConnectException> {
            override fun onResult(result: T) {
                if (continuation.isActive) continuation.resume(result)
            }

            override fun onError(error: HealthConnectException) {
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }
        block(receiver)
    }
}
