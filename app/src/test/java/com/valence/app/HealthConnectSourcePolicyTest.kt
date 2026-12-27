package com.valence.app

import com.valence.app.data.health.AlcoholEntry
import com.valence.app.data.health.HealthConnectSourcePolicy
import com.valence.app.data.health.SleepSessionSample
import com.valence.app.data.health.TimestampedMetricSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class HealthConnectSourcePolicyTest {

    @Test
    fun alcoholDeduplicatesLegacyAndRenamedDrinkTrackerPackages() {
        val today = LocalDate.of(2026, 12, 26)
        val yesterday = LocalDate.of(2026, 12, 25)
        val entries = listOf(
            AlcoholEntry(yesterday, HealthConnectSourcePolicy.LEGACY_DRINK_TRACKER_PACKAGE, Instant.parse("2026-12-25T20:00:00Z")),
            AlcoholEntry(yesterday, HealthConnectSourcePolicy.LEGACY_DRINK_TRACKER_PACKAGE, Instant.parse("2026-12-25T21:00:00Z")),
            AlcoholEntry(yesterday, HealthConnectSourcePolicy.DRINK_TRACKER_PACKAGE, Instant.parse("2026-12-26T02:00:00Z")),
            AlcoholEntry(yesterday, HealthConnectSourcePolicy.DRINK_TRACKER_PACKAGE, Instant.parse("2026-12-26T02:01:00Z"))
        )

        val (drinksToday, drinksYesterday) = HealthConnectSourcePolicy.countDrinksTodayAndYesterday(
            entries = entries,
            today = today
        )
        assertEquals(0, drinksToday)
        assertEquals(2, drinksYesterday)
    }

    @Test
    fun alcoholPrefersCurrentDrinkTrackerEvenWithFewerRecords() {
        val date = LocalDate.of(2026, 12, 25)
        val entries = listOf(
            AlcoholEntry(date, HealthConnectSourcePolicy.LEGACY_DRINK_TRACKER_PACKAGE),
            AlcoholEntry(date, HealthConnectSourcePolicy.LEGACY_DRINK_TRACKER_PACKAGE),
            AlcoholEntry(date, HealthConnectSourcePolicy.LEGACY_DRINK_TRACKER_PACKAGE),
            AlcoholEntry(date, HealthConnectSourcePolicy.DRINK_TRACKER_PACKAGE)
        )

        assertEquals(1, HealthConnectSourcePolicy.countDrinksForDate(entries, date))
    }

    @Test
    fun alcoholFallsBackToLegacyOrSingleMostRecentSourcePerDate() {
        val today = LocalDate.of(2026, 12, 26)
        val yesterday = LocalDate.of(2026, 12, 25)

        val entries = listOf(
            // Yesterday only has legacy Drink Tracker (pre-migration date)
            AlcoholEntry(yesterday, HealthConnectSourcePolicy.LEGACY_DRINK_TRACKER_PACKAGE),
            AlcoholEntry(yesterday, HealthConnectSourcePolicy.LEGACY_DRINK_TRACKER_PACKAGE),
            // Today has two non-preferred apps; pick the one with the latest lastModifiedTime
            AlcoholEntry(today, "com.app.older", Instant.parse("2026-12-26T18:00:00Z")),
            AlcoholEntry(today, "com.app.older", Instant.parse("2026-12-26T18:30:00Z")),
            AlcoholEntry(today, "com.app.newer", Instant.parse("2026-12-26T21:00:00Z"))
        )

        val (drinksToday, drinksYesterday) = HealthConnectSourcePolicy.countDrinksTodayAndYesterday(
            entries = entries,
            today = today
        )
        assertEquals(1, drinksToday)
        assertEquals(2, drinksYesterday)
    }

    @Test
    fun alcoholReturnsZeroWhenEmptyOrUnrelatedDates() {
        val today = LocalDate.of(2026, 12, 26)
        assertEquals(0 to 0, HealthConnectSourcePolicy.countDrinksTodayAndYesterday(emptyList(), today))

        val unrelated = listOf(
            AlcoholEntry(LocalDate.of(2026, 12, 20), HealthConnectSourcePolicy.DRINK_TRACKER_PACKAGE)
        )
        assertEquals(0 to 0, HealthConnectSourcePolicy.countDrinksTodayAndYesterday(unrelated, today))
    }

    @Test
    fun alcoholTieBreaksAlphabeticallyWhenNoPreferredSourceOrModifiedTime() {
        val date = LocalDate.of(2026, 12, 26)
        val entries = listOf(
            AlcoholEntry(date, "com.zeta.drinks", null),
            AlcoholEntry(date, "com.zeta.drinks", null),
            AlcoholEntry(date, "com.alpha.drinks", null)
        )
        assertEquals(1, HealthConnectSourcePolicy.countDrinksForDate(entries, date))
    }

    @Test
    fun biometricSelectionPrefersFitbitEvenWhenCompetitorIsNewer() {
        val samples = listOf(
            TimestampedMetricSample(
                value = 54.0,
                time = Instant.parse("2026-12-26T06:00:00Z"),
                sourcePackage = HealthConnectSourcePolicy.FITBIT_PACKAGE
            ),
            TimestampedMetricSample(
                value = 62.5,
                time = Instant.parse("2026-12-26T07:00:00Z"),
                sourcePackage = HealthConnectSourcePolicy.FITBIT_PACKAGE
            ),
            TimestampedMetricSample(
                value = 88.0,
                time = Instant.parse("2026-12-26T09:00:00Z"),
                sourcePackage = "com.ouraring.oura"
            )
        )

        assertEquals(62.5, HealthConnectSourcePolicy.selectLatestFromPreferredSource(samples)!!, 0.001)
        assertEquals(
            88.0,
            HealthConnectSourcePolicy.selectLatestFromPreferredSource(
                samples = samples,
                preferredPackages = HealthConnectSourcePolicy.buildBiometricSourcePriority("com.ouraring.oura")
            )!!,
            0.001
        )
        assertEquals(
            88.0,
            HealthConnectSourcePolicy.selectLatestFromPreferredSource(
                samples = samples,
                preferredPackages = HealthConnectSourcePolicy.buildBiometricSourcePriority(
                    HealthConnectSourcePolicy.AUTO_SOURCE_PREFERENCE
                )
            )!!,
            0.001
        )
    }

    @Test
    fun biometricSelectionFallsBackToFitbitThenLatestSingleSource() {
        val noCustom = listOf(
            TimestampedMetricSample(52, Instant.parse("2026-12-26T06:00:00Z"), HealthConnectSourcePolicy.FITBIT_PACKAGE),
            TimestampedMetricSample(59, Instant.parse("2026-12-26T08:00:00Z"), "com.other.tracker")
        )
        val priority = HealthConnectSourcePolicy.buildBiometricSourcePriority("com.missing.app")
        assertEquals(52, HealthConnectSourcePolicy.selectLatestFromPreferredSource(noCustom, priority))

        val noFitbit = listOf(
            TimestampedMetricSample(50, Instant.parse("2026-12-26T05:00:00Z"), "com.tracker.a"),
            TimestampedMetricSample(57, Instant.parse("2026-12-26T09:00:00Z"), "com.tracker.b")
        )
        assertEquals(57, HealthConnectSourcePolicy.selectLatestFromPreferredSource(noFitbit))
        assertNull(HealthConnectSourcePolicy.selectLatestFromPreferredSource<Int>(emptyList()))
    }

    @Test
    fun sleepSelectionPrefersSingleSourceAndMergesOnlyWithinThatSource() {
        val windowStart = Instant.parse("2026-12-25T12:00:00Z")
        val windowEnd = Instant.parse("2026-12-26T12:00:00Z")

        val sessions = listOf(
            // Fitbit: 7h overnight (00:00-07:00) + overlapping 2h segment (06:00-08:00) + 30m nap (10:00-10:30) = 8h30m (510m)
            SleepSessionSample(
                startTime = Instant.parse("2026-12-26T00:00:00Z"),
                endTime = Instant.parse("2026-12-26T07:00:00Z"),
                sourcePackage = HealthConnectSourcePolicy.FITBIT_PACKAGE
            ),
            SleepSessionSample(
                startTime = Instant.parse("2026-12-26T06:00:00Z"),
                endTime = Instant.parse("2026-12-26T08:00:00Z"),
                sourcePackage = HealthConnectSourcePolicy.FITBIT_PACKAGE
            ),
            SleepSessionSample(
                startTime = Instant.parse("2026-12-26T10:00:00Z"),
                endTime = Instant.parse("2026-12-26T10:30:00Z"),
                sourcePackage = HealthConnectSourcePolicy.FITBIT_PACKAGE
            ),
            // Competing app: 6h session (05:00-11:00), newer endTime but should NOT be summed or chosen over Fitbit
            SleepSessionSample(
                startTime = Instant.parse("2026-12-26T05:00:00Z"),
                endTime = Instant.parse("2026-12-26T11:00:00Z"),
                sourcePackage = "com.sec.android.app.shealth"
            ),
            // Future session ending after windowEnd should be ignored
            SleepSessionSample(
                startTime = Instant.parse("2026-12-26T11:00:00Z"),
                endTime = Instant.parse("2026-12-26T14:00:00Z"),
                sourcePackage = HealthConnectSourcePolicy.FITBIT_PACKAGE
            )
        )

        assertEquals(
            HealthConnectSourcePolicy.FITBIT_PACKAGE,
            HealthConnectSourcePolicy.selectSleepSourcePackage(sessions, windowStart, windowEnd)
        )
        assertEquals(
            510,
            HealthConnectSourcePolicy.calculateSleepMinutesFromPreferredSource(sessions, windowStart, windowEnd)
        )

        // With custom preferred source, select only Samsung Health (6h = 360m)
        val samsungPriority = HealthConnectSourcePolicy.buildBiometricSourcePriority("com.sec.android.app.shealth")
        assertEquals(
            360,
            HealthConnectSourcePolicy.calculateSleepMinutesFromPreferredSource(
                sessions = sessions,
                windowStart = windowStart,
                windowEnd = windowEnd,
                preferredPackages = samsungPriority
            )
        )
    }

    @Test
    fun sleepCalculationClampsToWindowAndIgnoresInvalidSessions() {
        val windowStart = Instant.parse("2026-12-25T12:00:00Z")
        val windowEnd = Instant.parse("2026-12-26T12:00:00Z")

        val sessions = listOf(
            // Starts before windowStart; clamped to 12:00-14:00 = 120m
            SleepSessionSample(
                startTime = Instant.parse("2026-12-25T08:00:00Z"),
                endTime = Instant.parse("2026-12-25T14:00:00Z"),
                sourcePackage = "com.tracker.a"
            ),
            // Zero/inverted duration ignored
            SleepSessionSample(
                startTime = Instant.parse("2026-12-26T05:00:00Z"),
                endTime = Instant.parse("2026-12-26T05:00:00Z"),
                sourcePackage = "com.tracker.a"
            )
        )

        assertEquals(
            120,
            HealthConnectSourcePolicy.calculateSleepMinutesFromPreferredSource(sessions, windowStart, windowEnd)
        )
        assertNull(
            HealthConnectSourcePolicy.calculateSleepMinutesFromPreferredSource(
                sessions = listOf(
                    SleepSessionSample(
                        startTime = Instant.parse("2026-12-26T12:30:00Z"),
                        endTime = Instant.parse("2026-12-26T15:00:00Z"),
                        sourcePackage = "com.tracker.a"
                    )
                ),
                windowStart = windowStart,
                windowEnd = windowEnd
            )
        )
    }
}
