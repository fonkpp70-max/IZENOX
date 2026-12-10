package com.example.feature.control

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AIModelDescriptor
import com.example.ai.AIProviderRegistry
import com.example.core.common.AppContainer
import com.example.core.model.AppLanguage
import com.example.core.model.ResponseLength
import com.example.core.model.Session
import com.example.core.prefs.AppPreferences
import com.example.core.prefs.AppPreferencesState
import com.example.core.security.ApiKeyVault
import com.example.database.ArchiveSessionItem
import com.example.database.ChronicleRepository
import com.example.storage.ChronicleStorageManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

data class ControlUiState(
    val prefs: AppPreferencesState = AppPreferencesState(),
    val sessions: List<ArchiveSessionItem> = emptyList(),
    val selectedSessionId: String? = null,
    val selectedSession: Session? = null,
    val selectedSessionMaskedKey: String? = null,
    val selectedSessionMemoryCount: Int = 0,
    val selectedSessionBackups: List<File> = emptyList(),
    val availableModels: List<AIModelDescriptor> = emptyList(),
    val feedbackMessage: String? = null,
    val pendingExport: Pair<String, String>? = null
)

class ControlViewModel(
    private val preferences: AppPreferences,
    private val repository: ChronicleRepository,
    private val apiKeyVault: ApiKeyVault,
    private val providerRegistry: AIProviderRegistry,
    private val storageManager: ChronicleStorageManager
) : ViewModel() {

    private val selectedSessionIdFlow = MutableStateFlow<String?>(null)
    private val refreshTickFlow = MutableStateFlow(0)
    private val feedbackFlow = MutableStateFlow<String?>(null)
    private val pendingExportFlow = MutableStateFlow<Pair<String, String>?>(null)

    @Suppress("OPT_IN_USAGE")
    private val activeSessionContextFlow = combine(
        repository.observeArchiveItems(),
        selectedSessionIdFlow
    ) { sessions, explicitSid ->
        val activeSid = explicitSid?.takeIf { sid -> sessions.any { it.session.id == sid } }
            ?: sessions.firstOrNull()?.session?.id
        sessions to activeSid
    }.flatMapLatest { (sessions, activeSid) ->
        if (activeSid == null) {
            flowOf(Triple(sessions, null, 0))
        } else {
            repository.observeMemories(activeSid).map { memories ->
                Triple(sessions, activeSid, memories.size)
            }
        }
    }

    @Suppress("OPT_IN_USAGE")
    val uiState: StateFlow<ControlUiState> = combine(
        preferences.state,
        activeSessionContextFlow,
        refreshTickFlow,
        combine(feedbackFlow, pendingExportFlow) { fb, exp -> fb to exp }
    ) { prefs, (sessions, activeSid, memCount), _, (fb, exp) ->
        val selectedItem = sessions.firstOrNull { it.session.id == activeSid }
        val selectedSession = selectedItem?.session
        val provider = providerRegistry.getProvider(selectedSession?.generationConfig?.providerId ?: "gemini")
        val models = provider.availableModels()
        val maskedKey = activeSid?.let { apiKeyVault.getMaskedApiKey(it) }
        val backups = activeSid?.let { storageManager.listLocalBackups(it) }.orEmpty()

        ControlUiState(
            prefs = prefs,
            sessions = sessions,
            selectedSessionId = activeSid,
            selectedSession = selectedSession,
            selectedSessionMaskedKey = maskedKey,
            selectedSessionMemoryCount = memCount,
            selectedSessionBackups = backups,
            availableModels = models,
            feedbackMessage = fb,
            pendingExport = exp
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ControlUiState(
            availableModels = providerRegistry.getProvider("gemini").availableModels()
        )
    )

    fun selectSession(sessionId: String) {
        selectedSessionIdFlow.value = sessionId
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }

    fun consumePendingExport() {
        pendingExportFlow.value = null
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferences.setLanguage(language) }
    }

    fun setAutosaveEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutosaveEnabled(enabled) }
    }

    fun setAutosaveInterval(seconds: Int) {
        viewModelScope.launch { preferences.setAutosaveIntervalSeconds(seconds) }
    }

    fun setDefaultModel(modelId: String) {
        viewModelScope.launch { preferences.setDefaultModelId(modelId) }
    }

    fun setDefaultStreaming(enabled: Boolean) {
        viewModelScope.launch { preferences.setDefaultStreaming(enabled) }
    }

    fun setShowSplash(show: Boolean) {
        viewModelScope.launch { preferences.setShowSplash(show) }
    }

    fun setCompactCards(compact: Boolean) {
        viewModelScope.launch { preferences.setCompactCards(compact) }
    }

    fun updateSessionApiKey(sessionId: String, newKey: String) {
        if (newKey.isBlank()) return
        apiKeyVault.saveApiKey(sessionId, newKey)
        refreshTickFlow.value++
        feedbackFlow.value = "API-ключ сессии зашифрован и обновлён"
    }

    fun clearSessionApiKey(sessionId: String) {
        apiKeyVault.deleteApiKey(sessionId)
        refreshTickFlow.value++
        feedbackFlow.value = "API-ключ удалён"
    }

    fun updateSessionModel(session: Session, modelId: String) {
        viewModelScope.launch {
            val desc = providerRegistry.getProvider(session.generationConfig.providerId).getModelDescriptor(modelId)
            repository.updateSession(
                session.copy(
                    generationConfig = session.generationConfig.copy(
                        modelId = modelId,
                        maxOutputTokens = session.generationConfig.maxOutputTokens.coerceAtMost(desc.maxOutputTokens),
                        contextTokenLimit = session.generationConfig.contextTokenLimit.coerceAtMost(desc.contextWindowTokens)
                    )
                )
            )
        }
    }

    fun updateSessionGeneration(
        session: Session,
        temperature: Float? = null,
        topP: Float? = null,
        maxTokens: Int? = null,
        contextLimit: Int? = null,
        streaming: Boolean? = null,
        length: ResponseLength? = null
    ) {
        viewModelScope.launch {
            val g = session.generationConfig
            repository.updateSession(
                session.copy(
                    generationConfig = g.copy(
                        temperature = temperature ?: g.temperature,
                        topP = topP ?: g.topP,
                        maxOutputTokens = maxTokens ?: g.maxOutputTokens,
                        contextTokenLimit = contextLimit ?: g.contextTokenLimit,
                        streamingEnabled = streaming ?: g.streamingEnabled,
                        responseLength = length ?: g.responseLength
                    )
                )
            )
        }
    }

    fun createLocalBackup(sessionId: String) {
        viewModelScope.launch {
            storageManager.createLocalBackup(sessionId)
                .onSuccess {
                    refreshTickFlow.value++
                    feedbackFlow.value = "Резервная копия создана: ${it.name}"
                }
                .onFailure {
                    feedbackFlow.value = "Ошибка бэкапа: ${it.localizedMessage}"
                }
        }
    }

    fun restoreFromBackupFile(file: File) {
        viewModelScope.launch {
            val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
            if (raw.isNullOrBlank()) {
                feedbackFlow.value = "Файл резервной копии пуст"
                return@launch
            }
            storageManager.importSessionBundleJson(raw)
                .onSuccess {
                    feedbackFlow.value = "Резервная копия восстановлена как новая сессия"
                }
                .onFailure {
                    feedbackFlow.value = "Ошибка восстановления: ${it.localizedMessage}"
                }
        }
    }

    fun exportTxt(sessionId: String, title: String) {
        viewModelScope.launch {
            storageManager.exportChatTxt(sessionId)
                .onSuccess { txt ->
                    val safe = title.replace(Regex("[^\\p{L}\\p{Nd}_-]+"), "_").ifBlank { "chronicle" }
                    pendingExportFlow.value = "${safe}_chat.txt" to txt
                }
        }
    }

    fun exportJson(sessionId: String, title: String) {
        viewModelScope.launch {
            storageManager.exportSessionBundleJson(sessionId)
                .onSuccess { json ->
                    val safe = title.replace(Regex("[^\\p{L}\\p{Nd}_-]+"), "_").ifBlank { "chronicle" }
                    pendingExportFlow.value = "${safe}_backup.json" to json
                }
        }
    }

    fun importBundleJson(json: String) {
        viewModelScope.launch {
            storageManager.importSessionBundleJson(json)
                .onSuccess { feedbackFlow.value = "Сессия успешно импортирована" }
                .onFailure { feedbackFlow.value = "Ошибка импорта: ${it.localizedMessage}" }
        }
    }

    fun notifySaved(ok: Boolean) {
        feedbackFlow.value = if (ok) "Экспорт сохранён" else "Ошибка сохранения файла"
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ControlViewModel(
                preferences = container.preferences,
                repository = container.repository,
                apiKeyVault = container.apiKeyVault,
                providerRegistry = container.providerRegistry,
                storageManager = container.storageManager
            ) as T
        }
    }
}
