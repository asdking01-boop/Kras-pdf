package com.example.presentation.reader

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.PdfReadAloudController
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.DocumentRepository
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.PageAnnotation
import com.example.domain.model.PdfBookmark
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.PdfLoadError
import com.example.domain.model.PdfMetadataInfo
import com.example.domain.model.ReaderToolMode
import com.example.domain.model.ReaderViewMode
import com.example.domain.model.ReadingColorFilter
import com.example.domain.model.ZoomPreference
import com.example.pdf.PdfInspectionResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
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
    val renderVersion: Int = 0,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val viewMode: ReaderViewMode = ReaderViewMode.CONTINUOUS,
    val zoomScale: Float = 1f,
    val zoomPreference: ZoomPreference = ZoomPreference.FIT_WIDTH,
    val readingFilter: ReadingColorFilter = ReadingColorFilter.NORMAL,
    val rotationDegrees: Int = 0,
    val keepScreenOn: Boolean = false,
    val metadata: PdfMetadataInfo? = null,
    val isLoadingMetadata: Boolean = false,
    val bookmarks: List<PdfBookmark> = emptyList(),
    val loadError: PdfLoadError? = null,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchMatchingPages: List<Int> = emptyList(),
    val currentMatchIndex: Int = 0,
    val extractedPageText: String? = null,
    val isExtractingText: Boolean = false,
    val activeTool: ReaderToolMode = ReaderToolMode.NONE,
    val activeColorArgb: Int = DEFAULT_HIGHLIGHT_COLOR,
    val annotations: List<PageAnnotation> = emptyList(),
    val savedSignatureStrokes: List<List<NormalizedPoint>>? = null,
    val isSavingAnnotations: Boolean = false,
    val isReflowMode: Boolean = false,
    val reflowText: String? = null,
    val isLoadingReflow: Boolean = false,
    val reflowFontSizeSp: Float = 17f,
    val isSpeaking: Boolean = false,
    val snackbarMessage: String? = null
) {
    companion object {
        const val DEFAULT_HIGHLIGHT_COLOR: Int = 0xFFFFEB3B.toInt()
        const val DEFAULT_DRAW_COLOR: Int = 0xFFE53935.toInt()
        const val DEFAULT_TEXT_COLOR: Int = 0xFF1473E6.toInt()
        const val DEFAULT_COMMENT_COLOR: Int = 0xFFF59E0B.toInt()
        const val DEFAULT_SIGN_COLOR: Int = 0xFF0D2340.toInt()
    }
}

class PdfReaderViewModel(
    private val documentId: Long,
    private val initialPageArg: Int,
    private val initialToolArg: ReaderToolMode,
    private val autoStartReadAloudArg: Boolean,
    private val repository: DocumentRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val readAloudController: PdfReadAloudController
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfReaderUiState())
    val uiState: StateFlow<PdfReaderUiState> = _uiState.asStateFlow()

    private var activePassword: String? = null
    private var decryptedTempFile: File? = null

    private var cachedPagesText: List<String>? = null
    private var searchJob: Job? = null
    private var progressSaveJob: Job? = null
    private var prefetchJob: Job? = null
    private var reflowJob: Job? = null
    private var lastPersistedPage: Int = -1
    private var initialActionsApplied: Boolean = false

    init {
        loadDocument()
        observeDocumentBookmarks()
        observeSpeechState()
    }

    private fun observeSpeechState() {
        viewModelScope.launch {
            readAloudController.isSpeaking.collect { speaking ->
                _uiState.update { it.copy(isSpeaking = speaking) }
            }
        }
    }

    private fun observeDocumentBookmarks() {
        viewModelScope.launch {
            repository.observeBookmarksForDocument(documentId).collect { list ->
                _uiState.update { it.copy(bookmarks = list) }
            }
        }
    }

    private fun loadDocument(password: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }

            // Load preferences and Room document record in parallel to shave startup latency
            val (prefs, doc) = coroutineScope {
                val prefsDeferred = async { preferencesRepository.preferencesFlow.first() }
                val docDeferred = async { repository.getDocumentById(documentId) }
                prefsDeferred.await() to docDeferred.await()
            }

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

            // Fast path: let Android's pooled native PdfRenderer open ordinary PDFs immediately.
            // PDFBox metadata inspection is deferred until the user opens Document Info.
            val fastPageCount = if (password == null) {
                repository.pdfEngine.getPageCountFast(file).getOrNull()
            } else null

            if (fastPageCount != null && fastPageCount > 0) {
                val startPage = when {
                    initialPageArg >= 0 -> initialPageArg.coerceIn(0, fastPageCount - 1)
                    else -> doc.lastReadPage.coerceIn(0, fastPageCount - 1)
                }
                lastPersistedPage = startPage

                // Pre-warm a tiny 460px instant preview of startPage (~15-35ms) so Frame 0 shows
                // the page immediately instead of a loading spinner!
                repository.pdfEngine.renderPage(
                    file = file,
                    pageIndex = startPage,
                    targetWidthPx = FAST_PREVIEW_WIDTH_PX,
                    extraRotationDegrees = 0
                )

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        document = doc,
                        renderFile = file,
                        pageCount = fastPageCount,
                        currentPage = startPage,
                        viewMode = prefs.defaultViewMode,
                        zoomPreference = prefs.defaultZoom,
                        readingFilter = prefs.readingFilter,
                        keepScreenOn = prefs.keepScreenOn,
                        metadata = null,
                        loadError = null
                    )
                }
                applyInitialEntryActions()
                // Persist lastOpenedAt asynchronously without blocking UI render
                launch { repository.updateReadingProgress(doc.id, startPage) }
                return@launch
            }

            // Fallback retains PDFBox handling for encrypted, damaged, or unsupported files.
            when (val inspection = repository.pdfEngine.inspectPdf(file, password)) {
                is PdfInspectionResult.Success -> {
                    var targetRenderFile = file
                    if (inspection.metadata.isEncrypted) {
                        val unlockPass = password ?: ""
                        val tempResult = repository.pdfEngine.createDecryptedTempCopy(file, unlockPass)
                        val temp = tempResult.getOrNull()
                        if (temp != null) {
                            decryptedTempFile?.delete()
                            decryptedTempFile = temp
                            targetRenderFile = temp
                            activePassword = unlockPass
                        } else {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    document = doc,
                                    loadError = PdfLoadError.CorruptedOrUnsupported
                                )
                            }
                            return@launch
                        }
                    }
                    val startPage = when {
                        initialPageArg >= 0 -> initialPageArg.coerceIn(0, (inspection.pageCount - 1).coerceAtLeast(0))
                        else -> doc.lastReadPage.coerceIn(0, (inspection.pageCount - 1).coerceAtLeast(0))
                    }
                    lastPersistedPage = startPage
                    repository.pdfEngine.renderPage(
                        file = targetRenderFile,
                        pageIndex = startPage,
                        targetWidthPx = FAST_PREVIEW_WIDTH_PX,
                        extraRotationDegrees = 0
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            document = doc,
                            renderFile = targetRenderFile,
                            pageCount = inspection.pageCount,
                            currentPage = startPage,
                            viewMode = prefs.defaultViewMode,
                            zoomPreference = prefs.defaultZoom,
                            readingFilter = prefs.readingFilter,
                            keepScreenOn = prefs.keepScreenOn,
                            metadata = inspection.metadata,
                            loadError = null
                        )
                    }
                    applyInitialEntryActions()
                    launch { repository.updateReadingProgress(doc.id, startPage) }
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

    private fun applyInitialEntryActions() {
        if (initialActionsApplied) return
        initialActionsApplied = true
        if (initialToolArg != ReaderToolMode.NONE) {
            setActiveTool(initialToolArg)
        }
        if (autoStartReadAloudArg) {
            toggleReadAloud(emptyTextMessage = "")
        }
    }

    fun submitPassword(password: String) {
        loadDocument(password = password)
    }

    fun loadMetadataIfNeeded() {
        val state = _uiState.value
        if (state.metadata != null || state.isLoadingMetadata) return
        val doc = state.document ?: return
        val sourceFile = File(doc.localPath)
        if (!sourceFile.exists()) return
        _uiState.update { it.copy(isLoadingMetadata = true) }
        viewModelScope.launch {
            val result = repository.pdfEngine.inspectPdf(sourceFile, activePassword)
            _uiState.update { current ->
                current.copy(
                    isLoadingMetadata = false,
                    metadata = (result as? PdfInspectionResult.Success)?.metadata ?: current.metadata
                )
            }
        }
    }

    fun getCachedBitmap(pageIndex: Int, targetWidthPx: Int): Bitmap? {
        val file = _uiState.value.renderFile ?: return null
        return repository.pdfEngine.getCachedPageBitmap(
            file = file,
            pageIndex = pageIndex,
            targetWidthPx = targetWidthPx,
            extraRotationDegrees = _uiState.value.rotationDegrees
        )
    }

    fun getBestCachedBitmap(pageIndex: Int, preferredWidthPx: Int): Bitmap? {
        val file = _uiState.value.renderFile ?: return null
        return repository.pdfEngine.getBestCachedPageBitmap(
            file = file,
            pageIndex = pageIndex,
            preferredWidthPx = preferredWidthPx,
            extraRotationDegrees = _uiState.value.rotationDegrees
        )
    }

    fun getCachedAspectRatio(pageIndex: Int): Float? {
        val file = _uiState.value.renderFile ?: return null
        return repository.pdfEngine.getCachedPageAspectRatio(file, pageIndex)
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

    /**
     * Softly prefetches adjacent pages into the LRU cache after scrolling settles (300ms delay)
     * so prefetching NEVER competes with the currently visible page.
     */
    fun prefetchAdjacentPages(pageIndex: Int, targetWidthPx: Int) {
        val file = _uiState.value.renderFile ?: return
        val count = _uiState.value.pageCount
        if (count <= 1) return
        val rotation = _uiState.value.rotationDegrees
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch {
            delay(300)
            val targets = listOf(pageIndex + 1, pageIndex - 1).filter { it in 0 until count }
            for (target in targets) {
                repository.pdfEngine.renderPage(
                    file = file,
                    pageIndex = target,
                    targetWidthPx = targetWidthPx,
                    extraRotationDegrees = rotation
                )
            }
        }
    }

    fun onPageChanged(pageIndex: Int) {
        val clamped = pageIndex.coerceIn(0, (_uiState.value.pageCount - 1).coerceAtLeast(0))
        if (clamped != _uiState.value.currentPage) {
            _uiState.update { it.copy(currentPage = clamped) }
            if (_uiState.value.isReflowMode) {
                loadReflowPageText(clamped)
            }
            val docId = _uiState.value.document?.id ?: return
            // Debounce DB writes while flinging rapidly across many pages
            progressSaveJob?.cancel()
            progressSaveJob = viewModelScope.launch {
                delay(600)
                if (lastPersistedPage != clamped) {
                    lastPersistedPage = clamped
                    repository.updateReadingProgress(docId, clamped)
                }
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

    fun cycleReadingFilter() {
        val next = when (_uiState.value.readingFilter) {
            ReadingColorFilter.NORMAL -> ReadingColorFilter.SEPIA
            ReadingColorFilter.SEPIA -> ReadingColorFilter.NIGHT
            ReadingColorFilter.NIGHT -> ReadingColorFilter.NORMAL
        }
        setReadingFilter(next)
    }

    fun setReadingFilter(filter: ReadingColorFilter) {
        _uiState.update { it.copy(readingFilter = filter) }
        viewModelScope.launch {
            preferencesRepository.setReadingFilter(filter)
        }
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

    // ---- Interactive Annotation Tools ----

    fun setActiveTool(tool: ReaderToolMode) {
        _uiState.update { state ->
            val nextTool = if (state.activeTool == tool) ReaderToolMode.NONE else tool
            val defaultColor = when (nextTool) {
                ReaderToolMode.HIGHLIGHT -> PdfReaderUiState.DEFAULT_HIGHLIGHT_COLOR
                ReaderToolMode.DRAW -> PdfReaderUiState.DEFAULT_DRAW_COLOR
                ReaderToolMode.EDIT_TEXT -> PdfReaderUiState.DEFAULT_TEXT_COLOR
                ReaderToolMode.COMMENT -> PdfReaderUiState.DEFAULT_COMMENT_COLOR
                ReaderToolMode.FILL_SIGN -> PdfReaderUiState.DEFAULT_SIGN_COLOR
                ReaderToolMode.NONE -> state.activeColorArgb
            }
            state.copy(
                activeTool = nextTool,
                activeColorArgb = defaultColor,
                isReflowMode = if (nextTool != ReaderToolMode.NONE) false else state.isReflowMode
            )
        }
    }

    fun setActiveColor(colorArgb: Int) {
        _uiState.update { it.copy(activeColorArgb = colorArgb) }
    }

    fun addAnnotation(annotation: PageAnnotation) {
        _uiState.update { it.copy(annotations = it.annotations + annotation) }
    }

    fun removeAnnotation(annotationId: Long) {
        _uiState.update { it.copy(annotations = it.annotations.filterNot { item -> item.id == annotationId }) }
    }

    fun undoLastAnnotation() {
        _uiState.update { state ->
            if (state.annotations.isEmpty()) state
            else state.copy(annotations = state.annotations.dropLast(1))
        }
    }

    fun setSavedSignature(strokes: List<List<NormalizedPoint>>) {
        _uiState.update { it.copy(savedSignatureStrokes = strokes) }
    }

    fun saveAnnotations(savedMessage: String, errorPrefix: String) {
        val state = _uiState.value
        val doc = state.document ?: return
        val pending = state.annotations
        if (pending.isEmpty() || state.isSavingAnnotations) return

        _uiState.update { it.copy(isSavingAnnotations = true) }
        viewModelScope.launch {
            val result = repository.saveAnnotatedDocument(
                source = doc,
                annotations = pending,
                password = activePassword,
                saveAsCopy = false
            )
            result.onSuccess { updatedDoc ->
                var targetFile = File(updatedDoc.localPath)
                if (activePassword != null) {
                    val temp = repository.pdfEngine.createDecryptedTempCopy(targetFile, activePassword!!).getOrNull()
                    if (temp != null) {
                        decryptedTempFile?.delete()
                        decryptedTempFile = temp
                        targetFile = temp
                    }
                }
                cachedPagesText = null
                // Pre-warm current page preview so re-render after save is completely flash-free
                repository.pdfEngine.renderPage(
                    file = targetFile,
                    pageIndex = _uiState.value.currentPage,
                    targetWidthPx = FAST_PREVIEW_WIDTH_PX,
                    extraRotationDegrees = _uiState.value.rotationDegrees
                )
                _uiState.update { cur ->
                    cur.copy(
                        document = updatedDoc,
                        renderFile = targetFile,
                        renderVersion = cur.renderVersion + 1,
                        annotations = emptyList(),
                        activeTool = ReaderToolMode.NONE,
                        isSavingAnnotations = false,
                        snackbarMessage = savedMessage
                    )
                }
            }.onFailure { err ->
                _uiState.update { cur ->
                    cur.copy(
                        isSavingAnnotations = false,
                        snackbarMessage = "$errorPrefix: ${err.localizedMessage ?: "Error"}"
                    )
                }
            }
        }
    }

    // ---- Read Aloud (Native Android TextToSpeech) ----

    fun toggleReadAloud(emptyTextMessage: String) {
        if (readAloudController.isSpeaking.value) {
            readAloudController.stop()
            return
        }
        val file = _uiState.value.renderFile ?: return
        val page = _uiState.value.currentPage
        viewModelScope.launch {
            val text = cachedPagesText?.getOrNull(page)?.trim()
                ?: repository.pdfEngine.extractPageText(file, page, activePassword).getOrDefault("").trim()
            if (text.isBlank()) {
                if (emptyTextMessage.isNotBlank()) {
                    _uiState.update { it.copy(snackbarMessage = emptyTextMessage) }
                }
            } else {
                readAloudController.speak(text)
            }
        }
    }

    // ---- Liquid / Text Reflow Reading Mode ----

    fun toggleReflowMode() {
        val nextEnabled = !_uiState.value.isReflowMode
        _uiState.update {
            it.copy(
                isReflowMode = nextEnabled,
                activeTool = if (nextEnabled) ReaderToolMode.NONE else it.activeTool
            )
        }
        if (nextEnabled) {
            loadReflowPageText(_uiState.value.currentPage)
        }
    }

    fun adjustReflowFontSize(deltaSp: Float) {
        _uiState.update {
            it.copy(reflowFontSizeSp = (it.reflowFontSizeSp + deltaSp).coerceIn(13f, 28f))
        }
    }

    private fun loadReflowPageText(pageIndex: Int) {
        val file = _uiState.value.renderFile ?: return
        cachedPagesText?.getOrNull(pageIndex)?.let { cached ->
            _uiState.update { it.copy(isLoadingReflow = false, reflowText = cached.trim()) }
            return
        }
        reflowJob?.cancel()
        _uiState.update { it.copy(isLoadingReflow = true) }
        reflowJob = viewModelScope.launch {
            val text = repository.pdfEngine.extractPageText(file, pageIndex, activePassword).getOrDefault("").trim()
            _uiState.update { it.copy(isLoadingReflow = false, reflowText = text) }
        }
    }

    // ---- Search & Text Extraction ----

    fun searchText(query: String, onFirstMatch: (Int) -> Unit = {}) {
        val cleanQuery = query.trim()
        val file = _uiState.value.renderFile ?: return
        if (cleanQuery.isEmpty()) {
            clearSearch()
            return
        }
        searchJob?.cancel()
        _uiState.update { it.copy(searchQuery = cleanQuery, isSearching = true) }
        searchJob = viewModelScope.launch {
            val pagesText = cachedPagesText ?: run {
                val extracted = repository.pdfEngine.extractAllPagesText(file, activePassword).getOrNull()
                if (extracted != null) {
                    cachedPagesText = extracted
                }
                extracted
            }

            val matches = if (pagesText != null) {
                pagesText.mapIndexedNotNull { idx, text ->
                    if (text.contains(cleanQuery, ignoreCase = true)) idx else null
                }
            } else {
                repository.pdfEngine.searchInPdf(file, cleanQuery, activePassword).getOrDefault(emptyList())
            }

            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchMatchingPages = matches,
                    currentMatchIndex = 0
                )
            }
            matches.firstOrNull()?.let { onFirstMatch(it) }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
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
        cachedPagesText?.getOrNull(page)?.let { cached ->
            _uiState.update { it.copy(isExtractingText = false, extractedPageText = cached.trim()) }
            return
        }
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

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(bookmarkId)
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        readAloudController.stop()
        progressSaveJob?.cancel()
        prefetchJob?.cancel()
        searchJob?.cancel()
        reflowJob?.cancel()

        val docId = _uiState.value.document?.id
        val currentPage = _uiState.value.currentPage
        val renderPath = _uiState.value.renderFile?.absolutePath
        val tempToDelete = decryptedTempFile
        decryptedTempFile = null
        activePassword = null
        cachedPagesText = null

        cleanupScope.launch {
            if (docId != null && currentPage != lastPersistedPage) {
                runCatching { repository.updateReadingProgress(docId, currentPage) }
            }
            if (renderPath != null) {
                runCatching { repository.pdfEngine.closeActiveRenderer(onlyIfPathMatches = renderPath) }
            }
            runCatching { tempToDelete?.delete() }
        }
    }

    companion object {
        const val FAST_PREVIEW_WIDTH_PX = 460
        private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun factory(
            documentId: Long,
            initialPage: Int,
            initialTool: ReaderToolMode = ReaderToolMode.NONE,
            autoStartReadAloud: Boolean = false,
            repository: DocumentRepository,
            preferencesRepository: UserPreferencesRepository,
            readAloudController: PdfReadAloudController
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PdfReaderViewModel(
                    documentId = documentId,
                    initialPageArg = initialPage,
                    initialToolArg = initialTool,
                    autoStartReadAloudArg = autoStartReadAloud,
                    repository = repository,
                    preferencesRepository = preferencesRepository,
                    readAloudController = readAloudController
                ) as T
            }
        }
    }
}
