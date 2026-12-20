package com.mt.wish

import com.mt.wish.data.model.GachaArchive
import com.mt.wish.data.model.GachaRecord
import com.mt.wish.data.model.GachaStatsCalculator
import com.mt.wish.data.model.Game
import com.mt.wish.data.net.CookieComposer
import com.mt.wish.data.net.GachaApi
import com.mt.wish.data.net.GachaFetchOptions
import com.mt.wish.data.net.HttpClient
import com.mt.wish.data.net.HttpResult
import com.mt.wish.data.net.parseHsrFiveStarPage
import com.mt.wish.data.net.starRailMiniProgramGachaType
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GachaUidFetchTest {
    @Test
    fun extractsCookieValueFromSetCookieHeaders() {
        val headers = mapOf(
            "Set-Cookie" to listOf(
                "aliyungf_tc=abc; Path=/; HttpOnly",
                "e_hkrpg_token=role-token-123; Path=/; Domain=mihoyo.com; Max-Age=172800",
            ),
        )
        assertEquals(
            "role-token-123",
            CookieComposer.cookieValueFromSetCookieHeaders(headers, "e_hkrpg_token"),
        )
    }

    @Test
    fun mapsStarRailPoolsToMiniProgramGachaTypes() {
        assertEquals("GachaType_AvatarUp", starRailMiniProgramGachaType("11"))
        assertEquals("GachaType_EquipmentUp", starRailMiniProgramGachaType("12"))
        assertEquals("GachaType_CollabAvatarUp", starRailMiniProgramGachaType("21"))
        assertEquals("GachaType_CollabEquipmentUp", starRailMiniProgramGachaType("22"))
        assertEquals("GachaType_Standard", starRailMiniProgramGachaType("1"))
        assertEquals("GachaType_Newbie", starRailMiniProgramGachaType("2"))
    }

    @Test
    fun explicitPityAndCurrentPityDriveFiveStarOnlyStats() {
        val records = listOf(
            GachaRecord(
                id = "1797606600000007907",
                gachaType = "11",
                itemId = "1506",
                name = "银狼LV.999",
                rankType = 5,
                time = "2026-12-18 23:10:00",
                pity = 77,
            ),
            GachaRecord(
                id = "1796141400000018107",
                gachaType = "11",
                itemId = "1004",
                name = "瓦尔特",
                rankType = 5,
                time = "2026-12-02 00:10:00",
                pity = 55,
            ),
        )
        val stats = GachaStatsCalculator.computePool(Game.STAR_RAIL, "11", records, explicitCurrentPity = 5)
        assertEquals(5, stats.currentPity)
        assertEquals(137, stats.totalPulls)
        assertEquals(66.0, stats.averagePity)
        assertEquals(listOf(77, 55), stats.fiveStars.map { it.drawCount })
    }

    @Test
    fun parsesFiveStarPagePlaceholderAndRecords() {
        val root = Json.parseToJsonElement(
            """
            {"retcode":0,"message":"OK","data":{
              "version_id":"1797606600000000000","next_max_id":"1784427000000006507","has_more":true,
              "list":[
                {"item":null,"is_up":false,"got_item":false,"gacha_count":5,"uuid":"","id":"0"},
                {"item":{"item_id":1004,"name":"瓦尔特","item_type":"ItemType_Avatar","rarity":5},
                 "is_up":false,"got_item":true,"gacha_count":77,"uuid":"u1","id":"1797606600000007907"},
                {"item":{"item_id":20001,"name":"光锥","item_type":"ItemType_LightCone","rarity":5},
                 "is_up":true,"got_item":true,"gacha_count":12,"uuid":"u2","id":"1796141400000018107"}
              ]}}
            """.trimIndent(),
        ).jsonObject
        val page = parseHsrFiveStarPage(root, "11")
        assertEquals(5, page.currentPity)
        assertEquals("1797606600000000000", page.versionId)
        assertEquals("1784427000000006507", page.nextMaxId)
        assertTrue(page.hasMore)
        assertEquals(2, page.records.size)
        val first = page.records[0]
        assertEquals("1797606600000007907", first.id)
        assertEquals("11", first.gachaType)
        assertEquals("1004", first.itemId)
        assertEquals("角色", first.itemType)
        assertEquals("瓦尔特", first.name)
        assertEquals(5, first.rankType)
        assertEquals(77, first.pity)
        assertEquals("2026-12-18 23:10:00", first.time)
        assertEquals("光锥", page.records[1].itemType)
    }

    @Test
    fun fetchesStarRailRecordsViaBadgeTokenAndPaginates() = runTest {
        val requests = mutableListOf<FakeRequest>()
        val fake = object : HttpClient() {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                body: String?,
            ): HttpResult {
                requests += FakeRequest(method, url, headers, body)
                return when {
                    url == "https://api-takumi.mihoyo.com/common/badge/v1/login/account" -> HttpResult(
                        code = 200,
                        body = """{"retcode":0,"message":"OK","data":{"game":"hkrpg","region":"prod_gf_cn","game_uid":"112582507"}}""",
                        headers = mapOf(
                            "Set-Cookie" to listOf(
                                "aliyungf_tc=abc; Path=/",
                                "e_hkrpg_token=ROLE_TOKEN; Path=/; Domain=mihoyo.com; Max-Age=172800",
                            ),
                        ),
                    )

                    url.startsWith("https://act-api-takumi.mihoyo.com/event/rpg_gacha_record/five_star_list?") -> {
                        if (url.contains("max_id=1784427000000006507")) {
                            HttpResult(
                                code = 200,
                                body = """{"retcode":0,"message":"OK","data":{"version_id":"1797606600000000000","next_max_id":"0","has_more":false,"list":[{"item":{"item_id":1004,"name":"瓦尔特","item_type":"ItemType_Avatar","rarity":5},"is_up":false,"got_item":true,"gacha_count":55,"uuid":"u1","id":"1796141400000018107"}]}}""",
                            )
                        } else {
                            HttpResult(
                                code = 200,
                                body = """{"retcode":0,"message":"OK","data":{"version_id":"1797606600000000000","next_max_id":"1784427000000006507","has_more":true,"list":[{"item":null,"is_up":false,"got_item":false,"gacha_count":5,"uuid":"","id":"0"},{"item":{"item_id":1506,"name":"银狼LV.999","item_type":"ItemType_Avatar","rarity":5},"is_up":true,"got_item":true,"gacha_count":77,"uuid":"u0","id":"1797606600000007907"}]}}""",
                            )
                        }
                    }

                    else -> HttpResult(404, "")
                }
            }
        }
        val api = GachaApi(fake)
        val fetched = api.fetchStarRailFromUid(
            cookie = "account_id_v2=10001; ltoken_v2=LTOKEN;",
            uid = "112582507",
            server = "prod_gf_cn",
            options = GachaFetchOptions(chosenPools = setOf("11")),
        )
        assertEquals(3, requests.size)
        assertEquals("POST", requests[0].method)
        assertEquals("https://api-takumi.mihoyo.com/common/badge/v1/login/account", requests[0].url)
        assertTrue(requests[0].headers.getValue("Cookie").contains("ltoken_v2=LTOKEN"))
        assertEquals(
            """{"uid":"112582507","region":"prod_gf_cn","game_biz":"hkrpg_cn","lang":"zh-cn"}""",
            requests[0].body,
        )
        val firstListUrl = requests[1].url
        assertTrue(firstListUrl.contains("game_biz=hkrpg_cn"))
        assertTrue(firstListUrl.contains("badge_uid=112582507"))
        assertTrue(firstListUrl.contains("region=prod_gf_cn"))
        assertTrue(firstListUrl.contains("gacha_type=GachaType_AvatarUp"))
        assertTrue(requests[1].headers.getValue("Cookie").contains("e_hkrpg_token=ROLE_TOKEN"))
        val secondListUrl = requests[2].url
        assertTrue(secondListUrl.contains("version_id=1797606600000000000"))
        assertTrue(secondListUrl.contains("max_id=1784427000000006507"))

        assertEquals(2, fetched.records.size)
        assertEquals(2, fetched.pagesFetched)
        assertEquals(1, fetched.poolsFetched)
        assertEquals("112582507", fetched.uid)
        assertEquals(5, fetched.currentPity["11"])
        assertNotNull(fetched.records.first().pity)
        assertEquals(77, fetched.records[0].pity)
        assertEquals(55, fetched.records[1].pity)
        assertEquals("11", fetched.records[0].gachaType)
    }

    @Test
    fun detectsZenlessBeforeCommonRecordPath() {
        assertEquals(
            Game.ZENLESS,
            GachaApi.detectGame(
                "https://public-operation-nap.mihoyo.com/common/gacha_record/api/getGachaLog?game_biz=nap_cn",
            ),
        )
        assertEquals(
            Game.STAR_RAIL,
            GachaApi.detectGame(
                "https://public-operation-hkrpg.mihoyo.com/common/gacha_record/api/getGachaLog?game_biz=hkrpg_cn",
            ),
        )
        assertEquals(
            Game.ZENLESS,
            GachaApi.detectGame(
                "https://aki-gm-resources.aki-game.net/gacha_record/index.html?authkey=k",
            ),
        )
    }

    @Test
    fun generatesAndFetchesZenlessGachaUrl() = runTest {
        val requests = mutableListOf<FakeRequest>()
        val fake = object : HttpClient() {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                body: String?,
            ): HttpResult {
                requests += FakeRequest(method, url, headers, body)
                return when {
                    url == "https://api-takumi.mihoyo.com/binding/api/genAuthKey" -> HttpResult(
                        code = 200,
                        body = """{"retcode":0,"message":"OK","data":{"authkey":"a+b/c=","authkey_ver":1,"sign_type":2}}""",
                    )

                    url.startsWith("https://public-operation-nap.mihoyo.com/common/gacha_record/api/getGachaLog?") -> {
                        if (url.contains("end_id=0")) {
                            HttpResult(
                                code = 200,
                                body = """{"retcode":0,"message":"OK","data":{"list":[{"id":"1001","gacha_type":"2","item_id":"10001","item_type":"Agent","name":"测试角色","rank_type":"4","time":"2026-12-20 10:00:00","gacha_id":"1","count":"1","uid":"100000001"}]}}""",
                            )
                        } else {
                            HttpResult(code = 200, body = """{"retcode":0,"message":"OK","data":{"list":[]}}""")
                        }
                    }

                    else -> HttpResult(404, "")
                }
            }
        }
        val api = GachaApi(fake)
        val generated = api.generateGachaUrl(
            cookie = "mid=M; stoken=S;",
            uid = "100000001",
            server = "prod_gf_cn",
            game = Game.ZENLESS,
            deviceId = "device",
        )
        assertTrue(generated.startsWith("https://public-operation-nap.mihoyo.com/common/gacha_record/api/getGachaLog?"))
        assertTrue(generated.contains("game_biz=nap_cn"))
        assertTrue(generated.contains("gacha_type=2001"))
        assertTrue(generated.contains("real_gacha_type=2"))
        assertTrue(generated.contains("authkey=a%2Bb%2Fc%3D"))

        val fetched = api.fetchFromUrl(
            url = generated,
            game = Game.ZENLESS,
            options = GachaFetchOptions(chosenPools = setOf("2")),
        )
        val recordRequests = requests.drop(1)
        assertEquals(2, recordRequests.size)
        val firstUrl = recordRequests[0].url
        assertTrue(firstUrl.startsWith("https://public-operation-nap.mihoyo.com/common/gacha_record/api/getGachaLog?"))
        assertTrue(firstUrl.contains("gacha_type=2001"))
        assertTrue(firstUrl.contains("real_gacha_type=2"))
        assertTrue(firstUrl.contains("page=1"))
        assertTrue(firstUrl.contains("end_id=0"))
        assertEquals("100000001", fetched.uid)
        assertEquals(1, fetched.records.size)
        assertEquals(5, fetched.records[0].rankType)
        assertEquals("2", fetched.records[0].gachaType)
    }

    @Test
    fun detectsAndFetchesGenshinUgcBeyondGacha() = runTest {
        assertEquals(
            Game.GENSHIN to GachaArchive.GENSHIN_UGC,
            GachaApi.detectTarget(
                "https://webstatic.mihoyo.com/hk4e/event/e20250716gacha/index.html?authkey=k",
            ),
        )
        assertEquals(
            GachaArchive.GENSHIN_UGC,
            GachaApi.detectArchive(
                "https://public-operation-hk4e.mihoyo.com/gacha_info/api/getBeyondGachaLog?authkey=k",
            ),
        )
        val requests = mutableListOf<FakeRequest>()
        val fake = object : HttpClient() {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                body: String?,
            ): HttpResult {
                requests += FakeRequest(method, url, headers, body)
                return when {
                    url == "https://api-takumi.mihoyo.com/binding/api/genAuthKey" -> HttpResult(
                        code = 200,
                        body = """{"retcode":0,"message":"OK","data":{"authkey":"ugc+key=","authkey_ver":1,"sign_type":2}}""",
                    )

                    url.contains("getBeyondGachaLog") -> {
                        if (url.contains("end_id=0")) {
                            HttpResult(
                                code = 200,
                                body = """{"retcode":0,"message":"OK","data":{"total":1,"list":[
                                  {"uid":"100000001","id":"250001","region":"cn_gf01","op_gacha_type":"20011",
                                   "schedule_id":"12345","item_type":"互动动作","item_id":"250101",
                                   "item_name":"过来这边","rank_type":"3","time":"2025-01-02 03:04:05","is_up":"0"}
                                ]}}""",
                            )
                        } else {
                            HttpResult(code = 200, body = """{"retcode":0,"message":"OK","data":{"total":1,"list":[]}}""")
                        }
                    }

                    else -> HttpResult(404, "")
                }
            }
        }
        val api = GachaApi(fake)
        val generated = api.generateGachaUrl(
            cookie = "mid=M; stoken=S;",
            uid = "100000001",
            server = "cn_gf01",
            game = Game.GENSHIN,
            deviceId = "device",
            archive = GachaArchive.GENSHIN_UGC,
        )
        assertTrue(generated.startsWith("https://public-operation-hk4e.mihoyo.com/gacha_info/api/getBeyondGachaLog?"))
        assertTrue(generated.contains("gacha_type=1000"))
        assertTrue(generated.contains("authkey=ugc%2Bkey%3D"))

        val fetched = api.fetchFromUrl(
            url = generated,
            game = Game.GENSHIN,
            options = GachaFetchOptions(chosenPools = setOf("1000")),
            archive = GachaArchive.GENSHIN_UGC,
        )
        val recordRequests = requests.drop(1)
        assertEquals(2, recordRequests.size)
        val firstUrl = recordRequests[0].url
        assertTrue(firstUrl.startsWith("https://public-operation-hk4e.mihoyo.com/gacha_info/api/getBeyondGachaLog?"))
        assertTrue(firstUrl.contains("gacha_type=1000"))
        assertTrue(firstUrl.contains("size=5"))
        assertTrue(firstUrl.contains("end_id=0"))
        assertEquals("100000001", fetched.uid)
        assertEquals(1, fetched.records.size)
        val record = fetched.records.single()
        assertEquals("250001", record.id)
        assertEquals("20011", record.gachaType)
        assertEquals("250101", record.itemId)
        assertEquals("过来这边", record.name)
        assertEquals(3, record.rankType)
        assertEquals("12345", record.scheduleId)
    }

    private data class FakeRequest(
        val method: String,
        val url: String,
        val headers: Map<String, String>,
        val body: String?,
    )
}
