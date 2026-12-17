package com.valence.app

import com.valence.app.domain.nudge.NudgeConfig
import com.valence.app.domain.nudge.NudgeSchedulePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random

class NudgeSchedulePlannerTest {

    @Test
    fun plannedTimesRespectCountWindowAndMinimumSpacing() {
        val config = NudgeConfig(
            enabled = true,
            windowStartMinutes = 9 * 60,
            windowEndMinutes = 21 * 60,
            dailyCount = 3,
            minSpacingMinutes = 120,
            enableWeekdays = true,
            enableWeekends = true
        )
        val weekday = LocalDate.of(2026, 12, 17) // Thursday

        repeat(50) { seed ->
            val times = NudgeSchedulePlanner.planForDate(
                date = weekday,
                config = config,
                nowLocalTime = null,
                random = Random(seed)
            )
            assertEquals(3, times.size)
            for (time in times) {
                assertTrue(!time.isBefore(LocalTime.of(9, 0)))
                assertTrue(!time.isAfter(LocalTime.of(21, 0)))
            }
            for (i in 1 until times.size) {
                val gap = Duration.between(times[i - 1], times[i]).toMinutes()
                assertTrue("Gap $gap < 120", gap >= 120)
            }
        }
    }

    @Test
    fun respectsWeekdayAndWeekendToggles() {
        val saturday = LocalDate.of(2026, 12, 19)
        val thursday = LocalDate.of(2026, 12, 17)

        val weekdaysOnly = NudgeConfig(enabled = true, enableWeekdays = true, enableWeekends = false)
        assertTrue(NudgeSchedulePlanner.planForDate(saturday, weekdaysOnly, random = Random(1)).isEmpty())
        assertEquals(3, NudgeSchedulePlanner.planForDate(thursday, weekdaysOnly, random = Random(1)).size)

        val weekendsOnly = NudgeConfig(enabled = true, enableWeekdays = false, enableWeekends = true)
        assertTrue(NudgeSchedulePlanner.planForDate(thursday, weekendsOnly, random = Random(1)).isEmpty())
        assertEquals(3, NudgeSchedulePlanner.planForDate(saturday, weekendsOnly, random = Random(1)).size)
    }

    @Test
    fun clampsCountWhenWindowTooTightForMinSpacing() {
        // 180-minute window with 120m spacing can hold at most 2 nudges
        val tight = NudgeConfig(
            enabled = true,
            windowStartMinutes = 10 * 60,
            windowEndMinutes = 13 * 60,
            dailyCount = 6,
            minSpacingMinutes = 120
        )
        val times = NudgeSchedulePlanner.planForDate(LocalDate.of(2026, 12, 17), tight, random = Random(42))
        assertEquals(2, times.size)
        assertTrue(Duration.between(times[0], times[1]).toMinutes() >= 120)
    }
}
