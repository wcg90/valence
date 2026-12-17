package com.valence.app.domain.catalog

import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.Quadrant
import com.valence.app.domain.model.TagCategory

object EmotionCatalog {

    val allEmotions: List<Emotion> = listOf(
        // High Energy / Unpleasant (Red, P: 1..3, E: 4..6)
        Emotion("Enraged", Quadrant.HIGH_UNPLEASANT, pleasantness = 1, energy = 6),
        Emotion("Panicked", Quadrant.HIGH_UNPLEASANT, pleasantness = 2, energy = 6),
        Emotion("Stressed", Quadrant.HIGH_UNPLEASANT, pleasantness = 3, energy = 6),
        Emotion("Frustrated", Quadrant.HIGH_UNPLEASANT, pleasantness = 1, energy = 5),
        Emotion("Anxious", Quadrant.HIGH_UNPLEASANT, pleasantness = 2, energy = 5),
        Emotion("Tense", Quadrant.HIGH_UNPLEASANT, pleasantness = 3, energy = 5),
        Emotion("Irritated", Quadrant.HIGH_UNPLEASANT, pleasantness = 1, energy = 4),
        Emotion("Restless", Quadrant.HIGH_UNPLEASANT, pleasantness = 2, energy = 4),
        Emotion("Uneasy", Quadrant.HIGH_UNPLEASANT, pleasantness = 3, energy = 4),

        // High Energy / Pleasant (Yellow, P: 4..6, E: 4..6)
        Emotion("Energized", Quadrant.HIGH_PLEASANT, pleasantness = 4, energy = 6),
        Emotion("Playful", Quadrant.HIGH_PLEASANT, pleasantness = 5, energy = 6),
        Emotion("Excited", Quadrant.HIGH_PLEASANT, pleasantness = 6, energy = 6),
        Emotion("Curious", Quadrant.HIGH_PLEASANT, pleasantness = 4, energy = 5),
        Emotion("Motivated", Quadrant.HIGH_PLEASANT, pleasantness = 5, energy = 5),
        Emotion("Happy", Quadrant.HIGH_PLEASANT, pleasantness = 6, energy = 5),
        Emotion("Focused", Quadrant.HIGH_PLEASANT, pleasantness = 4, energy = 4),
        Emotion("Optimistic", Quadrant.HIGH_PLEASANT, pleasantness = 5, energy = 4),
        Emotion("Cheerful", Quadrant.HIGH_PLEASANT, pleasantness = 6, energy = 4),

        // Low Energy / Unpleasant (Blue, P: 1..3, E: 1..3)
        Emotion("Disappointed", Quadrant.LOW_UNPLEASANT, pleasantness = 1, energy = 3),
        Emotion("Apathetic", Quadrant.LOW_UNPLEASANT, pleasantness = 2, energy = 3),
        Emotion("Bored", Quadrant.LOW_UNPLEASANT, pleasantness = 3, energy = 3),
        Emotion("Lonely", Quadrant.LOW_UNPLEASANT, pleasantness = 1, energy = 2),
        Emotion("Down", Quadrant.LOW_UNPLEASANT, pleasantness = 2, energy = 2),
        Emotion("Sluggish", Quadrant.LOW_UNPLEASANT, pleasantness = 3, energy = 2),
        Emotion("Burned Out", Quadrant.LOW_UNPLEASANT, pleasantness = 1, energy = 1),
        Emotion("Exhausted", Quadrant.LOW_UNPLEASANT, pleasantness = 2, energy = 1),
        Emotion("Drained", Quadrant.LOW_UNPLEASANT, pleasantness = 3, energy = 1),

        // Low Energy / Pleasant (Green, P: 4..6, E: 1..3)
        Emotion("Balanced", Quadrant.LOW_PLEASANT, pleasantness = 4, energy = 3),
        Emotion("Content", Quadrant.LOW_PLEASANT, pleasantness = 5, energy = 3),
        Emotion("Grateful", Quadrant.LOW_PLEASANT, pleasantness = 6, energy = 3),
        Emotion("Comfortable", Quadrant.LOW_PLEASANT, pleasantness = 4, energy = 2),
        Emotion("Calm", Quadrant.LOW_PLEASANT, pleasantness = 5, energy = 2),
        Emotion("Relaxed", Quadrant.LOW_PLEASANT, pleasantness = 6, energy = 2),
        Emotion("Chill", Quadrant.LOW_PLEASANT, pleasantness = 4, energy = 1),
        Emotion("Rested", Quadrant.LOW_PLEASANT, pleasantness = 5, energy = 1),
        Emotion("Peaceful", Quadrant.LOW_PLEASANT, pleasantness = 6, energy = 1)
    )

    private val byNameMap: Map<String, Emotion> =
        allEmotions.associateBy { it.name.lowercase() }

    private val byCoordinatesMap: Map<Pair<Int, Int>, Emotion> =
        allEmotions.associateBy { it.pleasantness to it.energy }

    /**
     * 6 rows ordered top-to-bottom (Energy 6 down to 1), each containing 6 emotions left-to-right (Pleasantness 1..6).
     */
    val unifiedGridRows: List<List<Emotion>> = (6 downTo 1).map { energy ->
        (1..6).map { pleasantness ->
            byCoordinatesMap.getValue(pleasantness to energy)
        }
    }

    fun byName(name: String): Emotion? = byNameMap[name.trim().lowercase()]

    fun at(pleasantness: Int, energy: Int): Emotion? = byCoordinatesMap[pleasantness to energy]

    /**
     * 3x3 list ordered top-to-bottom (Energy desc) and left-to-right (Pleasantness asc).
     */
    fun forQuadrant(quadrant: Quadrant): List<Emotion> =
        allEmotions
            .filter { it.quadrant == quadrant }
            .sortedWith(compareByDescending<Emotion> { it.energy }.thenBy { it.pleasantness })

    val defaultTags: Map<TagCategory, List<String>> = mapOf(
        TagCategory.WHO to listOf("Alone", "Friends", "Family", "Coworkers"),
        TagCategory.WHERE to listOf("Home", "Office", "Out", "Transit"),
        TagCategory.ACTIVITY to listOf("Working", "Exercising", "Cooking", "Relaxing", "Socializing")
    )
}
