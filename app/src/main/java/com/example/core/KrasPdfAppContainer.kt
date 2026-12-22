package com.example.core

import android.content.Context
import com.example.data.local.KrasPdfDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.DocumentRepository
import com.example.pdf.PdfEngine

class KrasPdfAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: KrasPdfDatabase by lazy { KrasPdfDatabase.create(appContext) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val pdfEngine: PdfEngine by lazy { PdfEngine(appContext) }
    val readAloudController: PdfReadAloudController by lazy { PdfReadAloudController(appContext) }
    val documentRepository: DocumentRepository by lazy {
        DocumentRepository(
            context = appContext,
            documentDao = database.documentDao(),
            bookmarkDao = database.bookmarkDao(),
            folderDao = database.folderDao(),
            preferencesRepository = preferencesRepository,
            pdfEngine = pdfEngine
        )
    }
}
