package com.valence.app.domain.nudge

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.max
import kotlin.random.Random

data class NudgeConfig(
    val enabled: Boolean = false,
    val windowStartMinutes: Int = 9 * 60,   // 09:00
    val windowEndMinutes: Int = 21 * 60,    // 21:00
    val dailyCount: Int = 3,
    val minSpacingMinutes: Int = 120,
    val enableWeekdays: Boolean = true,
    val enableWeekends: Boolean = true
)

object NudgeSchedulePlanner {

    fun planForDate(
        date: LocalDate,
        config: NudgeConfig,
        nowLocalTime: LocalTime? = null,
        random: Random = Random.Default
    ): List<LocalTime> {
        if (!config.enabled) return emptyList()

        val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
        if (isWeekend && !config.enableWeekends) return emptyList()
        if (!isWeekend && !config.enableWeekdays) return emptyList()

        val startMin = config.windowStartMinutes.coerceIn(0, 23 * 60 + 58)
        val endMin = config.windowEndMinutes.coerceIn(startMin + 1, 23 * 60 + 59)
        val minSpacing = config.minSpacingMinutes.coerceAtLeast(1)
        val requestedCount = config.dailyCount.coerceIn(1, 6)

        val windowLength = endMin - startMin
        val maxFeasible = if (windowLength < minSpacing) {
            1
        } else {
            (windowLength / minSpacing) + 1
        }
        val count = requestedCount.coerceAtMost(maxFeasible)

        val times = if (count == 1) {
            val offset = if (windowLength <= 0) 0 else random.nextInt(windowLength + 1)
            listOf(LocalTime.ofSecondOfDay(((startMin + offset) * 60).toLong()))
        } else {
            val totalReservedSpacing = (count - 1) * minSpacing
            val slack = max(0, windowLength - totalReservedSpacing)
            val rawSamples = List(count) {
                if (slack == 0) 0 else random.nextInt(slack + 1)
            }.sorted()

            rawSamples.mapIndexed { index, sample ->
                val minuteOfDay = (startMin + sample + index * minSpacing).coerceIn(startMin, endMin)
                LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
            }
        }

        return if (nowLocalTime == null) {
            times
        } else {
            times.filter { it.isAfter(nowLocalTime) }
        }
    }
}
