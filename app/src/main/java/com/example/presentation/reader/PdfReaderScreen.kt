package com.example.presentation.reader

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.FileFormatters
import com.example.core.PdfShareAndPrint
import com.example.domain.model.PdfLoadError
import com.example.domain.model.ReaderViewMode
import com.example.domain.model.ZoomPreference
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KrasGoldStar
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun PdfReaderScreen(
    viewModel: PdfReaderViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var chromeVisible by remember { mutableStateOf(true) }
    var searchBarOpen by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    // Honor Keep Screen On preference
    DisposableEffect(uiState.keepScreenOn) {
        val window = (context as? Activity)?.window
        if (uiState.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(
        initialPage = uiState.currentPage.coerceAtLeast(0),
        pageCount = { uiState.pageCount.coerceAtLeast(1) }
    )

    // Jump to initial restored/bookmarked page once document finishes loading
    LaunchedEffect(uiState.renderFile, uiState.pageCount) {
        if (uiState.pageCount > 0) {
            val target = uiState.currentPage.coerceIn(0, uiState.pageCount - 1)
            listState.scrollToItem(target)
            if (pagerState.currentPage != target) {
                pagerState.scrollToPage(target)
            }
        }
    }

    // Track continuous scroll page
    LaunchedEffect(listState, uiState.viewMode, uiState.pageCount) {
        if (uiState.viewMode == ReaderViewMode.CONTINUOUS && uiState.pageCount > 0) {
            snapshotFlow { listState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .collect { index -> viewModel.onPageChanged(index) }
        }
    }

    // Track single-page pager index
    LaunchedEffect(pagerState, uiState.viewMode, uiState.pageCount) {
        if (uiState.viewMode == ReaderViewMode.SINGLE_PAGE && uiState.pageCount > 0) {
            snapshotFlow { pagerState.currentPage }
                .distinctUntilChanged()
                .collect { page -> viewModel.onPageChanged(page) }
        }
    }

    fun jumpToPage(pageIndex: Int) {
        val target = pageIndex.coerceIn(0, (uiState.pageCount - 1).coerceAtLeast(0))
        viewModel.onPageChanged(target)
        scope.launch {
            if (uiState.viewMode == ReaderViewMode.CONTINUOUS) {
                listState.animateScrollToItem(target)
            } else {
                pagerState.animateScrollToPage(target)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                uiState.loadError is PdfLoadError.PasswordRequired || uiState.loadError is PdfLoadError.WrongPassword -> {
                    PasswordUnlockView(
                        isWrongPassword = uiState.loadError is PdfLoadError.WrongPassword,
                        onSubmit = { viewModel.submitPassword(it) },
                        onBack = onNavigateBack
                    )
                }

                uiState.loadError != null -> {
                    ReaderErrorView(
                        error = uiState.loadError!!,
                        onBack = onNavigateBack
                    )
                }

                uiState.pageCount > 0 -> {
                    var panOffset by remember { mutableStateOf(Offset.Zero) }
                    val scale = uiState.zoomScale

                    LaunchedEffect(scale) {
                        if (scale <= 1.01f) panOffset = Offset.Zero
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { chromeVisible = !chromeVisible },
                                    onDoubleTap = {
                                        if (uiState.zoomScale > 1.2f) {
                                            viewModel.setZoomScale(1f)
                                        } else {
                                            viewModel.setZoomScale(2.0f)
                                        }
                                    }
                                )
                            }
                            .pointerInput(uiState.viewMode) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    if (zoom != 1f) {
                                        viewModel.setZoomScale(uiState.zoomScale * zoom)
                                    }
                                    if (uiState.zoomScale > 1.05f) {
                                        panOffset += pan
                                    }
                                }
                            }
                    ) {
                        val density = LocalDensity.current
                        val renderWidthPx = remember(maxWidth, scale) {
                            with(density) { (maxWidth.toPx() * scale.coerceAtMost(2.2f)).toInt() }
                        }

                        if (uiState.viewMode == ReaderViewMode.CONTINUOUS) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = panOffset.x,
                                        translationY = panOffset.y
                                    ),
                                contentPadding = PaddingValues(
                                    top = 84.dp,
                                    bottom = 110.dp,
                                    start = if (uiState.zoomPreference == ZoomPreference.FIT_PAGE) 24.dp else 8.dp,
                                    end = if (uiState.zoomPreference == ZoomPreference.FIT_PAGE) 24.dp else 8.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(uiState.pageCount, key = { "pdf_page_${it}_${uiState.rotationDegrees}" }) { pageIdx ->
                                    val isSearchHit = pageIdx in uiState.searchMatchingPages
                                    PdfPageItem(
                                        pageIndex = pageIdx,
                                        totalPages = uiState.pageCount,
                                        renderWidthPx = renderWidthPx,
                                        rotationDegrees = uiState.rotationDegrees,
                                        isSearchHit = isSearchHit,
                                        renderPage = { w -> viewModel.renderPageBitmap(pageIdx, w) }
                                    )
                                }
                            }
                        } else {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = panOffset.x,
                                        translationY = panOffset.y
                                    ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 84.dp)
                            ) { pageIdx ->
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PdfPageItem(
                                        pageIndex = pageIdx,
                                        totalPages = uiState.pageCount,
                                        renderWidthPx = renderWidthPx,
                                        rotationDegrees = uiState.rotationDegrees,
                                        isSearchHit = pageIdx in uiState.searchMatchingPages,
                                        renderPage = { w -> viewModel.renderPageBitmap(pageIdx, w) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact Floating Top Toolbar
            AnimatedVisibility(
                visible = chromeVisible && uiState.loadError == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.testTag("reader_back_btn")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = context.getString(R.string.action_back)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = uiState.document?.displayName ?: "",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (uiState.pageCount > 0) {
                                    Text(
                                        text = context.getString(
                                            R.string.reader_page_indicator,
                                            uiState.currentPage + 1,
                                            uiState.pageCount
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            IconButton(
                                onClick = { searchBarOpen = !searchBarOpen },
                                modifier = Modifier.testTag("reader_search_btn")
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = context.getString(R.string.action_search))
                            }

                            IconButton(
                                onClick = { showBookmarkDialog = true },
                                modifier = Modifier.testTag("reader_bookmark_btn")
                            ) {
                                Icon(Icons.Filled.BookmarkAdd, contentDescription = context.getString(R.string.reader_bookmark_add))
                            }

                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier.testTag("reader_more_btn")
                                ) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = context.getString(R.string.action_more_options))
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                context.getString(
                                                    if (uiState.viewMode == ReaderViewMode.CONTINUOUS) R.string.reader_mode_single
                                                    else R.string.reader_mode_continuous
                                                )
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (uiState.viewMode == ReaderViewMode.CONTINUOUS) Icons.Filled.ViewCarousel
                                                else Icons.Filled.ViewDay,
                                                null
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.toggleViewMode()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.reader_copy_page_text)) },
                                        leadingIcon = { Icon(Icons.Filled.TextFields, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.extractCurrentPageText()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.reader_rotate)) },
                                        leadingIcon = { Icon(Icons.Filled.RotateRight, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.rotateViewClockwise()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.action_favorite)) },
                                        leadingIcon = {
                                            Icon(
                                                if (uiState.document?.isFavorite == true) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                null,
                                                tint = if (uiState.document?.isFavorite == true) KrasGoldStar else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.toggleFavorite()
                                        }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.action_share)) },
                                        leadingIcon = { Icon(Icons.Filled.Share, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            uiState.document?.let { doc ->
                                                PdfShareAndPrint.sharePdf(context, File(doc.localPath), doc.displayName)
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.action_print)) },
                                        leadingIcon = { Icon(Icons.Filled.Print, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            uiState.document?.let { doc ->
                                                PdfShareAndPrint.printPdf(context, File(doc.localPath), doc.displayName)
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.action_info)) },
                                        leadingIcon = { Icon(Icons.Filled.Info, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showInfoDialog = true
                                        }
                                    )
                                }
                            }
                        }

                        // Expandable In-PDF Search Bar
                        AnimatedVisibility(visible = searchBarOpen) {
                            var localQuery by remember { mutableStateOf(uiState.searchQuery) }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = localQuery,
                                        onValueChange = { localQuery = it },
                                        placeholder = { Text(context.getString(R.string.reader_search_hint)) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Button(
                                        onClick = { viewModel.searchText(localQuery) },
                                        enabled = localQuery.isNotBlank() && !uiState.isSearching
                                    ) {
                                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            localQuery = ""
                                            viewModel.clearSearch()
                                            searchBarOpen = false
                                        }
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = context.getString(R.string.action_clear_search))
                                    }
                                }
                                if (uiState.searchQuery.isNotBlank() && !uiState.isSearching) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (uiState.searchMatchingPages.isEmpty()) {
                                                context.getString(R.string.reader_search_no_match)
                                            } else {
                                                context.getString(R.string.reader_search_matches, uiState.searchMatchingPages.size)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (uiState.searchMatchingPages.isNotEmpty()) {
                                            Row {
                                                IconButton(onClick = {
                                                    viewModel.previousSearchMatch()?.let { jumpToPage(it) }
                                                }) {
                                                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous match")
                                                }
                                                IconButton(onClick = {
                                                    viewModel.nextSearchMatch()?.let { jumpToPage(it) }
                                                }) {
                                                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next match")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compact Bottom Reading Control Bar (Zoom, Fit, Mode, Page Scrubber)
            AnimatedVisibility(
                visible = chromeVisible && uiState.loadError == null && uiState.pageCount > 0,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        if (uiState.pageCount > 1) {
                            var sliderVal by remember(uiState.currentPage) {
                                mutableFloatStateOf(uiState.currentPage.toFloat())
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${uiState.currentPage + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Slider(
                                    value = sliderVal,
                                    onValueChange = { sliderVal = it },
                                    onValueChangeFinished = { jumpToPage(sliderVal.toInt()) },
                                    valueRange = 0f..(uiState.pageCount - 1).toFloat(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp)
                                )
                                Text(
                                    text = "${uiState.pageCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.zoomOut() }) {
                                Icon(Icons.Filled.ZoomOut, contentDescription = context.getString(R.string.reader_zoom_out))
                            }
                            Text(
                                text = "${(uiState.zoomScale * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(onClick = { viewModel.zoomIn() }) {
                                Icon(Icons.Filled.ZoomIn, contentDescription = context.getString(R.string.reader_zoom_in))
                            }
                            IconButton(
                                onClick = {
                                    val next = if (uiState.zoomPreference == ZoomPreference.FIT_WIDTH) {
                                        ZoomPreference.FIT_PAGE
                                    } else {
                                        ZoomPreference.FIT_WIDTH
                                    }
                                    viewModel.setZoomFit(next)
                                }
                            ) {
                                Icon(Icons.Filled.FitScreen, contentDescription = context.getString(R.string.reader_zoom_fit_page))
                            }
                            IconButton(onClick = { viewModel.toggleViewMode() }) {
                                Icon(
                                    imageVector = if (uiState.viewMode == ReaderViewMode.CONTINUOUS) Icons.Filled.ViewCarousel else Icons.Filled.ViewDay,
                                    contentDescription = context.getString(R.string.reader_mode_single)
                                )
                            }
                            IconButton(onClick = { viewModel.rotateViewClockwise() }) {
                                Icon(Icons.Filled.RotateRight, contentDescription = context.getString(R.string.reader_rotate))
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Bookmark Dialog
    if (showBookmarkDialog) {
        var label by remember { mutableStateOf("Page ${uiState.currentPage + 1}") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            title = { Text(context.getString(R.string.reader_bookmark_add)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text(context.getString(R.string.reader_bookmark_label_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(context.getString(R.string.reader_bookmark_note_hint)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addBookmark(
                        label = label,
                        note = note,
                        savedMessage = context.getString(R.string.msg_bookmark_saved, uiState.currentPage + 1)
                    )
                    showBookmarkDialog = false
                }) {
                    Text(context.getString(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) {
                    Text(context.getString(R.string.action_cancel))
                }
            }
        )
    }

    // Extracted Page Text Dialog
    if (uiState.isExtractingText || uiState.extractedPageText != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissExtractedText() },
            title = {
                Text("${context.getString(R.string.reader_copy_page_text)} (${uiState.currentPage + 1})")
            },
            text = {
                if (uiState.isExtractingText) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    val textContent = uiState.extractedPageText.orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (textContent.isBlank()) {
                            Text(
                                text = context.getString(R.string.pdf_to_text_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            SelectionContainer {
                                Text(
                                    text = textContent,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                val textContent = uiState.extractedPageText.orEmpty()
                if (textContent.isNotBlank()) {
                    Button(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("PDF Text", textContent))
                        viewModel.dismissExtractedText()
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(context.getString(R.string.action_copy))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissExtractedText() }) {
                    Text(context.getString(R.string.action_cancel))
                }
            }
        )
    }

    // Document Info Dialog
    if (showInfoDialog) {
        val meta = uiState.metadata
        val unknown = context.getString(R.string.reader_info_unknown)
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text(context.getString(R.string.reader_info_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoRow(context.getString(R.string.reader_info_file_name), meta?.fileName ?: uiState.document?.displayName ?: unknown)
                    InfoRow(context.getString(R.string.reader_info_pages), "${meta?.pageCount ?: uiState.pageCount}")
                    InfoRow(context.getString(R.string.reader_info_size), FileFormatters.formatFileSize(meta?.fileSizeBytes ?: 0L))
                    InfoRow(context.getString(R.string.reader_info_pdf_title), meta?.title ?: unknown)
                    InfoRow(context.getString(R.string.reader_info_author), meta?.author ?: unknown)
                    InfoRow(context.getString(R.string.reader_info_creator), meta?.creator ?: unknown)
                    InfoRow(context.getString(R.string.reader_info_version), meta?.pdfVersion ?: unknown)
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text(context.getString(R.string.action_confirm))
                }
            }
        )
    }
}

@Composable
private fun PdfPageItem(
    pageIndex: Int,
    totalPages: Int,
    renderWidthPx: Int,
    rotationDegrees: Int,
    isSearchHit: Boolean,
    renderPage: suspend (Int) -> Result<Bitmap>
) {
    val context = LocalContext.current
    var bitmap by remember(pageIndex, renderWidthPx, rotationDegrees) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(pageIndex, renderWidthPx, rotationDegrees) { mutableStateOf(false) }

    LaunchedEffect(pageIndex, renderWidthPx, rotationDegrees) {
        failed = false
        val res = renderPage(renderWidthPx)
        res.onSuccess { bmp -> bitmap = bmp }
            .onFailure { failed = true }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = if (isSearchHit) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val bmp = bitmap
            when {
                bmp != null && !bmp.isRecycled -> {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Page ${pageIndex + 1} of $totalPages",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                failed -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.707f)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = context.getString(R.string.error_render_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.707f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (isSearchHit) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "${pageIndex + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PasswordUnlockView(
    isWrongPassword: Boolean,
    onSubmit: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = context.getString(R.string.reader_password_required),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = context.getString(R.string.reader_password_desc),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(context.getString(R.string.reader_password_hint)) },
            visualTransformation = PasswordVisualTransformation(),
            isError = isWrongPassword,
            supportingText = if (isWrongPassword) {
                { Text(context.getString(R.string.error_wrong_password)) }
            } else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onBack) {
                Text(context.getString(R.string.action_cancel))
            }
            Button(
                onClick = { onSubmit(password) },
                enabled = password.isNotEmpty()
            ) {
                Text(context.getString(R.string.action_unlock))
            }
        }
    }
}

@Composable
private fun ReaderErrorView(
    error: PdfLoadError,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val message = when (error) {
        PdfLoadError.FileNotFound -> context.getString(R.string.error_file_not_found)
        PdfLoadError.CorruptedOrUnsupported -> context.getString(R.string.error_corrupted_pdf)
        is PdfLoadError.General -> error.message
        else -> context.getString(R.string.error_corrupted_pdf)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(onClick = onBack) {
            Text(context.getString(R.string.action_back))
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
