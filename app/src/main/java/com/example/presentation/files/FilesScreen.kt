package com.example.presentation.files

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.FileFormatters
import com.example.core.PdfShareAndPrint
import com.example.domain.model.LayoutMode
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.SortOption
import com.example.presentation.components.AcrobatDocumentRow
import com.example.presentation.components.AcrobatTopBar
import com.example.presentation.components.DeleteDocumentDialog
import com.example.presentation.components.DocumentGridCard
import com.example.presentation.components.EmptyDocumentsIllustration
import com.example.presentation.components.MoveToFolderDialog
import com.example.presentation.components.RenameDocumentDialog
import com.example.presentation.workspace.WorkspaceUiState
import com.example.ui.icons.KrasIcons
import java.io.File

@Composable
fun FilesScreen(
    uiState: WorkspaceUiState,
    onOpenDocument: (Long, Int) -> Unit,
    onOpenSettings: () -> Unit,
    onImportPdf: () -> Unit,
    onPickPhotosForPdf: () -> Unit,
    onSelectFolderFilter: (String?) -> Unit,
    onToggleLayout: (LayoutMode) -> Unit,
    onToggleFavorite: (PdfDocumentItem) -> Unit,
    onRenameDocument: (PdfDocumentItem, String) -> Unit,
    onDuplicateDocument: (PdfDocumentItem) -> Unit,
    onMoveDocument: (Long, String) -> Unit,
    onExportDocument: (PdfDocumentItem) -> Unit,
    onDeleteDocument: (PdfDocumentItem) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onBatchDelete: (List<PdfDocumentItem>) -> Unit,
    onBatchFavorite: (List<PdfDocumentItem>, Boolean) -> Unit,
    onBatchMove: (List<PdfDocumentItem>, String) -> Unit,
    onBatchMerge: (List<PdfDocumentItem>, String) -> Unit,
    onRequestThumbnail: (PdfDocumentItem) -> Unit,
    onShareOrPrintError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val selectedFolder = uiState.activeFolderFilter
    var sortOption by remember { mutableStateOf(SortOption.DATE) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    val selectionMode = selectedIds.isNotEmpty()

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var deleteFolderTarget by remember { mutableStateOf<String?>(null) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }
    var showBatchMoveDialog by remember { mutableStateOf(false) }

    var renameTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var deleteTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var moveTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }

    val folderNames = remember(uiState.folders, uiState.documents) {
        (uiState.folders.map { it.name } + uiState.documents.map { it.folderName }).distinct().sorted()
    }

    val displayedDocs = remember(uiState.documents, searchQuery, selectedFolder, sortOption) {
        uiState.documents
            .filter { doc ->
                (selectedFolder == null || doc.folderName == selectedFolder) &&
                    (searchQuery.isBlank() || doc.displayName.contains(searchQuery, ignoreCase = true))
            }
            .let { list ->
                when (sortOption) {
                    SortOption.NAME -> list.sortedBy { it.displayName.lowercase() }
                    SortOption.DATE -> list.sortedByDescending { it.lastModified }
                    SortOption.SIZE -> list.sortedByDescending { it.fileSizeBytes }
                }
            }
    }

    LaunchedEffect(displayedDocs) {
        if (selectedIds.isNotEmpty()) {
            val validIds = displayedDocs.map { it.id }.toSet()
            val pruned = selectedIds.intersect(validIds)
            if (pruned.size != selectedIds.size) {
                selectedIds = pruned
            }
        }
    }

    val isGrid = uiState.preferences.layoutMode == LayoutMode.GRID

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
        ) {
            if (selectionMode) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selectedIds = emptySet() }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = context.getString(R.string.action_close_selection)
                                )
                            }
                            Text(
                                text = context.getString(R.string.files_selected_count, selectedIds.size),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    selectedIds = if (selectedIds.size == displayedDocs.size) {
                                        emptySet()
                                    } else {
                                        displayedDocs.map { it.id }.toSet()
                                    }
                                }
                            ) {
                                Icon(KrasIcons.SelectAll, contentDescription = context.getString(R.string.action_select_all))
                            }
                            if (selectedIds.size >= 2) {
                                IconButton(
                                    onClick = {
                                        val docs = uiState.documents.filter { it.id in selectedIds && !it.isPasswordProtected }
                                        if (docs.size >= 2) {
                                            onBatchMerge(docs, "Merged_${System.currentTimeMillis() % 10000}")
                                        }
                                        selectedIds = emptySet()
                                    }
                                ) {
                                    Icon(KrasIcons.MergeType, contentDescription = context.getString(R.string.action_merge_pdf))
                                }
                            }
                            IconButton(
                                onClick = {
                                    val docs = uiState.documents.filter { it.id in selectedIds }
                                    onBatchFavorite(docs, true)
                                    selectedIds = emptySet()
                                }
                            ) {
                                Icon(Icons.Filled.Star, contentDescription = context.getString(R.string.action_favorite))
                            }
                            IconButton(onClick = { showBatchMoveDialog = true }) {
                                Icon(KrasIcons.DriveFileMove, contentDescription = context.getString(R.string.action_move_folder))
                            }
                            IconButton(onClick = { showBatchDeleteDialog = true }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = context.getString(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            } else {
                AcrobatTopBar(
                    onSearchClick = {
                        searchVisible = !searchVisible
                        if (!searchVisible) searchQuery = ""
                    },
                    onSettingsClick = onOpenSettings
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                item(key = "files_search_bar") {
                    AnimatedVisibility(visible = searchVisible && !selectionMode) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(context.getString(R.string.home_search_placeholder)) },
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
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .testTag("files_search_input")
                        )
                    }
                }

                if (!selectionMode) {
                    item(key = "files_title_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = context.getString(R.string.nav_files),
                                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showNewFolderDialog = true },
                                    modifier = Modifier.testTag("files_new_folder_btn")
                                ) {
                                    Icon(
                                        KrasIcons.CreateNewFolder,
                                        contentDescription = context.getString(R.string.action_add_folder),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { sortMenuOpen = true },
                                        modifier = Modifier.testTag("files_sort_btn")
                                    ) {
                                        Icon(
                                            KrasIcons.Sort,
                                            contentDescription = context.getString(R.string.files_sort_by),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                        DropdownMenuItem(
                                            text = { Text(context.getString(R.string.files_sort_name)) },
                                            onClick = { sortOption = SortOption.NAME; sortMenuOpen = false }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(context.getString(R.string.files_sort_date)) },
                                            onClick = { sortOption = SortOption.DATE; sortMenuOpen = false }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(context.getString(R.string.files_sort_size)) },
                                            onClick = { sortOption = SortOption.SIZE; sortMenuOpen = false }
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onToggleLayout(if (isGrid) LayoutMode.LIST else LayoutMode.GRID) },
                                    modifier = Modifier.testTag("files_layout_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isGrid) KrasIcons.ViewList else KrasIcons.GridView,
                                        contentDescription = context.getString(
                                            if (isGrid) R.string.action_list_view else R.string.action_grid_view
                                        ),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Acrobat-style sleek source rows (On this device, Photos, Browse more files)
                    item(key = "files_sources") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            val storageSummary = "${uiState.storageOverview.documentCount} • ${
                                FileFormatters.formatFileSize(uiState.storageOverview.totalBytes)
                            }"
                            FileSourceRow(
                                icon = KrasIcons.Smartphone,
                                title = context.getString(R.string.files_on_this_device),
                                subtitle = storageSummary,
                                trailingIcon = KrasIcons.ChevronRight,
                                onClick = { onSelectFolderFilter(null) }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.6.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            FileSourceRow(
                                icon = KrasIcons.PhotoLibrary,
                                title = context.getString(R.string.files_photos),
                                subtitle = context.getString(R.string.action_images_to_pdf),
                                trailingIcon = KrasIcons.ChevronRight,
                                onClick = onPickPhotosForPdf
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.6.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            FileSourceRow(
                                icon = KrasIcons.FileOpen,
                                title = context.getString(R.string.files_browse_more),
                                subtitle = context.getString(R.string.files_browse_more_sub),
                                trailingIcon = Icons.Filled.Add,
                                onClick = onImportPdf
                            )
                            HorizontalDivider(
                                thickness = 0.8.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }

                // Folder filter chips
                item(key = "folder_chips") {
                    Column(modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)) {
                        Text(
                            text = context.getString(R.string.files_folders_section),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "folder_all") {
                                FilterChip(
                                    selected = selectedFolder == null,
                                    onClick = { onSelectFolderFilter(null) },
                                    label = { Text(context.getString(R.string.files_all_folders)) }
                                )
                            }
                            items(folderNames, key = { "folder_$it" }) { folder ->
                                val isSelected = selectedFolder == folder
                                val canDelete = isSelected && !folder.equals("General", ignoreCase = true)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectFolderFilter(if (isSelected) null else folder) },
                                    label = { Text(folder) },
                                    trailingIcon = if (canDelete) {
                                        {
                                            IconButton(
                                                onClick = { deleteFolderTarget = folder },
                                                modifier = Modifier.size(18.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = context.getString(R.string.action_delete_folder),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    } else null
                                )
                            }
                        }
                    }
                }

                if (displayedDocs.isEmpty()) {
                    item(key = "empty_files") {
                        EmptyDocumentsIllustration(
                            title = context.getString(R.string.files_no_matches),
                            subtitle = context.getString(R.string.home_empty_subtitle),
                            actionLabel = context.getString(R.string.action_import_pdf),
                            onAction = onImportPdf
                        )
                    }
                } else if (!isGrid) {
                    items(displayedDocs, key = { "file_list_${it.id}" }) { doc ->
                        val isSelected = doc.id in selectedIds
                        AcrobatDocumentRow(
                            document = doc,
                            isSelected = isSelected,
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (isSelected) selectedIds - doc.id else selectedIds + doc.id
                                } else {
                                    onOpenDocument(doc.id, doc.lastReadPage)
                                }
                            },
                            onLongClick = { selectedIds = selectedIds + doc.id },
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
                    items(rows, key = { row -> "file_grid_${row.joinToString("_") { it.id.toString() }}" }) { rowDocs ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowDocs.forEach { doc ->
                                val isSelected = doc.id in selectedIds
                                DocumentGridCard(
                                    document = doc,
                                    isSelected = isSelected,
                                    selectionMode = selectionMode,
                                    onClick = {
                                        if (selectionMode) {
                                            selectedIds = if (isSelected) selectedIds - doc.id else selectedIds + doc.id
                                        } else {
                                            onOpenDocument(doc.id, doc.lastReadPage)
                                        }
                                    },
                                    onLongClick = { selectedIds = selectedIds + doc.id },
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
                            if (rowDocs.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (!selectionMode) {
            FloatingActionButton(
                onClick = onImportPdf,
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 18.dp)
                    .size(58.dp)
                    .testTag("files_import_fab")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = context.getString(R.string.action_import_pdf),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(context.getString(R.string.files_new_folder_title)) },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text(context.getString(R.string.files_folder_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateFolder(folderName)
                        showNewFolderDialog = false
                    },
                    enabled = folderName.isNotBlank()
                ) {
                    Text(context.getString(R.string.action_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text(context.getString(R.string.action_cancel))
                }
            }
        )
    }

    deleteFolderTarget?.let { folderToDelete ->
        AlertDialog(
            onDismissRequest = { deleteFolderTarget = null },
            title = { Text(context.getString(R.string.files_delete_folder_title)) },
            text = { Text(context.getString(R.string.files_delete_folder_message, folderToDelete)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFolder(folderToDelete)
                        deleteFolderTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(context.getString(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteFolderTarget = null }) {
                    Text(context.getString(R.string.action_cancel))
                }
            }
        )
    }

    if (showBatchDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteDialog = false },
            title = { Text(context.getString(R.string.files_batch_delete_title, selectedIds.size)) },
            text = { Text(context.getString(R.string.files_batch_delete_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        val docs = uiState.documents.filter { it.id in selectedIds }
                        onBatchDelete(docs)
                        selectedIds = emptySet()
                        showBatchDeleteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(context.getString(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteDialog = false }) {
                    Text(context.getString(R.string.action_cancel))
                }
            }
        )
    }

    if (showBatchMoveDialog) {
        MoveToFolderDialog(
            folders = uiState.folders,
            currentFolder = "",
            onDismiss = { showBatchMoveDialog = false },
            onSelectFolder = { folder ->
                val docs = uiState.documents.filter { it.id in selectedIds }
                onBatchMove(docs, folder)
                selectedIds = emptySet()
                showBatchMoveDialog = false
            }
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
private fun FileSourceRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailingIcon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}
