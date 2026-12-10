package com.example.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AIProviderException
import com.example.ai.AIProviderRegistry
import com.example.ai.AIStreamEvent
import com.example.context_engine.CompiledContext
import com.example.context_engine.ContextEngine
import com.example.core.common.AppContainer
import com.example.core.common.NetworkMonitor
import com.example.core.model.*
import com.example.core.prefs.AppPreferences
import com.example.core.security.ApiKeyVault
import com.example.database.ChronicleRepository
import com.example.prompt_engine.GenerationMode
import com.example.prompt_engine.PromptEngine
import com.example.response_parser.ResponseParser
import com.example.storage.ChronicleStorageManager
import com.example.storage.SnapshotManager
import com.example.world_engine.WorldEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

data class SessionUiState(
    val session: Session? = null,
    val character: CharacterProfile? = null,
    val customStats: List<CustomStat> = emptyList(),
    val messages: List<Message> = emptyList(),
    val worldState: WorldState? = null,
    val eventsCount: Int = 0,
    val changeRecords: List<WorldChangeRecord> = emptyList(),
    val snapshots: List<SessionSnapshot> = emptyList(),
    val hasApiKey: Boolean = false,
    val isOnline: Boolean = true,
    val draftInput: String = "",
    val isGenerating: Boolean = false,
    val streamingText: String = "",
    val errorMessage: String? = null,
    val lastFailedInput: String? = null,
    val compiledContextPreview: CompiledContext? = null,
    val feedbackToast: String? = null,
    val pendingExport: Pair<String, String>? = null
)

class SessionViewModel(
    private val sessionId: String,
    private val repository: ChronicleRepository,
    private val apiKeyVault: ApiKeyVault,
    private val providerRegistry: AIProviderRegistry,
    private val contextEngine: ContextEngine,
    private val promptEngine: PromptEngine,
    private val responseParser: ResponseParser,
    private val worldEngine: WorldEngine,
    private val snapshotManager: SnapshotManager,
    private val storageManager: ChronicleStorageManager,
    private val preferences: AppPreferences,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val draftFlow = MutableStateFlow("")
    private val isGeneratingFlow = MutableStateFlow(false)
    private val streamingTextFlow = MutableStateFlow("")
    private val errorFlow = MutableStateFlow<String?>(null)
    private val lastFailedInputFlow = MutableStateFlow<String?>(null)
    private val contextPreviewFlow = MutableStateFlow<CompiledContext?>(null)
    private val feedbackFlow = MutableStateFlow<String?>(null)
    private val pendingExportFlow = MutableStateFlow<Pair<String, String>?>(null)

    private var activeGenerationJob: Job? = null
    private var draftSaveJob: Job? = null

    init {
        viewModelScope.launch {
            repository.getSessionOnce(sessionId)?.let { session ->
                if (draftFlow.value.isEmpty() && session.draftInput.isNotEmpty()) {
                    draftFlow.value = session.draftInput
                }
            }
        }
    }

    @Suppress("OPT_IN_USAGE")
    private val dbGroupFlow = repository.observeSession(sessionId).flatMapLatest { session ->
        if (session == null) {
            flowOf(null)
        } else {
            combine(
                repository.observeCharacter(sessionId),
                repository.observeCustomStats(sessionId),
                repository.observeMessages(sessionId, session.activeBranchId),
                repository.observeWorldState(sessionId),
                repository.observeWorldEvents(sessionId)
            ) { char, stats, msgs, world, events ->
                DbSlice1(session, char, stats, msgs, world, events.size)
            }.combine(
                combine(
                    repository.observeChangeRecords(sessionId),
                    repository.observeSnapshots(sessionId)
                ) { records, snaps -> records to snaps }
            ) { slice1, (records, snaps) ->
                slice1 to (records to snaps)
            }
        }
    }

    val uiState: StateFlow<SessionUiState> = combine(
        dbGroupFlow,
        networkMonitor.isOnline,
        combine(draftFlow, isGeneratingFlow, streamingTextFlow, errorFlow) { d, g, st, err ->
            GenerationUiGroup(d, g, st, err)
        },
        combine(lastFailedInputFlow, contextPreviewFlow, feedbackFlow, pendingExportFlow) { lf, cp, fb, exp ->
            ExtraUiGroup(lf, cp, fb, exp)
        }
    ) { dbData, online, gen, extra ->
        val slice1 = dbData?.first
        val records = dbData?.second?.first.orEmpty()
        val snaps = dbData?.second?.second.orEmpty()

        SessionUiState(
            session = slice1?.session,
            character = slice1?.char,
            customStats = slice1?.stats.orEmpty(),
            messages = slice1?.msgs.orEmpty(),
            worldState = slice1?.world,
            eventsCount = slice1?.eventsCount ?: 0,
            changeRecords = records,
            snapshots = snaps,
            hasApiKey = apiKeyVault.hasApiKey(sessionId),
            isOnline = online,
            draftInput = gen.draft,
            isGenerating = gen.isGenerating,
            streamingText = gen.streamingText,
            errorMessage = gen.error,
            lastFailedInput = extra.lastFailedInput,
            compiledContextPreview = extra.contextPreview,
            feedbackToast = extra.feedback,
            pendingExport = extra.pendingExport
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SessionUiState()
    )

    private data class DbSlice1(
        val session: Session,
        val char: CharacterProfile?,
        val stats: List<CustomStat>,
        val msgs: List<Message>,
        val world: WorldState?,
        val eventsCount: Int
    )

    private data class GenerationUiGroup(
        val draft: String,
        val isGenerating: Boolean,
        val streamingText: String,
        val error: String?
    )

    private data class ExtraUiGroup(
        val lastFailedInput: String?,
        val contextPreview: CompiledContext?,
        val feedback: String?,
        val pendingExport: Pair<String, String>?
    )

    fun onDraftChanged(text: String) {
        draftFlow.value = text
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch {
            val prefs = preferences.state.first()
            if (prefs.autosaveEnabled) {
                delay(450L)
                repository.saveDraft(sessionId, text)
            }
        }
    }

    fun setResponseLength(length: ResponseLength) {
        val current = uiState.value.session ?: return
        viewModelScope.launch {
            repository.updateSession(
                current.copy(generationConfig = current.generationConfig.copy(responseLength = length))
            )
        }
    }

    fun clearError() {
        errorFlow.value = null
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }

    fun showFeedback(message: String) {
        feedbackFlow.value = message
    }

    fun consumePendingExport() {
        pendingExportFlow.value = null
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        isGeneratingFlow.value = false
        streamingTextFlow.value = ""
    }

    fun sendMessage(customText: String? = null) {
        val text = (customText ?: draftFlow.value).trim()
        val session = uiState.value.session ?: return
        if (isGeneratingFlow.value) return

        viewModelScope.launch {
            if (text.isNotEmpty()) {
                val userMsg = Message(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    branchId = session.activeBranchId,
                    role = MessageRole.USER,
                    content = text,
                    sequenceOrder = 0,
                    tokenEstimate = contextEngine.estimateTokens(text)
                )
                repository.appendMessage(userMsg)
                if (customText == null) {
                    draftFlow.value = ""
                    repository.saveDraft(sessionId, "")
                }
            }
            runGeneration(userInputForContext = text, mode = GenerationMode.NORMAL)
        }
    }

    fun startOpeningScene() {
        if (isGeneratingFlow.value) return
        viewModelScope.launch {
            runGeneration(userInputForContext = "", mode = GenerationMode.NORMAL)
        }
    }

    fun regenerateLastResponse() {
        val session = uiState.value.session ?: return
        val msgs = uiState.value.messages
        if (isGeneratingFlow.value || msgs.isEmpty()) return

        viewModelScope.launch {
            val last = msgs.last()
            if (last.role == MessageRole.MODEL) {
                if (last.worldChangeRecordId != null) {
                    worldEngine.undoChangeRecord(last.worldChangeRecordId)
                }
                repository.deleteMessage(sessionId, session.activeBranchId, last.id)
            }
            val latestUser = repository.getMessagesOnce(sessionId, session.activeBranchId)
                .lastOrNull { it.role == MessageRole.USER }?.content.orEmpty()
            runGeneration(userInputForContext = latestUser, mode = GenerationMode.REGENERATE)
        }
    }

    fun continueResponse() {
        if (isGeneratingFlow.value) return
        viewModelScope.launch {
            runGeneration(userInputForContext = "", mode = GenerationMode.CONTINUE)
        }
    }

    fun retryLastFailed() {
        val session = uiState.value.session ?: return
        val msgs = uiState.value.messages
        val latestUser = lastFailedInputFlow.value
            ?: msgs.lastOrNull { it.role == MessageRole.USER }?.content.orEmpty()
        errorFlow.value = null
        viewModelScope.launch {
            runGeneration(userInputForContext = latestUser, mode = GenerationMode.REGENERATE)
        }
    }

    private fun runGeneration(userInputForContext: String, mode: GenerationMode) {
        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            val agg = repository.getSessionAggregate(sessionId) ?: return@launch
            val apiKey = apiKeyVault.getApiKey(sessionId).orEmpty()
            if (apiKey.isBlank()) {
                errorFlow.value = "У этой сессии не задан персональный API-ключ Gemini."
                return@launch
            }
            if (!networkMonitor.isOnlineNow()) {
                errorFlow.value = "Нет подключения к интернету. История и черновик сохранены локально."
                lastFailedInputFlow.value = userInputForContext
                return@launch
            }

            errorFlow.value = null
            lastFailedInputFlow.value = null
            isGeneratingFlow.value = true
            streamingTextFlow.value = ""

            val prefs = preferences.state.first()
            val provider = providerRegistry.getProvider(agg.session.generationConfig.providerId)
            val modelDesc = provider.getModelDescriptor(agg.session.generationConfig.modelId)
            val compiled = contextEngine.compile(agg, userInputForContext, modelDesc.contextWindowTokens)
            val request = promptEngine.buildRequest(
                session = agg.session,
                apiKey = apiKey,
                compiledContext = compiled,
                userInput = if (mode == GenerationMode.NORMAL && agg.messages.lastOrNull()?.role != MessageRole.USER) userInputForContext else "",
                language = prefs.language,
                mode = mode
            )

            val shouldStream = agg.session.generationConfig.streamingEnabled && modelDesc.supportsStreaming
            if (shouldStream) {
                provider.streamGenerate(request).collect { event ->
                    when (event) {
                        is AIStreamEvent.Delta -> {
                            val liveProse = responseParser.extractStreamingNarrative(event.accumulated)
                            streamingTextFlow.value = liveProse
                        }
                        is AIStreamEvent.Completed -> {
                            finalizeResponse(agg.session, event.response.rawText, mode)
                            isGeneratingFlow.value = false
                            streamingTextFlow.value = ""
                        }
                        is AIStreamEvent.Error -> {
                            handleGenerationError(event.error, userInputForContext)
                        }
                    }
                }
            } else {
                provider.generate(request)
                    .onSuccess { raw ->
                        finalizeResponse(agg.session, raw.rawText, mode)
                    }
                    .onFailure { err ->
                        handleGenerationError(err, userInputForContext)
                    }
                isGeneratingFlow.value = false
                streamingTextFlow.value = ""
            }
        }
    }

    private suspend fun finalizeResponse(session: Session, rawText: String, mode: GenerationMode) {
        val parsed = responseParser.parse(rawText)
        val narrative = parsed.narrative.ifBlank { rawText.trim() }
        val newMsgId = UUID.randomUUID().toString()

        val outcome = if (!parsed.worldUpdates.isEmpty()) {
            worldEngine.applyPatch(sessionId, newMsgId, parsed.worldUpdates)
        } else null

        if (mode == GenerationMode.CONTINUE) {
            val msgs = repository.getMessagesOnce(sessionId, session.activeBranchId)
            val lastModel = msgs.lastOrNull { it.role == MessageRole.MODEL }
            if (lastModel != null) {
                val combined = "${lastModel.content.trimEnd()}\n\n$narrative"
                repository.updateMessage(
                    lastModel.copy(
                        content = combined,
                        worldChangeRecordId = outcome?.changeRecord?.id ?: lastModel.worldChangeRecordId
                    )
                )
            } else {
                appendModelMessage(session, newMsgId, narrative, outcome?.changeRecord?.id)
            }
        } else {
            appendModelMessage(session, newMsgId, narrative, outcome?.changeRecord?.id)
        }

        if (outcome != null && outcome.appliedDescriptions.isNotEmpty()) {
            feedbackFlow.value = "World Engine: ${outcome.appliedDescriptions.size} обновлений"
        }

        // Sync CHRONICLE/sessions/<id>/ files in app archive silently
        storageManager.syncSessionFilesToLocalArchive(sessionId)
    }

    private suspend fun appendModelMessage(
        session: Session,
        messageId: String,
        content: String,
        changeRecordId: String?
    ) {
        repository.appendMessage(
            Message(
                id = messageId,
                sessionId = sessionId,
                branchId = session.activeBranchId,
                role = MessageRole.MODEL,
                content = content,
                sequenceOrder = 0,
                worldChangeRecordId = changeRecordId,
                tokenEstimate = contextEngine.estimateTokens(content)
            )
        )
    }

    private fun handleGenerationError(err: Throwable, userInput: String) {
        isGeneratingFlow.value = false
        streamingTextFlow.value = ""
        lastFailedInputFlow.value = userInput
        errorFlow.value = when (err) {
            is AIProviderException -> err.message
            else -> err.localizedMessage ?: "Ошибка генерации ответа"
        }
    }

    fun editMessage(message: Message, newContent: String) {
        if (newContent.isBlank()) return
        viewModelScope.launch {
            repository.updateMessage(message.copy(content = newContent.trim()))
        }
    }

    fun deleteMessage(message: Message) {
        val session = uiState.value.session ?: return
        viewModelScope.launch {
            if (message.worldChangeRecordId != null) {
                worldEngine.undoChangeRecord(message.worldChangeRecordId)
            }
            repository.deleteMessage(sessionId, session.activeBranchId, message.id)
        }
    }

    fun undoWorldChange(recordId: String) {
        viewModelScope.launch {
            worldEngine.undoChangeRecord(recordId)
                .onSuccess { feedbackFlow.value = "Изменения мира отменены" }
                .onFailure { feedbackFlow.value = "Не удалось отменить: ${it.localizedMessage}" }
        }
    }

    fun inspectCurrentContext() {
        viewModelScope.launch {
            val agg = repository.getSessionAggregate(sessionId) ?: return@launch
            val provider = providerRegistry.getProvider(agg.session.generationConfig.providerId)
            val modelDesc = provider.getModelDescriptor(agg.session.generationConfig.modelId)
            val compiled = contextEngine.compile(agg, draftFlow.value, modelDesc.contextWindowTokens)
            contextPreviewFlow.value = compiled
        }
    }

    fun closeContextInspector() {
        contextPreviewFlow.value = null
    }

    fun createSnapshot(name: String, description: String) {
        viewModelScope.launch {
            val snap = snapshotManager.createSnapshot(sessionId, name, description)
            feedbackFlow.value = if (snap != null) "Снимок «${snap.name}» сохранён" else "Ошибка создания снимка"
        }
    }

    fun branchFromSnapshot(snapshotId: String) {
        viewModelScope.launch {
            snapshotManager.restoreAsNewBranch(snapshotId)
                .onSuccess { feedbackFlow.value = "Создана и активирована новая ветка истории" }
                .onFailure { feedbackFlow.value = "Ошибка ветвления: ${it.localizedMessage}" }
        }
    }

    fun deleteSnapshot(snapshotId: String) {
        viewModelScope.launch { repository.deleteSnapshot(snapshotId) }
    }

    fun createBackup() {
        viewModelScope.launch {
            storageManager.createLocalBackup(sessionId)
                .onSuccess { feedbackFlow.value = "Локальная резервная копия создана" }
                .onFailure { feedbackFlow.value = "Ошибка резервного копирования: ${it.localizedMessage}" }
        }
    }

    fun prepareExportTxt() {
        val title = uiState.value.session?.title ?: "chronicle"
        viewModelScope.launch {
            storageManager.exportChatTxt(sessionId)
                .onSuccess { txt ->
                    val safe = title.replace(Regex("[^\\p{L}\\p{Nd}_-]+"), "_").ifBlank { "chronicle" }
                    pendingExportFlow.value = "${safe}_chat.txt" to txt
                }
        }
    }

    fun prepareExportJson() {
        val title = uiState.value.session?.title ?: "chronicle"
        viewModelScope.launch {
            storageManager.exportSessionBundleJson(sessionId)
                .onSuccess { json ->
                    val safe = title.replace(Regex("[^\\p{L}\\p{Nd}_-]+"), "_").ifBlank { "chronicle" }
                    pendingExportFlow.value = "${safe}_backup.json" to json
                }
        }
    }

    fun notifySaved(ok: Boolean) {
        feedbackFlow.value = if (ok) "Файл сохранён" else "Ошибка сохранения файла"
    }

    class Factory(
        private val container: AppContainer,
        private val sessionId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SessionViewModel(
                sessionId = sessionId,
                repository = container.repository,
                apiKeyVault = container.apiKeyVault,
                providerRegistry = container.providerRegistry,
                contextEngine = container.contextEngine,
                promptEngine = container.promptEngine,
                responseParser = container.responseParser,
                worldEngine = container.worldEngine,
                snapshotManager = container.snapshotManager,
                storageManager = container.storageManager,
                preferences = container.preferences,
                networkMonitor = container.networkMonitor
            ) as T
        }
    }
}
