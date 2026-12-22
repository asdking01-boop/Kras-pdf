package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.core.FileFormatters
import com.example.core.LocalizedContextWrapper
import com.example.core.findActivity
import com.example.domain.model.CompressionLevel
import com.example.domain.model.PageSizePreset
import com.example.pdf.PdfEngine
import com.example.pdf.PdfInspectionResult
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KrasPdfCoreTest {

    @Test
    fun `file formatters handle sizes names and english or arabic page ranges accurately`() {
        assertEquals("0 B", FileFormatters.formatFileSize(0))
        assertEquals("512 B", FileFormatters.formatFileSize(512))
        assertEquals("1.0 KB", FileFormatters.formatFileSize(1024))
        assertEquals("2.0 MB", FileFormatters.formatFileSize(2L * 1024 * 1024))

        assertEquals("Report_2026.pdf", FileFormatters.sanitizePdfFileName("Report/2026"))
        assertEquals("Already.pdf", FileFormatters.sanitizePdfFileName("Already.pdf"))

        assertEquals(listOf(0, 1, 2, 4), FileFormatters.parsePageRange("1-3, 5", totalPages = 6))
        // Arabic-Indic numerals & Arabic comma
        assertEquals(listOf(0, 1, 2, 4), FileFormatters.parsePageRange("١-٣، ٥", totalPages = 6))
        assertEquals("24", FileFormatters.normalizeDigits("٢٤"))

        assertNull(FileFormatters.parsePageRange("0-2", totalPages = 6))
        assertNull(FileFormatters.parsePageRange("1-8", totalPages = 6))
        assertNull(FileFormatters.parsePageRange("4-2", totalPages = 6))
        assertNull(FileFormatters.parsePageRange("abc", totalPages = 6))
    }

    @Test
    fun `english and arabic localized resources resolve properly and preserve activity chain`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("KRAS PDF", context.getString(R.string.app_name))

        val arConfig = Configuration(context.resources.configuration)
        arConfig.setLocale(Locale.forLanguageTag("ar"))
        val arConfigContext = context.createConfigurationContext(arConfig)

        val wrapped = LocalizedContextWrapper(context, arConfigContext)
        assertEquals("الرئيسية", wrapped.getString(R.string.nav_home))
        assertEquals("الملفات", wrapped.getString(R.string.nav_files))
        assertEquals("الإعدادات", wrapped.getString(R.string.nav_settings))

        // Verify findActivity unwraps LocalizedContextWrapper around an Activity
        val activity = Robolectric.buildActivity(MainActivity::class.java).get()
        val wrappedActivity = LocalizedContextWrapper(activity, arConfigContext)
        assertEquals(activity, wrappedActivity.findActivity())
        assertEquals(activity, ContextWrapper(wrappedActivity).findActivity())
    }

    @Test
    fun `pdf engine creates inspects searches merges splits rotates reorders deletes compresses protects unlocks and watermarks`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = PdfEngine(context)
        val tmpDir = File(context.cacheDir, "unit_test_pdfs").apply {
            deleteRecursively()
            mkdirs()
        }

        val doc1 = File(tmpDir, "doc1.pdf")
        val doc2 = File(tmpDir, "doc2.pdf")
        val merged = File(tmpDir, "merged.pdf")
        val extracted = File(tmpDir, "extracted.pdf")
        val rotated = File(tmpDir, "rotated.pdf")
        val negRotated = File(tmpDir, "neg_rotated.pdf")
        val reordered = File(tmpDir, "reordered.pdf")
        val deleted = File(tmpDir, "deleted.pdf")
        val compressed = File(tmpDir, "compressed.pdf")
        val protectedPdf = File(tmpDir, "protected.pdf")
        val unlockedPdf = File(tmpDir, "unlocked.pdf")
        val watermarked = File(tmpDir, "watermarked.pdf")
        val arabicPdf = File(tmpDir, "arabic.pdf")

        // Create two real PDFs
        assertTrue(
            engine.createTextOrBlankPdf(
                outputFile = doc1,
                title = "Alpha Document",
                bodyText = "KRAS PDF engine test keyword alpha.",
                pageSize = PageSizePreset.A4,
                landscape = false
            ).isSuccess
        )
        assertTrue(
            engine.createTextOrBlankPdf(
                outputFile = doc2,
                title = "Beta Document",
                bodyText = "Second PDF containing keyword beta.",
                pageSize = PageSizePreset.LETTER,
                landscape = true
            ).isSuccess
        )

        // Arabic text PDF creation succeeds cleanly without throwing
        assertTrue(
            engine.createTextOrBlankPdf(
                outputFile = arabicPdf,
                title = "مستند تجريبي",
                bodyText = "مرحباً بك في تطبيق KRAS PDF السريع والخفيف.",
                pageSize = PageSizePreset.A4,
                landscape = false
            ).isSuccess
        )
        assertTrue(arabicPdf.exists() && arabicPdf.length() > 0L)

        // Inspect & extract text
        val inspect1 = engine.inspectPdf(doc1)
        assertTrue(inspect1 is PdfInspectionResult.Success)
        assertEquals(1, (inspect1 as PdfInspectionResult.Success).pageCount)

        val text1 = engine.extractAllText(doc1).getOrNull()
        assertNotNull(text1)
        assertTrue(text1!!.contains("alpha", ignoreCase = true))

        // Merge into 2-page PDF
        assertTrue(engine.mergePdfs(listOf(doc1, doc2), merged).isSuccess)
        val mergedInspect = engine.inspectPdf(merged) as PdfInspectionResult.Success
        assertEquals(2, mergedInspect.pageCount)

        // Search inside merged PDF + cached multi-page text extraction
        val searchHits = engine.searchInPdf(merged, "beta").getOrThrow()
        assertEquals(listOf(1), searchHits)
        val pagesText = engine.extractAllPagesText(merged).getOrThrow()
        assertEquals(2, pagesText.size)
        assertTrue(pagesText[0].contains("alpha", ignoreCase = true))
        assertTrue(pagesText[1].contains("beta", ignoreCase = true))

        // Reorder pages (reverse: page 2 first, page 1 second)
        assertTrue(engine.reorderPages(merged, listOf(1, 0), reordered).isSuccess)
        val reorderedText = engine.extractAllPagesText(reordered).getOrThrow()
        assertTrue(reorderedText[0].contains("beta", ignoreCase = true))
        assertTrue(reorderedText[1].contains("alpha", ignoreCase = true))

        // Extract page 2 (index 1)
        assertTrue(engine.extractPages(merged, listOf(1), extracted).isSuccess)
        assertEquals(1, (engine.inspectPdf(extracted) as PdfInspectionResult.Success).pageCount)

        // Rotate page 1 by +90 and -90 (negative modulo must produce 270, never -90)
        assertTrue(engine.rotatePdf(merged, 90, 0, rotated).isSuccess)
        PDDocument.load(rotated).use { pd ->
            assertEquals(90, pd.getPage(0).rotation)
            assertEquals(0, pd.getPage(1).rotation)
        }
        assertTrue(engine.rotatePdf(merged, -90, 0, negRotated).isSuccess)
        PDDocument.load(negRotated).use { pd ->
            assertEquals(270, pd.getPage(0).rotation)
        }

        // Delete page 1 from 2-page merged PDF -> 1 page left
        assertTrue(engine.deletePages(merged, setOf(0), deleted).isSuccess)
        assertEquals(1, (engine.inspectPdf(deleted) as PdfInspectionResult.Success).pageCount)

        // Compress PDF (never grows beyond original size)
        val compressStats = engine.compressPdf(merged, compressed, CompressionLevel.BALANCED).getOrThrow()
        assertTrue(compressStats.second <= compressStats.first)
        assertEquals(2, (engine.inspectPdf(compressed) as PdfInspectionResult.Success).pageCount)

        // Protect with password & verify lock/wrong-password/unlock flow
        assertTrue(engine.protectPdf(merged, protectedPdf, "kras2026").isSuccess)
        assertTrue(engine.inspectPdf(protectedPdf) is PdfInspectionResult.PasswordRequired)
        assertTrue(engine.inspectPdf(protectedPdf, "wrongpass") is PdfInspectionResult.WrongPassword)
        val unlockedInspect = engine.inspectPdf(protectedPdf, "kras2026")
        assertTrue(unlockedInspect is PdfInspectionResult.Success)
        assertEquals(2, (unlockedInspect as PdfInspectionResult.Success).pageCount)

        // Permanently unlock protected PDF
        assertTrue(engine.unlockPdf(protectedPdf, "kras2026", unlockedPdf).isSuccess)
        val openAfterUnlock = engine.inspectPdf(unlockedPdf)
        assertTrue(openAfterUnlock is PdfInspectionResult.Success)
        assertEquals(2, (openAfterUnlock as PdfInspectionResult.Success).pageCount)

        // Add watermark and page numbers
        assertTrue(
            engine.addWatermarkAndPageNumbers(
                sourceFile = merged,
                outputFile = watermarked,
                watermarkText = "CONFIDENTIAL",
                opacity = 0.25f,
                addPageNumbers = true
            ).isSuccess
        )
        val stampedText = engine.extractAllText(watermarked).getOrThrow()
        val compactStamped = stampedText.replace(Regex("\\s+"), "")
        assertTrue("Expected watermark text in PDF, got: $stampedText", compactStamped.contains("CONFIDENTIAL"))
        assertTrue(stampedText.contains("1 / 2"))
        assertTrue(stampedText.contains("2 / 2"))

        // Apply interactive annotations (Highlight, Draw, Latin + Arabic TextStamp, StickyComment, SignatureStamp)
        val annotated = File(tmpDir, "annotated.pdf")
        val annotations = listOf(
            com.example.domain.model.PageAnnotation.Stroke(
                id = 1L,
                pageIndex = 0,
                points = listOf(
                    com.example.domain.model.NormalizedPoint(0.1f, 0.2f),
                    com.example.domain.model.NormalizedPoint(0.6f, 0.2f)
                ),
                colorArgb = 0xFFFFEB3B.toInt(),
                widthRatio = 0.03f,
                isHighlighter = true
            ),
            com.example.domain.model.PageAnnotation.Stroke(
                id = 2L,
                pageIndex = 0,
                points = listOf(
                    com.example.domain.model.NormalizedPoint(0.15f, 0.35f),
                    com.example.domain.model.NormalizedPoint(0.45f, 0.45f)
                ),
                colorArgb = 0xFFE53935.toInt(),
                widthRatio = 0.006f,
                isHighlighter = false
            ),
            com.example.domain.model.PageAnnotation.TextStamp(
                id = 3L,
                pageIndex = 0,
                x = 0.2f,
                y = 0.5f,
                text = "APPROVED_STAMP",
                colorArgb = 0xFF1473E6.toInt()
            ),
            com.example.domain.model.PageAnnotation.TextStamp(
                id = 4L,
                pageIndex = 0,
                x = 0.2f,
                y = 0.6f,
                text = "موافق عليه",
                colorArgb = 0xFF1473E6.toInt()
            ),
            com.example.domain.model.PageAnnotation.StickyComment(
                id = 5L,
                pageIndex = 0,
                x = 0.7f,
                y = 0.3f,
                text = "Reviewed & Approved",
                colorArgb = 0xFFF59E0B.toInt()
            ),
            com.example.domain.model.PageAnnotation.SignatureStamp(
                id = 6L,
                pageIndex = 1,
                x = 0.5f,
                y = 0.8f,
                widthRatio = 0.3f,
                strokes = listOf(
                    listOf(
                        com.example.domain.model.NormalizedPoint(0.1f, 0.7f),
                        com.example.domain.model.NormalizedPoint(0.5f, 0.3f),
                        com.example.domain.model.NormalizedPoint(0.9f, 0.6f)
                    )
                ),
                colorArgb = 0xFF0D2340.toInt()
            )
        )
        assertTrue(
            engine.applyAnnotationsToPdf(merged, annotated, annotations).isSuccess
        )
        val annotatedInspect = engine.inspectPdf(annotated) as PdfInspectionResult.Success
        assertEquals(2, annotatedInspect.pageCount)
        val annotatedText = engine.extractPageText(annotated, 0).getOrThrow()
        assertTrue(annotatedText.contains("APPROVED_STAMP"))
        PDDocument.load(annotated).use { pd ->
            val page0Annots = pd.getPage(0).annotations
            assertTrue(page0Annots.any { it.contents == "Reviewed & Approved" })
        }

        // Verify relative date formatter ("Just now" vs formatted date)
        val now = 1_700_000_000_000L
        assertEquals("Just now", FileFormatters.formatRelativeDate(now - 30_000L, "Just now", Locale.US, now))
        val older = FileFormatters.formatRelativeDate(now - 2L * 3600_000L, "Just now", Locale.US, now)
        assertTrue(older.isNotBlank() && older != "Just now")

        tmpDir.deleteRecursively()
    }
}
