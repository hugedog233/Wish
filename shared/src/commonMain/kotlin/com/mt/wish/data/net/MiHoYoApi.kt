package com.mt.wish.data.net

import com.mt.wish.data.model.DailyNote
import com.mt.wish.data.model.DailyNoteParser
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.MiHoYoApiException
import com.mt.wish.data.model.Profile
import com.mt.wish.data.model.ProfileAvatarParser
import com.mt.wish.platform.randomUuid

/**
 * 国服米游社实时便笺 API。
 *
 * 先请求完整记录接口；失败时如果 Cookie 含 `stoken=` 则回退到米游社 Widget 接口。
 */
class MiHoYoApi(
    private val http: HttpClient = HttpClient(),
    private val deviceIdProvider: () -> String = { randomUuid() },
) {
    data class FetchResult(val note: DailyNote, val rawJson: String)

    suspend fun fetchDailyNote(profile: Profile): FetchResult {
        if (profile.cookie.isBlank()) {
            throw MiHoYoApiException(-101, "该账号尚未登录，请先使用米游社 App 扫码登录")
        }
        val firstError: Exception
        try {
            return fetchFull(profile)
        } catch (e: Exception) {
            firstError = e
            if (!profile.cookie.contains("stoken=")) throw e
        }
        try {
            return fetchWidget(profile)
        } catch (_: Exception) {
            throw firstError
        }
    }

    private suspend fun fetchFull(profile: Profile): FetchResult {
        val endpoint = when (profile.game) {
            Game.GENSHIN -> Endpoint(
                path = "/game_record/app/genshin/api/dailyNote",
                source = "full",
            )

            Game.STAR_RAIL -> Endpoint(
                path = "/game_record/app/hkrpg/api/note",
                source = "full",
            )

            Game.ZENLESS -> Endpoint(
                path = "/event/game_record_zzz/api/zzz/note",
                source = "full",
            )
        }
        return requestNote(profile, endpoint, withRoleQuery = true)
    }

    private suspend fun fetchWidget(profile: Profile): FetchResult {
        val endpoint = when (profile.game) {
            Game.GENSHIN -> Endpoint(
                path = "/game_record/app/genshin/aapi/widget/v2",
                source = "widget",
            )

            Game.STAR_RAIL -> Endpoint(
                path = "/game_record/app/hkrpg/aapi/widget",
                source = "widget",
            )

            Game.ZENLESS -> Endpoint(
                path = "/event/game_record_zzz/api/zzz/widget",
                source = "widget",
            )
        }
        return requestNote(profile, endpoint, withRoleQuery = false)
    }

    private data class Endpoint(val path: String, val source: String)

    /** Fetches the role card avatar URL from the official CN game-record index endpoint. */
    suspend fun fetchProfileAvatarUrl(profile: Profile): String? {
        if (profile.cookie.isBlank()) return null
        val path = when (profile.game) {
            Game.GENSHIN -> "/game_record/app/genshin/api/index"
            Game.STAR_RAIL -> "/game_record/app/hkrpg/api/index"
            Game.ZENLESS -> "/event/game_record_zzz/api/zzz/index"
        }
        val query = if (profile.game == Game.GENSHIN) {
            listOf(
                "avatar_list_type" to "1",
                "server" to profile.server,
                "role_id" to profile.uid,
            )
        } else {
            listOf("server" to profile.server, "role_id" to profile.uid)
        }
        val encodedQuery = UrlCodec.buildQuery(query)
        val url = "https://api-takumi-record.mihoyo.com$path?$encodedQuery"
        val response = http.execute("GET", url, recordHeaders(profile, encodedQuery))
        if (response.code !in 200..299) {
            throw MiHoYoApiException(response.code, "HTTP ${response.code}：请求失败")
        }
        return ProfileAvatarParser.parse(response.body)
    }

    private suspend fun requestNote(
        profile: Profile,
        endpoint: Endpoint,
        withRoleQuery: Boolean,
    ): FetchResult {
        val query = if (withRoleQuery) {
            listOf("role_id" to profile.uid, "server" to profile.server)
        } else {
            emptyList()
        }
        val encodedQuery = UrlCodec.buildQuery(query)
        val url = "https://api-takumi-record.mihoyo.com${endpoint.path}" +
            if (encodedQuery.isEmpty()) "" else "?$encodedQuery"
        val headers = recordHeaders(
            profile = profile,
            encodedQuery = encodedQuery,
            widget = endpoint.source == "widget",
        )

        val response = http.execute("GET", url, headers)
        if (response.code !in 200..299) {
            throw MiHoYoApiException(response.code, "HTTP ${response.code}：请求失败")
        }
        val data = DailyNoteParser.parseResponse(response.body)
        val note = DailyNoteParser.parseDailyNote(profile.game, data, source = endpoint.source)
        return FetchResult(note = note, rawJson = response.body)
    }

    private fun recordHeaders(
        profile: Profile,
        encodedQuery: String,
        widget: Boolean = false,
    ): Map<String, String> = buildMap {
        val signedQuery = encodedQuery
            .split('&')
            .filter { it.isNotEmpty() }
            .sorted()
            .joinToString("&")
        put("DS", Signer.generateDs(signedQuery))
        put("Accept", "application/json, text/plain, */*")
        put("Accept-Language", "zh-CN,zh-Hans;q=0.9")
        put("Referer", "https://webstatic.mihoyo.com")
        put("Origin", "https://webstatic.mihoyo.com")
        put("x-requested-with", "com.mihoyo.hyperion")
        put("x-rpc-app_version", "2.40.1")
        put("x-rpc-client_type", "5")
        put("x-rpc-page", "3.1.3_#/rpg")
        put("x-rpc-language", "zh-cn")
        put("x-rpc-device_id", profile.deviceId.ifBlank { deviceIdProvider() })
        put("Cookie", profile.cookie)
        if (widget) {
            put("User-Agent", "WidgetExtension/434 CFNetwork/1492.0.1 Darwin/23.3.0")
        } else {
            put(
                "User-Agent",
                "Mozilla/5.0 (iPhone; CPU iPhone OS 17_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) miHoYoBBS/2.40.1",
            )
        }
        if (profile.deviceFingerprint.isNotBlank()) {
            put("x-rpc-device_fp", profile.deviceFingerprint)
        }
    }
}
