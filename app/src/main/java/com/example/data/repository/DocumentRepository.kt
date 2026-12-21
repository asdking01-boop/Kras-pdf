package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.FileFormatters
import com.example.data.local.BookmarkDao
import com.example.data.local.BookmarkEntity
import com.example.data.local.DocumentDao
import com.example.data.local.DocumentEntity
import com.example.data.local.FolderDao
import com.example.data.local.FolderEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.PageSizePreset
import com.example.domain.model.PdfBookmark
import com.example.domain.model.PdfDocumentItem
import com.example.domain.model.PdfFolder
import com.example.domain.model.StorageOverview
import com.example.pdf.PdfEngine
import com.example.pdf.PdfInspectionResult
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
                val rawName = resolveDisplayName(uri) ?: "Imported_${System.currentTimeMillis()}.pdf"
                val safeName = FileFormatters.sanitizePdfFileName(rawName, "Imported")
                val targetFile = allocateUniqueFile(safeName)

                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                } ?: throw IllegalStateException("Unable to read selected file")

                if (targetFile.length() == 0L) {
                    targetFile.delete()
                    throw IllegalStateException("Selected file is empty")
                }

                // Verify the imported file is a valid or encrypted PDF
                when (val inspection = pdfEngine.inspectPdf(targetFile)) {
                    is PdfInspectionResult.Success,
                    is PdfInspectionResult.PasswordRequired -> {
                        registerManagedFile(targetFile, folderName = folderName)
                    }
                    is PdfInspectionResult.Error -> {
                        targetFile.delete()
                        throw IllegalArgumentException(inspection.message)
                    }
                    else -> {
                        targetFile.delete()
                        throw IllegalArgumentException("Invalid PDF file")
                    }
                }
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
        val fileName = FileFormatters.sanitizePdfFileName(outputTitle, "${source.displayName.removeSuffix(".pdf")}_extracted")
        val targetFile = allocateUniqueFile(fileName)
        pdfEngine.extractPages(File(source.localPath), pageIndicesZeroBased, targetFile).mapCatching { file ->
            registerManagedFile(file, folderName = source.folderName)
        }
    }

    suspend fun rotateDocument(
        source: PdfDocumentItem,
        angleDegrees: Int,
        targetPageZeroBased: Int?
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val base = source.displayName.removeSuffix(".pdf").removeSuffix(".PDF")
        val targetFile = allocateUniqueFile("${base}_rotated.pdf")
        pdfEngine.rotatePdf(File(source.localPath), angleDegrees, targetPageZeroBased, targetFile)
            .mapCatching { file ->
                registerManagedFile(file, folderName = source.folderName)
            }
    }

    suspend fun deletePagesFromDocument(
        source: PdfDocumentItem,
        pagesToDeleteZeroBased: Set<Int>
    ): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        val base = source.displayName.removeSuffix(".pdf").removeSuffix(".PDF")
        val targetFile = allocateUniqueFile("${base}_edited.pdf")
        pdfEngine.deletePages(File(source.localPath), pagesToDeleteZeroBased, targetFile)
            .mapCatching { file ->
                registerManagedFile(file, folderName = source.folderName)
            }
    }

    suspend fun renameDocument(document: PdfDocumentItem, newRawName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = FileFormatters.sanitizePdfFileName(newRawName, "Document")
                val oldFile = File(document.localPath)
                val newFile = allocateUniqueFile(safeName)
                if (oldFile.exists()) {
                    if (!oldFile.renameTo(newFile)) {
                        oldFile.copyTo(newFile, overwrite = true)
                        oldFile.delete()
                    }
                }
                documentDao.updateRename(
                    id = document.id,
                    newName = newFile.name,
                    newPath = newFile.absolutePath,
                    modified = System.currentTimeMillis()
                )
                bookmarkDao.updateDocumentName(document.id, newFile.name)
            }
        }

    suspend fun duplicateDocument(document: PdfDocumentItem): Result<PdfDocumentItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(document.localPath)
                if (!src.exists()) throw IllegalStateException("Source file missing")
                val base = document.displayName.removeSuffix(".pdf").removeSuffix(".PDF")
                val copyFile = allocateUniqueFile("${base}_copy.pdf")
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

    suspend fun computeStorageOverview(documents: List<PdfDocumentItem>): StorageOverview =
        withContext(Dispatchers.IO) {
            StorageOverview(
                documentCount = documents.size,
                totalBytes = documents.sumOf { it.fileSizeBytes },
                cacheBytes = pdfEngine.computeCacheSizeBytes()
            )
        }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        pdfEngine.clearDiskCache()
        pdfEngine.computeCacheSizeBytes()
    }

    private suspend fun registerManagedFile(
        file: File,
        folderName: String = "General",
        markFavorite: Boolean = false
    ): PdfDocumentItem {
        folderDao.insert(FolderEntity(name = folderName))
        val inspection = pdfEngine.inspectPdf(file)
        val (pageCount, encrypted) = when (inspection) {
            is PdfInspectionResult.Success -> inspection.pageCount to inspection.metadata.isEncrypted
            is PdfInspectionResult.PasswordRequired -> 0 to true
            else -> 0 to false
        }
        val thumbPath = if (!encrypted) {
            pdfEngine.generateThumbnail(file, file.absolutePath)
        } else {
            null
        }
        val entity = DocumentEntity(
            displayName = file.name,
            localPath = file.absolutePath,
            folderName = folderName,
            pageCount = pageCount,
            fileSizeBytes = file.length(),
            lastModified = file.lastModified(),
            lastOpenedAt = System.currentTimeMillis(),
            lastReadPage = 0,
            isFavorite = markFavorite,
            isPasswordProtected = encrypted,
            thumbnailPath = thumbPath
        )
        val id = documentDao.insert(entity)
        return entity.copy(id = id).toDomain()
    }

    private fun allocateUniqueFile(desiredName: String): File {
        val base = desiredName.removeSuffix(".pdf").removeSuffix(".PDF")
        var candidate = File(documentsDir, "$base.pdf")
        var suffix = 1
        while (candidate.exists()) {
            candidate = File(documentsDir, "${base}_$suffix.pdf")
            suffix++
        }
        return candidate
    }

    private fun resolveDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')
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
