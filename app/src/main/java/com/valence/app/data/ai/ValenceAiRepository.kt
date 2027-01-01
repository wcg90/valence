package com.valence.app.data.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.valence.app.data.local.AiCacheDao
import com.valence.app.data.local.AiCacheEntity
import com.valence.app.data.preferences.SettingsRepository
import com.valence.app.data.repository.CheckInRepository
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.HealthContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate

class ValenceAiRepository(
    context: Context,
    private val aiCacheDao: AiCacheDao,
    private val apiKeyStore: GeminiApiKeyStore,
    private val settingsRepository: SettingsRepository,
    private val checkInRepository: CheckInRepository,
    private val restClient: GeminiRestClient = GeminiRestClient(),
    private val isOnline: () -> Boolean = { hasValidatedInternet(context.applicationContext) }
) {

    fun observeWeeklyWeather(): Flow<WeeklyWeatherRecap?> =
        aiCacheDao.observeByKey(CACHE_KEY_WEEKLY_WEATHER).map { entity ->
            entity?.let {
                runCatching {
                    val obj = parserJson.parseToJsonElement(it.payloadJson).jsonObject
                    ValenceAiPromptBuilder.parseWeeklyWeather(
                        json = obj,
                        model = it.model,
                        generatedAtEpochMs = it.generatedAtEpochMs,
                        sourceCheckInCount = it.sourceCheckInCount
                    )
                }.getOrNull()
            }
        }

    fun observeNoteThemes(range: DateRangeOption): Flow<NoteThemesSynthesis?> =
        aiCacheDao.observeByKey(themesCacheKey(range)).map { entity ->
            entity?.let {
                runCatching {
                    val obj = parserJson.parseToJsonElement(it.payloadJson).jsonObject
                    ValenceAiPromptBuilder.parseNoteThemes(
                        json = obj,
                        model = it.model,
                        generatedAtEpochMs = it.generatedAtEpochMs,
                        sourceCheckInCount = it.sourceCheckInCount
                    )
                }.getOrNull()
            }
        }

    suspend fun parseQuickVent(rawText: String): ValenceAiResult<QuickVentParsedResult> {
        val clean = rawText.trim()
        if (clean.isEmpty()) {
            return ValenceAiResult.Error("Write or dictate a short note first.")
        }
        val apiKey = apiKeyStore.readKey()
            ?: return ValenceAiResult.Error("Add a Gemini API key in Settings first.")
        if (!isOnline()) {
            return ValenceAiResult.Error("No internet connection. Try again when online.")
        }

        val settings = settingsRepository.getSnapshot()
        val tags = checkInRepository.getAllTagsSnapshot()
        val prompt = ValenceAiPromptBuilder.buildQuickVentPrompt(clean, tags)

        val response = restClient.generateStructuredJsonResult(
            apiKey = apiKey,
            systemInstruction = ValenceAiPromptBuilder.QUICK_VENT_SYSTEM_INSTRUCTION,
            userInput = prompt,
            schema = ValenceAiPromptBuilder.quickVentSchema(),
            modelOverride = settings.geminiModel.modelId,
            thinkingLevel = settings.geminiModel.thinkingLevel
        )
        val json = when (response) {
            is GeminiJsonResult.Error -> return ValenceAiResult.Error(response.message)
            is GeminiJsonResult.Success -> response.json
        }
        val parsed = ValenceAiPromptBuilder.parseQuickVentResponse(
            json = json,
            existingTags = tags,
            model = settings.geminiModel.modelId
        ) ?: return ValenceAiResult.Error("Couldn't match an emotion cleanly. Try rephrasing.")

        return ValenceAiResult.Success(parsed, fromCache = false)
    }

    suspend fun generateUnpackQuestion(
        emotion: Emotion,
        tagsWho: List<String>,
        tagsWhere: List<String>,
        tagsActivity: List<String>,
        note: String,
        healthContext: HealthContext
    ): ValenceAiResult<UnpackPromptResult> {
        val apiKey = apiKeyStore.readKey()
            ?: return ValenceAiResult.Error("Add a Gemini API key in Settings first.")
        if (!isOnline()) {
            return ValenceAiResult.Error("No internet connection. Try again when online.")
        }

        val settings = settingsRepository.getSnapshot()
        val prompt = ValenceAiPromptBuilder.buildUnpackPrompt(
            emotion = emotion,
            tagsWho = tagsWho,
            tagsWhere = tagsWhere,
            tagsActivity = tagsActivity,
            note = note,
            healthContext = healthContext
        )

        val response = restClient.generateStructuredJsonResult(
            apiKey = apiKey,
            systemInstruction = ValenceAiPromptBuilder.UNPACK_SYSTEM_INSTRUCTION,
            userInput = prompt,
            schema = ValenceAiPromptBuilder.unpackSchema(),
            modelOverride = settings.geminiModel.modelId,
            thinkingLevel = settings.geminiModel.thinkingLevel
        )
        val json = when (response) {
            is GeminiJsonResult.Error -> return ValenceAiResult.Error(response.message)
            is GeminiJsonResult.Success -> response.json
        }
        val parsed = ValenceAiPromptBuilder.parseUnpackPrompt(
            json = json,
            model = settings.geminiModel.modelId
        ) ?: return ValenceAiResult.Error("Couldn't generate a follow-up question right now.")

        return ValenceAiResult.Success(parsed, fromCache = false)
    }

    suspend fun generateWeeklyWeather(
        checkIns: List<CheckIn>,
        today: LocalDate,
        forceRefresh: Boolean = false
    ): ValenceAiResult<WeeklyWeatherRecap> {
        val window = ValenceAiPromptBuilder.filterLast7Days(checkIns, today)
        if (!forceRefresh) {
            aiCacheDao.getByKey(CACHE_KEY_WEEKLY_WEATHER)?.let { cached ->
                runCatching {
                    val obj = parserJson.parseToJsonElement(cached.payloadJson).jsonObject
                    ValenceAiPromptBuilder.parseWeeklyWeather(
                        json = obj,
                        model = cached.model,
                        generatedAtEpochMs = cached.generatedAtEpochMs,
                        sourceCheckInCount = cached.sourceCheckInCount
                    )
                }.getOrNull()?.let { return ValenceAiResult.Success(it, fromCache = true) }
            }
        }
        if (window.size < ValenceAiPromptBuilder.MIN_WEEKLY_CHECKINS) {
            return ValenceAiResult.Error("Log at least ${ValenceAiPromptBuilder.MIN_WEEKLY_CHECKINS} check-ins in the last 7 days to generate a recap.")
        }
        val apiKey = apiKeyStore.readKey()
            ?: return ValenceAiResult.Error("Add a Gemini API key in Settings first.")
        if (!isOnline()) {
            return ValenceAiResult.Error("No internet connection. Try again when online.")
        }

        val settings = settingsRepository.getSnapshot()
        val prompt = ValenceAiPromptBuilder.buildWeeklyWeatherPrompt(window)
        val response = restClient.generateStructuredJsonResult(
            apiKey = apiKey,
            systemInstruction = ValenceAiPromptBuilder.WEEKLY_WEATHER_SYSTEM_INSTRUCTION,
            userInput = prompt,
            schema = ValenceAiPromptBuilder.weeklyWeatherSchema(),
            modelOverride = settings.geminiModel.modelId,
            thinkingLevel = settings.geminiModel.thinkingLevel
        )
        val json = when (response) {
            is GeminiJsonResult.Error -> return ValenceAiResult.Error(response.message)
            is GeminiJsonResult.Success -> response.json
        }
        val now = System.currentTimeMillis()
        val parsed = ValenceAiPromptBuilder.parseWeeklyWeather(
            json = json,
            model = settings.geminiModel.modelId,
            generatedAtEpochMs = now,
            sourceCheckInCount = window.size
        ) ?: return ValenceAiResult.Error("Received an incomplete recap. Try again.")

        aiCacheDao.upsert(
            AiCacheEntity(
                cacheKey = CACHE_KEY_WEEKLY_WEATHER,
                kind = KIND_WEEKLY_WEATHER,
                payloadJson = json.toString(),
                model = settings.geminiModel.modelId,
                generatedAtEpochMs = now,
                sourceCheckInCount = window.size
            )
        )
        return ValenceAiResult.Success(parsed, fromCache = false)
    }

    suspend fun generateNoteThemes(
        checkIns: List<CheckIn>,
        range: DateRangeOption,
        today: LocalDate,
        forceRefresh: Boolean = false
    ): ValenceAiResult<NoteThemesSynthesis> {
        val cacheKey = themesCacheKey(range)
        val selected = ValenceAiPromptBuilder.selectCheckInsForThemes(checkIns, range, today)
        if (!forceRefresh) {
            aiCacheDao.getByKey(cacheKey)?.let { cached ->
                runCatching {
                    val obj = parserJson.parseToJsonElement(cached.payloadJson).jsonObject
                    ValenceAiPromptBuilder.parseNoteThemes(
                        json = obj,
                        model = cached.model,
                        generatedAtEpochMs = cached.generatedAtEpochMs,
                        sourceCheckInCount = cached.sourceCheckInCount
                    )
                }.getOrNull()?.let { return ValenceAiResult.Success(it, fromCache = true) }
            }
        }
        if (selected.size < ValenceAiPromptBuilder.MIN_THEMES_CHECKINS) {
            return ValenceAiResult.Error("Need at least ${ValenceAiPromptBuilder.MIN_THEMES_CHECKINS} check-ins in ${range.label} to analyze themes.")
        }
        val apiKey = apiKeyStore.readKey()
            ?: return ValenceAiResult.Error("Add a Gemini API key in Settings first.")
        if (!isOnline()) {
            return ValenceAiResult.Error("No internet connection. Try again when online.")
        }

        val settings = settingsRepository.getSnapshot()
        val prompt = ValenceAiPromptBuilder.buildNoteThemesPrompt(selected, range)
        val response = restClient.generateStructuredJsonResult(
            apiKey = apiKey,
            systemInstruction = ValenceAiPromptBuilder.NOTE_THEMES_SYSTEM_INSTRUCTION,
            userInput = prompt,
            schema = ValenceAiPromptBuilder.noteThemesSchema(),
            modelOverride = settings.geminiModel.modelId,
            thinkingLevel = settings.geminiModel.thinkingLevel
        )
        val json = when (response) {
            is GeminiJsonResult.Error -> return ValenceAiResult.Error(response.message)
            is GeminiJsonResult.Success -> response.json
        }
        val now = System.currentTimeMillis()
        val parsed = ValenceAiPromptBuilder.parseNoteThemes(
            json = json,
            model = settings.geminiModel.modelId,
            generatedAtEpochMs = now,
            sourceCheckInCount = selected.size
        ) ?: return ValenceAiResult.Error("Received an incomplete theme analysis. Try again.")

        aiCacheDao.upsert(
            AiCacheEntity(
                cacheKey = cacheKey,
                kind = KIND_NOTE_THEMES,
                payloadJson = json.toString(),
                model = settings.geminiModel.modelId,
                generatedAtEpochMs = now,
                sourceCheckInCount = selected.size
            )
        )
        return ValenceAiResult.Success(parsed, fromCache = false)
    }

    suspend fun clearAllCache() {
        aiCacheDao.clearAll()
    }

    companion object {
        const val KIND_WEEKLY_WEATHER = "WEEKLY_WEATHER"
        const val KIND_NOTE_THEMES = "NOTE_THEMES"
        const val CACHE_KEY_WEEKLY_WEATHER = "weekly_weather"

        private val parserJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun themesCacheKey(range: DateRangeOption): String = "themes:${range.name}"

        fun hasValidatedInternet(context: Context): Boolean = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
    }
}
