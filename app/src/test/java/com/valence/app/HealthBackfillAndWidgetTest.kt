package com.valence.app

import com.valence.app.data.health.HealthConnectAvailability
import com.valence.app.data.health.HealthConnectStatus
import com.valence.app.data.health.HealthContextBackfillPolicy
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.HealthContext
import com.valence.app.domain.model.Quadrant
import com.valence.app.ui.widget.ValenceQuickLogWidgetState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class HealthBackfillAndWidgetTest {

    @Test
    fun isMissingGrantedMetricRespectsPermissionsAndAlcoholSupport() {
        val statusNoAlcohol = HealthConnectStatus(
            availability = HealthConnectAvailability.AVAILABLE,
            sleepGranted = true,
            hrvGranted = false,
            restingHrGranted = false,
            stepsGranted = true,
            alcoholSupported = false,
            alcoholGranted = false
        )
        val hasAllGranted = HealthContext(sleepDurationMinutes = 420, stepsToday = 3000)
        assertFalse(HealthContextBackfillPolicy.isMissingGrantedMetric(hasAllGranted, statusNoAlcohol))

        val missingSleep = HealthContext(sleepDurationMinutes = null, stepsToday = 3000)
        assertTrue(HealthContextBackfillPolicy.isMissingGrantedMetric(missingSleep, statusNoAlcohol))

        val statusWithAlcohol = statusNoAlcohol.copy(alcoholSupported = true, alcoholGranted = true)
        assertTrue(HealthContextBackfillPolicy.isMissingGrantedMetric(hasAllGranted, statusWithAlcohol))

        val unavailable = statusWithAlcohol.copy(availability = HealthConnectAvailability.UNAVAILABLE)
        assertFalse(HealthContextBackfillPolicy.isMissingGrantedMetric(HealthContext(), unavailable))
    }

    @Test
    fun mergeForBackfillFillsNullsAndAdvancesDrinkCounts() {
        val existing = HealthContext(
            sleepDurationMinutes = 440,
            hrvRmssdMs = null,
            restingHrBpm = 56,
            stepsToday = 2100,
            drinksToday = 1,
            drinksYesterday = 0
        )
        val fresh = HealthContext(
            sleepDurationMinutes = 480, // should NOT overwrite existing non-null sleep
            hrvRmssdMs = 61.2,          // should fill null
            restingHrBpm = null,        // should NOT erase existing
            stepsToday = 2900,          // should NOT overwrite existing
            drinksToday = 3,            // should advance when higher
            drinksYesterday = 0
        )

        val merged = HealthContextBackfillPolicy.mergeForBackfill(existing, fresh)
        assertEquals(440, merged.sleepDurationMinutes)
        assertEquals(61.2, merged.hrvRmssdMs!!, 0.001)
        assertEquals(56, merged.restingHrBpm)
        assertEquals(2100, merged.stepsToday)
        assertEquals(3, merged.drinksToday)
        assertEquals(0, merged.drinksYesterday)
    }

    @Test
    fun mergeForRefreshOverwritesStaleValuesAndPreservesNulls() {
        val existing = HealthContext(
            sleepDurationMinutes = 480,
            hrvRmssdMs = 70.0,
            restingHrBpm = 58,
            stepsToday = 4200,
            drinksToday = 2,
            drinksYesterday = 4
        )
        val fresh = HealthContext(
            sleepDurationMinutes = 450,
            hrvRmssdMs = null, // ungranted/unavailable -> keep existing
            restingHrBpm = 55,
            stepsToday = null, // keep existing
            drinksToday = 0,   // corrected lower value -> must overwrite
            drinksYesterday = 2 // corrected 4 -> 2 -> must overwrite
        )

        val merged = HealthContextBackfillPolicy.mergeForRefresh(existing, fresh)
        assertEquals(450, merged.sleepDurationMinutes)
        assertEquals(70.0, merged.hrvRmssdMs!!, 0.001)
        assertEquals(55, merged.restingHrBpm)
        assertEquals(4200, merged.stepsToday)
        assertEquals(0, merged.drinksToday)
        assertEquals(2, merged.drinksYesterday)
    }

    @Test
    fun planRefreshUpdatesFixesStaleDrinkCountsAcrossCheckInsAndSkipsUnchanged() = runBlocking {
        val status = HealthConnectStatus(
            availability = HealthConnectAvailability.AVAILABLE,
            sleepGranted = true,
            hrvGranted = true,
            restingHrGranted = true,
            stepsGranted = true,
            alcoholSupported = true,
            alcoholGranted = true
        )
        val checkIns = listOf(
            sampleCheckIn("c1", "2026-12-26T14:00:00Z", drinksYesterday = 4, note = "Morning coffee"),
            sampleCheckIn("c2", "2026-12-26T18:00:00Z", drinksYesterday = 4, note = "Afternoon walk"),
            sampleCheckIn("c3", "2026-12-26T22:00:00Z", drinksYesterday = 4, note = "Evening chill"),
            sampleCheckIn("c4", "2026-12-25T20:00:00Z", drinksYesterday = 0, note = "Already clean"),
            sampleCheckIn("c5", "2026-12-24T20:00:00Z", drinksYesterday = 1, note = "Snapshot null")
        )
        val snapshots = mapOf(
            Instant.parse("2026-12-26T14:00:00Z") to HealthContext(drinksToday = 0, drinksYesterday = 2),
            Instant.parse("2026-12-26T18:00:00Z") to HealthContext(drinksToday = 0, drinksYesterday = 2),
            Instant.parse("2026-12-26T22:00:00Z") to HealthContext(drinksToday = 0, drinksYesterday = 2),
            Instant.parse("2026-12-25T20:00:00Z") to HealthContext(drinksToday = 0, drinksYesterday = 0),
            Instant.parse("2026-12-24T20:00:00Z") to null
        )

        val updates = HealthContextBackfillPolicy.planRefreshUpdates(
            checkIns = checkIns,
            status = status,
            fetchSnapshot = { instant -> snapshots[instant] }
        )

        assertEquals(listOf("c1", "c2", "c3"), updates.map { it.checkInId })
        updates.forEach { update ->
            assertEquals(0, update.updatedContext.drinksToday)
            assertEquals(2, update.updatedContext.drinksYesterday)
        }

        // Unavailable Health Connect produces no updates
        val unavailableUpdates = HealthContextBackfillPolicy.planRefreshUpdates(
            checkIns = checkIns,
            status = status.copy(availability = HealthConnectAvailability.UNAVAILABLE),
            fetchSnapshot = { error("Should not fetch when unavailable") }
        )
        assertTrue(unavailableUpdates.isEmpty())
    }

    private fun sampleCheckIn(
        id: String,
        timestampUtc: String,
        drinksYesterday: Int?,
        note: String?
    ): CheckIn {
        val instant = Instant.parse(timestampUtc)
        return CheckIn(
            id = id,
            timestampUtc = timestampUtc,
            timezoneOffset = "-05:00",
            logicalDate = timestampUtc.substring(0, 10),
            epochMillis = instant.toEpochMilli(),
            emotionName = "Calm",
            quadrant = Quadrant.LOW_PLEASANT,
            energyScore = 2,
            pleasantnessScore = 5,
            note = note,
            healthContext = HealthContext(drinksToday = 0, drinksYesterday = drinksYesterday)
        )
    }

    @Test
    fun shouldRunThrottledHonorsIntervalAndForce() {
        val hour = HealthContextBackfillPolicy.MIN_BACKFILL_INTERVAL_MILLIS
        assertTrue(HealthContextBackfillPolicy.shouldRunThrottled(0L, 1_000L, force = false))
        assertFalse(HealthContextBackfillPolicy.shouldRunThrottled(1_000L, 1_000L + hour - 1L, force = false))
        assertTrue(HealthContextBackfillPolicy.shouldRunThrottled(1_000L, 1_000L + hour, force = false))
        assertTrue(HealthContextBackfillPolicy.shouldRunThrottled(1_000L, 1_500L, force = true))
    }

    @Test
    fun widgetStateFormatsRelativeTimesAndRollsOverCount() {
        val now = 10 * 86_400_000L
        assertEquals("No check-ins yet", ValenceQuickLogWidgetState.formatRelativeTime(null, now))
        assertEquals("Just now", ValenceQuickLogWidgetState.formatRelativeTime(now - 30_000L, now))
        assertEquals("15m ago", ValenceQuickLogWidgetState.formatRelativeTime(now - 15 * 60_000L, now))
        assertEquals("3h ago", ValenceQuickLogWidgetState.formatRelativeTime(now - 3 * 3_600_000L, now))
        assertEquals("Yesterday", ValenceQuickLogWidgetState.formatRelativeTime(now - 30 * 3_600_000L, now))
        assertEquals("4d ago", ValenceQuickLogWidgetState.formatRelativeTime(now - 4 * 86_400_000L, now))

        assertEquals(3, ValenceQuickLogWidgetState.resolveTodayCount("2026-12-20", 3, "2026-12-20"))
        assertEquals(0, ValenceQuickLogWidgetState.resolveTodayCount("2026-12-19", 3, "2026-12-20"))
        assertEquals(0, ValenceQuickLogWidgetState.resolveTodayCount(null, null, "2026-12-20"))

        assertEquals("+", ValenceQuickLogWidgetState.formatCompactBadge(0))
        assertEquals("1", ValenceQuickLogWidgetState.formatCompactBadge(1))
        assertEquals("4", ValenceQuickLogWidgetState.formatCompactBadge(4))
    }
}
