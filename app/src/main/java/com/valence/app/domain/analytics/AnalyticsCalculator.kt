package com.valence.app.domain.analytics

import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.Quadrant
import com.valence.app.domain.model.TagCategory
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import kotlin.math.roundToInt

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

data class RollingAveragePoint(
    val date: LocalDate,
    val avgEnergy: Float,
    val avgPleasantness: Float,
    val dayCount: Int
)

data class EmotionFrequency(
    val emotionName: String,
    val quadrant: Quadrant,
    val count: Int,
    val percentage: Float
)

data class DayOfWeekStats(
    val dayOfWeek: DayOfWeek,
    val count: Int,
    val avgPleasantness: Float,
    val avgEnergy: Float,
    val dominantQuadrant: Quadrant?
)

data class WeekdayWeekendSummary(
    val weekdayCount: Int = 0,
    val weekdayAvgP: Float = 0f,
    val weekdayAvgE: Float = 0f,
    val weekendCount: Int = 0,
    val weekendAvgP: Float = 0f,
    val weekendAvgE: Float = 0f
)

data class HealthBucketStats(
    val label: String,
    val count: Int,
    val avgPleasantness: Float,
    val avgEnergy: Float
)

data class HealthMoodComparison(
    val metricTitle: String,
    val lowBucket: HealthBucketStats,
    val highBucket: HealthBucketStats,
    val totalSamples: Int,
    val minBucketSamples: Int = 2
) {
    val hasReliableDelta: Boolean
        get() = lowBucket.count >= minBucketSamples && highBucket.count >= minBucketSamples

    val pleasantnessDelta: Float?
        get() = if (hasReliableDelta) {
            highBucket.avgPleasantness - lowBucket.avgPleasantness
        } else {
            null
        }

    val energyDelta: Float?
        get() = if (hasReliableDelta) {
            highBucket.avgEnergy - lowBucket.avgEnergy
        } else {
            null
        }
}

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

    fun computeRollingAverages(
        dailyPoints: List<DailyAveragePoint>,
        windowDays: Int = 7
    ): List<RollingAveragePoint> {
        if (dailyPoints.isEmpty()) return emptyList()
        val sorted = dailyPoints.sortedBy { it.date }
        val safeWindow = windowDays.coerceAtLeast(1).toLong()
        return sorted.mapIndexed { idx, pt ->
            val cutoff = pt.date.minusDays(safeWindow - 1L)
            val window = sorted.subList(0, idx + 1).filter { !it.date.isBefore(cutoff) }
            RollingAveragePoint(
                date = pt.date,
                avgEnergy = window.map { it.avgEnergy.toDouble() }.average().toFloat(),
                avgPleasantness = window.map { it.avgPleasantness.toDouble() }.average().toFloat(),
                dayCount = window.size
            )
        }
    }

    fun computeTopEmotions(
        checkIns: List<CheckIn>,
        limit: Int = 8
    ): List<EmotionFrequency> {
        if (checkIns.isEmpty()) return emptyList()
        val total = checkIns.size.toFloat()
        return checkIns
            .groupBy { it.emotionName }
            .entries
            .map { (name, items) ->
                EmotionFrequency(
                    emotionName = name,
                    quadrant = items.first().quadrant,
                    count = items.size,
                    percentage = (items.size.toFloat() / total) * 100f
                )
            }
            .sortedWith(compareByDescending<EmotionFrequency> { it.count }.thenBy { it.emotionName })
            .take(limit)
    }

    private val sundayFirstDays = listOf(
        DayOfWeek.SUNDAY,
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
        DayOfWeek.SATURDAY
    )

    private val weekendDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    fun computeDayOfWeekStats(checkIns: List<CheckIn>): List<DayOfWeekStats> {
        val grouped = checkIns
            .mapNotNull { item ->
                val dow = runCatching { LocalDate.parse(item.logicalDate).dayOfWeek }.getOrNull()
                if (dow != null) dow to item else null
            }
            .groupBy({ it.first }, { it.second })

        return sundayFirstDays.map { dow ->
            val items = grouped[dow].orEmpty()
            if (items.isEmpty()) {
                DayOfWeekStats(
                    dayOfWeek = dow,
                    count = 0,
                    avgPleasantness = 0f,
                    avgEnergy = 0f,
                    dominantQuadrant = null
                )
            } else {
                val dominant = items.groupingBy { it.quadrant }.eachCount()
                    .maxByOrNull { it.value }?.key
                DayOfWeekStats(
                    dayOfWeek = dow,
                    count = items.size,
                    avgPleasantness = items.map { it.pleasantnessScore }.average().toFloat(),
                    avgEnergy = items.map { it.energyScore }.average().toFloat(),
                    dominantQuadrant = dominant
                )
            }
        }
    }

    fun computeWeekdayWeekendSummary(checkIns: List<CheckIn>): WeekdayWeekendSummary {
        val withDates = checkIns.mapNotNull { item ->
            val dow = runCatching { LocalDate.parse(item.logicalDate).dayOfWeek }.getOrNull()
            if (dow != null) dow to item else null
        }
        val (weekendPairs, weekdayPairs) = withDates.partition { it.first in weekendDays }
        val weekdays = weekdayPairs.map { it.second }
        val weekends = weekendPairs.map { it.second }
        return WeekdayWeekendSummary(
            weekdayCount = weekdays.size,
            weekdayAvgP = if (weekdays.isEmpty()) 0f else weekdays.map { it.pleasantnessScore }.average().toFloat(),
            weekdayAvgE = if (weekdays.isEmpty()) 0f else weekdays.map { it.energyScore }.average().toFloat(),
            weekendCount = weekends.size,
            weekendAvgP = if (weekends.isEmpty()) 0f else weekends.map { it.pleasantnessScore }.average().toFloat(),
            weekendAvgE = if (weekends.isEmpty()) 0f else weekends.map { it.energyScore }.average().toFloat()
        )
    }

    private data class DailyHealthMoodSample(
        val date: LocalDate,
        val avgPleasantness: Double,
        val avgEnergy: Double,
        val sleepDurationMinutes: Int?,
        val hrvRmssdMs: Double?,
        val restingHrBpm: Int?,
        val stepsToday: Int?,
        val drinksToday: Int?,
        val drinksYesterday: Int?
    )

    private fun buildDailyHealthMoodSamples(checkIns: List<CheckIn>): List<DailyHealthMoodSample> {
        return checkIns
            .mapNotNull { checkIn ->
                val date = runCatching { LocalDate.parse(checkIn.logicalDate) }.getOrNull()
                if (date != null) date to checkIn else null
            }
            .groupBy({ it.first }, { it.second })
            .entries
            .sortedBy { it.key }
            .map { (date, dayCheckIns) ->
                val sorted = dayCheckIns.sortedBy { it.epochMillis }
                DailyHealthMoodSample(
                    date = date,
                    avgPleasantness = sorted.map { it.pleasantnessScore }.average(),
                    avgEnergy = sorted.map { it.energyScore }.average(),
                    sleepDurationMinutes = sorted.lastOrNull { it.healthContext.sleepDurationMinutes != null }
                        ?.healthContext?.sleepDurationMinutes,
                    hrvRmssdMs = sorted.lastOrNull { it.healthContext.hrvRmssdMs != null }
                        ?.healthContext?.hrvRmssdMs,
                    restingHrBpm = sorted.lastOrNull { it.healthContext.restingHrBpm != null }
                        ?.healthContext?.restingHrBpm,
                    stepsToday = sorted.lastOrNull { it.healthContext.stepsToday != null }
                        ?.healthContext?.stepsToday,
                    drinksToday = sorted.lastOrNull { it.healthContext.drinksToday != null }
                        ?.healthContext?.drinksToday,
                    drinksYesterday = sorted.lastOrNull { it.healthContext.drinksYesterday != null }
                        ?.healthContext?.drinksYesterday
                )
            }
    }

    fun computeHealthMoodCorrelations(
        checkIns: List<CheckIn>,
        minSamples: Int = 3,
        minBucketSamples: Int = 2
    ): List<HealthMoodComparison> {
        val safeMinSamples = minSamples.coerceAtLeast(1)
        val safeMinBucketSamples = minBucketSamples.coerceAtLeast(1)
        val dailySamples = buildDailyHealthMoodSamples(checkIns)
        val results = mutableListOf<HealthMoodComparison>()

        // Sleep (Last Night): fixed < 7h vs 7h+
        buildFixedSplitComparison(
            metricTitle = "Sleep (Last Night)",
            samples = dailySamples.mapNotNull { day ->
                day.sleepDurationMinutes?.let { it to day }
            },
            minSamples = safeMinSamples,
            minBucketSamples = safeMinBucketSamples,
            lowLabel = "< 7h",
            highLabel = "7h+",
            isHigh = { it >= 420 }
        )?.let(results::add)

        // Alcohol (Today): 0 vs 1+
        buildFixedSplitComparison(
            metricTitle = "Alcohol (Today)",
            samples = dailySamples.mapNotNull { day ->
                day.drinksToday?.let { it to day }
            },
            minSamples = safeMinSamples,
            minBucketSamples = safeMinBucketSamples,
            lowLabel = "0 drinks",
            highLabel = "1+ drinks",
            isHigh = { it >= 1 }
        )?.let(results::add)

        // Alcohol (Prev Day): 0 vs 2+ (exclude 1-drink nights for a cleaner overnight recovery contrast)
        buildFixedSplitComparison(
            metricTitle = "Alcohol (Prev Day)",
            samples = dailySamples.mapNotNull { day ->
                day.drinksYesterday?.takeIf { it == 0 || it >= 2 }?.let { it to day }
            },
            minSamples = safeMinSamples,
            minBucketSamples = safeMinBucketSamples,
            lowLabel = "0 drinks",
            highLabel = "2+ drinks",
            isHigh = { it >= 2 }
        )?.let(results::add)

        // Steps: fixed < 6k vs 6k+
        buildFixedSplitComparison(
            metricTitle = "Steps",
            samples = dailySamples.mapNotNull { day ->
                day.stepsToday?.let { it to day }
            },
            minSamples = safeMinSamples,
            minBucketSamples = safeMinBucketSamples,
            lowLabel = "< 6k",
            highLabel = "6k+",
            isHigh = { it >= 6000 }
        )?.let(results::add)

        // HRV (RMSSD): personal median split
        val hrvSamples = dailySamples.mapNotNull { day ->
            day.hrvRmssdMs?.let { it to day }
        }
        if (hrvSamples.size >= safeMinSamples) {
            val median = computeMedian(hrvSamples.map { it.first })
            val rounded = median.roundToInt()
            val (high, low) = hrvSamples.partition { it.first >= median }
            results.add(
                HealthMoodComparison(
                    metricTitle = "HRV (RMSSD)",
                    lowBucket = buildHealthBucket("< $rounded ms", low.map { it.second }),
                    highBucket = buildHealthBucket("≥ $rounded ms", high.map { it.second }),
                    totalSamples = hrvSamples.size,
                    minBucketSamples = safeMinBucketSamples
                )
            )
        }

        // Resting HR: personal median split
        val rhrSamples = dailySamples.mapNotNull { day ->
            day.restingHrBpm?.let { it.toDouble() to day }
        }
        if (rhrSamples.size >= safeMinSamples) {
            val median = computeMedian(rhrSamples.map { it.first })
            val rounded = median.roundToInt()
            val (high, low) = rhrSamples.partition { it.first >= median }
            results.add(
                HealthMoodComparison(
                    metricTitle = "Resting HR",
                    lowBucket = buildHealthBucket("< $rounded bpm", low.map { it.second }),
                    highBucket = buildHealthBucket("≥ $rounded bpm", high.map { it.second }),
                    totalSamples = rhrSamples.size,
                    minBucketSamples = safeMinBucketSamples
                )
            )
        }

        return results
    }

    private fun buildFixedSplitComparison(
        metricTitle: String,
        samples: List<Pair<Int, DailyHealthMoodSample>>,
        minSamples: Int,
        minBucketSamples: Int,
        lowLabel: String,
        highLabel: String,
        isHigh: (Int) -> Boolean
    ): HealthMoodComparison? {
        if (samples.size < minSamples) return null
        val (high, low) = samples.partition { isHigh(it.first) }
        return HealthMoodComparison(
            metricTitle = metricTitle,
            lowBucket = buildHealthBucket(lowLabel, low.map { it.second }),
            highBucket = buildHealthBucket(highLabel, high.map { it.second }),
            totalSamples = samples.size,
            minBucketSamples = minBucketSamples
        )
    }

    private fun buildHealthBucket(label: String, items: List<DailyHealthMoodSample>): HealthBucketStats {
        if (items.isEmpty()) {
            return HealthBucketStats(
                label = label,
                count = 0,
                avgPleasantness = 0f,
                avgEnergy = 0f
            )
        }
        return HealthBucketStats(
            label = label,
            count = items.size,
            avgPleasantness = items.map { it.avgPleasantness }.average().toFloat(),
            avgEnergy = items.map { it.avgEnergy }.average().toFloat()
        )
    }

    private fun computeMedian(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        } else {
            sorted[mid]
        }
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
