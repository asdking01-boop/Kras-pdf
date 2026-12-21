package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.core.KrasPdfAppContainer
import com.example.core.ThumbnailCache

class KrasPdfApplication : Application() {
    lateinit var appContainer: KrasPdfAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = KrasPdfAppContainer(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!::appContainer.isInitialized) return
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                appContainer.pdfEngine.clearMemoryCache()
                ThumbnailCache.clear()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                appContainer.pdfEngine.trimMemoryHalf()
                ThumbnailCache.trimToHalf()
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        if (!::appContainer.isInitialized) return
        appContainer.pdfEngine.clearMemoryCache()
        ThumbnailCache.clear()
    }
}
