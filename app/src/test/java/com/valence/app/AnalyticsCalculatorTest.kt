package com.valence.app

import com.valence.app.domain.analytics.AnalyticsCalculator
import com.valence.app.domain.analytics.TimeOfDayBucket
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.HealthContext
import com.valence.app.domain.model.Quadrant
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class AnalyticsCalculatorTest {

    private fun sampleCheckIns(): List<CheckIn> = listOf(
        CheckIn(
            id = "1",
            timestampUtc = "2026-12-17T14:00:00Z", // 09:00 -05:00 -> Morning
            timezoneOffset = "-05:00",
            logicalDate = "2026-12-17",
            epochMillis = 1_797_516_000_000L,
            emotionName = "Focused",
            quadrant = Quadrant.HIGH_PLEASANT,
            energyScore = 4,
            pleasantnessScore = 4,
            tagsWho = listOf("Alone"),
            tagsWhere = listOf("Home"),
            tagsActivity = listOf("Working"),
            healthContext = HealthContext(sleepDurationMinutes = 430, hrvRmssdMs = 52.0, restingHrBpm = 56, stepsToday = 2400)
        ),
        CheckIn(
            id = "2",
            timestampUtc = "2026-12-17T19:00:00Z", // 14:00 -05:00 -> Afternoon
            timezoneOffset = "-05:00",
            logicalDate = "2026-12-17",
            epochMillis = 1_797_534_000_000L,
            emotionName = "Calm",
            quadrant = Quadrant.LOW_PLEASANT,
            energyScore = 2,
            pleasantnessScore = 5,
            tagsWho = listOf("Friends"),
            tagsWhere = listOf("Home"),
            tagsActivity = listOf("Relaxing")
        ),
        CheckIn(
            id = "3",
            timestampUtc = "2026-12-17T23:30:00Z", // 18:30 -05:00 -> Evening
            timezoneOffset = "-05:00",
            logicalDate = "2026-12-17",
            epochMillis = 1_797_550_200_000L,
            emotionName = "Calm",
            quadrant = Quadrant.LOW_PLEASANT,
            energyScore = 2,
            pleasantnessScore = 5,
            tagsWho = listOf("Alone"),
            tagsWhere = listOf("Home"),
            tagsActivity = listOf("Relaxing")
        )
    )

    @Test
    fun computesBreakdownDailyAveragesCalendarAndCorrelations() {
        val data = sampleCheckIns()

        val breakdown = AnalyticsCalculator.computeQuadrantBreakdown(data)
        assertEquals(3, breakdown.totalCount)
        val lowPleasantSlice = breakdown.slices.first { it.quadrant == Quadrant.LOW_PLEASANT }
        assertEquals(2, lowPleasantSlice.count)
        assertEquals(66.67f, lowPleasantSlice.percentage, 0.1f)

        val daily = AnalyticsCalculator.computeDailyAverages(data)
        assertEquals(1, daily.size)
        assertEquals((4 + 2 + 2) / 3f, daily.first().avgEnergy, 0.01f)
        assertEquals((4 + 5 + 5) / 3f, daily.first().avgPleasantness, 0.01f)

        val calendar = AnalyticsCalculator.computeCalendarMonth(data, YearMonth.of(2026, 12))
        assertEquals(1, calendar.size)
        val day = calendar.values.first()
        assertEquals(Quadrant.LOW_PLEASANT, day.dominantQuadrant)
        assertEquals(2, day.quadrantCounts[Quadrant.LOW_PLEASANT])

        val tod = AnalyticsCalculator.computeTimeOfDayStats(data)
        assertEquals(1, tod.first { it.bucket == TimeOfDayBucket.MORNING }.count)
        assertEquals(1, tod.first { it.bucket == TimeOfDayBucket.AFTERNOON }.count)
        assertEquals(1, tod.first { it.bucket == TimeOfDayBucket.EVENING }.count)

        val tags = AnalyticsCalculator.computeTagCorrelations(data)
        assertEquals("Home", tags.first().tag)
        assertEquals(3, tags.first().count)
    }
}
