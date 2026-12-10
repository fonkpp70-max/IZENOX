package com.example.feature.session

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.i18n.ChronicleStrings
import com.example.core.model.Message
import com.example.core.model.MessageRole
import com.example.core.model.ResponseLength
import com.example.core.model.WorldChangeRecord
import com.example.design.*
import com.example.feature.world.WorldPanelContent
import com.example.feature.world.WorldPanelViewModel

@Composable
fun SessionScreen(
    sessionViewModel: SessionViewModel,
    worldPanelViewModel: WorldPanelViewModel,
    strings: ChronicleStrings,
    onBackToArchive: () -> Unit,
    onEditSession: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by sessionViewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    var showWorldDrawer by remember { mutableStateOf(false) }
    var showSnapshotsDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<Message?>(null) }
    var deletingMessage by remember { mutableStateOf<Message?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val pending = state.pendingExport
        if (uri != null && pending != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pending.second.toByteArray(Charsets.UTF_8))
                }
            }.isSuccess
            sessionViewModel.notifySaved(ok)
        }
        sessionViewModel.consumePendingExport()
    }

    LaunchedEffect(state.pendingExport) {
        val pending = state.pendingExport ?: return@LaunchedEffect
        exportLauncher.launch(pending.first)
    }

    // Close World Panel drawer cleanly on system back before navigating away
    BackHandler(enabled = showWorldDrawer) {
        showWorldDrawer = false
    }

    // Scroll smoothly to latest message or streaming chunk
    LaunchedEffect(state.messages.size, state.streamingText.length) {
        val total = state.messages.size + if (state.isGenerating) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.feedbackToast) {
        state.feedbackToast?.let {
            snackbarHostState.showSnackbar(it)
            sessionViewModel.clearFeedback()
        }
    }

    val recordById = remember(state.changeRecords) {
        state.changeRecords.associateBy { it.id }
    }

    ChronicleLiquidBackdrop(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top Glass Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ChronicleColors.ObsidianElevated.copy(alpha = 0.86f),
                                ChronicleColors.Obsidian.copy(alpha = 0.68f)
                            )
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackToArchive, modifier = Modifier.testTag("session_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "К архиву",
                        tint = ChronicleColors.SoftWhite
                    )
                }

                CharacterAvatar(
                    avatarUri = state.character?.avatarUri,
                    characterName = state.character?.name ?: "C",
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.character?.name ?: state.session?.title ?: "Хроника",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChronicleColors.SoftWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = state.worldState?.worldName ?: state.session?.worldName.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = ChronicleColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (state.isOnline) ChronicleColors.SuccessTint else ChronicleColors.RumorEventAccent)
                        )
                        Text(
                            text = if (state.isOnline) "Готово" else "Оффлайн",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isOnline) ChronicleColors.SuccessTint else ChronicleColors.RumorEventAccent
                        )
                    }
                }

                Box {
                    IconButton(onClick = { showOverflowMenu = true }, modifier = Modifier.testTag("session_menu_button")) {
                        Icon(Icons.Filled.MoreVert, "Меню сессии", tint = ChronicleColors.SoftWhite)
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        modifier = Modifier.background(ChronicleColors.ObsidianElevated)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Настройки истории и API", color = ChronicleColors.SoftWhite) },
                            leadingIcon = { Icon(Icons.Outlined.Tune, null, tint = ChronicleColors.DustyRose) },
                            onClick = {
                                showOverflowMenu = false
                                state.session?.id?.let(onEditSession)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.contextInspector, color = ChronicleColors.SoftWhite) },
                            leadingIcon = { Icon(Icons.Outlined.Psychology, null, tint = ChronicleColors.TextSecondary) },
                            onClick = {
                                showOverflowMenu = false
                                sessionViewModel.inspectCurrentContext()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.snapshotsTitle, color = ChronicleColors.SoftWhite) },
                            leadingIcon = { Icon(Icons.Outlined.AccountTree, null, tint = ChronicleColors.TextSecondary) },
                            onClick = {
                                showOverflowMenu = false
                                showSnapshotsDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Локальный бэкап", color = ChronicleColors.SoftWhite) },
                            leadingIcon = { Icon(Icons.Outlined.Backup, null, tint = ChronicleColors.TextSecondary) },
                            onClick = {
                                showOverflowMenu = false
                                sessionViewModel.createBackup()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Экспорт TXT", color = ChronicleColors.SoftWhite) },
                            leadingIcon = { Icon(Icons.Outlined.Description, null, tint = ChronicleColors.TextSecondary) },
                            onClick = {
                                showOverflowMenu = false
                                sessionViewModel.prepareExportTxt()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Экспорт JSON", color = ChronicleColors.SoftWhite) },
                            leadingIcon = { Icon(Icons.Outlined.DataObject, null, tint = ChronicleColors.TextSecondary) },
                            onClick = {
                                showOverflowMenu = false
                                sessionViewModel.prepareExportJson()
                            }
                        )
                    }
                }
            }

            // World Panel quick access glass pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ChronicleColors.Obsidian.copy(alpha = 0.42f))
                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(ChronicleShapes.Pill)
                        .background(ChronicleColors.GlassGlowCardBrush)
                        .border(1.dp, ChronicleColors.GlassActiveRimBrush, ChronicleShapes.Pill)
                        .clickable { showWorldDrawer = true }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("open_world_panel_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Public,
                        contentDescription = null,
                        tint = ChronicleColors.DustyRose,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Мир · ${state.worldState?.worldTime ?: "День 1"} · События: ${state.eventsCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChronicleColors.SoftWhite
                    )
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = "Открыть панель мира",
                        tint = ChronicleColors.DustyRose,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            ChronicleDivider()

            // Offline or Missing API Key banners
            if (!state.isOnline) {
                ChronicleSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    containerColor = ChronicleColors.DarkPlum,
                    borderColor = ChronicleColors.RumorEventAccent
                ) {
                    Text(
                        text = strings.offlineError,
                        style = MaterialTheme.typography.bodySmall,
                        color = ChronicleColors.SoftWhite,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (!state.hasApiKey) {
                ChronicleSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    containerColor = ChronicleColors.DarkPlum,
                    borderColor = ChronicleColors.DustyRose
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.noApiKeyError,
                            style = MaterialTheme.typography.bodySmall,
                            color = ChronicleColors.SoftWhite,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = { state.session?.id?.let(onEditSession) }) {
                            Text("Указать ключ", color = ChronicleColors.DustyRose)
                        }
                    }
                }
            }

            // API Error Callout with Retry
            AnimatedVisibility(visible = state.errorMessage != null) {
                ChronicleSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    containerColor = ChronicleColors.DarkPlum,
                    borderColor = ChronicleColors.DangerRose
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ChronicleColors.DangerRose,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { sessionViewModel.retryLastFailed() }) {
                            Text(strings.retry, color = ChronicleColors.SoftWhite)
                        }
                        IconButton(onClick = { sessionViewModel.clearError() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, "Скрыть", tint = ChronicleColors.TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Literary RP Message Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                if (state.messages.isEmpty() && !state.isGenerating) {
                    item {
                        ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth(), withAmbientGlow = true) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(156.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_izenox_knight),
                                    contentDescription = "IZENOX opening scene art",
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
                                                    Color.Transparent,
                                                    ChronicleColors.DarkPlum.copy(alpha = 0.42f),
                                                    ChronicleColors.Obsidian.copy(alpha = 0.92f)
                                                )
                                            )
                                        )
                                )
                            }
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = state.session?.title ?: "Начало хроники",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = ChronicleColors.SoftWhite
                                )
                                if (!state.session?.openingSituation.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = state.session?.openingSituation.orEmpty(),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = ChronicleColors.TextSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = strings.awaitingResponse,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                    color = ChronicleColors.DustyRose
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                ChroniclePrimaryButton(
                                    text = "Начать первую сцену",
                                    onClick = { sessionViewModel.startOpeningScene() },
                                    icon = Icons.Filled.AutoAwesome,
                                    enabled = state.hasApiKey,
                                    modifier = Modifier.testTag("start_opening_scene_button")
                                )
                            }
                        }
                    }
                }

                items(state.messages, key = { it.id }) { message ->
                    val isLastModel = message.role == MessageRole.MODEL &&
                        state.messages.lastOrNull { it.role == MessageRole.MODEL }?.id == message.id
                    val linkedRecord = message.worldChangeRecordId?.let { recordById[it] }

                    NovelMessageCard(
                        message = message,
                        characterName = state.character?.name ?: "Хроника",
                        isLastModel = isLastModel,
                        linkedWorldChange = linkedRecord,
                        onEdit = { editingMessage = message },
                        onDelete = { deletingMessage = message },
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(message.content))
                            sessionViewModel.showFeedback("Скопировано в буфер")
                        },
                        onRegenerate = { sessionViewModel.regenerateLastResponse() },
                        onContinue = { sessionViewModel.continueResponse() },
                        onUndoWorldChange = { recId -> sessionViewModel.undoWorldChange(recId) }
                    )
                }

                if (state.isGenerating) {
                    item(key = "streaming_card") {
                        ChronicleSurfaceCard(
                            modifier = Modifier.fillMaxWidth(),
                            withAmbientGlow = true,
                            borderColor = ChronicleColors.DustyRose.copy(alpha = 0.45f)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.character?.name ?: "Хроника",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ChronicleColors.DustyRose
                                    )
                                    LinearProgressIndicator(
                                        modifier = Modifier.width(64.dp),
                                        color = ChronicleColors.DustyRose,
                                        trackColor = ChronicleColors.DarkPlum
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = state.streamingText.ifBlank { "Плетёт сцену..." },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = ChronicleColors.SoftWhite
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Glass Composer + Length Selector
            ChronicleDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ChronicleColors.ObsidianElevated.copy(alpha = 0.78f),
                                ChronicleColors.Midnight.copy(alpha = 0.90f)
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                val activeLength = state.session?.generationConfig?.responseLength ?: ResponseLength.ADAPTIVE
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    items(ResponseLength.entries) { len ->
                        ChronicleChip(
                            label = len.labelRu,
                            selected = activeLength == len,
                            onClick = { sessionViewModel.setResponseLength(len) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.draftInput,
                        onValueChange = sessionViewModel::onDraftChanged,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("session_message_input"),
                        placeholder = {
                            Text(
                                text = strings.sessionPlaceholderInput,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChronicleColors.TextMuted
                            )
                        },
                        maxLines = 5,
                        shape = ChronicleShapes.Input,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = ChronicleColors.SoftWhite),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ChronicleColors.DarkPlum.copy(alpha = 0.42f),
                            unfocusedContainerColor = ChronicleColors.ObsidianElevated.copy(alpha = 0.72f),
                            focusedBorderColor = ChronicleColors.DustyRose.copy(alpha = 0.75f),
                            unfocusedBorderColor = ChronicleColors.HairlineBorder,
                            cursorColor = ChronicleColors.DustyRose
                        )
                    )

                    if (state.isGenerating) {
                        FilledIconButton(
                            onClick = { sessionViewModel.stopGeneration() },
                            modifier = Modifier.size(50.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = ChronicleColors.DarkPlum,
                                contentColor = ChronicleColors.DangerRose
                            )
                        ) {
                            Icon(Icons.Filled.Stop, "Остановить генерацию")
                        }
                    } else {
                        FilledIconButton(
                            onClick = { sessionViewModel.sendMessage() },
                            enabled = state.draftInput.isNotBlank(),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("session_send_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = ChronicleColors.MutedViolet,
                                contentColor = ChronicleColors.SoftWhite,
                                disabledContainerColor = ChronicleColors.DarkPlum.copy(alpha = 0.4f),
                                disabledContentColor = ChronicleColors.TextMuted
                            )
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, "Отправить")
                        }
                    }
                }
            }
        }

        // Slide-over World Panel Drawer from Right
        AnimatedVisibility(
            visible = showWorldDrawer,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable { showWorldDrawer = false }
            )
        }

        AnimatedVisibility(
            visible = showWorldDrawer,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.9f)
                    .widthIn(max = 460.dp)
                    .navigationBarsPadding(),
                color = ChronicleColors.Obsidian.copy(alpha = 0.94f),
                tonalElevation = 0.dp
            ) {
                WorldPanelContent(
                    viewModel = worldPanelViewModel,
                    strings = strings,
                    onCloseDrawer = { showWorldDrawer = false }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp)
        )
        }
    }

    // Dialogs
    state.compiledContextPreview?.let { compiled ->
        ContextInspectorDialog(
            compiled = compiled,
            strings = strings,
            onDismiss = { sessionViewModel.closeContextInspector() }
        )
    }

    if (showSnapshotsDialog) {
        SnapshotsDialog(
            snapshots = state.snapshots,
            currentBranchName = state.session?.branchName ?: "Основная ветка",
            strings = strings,
            onCreateSnapshot = { name, desc -> sessionViewModel.createSnapshot(name, desc) },
            onBranchFromSnapshot = { snapId ->
                sessionViewModel.branchFromSnapshot(snapId)
                showSnapshotsDialog = false
            },
            onDeleteSnapshot = sessionViewModel::deleteSnapshot,
            onDismiss = { showSnapshotsDialog = false }
        )
    }

    editingMessage?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.content) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            containerColor = ChronicleColors.ObsidianElevated,
            titleContentColor = ChronicleColors.SoftWhite,
            title = { Text("Редактировать сообщение") },
            text = {
                ChronicleTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = "",
                    minLines = 5,
                    maxLines = 12
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    sessionViewModel.editMessage(target, text)
                    editingMessage = null
                }) {
                    Text(strings.save, color = ChronicleColors.DustyRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text(strings.cancel, color = ChronicleColors.SoftWhite)
                }
            }
        )
    }

    deletingMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingMessage = null },
            containerColor = ChronicleColors.ObsidianElevated,
            titleContentColor = ChronicleColors.SoftWhite,
            textContentColor = ChronicleColors.TextSecondary,
            title = { Text("Удалить сообщение?") },
            text = { Text("Сообщение будет удалено из текущей ветки. Если с ним связано обновление World Engine, оно также будет отменено.") },
            confirmButton = {
                TextButton(onClick = {
                    sessionViewModel.deleteMessage(target)
                    deletingMessage = null
                }) {
                    Text(strings.deleteAction, color = ChronicleColors.DangerRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingMessage = null }) {
                    Text(strings.cancel, color = ChronicleColors.SoftWhite)
                }
            }
        )
    }
}

@Composable
private fun NovelMessageCard(
    message: Message,
    characterName: String,
    isLastModel: Boolean,
    linkedWorldChange: WorldChangeRecord?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit,
    onUndoWorldChange: (String) -> Unit
) {
    val isUser = message.role == MessageRole.USER
    val cardColor = if (isUser) ChronicleColors.DarkPlum.copy(alpha = 0.55f) else ChronicleColors.Obsidian
    val borderColor = if (isUser) ChronicleColors.MutedViolet.copy(alpha = 0.45f) else ChronicleColors.HairlineBorder

    ChronicleSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isUser) Modifier.padding(start = 24.dp) else Modifier.padding(end = 6.dp)),
        containerColor = cardColor,
        borderColor = borderColor
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isUser) "Вы" else characterName,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isUser) ChronicleColors.TextSecondary else ChronicleColors.DustyRose
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onCopy, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Outlined.ContentCopy, "Копировать", tint = ChronicleColors.TextMuted, modifier = Modifier.size(15.dp))
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Outlined.Edit, "Редактировать", tint = ChronicleColors.TextMuted, modifier = Modifier.size(15.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Outlined.DeleteOutline, "Удалить", tint = ChronicleColors.TextMuted, modifier = Modifier.size(15.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyLarge,
                color = ChronicleColors.SoftWhite
            )

            if (linkedWorldChange != null) {
                Spacer(modifier = Modifier.height(10.dp))
                ChronicleDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (linkedWorldChange.isReverted) {
                            "World Engine: изменения отменены"
                        } else {
                            "World Engine: ${linkedWorldChange.description}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (linkedWorldChange.isReverted) ChronicleColors.TextMuted else ChronicleColors.DustyRose,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!linkedWorldChange.isReverted) {
                        TextButton(onClick = { onUndoWorldChange(linkedWorldChange.id) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = null,
                                tint = ChronicleColors.DustyRose,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Отменить", color = ChronicleColors.DustyRose)
                        }
                    }
                }
            }

            if (isLastModel) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onRegenerate) {
                        Icon(Icons.Outlined.Refresh, null, tint = ChronicleColors.DustyRose, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Повторить", color = ChronicleColors.DustyRose)
                    }
                    TextButton(onClick = onContinue) {
                        Icon(Icons.Outlined.FastForward, null, tint = ChronicleColors.SoftWhite, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Продолжить", color = ChronicleColors.SoftWhite)
                    }
                }
            }
        }
    }
}
