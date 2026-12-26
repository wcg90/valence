package com.valence.app

import com.valence.app.domain.analytics.AnalyticsCalculator
import com.valence.app.domain.analytics.DailyAveragePoint
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.HealthContext
import com.valence.app.domain.model.Quadrant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class AnalyticsExpandedTest {

    private fun entry(
        id: String,
        date: String,
        emotion: String,
        quadrant: Quadrant,
        p: Int,
        e: Int,
        hc: HealthContext = HealthContext()
    ): CheckIn = CheckIn(
        id = id,
        timestampUtc = "${date}T15:00:00Z",
        timezoneOffset = "+00:00",
        logicalDate = date,
        epochMillis = LocalDate.parse(date).toEpochDay() * 86_400_000L,
        emotionName = emotion,
        quadrant = quadrant,
        energyScore = e,
        pleasantnessScore = p,
        healthContext = hc
    )

    @Test
    fun rollingAveragesHandlesConsecutiveDaysAndGaps() {
        val daily = listOf(
            DailyAveragePoint(LocalDate.of(2026, 12, 1), avgEnergy = 2f, avgPleasantness = 2f, count = 1),
            DailyAveragePoint(LocalDate.of(2026, 12, 3), avgEnergy = 4f, avgPleasantness = 4f, count = 1),
            DailyAveragePoint(LocalDate.of(2026, 12, 10), avgEnergy = 6f, avgPleasantness = 6f, count = 1)
        )
        val rolling = AnalyticsCalculator.computeRollingAverages(daily, windowDays = 7)
        assertEquals(3, rolling.size)
        // Dec 1 only sees Dec 1
        assertEquals(2f, rolling[0].avgPleasantness, 0.01f)
        assertEquals(1, rolling[0].dayCount)
        // Dec 3 sees Dec 1 + Dec 3
        assertEquals(3f, rolling[1].avgPleasantness, 0.01f)
        assertEquals(2, rolling[1].dayCount)
        // Dec 10 window starts Dec 4, so excludes Dec 1 and Dec 3
        assertEquals(6f, rolling[2].avgPleasantness, 0.01f)
        assertEquals(1, rolling[2].dayCount)
    }

    @Test
    fun topEmotionsSortsByCountThenNameAndRespectsLimit() {
        val checkIns = listOf(
            entry("1", "2026-12-10", "Calm", Quadrant.LOW_PLEASANT, 5, 2),
            entry("2", "2026-12-11", "Calm", Quadrant.LOW_PLEASANT, 5, 2),
            entry("3", "2026-12-12", "Anxious", Quadrant.HIGH_UNPLEASANT, 2, 5),
            entry("4", "2026-12-13", "Happy", Quadrant.HIGH_PLEASANT, 6, 5)
        )
        val top2 = AnalyticsCalculator.computeTopEmotions(checkIns, limit = 2)
        assertEquals(2, top2.size)
        assertEquals("Calm", top2[0].emotionName)
        assertEquals(2, top2[0].count)
        assertEquals(50f, top2[0].percentage, 0.1f)
        // Tie broken alphabetically: Anxious before Happy
        assertEquals("Anxious", top2[1].emotionName)
    }

    @Test
    fun dayOfWeekStatsOrdersSundayFirstAndComputesWeekdayWeekendSummary() {
        // 2026-12-13 is Sunday, 2026-12-14 is Monday, 2026-12-19 is Saturday
        val checkIns = listOf(
            entry("1", "2026-12-13", "Peaceful", Quadrant.LOW_PLEASANT, 6, 1),
            entry("2", "2026-12-14", "Stressed", Quadrant.HIGH_UNPLEASANT, 3, 6),
            entry("3", "2026-12-19", "Happy", Quadrant.HIGH_PLEASANT, 6, 5)
        )
        val dow = AnalyticsCalculator.computeDayOfWeekStats(checkIns)
        assertEquals(7, dow.size)
        assertEquals(DayOfWeek.SUNDAY, dow[0].dayOfWeek)
        assertEquals(1, dow[0].count)
        assertEquals(6f, dow[0].avgPleasantness, 0.01f)
        assertEquals(DayOfWeek.MONDAY, dow[1].dayOfWeek)
        assertEquals(3f, dow[1].avgPleasantness, 0.01f)
        assertEquals(DayOfWeek.SATURDAY, dow[6].dayOfWeek)
        assertEquals(1, dow[6].count)

        val summary = AnalyticsCalculator.computeWeekdayWeekendSummary(checkIns)
        assertEquals(1, summary.weekdayCount)
        assertEquals(3f, summary.weekdayAvgP, 0.01f)
        assertEquals(6f, summary.weekdayAvgE, 0.01f)
        assertEquals(2, summary.weekendCount)
        assertEquals(6f, summary.weekendAvgP, 0.01f)
        assertEquals(3f, summary.weekendAvgE, 0.01f)
    }

    @Test
    fun healthMoodCorrelationsAppliesHybridThresholdsAndMinSamples() {
        val checkIns = listOf(
            entry(
                "1", "2026-12-10", "Tired", Quadrant.LOW_UNPLEASANT, 2, 2,
                HealthContext(sleepDurationMinutes = 360, drinksToday = 2, drinksYesterday = 1, stepsToday = 3000, hrvRmssdMs = 30.0, restingHrBpm = 66)
            ),
            entry(
                "2", "2026-12-11", "Content", Quadrant.LOW_PLEASANT, 5, 3,
                HealthContext(sleepDurationMinutes = 450, drinksToday = 0, drinksYesterday = 0, stepsToday = 8000, hrvRmssdMs = 50.0, restingHrBpm = 58)
            ),
            entry(
                "3", "2026-12-12", "Happy", Quadrant.HIGH_PLEASANT, 6, 5,
                HealthContext(sleepDurationMinutes = 480, drinksToday = 0, drinksYesterday = 0, stepsToday = 10000, hrvRmssdMs = 70.0, restingHrBpm = 54)
            )
        )

        val results = AnalyticsCalculator.computeHealthMoodCorrelations(checkIns, minSamples = 3)
        assertEquals(6, results.size)

        val sleep = results.first { it.metricTitle == "Sleep" }
        assertEquals("< 7h", sleep.lowBucket.label)
        assertEquals(1, sleep.lowBucket.count)
        assertEquals(2f, sleep.lowBucket.avgPleasantness, 0.01f)
        assertEquals("7h+", sleep.highBucket.label)
        assertEquals(2, sleep.highBucket.count)
        assertEquals(5.5f, sleep.highBucket.avgPleasantness, 0.01f)

        val alcToday = results.first { it.metricTitle == "Alcohol (Today)" }
        assertEquals(2, alcToday.lowBucket.count)
        assertEquals(1, alcToday.highBucket.count)

        val alcPrev = results.first { it.metricTitle == "Alcohol (Prev Day)" }
        assertEquals(2, alcPrev.lowBucket.count)
        assertEquals(1, alcPrev.highBucket.count)

        val steps = results.first { it.metricTitle == "Steps" }
        assertEquals(1, steps.lowBucket.count)
        assertEquals(2, steps.highBucket.count)

        // HRV median of [30, 50, 70] = 50
        val hrv = results.first { it.metricTitle == "HRV (RMSSD)" }
        assertEquals("< 50 ms", hrv.lowBucket.label)
        assertEquals("≥ 50 ms", hrv.highBucket.label)
        assertEquals(1, hrv.lowBucket.count)
        assertEquals(2, hrv.highBucket.count)

        // RHR median of [54, 58, 66] = 58
        val rhr = results.first { it.metricTitle == "Resting HR" }
        assertEquals("< 58 bpm", rhr.lowBucket.label)
        assertEquals("≥ 58 bpm", rhr.highBucket.label)
        assertEquals(1, rhr.lowBucket.count)
        assertEquals(2, rhr.highBucket.count)

        // Below minSamples guard
        val omitted = AnalyticsCalculator.computeHealthMoodCorrelations(checkIns.take(2), minSamples = 3)
        assertTrue(omitted.isEmpty())
    }

    @Test
    fun healthMoodCorrelationsHandlesIdenticalMedianValuesGracefully() {
        val checkIns = listOf(
            entry("1", "2026-12-10", "Calm", Quadrant.LOW_PLEASANT, 5, 2, HealthContext(hrvRmssdMs = 50.0)),
            entry("2", "2026-12-11", "Calm", Quadrant.LOW_PLEASANT, 4, 2, HealthContext(hrvRmssdMs = 50.0)),
            entry("3", "2026-12-12", "Calm", Quadrant.LOW_PLEASANT, 6, 2, HealthContext(hrvRmssdMs = 50.0))
        )
        val results = AnalyticsCalculator.computeHealthMoodCorrelations(checkIns, minSamples = 3)
        val hrv = results.firstOrNull { it.metricTitle == "HRV (RMSSD)" }
        assertEquals(0, hrv?.lowBucket?.count)
        assertEquals(3, hrv?.highBucket?.count)
        assertNull(results.firstOrNull { it.metricTitle == "Sleep" })
    }
}
