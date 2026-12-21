package com.example.presentation.favorites

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.FileFormatters
import com.example.core.PdfShareAndPrint
import com.example.core.currentLocale
import com.example.domain.model.PdfBookmark
import com.example.domain.model.PdfDocumentItem
import com.example.presentation.components.DeleteDocumentDialog
import com.example.presentation.components.DocumentListCard
import com.example.presentation.components.EmptyDocumentsIllustration
import com.example.presentation.components.MoveToFolderDialog
import com.example.presentation.components.RenameDocumentDialog
import com.example.presentation.workspace.WorkspaceUiState
import com.example.ui.icons.KrasIcons
import com.example.ui.theme.JetBrainsMonoFamily
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    uiState: WorkspaceUiState,
    onOpenDocument: (Long, Int) -> Unit,
    onToggleFavorite: (PdfDocumentItem) -> Unit,
    onRenameDocument: (PdfDocumentItem, String) -> Unit,
    onDuplicateDocument: (PdfDocumentItem) -> Unit,
    onMoveDocument: (Long, String) -> Unit,
    onExportDocument: (PdfDocumentItem) -> Unit,
    onDeleteDocument: (PdfDocumentItem) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onRequestThumbnail: (PdfDocumentItem) -> Unit,
    onShareOrPrintError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var bookmarkSearch by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var deleteTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var moveTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }

    val filteredBookmarks = remember(uiState.bookmarks, bookmarkSearch) {
        if (bookmarkSearch.isBlank()) uiState.bookmarks
        else uiState.bookmarks.filter {
            it.label.contains(bookmarkSearch, ignoreCase = true) ||
                it.note.contains(bookmarkSearch, ignoreCase = true) ||
                it.documentName.contains(bookmarkSearch, ignoreCase = true)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = context.getString(R.string.favorites_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(12.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("favorites_tab_starred")
                ) {
                    Text(context.getString(R.string.favorites_tab_starred))
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("favorites_tab_bookmarks")
                ) {
                    Text(context.getString(R.string.favorites_tab_bookmarks))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedTab == 1) {
                OutlinedTextField(
                    value = bookmarkSearch,
                    onValueChange = { bookmarkSearch = it },
                    placeholder = { Text(context.getString(R.string.favorites_search_bookmarks)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (bookmarkSearch.isNotEmpty()) {
                            IconButton(onClick = { bookmarkSearch = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = context.getString(R.string.action_clear_search))
                            }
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
                        .padding(bottom = 12.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedTab == 0) {
                    if (uiState.favorites.isEmpty()) {
                        item(key = "empty_starred") {
                            EmptyDocumentsIllustration(
                                title = context.getString(R.string.favorites_tab_starred),
                                subtitle = context.getString(R.string.favorites_empty_starred)
                            )
                        }
                    } else {
                        items(uiState.favorites, key = { "fav_${it.id}" }) { doc ->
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
                    }
                } else {
                    if (filteredBookmarks.isEmpty()) {
                        item(key = "empty_bookmarks") {
                            EmptyDocumentsIllustration(
                                title = context.getString(R.string.favorites_tab_bookmarks),
                                subtitle = context.getString(R.string.favorites_empty_bookmarks)
                            )
                        }
                    } else {
                        items(filteredBookmarks, key = { "bm_${it.id}" }) { bookmark ->
                            BookmarkRowCard(
                                bookmark = bookmark,
                                onClick = { onOpenDocument(bookmark.documentId, bookmark.pageIndex) },
                                onDelete = { onDeleteBookmark(bookmark.id) }
                            )
                        }
                    }
                }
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
private fun BookmarkRowCard(
    bookmark: PdfBookmark,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val activeLocale = remember(context) { context.currentLocale() }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = KrasIcons.Bookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bookmark.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = context.getString(R.string.bookmark_page_label, bookmark.pageIndex + 1),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = bookmark.documentName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (bookmark.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = bookmark.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = FileFormatters.formatDate(bookmark.createdAt, activeLocale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = KrasIcons.DeleteOutline,
                    contentDescription = context.getString(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
