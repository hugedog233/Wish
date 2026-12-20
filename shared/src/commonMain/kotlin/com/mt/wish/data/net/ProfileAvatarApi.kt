package com.mt.wish.data.net

import com.mt.wish.data.model.Game
import com.mt.wish.data.model.ProfileAvatarParser
import com.mt.wish.resources.Res
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Resolves account avatars through the CN profile mirrors. */
class ProfileAvatarApi(
    private val http: HttpClient = HttpClient(),
) {
    private val iconCacheMutex = Mutex()
    private val iconCache = mutableMapOf<String, Map<String, String>>()
    suspend fun fetchMirrorAvatarUrl(game: Game, uid: String): String? = when (game) {
        Game.GENSHIN -> {
            val body = fetch("https://profile.microgg.cn/api/uid/$uid?lang=zh-cn") ?: return null
            val icons = loadIcons("files/avatar/gi_pfps.json", "iconPath")
            ProfileAvatarParser.parseGenshinMirror(body, icons)
        }

        Game.STAR_RAIL -> {
            val body = fetch("https://api.mihomo.me/sr_info/$uid?is_force_update=true") ?: return null
            val icons = loadIcons("files/avatar/hsr_avatars.json", "Icon")
            ProfileAvatarParser.parseStarRailMirror(body, icons)
        }

        Game.ZENLESS -> null
    }

    private suspend fun fetch(url: String): String? {
        val response = runCatching {
            http.execute(
                method = "GET",
                url = url,
                headers = mapOf(
                    "Accept" to "application/json",
                    "User-Agent" to "Mozilla/5.0 (Linux; Android 12) Mobile miHoYoBBS/2.119.0",
                ),
            )
        }.getOrNull() ?: return null
        if (response.code !in 200..299) return null
        return response.body.takeIf { it.isNotBlank() }
    }

    private suspend fun loadIcons(path: String, field: String): Map<String, String> =
        iconCacheMutex.withLock {
            iconCache[path] ?: runCatching {
                val bytes = Res.readBytes(path)
                ProfileAvatarParser.parseIconMap(bytes.decodeToString(), field)
            }.getOrNull()?.takeIf { it.isNotEmpty() }?.also { iconCache[path] = it }
                ?: emptyMap()
        }
}
