package com.mt.wish.data.store

import com.mt.wish.platform.nowMillis

/** Disk cache for official announcement images, backed by Room so it works on every target. */
object ImageDiskCache {
    const val TTL_MS: Long = 7L * 24 * 60 * 60 * 1000

    private var storage: WishStorage? = null

    fun attach(wishStorage: WishStorage) {
        storage = wishStorage
    }

    suspend fun load(url: String): ByteArray? {
        val cached = runCatching { storage?.loadCachedImage(url) }.getOrNull() ?: return null
        val now = nowMillis()
        if (now - cached.fetchedAt > TTL_MS) {
            runCatching { storage?.clearExpiredImages(now - TTL_MS) }
            return null
        }
        return cached.bytes
    }

    suspend fun save(url: String, bytes: ByteArray) {
        runCatching { storage?.saveCachedImage(url, bytes, nowMillis()) }
    }

    suspend fun cleanupExpired() {
        val now = nowMillis()
        runCatching { storage?.clearExpiredImages(now - TTL_MS) }
    }
}
