package com.example.ai.providers

import com.example.ai.AIModelDescriptor
import com.example.ai.AIProvider
import com.example.ai.AIProviderException
import com.example.ai.AIRawResponse
import com.example.ai.AIStreamEvent
import com.example.ai.AIGenerationRequest
import com.example.core.model.AIProviderId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class GeminiProvider(
    private val client: OkHttpClient = defaultHttpClient(),
    private val baseUrl: String = DEFAULT_BASE_URL
) : AIProvider {

    override val id: String = AIProviderId.GEMINI.id
    override val displayName: String = AIProviderId.GEMINI.displayName

    override fun availableModels(): List<AIModelDescriptor> = MODELS

    override fun getModelDescriptor(modelId: String): AIModelDescriptor {
        return MODELS.firstOrNull { it.id == modelId } ?: MODELS.first()
    }

    override suspend fun generate(request: AIGenerationRequest): Result<AIRawResponse> =
        withContext(Dispatchers.IO) {
            if (request.apiKey.isBlank()) {
                return@withContext Result.failure(
                    AIProviderException(
                        AIProviderException.ErrorCode.MISSING_API_KEY,
                        "API-ключ Gemini не указан для этой сессии."
                    )
                )
            }
            val url = "$baseUrl/v1beta/models/${request.modelId}:generateContent"
            val bodyJson = buildRequestBody(request)
            val httpRequest = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", request.apiKey.trim())
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            try {
                client.newCall(httpRequest).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(mapHttpError(response.code, rawBody))
                    }
                    val parsed = parseSingleResponse(rawBody)
                    Result.success(parsed)
                }
            } catch (io: IOException) {
                Result.failure(
                    AIProviderException(
                        AIProviderException.ErrorCode.NETWORK_OFFLINE,
                        "Сетевая ошибка или нет подключения к интернету: ${io.localizedMessage ?: "IOException"}",
                        cause = io
                    )
                )
            } catch (e: AIProviderException) {
                Result.failure(e)
            } catch (e: Exception) {
                Result.failure(
                    AIProviderException(
                        AIProviderException.ErrorCode.UNKNOWN,
                        e.localizedMessage ?: "Неизвестная ошибка Gemini API",
                        cause = e
                    )
                )
            }
        }

    override fun streamGenerate(request: AIGenerationRequest): Flow<AIStreamEvent> = flow {
        if (request.apiKey.isBlank()) {
            emit(
                AIStreamEvent.Error(
                    AIProviderException(
                        AIProviderException.ErrorCode.MISSING_API_KEY,
                        "API-ключ Gemini не указан для этой сессии."
                    )
                )
            )
            return@flow
        }

        val url = "$baseUrl/v1beta/models/${request.modelId}:streamGenerateContent?alt=sse"
        val bodyJson = buildRequestBody(request)
        val httpRequest = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", request.apiKey.trim())
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            client.newCall(httpRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string().orEmpty()
                    emit(AIStreamEvent.Error(mapHttpError(response.code, errorBody)))
                    return@use
                }
                val stream = response.body?.byteStream()
                if (stream == null) {
                    emit(
                        AIStreamEvent.Error(
                            AIProviderException(
                                AIProviderException.ErrorCode.SAFETY_OR_EMPTY,
                                "Пустой поток ответа от Gemini."
                            )
                        )
                    )
                    return@use
                }

                val accumulated = StringBuilder()
                var promptTokens = 0
                var completionTokens = 0
                val reader = BufferedReader(InputStreamReader(stream, Charsets.UTF_8))
                val eventData = StringBuilder()

                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val currentLine = line ?: break
                    if (currentLine.startsWith("data:")) {
                        val payload = currentLine.removePrefix("data:").trim()
                        if (payload != "[DONE]") {
                            eventData.append(payload)
                        }
                    } else if (currentLine.isBlank() && eventData.isNotEmpty()) {
                        val jsonStr = eventData.toString()
                        eventData.clear()
                        val chunkResult = extractChunkTextAndUsage(jsonStr)
                        if (chunkResult.text.isNotEmpty()) {
                            accumulated.append(chunkResult.text)
                            emit(AIStreamEvent.Delta(chunkResult.text, accumulated.toString()))
                        }
                        if (chunkResult.promptTokens > 0) promptTokens = chunkResult.promptTokens
                        if (chunkResult.completionTokens > 0) completionTokens = chunkResult.completionTokens
                    }
                }

                if (eventData.isNotEmpty()) {
                    val chunkResult = extractChunkTextAndUsage(eventData.toString())
                    if (chunkResult.text.isNotEmpty()) {
                        accumulated.append(chunkResult.text)
                        emit(AIStreamEvent.Delta(chunkResult.text, accumulated.toString()))
                    }
                    if (chunkResult.promptTokens > 0) promptTokens = chunkResult.promptTokens
                    if (chunkResult.completionTokens > 0) completionTokens = chunkResult.completionTokens
                }

                if (accumulated.isEmpty()) {
                    emit(
                        AIStreamEvent.Error(
                            AIProviderException(
                                AIProviderException.ErrorCode.SAFETY_OR_EMPTY,
                                "Модель вернула пустой ответ. Попробуйте изменить формулировку или параметры."
                            )
                        )
                    )
                } else {
                    emit(
                        AIStreamEvent.Completed(
                            AIRawResponse(
                                rawText = accumulated.toString(),
                                promptTokens = promptTokens,
                                completionTokens = completionTokens
                            )
                        )
                    )
                }
            }
        } catch (io: IOException) {
            emit(
                AIStreamEvent.Error(
                    AIProviderException(
                        AIProviderException.ErrorCode.NETWORK_OFFLINE,
                        "Сетевая ошибка или отсутствует интернет: ${io.localizedMessage ?: "IOException"}",
                        cause = io
                    )
                )
            )
        } catch (e: Exception) {
            emit(
                AIStreamEvent.Error(
                    AIProviderException(
                        AIProviderException.ErrorCode.UNKNOWN,
                        e.localizedMessage ?: "Ошибка потоковой генерации",
                        cause = e
                    )
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    internal fun buildRequestBody(request: AIGenerationRequest): JSONObject {
        val descriptor = getModelDescriptor(request.modelId)
        val root = JSONObject()

        if (request.systemInstruction.isNotBlank()) {
            root.put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", request.systemInstruction))
                )
            )
        }

        val contentsArray = JSONArray()
        request.turns.forEach { turn ->
            val role = if (turn.role == "model") "model" else "user"
            contentsArray.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
            )
        }
        root.put("contents", contentsArray)

        val genConfig = JSONObject().apply {
            put("temperature", request.temperature.coerceIn(descriptor.minTemperature, descriptor.maxTemperature).toDouble())
            if (descriptor.supportsTopP) {
                put("topP", request.topP.coerceIn(0.05f, 1.0f).toDouble())
            }
            put("maxOutputTokens", request.maxOutputTokens.coerceIn(64, descriptor.maxOutputTokens))
            if (request.useStructuredJson && descriptor.supportsStructuredJson) {
                put("responseMimeType", "application/json")
            }
        }
        root.put("generationConfig", genConfig)
        return root
    }

    internal fun parseSingleResponse(rawBody: String): AIRawResponse {
        val root = JSONObject(rawBody)
        val candidates = root.optJSONArray("candidates")
            ?: throw AIProviderException(
                AIProviderException.ErrorCode.SAFETY_OR_EMPTY,
                "Ответ Gemini не содержит вариантов текста."
            )
        if (candidates.length() == 0) {
            throw AIProviderException(
                AIProviderException.ErrorCode.SAFETY_OR_EMPTY,
                "Модель не сгенерировала текст (возможно, сработал фильтр безопасности)."
            )
        }
        val first = candidates.getJSONObject(0)
        val content = first.optJSONObject("content")
        val parts = content?.optJSONArray("parts")
        val text = buildString {
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
                }
            }
        }
        if (text.isBlank()) {
            val finishReason = first.optString("finishReason", "UNKNOWN")
            throw AIProviderException(
                AIProviderException.ErrorCode.SAFETY_OR_EMPTY,
                "Пустой ответ от модели (finishReason=$finishReason)."
            )
        }
        val usage = root.optJSONObject("usageMetadata")
        return AIRawResponse(
            rawText = text,
            promptTokens = usage?.optInt("promptTokenCount", 0) ?: 0,
            completionTokens = usage?.optInt("candidatesTokenCount", 0) ?: 0
        )
    }

    private data class ChunkResult(
        val text: String,
        val promptTokens: Int,
        val completionTokens: Int
    )

    private fun extractChunkTextAndUsage(jsonStr: String): ChunkResult {
        return runCatching {
            val root = JSONObject(jsonStr)
            val candidates = root.optJSONArray("candidates")
            val text = if (candidates != null && candidates.length() > 0) {
                val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
                buildString {
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
                        }
                    }
                }
            } else ""
            val usage = root.optJSONObject("usageMetadata")
            ChunkResult(
                text = text,
                promptTokens = usage?.optInt("promptTokenCount", 0) ?: 0,
                completionTokens = usage?.optInt("candidatesTokenCount", 0) ?: 0
            )
        }.getOrDefault(ChunkResult("", 0, 0))
    }

    internal fun mapHttpError(statusCode: Int, rawBody: String): AIProviderException {
        val apiMessage = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message", "").orEmpty()
        }.getOrDefault("")

        val (code, fallback) = when (statusCode) {
            401, 403 -> AIProviderException.ErrorCode.INVALID_API_KEY to "Неверный или отклонённый API-ключ Gemini."
            429 -> AIProviderException.ErrorCode.RATE_LIMITED to "Превышен лимит запросов (Rate Limit). Подождите немного."
            400 -> AIProviderException.ErrorCode.BAD_REQUEST to "Некорректный запрос к модели."
            in 500..599 -> AIProviderException.ErrorCode.SERVER_ERROR to "Временная ошибка сервера Gemini ($statusCode)."
            else -> AIProviderException.ErrorCode.UNKNOWN to "Ошибка API ($statusCode)."
        }
        val finalMsg = if (apiMessage.isNotBlank()) "$fallback ($apiMessage)" else fallback
        return AIProviderException(code = code, message = finalMsg, httpStatus = statusCode)
    }

    companion object {
        private const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        val MODELS = listOf(
            AIModelDescriptor(
                id = "gemini-2.5-flash",
                displayName = "Gemini 2.5 Flash",
                contextWindowTokens = 1_048_576,
                maxOutputTokens = 65_536,
                supportsStreaming = true,
                supportsStructuredJson = true,
                supportsTopP = true,
                description = "Быстрая и выразительная модель с окном 1M токенов и JSON-схемой."
            ),
            AIModelDescriptor(
                id = "gemini-2.5-pro",
                displayName = "Gemini 2.5 Pro",
                contextWindowTokens = 1_048_576,
                maxOutputTokens = 65_536,
                supportsStreaming = true,
                supportsStructuredJson = true,
                supportsTopP = true,
                description = "Глубокое литературное повествование и сложная логика мира."
            ),
            AIModelDescriptor(
                id = "gemini-2.5-flash-lite",
                displayName = "Gemini 2.5 Flash-Lite",
                contextWindowTokens = 1_048_576,
                maxOutputTokens = 65_536,
                supportsStreaming = true,
                supportsStructuredJson = true,
                supportsTopP = true,
                description = "Максимально быстрая экономичная модель."
            ),
            AIModelDescriptor(
                id = "gemini-2.0-flash",
                displayName = "Gemini 2.0 Flash",
                contextWindowTokens = 1_048_576,
                maxOutputTokens = 8_192,
                supportsStreaming = true,
                supportsStructuredJson = true,
                supportsTopP = true,
                description = "Стабильная классическая модель с окном 1M токенов."
            )
        )
    }
}
