package com.valence.app.domain.analytics

import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.Quadrant
import com.valence.app.domain.model.TagCategory
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

enum class DateRangeOption(val label: String, val days: Long?) {
    DAYS_7("7D", 7),
    DAYS_30("30D", 30),
    DAYS_90("90D", 90),
    ALL("All", null)
}

enum class TimeOfDayBucket(val label: String, val rangeDescription: String) {
    MORNING("Morning", "5:00 AM – 11:59 AM"),
    AFTERNOON("Afternoon", "12:00 PM – 5:59 PM"),
    EVENING("Evening", "6:00 PM – 4:59 AM")
}

data class QuadrantSlice(
    val quadrant: Quadrant,
    val count: Int,
    val percentage: Float
)

data class QuadrantBreakdown(
    val totalCount: Int,
    val slices: List<QuadrantSlice>
)

data class DailyAveragePoint(
    val date: LocalDate,
    val avgEnergy: Float,
    val avgPleasantness: Float,
    val count: Int
)

data class CalendarDaySummary(
    val date: LocalDate,
    val dominantQuadrant: Quadrant,
    val quadrantCounts: Map<Quadrant, Int>,
    val checkIns: List<CheckIn>
)

data class TimeOfDayStats(
    val bucket: TimeOfDayBucket,
    val count: Int,
    val avgPleasantness: Float,
    val avgEnergy: Float,
    val dominantQuadrant: Quadrant?
)

data class TagCorrelation(
    val tag: String,
    val category: TagCategory,
    val count: Int,
    val avgPleasantness: Float,
    val avgEnergy: Float,
    val dominantQuadrant: Quadrant
)

object AnalyticsCalculator {

    fun filterByDateRange(
        checkIns: List<CheckIn>,
        range: DateRangeOption,
        today: LocalDate = LocalDate.now()
    ): List<CheckIn> {
        val days = range.days ?: return checkIns
        val cutoff = today.minusDays(days - 1)
        return checkIns.filter { checkIn ->
            val date = runCatching { LocalDate.parse(checkIn.logicalDate) }.getOrNull()
            date != null && !date.isBefore(cutoff) && !date.isAfter(today)
        }
    }

    fun computeQuadrantBreakdown(checkIns: List<CheckIn>): QuadrantBreakdown {
        val total = checkIns.size
        val counts = checkIns.groupingBy { it.quadrant }.eachCount()
        val ordered = listOf(
            Quadrant.HIGH_UNPLEASANT,
            Quadrant.HIGH_PLEASANT,
            Quadrant.LOW_UNPLEASANT,
            Quadrant.LOW_PLEASANT
        )
        val slices = ordered.map { quadrant ->
            val count = counts[quadrant] ?: 0
            val pct = if (total == 0) 0f else (count.toFloat() / total.toFloat()) * 100f
            QuadrantSlice(quadrant = quadrant, count = count, percentage = pct)
        }
        return QuadrantBreakdown(totalCount = total, slices = slices)
    }

    fun computeDailyAverages(checkIns: List<CheckIn>): List<DailyAveragePoint> {
        return checkIns
            .groupBy { runCatching { LocalDate.parse(it.logicalDate) }.getOrNull() }
            .filterKeys { it != null }
            .mapKeys { it.key!! }
            .entries
            .sortedBy { it.key }
            .map { (date, items) ->
                DailyAveragePoint(
                    date = date,
                    avgEnergy = items.map { it.energyScore }.average().toFloat(),
                    avgPleasantness = items.map { it.pleasantnessScore }.average().toFloat(),
                    count = items.size
                )
            }
    }

    fun computeCalendarMonth(
        checkIns: List<CheckIn>,
        month: YearMonth
    ): Map<LocalDate, CalendarDaySummary> {
        return checkIns
            .mapNotNull { item ->
                val date = runCatching { LocalDate.parse(item.logicalDate) }.getOrNull()
                if (date != null && YearMonth.from(date) == month) date to item else null
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (date, items) ->
                val sorted = items.sortedByDescending { it.epochMillis }
                val counts = sorted.groupingBy { it.quadrant }.eachCount()
                val dominant = counts.entries
                    .maxWithOrNull(
                        compareBy<Map.Entry<Quadrant, Int>> { it.value }
                            .thenBy { entry ->
                                sorted.firstOrNull { it.quadrant == entry.key }?.epochMillis ?: 0L
                            }
                    )?.key ?: sorted.first().quadrant
                CalendarDaySummary(
                    date = date,
                    dominantQuadrant = dominant,
                    quadrantCounts = counts,
                    checkIns = sorted
                )
            }
    }

    fun computeTimeOfDayStats(checkIns: List<CheckIn>): List<TimeOfDayStats> {
        val grouped = checkIns.groupBy { checkIn ->
            val localHour = resolveLocalHour(checkIn)
            when (localHour) {
                in 5..11 -> TimeOfDayBucket.MORNING
                in 12..17 -> TimeOfDayBucket.AFTERNOON
                else -> TimeOfDayBucket.EVENING
            }
        }
        return TimeOfDayBucket.entries.map { bucket ->
            val items = grouped[bucket].orEmpty()
            if (items.isEmpty()) {
                TimeOfDayStats(
                    bucket = bucket,
                    count = 0,
                    avgPleasantness = 0f,
                    avgEnergy = 0f,
                    dominantQuadrant = null
                )
            } else {
                val dominant = items.groupingBy { it.quadrant }.eachCount()
                    .maxByOrNull { it.value }?.key
                TimeOfDayStats(
                    bucket = bucket,
                    count = items.size,
                    avgPleasantness = items.map { it.pleasantnessScore }.average().toFloat(),
                    avgEnergy = items.map { it.energyScore }.average().toFloat(),
                    dominantQuadrant = dominant
                )
            }
        }
    }

    fun computeTagCorrelations(checkIns: List<CheckIn>, limit: Int = 12): List<TagCorrelation> {
        val accumulator = mutableMapOf<Pair<TagCategory, String>, MutableList<CheckIn>>()
        for (checkIn in checkIns) {
            for (tag in checkIn.tagsWho) {
                accumulator.getOrPut(TagCategory.WHO to tag) { mutableListOf() }.add(checkIn)
            }
            for (tag in checkIn.tagsWhere) {
                accumulator.getOrPut(TagCategory.WHERE to tag) { mutableListOf() }.add(checkIn)
            }
            for (tag in checkIn.tagsActivity) {
                accumulator.getOrPut(TagCategory.ACTIVITY to tag) { mutableListOf() }.add(checkIn)
            }
        }
        return accumulator.entries
            .map { (key, items) ->
                val dominant = items.groupingBy { it.quadrant }.eachCount()
                    .maxByOrNull { it.value }?.key ?: items.first().quadrant
                TagCorrelation(
                    tag = key.second,
                    category = key.first,
                    count = items.size,
                    avgPleasantness = items.map { it.pleasantnessScore }.average().toFloat(),
                    avgEnergy = items.map { it.energyScore }.average().toFloat(),
                    dominantQuadrant = dominant
                )
            }
            .sortedWith(compareByDescending<TagCorrelation> { it.count }.thenBy { it.tag })
            .take(limit)
    }

    private fun resolveLocalHour(checkIn: CheckIn): Int {
        return runCatching {
            val instant = Instant.parse(checkIn.timestampUtc)
            val offset = ZoneOffset.of(checkIn.timezoneOffset)
            instant.atOffset(offset).hour
        }.getOrElse {
            java.time.Instant.ofEpochMilli(checkIn.epochMillis)
                .atZone(java.time.ZoneId.systemDefault())
                .hour
        }
    }
}
