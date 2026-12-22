package com.example.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.PdfShareAndPrint
import com.example.domain.model.LayoutMode
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.ReaderToolMode
import com.example.domain.model.SortOption
import com.example.presentation.components.AcrobatDocumentRow
import com.example.presentation.components.AcrobatTopBar
import com.example.presentation.components.ColoredToolTile
import com.example.presentation.components.DeleteDocumentDialog
import com.example.presentation.components.DocumentGridCard
import com.example.presentation.components.EmptyDocumentsIllustration
import com.example.presentation.components.MoveToFolderDialog
import com.example.presentation.components.QuickDocumentPickerDialog
import com.example.presentation.components.RenameDocumentDialog
import com.example.presentation.workspace.WorkspaceUiState
import com.example.ui.icons.KrasIcons
import com.example.ui.theme.TileCrimsonBg
import com.example.ui.theme.TileCrimsonFg
import com.example.ui.theme.TileEmeraldBg
import com.example.ui.theme.TileEmeraldFg
import com.example.ui.theme.TileIndigoBg
import com.example.ui.theme.TileIndigoFg
import com.example.ui.theme.TileNavyBg
import com.example.ui.theme.TileNavyFg
import com.example.ui.theme.TilePlumBg
import com.example.ui.theme.TilePlumFg
import com.example.ui.theme.TileTealBg
import com.example.ui.theme.TileTealFg
import java.io.File

private enum class HomePickerAction {
    NONE,
    EDIT_PDF,
    READ_ALOUD,
    FILL_SIGN
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: WorkspaceUiState,
    onOpenDocument: (Long, Int) -> Unit,
    onOpenDocumentWithTool: (Long, Int, ReaderToolMode, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onImportPdf: () -> Unit,
    onOpenCreatePdf: () -> Unit,
    onImagesToPdf: () -> Unit,
    onOpenMergeTool: () -> Unit,
    onOpenCompressTool: () -> Unit,
    onToggleLayout: (LayoutMode) -> Unit,
    onToggleFavorite: (PdfDocumentItem) -> Unit,
    onRenameDocument: (PdfDocumentItem, String) -> Unit,
    onDuplicateDocument: (PdfDocumentItem) -> Unit,
    onMoveDocument: (Long, String) -> Unit,
    onExportDocument: (PdfDocumentItem) -> Unit,
    onDeleteDocument: (PdfDocumentItem) -> Unit,
    onRequestThumbnail: (PdfDocumentItem) -> Unit,
    onShareOrPrintError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Recent, 1 = Starred, 2 = On device
    var sortOption by remember { mutableStateOf(SortOption.DATE) }
    var tabOverflowOpen by remember { mutableStateOf(false) }

    var showReadAloudBanner by remember { mutableStateOf(true) }
    var showCompressBanner by remember { mutableStateOf(true) }
    var showQuickAddSheet by remember { mutableStateOf(false) }
    var pickerAction by remember { mutableStateOf(HomePickerAction.NONE) }

    var renameTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var deleteTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var moveTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }

    val displayedDocs = remember(uiState.documents, uiState.favorites, selectedTab, searchQuery, sortOption) {
        val baseList = when (selectedTab) {
            1 -> uiState.favorites
            2 -> uiState.documents
            else -> uiState.documents.sortedByDescending { maxOf(it.lastOpenedAt, it.lastModified) }
        }
        val searched = if (searchQuery.isBlank()) baseList else baseList.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.folderName.contains(searchQuery, ignoreCase = true)
        }
        when (sortOption) {
            SortOption.NAME -> searched.sortedBy { it.displayName.lowercase() }
            SortOption.SIZE -> searched.sortedByDescending { it.fileSizeBytes }
            SortOption.DATE -> if (selectedTab == 0) {
                searched.sortedByDescending { maxOf(it.lastOpenedAt, it.lastModified) }
            } else {
                searched.sortedByDescending { it.lastModified }
            }
        }
    }

    val isGrid = uiState.preferences.layoutMode == LayoutMode.GRID

    fun launchActionOrPick(action: HomePickerAction) {
        val eligible = uiState.documents.filter { !it.isPasswordProtected }
        if (eligible.size == 1) {
            val doc = eligible.first()
            when (action) {
                HomePickerAction.EDIT_PDF -> onOpenDocumentWithTool(doc.id, doc.lastReadPage, ReaderToolMode.EDIT_TEXT, false)
                HomePickerAction.READ_ALOUD -> onOpenDocumentWithTool(doc.id, doc.lastReadPage, ReaderToolMode.NONE, true)
                HomePickerAction.FILL_SIGN -> onOpenDocumentWithTool(doc.id, doc.lastReadPage, ReaderToolMode.FILL_SIGN, false)
                HomePickerAction.NONE -> Unit
            }
        } else {
            pickerAction = action
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item(key = "top_bar") {
                AcrobatTopBar(
                    onSearchClick = {
                        searchVisible = !searchVisible
                        if (!searchVisible) searchQuery = ""
                    },
                    onSettingsClick = onOpenSettings
                )
            }

            item(key = "search_bar") {
                AnimatedVisibility(visible = searchVisible) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = context.getString(R.string.home_search_placeholder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = {
                                if (searchQuery.isNotEmpty()) searchQuery = "" else searchVisible = false
                            }) {
                                Icon(Icons.Filled.Close, contentDescription = context.getString(R.string.action_clear_search))
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("home_search_input")
                    )
                }
            }

            item(key = "welcome_header") {
                Text(
                    text = context.getString(R.string.home_welcome),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
                )
            }

            if (showReadAloudBanner || showCompressBanner) {
                item(key = "feature_banners") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(bottom = 20.dp)
                    ) {
                        if (showReadAloudBanner) {
                            item(key = "banner_read_aloud") {
                                FeatureHighlightBanner(
                                    icon = KrasIcons.VolumeUp,
                                    iconBg = TileNavyBg,
                                    iconFg = TileNavyFg,
                                    title = context.getString(R.string.banner_read_aloud_title),
                                    description = context.getString(R.string.banner_read_aloud_desc),
                                    onClick = { launchActionOrPick(HomePickerAction.READ_ALOUD) },
                                    onDismiss = { showReadAloudBanner = false }
                                )
                            }
                        }
                        if (showCompressBanner) {
                            item(key = "banner_compress") {
                                FeatureHighlightBanner(
                                    icon = KrasIcons.Compress,
                                    iconBg = TileCrimsonBg,
                                    iconFg = TileCrimsonFg,
                                    title = context.getString(R.string.banner_compress_title),
                                    description = context.getString(R.string.banner_compress_desc),
                                    onClick = onOpenCompressTool,
                                    onDismiss = { showCompressBanner = false }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "what_to_do_section") {
                Column(modifier = Modifier.padding(bottom = 18.dp)) {
                    Text(
                        text = context.getString(R.string.home_what_to_do),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "act_edit") {
                            ColoredToolTile(
                                icon = KrasIcons.EditPdf,
                                label = context.getString(R.string.reader_tool_edit),
                                bgColor = TilePlumBg,
                                fgColor = TilePlumFg,
                                onClick = { launchActionOrPick(HomePickerAction.EDIT_PDF) },
                                modifier = Modifier
                                    .width(78.dp)
                                    .testTag("quick_edit_pdf")
                            )
                        }
                        item(key = "act_read_aloud") {
                            ColoredToolTile(
                                icon = KrasIcons.VolumeUp,
                                label = context.getString(R.string.reader_read_aloud),
                                bgColor = TileNavyBg,
                                fgColor = TileNavyFg,
                                onClick = { launchActionOrPick(HomePickerAction.READ_ALOUD) },
                                modifier = Modifier
                                    .width(78.dp)
                                    .testTag("quick_read_aloud")
                            )
                        }
                        item(key = "act_fill_sign") {
                            ColoredToolTile(
                                icon = KrasIcons.FillSign,
                                label = context.getString(R.string.reader_tool_fill_sign),
                                bgColor = TileIndigoBg,
                                fgColor = TileIndigoFg,
                                onClick = { launchActionOrPick(HomePickerAction.FILL_SIGN) },
                                modifier = Modifier
                                    .width(78.dp)
                                    .testTag("quick_fill_sign")
                            )
                        }
                        item(key = "act_create") {
                            ColoredToolTile(
                                icon = KrasIcons.NoteAdd,
                                label = context.getString(R.string.action_create_pdf),
                                bgColor = TileTealBg,
                                fgColor = TileTealFg,
                                onClick = onOpenCreatePdf,
                                modifier = Modifier
                                    .width(78.dp)
                                    .testTag("quick_create_pdf")
                            )
                        }
                        item(key = "act_images") {
                            ColoredToolTile(
                                icon = KrasIcons.Image,
                                label = context.getString(R.string.action_images_to_pdf),
                                bgColor = TileEmeraldBg,
                                fgColor = TileEmeraldFg,
                                onClick = onImagesToPdf,
                                modifier = Modifier
                                    .width(78.dp)
                                    .testTag("quick_images_pdf")
                            )
                        }
                        item(key = "act_compress") {
                            ColoredToolTile(
                                icon = KrasIcons.Compress,
                                label = context.getString(R.string.reader_tool_compress),
                                bgColor = TileCrimsonBg,
                                fgColor = TileCrimsonFg,
                                onClick = onOpenCompressTool,
                                modifier = Modifier
                                    .width(78.dp)
                                    .testTag("quick_compress_pdf")
                            )
                        }
                    }
                }
            }

            item(key = "home_tabs") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val tabs = listOf(
                                R.string.home_tab_recent,
                                R.string.home_tab_starred,
                                R.string.home_tab_on_device
                            )
                            tabs.forEachIndexed { idx, labelRes ->
                                val active = selectedTab == idx
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clickable { selectedTab = idx }
                                        .padding(top = 6.dp)
                                        .testTag("home_tab_$idx")
                                ) {
                                    Text(
                                        text = context.getString(labelRes),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) {
                                            MaterialTheme.colorScheme.onBackground
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(2.5.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                if (active) MaterialTheme.colorScheme.onBackground
                                                else Color.Transparent
                                            )
                                    )
                                }
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { tabOverflowOpen = true },
                                modifier = Modifier.testTag("home_toggle_layout_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = context.getString(R.string.action_more_options),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = tabOverflowOpen,
                                onDismissRequest = { tabOverflowOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            context.getString(
                                                if (isGrid) R.string.action_list_view else R.string.action_grid_view
                                            )
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(if (isGrid) KrasIcons.ViewList else KrasIcons.GridView, null)
                                    },
                                    onClick = {
                                        tabOverflowOpen = false
                                        onToggleLayout(if (isGrid) LayoutMode.LIST else LayoutMode.GRID)
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(context.getString(R.string.files_sort_date)) },
                                    onClick = { sortOption = SortOption.DATE; tabOverflowOpen = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(context.getString(R.string.files_sort_name)) },
                                    onClick = { sortOption = SortOption.NAME; tabOverflowOpen = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(context.getString(R.string.files_sort_size)) },
                                    onClick = { sortOption = SortOption.SIZE; tabOverflowOpen = false }
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.7.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }

            if (displayedDocs.isEmpty()) {
                item(key = "empty_home") {
                    EmptyDocumentsIllustration(
                        title = if (selectedTab == 1) {
                            context.getString(R.string.favorites_tab_starred)
                        } else {
                            context.getString(R.string.home_empty_title)
                        },
                        subtitle = if (selectedTab == 1) {
                            context.getString(R.string.favorites_empty_starred)
                        } else {
                            context.getString(R.string.home_empty_subtitle)
                        },
                        actionLabel = if (selectedTab == 1) null else context.getString(R.string.action_import_pdf),
                        onAction = if (selectedTab == 1) null else onImportPdf
                    )
                }
            } else if (!isGrid) {
                items(displayedDocs, key = { "recent_list_${it.id}" }) { doc ->
                    AcrobatDocumentRow(
                        document = doc,
                        onClick = { onOpenDocument(doc.id, doc.lastReadPage) },
                        onToggleFavorite = { onToggleFavorite(doc) },
                        onRename = { renameTarget = doc },
                        onDuplicate = { onDuplicateDocument(doc) },
                        onMoveFolder = { moveTarget = doc },
                        onExportDevice = { onExportDocument(doc) },
                        onShare = {
                            if (!PdfShareAndPrint.sharePdf(context, File(doc.localPath), doc.displayName)) {
                                onShareOrPrintError()
                            }
                        },
                        onPrint = {
                            if (!PdfShareAndPrint.printPdf(context, File(doc.localPath), doc.displayName)) {
                                onShareOrPrintError()
                            }
                        },
                        onDelete = { deleteTarget = doc },
                        onRequestThumbnail = onRequestThumbnail
                    )
                }
            } else {
                val rows = displayedDocs.chunked(2)
                items(rows, key = { row -> "grid_row_${row.joinToString("_") { it.id.toString() }}" }) { rowDocs ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowDocs.forEach { doc ->
                            DocumentGridCard(
                                document = doc,
                                onClick = { onOpenDocument(doc.id, doc.lastReadPage) },
                                onToggleFavorite = { onToggleFavorite(doc) },
                                onRename = { renameTarget = doc },
                                onDuplicate = { onDuplicateDocument(doc) },
                                onMoveFolder = { moveTarget = doc },
                                onExportDevice = { onExportDocument(doc) },
                                onShare = {
                                    if (!PdfShareAndPrint.sharePdf(context, File(doc.localPath), doc.displayName)) {
                                        onShareOrPrintError()
                                    }
                                },
                                onPrint = {
                                    if (!PdfShareAndPrint.printPdf(context, File(doc.localPath), doc.displayName)) {
                                        onShareOrPrintError()
                                    }
                                },
                                onDelete = { deleteTarget = doc },
                                onRequestThumbnail = onRequestThumbnail,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowDocs.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Acrobat-style Sky-Blue Circular '+' FAB
        FloatingActionButton(
            onClick = { showQuickAddSheet = true },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
                .size(58.dp)
                .testTag("home_add_fab")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = context.getString(R.string.quick_add_title),
                modifier = Modifier.size(28.dp)
            )
        }
    }

    if (showQuickAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQuickAddSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = context.getString(R.string.quick_add_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ColoredToolTile(
                        icon = KrasIcons.FileOpen,
                        label = context.getString(R.string.action_import_pdf),
                        bgColor = TileNavyBg,
                        fgColor = TileNavyFg,
                        onClick = {
                            showQuickAddSheet = false
                            onImportPdf()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.NoteAdd,
                        label = context.getString(R.string.action_create_pdf),
                        bgColor = TileTealBg,
                        fgColor = TileTealFg,
                        onClick = {
                            showQuickAddSheet = false
                            onOpenCreatePdf()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.Image,
                        label = context.getString(R.string.action_images_to_pdf),
                        bgColor = TileEmeraldBg,
                        fgColor = TileEmeraldFg,
                        onClick = {
                            showQuickAddSheet = false
                            onImagesToPdf()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ColoredToolTile(
                        icon = KrasIcons.MergeType,
                        label = context.getString(R.string.action_merge_pdf),
                        bgColor = TileIndigoBg,
                        fgColor = TileIndigoFg,
                        onClick = {
                            showQuickAddSheet = false
                            onOpenMergeTool()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (pickerAction != HomePickerAction.NONE) {
        val currentAction = pickerAction
        val eligibleDocs = remember(uiState.documents) {
            uiState.documents.filter { !it.isPasswordProtected }
        }
        QuickDocumentPickerDialog(
            title = context.getString(R.string.reader_pick_doc_for_action),
            documents = eligibleDocs,
            onDismiss = { pickerAction = HomePickerAction.NONE },
            onSelect = { doc ->
                pickerAction = HomePickerAction.NONE
                when (currentAction) {
                    HomePickerAction.EDIT_PDF -> onOpenDocumentWithTool(doc.id, doc.lastReadPage, ReaderToolMode.EDIT_TEXT, false)
                    HomePickerAction.READ_ALOUD -> onOpenDocumentWithTool(doc.id, doc.lastReadPage, ReaderToolMode.NONE, true)
                    HomePickerAction.FILL_SIGN -> onOpenDocumentWithTool(doc.id, doc.lastReadPage, ReaderToolMode.FILL_SIGN, false)
                    HomePickerAction.NONE -> Unit
                }
            },
            onImportInstead = onImportPdf
        )
    }

    renameTarget?.let { target ->
        RenameDocumentDialog(
            document = target,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                onRenameDocument(target, newName)
                renameTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        DeleteDocumentDialog(
            document = target,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                onDeleteDocument(target)
                deleteTarget = null
            }
        )
    }

    moveTarget?.let { target ->
        MoveToFolderDialog(
            folders = uiState.folders,
            currentFolder = target.folderName,
            onDismiss = { moveTarget = null },
            onSelectFolder = { folder ->
                onMoveDocument(target.id, folder)
                moveTarget = null
            }
        )
    }
}

@Composable
private fun FeatureHighlightBanner(
    icon: ImageVector,
    iconBg: Color,
    iconFg: Color,
    title: String,
    description: String,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.width(304.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = iconBg,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconFg,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.Top)
                    .size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = context.getString(R.string.action_cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
