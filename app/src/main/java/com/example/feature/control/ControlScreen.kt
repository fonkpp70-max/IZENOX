package com.example.feature.control

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.ChronicleStrings
import com.example.core.model.AppLanguage
import com.example.core.model.ResponseLength
import com.example.design.*
import kotlin.math.roundToInt

@Composable
fun ControlScreen(
    viewModel: ControlViewModel,
    strings: ChronicleStrings,
    onOpenWorldMemory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    var apiKeyDraft by remember(state.selectedSessionId) { mutableStateOf("") }
    var keyVisible by remember { mutableStateOf(false) }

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
            viewModel.notifySaved(ok)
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

    LaunchedEffect(state.pendingExport) {
        val pending = state.pendingExport ?: return@LaunchedEffect
        exportLauncher.launch(pending.first)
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
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = strings.controlTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = ChronicleColors.SoftWhite
                )
                Text(
                    text = "Глобальные и по-сессионные настройки IZENOX",
                    style = MaterialTheme.typography.labelMedium,
                    color = ChronicleColors.TextMuted
                )
            }

            // 1. Per-session AI, Key, Model, Generation, Context, Memory, Export & Backup
            ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth(), withAmbientGlow = true) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Параметры выбранной сессии",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChronicleColors.SoftWhite
                    )

                    if (state.sessions.isEmpty()) {
                        Text(
                            text = "Создайте хотя бы одну историю, чтобы настроить её индивидуальный API-ключ, модель, контекст и бэкапы.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChronicleColors.TextMuted
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.sessions, key = { it.session.id }) { item ->
                                ChronicleChip(
                                    label = item.session.title,
                                    selected = item.session.id == state.selectedSessionId,
                                    onClick = { viewModel.selectSession(item.session.id) }
                                )
                            }
                        }

                        val session = state.selectedSession
                        if (session != null) {
                            ChronicleDivider()

                            // AI Provider & Model
                            Text(
                                text = "Провайдер: Google Gemini API",
                                style = MaterialTheme.typography.labelMedium,
                                color = ChronicleColors.DustyRose
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.availableModels, key = { it.id }) { model ->
                                    ChronicleChip(
                                        label = model.displayName,
                                        selected = session.generationConfig.modelId == model.id,
                                        onClick = { viewModel.updateSessionModel(session, model.id) }
                                    )
                                }
                            }

                            // Per-session API Key
                            Text(
                                text = "API-ключ сессии (Android Keystore AES)",
                                style = MaterialTheme.typography.labelMedium,
                                color = ChronicleColors.TextSecondary
                            )
                            if (state.selectedSessionMaskedKey != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.selectedSessionMaskedKey.orEmpty(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChronicleColors.SoftWhite
                                    )
                                    TextButton(onClick = { viewModel.clearSessionApiKey(session.id) }) {
                                        Text("Удалить ключ", color = ChronicleColors.DangerRose)
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChronicleTextField(
                                    value = apiKeyDraft,
                                    onValueChange = { apiKeyDraft = it },
                                    label = "",
                                    placeholder = "Новый Gemini API-ключ",
                                    singleLine = true,
                                    visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { keyVisible = !keyVisible }) {
                                            Icon(
                                                imageVector = if (keyVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = "Показать ключ",
                                                tint = ChronicleColors.TextSecondary
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                ChronicleSecondaryButton(
                                    text = "Сохранить",
                                    enabled = apiKeyDraft.isNotBlank(),
                                    onClick = {
                                        viewModel.updateSessionApiKey(session.id, apiKeyDraft)
                                        apiKeyDraft = ""
                                    }
                                )
                            }

                            // Generation & Context quick sliders
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Temperature", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.SoftWhite)
                                Text(String.format("%.2f", session.generationConfig.temperature), style = MaterialTheme.typography.labelSmall, color = ChronicleColors.DustyRose)
                            }
                            Slider(
                                value = session.generationConfig.temperature,
                                onValueChange = { viewModel.updateSessionGeneration(session, temperature = it) },
                                valueRange = 0f..2f
                            )

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Лимит контекста", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.SoftWhite)
                                Text("${session.generationConfig.contextTokenLimit} tok", style = MaterialTheme.typography.labelSmall, color = ChronicleColors.DustyRose)
                            }
                            Slider(
                                value = session.generationConfig.contextTokenLimit.toFloat(),
                                onValueChange = { viewModel.updateSessionGeneration(session, contextLimit = it.roundToInt()) },
                                valueRange = 4096f..262144f
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Потоковая генерация", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.SoftWhite)
                                Switch(
                                    checked = session.generationConfig.streamingEnabled,
                                    onCheckedChange = { viewModel.updateSessionGeneration(session, streaming = it) }
                                )
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ResponseLength.entries) { len ->
                                    ChronicleChip(
                                        label = len.labelRu,
                                        selected = session.generationConfig.responseLength == len,
                                        onClick = { viewModel.updateSessionGeneration(session, length = len) }
                                    )
                                }
                            }

                            ChronicleDivider()

                            // Memory shortcut
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Память истории", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                                    Text("${state.selectedSessionMemoryCount} сохранённых фактов", style = MaterialTheme.typography.labelSmall, color = ChronicleColors.DustyRose)
                                }
                                ChronicleSecondaryButton(
                                    text = "Открыть мир",
                                    onClick = { onOpenWorldMemory(session.id) },
                                    icon = Icons.Outlined.Memory
                                )
                            }

                            ChronicleDivider()

                            // Export & Backup
                            Text("Экспорт и резервные копии", style = MaterialTheme.typography.labelMedium, color = ChronicleColors.TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                ChronicleSecondaryButton(
                                    text = "TXT",
                                    onClick = { viewModel.exportTxt(session.id, session.title) },
                                    icon = Icons.Outlined.Description,
                                    modifier = Modifier.weight(1f)
                                )
                                ChronicleSecondaryButton(
                                    text = "JSON",
                                    onClick = { viewModel.exportJson(session.id, session.title) },
                                    icon = Icons.Outlined.DataObject,
                                    modifier = Modifier.weight(1f)
                                )
                                ChronicleSecondaryButton(
                                    text = "Бэкап",
                                    onClick = { viewModel.createLocalBackup(session.id) },
                                    icon = Icons.Outlined.Backup,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (state.selectedSessionBackups.isNotEmpty()) {
                                Text(
                                    text = "Локальные бэкапы (CHRONICLE/sessions/${session.id}/backups/):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChronicleColors.TextMuted
                                )
                                state.selectedSessionBackups.take(4).forEach { file ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(file.name, style = MaterialTheme.typography.labelSmall, color = ChronicleColors.TextSecondary)
                                        TextButton(onClick = { viewModel.restoreFromBackupFile(file) }) {
                                            Text("Восстановить", color = ChronicleColors.DustyRose)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Autosave & Defaults
            ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Автосохранение и значения по умолчанию", style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Автосохранение черновиков", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                            Text("Защита от потери незавершённого текста", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextMuted)
                        }
                        Switch(
                            checked = state.prefs.autosaveEnabled,
                            onCheckedChange = viewModel::setAutosaveEnabled
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Интервал автосохранения", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.SoftWhite)
                        Text("${state.prefs.autosaveIntervalSeconds} сек", style = MaterialTheme.typography.labelSmall, color = ChronicleColors.DustyRose)
                    }
                    Slider(
                        value = state.prefs.autosaveIntervalSeconds.toFloat(),
                        onValueChange = { viewModel.setAutosaveInterval(it.roundToInt()) },
                        valueRange = 2f..30f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Импортировать сессию из JSON", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                        ChronicleSecondaryButton(
                            text = "Импорт",
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                            icon = Icons.Outlined.FileUpload
                        )
                    }
                }
            }

            // 3. Interface & Language
            ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Интерфейс и язык", style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            ChronicleChip(
                                label = lang.displayName,
                                selected = state.prefs.language == lang,
                                onClick = { viewModel.setLanguage(lang) },
                                modifier = Modifier.testTag("lang_${lang.code}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Атмосферная заставка при запуске", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                        Switch(
                            checked = state.prefs.showSplashScreen,
                            onCheckedChange = viewModel::setShowSplash
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Компактные карточки в Архиве", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                        Switch(
                            checked = state.prefs.compactArchiveCards,
                            onCheckedChange = viewModel::setCompactCards
                        )
                    }
                }
            }

            // 4. About
            ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("О приложении IZENOX", style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite)
                    Text(
                        text = "IZENOX • AI Roleplay Engine • Версия 1.0",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChronicleColors.DustyRose
                    )
                    Text(
                        text = "Все истории, персонажи, хронология, память и снимки хранятся локально в базе SQLite/Room с WAL-защитой. Ваши API-ключи шифруются через Android Keystore (AES-256-GCM) отдельно для каждой сессии и никогда не попадают в текстовые экспорты.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChronicleColors.TextSecondary
                    )
                    ChronicleDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ChronicleShapes.CardSmall)
                            .clickable {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/cocosblack"))
                                    context.startActivity(intent)
                                }
                            }
                            .padding(vertical = 6.dp)
                            .testTag("creator_telegram_link"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Создатель",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChronicleColors.TextMuted
                            )
                            Text(
                                text = "Telegram: @cocosblack",
                                style = MaterialTheme.typography.titleSmall,
                                color = ChronicleColors.SoftWhite
                            )
                        }
                        ChronicleBadge(text = "@cocosblack")
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}
