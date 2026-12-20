package com.mt.wish.data.net

import com.mt.wish.data.model.Game
import com.mt.wish.data.model.InGameEvent
import com.mt.wish.data.model.InGameEventParser
import com.mt.wish.platform.nowMillis

/** CN official announcement feeds (version activities) for 原神 / 星铁 / 绝区零. */
class InGameEventApi(
    private val http: HttpClient,
) {
    suspend fun fetchAll(now: Long = nowMillis()): List<InGameEvent> {
        val events = mutableListOf<InGameEvent>()
        var firstFailure: Throwable? = null
        for (game in Game.entries) {
            runCatching { fetchGame(game, now) }
                .onSuccess { events += it }
                .onFailure { if (firstFailure == null) firstFailure = it }
        }
        if (events.isEmpty()) firstFailure?.let { throw it }
        return events.sortedWith(compareBy<InGameEvent> { it.endAtMillis ?: Long.MAX_VALUE }.thenBy { it.id })
    }

    suspend fun fetchGame(game: Game, now: Long = nowMillis()): List<InGameEvent> {
        val (host, biz, gameParam, server) = when (game) {
            Game.GENSHIN -> FeedTarget("hk4e-api.mihoyo.com", "hk4e_cn", "hk4e", "cn_gf01")
            Game.STAR_RAIL -> FeedTarget("hkrpg-api.mihoyo.com", "hkrpg_cn", "hkrpg", "prod_gf_cn")
            Game.ZENLESS -> FeedTarget("announcement-api.mihoyo.com", "nap_cn", "nap", "prod_gf_cn")
        }
        val query = "game=$gameParam&game_biz=$biz&lang=zh-cn&bundle_id=$biz&level=1&platform=pc&region=$server&uid=114514"
        val base = "https://$host/common/$biz/announcement/api"
        val content = http.execute("GET", "$base/getAnnContent?$query", headers)
        val meta = http.execute("GET", "$base/getAnnList?$query", headers)
        if (content.code !in 200..299 || meta.code !in 200..299) {
            throw IllegalStateException("活动资讯请求失败（HTTP ${content.code}/${meta.code}）")
        }
        return InGameEventParser.summarize(game, content.body, meta.body, now)
    }

    private data class FeedTarget(val host: String, val biz: String, val game: String, val server: String)

    private companion object {
        val headers = mapOf(
            "Accept" to "application/json, text/plain, */*",
            "User-Agent" to "Mozilla/5.0 (Linux; Android 12) Mobile miHoYoBBS/2.119.0",
            "x-rpc-language" to "zh-cn",
        )
    }
}
