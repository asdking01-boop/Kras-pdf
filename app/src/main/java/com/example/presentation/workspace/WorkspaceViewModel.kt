package com.example.presentation.workspace

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.core.FileFormatters
import com.example.core.PdfShareAndPrint
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.DocumentRepository
import com.example.domain.model.CompressionLevel
import com.example.domain.model.LanguagePreference
import com.example.domain.model.LayoutMode
import com.example.domain.model.PageSizePreset
import com.example.domain.model.PdfBookmark
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.PdfFolder
import com.example.domain.model.ReaderViewMode
import com.example.domain.model.ReadingColorFilter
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class WorkspaceUiState(
    val documents: List<PdfDocumentItem> = emptyList(),
    val favorites: List<PdfDocumentItem> = emptyList(),
    val bookmarks: List<PdfBookmark> = emptyList(),
    val folders: List<PdfFolder> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val storageOverview: StorageOverview = StorageOverview(),
    val activeFolderFilter: String? = null,
    val isBusy: Boolean = false
)

sealed class WorkspaceEvent {
    data class ShowLocalizedMessage(
        @StringRes val resId: Int,
        val formatArgs: List<Any> = emptyList()
    ) : WorkspaceEvent()

    data class OpenDocument(val documentId: Long, val page: Int = -1) : WorkspaceEvent()
    data class ShareImages(val files: List<File>, val title: String) : WorkspaceEvent()
}

class WorkspaceViewModel(
    private val repository: DocumentRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _storageOverview = MutableStateFlow(StorageOverview())
    private val _busyCount = MutableStateFlow(0)
    private val _activeFolderFilter = MutableStateFlow<String?>(null)

    private val _events = MutableSharedFlow<WorkspaceEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<WorkspaceEvent> = _events.asSharedFlow()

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
    }.combine(_activeFolderFilter) { state, folder ->
        state.copy(activeFolderFilter = folder)
    }.combine(_busyCount) { state, count ->
        state.copy(isBusy = count > 0)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WorkspaceUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
        // Only recompute disk storage overview when document count or total file bytes actually change,
        // avoiding disk walks on every reading-progress update while scrolling a PDF.
        viewModelScope.launch {
            repository.allDocuments
                .distinctUntilChangedBy { docs -> docs.size to docs.sumOf { it.fileSizeBytes } }
                .collect { docs ->
                    _storageOverview.value = repository.computeStorageOverview(docs)
                }
        }
    }

    private inline fun runBusyTask(crossinline block: suspend () -> Unit) {
        viewModelScope.launch {
            _busyCount.update { it + 1 }
            try {
                block()
            } finally {
                _busyCount.update { (it - 1).coerceAtLeast(0) }
            }
        }
    }

    fun setActiveFolderFilter(folderName: String?) {
        _activeFolderFilter.value = folderName
    }

    fun emitMessage(@StringRes resId: Int, vararg args: Any) {
        viewModelScope.launch {
            _events.emit(WorkspaceEvent.ShowLocalizedMessage(resId, args.toList()))
        }
    }

    private val inFlightThumbnails = java.util.concurrent.ConcurrentHashMap.newKeySet<Long>()

    fun ensureThumbnail(document: PdfDocumentItem) {
        if (!inFlightThumbnails.add(document.id)) return
        viewModelScope.launch {
            try {
                repository.ensureThumbnail(document)
            } finally {
                inFlightThumbnails.remove(document.id)
            }
        }
    }

    fun importPdfFromUri(uri: Uri, openAfterImport: Boolean = false) {
        runBusyTask {
            val folder = _activeFolderFilter.value ?: "General"
            val result = repository.importFromUri(uri, folderName = folder)
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_imported_success, listOf(doc.displayName)))
                if (openAfterImport) {
                    _events.emit(WorkspaceEvent.OpenDocument(doc.id))
                }
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "PDF")
                    )
                )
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
        runBusyTask {
            val folder = _activeFolderFilter.value ?: "General"
            val result = repository.createPdfFromImages(title, uris, pageSize, landscape, folderName = folder)
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_created_success, listOf(doc.displayName)))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Images")
                    )
                )
            }
        }
    }

    fun createTextOrBlankPdf(
        title: String,
        body: String,
        pageSize: PageSizePreset,
        landscape: Boolean
    ) {
        runBusyTask {
            val folder = _activeFolderFilter.value ?: "General"
            val result = repository.createTextOrBlankPdf(title, body, pageSize, landscape, folderName = folder)
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_created_success, listOf(doc.displayName)))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Create")
                    )
                )
            }
        }
    }

    fun mergeDocuments(docs: List<PdfDocumentItem>, outputName: String) {
        runBusyTask {
            val folder = _activeFolderFilter.value ?: "General"
            val result = repository.mergeDocuments(docs, outputName, folderName = folder)
            result.onSuccess { merged ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_saved_success, listOf(merged.displayName)))
                _events.emit(WorkspaceEvent.OpenDocument(merged.id))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Merge")
                    )
                )
            }
        }
    }

    fun splitExtractPages(source: PdfDocumentItem, pageIndicesZeroBased: List<Int>, outputName: String) {
        runBusyTask {
            val result = repository.splitExtractPages(source, pageIndicesZeroBased, outputName)
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_saved_success, listOf(doc.displayName)))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Split")
                    )
                )
            }
        }
    }

    fun reorderPages(source: PdfDocumentItem, newOrderZeroBased: List<Int>, outputName: String) {
        runBusyTask {
            val result = repository.reorderDocumentPages(source, newOrderZeroBased, outputName)
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_saved_success, listOf(doc.displayName)))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Reorder")
                    )
                )
            }
        }
    }

    fun rotateDocument(source: PdfDocumentItem, angleDegrees: Int, targetPageZeroBased: Int?) {
        runBusyTask {
            val result = repository.rotateDocument(source, angleDegrees, targetPageZeroBased)
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_saved_success, listOf(doc.displayName)))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Rotate")
                    )
                )
            }
        }
    }

    fun deletePages(source: PdfDocumentItem, pagesToDeleteZeroBased: Set<Int>) {
        runBusyTask {
            val result = repository.deletePagesFromDocument(source, pagesToDeleteZeroBased)
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_saved_success, listOf(doc.displayName)))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Delete")
                    )
                )
            }
        }
    }

    fun compressDocument(source: PdfDocumentItem, level: CompressionLevel) {
        runBusyTask {
            val result = repository.compressDocument(source, level)
            result.onSuccess { outcome ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.msg_compressed_success,
                        listOf(
                            FileFormatters.formatFileSize(outcome.originalBytes),
                            FileFormatters.formatFileSize(outcome.compressedBytes),
                            outcome.savedPercent
                        )
                    )
                )
                _events.emit(WorkspaceEvent.OpenDocument(outcome.document.id))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Compress")
                    )
                )
            }
        }
    }

    fun protectDocument(source: PdfDocumentItem, password: String) {
        runBusyTask {
            val result = repository.protectDocument(source, password)
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_saved_success, listOf(doc.displayName)))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Protect")
                    )
                )
            }
        }
    }

    fun unlockDocument(source: PdfDocumentItem, password: String) {
        runBusyTask {
            val result = repository.unlockDocument(source, password)
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_saved_success, listOf(doc.displayName)))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_wrong_password
                    )
                )
            }
        }
    }

    fun watermarkDocument(
        source: PdfDocumentItem,
        watermarkText: String,
        opacity: Float,
        addPageNumbers: Boolean
    ) {
        runBusyTask {
            val result = repository.watermarkDocument(source, watermarkText, opacity, addPageNumbers)
            result.onSuccess { doc ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_saved_success, listOf(doc.displayName)))
                _events.emit(WorkspaceEvent.OpenDocument(doc.id))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Watermark")
                    )
                )
            }
        }
    }

    fun exportPagesToImages(source: PdfDocumentItem, pageIndicesZeroBased: List<Int>) {
        runBusyTask {
            val result = repository.exportPagesToImages(source, pageIndicesZeroBased)
            result.onSuccess { files ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_images_exported, listOf(files.size)))
                _events.emit(WorkspaceEvent.ShareImages(files, source.displayName))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Export")
                    )
                )
            }
        }
    }

    fun exportDocumentToDevice(context: Context, document: PdfDocumentItem, targetUri: Uri) {
        runBusyTask {
            val result = PdfShareAndPrint.exportPdfToUri(context, File(document.localPath), targetUri)
            result.onSuccess {
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_exported_success))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Export")
                    )
                )
            }
        }
    }

    fun extractAllText(source: PdfDocumentItem, onResult: (String) -> Unit) {
        runBusyTask {
            val result = repository.pdfEngine.extractAllText(File(source.localPath))
            result.onSuccess { text ->
                onResult(text)
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Text")
                    )
                )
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
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Rename")
                    )
                )
            }
        }
    }

    fun duplicateDocument(document: PdfDocumentItem) {
        runBusyTask {
            repository.duplicateDocument(document).onSuccess { copy ->
                _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.msg_created_success, listOf(copy.displayName)))
            }.onFailure { err ->
                _events.emit(
                    WorkspaceEvent.ShowLocalizedMessage(
                        R.string.error_operation_failed,
                        listOf(err.localizedMessage ?: "Duplicate")
                    )
                )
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

    fun deleteFolder(name: String) {
        viewModelScope.launch {
            if (_activeFolderFilter.value == name) {
                _activeFolderFilter.value = null
            }
            repository.deleteFolder(name)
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

    fun setReadingFilter(filter: ReadingColorFilter) {
        viewModelScope.launch { preferencesRepository.setReadingFilter(filter) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setKeepScreenOn(enabled) }
    }

    fun clearCache() {
        runBusyTask {
            repository.clearCache()
            _storageOverview.value = repository.computeStorageOverview(uiState.value.documents)
            _events.emit(WorkspaceEvent.ShowLocalizedMessage(R.string.settings_cache_cleared))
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
