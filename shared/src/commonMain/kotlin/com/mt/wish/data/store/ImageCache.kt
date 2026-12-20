package com.mt.wish.data.store

import com.mt.wish.platform.nowMillis

/** Disk cache for official CDN images, backed by Room so it works on every target. Entries persist and are pruned automatically when their owning records, accounts or feeds are removed. */
object ImageDiskCache {
    private var storage: WishStorage? = null

    fun attach(wishStorage: WishStorage) {
        storage = wishStorage
    }

    suspend fun load(url: String): ByteArray? =
        runCatching { storage?.loadCachedImage(url) }.getOrNull()?.bytes

    suspend fun save(url: String, bytes: ByteArray) {
        runCatching { storage?.saveCachedImage(url, bytes, nowMillis()) }
    }

    suspend fun delete(urls: Collection<String>) {
        val snapshot = urls.filterTo(mutableSetOf()) { it.isNotBlank() }
        if (snapshot.isEmpty()) return
        runCatching { storage?.deleteCachedImages(snapshot) }
    }
}
