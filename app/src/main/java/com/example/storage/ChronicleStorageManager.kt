package com.example.storage

import android.content.Context
import com.example.core.model.*
import com.example.database.ChronicleMappers
import com.example.database.ChronicleRepository
import com.squareup.moshi.JsonClass
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@JsonClass(generateAdapter = true)
data class CharacterExportFile(
    val character: CharacterProfile?,
    val customStats: List<CustomStat>
)

@JsonClass(generateAdapter = true)
data class WorldExportFile(
    val worldState: WorldState?,
    val locations: List<LocationInfo>,
    val timeline: List<TimelineEntry>
)

@JsonClass(generateAdapter = true)
data class ChronicleFullSessionBundle(
    val formatVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val session: Session,
    val character: CharacterProfile?,
    val customStats: List<CustomStat>,
    val messages: List<Message>,
    val worldState: WorldState?,
    val events: List<WorldEvent>,
    val npcs: List<Npc>,
    val locations: List<LocationInfo>,
    val timeline: List<TimelineEntry>,
    val memories: List<MemoryFact>
)

class ChronicleStorageManager(
    private val context: Context,
    private val repository: ChronicleRepository
) {
    private val moshi = ChronicleMappers.moshi
    private val bundleAdapter = moshi.adapter(ChronicleFullSessionBundle::class.java).indent("  ")
    private val charAdapter = moshi.adapter(CharacterExportFile::class.java).indent("  ")
    private val worldAdapter = moshi.adapter(WorldExportFile::class.java).indent("  ")
    private val memoryAdapter = moshi.adapter(List::class.java)

    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    /**
     * Mirrors the required CHRONICLE/sessions/<sessionId>/ local directory layout
     * (chat.txt, character.json, world.json, memory.json, events.json, relations.json, backups/)
     * without ever writing any API keys.
     */
    suspend fun syncSessionFilesToLocalArchive(sessionId: String): File? {
        val agg = repository.getSessionAggregate(sessionId) ?: return null
        val sessionDir = File(context.filesDir, "CHRONICLE/sessions/$sessionId").apply { mkdirs() }
        File(sessionDir, "backups").mkdirs()

        File(sessionDir, "chat.txt").writeText(buildChatTxt(agg), Charsets.UTF_8)
        File(sessionDir, "character.json").writeText(
            charAdapter.toJson(CharacterExportFile(agg.character, agg.customStats)),
            Charsets.UTF_8
        )
        File(sessionDir, "world.json").writeText(
            worldAdapter.toJson(WorldExportFile(agg.worldState, agg.locations, agg.timeline)),
            Charsets.UTF_8
        )
        File(sessionDir, "memory.json").writeText(
            moshi.adapter<List<MemoryFact>>(
                com.squareup.moshi.Types.newParameterizedType(List::class.java, MemoryFact::class.java)
            ).indent("  ").toJson(agg.memories),
            Charsets.UTF_8
        )
        File(sessionDir, "events.json").writeText(
            moshi.adapter<List<WorldEvent>>(
                com.squareup.moshi.Types.newParameterizedType(List::class.java, WorldEvent::class.java)
            ).indent("  ").toJson(agg.events),
            Charsets.UTF_8
        )
        File(sessionDir, "relations.json").writeText(
            moshi.adapter<List<Npc>>(
                com.squareup.moshi.Types.newParameterizedType(List::class.java, Npc::class.java)
            ).indent("  ").toJson(agg.npcs),
            Charsets.UTF_8
        )
        return sessionDir
    }

    suspend fun createLocalBackup(sessionId: String): Result<File> = runCatching {
        val agg = repository.getSessionAggregate(sessionId) ?: error("Session not found")
        val sessionDir = syncSessionFilesToLocalArchive(sessionId) ?: error("Failed to sync files")
        val backupsDir = File(sessionDir, "backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val backupFile = File(backupsDir, "backup_$stamp.json")
        backupFile.writeText(exportSessionJson(agg), Charsets.UTF_8)
        backupFile
    }

    fun listLocalBackups(sessionId: String): List<File> {
        val backupsDir = File(context.filesDir, "CHRONICLE/sessions/$sessionId/backups")
        if (!backupsDir.exists()) return emptyList()
        return backupsDir.listFiles { file -> file.extension == "json" }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    suspend fun exportChatTxt(sessionId: String): Result<String> = runCatching {
        val agg = repository.getSessionAggregate(sessionId) ?: error("Session not found")
        buildChatTxt(agg)
    }

    suspend fun exportSessionBundleJson(sessionId: String): Result<String> = runCatching {
        val agg = repository.getSessionAggregate(sessionId) ?: error("Session not found")
        exportSessionJson(agg)
    }

    suspend fun importSessionBundleJson(json: String): Result<String> = runCatching {
        val bundle = bundleAdapter.fromJson(json) ?: error("Неверный формат JSON резервной копии")
        val newSessionId = "session_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        val importedSession = bundle.session.copy(
            id = newSessionId,
            createdAt = now,
            updatedAt = now
        )
        val importedCharacter = (bundle.character ?: CharacterProfile(
            id = UUID.randomUUID().toString(),
            sessionId = newSessionId,
            name = "Персонаж"
        )).copy(
            id = UUID.randomUUID().toString(),
            sessionId = newSessionId
        )
        val importedStats = bundle.customStats.map {
            it.copy(id = UUID.randomUUID().toString(), sessionId = newSessionId)
        }
        repository.createSession(
            session = importedSession,
            character = importedCharacter,
            stats = importedStats,
            rawApiKey = "",
            initialWorldTime = bundle.worldState?.worldTime ?: "День 1"
        )
        val importedMessages = bundle.messages.map {
            it.copy(id = UUID.randomUUID().toString(), sessionId = newSessionId)
        }
        if (importedMessages.isNotEmpty()) {
            repository.replaceMessagesForBranch(newSessionId, importedSession.activeBranchId, importedMessages)
        }
        repository.replaceWorldSnapshotData(
            sessionId = newSessionId,
            worldState = bundle.worldState?.copy(sessionId = newSessionId),
            customStats = importedStats,
            events = bundle.events.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newSessionId) },
            npcs = bundle.npcs.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newSessionId) },
            locations = bundle.locations.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newSessionId) },
            timeline = bundle.timeline.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newSessionId) },
            memories = bundle.memories.map { it.copy(id = UUID.randomUUID().toString(), sessionId = newSessionId) }
        )
        newSessionId
    }

    fun exportSessionJson(agg: SessionAggregate): String {
        val bundle = ChronicleFullSessionBundle(
            session = agg.session,
            character = agg.character,
            customStats = agg.customStats,
            messages = agg.messages,
            worldState = agg.worldState,
            events = agg.events,
            npcs = agg.npcs,
            locations = agg.locations,
            timeline = agg.timeline,
            memories = agg.memories
        )
        return bundleAdapter.toJson(bundle)
    }

    fun buildChatTxt(agg: SessionAggregate): String {
        val sb = StringBuilder()
        sb.appendLine("====================================================")
        sb.appendLine("CHRONICLE — ${agg.session.title}")
        sb.appendLine("Мир: ${agg.session.worldName}")
        sb.appendLine("Персонаж: ${agg.character?.name ?: "—"}")
        sb.appendLine("Ветка: ${agg.session.branchName}")
        sb.appendLine("Экспортировано: ${dateFormatter.format(Date())}")
        sb.appendLine("====================================================")
        sb.appendLine()
        if (agg.session.openingSituation.isNotBlank()) {
            sb.appendLine("[Вводная сцена]")
            sb.appendLine(agg.session.openingSituation.trim())
            sb.appendLine()
        }
        agg.messages.forEach { msg ->
            val speaker = when (msg.role) {
                MessageRole.USER -> "Игрок"
                MessageRole.MODEL -> agg.character?.name ?: "Хроника"
                MessageRole.SYSTEM_NOTE -> "Система"
            }
            val time = dateFormatter.format(Date(msg.createdAt))
            sb.appendLine("[$speaker • $time]")
            sb.appendLine(msg.content.trim())
            sb.appendLine()
        }
        return sb.toString()
    }
}
