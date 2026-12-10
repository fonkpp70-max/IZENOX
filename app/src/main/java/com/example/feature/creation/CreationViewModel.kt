package com.example.feature.creation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AIModelDescriptor
import com.example.ai.AIProvider
import com.example.ai.AIProviderRegistry
import com.example.core.common.AppContainer
import com.example.core.model.*
import com.example.core.prefs.AppPreferences
import com.example.core.security.ApiKeyVault
import com.example.database.ChronicleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class CreationStep {
    STORY,
    CHARACTER,
    API_CONFIG
}

enum class CharacterBuilderTab {
    IDENTITY,
    PERSONALITY,
    RELATIONSHIPS,
    ABILITIES,
    INSTRUCTIONS
}

data class CreationUiState(
    val editingSessionId: String? = null,
    val isEditMode: Boolean = false,
    val currentStep: CreationStep = CreationStep.STORY,
    val characterTab: CharacterBuilderTab = CharacterBuilderTab.IDENTITY,
    // Story & World
    val title: String = "",
    val worldName: String = "",
    val worldSummary: String = "",
    val startingLocation: String = "",
    val openingSituation: String = "",
    val initialWorldTime: String = "День 1",
    // Character
    val characterId: String = UUID.randomUUID().toString(),
    val charName: String = "",
    val charAge: String = "",
    val charAppearance: String = "",
    val charOrigin: String = "",
    val charBiography: String = "",
    val charAvatarUri: String? = null,
    val charTraits: String = "",
    val charTemperament: String = "",
    val charPsychology: String = "",
    val charBehavior: String = "",
    val charEmotionalTraits: String = "",
    val charSpeechStyle: String = "",
    val charAttitudeToUser: String = "",
    val charTrustSummary: String = "",
    val charAffectionSummary: String = "",
    val charConflicts: String = "",
    val charNpcRelationsSummary: String = "",
    val charAbilities: String = "",
    val charSkills: String = "",
    val charStrengths: String = "",
    val charExtraInstructions: String = "",
    val charBehaviorRules: String = "",
    val charRestrictions: String = "",
    val customStats: List<CustomStat> = emptyList(),
    // API & Generation
    val providerId: String = AIProviderId.GEMINI.id,
    val modelId: String = "gemini-2.5-flash",
    val newApiKeyInput: String = "",
    val existingMaskedKey: String? = null,
    val replaceExistingKey: Boolean = false,
    val temperature: Float = 0.85f,
    val topP: Float = 0.92f,
    val maxOutputTokens: Int = 2048,
    val contextTokenLimit: Int = 32768,
    val streamingEnabled: Boolean = true,
    val useStructuredJson: Boolean = true,
    val responseLength: ResponseLength = ResponseLength.ADAPTIVE,
    // Meta
    val validationError: String? = null,
    val isSaving: Boolean = false
)

class CreationViewModel(
    private val repository: ChronicleRepository,
    private val apiKeyVault: ApiKeyVault,
    private val providerRegistry: AIProviderRegistry,
    private val preferences: AppPreferences,
    private val editSessionId: String?
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreationUiState(editingSessionId = editSessionId))
    val uiState: StateFlow<CreationUiState> = _uiState.asStateFlow()

    val providers: List<AIProvider> = providerRegistry.getAllProviders()

    init {
        if (editSessionId != null) {
            loadExistingSession(editSessionId)
        } else {
            viewModelScope.launch {
                val prefs = preferences.state.first()
                _uiState.update {
                    it.copy(
                        modelId = prefs.defaultModelId,
                        streamingEnabled = prefs.defaultStreamingEnabled
                    )
                }
            }
        }
    }

    private fun loadExistingSession(sessionId: String) {
        viewModelScope.launch {
            val agg = repository.getSessionAggregate(sessionId) ?: return@launch
            val s = agg.session
            val ch = agg.character
            val masked = apiKeyVault.getMaskedApiKey(sessionId)
            _uiState.update {
                it.copy(
                    isEditMode = true,
                    editingSessionId = sessionId,
                    title = s.title,
                    worldName = s.worldName,
                    worldSummary = s.worldSummary,
                    startingLocation = agg.locations.firstOrNull { it.isCurrent }?.name
                        ?: agg.locations.firstOrNull()?.name.orEmpty(),
                    openingSituation = s.openingSituation,
                    initialWorldTime = agg.worldState?.worldTime ?: "День 1",
                    characterId = ch?.id ?: UUID.randomUUID().toString(),
                    charName = ch?.name.orEmpty(),
                    charAge = ch?.age.orEmpty(),
                    charAppearance = ch?.appearance.orEmpty(),
                    charOrigin = ch?.origin.orEmpty(),
                    charBiography = ch?.biography.orEmpty(),
                    charAvatarUri = ch?.avatarUri,
                    charTraits = ch?.traits.orEmpty(),
                    charTemperament = ch?.temperament.orEmpty(),
                    charPsychology = ch?.psychology.orEmpty(),
                    charBehavior = ch?.behavior.orEmpty(),
                    charEmotionalTraits = ch?.emotionalTraits.orEmpty(),
                    charSpeechStyle = ch?.speechStyle.orEmpty(),
                    charAttitudeToUser = ch?.attitudeToUser.orEmpty(),
                    charTrustSummary = ch?.trustSummary.orEmpty(),
                    charAffectionSummary = ch?.affectionSummary.orEmpty(),
                    charConflicts = ch?.conflicts.orEmpty(),
                    charNpcRelationsSummary = ch?.npcRelationsSummary.orEmpty(),
                    charAbilities = ch?.abilities.orEmpty(),
                    charSkills = ch?.skills.orEmpty(),
                    charStrengths = ch?.strengths.orEmpty(),
                    charExtraInstructions = ch?.extraInstructions.orEmpty(),
                    charBehaviorRules = ch?.behaviorRules.orEmpty(),
                    charRestrictions = ch?.restrictions.orEmpty(),
                    customStats = agg.customStats,
                    providerId = s.generationConfig.providerId,
                    modelId = s.generationConfig.modelId,
                    existingMaskedKey = masked,
                    temperature = s.generationConfig.temperature,
                    topP = s.generationConfig.topP,
                    maxOutputTokens = s.generationConfig.maxOutputTokens,
                    contextTokenLimit = s.generationConfig.contextTokenLimit,
                    streamingEnabled = s.generationConfig.streamingEnabled,
                    useStructuredJson = s.generationConfig.useStructuredJson,
                    responseLength = s.generationConfig.responseLength
                )
            }
        }
    }

    fun availableModelsForCurrentProvider(): List<AIModelDescriptor> {
        return providerRegistry.getProvider(_uiState.value.providerId).availableModels()
    }

    fun currentModelDescriptor(): AIModelDescriptor {
        return providerRegistry.getProvider(_uiState.value.providerId)
            .getModelDescriptor(_uiState.value.modelId)
    }

    fun setStep(step: CreationStep) = _uiState.update { it.copy(currentStep = step, validationError = null) }
    fun setCharacterTab(tab: CharacterBuilderTab) = _uiState.update { it.copy(characterTab = tab) }
    fun updateTitle(v: String) = _uiState.update { it.copy(title = v, validationError = null) }
    fun updateWorldName(v: String) = _uiState.update { it.copy(worldName = v) }
    fun updateWorldSummary(v: String) = _uiState.update { it.copy(worldSummary = v) }
    fun updateStartingLocation(v: String) = _uiState.update { it.copy(startingLocation = v) }
    fun updateOpeningSituation(v: String) = _uiState.update { it.copy(openingSituation = v) }
    fun updateInitialWorldTime(v: String) = _uiState.update { it.copy(initialWorldTime = v) }

    fun updateCharField(transform: (CreationUiState) -> CreationUiState) {
        _uiState.update(transform)
    }

    fun addCustomStat(name: String, value: Int, min: Int, max: Int) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val safeMin = minOf(min, max)
        val safeMax = maxOf(min, max).let { if (it == safeMin) safeMin + 100 else it }
        val clamped = value.coerceIn(safeMin, safeMax)
        val newStat = CustomStat(
            id = "stat_${UUID.randomUUID().toString().take(8)}",
            sessionId = _uiState.value.editingSessionId ?: "",
            name = cleanName,
            value = clamped,
            min = safeMin,
            max = safeMax
        )
        _uiState.update { it.copy(customStats = it.customStats + newStat) }
    }

    fun updateCustomStatValue(statId: String, newValue: Int) {
        _uiState.update { state ->
            state.copy(
                customStats = state.customStats.map { stat ->
                    if (stat.id == statId) {
                        stat.copy(value = newValue.coerceIn(stat.min, stat.max))
                    } else stat
                }
            )
        }
    }

    fun removeCustomStat(statId: String) {
        _uiState.update { state ->
            state.copy(customStats = state.customStats.filterNot { it.id == statId })
        }
    }

    fun selectProvider(providerId: String) {
        val provider = providerRegistry.getProvider(providerId)
        val firstModel = provider.availableModels().first()
        _uiState.update {
            it.copy(
                providerId = providerId,
                modelId = firstModel.id,
                maxOutputTokens = it.maxOutputTokens.coerceAtMost(firstModel.maxOutputTokens)
            )
        }
    }

    fun selectModel(modelId: String) {
        val desc = providerRegistry.getProvider(_uiState.value.providerId).getModelDescriptor(modelId)
        _uiState.update {
            it.copy(
                modelId = modelId,
                maxOutputTokens = it.maxOutputTokens.coerceIn(128, desc.maxOutputTokens),
                contextTokenLimit = it.contextTokenLimit.coerceAtMost(desc.contextWindowTokens)
            )
        }
    }

    fun updateApiKeyInput(v: String) = _uiState.update { it.copy(newApiKeyInput = v) }
    fun setReplaceExistingKey(replace: Boolean) = _uiState.update { it.copy(replaceExistingKey = replace) }
    fun clearSavedApiKey() {
        val id = _uiState.value.editingSessionId ?: return
        apiKeyVault.deleteApiKey(id)
        _uiState.update { it.copy(existingMaskedKey = null, newApiKeyInput = "", replaceExistingKey = true) }
    }

    fun updateTemperature(v: Float) = _uiState.update { it.copy(temperature = v) }
    fun updateTopP(v: Float) = _uiState.update { it.copy(topP = v) }
    fun updateMaxOutputTokens(v: Int) = _uiState.update { it.copy(maxOutputTokens = v) }
    fun updateContextTokenLimit(v: Int) = _uiState.update { it.copy(contextTokenLimit = v) }
    fun updateStreamingEnabled(v: Boolean) = _uiState.update { it.copy(streamingEnabled = v) }
    fun updateUseStructuredJson(v: Boolean) = _uiState.update { it.copy(useStructuredJson = v) }
    fun updateResponseLength(v: ResponseLength) = _uiState.update { it.copy(responseLength = v) }

    fun saveSession(onSuccess: (String) -> Unit) {
        val s = _uiState.value
        val resolvedTitle = s.title.trim()
        val resolvedCharName = s.charName.trim()
        if (resolvedTitle.isEmpty()) {
            _uiState.update { it.copy(currentStep = CreationStep.STORY, validationError = "Введите название истории") }
            return
        }
        if (resolvedCharName.isEmpty()) {
            _uiState.update {
                it.copy(
                    currentStep = CreationStep.CHARACTER,
                    characterTab = CharacterBuilderTab.IDENTITY,
                    validationError = "Укажите имя основного персонажа"
                )
            }
            return
        }

        _uiState.update { it.copy(isSaving = true, validationError = null) }
        viewModelScope.launch {
            val sessionId = s.editingSessionId ?: "session_${UUID.randomUUID().toString().take(8)}"
            val existing = if (s.isEditMode) repository.getSessionOnce(sessionId) else null
            val now = System.currentTimeMillis()
            val resolvedWorldName = s.worldName.trim().ifBlank { resolvedTitle }
            val genConfig = GenerationConfig(
                providerId = s.providerId,
                modelId = s.modelId,
                temperature = s.temperature,
                topP = s.topP,
                maxOutputTokens = s.maxOutputTokens,
                useStructuredJson = s.useStructuredJson,
                streamingEnabled = s.streamingEnabled,
                responseLength = s.responseLength,
                contextTokenLimit = s.contextTokenLimit
            )
            val session = (existing ?: Session(
                id = sessionId,
                title = resolvedTitle,
                worldName = resolvedWorldName,
                worldSummary = s.worldSummary.trim(),
                openingSituation = s.openingSituation.trim(),
                createdAt = now,
                updatedAt = now
            )).copy(
                title = resolvedTitle,
                worldName = resolvedWorldName,
                worldSummary = s.worldSummary.trim(),
                openingSituation = s.openingSituation.trim(),
                updatedAt = now,
                generationConfig = genConfig
            )

            val character = CharacterProfile(
                id = s.characterId,
                sessionId = sessionId,
                name = resolvedCharName,
                age = s.charAge.trim(),
                appearance = s.charAppearance.trim(),
                origin = s.charOrigin.trim(),
                biography = s.charBiography.trim(),
                avatarUri = s.charAvatarUri,
                traits = s.charTraits.trim(),
                temperament = s.charTemperament.trim(),
                psychology = s.charPsychology.trim(),
                behavior = s.charBehavior.trim(),
                emotionalTraits = s.charEmotionalTraits.trim(),
                speechStyle = s.charSpeechStyle.trim(),
                attitudeToUser = s.charAttitudeToUser.trim(),
                trustSummary = s.charTrustSummary.trim(),
                affectionSummary = s.charAffectionSummary.trim(),
                conflicts = s.charConflicts.trim(),
                npcRelationsSummary = s.charNpcRelationsSummary.trim(),
                abilities = s.charAbilities.trim(),
                skills = s.charSkills.trim(),
                strengths = s.charStrengths.trim(),
                extraInstructions = s.charExtraInstructions.trim(),
                behaviorRules = s.charBehaviorRules.trim(),
                restrictions = s.charRestrictions.trim()
            )
            val boundStats = s.customStats.map { it.copy(sessionId = sessionId) }

            if (s.isEditMode) {
                repository.updateSession(session)
                repository.updateCharacterAndStats(character, boundStats)
                val existingWorld = repository.getWorldStateOnce(sessionId)
                if (existingWorld != null) {
                    repository.upsertWorldState(
                        existingWorld.copy(
                            worldName = resolvedWorldName,
                            overview = s.worldSummary.trim().ifBlank { existingWorld.overview },
                            worldTime = s.initialWorldTime.trim().ifBlank { existingWorld.worldTime }
                        )
                    )
                }
                if (s.newApiKeyInput.isNotBlank()) {
                    apiKeyVault.saveApiKey(sessionId, s.newApiKeyInput)
                }
            } else {
                repository.createSession(
                    session = session,
                    character = character,
                    stats = boundStats,
                    rawApiKey = s.newApiKeyInput,
                    initialWorldTime = s.initialWorldTime.trim().ifBlank { "День 1" },
                    startingLocationName = s.startingLocation.trim()
                )
            }

            if (!s.isEditMode) {
                val prefs = preferences.state.first()
                _uiState.value = CreationUiState(
                    modelId = prefs.defaultModelId,
                    streamingEnabled = prefs.defaultStreamingEnabled
                )
            } else {
                _uiState.update { it.copy(isSaving = false) }
            }
            onSuccess(sessionId)
        }
    }

    class Factory(
        private val container: AppContainer,
        private val editSessionId: String?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CreationViewModel(
                repository = container.repository,
                apiKeyVault = container.apiKeyVault,
                providerRegistry = container.providerRegistry,
                preferences = container.preferences,
                editSessionId = editSessionId
            ) as T
        }
    }
}
