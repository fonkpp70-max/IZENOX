package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChronicleDao {

    // --- Sessions ---
    @Query("SELECT * FROM sessions ORDER BY updatedAt DESC")
    fun observeAllSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE id = :sessionId")
    fun observeSession(sessionId: String): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE id = :sessionId")
    suspend fun getSessionOnce(sessionId: String): SessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: SessionEntity)

    @Query("UPDATE sessions SET draftInput = :draft, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateDraft(sessionId: String, draft: String, updatedAt: Long)

    @Query("UPDATE sessions SET lastMessagePreview = :preview, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updatePreview(sessionId: String, preview: String, updatedAt: Long)

    @Query("UPDATE sessions SET status = :status, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionStatus(sessionId: String, status: String, updatedAt: Long)

    @Query("UPDATE sessions SET activeBranchId = :branchId, branchName = :branchName, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateActiveBranch(sessionId: String, branchId: String, branchName: String, updatedAt: Long)

    @Query("DELETE FROM sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: String)

    // --- Characters & Custom Stats ---
    @Query("SELECT * FROM characters")
    fun observeAllCharacters(): Flow<List<CharacterEntity>>

    @Query("SELECT * FROM characters WHERE sessionId = :sessionId LIMIT 1")
    fun observeCharacter(sessionId: String): Flow<CharacterEntity?>

    @Query("SELECT * FROM characters WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getCharacterOnce(sessionId: String): CharacterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCharacter(character: CharacterEntity)

    @Query("SELECT * FROM custom_stats WHERE sessionId = :sessionId ORDER BY name ASC")
    fun observeCustomStats(sessionId: String): Flow<List<CustomStatEntity>>

    @Query("SELECT * FROM custom_stats WHERE sessionId = :sessionId ORDER BY name ASC")
    suspend fun getCustomStatsOnce(sessionId: String): List<CustomStatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomStats(stats: List<CustomStatEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomStat(stat: CustomStatEntity)

    @Query("DELETE FROM custom_stats WHERE id = :statId")
    suspend fun deleteCustomStatById(statId: String)

    @Query("DELETE FROM custom_stats WHERE sessionId = :sessionId")
    suspend fun deleteCustomStatsForSession(sessionId: String)

    // --- Messages ---
    @Query("SELECT * FROM messages WHERE sessionId = :sessionId AND branchId = :branchId ORDER BY sequenceOrder ASC, createdAt ASC")
    fun observeMessages(sessionId: String, branchId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE sessionId = :sessionId AND branchId = :branchId ORDER BY sequenceOrder ASC, createdAt ASC")
    suspend fun getMessagesOnce(sessionId: String, branchId: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY branchId ASC, sequenceOrder ASC")
    suspend fun getAllBranchMessagesOnce(sessionId: String): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<MessageEntity>)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: String)

    @Query("DELETE FROM messages WHERE sessionId = :sessionId AND branchId = :branchId")
    suspend fun deleteMessagesForBranch(sessionId: String, branchId: String)

    @Query("SELECT COALESCE(MAX(sequenceOrder), 0) FROM messages WHERE sessionId = :sessionId AND branchId = :branchId")
    suspend fun getMaxSequenceOrder(sessionId: String, branchId: String): Int

    // --- World State ---
    @Query("SELECT * FROM world_states WHERE sessionId = :sessionId LIMIT 1")
    fun observeWorldState(sessionId: String): Flow<WorldStateEntity?>

    @Query("SELECT * FROM world_states WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getWorldStateOnce(sessionId: String): WorldStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorldState(worldState: WorldStateEntity)

    // --- World Events ---
    @Query("SELECT * FROM world_events WHERE sessionId = :sessionId ORDER BY createdAt DESC")
    fun observeWorldEvents(sessionId: String): Flow<List<WorldEventEntity>>

    @Query("SELECT * FROM world_events WHERE sessionId = :sessionId ORDER BY createdAt DESC")
    suspend fun getWorldEventsOnce(sessionId: String): List<WorldEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorldEvent(event: WorldEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorldEvents(events: List<WorldEventEntity>)

    @Query("DELETE FROM world_events WHERE id = :eventId")
    suspend fun deleteWorldEventById(eventId: String)

    @Query("DELETE FROM world_events WHERE sessionId = :sessionId")
    suspend fun deleteWorldEventsForSession(sessionId: String)

    // --- NPCs ---
    @Query("SELECT * FROM npcs WHERE sessionId = :sessionId ORDER BY updatedAt DESC")
    fun observeNpcs(sessionId: String): Flow<List<NpcEntity>>

    @Query("SELECT * FROM npcs WHERE sessionId = :sessionId ORDER BY updatedAt DESC")
    suspend fun getNpcsOnce(sessionId: String): List<NpcEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNpc(npc: NpcEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNpcs(npcs: List<NpcEntity>)

    @Query("DELETE FROM npcs WHERE id = :npcId")
    suspend fun deleteNpcById(npcId: String)

    @Query("DELETE FROM npcs WHERE sessionId = :sessionId")
    suspend fun deleteNpcsForSession(sessionId: String)

    // --- Locations ---
    @Query("SELECT * FROM locations WHERE sessionId = :sessionId ORDER BY isCurrent DESC, updatedAt DESC")
    fun observeLocations(sessionId: String): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations WHERE sessionId = :sessionId ORDER BY isCurrent DESC, updatedAt DESC")
    suspend fun getLocationsOnce(sessionId: String): List<LocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocation(location: LocationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocations(locations: List<LocationEntity>)

    @Query("DELETE FROM locations WHERE id = :locationId")
    suspend fun deleteLocationById(locationId: String)

    @Query("DELETE FROM locations WHERE sessionId = :sessionId")
    suspend fun deleteLocationsForSession(sessionId: String)

    // --- Timeline ---
    @Query("SELECT * FROM timeline_entries WHERE sessionId = :sessionId ORDER BY orderIndex ASC, createdAt ASC")
    fun observeTimeline(sessionId: String): Flow<List<TimelineEntryEntity>>

    @Query("SELECT * FROM timeline_entries WHERE sessionId = :sessionId ORDER BY orderIndex ASC, createdAt ASC")
    suspend fun getTimelineOnce(sessionId: String): List<TimelineEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimelineEntry(entry: TimelineEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimelineEntries(entries: List<TimelineEntryEntity>)

    @Query("DELETE FROM timeline_entries WHERE id = :entryId")
    suspend fun deleteTimelineEntryById(entryId: String)

    @Query("DELETE FROM timeline_entries WHERE sessionId = :sessionId")
    suspend fun deleteTimelineForSession(sessionId: String)

    // --- Memory ---
    @Query("SELECT * FROM memory_facts WHERE sessionId = :sessionId ORDER BY isPinned DESC, importance DESC, createdAt DESC")
    fun observeMemories(sessionId: String): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_facts WHERE sessionId = :sessionId ORDER BY isPinned DESC, importance DESC, createdAt DESC")
    suspend fun getMemoriesOnce(sessionId: String): List<MemoryFactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: MemoryFactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemories(memories: List<MemoryFactEntity>)

    @Query("DELETE FROM memory_facts WHERE id = :memoryId")
    suspend fun deleteMemoryById(memoryId: String)

    @Query("DELETE FROM memory_facts WHERE sessionId = :sessionId")
    suspend fun deleteMemoriesForSession(sessionId: String)

    // --- World Change Records ---
    @Query("SELECT * FROM world_change_records WHERE sessionId = :sessionId ORDER BY createdAt DESC")
    fun observeChangeRecords(sessionId: String): Flow<List<WorldChangeRecordEntity>>

    @Query("SELECT * FROM world_change_records WHERE id = :recordId LIMIT 1")
    suspend fun getChangeRecordOnce(recordId: String): WorldChangeRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChangeRecord(record: WorldChangeRecordEntity)

    @Query("UPDATE world_change_records SET isReverted = :reverted WHERE id = :recordId")
    suspend fun setChangeRecordReverted(recordId: String, reverted: Boolean)

    // --- Snapshots ---
    @Query("SELECT * FROM session_snapshots WHERE sessionId = :sessionId ORDER BY createdAt DESC")
    fun observeSnapshots(sessionId: String): Flow<List<SessionSnapshotEntity>>

    @Query("SELECT * FROM session_snapshots WHERE id = :snapshotId LIMIT 1")
    suspend fun getSnapshotOnce(snapshotId: String): SessionSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnapshot(snapshot: SessionSnapshotEntity)

    @Query("DELETE FROM session_snapshots WHERE id = :snapshotId")
    suspend fun deleteSnapshotById(snapshotId: String)

    @Transaction
    suspend fun createSessionAtomically(
        session: SessionEntity,
        character: CharacterEntity,
        stats: List<CustomStatEntity>,
        worldState: WorldStateEntity,
        initialLocation: LocationEntity?
    ) {
        upsertSession(session)
        upsertCharacter(character)
        if (stats.isNotEmpty()) upsertCustomStats(stats)
        upsertWorldState(worldState)
        if (initialLocation != null) upsertLocation(initialLocation)
    }

    @Transaction
    suspend fun replaceWorldSnapshotData(
        sessionId: String,
        worldState: WorldStateEntity?,
        customStats: List<CustomStatEntity>,
        events: List<WorldEventEntity>,
        npcs: List<NpcEntity>,
        locations: List<LocationEntity>,
        timeline: List<TimelineEntryEntity>,
        memories: List<MemoryFactEntity>
    ) {
        if (worldState != null) upsertWorldState(worldState)
        deleteCustomStatsForSession(sessionId)
        if (customStats.isNotEmpty()) upsertCustomStats(customStats)
        deleteWorldEventsForSession(sessionId)
        if (events.isNotEmpty()) upsertWorldEvents(events)
        deleteNpcsForSession(sessionId)
        if (npcs.isNotEmpty()) upsertNpcs(npcs)
        deleteLocationsForSession(sessionId)
        if (locations.isNotEmpty()) upsertLocations(locations)
        deleteTimelineForSession(sessionId)
        if (timeline.isNotEmpty()) upsertTimelineEntries(timeline)
        deleteMemoriesForSession(sessionId)
        if (memories.isNotEmpty()) upsertMemories(memories)
    }
}
