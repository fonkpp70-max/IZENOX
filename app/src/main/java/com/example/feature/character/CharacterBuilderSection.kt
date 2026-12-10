package com.example.feature.character

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.i18n.ChronicleStrings
import com.example.core.model.CustomStat
import com.example.design.*
import com.example.feature.creation.CharacterBuilderTab
import com.example.feature.creation.CreationUiState
import kotlin.math.roundToInt

@Composable
fun CharacterBuilderSection(
    state: CreationUiState,
    strings: ChronicleStrings,
    onSelectTab: (CharacterBuilderTab) -> Unit,
    onUpdateField: ((CreationUiState) -> CreationUiState) -> Unit,
    onAddStat: (name: String, value: Int, min: Int, max: Int) -> Unit,
    onUpdateStatValue: (statId: String, value: Int) -> Unit,
    onRemoveStat: (statId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddStatDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onUpdateField { it.copy(charAvatarUri = uri.toString()) }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Sub-tabs for Identity / Personality / Relationships / Abilities / Instructions
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(CharacterBuilderTab.entries) { tab ->
                val label = when (tab) {
                    CharacterBuilderTab.IDENTITY -> strings.charTabIdentity
                    CharacterBuilderTab.PERSONALITY -> strings.charTabPersonality
                    CharacterBuilderTab.RELATIONSHIPS -> strings.charTabRelationships
                    CharacterBuilderTab.ABILITIES -> strings.charTabAbilities
                    CharacterBuilderTab.INSTRUCTIONS -> strings.charTabInstructions
                }
                ChronicleChip(
                    label = label,
                    selected = state.characterTab == tab,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.testTag("char_tab_${tab.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (state.characterTab) {
            CharacterBuilderTab.IDENTITY -> {
                ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CharacterAvatar(
                            avatarUri = state.charAvatarUri,
                            characterName = state.charName.ifBlank { "?" },
                            size = 68.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Портрет персонажа",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChronicleColors.SoftWhite
                            )
                            Text(
                                text = "Выберите изображение из галереи без разрешений на память",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChronicleColors.TextMuted
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChronicleSecondaryButton(
                                    text = if (state.charAvatarUri == null) "Выбрать" else "Изменить",
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    icon = Icons.Outlined.AddPhotoAlternate
                                )
                                if (state.charAvatarUri != null) {
                                    TextButton(onClick = { onUpdateField { it.copy(charAvatarUri = null) } }) {
                                        Text("Сброс", color = ChronicleColors.DangerRose)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                ChronicleTextField(
                    value = state.charName,
                    onValueChange = { v -> onUpdateField { it.copy(charName = v, validationError = null) } },
                    label = "Имя персонажа *",
                    placeholder = "Например: Рем / Элиан",
                    singleLine = true,
                    modifier = Modifier.testTag("char_name_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charAge,
                    onValueChange = { v -> onUpdateField { it.copy(charAge = v) } },
                    label = "Возраст",
                    placeholder = "Например: 24 / бессмертный",
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charAppearance,
                    onValueChange = { v -> onUpdateField { it.copy(charAppearance = v) } },
                    label = "Внешность",
                    placeholder = "Черты лица, взгляд, одежда, осанка, детали...",
                    minLines = 3
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charOrigin,
                    onValueChange = { v -> onUpdateField { it.copy(charOrigin = v) } },
                    label = "Происхождение",
                    placeholder = "Родина, сословие, род или прошлое",
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charBiography,
                    onValueChange = { v -> onUpdateField { it.copy(charBiography = v) } },
                    label = "Биография",
                    placeholder = "Ключевые события жизни до начала хроники",
                    minLines = 4
                )
            }

            CharacterBuilderTab.PERSONALITY -> {
                ChronicleTextField(
                    value = state.charTraits,
                    onValueChange = { v -> onUpdateField { it.copy(charTraits = v) } },
                    label = "Характер и ключевые черты",
                    placeholder = "Сдержанная, преданная, ироничная...",
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charTemperament,
                    onValueChange = { v -> onUpdateField { it.copy(charTemperament = v) } },
                    label = "Темперамент",
                    placeholder = "Спокойный, импульсивный, расчётливый...",
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charPsychology,
                    onValueChange = { v -> onUpdateField { it.copy(charPsychology = v) } },
                    label = "Психология, страхи и мотивация",
                    placeholder = "Внутренние конфликты, глубинные стремления...",
                    minLines = 3
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charBehavior,
                    onValueChange = { v -> onUpdateField { it.copy(charBehavior = v) } },
                    label = "Привычки и поведение",
                    placeholder = "Как ведёт себя в диалоге, опасности, тишине...",
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charEmotionalTraits,
                    onValueChange = { v -> onUpdateField { it.copy(charEmotionalTraits = v) } },
                    label = "Эмоциональные особенности",
                    placeholder = "Как проявляет тревогу, тепло, гнев...",
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charSpeechStyle,
                    onValueChange = { v -> onUpdateField { it.copy(charSpeechStyle = v) } },
                    label = "Манера общения",
                    placeholder = "Формальная речь, метафоры, лаконичность...",
                    minLines = 2
                )
            }

            CharacterBuilderTab.RELATIONSHIPS -> {
                ChronicleTextField(
                    value = state.charAttitudeToUser,
                    onValueChange = { v -> onUpdateField { it.copy(charAttitudeToUser = v) } },
                    label = "Отношение к пользователю",
                    placeholder = "Настороженное уважение, старое знакомство...",
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charTrustSummary,
                    onValueChange = { v -> onUpdateField { it.copy(charTrustSummary = v) } },
                    label = "Доверие",
                    placeholder = "С чего начинается доверие и что его разрушает",
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charAffectionSummary,
                    onValueChange = { v -> onUpdateField { it.copy(charAffectionSummary = v) } },
                    label = "Привязанность",
                    placeholder = "Эмоциональная дистанция или близость",
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charConflicts,
                    onValueChange = { v -> onUpdateField { it.copy(charConflicts = v) } },
                    label = "Конфликты и противоречия",
                    placeholder = "Неразрешённые споры, тайные обиды...",
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charNpcRelationsSummary,
                    onValueChange = { v -> onUpdateField { it.copy(charNpcRelationsSummary = v) } },
                    label = "Отношения с другими NPC",
                    placeholder = "Союзники, наставники, соперники...",
                    minLines = 3
                )
            }

            CharacterBuilderTab.ABILITIES -> {
                ChronicleTextField(
                    value = state.charAbilities,
                    onValueChange = { v -> onUpdateField { it.copy(charAbilities = v) } },
                    label = "Способности",
                    placeholder = "Магия, особые таланты, дары...",
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charSkills,
                    onValueChange = { v -> onUpdateField { it.copy(charSkills = v) } },
                    label = "Навыки",
                    placeholder = "Фехтование, дипломатия, алхимия, скрытность...",
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charStrengths,
                    onValueChange = { v -> onUpdateField { it.copy(charStrengths = v) } },
                    label = "Сила и уязвимости",
                    placeholder = "Сильные стороны и цена применения сил",
                    minLines = 2
                )

                Spacer(modifier = Modifier.height(18.dp))
                ChronicleDivider()
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.customStatsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = ChronicleColors.SoftWhite
                        )
                        Text(
                            text = "Без ограничений по количеству (например: Trust, Sanity, Mana)",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChronicleColors.TextMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    ChronicleSecondaryButton(
                        text = "Добавить",
                        onClick = { showAddStatDialog = true },
                        icon = Icons.Filled.Add,
                        modifier = Modifier.testTag("add_custom_stat_button")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (state.customStats.isEmpty()) {
                    ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Пользовательские характеристики пока не добавлены.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChronicleColors.TextMuted,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.customStats.forEach { stat ->
                            CustomStatEditorCard(
                                stat = stat,
                                onValueChange = { newVal -> onUpdateStatValue(stat.id, newVal) },
                                onDelete = { onRemoveStat(stat.id) }
                            )
                        }
                    }
                }
            }

            CharacterBuilderTab.INSTRUCTIONS -> {
                ChronicleTextField(
                    value = state.charExtraInstructions,
                    onValueChange = { v -> onUpdateField { it.copy(charExtraInstructions = v) } },
                    label = "Дополнительные инструкции",
                    placeholder = "Стиль прозы, темп развития отношений, атмосфера...",
                    minLines = 3
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charBehaviorRules,
                    onValueChange = { v -> onUpdateField { it.copy(charBehaviorRules = v) } },
                    label = "Правила поведения",
                    placeholder = "Как персонаж реагирует на угрозу, ложь, заботу...",
                    minLines = 3
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleTextField(
                    value = state.charRestrictions,
                    onValueChange = { v -> onUpdateField { it.copy(charRestrictions = v) } },
                    label = "Ограничения персонажа",
                    placeholder = "Чего персонаж никогда не сделает без веской причины",
                    minLines = 3
                )
            }
        }
    }

    if (showAddStatDialog) {
        AddCustomStatDialog(
            onDismiss = { showAddStatDialog = false },
            onConfirm = { name, value, min, max ->
                onAddStat(name, value, min, max)
                showAddStatDialog = false
            }
        )
    }
}

@Composable
private fun CustomStatEditorCard(
    stat: CustomStat,
    onValueChange: (Int) -> Unit,
    onDelete: () -> Unit
) {
    ChronicleSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = ChronicleColors.ObsidianElevated
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = ChronicleColors.SoftWhite
                    )
                    Text(
                        text = "Диапазон: ${stat.min} .. ${stat.max}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChronicleColors.TextMuted
                    )
                }
                Text(
                    text = "${stat.value}",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoCodeFont),
                    color = ChronicleColors.DustyRose
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Удалить характеристику",
                        tint = ChronicleColors.DangerRose
                    )
                }
            }
            Slider(
                value = stat.value.toFloat(),
                onValueChange = { onValueChange(it.roundToInt()) },
                valueRange = stat.min.toFloat()..stat.max.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = ChronicleColors.DustyRose,
                    activeTrackColor = ChronicleColors.MutedViolet,
                    inactiveTrackColor = ChronicleColors.DarkPlum
                )
            )
        }
    }
}

@Composable
private fun AddCustomStatDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, value: Int, min: Int, max: Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var valueText by remember { mutableStateOf("35") }
    var minText by remember { mutableStateOf("0") }
    var maxText by remember { mutableStateOf("100") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChronicleColors.ObsidianElevated,
        titleContentColor = ChronicleColors.SoftWhite,
        title = { Text("Новая характеристика") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChronicleTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Название",
                    placeholder = "Например: Trust / Mana / Stress",
                    singleLine = true,
                    modifier = Modifier.testTag("stat_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChronicleTextField(
                        value = valueText,
                        onValueChange = { valueText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                        label = "Значение",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    ChronicleTextField(
                        value = minText,
                        onValueChange = { minText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                        label = "Min",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    ChronicleTextField(
                        value = maxText,
                        onValueChange = { maxText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                        label = "Max",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val v = valueText.toIntOrNull() ?: 0
                    val mn = minText.toIntOrNull() ?: 0
                    val mx = maxText.toIntOrNull() ?: 100
                    onConfirm(name, v, mn, mx)
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_add_stat")
            ) {
                Text("Добавить", color = ChronicleColors.DustyRose)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = ChronicleColors.SoftWhite)
            }
        }
    )
}
