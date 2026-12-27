package com.valence.app.data.health

import java.time.Duration
import java.time.Instant
import java.time.LocalDate

data class AlcoholEntry(
    val date: LocalDate,
    val sourcePackage: String,
    val lastModifiedTime: Instant? = null
)

data class TimestampedMetricSample<T>(
    val value: T,
    val time: Instant,
    val sourcePackage: String
)

data class SleepSessionSample(
    val startTime: Instant,
    val endTime: Instant,
    val sourcePackage: String
)

object HealthConnectSourcePolicy {
    const val DRINK_TRACKER_PACKAGE = "com.wcg90.drinktracker"
    const val LEGACY_DRINK_TRACKER_PACKAGE = "com.drinktracker.app"
    const val FITBIT_PACKAGE = "com.fitbit.FitbitMobile"
    const val AUTO_SOURCE_PREFERENCE = "auto"

    val DEFAULT_ALCOHOL_SOURCE_PRIORITY: List<String> = listOf(DRINK_TRACKER_PACKAGE)
    val DEFAULT_BIOMETRIC_SOURCE_PRIORITY: List<String> = listOf(FITBIT_PACKAGE)

    fun buildBiometricSourcePriority(preferredPackage: String?): List<String> {
        val trimmed = preferredPackage?.trim().orEmpty()
        if (trimmed.isEmpty()) return DEFAULT_BIOMETRIC_SOURCE_PRIORITY
        if (trimmed.equals(AUTO_SOURCE_PREFERENCE, ignoreCase = true)) return emptyList()
        return (listOf(trimmed) + DEFAULT_BIOMETRIC_SOURCE_PRIORITY).distinct()
    }

    fun countDrinksForDate(
        entries: List<AlcoholEntry>,
        targetDate: LocalDate,
        preferredPackages: List<String> = DEFAULT_ALCOHOL_SOURCE_PRIORITY
    ): Int {
        val forDate = entries.filter { it.date == targetDate }
        if (forDate.isEmpty()) return 0

        val byPackage = forDate.groupBy { it.sourcePackage.trim() }
        val winningPackage = selectAlcoholSourcePackage(byPackage, preferredPackages)
        return byPackage[winningPackage]?.size ?: 0
    }

    fun countDrinksTodayAndYesterday(
        entries: List<AlcoholEntry>,
        today: LocalDate,
        preferredPackages: List<String> = DEFAULT_ALCOHOL_SOURCE_PRIORITY
    ): Pair<Int, Int> {
        return countDrinksForDate(entries, today, preferredPackages) to
            countDrinksForDate(entries, today.minusDays(1), preferredPackages)
    }

    fun <T> selectLatestFromPreferredSource(
        samples: List<TimestampedMetricSample<T>>,
        preferredPackages: List<String> = DEFAULT_BIOMETRIC_SOURCE_PRIORITY
    ): T? {
        if (samples.isEmpty()) return null

        val byPackage = samples.groupBy { it.sourcePackage.trim() }
        val preferredMatch = preferredPackages
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && byPackage.containsKey(it) }

        val winningPackage = preferredMatch ?: run {
            val candidates = byPackage.keys.filter { it.isNotEmpty() }.ifEmpty { byPackage.keys }
            candidates.sortedWith(
                compareByDescending<String> { pkg ->
                    byPackage[pkg].orEmpty().maxOfOrNull { it.time } ?: Instant.MIN
                }.thenBy { it }
            ).first()
        }

        return byPackage[winningPackage]?.maxByOrNull { it.time }?.value
    }

    fun selectSleepSourcePackage(
        sessions: List<SleepSessionSample>,
        windowStart: Instant,
        windowEnd: Instant,
        preferredPackages: List<String> = DEFAULT_BIOMETRIC_SOURCE_PRIORITY
    ): String? {
        val valid = sessions.filter {
            !it.endTime.isAfter(windowEnd) &&
                it.endTime.isAfter(it.startTime) &&
                it.endTime.isAfter(windowStart)
        }
        if (valid.isEmpty()) return null

        val byPackage = valid.groupBy { it.sourcePackage.trim() }
        val preferredMatch = preferredPackages
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && byPackage.containsKey(it) }

        return preferredMatch ?: run {
            val candidates = byPackage.keys.filter { it.isNotEmpty() }.ifEmpty { byPackage.keys }
            candidates.sortedWith(
                compareByDescending<String> { pkg ->
                    byPackage[pkg].orEmpty().maxOfOrNull { it.endTime } ?: Instant.MIN
                }.thenByDescending { pkg ->
                    mergedDurationMinutes(byPackage[pkg].orEmpty(), windowStart, windowEnd)
                }.thenBy { it }
            ).first()
        }
    }

    fun calculateSleepMinutesFromPreferredSource(
        sessions: List<SleepSessionSample>,
        windowStart: Instant,
        windowEnd: Instant,
        preferredPackages: List<String> = DEFAULT_BIOMETRIC_SOURCE_PRIORITY
    ): Int? {
        val winningPackage = selectSleepSourcePackage(
            sessions = sessions,
            windowStart = windowStart,
            windowEnd = windowEnd,
            preferredPackages = preferredPackages
        ) ?: return null

        val validForSource = sessions.filter {
            it.sourcePackage.trim() == winningPackage &&
                !it.endTime.isAfter(windowEnd) &&
                it.endTime.isAfter(it.startTime) &&
                it.endTime.isAfter(windowStart)
        }
        return mergedDurationMinutes(validForSource, windowStart, windowEnd).takeIf { it > 0 }
    }

    internal fun mergedDurationMinutes(
        sessions: List<SleepSessionSample>,
        windowStart: Instant,
        windowEnd: Instant
    ): Int {
        if (sessions.isEmpty()) return 0

        val clamped = sessions.mapNotNull { session ->
            val start = if (session.startTime.isBefore(windowStart)) windowStart else session.startTime
            val end = if (session.endTime.isAfter(windowEnd)) windowEnd else session.endTime
            if (end.isAfter(start)) start to end else null
        }.sortedBy { it.first }

        if (clamped.isEmpty()) return 0

        var currentStart = clamped[0].first
        var currentEnd = clamped[0].second
        var totalMillis = 0L

        for (i in 1 until clamped.size) {
            val (nextStart, nextEnd) = clamped[i]
            if (!nextStart.isAfter(currentEnd)) {
                if (nextEnd.isAfter(currentEnd)) {
                    currentEnd = nextEnd
                }
            } else {
                totalMillis += Duration.between(currentStart, currentEnd).toMillis()
                currentStart = nextStart
                currentEnd = nextEnd
            }
        }
        totalMillis += Duration.between(currentStart, currentEnd).toMillis()

        return (totalMillis / 60_000L).toInt()
    }

    private fun selectAlcoholSourcePackage(
        byPackage: Map<String, List<AlcoholEntry>>,
        preferredPackages: List<String>
    ): String {
        val preferredMatch = preferredPackages
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && byPackage.containsKey(it) }
        if (preferredMatch != null) return preferredMatch

        val candidates = byPackage.keys.filter { it.isNotEmpty() }.ifEmpty { byPackage.keys }
        return candidates.sortedWith(
            compareByDescending<String> { pkg ->
                byPackage[pkg].orEmpty().maxOfOrNull { it.lastModifiedTime ?: Instant.MIN } ?: Instant.MIN
            }.thenBy { it }
        ).first()
    }
}
