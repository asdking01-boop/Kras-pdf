package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.FileFormatters
import com.example.core.ThumbnailCache
import com.example.data.local.BookmarkDao
import com.example.data.local.BookmarkEntity
import com.example.data.local.DocumentDao
import com.example.data.local.DocumentEntity
import com.example.data.local.FolderDao
import com.example.data.local.FolderEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.CompressionLevel
import com.example.domain.model.PageSizePreset
import com.example.domain.model.PdfBookmark
import com.example.domain.model.PdfCompressionOutcome
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.PdfFolder
import com.example.domain.model.StorageOverview
import com.example.pdf.PdfEngine
import com.example.pdf.PdfFastProbeResult
import com.example.pdf.SamplePdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class DocumentRepository(
    private val context: Context,
    private val documentDao: DocumentDao,
    private val bookmarkDao: BookmarkDao,
    private val folderDao: FolderDao,
    private val preferencesRepository: UserPreferencesRepository,
    val pdfEngine: PdfEngine
) {
    private val documentsDir: File
        get() = File(context.filesDir, "documents").apply { mkdirs() }

    val allDocuments: Flow<List<PdfDocumentItem>> =
        documentDao.observeAllDocuments().map { list -> list.map { it.toDomain() } }

    val favoriteDocuments: Flow<List<PdfDocumentItem>> =
        documentDao.observeFavoriteDocuments().map { list -> list.map { it.toDomain() } }

    val allBookmarks: Flow<List<PdfBookmark>> =
        bookmarkDao.observeAllBookmarks().map { list -> list.map { it.toDomain() } }

    val allFolders: Flow<List<PdfFolder>> =
        folderDao.observeAllFolders().map { list -> list.map { it.toDomain() } }

    fun observeBookmarksForDocument(documentId: Long): Flow<List<PdfBookmark>> =
        bookmarkDao.observeBookmarksForDocument(documentId).map { list -> list.map { it.toDomain() } }

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        folderDao.insert(FolderEntity(name = "General"))
        folderDao.insert(FolderEntity(name = "Guides"))
        folderDao.insert(FolderEntity(name = "Work"))

        val alreadySeeded = preferencesRepository.samplesSeededFlow.first()
        if (!alreadySeeded && documentDao.getCount() == 0) {
            pdfEngine.ensurePdfBoxInitialized()
            val generated = SamplePdfGenerator.generateStarterPdfs(documentsDir)
            generated.forEach { (file, folder) ->
                registerManagedFile(file, folderName = folder, markFavorite = file.name.contains("Welcome"))
            }
            preferencesRepository.markSamplesSeeded()
        }
    }

    suspend fun getDocumentById(id: Long): PdfDocumentItem? = withContext(Dispatchers.IO) {
        documentDao.getById(id)?.toDomain()
    }

    suspend fun importFromUri(uri: Uri, folderName: String = "General"): Result<PdfDocumentItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (rawName, reportedSize) = resolveDisplayNameAndSize(uri)
                val safeName = FileFormatters.sanitizePdfFileName(
                    rawName ?: "Imported_${System.currentTimeMillis()}.pdf",
                    "Imported"
                )

                // Instant 0ms open if this exact PDF (same filename + byte size) is already in the workspace!
                if (reportedSize > 0L) {
                    val existing = documentDao.getByNameAndSize(safeName, reportedSize)
                    if (existing != null && File(existing.localPath).exists()) {
                        return@runCatching existing.toDomain()
                    }
                }

                val targetFile = allocateUniqueFile(safeName)

                context.contentResolver.openInputStream(uri)?.use { input ->
                    java.io.BufferedOutputStream(FileOutputStream(targetFile), 128 * 1024).use { output ->
                        input.copyTo(output, bufferSize = 128 * 1024)
                    }
                } ?: throw IllegalStateException("Unable to read selected file")

                if (targetFile.length() == 0L) {
                    targetFile.delete()
                    throw IllegalStateException("Selected file is empty")
                }

                // Single fast native probe (keeps PdfRenderer warm for immediate Reader opening!)
                val probe = pdfEngine.probePdfFast(targetFile).getOrElse { err ->
                    targetFile.delete()
                    throw err
                }
                registerManagedFile(targetFile, folderName = folderName, precomputedProbe = probe)
            }
        }

    suspend fun createTextOrBlankPdf(
        title: String,
        bodyText: String,
        pageSize: PageSizePreset,
        landscape: Boolean,
        folderName: String = "General"
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val fileName = FileFormatters.sanitizePdfFileName(title, "New_Document")
        val targetFile = allocateUniqueFile(fileName)
        pdfEngine.createTextOrBlankPdf(targetFile, title.ifBlank { "Untitled Document" }, bodyText, pageSize, landscape)
            .mapCatching { file ->
                registerManagedFile(file, folderName = folderName)
            }
    }

    suspend fun createPdfFromImages(
        title: String,
        imageUris: List<Uri>,
        pageSize: PageSizePreset,
        landscape: Boolean,
        folderName: String = "General"
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val fileName = FileFormatters.sanitizePdfFileName(title, "Images_Document")
        val targetFile = allocateUniqueFile(fileName)
        pdfEngine.createPdfFromImages(targetFile, imageUris, pageSize, landscape)
            .mapCatching { file ->
                registerManagedFile(file, folderName = folderName)
            }
    }

    suspend fun mergeDocuments(
        documents: List<PdfDocumentItem>,
        outputTitle: String,
        folderName: String = "General"
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val sourceFiles = documents.map { File(it.localPath) }.filter { it.exists() }
        val fileName = FileFormatters.sanitizePdfFileName(outputTitle, "Merged_Document")
        val targetFile = allocateUniqueFile(fileName)
        pdfEngine.mergePdfs(sourceFiles, targetFile).mapCatching { file ->
            registerManagedFile(file, folderName = folderName)
        }
    }

    suspend fun splitExtractPages(
        source: PdfDocumentItem,
        pageIndicesZeroBased: List<Int>,
        outputTitle: String
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val fileName = FileFormatters.sanitizePdfFileName(outputTitle, "${stripPdfExt(source.displayName)}_extracted")
        val targetFile = allocateUniqueFile(fileName)
        pdfEngine.extractPages(File(source.localPath), pageIndicesZeroBased, targetFile).mapCatching { file ->
            registerManagedFile(file, folderName = source.folderName)
        }
    }

    suspend fun reorderDocumentPages(
        source: PdfDocumentItem,
        newOrderZeroBased: List<Int>,
        outputTitle: String
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val fileName = FileFormatters.sanitizePdfFileName(outputTitle, "${stripPdfExt(source.displayName)}_reordered")
        val targetFile = allocateUniqueFile(fileName)
        pdfEngine.reorderPages(File(source.localPath), newOrderZeroBased, targetFile).mapCatching { file ->
            registerManagedFile(file, folderName = source.folderName)
        }
    }

    suspend fun rotateDocument(
        source: PdfDocumentItem,
        angleDegrees: Int,
        targetPageZeroBased: Int?
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val targetFile = allocateUniqueFile("${stripPdfExt(source.displayName)}_rotated.pdf")
        pdfEngine.rotatePdf(File(source.localPath), angleDegrees, targetPageZeroBased, targetFile)
            .mapCatching { file ->
                registerManagedFile(file, folderName = source.folderName)
            }
    }

    suspend fun deletePagesFromDocument(
        source: PdfDocumentItem,
        pagesToDeleteZeroBased: Set<Int>
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val targetFile = allocateUniqueFile("${stripPdfExt(source.displayName)}_edited.pdf")
        pdfEngine.deletePages(File(source.localPath), pagesToDeleteZeroBased, targetFile)
            .mapCatching { file ->
                registerManagedFile(file, folderName = source.folderName)
            }
    }

    suspend fun compressDocument(
        source: PdfDocumentItem,
        level: CompressionLevel
    ): Result<PdfCompressionOutcome> = withContext(Dispatchers.IO) {
        val targetFile = allocateUniqueFile("${stripPdfExt(source.displayName)}_compressed.pdf")
        pdfEngine.compressPdf(File(source.localPath), targetFile, level).mapCatching { (origSize, newSize) ->
            val savedDoc = registerManagedFile(targetFile, folderName = source.folderName)
            PdfCompressionOutcome(
                document = savedDoc,
                originalBytes = origSize,
                compressedBytes = newSize
            )
        }
    }

    suspend fun protectDocument(
        source: PdfDocumentItem,
        password: String
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val targetFile = allocateUniqueFile("${stripPdfExt(source.displayName)}_protected.pdf")
        pdfEngine.protectPdf(File(source.localPath), targetFile, password).mapCatching { file ->
            registerManagedFile(
                file = file,
                folderName = source.folderName,
                precomputedProbe = PdfFastProbeResult(pageCount = source.pageCount, isPasswordProtected = true)
            )
        }
    }

    suspend fun unlockDocument(
        source: PdfDocumentItem,
        password: String
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val targetFile = allocateUniqueFile("${stripPdfExt(source.displayName)}_unlocked.pdf")
        pdfEngine.unlockPdf(File(source.localPath), password, targetFile).mapCatching { file ->
            registerManagedFile(file, folderName = source.folderName)
        }
    }

    suspend fun watermarkDocument(
        source: PdfDocumentItem,
        watermarkText: String,
        opacity: Float,
        addPageNumbers: Boolean
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val targetFile = allocateUniqueFile("${stripPdfExt(source.displayName)}_stamped.pdf")
        pdfEngine.addWatermarkAndPageNumbers(
            sourceFile = File(source.localPath),
            outputFile = targetFile,
            watermarkText = watermarkText,
            opacity = opacity,
            addPageNumbers = addPageNumbers
        ).mapCatching { file ->
            registerManagedFile(file, folderName = source.folderName)
        }
    }

    suspend fun exportPagesToImages(
        source: PdfDocumentItem,
        pageIndicesZeroBased: List<Int>
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        pdfEngine.exportPagesToImages(
            sourceFile = File(source.localPath),
            pageIndicesZeroBased = pageIndicesZeroBased,
            baseName = source.displayName
        )
    }

    suspend fun saveAnnotatedDocument(
        source: PdfDocumentItem,
        annotations: List<com.example.domain.model.PageAnnotation>,
        password: String? = null,
        saveAsCopy: Boolean = false
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val srcFile = File(source.localPath)
        if (!srcFile.exists()) return@withContext Result.failure(IllegalStateException("Source PDF missing"))
        if (saveAsCopy) {
            val targetFile = allocateUniqueFile("${stripPdfExt(source.displayName)}_annotated.pdf")
            return@withContext pdfEngine.applyAnnotationsToPdf(srcFile, targetFile, annotations, password)
                .mapCatching { file -> registerManagedFile(file, folderName = source.folderName) }
        }
        val tempFile = File(documentsDir, ".tmp_annot_${System.nanoTime()}.pdf")
        pdfEngine.applyAnnotationsToPdf(srcFile, tempFile, annotations, password).mapCatching { written ->
            pdfEngine.evictFileCache(srcFile.absolutePath)
            ThumbnailCache.evict(source.thumbnailPath)
            source.thumbnailPath?.let { File(it).delete() }
            if (!written.renameTo(srcFile)) {
                written.copyTo(srcFile, overwrite = true)
                written.delete()
            }
            val updated = source.copy(
                fileSizeBytes = srcFile.length(),
                lastModified = srcFile.lastModified(),
                thumbnailPath = null
            )
            documentDao.update(
                DocumentEntity(
                    id = updated.id,
                    displayName = updated.displayName,
                    localPath = updated.localPath,
                    folderName = updated.folderName,
                    pageCount = updated.pageCount,
                    fileSizeBytes = updated.fileSizeBytes,
                    lastModified = updated.lastModified,
                    lastOpenedAt = System.currentTimeMillis(),
                    lastReadPage = updated.lastReadPage,
                    isFavorite = updated.isFavorite,
                    isPasswordProtected = updated.isPasswordProtected,
                    thumbnailPath = null
                )
            )
            updated
        }.onFailure {
            tempFile.delete()
        }
    }

    suspend fun renameDocument(document: PdfDocumentItem, newRawName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = FileFormatters.sanitizePdfFileName(newRawName, "Document")
                val oldFile = File(document.localPath)
                val desiredFile = File(documentsDir, safeName)

                // Avoid appending "_1" when user saves the same name unchanged
                val targetFile = if (oldFile.exists() && oldFile.canonicalFile == desiredFile.canonicalFile) {
                    oldFile
                } else {
                    allocateUniqueFile(safeName)
                }

                pdfEngine.evictFileCache(oldFile.absolutePath)

                if (oldFile.exists() && oldFile.canonicalFile != targetFile.canonicalFile) {
                    if (!oldFile.renameTo(targetFile)) {
                        oldFile.copyTo(targetFile, overwrite = true)
                        oldFile.delete()
                    }
                }
                documentDao.updateRename(
                    id = document.id,
                    newName = targetFile.name,
                    newPath = targetFile.absolutePath,
                    modified = System.currentTimeMillis()
                )
                bookmarkDao.updateDocumentName(document.id, targetFile.name)
            }
        }

    suspend fun duplicateDocument(document: PdfDocumentItem): Result<PdfDocumentItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(document.localPath)
                if (!src.exists()) throw IllegalStateException("Source file missing")
                val copyFile = allocateUniqueFile("${stripPdfExt(document.displayName)}_copy.pdf")
                src.copyTo(copyFile, overwrite = true)
                registerManagedFile(copyFile, folderName = document.folderName)
            }
        }

    suspend fun moveDocumentToFolder(documentId: Long, folderName: String) =
        withContext(Dispatchers.IO) {
            folderDao.insert(FolderEntity(name = folderName))
            documentDao.updateFolder(documentId, folderName)
        }

    suspend fun toggleFavorite(documentId: Long, isFavorite: Boolean) =
        withContext(Dispatchers.IO) {
            documentDao.updateFavorite(documentId, isFavorite)
        }

    suspend fun updateReadingProgress(documentId: Long, pageIndex: Int) =
        withContext(Dispatchers.IO) {
            documentDao.updateReadingProgress(documentId, pageIndex, System.currentTimeMillis())
        }

    suspend fun deleteDocument(document: PdfDocumentItem) = withContext(Dispatchers.IO) {
        pdfEngine.evictFileCache(document.localPath)
        ThumbnailCache.evict(document.thumbnailPath)
        File(document.localPath).delete()
        document.thumbnailPath?.let { File(it).delete() }
        documentDao.deleteById(document.id)
    }

    suspend fun createFolder(name: String) = withContext(Dispatchers.IO) {
        val cleaned = name.trim()
        if (cleaned.isNotEmpty()) {
            folderDao.insert(FolderEntity(name = cleaned))
        }
    }

    suspend fun deleteFolder(name: String) = withContext(Dispatchers.IO) {
        if (name.equals("General", ignoreCase = true)) return@withContext
        documentDao.moveDocumentsBetweenFolders(sourceFolder = name, targetFolder = "General")
        folderDao.deleteByName(name)
    }

    suspend fun addBookmark(documentId: Long, documentName: String, pageIndex: Int, label: String, note: String) =
        withContext(Dispatchers.IO) {
            bookmarkDao.insert(
                BookmarkEntity(
                    documentId = documentId,
                    documentName = documentName,
                    pageIndex = pageIndex,
                    label = label.ifBlank { "Page ${pageIndex + 1}" },
                    note = note.trim()
                )
            )
        }

    suspend fun deleteBookmark(bookmarkId: Long) = withContext(Dispatchers.IO) {
        bookmarkDao.deleteById(bookmarkId)
    }

    suspend fun ensureThumbnail(document: PdfDocumentItem) = withContext(Dispatchers.IO) {
        if (document.isPasswordProtected) return@withContext
        val existing = document.thumbnailPath?.let { File(it) }
        if (existing != null && existing.exists() && existing.length() > 0L) return@withContext
        val pdfFile = File(document.localPath)
        if (!pdfFile.exists()) return@withContext
        val generated = pdfEngine.generateThumbnail(pdfFile, pdfFile.absolutePath)
        if (generated != null) {
            documentDao.updateThumbnail(document.id, generated)
        }
    }

    suspend fun computeStorageOverview(documents: List<PdfDocumentItem>): StorageOverview =
        withContext(Dispatchers.IO) {
            StorageOverview(
                documentCount = documents.size,
                totalBytes = documents.sumOf { it.fileSizeBytes },
                cacheBytes = pdfEngine.computeCacheSizeBytes()
            )
        }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        ThumbnailCache.clear()
        pdfEngine.clearDiskCache()
        documentDao.clearAllThumbnails()
        pdfEngine.computeCacheSizeBytes()
    }

    private suspend fun registerManagedFile(
        file: File,
        folderName: String = "General",
        markFavorite: Boolean = false,
        precomputedProbe: PdfFastProbeResult? = null
    ): PdfDocumentItem {
        folderDao.insert(FolderEntity(name = folderName))
        val probe = precomputedProbe ?: pdfEngine.probePdfFast(file).getOrDefault(
            PdfFastProbeResult(pageCount = 0, isPasswordProtected = false)
        )
        // Never block opening/importing a PDF waiting for JPEG thumbnail generation!
        // Thumbnails are generated lazily in the background on an isolated thumbnailMutex.
        val entity = DocumentEntity(
            displayName = file.name,
            localPath = file.absolutePath,
            folderName = folderName,
            pageCount = probe.pageCount,
            fileSizeBytes = file.length(),
            lastModified = file.lastModified(),
            lastOpenedAt = System.currentTimeMillis(),
            lastReadPage = 0,
            isFavorite = markFavorite,
            isPasswordProtected = probe.isPasswordProtected,
            thumbnailPath = null
        )
        val id = documentDao.insert(entity)
        return entity.copy(id = id).toDomain()
    }

    private fun stripPdfExt(name: String): String {
        return name.removeSuffix(".pdf").removeSuffix(".PDF")
    }

    private fun allocateUniqueFile(desiredName: String): File {
        val base = stripPdfExt(desiredName)
        var candidate = File(documentsDir, "$base.pdf")
        var suffix = 1
        while (candidate.exists()) {
            candidate = File(documentsDir, "${base}_$suffix.pdf")
            suffix++
        }
        return candidate
    }

    private fun resolveDisplayNameAndSize(uri: Uri): Pair<String?, Long> {
        var name: String? = null
        var size = -1L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        }
        return (name ?: uri.lastPathSegment?.substringAfterLast('/')) to size
    }
}

private fun DocumentEntity.toDomain() = PdfDocumentItem(
    id = id,
    displayName = displayName,
    localPath = localPath,
    folderName = folderName,
    pageCount = pageCount,
    fileSizeBytes = fileSizeBytes,
    lastModified = lastModified,
    lastOpenedAt = lastOpenedAt,
    lastReadPage = lastReadPage,
    isFavorite = isFavorite,
    isPasswordProtected = isPasswordProtected,
    thumbnailPath = thumbnailPath
)

private fun BookmarkEntity.toDomain() = PdfBookmark(
    id = id,
    documentId = documentId,
    documentName = documentName,
    pageIndex = pageIndex,
    label = label,
    note = note,
    createdAt = createdAt
)

private fun FolderEntity.toDomain() = PdfFolder(
    id = id,
    name = name,
    createdAt = createdAt
)
