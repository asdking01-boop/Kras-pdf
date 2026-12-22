package com.example.domain.model

enum class SortOption {
    NAME,
    DATE,
    SIZE
}

enum class LayoutMode {
    LIST,
    GRID
}

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK
}

enum class LanguagePreference(val tag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    ARABIC("ar")
}

enum class ReaderViewMode {
    CONTINUOUS,
    SINGLE_PAGE
}

enum class ZoomPreference {
    FIT_WIDTH,
    FIT_PAGE
}

enum class PageSizePreset(val label: String, val widthPts: Float, val heightPts: Float) {
    A4("A4", 595f, 842f),
    LETTER("Letter", 612f, 792f),
    LEGAL("Legal", 612f, 1008f)
}

enum class ReadingColorFilter {
    NORMAL,
    SEPIA,
    NIGHT
}

enum class CompressionLevel(val jpegQuality: Float, val maxImageDimension: Int) {
    LIGHT(0.82f, 1800),
    BALANCED(0.65f, 1300),
    MAXIMUM(0.45f, 960)
}

data class UserPreferences(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val language: LanguagePreference = LanguagePreference.SYSTEM,
    val defaultViewMode: ReaderViewMode = ReaderViewMode.CONTINUOUS,
    val defaultZoom: ZoomPreference = ZoomPreference.FIT_WIDTH,
    val layoutMode: LayoutMode = LayoutMode.LIST,
    val keepScreenOn: Boolean = false,
    val readingFilter: ReadingColorFilter = ReadingColorFilter.NORMAL
)

data class PdfDocumentItem(
    val id: Long = 0L,
    val displayName: String,
    val localPath: String,
    val folderName: String = "General",
    val pageCount: Int = 0,
    val fileSizeBytes: Long = 0L,
    val lastModified: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0L,
    val lastReadPage: Int = 0,
    val isFavorite: Boolean = false,
    val isPasswordProtected: Boolean = false,
    val thumbnailPath: String? = null
)

data class PdfBookmark(
    val id: Long = 0L,
    val documentId: Long,
    val documentName: String,
    val pageIndex: Int,
    val label: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class PdfFolder(
    val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class PdfMetadataInfo(
    val fileName: String,
    val pageCount: Int,
    val fileSizeBytes: Long,
    val title: String?,
    val author: String?,
    val creator: String?,
    val pdfVersion: String?,
    val isEncrypted: Boolean,
    val lastModified: Long
)

data class PdfCompressionOutcome(
    val document: PdfDocumentItem,
    val originalBytes: Long,
    val compressedBytes: Long
) {
    val savedPercent: Int
        get() = if (originalBytes <= 0L) 0
        else (((originalBytes - compressedBytes) * 100L) / originalBytes).toInt().coerceAtLeast(0)
}

data class StorageOverview(
    val documentCount: Int = 0,
    val totalBytes: Long = 0L,
    val cacheBytes: Long = 0L
)

sealed class PdfLoadError {
    data object FileNotFound : PdfLoadError()
    data object CorruptedOrUnsupported : PdfLoadError()
    data object PasswordRequired : PdfLoadError()
    data object WrongPassword : PdfLoadError()
    data class General(val message: String) : PdfLoadError()
}
