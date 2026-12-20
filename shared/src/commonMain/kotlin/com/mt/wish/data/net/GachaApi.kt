package com.mt.wish.data.net

import com.mt.wish.data.model.GachaArchive
import com.mt.wish.data.model.GachaPools
import com.mt.wish.data.model.GachaRecord
import com.mt.wish.data.model.GachaTime
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.UgcGachaMeta
import com.mt.wish.data.model.int
import com.mt.wish.data.model.jsonObjectOrNull
import com.mt.wish.data.model.str
import com.mt.wish.platform.nowMillis
import com.mt.wish.platform.randomUuid
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random

enum class GachaFetchRange(val hours: Int, val label: String) {
    ALL(0, "全部可用记录"),
    RECENT_72_HOURS(72, "最近 72 小时"),
    RECENT_WEEK(168, "最近一周"),
    RECENT_30_DAYS(720, "最近 30 天"),
    RECENT_60_DAYS(1440, "最近 60 天"),
    ;

    val isUnlimited: Boolean get() = this == ALL
}

data class GachaFetchOptions(
    val chosenPools: Set<String> = emptySet(),
    val range: GachaFetchRange = GachaFetchRange.ALL,
    val overrideDuplicates: Boolean = false,
)

/**
 * Fetches gacha history from a user-supplied wish-history URL using paginated pool requests.
 */
class GachaApi(
    private val http: HttpClient = HttpClient(),
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Fetched(
        val game: Game,
        val uid: String?,
        val records: List<GachaRecord>,
        val poolsFetched: Int,
        val pagesFetched: Int,
        val currentPity: Map<String, Int> = emptyMap(),
    )

    companion object {
        private val CN_SERVERS = setOf("cn_gf01", "cn_qd01", "prod_gf_cn", "prod_qd_cn")

        fun detectGame(url: String): Game? {
            val lower = url.lowercase()
            return when {
                lower.contains("game_biz=nap") || lower.contains("public-operation-nap") ||
                    lower.contains("/nap/") || lower.contains("aki-game") -> Game.ZENLESS
                lower.contains("game_biz=hk4e") || lower.contains("hk4e") -> Game.GENSHIN
                lower.contains("game_biz=hkrpg") || lower.contains("hkrpg") ||
                    lower.contains("/common/gacha_record/api/getgachalog") ||
                    lower.contains("/common/gacha_record/api/getldgachalog") -> Game.STAR_RAIL
                lower.contains("gacha_info/api/getgachalog") -> Game.GENSHIN
                else -> null
            }
        }

        fun detectArchive(url: String): GachaArchive? {
            val lower = url.lowercase()
            return if (
                lower.contains("getbeyondgachalog") ||
                lower.contains("e20250716gacha") ||
                (lower.contains("getbeyondgacha") && lower.contains("authkey"))
            ) {
                GachaArchive.GENSHIN_UGC
            } else {
                null
            }
        }

        fun detectTarget(url: String): Pair<Game, GachaArchive>? {
            if (detectArchive(url) == GachaArchive.GENSHIN_UGC) {
                return Game.GENSHIN to GachaArchive.GENSHIN_UGC
            }
            return detectGame(url)?.let { it to GachaArchive.MAIN }
        }

        /** User-facing pool options; GI's 301 and 400 are merged into one row. */
        fun validPoolCodes(game: Game, archive: GachaArchive = GachaArchive.MAIN): List<String> =
            if (archive == GachaArchive.GENSHIN_UGC) {
                listOf("1000", "2000")
            } else {
                when (game) {
                    Game.GENSHIN -> listOf("301", "500", "302", "200", "100")
                    Game.STAR_RAIL -> listOf("11", "12", "1", "2", "21", "22")
                    Game.ZENLESS -> listOf("2", "3", "5", "1")
                }
            }

        /** API gacha_type codes fetched for one user-facing pool option. */
        fun apiPoolCodes(
            game: Game,
            optionCode: String,
            archive: GachaArchive = GachaArchive.MAIN,
        ): List<String> = when {
            archive == GachaArchive.GENSHIN_UGC -> listOf(optionCode)
            game == Game.GENSHIN && optionCode == "301" -> listOf("301", "400")
            else -> listOf(optionCode)
        }

        fun poolDisplayName(
            game: Game,
            code: String,
            archive: GachaArchive = GachaArchive.MAIN,
        ): String = if (archive == GachaArchive.GENSHIN_UGC) {
            GachaPools.poolLabel(game, code, archive)
        } else {
            when (game) {
                Game.GENSHIN -> when (code) {
                    "301", "400" -> "角色活动祈愿"
                    "302" -> "武器活动祈愿"
                    "500" -> "集录祈愿&溯光祈愿"
                    "200" -> "常驻祈愿"
                    "100" -> "初行者推荐祈愿"
                    else -> GachaPools.poolLabel(game, code)
                }

                Game.STAR_RAIL -> when (code) {
                    "11" -> "角色活动跃迁"
                    "12" -> "光锥活动跃迁"
                    "21" -> "联动角色跃迁"
                    "22" -> "联动光锥跃迁"
                    "1" -> "群星跃迁"
                    "2" -> "始发跃迁"
                    else -> GachaPools.poolLabel(game, code)
                }

                Game.ZENLESS -> GachaPools.poolLabel(game, code)
            }
        }
    }

    suspend fun fetchFromUrl(
        url: String,
        game: Game,
        options: GachaFetchOptions = GachaFetchOptions(),
        onProgress: (String) -> Unit = {},
        archive: GachaArchive = GachaArchive.MAIN,
    ): Fetched {
        val isUgc = archive == GachaArchive.GENSHIN_UGC
        val inputText = if (isUgc) url.trim().substringBefore('#') else url.trim()
        val parsedInput = UrlCodec.parseUrl(inputText)
            ?: throw IllegalArgumentException("抽卡链接格式不正确")
        val lowerUrl = inputText.lowercase()
        val validDomain = if (isUgc) {
            lowerUrl.contains("getbeyondgachalog") ||
                lowerUrl.contains("e20250716gacha")
        } else {
            lowerUrl.contains("api/getgachalog") ||
                lowerUrl.contains("api/getldgachalog") ||
                (lowerUrl.contains("aki-game") && lowerUrl.contains("gacha")) ||
                Regex("""/event/e.*?gacha-v.*?/index\.html""").containsMatchIn(lowerUrl)
        }
        if (!validDomain) {
            throw IllegalArgumentException(
                if (isUgc) "链接不是有效的千星奇域颂愿记录网址" else "链接不是有效的祈愿历史记录网址",
            )
        }
        val authkey = UrlCodec.queryParam(parsedInput.query, "authkey")
            ?: throw IllegalArgumentException("抽卡链接缺少 authkey 参数")
        val authkeyVer = UrlCodec.queryParam(parsedInput.query, "authkey_ver")
            ?: if (isUgc) "1" else throw IllegalArgumentException("抽卡链接缺少 authkey_ver 参数")
        val signType = UrlCodec.queryParam(parsedInput.query, "sign_type")
            ?: if (isUgc) "2" else throw IllegalArgumentException("抽卡链接缺少 sign_type 参数")
        val region = UrlCodec.queryParam(parsedInput.query, "region")
        if (!isUgc) {
            if (region == null) throw IllegalArgumentException("抽卡链接缺少 region 参数")
            if (region !in CN_SERVERS) {
                throw IllegalArgumentException("不支持或无法识别的国服区域：$region")
            }
        } else if (region != null && region !in CN_SERVERS) {
            throw IllegalArgumentException("不支持或无法识别的国服区域：$region")
        }
        val regionValue = region.orEmpty()

        val allKnownPools = validPoolCodes(game, archive)
        val normalizedChosen = if (options.chosenPools.isEmpty()) {
            allKnownPools
        } else {
            val set = options.chosenPools.toMutableSet()
            if (game == Game.GENSHIN && !isUgc && "400" in set) set += "301"
            allKnownPools.filter { it in set }
        }
        if (normalizedChosen.isEmpty()) throw IllegalArgumentException("请至少选择一个卡池")

        val host = if (isUgc) "public-operation-hk4e.mihoyo.com" else when (game) {
            Game.GENSHIN -> "public-operation-hk4e.mihoyo.com"
            Game.STAR_RAIL -> "public-operation-hkrpg.mihoyo.com"
            Game.ZENLESS -> "public-operation-nap.mihoyo.com"
        }
        val basePath = when {
            isUgc -> "/gacha_info/api/getBeyondGachaLog"
            game == Game.GENSHIN -> "/gacha_info/api/getGachaLog"
            else -> "/common/gacha_record/api/getGachaLog"
        }
        val zenlessBaseQuery = if (game == Game.ZENLESS && !isUgc) {
            parsedInput.query.filterNot { (key, _) ->
                key == "page" || key == "size" || key == "real_gacha_type" || key == "end_id"
            }
        } else {
            emptyList()
        }
        val ugcBaseQuery = if (isUgc) {
            parsedInput.query.filterNot { (key, _) ->
                key == "page" || key == "size" || key == "end_id" || key == "gacha_type" ||
                    key == "op_gacha_type" || key == "real_gacha_type" || key == "default_gacha_type"
            }.toMutableList().apply {
                if (none { it.first == "auth_appid" }) add("auth_appid" to "webview_gacha")
                if (none { it.first == "lang" }) add("lang" to "zh-cn")
            }
        } else {
            emptyList()
        }
        val all = mutableListOf<GachaRecord>()
        var uid: String? = null
        val seenIds = mutableSetOf<String>()
        var pagesFetched = 0
        var poolsFetched = 0
        val cutoff = if (options.range.isUnlimited) {
            Long.MIN_VALUE
        } else {
            nowMillis() - options.range.hours * 3_600_000L
        }

        var requestsMade = 0
        for (optionPool in normalizedChosen) {
            val apiPools = apiPoolCodes(game, optionPool, archive)
            for (pool in apiPools) {
                val path = if (!isUgc && game == Game.STAR_RAIL && (pool == "21" || pool == "22")) {
                    basePath.replace("getGachaLog", "getLdGachaLog")
                } else {
                    basePath
                }
                onProgress("正在获取 ${poolDisplayName(game, optionPool, archive)}…")
                var endId = "0"
                var page = 1
                var stopPool = false
                while (!stopPool && page <= 500) {
                    // Keep a human-ish interval between requests; the 650–1000ms window is
                    // compensated by explicit rate-limit backoff.
                    if (requestsMade > 0) {
                        delay(650L + Random.nextLong(350L))
                    }
                    requestsMade += 1
                    val query = if (isUgc) {
                        buildList {
                            addAll(ugcBaseQuery)
                            add("gacha_type" to pool)
                            add("page" to page.toString())
                            add("size" to "5")
                            add("end_id" to endId)
                        }
                    } else if (game == Game.ZENLESS) {
                        buildList {
                            addAll(zenlessBaseQuery)
                            add("real_gacha_type" to pool)
                            add("page" to page.toString())
                            add("size" to "20")
                            add("end_id" to endId)
                        }
                    } else {
                        buildList {
                            add("authkey_ver" to authkeyVer)
                            add("sign_type" to signType)
                            add("auth_appid" to "webview_gacha")
                            add("win_mode" to "fullscreen")
                            add("timestamp" to (nowMillis() / 1000).toString())
                            add("region" to regionValue)
                            add("default_gacha_type" to normalizedChosen.first())
                            add("lang" to "zh-cn")
                            add("game_biz" to gameBiz(game))
                            add("os_system" to "Android 12")
                            add("device_model" to "Android")
                            add("plat_type" to "android")
                            add("page" to page.toString())
                            add("size" to "20")
                            add("gacha_type" to pool)
                            add("real_gacha_type" to pool)
                            add("end_id" to endId)
                            add("authkey" to authkey)
                        }
                    }
                    val pageUrl = "https://$host$path?${UrlCodec.buildQuery(query)}"
                    var root: JsonObject? = null
                    var retryCount = 0
                    while (root == null) {
                        val response = http.execute(
                            method = "GET",
                            url = pageUrl,
                            headers = mapOf(
                                "User-Agent" to "Mozilla/5.0 (Linux; Android 12) Mobile miHoYoBBS/2.119.0",
                                "x-rpc-language" to "zh-cn",
                            ),
                        )
                        if (response.code == 429 || response.code in 500..599) {
                            if (retryCount >= 4) {
                                throw IllegalStateException("HTTP ${response.code}：获取抽卡记录失败")
                            }
                            val waitMs = 2_000L * (retryCount + 1)
                            onProgress("请求过于频繁，等待 ${waitMs / 1000} 秒后重试…")
                            delay(waitMs)
                            retryCount += 1
                            continue
                        }
                        if (response.code !in 200..299) {
                            throw IllegalStateException("HTTP ${response.code}：获取抽卡记录失败")
                        }
                        val parsed = json.parseToJsonElement(response.body).jsonObject
                        val retcode = parsed.int("retcode") ?: -1
                        if (retcode == 0) {
                            root = parsed
                            break
                        }
                        val message = parsed.str("message").orEmpty()
                        val rateLimited = retcode == -110 || retcode == 1014 ||
                            message.contains("frequently", ignoreCase = true) ||
                            message.contains("too many", ignoreCase = true) ||
                            message.contains("频繁") ||
                            message.contains("过快")
                        if (rateLimited && retryCount < 4) {
                            val waitMs = 2_500L * (retryCount + 1)
                            onProgress("触发频率限制，等待 ${waitMs / 1000} 秒后重试…")
                            delay(waitMs)
                            retryCount += 1
                            continue
                        }
                        val hint = when (retcode) {
                            -101, 10001, 10101 -> "authkey 已过期或无效，请重新复制抽卡链接"
                            1034 -> "触发了验证码，请稍后重试"
                            else -> if (message.isNotBlank()) "请求失败（$retcode）：$message" else "请求失败（$retcode）"
                        }
                        throw IllegalStateException(hint)
                    }
                    val data = root?.get("data")?.let { runCatching { it.jsonObject }.getOrNull() }
                    val list = (data?.get("list") as? JsonArray)?.mapNotNull { it.jsonObjectOrNull() } ?: emptyList()
                    if (list.isEmpty()) break
                    pagesFetched += 1
                    var lastId: String? = null
                    for (item in list) {
                        val id = item.str("id") ?: continue
                        lastId = id
                        val time = item.str("time").orEmpty()
                        if (!options.range.isUnlimited) {
                            val millis = GachaTime.toMillis(time, 8)
                            if (millis != Long.MIN_VALUE && millis < cutoff) {
                                stopPool = true
                                break
                            }
                        }
                        if (uid == null) uid = item.str("uid")
                        if (!seenIds.add(id)) continue
                        if (isUgc) {
                            val itemId = item.str("item_id") ?: ""
                            val rawRank = item.str("rank_type")?.toIntOrNull()
                                ?: UgcGachaMeta.rank(itemId)
                                ?: 3
                            all += GachaRecord(
                                id = id,
                                gachaType = item.str("op_gacha_type") ?: pool,
                                itemId = itemId,
                                itemType = item.str("item_type") ?: UgcGachaMeta.typeLabel(itemId),
                                name = item.str("item_name") ?: item.str("name"),
                                rankType = rawRank.coerceIn(2, 5),
                                time = time,
                                gachaId = "0",
                                count = 1,
                                scheduleId = item.str("schedule_id"),
                            )
                        } else {
                            val rawRank = item.str("rank_type")?.toIntOrNull() ?: 3
                            val rank = if (game == Game.ZENLESS) rawRank + 1 else rawRank
                            all += GachaRecord(
                                id = id,
                                gachaType = item.str("gacha_type") ?: pool,
                                itemId = item.str("item_id") ?: "",
                                itemType = item.str("item_type"),
                                name = item.str("name"),
                                rankType = rank.coerceIn(3, 5),
                                time = time,
                                gachaId = item.str("gacha_id") ?: "0",
                                count = item.str("count")?.toIntOrNull() ?: 1,
                            )
                        }
                    }
                    onProgress("${poolDisplayName(game, optionPool, archive)} 第 $page 页，已获取 ${all.size} 条")
                    if (lastId == null || lastId == endId) break
                    endId = lastId
                    page += 1
                }
            }
            poolsFetched += 1
        }
        return Fetched(
            game = game,
            uid = uid,
            records = all,
            poolsFetched = poolsFetched,
            pagesFetched = pagesFetched,
        )
    }

    /**
     * Fetches HSR five-star warp records directly from a bound 米游社 profile using the same
     * badge-login + `rpg_gacha_record/five_star_list` chain as the official WeChat mini program.
     * The source only returns 5★ rows with their pity counts and the current pity per pool.
     */
    suspend fun fetchStarRailFromUid(
        cookie: String,
        uid: String,
        server: String,
        options: GachaFetchOptions = GachaFetchOptions(),
        onProgress: (String) -> Unit = {},
    ): Fetched {
        if (cookie.isBlank()) throw IllegalStateException("该账号缺少 Cookie，无法获取跃迁记录")
        val allKnownPools = validPoolCodes(Game.STAR_RAIL)
        val normalizedChosen = if (options.chosenPools.isEmpty()) {
            allKnownPools
        } else {
            allKnownPools.filter { it in options.chosenPools }
        }
        if (normalizedChosen.isEmpty()) throw IllegalArgumentException("请至少选择一个卡池")

        onProgress("正在验证米游社账号…")
        val badgeToken = loginHsrBadgeToken(cookie, uid, server)
        val requestCookie = cookie.trimEnd(';', ' ') + "; e_hkrpg_token=" + badgeToken
        val cutoff = if (options.range.isUnlimited) {
            Long.MIN_VALUE
        } else {
            nowMillis() - options.range.hours * 3_600_000L
        }
        val all = mutableListOf<GachaRecord>()
        val currentPity = linkedMapOf<String, Int>()
        val seenIds = mutableSetOf<String>()
        var pagesFetched = 0
        var poolsFetched = 0
        var requestsMade = 0

        for (optionPool in normalizedChosen) {
            val apiType = starRailMiniProgramGachaType(optionPool) ?: continue
            onProgress("正在获取 ${poolDisplayName(Game.STAR_RAIL, optionPool)}…")
            var versionId = ""
            var maxId = ""
            var page = 1
            var stopPool = false
            while (!stopPool && page <= 200) {
                if (requestsMade > 0) {
                    delay(650L + Random.nextLong(350L))
                }
                requestsMade += 1
                val query = mutableListOf<Pair<String, String>>()
                query += "game_biz" to "hkrpg_cn"
                query += "badge_region" to server
                query += "badge_uid" to uid
                query += "region" to server
                query += "uid" to uid
                query += "gacha_type" to apiType
                if (versionId.isNotBlank() && maxId.isNotBlank()) {
                    query += "version_id" to versionId
                    query += "max_id" to maxId
                }
                val url = "https://act-api-takumi.mihoyo.com/event/rpg_gacha_record/five_star_list?" +
                    UrlCodec.buildQuery(query)
                var root: JsonObject? = null
                var retryCount = 0
                while (root == null) {
                    val response = http.execute(
                        method = "GET",
                        url = url,
                        headers = mapOf(
                            "Cookie" to requestCookie,
                            "Accept" to "application/json, text/plain, */*",
                            "Origin" to "https://act.mihoyo.com",
                            "Referer" to "https://act.mihoyo.com/sr/event/gt-aio/gacha-records/index.html",
                            "User-Agent" to "Mozilla/5.0 (Linux; Android 12) Mobile miHoYoBBS/2.119.0",
                            "x-rpc-language" to "zh-cn",
                        ),
                    )
                    if (response.code == 429 || response.code in 500..599) {
                        if (retryCount >= 4) {
                            throw IllegalStateException("HTTP ${response.code}：获取跃迁记录失败")
                        }
                        val waitMs = 2_000L * (retryCount + 1)
                        onProgress("请求过于频繁，等待 ${waitMs / 1000} 秒后重试…")
                        delay(waitMs)
                        retryCount += 1
                        continue
                    }
                    if (response.code !in 200..299) {
                        throw IllegalStateException("HTTP ${response.code}：获取跃迁记录失败")
                    }
                    val parsed = json.parseToJsonElement(response.body).jsonObject
                    val retcode = parsed.int("retcode") ?: -1
                    if (retcode == 0) {
                        root = parsed
                        break
                    }
                    val message = parsed.str("message").orEmpty()
                    val rateLimited = retcode == -110 || retcode == 1014 ||
                        message.contains("frequently", ignoreCase = true) ||
                        message.contains("too many", ignoreCase = true) ||
                        message.contains("频繁") ||
                        message.contains("过快")
                    if (rateLimited && retryCount < 4) {
                        val waitMs = 2_500L * (retryCount + 1)
                        onProgress("触发频率限制，等待 ${waitMs / 1000} 秒后重试…")
                        delay(waitMs)
                        retryCount += 1
                        continue
                    }
                    val hint = when (retcode) {
                        -100 -> if (message.isNotBlank()) "获取跃迁记录失败：$message" else "米游社账号登录态无效，请重新登录后再试"
                        else -> if (message.isNotBlank()) "获取跃迁记录失败（$retcode）：$message" else "获取跃迁记录失败（$retcode）"
                    }
                    throw IllegalStateException(hint)
                }
                val pageData = parseHsrFiveStarPage(root!!, optionPool)
                pageData.currentPity?.let { currentPity[optionPool] = it }
                if (pageData.records.isNotEmpty() || pageData.hasMore) pagesFetched += 1
                for (record in pageData.records) {
                    if (!options.range.isUnlimited) {
                        val millis = GachaTime.toMillis(record.time, 8)
                        if (millis != Long.MIN_VALUE && millis < cutoff) {
                            stopPool = true
                            break
                        }
                    }
                    if (seenIds.add(record.id)) all += record
                }
                if (pageData.records.isNotEmpty()) {
                    onProgress("${poolDisplayName(Game.STAR_RAIL, optionPool)} 第 $page 页，已获取 ${all.size} 条五星记录")
                }
                if (stopPool || !pageData.hasMore || pageData.nextMaxId.isBlank() || pageData.nextMaxId == "0") {
                    break
                }
                if (pageData.versionId.isNotBlank()) versionId = pageData.versionId
                maxId = pageData.nextMaxId
                page += 1
            }
            poolsFetched += 1
        }
        return Fetched(
            game = Game.STAR_RAIL,
            uid = uid,
            records = all,
            poolsFetched = poolsFetched,
            pagesFetched = pagesFetched,
            currentPity = currentPity,
        )
    }

    private suspend fun loginHsrBadgeToken(cookie: String, uid: String, server: String): String {
        val body = buildJsonObject {
            put("uid", uid)
            put("region", server)
            put("game_biz", "hkrpg_cn")
            put("lang", "zh-cn")
        }.toString()
        val response = http.execute(
            method = "POST",
            url = "https://api-takumi.mihoyo.com/common/badge/v1/login/account",
            headers = mapOf(
                "Content-Type" to "application/json",
                "Accept" to "application/json, text/plain, */*",
                "Cookie" to cookie,
                "Origin" to "https://act.mihoyo.com",
                "Referer" to "https://act.mihoyo.com/",
                "User-Agent" to "Mozilla/5.0 (Linux; Android 12) Mobile miHoYoBBS/2.119.0",
                "x-rpc-language" to "zh-cn",
            ),
            body = body,
        )
        if (response.code !in 200..299) {
            throw IllegalStateException("米游社角色登录失败（HTTP ${response.code}）")
        }
        val root = runCatching { json.parseToJsonElement(response.body).jsonObject }.getOrNull()
            ?: throw IllegalStateException("米游社角色登录失败：响应格式无效")
        val retcode = root.int("retcode") ?: -1
        if (retcode != 0) {
            val message = root.str("message").orEmpty()
            throw IllegalStateException("米游社角色登录失败：${message.ifBlank { retcode.toString() }}")
        }
        return CookieComposer.cookieValueFromSetCookieHeaders(response.headers, "e_hkrpg_token")
            ?: throw IllegalStateException("米游社角色登录失败：未返回角色凭证")
    }

    /**
     * Generates a wish-history URL from a bound CN profile via the passport genAuthKey endpoint
     * (LK2 DS salt, 2.118.1 app version); ZZZ uses the `nap_cn` record route and query shape.
     */
    suspend fun generateGachaUrl(
        cookie: String,
        uid: String,
        server: String,
        game: Game,
        deviceId: String,
        archive: GachaArchive = GachaArchive.MAIN,
    ): String {
        val biz = gameBiz(game)
        val timestamp = nowMillis() / 1000
        val random = randomUuid().filter { it.isLetterOrDigit() }.take(6).padEnd(6, '0')
        val dsSalt = "28decef2209c4b7c8775e0800ea26d8b"
        val ds = Signer.md5("salt=$dsSalt&t=$timestamp&r=$random")
        if (cookie.isBlank()) throw IllegalStateException("该账号缺少 Cookie，无法生成抽卡链接")
        val body = "{\"auth_appid\":\"webview_gacha\",\"game_uid\":\"$uid\",\"region\":\"$server\",\"game_biz\":\"$biz\"}"
        val response = http.execute(
            method = "POST",
            url = "https://api-takumi.mihoyo.com/binding/api/genAuthKey",
            headers = mapOf(
                "Content-Type" to "application/json; charset=utf-8",
                "Accept" to "application/json, text/plain, */*",
                "Referer" to "https://webstatic.mihoyo.com",
                "x-rpc-app_version" to "2.118.1",
                "x-rpc-client_type" to "5",
                "x-rpc-device_id" to deviceId,
                "x-requested-with" to "com.mihoyo.hyperion",
                "Cookie" to cookie,
                "DS" to "$timestamp,$random,$ds",
            ),
            body = body,
        )
        if (response.code !in 200..299) {
            throw IllegalStateException("生成抽卡链接失败（HTTP ${response.code}）")
        }
        val root = json.parseToJsonElement(response.body).jsonObject
        val retcode = root.int("retcode") ?: -1
        if (retcode != 0) {
            val message = root.str("message").orEmpty()
            throw IllegalStateException("生成抽卡链接失败：${message.ifBlank { retcode.toString() }}")
        }
        val data = root["data"]?.jsonObjectOrNull()
            ?: throw IllegalStateException("生成抽卡链接失败：响应为空")
        val authkey = data.str("authkey") ?: throw IllegalStateException("生成抽卡链接失败：缺少 authkey")
        val authkeyVer = data.int("authkey_ver") ?: 1
        val signType = data.int("sign_type") ?: 2
        val host = when (game) {
            Game.GENSHIN -> "public-operation-hk4e.mihoyo.com"
            Game.STAR_RAIL -> "public-operation-hkrpg.mihoyo.com"
            Game.ZENLESS -> "public-operation-nap.mihoyo.com"
        }
        val path = when {
            archive == GachaArchive.GENSHIN_UGC -> "/gacha_info/api/getBeyondGachaLog"
            game == Game.GENSHIN -> "/gacha_info/api/getGachaLog"
            else -> "/common/gacha_record/api/getGachaLog"
        }
        if (archive == GachaArchive.GENSHIN_UGC) {
            val query = listOf(
                "authkey_ver" to authkeyVer.toString(),
                "sign_type" to signType.toString(),
                "auth_appid" to "webview_gacha",
                "lang" to "zh-cn",
                "region" to server,
                "gacha_type" to "1000",
                "size" to "5",
                "end_id" to "0",
                "authkey" to authkey,
            )
            return "https://$host$path?${UrlCodec.buildQuery(query)}"
        }
        if (game == Game.ZENLESS) {
            val query = listOf(
                "authkey_ver" to authkeyVer.toString(),
                "sign_type" to signType.toString(),
                "auth_appid" to "webview_gacha",
                "win_mode" to "fullscreen",
                "font_thickness_mode" to "1",
                "init_log_gacha_type" to "2001",
                "init_log_gacha_base_type" to "2",
                "ui_layout" to "",
                "button_mode" to "default",
                "plat_type" to "android",
                "is_gacha" to "1",
                "no_joypad_close" to "1",
                "authkey" to authkey,
                "lang" to "zh-cn",
                "region" to server,
                "game_biz" to biz,
                "page" to "1",
                "size" to "5",
                "gacha_type" to "2001",
                "real_gacha_type" to "2",
                "end_id" to "",
            )
            return "https://$host$path?${UrlCodec.buildQuery(query)}"
        }
        val defaultPool = validPoolCodes(game).first()
        val query = listOf(
            "authkey_ver" to authkeyVer.toString(),
            "sign_type" to signType.toString(),
            "auth_appid" to "webview_gacha",
            "win_mode" to "fullscreen",
            "timestamp" to timestamp.toString(),
            "region" to server,
            "default_gacha_type" to defaultPool,
            "lang" to "zh-cn",
            "game_biz" to biz,
            "os_system" to "Android 12",
            "device_model" to "Android",
            "plat_type" to "android",
            "page" to "1",
            "size" to "20",
            "gacha_type" to defaultPool,
            "real_gacha_type" to defaultPool,
            "end_id" to "0",
            "authkey" to authkey,
        )
        return "https://$host$path?${UrlCodec.buildQuery(query)}"
    }

    private fun gameBiz(game: Game): String = when (game) {
        Game.GENSHIN -> "hk4e_cn"
        Game.STAR_RAIL -> "hkrpg_cn"
        Game.ZENLESS -> "nap_cn"
    }
}

object GachaUrlParser {
    fun gameFromUrl(url: String): Game? = GachaApi.detectGame(url)

    fun archiveFromUrl(url: String): GachaArchive = GachaApi.detectArchive(url) ?: GachaArchive.MAIN
}

internal fun starRailMiniProgramGachaType(poolCode: String): String? = when (poolCode) {
    "11" -> "GachaType_AvatarUp"
    "12" -> "GachaType_EquipmentUp"
    "21" -> "GachaType_CollabAvatarUp"
    "22" -> "GachaType_CollabEquipmentUp"
    "1" -> "GachaType_Standard"
    "2" -> "GachaType_Newbie"
    else -> null
}

internal fun starRailMiniProgramTime(recordId: String): String? {
    val numeric = recordId.toLongOrNull() ?: return null
    val seconds = numeric / 1_000_000_000L
    if (seconds < 1_000_000_000L || seconds > 4_000_000_000L) return null
    return GachaTime.format(seconds * 1000L, 8)
}

internal data class HsrFiveStarPage(
    val records: List<GachaRecord>,
    val currentPity: Int?,
    val versionId: String,
    val nextMaxId: String,
    val hasMore: Boolean,
)

internal fun parseHsrFiveStarPage(root: JsonObject, poolCode: String): HsrFiveStarPage {
    val data = root["data"]?.jsonObjectOrNull()
    val versionId = data?.str("version_id").orEmpty()
    val nextMaxId = data?.str("next_max_id").orEmpty()
    val hasMore = (data?.get("has_more") as? JsonPrimitive)?.booleanOrNull ?: false
    val list = (data?.get("list") as? JsonArray)?.mapNotNull { it.jsonObjectOrNull() }.orEmpty()
    var currentPity: Int? = null
    val records = mutableListOf<GachaRecord>()
    for (entry in list) {
        val item = entry["item"]?.jsonObjectOrNull()
        if (item == null) {
            if (currentPity == null) {
                currentPity = entry.int("gacha_count")?.takeIf { it >= 0 }
            }
            continue
        }
        val id = entry.str("id") ?: continue
        val time = starRailMiniProgramTime(id) ?: continue
        val rarity = (item.int("rarity") ?: 5).coerceIn(3, 5)
        records += GachaRecord(
            id = id,
            gachaType = poolCode,
            itemId = item.str("item_id") ?: "",
            itemType = hsrItemType(item.str("item_type")),
            name = item.str("name"),
            rankType = rarity,
            time = time,
            gachaId = "0",
            count = 1,
            pity = entry.int("gacha_count")?.takeIf { it > 0 },
        )
    }
    return HsrFiveStarPage(
        records = records,
        currentPity = currentPity,
        versionId = versionId,
        nextMaxId = nextMaxId,
        hasMore = hasMore,
    )
}

private fun hsrItemType(raw: String?): String? = when (raw) {
    "ItemType_Avatar" -> "角色"
    "ItemType_LightCone" -> "光锥"
    else -> raw
}
