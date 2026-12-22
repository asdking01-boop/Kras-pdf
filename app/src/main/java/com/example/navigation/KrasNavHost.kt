package com.example.navigation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.core.KrasPdfAppContainer
import com.example.core.PdfShareAndPrint
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.ReaderToolMode
import com.example.presentation.favorites.FavoritesScreen
import com.example.presentation.files.FilesScreen
import com.example.presentation.home.HomeScreen
import com.example.presentation.reader.PdfReaderScreen
import com.example.presentation.reader.PdfReaderViewModel
import com.example.presentation.settings.SettingsScreen
import com.example.presentation.tools.ActiveToolDialog
import com.example.presentation.tools.ToolsScreen
import com.example.presentation.workspace.WorkspaceEvent
import com.example.presentation.workspace.WorkspaceViewModel

@Composable
fun KrasPdfAppRoot(
    appContainer: KrasPdfAppContainer,
    incomingPdfUri: Uri?,
    onIncomingUriHandled: () -> Unit,
    workspaceViewModel: WorkspaceViewModel
) {
    val context = LocalContext.current
    val latestContext by rememberUpdatedState(context)
    val navController = rememberNavController()
    val uiState by workspaceViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingToolDialog by remember { mutableStateOf(ActiveToolDialog.NONE) }
    var pendingToolDocId by remember { mutableStateOf<Long?>(null) }
    var pendingExportDocument by remember { mutableStateOf<PdfDocumentItem?>(null) }

    // Android Storage Access Framework PDF importer (zero broad storage permissions)
    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            workspaceViewModel.importPdfFromUri(uri, openAfterImport = true)
        }
    }

    // Android Storage Access Framework PDF exporter ("Save Copy to Device")
    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val doc = pendingExportDocument
        pendingExportDocument = null
        if (uri != null && doc != null) {
            workspaceViewModel.exportDocumentToDevice(latestContext, doc, uri)
        }
    }

    fun requestExportDocument(doc: PdfDocumentItem) {
        pendingExportDocument = doc
        exportPdfLauncher.launch(doc.displayName)
    }

    // Android Zero-Permission Photo Picker for Images to PDF
    val pickImagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            workspaceViewModel.createPdfFromImages(
                title = "Photos_${System.currentTimeMillis() % 10000}",
                uris = uris
            )
        }
    }

    // Handle external ACTION_VIEW and ACTION_SEND PDF intents
    LaunchedEffect(incomingPdfUri) {
        if (incomingPdfUri != null) {
            workspaceViewModel.importPdfFromUri(incomingPdfUri, openAfterImport = true)
            onIncomingUriHandled()
        }
    }

    // Observe localized workspace snackbar, share & navigation events
    LaunchedEffect(Unit) {
        workspaceViewModel.events.collect { event ->
            when (event) {
                is WorkspaceEvent.ShowLocalizedMessage -> {
                    val msg = if (event.formatArgs.isEmpty()) {
                        latestContext.getString(event.resId)
                    } else {
                        latestContext.getString(event.resId, *event.formatArgs.toTypedArray())
                    }
                    snackbarHostState.showSnackbar(msg)
                }
                is WorkspaceEvent.OpenDocument -> {
                    navController.navigate(KrasRoutes.readerRoute(event.documentId, event.page))
                }
                is WorkspaceEvent.ShareImages -> {
                    val ok = PdfShareAndPrint.shareImages(latestContext, event.files, event.title)
                    if (!ok) {
                        snackbarHostState.showSnackbar(latestContext.getString(R.string.error_share_or_print))
                    }
                }
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopLevelNav = TopLevelDestination.entries.any { it.route == currentRoute }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openReader(
        docId: Long,
        page: Int = -1,
        tool: ReaderToolMode = ReaderToolMode.NONE,
        readAloud: Boolean = false
    ) {
        navController.navigate(
            KrasRoutes.readerRoute(
                documentId = docId,
                page = page,
                tool = tool.name,
                readAloud = readAloud
            )
        )
    }

    fun openSettings() {
        navController.navigate(KrasRoutes.SETTINGS) {
            launchSingleTop = true
        }
    }

    fun launchPhotoPicker() {
        pickImagesLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = if (showTopLevelNav || currentRoute == KrasRoutes.SETTINGS) {
                WindowInsets.safeDrawing
            } else {
                WindowInsets(0, 0, 0, 0)
            },
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavRail) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            thickness = 0.6.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            TopLevelDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = context.getString(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = context.getString(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = Color.Transparent,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TopLevelDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = context.getString(dest.labelRes)
                                    )
                                },
                                label = { Text(context.getString(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = KrasRoutes.HOME,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(KrasRoutes.HOME) {
                            HomeScreen(
                                uiState = uiState,
                                onOpenDocument = { id, page -> openReader(id, page) },
                                onOpenDocumentWithTool = { id, page, tool, readAloud ->
                                    openReader(id, page, tool, readAloud)
                                },
                                onOpenSettings = { openSettings() },
                                onImportPdf = { importPdfLauncher.launch(arrayOf("application/pdf")) },
                                onOpenCreatePdf = {
                                    pendingToolDialog = ActiveToolDialog.CREATE_TEXT
                                    pendingToolDocId = null
                                    navigateTopLevel(KrasRoutes.TOOLS)
                                },
                                onImagesToPdf = { launchPhotoPicker() },
                                onOpenMergeTool = {
                                    pendingToolDialog = ActiveToolDialog.MERGE
                                    pendingToolDocId = null
                                    navigateTopLevel(KrasRoutes.TOOLS)
                                },
                                onOpenCompressTool = {
                                    pendingToolDialog = ActiveToolDialog.COMPRESS
                                    pendingToolDocId = null
                                    navigateTopLevel(KrasRoutes.TOOLS)
                                },
                                onToggleLayout = { workspaceViewModel.setLayoutMode(it) },
                                onToggleFavorite = { workspaceViewModel.toggleFavorite(it) },
                                onRenameDocument = { doc, name -> workspaceViewModel.renameDocument(doc, name) },
                                onDuplicateDocument = { workspaceViewModel.duplicateDocument(it) },
                                onMoveDocument = { id, folder -> workspaceViewModel.moveDocumentToFolder(id, folder) },
                                onExportDocument = { requestExportDocument(it) },
                                onDeleteDocument = { workspaceViewModel.deleteDocument(it) },
                                onRequestThumbnail = { workspaceViewModel.ensureThumbnail(it) },
                                onShareOrPrintError = { workspaceViewModel.emitMessage(R.string.error_share_or_print) }
                            )
                        }

                        composable(KrasRoutes.FILES) {
                            FilesScreen(
                                uiState = uiState,
                                onOpenDocument = { id, page -> openReader(id, page) },
                                onOpenSettings = { openSettings() },
                                onImportPdf = { importPdfLauncher.launch(arrayOf("application/pdf")) },
                                onPickPhotosForPdf = { launchPhotoPicker() },
                                onSelectFolderFilter = { workspaceViewModel.setActiveFolderFilter(it) },
                                onToggleLayout = { workspaceViewModel.setLayoutMode(it) },
                                onToggleFavorite = { workspaceViewModel.toggleFavorite(it) },
                                onRenameDocument = { doc, name -> workspaceViewModel.renameDocument(doc, name) },
                                onDuplicateDocument = { workspaceViewModel.duplicateDocument(it) },
                                onMoveDocument = { id, folder -> workspaceViewModel.moveDocumentToFolder(id, folder) },
                                onExportDocument = { requestExportDocument(it) },
                                onDeleteDocument = { workspaceViewModel.deleteDocument(it) },
                                onCreateFolder = { workspaceViewModel.createFolder(it) },
                                onDeleteFolder = { workspaceViewModel.deleteFolder(it) },
                                onBatchDelete = { workspaceViewModel.batchDelete(it) },
                                onBatchFavorite = { docs, fav -> workspaceViewModel.batchFavorite(docs, fav) },
                                onBatchMove = { docs, folder -> workspaceViewModel.batchMoveToFolder(docs, folder) },
                                onBatchMerge = { docs, outName -> workspaceViewModel.mergeDocuments(docs, outName) },
                                onRequestThumbnail = { workspaceViewModel.ensureThumbnail(it) },
                                onShareOrPrintError = { workspaceViewModel.emitMessage(R.string.error_share_or_print) }
                            )
                        }

                        composable(KrasRoutes.TOOLS) {
                            ToolsScreen(
                                uiState = uiState,
                                initialDialog = pendingToolDialog,
                                preselectedDocumentId = pendingToolDocId,
                                onConsumeInitialDialog = { pendingToolDialog = ActiveToolDialog.NONE },
                                onOpenSettings = { openSettings() },
                                onPickImagesForPdf = { launchPhotoPicker() },
                                onCreateTextOrBlankPdf = { title, body, size, landscape ->
                                    workspaceViewModel.createTextOrBlankPdf(title, body, size, landscape)
                                },
                                onMergePdfs = { docs, out -> workspaceViewModel.mergeDocuments(docs, out) },
                                onSplitExtractPages = { src, pages, out -> workspaceViewModel.splitExtractPages(src, pages, out) },
                                onReorderPages = { src, order, out -> workspaceViewModel.reorderPages(src, order, out) },
                                onRotatePdf = { src, angle, page -> workspaceViewModel.rotateDocument(src, angle, page) },
                                onDeletePages = { src, pages -> workspaceViewModel.deletePages(src, pages) },
                                onExtractAllText = { src, onResult -> workspaceViewModel.extractAllText(src, onResult) },
                                onCompressPdf = { src, level -> workspaceViewModel.compressDocument(src, level) },
                                onProtectPdf = { src, pass -> workspaceViewModel.protectDocument(src, pass) },
                                onUnlockPdf = { src, pass -> workspaceViewModel.unlockDocument(src, pass) },
                                onWatermarkPdf = { src, text, opacity, pageNums ->
                                    workspaceViewModel.watermarkDocument(src, text, opacity, pageNums)
                                },
                                onExportPdfToImages = { src, pages -> workspaceViewModel.exportPagesToImages(src, pages) },
                                onTextCopied = { workspaceViewModel.emitMessage(R.string.msg_copied_clipboard) }
                            )
                        }

                        composable(KrasRoutes.SPACES) {
                            FavoritesScreen(
                                uiState = uiState,
                                onOpenDocument = { id, page -> openReader(id, page) },
                                onOpenSettings = { openSettings() },
                                onToggleFavorite = { workspaceViewModel.toggleFavorite(it) },
                                onRenameDocument = { doc, name -> workspaceViewModel.renameDocument(doc, name) },
                                onDuplicateDocument = { workspaceViewModel.duplicateDocument(it) },
                                onMoveDocument = { id, folder -> workspaceViewModel.moveDocumentToFolder(id, folder) },
                                onExportDocument = { requestExportDocument(it) },
                                onDeleteDocument = { workspaceViewModel.deleteDocument(it) },
                                onDeleteBookmark = { workspaceViewModel.deleteBookmark(it) },
                                onRequestThumbnail = { workspaceViewModel.ensureThumbnail(it) },
                                onShareOrPrintError = { workspaceViewModel.emitMessage(R.string.error_share_or_print) }
                            )
                        }

                        composable(KrasRoutes.SETTINGS) {
                            SettingsScreen(
                                uiState = uiState,
                                onNavigateBack = { navController.popBackStack() },
                                onSelectTheme = { workspaceViewModel.setTheme(it) },
                                onSelectLanguage = { workspaceViewModel.setLanguage(it) },
                                onSelectDefaultViewMode = { workspaceViewModel.setDefaultViewMode(it) },
                                onSelectDefaultZoom = { workspaceViewModel.setDefaultZoom(it) },
                                onSelectReadingFilter = { workspaceViewModel.setReadingFilter(it) },
                                onToggleKeepScreenOn = { workspaceViewModel.setKeepScreenOn(it) },
                                onClearCache = { workspaceViewModel.clearCache() }
                            )
                        }

                        composable(
                            route = KrasRoutes.READER,
                            arguments = listOf(
                                navArgument("documentId") { type = NavType.LongType },
                                navArgument("page") {
                                    type = NavType.IntType
                                    defaultValue = -1
                                },
                                navArgument("tool") {
                                    type = NavType.StringType
                                    defaultValue = "NONE"
                                },
                                navArgument("readAloud") {
                                    type = NavType.BoolType
                                    defaultValue = false
                                }
                            ),
                            enterTransition = { fadeIn(animationSpec = tween(100)) },
                            exitTransition = { fadeOut(animationSpec = tween(100)) },
                            popEnterTransition = { fadeIn(animationSpec = tween(100)) },
                            popExitTransition = { fadeOut(animationSpec = tween(100)) }
                        ) { entry ->
                            val docId = entry.arguments?.getLong("documentId") ?: -1L
                            val pageArg = entry.arguments?.getInt("page") ?: -1
                            val toolName = entry.arguments?.getString("tool") ?: "NONE"
                            val readAloudArg = entry.arguments?.getBoolean("readAloud") ?: false
                            val parsedTool = runCatching { ReaderToolMode.valueOf(toolName) }
                                .getOrDefault(ReaderToolMode.NONE)

                            val readerVm: PdfReaderViewModel = viewModel(
                                factory = PdfReaderViewModel.factory(
                                    documentId = docId,
                                    initialPage = pageArg,
                                    initialTool = parsedTool,
                                    autoStartReadAloud = readAloudArg,
                                    repository = appContainer.documentRepository,
                                    preferencesRepository = appContainer.preferencesRepository,
                                    readAloudController = appContainer.readAloudController
                                )
                            )
                            PdfReaderScreen(
                                viewModel = readerVm,
                                onNavigateBack = { navController.popBackStack() },
                                onExportDocument = { requestExportDocument(it) },
                                onLaunchToolForDocument = { dialog, targetDocId ->
                                    pendingToolDialog = dialog
                                    pendingToolDocId = targetDocId
                                    navController.popBackStack()
                                    navigateTopLevel(KrasRoutes.TOOLS)
                                }
                            )
                        }
                    }

                    if (uiState.isBusy) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
