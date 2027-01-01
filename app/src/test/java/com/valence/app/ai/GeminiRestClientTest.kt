package com.valence.app.ai

import com.valence.app.data.ai.GeminiHttpResponse
import com.valence.app.data.ai.GeminiJsonResult
import com.valence.app.data.ai.GeminiRestClient
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiRestClientTest {

    @Test
    fun buildRequestHeadersIncludesApiRevisionAndKey() {
        val client = GeminiRestClient()
        val headers = client.buildRequestHeaders("AIzaTestKey")
        assertEquals("application/json", headers["Content-Type"])
        assertEquals("AIzaTestKey", headers["x-goog-api-key"])
        assertEquals(GeminiRestClient.API_REVISION, headers["Api-Revision"])
    }

    @Test
    fun buildRequestJsonSetsNoStoreAndSchema() {
        val client = GeminiRestClient()
        val schema = buildJsonObject { put("type", "object") }
        val json = client.buildRequestJsonWithSchema(
            systemInstruction = "Be concise",
            userInput = "Hello",
            schema = schema,
            modelOverride = "gemini-3.5-flash-lite",
            thinkingLevel = "minimal"
        )
        assertEquals("gemini-3.5-flash-lite", json["model"]!!.jsonPrimitive.content)
        assertEquals(false, json["store"]!!.jsonPrimitive.boolean)
        assertEquals("minimal", json["generation_config"]!!.jsonObject["thinking_level"]!!.jsonPrimitive.content)
        assertEquals("application/json", json["response_format"]!!.jsonObject["mime_type"]!!.jsonPrimitive.content)
    }

    @Test
    fun extractOutputJsonHandlesMultipleStepsAndCodeFences() {
        val client = GeminiRestClient()
        val raw = """
            {
              "steps": [
                {"type": "reasoning", "content": [{"type": "text", "text": "thinking"}]},
                {"type": "model_output", "content": [{"type": "text", "text": "```json\n{\"headline\":\"Steady\","}]},
                {"type": "model_output", "content": [{"type": "text", "text": "\"question\":\"Why now?\"}\n```"}]}
              ]
            }
        """.trimIndent()
        val parsed = client.extractOutputJson(raw)
        assertNotNull(parsed)
        assertEquals("Steady", parsed!!["headline"]!!.jsonPrimitive.content)
        assertEquals("Why now?", parsed["question"]!!.jsonPrimitive.content)
    }

    @Test
    fun extractOutputJsonReturnsNullOnMalformedInput() {
        val client = GeminiRestClient()
        assertNull(client.extractOutputJson("""{"steps":[]}"""))
        assertNull(client.extractOutputJson("not valid json"))
    }

    @Test
    fun mapsHttpErrorsWithoutLeakingBody() = runBlocking {
        var code = 401
        val client = GeminiRestClient(
            transport = { _, _, _ -> GeminiHttpResponse(code, "secret server error") }
        )
        val r401 = client.generateStructuredJsonResult("key", "sys", "in", buildJsonObject {})
        assertTrue(r401 is GeminiJsonResult.Error)
        assertTrue((r401 as GeminiJsonResult.Error).message.contains("Invalid Gemini API key"))

        code = 429
        val r429 = client.generateStructuredJsonResult("key", "sys", "in", buildJsonObject {})
        assertTrue(r429 is GeminiJsonResult.Error)
        assertTrue((r429 as GeminiJsonResult.Error).message.contains("Rate limit"))

        code = 503
        val r503 = client.generateStructuredJsonResult("key", "sys", "in", buildJsonObject {})
        assertTrue(r503 is GeminiJsonResult.Error)
        assertTrue((r503 as GeminiJsonResult.Error).message.contains("503"))
    }
}
