package com.example.presentation.home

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.FileFormatters
import com.example.core.PdfShareAndPrint
import com.example.domain.model.LayoutMode
import com.example.domain.model.PdfDocumentItem
import com.example.presentation.components.DeleteDocumentDialog
import com.example.presentation.components.DocumentGridCard
import com.example.presentation.components.DocumentListCard
import com.example.presentation.components.EmptyDocumentsIllustration
import com.example.presentation.components.KrasBrandHeader
import com.example.presentation.components.MoveToFolderDialog
import com.example.presentation.components.PdfThumbnailBox
import com.example.presentation.components.RenameDocumentDialog
import com.example.presentation.workspace.WorkspaceUiState
import com.example.ui.icons.KrasIcons
import com.example.ui.theme.JetBrainsMonoFamily
import java.io.File

@Composable
fun HomeScreen(
    uiState: WorkspaceUiState,
    onOpenDocument: (Long, Int) -> Unit,
    onImportPdf: () -> Unit,
    onOpenCreatePdf: () -> Unit,
    onImagesToPdf: () -> Unit,
    onOpenMergeTool: () -> Unit,
    onSeeAllFiles: () -> Unit,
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
    var searchQuery by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var deleteTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var moveTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }

    val filteredDocs = remember(uiState.documents, searchQuery) {
        if (searchQuery.isBlank()) uiState.documents
        else uiState.documents.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.folderName.contains(searchQuery, ignoreCase = true)
        }
    }

    val isGrid = uiState.preferences.layoutMode == LayoutMode.GRID

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "header") {
                KrasBrandHeader(
                    trailingContent = {
                        IconButton(
                            onClick = {
                                onToggleLayout(if (isGrid) LayoutMode.LIST else LayoutMode.GRID)
                            },
                            modifier = Modifier.testTag("home_toggle_layout_btn")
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
                )
            }

            item(key = "search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = context.getString(R.string.home_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = context.getString(R.string.action_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = context.getString(R.string.action_clear_search)
                                )
                            }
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
                        .testTag("home_search_input")
                )
            }

            item(key = "quick_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = context.getString(R.string.home_quick_actions),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            icon = KrasIcons.FileOpen,
                            label = context.getString(R.string.action_import_pdf),
                            highlighted = true,
                            onClick = onImportPdf,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_import_pdf")
                        )
                        QuickActionTile(
                            icon = KrasIcons.NoteAdd,
                            label = context.getString(R.string.action_create_pdf),
                            highlighted = false,
                            onClick = onOpenCreatePdf,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_create_pdf")
                        )
                        QuickActionTile(
                            icon = KrasIcons.Image,
                            label = context.getString(R.string.action_images_to_pdf),
                            highlighted = false,
                            onClick = onImagesToPdf,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_images_pdf")
                        )
                        QuickActionTile(
                            icon = KrasIcons.MergeType,
                            label = context.getString(R.string.action_merge_pdf),
                            highlighted = false,
                            onClick = onOpenMergeTool,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_merge_pdf")
                        )
                    }
                }
            }

            item(key = "storage_card") {
                StorageOverviewCard(
                    docCount = uiState.storageOverview.documentCount,
                    totalBytes = uiState.storageOverview.totalBytes,
                    cacheBytes = uiState.storageOverview.cacheBytes
                )
            }

            if (uiState.favorites.isNotEmpty() && searchQuery.isBlank()) {
                item(key = "starred_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = context.getString(R.string.home_starred_documents),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.favorites, key = { "star_${it.id}" }) { doc ->
                                StarredCompactCard(
                                    document = doc,
                                    onRequestThumbnail = onRequestThumbnail,
                                    onClick = { onOpenDocument(doc.id, doc.lastReadPage) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "recent_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = context.getString(R.string.home_recent_documents),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onSeeAllFiles,
                        modifier = Modifier.testTag("home_see_all_btn")
                    ) {
                        Text(context.getString(R.string.home_see_all))
                    }
                }
            }

            if (filteredDocs.isEmpty()) {
                item(key = "empty_home") {
                    EmptyDocumentsIllustration(
                        title = context.getString(R.string.home_empty_title),
                        subtitle = context.getString(R.string.home_empty_subtitle),
                        actionLabel = context.getString(R.string.action_import_pdf),
                        onAction = onImportPdf
                    )
                }
            } else if (!isGrid) {
                items(filteredDocs, key = { "recent_list_${it.id}" }) { doc ->
                    DocumentListCard(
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
                val rows = filteredDocs.chunked(2)
                items(rows, key = { row -> "grid_row_${row.joinToString("_") { it.id.toString() }}" }) { rowDocs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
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
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(86.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (highlighted) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (highlighted) 2.dp else 0.5.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (highlighted) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StorageOverviewCard(
    docCount: Int,
    totalBytes: Long,
    cacheBytes: Long
) {
    val context = LocalContext.current
    val gradient = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            MaterialTheme.colorScheme.surface
        )
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = KrasIcons.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = context.getString(R.string.home_storage_overview),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = context.getString(R.string.home_storage_docs_count, docCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = context.getString(
                                R.string.home_storage_used,
                                FileFormatters.formatFileSize(totalBytes)
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = context.getString(
                                R.string.home_storage_cache,
                                FileFormatters.formatFileSize(cacheBytes)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val ratio = ((totalBytes + cacheBytes).toFloat() / (50f * 1024f * 1024f)).coerceIn(0.04f, 1f)
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StarredCompactCard(
    document: PdfDocumentItem,
    onRequestThumbnail: (PdfDocumentItem) -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .width(156.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            PdfThumbnailBox(
                document = document,
                onRequestThumbnail = onRequestThumbnail,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = document.displayName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (document.pageCount == 1) context.getString(R.string.doc_page_single)
                else context.getString(R.string.doc_pages_format, document.pageCount),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
