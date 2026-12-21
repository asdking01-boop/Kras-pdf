package com.example.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lightweight, zero-dependency in-memory thumbnail cache replacing Coil for local PDF thumbnails.
 * Decodes thumbnails using RGB_565 (half the RAM of ARGB_8888) on Dispatchers.IO.
 */
object ThumbnailCache {

    private val maxCacheKb: Int = ((Runtime.getRuntime().maxMemory() / 1024L) / 24L)
        .toInt()
        .coerceIn(2 * 1024, 12 * 1024)

    private val cache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    fun getCached(path: String): Bitmap? {
        return cache.get(path)?.takeIf { !it.isRecycled }
    }

    suspend fun loadThumbnail(path: String): Bitmap? {
        getCached(path)?.let { return it }
        return withContext(Dispatchers.IO) {
            getCached(path)?.let { return@withContext it }
            val file = File(path)
            if (!file.exists() || file.length() <= 0L) return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeFile(file.absolutePath, opts)?.also { bmp ->
                    cache.put(path, bmp)
                }
            }.getOrNull()
        }
    }

    fun evict(path: String?) {
        if (path != null) {
            cache.remove(path)
        }
    }

    fun trimToHalf() {
        cache.trimToSize(cache.maxSize() / 2)
    }

    fun clear() {
        cache.evictAll()
    }
}
