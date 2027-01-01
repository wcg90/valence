package com.valence.app.data.ai

import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.TagCategory

sealed class ValenceAiResult<out T> {
    data class Success<T>(val data: T, val fromCache: Boolean = false) : ValenceAiResult<T>()
    data class Error(val message: String) : ValenceAiResult<Nothing>()
}

data class SuggestedNewTag(
    val category: TagCategory,
    val name: String
)

data class QuickVentParsedResult(
    val primaryEmotion: Emotion,
    val runnerUpEmotions: List<Emotion>,
    val matchedWho: List<String>,
    val matchedWhere: List<String>,
    val matchedActivity: List<String>,
    val suggestedNewTags: List<SuggestedNewTag>,
    val summary: String,
    val model: String
)

data class UnpackPromptResult(
    val question: String,
    val angleTag: String,
    val model: String
)

data class WeeklyWeatherRecap(
    val headline: String,
    val weatherSummary: String,
    val energyBoosters: List<String>,
    val energyDrainers: List<String>,
    val takeaways: List<String>,
    val model: String,
    val generatedAtEpochMs: Long,
    val sourceCheckInCount: Int
)

data class NarrativeTrigger(
    val theme: String,
    val pattern: String,
    val evidence: String
)

data class NoteThemesSynthesis(
    val headline: String,
    val narrativeTriggers: List<NarrativeTrigger>,
    val bodyMindLinks: List<String>,
    val experimentIdea: String,
    val model: String,
    val generatedAtEpochMs: Long,
    val sourceCheckInCount: Int
)
