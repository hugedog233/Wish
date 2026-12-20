package com.mt.wish

import com.mt.wish.data.model.CachedNote
import com.mt.wish.data.model.GachaProfile
import com.mt.wish.data.model.InGameEvent
import com.mt.wish.data.model.Profile
import com.mt.wish.data.store.CachedEventsData
import com.mt.wish.data.store.CachedImageData
import com.mt.wish.data.store.ImageDiskCache
import com.mt.wish.data.store.WishStorage
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImageDiskCacheTest {
    @Test
    fun keepsOldCachedImagesUntilCleared() = runTest {
        val storage = ImageCacheTestStorage()
        ImageDiskCache.attach(storage)
        val url = "https://act-webstatic.mihoyo.com/game_record/zzzv2/role_square_avatar/role_square_avatar_1011.png"
        storage.images[url] = CachedImageData(bytes = byteArrayOf(1, 2, 3), fetchedAt = 1L)

        // Entries stay readable regardless of age; only lifecycle pruning or a full clear removes them.
        assertEquals(listOf<Byte>(1, 2, 3), ImageDiskCache.load(url)?.toList())

        storage.clearAllCachedImages()
        assertNull(ImageDiskCache.load(url))
    }

    @Test
    fun deletesOnlySpecifiedUrls() = runTest {
        val storage = ImageCacheTestStorage()
        ImageDiskCache.attach(storage)
        val keep = "https://example.com/keep.png"
        val drop = "https://example.com/drop.png"
        storage.images[keep] = CachedImageData(bytes = byteArrayOf(1), fetchedAt = 1L)
        storage.images[drop] = CachedImageData(bytes = byteArrayOf(2), fetchedAt = 1L)

        ImageDiskCache.delete(listOf(drop))

        assertEquals(listOf<Byte>(1), ImageDiskCache.load(keep)?.toList())
        assertNull(ImageDiskCache.load(drop))
    }
}

private class ImageCacheTestStorage : WishStorage {
    val images = mutableMapOf<String, CachedImageData>()

    override suspend fun loadProfiles(): List<Profile> = emptyList()
    override suspend fun replaceProfiles(profiles: List<Profile>) = Unit
    override suspend fun deleteProfile(profileId: String) = Unit
    override suspend fun loadGachaProfiles(): List<GachaProfile> = emptyList()
    override suspend fun replaceGachaProfiles(profiles: List<GachaProfile>) = Unit
    override suspend fun loadCachedNotes(): Map<String, CachedNote> = emptyMap()
    override suspend fun saveCachedNote(profileId: String, note: CachedNote) = Unit
    override suspend fun deleteCachedNote(profileId: String) = Unit
    override suspend fun clearCachedNotes() = Unit
    override suspend fun loadCachedEvents(): CachedEventsData? = null
    override suspend fun saveCachedEvents(events: List<InGameEvent>, fetchedAt: Long) = Unit
    override suspend fun clearExpiredEvents(cutoff: Long) = Unit
    override suspend fun clearAllCachedEvents() = Unit
    override suspend fun loadCachedImage(url: String): CachedImageData? = images[url]
    override suspend fun saveCachedImage(url: String, bytes: ByteArray, fetchedAt: Long) {
        images[url] = CachedImageData(bytes, fetchedAt)
    }
    override suspend fun deleteCachedImages(urls: Collection<String>) {
        urls.forEach(images::remove)
    }
    override suspend fun clearAllCachedImages() {
        images.clear()
    }
}
