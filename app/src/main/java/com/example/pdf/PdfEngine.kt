package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.LruCache
import com.example.domain.model.CompressionLevel
import com.example.domain.model.PageAnnotation
import com.example.domain.model.PageSizePreset
import com.example.domain.model.PdfMetadataInfo
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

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

data class PdfFastProbeResult(
    val pageCount: Int,
    val isPasswordProtected: Boolean
)

/**
 * Dual-engine PDF core:
 * - Android [PdfRenderer] with a pooled persistent renderer session + dynamic LRU bitmap cache
 *   for fast, low-memory page rasterization.
 * - Android [PdfDocument] + HarfBuzz StaticLayout for full Arabic/Unicode text PDF creation.
 * - Apache PDFBox-Android (Apache 2.0, lazily initialized) for metadata, search, text extraction,
 *   merging, splitting, rotating, reordering, deleting, compressing, encrypting, decrypting, and watermarking.
 */
class PdfEngine(private val context: Context) {

    private val appContext = context.applicationContext
    // Dedicated mutex for interactive Reader rendering so background thumbnails NEVER block opening/scrolling
    private val readerMutex = Mutex()
    private val thumbnailMutex = Mutex()

    @Volatile
    private var pdfBoxInitialized = false
    private val pdfBoxInitLock = Any()

    // Pooled PdfRenderer session dedicated to interactive reading
    private var activeRendererPath: String? = null
    private var activeRendererLastModified: Long = -1L
    private var activePfd: ParcelFileDescriptor? = null
    private var activeRenderer: PdfRenderer? = null

    private val pageAspectCache = ConcurrentHashMap<String, Float>()

    private val maxCacheKb: Int = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
        .toInt()
        .coerceIn(8 * 1024, 64 * 1024)

    private val pageCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    /**
     * Uses up to 24 MB of fast RAM and spills to temporary disk storage only for very large PDFs.
     * Avoids slow flash disk I/O that setupTempFileOnly() incurs on every PDFBox operation.
     */
    private fun pdfBoxMemorySetting(): MemoryUsageSetting =
        MemoryUsageSetting.setupMixed(24L * 1024L * 1024L)

    internal fun ensurePdfBoxInitialized() {
        if (!pdfBoxInitialized) {
            synchronized(pdfBoxInitLock) {
                if (!pdfBoxInitialized) {
                    PDFBoxResourceLoader.init(appContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }

    fun clearMemoryCache() {
        pageCache.evictAll()
        pageAspectCache.clear()
    }

    fun trimMemoryHalf() {
        pageCache.trimToSize(pageCache.maxSize() / 2)
    }

    suspend fun closeActiveRenderer(onlyIfPathMatches: String? = null) {
        readerMutex.withLock {
            if (onlyIfPathMatches == null || activeRendererPath == onlyIfPathMatches) {
                closeActiveRendererLocked()
            }
        }
    }

    suspend fun evictFileCache(filePath: String) {
        val prefix = "${filePath}_"
        pageCache.snapshot().keys.forEach { key ->
            if (key.startsWith(prefix)) {
                pageCache.remove(key)
            }
        }
        pageAspectCache.keys.removeIf { it.startsWith(prefix) }
        closeActiveRenderer(onlyIfPathMatches = filePath)
    }

    private fun closeActiveRendererLocked() {
        runCatching { activeRenderer?.close() }
        runCatching { activePfd?.close() }
        activeRenderer = null
        activePfd = null
        activeRendererPath = null
        activeRendererLastModified = -1L
    }

    private fun getOrOpenRendererLocked(file: File): PdfRenderer {
        val path = file.absolutePath
        val lastMod = file.lastModified()
        val existing = activeRenderer
        if (existing != null && activeRendererPath == path && activeRendererLastModified == lastMod) {
            return existing
        }
        closeActiveRendererLocked()
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            val renderer = PdfRenderer(pfd)
            activePfd = pfd
            activeRenderer = renderer
            activeRendererPath = path
            activeRendererLastModified = lastMod
            renderer
        } catch (t: Throwable) {
            runCatching { pfd.close() }
            throw t
        }
    }

    fun getThumbnailsDir(): File {
        return File(appContext.cacheDir, "thumbnails").apply { mkdirs() }
    }

    fun getTempDecryptedDir(): File {
        return File(appContext.cacheDir, "decrypted_tmp").apply { mkdirs() }
    }

    fun getExportedImagesDir(): File {
        return File(appContext.cacheDir, "exported_images").apply { mkdirs() }
    }

    suspend fun clearDiskCache() {
        clearMemoryCache()
        closeActiveRenderer()
        withContext(Dispatchers.IO) {
            getThumbnailsDir().listFiles()?.forEach { it.delete() }
            getTempDecryptedDir().listFiles()?.forEach { it.delete() }
            getExportedImagesDir().listFiles()?.forEach { it.delete() }
        }
    }

    fun computeCacheSizeBytes(): Long {
        val thumbBytes = getThumbnailsDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val tmpBytes = getTempDecryptedDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val exportBytes = getExportedImagesDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return thumbBytes + tmpBytes + exportBytes
    }

    /**
     * Ultra-fast native probe for document registration & import validation.
     * Uses the pooled reader renderer so immediately opening the imported file reuses the open session!
     */
    suspend fun probePdfFast(file: File): Result<PdfFastProbeResult> = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.canRead()) {
            return@withContext Result.failure(IllegalStateException("File not found"))
        }
        try {
            val count = readerMutex.withLock {
                val renderer = getOrOpenRendererLocked(file)
                renderer.pageCount
            }
            if (count <= 0) {
                Result.failure(IllegalArgumentException("PDF has no pages"))
            } else {
                Result.success(PdfFastProbeResult(pageCount = count, isPasswordProtected = false))
            }
        } catch (sec: SecurityException) {
            Result.success(PdfFastProbeResult(pageCount = 0, isPasswordProtected = true))
        } catch (e: Exception) {
            when (val inspected = inspectPdf(file)) {
                is PdfInspectionResult.Success -> Result.success(
                    PdfFastProbeResult(
                        pageCount = inspected.pageCount,
                        isPasswordProtected = inspected.metadata.isEncrypted
                    )
                )
                is PdfInspectionResult.PasswordRequired -> Result.success(
                    PdfFastProbeResult(pageCount = 0, isPasswordProtected = true)
                )
                is PdfInspectionResult.Error -> Result.failure(IllegalArgumentException(inspected.message))
                else -> Result.failure(IllegalArgumentException("Invalid or corrupted PDF"))
            }
        }
    }

    suspend fun inspectPdf(file: File, password: String? = null): PdfInspectionResult =
        withContext(Dispatchers.IO) {
            if (!file.exists() || !file.canRead()) {
                return@withContext PdfInspectionResult.FileNotFound
            }
            ensurePdfBoxInitialized()
            try {
                val doc = if (password != null) {
                    PDDocument.load(file, password, pdfBoxMemorySetting())
                } else {
                    PDDocument.load(file, pdfBoxMemorySetting())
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
            ensurePdfBoxInitialized()
            val tempFile = File(getTempDecryptedDir(), "tmp_${System.nanoTime()}.pdf")
            runCatching {
                PDDocument.load(sourceFile, password, pdfBoxMemorySetting()).use { pd ->
                    pd.isAllSecurityToBeRemoved = true
                    pd.save(tempFile)
                }
                tempFile
            }.onFailure {
                tempFile.delete()
            }
        }

    /** Fast, lightweight page-count probe using Android's pooled native PDF renderer. */
    suspend fun getPageCountFast(file: File): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists() || !file.canRead()) throw IllegalStateException("File not found")
            readerMutex.withLock {
                getOrOpenRendererLocked(file).pageCount
            }
        }
    }

    /** Lock-free cached aspect ratio lookup (width / height), returning null if page hasn't been opened yet. */
    fun getCachedPageAspectRatio(file: File, pageIndex: Int): Float? {
        val key = "${file.absolutePath}_${file.lastModified()}_$pageIndex"
        return pageAspectCache[key]
    }

    /** Returns width/height aspect ratio for a page (cached), so placeholders match real page proportions. */
    suspend fun getPageAspectRatio(file: File, pageIndex: Int): Float = withContext(Dispatchers.IO) {
        val key = "${file.absolutePath}_${file.lastModified()}_$pageIndex"
        pageAspectCache[key]?.let { return@withContext it }
        runCatching {
            readerMutex.withLock {
                pageAspectCache[key]?.let { return@withLock it }
                val renderer = getOrOpenRendererLocked(file)
                if (pageIndex !in 0 until renderer.pageCount) return@withLock 0.707f
                renderer.openPage(pageIndex).use { page ->
                    val ratio = (page.width.toFloat() / page.height.toFloat().coerceAtLeast(1f))
                        .coerceIn(0.35f, 2.5f)
                    pageAspectCache[key] = ratio
                    ratio
                }
            }
        }.getOrDefault(0.707f)
    }

    fun getCachedPageBitmap(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int,
        extraRotationDegrees: Int = 0
    ): Bitmap? {
        val normalizedRotation = ((extraRotationDegrees % 360) + 360) % 360
        val safeWidth = targetWidthPx.coerceIn(240, 2200)
        val cacheKey = "${file.absolutePath}_${file.lastModified()}_${pageIndex}_${safeWidth}_$normalizedRotation"
        return pageCache.get(cacheKey)?.takeIf { !it.isRecycled }
    }

    /**
     * Returns the exact cached bitmap if present, or falls back to any already-cached preview bitmap
     * for the same page & rotation so Frame 0 displays instantly without a spinner.
     */
    fun getBestCachedPageBitmap(
        file: File,
        pageIndex: Int,
        preferredWidthPx: Int,
        extraRotationDegrees: Int = 0
    ): Bitmap? {
        getCachedPageBitmap(file, pageIndex, preferredWidthPx, extraRotationDegrees)?.let { return it }
        val normalizedRotation = ((extraRotationDegrees % 360) + 360) % 360
        val prefix = "${file.absolutePath}_${file.lastModified()}_${pageIndex}_"
        val suffix = "_$normalizedRotation"
        var best: Bitmap? = null
        pageCache.snapshot().forEach { (k, bmp) ->
            if (k.startsWith(prefix) && k.endsWith(suffix) && !bmp.isRecycled) {
                val currentBest = best
                if (currentBest == null || bmp.width > currentBest.width) {
                    best = bmp
                }
            }
        }
        return best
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

        currentCoroutineContext().ensureActive()
        readerMutex.withLock {
            currentCoroutineContext().ensureActive()
            pageCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) {
                    return@withLock Result.success(cached)
                }
            }
            runCatching {
                val renderer = getOrOpenRendererLocked(file)
                if (pageIndex < 0 || pageIndex >= renderer.pageCount) {
                    throw IndexOutOfBoundsException("Page $pageIndex out of bounds")
                }
                renderer.openPage(pageIndex).use { page ->
                    val ratioKey = "${file.absolutePath}_${file.lastModified()}_$pageIndex"
                    val widthOverHeight = (page.width.toFloat() / page.height.toFloat().coerceAtLeast(1f))
                        .coerceIn(0.35f, 2.5f)
                    pageAspectCache[ratioKey] = widthOverHeight

                    val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                    val width = safeWidth
                    val height = (width * aspect).toInt().coerceIn(200, 3200)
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

    /**
     * Generates a lightweight JPEG thumbnail on an isolated [thumbnailMutex] so background thumbnail
     * generation NEVER contends with interactive PDF reading or evicts the reader's pooled PdfRenderer.
     */
    suspend fun generateThumbnail(file: File, documentKey: String): String? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        val keyDigest = sha256Short(documentKey)
        val thumbFile = File(getThumbnailsDir(), "thumb_${keyDigest}_${file.lastModified()}.jpg")
        if (thumbFile.exists() && thumbFile.length() > 0L) {
            return@withContext thumbFile.absolutePath
        }

        // Fast path: reuse an already-rendered page 0 bitmap from memory cache if available!
        getBestCachedPageBitmap(file, pageIndex = 0, preferredWidthPx = 300, extraRotationDegrees = 0)?.let { cached ->
            val saved = runCatching {
                val scaled = downscaleBitmapIfNeeded(cached, 320)
                try {
                    FileOutputStream(thumbFile).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
                    }
                    thumbFile.absolutePath
                } finally {
                    if (scaled !== cached) scaled.recycle()
                }
            }.getOrNull()
            if (saved != null) return@withContext saved
        }

        thumbnailMutex.withLock {
            if (thumbFile.exists() && thumbFile.length() > 0L) {
                return@withLock thumbFile.absolutePath
            }
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount <= 0) return@use null
                        renderer.openPage(0).use { page ->
                            val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                            val width = 280
                            val height = (width * aspect).toInt().coerceIn(160, 520)
                            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                Canvas(bmp).drawColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                FileOutputStream(thumbFile).use { out ->
                                    bmp.compress(Bitmap.CompressFormat.JPEG, 78, out)
                                }
                                thumbFile.absolutePath
                            } finally {
                                bmp.recycle()
                            }
                        }
                    }
                }
            }.getOrNull()
        }
    }

    suspend fun extractPageText(file: File, pageIndex: Int, password: String? = null): Result<String> =
        withContext(Dispatchers.IO) {
            ensurePdfBoxInitialized()
            runCatching {
                val doc = loadPdDocument(file, password)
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
            ensurePdfBoxInitialized()
            runCatching {
                val doc = loadPdDocument(file, password)
                doc.use { pd ->
                    PDFTextStripper().getText(pd).trim()
                }
            }
        }

    /**
     * Extracts text for every page in one pass so the reader can cache it for instant repeat searches.
     */
    suspend fun extractAllPagesText(file: File, password: String? = null): Result<List<String>> =
        withContext(Dispatchers.IO) {
            ensurePdfBoxInitialized()
            runCatching {
                val doc = loadPdDocument(file, password)
                doc.use { pd ->
                    val pages = ArrayList<String>(pd.numberOfPages)
                    val stripper = PDFTextStripper()
                    for (pageNum in 1..pd.numberOfPages) {
                        currentCoroutineContext().ensureActive()
                        stripper.startPage = pageNum
                        stripper.endPage = pageNum
                        pages.add(stripper.getText(pd))
                    }
                    pages
                }
            }
        }

    suspend fun searchInPdf(file: File, query: String, password: String? = null): Result<List<Int>> =
        withContext(Dispatchers.IO) {
            val cleanQuery = query.trim()
            if (cleanQuery.isEmpty()) return@withContext Result.success(emptyList())
            ensurePdfBoxInitialized()
            runCatching {
                val doc = loadPdDocument(file, password)
                doc.use { pd ->
                    val matchingPages = mutableListOf<Int>()
                    val stripper = PDFTextStripper()
                    for (pageNum in 1..pd.numberOfPages) {
                        currentCoroutineContext().ensureActive()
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

    /**
     * Creates a multi-page text or blank PDF.
     * - For pure Latin/WinAnsi text: builds a tiny (~1.5 KB) vector PDF via PDFBox Type1 fonts.
     * - For Arabic or any Unicode text: uses Android's native [PdfDocument] + HarfBuzz [StaticLayout]
     *   so Arabic RTL shaping, ligatures, diacritics, and mixed BiDi render with 100% fidelity.
     */
    suspend fun createTextOrBlankPdf(
        outputFile: File,
        title: String,
        bodyText: String,
        pageSize: PageSizePreset,
        landscape: Boolean
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val needsUnicode = !isWinAnsiOnly(title) || !isWinAnsiOnly(bodyText)
            if (needsUnicode) {
                val createdNative = runCatching {
                    createUnicodePdfWithAndroidPdfDocument(outputFile, title, bodyText, pageSize, landscape)
                    hasValidPdfHeader(outputFile)
                }.getOrDefault(false)

                if (createdNative) {
                    return@runCatching outputFile
                }
                // Fallback for JVM/Robolectric test environments where Android PdfDocument is stubbed
                outputFile.delete()
            }

            createLatinPdfWithPdfBox(outputFile, title, bodyText, pageSize, landscape)
            outputFile
        }.onFailure {
            outputFile.delete()
        }
    }

    private fun createUnicodePdfWithAndroidPdfDocument(
        outputFile: File,
        title: String,
        bodyText: String,
        pageSize: PageSizePreset,
        landscape: Boolean
    ) {
        val pageWidth = (if (landscape) pageSize.heightPts else pageSize.widthPts).toInt()
        val pageHeight = (if (landscape) pageSize.widthPts else pageSize.heightPts).toInt()
        val margin = 48
        val contentWidth = (pageWidth - margin * 2).coerceAtLeast(100)

        val hasRtl = containsRtl(title) || containsRtl(bodyText)
        val directionHeuristic = if (hasRtl) {
            TextDirectionHeuristics.FIRSTSTRONG_RTL
        } else {
            TextDirectionHeuristics.FIRSTSTRONG_LTR
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 23, 28)
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(36, 38, 46)
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 40, 40)
            style = Paint.Style.FILL
        }

        val titleLayout = if (title.isNotBlank()) {
            StaticLayout.Builder.obtain(title.trim(), 0, title.trim().length, titlePaint, contentWidth - 16)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(directionHeuristic)
                .setLineSpacing(2f, 1.15f)
                .build()
        } else null

        val bodyLayout = if (bodyText.isNotBlank()) {
            StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(directionHeuristic)
                .setLineSpacing(3f, 1.25f)
                .build()
        } else null

        val pdfDocument = PdfDocument()
        try {
            var pageNumber = 1
            var lineIdx = 0
            val totalBodyLines = bodyLayout?.lineCount ?: 0

            do {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                var cursorY = margin.toFloat()

                if (pageNumber == 1 && titleLayout != null) {
                    val barX = if (hasRtl) (pageWidth - margin - 4).toFloat() else margin.toFloat()
                    canvas.drawRect(barX, cursorY, barX + 4f, cursorY + titleLayout.height.toFloat(), accentPaint)

                    canvas.save()
                    val titleX = if (hasRtl) margin.toFloat() else (margin + 14).toFloat()
                    canvas.translate(titleX, cursorY)
                    titleLayout.draw(canvas)
                    canvas.restore()
                    cursorY += titleLayout.height + 20f
                }

                if (bodyLayout != null && lineIdx < totalBodyLines) {
                    val availableHeight = (pageHeight - margin - cursorY).coerceAtLeast(24f)
                    val startLineTop = bodyLayout.getLineTop(lineIdx)
                    var endLine = lineIdx
                    while (endLine < totalBodyLines) {
                        val lineBottom = bodyLayout.getLineBottom(endLine) - startLineTop
                        if (lineBottom > availableHeight && endLine > lineIdx) break
                        endLine++
                    }
                    val sliceHeight = (bodyLayout.getLineBottom(endLine - 1) - startLineTop).toFloat()
                    canvas.save()
                    canvas.clipRect(
                        margin.toFloat(),
                        cursorY,
                        (margin + contentWidth).toFloat(),
                        cursorY + sliceHeight + 2f
                    )
                    canvas.translate(margin.toFloat(), cursorY - startLineTop.toFloat())
                    bodyLayout.draw(canvas)
                    canvas.restore()
                    lineIdx = endLine
                }

                pdfDocument.finishPage(page)
                pageNumber++
            } while (lineIdx < totalBodyLines)

            FileOutputStream(outputFile).use { out ->
                pdfDocument.writeTo(out)
            }
        } finally {
            pdfDocument.close()
        }
    }

    private fun createLatinPdfWithPdfBox(
        outputFile: File,
        title: String,
        bodyText: String,
        pageSize: PageSizePreset,
        landscape: Boolean
    ) {
        ensurePdfBoxInitialized()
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

            val safeTitle = sanitizeWinAnsi(title)
            val safeLines = wrapText(sanitizeWinAnsi(bodyText), font, fontSize, maxWidth)

            var currentPage = PDPage(rect)
            document.addPage(currentPage)
            var contentStream = PDPageContentStream(document, currentPage)
            var y = rect.height - margin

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
        ensurePdfBoxInitialized()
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
                    currentCoroutineContext().ensureActive()
                    val rawBitmap = decodeDownsampledBitmapWithExif(uri, 1800) ?: continue
                    val bitmap = flattenTransparencyToWhite(rawBitmap)
                    if (bitmap !== rawBitmap) rawBitmap.recycle()
                    try {
                        val page = PDPage(rect)
                        document.addPage(page)
                        val pdImage = runCatching {
                            JPEGFactory.createFromImage(document, bitmap, 0.86f)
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
        }.onFailure {
            outputFile.delete()
        }
    }

    suspend fun mergePdfs(sourceFiles: List<File>, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            if (sourceFiles.size < 2) {
                return@withContext Result.failure(IllegalArgumentException("Select at least 2 PDF files"))
            }
            ensurePdfBoxInitialized()
            runCatching {
                val merger = PDFMergerUtility()
                merger.destinationFileName = outputFile.absolutePath
                sourceFiles.forEach { file ->
                    currentCoroutineContext().ensureActive()
                    merger.addSource(file)
                }
                merger.mergeDocuments(pdfBoxMemorySetting())
                outputFile
            }.onFailure {
                outputFile.delete()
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
        ensurePdfBoxInitialized()
        runCatching {
            PDDocument.load(sourceFile, pdfBoxMemorySetting()).use { src ->
                PDDocument().use { dst ->
                    dst.documentInformation.creator = "KRAS PDF"
                    for (idx in pageIndicesZeroBased) {
                        currentCoroutineContext().ensureActive()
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
        }.onFailure {
            outputFile.delete()
        }
    }

    suspend fun reorderPages(
        sourceFile: File,
        newOrderZeroBased: List<Int>,
        outputFile: File
    ): Result<File> = extractPages(sourceFile, newOrderZeroBased, outputFile)

    suspend fun rotatePdf(
        sourceFile: File,
        angleDegrees: Int,
        targetPageZeroBased: Int?, // null = all pages
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        runCatching {
            PDDocument.load(sourceFile, pdfBoxMemorySetting()).use { doc ->
                if (targetPageZeroBased == null) {
                    for (i in 0 until doc.numberOfPages) {
                        currentCoroutineContext().ensureActive()
                        val page = doc.getPage(i)
                        page.rotation = ((page.rotation + angleDegrees) % 360 + 360) % 360
                    }
                } else if (targetPageZeroBased in 0 until doc.numberOfPages) {
                    val page = doc.getPage(targetPageZeroBased)
                    page.rotation = ((page.rotation + angleDegrees) % 360 + 360) % 360
                }
                doc.save(outputFile)
            }
            outputFile
        }.onFailure {
            outputFile.delete()
        }
    }

    suspend fun deletePages(
        sourceFile: File,
        pagesToDeleteZeroBased: Set<Int>,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        runCatching {
            PDDocument.load(sourceFile, pdfBoxMemorySetting()).use { doc ->
                val validDeletions = pagesToDeleteZeroBased.filter { it in 0 until doc.numberOfPages }.toSet()
                if (validDeletions.isEmpty()) {
                    throw IllegalArgumentException("No valid pages selected for deletion")
                }
                if (validDeletions.size >= doc.numberOfPages) {
                    throw IllegalArgumentException("Cannot delete all pages from a PDF")
                }
                validDeletions
                    .sortedDescending()
                    .forEach { idx ->
                        currentCoroutineContext().ensureActive()
                        doc.removePage(idx)
                    }
                doc.save(outputFile)
            }
            outputFile
        }.onFailure {
            outputFile.delete()
        }
    }

    /**
     * Compresses embedded raster images inside a PDF according to the selected [CompressionLevel].
     * Only replaces an image when the re-encoded JPEG stream is strictly smaller than the original.
     */
    suspend fun compressPdf(
        sourceFile: File,
        outputFile: File,
        level: CompressionLevel
    ): Result<Pair<Long, Long>> = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        runCatching {
            val originalSize = sourceFile.length()
            PDDocument.load(sourceFile, pdfBoxMemorySetting()).use { doc ->
                val visitedForms = hashSetOf<Any>()
                for (i in 0 until doc.numberOfPages) {
                    currentCoroutineContext().ensureActive()
                    val resources = doc.getPage(i).resources ?: continue
                    compressResourcesImages(doc, resources, level, visitedForms)
                }
                doc.save(outputFile)
            }
            // If PDF had no compressible raster images and re-serialization grew the file, keep original bytes
            if (outputFile.length() > originalSize) {
                sourceFile.copyTo(outputFile, overwrite = true)
            }
            originalSize to outputFile.length()
        }.onFailure {
            outputFile.delete()
        }
    }

    private suspend fun compressResourcesImages(
        doc: PDDocument,
        resources: PDResources,
        level: CompressionLevel,
        visitedForms: MutableSet<Any>
    ) {
        val xObjectNames = resources.xObjectNames?.toList().orEmpty()
        for (name: COSName in xObjectNames) {
            currentCoroutineContext().ensureActive()
            val xObject = runCatching { resources.getXObject(name) }.getOrNull() ?: continue
            when (xObject) {
                is PDFormXObject -> {
                    if (visitedForms.add(xObject.cosObject)) {
                        xObject.resources?.let { nested ->
                            compressResourcesImages(doc, nested, level, visitedForms)
                        }
                    }
                }
                is PDImageXObject -> {
                    // Skip tiny icons, stencil masks, or alpha-masked images to preserve fidelity
                    if (xObject.isStencil || xObject.softMask != null) continue
                    if (xObject.width < 80 || xObject.height < 80) continue
                    val oldStreamLen = xObject.cosObject.length
                    val rawBmp = runCatching { xObject.image }.getOrNull() ?: continue
                    try {
                        val scaledBmp = downscaleBitmapIfNeeded(rawBmp, level.maxImageDimension)
                        val opaqueBmp = flattenTransparencyToWhite(scaledBmp)
                        if (scaledBmp !== rawBmp && opaqueBmp !== scaledBmp) scaledBmp.recycle()
                        try {
                            val compressedImg = JPEGFactory.createFromImage(doc, opaqueBmp, level.jpegQuality)
                            val newStreamLen = compressedImg.cosObject.length
                            if (newStreamLen in 1 until oldStreamLen) {
                                resources.put(name, compressedImg)
                            }
                        } finally {
                            if (opaqueBmp !== rawBmp) opaqueBmp.recycle()
                        }
                    } finally {
                        if (!rawBmp.isRecycled) rawBmp.recycle()
                    }
                }
            }
        }
    }

    /**
     * Encrypts a PDF with standard 128-bit password protection.
     */
    suspend fun protectPdf(
        sourceFile: File,
        outputFile: File,
        userPassword: String,
        ownerPassword: String = userPassword
    ): Result<File> = withContext(Dispatchers.IO) {
        if (userPassword.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Password cannot be empty"))
        }
        ensurePdfBoxInitialized()
        runCatching {
            PDDocument.load(sourceFile, pdfBoxMemorySetting()).use { doc ->
                val permissions = AccessPermission()
                val policy = StandardProtectionPolicy(ownerPassword, userPassword, permissions).apply {
                    encryptionKeyLength = 128
                }
                doc.protect(policy)
                doc.save(outputFile)
            }
            outputFile
        }.onFailure {
            outputFile.delete()
        }
    }

    /**
     * Permanently removes password protection from an encrypted PDF into a new unlocked file.
     */
    suspend fun unlockPdf(
        sourceFile: File,
        password: String,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        ensurePdfBoxInitialized()
        runCatching {
            PDDocument.load(sourceFile, password, pdfBoxMemorySetting()).use { doc ->
                doc.isAllSecurityToBeRemoved = true
                doc.save(outputFile)
            }
            outputFile
        }.onFailure {
            outputFile.delete()
        }
    }

    /**
     * Stamps a diagonal watermark (supporting both Arabic/Unicode and Latin text) and/or bottom page numbers.
     */
    suspend fun addWatermarkAndPageNumbers(
        sourceFile: File,
        outputFile: File,
        watermarkText: String,
        opacity: Float = 0.22f,
        addPageNumbers: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        val cleanMark = watermarkText.trim()
        if (cleanMark.isEmpty() && !addPageNumbers) {
            return@withContext Result.failure(IllegalArgumentException("Provide watermark text or enable page numbers"))
        }
        ensurePdfBoxInitialized()
        runCatching {
            val safeOpacity = opacity.coerceIn(0.08f, 0.7f)
            PDDocument.load(sourceFile, pdfBoxMemorySetting()).use { doc ->
                val total = doc.numberOfPages
                val useBitmapWatermark = cleanMark.isNotEmpty() && !isWinAnsiOnly(cleanMark)
                val unicodeWatermarkBitmap = if (useBitmapWatermark) {
                    renderUnicodeWatermarkBitmap(cleanMark)
                } else null

                val unicodeWatermarkImage = unicodeWatermarkBitmap?.let { bmp ->
                    try {
                        LosslessFactory.createFromImage(doc, bmp)
                    } finally {
                        bmp.recycle()
                    }
                }

                for (i in 0 until total) {
                    currentCoroutineContext().ensureActive()
                    val page = doc.getPage(i)
                    val box = page.cropBox ?: page.mediaBox
                    val pw = box.width
                    val ph = box.height

                    PDPageContentStream(
                        doc,
                        page,
                        PDPageContentStream.AppendMode.APPEND,
                        true,
                        true
                    ).use { cs ->
                        if (cleanMark.isNotEmpty()) {
                            cs.saveGraphicsState()
                            val gs = PDExtendedGraphicsState().apply {
                                nonStrokingAlphaConstant = safeOpacity
                            }
                            cs.setGraphicsStateParameters(gs)

                            if (unicodeWatermarkImage != null) {
                                val targetW = pw * 0.72f
                                val scale = targetW / unicodeWatermarkImage.width.toFloat().coerceAtLeast(1f)
                                val drawW = unicodeWatermarkImage.width * scale
                                val drawH = unicodeWatermarkImage.height * scale
                                cs.transform(
                                    com.tom_roush.pdfbox.util.Matrix.getTranslateInstance(pw / 2f, ph / 2f)
                                )
                                cs.transform(
                                    com.tom_roush.pdfbox.util.Matrix.getRotateInstance(Math.toRadians(35.0), 0f, 0f)
                                )
                                cs.drawImage(unicodeWatermarkImage, -drawW / 2f, -drawH / 2f, drawW, drawH)
                            } else {
                                val font = PDType1Font.HELVETICA_BOLD
                                val safeText = sanitizeWinAnsi(cleanMark).take(48)
                                val baseWidth = runCatching { font.getStringWidth(safeText) / 1000f }.getOrDefault(10f)
                                val fontSize = ((pw * 0.65f) / baseWidth.coerceAtLeast(1f)).coerceIn(22f, 56f)
                                val textW = baseWidth * fontSize
                                val angleRad = Math.toRadians(38.0)
                                val cosA = kotlin.math.cos(angleRad).toFloat()
                                val sinA = kotlin.math.sin(angleRad).toFloat()
                                cs.beginText()
                                cs.setFont(font, fontSize)
                                cs.setNonStrokingColor(0.55f, 0.12f, 0.12f)
                                val matrix = com.tom_roush.pdfbox.util.Matrix.getRotateInstance(
                                    angleRad,
                                    pw / 2f - (textW * cosA / 2f),
                                    ph / 2f - (textW * sinA / 2f)
                                )
                                cs.setTextMatrix(matrix)
                                cs.showText(safeText)
                                cs.endText()
                            }
                            cs.restoreGraphicsState()
                        }

                        if (addPageNumbers) {
                            val label = "${i + 1} / $total"
                            val numFont = PDType1Font.HELVETICA
                            val numSize = 10f
                            val labelWidth = runCatching { numFont.getStringWidth(label) / 1000f * numSize }.getOrDefault(24f)
                            cs.saveGraphicsState()
                            cs.beginText()
                            cs.setFont(numFont, numSize)
                            cs.setNonStrokingColor(0.35f, 0.38f, 0.42f)
                            cs.newLineAtOffset((pw - labelWidth) / 2f, 20f)
                            cs.showText(label)
                            cs.endText()
                            cs.restoreGraphicsState()
                        }
                    }
                }
                doc.save(outputFile)
            }
            outputFile
        }.onFailure {
            outputFile.delete()
        }
    }

    /**
     * Renders selected pages from a PDF into crisp JPEG files inside the cache export directory.
     */
    suspend fun exportPagesToImages(
        sourceFile: File,
        pageIndicesZeroBased: List<Int>,
        baseName: String,
        widthPx: Int = 1600
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        if (pageIndicesZeroBased.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No pages selected"))
        }
        runCatching {
            val exportDir = getExportedImagesDir()
            // Clean up older exported batch files so cache doesn't grow unbounded
            exportDir.listFiles()?.forEach { it.delete() }
            val safeBase = baseName.removeSuffix(".pdf").removeSuffix(".PDF")
                .replace(Regex("[^a-zA-Z0-9_\\-\u0600-\u06FF]"), "_")
                .ifBlank { "page" }
            val results = mutableListOf<File>()
            for (idx in pageIndicesZeroBased) {
                currentCoroutineContext().ensureActive()
                val bmp = renderPage(sourceFile, idx, widthPx).getOrThrow()
                val outFile = File(exportDir, "${safeBase}_p${idx + 1}.jpg")
                FileOutputStream(outFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                results.add(outFile)
            }
            results
        }
    }

    /**
     * Permanently burns interactive reader annotations (Highlight, Freehand Draw, Text Stamp,
     * Sticky Comment, and Handwritten Vector Signature) into the target PDF file.
     */
    suspend fun applyAnnotationsToPdf(
        sourceFile: File,
        outputFile: File,
        annotations: List<PageAnnotation>,
        password: String? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        if (annotations.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No annotations to save"))
        }
        ensurePdfBoxInitialized()
        runCatching {
            val byPage = annotations.groupBy { it.pageIndex }
            loadPdDocument(sourceFile, password).use { doc ->
                for ((pageIdx, pageAnnotations) in byPage) {
                    currentCoroutineContext().ensureActive()
                    if (pageIdx !in 0 until doc.numberOfPages) continue
                    val page = doc.getPage(pageIdx)
                    val box = page.cropBox ?: page.mediaBox
                    val pw = box.width
                    val ph = box.height

                    PDPageContentStream(
                        doc,
                        page,
                        PDPageContentStream.AppendMode.APPEND,
                        true,
                        true
                    ).use { cs ->
                        for (annot in pageAnnotations) {
                            val r = Color.red(annot.colorArgb) / 255f
                            val g = Color.green(annot.colorArgb) / 255f
                            val b = Color.blue(annot.colorArgb) / 255f

                            when (annot) {
                                is PageAnnotation.Stroke -> {
                                    if (annot.points.size < 2) continue
                                    cs.saveGraphicsState()
                                    if (annot.isHighlighter) {
                                        val gs = PDExtendedGraphicsState().apply {
                                            strokingAlphaConstant = 0.38f
                                            nonStrokingAlphaConstant = 0.38f
                                        }
                                        cs.setGraphicsStateParameters(gs)
                                    }
                                    cs.setStrokingColor(r, g, b)
                                    cs.setLineWidth((annot.widthRatio * pw).coerceIn(1.2f, 36f))
                                    cs.setLineCapStyle(1)
                                    cs.setLineJoinStyle(1)
                                    val first = annot.points.first()
                                    cs.moveTo(box.lowerLeftX + first.x * pw, box.lowerLeftY + (1f - first.y) * ph)
                                    for (i in 1 until annot.points.size) {
                                        val pt = annot.points[i]
                                        cs.lineTo(box.lowerLeftX + pt.x * pw, box.lowerLeftY + (1f - pt.y) * ph)
                                    }
                                    cs.stroke()
                                    cs.restoreGraphicsState()
                                }

                                is PageAnnotation.TextStamp -> {
                                    val clean = annot.text.trim()
                                    if (clean.isEmpty()) continue
                                    val px = box.lowerLeftX + annot.x * pw
                                    val py = box.lowerLeftY + (1f - annot.y) * ph
                                    cs.saveGraphicsState()
                                    if (isWinAnsiOnly(clean)) {
                                        val font = PDType1Font.HELVETICA_BOLD
                                        val size = annot.fontSizePts.coerceIn(9f, 36f)
                                        cs.beginText()
                                        cs.setFont(font, size)
                                        cs.setNonStrokingColor(r, g, b)
                                        cs.newLineAtOffset(px, py)
                                        for ((lineIdx, line) in sanitizeWinAnsi(clean).split("\n").withIndex()) {
                                            if (lineIdx > 0) cs.newLineAtOffset(0f, -(size * 1.25f))
                                            cs.showText(line)
                                        }
                                        cs.endText()
                                    } else {
                                        val bmp = renderUnicodeTextStampBitmap(clean, annot.colorArgb)
                                        if (bmp != null) {
                                            try {
                                                val img = LosslessFactory.createFromImage(doc, bmp)
                                                val targetH = (annot.fontSizePts * 1.45f).coerceIn(14f, 64f)
                                                val ratio = img.width.toFloat() / img.height.toFloat().coerceAtLeast(1f)
                                                val targetW = (targetH * ratio).coerceAtMost(pw * 0.85f)
                                                cs.drawImage(img, px.coerceAtMost(box.upperRightX - targetW), py - targetH * 0.3f, targetW, targetH)
                                            } finally {
                                                bmp.recycle()
                                            }
                                        }
                                    }
                                    cs.restoreGraphicsState()
                                }

                                is PageAnnotation.StickyComment -> {
                                    val px = box.lowerLeftX + annot.x * pw
                                    val py = box.lowerLeftY + (1f - annot.y) * ph
                                    // Embed standard PDF sticky note annotation (readable in Acrobat/Chrome/Preview)
                                    val pdNote = PDAnnotationText().apply {
                                        contents = annot.text
                                        titlePopup = "KRAS PDF"
                                        rectangle = PDRectangle(px - 10f, py - 10f, 20f, 20f)
                                    }
                                    page.annotations.add(pdNote)

                                    // Also draw a subtle compact comment pin indicator so Android PdfRenderer displays it
                                    cs.saveGraphicsState()
                                    cs.setNonStrokingColor(r, g, b)
                                    cs.addRect(px - 8f, py - 8f, 16f, 16f)
                                    cs.fill()
                                    cs.setStrokingColor(1f, 1f, 1f)
                                    cs.setLineWidth(1.2f)
                                    cs.moveTo(px - 4.5f, py + 2.5f)
                                    cs.lineTo(px + 4.5f, py + 2.5f)
                                    cs.moveTo(px - 4.5f, py - 1.5f)
                                    cs.lineTo(px + 2.5f, py - 1.5f)
                                    cs.stroke()
                                    cs.restoreGraphicsState()
                                }

                                is PageAnnotation.SignatureStamp -> {
                                    val sigW = (annot.widthRatio * pw).coerceIn(60f, pw * 0.7f)
                                    val sigH = sigW * 0.42f
                                    val originX = (box.lowerLeftX + annot.x * pw - sigW / 2f)
                                        .coerceIn(box.lowerLeftX + 6f, (box.upperRightX - sigW - 6f).coerceAtLeast(box.lowerLeftX))
                                    val originY = (box.lowerLeftY + (1f - annot.y) * ph - sigH / 2f)
                                        .coerceIn(box.lowerLeftY + 6f, (box.upperRightY - sigH - 6f).coerceAtLeast(box.lowerLeftY))

                                    cs.saveGraphicsState()
                                    cs.setStrokingColor(r, g, b)
                                    cs.setLineWidth((sigW * 0.018f).coerceIn(1.4f, 4.0f))
                                    cs.setLineCapStyle(1)
                                    cs.setLineJoinStyle(1)
                                    for (stroke in annot.strokes) {
                                        if (stroke.size < 2) continue
                                        val p0 = stroke.first()
                                        cs.moveTo(originX + p0.x * sigW, originY + (1f - p0.y) * sigH)
                                        for (i in 1 until stroke.size) {
                                            val p = stroke[i]
                                            cs.lineTo(originX + p.x * sigW, originY + (1f - p.y) * sigH)
                                        }
                                        cs.stroke()
                                    }
                                    cs.restoreGraphicsState()
                                }
                            }
                        }
                    }
                }
                doc.save(outputFile)
            }
            outputFile
        }.onFailure {
            outputFile.delete()
        }
    }

    private fun renderUnicodeTextStampBitmap(text: String, colorArgb: Int): Bitmap? {
        return runCatching {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorArgb
                textSize = 54f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val dir = if (containsRtl(text)) {
                TextDirectionHeuristics.FIRSTSTRONG_RTL
            } else {
                TextDirectionHeuristics.FIRSTSTRONG_LTR
            }
            val maxW = 1200
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(dir)
                .build()
            val textWidth = (0 until layout.lineCount)
                .maxOfOrNull { layout.getLineWidth(it).toInt() }
                ?.coerceIn(40, maxW) ?: 200
            val bmpW = (textWidth + 20).coerceAtMost(maxW)
            val bmpH = (layout.height + 16).coerceIn(48, 800)
            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.translate(10f, 8f)
            layout.draw(canvas)
            bmp
        }.getOrNull()
    }

    private fun renderUnicodeWatermarkBitmap(text: String): Bitmap? {
        return runCatching {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(160, 28, 28)
                textSize = 96f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val dir = if (containsRtl(text)) {
                TextDirectionHeuristics.FIRSTSTRONG_RTL
            } else {
                TextDirectionHeuristics.FIRSTSTRONG_LTR
            }
            val maxW = 1400
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(dir)
                .build()
            val bmpW = layout.width.coerceIn(120, maxW)
            val bmpH = layout.height.coerceIn(60, 600)
            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            layout.draw(canvas)
            bmp
        }.getOrNull()
    }

    private fun loadPdDocument(file: File, password: String?): PDDocument {
        return if (password != null) {
            PDDocument.load(file, password, pdfBoxMemorySetting())
        } else {
            PDDocument.load(file, pdfBoxMemorySetting())
        }
    }

    private fun decodeDownsampledBitmapWithExif(uri: Uri, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null

        val orientation = runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { exifStream ->
                ExifInterface(exifStream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return decoded
        }
        val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (transformed !== decoded) decoded.recycle()
        return transformed
    }

    private fun flattenTransparencyToWhite(source: Bitmap): Bitmap {
        if (!source.hasAlpha()) return source
        val rgb = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.RGB_565)
        val canvas = Canvas(rgb)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(source, 0f, 0f, null)
        return rgb
    }

    private fun downscaleBitmapIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxDimension) return source
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (source.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun isWinAnsiOnly(input: String): Boolean {
        for (ch in input) {
            val ok = ch == '\n' || ch == '\r' || ch == '\t' ||
                ch.code in 32..126 || ch.code in 160..255
            if (!ok) return false
        }
        return true
    }

    private fun containsRtl(input: String): Boolean {
        for (ch in input) {
            val dir = Character.getDirectionality(ch)
            if (dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
                dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
            ) {
                return true
            }
        }
        return false
    }

    private fun hasValidPdfHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 64L) return false
        return runCatching {
            FileInputStream(file).use { input ->
                val header = ByteArray(5)
                val n = input.read(header)
                n == 5 && String(header, Charsets.US_ASCII) == "%PDF-"
            }
        }.getOrDefault(false)
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return buildString(16) {
            for (i in 0 until 8) {
                append(String.format("%02x", digest[i]))
            }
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
