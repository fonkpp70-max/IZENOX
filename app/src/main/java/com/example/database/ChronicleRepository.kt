package com.example.database

import com.example.core.model.*
import com.example.core.security.ApiKeyVault
import com.example.database.ChronicleMappers.toDomain
import com.example.database.ChronicleMappers.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

data class ArchiveSessionItem(
    val session: Session,
    val characterName: String,
    val characterAvatarUri: String?,
    val hasApiKey: Boolean
)

class ChronicleRepository(
    private val dao: ChronicleDao,
    private val apiKeyVault: ApiKeyVault
) {

    fun observeArchiveItems(): Flow<List<ArchiveSessionItem>> {
        return combine(
            dao.observeAllSessions(),
            dao.observeAllCharacters()
        ) { sessions, characters ->
            val charBySession = characters.associateBy { it.sessionId }
            sessions.map { entity ->
                val session = entity.toDomain()
                val ch = charBySession[session.id]
                ArchiveSessionItem(
                    session = session,
                    characterName = ch?.name ?: "Персонаж",
                    characterAvatarUri = ch?.avatarUri,
                    hasApiKey = apiKeyVault.hasApiKey(session.id)
                )
            }
        }
    }

    fun observeSession(sessionId: String): Flow<Session?> =
        dao.observeSession(sessionId).map { it?.toDomain() }

    fun observeCharacter(sessionId: String): Flow<CharacterProfile?> =
        dao.observeCharacter(sessionId).map { it?.toDomain() }

    fun observeCustomStats(sessionId: String): Flow<List<CustomStat>> =
        dao.observeCustomStats(sessionId).map { list -> list.map { it.toDomain() } }

    fun observeMessages(sessionId: String, branchId: String): Flow<List<Message>> =
        dao.observeMessages(sessionId, branchId).map { list -> list.map { it.toDomain() } }

    fun observeWorldState(sessionId: String): Flow<WorldState?> =
        dao.observeWorldState(sessionId).map { it?.toDomain() }

    fun observeWorldEvents(sessionId: String): Flow<List<WorldEvent>> =
        dao.observeWorldEvents(sessionId).map { list -> list.map { it.toDomain() } }

    fun observeNpcs(sessionId: String): Flow<List<Npc>> =
        dao.observeNpcs(sessionId).map { list -> list.map { it.toDomain() } }

    fun observeLocations(sessionId: String): Flow<List<LocationInfo>> =
        dao.observeLocations(sessionId).map { list -> list.map { it.toDomain() } }

    fun observeTimeline(sessionId: String): Flow<List<TimelineEntry>> =
        dao.observeTimeline(sessionId).map { list -> list.map { it.toDomain() } }

    fun observeMemories(sessionId: String): Flow<List<MemoryFact>> =
        dao.observeMemories(sessionId).map { list -> list.map { it.toDomain() } }

    fun observeChangeRecords(sessionId: String): Flow<List<WorldChangeRecord>> =
        dao.observeChangeRecords(sessionId).map { list -> list.map { it.toDomain() } }

    fun observeSnapshots(sessionId: String): Flow<List<SessionSnapshot>> =
        dao.observeSnapshots(sessionId).map { list -> list.map { it.toDomain() } }

    suspend fun getSessionAggregate(sessionId: String): SessionAggregate? {
        val session = dao.getSessionOnce(sessionId)?.toDomain() ?: return null
        val character = dao.getCharacterOnce(sessionId)?.toDomain()
        val stats = dao.getCustomStatsOnce(sessionId).map { it.toDomain() }
        val messages = dao.getMessagesOnce(sessionId, session.activeBranchId).map { it.toDomain() }
        val worldState = dao.getWorldStateOnce(sessionId)?.toDomain()
        val events = dao.getWorldEventsOnce(sessionId).map { it.toDomain() }
        val npcs = dao.getNpcsOnce(sessionId).map { it.toDomain() }
        val locations = dao.getLocationsOnce(sessionId).map { it.toDomain() }
        val timeline = dao.getTimelineOnce(sessionId).map { it.toDomain() }
        val memories = dao.getMemoriesOnce(sessionId).map { it.toDomain() }
        val snapshots = emptyList<SessionSnapshot>()
        return SessionAggregate(
            session = session,
            character = character,
            customStats = stats,
            messages = messages,
            worldState = worldState,
            events = events,
            npcs = npcs,
            locations = locations,
            timeline = timeline,
            memories = memories,
            changeRecords = emptyList(),
            snapshots = snapshots
        )
    }

    suspend fun createSession(
        session: Session,
        character: CharacterProfile,
        stats: List<CustomStat>,
        rawApiKey: String,
        initialWorldTime: String = "День 1",
        startingLocationName: String = ""
    ) {
        if (rawApiKey.isNotBlank()) {
            apiKeyVault.saveApiKey(session.id, rawApiKey)
        }
        val worldState = WorldState(
            sessionId = session.id,
            worldName = session.worldName.ifBlank { session.title },
            overview = session.worldSummary,
            worldTime = initialWorldTime,
            atmosphere = "",
            activePlotSummary = session.openingSituation,
            compressedHistorySummary = "",
            updatedAt = session.createdAt
        )
        val initialLocation = startingLocationName.trim().takeIf { it.isNotEmpty() }?.let { locName ->
            LocationInfo(
                id = UUID.randomUUID().toString(),
                sessionId = session.id,
                name = locName,
                description = session.worldSummary.take(240),
                currentState = "Стартовая точка истории",
                isCurrent = true
            )
        }
        dao.createSessionAtomically(
            session = session.toEntity(),
            character = character.toEntity(),
            stats = stats.map { it.toEntity() },
            worldState = worldState.toEntity(),
            initialLocation = initialLocation?.toEntity()
        )
    }

    suspend fun updateSession(session: Session) {
        dao.upsertSession(session.copy(updatedAt = System.currentTimeMillis()).toEntity())
    }

    suspend fun updateCharacterAndStats(character: CharacterProfile, stats: List<CustomStat>) {
        dao.upsertCharacter(character.toEntity())
        dao.deleteCustomStatsForSession(character.sessionId)
        if (stats.isNotEmpty()) {
            dao.upsertCustomStats(stats.map { it.toEntity() })
        }
    }

    suspend fun saveDraft(sessionId: String, draft: String) {
        dao.updateDraft(sessionId, draft, System.currentTimeMillis())
    }

    suspend fun updateSessionStatus(sessionId: String, status: SessionStatus) {
        dao.updateSessionStatus(sessionId, status.name, System.currentTimeMillis())
    }

    suspend fun deleteSession(sessionId: String) {
        apiKeyVault.deleteApiKey(sessionId)
        dao.deleteSessionById(sessionId)
    }

    suspend fun duplicateSession(sessionId: String, copySuffix: String = " (копия)"): String? {
        val agg = getSessionAggregate(sessionId) ?: return null
        val newId = "session_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        val newSession = agg.session.copy(
            id = newId,
            title = agg.session.title + copySuffix,
            createdAt = now,
            updatedAt = now
        )
        val newChar = (agg.character ?: CharacterProfile(UUID.randomUUID().toString(), newId, "Персонаж"))
            .copy(id = UUID.randomUUID().toString(), sessionId = newId)
        val newStats = agg.customStats.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newId) }
        val newWorld = (agg.worldState ?: WorldState(newId, newSession.worldName, newSession.worldSummary))
            .copy(sessionId = newId, updatedAt = now)

        dao.createSessionAtomically(
            session = newSession.toEntity(),
            character = newChar.toEntity(),
            stats = newStats.map { it.toEntity() },
            worldState = newWorld.toEntity(),
            initialLocation = null
        )

        val allBranchMessages = dao.getAllBranchMessagesOnce(sessionId)
        if (allBranchMessages.isNotEmpty()) {
            dao.upsertMessages(allBranchMessages.map {
                it.copy(id = UUID.randomUUID().toString(), sessionId = newId)
            })
        }
        if (agg.events.isNotEmpty()) {
            dao.upsertWorldEvents(agg.events.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newId).toEntity() })
        }
        if (agg.npcs.isNotEmpty()) {
            dao.upsertNpcs(agg.npcs.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newId).toEntity() })
        }
        if (agg.locations.isNotEmpty()) {
            dao.upsertLocations(agg.locations.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newId).toEntity() })
        }
        if (agg.timeline.isNotEmpty()) {
            dao.upsertTimelineEntries(agg.timeline.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newId).toEntity() })
        }
        if (agg.memories.isNotEmpty()) {
            dao.upsertMemories(agg.memories.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newId).toEntity() })
        }
        apiKeyVault.duplicateApiKey(sessionId, newId)
        return newId
    }

    suspend fun appendMessage(message: Message) {
        val nextSeq = dao.getMaxSequenceOrder(message.sessionId, message.branchId) + 1
        val finalMsg = if (message.sequenceOrder <= 0) message.copy(sequenceOrder = nextSeq) else message
        dao.upsertMessage(finalMsg.toEntity())
        val preview = finalMsg.content.replace("\n", " ").trim().take(120)
        dao.updatePreview(finalMsg.sessionId, preview, System.currentTimeMillis())
    }

    suspend fun updateMessage(message: Message) {
        dao.upsertMessage(message.copy(isEdited = true).toEntity())
        val messages = dao.getMessagesOnce(message.sessionId, message.branchId)
        val last = messages.lastOrNull()
        if (last?.id == message.id) {
            dao.updatePreview(message.sessionId, message.content.replace("\n", " ").trim().take(120), System.currentTimeMillis())
        }
    }

    suspend fun deleteMessage(sessionId: String, branchId: String, messageId: String) {
        dao.deleteMessageById(messageId)
        val remaining = dao.getMessagesOnce(sessionId, branchId)
        val preview = remaining.lastOrNull()?.content?.replace("\n", " ")?.trim()?.take(120) ?: ""
        dao.updatePreview(sessionId, preview, System.currentTimeMillis())
    }

    suspend fun upsertWorldState(worldState: WorldState) = dao.upsertWorldState(worldState.toEntity())
    suspend fun upsertWorldEvent(event: WorldEvent) = dao.upsertWorldEvent(event.toEntity())
    suspend fun deleteWorldEvent(eventId: String) = dao.deleteWorldEventById(eventId)
    suspend fun upsertNpc(npc: Npc) = dao.upsertNpc(npc.toEntity())
    suspend fun deleteNpc(npcId: String) = dao.deleteNpcById(npcId)
    suspend fun upsertLocation(location: LocationInfo) = dao.upsertLocation(location.toEntity())
    suspend fun deleteLocation(locationId: String) = dao.deleteLocationById(locationId)
    suspend fun upsertTimelineEntry(entry: TimelineEntry) = dao.upsertTimelineEntry(entry.toEntity())
    suspend fun deleteTimelineEntry(entryId: String) = dao.deleteTimelineEntryById(entryId)
    suspend fun upsertMemory(memory: MemoryFact) = dao.upsertMemory(memory.toEntity())
    suspend fun deleteMemory(memoryId: String) = dao.deleteMemoryById(memoryId)
    suspend fun upsertCustomStat(stat: CustomStat) = dao.upsertCustomStat(stat.toEntity())
    suspend fun deleteCustomStat(statId: String) = dao.deleteCustomStatById(statId)

    suspend fun getChangeRecordOnce(recordId: String): WorldChangeRecord? =
        dao.getChangeRecordOnce(recordId)?.toDomain()

    suspend fun upsertChangeRecord(record: WorldChangeRecord) =
        dao.upsertChangeRecord(record.toEntity())

    suspend fun setChangeRecordReverted(recordId: String, reverted: Boolean) =
        dao.setChangeRecordReverted(recordId, reverted)

    suspend fun upsertSnapshot(snapshot: SessionSnapshot) =
        dao.upsertSnapshot(snapshot.toEntity())

    suspend fun getSnapshotOnce(snapshotId: String): SessionSnapshot? =
        dao.getSnapshotOnce(snapshotId)?.toDomain()

    suspend fun deleteSnapshot(snapshotId: String) =
        dao.deleteSnapshotById(snapshotId)

    suspend fun getMessagesOnce(sessionId: String, branchId: String): List<Message> =
        dao.getMessagesOnce(sessionId, branchId).map { it.toDomain() }

    suspend fun replaceMessagesForBranch(sessionId: String, branchId: String, messages: List<Message>) {
        dao.deleteMessagesForBranch(sessionId, branchId)
        if (messages.isNotEmpty()) {
            dao.upsertMessages(messages.map { it.toEntity() })
        }
        val preview = messages.lastOrNull()?.content?.replace("\n", " ")?.trim()?.take(120) ?: ""
        dao.updatePreview(sessionId, preview, System.currentTimeMillis())
    }

    suspend fun switchActiveBranch(sessionId: String, branchId: String, branchName: String) {
        dao.updateActiveBranch(sessionId, branchId, branchName, System.currentTimeMillis())
        val messages = dao.getMessagesOnce(sessionId, branchId)
        val preview = messages.lastOrNull()?.content?.replace("\n", " ")?.trim()?.take(120) ?: ""
        dao.updatePreview(sessionId, preview, System.currentTimeMillis())
    }

    suspend fun replaceWorldSnapshotData(
        sessionId: String,
        worldState: WorldState?,
        customStats: List<CustomStat>,
        events: List<WorldEvent>,
        npcs: List<Npc>,
        locations: List<LocationInfo>,
        timeline: List<TimelineEntry>,
        memories: List<MemoryFact>
    ) {
        dao.replaceWorldSnapshotData(
            sessionId = sessionId,
            worldState = worldState?.toEntity(),
            customStats = customStats.map { it.toEntity() },
            events = events.map { it.toEntity() },
            npcs = npcs.map { it.toEntity() },
            locations = locations.map { it.toEntity() },
            timeline = timeline.map { it.toEntity() },
            memories = memories.map { it.toEntity() }
        )
    }

    suspend fun getSessionOnce(sessionId: String): Session? = dao.getSessionOnce(sessionId)?.toDomain()
    suspend fun getCharacterOnce(sessionId: String): CharacterProfile? = dao.getCharacterOnce(sessionId)?.toDomain()
    suspend fun getCustomStatsOnce(sessionId: String): List<CustomStat> = dao.getCustomStatsOnce(sessionId).map { it.toDomain() }
    suspend fun getWorldStateOnce(sessionId: String): WorldState? = dao.getWorldStateOnce(sessionId)?.toDomain()
    suspend fun getWorldEventsOnce(sessionId: String): List<WorldEvent> = dao.getWorldEventsOnce(sessionId).map { it.toDomain() }
    suspend fun getNpcsOnce(sessionId: String): List<Npc> = dao.getNpcsOnce(sessionId).map { it.toDomain() }
    suspend fun getLocationsOnce(sessionId: String): List<LocationInfo> = dao.getLocationsOnce(sessionId).map { it.toDomain() }
    suspend fun getTimelineOnce(sessionId: String): List<TimelineEntry> = dao.getTimelineOnce(sessionId).map { it.toDomain() }
    suspend fun getMemoriesOnce(sessionId: String): List<MemoryFact> = dao.getMemoriesOnce(sessionId).map { it.toDomain() }
}
