package com.gallerybridge.app.ui

import android.graphics.Bitmap
import android.util.LruCache

/** Private in-memory cache, scoped to a single browser and directory revision. */
internal class LibraryThumbnailCache(maxBytes: Int = 32 * 1024 * 1024) {
    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    fun get(id: String): Bitmap? = cache.get(id)
    fun put(id: String, bitmap: Bitmap) { cache.put(id, bitmap) }
    // Never recycle: a displayed image may still hold an evicted bitmap.
}
