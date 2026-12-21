package com.example.presentation.workspace

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.DocumentRepository
import com.example.domain.model.LanguagePreference
import com.example.domain.model.LayoutMode
import com.example.domain.model.PageSizePreset
import com.example.domain.model.PdfBookmark
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.PdfFolder
import com.example.domain.model.ReaderViewMode
import com.example.domain.model.SortOption
import com.example.domain.model.StorageOverview
import com.example.domain.model.ThemePreference
import com.example.domain.model.UserPreferences
import com.example.domain.model.ZoomPreference
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WorkspaceUiState(
    val documents: List<PdfDocumentItem> = emptyList(),
    val favorites: List<PdfDocumentItem> = emptyList(),
    val bookmarks: List<PdfBookmark> = emptyList(),
    val folders: List<PdfFolder> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val storageOverview: StorageOverview = StorageOverview(),
    val isBusy: Boolean = false
)

sealed class WorkspaceEvent {
    data class ShowMessage(val message: String) : WorkspaceEvent()
    data class OpenDocument(val documentId: Long, val page: Int = -1) : WorkspaceEvent()
}

class WorkspaceViewModel(
    private val repository: DocumentRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _storageOverview = MutableStateFlow(StorageOverview())
    private val _isBusy = MutableStateFlow(false)

    private val _events = MutableSharedFlow<WorkspaceEvent>()
    val events: SharedFlow<WorkspaceEvent> = _events.asSharedFlow()

    val sortOption = MutableStateFlow(SortOption.DATE)
    val selectedFolder = MutableStateFlow<String?>(null)
    val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<WorkspaceUiState> = combine(
        repository.allDocuments,
        repository.favoriteDocuments,
        repository.allBookmarks,
        repository.allFolders,
        preferencesRepository.preferencesFlow
    ) { docs, favs, bookmarks, folders, prefs ->
        WorkspaceUiState(
            documents = docs,
            favorites = favs,
            bookmarks = bookmarks,
            folders = folders,
            preferences = prefs
        )
    }.combine(_storageOverview) { state, storage ->
        state.copy(storageOverview = storage)
    }.combine(_isBusy) { state, busy ->
        state.copy(isBusy = busy)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WorkspaceUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
        viewModelScope.launch {
            repository.allDocuments.collect { docs ->
                _storageOverview.value = repository.computeStorageOverview(docs)
            }
        }
    }

    fun importPdfFromUri(uri: Uri, openAfterImport: Boolean = false) {
        viewModelScope.launch {
            _isBusy.value = true
            val folder = selectedFolder.value ?: "General"
            val result = repository.importFromUri(uri, folderName = folder)
            _isBusy.value = false
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowMessage("Imported ${doc.displayName}"))
                if (openAfterImport) {
                    _events.emit(WorkspaceEvent.OpenDocument(doc.id))
                }
            }.onFailure { err ->
                _events.emit(WorkspaceEvent.ShowMessage(err.localizedMessage ?: "Failed to import PDF"))
            }
        }
    }

    fun createPdfFromImages(
        title: String,
        uris: List<Uri>,
        pageSize: PageSizePreset = PageSizePreset.A4,
        landscape: Boolean = false
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createPdfFromImages(title, uris, pageSize, landscape)
            _isBusy.value = false
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowMessage("Created ${doc.displayName}"))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(WorkspaceEvent.ShowMessage(err.localizedMessage ?: "Failed to create PDF"))
            }
        }
    }

    fun createTextOrBlankPdf(
        title: String,
        body: String,
        pageSize: PageSizePreset,
        landscape: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createTextOrBlankPdf(title, body, pageSize, landscape)
            _isBusy.value = false
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowMessage("Created ${doc.displayName}"))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(WorkspaceEvent.ShowMessage(err.localizedMessage ?: "Failed to create PDF"))
            }
        }
    }

    fun mergeDocuments(docs: List<PdfDocumentItem>, outputName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.mergeDocuments(docs, outputName)
            _isBusy.value = false
            result.onSuccess { merged ->
                _events.emit(WorkspaceEvent.ShowMessage("Saved ${merged.displayName}"))
                _events.emit(WorkspaceEvent.OpenDocument(merged.id))
            }.onFailure { err ->
                _events.emit(WorkspaceEvent.ShowMessage(err.localizedMessage ?: "Merge failed"))
            }
        }
    }

    fun splitExtractPages(source: PdfDocumentItem, pageIndicesZeroBased: List<Int>, outputName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.splitExtractPages(source, pageIndicesZeroBased, outputName)
            _isBusy.value = false
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowMessage("Saved ${doc.displayName}"))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(WorkspaceEvent.ShowMessage(err.localizedMessage ?: "Split failed"))
            }
        }
    }

    fun rotateDocument(source: PdfDocumentItem, angleDegrees: Int, targetPageZeroBased: Int?) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.rotateDocument(source, angleDegrees, targetPageZeroBased)
            _isBusy.value = false
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowMessage("Saved ${doc.displayName}"))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(WorkspaceEvent.ShowMessage(err.localizedMessage ?: "Rotate failed"))
            }
        }
    }

    fun deletePages(source: PdfDocumentItem, pagesToDeleteZeroBased: Set<Int>) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deletePagesFromDocument(source, pagesToDeleteZeroBased)
            _isBusy.value = false
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowMessage("Saved ${doc.displayName}"))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(WorkspaceEvent.ShowMessage(err.localizedMessage ?: "Delete pages failed"))
            }
        }
    }

    fun extractAllText(source: PdfDocumentItem, onResult: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.pdfEngine.extractAllText(java.io.File(source.localPath))
            _isBusy.value = false
            result.onSuccess { text ->
                onResult(text)
            }.onFailure { err ->
                _events.emit(WorkspaceEvent.ShowMessage(err.localizedMessage ?: "Extraction failed"))
            }
        }
    }

    fun toggleFavorite(document: PdfDocumentItem) {
        viewModelScope.launch {
            repository.toggleFavorite(document.id, !document.isFavorite)
        }
    }

    fun renameDocument(document: PdfDocumentItem, newName: String) {
        viewModelScope.launch {
            repository.renameDocument(document, newName).onFailure { err ->
                _events.emit(WorkspaceEvent.ShowMessage(err.localizedMessage ?: "Rename failed"))
            }
        }
    }

    fun duplicateDocument(document: PdfDocumentItem) {
        viewModelScope.launch {
            repository.duplicateDocument(document).onSuccess { copy ->
                _events.emit(WorkspaceEvent.ShowMessage("Created ${copy.displayName}"))
            }.onFailure { err ->
                _events.emit(WorkspaceEvent.ShowMessage(err.localizedMessage ?: "Duplicate failed"))
            }
        }
    }

    fun moveDocumentToFolder(documentId: Long, folderName: String) {
        viewModelScope.launch {
            repository.moveDocumentToFolder(documentId, folderName)
        }
    }

    fun deleteDocument(document: PdfDocumentItem) {
        viewModelScope.launch {
            repository.deleteDocument(document)
        }
    }

    fun batchDelete(documents: List<PdfDocumentItem>) {
        viewModelScope.launch {
            documents.forEach { repository.deleteDocument(it) }
        }
    }

    fun batchFavorite(documents: List<PdfDocumentItem>, favorite: Boolean) {
        viewModelScope.launch {
            documents.forEach { repository.toggleFavorite(it.id, favorite) }
        }
    }

    fun batchMoveToFolder(documents: List<PdfDocumentItem>, folderName: String) {
        viewModelScope.launch {
            documents.forEach { repository.moveDocumentToFolder(it.id, folderName) }
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            repository.createFolder(name)
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(bookmarkId)
        }
    }

    fun setLayoutMode(mode: LayoutMode) {
        viewModelScope.launch { preferencesRepository.setLayoutMode(mode) }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { preferencesRepository.setTheme(theme) }
    }

    fun setLanguage(language: LanguagePreference) {
        viewModelScope.launch { preferencesRepository.setLanguage(language) }
    }

    fun setDefaultViewMode(mode: ReaderViewMode) {
        viewModelScope.launch { preferencesRepository.setDefaultViewMode(mode) }
    }

    fun setDefaultZoom(zoom: ZoomPreference) {
        viewModelScope.launch { preferencesRepository.setDefaultZoom(zoom) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setKeepScreenOn(enabled) }
    }

    fun clearCache(clearedMessage: String) {
        viewModelScope.launch {
            repository.clearCache()
            _storageOverview.value = repository.computeStorageOverview(uiState.value.documents)
            _events.emit(WorkspaceEvent.ShowMessage(clearedMessage))
        }
    }

    companion object {
        fun factory(
            repository: DocumentRepository,
            preferencesRepository: UserPreferencesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return WorkspaceViewModel(repository, preferencesRepository) as T
            }
        }
    }
}
