package com.example.presentation.reader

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.FileFormatters
import com.example.core.PdfShareAndPrint
import com.example.core.findActivity
import com.example.domain.model.PdfBookmark
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.PdfLoadError
import com.example.domain.model.ReaderViewMode
import com.example.domain.model.ReadingColorFilter
import com.example.domain.model.ZoomPreference
import com.example.ui.icons.KrasIcons
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KrasGoldStar
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private val SepiaColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.95f, 0.04f, 0.01f, 0f, 0f,
            0.03f, 0.90f, 0.01f, 0f, -4f,
            0.02f, 0.03f, 0.76f, 0f, -10f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

// Smart inverted night matrix: turns blinding white paper into soft charcoal #181B20 and black text into warm off-white
private val NightColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -0.86f, 0f, 0f, 0f, 240f,
            0f, -0.86f, 0f, 0f, 242f,
            0f, 0f, -0.84f, 0f, 244f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    viewModel: PdfReaderViewModel,
    onNavigateBack: () -> Unit,
    onExportDocument: (PdfDocumentItem) -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var chromeVisible by remember { mutableStateOf(true) }
    var searchBarOpen by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showNavigatorDialog by remember { mutableStateOf(false) }

    // Honor Keep Screen On preference using findActivity() so localized ContextWrapper still finds Activity.window
    DisposableEffect(uiState.keepScreenOn, context) {
        val window = context.findActivity()?.window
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

    var pendingJump by remember { mutableStateOf<Pair<Int, Long>?>(null) }

    fun jumpToPage(pageIndex: Int) {
        val target = pageIndex.coerceIn(0, (uiState.pageCount - 1).coerceAtLeast(0))
        viewModel.onPageChanged(target)
        pendingJump = target to System.nanoTime()
    }

    val activeColorFilter = when (uiState.readingFilter) {
        ReadingColorFilter.NORMAL -> null
        ReadingColorFilter.SEPIA -> SepiaColorFilter
        ReadingColorFilter.NIGHT -> NightColorFilter
    }

    val readerCanvasBackground = when (uiState.readingFilter) {
        ReadingColorFilter.NIGHT -> Color(0xFF0E1014)
        ReadingColorFilter.SEPIA -> Color(0xFFE7DFD0)
        ReadingColorFilter.NORMAL -> MaterialTheme.colorScheme.surfaceVariant
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = readerCanvasBackground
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
                    // Initialize listState & pagerState ONLY once document is loaded at its exact startPage,
                    // preventing wasted Page-0 rendering when resuming a multi-page PDF on page N!
                    androidx.compose.runtime.key(uiState.renderFile) {
                        val initialTarget = remember(uiState.renderFile) {
                            uiState.currentPage.coerceIn(0, (uiState.pageCount - 1).coerceAtLeast(0))
                        }
                        val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialTarget)
                        val pagerState = rememberPagerState(
                            initialPage = initialTarget,
                            pageCount = { uiState.pageCount.coerceAtLeast(1) }
                        )

                        // Sync scroll position when toggling Continuous <-> Single Page
                        LaunchedEffect(uiState.viewMode) {
                            val target = uiState.currentPage.coerceIn(0, uiState.pageCount - 1)
                            if (uiState.viewMode == ReaderViewMode.CONTINUOUS) {
                                listState.scrollToItem(target)
                            } else if (pagerState.currentPage != target) {
                                pagerState.scrollToPage(target)
                            }
                        }

                        // Execute explicit jump requests (search hit, slider, Go-to-Page, bookmark)
                        LaunchedEffect(pendingJump) {
                            val jump = pendingJump ?: return@LaunchedEffect
                            val target = jump.first.coerceIn(0, uiState.pageCount - 1)
                            if (uiState.viewMode == ReaderViewMode.CONTINUOUS) {
                                listState.scrollToItem(target)
                            } else {
                                pagerState.scrollToPage(target)
                            }
                        }

                        // Track continuous scroll page
                        LaunchedEffect(listState, uiState.viewMode, uiState.pageCount) {
                            if (uiState.viewMode == ReaderViewMode.CONTINUOUS) {
                                snapshotFlow { listState.firstVisibleItemIndex }
                                    .distinctUntilChanged()
                                    .collect { index -> viewModel.onPageChanged(index) }
                            }
                        }

                        // Track single-page pager index
                        LaunchedEffect(pagerState, uiState.viewMode, uiState.pageCount) {
                            if (uiState.viewMode == ReaderViewMode.SINGLE_PAGE) {
                                snapshotFlow { pagerState.currentPage }
                                    .distinctUntilChanged()
                                    .collect { page -> viewModel.onPageChanged(page) }
                            }
                        }

                        var panOffset by remember { mutableStateOf(Offset.Zero) }
                        val scale = uiState.zoomScale
                        val currentScaleState by rememberUpdatedState(scale)

                        LaunchedEffect(scale) {
                            if (scale <= 1.02f) panOffset = Offset.Zero
                        }

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { chromeVisible = !chromeVisible },
                                        onDoubleTap = {
                                            if (currentScaleState > 1.2f) {
                                                viewModel.setZoomScale(1f)
                                                panOffset = Offset.Zero
                                            } else {
                                                viewModel.setZoomScale(2.0f)
                                            }
                                        }
                                    )
                                }
                                .pointerInput(uiState.viewMode, uiState.pageCount) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        do {
                                            val event = awaitPointerEvent()
                                            val pressedCount = event.changes.count { it.pressed }
                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()

                                            if (pressedCount >= 2 && abs(zoomChange - 1f) > 0.004f) {
                                                val nextScale = (currentScaleState * zoomChange).coerceIn(0.75f, 4.0f)
                                                viewModel.setZoomScale(nextScale)
                                                val maxX = ((size.width * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                                val maxY = ((size.height * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                                panOffset = Offset(
                                                    x = (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                                    y = (panOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                                )
                                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                            } else if (currentScaleState > 1.02f && panChange != Offset.Zero) {
                                                val maxX = ((size.width * (currentScaleState - 1f)) / 2f).coerceAtLeast(0f)
                                                val maxY = ((size.height * (currentScaleState - 1f)) / 2f).coerceAtLeast(0f)
                                                val nextX = (panOffset.x + panChange.x).coerceIn(-maxX, maxX)
                                                val nextY = (panOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                                val movedHorizontally = abs(nextX - panOffset.x) > 0.5f
                                                val movedVertically = abs(nextY - panOffset.y) > 0.5f
                                                panOffset = Offset(nextX, nextY)
                                                if (movedHorizontally || movedVertically) {
                                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })
                                    }
                                }
                        ) {
                            val density = LocalDensity.current
                            // Cap 1x base display width at 1080px (cuts pixel rasterization in half on QHD phones
                            // while keeping crisp text; zooms up to 1620px/2048px on pinch-in)
                            val baseWidthPx = remember(maxWidth, density) {
                                with(density) { maxWidth.toPx().toInt().coerceIn(480, 1080) }
                            }
                            val renderTierMultiplier = when {
                                scale <= 1.25f -> 1.0f
                                scale <= 1.9f -> 1.5f
                                else -> 1.9f
                            }
                            val renderWidthPx = remember(baseWidthPx, renderTierMultiplier) {
                                (baseWidthPx * renderTierMultiplier).toInt().coerceIn(480, 2048)
                            }

                            // Softly prefetch adjacent pages after scrolling settles
                            LaunchedEffect(uiState.currentPage, renderWidthPx, uiState.rotationDegrees) {
                                viewModel.prefetchAdjacentPages(uiState.currentPage, renderWidthPx)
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
                                        bottom = 120.dp,
                                        start = if (uiState.zoomPreference == ZoomPreference.FIT_PAGE) 24.dp else 8.dp,
                                        end = if (uiState.zoomPreference == ZoomPreference.FIT_PAGE) 24.dp else 8.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(uiState.pageCount, key = { "pdf_page_$it" }) { pageIdx ->
                                        val isSearchHit = pageIdx in uiState.searchMatchingPages
                                        PdfPageItem(
                                            pageIndex = pageIdx,
                                            totalPages = uiState.pageCount,
                                            renderWidthPx = renderWidthPx,
                                            rotationDegrees = uiState.rotationDegrees,
                                            isSearchHit = isSearchHit,
                                            colorFilter = activeColorFilter,
                                            getExactCachedBitmap = { w -> viewModel.getCachedBitmap(pageIdx, w) },
                                            getBestCachedBitmap = { w -> viewModel.getBestCachedBitmap(pageIdx, w) },
                                            getCachedAspectRatio = { viewModel.getCachedAspectRatio(pageIdx) },
                                            renderPage = { w -> viewModel.renderPageBitmap(pageIdx, w) }
                                        )
                                    }
                                }
                            } else {
                                HorizontalPager(
                                    state = pagerState,
                                    userScrollEnabled = scale <= 1.05f,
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
                                            colorFilter = activeColorFilter,
                                            getExactCachedBitmap = { w -> viewModel.getCachedBitmap(pageIdx, w) },
                                            getBestCachedBitmap = { w -> viewModel.getBestCachedBitmap(pageIdx, w) },
                                            getCachedAspectRatio = { viewModel.getCachedAspectRatio(pageIdx) },
                                            renderPage = { w -> viewModel.renderPageBitmap(pageIdx, w) }
                                        )
                                    }
                                }
                            }
                        }

                        // Thin immersive reading progress bar when toolbars are hidden
                        if (!chromeVisible && uiState.pageCount > 1) {
                            val progress = (uiState.currentPage + 1).toFloat() / uiState.pageCount.toFloat()
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .align(Alignment.BottomCenter),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.Transparent
                            )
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
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = uiState.pageCount > 0) { showNavigatorDialog = true }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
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
                                onClick = { showNavigatorDialog = true },
                                modifier = Modifier.testTag("reader_pages_nav_btn")
                            ) {
                                Icon(
                                    KrasIcons.GridView,
                                    contentDescription = context.getString(R.string.reader_pages_grid)
                                )
                            }

                            IconButton(
                                onClick = { showBookmarkDialog = true },
                                modifier = Modifier.testTag("reader_bookmark_btn")
                            ) {
                                Icon(
                                    KrasIcons.BookmarkAdd,
                                    contentDescription = context.getString(R.string.reader_bookmark_add)
                                )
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
                                                if (uiState.viewMode == ReaderViewMode.CONTINUOUS) KrasIcons.ViewCarousel
                                                else KrasIcons.ViewDay,
                                                null
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.toggleViewMode()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            val filterName = when (uiState.readingFilter) {
                                                ReadingColorFilter.NORMAL -> context.getString(R.string.reader_filter_normal)
                                                ReadingColorFilter.SEPIA -> context.getString(R.string.reader_filter_sepia)
                                                ReadingColorFilter.NIGHT -> context.getString(R.string.reader_filter_night)
                                            }
                                            Text("${context.getString(R.string.reader_reading_mode)}: $filterName")
                                        },
                                        leadingIcon = { Icon(KrasIcons.Contrast, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.cycleReadingFilter()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.reader_copy_page_text)) },
                                        leadingIcon = { Icon(KrasIcons.TextFields, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.extractCurrentPageText()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.reader_rotate)) },
                                        leadingIcon = { Icon(KrasIcons.RotateRight, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.rotateViewClockwise()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.action_favorite)) },
                                        leadingIcon = {
                                            Icon(
                                                if (uiState.document?.isFavorite == true) Icons.Filled.Star else KrasIcons.StarBorder,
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
                                        text = { Text(context.getString(R.string.action_export_device)) },
                                        leadingIcon = { Icon(KrasIcons.SaveAlt, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            uiState.document?.let { onExportDocument(it) }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.action_share)) },
                                        leadingIcon = { Icon(Icons.Filled.Share, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            uiState.document?.let { doc ->
                                                val ok = PdfShareAndPrint.sharePdf(context, File(doc.localPath), doc.displayName)
                                                if (!ok) viewModel.showMessage(context.getString(R.string.error_share_or_print))
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.action_print)) },
                                        leadingIcon = { Icon(KrasIcons.Print, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            uiState.document?.let { doc ->
                                                val ok = PdfShareAndPrint.printPdf(context, File(doc.localPath), doc.displayName)
                                                if (!ok) viewModel.showMessage(context.getString(R.string.error_share_or_print))
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.action_info)) },
                                        leadingIcon = { Icon(Icons.Filled.Info, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.loadMetadataIfNeeded()
                                            showInfoDialog = true
                                        }
                                    )
                                }
                            }
                        }

                        // Expandable In-PDF Search Bar
                        AnimatedVisibility(visible = searchBarOpen) {
                            var localQuery by remember { mutableStateOf(uiState.searchQuery) }
                            val executeSearch = {
                                if (localQuery.isNotBlank() && !uiState.isSearching) {
                                    viewModel.searchText(localQuery) { firstPage ->
                                        jumpToPage(firstPage)
                                    }
                                }
                            }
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
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = { executeSearch() }),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Button(
                                        onClick = executeSearch,
                                        enabled = localQuery.isNotBlank() && !uiState.isSearching
                                    ) {
                                        if (uiState.isSearching) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        } else {
                                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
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
                                                context.getString(
                                                    R.string.reader_search_matches,
                                                    uiState.currentMatchIndex + 1,
                                                    uiState.searchMatchingPages.size
                                                )
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (uiState.searchMatchingPages.isNotEmpty()) {
                                            Row {
                                                IconButton(onClick = {
                                                    viewModel.previousSearchMatch()?.let { jumpToPage(it) }
                                                }) {
                                                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
                                                }
                                                IconButton(onClick = {
                                                    viewModel.nextSearchMatch()?.let { jumpToPage(it) }
                                                }) {
                                                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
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

            // Compact Bottom Reading Control Bar (Zoom, Fit, Night/Sepia, Mode, Rotate, Page Scrubber)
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
                                    text = "${sliderVal.roundToInt() + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Slider(
                                    value = sliderVal,
                                    onValueChange = { sliderVal = it },
                                    onValueChangeFinished = { jumpToPage(sliderVal.roundToInt()) },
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
                                Icon(KrasIcons.ZoomOut, contentDescription = context.getString(R.string.reader_zoom_out))
                            }
                            Text(
                                text = "${(uiState.zoomScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(onClick = { viewModel.zoomIn() }) {
                                Icon(KrasIcons.ZoomIn, contentDescription = context.getString(R.string.reader_zoom_in))
                            }
                            IconButton(
                                onClick = { viewModel.cycleReadingFilter() },
                                modifier = Modifier.testTag("reader_filter_btn")
                            ) {
                                Icon(
                                    imageVector = KrasIcons.Contrast,
                                    contentDescription = context.getString(R.string.reader_reading_mode),
                                    tint = if (uiState.readingFilter != ReadingColorFilter.NORMAL) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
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
                                Icon(KrasIcons.FitScreen, contentDescription = context.getString(R.string.reader_zoom_fit_page))
                            }
                            IconButton(onClick = { viewModel.toggleViewMode() }) {
                                Icon(
                                    imageVector = if (uiState.viewMode == ReaderViewMode.CONTINUOUS) KrasIcons.ViewCarousel else KrasIcons.ViewDay,
                                    contentDescription = context.getString(R.string.reader_mode_single)
                                )
                            }
                            IconButton(onClick = { viewModel.rotateViewClockwise() }) {
                                Icon(KrasIcons.RotateRight, contentDescription = context.getString(R.string.reader_rotate))
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick Page Navigator (Go to Page + Visual Page Grid + Document Bookmarks)
    if (showNavigatorDialog && uiState.pageCount > 0) {
        ReaderNavigatorDialog(
            currentPage = uiState.currentPage,
            pageCount = uiState.pageCount,
            bookmarks = uiState.bookmarks,
            colorFilter = activeColorFilter,
            renderThumbnail = { idx -> viewModel.renderPageBitmap(idx, 240) },
            onJumpToPage = { target ->
                showNavigatorDialog = false
                jumpToPage(target)
            },
            onDeleteBookmark = { viewModel.deleteBookmark(it) },
            onDismiss = { showNavigatorDialog = false }
        )
    }

    // Add Bookmark Dialog
    if (showBookmarkDialog) {
        var label by remember(uiState.currentPage) {
            mutableStateOf(context.getString(R.string.bookmark_page_label, uiState.currentPage + 1))
        }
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
                        viewModel.showMessage(context.getString(R.string.msg_copied_clipboard))
                    }) {
                        Icon(KrasIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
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

    // Document Info Dialog (metadata loaded lazily on demand)
    if (showInfoDialog) {
        val meta = uiState.metadata
        val unknown = context.getString(R.string.reader_info_unknown)
        val sizeBytes = meta?.fileSizeBytes ?: uiState.document?.fileSizeBytes ?: 0L
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text(context.getString(R.string.reader_info_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoRow(context.getString(R.string.reader_info_file_name), meta?.fileName ?: uiState.document?.displayName ?: unknown)
                    InfoRow(context.getString(R.string.reader_info_pages), "${meta?.pageCount ?: uiState.pageCount}")
                    InfoRow(context.getString(R.string.reader_info_size), FileFormatters.formatFileSize(sizeBytes))
                    if (uiState.isLoadingMetadata) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                text = context.getString(R.string.reader_info_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        InfoRow(context.getString(R.string.reader_info_pdf_title), meta?.title ?: unknown)
                        InfoRow(context.getString(R.string.reader_info_author), meta?.author ?: unknown)
                        InfoRow(context.getString(R.string.reader_info_creator), meta?.creator ?: unknown)
                        InfoRow(context.getString(R.string.reader_info_version), meta?.pdfVersion ?: unknown)
                    }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderNavigatorDialog(
    currentPage: Int,
    pageCount: Int,
    bookmarks: List<PdfBookmark>,
    colorFilter: ColorFilter?,
    renderThumbnail: suspend (Int) -> Result<Bitmap>,
    onJumpToPage: (Int) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var pageInput by remember { mutableStateOf("${currentPage + 1}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.reader_go_to_page)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick Go-to-Page input row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val submitPage = {
                        val normalized = FileFormatters.normalizeDigits(pageInput).trim().toIntOrNull()
                        if (normalized != null && normalized in 1..pageCount) {
                            onJumpToPage(normalized - 1)
                        }
                    }
                    OutlinedTextField(
                        value = pageInput,
                        onValueChange = { pageInput = it },
                        label = { Text(context.getString(R.string.reader_go_to_page_hint, pageCount)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { submitPage() }),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = submitPage,
                        enabled = FileFormatters.normalizeDigits(pageInput).trim().toIntOrNull()?.let { it in 1..pageCount } == true
                    ) {
                        Text(context.getString(R.string.action_open))
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = tabIndex == 0,
                        onClick = { tabIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text(context.getString(R.string.reader_pages_grid), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = tabIndex == 1,
                        onClick = { tabIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        Text(
                            "${context.getString(R.string.reader_bookmarks_list)} (${bookmarks.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (tabIndex == 0) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(pageCount, key = { "nav_thumb_$it" }) { idx ->
                            var thumb by remember(idx) { mutableStateOf<Bitmap?>(null) }
                            LaunchedEffect(idx) {
                                thumb = renderThumbnail(idx).getOrNull()
                            }
                            val isCurrent = idx == currentPage
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onJumpToPage(idx) },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.72f)
                                            .background(Color.White),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val bmp = thumb
                                        if (bmp != null && !bmp.isRecycled) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                colorFilter = colorFilter,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.Gray
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (bookmarks.isEmpty()) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = context.getString(R.string.reader_no_doc_bookmarks),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(bookmarks, key = { "in_reader_bm_${it.id}" }) { bm ->
                                Surface(
                                    onClick = { onJumpToPage(bm.pageIndex) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            KrasIcons.Bookmark,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = bm.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = context.getString(R.string.bookmark_page_label, bm.pageIndex + 1),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (bm.note.isNotBlank()) {
                                                Text(
                                                    text = bm.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                            Icon(
                                                KrasIcons.DeleteOutline,
                                                contentDescription = context.getString(R.string.action_delete),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun PdfPageItem(
    pageIndex: Int,
    totalPages: Int,
    renderWidthPx: Int,
    rotationDegrees: Int,
    isSearchHit: Boolean,
    colorFilter: ColorFilter?,
    getExactCachedBitmap: (Int) -> Bitmap?,
    getBestCachedBitmap: (Int) -> Bitmap?,
    getCachedAspectRatio: () -> Float?,
    renderPage: suspend (Int) -> Result<Bitmap>
) {
    val context = LocalContext.current
    // Seed immediately from best cached bitmap (including pre-warmed 460px preview) -> ZERO Frame-0 spinner!
    var bitmap by remember(pageIndex) { mutableStateOf(getBestCachedBitmap(renderWidthPx)) }
    var aspectRatio by remember(pageIndex) { mutableFloatStateOf(getCachedAspectRatio() ?: 0.707f) }
    var failed by remember(pageIndex) { mutableStateOf(false) }

    LaunchedEffect(pageIndex, renderWidthPx, rotationDegrees) {
        val exactCached = getExactCachedBitmap(renderWidthPx)
        if (exactCached != null) {
            bitmap = exactCached
            getCachedAspectRatio()?.let { aspectRatio = it }
            failed = false
            return@LaunchedEffect
        }
        failed = false

        // Pass 1 (Instant Preview): if page isn't rendered yet, draw a fast 460px preview (~20ms) first
        val previewWidth = PdfReaderViewModel.FAST_PREVIEW_WIDTH_PX
        if (bitmap == null && renderWidthPx > previewWidth + 120) {
            val preview = getExactCachedBitmap(previewWidth)
                ?: renderPage(previewWidth).getOrNull()
            if (preview != null) {
                bitmap = preview
                getCachedAspectRatio()?.let { aspectRatio = it }
            }
        }

        // Pass 2 (Crisp Display): upgrade to full target resolution with zero flash
        val res = renderPage(renderWidthPx)
        res.onSuccess { bmp ->
            bitmap = bmp
            getCachedAspectRatio()?.let { aspectRatio = it }
        }.onFailure {
            if (bitmap == null) failed = true
        }
    }

    val effectiveRatio = if (rotationDegrees % 180 != 0) {
        (1f / aspectRatio.coerceAtLeast(0.35f)).coerceIn(0.35f, 2.5f)
    } else {
        aspectRatio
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
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                failed -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(effectiveRatio)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            KrasIcons.ErrorOutline,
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
                            .aspectRatio(effectiveRatio),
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
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = {
                if (password.isNotEmpty()) onSubmit(password)
            }),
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
            imageVector = KrasIcons.ErrorOutline,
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
