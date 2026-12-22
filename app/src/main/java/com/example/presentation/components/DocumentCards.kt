package com.example.presentation.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.FileFormatters
import com.example.core.ThumbnailCache
import com.example.core.currentLocale
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.PdfFolder
import com.example.ui.icons.KrasIcons
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KrasBrandRed
import com.example.ui.theme.KrasGoldStar

@Composable
fun KrasBrandHeader(
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null
) {
    val context = LocalContext.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KrasLogoMark(modifier = Modifier.size(36.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = context.getString(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = context.getString(R.string.app_tagline),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailingContent?.invoke()
    }
}

/**
 * Clean Acrobat-inspired top chrome: iconic crimson KRAS PDF emblem on the left,
 * search trigger and circular settings/profile button on the right.
 */
@Composable
fun AcrobatTopBar(
    onSearchClick: (() -> Unit)? = null,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    extraActions: @Composable (() -> Unit)? = null
) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KrasLogoMark(modifier = Modifier.size(34.dp))
            Text(
                text = context.getString(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            extraActions?.invoke()
            if (onSearchClick != null) {
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier.testTag("top_search_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = context.getString(R.string.action_search),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            Surface(
                onClick = onSettingsClick,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .size(34.dp)
                    .testTag("top_settings_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = context.getString(R.string.nav_settings),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

/**
 * Colorful dark-tinted rounded-square action tile matching Acrobat Studio's Home carousel,
 * Create/Tools 4-column grid, and Reader's "More tools" modal sheet.
 */
@Composable
fun ColoredToolTile(
    icon: ImageVector,
    label: String,
    bgColor: Color,
    fgColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileSize: Dp = 56.dp
) {
    val isLightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val containerColor = if (isLightTheme) fgColor.copy(alpha = 0.14f) else bgColor
    val iconColor = if (isLightTheme) fgColor.copy(alpha = 0.92f) else fgColor

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            modifier = Modifier.size(tileSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconColor,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun KrasLogoMark(modifier: Modifier = Modifier) {
    val brandRed = KrasBrandRed
    val onBrand = Color.White
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(brandRed),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = size.width
            val h = size.height
            val docPath = Path().apply {
                moveTo(w * 0.14f, 0f)
                lineTo(w * 0.66f, 0f)
                lineTo(w * 0.92f, h * 0.26f)
                lineTo(w * 0.92f, h)
                lineTo(w * 0.14f, h)
                close()
            }
            drawPath(docPath, color = onBrand)
            val fold = Path().apply {
                moveTo(w * 0.66f, 0f)
                lineTo(w * 0.66f, h * 0.26f)
                lineTo(w * 0.92f, h * 0.26f)
                close()
            }
            drawPath(fold, color = brandRed.copy(alpha = 0.72f))
            drawRoundRect(
                color = brandRed,
                topLeft = Offset(w * 0.24f, h * 0.44f),
                size = Size(w * 0.14f, h * 0.44f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            val kArm = Path().apply {
                moveTo(w * 0.36f, h * 0.66f)
                lineTo(w * 0.64f, h * 0.44f)
                lineTo(w * 0.78f, h * 0.44f)
                lineTo(w * 0.49f, h * 0.66f)
                lineTo(w * 0.78f, h * 0.88f)
                lineTo(w * 0.62f, h * 0.88f)
                close()
            }
            drawPath(kArm, color = brandRed)
        }
    }
}

@Composable
fun PdfThumbnailBox(
    document: PdfDocumentItem,
    onRequestThumbnail: ((PdfDocumentItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val thumbPath = document.thumbnailPath
    var bitmap by remember(thumbPath) {
        mutableStateOf<Bitmap?>(thumbPath?.let { ThumbnailCache.getCached(it) })
    }

    LaunchedEffect(thumbPath, document.id, document.isPasswordProtected) {
        if (thumbPath != null) {
            val loaded = ThumbnailCache.loadThumbnail(thumbPath)
            bitmap = loaded
            if (loaded == null && !document.isPasswordProtected) {
                onRequestThumbnail?.invoke(document)
            }
        } else {
            bitmap = null
            if (!document.isPasswordProtected) {
                onRequestThumbnail?.invoke(document)
            }
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            val bmp = bitmap
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = document.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(6.dp)
                ) {
                    Icon(
                        imageVector = if (document.isPasswordProtected) Icons.Filled.Lock else KrasIcons.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "PDF",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (document.isPasswordProtected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DocumentListCard(
    document: PdfDocumentItem,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveFolder: () -> Unit,
    onExportDevice: () -> Unit = {},
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDelete: () -> Unit,
    onRequestThumbnail: ((PdfDocumentItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeLocale = remember(context) { context.currentLocale() }
    var menuExpanded by remember { mutableStateOf(false) }

    val readProgress = remember(document.lastReadPage, document.pageCount) {
        if (document.pageCount > 1 && document.lastReadPage > 0) {
            ((document.lastReadPage + 1).toFloat() / document.pageCount.toFloat()).coerceIn(0f, 1f)
        } else 0f
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("doc_card_${document.id}")
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    PdfThumbnailBox(
                        document = document,
                        onRequestThumbnail = onRequestThumbnail,
                        modifier = Modifier
                            .width(52.dp)
                            .height(68.dp)
                    )
                    if (selectionMode && isSelected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(2.dp)
                                .background(MaterialTheme.colorScheme.surface, CircleShape)
                                .size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = document.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val pagesText = if (document.pageCount == 1) {
                            context.getString(R.string.doc_page_single)
                        } else {
                            context.getString(R.string.doc_pages_format, document.pageCount)
                        }
                        Text(
                            text = pagesText,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = FileFormatters.formatFileSize(document.fileSizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = document.folderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1
                            )
                        }
                        Text(
                            text = FileFormatters.formatDate(document.lastModified, activeLocale),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                if (!selectionMode) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("fav_btn_${document.id}")
                    ) {
                        Icon(
                            imageVector = if (document.isFavorite) Icons.Filled.Star else KrasIcons.StarBorder,
                            contentDescription = context.getString(R.string.action_favorite),
                            tint = if (document.isFavorite) KrasGoldStar else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("more_btn_${document.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = context.getString(R.string.action_more_options),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        DocumentOverflowMenu(
                            expanded = menuExpanded,
                            onDismiss = { menuExpanded = false },
                            onRename = { menuExpanded = false; onRename() },
                            onDuplicate = { menuExpanded = false; onDuplicate() },
                            onMoveFolder = { menuExpanded = false; onMoveFolder() },
                            onExportDevice = { menuExpanded = false; onExportDevice() },
                            onShare = { menuExpanded = false; onShare() },
                            onPrint = { menuExpanded = false; onPrint() },
                            onDelete = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
            if (readProgress > 0f) {
                LinearProgressIndicator(
                    progress = { readProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DocumentGridCard(
    document: PdfDocumentItem,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveFolder: () -> Unit,
    onExportDevice: () -> Unit = {},
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDelete: () -> Unit,
    onRequestThumbnail: ((PdfDocumentItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("doc_grid_card_${document.id}")
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f)
            ) {
                PdfThumbnailBox(
                    document = document,
                    onRequestThumbnail = onRequestThumbnail,
                    modifier = Modifier.fillMaxSize()
                )
                if (selectionMode && isSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape)
                            .size(22.dp)
                    )
                }
                if (!selectionMode) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                        ) {
                            Icon(
                                imageVector = if (document.isFavorite) Icons.Filled.Star else KrasIcons.StarBorder,
                                contentDescription = context.getString(R.string.action_favorite),
                                tint = if (document.isFavorite) KrasGoldStar else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(5.dp)
                                    .size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = document.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val pagesLabel = if (document.pageCount == 1) {
                        context.getString(R.string.doc_page_single)
                    } else {
                        context.getString(R.string.doc_pages_format, document.pageCount)
                    }
                    Text(
                        text = "$pagesLabel • ${FileFormatters.formatFileSize(document.fileSizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!selectionMode) {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = context.getString(R.string.action_more_options),
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DocumentOverflowMenu(
                            expanded = menuExpanded,
                            onDismiss = { menuExpanded = false },
                            onRename = { menuExpanded = false; onRename() },
                            onDuplicate = { menuExpanded = false; onDuplicate() },
                            onMoveFolder = { menuExpanded = false; onMoveFolder() },
                            onExportDevice = { menuExpanded = false; onExportDevice() },
                            onShare = { menuExpanded = false; onShare() },
                            onPrint = { menuExpanded = false; onPrint() },
                            onDelete = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AcrobatDocumentRow(
    document: PdfDocumentItem,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveFolder: () -> Unit,
    onExportDevice: () -> Unit = {},
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDelete: () -> Unit,
    onRequestThumbnail: ((PdfDocumentItem) -> Unit)? = null,
    showDivider: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeLocale = remember(context) { context.currentLocale() }
    var menuExpanded by remember { mutableStateOf(false) }

    val readProgress = remember(document.lastReadPage, document.pageCount) {
        if (document.pageCount > 1 && document.lastReadPage > 0) {
            ((document.lastReadPage + 1).toFloat() / document.pageCount.toFloat()).coerceIn(0f, 1f)
        } else 0f
    }

    val relativeDate = remember(document.lastModified, activeLocale) {
        FileFormatters.formatRelativeDate(
            timestampMillis = document.lastModified,
            justNowLabel = context.getString(R.string.home_just_now),
            locale = activeLocale
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("doc_card_${document.id}")
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                else Color.Transparent
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                PdfThumbnailBox(
                    document = document,
                    onRequestThumbnail = onRequestThumbnail,
                    modifier = Modifier
                        .width(50.dp)
                        .height(54.dp)
                )
                if (selectionMode && isSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(2.dp)
                            .background(MaterialTheme.colorScheme.background, CircleShape)
                            .size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = KrasIcons.Smartphone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    val metaLine = buildString {
                        append("PDF")
                        if (relativeDate.isNotEmpty()) {
                            append(" • ")
                            append(relativeDate)
                        }
                        append(" • ")
                        append(FileFormatters.formatFileSize(document.fileSizeBytes))
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (document.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = KrasGoldStar,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                if (readProgress > 0f) {
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { readProgress },
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

            if (!selectionMode) {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("more_btn_${document.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = context.getString(R.string.action_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    DocumentOverflowMenu(
                        expanded = menuExpanded,
                        isFavorite = document.isFavorite,
                        onDismiss = { menuExpanded = false },
                        onToggleFavorite = { menuExpanded = false; onToggleFavorite() },
                        onRename = { menuExpanded = false; onRename() },
                        onDuplicate = { menuExpanded = false; onDuplicate() },
                        onMoveFolder = { menuExpanded = false; onMoveFolder() },
                        onExportDevice = { menuExpanded = false; onExportDevice() },
                        onShare = { menuExpanded = false; onShare() },
                        onPrint = { menuExpanded = false; onPrint() },
                        onDelete = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 80.dp, end = 16.dp),
                thickness = 0.6.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
fun QuickDocumentPickerDialog(
    title: String,
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onSelect: (PdfDocumentItem) -> Unit,
    onImportInstead: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (documents.isEmpty()) {
                Text(
                    text = context.getString(R.string.tools_no_eligible_docs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(documents, key = { "pick_${it.id}" }) { doc ->
                        Surface(
                            onClick = { onSelect(doc) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = KrasIcons.PictureAsPdf,
                                    contentDescription = null,
                                    tint = KrasBrandRed,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = doc.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = FileFormatters.formatFileSize(doc.fileSizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (documents.isEmpty()) {
                Button(onClick = {
                    onDismiss()
                    onImportInstead()
                }) {
                    Text(context.getString(R.string.action_import_pdf))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun DocumentOverflowMenu(
    expanded: Boolean,
    isFavorite: Boolean = false,
    onDismiss: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveFolder: () -> Unit,
    onExportDevice: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (onToggleFavorite != null) {
            DropdownMenuItem(
                text = { Text(context.getString(R.string.action_favorite)) },
                leadingIcon = {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else KrasIcons.StarBorder,
                        contentDescription = null,
                        tint = if (isFavorite) KrasGoldStar else MaterialTheme.colorScheme.onSurface
                    )
                },
                onClick = onToggleFavorite
            )
        }
        DropdownMenuItem(
            text = { Text(context.getString(R.string.action_rename)) },
            leadingIcon = { Icon(KrasIcons.Rename, null) },
            onClick = onRename
        )
        DropdownMenuItem(
            text = { Text(context.getString(R.string.action_duplicate)) },
            leadingIcon = { Icon(KrasIcons.ContentCopy, null) },
            onClick = onDuplicate
        )
        DropdownMenuItem(
            text = { Text(context.getString(R.string.action_move_folder)) },
            leadingIcon = { Icon(KrasIcons.DriveFileMove, null) },
            onClick = onMoveFolder
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(context.getString(R.string.action_export_device)) },
            leadingIcon = { Icon(KrasIcons.SaveAlt, null) },
            onClick = onExportDevice
        )
        DropdownMenuItem(
            text = { Text(context.getString(R.string.action_share)) },
            leadingIcon = { Icon(Icons.Outlined.Share, null) },
            onClick = onShare
        )
        DropdownMenuItem(
            text = { Text(context.getString(R.string.action_print)) },
            leadingIcon = { Icon(KrasIcons.Print, null) },
            onClick = onPrint
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(context.getString(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
            onClick = onDelete
        )
    }
}

@Composable
fun EmptyDocumentsIllustration(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_documents_1797888052454),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(18.dp))
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun RenameDocumentDialog(
    document: PdfDocumentItem,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val context = LocalContext.current
    var nameText by remember(document) {
        mutableStateOf(document.displayName.removeSuffix(".pdf").removeSuffix(".PDF"))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.files_rename_title)) },
        text = {
            OutlinedTextField(
                value = nameText,
                onValueChange = { nameText = it },
                label = { Text(context.getString(R.string.files_rename_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameText) },
                enabled = nameText.isNotBlank()
            ) {
                Text(context.getString(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun DeleteDocumentDialog(
    document: PdfDocumentItem,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.files_delete_title)) },
        text = { Text(context.getString(R.string.files_delete_message, document.displayName)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text(context.getString(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun MoveToFolderDialog(
    folders: List<PdfFolder>,
    currentFolder: String,
    onDismiss: () -> Unit,
    onSelectFolder: (String) -> Unit
) {
    val context = LocalContext.current
    val folderNames = remember(folders) {
        (listOf("General") + folders.map { it.name }).distinct()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.files_move_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                folderNames.forEach { folder ->
                    Surface(
                        onClick = { onSelectFolder(folder) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (folder == currentFolder) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = folder,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (folder == currentFolder) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(R.string.action_cancel))
            }
        }
    )
}
