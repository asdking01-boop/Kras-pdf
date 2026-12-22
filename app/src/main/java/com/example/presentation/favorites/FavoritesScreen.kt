package com.example.presentation.favorites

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.FileFormatters
import com.example.core.PdfShareAndPrint
import com.example.core.currentLocale
import com.example.domain.model.PdfBookmark
import com.example.domain.model.PdfDocumentItem
import com.example.presentation.components.AcrobatDocumentRow
import com.example.presentation.components.AcrobatTopBar
import com.example.presentation.components.DeleteDocumentDialog
import com.example.presentation.components.EmptyDocumentsIllustration
import com.example.presentation.components.MoveToFolderDialog
import com.example.presentation.components.RenameDocumentDialog
import com.example.presentation.workspace.WorkspaceUiState
import com.example.ui.icons.KrasIcons
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TileNavyBg
import com.example.ui.theme.TileNavyFg
import java.io.File

@Composable
fun FavoritesScreen(
    uiState: WorkspaceUiState,
    onOpenDocument: (Long, Int) -> Unit,
    onOpenSettings: () -> Unit,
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
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var deleteTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var moveTarget by remember { mutableStateOf<PdfDocumentItem?>(null) }

    val filteredStarred = remember(uiState.favorites, searchQuery) {
        if (searchQuery.isBlank()) uiState.favorites
        else uiState.favorites.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.folderName.contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredBookmarks = remember(uiState.bookmarks, searchQuery) {
        if (searchQuery.isBlank()) uiState.bookmarks
        else uiState.bookmarks.filter {
            it.label.contains(searchQuery, ignoreCase = true) ||
                it.note.contains(searchQuery, ignoreCase = true) ||
                it.documentName.contains(searchQuery, ignoreCase = true)
        }
    }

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
            AcrobatTopBar(
                onSearchClick = {
                    searchVisible = !searchVisible
                    if (!searchVisible) searchQuery = ""
                },
                onSettingsClick = onOpenSettings
            )

            AnimatedVisibility(visible = searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            context.getString(
                                if (selectedTab == 0) R.string.home_search_placeholder
                                else R.string.favorites_search_bookmarks
                            )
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
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            Text(
                text = context.getString(R.string.nav_spaces),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp)
            )

            // Underlined Acrobat-style tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabs = listOf(
                    Triple(0, R.string.favorites_tab_starred, "favorites_tab_starred"),
                    Triple(1, R.string.favorites_tab_bookmarks, "favorites_tab_bookmarks")
                )
                tabs.forEach { (idx, labelRes, tag) ->
                    val active = selectedTab == idx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { selectedTab = idx }
                            .testTag(tag)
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
                                .width(56.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.onBackground else Color.Transparent
                                )
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.7.dp, color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (selectedTab == 0) {
                    if (filteredStarred.isEmpty()) {
                        item(key = "empty_starred") {
                            EmptyDocumentsIllustration(
                                title = context.getString(R.string.favorites_tab_starred),
                                subtitle = context.getString(R.string.favorites_empty_starred)
                            )
                        }
                    } else {
                        items(filteredStarred, key = { "fav_${it.id}" }) { doc ->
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
                            BookmarkRowItem(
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
private fun BookmarkRowItem(
    bookmark: PdfBookmark,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val activeLocale = remember(context) { context.currentLocale() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TileNavyBg,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = KrasIcons.Bookmark,
                        contentDescription = null,
                        tint = TileNavyFg,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bookmark.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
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
                    Spacer(modifier = Modifier.height(3.dp))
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
        HorizontalDivider(
            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
            thickness = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}
