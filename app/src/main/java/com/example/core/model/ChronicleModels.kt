package com.example.core.model

import com.squareup.moshi.JsonClass

enum class AppLanguage(val code: String, val displayName: String) {
    RU("ru", "Русский"),
    EN("en", "English")
}

enum class SessionStatus {
    ACTIVE,
    PAUSED,
    ARCHIVED
}

enum class ResponseLength(val tokenHint: Int, val labelRu: String, val labelEn: String) {
    SHORT(280, "Короткий", "Short"),
    MEDIUM(650, "Средний", "Medium"),
    LONG(1200, "Длинный", "Long"),
    ADAPTIVE(900, "Адаптивный", "Adaptive")
}

enum class MessageRole {
    USER,
    MODEL,
    SYSTEM_NOTE
}

enum class WorldEventType {
    CONFIRMED,
    BACKGROUND,
    RUMOR
}

enum class AIProviderId(val id: String, val displayName: String) {
    GEMINI("gemini", "Google Gemini API")
}

@JsonClass(generateAdapter = true)
data class GenerationConfig(
    val providerId: String = AIProviderId.GEMINI.id,
    val modelId: String = "gemini-2.5-flash",
    val temperature: Float = 0.85f,
    val topP: Float = 0.92f,
    val maxOutputTokens: Int = 2048,
    val useStructuredJson: Boolean = true,
    val streamingEnabled: Boolean = true,
    val responseLength: ResponseLength = ResponseLength.ADAPTIVE,
    val contextTokenLimit: Int = 32768
)

@JsonClass(generateAdapter = true)
data class Session(
    val id: String,
    val title: String,
    val worldName: String,
    val worldSummary: String,
    val openingSituation: String,
    val status: SessionStatus = SessionStatus.ACTIVE,
    val activeBranchId: String = "main",
    val branchName: String = "Основная ветка",
    val lastMessagePreview: String = "",
    val draftInput: String = "",
    val totalPlayTimeMinutes: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val generationConfig: GenerationConfig = GenerationConfig()
)

@JsonClass(generateAdapter = true)
data class CustomStat(
    val id: String,
    val sessionId: String,
    val name: String,
    val value: Int,
    val min: Int = 0,
    val max: Int = 100
)

@JsonClass(generateAdapter = true)
data class CharacterProfile(
    val id: String,
    val sessionId: String,
    val name: String,
    val age: String = "",
    val appearance: String = "",
    val origin: String = "",
    val biography: String = "",
    val avatarUri: String? = null,
    // Personality
    val traits: String = "",
    val temperament: String = "",
    val psychology: String = "",
    val behavior: String = "",
    val emotionalTraits: String = "",
    val speechStyle: String = "",
    // Relationships
    val attitudeToUser: String = "",
    val trustSummary: String = "",
    val affectionSummary: String = "",
    val conflicts: String = "",
    val npcRelationsSummary: String = "",
    // Abilities
    val abilities: String = "",
    val skills: String = "",
    val strengths: String = "",
    // Instructions
    val extraInstructions: String = "",
    val behaviorRules: String = "",
    val restrictions: String = ""
)

@JsonClass(generateAdapter = true)
data class Message(
    val id: String,
    val sessionId: String,
    val branchId: String = "main",
    val role: MessageRole,
    val content: String,
    val sequenceOrder: Int,
    val worldChangeRecordId: String? = null,
    val tokenEstimate: Int = 0,
    val isEdited: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class WorldState(
    val sessionId: String,
    val worldName: String,
    val overview: String,
    val worldTime: String = "День 1, Вечер",
    val atmosphere: String = "",
    val activePlotSummary: String = "",
    val compressedHistorySummary: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class WorldEvent(
    val id: String,
    val sessionId: String,
    val worldDate: String,
    val type: WorldEventType,
    val title: String,
    val description: String,
    val source: String,
    val relatedEntities: List<String> = emptyList(),
    val isResolved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class Npc(
    val id: String,
    val sessionId: String,
    val name: String,
    val role: String,
    val status: String,
    val relationshipToUser: String,
    val relationshipToHero: String,
    val notes: String = "",
    val trustLevel: Int = 50,
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class LocationInfo(
    val id: String,
    val sessionId: String,
    val name: String,
    val description: String,
    val currentState: String,
    val activeEventsNote: String = "",
    val isCurrent: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class TimelineEntry(
    val id: String,
    val sessionId: String,
    val worldDate: String,
    val title: String,
    val summary: String,
    val orderIndex: Int,
    val relatedEntities: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class MemoryFact(
    val id: String,
    val sessionId: String,
    val category: String,
    val fact: String,
    val importance: Int = 70, // 1..100
    val isPinned: Boolean = false,
    val keywords: List<String> = emptyList(),
    val sourceMessageId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class WorldChangeRecord(
    val id: String,
    val sessionId: String,
    val messageId: String?,
    val worldDate: String,
    val changeType: String,
    val description: String,
    val source: String,
    val relatedEntities: List<String> = emptyList(),
    val previousStateJson: String,
    val appliedPatchJson: String,
    val isReverted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class SessionSnapshot(
    val id: String,
    val sessionId: String,
    val name: String,
    val branchId: String,
    val description: String,
    val messageCount: Int,
    val worldTime: String,
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class SessionAggregate(
    val session: Session,
    val character: CharacterProfile?,
    val customStats: List<CustomStat>,
    val messages: List<Message>,
    val worldState: WorldState?,
    val events: List<WorldEvent>,
    val npcs: List<Npc>,
    val locations: List<LocationInfo>,
    val timeline: List<TimelineEntry>,
    val memories: List<MemoryFact>,
    val changeRecords: List<WorldChangeRecord>,
    val snapshots: List<SessionSnapshot>
)
