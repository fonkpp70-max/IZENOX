package com.example.feature.world

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.AppContainer
import com.example.core.model.*
import com.example.database.ChronicleRepository
import com.example.world_engine.WorldEngine
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

enum class WorldPanelTab {
    OVERVIEW,
    NEWS,
    EVENTS,
    CHARACTERS,
    LOCATIONS,
    TIMELINE,
    MEMORY
}

data class WorldPanelUiState(
    val sessionId: String = "",
    val selectedTab: WorldPanelTab = WorldPanelTab.OVERVIEW,
    val worldState: WorldState? = null,
    val character: CharacterProfile? = null,
    val customStats: List<CustomStat> = emptyList(),
    val events: List<WorldEvent> = emptyList(),
    val npcs: List<Npc> = emptyList(),
    val locations: List<LocationInfo> = emptyList(),
    val timeline: List<TimelineEntry> = emptyList(),
    val memories: List<MemoryFact> = emptyList(),
    val changeRecords: List<WorldChangeRecord> = emptyList(),
    val eventFilter: WorldEventType? = null,
    val memorySearch: String = "",
    val feedbackMessage: String? = null
)

class WorldPanelViewModel(
    private val repository: ChronicleRepository,
    private val worldEngine: WorldEngine,
    initialSessionId: String
) : ViewModel() {

    private val sessionIdFlow = MutableStateFlow(initialSessionId)
    private val selectedTabFlow = MutableStateFlow(WorldPanelTab.OVERVIEW)
    private val eventFilterFlow = MutableStateFlow<WorldEventType?>(null)
    private val memorySearchFlow = MutableStateFlow("")
    private val feedbackFlow = MutableStateFlow<String?>(null)

    @Suppress("OPT_IN_USAGE")
    val uiState: StateFlow<WorldPanelUiState> = sessionIdFlow.flatMapLatest { sid ->
        if (sid.isBlank()) {
            flowOf(WorldPanelUiState())
        } else {
            combine(
                repository.observeWorldState(sid),
                repository.observeCharacter(sid),
                repository.observeCustomStats(sid),
                repository.observeWorldEvents(sid),
                repository.observeNpcs(sid)
            ) { world, char, stats, events, npcs ->
                PartialWorldGroup1(world, char, stats, events, npcs)
            }.combine(
                combine(
                    repository.observeLocations(sid),
                    repository.observeTimeline(sid),
                    repository.observeMemories(sid),
                    repository.observeChangeRecords(sid)
                ) { locs, timeline, memories, records ->
                    PartialWorldGroup2(locs, timeline, memories, records)
                }
            ) { g1, g2 ->
                g1 to g2
            }.combine(
                combine(selectedTabFlow, eventFilterFlow, memorySearchFlow, feedbackFlow) { tab, evFilter, memQuery, fb ->
                    PartialUiControls(tab, evFilter, memQuery, fb)
                }
            ) { (g1, g2), controls ->
                WorldPanelUiState(
                    sessionId = sid,
                    selectedTab = controls.tab,
                    worldState = g1.world,
                    character = g1.char,
                    customStats = g1.stats,
                    events = g1.events,
                    npcs = g1.npcs,
                    locations = g2.locs,
                    timeline = g2.timeline,
                    memories = g2.memories,
                    changeRecords = g2.records,
                    eventFilter = controls.evFilter,
                    memorySearch = controls.memQuery,
                    feedbackMessage = controls.feedback
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WorldPanelUiState(sessionId = initialSessionId)
    )

    private data class PartialWorldGroup1(
        val world: WorldState?,
        val char: CharacterProfile?,
        val stats: List<CustomStat>,
        val events: List<WorldEvent>,
        val npcs: List<Npc>
    )

    private data class PartialWorldGroup2(
        val locs: List<LocationInfo>,
        val timeline: List<TimelineEntry>,
        val memories: List<MemoryFact>,
        val records: List<WorldChangeRecord>
    )

    private data class PartialUiControls(
        val tab: WorldPanelTab,
        val evFilter: WorldEventType?,
        val memQuery: String,
        val feedback: String?
    )

    fun setSessionId(sessionId: String) {
        if (sessionIdFlow.value != sessionId) {
            sessionIdFlow.value = sessionId
        }
    }

    fun selectTab(tab: WorldPanelTab) {
        selectedTabFlow.value = tab
    }

    fun setEventFilter(type: WorldEventType?) {
        eventFilterFlow.value = type
    }

    fun setMemorySearch(query: String) {
        memorySearchFlow.value = query
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }

    fun updateWorldOverview(worldTime: String, overview: String, atmosphere: String, activePlot: String) {
        val current = uiState.value.worldState ?: return
        viewModelScope.launch {
            repository.upsertWorldState(
                current.copy(
                    worldTime = worldTime.trim().ifBlank { current.worldTime },
                    overview = overview.trim(),
                    atmosphere = atmosphere.trim(),
                    activePlotSummary = activePlot.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
            feedbackFlow.value = "Состояние мира обновлено"
        }
    }

    fun undoWorldChange(recordId: String) {
        viewModelScope.launch {
            worldEngine.undoChangeRecord(recordId)
                .onSuccess { feedbackFlow.value = "Изменение мира отменено" }
                .onFailure { feedbackFlow.value = "Ошибка отката: ${it.localizedMessage}" }
        }
    }

    fun saveEvent(
        existingId: String?,
        type: WorldEventType,
        title: String,
        description: String,
        worldDate: String,
        source: String,
        related: List<String>
    ) {
        val sid = sessionIdFlow.value.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            val event = WorldEvent(
                id = existingId ?: UUID.randomUUID().toString(),
                sessionId = sid,
                worldDate = worldDate.ifBlank { uiState.value.worldState?.worldTime ?: "День 1" },
                type = type,
                title = title.trim(),
                description = description.trim(),
                source = source.ifBlank { "Редактор" },
                relatedEntities = related
            )
            repository.upsertWorldEvent(event)
            feedbackFlow.value = "Событие сохранено"
        }
    }

    fun toggleEventResolved(event: WorldEvent) {
        viewModelScope.launch {
            repository.upsertWorldEvent(event.copy(isResolved = !event.isResolved))
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch { repository.deleteWorldEvent(eventId) }
    }

    fun saveNpc(
        existingId: String?,
        name: String,
        role: String,
        status: String,
        relUser: String,
        relHero: String,
        notes: String,
        trust: Int
    ) {
        val sid = sessionIdFlow.value.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            repository.upsertNpc(
                Npc(
                    id = existingId ?: UUID.randomUUID().toString(),
                    sessionId = sid,
                    name = name.trim(),
                    role = role.trim(),
                    status = status.trim().ifBlank { "Активен" },
                    relationshipToUser = relUser.trim(),
                    relationshipToHero = relHero.trim(),
                    notes = notes.trim(),
                    trustLevel = trust.coerceIn(0, 100)
                )
            )
            feedbackFlow.value = "Персонаж мира сохранён"
        }
    }

    fun deleteNpc(npcId: String) {
        viewModelScope.launch { repository.deleteNpc(npcId) }
    }

    fun saveLocation(
        existingId: String?,
        name: String,
        description: String,
        currentState: String,
        activeEventsNote: String,
        isCurrent: Boolean
    ) {
        val sid = sessionIdFlow.value.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            if (isCurrent) {
                uiState.value.locations.filter { it.isCurrent && it.id != existingId }.forEach {
                    repository.upsertLocation(it.copy(isCurrent = false))
                }
            }
            repository.upsertLocation(
                LocationInfo(
                    id = existingId ?: UUID.randomUUID().toString(),
                    sessionId = sid,
                    name = name.trim(),
                    description = description.trim(),
                    currentState = currentState.trim(),
                    activeEventsNote = activeEventsNote.trim(),
                    isCurrent = isCurrent
                )
            )
            feedbackFlow.value = "Локация сохранена"
        }
    }

    fun setCurrentLocation(location: LocationInfo) {
        viewModelScope.launch {
            uiState.value.locations.filter { it.isCurrent }.forEach {
                repository.upsertLocation(it.copy(isCurrent = false))
            }
            repository.upsertLocation(location.copy(isCurrent = true, updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteLocation(locationId: String) {
        viewModelScope.launch { repository.deleteLocation(locationId) }
    }

    fun saveTimelineEntry(
        existingId: String?,
        worldDate: String,
        title: String,
        summary: String
    ) {
        val sid = sessionIdFlow.value.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            val nextOrder = (uiState.value.timeline.maxOfOrNull { it.orderIndex } ?: 0) + 1
            val existing = uiState.value.timeline.firstOrNull { it.id == existingId }
            repository.upsertTimelineEntry(
                TimelineEntry(
                    id = existingId ?: UUID.randomUUID().toString(),
                    sessionId = sid,
                    worldDate = worldDate.ifBlank { uiState.value.worldState?.worldTime ?: "День 1" },
                    title = title.trim(),
                    summary = summary.trim(),
                    orderIndex = existing?.orderIndex ?: nextOrder
                )
            )
            feedbackFlow.value = "Запись хронологии сохранена"
        }
    }

    fun deleteTimelineEntry(entryId: String) {
        viewModelScope.launch { repository.deleteTimelineEntry(entryId) }
    }

    fun saveMemory(
        existingId: String?,
        category: String,
        fact: String,
        importance: Int,
        isPinned: Boolean,
        keywordsRaw: String
    ) {
        val sid = sessionIdFlow.value.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            val keywords = keywordsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            repository.upsertMemory(
                MemoryFact(
                    id = existingId ?: UUID.randomUUID().toString(),
                    sessionId = sid,
                    category = category.trim().ifBlank { "Факт" },
                    fact = fact.trim(),
                    importance = importance.coerceIn(1, 100),
                    isPinned = isPinned,
                    keywords = keywords
                )
            )
            feedbackFlow.value = "Факт памяти сохранён"
        }
    }

    fun toggleMemoryPin(memory: MemoryFact) {
        viewModelScope.launch {
            repository.upsertMemory(memory.copy(isPinned = !memory.isPinned))
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch { repository.deleteMemory(memoryId) }
    }

    fun updateStatValue(stat: CustomStat, newValue: Int) {
        viewModelScope.launch {
            repository.upsertCustomStat(stat.copy(value = newValue.coerceIn(stat.min, stat.max)))
        }
    }

    class Factory(
        private val container: AppContainer,
        private val initialSessionId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorldPanelViewModel(
                repository = container.repository,
                worldEngine = container.worldEngine,
                initialSessionId = initialSessionId
            ) as T
        }
    }
}
