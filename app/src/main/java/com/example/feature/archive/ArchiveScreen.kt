package com.example.feature.archive

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.i18n.ChronicleStrings
import com.example.core.model.SessionStatus
import com.example.database.ArchiveSessionItem
import com.example.design.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ArchiveScreen(
    viewModel: ArchiveViewModel,
    strings: ChronicleStrings,
    compactCards: Boolean,
    onCreateSession: () -> Unit,
    onOpenSession: (String) -> Unit,
    onEditSession: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSearchBar by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<ArchiveSessionItem?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val pending = state.pendingExportContent
        if (uri != null && pending != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pending.content.toByteArray(Charsets.UTF_8))
                }
            }.isSuccess
            viewModel.notifyExportComplete(ok)
        }
        viewModel.consumePendingExport()
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val json = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.readText()
            }.getOrNull()
            if (!json.isNullOrBlank()) {
                viewModel.importBundleJson(json)
            }
        }
    }

    LaunchedEffect(state.pendingExportContent) {
        val pending = state.pendingExportContent ?: return@LaunchedEffect
        exportLauncher.launch(pending.fileName)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    ChronicleLiquidBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = ChronicleColors.DustyRose,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = strings.archiveTitle,
                            style = MaterialTheme.typography.headlineLarge,
                            color = ChronicleColors.SoftWhite
                        )
                        Text(
                            text = "${state.totalCount} ${if (state.totalCount == 1) "сессия" else "сессий"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChronicleColors.TextMuted
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { showSearchBar = !showSearchBar },
                        modifier = Modifier.testTag("archive_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Outlined.Search,
                            contentDescription = strings.searchPlaceholder,
                            tint = ChronicleColors.SoftWhite
                        )
                    }
                    IconButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                        modifier = Modifier.testTag("archive_import_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileUpload,
                            contentDescription = "Импорт JSON",
                            tint = ChronicleColors.DustyRose
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showSearchBar, enter = fadeIn(), exit = fadeOut()) {
                ChronicleTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    label = "",
                    placeholder = strings.searchPlaceholder,
                    singleLine = true,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .testTag("archive_search_input")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action + Filters row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ChroniclePrimaryButton(
                    text = strings.newSession,
                    onClick = onCreateSession,
                    icon = Icons.Filled.Add,
                    modifier = Modifier.testTag("new_session_button")
                )

                SortMenuButton(
                    currentSort = state.sortOrder,
                    strings = strings,
                    onSelect = viewModel::setSortOrder
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    ChronicleChip(
                        label = strings.filterAll,
                        selected = state.filter == ArchiveFilter.ALL,
                        onClick = { viewModel.setFilter(ArchiveFilter.ALL) }
                    )
                }
                item {
                    ChronicleChip(
                        label = strings.filterActive,
                        selected = state.filter == ArchiveFilter.ACTIVE,
                        onClick = { viewModel.setFilter(ArchiveFilter.ACTIVE) }
                    )
                }
                item {
                    ChronicleChip(
                        label = strings.filterArchived,
                        selected = state.filter == ArchiveFilter.ARCHIVED,
                        onClick = { viewModel.setFilter(ArchiveFilter.ARCHIVED) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            ChronicleDivider()
            Spacer(modifier = Modifier.height(12.dp))

            if (state.items.isEmpty()) {
                EmptyArchiveState(
                    strings = strings,
                    hasSearchOrFilter = state.totalCount > 0,
                    onCreateSession = onCreateSession,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(state.items, key = { it.session.id }) { item ->
                        ArchiveSessionCard(
                            item = item,
                            strings = strings,
                            compact = compactCards,
                            onOpen = { onOpenSession(item.session.id) },
                            onEdit = { onEditSession(item.session.id) },
                            onDuplicate = { viewModel.duplicateSession(item.session.id) },
                            onToggleArchive = { viewModel.toggleArchive(item) },
                            onExportTxt = { viewModel.prepareExportTxt(item.session.id, item.session.title) },
                            onExportJson = { viewModel.prepareExportJson(item.session.id, item.session.title) },
                            onRequestDelete = { deleteCandidate = item }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = ChronicleColors.ObsidianElevated,
            titleContentColor = ChronicleColors.SoftWhite,
            textContentColor = ChronicleColors.TextSecondary,
            title = { Text("Удалить историю «${target.session.title}»?") },
            text = {
                Text("Будут безвозвратно удалены переписка, персонаж, память, события и снимки этой сессии. Остальные истории останутся нетронутыми.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSession(target.session.id)
                        deleteCandidate = null
                    },
                    modifier = Modifier.testTag("confirm_delete_session")
                ) {
                    Text(strings.deleteAction, color = ChronicleColors.DangerRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(strings.cancel, color = ChronicleColors.SoftWhite)
                }
            }
        )
    }
}

@Composable
private fun SortMenuButton(
    currentSort: ArchiveSortOrder,
    strings: ChronicleStrings,
    onSelect: (ArchiveSortOrder) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val label = when (currentSort) {
        ArchiveSortOrder.RECENT -> strings.sortRecent
        ArchiveSortOrder.NAME -> strings.sortName
        ArchiveSortOrder.STATUS -> strings.sortStatus
    }
    Box {
        ChronicleSecondaryButton(
            text = label,
            onClick = { expanded = true },
            icon = Icons.Outlined.SwapVert
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(ChronicleColors.ObsidianElevated)
        ) {
            DropdownMenuItem(
                text = { Text(strings.sortRecent, color = ChronicleColors.SoftWhite) },
                onClick = {
                    onSelect(ArchiveSortOrder.RECENT)
                    expanded = false
                }
            )
            DropdownMenuItem(
                text = { Text(strings.sortName, color = ChronicleColors.SoftWhite) },
                onClick = {
                    onSelect(ArchiveSortOrder.NAME)
                    expanded = false
                }
            )
            DropdownMenuItem(
                text = { Text(strings.sortStatus, color = ChronicleColors.SoftWhite) },
                onClick = {
                    onSelect(ArchiveSortOrder.STATUS)
                    expanded = false
                }
            )
        }
    }
}

@Composable
private fun EmptyArchiveState(
    strings: ChronicleStrings,
    hasSearchOrFilter: Boolean,
    onCreateSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ChronicleSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            withAmbientGlow = true
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_izenox_archive),
                    contentDescription = "IZENOX atmospheric art",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.84f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    ChronicleColors.DarkPlum.copy(alpha = 0.35f),
                                    ChronicleColors.Obsidian.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (hasSearchOrFilter) "Ничего не найдено" else strings.emptyArchiveTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = ChronicleColors.SoftWhite
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (hasSearchOrFilter) {
                        "Попробуйте изменить поисковый запрос или фильтр статуса."
                    } else {
                        strings.emptyArchiveBody
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChronicleColors.TextSecondary
                )
                if (!hasSearchOrFilter) {
                    Spacer(modifier = Modifier.height(18.dp))
                    ChroniclePrimaryButton(
                        text = strings.createFirstStory,
                        onClick = onCreateSession,
                        icon = Icons.Filled.Create,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_create_story_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchiveSessionCard(
    item: ArchiveSessionItem,
    strings: ChronicleStrings,
    compact: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleArchive: () -> Unit,
    onExportTxt: () -> Unit,
    onExportJson: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateStr = remember(item.session.updatedAt) {
        SimpleDateFormat("dd.MM • HH:mm", Locale.getDefault()).format(Date(item.session.updatedAt))
    }

    val statusText = when (item.session.status) {
        SessionStatus.ACTIVE -> "Активна"
        SessionStatus.PAUSED -> "Пауза"
        SessionStatus.ARCHIVED -> "Архив"
    }
    val statusColor = when (item.session.status) {
        SessionStatus.ACTIVE -> ChronicleColors.DustyRose
        SessionStatus.PAUSED -> ChronicleColors.RumorEventAccent
        SessionStatus.ARCHIVED -> ChronicleColors.TextMuted
    }

    ChronicleSurfaceCard(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("session_card_${item.session.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            CharacterAvatar(
                avatarUri = item.characterAvatarUri,
                characterName = item.characterName,
                size = if (compact) 46.dp else 58.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.session.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = ChronicleColors.SoftWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChronicleColors.TextMuted
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${item.characterName} · ${item.session.worldName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChronicleColors.DustyRose,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    ChronicleBadge(
                        text = statusText,
                        accentColor = statusColor
                    )
                }

                if (!compact) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val preview = item.session.lastMessagePreview.ifBlank {
                        item.session.openingSituation.ifBlank { "История готова к началу..." }
                    }
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChronicleColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!item.hasApiKey) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Требуется API-ключ сессии",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChronicleColors.RumorEventAccent
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("session_menu_${item.session.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Действия",
                        tint = ChronicleColors.TextSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(ChronicleColors.ObsidianElevated)
                ) {
                    DropdownMenuItem(
                        text = { Text(strings.openSession, color = ChronicleColors.SoftWhite) },
                        leadingIcon = { Icon(Icons.Outlined.PlayArrow, null, tint = ChronicleColors.DustyRose) },
                        onClick = { menuExpanded = false; onOpen() }
                    )
                    DropdownMenuItem(
                        text = { Text("Редактировать", color = ChronicleColors.SoftWhite) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = ChronicleColors.TextSecondary) },
                        onClick = { menuExpanded = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.duplicate, color = ChronicleColors.SoftWhite) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, tint = ChronicleColors.TextSecondary) },
                        onClick = { menuExpanded = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (item.session.status == SessionStatus.ARCHIVED) strings.unarchiveAction else strings.archiveAction,
                                color = ChronicleColors.SoftWhite
                            )
                        },
                        leadingIcon = { Icon(Icons.Outlined.Inventory2, null, tint = ChronicleColors.TextSecondary) },
                        onClick = { menuExpanded = false; onToggleArchive() }
                    )
                    DropdownMenuItem(
                        text = { Text("${strings.exportAction} TXT", color = ChronicleColors.SoftWhite) },
                        leadingIcon = { Icon(Icons.Outlined.Description, null, tint = ChronicleColors.TextSecondary) },
                        onClick = { menuExpanded = false; onExportTxt() }
                    )
                    DropdownMenuItem(
                        text = { Text("${strings.exportAction} JSON", color = ChronicleColors.SoftWhite) },
                        leadingIcon = { Icon(Icons.Outlined.DataObject, null, tint = ChronicleColors.TextSecondary) },
                        onClick = { menuExpanded = false; onExportJson() }
                    )
                    HorizontalDivider(color = ChronicleColors.SubtleDivider)
                    DropdownMenuItem(
                        text = { Text(strings.deleteAction, color = ChronicleColors.DangerRose) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = ChronicleColors.DangerRose) },
                        onClick = { menuExpanded = false; onRequestDelete() }
                    )
                }
            }
        }
    }
}
