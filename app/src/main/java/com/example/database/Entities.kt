package com.example.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val worldName: String,
    val worldSummary: String,
    val openingSituation: String,
    val status: String,
    val activeBranchId: String,
    val branchName: String,
    val lastMessagePreview: String,
    val draftInput: String,
    val totalPlayTimeMinutes: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val providerId: String,
    val modelId: String,
    val temperature: Float,
    val topP: Float,
    val maxOutputTokens: Int,
    val useStructuredJson: Boolean,
    val streamingEnabled: Boolean,
    val responseLength: String,
    val contextTokenLimit: Int
)

@Entity(
    tableName = "characters",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"], unique = true)]
)
data class CharacterEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val name: String,
    val age: String,
    val appearance: String,
    val origin: String,
    val biography: String,
    val avatarUri: String?,
    val traits: String,
    val temperament: String,
    val psychology: String,
    val behavior: String,
    val emotionalTraits: String,
    val speechStyle: String,
    val attitudeToUser: String,
    val trustSummary: String,
    val affectionSummary: String,
    val conflicts: String,
    val npcRelationsSummary: String,
    val abilities: String,
    val skills: String,
    val strengths: String,
    val extraInstructions: String,
    val behaviorRules: String,
    val restrictions: String
)

@Entity(
    tableName = "custom_stats",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class CustomStatEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val name: String,
    val value: Int,
    val min: Int,
    val max: Int
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId", "branchId", "sequenceOrder"])]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val branchId: String,
    val role: String,
    val content: String,
    val sequenceOrder: Int,
    val worldChangeRecordId: String?,
    val tokenEstimate: Int,
    val isEdited: Boolean,
    val createdAt: Long
)

@Entity(
    tableName = "world_states",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"], unique = true)]
)
data class WorldStateEntity(
    @PrimaryKey val sessionId: String,
    val worldName: String,
    val overview: String,
    val worldTime: String,
    val atmosphere: String,
    val activePlotSummary: String,
    val compressedHistorySummary: String,
    val updatedAt: Long
)

@Entity(
    tableName = "world_events",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class WorldEventEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val worldDate: String,
    val type: String,
    val title: String,
    val description: String,
    val source: String,
    val relatedEntitiesJson: String,
    val isResolved: Boolean,
    val createdAt: Long
)

@Entity(
    tableName = "npcs",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class NpcEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val name: String,
    val role: String,
    val status: String,
    val relationshipToUser: String,
    val relationshipToHero: String,
    val notes: String,
    val trustLevel: Int,
    val updatedAt: Long
)

@Entity(
    tableName = "locations",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class LocationEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val name: String,
    val description: String,
    val currentState: String,
    val activeEventsNote: String,
    val isCurrent: Boolean,
    val updatedAt: Long
)

@Entity(
    tableName = "timeline_entries",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId", "orderIndex"])]
)
data class TimelineEntryEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val worldDate: String,
    val title: String,
    val summary: String,
    val orderIndex: Int,
    val relatedEntitiesJson: String,
    val createdAt: Long
)

@Entity(
    tableName = "memory_facts",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class MemoryFactEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val category: String,
    val fact: String,
    val importance: Int,
    val isPinned: Boolean,
    val keywordsJson: String,
    val sourceMessageId: String?,
    val createdAt: Long
)

@Entity(
    tableName = "world_change_records",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId", "createdAt"])]
)
data class WorldChangeRecordEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val messageId: String?,
    val worldDate: String,
    val changeType: String,
    val description: String,
    val source: String,
    val relatedEntitiesJson: String,
    val previousStateJson: String,
    val appliedPatchJson: String,
    val isReverted: Boolean,
    val createdAt: Long
)

@Entity(
    tableName = "session_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId", "createdAt"])]
)
data class SessionSnapshotEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val name: String,
    val branchId: String,
    val description: String,
    val messageCount: Int,
    val worldTime: String,
    val payloadJson: String,
    val createdAt: Long
)
