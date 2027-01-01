package com.valence.app.data.ai

import com.valence.app.domain.analytics.AnalyticsCalculator
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.catalog.EmotionCatalog
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.HealthContext
import com.valence.app.domain.model.TagCategory
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object ValenceAiPromptBuilder {

    const val MIN_WEEKLY_CHECKINS = 2
    const val MIN_THEMES_CHECKINS = 3
    const val MAX_THEMES_CHECKINS = 120

    private val localTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    private const val TONE_GUIDE =
        "Tone: grounded, concise, observational coach. Plain English backed by actual numbers, tags, and brief note details. " +
            "No therapy-speak, no toxic positivity, no unsolicited diagnoses or medical claims."

    const val QUICK_VENT_SYSTEM_INSTRUCTION =
        "You map a brief personal mood note into one exact emotion from the provided Valence 36-emotion catalog, " +
            "plus 2 plausible runner-up emotions from the same catalog. " +
            "Match ONLY existing tags from the user's Who/Where/Activity lists inside matched_* arrays. " +
            "Put genuinely useful new people, places, or activities mentioned in the text (not already in the user's lists) " +
            "into suggested_new_tags (at most 3). " +
            "$TONE_GUIDE Return only valid JSON matching the schema."

    const val UNPACK_SYSTEM_INSTRUCTION =
        "You ask ONE sharp, grounded follow-up question (<= 140 characters) to help the user unpack a single mood check-in. " +
            "Base it concretely on their emotion, tags, note, and health context (sleep, HRV, alcohol, steps) if relevant. " +
            "Avoid vague clichés like 'How does that make you feel?'. " +
            "$TONE_GUIDE Return only valid JSON matching the schema."

    const val WEEKLY_WEATHER_SYSTEM_INSTRUCTION =
        "You write a concise Weekly Emotional Weather Recap for the user's last 7 days of Valence check-ins. " +
            "Summarize emotional trajectory, contrast energy boosters vs drainers, and offer 1-2 grounded, concrete takeaways. " +
            "$TONE_GUIDE Return only valid JSON matching the schema."

    const val NOTE_THEMES_SYSTEM_INSTRUCTION =
        "You mine a user's free-text Valence check-in notes alongside tags, timestamps, and Health Connect context " +
            "(sleep, HRV, RHR, steps, alcohol) to surface narrative triggers that pure numeric charts miss. " +
            "Reference concrete patterns and short phrases from their notes, highlight body-mind links only when supported by the data, " +
            "and propose ONE low-friction experiment to try next. " +
            "$TONE_GUIDE Return only valid JSON matching the schema."

    // --- Schemas ---

    fun quickVentSchema(): JsonObject = buildJsonObject {
        put("type", "object")
        put(
            "properties",
            buildJsonObject {
                put("primary_emotion", stringProp("Exact emotion name from the provided Valence catalog"))
                put("runner_up_emotions", stringArrayProp("2 other plausible emotion names from the catalog"))
                put("matched_who", stringArrayProp("Exact matches from existing Who tags only"))
                put("matched_where", stringArrayProp("Exact matches from existing Where tags only"))
                put("matched_activity", stringArrayProp("Exact matches from existing Activity tags only"))
                put(
                    "suggested_new_tags",
                    buildJsonObject {
                        put("type", "array")
                        put(
                            "items",
                            buildJsonObject {
                                put("type", "object")
                                put(
                                    "properties",
                                    buildJsonObject {
                                        put(
                                            "category",
                                            buildJsonObject {
                                                put("type", "string")
                                                put("enum", buildJsonArray { add("WHO"); add("WHERE"); add("ACTIVITY") })
                                            }
                                        )
                                        put("name", stringProp("Short 1-2 word tag name, title case"))
                                    }
                                )
                                put("required", buildJsonArray { add("category"); add("name") })
                                put("additionalProperties", false)
                            }
                        )
                    }
                )
                put("summary", stringProp("Crisp 1-sentence plain-English read (<= 110 chars)"))
            }
        )
        put(
            "required",
            buildJsonArray {
                add("primary_emotion")
                add("runner_up_emotions")
                add("matched_who")
                add("matched_where")
                add("matched_activity")
                add("suggested_new_tags")
                add("summary")
            }
        )
        put("additionalProperties", false)
    }

    fun unpackSchema(): JsonObject = buildJsonObject {
        put("type", "object")
        put(
            "properties",
            buildJsonObject {
                put("question", stringProp("One sharp, concrete follow-up question (<= 140 chars)"))
                put("angle_tag", stringProp("Short 1-2 word focus label like 'Root Cause' or 'Sleep Link'"))
            }
        )
        put("required", buildJsonArray { add("question"); add("angle_tag") })
        put("additionalProperties", false)
    }

    fun weeklyWeatherSchema(): JsonObject = buildJsonObject {
        put("type", "object")
        put(
            "properties",
            buildJsonObject {
                put("headline", stringProp("Short 4-9 word weather headline for the week"))
                put("weather_summary", stringProp("2-3 crisp sentences capturing the week's emotional shifts"))
                put("energy_boosters", stringArrayProp("Up to 3 concrete patterns/tags that lifted mood or energy"))
                put("energy_drainers", stringArrayProp("Up to 3 concrete patterns/tags that dragged mood or energy"))
                put("takeaways", stringArrayProp("1-2 practical, grounded observations for next week"))
            }
        )
        put(
            "required",
            buildJsonArray {
                add("headline")
                add("weather_summary")
                add("energy_boosters")
                add("energy_drainers")
                add("takeaways")
            }
        )
        put("additionalProperties", false)
    }

    fun noteThemesSchema(): JsonObject = buildJsonObject {
        put("type", "object")
        put(
            "properties",
            buildJsonObject {
                put("headline", stringProp("Punchy one-line synthesis of the main pattern (<= 80 chars)"))
                put(
                    "narrative_triggers",
                    buildJsonObject {
                        put("type", "array")
                        put(
                            "items",
                            buildJsonObject {
                                put("type", "object")
                                put(
                                    "properties",
                                    buildJsonObject {
                                        put("theme", stringProp("Short 2-5 word theme title"))
                                        put("pattern", stringProp("1-2 concise sentences describing what triggers what"))
                                        put("evidence", stringProp("Short grounding note referencing counts, tags, or note snippets"))
                                    }
                                )
                                put("required", buildJsonArray { add("theme"); add("pattern"); add("evidence") })
                                put("additionalProperties", false)
                            }
                        )
                    }
                )
                put("body_mind_links", stringArrayProp("Up to 3 grounded observations connecting notes with sleep, HRV, RHR, steps, or alcohol"))
                put("experiment_idea", stringProp("1 concrete, low-friction experiment worth testing"))
            }
        )
        put(
            "required",
            buildJsonArray {
                add("headline")
                add("narrative_triggers")
                add("body_mind_links")
                add("experiment_idea")
            }
        )
        put("additionalProperties", false)
    }

    // --- Prompt Builders ---

    fun buildQuickVentPrompt(
        rawText: String,
        existingTags: List<CustomTag>
    ): String = buildString {
        appendLine("Analyze this brief check-in note:")
        appendLine("\"${rawText.trim()}\"")
        appendLine()
        appendLine("## Valence Emotion Catalog (choose exact names only)")
        EmotionCatalog.allEmotions.forEach { e ->
            appendLine("- ${e.name} [${e.quadrant.shortLabel}, P=${e.pleasantness}/6, E=${e.energy}/6]: ${e.description}")
        }
        appendLine()
        appendLine("## Existing User Tags (match exact names into matched_* arrays)")
        TagCategory.entries.forEach { cat ->
            val names = existingTags.filter { it.category == cat }.map { it.name }.distinct()
            appendLine("${cat.name}: ${if (names.isEmpty()) "(none)" else names.joinToString(", ")}")
        }
    }.trim()

    fun buildUnpackPrompt(
        emotion: Emotion,
        tagsWho: List<String>,
        tagsWhere: List<String>,
        tagsActivity: List<String>,
        note: String,
        healthContext: HealthContext
    ): String = buildString {
        appendLine("Check-in: ${emotion.name} (${emotion.quadrant.label}, Pleasantness ${emotion.pleasantness}/6, Energy ${emotion.energy}/6)")
        val tagSummary = buildList {
            if (tagsWho.isNotEmpty()) add("Who=${tagsWho.joinToString(", ")}")
            if (tagsWhere.isNotEmpty()) add("Where=${tagsWhere.joinToString(", ")}")
            if (tagsActivity.isNotEmpty()) add("Activity=${tagsActivity.joinToString(", ")}")
        }
        if (tagSummary.isNotEmpty()) appendLine("Tags: ${tagSummary.joinToString(" | ")}")
        val hc = formatHealthInline(healthContext)
        if (hc.isNotEmpty()) appendLine("Health context: $hc")
        if (note.isNotBlank()) {
            appendLine("Note: \"${note.trim()}\"")
        } else {
            appendLine("Note: (empty)")
        }
        appendLine()
        appendLine("Write one sharp, grounded follow-up question to help unpack this check-in.")
    }.trim()

    fun filterLast7Days(checkIns: List<CheckIn>, today: LocalDate): List<CheckIn> {
        val cutoff = today.minusDays(6)
        return checkIns.filter { c ->
            val d = runCatching { LocalDate.parse(c.logicalDate) }.getOrNull() ?: return@filter false
            !d.isBefore(cutoff) && !d.isAfter(today)
        }.sortedBy { it.epochMillis }
    }

    fun selectCheckInsForThemes(
        checkIns: List<CheckIn>,
        range: DateRangeOption,
        today: LocalDate,
        maxCount: Int = MAX_THEMES_CHECKINS
    ): List<CheckIn> {
        val cutoff = range.days?.let { today.minusDays(it - 1) }
        val inRange = checkIns.filter { c ->
            if (cutoff == null) return@filter true
            val d = runCatching { LocalDate.parse(c.logicalDate) }.getOrNull() ?: return@filter false
            !d.isBefore(cutoff) && !d.isAfter(today)
        }
        if (inRange.size <= maxCount) return inRange.sortedBy { it.epochMillis }
        // Prioritize check-ins carrying notes or tags so qualitative synthesis sees the richest signal.
        return inRange
            .sortedWith(
                compareByDescending<CheckIn> { !it.note.isNullOrBlank() }
                    .thenByDescending { it.tagsWho.size + it.tagsWhere.size + it.tagsActivity.size }
                    .thenByDescending { it.epochMillis }
            )
            .take(maxCount)
            .sortedBy { it.epochMillis }
    }

    fun buildWeeklyWeatherPrompt(checkIns: List<CheckIn>): String =
        buildCheckInsDigest("Last 7 Days Emotional Weather", checkIns)

    fun buildNoteThemesPrompt(checkIns: List<CheckIn>, range: DateRangeOption): String =
        buildCheckInsDigest("Note & Trigger Themes (${range.label})", checkIns)

    private fun buildCheckInsDigest(title: String, checkIns: List<CheckIn>): String = buildString {
        val breakdown = AnalyticsCalculator.computeQuadrantBreakdown(checkIns)
        val avgP = if (checkIns.isEmpty()) 0.0 else checkIns.map { it.pleasantnessScore }.average()
        val avgE = if (checkIns.isEmpty()) 0.0 else checkIns.map { it.energyScore }.average()
        val withNotes = checkIns.count { !it.note.isNullOrBlank() }

        appendLine("# $title")
        appendLine(
            String.format(
                Locale.US,
                "Check-ins: %d (%d with notes) | Mean P: %.2f/6 | Mean E: %.2f/6",
                checkIns.size,
                withNotes,
                avgP,
                avgE
            )
        )
        val slicesText = breakdown.slices.joinToString(" · ") { s ->
            String.format(Locale.US, "%s %.0f%% (%d)", s.quadrant.shortLabel, s.percentage, s.count)
        }
        if (slicesText.isNotEmpty()) appendLine("Quadrants: $slicesText")
        appendLine()
        appendLine("Entries (date time | emotion P/E | tags | health | note):")
        checkIns.forEach { c ->
            val time = formatLocalTime(c)
            val tags = listOfNotNull(
                c.tagsWho.takeIf { it.isNotEmpty() }?.joinToString("/"),
                c.tagsWhere.takeIf { it.isNotEmpty() }?.joinToString("/"),
                c.tagsActivity.takeIf { it.isNotEmpty() }?.joinToString("/")
            ).joinToString(", ")
            val hc = formatHealthInline(c.healthContext)
            val note = c.note?.trim()?.replace('\n', ' ')?.take(220).orEmpty()
            val parts = buildList {
                add("${c.logicalDate} $time")
                add("${c.emotionName} ${c.pleasantnessScore}/${c.energyScore}")
                if (tags.isNotEmpty()) add("tags:$tags")
                if (hc.isNotEmpty()) add(hc)
                if (note.isNotEmpty()) add("note:\"$note\"")
            }
            appendLine("- ${parts.joinToString(" | ")}")
        }
    }.trim()

    // --- Parsers ---

    fun parseQuickVentResponse(
        json: JsonObject,
        existingTags: List<CustomTag>,
        model: String
    ): QuickVentParsedResult? {
        val rawPrimary = json.optString("primary_emotion")
        val primary = EmotionCatalog.byName(rawPrimary) ?: return null
        val runnerUps = json.optStringList("runner_up_emotions")
            .mapNotNull { EmotionCatalog.byName(it) }
            .filter { it.name != primary.name }
            .distinctBy { it.name }
            .take(2)

        val existingByCategory = TagCategory.entries.associateWith { cat ->
            existingTags.filter { it.category == cat }
                .associateBy { it.name.trim().lowercase(Locale.ROOT) }
        }
        val allExistingLower = existingTags.map { it.name.trim().lowercase(Locale.ROOT) }.toSet()

        fun filterMatched(cat: TagCategory, key: String): List<String> {
            val lookup = existingByCategory[cat].orEmpty()
            return json.optStringList(key)
                .mapNotNull { lookup[it.trim().lowercase(Locale.ROOT)]?.name }
                .distinct()
        }

        val matchedWho = filterMatched(TagCategory.WHO, "matched_who")
        val matchedWhere = filterMatched(TagCategory.WHERE, "matched_where")
        val matchedActivity = filterMatched(TagCategory.ACTIVITY, "matched_activity")

        val seenSuggested = mutableSetOf<String>()
        val suggestedNew = buildList {
            val arr = runCatching { json["suggested_new_tags"]?.jsonArray }.getOrNull() ?: return@buildList
            for (el in arr) {
                val obj = runCatching { el.jsonObject }.getOrNull() ?: continue
                val cat = runCatching { TagCategory.valueOf(obj.optString("category").uppercase(Locale.ROOT)) }
                    .getOrNull() ?: continue
                val cleanName = obj.optString("name").trim()
                val lower = cleanName.lowercase(Locale.ROOT)
                if (cleanName.isEmpty() || lower in allExistingLower || !seenSuggested.add(lower)) continue
                add(SuggestedNewTag(category = cat, name = cleanName))
                if (size >= 3) break
            }
        }

        val summary = json.optString("summary").ifEmpty { "Suggested ${primary.name} (${primary.quadrant.shortLabel})." }
        return QuickVentParsedResult(
            primaryEmotion = primary,
            runnerUpEmotions = runnerUps,
            matchedWho = matchedWho,
            matchedWhere = matchedWhere,
            matchedActivity = matchedActivity,
            suggestedNewTags = suggestedNew,
            summary = summary,
            model = model
        )
    }

    fun parseUnpackPrompt(json: JsonObject, model: String): UnpackPromptResult? {
        val question = json.optString("question").trim()
        if (question.isEmpty()) return null
        val angleTag = json.optString("angle_tag").trim().ifEmpty { "Reflection" }
        return UnpackPromptResult(question = question, angleTag = angleTag, model = model)
    }

    fun parseWeeklyWeather(
        json: JsonObject,
        model: String,
        generatedAtEpochMs: Long,
        sourceCheckInCount: Int
    ): WeeklyWeatherRecap? {
        val headline = json.optString("headline").trim()
        val summary = json.optString("weather_summary").trim()
        if (headline.isEmpty() || summary.isEmpty()) return null
        return WeeklyWeatherRecap(
            headline = headline,
            weatherSummary = summary,
            energyBoosters = json.optStringList("energy_boosters").take(3),
            energyDrainers = json.optStringList("energy_drainers").take(3),
            takeaways = json.optStringList("takeaways").take(3),
            model = model,
            generatedAtEpochMs = generatedAtEpochMs,
            sourceCheckInCount = sourceCheckInCount
        )
    }

    fun parseNoteThemes(
        json: JsonObject,
        model: String,
        generatedAtEpochMs: Long,
        sourceCheckInCount: Int
    ): NoteThemesSynthesis? {
        val headline = json.optString("headline").trim()
        if (headline.isEmpty()) return null
        val triggers = buildList {
            val arr = runCatching { json["narrative_triggers"]?.jsonArray }.getOrNull() ?: return@buildList
            for (el in arr) {
                val obj = runCatching { el.jsonObject }.getOrNull() ?: continue
                val theme = obj.optString("theme").trim()
                val pattern = obj.optString("pattern").trim()
                val evidence = obj.optString("evidence").trim()
                if (theme.isNotEmpty() && pattern.isNotEmpty()) {
                    add(NarrativeTrigger(theme = theme, pattern = pattern, evidence = evidence))
                }
            }
        }
        val experiment = json.optString("experiment_idea").trim()
        return NoteThemesSynthesis(
            headline = headline,
            narrativeTriggers = triggers,
            bodyMindLinks = json.optStringList("body_mind_links").take(3),
            experimentIdea = experiment,
            model = model,
            generatedAtEpochMs = generatedAtEpochMs,
            sourceCheckInCount = sourceCheckInCount
        )
    }

    // --- Helpers ---

    private fun stringProp(description: String): JsonObject = buildJsonObject {
        put("type", "string")
        put("description", description)
    }

    private fun stringArrayProp(description: String): JsonObject = buildJsonObject {
        put("type", "array")
        put("items", buildJsonObject { put("type", "string") })
        put("description", description)
    }

    private fun JsonObject.optString(key: String): String =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull()?.trim().orEmpty()

    private fun JsonObject.optStringList(key: String): List<String> = buildList {
        val arr: JsonArray = runCatching { this@optStringList[key]?.jsonArray }.getOrNull() ?: return@buildList
        for (el in arr) {
            val text = runCatching { el.jsonPrimitive.contentOrNull }.getOrNull()?.trim().orEmpty()
            if (text.isNotEmpty()) add(text)
        }
    }

    private fun formatLocalTime(checkIn: CheckIn): String = runCatching {
        Instant.parse(checkIn.timestampUtc)
            .atOffset(ZoneOffset.of(checkIn.timezoneOffset))
            .format(localTimeFormatter)
    }.getOrDefault("")

    private fun formatHealthInline(hc: HealthContext): String = buildList {
        hc.sleepDurationMinutes?.let {
            add(String.format(Locale.US, "sleep=%.1fh", it / 60.0))
        }
        hc.hrvRmssdMs?.let {
            add(String.format(Locale.US, "hrv=%.0fms", it))
        }
        hc.restingHrBpm?.let { add("rhr=${it}bpm") }
        hc.stepsToday?.let { add("steps=$it") }
        hc.drinksToday?.let { add("drinks_today=$it") }
        hc.drinksYesterday?.let { add("drinks_prev=$it") }
    }.joinToString(" ")
}
