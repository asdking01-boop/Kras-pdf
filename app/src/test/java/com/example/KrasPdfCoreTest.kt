package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.core.FileFormatters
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
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KrasPdfCoreTest {

    @Test
    fun `file formatters handle sizes names and page ranges accurately`() {
        assertEquals("0 B", FileFormatters.formatFileSize(0))
        assertEquals("512 B", FileFormatters.formatFileSize(512))
        assertEquals("1.0 KB", FileFormatters.formatFileSize(1024))
        assertEquals("2.0 MB", FileFormatters.formatFileSize(2L * 1024 * 1024))

        assertEquals("Report_2026.pdf", FileFormatters.sanitizePdfFileName("Report/2026"))
        assertEquals("Already.pdf", FileFormatters.sanitizePdfFileName("Already.pdf"))

        assertEquals(listOf(0, 1, 2, 4), FileFormatters.parsePageRange("1-3, 5", totalPages = 6))
        assertNull(FileFormatters.parsePageRange("0-2", totalPages = 6))
        assertNull(FileFormatters.parsePageRange("1-8", totalPages = 6))
        assertNull(FileFormatters.parsePageRange("4-2", totalPages = 6))
        assertNull(FileFormatters.parsePageRange("abc", totalPages = 6))
    }

    @Test
    fun `english and arabic localized resources resolve properly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("KRAS PDF", context.getString(R.string.app_name))

        val arConfig = Configuration(context.resources.configuration)
        arConfig.setLocale(Locale("ar"))
        val arContext = context.createConfigurationContext(arConfig)
        assertEquals("الرئيسية", arContext.getString(R.string.nav_home))
        assertEquals("الملفات", arContext.getString(R.string.nav_files))
        assertEquals("الإعدادات", arContext.getString(R.string.nav_settings))
    }

    @Test
    fun `pdf engine creates inspects searches merges splits rotates and deletes pages`() = runTest {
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
        val deleted = File(tmpDir, "deleted.pdf")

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

        // Search inside merged PDF
        val searchHits = engine.searchInPdf(merged, "beta").getOrThrow()
        assertEquals(listOf(1), searchHits)

        // Extract page 2 (index 1)
        assertTrue(engine.extractPages(merged, listOf(1), extracted).isSuccess)
        assertEquals(1, (engine.inspectPdf(extracted) as PdfInspectionResult.Success).pageCount)

        // Rotate page 1 by 90 degrees
        assertTrue(engine.rotatePdf(merged, 90, 0, rotated).isSuccess)
        PDDocument.load(rotated).use { pd ->
            assertEquals(90, pd.getPage(0).rotation)
            assertEquals(0, pd.getPage(1).rotation)
        }

        // Delete page 1 from 2-page merged PDF -> 1 page left
        assertTrue(engine.deletePages(merged, setOf(0), deleted).isSuccess)
        assertEquals(1, (engine.inspectPdf(deleted) as PdfInspectionResult.Success).pageCount)

        tmpDir.deleteRecursively()
    }
}
