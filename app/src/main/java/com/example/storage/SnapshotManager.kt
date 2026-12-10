package com.example.storage

import com.example.core.model.*
import com.example.database.ChronicleMappers
import com.example.database.ChronicleRepository
import com.squareup.moshi.JsonClass
import java.util.UUID

@JsonClass(generateAdapter = true)
data class SnapshotPayload(
    val branchId: String,
    val messages: List<Message>,
    val character: CharacterProfile?,
    val customStats: List<CustomStat>,
    val worldState: WorldState?,
    val events: List<WorldEvent>,
    val npcs: List<Npc>,
    val locations: List<LocationInfo>,
    val timeline: List<TimelineEntry>,
    val memories: List<MemoryFact>
)

class SnapshotManager(
    private val repository: ChronicleRepository
) {
    private val adapter = ChronicleMappers.moshi.adapter(SnapshotPayload::class.java)

    suspend fun createSnapshot(
        sessionId: String,
        name: String,
        description: String = ""
    ): SessionSnapshot? {
        val agg = repository.getSessionAggregate(sessionId) ?: return null
        val payload = SnapshotPayload(
            branchId = agg.session.activeBranchId,
            messages = agg.messages,
            character = agg.character,
            customStats = agg.customStats,
            worldState = agg.worldState,
            events = agg.events,
            npcs = agg.npcs,
            locations = agg.locations,
            timeline = agg.timeline,
            memories = agg.memories
        )
        val json = adapter.toJson(payload)
        val snapshot = SessionSnapshot(
            id = "snap_${UUID.randomUUID().toString().take(8)}",
            sessionId = sessionId,
            name = name.ifBlank { "Снимок #${agg.messages.size}" },
            branchId = agg.session.activeBranchId,
            description = description,
            messageCount = agg.messages.size,
            worldTime = agg.worldState?.worldTime ?: "—",
            payloadJson = json
        )
        repository.upsertSnapshot(snapshot)
        return snapshot
    }

    suspend fun restoreAsNewBranch(
        snapshotId: String,
        newBranchName: String? = null
    ): Result<String> = runCatching {
        val snapshot = repository.getSnapshotOnce(snapshotId)
            ?: error("Snapshot not found")
        val payload = adapter.fromJson(snapshot.payloadJson)
            ?: error("Corrupted snapshot payload")

        val newBranchId = "branch_${UUID.randomUUID().toString().take(8)}"
        val resolvedName = newBranchName?.takeIf { it.isNotBlank() }
            ?: "Ветка: ${snapshot.name}"

        val branchedMessages = payload.messages.map { msg ->
            msg.copy(
                id = UUID.randomUUID().toString(),
                branchId = newBranchId
            )
        }
        repository.replaceMessagesForBranch(snapshot.sessionId, newBranchId, branchedMessages)

        payload.character?.let { ch ->
            repository.updateCharacterAndStats(ch, payload.customStats)
        }
        repository.replaceWorldSnapshotData(
            sessionId = snapshot.sessionId,
            worldState = payload.worldState,
            customStats = payload.customStats,
            events = payload.events,
            npcs = payload.npcs,
            locations = payload.locations,
            timeline = payload.timeline,
            memories = payload.memories
        )
        repository.switchActiveBranch(snapshot.sessionId, newBranchId, resolvedName)
        newBranchId
    }
}
