package com.valence.app.data.backup

import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.HealthContext
import com.valence.app.domain.model.Quadrant
import com.valence.app.domain.model.TagCategory
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant

data class RestoreSummary(
    val restoredCount: Int,
    val skippedCount: Int
)

object BackupJsonCodec {
    val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = true
    }

    val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
}

@Serializable
data class BackupHealthContext(
    @SerialName("sleep_duration_minutes") val sleepDurationMinutes: Int? = null,
    @SerialName("hrv_rmssd_ms") val hrvRmssdMs: Double? = null,
    @SerialName("resting_hr_bpm") val restingHrBpm: Int? = null,
    @SerialName("steps_today") val stepsToday: Int? = null,
    @SerialName("drinks_today") val drinksToday: Int? = null,
    @SerialName("drinks_yesterday") val drinksYesterday: Int? = null
)

@Serializable
data class BackupCheckIn(
    val id: String,
    @SerialName("timestamp_utc") val timestampUtc: String,
    @SerialName("timezone_offset") val timezoneOffset: String,
    @SerialName("logical_date") val logicalDate: String,
    @SerialName("emotion_name") val emotionName: String,
    val quadrant: String,
    @SerialName("energy_score") val energyScore: Int,
    @SerialName("pleasantness_score") val pleasantnessScore: Int,
    @SerialName("tags_who") val tagsWho: List<String> = emptyList(),
    @SerialName("tags_where") val tagsWhere: List<String> = emptyList(),
    @SerialName("tags_activity") val tagsActivity: List<String> = emptyList(),
    val note: String? = null,
    @SerialName("health_context") val healthContext: BackupHealthContext = BackupHealthContext()
)

@Serializable
data class BackupTagsConfig(
    val who: List<String> = emptyList(),
    val where: List<String> = emptyList(),
    val activity: List<String> = emptyList()
)

@Serializable
data class ValenceBackupPayload(
    @SerialName("schema_version") val schemaVersion: Int = 1,
    val app: String = "Valence",
    @SerialName("exported_at_utc") val exportedAtUtc: String,
    val tags: BackupTagsConfig = BackupTagsConfig(),
    @SerialName("check_ins") val checkIns: List<BackupCheckIn> = emptyList()
)

fun CheckIn.toBackupCheckIn(): BackupCheckIn = BackupCheckIn(
    id = id,
    timestampUtc = timestampUtc,
    timezoneOffset = timezoneOffset,
    logicalDate = logicalDate,
    emotionName = emotionName,
    quadrant = quadrant.name,
    energyScore = energyScore,
    pleasantnessScore = pleasantnessScore,
    tagsWho = tagsWho,
    tagsWhere = tagsWhere,
    tagsActivity = tagsActivity,
    note = note,
    healthContext = BackupHealthContext(
        sleepDurationMinutes = healthContext.sleepDurationMinutes,
        hrvRmssdMs = healthContext.hrvRmssdMs,
        restingHrBpm = healthContext.restingHrBpm,
        stepsToday = healthContext.stepsToday,
        drinksToday = healthContext.drinksToday,
        drinksYesterday = healthContext.drinksYesterday
    )
)

fun BackupCheckIn.toDomainOrNull(): CheckIn? {
    val parsedQuadrant = runCatching { Quadrant.valueOf(quadrant) }.getOrNull() ?: return null
    val epochMillis = runCatching { Instant.parse(timestampUtc).toEpochMilli() }.getOrNull() ?: return null
    return CheckIn(
        id = id,
        timestampUtc = timestampUtc,
        timezoneOffset = timezoneOffset,
        logicalDate = logicalDate,
        epochMillis = epochMillis,
        emotionName = emotionName,
        quadrant = parsedQuadrant,
        energyScore = energyScore.coerceIn(1, 6),
        pleasantnessScore = pleasantnessScore.coerceIn(1, 6),
        tagsWho = tagsWho,
        tagsWhere = tagsWhere,
        tagsActivity = tagsActivity,
        note = note,
        healthContext = HealthContext(
            sleepDurationMinutes = healthContext.sleepDurationMinutes,
            hrvRmssdMs = healthContext.hrvRmssdMs,
            restingHrBpm = healthContext.restingHrBpm,
            stepsToday = healthContext.stepsToday,
            drinksToday = healthContext.drinksToday,
            drinksYesterday = healthContext.drinksYesterday
        )
    )
}

fun List<CustomTag>.toBackupTagsConfig(): BackupTagsConfig = BackupTagsConfig(
    who = filter { it.category == TagCategory.WHO }.map { it.name },
    where = filter { it.category == TagCategory.WHERE }.map { it.name },
    activity = filter { it.category == TagCategory.ACTIVITY }.map { it.name }
)
