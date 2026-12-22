package com.example.presentation.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.FileFormatters
import com.example.core.PdfShareAndPrint
import com.example.core.findActivity
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.PageAnnotation
import com.example.domain.model.PdfBookmark
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.PdfLoadError
import com.example.domain.model.ReaderToolMode
import com.example.domain.model.ReaderViewMode
import com.example.domain.model.ReadingColorFilter
import com.example.domain.model.ZoomPreference
import com.example.presentation.components.ColoredToolTile
import com.example.presentation.tools.ActiveToolDialog
import com.example.ui.icons.KrasIcons
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KrasGoldStar
import com.example.ui.theme.KrasGradEnd
import com.example.ui.theme.KrasGradStart
import com.example.ui.theme.TileAmberBg
import com.example.ui.theme.TileAmberFg
import com.example.ui.theme.TileCrimsonBg
import com.example.ui.theme.TileCrimsonFg
import com.example.ui.theme.TileEmeraldBg
import com.example.ui.theme.TileEmeraldFg
import com.example.ui.theme.TileIndigoBg
import com.example.ui.theme.TileIndigoFg
import com.example.ui.theme.TileNavyBg
import com.example.ui.theme.TileNavyFg
import com.example.ui.theme.TileOliveBg
import com.example.ui.theme.TileOliveFg
import com.example.ui.theme.TilePlumBg
import com.example.ui.theme.TilePlumFg
import com.example.ui.theme.TileSlateBlueBg
import com.example.ui.theme.TileSlateBlueFg
import com.example.ui.theme.TileTealBg
import com.example.ui.theme.TileTealFg
import kotlinx.coroutines.flow.distinctUntilChanged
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

private val HighlightPalette = listOf(
    0xFFFFEB3B.toInt(), // Yellow
    0xFF4ADE80.toInt(), // Mint Green
    0xFF60A5FA.toInt(), // Sky Blue
    0xFFF472B6.toInt(), // Pink
    0xFFFB923C.toInt()  // Orange
)

private val InkPalette = listOf(
    0xFFE53935.toInt(), // Crimson
    0xFF1473E6.toInt(), // Ink Blue
    0xFF111827.toInt(), // Charcoal Black
    0xFF16A34A.toInt(), // Forest Green
    0xFFF59E0B.toInt()  // Amber
)

private data class PendingPointPlacement(
    val pageIndex: Int,
    val x: Float,
    val y: Float
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    viewModel: PdfReaderViewModel,
    onNavigateBack: () -> Unit,
    onExportDocument: (PdfDocumentItem) -> Unit = {},
    onLaunchToolForDocument: (ActiveToolDialog, Long) -> Unit = { _, _ -> }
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
    var showMoreToolsSheet by remember { mutableStateOf(false) }

    // Interactive annotation dialogs
    var pendingTextPlacement by remember { mutableStateOf<PendingPointPlacement?>(null) }
    var pendingCommentPlacement by remember { mutableStateOf<PendingPointPlacement?>(null) }
    var pendingSignPlacement by remember { mutableStateOf<PendingPointPlacement?>(null) }
    var showSignaturePadDialog by remember { mutableStateOf(false) }
    var inspectingComment by remember { mutableStateOf<PageAnnotation.StickyComment?>(null) }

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

    // Automatically open Signature Pad the first time the user enters Fill & Sign without a signature
    LaunchedEffect(uiState.activeTool) {
        if (uiState.activeTool == ReaderToolMode.FILL_SIGN && uiState.savedSignatureStrokes == null) {
            showSignaturePadDialog = true
        }
        if (uiState.activeTool != ReaderToolMode.NONE) {
            chromeVisible = true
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

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val readerCanvasBackground = when (uiState.readingFilter) {
        ReadingColorFilter.NIGHT -> Color(0xFF0A0B0E)
        ReadingColorFilter.SEPIA -> Color(0xFFE7DFD0)
        ReadingColorFilter.NORMAL -> if (isDarkTheme) Color(0xFF000000) else Color(0xFFE9ECEF)
    }

    val isDrawingTool = uiState.activeTool == ReaderToolMode.HIGHLIGHT || uiState.activeTool == ReaderToolMode.DRAW
    val showAnnotationContextBar = uiState.activeTool != ReaderToolMode.NONE || uiState.annotations.isNotEmpty()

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

                uiState.isReflowMode && uiState.pageCount > 0 -> {
                    ReflowReadingCanvas(
                        pageIndex = uiState.currentPage,
                        pageCount = uiState.pageCount,
                        text = uiState.reflowText,
                        isLoading = uiState.isLoadingReflow,
                        fontSizeSp = uiState.reflowFontSizeSp,
                        readingFilter = uiState.readingFilter,
                        onDecreaseFont = { viewModel.adjustReflowFontSize(-2f) },
                        onIncreaseFont = { viewModel.adjustReflowFontSize(2f) },
                        onPrevPage = { if (uiState.currentPage > 0) jumpToPage(uiState.currentPage - 1) },
                        onNextPage = { if (uiState.currentPage < uiState.pageCount - 1) jumpToPage(uiState.currentPage + 1) },
                        onExitReflow = { viewModel.toggleReflowMode() }
                    )
                }

                uiState.pageCount > 0 -> {
                    androidx.compose.runtime.key(uiState.renderFile) {
                        val initialTarget = remember(uiState.renderFile) {
                            uiState.currentPage.coerceIn(0, (uiState.pageCount - 1).coerceAtLeast(0))
                        }
                        val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialTarget)
                        val pagerState = rememberPagerState(
                            initialPage = initialTarget,
                            pageCount = { uiState.pageCount.coerceAtLeast(1) }
                        )

                        LaunchedEffect(uiState.viewMode) {
                            val target = uiState.currentPage.coerceIn(0, uiState.pageCount - 1)
                            if (uiState.viewMode == ReaderViewMode.CONTINUOUS) {
                                listState.scrollToItem(target)
                            } else if (pagerState.currentPage != target) {
                                pagerState.scrollToPage(target)
                            }
                        }

                        LaunchedEffect(pendingJump) {
                            val jump = pendingJump ?: return@LaunchedEffect
                            val target = jump.first.coerceIn(0, uiState.pageCount - 1)
                            if (uiState.viewMode == ReaderViewMode.CONTINUOUS) {
                                listState.scrollToItem(target)
                            } else {
                                pagerState.scrollToPage(target)
                            }
                        }

                        LaunchedEffect(listState, uiState.viewMode, uiState.pageCount) {
                            if (uiState.viewMode == ReaderViewMode.CONTINUOUS) {
                                snapshotFlow { listState.firstVisibleItemIndex }
                                    .distinctUntilChanged()
                                    .collect { index -> viewModel.onPageChanged(index) }
                            }
                        }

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
                        val activeToolState by rememberUpdatedState(uiState.activeTool)

                        LaunchedEffect(scale) {
                            if (scale <= 1.02f) panOffset = Offset.Zero
                        }

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = {
                                            if (activeToolState == ReaderToolMode.NONE) {
                                                chromeVisible = !chromeVisible
                                            }
                                        },
                                        onDoubleTap = {
                                            if (activeToolState == ReaderToolMode.NONE) {
                                                if (currentScaleState > 1.2f) {
                                                    viewModel.setZoomScale(1f)
                                                    panOffset = Offset.Zero
                                                } else {
                                                    viewModel.setZoomScale(2.0f)
                                                }
                                            }
                                        }
                                    )
                                }
                                .pointerInput(uiState.viewMode, uiState.pageCount) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        do {
                                            val event = awaitPointerEvent()
                                            if (activeToolState == ReaderToolMode.HIGHLIGHT ||
                                                activeToolState == ReaderToolMode.DRAW
                                            ) {
                                                continue
                                            }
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

                            LaunchedEffect(uiState.currentPage, renderWidthPx, uiState.rotationDegrees, uiState.renderVersion) {
                                viewModel.prefetchAdjacentPages(uiState.currentPage, renderWidthPx)
                            }

                            val bottomInsetPadding = if (showAnnotationContextBar) 168.dp else 112.dp

                            if (uiState.viewMode == ReaderViewMode.CONTINUOUS) {
                                LazyColumn(
                                    state = listState,
                                    userScrollEnabled = !isDrawingTool,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = panOffset.x,
                                            translationY = panOffset.y
                                        ),
                                    contentPadding = PaddingValues(
                                        top = 92.dp,
                                        bottom = bottomInsetPadding,
                                        start = if (uiState.zoomPreference == ZoomPreference.FIT_PAGE) 24.dp else 6.dp,
                                        end = if (uiState.zoomPreference == ZoomPreference.FIT_PAGE) 24.dp else 6.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(uiState.pageCount, key = { "pdf_page_$it" }) { pageIdx ->
                                        val pageAnnotations = remember(uiState.annotations, pageIdx) {
                                            uiState.annotations.filter { it.pageIndex == pageIdx }
                                        }
                                        PdfPageItem(
                                            pageIndex = pageIdx,
                                            totalPages = uiState.pageCount,
                                            renderWidthPx = renderWidthPx,
                                            rotationDegrees = uiState.rotationDegrees,
                                            renderVersion = uiState.renderVersion,
                                            isSearchHit = pageIdx in uiState.searchMatchingPages,
                                            colorFilter = activeColorFilter,
                                            activeTool = uiState.activeTool,
                                            activeColorArgb = uiState.activeColorArgb,
                                            pageAnnotations = pageAnnotations,
                                            getExactCachedBitmap = { w -> viewModel.getCachedBitmap(pageIdx, w) },
                                            getBestCachedBitmap = { w -> viewModel.getBestCachedBitmap(pageIdx, w) },
                                            getCachedAspectRatio = { viewModel.getCachedAspectRatio(pageIdx) },
                                            renderPage = { w -> viewModel.renderPageBitmap(pageIdx, w) },
                                            onAddAnnotation = { viewModel.addAnnotation(it) },
                                            onTapPlacement = { pIdx, nx, ny ->
                                                when (uiState.activeTool) {
                                                    ReaderToolMode.EDIT_TEXT -> pendingTextPlacement = PendingPointPlacement(pIdx, nx, ny)
                                                    ReaderToolMode.COMMENT -> pendingCommentPlacement = PendingPointPlacement(pIdx, nx, ny)
                                                    ReaderToolMode.FILL_SIGN -> {
                                                        val sig = uiState.savedSignatureStrokes
                                                        if (sig != null) {
                                                            viewModel.addAnnotation(
                                                                PageAnnotation.SignatureStamp(
                                                                    id = System.nanoTime(),
                                                                    pageIndex = pIdx,
                                                                    x = nx,
                                                                    y = ny,
                                                                    widthRatio = 0.30f,
                                                                    strokes = sig,
                                                                    colorArgb = uiState.activeColorArgb
                                                                )
                                                            )
                                                        } else {
                                                            pendingSignPlacement = PendingPointPlacement(pIdx, nx, ny)
                                                            showSignaturePadDialog = true
                                                        }
                                                    }
                                                    else -> Unit
                                                }
                                            },
                                            onInspectComment = { inspectingComment = it }
                                        )
                                    }
                                }
                            } else {
                                HorizontalPager(
                                    state = pagerState,
                                    userScrollEnabled = !isDrawingTool && scale <= 1.05f,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = panOffset.x,
                                            translationY = panOffset.y
                                        ),
                                    contentPadding = PaddingValues(
                                        start = 10.dp,
                                        end = 10.dp,
                                        top = 92.dp,
                                        bottom = bottomInsetPadding
                                    )
                                ) { pageIdx ->
                                    val pageAnnotations = remember(uiState.annotations, pageIdx) {
                                        uiState.annotations.filter { it.pageIndex == pageIdx }
                                    }
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PdfPageItem(
                                            pageIndex = pageIdx,
                                            totalPages = uiState.pageCount,
                                            renderWidthPx = renderWidthPx,
                                            rotationDegrees = uiState.rotationDegrees,
                                            renderVersion = uiState.renderVersion,
                                            isSearchHit = pageIdx in uiState.searchMatchingPages,
                                            colorFilter = activeColorFilter,
                                            activeTool = uiState.activeTool,
                                            activeColorArgb = uiState.activeColorArgb,
                                            pageAnnotations = pageAnnotations,
                                            getExactCachedBitmap = { w -> viewModel.getCachedBitmap(pageIdx, w) },
                                            getBestCachedBitmap = { w -> viewModel.getBestCachedBitmap(pageIdx, w) },
                                            getCachedAspectRatio = { viewModel.getCachedAspectRatio(pageIdx) },
                                            renderPage = { w -> viewModel.renderPageBitmap(pageIdx, w) },
                                            onAddAnnotation = { viewModel.addAnnotation(it) },
                                            onTapPlacement = { pIdx, nx, ny ->
                                                when (uiState.activeTool) {
                                                    ReaderToolMode.EDIT_TEXT -> pendingTextPlacement = PendingPointPlacement(pIdx, nx, ny)
                                                    ReaderToolMode.COMMENT -> pendingCommentPlacement = PendingPointPlacement(pIdx, nx, ny)
                                                    ReaderToolMode.FILL_SIGN -> {
                                                        val sig = uiState.savedSignatureStrokes
                                                        if (sig != null) {
                                                            viewModel.addAnnotation(
                                                                PageAnnotation.SignatureStamp(
                                                                    id = System.nanoTime(),
                                                                    pageIndex = pIdx,
                                                                    x = nx,
                                                                    y = ny,
                                                                    widthRatio = 0.30f,
                                                                    strokes = sig,
                                                                    colorArgb = uiState.activeColorArgb
                                                                )
                                                            )
                                                        } else {
                                                            pendingSignPlacement = PendingPointPlacement(pIdx, nx, ny)
                                                            showSignaturePadDialog = true
                                                        }
                                                    }
                                                    else -> Unit
                                                }
                                            },
                                            onInspectComment = { inspectingComment = it }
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

            // Minimal Acrobat-Style Top Toolbar (← | Read Aloud pill | Reflow droplet | Search | Share | ⋮)
            AnimatedVisibility(
                visible = chromeVisible && uiState.loadError == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shadowElevation = 2.dp,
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
                                    contentDescription = context.getString(R.string.action_back),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(22.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            // Read Aloud pill toggle (🔊 / 🔇) matching Screenshot 1
                            Surface(
                                onClick = {
                                    viewModel.toggleReadAloud(context.getString(R.string.pdf_to_text_empty))
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = if (uiState.isSpeaking) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.testTag("reader_read_aloud_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isSpeaking) KrasIcons.VolumeUp else KrasIcons.VolumeOff,
                                        contentDescription = context.getString(
                                            if (uiState.isSpeaking) R.string.reader_read_aloud_stop
                                            else R.string.reader_read_aloud
                                        ),
                                        tint = if (uiState.isSpeaking) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (uiState.pageCount > 0) {
                                        Text(
                                            text = "${uiState.currentPage + 1}/${uiState.pageCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            color = if (uiState.isSpeaking) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            // Liquid / Reflow Reading Mode droplet icon
                            IconButton(
                                onClick = { viewModel.toggleReflowMode() },
                                modifier = Modifier.testTag("reader_reflow_btn")
                            ) {
                                Icon(
                                    imageVector = KrasIcons.LiquidMode,
                                    contentDescription = context.getString(R.string.reader_reflow_mode),
                                    tint = if (uiState.isReflowMode) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }

                            IconButton(
                                onClick = { searchBarOpen = !searchBarOpen },
                                modifier = Modifier.testTag("reader_search_btn")
                            ) {
                                Icon(
                                    Icons.Filled.Search,
                                    contentDescription = context.getString(R.string.action_search),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            IconButton(
                                onClick = {
                                    uiState.document?.let { doc ->
                                        val ok = PdfShareAndPrint.sharePdf(context, File(doc.localPath), doc.displayName)
                                        if (!ok) viewModel.showMessage(context.getString(R.string.error_share_or_print))
                                    }
                                },
                                modifier = Modifier.testTag("reader_share_btn")
                            ) {
                                Icon(
                                    Icons.Filled.Share,
                                    contentDescription = context.getString(R.string.action_share),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier.testTag("reader_more_btn")
                                ) {
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription = context.getString(R.string.action_more_options),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.reader_pages_grid)) },
                                        leadingIcon = { Icon(KrasIcons.GridView, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showNavigatorDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(context.getString(R.string.reader_bookmark_add)) },
                                        leadingIcon = { Icon(KrasIcons.BookmarkAdd, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showBookmarkDialog = true
                                        }
                                    )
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

            // Floating Pink-Purple Gradient Quick Action Button (bottom-right above toolbar, matching Screenshot 1)
            AnimatedVisibility(
                visible = chromeVisible && uiState.loadError == null && uiState.pageCount > 0 && !showAnnotationContextBar,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = if (uiState.pageCount > 1) 106.dp else 78.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(KrasGradStart, KrasGradEnd)))
                        .clickable { showNavigatorDialog = true }
                        .testTag("reader_pages_nav_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = KrasIcons.AutoAwesome,
                        contentDescription = context.getString(R.string.reader_pages_grid),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Bottom Acrobat Chrome: Contextual Annotation Bar + Optional Scrubber + 6-Action Studio Bar
            AnimatedVisibility(
                visible = chromeVisible && uiState.loadError == null && uiState.pageCount > 0,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Contextual Annotation Controls (Color Swatches, Hint, Undo, Change Signature, Save PDF)
                    if (showAnnotationContextBar) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
                            shadowElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val hintText = when (uiState.activeTool) {
                                    ReaderToolMode.EDIT_TEXT -> context.getString(R.string.reader_annot_tap_text)
                                    ReaderToolMode.COMMENT -> context.getString(R.string.reader_annot_tap_comment)
                                    ReaderToolMode.HIGHLIGHT -> context.getString(R.string.reader_annot_drag_highlight)
                                    ReaderToolMode.DRAW -> context.getString(R.string.reader_annot_drag_draw)
                                    ReaderToolMode.FILL_SIGN -> context.getString(R.string.reader_annot_tap_sign)
                                    ReaderToolMode.NONE -> ""
                                }
                                if (hintText.isNotEmpty()) {
                                    Text(
                                        text = hintText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val palette = if (uiState.activeTool == ReaderToolMode.HIGHLIGHT) {
                                        HighlightPalette
                                    } else {
                                        InkPalette
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        palette.forEach { argb ->
                                            val selected = uiState.activeColorArgb == argb
                                            Box(
                                                modifier = Modifier
                                                    .size(if (selected) 26.dp else 22.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(argb))
                                                    .border(
                                                        width = if (selected) 2.5.dp else 1.dp,
                                                        color = if (selected) Color.White else MaterialTheme.colorScheme.outline,
                                                        shape = CircleShape
                                                    )
                                                    .clickable { viewModel.setActiveColor(argb) }
                                            )
                                        }
                                        if (uiState.activeTool == ReaderToolMode.FILL_SIGN) {
                                            TextButton(
                                                onClick = { showSignaturePadDialog = true },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = context.getString(R.string.reader_signature_change),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (uiState.annotations.isNotEmpty()) {
                                            IconButton(
                                                onClick = { viewModel.undoLastAnnotation() },
                                                enabled = !uiState.isSavingAnnotations,
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    imageVector = KrasIcons.Undo,
                                                    contentDescription = context.getString(R.string.reader_annot_undo),
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    viewModel.saveAnnotations(
                                                        savedMessage = context.getString(R.string.reader_annot_saved),
                                                        errorPrefix = context.getString(R.string.action_save)
                                                    )
                                                },
                                                enabled = !uiState.isSavingAnnotations,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                if (uiState.isSavingAnnotations) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(14.dp),
                                                        strokeWidth = 2.dp,
                                                        color = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                } else {
                                                    Text(
                                                        text = "${context.getString(R.string.reader_annot_save)} (${uiState.annotations.size})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        } else {
                                            IconButton(
                                                onClick = { viewModel.setActiveTool(ReaderToolMode.NONE) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = context.getString(R.string.action_cancel),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    // Main Dark Bottom Bar: Compact Scrubber (when idle) + Acrobat 6-Action Row
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.navigationBarsPadding()) {
                            if (uiState.pageCount > 1 && !showAnnotationContextBar && !uiState.isReflowMode) {
                                var sliderVal by remember(uiState.currentPage) {
                                    mutableFloatStateOf(uiState.currentPage.toFloat())
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 0.dp)
                                        .height(32.dp)
                                ) {
                                    Text(
                                        text = "${sliderVal.roundToInt() + 1}",
                                        style = MaterialTheme.typography.labelSmall,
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
                                            .padding(horizontal = 8.dp)
                                    )
                                    Text(
                                        text = "${uiState.pageCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ReaderBottomActionItem(
                                    icon = KrasIcons.EditPdf,
                                    label = context.getString(R.string.reader_tool_edit),
                                    active = uiState.activeTool == ReaderToolMode.EDIT_TEXT,
                                    onClick = { viewModel.setActiveTool(ReaderToolMode.EDIT_TEXT) },
                                    modifier = Modifier.weight(1f)
                                )
                                ReaderBottomActionItem(
                                    icon = KrasIcons.Comment,
                                    label = context.getString(R.string.reader_tool_comment),
                                    active = uiState.activeTool == ReaderToolMode.COMMENT,
                                    onClick = { viewModel.setActiveTool(ReaderToolMode.COMMENT) },
                                    modifier = Modifier.weight(1f)
                                )
                                ReaderBottomActionItem(
                                    icon = KrasIcons.Highlight,
                                    label = context.getString(R.string.reader_tool_highlight),
                                    active = uiState.activeTool == ReaderToolMode.HIGHLIGHT,
                                    onClick = { viewModel.setActiveTool(ReaderToolMode.HIGHLIGHT) },
                                    modifier = Modifier.weight(1f)
                                )
                                ReaderBottomActionItem(
                                    icon = KrasIcons.Draw,
                                    label = context.getString(R.string.reader_tool_draw),
                                    active = uiState.activeTool == ReaderToolMode.DRAW,
                                    onClick = { viewModel.setActiveTool(ReaderToolMode.DRAW) },
                                    modifier = Modifier.weight(1f)
                                )
                                ReaderBottomActionItem(
                                    icon = KrasIcons.FillSign,
                                    label = context.getString(R.string.reader_tool_fill_sign),
                                    active = uiState.activeTool == ReaderToolMode.FILL_SIGN,
                                    onClick = { viewModel.setActiveTool(ReaderToolMode.FILL_SIGN) },
                                    modifier = Modifier.weight(1f)
                                )
                                ReaderBottomActionItem(
                                    icon = KrasIcons.Apps,
                                    label = context.getString(R.string.reader_tool_more),
                                    active = showMoreToolsSheet,
                                    onClick = { showMoreToolsSheet = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("reader_more_tools_btn")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 4-Column "More tools" ModalBottomSheet (matching Screenshot 4!)
    if (showMoreToolsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val openDoc = uiState.document
        ModalBottomSheet(
            onDismissRequest = { showMoreToolsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = context.getString(R.string.reader_more_tools_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                // Row 1: Export PDF | Combine files | Compress PDF | Set password
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ColoredToolTile(
                        icon = KrasIcons.SaveAlt,
                        label = context.getString(R.string.reader_tool_export),
                        bgColor = TilePlumBg,
                        fgColor = TilePlumFg,
                        onClick = {
                            showMoreToolsSheet = false
                            openDoc?.let { onExportDocument(it) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.MergeType,
                        label = context.getString(R.string.reader_tool_combine),
                        bgColor = TileIndigoBg,
                        fgColor = TileIndigoFg,
                        onClick = {
                            showMoreToolsSheet = false
                            openDoc?.let { onLaunchToolForDocument(ActiveToolDialog.MERGE, it.id) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.Compress,
                        label = context.getString(R.string.reader_tool_compress),
                        bgColor = TileCrimsonBg,
                        fgColor = TileCrimsonFg,
                        onClick = {
                            showMoreToolsSheet = false
                            openDoc?.let { onLaunchToolForDocument(ActiveToolDialog.COMPRESS, it.id) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = Icons.Filled.Lock,
                        label = context.getString(R.string.reader_tool_password),
                        bgColor = TileSlateBlueBg,
                        fgColor = TileSlateBlueFg,
                        onClick = {
                            showMoreToolsSheet = false
                            openDoc?.let { onLaunchToolForDocument(ActiveToolDialog.PROTECT, it.id) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Row 2: Organize pages | Rotate pages | Extract text | Watermark
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ColoredToolTile(
                        icon = KrasIcons.SwapVert,
                        label = context.getString(R.string.reader_tool_organize),
                        bgColor = TileEmeraldBg,
                        fgColor = TileEmeraldFg,
                        onClick = {
                            showMoreToolsSheet = false
                            openDoc?.let { onLaunchToolForDocument(ActiveToolDialog.REORDER, it.id) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.RotateRight,
                        label = context.getString(R.string.reader_tool_rotate_pages),
                        bgColor = TileTealBg,
                        fgColor = TileTealFg,
                        onClick = {
                            showMoreToolsSheet = false
                            openDoc?.let { onLaunchToolForDocument(ActiveToolDialog.ROTATE, it.id) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.TextSnippet,
                        label = context.getString(R.string.reader_tool_recognize_text),
                        bgColor = TileOliveBg,
                        fgColor = TileOliveFg,
                        onClick = {
                            showMoreToolsSheet = false
                            viewModel.extractCurrentPageText()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.Watermark,
                        label = context.getString(R.string.reader_tool_watermark),
                        bgColor = TileAmberBg,
                        fgColor = TileAmberFg,
                        onClick = {
                            showMoreToolsSheet = false
                            openDoc?.let { onLaunchToolForDocument(ActiveToolDialog.WATERMARK, it.id) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Row 3: Add Text | PDF to Images | Read aloud | Reading Mode
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ColoredToolTile(
                        icon = KrasIcons.TextFields,
                        label = context.getString(R.string.reader_tool_add_text),
                        bgColor = TilePlumBg,
                        fgColor = TilePlumFg,
                        onClick = {
                            showMoreToolsSheet = false
                            viewModel.setActiveTool(ReaderToolMode.EDIT_TEXT)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.PhotoLibrary,
                        label = context.getString(R.string.reader_tool_to_images),
                        bgColor = TileNavyBg,
                        fgColor = TileNavyFg,
                        onClick = {
                            showMoreToolsSheet = false
                            openDoc?.let { onLaunchToolForDocument(ActiveToolDialog.PDF_TO_IMAGES, it.id) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.VolumeUp,
                        label = context.getString(R.string.reader_read_aloud),
                        bgColor = TileNavyBg,
                        fgColor = TileNavyFg,
                        onClick = {
                            showMoreToolsSheet = false
                            viewModel.toggleReadAloud(context.getString(R.string.pdf_to_text_empty))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.Contrast,
                        label = context.getString(R.string.reader_tool_night),
                        bgColor = TileIndigoBg,
                        fgColor = TileIndigoFg,
                        onClick = {
                            showMoreToolsSheet = false
                            viewModel.cycleReadingFilter()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    // Add Text Stamp Dialog
    pendingTextPlacement?.let { placement ->
        var inputText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingTextPlacement = null },
            title = { Text(context.getString(R.string.reader_annot_add_text_title)) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text(context.getString(R.string.reader_annot_text_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addAnnotation(
                            PageAnnotation.TextStamp(
                                id = System.nanoTime(),
                                pageIndex = placement.pageIndex,
                                x = placement.x,
                                y = placement.y,
                                text = inputText.trim(),
                                colorArgb = uiState.activeColorArgb
                            )
                        )
                        pendingTextPlacement = null
                    },
                    enabled = inputText.isNotBlank()
                ) {
                    Text(context.getString(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextPlacement = null }) {
                    Text(context.getString(R.string.action_cancel))
                }
            }
        )
    }

    // Add Sticky Comment Dialog
    pendingCommentPlacement?.let { placement ->
        var commentText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingCommentPlacement = null },
            title = { Text(context.getString(R.string.reader_annot_add_comment_title)) },
            text = {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text(context.getString(R.string.reader_annot_comment_hint)) },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addAnnotation(
                            PageAnnotation.StickyComment(
                                id = System.nanoTime(),
                                pageIndex = placement.pageIndex,
                                x = placement.x,
                                y = placement.y,
                                text = commentText.trim(),
                                colorArgb = uiState.activeColorArgb
                            )
                        )
                        pendingCommentPlacement = null
                    },
                    enabled = commentText.isNotBlank()
                ) {
                    Text(context.getString(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCommentPlacement = null }) {
                    Text(context.getString(R.string.action_cancel))
                }
            }
        )
    }

    // Inspect / Delete Sticky Comment Dialog
    inspectingComment?.let { comment ->
        AlertDialog(
            onDismissRequest = { inspectingComment = null },
            title = { Text(context.getString(R.string.reader_tool_comment)) },
            text = {
                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                TextButton(onClick = { inspectingComment = null }) {
                    Text(context.getString(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.removeAnnotation(comment.id)
                        inspectingComment = null
                    }
                ) {
                    Text(
                        text = context.getString(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
    }

    // Interactive Finger-Draw Signature Pad Dialog
    if (showSignaturePadDialog) {
        SignaturePadDialog(
            inkColor = Color(uiState.activeColorArgb),
            onDismiss = {
                showSignaturePadDialog = false
                pendingSignPlacement = null
            },
            onConfirm = { strokes ->
                viewModel.setSavedSignature(strokes)
                showSignaturePadDialog = false
                pendingSignPlacement?.let { placement ->
                    viewModel.addAnnotation(
                        PageAnnotation.SignatureStamp(
                            id = System.nanoTime(),
                            pageIndex = placement.pageIndex,
                            x = placement.x,
                            y = placement.y,
                            widthRatio = 0.30f,
                            strokes = strokes,
                            colorArgb = uiState.activeColorArgb
                        )
                    )
                    pendingSignPlacement = null
                }
            }
        )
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

@Composable
private fun ReaderBottomActionItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ReflowReadingCanvas(
    pageIndex: Int,
    pageCount: Int,
    text: String?,
    isLoading: Boolean,
    fontSizeSp: Float,
    readingFilter: ReadingColorFilter,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onExitReflow: () -> Unit
) {
    val context = LocalContext.current
    val bgColor = when (readingFilter) {
        ReadingColorFilter.SEPIA -> Color(0xFFF3EBDC)
        else -> MaterialTheme.colorScheme.background
    }
    val fgColor = when (readingFilter) {
        ReadingColorFilter.SEPIA -> Color(0xFF2B2318)
        else -> MaterialTheme.colorScheme.onBackground
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(top = 92.dp, bottom = 92.dp, start = 20.dp, end = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDecreaseFont,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("A-", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onIncreaseFont,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("A+", fontWeight = FontWeight.Bold)
                }
            }
            TextButton(onClick = onExitReflow) {
                Text(context.getString(R.string.reader_pdf_view))
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopStart
        ) {
            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                text.isNullOrBlank() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = context.getString(R.string.pdf_to_text_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = fgColor.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        SelectionContainer {
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * 1.55f).sp
                                ),
                                color = fgColor
                            )
                        }
                    }
                }
            }
        }

        if (pageCount > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onPrevPage, enabled = pageIndex > 0) {
                    Text("‹ ${pageIndex}")
                }
                Text(
                    text = "${pageIndex + 1} / $pageCount",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFamily,
                    color = fgColor.copy(alpha = 0.75f)
                )
                TextButton(onClick = onNextPage, enabled = pageIndex < pageCount - 1) {
                    Text("${pageIndex + 2} ›")
                }
            }
        }
    }
}

@Composable
private fun SignaturePadDialog(
    inkColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (List<List<NormalizedPoint>>) -> Unit
) {
    val context = LocalContext.current
    val strokes = remember { mutableStateListOf<List<NormalizedPoint>>() }
    var currentStroke by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var padSize by remember { mutableStateOf(IntSize.Zero) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.reader_signature_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = context.getString(R.string.reader_signature_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .onSizeChanged { padSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    if (padSize.width > 0 && padSize.height > 0) {
                                        currentStroke = listOf(
                                            NormalizedPoint(
                                                (offset.x / padSize.width).coerceIn(0f, 1f),
                                                (offset.y / padSize.height).coerceIn(0f, 1f)
                                            )
                                        )
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    if (padSize.width > 0 && padSize.height > 0) {
                                        val pt = NormalizedPoint(
                                            (change.position.x / padSize.width).coerceIn(0f, 1f),
                                            (change.position.y / padSize.height).coerceIn(0f, 1f)
                                        )
                                        currentStroke = currentStroke + pt
                                    }
                                },
                                onDragEnd = {
                                    if (currentStroke.size >= 2) {
                                        strokes.add(currentStroke)
                                    }
                                    currentStroke = emptyList()
                                },
                                onDragCancel = {
                                    currentStroke = emptyList()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Subtle signature baseline
                        drawLine(
                            color = Color(0xFFD0D5DD),
                            start = Offset(24f, size.height * 0.78f),
                            end = Offset(size.width - 24f, size.height * 0.78f),
                            strokeWidth = 2f
                        )
                        val allStrokes = strokes.toList() + listOfNotNull(currentStroke.takeIf { it.size >= 2 })
                        allStrokes.forEach { pts ->
                            val path = Path().apply {
                                moveTo(pts.first().x * size.width, pts.first().y * size.height)
                                for (i in 1 until pts.size) {
                                    lineTo(pts[i].x * size.width, pts[i].y * size.height)
                                }
                            }
                            drawPath(
                                path = path,
                                color = inkColor,
                                style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(strokes.toList()) },
                enabled = strokes.isNotEmpty()
            ) {
                Text(context.getString(R.string.reader_signature_use))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (strokes.isNotEmpty()) {
                    TextButton(onClick = { strokes.clear() }) {
                        Text(context.getString(R.string.reader_signature_clear))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(context.getString(R.string.action_cancel))
                }
            }
        }
    )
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
    renderVersion: Int,
    isSearchHit: Boolean,
    colorFilter: ColorFilter?,
    activeTool: ReaderToolMode,
    activeColorArgb: Int,
    pageAnnotations: List<PageAnnotation>,
    getExactCachedBitmap: (Int) -> Bitmap?,
    getBestCachedBitmap: (Int) -> Bitmap?,
    getCachedAspectRatio: () -> Float?,
    renderPage: suspend (Int) -> Result<Bitmap>,
    onAddAnnotation: (PageAnnotation) -> Unit,
    onTapPlacement: (Int, Float, Float) -> Unit,
    onInspectComment: (PageAnnotation.StickyComment) -> Unit
) {
    val context = LocalContext.current
    var bitmap by remember(pageIndex) { mutableStateOf(getBestCachedBitmap(renderWidthPx)) }
    var aspectRatio by remember(pageIndex) { mutableFloatStateOf(getCachedAspectRatio() ?: 0.707f) }
    var failed by remember(pageIndex) { mutableStateOf(false) }

    var pageBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var liveDragPoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }

    LaunchedEffect(pageIndex, renderWidthPx, rotationDegrees, renderVersion) {
        val exactCached = getExactCachedBitmap(renderWidthPx)
        if (exactCached != null) {
            bitmap = exactCached
            getCachedAspectRatio()?.let { aspectRatio = it }
            failed = false
            return@LaunchedEffect
        }
        failed = false

        val previewWidth = PdfReaderViewModel.FAST_PREVIEW_WIDTH_PX
        if (bitmap == null && renderWidthPx > previewWidth + 120) {
            val preview = getExactCachedBitmap(previewWidth)
                ?: renderPage(previewWidth).getOrNull()
            if (preview != null) {
                bitmap = preview
                getCachedAspectRatio()?.let { aspectRatio = it }
            }
        }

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

    val isDragTool = activeTool == ReaderToolMode.HIGHLIGHT || activeTool == ReaderToolMode.DRAW
    val isTapTool = activeTool == ReaderToolMode.EDIT_TEXT ||
        activeTool == ReaderToolMode.COMMENT ||
        activeTool == ReaderToolMode.FILL_SIGN

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(4.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = if (isSearchHit) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { pageBoxSize = it }
                .then(
                    if (isDragTool) {
                        Modifier.pointerInput(pageIndex, activeTool, activeColorArgb) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                        liveDragPoints = listOf(
                                            NormalizedPoint(
                                                (offset.x / pageBoxSize.width).coerceIn(0f, 1f),
                                                (offset.y / pageBoxSize.height).coerceIn(0f, 1f)
                                            )
                                        )
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                        val pt = NormalizedPoint(
                                            (change.position.x / pageBoxSize.width).coerceIn(0f, 1f),
                                            (change.position.y / pageBoxSize.height).coerceIn(0f, 1f)
                                        )
                                        liveDragPoints = liveDragPoints + pt
                                    }
                                },
                                onDragEnd = {
                                    if (liveDragPoints.size >= 2) {
                                        val isHighlight = activeTool == ReaderToolMode.HIGHLIGHT
                                        onAddAnnotation(
                                            PageAnnotation.Stroke(
                                                id = System.nanoTime(),
                                                pageIndex = pageIndex,
                                                points = liveDragPoints,
                                                colorArgb = activeColorArgb,
                                                widthRatio = if (isHighlight) 0.032f else 0.0065f,
                                                isHighlighter = isHighlight
                                            )
                                        )
                                    }
                                    liveDragPoints = emptyList()
                                },
                                onDragCancel = { liveDragPoints = emptyList() }
                            )
                        }
                    } else if (isTapTool) {
                        Modifier.pointerInput(pageIndex, activeTool) {
                            detectTapGestures { offset ->
                                if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                    val nx = (offset.x / pageBoxSize.width).coerceIn(0.03f, 0.97f)
                                    val ny = (offset.y / pageBoxSize.height).coerceIn(0.03f, 0.97f)
                                    onTapPlacement(pageIndex, nx, ny)
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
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

            // Live Vector Annotation Overlay (Highlights, Pen Drawings, Signatures)
            if (pageAnnotations.isNotEmpty() || liveDragPoints.size >= 2) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    pageAnnotations.forEach { annot ->
                        when (annot) {
                            is PageAnnotation.Stroke -> {
                                if (annot.points.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(annot.points.first().x * size.width, annot.points.first().y * size.height)
                                        for (i in 1 until annot.points.size) {
                                            lineTo(annot.points[i].x * size.width, annot.points[i].y * size.height)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = Color(annot.colorArgb).copy(alpha = if (annot.isHighlighter) 0.38f else 0.96f),
                                        style = Stroke(
                                            width = (annot.widthRatio * size.width).coerceAtLeast(3f),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }
                            is PageAnnotation.SignatureStamp -> {
                                val sigW = (annot.widthRatio * size.width).coerceIn(40f, size.width * 0.7f)
                                val sigH = sigW * 0.42f
                                val originX = (annot.x * size.width - sigW / 2f).coerceIn(4f, (size.width - sigW - 4f).coerceAtLeast(0f))
                                val originY = (annot.y * size.height - sigH / 2f).coerceIn(4f, (size.height - sigH - 4f).coerceAtLeast(0f))
                                annot.strokes.forEach { strokePts ->
                                    if (strokePts.size >= 2) {
                                        val path = Path().apply {
                                            moveTo(originX + strokePts.first().x * sigW, originY + strokePts.first().y * sigH)
                                            for (i in 1 until strokePts.size) {
                                                lineTo(originX + strokePts[i].x * sigW, originY + strokePts[i].y * sigH)
                                            }
                                        }
                                        drawPath(
                                            path = path,
                                            color = Color(annot.colorArgb),
                                            style = Stroke(
                                                width = (sigW * 0.022f).coerceIn(2.2f, 6f),
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round
                                            )
                                        )
                                    }
                                }
                            }
                            else -> Unit
                        }
                    }

                    if (liveDragPoints.size >= 2) {
                        val isHighlight = activeTool == ReaderToolMode.HIGHLIGHT
                        val path = Path().apply {
                            moveTo(liveDragPoints.first().x * size.width, liveDragPoints.first().y * size.height)
                            for (i in 1 until liveDragPoints.size) {
                                lineTo(liveDragPoints[i].x * size.width, liveDragPoints[i].y * size.height)
                            }
                        }
                        drawPath(
                            path = path,
                            color = Color(activeColorArgb).copy(alpha = if (isHighlight) 0.38f else 0.96f),
                            style = Stroke(
                                width = ((if (isHighlight) 0.032f else 0.0065f) * size.width).coerceAtLeast(3f),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
            }

            // Text Stamp & Sticky Comment Compose Overlays (crisp Arabic/English & tappable pins)
            val overlayDensity = LocalDensity.current
            if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                val boxWdp = with(overlayDensity) { pageBoxSize.width.toDp() }
                val boxHdp = with(overlayDensity) { pageBoxSize.height.toDp() }

                pageAnnotations.forEach { annot ->
                    when (annot) {
                        is PageAnnotation.TextStamp -> {
                            Text(
                                text = annot.text,
                                color = Color(annot.colorArgb),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset(
                                        x = (boxWdp * annot.x).coerceIn(4.dp, (boxWdp - 40.dp).coerceAtLeast(4.dp)),
                                        y = (boxHdp * annot.y - 10.dp).coerceIn(4.dp, (boxHdp - 24.dp).coerceAtLeast(4.dp))
                                    )
                            )
                        }
                        is PageAnnotation.StickyComment -> {
                            Surface(
                                onClick = { onInspectComment(annot) },
                                shape = RoundedCornerShape(6.dp),
                                color = Color(annot.colorArgb),
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset(
                                        x = (boxWdp * annot.x - 13.dp).coerceIn(2.dp, (boxWdp - 28.dp).coerceAtLeast(2.dp)),
                                        y = (boxHdp * annot.y - 13.dp).coerceIn(2.dp, (boxHdp - 28.dp).coerceAtLeast(2.dp))
                                    )
                                    .size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = KrasIcons.Comment,
                                        contentDescription = annot.text,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        else -> Unit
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
