package com.valence.app.domain.catalog

import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.Quadrant
import com.valence.app.domain.model.TagCategory

object EmotionCatalog {

    val allEmotions: List<Emotion> = listOf(
        // High Energy / Unpleasant (Red, P: 1..3, E: 4..6)
        Emotion("Enraged", Quadrant.HIGH_UNPLEASANT, pleasantness = 1, energy = 6, description = "Intense, explosive anger that feels hard to contain."),
        Emotion("Panicked", Quadrant.HIGH_UNPLEASANT, pleasantness = 2, energy = 6, description = "Sudden, overwhelming fear or urgency with a racing mind."),
        Emotion("Stressed", Quadrant.HIGH_UNPLEASANT, pleasantness = 3, energy = 6, description = "Overloaded by demands or pressure with little breathing room."),
        Emotion("Frustrated", Quadrant.HIGH_UNPLEASANT, pleasantness = 1, energy = 5, description = "Blocked or thwarted from achieving something that matters to you."),
        Emotion("Anxious", Quadrant.HIGH_UNPLEASANT, pleasantness = 2, energy = 5, description = "Worried anticipation about uncertainty or what might go wrong."),
        Emotion("Tense", Quadrant.HIGH_UNPLEASANT, pleasantness = 3, energy = 5, description = "Physically or mentally braced, tight, and unable to fully loosen up."),
        Emotion("Irritated", Quadrant.HIGH_UNPLEASANT, pleasantness = 1, energy = 4, description = "Mildly annoyed, sharp, or easily bothered by small friction."),
        Emotion("Restless", Quadrant.HIGH_UNPLEASANT, pleasantness = 2, energy = 4, description = "Agitated and unable to settle down or stay still comfortably."),
        Emotion("Uneasy", Quadrant.HIGH_UNPLEASANT, pleasantness = 3, energy = 4, description = "Subtly uncomfortable or on edge without a clear single trigger."),

        // High Energy / Pleasant (Yellow, P: 4..6, E: 4..6)
        Emotion("Energized", Quadrant.HIGH_PLEASANT, pleasantness = 4, energy = 6, description = "Charged up and ready to dive into action."),
        Emotion("Playful", Quadrant.HIGH_PLEASANT, pleasantness = 5, energy = 6, description = "Lighthearted, spontaneous, and in the mood for fun."),
        Emotion("Excited", Quadrant.HIGH_PLEASANT, pleasantness = 6, energy = 6, description = "Bursting with positive anticipation and enthusiasm."),
        Emotion("Curious", Quadrant.HIGH_PLEASANT, pleasantness = 4, energy = 5, description = "Intrigued and eager to explore, learn, or ask questions."),
        Emotion("Motivated", Quadrant.HIGH_PLEASANT, pleasantness = 5, energy = 5, description = "Driven by clear purpose and momentum to get things done."),
        Emotion("Happy", Quadrant.HIGH_PLEASANT, pleasantness = 6, energy = 5, description = "Genuinely pleased, bright, and enjoying the moment."),
        Emotion("Focused", Quadrant.HIGH_PLEASANT, pleasantness = 4, energy = 4, description = "Locked in with clear, steady attention and minimal distraction."),
        Emotion("Optimistic", Quadrant.HIGH_PLEASANT, pleasantness = 5, energy = 4, description = "Hopeful and confident that things are moving in a good direction."),
        Emotion("Cheerful", Quadrant.HIGH_PLEASANT, pleasantness = 6, energy = 4, description = "Warmly upbeat and bringing an easy, positive mood."),

        // Low Energy / Unpleasant (Blue, P: 1..3, E: 1..3)
        Emotion("Disappointed", Quadrant.LOW_UNPLEASANT, pleasantness = 1, energy = 3, description = "Let down when reality fell short of your hopes or expectations."),
        Emotion("Apathetic", Quadrant.LOW_UNPLEASANT, pleasantness = 2, energy = 3, description = "Emotionally flat with little care, spark, or motivation either way."),
        Emotion("Bored", Quadrant.LOW_UNPLEASANT, pleasantness = 3, energy = 3, description = "Under-stimulated and itching for something more engaging."),
        Emotion("Lonely", Quadrant.LOW_UNPLEASANT, pleasantness = 1, energy = 2, description = "Disconnected and missing meaningful closeness or company."),
        Emotion("Down", Quadrant.LOW_UNPLEASANT, pleasantness = 2, energy = 2, description = "Heavy-hearted or sad with low momentum."),
        Emotion("Sluggish", Quadrant.LOW_UNPLEASANT, pleasantness = 3, energy = 2, description = "Slow, foggy, and struggling to get moving."),
        Emotion("Burned Out", Quadrant.LOW_UNPLEASANT, pleasantness = 1, energy = 1, description = "Deeply depleted from prolonged stress with nothing left in the tank."),
        Emotion("Exhausted", Quadrant.LOW_UNPLEASANT, pleasantness = 2, energy = 1, description = "Completely worn out physically or mentally and in need of rest."),
        Emotion("Drained", Quadrant.LOW_UNPLEASANT, pleasantness = 3, energy = 1, description = "Running low after effort or social demands that took a lot out of you."),

        // Low Energy / Pleasant (Green, P: 4..6, E: 1..3)
        Emotion("Balanced", Quadrant.LOW_PLEASANT, pleasantness = 4, energy = 3, description = "Steady, grounded, and neither pulled too high nor too low."),
        Emotion("Content", Quadrant.LOW_PLEASANT, pleasantness = 5, energy = 3, description = "Quietly satisfied with things just as they are right now."),
        Emotion("Grateful", Quadrant.LOW_PLEASANT, pleasantness = 6, energy = 3, description = "Warmly appreciative of the good things or people in your life."),
        Emotion("Comfortable", Quadrant.LOW_PLEASANT, pleasantness = 4, energy = 2, description = "At ease in your body, surroundings, and current pace."),
        Emotion("Calm", Quadrant.LOW_PLEASANT, pleasantness = 5, energy = 2, description = "Clear-headed and unruffled with steady breathing and thoughts."),
        Emotion("Relaxed", Quadrant.LOW_PLEASANT, pleasantness = 6, energy = 2, description = "Unwound and free from urgency or tension."),
        Emotion("Chill", Quadrant.LOW_PLEASANT, pleasantness = 4, energy = 1, description = "Laid-back, unbothered, and coasting comfortably."),
        Emotion("Rested", Quadrant.LOW_PLEASANT, pleasantness = 5, energy = 1, description = "Physically recharged after quality sleep or downtime."),
        Emotion("Peaceful", Quadrant.LOW_PLEASANT, pleasantness = 6, energy = 1, description = "Deeply serene and quietly settled from the inside out.")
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
