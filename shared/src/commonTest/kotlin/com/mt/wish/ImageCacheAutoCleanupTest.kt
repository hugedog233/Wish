package com.mt.wish

import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.AppSettings
import com.mt.wish.data.model.CachedNote
import com.mt.wish.data.model.DailyNote
import com.mt.wish.data.model.Expedition
import com.mt.wish.data.model.GachaMeta
import com.mt.wish.data.model.GachaProfile
import com.mt.wish.data.model.GachaRecord
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.InGameEvent
import com.mt.wish.data.model.Profile
import com.mt.wish.data.net.HttpClient
import com.mt.wish.data.net.HttpResult
import com.mt.wish.data.store.CachedEventsData
import com.mt.wish.data.store.CachedImageData
import com.mt.wish.data.store.SettingsStorage
import com.mt.wish.data.store.WishStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ImageCacheAutoCleanupTest {
    @Test
    fun deletingGachaProfilePrunesOnlyUnreferencedIcons() = runTest {
        val storage = CleanupTestStorage()
        val agentUrl = requireNotNull(GachaMeta.iconUrl(Game.ZENLESS, "1011"))
        val weaponUrl = requireNotNull(GachaMeta.iconUrl(Game.ZENLESS, "12001"))
        val unrelatedUrl = "https://example.com/event-banner.png"
        storage.images[agentUrl] = CachedImageData(byteArrayOf(1), 0)
        storage.images[weaponUrl] = CachedImageData(byteArrayOf(2), 0)
        storage.images[unrelatedUrl] = CachedImageData(byteArrayOf(3), 0)
        storage.gachaProfiles = mutableListOf(
            GachaProfile(
                uid = "1001",
                game = Game.ZENLESS,
                records = listOf(
                    zzzRecord("1", "1011"),
                    zzzRecord("2", "12001"),
                ),
            ),
            GachaProfile(
                uid = "1002",
                game = Game.ZENLESS,
                records = listOf(zzzRecord("3", "1011")),
            ),
        )
        val repo = WishRepository(storage, CleanupSettingsStorage(), cleanupHttpClient())
        awaitLoaded(repo)

        repo.deleteGachaProfile("ZZ-1001")
        awaitUntil { weaponUrl !in storage.images }

        assertTrue(agentUrl in storage.images, "icon still used by the remaining gacha profile must stay cached")
        assertTrue(unrelatedUrl in storage.images)
        assertTrue(repo.gachaProfiles.value.none { it.uid == "1001" })

        repo.deleteGachaProfile("ZZ-1002")
        awaitUntil { agentUrl !in storage.images }
        assertTrue(unrelatedUrl in storage.images)
    }

    @Test
    fun deletingProfilePrunesAvatarAndNoteImagesOnlyWhenUnreferenced() = runTest {
        val storage = CleanupTestStorage()
        val sharedAvatar = "https://example.com/avatar-shared.png"
        val uniqueAvatar = "https://example.com/avatar-unique.png"
        val noteIcon = "https://example.com/expedition.png"
        storage.profiles = mutableListOf(
            cleanupProfile("p1", "100000001", sharedAvatar),
            cleanupProfile("p2", "100000002", sharedAvatar),
            cleanupProfile("p3", "100000003", uniqueAvatar),
        )
        storage.cachedNotes["p1"] = CachedNote(
            note = DailyNote(
                game = Game.GENSHIN,
                fetchedAt = 1L,
                staminaCurrent = 20,
                staminaMax = 200,
                staminaFullAt = null,
                expeditions = listOf(Expedition(iconUrl = noteIcon, finished = false)),
            ),
            profileUidWithGame = "GI-100000001",
        )
        storage.images[sharedAvatar] = CachedImageData(byteArrayOf(1), 0)
        storage.images[uniqueAvatar] = CachedImageData(byteArrayOf(2), 0)
        storage.images[noteIcon] = CachedImageData(byteArrayOf(3), 0)
        val repo = WishRepository(storage, CleanupSettingsStorage(), cleanupHttpClient())
        awaitLoaded(repo)

        repo.deleteProfile("p1")
        awaitUntil { noteIcon !in storage.images }
        assertTrue(sharedAvatar in storage.images, "shared avatar must stay while another profile uses it")

        repo.deleteProfile("p2")
        awaitUntil { sharedAvatar !in storage.images }
        assertTrue(uniqueAvatar in storage.images)

        repo.deleteProfile("p3")
        awaitUntil { uniqueAvatar !in storage.images }
    }

    @Test
    fun clearingNoteCachePrunesOnlyUnreferencedNoteImages() = runTest {
        val storage = CleanupTestStorage()
        val iconA = "https://example.com/expedition-a.png"
        val iconB = "https://example.com/expedition-b.png"
        val avatar = "https://example.com/avatar.png"
        storage.profiles = mutableListOf(
            cleanupProfile("p1", "100000001", avatar),
            cleanupProfile("p2", "100000002", ""),
        )
        storage.cachedNotes["p1"] = CachedNote(
            note = DailyNote(
                game = Game.GENSHIN,
                fetchedAt = 1L,
                staminaCurrent = 20,
                staminaMax = 200,
                staminaFullAt = null,
                expeditions = listOf(Expedition(iconUrl = iconA, finished = false)),
            ),
            profileUidWithGame = "GI-100000001",
        )
        storage.cachedNotes["p2"] = CachedNote(
            note = DailyNote(
                game = Game.GENSHIN,
                fetchedAt = 1L,
                staminaCurrent = 20,
                staminaMax = 200,
                staminaFullAt = null,
                expeditions = listOf(Expedition(iconUrl = iconB, finished = false)),
            ),
            profileUidWithGame = "GI-100000002",
        )
        storage.images[iconA] = CachedImageData(byteArrayOf(1), 0)
        storage.images[iconB] = CachedImageData(byteArrayOf(2), 0)
        storage.images[avatar] = CachedImageData(byteArrayOf(3), 0)
        val repo = WishRepository(storage, CleanupSettingsStorage(), cleanupHttpClient())
        awaitLoaded(repo)

        repo.clearNoteCache()
        awaitUntil { iconA !in storage.images && iconB !in storage.images }
        assertTrue(avatar in storage.images)
    }
}

private fun zzzRecord(id: String, itemId: String) = GachaRecord(
    id = id,
    gachaType = "2",
    itemId = itemId,
    name = null,
    rankType = 5,
    time = "2026-01-01 00:00:00",
)

private fun cleanupProfile(id: String, uid: String, avatarUrl: String) = Profile(
    id = id,
    game = Game.GENSHIN,
    uid = uid,
    server = "cn_gf01",
    name = id,
    cookie = "",
    avatarUrl = avatarUrl,
)

private fun cleanupHttpClient(): HttpClient = CleanupFakeHttpClient { _, _, _ ->
    HttpResult(400, "offline test")
}

private class CleanupFakeHttpClient(
    private val handler: (url: String, headers: Map<String, String>, body: String?) -> HttpResult,
) : HttpClient() {
    override suspend fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
    ): HttpResult = handler(url, headers, body)
}

private class CleanupSettingsStorage : SettingsStorage {
    private var settings = AppSettings()
    override fun load(): AppSettings = settings
    override fun save(settings: AppSettings) {
        this.settings = settings
    }
    override fun deviceId(): String = "test-device"
}

private class CleanupTestStorage : WishStorage {
    var profiles: MutableList<Profile> = mutableListOf()
    var gachaProfiles: MutableList<GachaProfile> = mutableListOf()
    val cachedNotes: MutableMap<String, CachedNote> = mutableMapOf()
    val images: MutableMap<String, CachedImageData> = mutableMapOf()

    override suspend fun loadProfiles(): List<Profile> = profiles.toList()
    override suspend fun replaceProfiles(profiles: List<Profile>) {
        this.profiles = profiles.toMutableList()
    }
    override suspend fun deleteProfile(profileId: String) {
        profiles.removeAll { it.id == profileId }
    }

    override suspend fun loadGachaProfiles(): List<GachaProfile> = gachaProfiles.toList()
    override suspend fun replaceGachaProfiles(profiles: List<GachaProfile>) {
        gachaProfiles = profiles.toMutableList()
    }

    override suspend fun loadCachedNotes(): Map<String, CachedNote> = cachedNotes.toMap()
    override suspend fun saveCachedNote(profileId: String, note: CachedNote) {
        cachedNotes[profileId] = note
    }
    override suspend fun deleteCachedNote(profileId: String) {
        cachedNotes.remove(profileId)
    }
    override suspend fun clearCachedNotes() {
        cachedNotes.clear()
    }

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

private suspend fun awaitLoaded(repo: WishRepository) {
    withContext(Dispatchers.Default) {
        withTimeout(5_000) {
            while (!repo.loaded.value) delay(20)
        }
    }
}

private suspend fun awaitUntil(condition: () -> Boolean) {
    withContext(Dispatchers.Default) {
        withTimeout(5_000) {
            while (!condition()) delay(20)
        }
    }
}
