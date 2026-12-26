package com.valence.app.domain.model

enum class Quadrant(val label: String, val shortLabel: String) {
    HIGH_UNPLEASANT("High Energy • Unpleasant", "Red"),
    HIGH_PLEASANT("High Energy • Pleasant", "Yellow"),
    LOW_UNPLEASANT("Low Energy • Unpleasant", "Blue"),
    LOW_PLEASANT("Low Energy • Pleasant", "Green")
}

data class Emotion(
    val name: String,
    val quadrant: Quadrant,
    val pleasantness: Int,
    val energy: Int,
    val description: String = ""
) {
    init {
        require(pleasantness in 1..6) { "Pleasantness must be 1..6, got $pleasantness" }
        require(energy in 1..6) { "Energy must be 1..6, got $energy" }
    }
}

enum class TagCategory(val label: String) {
    WHO("Who"),
    WHERE("Where"),
    ACTIVITY("Activity")
}

data class CustomTag(
    val id: Long = 0,
    val category: TagCategory,
    val name: String
)

data class HealthContext(
    val sleepDurationMinutes: Int? = null,
    val hrvRmssdMs: Double? = null,
    val restingHrBpm: Int? = null,
    val stepsToday: Int? = null,
    val drinksToday: Int? = null,
    val drinksYesterday: Int? = null
) {
    val hasAnyMetric: Boolean
        get() = sleepDurationMinutes != null ||
            hrvRmssdMs != null ||
            restingHrBpm != null ||
            stepsToday != null ||
            drinksToday != null ||
            drinksYesterday != null
}

data class CheckIn(
    val id: String,
    val timestampUtc: String,
    val timezoneOffset: String,
    val logicalDate: String,
    val epochMillis: Long,
    val emotionName: String,
    val quadrant: Quadrant,
    val energyScore: Int,
    val pleasantnessScore: Int,
    val tagsWho: List<String> = emptyList(),
    val tagsWhere: List<String> = emptyList(),
    val tagsActivity: List<String> = emptyList(),
    val note: String? = null,
    val healthContext: HealthContext = HealthContext()
)
