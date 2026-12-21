package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.example.domain.model.PageSizePreset
import com.example.domain.model.PdfMetadataInfo
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed class PdfInspectionResult {
    data class Success(
        val pageCount: Int,
        val metadata: PdfMetadataInfo
    ) : PdfInspectionResult()

    data object PasswordRequired : PdfInspectionResult()
    data object WrongPassword : PdfInspectionResult()
    data object FileNotFound : PdfInspectionResult()
    data class Error(val message: String) : PdfInspectionResult()
}

/**
 * Dual-engine PDF core:
 * - Android [PdfRenderer] for high-speed, low-memory hardware-backed rasterization + LRU page cache.
 * - Apache PDFBox-Android (Apache 2.0) for text extraction, search, metadata, password decryption,
 *   PDF creation, merging, splitting/extracting, page rotation, and page deletion.
 */
class PdfEngine(private val context: Context) {

    private val renderMutex = Mutex()
    private val maxCacheKb: Int = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
        .toInt()
        .coerceIn(8 * 1024, 64 * 1024)

    private val pageCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    fun clearMemoryCache() {
        pageCache.evictAll()
    }

    fun getThumbnailsDir(): File {
        return File(context.cacheDir, "thumbnails").apply { mkdirs() }
    }

    fun getTempDecryptedDir(): File {
        return File(context.cacheDir, "decrypted_tmp").apply { mkdirs() }
    }

    fun clearDiskCache() {
        clearMemoryCache()
        getThumbnailsDir().listFiles()?.forEach { it.delete() }
        getTempDecryptedDir().listFiles()?.forEach { it.delete() }
    }

    fun computeCacheSizeBytes(): Long {
        val thumbBytes = getThumbnailsDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val tmpBytes = getTempDecryptedDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return thumbBytes + tmpBytes
    }

    suspend fun inspectPdf(file: File, password: String? = null): PdfInspectionResult =
        withContext(Dispatchers.IO) {
            if (!file.exists() || !file.canRead()) {
                return@withContext PdfInspectionResult.FileNotFound
            }
            try {
                val doc = if (password != null) {
                    PDDocument.load(file, password, MemoryUsageSetting.setupTempFileOnly())
                } else {
                    PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly())
                }
                doc.use { pd ->
                    val info = pd.documentInformation
                    val metadata = PdfMetadataInfo(
                        fileName = file.name,
                        pageCount = pd.numberOfPages,
                        fileSizeBytes = file.length(),
                        title = info?.title?.takeIf { it.isNotBlank() },
                        author = info?.author?.takeIf { it.isNotBlank() },
                        creator = info?.creator?.takeIf { it.isNotBlank() },
                        pdfVersion = pd.version.toString(),
                        isEncrypted = pd.isEncrypted,
                        lastModified = file.lastModified()
                    )
                    PdfInspectionResult.Success(pd.numberOfPages, metadata)
                }
            } catch (e: InvalidPasswordException) {
                if (password == null) {
                    PdfInspectionResult.PasswordRequired
                } else {
                    PdfInspectionResult.WrongPassword
                }
            } catch (e: Exception) {
                PdfInspectionResult.Error(e.localizedMessage ?: "Unsupported or corrupted PDF")
            }
        }

    /**
     * Decrypts a password-protected PDF to a private temporary cache file so Android PdfRenderer
     * can render pages smoothly. Caller MUST delete the temp file when closing the reader.
     */
    suspend fun createDecryptedTempCopy(sourceFile: File, password: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val tempFile = File(getTempDecryptedDir(), "tmp_${System.nanoTime()}.pdf")
                PDDocument.load(sourceFile, password, MemoryUsageSetting.setupTempFileOnly()).use { pd ->
                    pd.isAllSecurityToBeRemoved = true
                    pd.save(tempFile)
                }
                tempFile
            }
        }

    /** Fast, lightweight page-count probe using Android's native PDF renderer. */
    suspend fun getPageCountFast(file: File): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists() || !file.canRead()) throw IllegalStateException("File not found")
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }
    }

    suspend fun renderPage(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int,
        extraRotationDegrees: Int = 0
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        if (!file.exists()) {
            return@withContext Result.failure(IllegalStateException("File not found"))
        }
        val normalizedRotation = ((extraRotationDegrees % 360) + 360) % 360
        val safeWidth = targetWidthPx.coerceIn(240, 2200)
        val cacheKey = "${file.absolutePath}_${file.lastModified()}_${pageIndex}_${safeWidth}_$normalizedRotation"

        pageCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) {
                return@withContext Result.success(cached)
            }
        }

        renderMutex.withLock {
            pageCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) {
                    return@withLock Result.success(cached)
                }
            }
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex < 0 || pageIndex >= renderer.pageCount) {
                            throw IndexOutOfBoundsException("Page $pageIndex out of bounds")
                        }
                        renderer.openPage(pageIndex).use { page ->
                            val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                            val width = safeWidth
                            val height = (width * aspect).toInt().coerceIn(240, 3200)
                            val baseBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            Canvas(baseBitmap).drawColor(Color.WHITE)
                            page.render(baseBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val finalBitmap = if (normalizedRotation != 0) {
                                val matrix = Matrix().apply { postRotate(normalizedRotation.toFloat()) }
                                val rotated = Bitmap.createBitmap(
                                    baseBitmap,
                                    0,
                                    0,
                                    baseBitmap.width,
                                    baseBitmap.height,
                                    matrix,
                                    true
                                )
                                if (rotated != baseBitmap) baseBitmap.recycle()
                                rotated
                            } else {
                                baseBitmap
                            }
                            pageCache.put(cacheKey, finalBitmap)
                            finalBitmap
                        }
                    }
                }
            }
        }
    }

    suspend fun generateThumbnail(file: File, documentKey: String): String? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        val thumbFile = File(getThumbnailsDir(), "thumb_${documentKey.hashCode()}_${file.lastModified()}.jpg")
        if (thumbFile.exists() && thumbFile.length() > 0L) {
            return@withContext thumbFile.absolutePath
        }
        val rendered = renderPage(file, pageIndex = 0, targetWidthPx = 320).getOrNull() ?: return@withContext null
        runCatching {
            FileOutputStream(thumbFile).use { out ->
                rendered.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            thumbFile.absolutePath
        }.getOrNull()
    }

    suspend fun extractPageText(file: File, pageIndex: Int, password: String? = null): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val doc = if (password != null) {
                    PDDocument.load(file, password, MemoryUsageSetting.setupTempFileOnly())
                } else {
                    PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly())
                }
                doc.use { pd ->
                    val stripper = PDFTextStripper().apply {
                        startPage = pageIndex + 1
                        endPage = pageIndex + 1
                    }
                    stripper.getText(pd).trim()
                }
            }
        }

    suspend fun extractAllText(file: File, password: String? = null): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val doc = if (password != null) {
                    PDDocument.load(file, password, MemoryUsageSetting.setupTempFileOnly())
                } else {
                    PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly())
                }
                doc.use { pd ->
                    PDFTextStripper().getText(pd).trim()
                }
            }
        }

    suspend fun searchInPdf(file: File, query: String, password: String? = null): Result<List<Int>> =
        withContext(Dispatchers.IO) {
            val cleanQuery = query.trim()
            if (cleanQuery.isEmpty()) return@withContext Result.success(emptyList())
            runCatching {
                val doc = if (password != null) {
                    PDDocument.load(file, password, MemoryUsageSetting.setupTempFileOnly())
                } else {
                    PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly())
                }
                doc.use { pd ->
                    val matchingPages = mutableListOf<Int>()
                    val stripper = PDFTextStripper()
                    for (pageNum in 1..pd.numberOfPages) {
                        stripper.startPage = pageNum
                        stripper.endPage = pageNum
                        val text = stripper.getText(pd)
                        if (text.contains(cleanQuery, ignoreCase = true)) {
                            matchingPages.add(pageNum - 1)
                        }
                    }
                    matchingPages
                }
            }
        }

    suspend fun createTextOrBlankPdf(
        outputFile: File,
        title: String,
        bodyText: String,
        pageSize: PageSizePreset,
        landscape: Boolean
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val rect = if (landscape) {
                PDRectangle(pageSize.heightPts, pageSize.widthPts)
            } else {
                PDRectangle(pageSize.widthPts, pageSize.heightPts)
            }
            PDDocument().use { document ->
                document.documentInformation.title = title
                document.documentInformation.creator = "KRAS PDF"

                val margin = 48f
                val maxWidth = rect.width - (margin * 2)
                val font = PDType1Font.HELVETICA
                val boldFont = PDType1Font.HELVETICA_BOLD
                val fontSize = 11.5f
                val leading = 17f

                // Sanitize to WinAnsiEncoding-safe characters for Type1 standard fonts
                val safeTitle = sanitizeWinAnsi(title)
                val safeLines = wrapText(sanitizeWinAnsi(bodyText), font, fontSize, maxWidth)

                var currentPage = PDPage(rect)
                document.addPage(currentPage)
                var contentStream = PDPageContentStream(document, currentPage)
                var y = rect.height - margin

                // Draw clean header bar if title is present
                if (safeTitle.isNotBlank()) {
                    contentStream.setNonStrokingColor(0.78f, 0.16f, 0.16f)
                    contentStream.addRect(margin, y - 4f, 4f, 20f)
                    contentStream.fill()

                    contentStream.beginText()
                    contentStream.setNonStrokingColor(0.08f, 0.09f, 0.11f)
                    contentStream.setFont(boldFont, 18f)
                    contentStream.newLineAtOffset(margin + 12f, y)
                    contentStream.showText(safeTitle.take(70))
                    contentStream.endText()
                    y -= 34f
                }

                if (safeLines.isNotEmpty()) {
                    contentStream.setNonStrokingColor(0.14f, 0.15f, 0.18f)
                    contentStream.setFont(font, fontSize)
                    for (line in safeLines) {
                        if (y < margin + leading) {
                            contentStream.close()
                            currentPage = PDPage(rect)
                            document.addPage(currentPage)
                            contentStream = PDPageContentStream(document, currentPage)
                            contentStream.setNonStrokingColor(0.14f, 0.15f, 0.18f)
                            contentStream.setFont(font, fontSize)
                            y = rect.height - margin
                        }
                        if (line.isNotEmpty()) {
                            contentStream.beginText()
                            contentStream.newLineAtOffset(margin, y)
                            contentStream.showText(line)
                            contentStream.endText()
                        }
                        y -= leading
                    }
                }
                contentStream.close()
                document.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun createPdfFromImages(
        outputFile: File,
        imageUris: List<Uri>,
        pageSize: PageSizePreset,
        landscape: Boolean
    ): Result<File> = withContext(Dispatchers.IO) {
        if (imageUris.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No images selected"))
        }
        runCatching {
            val rect = if (landscape) {
                PDRectangle(pageSize.heightPts, pageSize.widthPts)
            } else {
                PDRectangle(pageSize.widthPts, pageSize.heightPts)
            }
            val margin = 28f
            val availWidth = rect.width - margin * 2
            val availHeight = rect.height - margin * 2

            PDDocument().use { document ->
                document.documentInformation.creator = "KRAS PDF"
                for (uri in imageUris) {
                    val bitmap = decodeDownsampledBitmap(uri, 1800) ?: continue
                    try {
                        val page = PDPage(rect)
                        document.addPage(page)
                        val pdImage = runCatching {
                            JPEGFactory.createFromImage(document, bitmap, 0.88f)
                        }.getOrElse {
                            LosslessFactory.createFromImage(document, bitmap)
                        }
                        val scale = minOf(
                            availWidth / pdImage.width.toFloat(),
                            availHeight / pdImage.height.toFloat()
                        )
                        val drawW = pdImage.width * scale
                        val drawH = pdImage.height * scale
                        val x = (rect.width - drawW) / 2f
                        val y = (rect.height - drawH) / 2f

                        PDPageContentStream(document, page).use { stream ->
                            stream.drawImage(pdImage, x, y, drawW, drawH)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
                if (document.numberOfPages == 0) {
                    throw IllegalStateException("Could not decode any selected images")
                }
                document.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun mergePdfs(sourceFiles: List<File>, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            if (sourceFiles.size < 2) {
                return@withContext Result.failure(IllegalArgumentException("Select at least 2 PDF files"))
            }
            runCatching {
                val merger = PDFMergerUtility()
                merger.destinationFileName = outputFile.absolutePath
                sourceFiles.forEach { file ->
                    merger.addSource(file)
                }
                merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
                outputFile
            }
        }

    suspend fun extractPages(
        sourceFile: File,
        pageIndicesZeroBased: List<Int>,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        if (pageIndicesZeroBased.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No pages selected"))
        }
        runCatching {
            PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly()).use { src ->
                PDDocument().use { dst ->
                    dst.documentInformation.creator = "KRAS PDF"
                    for (idx in pageIndicesZeroBased) {
                        if (idx in 0 until src.numberOfPages) {
                            dst.importPage(src.getPage(idx))
                        }
                    }
                    if (dst.numberOfPages == 0) {
                        throw IllegalArgumentException("Selected pages out of range")
                    }
                    dst.save(outputFile)
                }
            }
            outputFile
        }
    }

    suspend fun rotatePdf(
        sourceFile: File,
        angleDegrees: Int,
        targetPageZeroBased: Int?, // null = all pages
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                if (targetPageZeroBased == null) {
                    for (i in 0 until doc.numberOfPages) {
                        val page = doc.getPage(i)
                        page.rotation = (page.rotation + angleDegrees) % 360
                    }
                } else if (targetPageZeroBased in 0 until doc.numberOfPages) {
                    val page = doc.getPage(targetPageZeroBased)
                    page.rotation = (page.rotation + angleDegrees) % 360
                }
                doc.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun deletePages(
        sourceFile: File,
        pagesToDeleteZeroBased: Set<Int>,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                if (pagesToDeleteZeroBased.size >= doc.numberOfPages) {
                    throw IllegalArgumentException("Cannot delete all pages from a PDF")
                }
                pagesToDeleteZeroBased
                    .filter { it in 0 until doc.numberOfPages }
                    .sortedDescending()
                    .forEach { idx ->
                        doc.removePage(idx)
                    }
                doc.save(outputFile)
            }
            outputFile
        }
    }

    private fun decodeDownsampledBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }

    private fun sanitizeWinAnsi(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when {
                ch == '\n' || ch == '\r' || ch == '\t' -> sb.append(ch)
                ch.code in 32..126 || ch.code in 160..255 -> sb.append(ch)
                else -> sb.append(' ')
            }
        }
        return sb.toString()
    }

    private fun wrapText(text: String, font: PDType1Font, fontSize: Float, maxWidth: Float): List<String> {
        if (text.isBlank()) return emptyList()
        val lines = mutableListOf<String>()
        for (paragraph in text.split("\n")) {
            val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                lines.add("")
                continue
            }
            var currentLine = StringBuilder()
            for (word in words) {
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                val width = runCatching { font.getStringWidth(candidate) / 1000f * fontSize }.getOrDefault(0f)
                if (width <= maxWidth) {
                    currentLine = StringBuilder(candidate)
                } else {
                    if (currentLine.isNotEmpty()) {
                        lines.add(currentLine.toString())
                    }
                    currentLine = StringBuilder(word)
                }
            }
            if (currentLine.isNotEmpty()) {
                lines.add(currentLine.toString())
            }
        }
        return lines
    }
}
