package com.example.world_engine

import com.example.core.model.*
import com.example.database.ChronicleMappers
import com.example.database.ChronicleRepository
import com.example.response_parser.WorldUpdatePatch
import com.squareup.moshi.JsonClass
import java.util.UUID

@JsonClass(generateAdapter = true)
data class WorldSnapshotState(
    val worldState: WorldState?,
    val customStats: List<CustomStat>,
    val events: List<WorldEvent>,
    val npcs: List<Npc>,
    val locations: List<LocationInfo>,
    val timeline: List<TimelineEntry>,
    val memories: List<MemoryFact>
)

data class WorldApplyOutcome(
    val changeRecord: WorldChangeRecord?,
    val appliedDescriptions: List<String>,
    val rejectedNotes: List<String>
)

class WorldEngine(
    private val repository: ChronicleRepository
) {
    private val stateAdapter = ChronicleMappers.moshi.adapter(WorldSnapshotState::class.java)
    private val patchAdapter = ChronicleMappers.moshi.adapter(WorldUpdatePatch::class.java)

    suspend fun applyPatch(
        sessionId: String,
        messageId: String?,
        patch: WorldUpdatePatch
    ): WorldApplyOutcome {
        if (patch.isEmpty()) {
            return WorldApplyOutcome(null, emptyList(), emptyList())
        }

        val prevWorld = repository.getWorldStateOnce(sessionId)
        val prevStats = repository.getCustomStatsOnce(sessionId)
        val prevEvents = repository.getWorldEventsOnce(sessionId)
        val prevNpcs = repository.getNpcsOnce(sessionId)
        val prevLocations = repository.getLocationsOnce(sessionId)
        val prevTimeline = repository.getTimelineOnce(sessionId)
        val prevMemories = repository.getMemoriesOnce(sessionId)

        val previousSnapshotJson = stateAdapter.toJson(
            WorldSnapshotState(
                worldState = prevWorld,
                customStats = prevStats,
                events = prevEvents,
                npcs = prevNpcs,
                locations = prevLocations,
                timeline = prevTimeline,
                memories = prevMemories
            )
        )

        val appliedDescriptions = mutableListOf<String>()
        val rejectedNotes = mutableListOf<String>()
        val relatedEntities = mutableSetOf<String>()
        val now = System.currentTimeMillis()
        val activeWorldDate = patch.worldTime.ifBlank { prevWorld?.worldTime ?: "День 1" }

        // 1. Update WorldState (non-destructive: never overwrites existing overview with blank)
        if (prevWorld != null && (patch.worldTime.isNotBlank() || patch.overviewDelta.isNotBlank())) {
            val newTime = patch.worldTime.takeIf { it.isNotBlank() && it.length <= 80 } ?: prevWorld.worldTime
            val newPlot = if (patch.overviewDelta.isNotBlank()) {
                patch.overviewDelta.take(500)
            } else {
                prevWorld.activePlotSummary
            }
            repository.upsertWorldState(
                prevWorld.copy(
                    worldTime = newTime,
                    activePlotSummary = newPlot,
                    updatedAt = now
                )
            )
            if (patch.worldTime.isNotBlank() && patch.worldTime != prevWorld.worldTime) {
                appliedDescriptions.add("Время мира: $newTime")
            }
            if (patch.overviewDelta.isNotBlank()) {
                appliedDescriptions.add("Обстановка: ${newPlot.take(70)}")
            }
        }

        // 2. Validate & apply CustomStat changes (strictly clamped within [min, max])
        val statMap = prevStats.associateBy { it.name.lowercase() }
        patch.statChanges.forEach { change ->
            val target = statMap[change.name.lowercase()]
            if (target == null) {
                rejectedNotes.add("Отклонено изменение неизвестной характеристики «${change.name}»")
            } else {
                val safeDelta = change.delta.coerceIn(-(target.max - target.min), (target.max - target.min))
                val updatedVal = (target.value + safeDelta).coerceIn(target.min, target.max)
                if (updatedVal != target.value) {
                    repository.upsertCustomStat(target.copy(value = updatedVal))
                    appliedDescriptions.add("${target.name}: ${target.value} → $updatedVal")
                    relatedEntities.add(target.name)
                }
            }
        }

        // 3. Apply New Events (deduplicate by normalized title)
        val existingEventTitles = prevEvents.map { it.title.lowercase().trim() }.toSet()
        patch.newEvents.forEach { prop ->
            if (prop.title.lowercase().trim() in existingEventTitles) {
                rejectedNotes.add("Пропущен дубликат события «${prop.title}»")
            } else {
                val event = WorldEvent(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    worldDate = prop.worldDate.ifBlank { activeWorldDate },
                    type = prop.type,
                    title = prop.title.take(120),
                    description = prop.description.take(600),
                    source = prop.source.ifBlank { "Сцена" },
                    relatedEntities = prop.relatedEntities,
                    createdAt = now
                )
                repository.upsertWorldEvent(event)
                appliedDescriptions.add("[${prop.type.name}] ${event.title}")
                relatedEntities.addAll(prop.relatedEntities)
            }
        }

        // 4. Apply NPC updates / additions (merge safely without wiping existing notes)
        val npcByName = prevNpcs.associateBy { it.name.lowercase().trim() }.toMutableMap()
        patch.npcUpdates.forEach { prop ->
            val key = prop.name.lowercase().trim()
            val existing = npcByName[key]
            if (existing == null) {
                val newNpc = Npc(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    name = prop.name,
                    role = prop.role.ifBlank { "Персонаж мира" },
                    status = prop.status.ifBlank { "Активен" },
                    relationshipToUser = prop.relationshipToUser.ifBlank { "Нейтральное" },
                    relationshipToHero = prop.relationshipToHero.ifBlank { "Нейтральное" },
                    notes = prop.notes,
                    trustLevel = (50 + prop.trustDelta).coerceIn(0, 100),
                    updatedAt = now
                )
                repository.upsertNpc(newNpc)
                npcByName[key] = newNpc
                appliedDescriptions.add("Новый NPC: ${newNpc.name}")
            } else {
                val updatedNpc = existing.copy(
                    role = prop.role.ifBlank { existing.role },
                    status = prop.status.ifBlank { existing.status },
                    relationshipToUser = prop.relationshipToUser.ifBlank { existing.relationshipToUser },
                    relationshipToHero = prop.relationshipToHero.ifBlank { existing.relationshipToHero },
                    notes = if (prop.notes.isNotBlank() && prop.notes != existing.notes) {
                        if (existing.notes.isBlank()) prop.notes else "${existing.notes}\n${prop.notes}".take(800)
                    } else existing.notes,
                    trustLevel = (existing.trustLevel + prop.trustDelta.coerceIn(-35, 35)).coerceIn(0, 100),
                    updatedAt = now
                )
                repository.upsertNpc(updatedNpc)
                appliedDescriptions.add("NPC обновлён: ${updatedNpc.name}")
            }
            relatedEntities.add(prop.name)
        }

        // 5. Apply Location updates
        val locByName = prevLocations.associateBy { it.name.lowercase().trim() }.toMutableMap()
        if (patch.locationUpdates.any { it.isCurrent }) {
            prevLocations.filter { it.isCurrent }.forEach { oldCurrent ->
                repository.upsertLocation(oldCurrent.copy(isCurrent = false))
            }
        }
        patch.locationUpdates.forEach { prop ->
            val key = prop.name.lowercase().trim()
            val existing = locByName[key]
            if (existing == null) {
                val newLoc = LocationInfo(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    name = prop.name,
                    description = prop.description,
                    currentState = prop.currentState.ifBlank { "Обнаружено" },
                    activeEventsNote = prop.activeEventsNote,
                    isCurrent = prop.isCurrent,
                    updatedAt = now
                )
                repository.upsertLocation(newLoc)
                locByName[key] = newLoc
                appliedDescriptions.add("Локация: ${newLoc.name}")
            } else {
                val updatedLoc = existing.copy(
                    description = prop.description.ifBlank { existing.description },
                    currentState = prop.currentState.ifBlank { existing.currentState },
                    activeEventsNote = prop.activeEventsNote.ifBlank { existing.activeEventsNote },
                    isCurrent = prop.isCurrent || existing.isCurrent,
                    updatedAt = now
                )
                repository.upsertLocation(updatedLoc)
                appliedDescriptions.add("Обновлена локация: ${updatedLoc.name}")
            }
            relatedEntities.add(prop.name)
        }

        // 6. Timeline Entries
        var nextTimelineOrder = (prevTimeline.maxOfOrNull { it.orderIndex } ?: 0) + 1
        patch.timelineEntries.forEach { prop ->
            val entry = TimelineEntry(
                id = UUID.randomUUID().toString(),
                sessionId = sessionId,
                worldDate = prop.worldDate.ifBlank { activeWorldDate },
                title = prop.title,
                summary = prop.summary,
                orderIndex = nextTimelineOrder++,
                relatedEntities = prop.relatedEntities,
                createdAt = now
            )
            repository.upsertTimelineEntry(entry)
            appliedDescriptions.add("Хронология: ${entry.title}")
            relatedEntities.addAll(prop.relatedEntities)
        }

        // 7. Memory Facts (deduplicate similar facts)
        val existingFacts = prevMemories.map { it.fact.lowercase().trim() }.toSet()
        patch.memoryFacts.forEach { prop ->
            if (prop.fact.lowercase().trim() !in existingFacts) {
                val mem = MemoryFact(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    category = prop.category,
                    fact = prop.fact.take(400),
                    importance = prop.importance.coerceIn(1, 100),
                    isPinned = prop.importance >= 90,
                    keywords = prop.keywords,
                    sourceMessageId = messageId,
                    createdAt = now
                )
                repository.upsertMemory(mem)
                appliedDescriptions.add("Память: ${mem.fact.take(60)}")
            }
        }

        if (appliedDescriptions.isEmpty()) {
            return WorldApplyOutcome(null, emptyList(), rejectedNotes)
        }

        val record = WorldChangeRecord(
            id = "wcr_${UUID.randomUUID().toString().take(8)}",
            sessionId = sessionId,
            messageId = messageId,
            worldDate = activeWorldDate,
            changeType = determinePrimaryChangeType(patch),
            description = appliedDescriptions.joinToString(" • "),
            source = "World Engine",
            relatedEntities = relatedEntities.toList(),
            previousStateJson = previousSnapshotJson,
            appliedPatchJson = patchAdapter.toJson(patch),
            isReverted = false,
            createdAt = now
        )
        repository.upsertChangeRecord(record)
        return WorldApplyOutcome(record, appliedDescriptions, rejectedNotes)
    }

    suspend fun undoChangeRecord(recordId: String): Result<Unit> = runCatching {
        val record = repository.getChangeRecordOnce(recordId)
            ?: error("Change record not found")
        if (record.isReverted) return@runCatching
        val prevState = stateAdapter.fromJson(record.previousStateJson)
            ?: error("Corrupted previous state snapshot")

        repository.replaceWorldSnapshotData(
            sessionId = record.sessionId,
            worldState = prevState.worldState,
            customStats = prevState.customStats,
            events = prevState.events,
            npcs = prevState.npcs,
            locations = prevState.locations,
            timeline = prevState.timeline,
            memories = prevState.memories
        )
        repository.setChangeRecordReverted(recordId, true)
    }

    private fun determinePrimaryChangeType(patch: WorldUpdatePatch): String {
        return when {
            patch.newEvents.isNotEmpty() -> patch.newEvents.first().type.name
            patch.statChanges.isNotEmpty() -> "STAT_UPDATE"
            patch.npcUpdates.isNotEmpty() -> "NPC_UPDATE"
            patch.locationUpdates.isNotEmpty() -> "LOCATION_UPDATE"
            patch.timelineEntries.isNotEmpty() -> "TIMELINE"
            patch.memoryFacts.isNotEmpty() -> "MEMORY"
            else -> "WORLD_STATE"
        }
    }
}
