package com.valence.app.domain.export

import com.valence.app.domain.analytics.AnalyticsCalculator
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.model.CheckIn
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class GeminiExportFormat(val label: String) {
    CSV("Compact CSV"),
    JSON("Structured JSON")
}

@Serializable
private data class GeminiCheckInRow(
    @SerialName("timestamp_utc") val timestampUtc: String,
    @SerialName("timezone_offset") val timezoneOffset: String,
    @SerialName("logical_date") val logicalDate: String,
    @SerialName("local_time") val localTime: String,
    val emotion: String,
    val quadrant: String,
    @SerialName("energy") val energyScore: Int,
    @SerialName("pleasantness") val pleasantnessScore: Int,
    val who: List<String> = emptyList(),
    val where: List<String> = emptyList(),
    val activity: List<String> = emptyList(),
    val note: String? = null,
    @SerialName("sleep_min") val sleepDurationMinutes: Int? = null,
    @SerialName("hrv_ms") val hrvRmssdMs: Double? = null,
    @SerialName("rhr_bpm") val restingHrBpm: Int? = null,
    @SerialName("steps_today") val stepsToday: Int? = null,
    @SerialName("drinks_today") val drinksToday: Int? = null,
    @SerialName("drinks_yesterday") val drinksYesterday: Int? = null
)

object GeminiExportFormatter {

    private val compactJson = Json {
        prettyPrint = false
        encodeDefaults = false
        explicitNulls = false
    }

    private val localTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun buildPrompt(
        checkIns: List<CheckIn>,
        range: DateRangeOption,
        format: GeminiExportFormat
    ): String {
        val sorted = checkIns.sortedBy { it.epochMillis }
        val breakdown = AnalyticsCalculator.computeQuadrantBreakdown(sorted)
        val avgP = if (sorted.isEmpty()) 0.0 else sorted.map { it.pleasantnessScore }.average()
        val avgE = if (sorted.isEmpty()) 0.0 else sorted.map { it.energyScore }.average()

        val sb = StringBuilder()
        sb.appendLine("Analyze my personal Valence mood check-in data from the last ${range.label}.")
        sb.appendLine("Scale: Pleasantness (P) 1–6 (low→high), Energy (E) 1–6 (low→high).")
        sb.appendLine()
        sb.appendLine("Please identify:")
        sb.appendLine("1. Key mood triggers across Who, Where, Activity tags and notes.")
        sb.appendLine("2. Time-of-day and day-of-week patterns in Energy and Pleasantness.")
        sb.appendLine("3. Correlations between sleep duration, HRV (RMSSD ms), resting HR, daily steps, alcohol (day-of and prior-day drinks), and mood quadrants.")
        sb.appendLine("4. Actionable, concrete observations grounded in the numbers.")
        sb.appendLine()
        sb.appendLine("## Summary (${sorted.size} check-ins)")
        sb.appendLine(
            String.format(
                Locale.US,
                "- Mean Pleasantness: %.2f/6 | Mean Energy: %.2f/6",
                avgP,
                avgE
            )
        )
        breakdown.slices.forEach { slice ->
            sb.appendLine(
                String.format(
                    Locale.US,
                    "- %s (%s): %d (%.1f%%)",
                    slice.quadrant.name,
                    slice.quadrant.shortLabel,
                    slice.count,
                    slice.percentage
                )
            )
        }
        sb.appendLine()
        sb.appendLine("## Check-In Data (${format.label})")

        when (format) {
            GeminiExportFormat.CSV -> {
                sb.appendLine("```csv")
                sb.appendLine(
                    "logical_date,local_time,tz,emotion,quadrant,P,E,who,where,activity,sleep_min,hrv_ms,rhr_bpm,steps,drinks_today,drinks_yesterday,note"
                )
                for (c in sorted) {
                    val row = listOf(
                        c.logicalDate,
                        formatLocalTime(c),
                        c.timezoneOffset,
                        csvEscape(c.emotionName),
                        c.quadrant.name,
                        c.pleasantnessScore.toString(),
                        c.energyScore.toString(),
                        csvEscape(c.tagsWho.joinToString("|")),
                        csvEscape(c.tagsWhere.joinToString("|")),
                        csvEscape(c.tagsActivity.joinToString("|")),
                        c.healthContext.sleepDurationMinutes?.toString() ?: "",
                        c.healthContext.hrvRmssdMs?.let { String.format(Locale.US, "%.1f", it) } ?: "",
                        c.healthContext.restingHrBpm?.toString() ?: "",
                        c.healthContext.stepsToday?.toString() ?: "",
                        c.healthContext.drinksToday?.toString() ?: "",
                        c.healthContext.drinksYesterday?.toString() ?: "",
                        csvEscape(c.note.orEmpty().replace('\n', ' '))
                    ).joinToString(",")
                    sb.appendLine(row)
                }
                sb.appendLine("```")
            }

            GeminiExportFormat.JSON -> {
                val rows = sorted.map { c ->
                    GeminiCheckInRow(
                        timestampUtc = c.timestampUtc,
                        timezoneOffset = c.timezoneOffset,
                        logicalDate = c.logicalDate,
                        localTime = formatLocalTime(c),
                        emotion = c.emotionName,
                        quadrant = c.quadrant.name,
                        energyScore = c.energyScore,
                        pleasantnessScore = c.pleasantnessScore,
                        who = c.tagsWho,
                        where = c.tagsWhere,
                        activity = c.tagsActivity,
                        note = c.note?.takeIf { it.isNotBlank() },
                        sleepDurationMinutes = c.healthContext.sleepDurationMinutes,
                        hrvRmssdMs = c.healthContext.hrvRmssdMs,
                        restingHrBpm = c.healthContext.restingHrBpm,
                        stepsToday = c.healthContext.stepsToday,
                        drinksToday = c.healthContext.drinksToday,
                        drinksYesterday = c.healthContext.drinksYesterday
                    )
                }
                sb.appendLine("```json")
                sb.appendLine(compactJson.encodeToString(rows))
                sb.appendLine("```")
            }
        }
        return sb.toString()
    }

    private fun formatLocalTime(checkIn: CheckIn): String {
        return runCatching {
            val instant = Instant.parse(checkIn.timestampUtc)
            val offset = ZoneOffset.of(checkIn.timezoneOffset)
            instant.atOffset(offset).format(localTimeFormatter)
        }.getOrElse { "" }
    }

    private fun csvEscape(value: String): String {
        if (value.isEmpty()) return ""
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
