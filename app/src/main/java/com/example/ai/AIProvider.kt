package com.example.ai

import kotlinx.coroutines.flow.Flow

data class AIModelDescriptor(
    val id: String,
    val displayName: String,
    val contextWindowTokens: Int,
    val maxOutputTokens: Int,
    val supportsStreaming: Boolean,
    val supportsStructuredJson: Boolean,
    val supportsTopP: Boolean,
    val minTemperature: Float = 0f,
    val maxTemperature: Float = 2f,
    val description: String = ""
)

data class AITurn(
    val role: String, // "user" or "model"
    val text: String
)

data class AIGenerationRequest(
    val apiKey: String,
    val modelId: String,
    val systemInstruction: String,
    val turns: List<AITurn>,
    val temperature: Float,
    val topP: Float,
    val maxOutputTokens: Int,
    val useStructuredJson: Boolean,
    val jsonSchema: Map<String, Any>? = null
)

data class AIRawResponse(
    val rawText: String,
    val promptTokens: Int = 0,
    val completionTokens: Int = 0
)

sealed interface AIStreamEvent {
    data class Delta(val chunk: String, val accumulated: String) : AIStreamEvent
    data class Completed(val response: AIRawResponse) : AIStreamEvent
    data class Error(val error: AIProviderException) : AIStreamEvent
}

class AIProviderException(
    val code: ErrorCode,
    override val message: String,
    val httpStatus: Int? = null,
    cause: Throwable? = null
) : Exception(message, cause) {
    enum class ErrorCode {
        MISSING_API_KEY,
        INVALID_API_KEY,
        RATE_LIMITED,
        NETWORK_OFFLINE,
        SERVER_ERROR,
        SAFETY_OR_EMPTY,
        BAD_REQUEST,
        UNKNOWN
    }
}

interface AIProvider {
    val id: String
    val displayName: String
    fun availableModels(): List<AIModelDescriptor>
    fun getModelDescriptor(modelId: String): AIModelDescriptor
    suspend fun generate(request: AIGenerationRequest): Result<AIRawResponse>
    fun streamGenerate(request: AIGenerationRequest): Flow<AIStreamEvent>
}
