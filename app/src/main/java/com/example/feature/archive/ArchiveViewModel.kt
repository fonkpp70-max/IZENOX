package com.example.feature.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.AppContainer
import com.example.core.model.SessionStatus
import com.example.database.ArchiveSessionItem
import com.example.database.ChronicleRepository
import com.example.storage.ChronicleStorageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ArchiveSortOrder {
    RECENT,
    NAME,
    STATUS
}

enum class ArchiveFilter {
    ALL,
    ACTIVE,
    ARCHIVED
}

data class ArchiveUiState(
    val items: List<ArchiveSessionItem> = emptyList(),
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val sortOrder: ArchiveSortOrder = ArchiveSortOrder.RECENT,
    val filter: ArchiveFilter = ArchiveFilter.ALL,
    val feedbackMessage: String? = null,
    val pendingExportContent: PendingExport? = null
)

data class PendingExport(
    val fileName: String,
    val mimeType: String,
    val content: String
)

class ArchiveViewModel(
    private val repository: ChronicleRepository,
    private val storageManager: ChronicleStorageManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(ArchiveSortOrder.RECENT)
    private val filter = MutableStateFlow(ArchiveFilter.ALL)
    private val feedbackMessage = MutableStateFlow<String?>(null)
    private val pendingExport = MutableStateFlow<PendingExport?>(null)

    val uiState: StateFlow<ArchiveUiState> = combine(
        repository.observeArchiveItems(),
        searchQuery,
        sortOrder,
        filter,
        combine(feedbackMessage, pendingExport) { msg, exp -> msg to exp }
    ) { allItems, query, sort, activeFilter, (msg, exp) ->
        val filteredByStatus = when (activeFilter) {
            ArchiveFilter.ALL -> allItems
            ArchiveFilter.ACTIVE -> allItems.filter { it.session.status != SessionStatus.ARCHIVED }
            ArchiveFilter.ARCHIVED -> allItems.filter { it.session.status == SessionStatus.ARCHIVED }
        }
        val q = query.trim().lowercase()
        val searched = if (q.isEmpty()) {
            filteredByStatus
        } else {
            filteredByStatus.filter {
                it.session.title.lowercase().contains(q) ||
                    it.session.worldName.lowercase().contains(q) ||
                    it.characterName.lowercase().contains(q) ||
                    it.session.lastMessagePreview.lowercase().contains(q)
            }
        }
        val sorted = when (sort) {
            ArchiveSortOrder.RECENT -> searched.sortedByDescending { it.session.updatedAt }
            ArchiveSortOrder.NAME -> searched.sortedBy { it.session.title.lowercase() }
            ArchiveSortOrder.STATUS -> searched.sortedBy { it.session.status.ordinal }
        }
        ArchiveUiState(
            items = sorted,
            totalCount = allItems.size,
            searchQuery = query,
            sortOrder = sort,
            filter = activeFilter,
            feedbackMessage = msg,
            pendingExportContent = exp
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ArchiveUiState()
    )

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSortOrder(order: ArchiveSortOrder) {
        sortOrder.value = order
    }

    fun setFilter(newFilter: ArchiveFilter) {
        filter.value = newFilter
    }

    fun clearFeedback() {
        feedbackMessage.value = null
    }

    fun consumePendingExport() {
        pendingExport.value = null
    }

    fun toggleArchive(item: ArchiveSessionItem) {
        viewModelScope.launch {
            val nextStatus = if (item.session.status == SessionStatus.ARCHIVED) {
                SessionStatus.ACTIVE
            } else {
                SessionStatus.ARCHIVED
            }
            repository.updateSessionStatus(item.session.id, nextStatus)
        }
    }

    fun duplicateSession(sessionId: String) {
        viewModelScope.launch {
            val createdId = repository.duplicateSession(sessionId)
            feedbackMessage.value = if (createdId != null) {
                "Сессия дублирована"
            } else {
                "Не удалось дублировать сессию"
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            feedbackMessage.value = "Сессия удалена"
        }
    }

    fun prepareExportTxt(sessionId: String, title: String) {
        viewModelScope.launch {
            storageManager.exportChatTxt(sessionId)
                .onSuccess { text ->
                    val safeName = title.replace(Regex("[^\\p{L}\\p{Nd}_-]+"), "_").ifBlank { "chronicle" }
                    pendingExport.value = PendingExport("${safeName}_chat.txt", "text/plain", text)
                }
                .onFailure {
                    feedbackMessage.value = "Ошибка экспорта TXT: ${it.localizedMessage}"
                }
        }
    }

    fun prepareExportJson(sessionId: String, title: String) {
        viewModelScope.launch {
            storageManager.exportSessionBundleJson(sessionId)
                .onSuccess { json ->
                    val safeName = title.replace(Regex("[^\\p{L}\\p{Nd}_-]+"), "_").ifBlank { "chronicle" }
                    pendingExport.value = PendingExport("${safeName}_backup.json", "application/json", json)
                }
                .onFailure {
                    feedbackMessage.value = "Ошибка экспорта JSON: ${it.localizedMessage}"
                }
        }
    }

    fun importBundleJson(rawJson: String) {
        viewModelScope.launch {
            storageManager.importSessionBundleJson(rawJson)
                .onSuccess {
                    feedbackMessage.value = "История успешно импортирована"
                }
                .onFailure {
                    feedbackMessage.value = "Ошибка импорта: ${it.localizedMessage}"
                }
        }
    }

    fun notifyExportComplete(success: Boolean) {
        feedbackMessage.value = if (success) "Файл успешно сохранён" else "Не удалось сохранить файл"
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ArchiveViewModel(container.repository, container.storageManager) as T
        }
    }
}
