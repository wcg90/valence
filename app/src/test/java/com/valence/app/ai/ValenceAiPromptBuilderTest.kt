package com.valence.app.ai

import com.valence.app.data.ai.ValenceAiPromptBuilder
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.Quadrant
import com.valence.app.domain.model.TagCategory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ValenceAiPromptBuilderTest {

    private val tags = listOf(
        CustomTag(id = 1, category = TagCategory.WHO, name = "Coworkers"),
        CustomTag(id = 2, category = TagCategory.WHERE, name = "Office"),
        CustomTag(id = 3, category = TagCategory.ACTIVITY, name = "Working")
    )

    @Test
    fun parseQuickVentMapsCatalogEmotionsAndFiltersExistingAndNewTags() {
        val raw = """
            {
              "primary_emotion": "stressed",
              "runner_up_emotions": ["Tense", "FakeEmotion", "Stressed", "Drained"],
              "matched_who": ["coworkers", "Sarah"],
              "matched_where": ["Office", "Coffee Shop"],
              "matched_activity": ["working"],
              "suggested_new_tags": [
                {"category": "WHO", "name": "Sarah"},
                {"category": "WHO", "name": "sarah"},
                {"category": "WHO", "name": "Coworkers"},
                {"category": "WHERE", "name": "Coffee Shop"}
              ],
              "summary": "Overloaded by work meetings."
            }
        """.trimIndent()
        val json = Json.parseToJsonElement(raw).jsonObject
        val parsed = ValenceAiPromptBuilder.parseQuickVentResponse(json, tags, "gemini-3.5-flash-lite")
        assertNotNull(parsed)
        assertEquals("Stressed", parsed!!.primaryEmotion.name)
        assertEquals(listOf("Tense", "Drained"), parsed.runnerUpEmotions.map { it.name })
        assertEquals(listOf("Coworkers"), parsed.matchedWho)
        assertEquals(listOf("Office"), parsed.matchedWhere)
        assertEquals(listOf("Working"), parsed.matchedActivity)
        assertEquals(listOf("Sarah", "Coffee Shop"), parsed.suggestedNewTags.map { it.name })
    }

    @Test
    fun parseQuickVentReturnsNullForUnknownPrimaryEmotion() {
        val raw = """
            {
              "primary_emotion": "Imaginary",
              "runner_up_emotions": [],
              "matched_who": [],
              "matched_where": [],
              "matched_activity": [],
              "suggested_new_tags": [],
              "summary": "Unknown"
            }
        """.trimIndent()
        val json = Json.parseToJsonElement(raw).jsonObject
        assertNull(ValenceAiPromptBuilder.parseQuickVentResponse(json, tags, "gemini-3.5-flash-lite"))
    }

    @Test
    fun parseUnpackPromptExtractsQuestionAndAngle() {
        val raw = """{"question":"Was it the meeting load or falling behind on deep work?","angle_tag":"Root Cause"}"""
        val json = Json.parseToJsonElement(raw).jsonObject
        val parsed = ValenceAiPromptBuilder.parseUnpackPrompt(json, "gemini-helium")
        assertNotNull(parsed)
        assertEquals("Root Cause", parsed!!.angleTag)
        assertTrue(parsed.question.contains("deep work"))
    }

    @Test
    fun filterLast7DaysAndThemesRespectDateBoundariesAndPrioritizeNotes() {
        val today = LocalDate.of(2027, 1, 1)
        val checkIns = listOf(
            sampleCheckIn("1", "2026-12-31", 100L, note = "Busy meetings"),
            sampleCheckIn("2", "2026-12-26", 90L, note = null),
            sampleCheckIn("3", "2026-12-25", 80L, note = "Outside 7 days"),
            sampleCheckIn("4", "2026-11-15", 70L, note = "Older note")
        )
        val last7 = ValenceAiPromptBuilder.filterLast7Days(checkIns, today)
        assertEquals(listOf("2", "1"), last7.map { it.id })

        val themes30 = ValenceAiPromptBuilder.selectCheckInsForThemes(checkIns, DateRangeOption.DAYS_30, today, maxCount = 2)
        assertEquals(listOf("3", "1"), themes30.map { it.id })
    }

    @Test
    fun parseWeeklyWeatherAndNoteThemes() {
        val weatherJson = Json.parseToJsonElement(
            """
            {
              "headline": "Steady mornings, tense afternoons",
              "weather_summary": "Pleasantness dipped mid-week around office days.",
              "energy_boosters": ["Walks", "7.5h+ sleep"],
              "energy_drainers": ["Late meetings"],
              "takeaways": ["Protect one focus block daily."]
            }
            """.trimIndent()
        ).jsonObject
        val weather = ValenceAiPromptBuilder.parseWeeklyWeather(weatherJson, "gemini-3.5-flash-lite", 100L, 6)
        assertNotNull(weather)
        assertEquals(2, weather!!.energyBoosters.size)
        assertEquals(6, weather.sourceCheckInCount)

        val themesJson = Json.parseToJsonElement(
            """
            {
              "headline": "Context-switching drains afternoons",
              "narrative_triggers": [
                {"theme": "Meeting clusters", "pattern": "3+ meetings lower pleasantness.", "evidence": "4/5 tense notes mention meetings."}
              ],
              "body_mind_links": ["Short sleep amplified irritability."],
              "experiment_idea": "Add a 15-minute reset walk after 3pm."
            }
            """.trimIndent()
        ).jsonObject
        val themes = ValenceAiPromptBuilder.parseNoteThemes(themesJson, "gemini-helium", 200L, 12)
        assertNotNull(themes)
        assertEquals(1, themes!!.narrativeTriggers.size)
        assertEquals("Meeting clusters", themes.narrativeTriggers[0].theme)
        assertTrue(themes.experimentIdea.contains("reset walk"))
    }

    private fun sampleCheckIn(
        id: String,
        logicalDate: String,
        epochMillis: Long,
        note: String?
    ): CheckIn = CheckIn(
        id = id,
        timestampUtc = "${logicalDate}T12:00:00Z",
        timezoneOffset = "+00:00",
        logicalDate = logicalDate,
        epochMillis = epochMillis,
        emotionName = "Focused",
        quadrant = Quadrant.HIGH_PLEASANT,
        energyScore = 4,
        pleasantnessScore = 4,
        note = note
    )
}
