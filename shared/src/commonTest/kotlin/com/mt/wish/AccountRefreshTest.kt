package com.mt.wish

import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.AppSettings
import com.mt.wish.data.model.CachedNote
import com.mt.wish.data.model.FetchedAccount
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.GachaProfile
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AccountRefreshTest {
    @Test
    fun refreshProfileRoleUpdatesOnlyCurrentProfile() = runTest {
        val cookie = "mid=MID1;stoken=STOKEN;stuid=10001;"
        val http = RefreshFakeHttpClient { url, _, _ ->
            if (url.endsWith("/binding/api/getUserGameRolesByStoken")) {
                HttpResult(
                    200,
                    """{"retcode":0,"message":"OK","data":{"list":[
                      {"game_biz":"hk4e_cn","game_uid":"100000001","nickname":"新昵称","level":"60","region":"cn_gf01"},
                      {"game_biz":"hkrpg_cn","game_uid":"100000002","nickname":"开拓者","level":70,"region":"prod_gf_cn"},
                      {"game_biz":"nap_cn","game_uid":"100000003","nickname":"绳匠","level":40,"region":"prod_gf_cn"}
                    ]}}""",
                )
            } else {
                HttpResult(400, "offline test")
            }
        }
        val repo = WishRepository(
            storage = InMemoryWishStorage(),
            settingsStorage = InMemorySettingsStorage(),
            http = http,
        )
        awaitLoaded(repo)
        repo.saveProfile(giProfile(cookie))
        repo.saveProfile(starRailProfile(cookie))

        var result: Result<Profile>? = null
        repo.refreshProfileRole(repo.profiles.value.first { it.id == "gi-existing" }) { result = it }
        awaitCallback { result != null }

        assertTrue(result?.isSuccess == true)
        val profiles = repo.profiles.value
        assertEquals(2, profiles.size)
        assertEquals("旧备注", profiles.first { it.id == "gi-existing" }.name)
        assertEquals("星铁备注", profiles.first { it.id == "sr-existing" }.name)
        assertTrue(profiles.none { it.game == Game.ZENLESS })
    }

    @Test
    fun refreshProfileRoleFailsWhenRoleIsMissing() = runTest {
        val cookie = "mid=MID1;stoken=STOKEN;stuid=10001;"
        val http = RefreshFakeHttpClient { url, _, _ ->
            if (url.endsWith("/binding/api/getUserGameRolesByStoken")) {
                HttpResult(
                    200,
                    """{"retcode":0,"message":"OK","data":{"list":[
                      {"game_biz":"hkrpg_cn","game_uid":"100000002","nickname":"开拓者","level":70,"region":"prod_gf_cn"}
                    ]}}""",
                )
            } else {
                HttpResult(400, "offline test")
            }
        }
        val repo = WishRepository(
            storage = InMemoryWishStorage(),
            settingsStorage = InMemorySettingsStorage(),
            http = http,
        )
        awaitLoaded(repo)
        repo.saveProfile(giProfile(cookie))

        var result: Result<Profile>? = null
        repo.refreshProfileRole(repo.profiles.value.single()) { result = it }
        awaitCallback { result != null }

        assertTrue(result?.isFailure == true)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("未找到"))
        assertEquals(1, repo.profiles.value.size)
    }

    @Test
    fun reloginProfileUpdatesOnlyMatchingProfile() = runTest {
        val oldCookie = "mid=MID1;stoken=OLD;stuid=10001;"
        val newCookie = "mid=MID1;stoken=NEW;stuid=10001;"
        val http = rolesHttpClient()
        val repo = WishRepository(
            storage = InMemoryWishStorage(),
            settingsStorage = InMemorySettingsStorage(),
            http = http,
        )
        awaitLoaded(repo)
        repo.saveProfile(giProfile(oldCookie))
        repo.saveProfile(starRailProfile(oldCookie))

        repo.reloginProfile(
            profile = repo.profiles.value.first { it.id == "gi-existing" },
            cookie = newCookie,
            deviceId = "device-2",
            deviceFingerprint = "fp-new",
        )

        val profiles = repo.profiles.value
        assertEquals(2, profiles.size)
        val renewed = profiles.first { it.id == "gi-existing" }
        assertEquals(newCookie, renewed.cookie)
        assertEquals("device-2", renewed.deviceId)
        assertEquals("fp-new", renewed.deviceFingerprint)
        val untouched = profiles.first { it.id == "sr-existing" }
        assertEquals(oldCookie, untouched.cookie)
        assertEquals("fp-old", untouched.deviceFingerprint)
    }

    @Test
    fun reloginProfileRejectsAccountWithoutCurrentRole() = runTest {
        val cookie = "mid=MID1;stoken=NEW;stuid=10001;"
        val repo = WishRepository(
            storage = InMemoryWishStorage(),
            settingsStorage = InMemorySettingsStorage(),
            http = rolesHttpClient(),
        )
        awaitLoaded(repo)
        repo.saveProfile(
            Profile(
                id = "gi-existing",
                game = Game.GENSHIN,
                uid = "999999999",
                server = "cn_gf01",
                name = "旧备注",
                cookie = "mid=MID1;stoken=OLD;stuid=10001;",
                deviceId = "device-1",
            ),
        )

        assertFailsWith<IllegalStateException> {
            repo.reloginProfile(
                profile = repo.profiles.value.single(),
                cookie = cookie,
                deviceId = "device-1",
                deviceFingerprint = "fp-new",
            )
        }
        assertEquals(1, repo.profiles.value.size)
    }

    @Test
    fun refreshProfileAvatarStoresOfficialIconUrl() = runTest {
        val avatarUrl = "https://act-webstatic.mihoyo.com/hk4e/avatar.png"
        val requestedUrls = kotlinx.coroutines.flow.MutableStateFlow<List<String>>(emptyList())
        val http = RefreshFakeHttpClient { url, _, _ ->
            requestedUrls.value = requestedUrls.value + url
            if (url.contains("/game_record/app/genshin/api/index")) {
                HttpResult(
                    200,
                    """{"retcode":0,"message":"OK","data":{"cur_head_icon_url":"$avatarUrl"}}""",
                )
            } else {
                HttpResult(400, "offline test")
            }
        }
        val repo = WishRepository(
            storage = InMemoryWishStorage(),
            settingsStorage = InMemorySettingsStorage(),
            http = http,
        )
        awaitLoaded(repo)
        repo.saveProfile(giProfile("mid=MID1;stoken=STOKEN;stuid=10001;"))
        repo.refreshProfileAvatar(repo.profiles.value.single())
        awaitCallback { repo.profiles.value.single().avatarUrl == avatarUrl }
        assertEquals(avatarUrl, repo.profiles.value.single().avatarUrl)
        assertTrue(requestedUrls.value.none { it.contains("microgg.cn") || it.contains("mihomo.me") })
    }

    @Test
    fun refreshProfileAvatarSkipsRetryDuringFailureCooldown() = runTest {
        val calls = MutableStateFlow(0)
        val http = RefreshFakeHttpClient { url, _, _ ->
            if (url.contains("/game_record/app/genshin/api/index") || url.contains("profile.microgg.cn")) {
                calls.update { it + 1 }
            }
            HttpResult(400, "offline test")
        }
        val repo = WishRepository(
            storage = InMemoryWishStorage(),
            settingsStorage = InMemorySettingsStorage(),
            http = http,
        )
        awaitLoaded(repo)
        repo.saveProfile(giProfile("mid=MID1;stoken=STOKEN;stuid=10001;"))
        repo.refreshProfileAvatar(repo.profiles.value.single())
        awaitCallback { calls.value >= 2 }
        withContext(Dispatchers.Default) { delay(100) }

        repo.refreshProfileAvatar(repo.profiles.value.single())
        withContext(Dispatchers.Default) { delay(100) }
        assertEquals(2, calls.value)

        repo.refreshProfileAvatar(repo.profiles.value.single(), force = true)
        awaitCallback { calls.value >= 4 }
    }

    @Test
    fun addProfileFromRoleSavesOnlySelectedRole() = runTest {
        val repo = WishRepository(
            storage = InMemoryWishStorage(),
            settingsStorage = InMemorySettingsStorage(),
            http = RefreshFakeHttpClient { _, _, _ -> HttpResult(400, "offline test") },
        )
        awaitLoaded(repo)
        val selected = FetchedAccount(
            game = Game.STAR_RAIL,
            uid = "100000002",
            nickname = "开拓者",
            server = "prod_gf_cn",
        )
        val saved = repo.addProfileFromRole(
            role = selected,
            cookie = "mid=MID1;stoken=NEW;stuid=10001;",
            deviceId = "device-1",
            deviceFingerprint = "fp-new",
        )

        assertEquals(1, repo.profiles.value.size)
        assertEquals(Game.STAR_RAIL, saved.game)
        assertEquals("100000002", saved.uid)
        assertEquals("prod_gf_cn", saved.server)
        assertEquals("fp-new", saved.deviceFingerprint)
    }

    @Test
    fun addProfilesFromRolesSavesAllSelectedRoles() = runTest {
        val repo = WishRepository(
            storage = InMemoryWishStorage(),
            settingsStorage = InMemorySettingsStorage(),
            http = RefreshFakeHttpClient { _, _, _ -> HttpResult(400, "offline test") },
        )
        awaitLoaded(repo)
        val selected = listOf(
            FetchedAccount(
                game = Game.GENSHIN,
                uid = "100000001",
                nickname = "旅行者",
                server = "cn_gf01",
            ),
            FetchedAccount(
                game = Game.STAR_RAIL,
                uid = "100000002",
                nickname = "开拓者",
                server = "prod_gf_cn",
            ),
        )
        val saved = repo.addProfilesFromRoles(
            roles = selected,
            cookie = "mid=MID1;stoken=NEW;stuid=10001;",
            deviceId = "device-1",
        )

        assertEquals(2, saved.size)
        assertEquals(
            setOf(Game.GENSHIN to "100000001", Game.STAR_RAIL to "100000002"),
            repo.profiles.value.map { it.game to it.uid }.toSet(),
        )
    }
}

private fun giProfile(cookie: String) = Profile(
    id = "gi-existing",
    game = Game.GENSHIN,
    uid = "100000001",
    server = "cn_gf01",
    name = "旧备注",
    cookie = cookie,
    deviceId = "device-1",
    deviceFingerprint = "fp-old",
)

private fun starRailProfile(cookie: String) = Profile(
    id = "sr-existing",
    game = Game.STAR_RAIL,
    uid = "100000002",
    server = "prod_gf_cn",
    name = "星铁备注",
    cookie = cookie,
    deviceId = "device-1",
    deviceFingerprint = "fp-old",
)

private fun rolesHttpClient(): RefreshFakeHttpClient = RefreshFakeHttpClient { url, _, _ ->
    if (url.endsWith("/binding/api/getUserGameRolesByStoken")) {
        HttpResult(
            200,
            """{"retcode":0,"message":"OK","data":{"list":[
              {"game_biz":"hk4e_cn","game_uid":"100000001","nickname":"旅行者","level":"60","region":"cn_gf01"},
              {"game_biz":"hkrpg_cn","game_uid":"100000002","nickname":"开拓者","level":70,"region":"prod_gf_cn"}
            ]}}""",
        )
    } else {
        HttpResult(400, "offline test")
    }
}

private suspend fun awaitLoaded(repo: WishRepository) {
    withContext(Dispatchers.Default) {
        withTimeout(5_000) {
            while (!repo.loaded.value) delay(20)
        }
    }
}

private suspend fun awaitCallback(condition: () -> Boolean) {
    withContext(Dispatchers.Default) {
        withTimeout(5_000) {
            while (!condition()) delay(20)
        }
    }
}

private class RefreshFakeHttpClient(
    private val handler: (url: String, headers: Map<String, String>, body: String?) -> HttpResult,
) : HttpClient() {
    override suspend fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
    ): HttpResult = handler(url, headers, body)
}

private class InMemorySettingsStorage : SettingsStorage {
    private var settings = AppSettings()
    override fun load(): AppSettings = settings
    override fun save(settings: AppSettings) {
        this.settings = settings
    }
    override fun deviceId(): String = "test-device"
}

private class InMemoryWishStorage : WishStorage {
    private var profiles: List<Profile> = emptyList()
    override suspend fun loadProfiles(): List<Profile> = profiles
    override suspend fun replaceProfiles(profiles: List<Profile>) {
        this.profiles = profiles
    }
    override suspend fun deleteProfile(profileId: String) {
        profiles = profiles.filterNot { it.id == profileId }
    }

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
    override suspend fun loadCachedImage(url: String): CachedImageData? = null
    override suspend fun saveCachedImage(url: String, bytes: ByteArray, fetchedAt: Long) = Unit
    override suspend fun deleteCachedImages(urls: Collection<String>) = Unit
    override suspend fun clearAllCachedImages() = Unit
}
