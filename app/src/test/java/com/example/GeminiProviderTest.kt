package com.example

import com.example.ai.AIGenerationRequest
import com.example.ai.AIProviderException
import com.example.ai.AITurn
import com.example.ai.providers.GeminiProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeminiProviderTest {

    private val provider = GeminiProvider()

    @Test
    fun `buildRequestBody configures systemInstruction, turns, and json mimeType`() {
        val req = AIGenerationRequest(
            apiKey = "test-key",
            modelId = "gemini-2.5-flash",
            systemInstruction = "Ты мастер хроники.",
            turns = listOf(AITurn("user", "Привет"), AITurn("model", "Здравствуй")),
            temperature = 0.8f,
            topP = 0.9f,
            maxOutputTokens = 1024,
            useStructuredJson = true
        )

        val json = provider.buildRequestBody(req)
        assertEquals("Ты мастер хроники.", json.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        assertEquals(2, json.getJSONArray("contents").length())
        assertEquals("application/json", json.getJSONObject("generationConfig").getString("responseMimeType"))
    }

    @Test
    fun `parseSingleResponse extracts text and usage metadata`() {
        val raw = """
            {
              "candidates": [
                {
                  "content": { "parts": [ { "text": "Ответ модели" } ] },
                  "finishReason": "STOP"
                }
              ],
              "usageMetadata": { "promptTokenCount": 120, "candidatesTokenCount": 45 }
            }
        """.trimIndent()
        val res = provider.parseSingleResponse(raw)
        assertEquals("Ответ модели", res.rawText)
        assertEquals(120, res.promptTokens)
        assertEquals(45, res.completionTokens)
    }

    @Test
    fun `mapHttpError classifies 401 and 429 accurately`() {
        val authErr = provider.mapHttpError(401, """{"error":{"message":"API key not valid"}}""")
        assertEquals(AIProviderException.ErrorCode.INVALID_API_KEY, authErr.code)

        val rateErr = provider.mapHttpError(429, """{"error":{"message":"Quota exceeded"}}""")
        assertEquals(AIProviderException.ErrorCode.RATE_LIMITED, rateErr.code)
    }

    @Test
    fun `generate fails fast with MISSING_API_KEY when key is blank`() = runTest {
        val res = provider.generate(
            AIGenerationRequest(
                apiKey = "",
                modelId = "gemini-2.5-flash",
                systemInstruction = "",
                turns = listOf(AITurn("user", "Hi")),
                temperature = 0.7f,
                topP = 0.9f,
                maxOutputTokens = 256,
                useStructuredJson = false
            )
        )
        assertTrue(res.isFailure)
        val err = res.exceptionOrNull() as? AIProviderException
        assertEquals(AIProviderException.ErrorCode.MISSING_API_KEY, err?.code)
    }
}
