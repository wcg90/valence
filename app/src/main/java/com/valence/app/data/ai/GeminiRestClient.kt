package com.valence.app.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class GeminiHttpResponse(
    val statusCode: Int,
    val body: String
)

sealed class GeminiJsonResult {
    data class Success(val json: JsonObject) : GeminiJsonResult()
    data class Error(val message: String, val statusCode: Int? = null) : GeminiJsonResult()
}

/**
 * Minimal stateless REST client for the Gemini Interactions API (`POST /v1/interactions`)
 * using `HttpURLConnection` and `kotlinx.serialization.json` with zero extra dependencies
 * and full pure-JVM unit test compatibility.
 */
class GeminiRestClient(
    val endpointUrl: String = DEFAULT_ENDPOINT,
    val model: String = DEFAULT_MODEL,
    private val transport: suspend (url: String, headers: Map<String, String>, body: String) -> GeminiHttpResponse? =
        ::defaultTransport
) {
    fun buildRequestHeaders(apiKey: String): Map<String, String> = mapOf(
        "Content-Type" to "application/json",
        "x-goog-api-key" to apiKey,
        "Api-Revision" to API_REVISION
    )

    fun buildRequestJsonWithSchema(
        systemInstruction: String,
        userInput: String,
        schema: JsonObject,
        modelOverride: String = model,
        thinkingLevel: String = DEFAULT_THINKING_LEVEL
    ): JsonObject = buildJsonObject {
        put("model", modelOverride)
        put("system_instruction", systemInstruction)
        put("input", userInput)
        put("store", false)
        put(
            "generation_config",
            buildJsonObject {
                put("thinking_level", thinkingLevel)
            }
        )
        put(
            "response_format",
            buildJsonObject {
                put("type", "text")
                put("mime_type", "application/json")
                put("schema", schema)
            }
        )
    }

    fun extractOutputJson(rawResponse: String): JsonObject? = runCatching {
        val root = parserJson.parseToJsonElement(rawResponse).jsonObject
        val steps = root["steps"]?.jsonArray ?: return@runCatching null
        if (steps.isEmpty()) return@runCatching null

        var endIdx = -1
        for (i in steps.lastIndex downTo 0) {
            val step = runCatching { steps[i].jsonObject }.getOrNull() ?: continue
            if (step["type"]?.jsonPrimitive?.contentOrNull == "model_output") {
                endIdx = i
                break
            }
        }
        if (endIdx < 0) return@runCatching null

        var startIdx = endIdx
        while (startIdx > 0) {
            val prev = runCatching { steps[startIdx - 1].jsonObject }.getOrNull() ?: break
            if (prev["type"]?.jsonPrimitive?.contentOrNull != "model_output") break
            startIdx -= 1
        }

        val combined = buildString {
            for (i in startIdx..endIdx) {
                val stepObj = runCatching { steps[i].jsonObject }.getOrNull() ?: continue
                val content = runCatching { stepObj["content"]?.jsonArray }.getOrNull() ?: continue
                for (element in content) {
                    val item = runCatching { element.jsonObject }.getOrNull() ?: continue
                    val type = item["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (type == "text" || (type.isEmpty() && item.containsKey("text"))) {
                        append(item["text"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    }
                }
            }
        }.trim()

        if (combined.isEmpty()) return@runCatching null
        parserJson.parseToJsonElement(stripMarkdownCodeFence(combined)).jsonObject
    }.getOrNull()

    suspend fun generateStructuredJsonResult(
        apiKey: String,
        systemInstruction: String,
        userInput: String,
        schema: JsonObject,
        modelOverride: String = model,
        thinkingLevel: String = DEFAULT_THINKING_LEVEL
    ): GeminiJsonResult {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return GeminiJsonResult.Error("Add a Gemini API key in Settings first.")
        }
        val headers = buildRequestHeaders(trimmedKey)
        val body = buildRequestJsonWithSchema(
            systemInstruction = systemInstruction,
            userInput = userInput,
            schema = schema,
            modelOverride = modelOverride,
            thinkingLevel = thinkingLevel
        ).toString()
        val response = runCatching {
            transport(endpointUrl, headers, body)
        }.getOrNull() ?: return GeminiJsonResult.Error("Network error or timeout talking to Gemini.")

        if (response.statusCode !in 200..299) {
            return GeminiJsonResult.Error(
                message = mapHttpStatusToMessage(response.statusCode),
                statusCode = response.statusCode
            )
        }
        val parsed = extractOutputJson(response.body)
            ?: return GeminiJsonResult.Error("Gemini returned an unreadable response. Try again.")
        return GeminiJsonResult.Success(parsed)
    }

    private fun stripMarkdownCodeFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        if (firstNewline < 0) return trimmed
        val lastFence = trimmed.lastIndexOf("```")
        if (lastFence <= firstNewline) return trimmed
        return trimmed.substring(firstNewline + 1, lastFence).trim()
    }

    companion object {
        const val DEFAULT_ENDPOINT = "https://generativelanguage.googleapis.com/v1/interactions"
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
        const val DEFAULT_THINKING_LEVEL = "minimal"
        const val API_REVISION = "2026-05-20"
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 30_000

        private val parserJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun mapHttpStatusToMessage(statusCode: Int): String = when (statusCode) {
            401, 403 -> "Invalid Gemini API key. Double-check your key in Settings."
            404 -> "Selected Gemini model is unavailable. Try switching models in Settings."
            429 -> "Rate limit reached — try again shortly or switch to 3.5 Flash-Lite."
            in 500..599 -> "Gemini is temporarily unavailable (HTTP $statusCode). Try again shortly."
            else -> "Gemini request failed (HTTP $statusCode)."
        }

        private suspend fun defaultTransport(
            url: String,
            headers: Map<String, String>,
            body: String
        ): GeminiHttpResponse? = withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    doOutput = true
                    useCaches = false
                    headers.forEach { (key, value) -> setRequestProperty(key, value) }
                }
                connection.outputStream.use { out ->
                    out.write(body.toByteArray(Charsets.UTF_8))
                }
                val code = connection.responseCode
                if (code in 200..299) {
                    val responseBody = connection.inputStream.use { stream ->
                        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
                    }
                    GeminiHttpResponse(code, responseBody)
                } else {
                    // Drain error stream quietly without logging headers, body, or credentials.
                    runCatching { connection.errorStream?.close() }
                    GeminiHttpResponse(code, "")
                }
            } catch (_: Throwable) {
                null
            } finally {
                connection?.disconnect()
            }
        }
    }
}
