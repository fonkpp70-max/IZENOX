package com.example.feature.world

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.i18n.ChronicleStrings
import com.example.core.model.*
import com.example.design.*
import kotlin.math.roundToInt

@Composable
fun WorldPanelContent(
    viewModel: WorldPanelViewModel,
    strings: ChronicleStrings,
    onCloseDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showEditWorldDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<WorldEvent?>(null) }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var editingNpc by remember { mutableStateOf<Npc?>(null) }
    var showAddNpcDialog by remember { mutableStateOf(false) }
    var editingLocation by remember { mutableStateOf<LocationInfo?>(null) }
    var showAddLocationDialog by remember { mutableStateOf(false) }
    var editingTimeline by remember { mutableStateOf<TimelineEntry?>(null) }
    var showAddTimelineDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryFact?>(null) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }

    ChronicleLiquidBackdrop(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Atmospheric World Banner Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_izenox_world),
                    contentDescription = "IZENOX world backdrop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.78f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    ChronicleColors.Midnight.copy(alpha = 0.12f),
                                    ChronicleColors.DarkPlum.copy(alpha = 0.35f),
                                    ChronicleColors.Midnight.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.worldState?.worldName ?: strings.worldPanelTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = ChronicleColors.SoftWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.NightsStay,
                            contentDescription = null,
                            tint = ChronicleColors.DustyRose,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = state.worldState?.worldTime ?: "День 1",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChronicleColors.DustyRose
                        )
                    }
                }
                if (onCloseDrawer != null) {
                    IconButton(onClick = onCloseDrawer) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Закрыть панель мира",
                            tint = ChronicleColors.SoftWhite
                        )
                    }
                }
            }
        }

        // 7 World Panel Tabs
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(WorldPanelTab.entries) { tab ->
                val label = when (tab) {
                    WorldPanelTab.OVERVIEW -> strings.tabOverview
                    WorldPanelTab.NEWS -> strings.tabNews
                    WorldPanelTab.EVENTS -> strings.tabEvents
                    WorldPanelTab.CHARACTERS -> strings.tabCharacters
                    WorldPanelTab.LOCATIONS -> strings.tabLocations
                    WorldPanelTab.TIMELINE -> strings.tabTimeline
                    WorldPanelTab.MEMORY -> strings.tabMemory
                }
                ChronicleChip(
                    label = label,
                    selected = state.selectedTab == tab,
                    onClick = { viewModel.selectTab(tab) },
                    modifier = Modifier.testTag("world_tab_${tab.name.lowercase()}")
                )
            }
        }

        ChronicleDivider()

        // Tab Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            when (state.selectedTab) {
                WorldPanelTab.OVERVIEW -> OverviewTab(
                    state = state,
                    strings = strings,
                    onEditWorld = { showEditWorldDialog = true },
                    onUndoChange = viewModel::undoWorldChange
                )
                WorldPanelTab.NEWS -> NewsTab(
                    events = state.events.filter { it.type == WorldEventType.RUMOR || it.type == WorldEventType.BACKGROUND },
                    onAddRumor = { showAddEventDialog = true },
                    onToggleResolved = viewModel::toggleEventResolved,
                    onEdit = { editingEvent = it; showAddEventDialog = true }
                )
                WorldPanelTab.EVENTS -> EventsTab(
                    events = state.events,
                    filter = state.eventFilter,
                    onSelectFilter = viewModel::setEventFilter,
                    onAdd = { editingEvent = null; showAddEventDialog = true },
                    onEdit = { editingEvent = it; showAddEventDialog = true },
                    onToggleResolved = viewModel::toggleEventResolved,
                    onDelete = viewModel::deleteEvent
                )
                WorldPanelTab.CHARACTERS -> CharactersTab(
                    character = state.character,
                    customStats = state.customStats,
                    npcs = state.npcs,
                    onUpdateStat = viewModel::updateStatValue,
                    onAddNpc = { editingNpc = null; showAddNpcDialog = true },
                    onEditNpc = { editingNpc = it; showAddNpcDialog = true },
                    onDeleteNpc = viewModel::deleteNpc
                )
                WorldPanelTab.LOCATIONS -> LocationsTab(
                    locations = state.locations,
                    onAdd = { editingLocation = null; showAddLocationDialog = true },
                    onEdit = { editingLocation = it; showAddLocationDialog = true },
                    onSetCurrent = viewModel::setCurrentLocation,
                    onDelete = viewModel::deleteLocation
                )
                WorldPanelTab.TIMELINE -> TimelineTab(
                    entries = state.timeline,
                    onAdd = { editingTimeline = null; showAddTimelineDialog = true },
                    onEdit = { editingTimeline = it; showAddTimelineDialog = true },
                    onDelete = viewModel::deleteTimelineEntry
                )
                WorldPanelTab.MEMORY -> MemoryTab(
                    memories = state.memories,
                    searchQuery = state.memorySearch,
                    onSearchChange = viewModel::setMemorySearch,
                    onAdd = { editingMemory = null; showAddMemoryDialog = true },
                    onEdit = { editingMemory = it; showAddMemoryDialog = true },
                    onTogglePin = viewModel::toggleMemoryPin,
                    onDelete = viewModel::deleteMemory
                )
            }
        }
    }
    }

    if (showEditWorldDialog && state.worldState != null) {
        EditWorldDialog(
            world = state.worldState!!,
            onDismiss = { showEditWorldDialog = false },
            onSave = { time, ov, atm, plot ->
                viewModel.updateWorldOverview(time, ov, atm, plot)
                showEditWorldDialog = false
            }
        )
    }

    if (showAddEventDialog) {
        EditEventDialog(
            existing = editingEvent,
            defaultType = if (state.selectedTab == WorldPanelTab.NEWS) WorldEventType.RUMOR else WorldEventType.CONFIRMED,
            defaultDate = state.worldState?.worldTime ?: "День 1",
            onDismiss = { showAddEventDialog = false; editingEvent = null },
            onSave = { type, title, desc, date, src, rel ->
                viewModel.saveEvent(editingEvent?.id, type, title, desc, date, src, rel)
                showAddEventDialog = false
                editingEvent = null
            }
        )
    }

    if (showAddNpcDialog) {
        EditNpcDialog(
            existing = editingNpc,
            onDismiss = { showAddNpcDialog = false; editingNpc = null },
            onSave = { name, role, status, rUser, rHero, notes, trust ->
                viewModel.saveNpc(editingNpc?.id, name, role, status, rUser, rHero, notes, trust)
                showAddNpcDialog = false
                editingNpc = null
            }
        )
    }

    if (showAddLocationDialog) {
        EditLocationDialog(
            existing = editingLocation,
            onDismiss = { showAddLocationDialog = false; editingLocation = null },
            onSave = { name, desc, curState, note, isCur ->
                viewModel.saveLocation(editingLocation?.id, name, desc, curState, note, isCur)
                showAddLocationDialog = false
                editingLocation = null
            }
        )
    }

    if (showAddTimelineDialog) {
        EditTimelineDialog(
            existing = editingTimeline,
            defaultDate = state.worldState?.worldTime ?: "День 1",
            onDismiss = { showAddTimelineDialog = false; editingTimeline = null },
            onSave = { date, title, summary ->
                viewModel.saveTimelineEntry(editingTimeline?.id, date, title, summary)
                showAddTimelineDialog = false
                editingTimeline = null
            }
        )
    }

    if (showAddMemoryDialog) {
        EditMemoryDialog(
            existing = editingMemory,
            onDismiss = { showAddMemoryDialog = false; editingMemory = null },
            onSave = { cat, fact, imp, pin, kw ->
                viewModel.saveMemory(editingMemory?.id, cat, fact, imp, pin, kw)
                showAddMemoryDialog = false
                editingMemory = null
            }
        )
    }
}

@Composable
private fun OverviewTab(
    state: WorldPanelUiState,
    strings: ChronicleStrings,
    onEditWorld: () -> Unit,
    onUndoChange: (String) -> Unit
) {
    val world = state.worldState
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth(), withAmbientGlow = true) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Состояние мира",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChronicleColors.SoftWhite
                        )
                        IconButton(onClick = onEditWorld) {
                            Icon(Icons.Outlined.Edit, "Редактировать мир", tint = ChronicleColors.DustyRose)
                        }
                    }
                    Text(
                        text = world?.overview?.ifBlank { "Описание мира пока не задано." } ?: "—",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChronicleColors.TextSecondary
                    )
                    if (!world?.atmosphere.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Атмосфера: ${world?.atmosphere}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChronicleColors.DustyRose
                        )
                    }
                    if (!world?.activePlotSummary.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ChronicleDivider()
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Текущая обстановка",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChronicleColors.TextMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = world?.activePlotSummary.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ChronicleColors.SoftWhite
                        )
                    }
                }
            }
        }

        // Quick counters
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickStatPill("События", "${state.events.size}", Modifier.weight(1f))
                QuickStatPill("NPC", "${state.npcs.size}", Modifier.weight(1f))
                QuickStatPill("Память", "${state.memories.size}", Modifier.weight(1f))
            }
        }

        // World Engine Change History with Undo
        item {
            Text(
                text = "Журнал изменений World Engine",
                style = MaterialTheme.typography.titleMedium,
                color = ChronicleColors.SoftWhite,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (state.changeRecords.isEmpty()) {
            item {
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Автоматические изменения мира появятся здесь по мере развития сцены.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChronicleColors.TextMuted,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(state.changeRecords, key = { it.id }) { rec ->
                ChronicleSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (rec.isReverted) ChronicleColors.Obsidian else ChronicleColors.ObsidianElevated
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ChronicleBadge(
                                    text = rec.changeType,
                                    accentColor = if (rec.isReverted) ChronicleColors.TextMuted else ChronicleColors.DustyRose
                                )
                                Text(
                                    text = rec.worldDate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChronicleColors.TextMuted
                                )
                            }
                            if (rec.isReverted) {
                                ChronicleBadge(text = strings.revertedLabel, accentColor = ChronicleColors.TextMuted)
                            } else {
                                TextButton(
                                    onClick = { onUndoChange(rec.id) },
                                    modifier = Modifier.testTag("undo_record_${rec.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = null,
                                        tint = ChronicleColors.DustyRose,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.undoChange, color = ChronicleColors.DustyRose)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = rec.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (rec.isReverted) ChronicleColors.TextMuted else ChronicleColors.SoftWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStatPill(label: String, count: String, modifier: Modifier = Modifier) {
    ChronicleSurfaceCard(modifier = modifier, containerColor = ChronicleColors.DarkPlum.copy(alpha = 0.45f)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoCodeFont),
                color = ChronicleColors.DustyRose
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ChronicleColors.TextSecondary
            )
        }
    }
}

@Composable
private fun NewsTab(
    events: List<WorldEvent>,
    onAddRumor: () -> Unit,
    onToggleResolved: (WorldEvent) -> Unit,
    onEdit: (WorldEvent) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Новости и слухи мира", style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                ChronicleSecondaryButton("Добавить", onClick = onAddRumor, icon = Icons.Filled.Add)
            }
        }
        if (events.isEmpty()) {
            item {
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Слухи и фоновые новости появятся, когда мир начнёт меняться за пределами сцены.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChronicleColors.TextMuted,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(events, key = { it.id }) { ev ->
                EventItemCard(ev, onEdit = { onEdit(ev) }, onToggleResolved = { onToggleResolved(ev) }, onDelete = null)
            }
        }
    }
}

@Composable
private fun EventsTab(
    events: List<WorldEvent>,
    filter: WorldEventType?,
    onSelectFilter: (WorldEventType?) -> Unit,
    onAdd: () -> Unit,
    onEdit: (WorldEvent) -> Unit,
    onToggleResolved: (WorldEvent) -> Unit,
    onDelete: (String) -> Unit
) {
    val shown = if (filter == null) events else events.filter { it.type == filter }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("События", style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                ChronicleSecondaryButton("Добавить", onClick = onAdd, icon = Icons.Filled.Add)
            }
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { ChronicleChip("Все", filter == null, { onSelectFilter(null) }) }
                item { ChronicleChip("CONFIRMED", filter == WorldEventType.CONFIRMED, { onSelectFilter(WorldEventType.CONFIRMED) }) }
                item { ChronicleChip("BACKGROUND", filter == WorldEventType.BACKGROUND, { onSelectFilter(WorldEventType.BACKGROUND) }) }
                item { ChronicleChip("RUMOR", filter == WorldEventType.RUMOR, { onSelectFilter(WorldEventType.RUMOR) }) }
            }
        }
        if (shown.isEmpty()) {
            item {
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text("События отсутствуют.", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextMuted, modifier = Modifier.padding(14.dp))
                }
            }
        } else {
            items(shown, key = { it.id }) { ev ->
                EventItemCard(
                    event = ev,
                    onEdit = { onEdit(ev) },
                    onToggleResolved = { onToggleResolved(ev) },
                    onDelete = { onDelete(ev.id) }
                )
            }
        }
    }
}

@Composable
private fun EventItemCard(
    event: WorldEvent,
    onEdit: () -> Unit,
    onToggleResolved: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val badgeColor = when (event.type) {
        WorldEventType.CONFIRMED -> ChronicleColors.ConfirmedAccent
        WorldEventType.BACKGROUND -> ChronicleColors.BackgroundEventAccent
        WorldEventType.RUMOR -> ChronicleColors.RumorEventAccent
    }
    ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ChronicleBadge(text = event.type.name, accentColor = badgeColor)
                    Text(event.worldDate, style = MaterialTheme.typography.labelSmall, color = ChronicleColors.TextMuted)
                }
                Row {
                    IconButton(onClick = onToggleResolved, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (event.isResolved) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = "Завершено",
                            tint = if (event.isResolved) ChronicleColors.SuccessTint else ChronicleColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Edit, "Редактировать", tint = ChronicleColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, "Удалить", tint = ChronicleColors.DangerRose, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(event.title, style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
            Spacer(modifier = Modifier.height(4.dp))
            Text(event.description, style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Источник: ${event.source}",
                style = MaterialTheme.typography.labelSmall,
                color = ChronicleColors.TextMuted
            )
        }
    }
}

@Composable
private fun CharactersTab(
    character: CharacterProfile?,
    customStats: List<CustomStat>,
    npcs: List<Npc>,
    onUpdateStat: (CustomStat, Int) -> Unit,
    onAddNpc: () -> Unit,
    onEditNpc: (Npc) -> Unit,
    onDeleteNpc: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        if (character != null) {
            item {
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth(), withAmbientGlow = true) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CharacterAvatar(character.avatarUri, character.name, size = 48.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(character.name, style = MaterialTheme.typography.titleLarge, color = ChronicleColors.SoftWhite)
                                Text(
                                    text = character.attitudeToUser.ifBlank { "Основной персонаж" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChronicleColors.DustyRose
                                )
                            }
                        }
                        if (customStats.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            ChronicleDivider()
                            Spacer(modifier = Modifier.height(8.dp))
                            customStats.forEach { stat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(stat.name, style = MaterialTheme.typography.bodySmall, color = ChronicleColors.SoftWhite)
                                    Text(
                                        text = "${stat.value} / ${stat.max}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChronicleColors.DustyRose
                                    )
                                }
                                Slider(
                                    value = stat.value.toFloat(),
                                    onValueChange = { onUpdateStat(stat, it.roundToInt()) },
                                    valueRange = stat.min.toFloat()..stat.max.toFloat()
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("NPC и отношения", style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                ChronicleSecondaryButton("Добавить NPC", onClick = onAddNpc, icon = Icons.Filled.Add)
            }
        }

        if (npcs.isEmpty()) {
            item {
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Второстепенные персонажи появятся по мере развития истории.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChronicleColors.TextMuted,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(npcs, key = { it.id }) { npc ->
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(npc.name, style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                                Text("${npc.role} • ${npc.status}", style = MaterialTheme.typography.labelSmall, color = ChronicleColors.DustyRose)
                            }
                            ChronicleBadge(text = "Доверие ${npc.trustLevel}%")
                            IconButton(onClick = { onEditNpc(npc) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Outlined.Edit, "Редактировать", tint = ChronicleColors.TextSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteNpc(npc.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Outlined.DeleteOutline, "Удалить", tint = ChronicleColors.DangerRose, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (npc.relationshipToUser.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("К игроку: ${npc.relationshipToUser}", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextSecondary)
                        }
                        if (npc.relationshipToHero.isNotBlank()) {
                            Text("К герою: ${npc.relationshipToHero}", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextSecondary)
                        }
                        if (npc.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(npc.notes, style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationsTab(
    locations: List<LocationInfo>,
    onAdd: () -> Unit,
    onEdit: (LocationInfo) -> Unit,
    onSetCurrent: (LocationInfo) -> Unit,
    onDelete: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Локации мира", style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                ChronicleSecondaryButton("Добавить", onClick = onAdd, icon = Icons.Filled.Add)
            }
        }
        if (locations.isEmpty()) {
            item {
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Локации ещё не открыты.", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextMuted, modifier = Modifier.padding(14.dp))
                }
            }
        } else {
            items(locations, key = { it.id }) { loc ->
                ChronicleSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (loc.isCurrent) ChronicleColors.DustyRose else ChronicleColors.HairlineBorder
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                Text(loc.name, style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                                if (loc.isCurrent) ChronicleBadge("Текущая")
                            }
                            if (!loc.isCurrent) {
                                TextButton(onClick = { onSetCurrent(loc) }) {
                                    Text("Сделать текущей", color = ChronicleColors.DustyRose)
                                }
                            }
                            IconButton(onClick = { onEdit(loc) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Outlined.Edit, "Редактировать", tint = ChronicleColors.TextSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDelete(loc.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Outlined.DeleteOutline, "Удалить", tint = ChronicleColors.DangerRose, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (loc.currentState.isNotBlank()) {
                            Text("Состояние: ${loc.currentState}", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.DustyRose)
                        }
                        if (loc.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(loc.description, style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextSecondary)
                        }
                        if (loc.activeEventsNote.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Происходит: ${loc.activeEventsNote}", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineTab(
    entries: List<TimelineEntry>,
    onAdd: () -> Unit,
    onEdit: (TimelineEntry) -> Unit,
    onDelete: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Хронология мира", style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                ChronicleSecondaryButton("Добавить", onClick = onAdd, icon = Icons.Filled.Add)
            }
        }
        if (entries.isEmpty()) {
            item {
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Хронология пока пуста.", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextMuted, modifier = Modifier.padding(14.dp))
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChronicleBadge(entry.worldDate)
                            Row {
                                IconButton(onClick = { onEdit(entry) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Outlined.Edit, "Редактировать", tint = ChronicleColors.TextSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDelete(entry.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Outlined.DeleteOutline, "Удалить", tint = ChronicleColors.DangerRose, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(entry.title, style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(entry.summary, style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryTab(
    memories: List<MemoryFact>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (MemoryFact) -> Unit,
    onTogglePin: (MemoryFact) -> Unit,
    onDelete: (String) -> Unit
) {
    val q = searchQuery.trim().lowercase()
    val shown = if (q.isEmpty()) memories else memories.filter {
        it.fact.lowercase().contains(q) ||
            it.category.lowercase().contains(q) ||
            it.keywords.any { kw -> kw.lowercase().contains(q) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Долговременная память", style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                ChronicleSecondaryButton("Добавить факт", onClick = onAdd, icon = Icons.Filled.Add)
            }
            Spacer(modifier = Modifier.height(8.dp))
            ChronicleTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                label = "",
                placeholder = "Поиск по фактам и ключевым словам...",
                singleLine = true
            )
        }
        if (shown.isEmpty()) {
            item {
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Факты памяти ещё не записаны.", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextMuted, modifier = Modifier.padding(14.dp))
                }
            }
        } else {
            items(shown, key = { it.id }) { mem ->
                ChronicleSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (mem.isPinned) ChronicleColors.DustyRose.copy(alpha = 0.6f) else ChronicleColors.HairlineBorder
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                ChronicleBadge(mem.category)
                                Text(
                                    text = "Важность ${mem.importance}/100",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChronicleColors.TextMuted
                                )
                            }
                            Row {
                                IconButton(onClick = { onTogglePin(mem) }, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        imageVector = if (mem.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = "Закрепить",
                                        tint = if (mem.isPinned) ChronicleColors.DustyRose else ChronicleColors.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { onEdit(mem) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Outlined.Edit, "Редактировать", tint = ChronicleColors.TextSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDelete(mem.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Outlined.DeleteOutline, "Удалить", tint = ChronicleColors.DangerRose, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(mem.fact, style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                        if (mem.keywords.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = mem.keywords.joinToString(" • ") { "#$it" },
                                style = MaterialTheme.typography.labelSmall,
                                color = ChronicleColors.DustyRose
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditWorldDialog(
    world: WorldState,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var time by remember { mutableStateOf(world.worldTime) }
    var overview by remember { mutableStateOf(world.overview) }
    var atmosphere by remember { mutableStateOf(world.atmosphere) }
    var plot by remember { mutableStateOf(world.activePlotSummary) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChronicleColors.ObsidianElevated,
        titleContentColor = ChronicleColors.SoftWhite,
        title = { Text("Редактирование мира") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChronicleTextField(time, { time = it }, "Время мира", singleLine = true)
                ChronicleTextField(overview, { overview = it }, "Описание мира", minLines = 3)
                ChronicleTextField(atmosphere, { atmosphere = it }, "Атмосфера", singleLine = true)
                ChronicleTextField(plot, { plot = it }, "Текущая обстановка", minLines = 2)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(time, overview, atmosphere, plot) }) {
                Text("Сохранить", color = ChronicleColors.DustyRose)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена", color = ChronicleColors.SoftWhite) }
        }
    )
}

@Composable
private fun EditEventDialog(
    existing: WorldEvent?,
    defaultType: WorldEventType,
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (WorldEventType, String, String, String, String, List<String>) -> Unit
) {
    var type by remember { mutableStateOf(existing?.type ?: defaultType) }
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var desc by remember { mutableStateOf(existing?.description.orEmpty()) }
    var date by remember { mutableStateOf(existing?.worldDate ?: defaultDate) }
    var source by remember { mutableStateOf(existing?.source ?: "Игрок") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChronicleColors.ObsidianElevated,
        titleContentColor = ChronicleColors.SoftWhite,
        title = { Text(if (existing == null) "Новое событие" else "Редактировать событие") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WorldEventType.entries.forEach { t ->
                        ChronicleChip(t.name, type == t, { type = t })
                    }
                }
                ChronicleTextField(title, { title = it }, "Заголовок", singleLine = true)
                ChronicleTextField(desc, { desc = it }, "Описание", minLines = 3)
                ChronicleTextField(date, { date = it }, "Дата мира", singleLine = true)
                ChronicleTextField(source, { source = it }, "Источник", singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(type, title, desc, date, source, existing?.relatedEntities ?: emptyList()) },
                enabled = title.isNotBlank()
            ) {
                Text("Сохранить", color = ChronicleColors.DustyRose)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = ChronicleColors.SoftWhite) } }
    )
}

@Composable
private fun EditNpcDialog(
    existing: Npc?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, Int) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var role by remember { mutableStateOf(existing?.role.orEmpty()) }
    var status by remember { mutableStateOf(existing?.status ?: "Активен") }
    var rUser by remember { mutableStateOf(existing?.relationshipToUser.orEmpty()) }
    var rHero by remember { mutableStateOf(existing?.relationshipToHero.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var trust by remember { mutableStateOf((existing?.trustLevel ?: 50).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChronicleColors.ObsidianElevated,
        titleContentColor = ChronicleColors.SoftWhite,
        title = { Text(if (existing == null) "Новый NPC" else "Редактировать NPC") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChronicleTextField(name, { name = it }, "Имя", singleLine = true)
                ChronicleTextField(role, { role = it }, "Роль", singleLine = true)
                ChronicleTextField(status, { status = it }, "Статус", singleLine = true)
                ChronicleTextField(rUser, { rUser = it }, "Отношение к игроку", singleLine = true)
                ChronicleTextField(rHero, { rHero = it }, "Отношение к герою", singleLine = true)
                ChronicleTextField(notes, { notes = it }, "Заметки", minLines = 2)
                Text("Доверие: ${trust.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = ChronicleColors.DustyRose)
                Slider(value = trust, onValueChange = { trust = it }, valueRange = 0f..100f)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, role, status, rUser, rHero, notes, trust.roundToInt()) }, enabled = name.isNotBlank()) {
                Text("Сохранить", color = ChronicleColors.DustyRose)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = ChronicleColors.SoftWhite) } }
    )
}

@Composable
private fun EditLocationDialog(
    existing: LocationInfo?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var desc by remember { mutableStateOf(existing?.description.orEmpty()) }
    var curState by remember { mutableStateOf(existing?.currentState.orEmpty()) }
    var note by remember { mutableStateOf(existing?.activeEventsNote.orEmpty()) }
    var isCurrent by remember { mutableStateOf(existing?.isCurrent ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChronicleColors.ObsidianElevated,
        titleContentColor = ChronicleColors.SoftWhite,
        title = { Text(if (existing == null) "Новая локация" else "Редактировать локацию") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChronicleTextField(name, { name = it }, "Название", singleLine = true)
                ChronicleTextField(desc, { desc = it }, "Описание", minLines = 2)
                ChronicleTextField(curState, { curState = it }, "Состояние", singleLine = true)
                ChronicleTextField(note, { note = it }, "Происходящее", minLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isCurrent, onCheckedChange = { isCurrent = it })
                    Text("Текущая локация сцены", color = ChronicleColors.SoftWhite)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, desc, curState, note, isCurrent) }, enabled = name.isNotBlank()) {
                Text("Сохранить", color = ChronicleColors.DustyRose)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = ChronicleColors.SoftWhite) } }
    )
}

@Composable
private fun EditTimelineDialog(
    existing: TimelineEntry?,
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var date by remember { mutableStateOf(existing?.worldDate ?: defaultDate) }
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var summary by remember { mutableStateOf(existing?.summary.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChronicleColors.ObsidianElevated,
        titleContentColor = ChronicleColors.SoftWhite,
        title = { Text(if (existing == null) "Новая веха хронологии" else "Редактировать веху") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChronicleTextField(date, { date = it }, "Игровая дата", singleLine = true)
                ChronicleTextField(title, { title = it }, "Заголовок", singleLine = true)
                ChronicleTextField(summary, { summary = it }, "Суть события", minLines = 3)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(date, title, summary) }, enabled = title.isNotBlank()) {
                Text("Сохранить", color = ChronicleColors.DustyRose)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = ChronicleColors.SoftWhite) } }
    )
}

@Composable
private fun EditMemoryDialog(
    existing: MemoryFact?,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Boolean, String) -> Unit
) {
    var category by remember { mutableStateOf(existing?.category ?: "Факт") }
    var fact by remember { mutableStateOf(existing?.fact.orEmpty()) }
    var importance by remember { mutableStateOf((existing?.importance ?: 75).toFloat()) }
    var isPinned by remember { mutableStateOf(existing?.isPinned ?: false) }
    var keywords by remember { mutableStateOf(existing?.keywords?.joinToString(", ").orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChronicleColors.ObsidianElevated,
        titleContentColor = ChronicleColors.SoftWhite,
        title = { Text(if (existing == null) "Новый факт памяти" else "Редактировать память") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChronicleTextField(category, { category = it }, "Категория", singleLine = true)
                ChronicleTextField(fact, { fact = it }, "Факт *", minLines = 3)
                ChronicleTextField(keywords, { keywords = it }, "Ключевые слова (через запятую)", singleLine = true)
                Text("Важность: ${importance.roundToInt()}/100", style = MaterialTheme.typography.labelSmall, color = ChronicleColors.DustyRose)
                Slider(value = importance, onValueChange = { importance = it }, valueRange = 1f..100f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isPinned, onCheckedChange = { isPinned = it })
                    Text("Закрепить в контексте (L2)", color = ChronicleColors.SoftWhite)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(category, fact, importance.roundToInt(), isPinned, keywords) }, enabled = fact.isNotBlank()) {
                Text("Сохранить", color = ChronicleColors.DustyRose)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = ChronicleColors.SoftWhite) } }
    )
}
