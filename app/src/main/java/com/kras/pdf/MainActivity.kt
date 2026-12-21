package com.kras.pdf

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KrasPdfApp() }
    }
}

private enum class AppTab(val title: String) {
    HOME("Home"), FILES("Files"), TOOLS("Tools"), FAVORITES("Favorites"), SETTINGS("Settings")
}

@Composable
private fun KrasPdfApp() {
    var tab by remember { mutableStateOf(AppTab.HOME) }
    var selectedPdf by remember { mutableStateOf<Uri?>(null) }
    var selectedName by remember { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            selectedPdf = uri
            selectedName = uri.lastPathSegment?.substringAfterLast('/') ?: "Document.pdf"
        }
    }
    MaterialTheme(colorScheme = lightColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFFC62828),
        secondary = androidx.compose.ui.graphics.Color(0xFF424242),
        background = androidx.compose.ui.graphics.Color(0xFFF5F5F6),
        surface = androidx.compose.ui.graphics.Color.White
    )) {
        Scaffold(
            bottomBar = {
                if (selectedPdf == null) NavigationBar {
                    AppTab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = { tab = item },
                            icon = {
                                Icon(when (item) {
                                    AppTab.HOME -> Icons.Default.Home
                                    AppTab.FILES -> Icons.Default.Folder
                                    AppTab.TOOLS -> Icons.Default.Build
                                    AppTab.FAVORITES -> Icons.Default.Star
                                    AppTab.SETTINGS -> Icons.Default.Settings
                                }, contentDescription = item.title)
                            },
                            label = { Text(item.title) }
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(if (selectedPdf == null) padding else PaddingValues(0.dp))) {
                val uri = selectedPdf
                if (uri != null) PdfReaderScreen(uri, selectedName, { selectedPdf = null }) { picker.launch(arrayOf("application/pdf")) }
                else when (tab) {
                    AppTab.HOME -> HomeScreen({ picker.launch(arrayOf("application/pdf")) }, { tab = AppTab.TOOLS })
                    AppTab.FILES -> FilesScreen { picker.launch(arrayOf("application/pdf")) }
                    AppTab.TOOLS -> ToolsScreen()
                    AppTab.FAVORITES -> EmptyState("No favorites yet", "Starred documents will appear here.")
                    AppTab.SETTINGS -> SettingsScreen()
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(onOpen: () -> Unit, onTools: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(13.dp)) {
                    Icon(Icons.Default.PictureAsPdf, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.padding(11.dp).size(28.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("KRAS PDF", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Your documents, simplified", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                IconButton(onClick = {}) { Icon(Icons.Default.Search, "Search") }
            }
        }
        item {
            Text("Welcome back", fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("What would you like to do today?", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.PictureAsPdf, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(34.dp))
                    Text("Open a PDF document", color = androidx.compose.ui.graphics.Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Read and navigate your PDF files.", color = androidx.compose.ui.graphics.Color.White.copy(alpha = .85f))
                    Button(onClick = onOpen, colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color.White, contentColor = MaterialTheme.colorScheme.primary)) {
                        Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("Choose PDF")
                    }
                }
            }
        }
        item { Text("Quick tools", fontSize = 19.sp, fontWeight = FontWeight.Bold) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction("Merge", Icons.Default.MergeType, Modifier.weight(1f), onTools)
                QuickAction("Scan", Icons.Default.DocumentScanner, Modifier.weight(1f), onTools)
                QuickAction("Sign", Icons.Default.Draw, Modifier.weight(1f), onTools)
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Recent documents", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Your opened documents will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun QuickAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 17.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(7.dp)); Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun FilesScreen(onOpen: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Files", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Open PDF documents from your device.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = onOpen) {
            Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("Browse device")
        }
    }
}

@Composable
private fun ToolsScreen() {
    val tools = listOf(
        "Merge PDF" to "Combine multiple PDF files",
        "Split PDF" to "Extract pages into separate files",
        "Compress PDF" to "Reduce PDF file size",
        "Rotate pages" to "Rotate document pages",
        "Organize pages" to "Reorder or remove pages",
        "Scan to PDF" to "Capture paper documents",
        "Sign PDF" to "Add a handwritten signature",
        "Protect PDF" to "Secure a document with a password"
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("PDF tools", fontSize = 27.sp, fontWeight = FontWeight.Bold) }
        item { Text("These tools will be implemented in upcoming development phases.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(tools) { tool ->
            Card(shape = RoundedCornerShape(14.dp)) {
                ListItem(
                    headlineContent = { Text(tool.first, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text(tool.second) },
                    leadingContent = { Icon(Icons.Default.Build, null, tint = MaterialTheme.colorScheme.primary) },
                    trailingContent = { Icon(Icons.Default.Schedule, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                )
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        ListItem(headlineContent = { Text("Appearance") }, supportingContent = { Text("System theme") }, leadingContent = { Icon(Icons.Default.Palette, null) })
        ListItem(headlineContent = { Text("Language") }, supportingContent = { Text("English · Arabic support planned") }, leadingContent = { Icon(Icons.Default.Language, null) })
        ListItem(headlineContent = { Text("About KRAS PDF") }, supportingContent = { Text("Version 1.0.0 · Development build") }, leadingContent = { Icon(Icons.Default.Info, null) })
    }
}

@Composable
private fun EmptyState(title: String, message: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.StarBorder, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PdfReaderScreen(uri: Uri, title: String, onBack: () -> Unit, onPickAnother: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var pageIndex by remember(uri) { mutableIntStateOf(0) }
    var pageCount by remember(uri) { mutableIntStateOf(0) }
    var bitmap by remember(uri, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var errorMessage by remember(uri) { mutableStateOf<String?>(null) }
    var loading by remember(uri, pageIndex) { mutableStateOf(true) }

    LaunchedEffect(uri, pageIndex) {
        loading = true
        val result = withContext(Dispatchers.IO) {
            try {
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: error("Cannot open this document.")
                descriptor.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = renderer.pageCount
                        check(count > 0) { "This PDF has no pages." }
                        renderer.openPage(pageIndex.coerceIn(0, count - 1)).use { page ->
                            val scale = minOf(2f, 1600f / page.width.coerceAtLeast(1))
                            val bmp = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            Triple(count, bmp, null)
                        }
                    }
                }
            } catch (t: Throwable) { Triple(0, null, t.message ?: "Unable to render this PDF.") }
        }
        pageCount = result.first
        bitmap = result.second
        errorMessage = result.third
        loading = false
        if (pageCount > 0 && pageIndex >= pageCount) pageIndex = pageCount - 1
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Text(title, Modifier.weight(1f), maxLines = 1, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = onPickAnother) { Icon(Icons.Default.FolderOpen, "Open another PDF") }
        }
        Box(Modifier.weight(1f).fillMaxWidth().background(androidx.compose.ui.graphics.Color(0xFFE5E5E7)), contentAlignment = Alignment.Center) {
            when {
                loading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                errorMessage != null -> Text(errorMessage ?: "Error", Modifier.padding(24.dp))
                bitmap != null -> Image(bitmap!!.asImageBitmap(), contentDescription = "PDF page ${pageIndex + 1}", modifier = Modifier.fillMaxWidth().padding(10.dp))
            }
        }
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) { Icon(Icons.Default.ChevronLeft, "Previous page") }
            Text(if (pageCount > 0) "Page ${pageIndex + 1} of $pageCount" else "Page —", fontWeight = FontWeight.Medium)
            IconButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageCount > 0 && pageIndex < pageCount - 1) { Icon(Icons.Default.ChevronRight, "Next page") }
        }
    }
}
