package com.valence.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.HealthContext
import com.valence.app.domain.model.Quadrant

data class HealthContextEmbedded(
    @ColumnInfo(name = "sleep_duration_minutes") val sleepDurationMinutes: Int? = null,
    @ColumnInfo(name = "hrv_rmssd_ms") val hrvRmssdMs: Double? = null,
    @ColumnInfo(name = "resting_hr_bpm") val restingHrBpm: Int? = null,
    @ColumnInfo(name = "steps_today") val stepsToday: Int? = null,
    @ColumnInfo(name = "drinks_today") val drinksToday: Int? = null,
    @ColumnInfo(name = "drinks_yesterday") val drinksYesterday: Int? = null
)

@Entity(
    tableName = "check_ins",
    indices = [
        Index(value = ["logical_date"]),
        Index(value = ["epoch_millis"])
    ]
)
data class CheckInEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "timestamp_utc") val timestampUtc: String,
    @ColumnInfo(name = "timezone_offset") val timezoneOffset: String,
    @ColumnInfo(name = "logical_date") val logicalDate: String,
    @ColumnInfo(name = "epoch_millis") val epochMillis: Long,
    @ColumnInfo(name = "emotion_name") val emotionName: String,
    @ColumnInfo(name = "quadrant") val quadrant: String,
    @ColumnInfo(name = "energy_score") val energyScore: Int,
    @ColumnInfo(name = "pleasantness_score") val pleasantnessScore: Int,
    @ColumnInfo(name = "tags_who") val tagsWho: List<String> = emptyList(),
    @ColumnInfo(name = "tags_where") val tagsWhere: List<String> = emptyList(),
    @ColumnInfo(name = "tags_activity") val tagsActivity: List<String> = emptyList(),
    @ColumnInfo(name = "note") val note: String? = null,
    @Embedded(prefix = "hc_") val healthContext: HealthContextEmbedded = HealthContextEmbedded()
)

fun CheckInEntity.toDomain(): CheckIn = CheckIn(
    id = id,
    timestampUtc = timestampUtc,
    timezoneOffset = timezoneOffset,
    logicalDate = logicalDate,
    epochMillis = epochMillis,
    emotionName = emotionName,
    quadrant = Quadrant.valueOf(quadrant),
    energyScore = energyScore,
    pleasantnessScore = pleasantnessScore,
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

fun CheckIn.toEntity(): CheckInEntity = CheckInEntity(
    id = id,
    timestampUtc = timestampUtc,
    timezoneOffset = timezoneOffset,
    logicalDate = logicalDate,
    epochMillis = epochMillis,
    emotionName = emotionName,
    quadrant = quadrant.name,
    energyScore = energyScore,
    pleasantnessScore = pleasantnessScore,
    tagsWho = tagsWho,
    tagsWhere = tagsWhere,
    tagsActivity = tagsActivity,
    note = note,
    healthContext = HealthContextEmbedded(
        sleepDurationMinutes = healthContext.sleepDurationMinutes,
        hrvRmssdMs = healthContext.hrvRmssdMs,
        restingHrBpm = healthContext.restingHrBpm,
        stepsToday = healthContext.stepsToday,
        drinksToday = healthContext.drinksToday,
        drinksYesterday = healthContext.drinksYesterday
    )
)
