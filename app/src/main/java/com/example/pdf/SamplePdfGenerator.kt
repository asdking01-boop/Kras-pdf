package com.example.pdf

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Generates real, valid multi-page PDF documents on first launch so users can immediately
 * explore reading, scrolling, zooming, searching, bookmarking, rotating, splitting, and merging.
 */
object SamplePdfGenerator {

    suspend fun generateStarterPdfs(documentsDir: File): List<Pair<File, String>> =
        withContext(Dispatchers.IO) {
            documentsDir.mkdirs()
            val results = mutableListOf<Pair<File, String>>()

            val welcomeFile = File(documentsDir, "KRAS_PDF_Welcome_Guide.pdf")
            if (!welcomeFile.exists()) {
                createWelcomeGuide(welcomeFile)
                results.add(welcomeFile to "Guides")
            }

            val briefFile = File(documentsDir, "Architectural_Overview_2026.pdf")
            if (!briefFile.exists()) {
                createArchitectureBrief(briefFile)
                results.add(briefFile to "Work")
            }

            results
        }

    private fun createWelcomeGuide(outputFile: File) {
        PDDocument().use { doc ->
            doc.documentInformation.title = "KRAS PDF Welcome Guide"
            doc.documentInformation.author = "KRAS PDF Studio"
            doc.documentInformation.creator = "KRAS PDF Engine"

            // Page 1: Cover & Introduction
            addStyledPage(
                doc = doc,
                badge = "KRAS PDF  |  PHASE 1 FOUNDATION",
                heading = "Welcome to KRAS PDF",
                subheading = "Professional Android PDF Reader, Document Manager & Toolkit",
                paragraphs = listOf(
                    "KRAS PDF is engineered with a local-first Android architecture combining Android PdfRenderer for hardware-accelerated page rasterization and Apache PDFBox-Android (Apache License 2.0) for real document inspection, text extraction, creation, and organization.",
                    "Try searching for keywords like 'PDFBox', 'bookmark', or 'Arabic' using the in-document search bar at the top of the reader. Switch between Continuous vertical scrolling and Single-Page horizontal swiping anytime.",
                    "Pinch to zoom up to 400%, rotate the page view, bookmark important pages with custom notes, print directly through Android PrintManager, or share files safely using FileProvider."
                ),
                footer = "KRAS PDF Studio  -  Page 1 of 3"
            )

            // Page 2: Toolkit & Document Management
            addStyledPage(
                doc = doc,
                badge = "DOCUMENT MANAGEMENT & TOOLS",
                heading = "Real On-Device PDF Tools",
                subheading = "Zero cloud dependency, zero broad storage permissions",
                paragraphs = listOf(
                    "Import any PDF from your device using the Android Storage Access Framework (SAF) or open PDFs directly from other apps. Organize your workspace with folders, favorites, multi-select actions, sorting, and grid or list layouts.",
                    "Open the Tools tab to create formatted A4 or Letter PDFs, convert photos via Android Photo Picker into multi-page PDFs, merge multiple PDFs in custom order, split or extract page ranges, rotate pages permanently, delete unwanted pages, or extract text.",
                    "All operations execute off the main thread on Kotlin Coroutines Dispatchers.IO with LRU bitmap caching and disk thumbnail caching for smooth scrolling even on large documents."
                ),
                footer = "KRAS PDF Studio  -  Page 2 of 3"
            )

            // Page 3: Bilingual & Security Architecture
            addStyledPage(
                doc = doc,
                badge = "BILINGUAL RTL & PRIVACY FIRST",
                heading = "Designed for English & Arabic RTL",
                subheading = "Switch themes and languages seamlessly in Settings",
                paragraphs = listOf(
                    "Open Settings to switch between Light Mode, Deep Charcoal Dark Mode, or System Default, and toggle immediately between English and Arabic with full Right-to-Left (RTL) layout mirroring.",
                    "Privacy & Security: KRAS PDF processes your files locally on your device. Password-protected PDFs are unlocked on demand without ever storing passwords in plain text, and temporary cache files are cleared safely.",
                    "Upcoming phases will introduce full Annotation & Editing layers (Phase 2), Password Protection & Compression (Phase 3), CameraX Scanner, Arabic/English OCR & Signatures (Phase 4), and an optional Secure AI Assistant (Phase 5)."
                ),
                footer = "KRAS PDF Studio  -  Page 3 of 3"
            )

            doc.save(outputFile)
        }
    }

    private fun createArchitectureBrief(outputFile: File) {
        PDDocument().use { doc ->
            doc.documentInformation.title = "KRAS PDF Technical Architecture"
            doc.documentInformation.author = "Engineering Team"
            doc.documentInformation.creator = "KRAS PDF"

            addStyledPage(
                doc = doc,
                badge = "TECHNICAL BRIEF",
                heading = "Clean Architecture & PDF Engine",
                subheading = "Modular Kotlin, Jetpack Compose & Room Persistence",
                paragraphs = listOf(
                    "Rendering Pipeline: Uses Android's native PdfRenderer backed by PDFium, wrapped in a mutex-protected IO dispatcher with an in-memory LruCache sized dynamically to available heap memory and disk-cached JPEG thumbnails.",
                    "Manipulation Engine: Uses Apache PDFBox-Android under Apache License 2.0. This avoids restrictive AGPL copyleft licensing and commercial per-seat SDK fees while supporting real PDF creation, merging, splitting, rotation, page deletion, metadata reading, and text extraction.",
                    "Persistence Layer: Room SQLite database manages document indices, reading positions, folders, and page bookmarks reactively via Kotlin Flow. Jetpack DataStore persists user theme, language, and reading preferences."
                ),
                footer = "Architectural Overview  -  Page 1 of 2"
            )

            addStyledPage(
                doc = doc,
                badge = "LIMITATIONS & TRANSPARENCY",
                heading = "Honest Engineering Boundaries",
                subheading = "Distinguishing text layers, scanned pages, and commercial reflow",
                paragraphs = listOf(
                    "Text Extraction vs Scanned Pages: PDFBox extracts embedded text layers accurately. Scanned image-only PDFs contain raster bitmaps without character glyphs and require on-device OCR (scheduled for Phase 4) to generate a searchable text layer.",
                    "Inline Text Reflow: PDF files store positioned drawing instructions rather than word-processor paragraphs. Open-source engines support annotations, overlays, form fields, and page operations while preserving original fidelity.",
                    "Try testing the Merge PDF or Split Pages tools on this document and the KRAS PDF Welcome Guide right now!"
                ),
                footer = "Architectural Overview  -  Page 2 of 2"
            )

            doc.save(outputFile)
        }
    }

    private fun addStyledPage(
        doc: PDDocument,
        badge: String,
        heading: String,
        subheading: String,
        paragraphs: List<String>,
        footer: String
    ) {
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        val w = page.mediaBox.width
        val h = page.mediaBox.height
        val margin = 52f
        val contentWidth = w - margin * 2

        PDPageContentStream(doc, page).use { cs ->
            // Top crimson accent bar
            cs.setNonStrokingColor(0.77f, 0.16f, 0.16f)
            cs.addRect(0f, h - 10f, w, 10f)
            cs.fill()

            // Subtle header card band
            cs.setNonStrokingColor(0.97f, 0.97f, 0.98f)
            cs.addRect(margin, h - 155f, contentWidth, 110f)
            cs.fill()

            // Left crimson vertical bar in header card
            cs.setNonStrokingColor(0.82f, 0.18f, 0.18f)
            cs.addRect(margin, h - 155f, 5f, 110f)
            cs.fill()

            // Badge
            cs.beginText()
            cs.setNonStrokingColor(0.77f, 0.16f, 0.16f)
            cs.setFont(PDType1Font.HELVETICA_BOLD, 9.5f)
            cs.newLineAtOffset(margin + 18f, h - 72f)
            cs.showText(badge)
            cs.endText()

            // Heading
            cs.beginText()
            cs.setNonStrokingColor(0.08f, 0.09f, 0.11f)
            cs.setFont(PDType1Font.HELVETICA_BOLD, 22f)
            cs.newLineAtOffset(margin + 18f, h - 104f)
            cs.showText(heading)
            cs.endText()

            // Subheading
            cs.beginText()
            cs.setNonStrokingColor(0.35f, 0.38f, 0.43f)
            cs.setFont(PDType1Font.HELVETICA, 12f)
            cs.newLineAtOffset(margin + 18f, h - 130f)
            cs.showText(subheading)
            cs.endText()

            // Body paragraphs
            var y = h - 196f
            val font = PDType1Font.HELVETICA
            val fontSize = 11.5f
            val leading = 18f

            cs.setNonStrokingColor(0.15f, 0.16f, 0.20f)
            cs.setFont(font, fontSize)
            for (paragraph in paragraphs) {
                val lines = wrapLines(paragraph, font, fontSize, contentWidth)
                for (line in lines) {
                    cs.beginText()
                    cs.newLineAtOffset(margin, y)
                    cs.showText(line)
                    cs.endText()
                    y -= leading
                }
                y -= 14f
            }

            // Footer divider
            cs.setStrokingColor(0.86f, 0.88f, 0.90f)
            cs.setLineWidth(0.75f)
            cs.moveTo(margin, 56f)
            cs.lineTo(w - margin, 56f)
            cs.stroke()

            // Footer text
            cs.beginText()
            cs.setNonStrokingColor(0.45f, 0.48f, 0.52f)
            cs.setFont(PDType1Font.HELVETICA, 9.5f)
            cs.newLineAtOffset(margin, 38f)
            cs.showText(footer)
            cs.endText()
        }
    }

    private fun wrapLines(text: String, font: PDType1Font, fontSize: Float, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        val words = text.split(" ")
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            val width = font.getStringWidth(candidate) / 1000f * fontSize
            if (width <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) result.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }
}
