package com.example.feature.creation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.i18n.ChronicleStrings
import com.example.core.model.ResponseLength
import com.example.design.*
import com.example.feature.character.CharacterBuilderSection
import kotlin.math.roundToInt

@Composable
fun CreationScreen(
    viewModel: CreationViewModel,
    strings: ChronicleStrings,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSessionSaved: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    ChronicleLiquidBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад",
                            tint = ChronicleColors.SoftWhite
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.isEditMode) strings.editSessionTitle else strings.creationTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = ChronicleColors.SoftWhite
                    )
                    Text(
                        text = "Изолированная конфигурация мира, персонажа и API",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChronicleColors.TextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3-step selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChronicleChip(
                    label = "1. ${strings.stepStory}",
                    selected = state.currentStep == CreationStep.STORY,
                    onClick = { viewModel.setStep(CreationStep.STORY) },
                    modifier = Modifier.weight(1f).testTag("step_story")
                )
                ChronicleChip(
                    label = "2. ${strings.stepCharacter}",
                    selected = state.currentStep == CreationStep.CHARACTER,
                    onClick = { viewModel.setStep(CreationStep.CHARACTER) },
                    modifier = Modifier.weight(1f).testTag("step_character")
                )
                ChronicleChip(
                    label = "3. ${strings.stepApi}",
                    selected = state.currentStep == CreationStep.API_CONFIG,
                    onClick = { viewModel.setStep(CreationStep.API_CONFIG) },
                    modifier = Modifier.weight(1f).testTag("step_api")
                )
            }

            AnimatedVisibility(visible = state.validationError != null) {
                ChronicleSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    containerColor = ChronicleColors.DarkPlum,
                    borderColor = ChronicleColors.DangerRose
                ) {
                    Text(
                        text = state.validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ChronicleColors.DangerRose,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Scrollable form body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
            ) {
                when (state.currentStep) {
                    CreationStep.STORY -> StoryStepContent(state, strings, viewModel)
                    CreationStep.CHARACTER -> CharacterBuilderSection(
                        state = state,
                        strings = strings,
                        onSelectTab = viewModel::setCharacterTab,
                        onUpdateField = viewModel::updateCharField,
                        onAddStat = viewModel::addCustomStat,
                        onUpdateStatValue = viewModel::updateCustomStatValue,
                        onRemoveStat = viewModel::removeCustomStat
                    )
                    CreationStep.API_CONFIG -> ApiStepContent(state, strings, viewModel)
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Bottom action bar
            ChronicleDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.currentStep != CreationStep.STORY) {
                    ChronicleSecondaryButton(
                        text = "Назад",
                        onClick = {
                            val prev = when (state.currentStep) {
                                CreationStep.CHARACTER -> CreationStep.STORY
                                CreationStep.API_CONFIG -> CreationStep.CHARACTER
                                CreationStep.STORY -> CreationStep.STORY
                            }
                            viewModel.setStep(prev)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (state.currentStep != CreationStep.API_CONFIG) {
                    ChronicleSecondaryButton(
                        text = "Далее",
                        onClick = {
                            val next = when (state.currentStep) {
                                CreationStep.STORY -> CreationStep.CHARACTER
                                CreationStep.CHARACTER -> CreationStep.API_CONFIG
                                CreationStep.API_CONFIG -> CreationStep.API_CONFIG
                            }
                            viewModel.setStep(next)
                        },
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        modifier = Modifier.weight(1f)
                    )
                }
                ChroniclePrimaryButton(
                    text = if (state.isSaving) "Сохранение..." else if (state.isEditMode) strings.save else "Создать",
                    enabled = !state.isSaving,
                    onClick = { viewModel.saveSession(onSessionSaved) },
                    icon = Icons.Filled.Check,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("save_session_button")
                )
            }
        }
    }
}

@Composable
private fun StoryStepContent(
    state: CreationUiState,
    strings: ChronicleStrings,
    viewModel: CreationViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!state.isEditMode) {
            ChronicleSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                withAmbientGlow = true
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_izenox_archive),
                        contentDescription = "IZENOX story artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.75f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        ChronicleColors.DarkPlum.copy(alpha = 0.45f),
                                        ChronicleColors.Obsidian.copy(alpha = 0.90f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Новый мир и завязка",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChronicleColors.SoftWhite
                        )
                        Text(
                            text = "Каждый сюжет изолирован и хранит собственную память",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChronicleColors.DustyRose
                        )
                    }
                }
            }
        }
        ChronicleTextField(
            value = state.title,
            onValueChange = viewModel::updateTitle,
            label = "${strings.storyTitleLabel} *",
            placeholder = "Например: Пепел Осенней Башни",
            singleLine = true,
            modifier = Modifier.testTag("story_title_input")
        )
        ChronicleTextField(
            value = state.worldName,
            onValueChange = viewModel::updateWorldName,
            label = strings.worldNameLabel,
            placeholder = "Например: Аркадия / Нео-Токио 2140",
            singleLine = true
        )
        ChronicleTextField(
            value = state.worldSummary,
            onValueChange = viewModel::updateWorldSummary,
            label = strings.worldDescLabel,
            placeholder = "Законы мира, магия или технологии, атмосфера, ключевые фракции...",
            minLines = 4
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChronicleTextField(
                value = state.startingLocation,
                onValueChange = viewModel::updateStartingLocation,
                label = "Стартовая локация",
                placeholder = "Таверна / Библиотека",
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            ChronicleTextField(
                value = state.initialWorldTime,
                onValueChange = viewModel::updateInitialWorldTime,
                label = "Время мира",
                placeholder = "День 1, Закат",
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        ChronicleTextField(
            value = state.openingSituation,
            onValueChange = viewModel::updateOpeningSituation,
            label = strings.situationLabel,
            placeholder = "С чего начинается первая сцена, где находятся герои и какова завязка...",
            minLines = 4
        )
    }
}

@Composable
private fun ApiStepContent(
    state: CreationUiState,
    strings: ChronicleStrings,
    viewModel: CreationViewModel
) {
    var keyVisible by remember { mutableStateOf(false) }
    val models = remember(state.providerId) { viewModel.availableModelsForCurrentProvider() }
    val selectedModel = remember(state.providerId, state.modelId) { viewModel.currentModelDescriptor() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Provider Card
        ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = strings.providerLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = ChronicleColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    viewModel.providers.forEach { provider ->
                        ChronicleChip(
                            label = provider.displayName,
                            selected = state.providerId == provider.id,
                            onClick = { viewModel.selectProvider(provider.id) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Настройки и API-ключ применяются строго к этой истории и не влияют на другие сессии.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChronicleColors.TextMuted
                )
            }
        }

        // Per-Session Encrypted API Key
        ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = null,
                        tint = ChronicleColors.DustyRose,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.apiKeyLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = ChronicleColors.SoftWhite
                    )
                }

                if (state.existingMaskedKey != null && !state.replaceExistingKey) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            ChronicleBadge(text = strings.apiKeySavedBadge)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = state.existingMaskedKey,
                                style = MaterialTheme.typography.labelMedium,
                                color = ChronicleColors.SoftWhite
                            )
                        }
                        Row {
                            TextButton(onClick = { viewModel.setReplaceExistingKey(true) }) {
                                Text("Заменить", color = ChronicleColors.DustyRose)
                            }
                            TextButton(onClick = viewModel::clearSavedApiKey) {
                                Text("Удалить", color = ChronicleColors.DangerRose)
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                    ChronicleTextField(
                        value = state.newApiKeyInput,
                        onValueChange = viewModel::updateApiKeyInput,
                        label = "",
                        placeholder = strings.apiKeyPlaceholder,
                        singleLine = true,
                        visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(
                                    imageVector = if (keyVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Показать или скрыть ключ",
                                    tint = ChronicleColors.TextSecondary
                                )
                            }
                        },
                        modifier = Modifier.testTag("api_key_input")
                    )
                }
            }
        }

        // Model selection & real capabilities
        ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = strings.modelLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = ChronicleColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    models.forEach { model ->
                        val isSelected = model.id == state.modelId
                        ChronicleSurfaceCard(
                            onClick = { viewModel.selectModel(model.id) },
                            containerColor = if (isSelected) ChronicleColors.DarkPlum else ChronicleColors.ObsidianElevated,
                            borderColor = if (isSelected) ChronicleColors.DustyRose else ChronicleColors.HairlineBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = model.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ChronicleColors.SoftWhite
                                    )
                                    ChronicleBadge(
                                        text = "${model.contextWindowTokens / 1000}K ctx"
                                    )
                                }
                                if (model.description.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = model.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChronicleColors.TextSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Max output: ${model.maxOutputTokens} • Stream: ${if (model.supportsStreaming) "Да" else "Нет"} • JSON: ${if (model.supportsStructuredJson) "Да" else "Нет"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChronicleColors.DustyRose
                                )
                            }
                        }
                    }
                }
            }
        }

        // Generation & Context Parameters
        ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Параметры генерации и контекста",
                    style = MaterialTheme.typography.titleMedium,
                    color = ChronicleColors.SoftWhite
                )

                Text(
                    text = "Длина литературного ответа",
                    style = MaterialTheme.typography.labelMedium,
                    color = ChronicleColors.TextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResponseLength.entries.forEach { len ->
                        ChronicleChip(
                            label = len.labelRu,
                            selected = state.responseLength == len,
                            onClick = { viewModel.updateResponseLength(len) }
                        )
                    }
                }

                // Temperature
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Temperature", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                    Text(
                        text = String.format("%.2f", state.temperature),
                        style = MaterialTheme.typography.labelMedium,
                        color = ChronicleColors.DustyRose
                    )
                }
                Slider(
                    value = state.temperature,
                    onValueChange = viewModel::updateTemperature,
                    valueRange = selectedModel.minTemperature..selectedModel.maxTemperature,
                    colors = SliderDefaults.colors(
                        thumbColor = ChronicleColors.DustyRose,
                        activeTrackColor = ChronicleColors.MutedViolet
                    )
                )

                // Top P
                if (selectedModel.supportsTopP) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Top P", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                        Text(
                            text = String.format("%.2f", state.topP),
                            style = MaterialTheme.typography.labelMedium,
                            color = ChronicleColors.DustyRose
                        )
                    }
                    Slider(
                        value = state.topP,
                        onValueChange = viewModel::updateTopP,
                        valueRange = 0.1f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = ChronicleColors.DustyRose,
                            activeTrackColor = ChronicleColors.MutedViolet
                        )
                    )
                }

                // Max Output Tokens
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Max Output Tokens", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                    Text(
                        text = "${state.maxOutputTokens}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChronicleColors.DustyRose
                    )
                }
                Slider(
                    value = state.maxOutputTokens.toFloat(),
                    onValueChange = { viewModel.updateMaxOutputTokens(it.roundToInt()) },
                    valueRange = 512f..minOf(16384, selectedModel.maxOutputTokens).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = ChronicleColors.DustyRose,
                        activeTrackColor = ChronicleColors.MutedViolet
                    )
                )

                // Context Budget
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Лимит контекста (Context Engine)", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                    Text(
                        text = "${state.contextTokenLimit} tok",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChronicleColors.DustyRose
                    )
                }
                Slider(
                    value = state.contextTokenLimit.toFloat(),
                    onValueChange = { viewModel.updateContextTokenLimit(it.roundToInt()) },
                    valueRange = 4096f..minOf(262144, selectedModel.contextWindowTokens).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = ChronicleColors.DustyRose,
                        activeTrackColor = ChronicleColors.MutedViolet
                    )
                )

                // Switches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Потоковая генерация (Streaming)", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                        Text("Отображать текст по мере поступления", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextMuted)
                    }
                    Switch(
                        checked = state.streamingEnabled && selectedModel.supportsStreaming,
                        onCheckedChange = viewModel::updateStreamingEnabled,
                        enabled = selectedModel.supportsStreaming
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("World Engine JSON Schema", style = MaterialTheme.typography.bodyMedium, color = ChronicleColors.SoftWhite)
                        Text("Автообновление мира в том же запросе", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextMuted)
                    }
                    Switch(
                        checked = state.useStructuredJson && selectedModel.supportsStructuredJson,
                        onCheckedChange = viewModel::updateUseStructuredJson,
                        enabled = selectedModel.supportsStructuredJson
                    )
                }
            }
        }
    }
}
