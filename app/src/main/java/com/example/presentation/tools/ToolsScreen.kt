package com.example.presentation.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.FileFormatters
import com.example.domain.model.CompressionLevel
import com.example.domain.model.PageSizePreset
import com.example.domain.model.PdfDocumentItem
import com.example.presentation.workspace.WorkspaceUiState
import com.example.ui.icons.KrasIcons
import kotlin.math.roundToInt

enum class ActiveToolDialog {
    NONE,
    CREATE_TEXT,
    MERGE,
    SPLIT,
    ROTATE,
    REORDER,
    DELETE_PAGES,
    EXTRACT_TEXT,
    COMPRESS,
    PROTECT,
    UNLOCK,
    WATERMARK,
    PDF_TO_IMAGES
}

@Composable
fun ToolsScreen(
    uiState: WorkspaceUiState,
    initialDialog: ActiveToolDialog = ActiveToolDialog.NONE,
    onConsumeInitialDialog: () -> Unit = {},
    onPickImagesForPdf: () -> Unit,
    onCreateTextOrBlankPdf: (String, String, PageSizePreset, Boolean) -> Unit,
    onMergePdfs: (List<PdfDocumentItem>, String) -> Unit,
    onSplitExtractPages: (PdfDocumentItem, List<Int>, String) -> Unit,
    onReorderPages: (PdfDocumentItem, List<Int>, String) -> Unit,
    onRotatePdf: (PdfDocumentItem, Int, Int?) -> Unit,
    onDeletePages: (PdfDocumentItem, Set<Int>) -> Unit,
    onExtractAllText: (PdfDocumentItem, (String) -> Unit) -> Unit,
    onCompressPdf: (PdfDocumentItem, CompressionLevel) -> Unit,
    onProtectPdf: (PdfDocumentItem, String) -> Unit,
    onUnlockPdf: (PdfDocumentItem, String) -> Unit,
    onWatermarkPdf: (PdfDocumentItem, String, Float, Boolean) -> Unit,
    onExportPdfToImages: (PdfDocumentItem, List<Int>) -> Unit,
    onTextCopied: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeDialog by remember(initialDialog) {
        mutableStateOf(initialDialog).also {
            if (initialDialog != ActiveToolDialog.NONE) onConsumeInitialDialog()
        }
    }
    var extractedTextDialogContent by remember { mutableStateOf<Pair<String, String>?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "tools_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = context.getString(R.string.tools_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = context.getString(R.string.tools_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "section_create") {
                SectionLabel(context.getString(R.string.tools_section_create))
            }

            item(key = "tool_create_text") {
                ToolActionCard(
                    icon = KrasIcons.NoteAdd,
                    title = context.getString(R.string.tool_create_text_title),
                    description = context.getString(R.string.tool_create_text_desc),
                    onClick = { activeDialog = ActiveToolDialog.CREATE_TEXT },
                    modifier = Modifier.testTag("tool_create_text_card")
                )
            }

            item(key = "tool_images_pdf") {
                ToolActionCard(
                    icon = KrasIcons.Image,
                    title = context.getString(R.string.tool_images_pdf_title),
                    description = context.getString(R.string.tool_images_pdf_desc),
                    onClick = onPickImagesForPdf,
                    modifier = Modifier.testTag("tool_images_pdf_card")
                )
            }

            item(key = "tool_pdf_to_images") {
                ToolActionCard(
                    icon = KrasIcons.PhotoLibrary,
                    title = context.getString(R.string.tool_pdf_to_images_title),
                    description = context.getString(R.string.tool_pdf_to_images_desc),
                    onClick = { activeDialog = ActiveToolDialog.PDF_TO_IMAGES },
                    modifier = Modifier.testTag("tool_pdf_to_images_card")
                )
            }

            item(key = "tool_pdf_to_text") {
                ToolActionCard(
                    icon = KrasIcons.TextSnippet,
                    title = context.getString(R.string.tool_pdf_to_text_title),
                    description = context.getString(R.string.tool_pdf_to_text_desc),
                    onClick = { activeDialog = ActiveToolDialog.EXTRACT_TEXT },
                    modifier = Modifier.testTag("tool_pdf_to_text_card")
                )
            }

            item(key = "section_organize") {
                SectionLabel(context.getString(R.string.tools_section_organize))
            }

            item(key = "tool_merge") {
                ToolActionCard(
                    icon = KrasIcons.MergeType,
                    title = context.getString(R.string.tool_merge_title),
                    description = context.getString(R.string.tool_merge_desc),
                    onClick = { activeDialog = ActiveToolDialog.MERGE },
                    modifier = Modifier.testTag("tool_merge_card")
                )
            }

            item(key = "tool_split") {
                ToolActionCard(
                    icon = KrasIcons.CallSplit,
                    title = context.getString(R.string.tool_split_title),
                    description = context.getString(R.string.tool_split_desc),
                    onClick = { activeDialog = ActiveToolDialog.SPLIT },
                    modifier = Modifier.testTag("tool_split_card")
                )
            }

            item(key = "tool_reorder") {
                ToolActionCard(
                    icon = KrasIcons.SwapVert,
                    title = context.getString(R.string.tool_reorder_title),
                    description = context.getString(R.string.tool_reorder_desc),
                    onClick = { activeDialog = ActiveToolDialog.REORDER },
                    modifier = Modifier.testTag("tool_reorder_card")
                )
            }

            item(key = "tool_rotate") {
                ToolActionCard(
                    icon = KrasIcons.RotateRight,
                    title = context.getString(R.string.tool_rotate_title),
                    description = context.getString(R.string.tool_rotate_desc),
                    onClick = { activeDialog = ActiveToolDialog.ROTATE },
                    modifier = Modifier.testTag("tool_rotate_card")
                )
            }

            item(key = "tool_delete_pages") {
                ToolActionCard(
                    icon = KrasIcons.DeleteSweep,
                    title = context.getString(R.string.tool_delete_pages_title),
                    description = context.getString(R.string.tool_delete_pages_desc),
                    onClick = { activeDialog = ActiveToolDialog.DELETE_PAGES },
                    modifier = Modifier.testTag("tool_delete_pages_card")
                )
            }

            item(key = "tool_watermark") {
                ToolActionCard(
                    icon = KrasIcons.Watermark,
                    title = context.getString(R.string.tool_watermark_title),
                    description = context.getString(R.string.tool_watermark_desc),
                    onClick = { activeDialog = ActiveToolDialog.WATERMARK },
                    modifier = Modifier.testTag("tool_watermark_card")
                )
            }

            item(key = "section_security") {
                SectionLabel(context.getString(R.string.tools_section_security))
            }

            item(key = "tool_compress") {
                ToolActionCard(
                    icon = KrasIcons.Compress,
                    title = context.getString(R.string.tool_compress_title),
                    description = context.getString(R.string.tool_compress_desc),
                    onClick = { activeDialog = ActiveToolDialog.COMPRESS },
                    modifier = Modifier.testTag("tool_compress_card")
                )
            }

            item(key = "tool_protect") {
                ToolActionCard(
                    icon = Icons.Filled.Lock,
                    title = context.getString(R.string.tool_protect_title),
                    description = context.getString(R.string.tool_protect_desc),
                    onClick = { activeDialog = ActiveToolDialog.PROTECT },
                    modifier = Modifier.testTag("tool_protect_card")
                )
            }

            item(key = "tool_unlock") {
                ToolActionCard(
                    icon = KrasIcons.LockOpen,
                    title = context.getString(R.string.tool_unlock_title),
                    description = context.getString(R.string.tool_unlock_desc),
                    onClick = { activeDialog = ActiveToolDialog.UNLOCK },
                    modifier = Modifier.testTag("tool_unlock_card")
                )
            }

            item(key = "roadmap_info") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = KrasIcons.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = context.getString(R.string.tool_roadmap_card_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = context.getString(R.string.tool_roadmap_card_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "tools_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    val unencryptedDocs = remember(uiState.documents) {
        uiState.documents.filter { !it.isPasswordProtected }
    }

    when (activeDialog) {
        ActiveToolDialog.CREATE_TEXT -> {
            CreateTextPdfDialog(
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onCreate = { title, body, size, landscape ->
                    onCreateTextOrBlankPdf(title, body, size, landscape)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.MERGE -> {
            MergePdfsDialog(
                documents = unencryptedDocs,
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onMerge = { docs, outputName ->
                    onMergePdfs(docs, outputName)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.SPLIT -> {
            SplitPdfDialog(
                documents = unencryptedDocs.filter { it.pageCount > 0 },
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onSplit = { doc, indices, outName ->
                    onSplitExtractPages(doc, indices, outName)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.REORDER -> {
            ReorderPagesDialog(
                documents = unencryptedDocs.filter { it.pageCount > 1 },
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onReorder = { doc, order, outName ->
                    onReorderPages(doc, order, outName)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.ROTATE -> {
            RotatePdfDialog(
                documents = unencryptedDocs.filter { it.pageCount > 0 },
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onRotate = { doc, angle, targetPage ->
                    onRotatePdf(doc, angle, targetPage)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.DELETE_PAGES -> {
            DeletePagesDialog(
                documents = unencryptedDocs.filter { it.pageCount > 1 },
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onDelete = { doc, pages ->
                    onDeletePages(doc, pages)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.EXTRACT_TEXT -> {
            PickSinglePdfDialog(
                title = context.getString(R.string.tool_pdf_to_text_title),
                documents = unencryptedDocs,
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onPick = { doc ->
                    activeDialog = ActiveToolDialog.NONE
                    onExtractAllText(doc) { extracted ->
                        extractedTextDialogContent = doc.displayName to extracted
                    }
                }
            )
        }

        ActiveToolDialog.COMPRESS -> {
            CompressPdfDialog(
                documents = unencryptedDocs,
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onCompress = { doc, level ->
                    onCompressPdf(doc, level)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.PROTECT -> {
            ProtectPdfDialog(
                documents = unencryptedDocs,
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onProtect = { doc, password ->
                    onProtectPdf(doc, password)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.UNLOCK -> {
            UnlockPdfDialog(
                documents = uiState.documents.filter { it.isPasswordProtected },
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onUnlock = { doc, password ->
                    onUnlockPdf(doc, password)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.WATERMARK -> {
            WatermarkPdfDialog(
                documents = unencryptedDocs.filter { it.pageCount > 0 },
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onApply = { doc, text, opacity, pageNums ->
                    onWatermarkPdf(doc, text, opacity, pageNums)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.PDF_TO_IMAGES -> {
            PdfToImagesDialog(
                documents = unencryptedDocs.filter { it.pageCount > 0 },
                onDismiss = { activeDialog = ActiveToolDialog.NONE },
                onExport = { doc, indices ->
                    onExportPdfToImages(doc, indices)
                    activeDialog = ActiveToolDialog.NONE
                }
            )
        }

        ActiveToolDialog.NONE -> Unit
    }

    extractedTextDialogContent?.let { (docName, text) ->
        AlertDialog(
            onDismissRequest = { extractedTextDialogContent = null },
            title = { Text(docName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (text.isBlank()) {
                        Text(
                            text = context.getString(R.string.pdf_to_text_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        SelectionContainer {
                            Text(text = text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                if (text.isNotBlank()) {
                    Button(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(docName, text))
                        extractedTextDialogContent = null
                        onTextCopied()
                    }) {
                        Icon(KrasIcons.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(context.getString(R.string.action_copy))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { extractedTextDialogContent = null }) {
                    Text(context.getString(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun EmptyEligibleDocsHint() {
    val context = LocalContext.current
    Text(
        text = context.getString(R.string.tools_no_eligible_docs),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun localizedDocLabel(doc: PdfDocumentItem): String {
    val context = LocalContext.current
    val pages = if (doc.pageCount == 1) {
        context.getString(R.string.doc_page_single)
    } else if (doc.pageCount > 1) {
        context.getString(R.string.doc_pages_format, doc.pageCount)
    } else {
        FileFormatters.formatFileSize(doc.fileSizeBytes)
    }
    return "${doc.displayName} ($pages)"
}

@Composable
private fun ToolActionCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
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
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CreateTextPdfDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, PageSizePreset, Boolean) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var pageSize by remember { mutableStateOf(PageSizePreset.A4) }
    var landscape by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_create_text_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(context.getString(R.string.create_pdf_doc_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(context.getString(R.string.create_pdf_body_label)) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(context.getString(R.string.create_pdf_page_size), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageSizePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = pageSize == preset,
                            onClick = { pageSize = preset },
                            label = { Text(preset.label) }
                        )
                    }
                }
                Text(context.getString(R.string.create_pdf_orientation), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !landscape,
                        onClick = { landscape = false },
                        label = { Text(context.getString(R.string.orientation_portrait)) }
                    )
                    FilterChip(
                        selected = landscape,
                        onClick = { landscape = true },
                        label = { Text(context.getString(R.string.orientation_landscape)) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title.ifBlank { "New_Document" }, body, pageSize, landscape) }
            ) {
                Text(context.getString(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun MergePdfsDialog(
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onMerge: (List<PdfDocumentItem>, String) -> Unit
) {
    val context = LocalContext.current
    val selectedOrder = remember { mutableStateListOf<PdfDocumentItem>() }
    var outputName by remember { mutableStateOf("Merged_Document") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_merge_title)) },
        text = {
            if (documents.size < 2) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(context.getString(R.string.merge_select_hint), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = outputName,
                        onValueChange = { outputName = it },
                        label = { Text(context.getString(R.string.merge_output_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    documents.forEach { doc ->
                        val idx = selectedOrder.indexOfFirst { it.id == doc.id }
                        val isSelected = idx >= 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isSelected) selectedOrder.removeAt(idx) else selectedOrder.add(doc)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    if (checked && !isSelected) selectedOrder.add(doc)
                                    else if (!checked && isSelected) selectedOrder.removeAt(idx)
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                if (isSelected) {
                                    Text("#${idx + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (isSelected && idx > 0) {
                                IconButton(onClick = {
                                    val item = selectedOrder.removeAt(idx)
                                    selectedOrder.add(idx - 1, item)
                                }) {
                                    Icon(KrasIcons.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (isSelected && idx < selectedOrder.lastIndex) {
                                IconButton(onClick = {
                                    val item = selectedOrder.removeAt(idx)
                                    selectedOrder.add(idx + 1, item)
                                }) {
                                    Icon(KrasIcons.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onMerge(selectedOrder.toList(), outputName) },
                enabled = selectedOrder.size >= 2
            ) {
                Text(context.getString(R.string.action_merge_pdf))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun SplitPdfDialog(
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onSplit: (PdfDocumentItem, List<Int>, String) -> Unit
) {
    val context = LocalContext.current
    var selectedDoc by remember { mutableStateOf(documents.firstOrNull()) }
    var rangeInput by remember { mutableStateOf("1") }
    var outputName by remember { mutableStateOf("Extracted_Pages") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_split_title)) },
        text = {
            if (documents.isEmpty()) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(context.getString(R.string.split_select_pdf), style = MaterialTheme.typography.labelMedium)
                    documents.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDoc = doc; errorMsg = null },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedDoc?.id == doc.id, onClick = { selectedDoc = doc })
                            Text(
                                text = localizedDocLabel(doc),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    OutlinedTextField(
                        value = rangeInput,
                        onValueChange = { rangeInput = it; errorMsg = null },
                        label = { Text(context.getString(R.string.split_range_hint)) },
                        isError = errorMsg != null,
                        supportingText = errorMsg?.let { { Text(it) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = outputName,
                        onValueChange = { outputName = it },
                        label = { Text(context.getString(R.string.create_pdf_doc_title_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedDoc != null,
                onClick = {
                    val doc = selectedDoc ?: return@Button
                    val parsed = FileFormatters.parsePageRange(rangeInput, doc.pageCount)
                    if (parsed == null) {
                        errorMsg = context.getString(R.string.error_invalid_page_range, doc.pageCount)
                    } else {
                        onSplit(doc, parsed, outputName)
                    }
                }
            ) {
                Text(context.getString(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun ReorderPagesDialog(
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onReorder: (PdfDocumentItem, List<Int>, String) -> Unit
) {
    val context = LocalContext.current
    var selectedDoc by remember { mutableStateOf(documents.firstOrNull()) }
    val pageOrder = remember(selectedDoc?.id) {
        mutableStateListOf<Int>().apply {
            val count = selectedDoc?.pageCount ?: 0
            addAll(0 until count)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_reorder_title)) },
        text = {
            if (documents.isEmpty()) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    documents.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDoc = doc },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedDoc?.id == doc.id, onClick = { selectedDoc = doc })
                            Text(localizedDocLabel(doc), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(context.getString(R.string.reorder_hint), style = MaterialTheme.typography.labelMedium)
                        OutlinedButton(onClick = { pageOrder.reverse() }) {
                            Text(context.getString(R.string.reorder_reverse_btn), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    pageOrder.forEachIndexed { pos, originalIdx ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = context.getString(R.string.bookmark_page_label, originalIdx + 1),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    enabled = pos > 0,
                                    onClick = {
                                        val moved = pageOrder.removeAt(pos)
                                        pageOrder.add(pos - 1, moved)
                                    }
                                ) {
                                    Icon(KrasIcons.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    enabled = pos < pageOrder.lastIndex,
                                    onClick = {
                                        val moved = pageOrder.removeAt(pos)
                                        pageOrder.add(pos + 1, moved)
                                    }
                                ) {
                                    Icon(KrasIcons.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedDoc != null && pageOrder.isNotEmpty(),
                onClick = {
                    val doc = selectedDoc ?: return@Button
                    val base = doc.displayName.removeSuffix(".pdf").removeSuffix(".PDF")
                    onReorder(doc, pageOrder.toList(), "${base}_reordered")
                }
            ) {
                Text(context.getString(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun RotatePdfDialog(
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onRotate: (PdfDocumentItem, Int, Int?) -> Unit
) {
    val context = LocalContext.current
    var selectedDoc by remember { mutableStateOf(documents.firstOrNull()) }
    var angle by remember { mutableIntStateOf(90) }
    var allPages by remember { mutableStateOf(true) }
    var singlePageText by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_rotate_title)) },
        text = {
            if (documents.isEmpty()) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    documents.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDoc = doc },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedDoc?.id == doc.id, onClick = { selectedDoc = doc })
                            Text(localizedDocLabel(doc), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Text(context.getString(R.string.rotate_angle_label), style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(90, 180, 270).forEach { deg ->
                            FilterChip(
                                selected = angle == deg,
                                onClick = { angle = deg },
                                label = { Text("${deg}°") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = allPages,
                            onClick = { allPages = true },
                            label = { Text(context.getString(R.string.rotate_all_pages)) }
                        )
                        FilterChip(
                            selected = !allPages,
                            onClick = { allPages = false },
                            label = { Text(context.getString(R.string.rotate_single_page)) }
                        )
                    }
                    if (!allPages) {
                        OutlinedTextField(
                            value = singlePageText,
                            onValueChange = { singlePageText = it },
                            label = { Text("1–${selectedDoc?.pageCount ?: 1}") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedDoc != null,
                onClick = {
                    val doc = selectedDoc ?: return@Button
                    val target = if (allPages) null else {
                        val parsed = FileFormatters.normalizeDigits(singlePageText).trim().toIntOrNull() ?: 1
                        (parsed - 1).coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
                    }
                    onRotate(doc, angle, target)
                }
            ) {
                Text(context.getString(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun DeletePagesDialog(
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onDelete: (PdfDocumentItem, Set<Int>) -> Unit
) {
    val context = LocalContext.current
    var selectedDoc by remember { mutableStateOf(documents.firstOrNull()) }
    var pagesInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_delete_pages_title)) },
        text = {
            if (documents.isEmpty()) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    documents.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDoc = doc; errorMsg = null },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedDoc?.id == doc.id, onClick = { selectedDoc = doc })
                            Text(localizedDocLabel(doc), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedTextField(
                        value = pagesInput,
                        onValueChange = { pagesInput = it; errorMsg = null },
                        label = { Text(context.getString(R.string.delete_pages_hint)) },
                        isError = errorMsg != null,
                        supportingText = errorMsg?.let { { Text(it) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedDoc != null,
                onClick = {
                    val doc = selectedDoc ?: return@Button
                    val parsed = FileFormatters.parsePageRange(pagesInput, doc.pageCount)?.toSet()
                    when {
                        parsed == null -> errorMsg = context.getString(R.string.error_invalid_page_range, doc.pageCount)
                        parsed.size >= doc.pageCount -> errorMsg = context.getString(R.string.error_cannot_delete_all_pages)
                        else -> onDelete(doc, parsed)
                    }
                }
            ) {
                Text(context.getString(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun CompressPdfDialog(
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onCompress: (PdfDocumentItem, CompressionLevel) -> Unit
) {
    val context = LocalContext.current
    var selectedDoc by remember { mutableStateOf(documents.firstOrNull()) }
    var level by remember { mutableStateOf(CompressionLevel.BALANCED) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_compress_title)) },
        text = {
            if (documents.isEmpty()) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    documents.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDoc = doc },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedDoc?.id == doc.id, onClick = { selectedDoc = doc })
                            Text(
                                "${doc.displayName} (${FileFormatters.formatFileSize(doc.fileSizeBytes)})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(context.getString(R.string.compress_level_label), style = MaterialTheme.typography.labelMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            CompressionLevel.LIGHT to R.string.compress_level_light,
                            CompressionLevel.BALANCED to R.string.compress_level_balanced,
                            CompressionLevel.MAXIMUM to R.string.compress_level_max
                        ).forEach { (preset, labelRes) ->
                            FilterChip(
                                selected = level == preset,
                                onClick = { level = preset },
                                label = { Text(context.getString(labelRes)) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedDoc != null,
                onClick = { selectedDoc?.let { onCompress(it, level) } }
            ) {
                Text(context.getString(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun ProtectPdfDialog(
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onProtect: (PdfDocumentItem, String) -> Unit
) {
    val context = LocalContext.current
    var selectedDoc by remember { mutableStateOf(documents.firstOrNull()) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var mismatchError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_protect_title)) },
        text = {
            if (documents.isEmpty()) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    documents.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDoc = doc },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedDoc?.id == doc.id, onClick = { selectedDoc = doc })
                            Text(doc.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; mismatchError = false },
                        label = { Text(context.getString(R.string.protect_password_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; mismatchError = false },
                        label = { Text(context.getString(R.string.protect_password_confirm)) },
                        visualTransformation = PasswordVisualTransformation(),
                        isError = mismatchError,
                        supportingText = if (mismatchError) {
                            { Text(context.getString(R.string.protect_password_mismatch)) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedDoc != null && password.isNotBlank() && confirmPassword.isNotBlank(),
                onClick = {
                    if (password != confirmPassword) {
                        mismatchError = true
                    } else {
                        selectedDoc?.let { onProtect(it, password) }
                    }
                }
            ) {
                Text(context.getString(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun UnlockPdfDialog(
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onUnlock: (PdfDocumentItem, String) -> Unit
) {
    val context = LocalContext.current
    var selectedDoc by remember { mutableStateOf(documents.firstOrNull()) }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_unlock_title)) },
        text = {
            if (documents.isEmpty()) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    documents.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDoc = doc },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedDoc?.id == doc.id, onClick = { selectedDoc = doc })
                            Text(doc.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(context.getString(R.string.unlock_password_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedDoc != null && password.isNotEmpty(),
                onClick = { selectedDoc?.let { onUnlock(it, password) } }
            ) {
                Text(context.getString(R.string.action_unlock))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun WatermarkPdfDialog(
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onApply: (PdfDocumentItem, String, Float, Boolean) -> Unit
) {
    val context = LocalContext.current
    var selectedDoc by remember { mutableStateOf(documents.firstOrNull()) }
    var watermarkText by remember { mutableStateOf("") }
    var opacity by remember { mutableFloatStateOf(0.22f) }
    var addPageNumbers by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_watermark_title)) },
        text = {
            if (documents.isEmpty()) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    documents.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDoc = doc },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedDoc?.id == doc.id, onClick = { selectedDoc = doc })
                            Text(localizedDocLabel(doc), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedTextField(
                        value = watermarkText,
                        onValueChange = { watermarkText = it },
                        label = { Text(context.getString(R.string.watermark_text_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (watermarkText.isNotBlank()) {
                        Text(
                            text = context.getString(R.string.watermark_opacity_label, (opacity * 100).roundToInt()),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = opacity,
                            onValueChange = { opacity = it },
                            valueRange = 0.1f..0.6f
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = context.getString(R.string.watermark_page_numbers),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = addPageNumbers, onCheckedChange = { addPageNumbers = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedDoc != null && (watermarkText.isNotBlank() || addPageNumbers),
                onClick = { selectedDoc?.let { onApply(it, watermarkText, opacity, addPageNumbers) } }
            ) {
                Text(context.getString(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun PdfToImagesDialog(
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onExport: (PdfDocumentItem, List<Int>) -> Unit
) {
    val context = LocalContext.current
    var selectedDoc by remember { mutableStateOf(documents.firstOrNull()) }
    var rangeInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.tool_pdf_to_images_title)) },
        text = {
            if (documents.isEmpty()) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    documents.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDoc = doc; errorMsg = null },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedDoc?.id == doc.id, onClick = { selectedDoc = doc })
                            Text(localizedDocLabel(doc), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedTextField(
                        value = rangeInput,
                        onValueChange = { rangeInput = it; errorMsg = null },
                        label = { Text(context.getString(R.string.pdf_to_images_range_hint)) },
                        isError = errorMsg != null,
                        supportingText = errorMsg?.let { { Text(it) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedDoc != null,
                onClick = {
                    val doc = selectedDoc ?: return@Button
                    val indices = if (rangeInput.isBlank()) {
                        (0 until doc.pageCount).toList()
                    } else {
                        FileFormatters.parsePageRange(rangeInput, doc.pageCount)
                    }
                    if (indices == null) {
                        errorMsg = context.getString(R.string.error_invalid_page_range, doc.pageCount)
                    } else {
                        onExport(doc, indices)
                    }
                }
            ) {
                Text(context.getString(R.string.action_share))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun PickSinglePdfDialog(
    title: String,
    documents: List<PdfDocumentItem>,
    onDismiss: () -> Unit,
    onPick: (PdfDocumentItem) -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (documents.isEmpty()) {
                EmptyEligibleDocsHint()
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    documents.forEach { doc ->
                        Surface(
                            onClick = { onPick(doc) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(doc.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_cancel)) }
        }
    )
}
