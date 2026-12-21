package com.example.presentation.reader

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.DocumentRepository
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.PdfLoadError
import com.example.domain.model.PdfMetadataInfo
import com.example.domain.model.ReaderViewMode
import com.example.domain.model.ZoomPreference
import com.example.pdf.PdfInspectionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class PdfReaderUiState(
    val isLoading: Boolean = true,
    val document: PdfDocumentItem? = null,
    val renderFile: File? = null,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val viewMode: ReaderViewMode = ReaderViewMode.CONTINUOUS,
    val zoomScale: Float = 1f,
    val zoomPreference: ZoomPreference = ZoomPreference.FIT_WIDTH,
    val rotationDegrees: Int = 0,
    val keepScreenOn: Boolean = false,
    val metadata: PdfMetadataInfo? = null,
    val loadError: PdfLoadError? = null,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchMatchingPages: List<Int> = emptyList(),
    val currentMatchIndex: Int = 0,
    val extractedPageText: String? = null,
    val isExtractingText: Boolean = false,
    val snackbarMessage: String? = null
)

class PdfReaderViewModel(
    private val documentId: Long,
    private val initialPageArg: Int,
    private val repository: DocumentRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfReaderUiState())
    val uiState: StateFlow<PdfReaderUiState> = _uiState.asStateFlow()

    private var activePassword: String? = null
    private var decryptedTempFile: File? = null

    init {
        loadDocument()
    }

    private fun loadDocument(password: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            val prefs = preferencesRepository.preferencesFlow.first()
            val doc = repository.getDocumentById(documentId)
            if (doc == null) {
                _uiState.update { it.copy(isLoading = false, loadError = PdfLoadError.FileNotFound) }
                return@launch
            }
            val file = File(doc.localPath)
            if (!file.exists()) {
                _uiState.update {
                    it.copy(isLoading = false, document = doc, loadError = PdfLoadError.FileNotFound)
                }
                return@launch
            }

            // Fast path: let Android's native renderer open ordinary PDFs immediately.
            // PDFBox metadata inspection is intentionally moved off the first-paint path.
            val fastPageCount = if (password == null) {
                repository.pdfEngine.getPageCountFast(file).getOrNull()
            } else null

            if (fastPageCount != null && fastPageCount > 0) {
                val startPage = when {
                    initialPageArg >= 0 -> initialPageArg.coerceIn(0, fastPageCount - 1)
                    else -> doc.lastReadPage.coerceIn(0, fastPageCount - 1)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        document = doc,
                        renderFile = file,
                        pageCount = fastPageCount,
                        currentPage = startPage,
                        viewMode = prefs.defaultViewMode,
                        zoomPreference = prefs.defaultZoom,
                        keepScreenOn = prefs.keepScreenOn,
                        metadata = null,
                        loadError = null
                    )
                }
                repository.updateReadingProgress(doc.id, startPage)

                // Populate title/author/version details after the first page can already render.
                launch {
                    when (val inspection = repository.pdfEngine.inspectPdf(file)) {
                        is PdfInspectionResult.Success -> {
                            _uiState.update { state ->
                                if (state.document?.id == doc.id && state.renderFile == file) {
                                    state.copy(metadata = inspection.metadata)
                                } else state
                            }
                        }
                        else -> Unit
                    }
                }
                return@launch
            }

            // Fallback retains PDFBox handling for encrypted, damaged, or unsupported files.
            when (val inspection = repository.pdfEngine.inspectPdf(file, password)) {
                is PdfInspectionResult.Success -> {
                    var targetRenderFile = file
                    if (inspection.metadata.isEncrypted && password != null) {
                        val tempResult = repository.pdfEngine.createDecryptedTempCopy(file, password)
                        val temp = tempResult.getOrNull()
                        if (temp != null) {
                            decryptedTempFile?.delete()
                            decryptedTempFile = temp
                            targetRenderFile = temp
                            activePassword = password
                        }
                    }
                    val startPage = when {
                        initialPageArg >= 0 -> initialPageArg.coerceIn(0, (inspection.pageCount - 1).coerceAtLeast(0))
                        else -> doc.lastReadPage.coerceIn(0, (inspection.pageCount - 1).coerceAtLeast(0))
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            document = doc,
                            renderFile = targetRenderFile,
                            pageCount = inspection.pageCount,
                            currentPage = startPage,
                            viewMode = prefs.defaultViewMode,
                            zoomPreference = prefs.defaultZoom,
                            keepScreenOn = prefs.keepScreenOn,
                            metadata = inspection.metadata,
                            loadError = null
                        )
                    }
                    repository.updateReadingProgress(doc.id, startPage)
                }
                is PdfInspectionResult.PasswordRequired -> {
                    _uiState.update {
                        it.copy(isLoading = false, document = doc, loadError = PdfLoadError.PasswordRequired)
                    }
                }
                is PdfInspectionResult.WrongPassword -> {
                    _uiState.update {
                        it.copy(isLoading = false, document = doc, loadError = PdfLoadError.WrongPassword)
                    }
                }
                is PdfInspectionResult.FileNotFound -> {
                    _uiState.update {
                        it.copy(isLoading = false, document = doc, loadError = PdfLoadError.FileNotFound)
                    }
                }
                is PdfInspectionResult.Error -> {
                    _uiState.update {
                        it.copy(isLoading = false, document = doc, loadError = PdfLoadError.CorruptedOrUnsupported)
                    }
                }
            }
        }
    }

    fun submitPassword(password: String) {
        loadDocument(password = password)
    }

    suspend fun renderPageBitmap(pageIndex: Int, targetWidthPx: Int): Result<Bitmap> {
        val file = _uiState.value.renderFile ?: return Result.failure(IllegalStateException("No render file"))
        return repository.pdfEngine.renderPage(
            file = file,
            pageIndex = pageIndex,
            targetWidthPx = targetWidthPx,
            extraRotationDegrees = _uiState.value.rotationDegrees
        )
    }

    fun onPageChanged(pageIndex: Int) {
        val clamped = pageIndex.coerceIn(0, (_uiState.value.pageCount - 1).coerceAtLeast(0))
        if (clamped != _uiState.value.currentPage) {
            _uiState.update { it.copy(currentPage = clamped) }
            val docId = _uiState.value.document?.id ?: return
            viewModelScope.launch {
                repository.updateReadingProgress(docId, clamped)
            }
        }
    }

    fun toggleViewMode() {
        _uiState.update { state ->
            val next = if (state.viewMode == ReaderViewMode.CONTINUOUS) {
                ReaderViewMode.SINGLE_PAGE
            } else {
                ReaderViewMode.CONTINUOUS
            }
            state.copy(viewMode = next, zoomScale = 1f)
        }
    }

    fun setZoomScale(scale: Float) {
        _uiState.update { it.copy(zoomScale = scale.coerceIn(0.75f, 4.0f)) }
    }

    fun zoomIn() = setZoomScale(_uiState.value.zoomScale + 0.35f)
    fun zoomOut() = setZoomScale(_uiState.value.zoomScale - 0.35f)

    fun setZoomFit(preference: ZoomPreference) {
        _uiState.update { it.copy(zoomPreference = preference, zoomScale = 1f) }
    }

    fun rotateViewClockwise() {
        _uiState.update { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) }
    }

    fun toggleFavorite() {
        val doc = _uiState.value.document ?: return
        val nextFav = !doc.isFavorite
        viewModelScope.launch {
            repository.toggleFavorite(doc.id, nextFav)
            _uiState.update { it.copy(document = doc.copy(isFavorite = nextFav)) }
        }
    }

    fun searchText(query: String) {
        val file = _uiState.value.renderFile ?: return
        _uiState.update { it.copy(searchQuery = query, isSearching = true) }
        viewModelScope.launch {
            val result = repository.pdfEngine.searchInPdf(file, query, activePassword)
            val matches = result.getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchMatchingPages = matches,
                    currentMatchIndex = 0
                )
            }
        }
    }

    fun clearSearch() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                isSearching = false,
                searchMatchingPages = emptyList(),
                currentMatchIndex = 0
            )
        }
    }

    fun nextSearchMatch(): Int? {
        val matches = _uiState.value.searchMatchingPages
        if (matches.isEmpty()) return null
        val nextIdx = (_uiState.value.currentMatchIndex + 1) % matches.size
        _uiState.update { it.copy(currentMatchIndex = nextIdx) }
        return matches[nextIdx]
    }

    fun previousSearchMatch(): Int? {
        val matches = _uiState.value.searchMatchingPages
        if (matches.isEmpty()) return null
        val prevIdx = if (_uiState.value.currentMatchIndex - 1 < 0) matches.lastIndex else _uiState.value.currentMatchIndex - 1
        _uiState.update { it.copy(currentMatchIndex = prevIdx) }
        return matches[prevIdx]
    }

    fun extractCurrentPageText() {
        val file = _uiState.value.renderFile ?: return
        val page = _uiState.value.currentPage
        _uiState.update { it.copy(isExtractingText = true, extractedPageText = null) }
        viewModelScope.launch {
            val text = repository.pdfEngine.extractPageText(file, page, activePassword).getOrDefault("")
            _uiState.update { it.copy(isExtractingText = false, extractedPageText = text) }
        }
    }

    fun dismissExtractedText() {
        _uiState.update { it.copy(extractedPageText = null, isExtractingText = false) }
    }

    fun addBookmark(label: String, note: String, savedMessage: String) {
        val doc = _uiState.value.document ?: return
        val page = _uiState.value.currentPage
        viewModelScope.launch {
            repository.addBookmark(
                documentId = doc.id,
                documentName = doc.displayName,
                pageIndex = page,
                label = label,
                note = note
            )
            _uiState.update { it.copy(snackbarMessage = savedMessage) }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        decryptedTempFile?.delete()
        decryptedTempFile = null
        activePassword = null
    }

    companion object {
        fun factory(
            documentId: Long,
            initialPage: Int,
            repository: DocumentRepository,
            preferencesRepository: UserPreferencesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PdfReaderViewModel(documentId, initialPage, repository, preferencesRepository) as T
            }
        }
    }
}
