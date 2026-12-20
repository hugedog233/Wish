package com.mt.wish

import com.mt.wish.data.model.AppSettings
import com.mt.wish.data.model.DailyNoteParser
import com.mt.wish.data.model.GachaArchive
import com.mt.wish.data.model.GachaCodec
import com.mt.wish.data.model.GachaProfile
import com.mt.wish.data.model.GachaRecord
import com.mt.wish.data.model.GachaStatsCalculator
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.GiMaterials
import com.mt.wish.data.model.MiHoYoApiException
import com.mt.wish.data.model.Profile
import com.mt.wish.data.model.ProfileAvatarParser
import com.mt.wish.data.model.Servers
import com.mt.wish.data.model.TodayPageMode
import com.mt.wish.data.model.ProfileValidation
import com.mt.wish.data.model.orderTodayGamesByProfiles
import com.mt.wish.data.net.CloudGacha
import com.mt.wish.data.net.CookieComposer
import com.mt.wish.data.net.HttpClient
import com.mt.wish.data.net.HttpResult
import com.mt.wish.data.net.MiHoYoPassportApi
import com.mt.wish.data.net.PassportTokenType
import com.mt.wish.data.net.QrLoginStatus
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import com.mt.wish.data.net.Signer
import com.mt.wish.data.model.Region
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SignerTest {
    @Test
    fun md5MatchesKnownVectors() {
        assertEquals("d41d8cd98f00b204e9800998ecf8427e", Signer.md5(""))
        assertEquals("900150983cd24fb0d6963f7d28e17f72", Signer.md5("abc"))
        assertEquals("5d41402abc4b2a76b9719d911017c592", Signer.md5("hello"))
    }

    @Test
    fun dsMatchesExpectedFormula() {
        // salt=xV8v4Qu54lUKrEYFZkJhB8cuOh9Asafs&t=1700000000&r=123456&b=&q=role_id=100000001&server=cn_gf01
        val expectedHash = Signer.md5(
            "salt=xV8v4Qu54lUKrEYFZkJhB8cuOh9Asafs&t=1700000000&r=123456&b=&q=role_id=100000001&server=cn_gf01",
        )
        val ds = Signer.buildDs(
            query = "role_id=100000001&server=cn_gf01",
            time = 1700000000,
            random = 123456,
        )
        assertEquals("1700000000,123456,$expectedHash", ds)
    }

}

class DailyNoteParserTest {
    @Test
    fun parsesGenshinFullNote() {
        val json = """
            {"retcode":0,"message":"OK","data":{
              "current_resin":120,"max_resin":200,"resin_recovery_time":"28800",
              "finished_task_num":2,"total_task_num":4,"is_extra_task_reward_received":false,
              "remain_resin_discount_num":1,"resin_discount_num_limit":3,
              "current_home_coin":1200,"max_home_coin":2400,"home_coin_recovery_time":"7200",
              "max_expedition_num":5,
              "transformer":{"obtained":false,"recovery_time":{"Day":1,"Hour":2,"Minute":0,"Second":0,"reached":false}},
              "expeditions":[{"status":"Ongoing","avatar_side_icon":"https://example.com/a.png","remained_time":"3600"}]
            }}
        """.trimIndent()
        val fetchedAt = 1_000_000L
        val data = DailyNoteParser.parseResponse(json)
        val note = DailyNoteParser.parseDailyNote(Game.GENSHIN, data, fetchedAt = fetchedAt)
        assertEquals(120, note.staminaCurrent)
        assertEquals(200, note.staminaMax)
        assertEquals(fetchedAt + 28_800_000L, note.staminaFullAt)
        assertEquals(1, note.expeditions.size)
        assertEquals(fetchedAt + 3_600_000L, note.expeditions.first().finishAt)
        assertTrue(note.rows.any { it.label == "每日委托" && it.text.startsWith("2 / 4") })
        assertTrue(note.rows.any { it.label == "周本树脂折扣" && it.text == "1 / 3" })
        assertTrue(note.rows.any { it.label == "洞天宝钱" && it.text == "1200 / 2400" })
        assertTrue(note.rows.any { it.label == "参量质变仪" })
        assertTrue(note.rows.any { it.label == "探索派遣" && it.text == "0 / 1 已完成" })
    }

    @Test
    fun ongoingExpeditionWithoutRemainedTimeIsNotFinished() {
        val json = """
            {"retcode":0,"message":"OK","data":{
              "max_expedition_num":5,
              "expeditions":[{"status":"Ongoing","avatar_side_icon":"https://example.com/a.png"}]
            }}
        """.trimIndent()
        val fetchedAt = 1_000_000L
        val data = DailyNoteParser.parseResponse(json)
        val note = DailyNoteParser.parseDailyNote(Game.GENSHIN, data, fetchedAt = fetchedAt)
        val expedition = note.expeditions.single()
        assertFalse(expedition.finished)
        assertNull(expedition.finishAt)
        assertFalse(note.rows.any { it.label == "探索派遣" && it.done == true })
    }

    @Test
    fun parsesStarRailNote() {
        val json = """
            {"retcode":0,"message":"OK","data":{
              "current_stamina":160,"max_stamina":300,"stamina_recover_time":3600,
              "current_train_score":500,"max_train_score":500,
              "current_rogue_score":10000,"max_rogue_score":14000,
              "weekly_cocoon_cnt":1,"weekly_cocoon_limit":3,
              "current_reserve_stamina":1000,"is_reserve_stamina_full":false,
              "grid_fight_weekly_cur":2000,"grid_fight_weekly_max":8000
            }}
        """.trimIndent()
        val note = DailyNoteParser.parseDailyNote(
            Game.STAR_RAIL,
            DailyNoteParser.parseResponse(json),
            fetchedAt = 2_000_000L,
        )
        assertEquals(160, note.staminaCurrent)
        assertEquals(300, note.staminaMax)
        assertEquals(2_000_000L + 3_600_000L, note.staminaFullAt)
        assertTrue(note.rows.any { it.label == "每日实训" && it.text == "5 / 5" })
        assertTrue(note.rows.any { it.label == "模拟宇宙积分" && it.text == "10000 / 14000" })
        assertTrue(note.rows.any { it.label == "历战余响" && it.text == "1 / 3" })
        assertTrue(note.rows.any { it.label == "货币战争" && it.text == "2000 / 8000" })
        assertTrue(note.rows.any { it.label == "后备开拓力" })
    }

    @Test
    fun parsesZenlessNote() {
        val json = """
            {"retcode":0,"message":"OK","data":{
              "energy":{"progress":{"current":180,"max":240},"restore":7200},
              "vitality":{"current":2000,"max":2400},
              "vhs_sale":{"sale_state":"SaleStateDone"},
              "hollow_zero":{"bounty_commission":{"num":3,"total":4},"survey_points":{"num":100,"total":200,"is_max_level":false}},
              "card_sign":"ScratchCardDone"
            }}
        """.trimIndent()
        val note = DailyNoteParser.parseDailyNote(
            Game.ZENLESS,
            DailyNoteParser.parseResponse(json),
            fetchedAt = 3_000_000L,
        )
        assertEquals(180, note.staminaCurrent)
        assertEquals(240, note.staminaMax)
        assertEquals(3_000_000L + 7_200_000L, note.staminaFullAt)
        assertTrue(note.rows.any { it.label == "活跃度" && it.text == "20 / 24" })
        assertTrue(note.rows.any { it.label == "录像店" && it.text == "收益可领取" })
        assertTrue(note.rows.any { it.label == "悬赏委托" && it.text == "3 / 4" })
        assertTrue(note.rows.any { it.label == "刮刮卡" && it.done == true })
    }

    @Test
    fun mapsErrorRetcodeToFriendlyMessage() {
        val error = assertFailsWith<MiHoYoApiException> {
            DailyNoteParser.parseResponse("""{"retcode":-101,"message":"not login"}""")
        }
        assertEquals(-101, error.retcode)
        assertTrue(error.message.orEmpty().contains("Cookie"))
        assertNotNull(DailyNoteParser.friendlyError(1034, "captcha"))
    }
}

class GachaCodecTest {
    private val uigf = """
        {
          "info": {"export_app":"test","export_app_version":"1","export_timestamp":"0","version":"v4.1"},
          "hk4e": [{
            "uid":"100000001","lang":"zh-cn","timezone":8,
            "list": [
              {"gacha_type":"301","id":"1","item_id":"10000002","name":"神里绫华","rank_type":"5","time":"2024-01-01 00:00:00","uigf_gacha_type":"301"},
              {"gacha_type":"400","id":"2","item_id":"10000003","name":"琴","rank_type":"4","time":"2024-01-02 00:00:00","uigf_gacha_type":"301"}
            ]
          }],
          "nap": [{
            "uid":"10000001","lang":"zh-cn","timezone":8,
            "list": [
              {"gacha_type":"2","id":"10","item_id":"1011","name":"S级","rank_type":"3","time":"2024-01-01 00:00:00"}
            ]
          }]
        }
    """.trimIndent()

    @Test
    fun importsUigfV4ForMultipleGames() {
        val result = GachaCodec.importText(uigf)
        assertEquals("UIGF v4", result.format)
        assertEquals(2, result.profiles.size)
        val gi = result.profiles.first { it.game == Game.GENSHIN }
        assertEquals("100000001", gi.uid)
        assertEquals(2, gi.records.size)
        assertEquals(5, gi.records[0].rankType)
        val zzz = result.profiles.first { it.game == Game.ZENLESS }
        // ZZZ raw rank 3 becomes internal rank 4 (A-rank).
        assertEquals(4, zzz.records.first().rankType)
    }

    @Test
    fun importsSrgfV1() {
        val srgf = """
            {
              "info": {"uid":"100000002","srgf_version":"v1.0","lang":"zh-cn","region_time_zone":8},
              "list": [
                {"gacha_id":"2024","gacha_type":"11","item_id":"1308","count":"1","time":"2024-05-01 12:00:00","name":"角色","rank_type":"5","id":"100"}
              ]
            }
        """.trimIndent()
        val result = GachaCodec.importText(srgf)
        assertEquals("SRGF v1", result.format)
        val profile = result.profiles.single()
        assertEquals(Game.STAR_RAIL, profile.game)
        assertEquals("100000002", profile.uid)
        assertEquals(5, profile.records.single().rankType)
    }

    @Test
    fun exportThenReimportPreservesRanks() {
        val profiles = GachaCodec.importText(uigf).profiles
        val exported = GachaCodec.exportUigfV4(profiles, appVersion = "0.1.0", exportTimestamp = 123)
        val reimported = GachaCodec.importText(exported).profiles
        assertEquals(profiles.map { it.uid }, reimported.map { it.uid })
        val zzz = reimported.first { it.game == Game.ZENLESS }
        assertEquals(4, zzz.records.first().rankType)
        val gi = reimported.first { it.game == Game.GENSHIN }
        assertEquals(listOf(5, 4), gi.records.map { it.rankType })
    }

    @Test
    fun mergesByRecordId() {
        val first = listOf(GachaRecord("1", "301", "a", rankType = 3, time = "t1"))
        val second = listOf(
            GachaRecord("1", "301", "a", name = "new", rankType = 4, time = "t1"),
            GachaRecord("2", "301", "b", rankType = 3, time = "t2"),
        )
        val merged = GachaCodec.mergeRecords(first, second)
        assertEquals(2, merged.size)
        assertEquals("new", merged.first { it.id == "1" }.name)
    }

    @Test
    fun computesPityAndAverage() {
        val records = listOf(
            GachaRecord("1", "301", "a", rankType = 4, time = "2024-01-01 00:00:00"),
            GachaRecord("2", "301", "b", rankType = 5, time = "2024-01-02 00:00:00"),
            GachaRecord("3", "400", "c", rankType = 4, time = "2024-01-03 00:00:00"),
            GachaRecord("4", "302", "d", rankType = 5, time = "2024-01-04 00:00:00"),
        )
        val stats = GachaStatsCalculator.compute(Game.GENSHIN, records)
        val character = stats.first { it.pool.key == "301" }
        // 400 shares pity with 301 in Genshin.
        assertEquals(3, character.totalPulls)
        assertEquals(1, character.fiveStarCount)
        assertEquals(1, character.currentPity)
        assertEquals(2.0, character.averagePity)
        assertEquals(2, character.fiveStars.single().pity)
        val weapon = stats.first { it.pool.key == "302" }
        assertEquals(1, weapon.totalPulls)
        assertEquals(0, weapon.currentPity)
    }

    @Test
    fun repairsLegacyRecordsMissingItemIdsByName() {
        val records = listOf(
            GachaRecord("1", "301", "", name = "神里绫华", rankType = 5, time = "2024-01-01 00:00:00"),
            GachaRecord("2", "301", "", name = "神里绫华", rankType = 5, time = "2024-01-02 00:00:00"),
            GachaRecord("3", "301", "", name = "琴", rankType = 5, time = "2024-01-03 00:00:00"),
            GachaRecord("4", "301", "", name = "神里绫华", rankType = 5, time = "2024-01-04 00:00:00"),
        )
        val stats = GachaStatsCalculator.computePool(Game.GENSHIN, "301", records)
        assertEquals(setOf("10000002", "10000003"), stats.entries.map { it.record.itemId }.toSet())
        assertEquals("神里绫华", stats.entries.first().nameFor(Game.GENSHIN))
        assertEquals("琴", stats.entries[1].nameFor(Game.GENSHIN))
        // Chronological: limited, limited, standard, limited (guarantee). The guarantee pull does
        // not create a hit-rate case, leaving two wins and one loss.
        val hitRate = stats.standardHitRate
        assertNotNull(hitRate)
        assertEquals(3, hitRate.cases)
        assertEquals(1.0 / 3.0, hitRate.rate)
    }

    @Test
    fun standardHitRateConfidenceUsesTotalFiveStarCount() {
        val records = listOf(
            GachaRecord("1", "301", "10000002", name = "神里绫华", rankType = 5, time = "2024-01-01 00:00:00"),
            GachaRecord("2", "301", "10000003", name = "琴", rankType = 5, time = "2024-01-02 00:00:00"),
            GachaRecord("3", "301", "10000002", name = "神里绫华", rankType = 5, time = "2024-01-03 00:00:00"),
            GachaRecord("4", "301", "10000002", name = "神里绫华", rankType = 5, time = "2024-01-04 00:00:00"),
            GachaRecord("5", "301", "10000002", name = "神里绫华", rankType = 5, time = "2024-01-05 00:00:00"),
        )
        val hitRate = GachaStatsCalculator.computePool(Game.GENSHIN, "301", records).standardHitRate
        assertNotNull(hitRate)
        assertEquals(4, hitRate.cases)
        assertEquals(0.25, hitRate.rate)
        // 5 total 5★ pulls -> medium confidence, even though only 4 cases remain after deduping.
        assertEquals(2, hitRate.confidence)
    }

    @Test
    fun shiftsImportedTimeZoneToServerTimeZone() {
        assertEquals(
            "2024-01-01 13:00:00",
            com.mt.wish.data.model.GachaTime.shift("2024-01-01 00:00:00", -5, 8),
        )
        val imported = GachaCodec.importText(
            """
            {
              "info": {"export_app":"other","export_app_version":"1","export_timestamp":"1","version":"v4.1"},
              "hk4e": [{
                "uid":"100000001","lang":"zh-cn","timezone":0,
                "list": [
                  {"gacha_type":"301","id":"1","item_id":"10000002","name":"角色","rank_type":"5","time":"2024-01-01 00:00:00"}
                ]
              }]
            }
            """.trimIndent(),
        )
        assertEquals("2024-01-01 08:00:00", imported.profiles.single().records.single().time)
    }

    @Test
    fun importsAndExportsUigfV42UgcArchive() {
        val input = """
            {
              "info": {"export_app":"test","export_app_version":"1","export_timestamp":"0","version":"v4.2"},
              "hk4e_ugc": [{
                "uid":"100000001","lang":"zh-cn","timezone":8,
                "list": [
                  {"id":"250001","schedule_id":"12345","item_type":"互动动作","item_id":"250101",
                   "item_name":"过来这边","rank_type":"3","time":"2025-01-02 03:04:05","op_gacha_type":"20011"}
                ]
              }]
            }
        """.trimIndent()
        val imported = GachaCodec.importText(input)
        assertEquals("UIGF v4", imported.format)
        val profile = imported.profiles.single()
        assertEquals(GachaArchive.GENSHIN_UGC, profile.archive)
        assertEquals(Game.GENSHIN, profile.game)
        assertEquals("hk4e_ugc-100000001", profile.uidWithGame)
        val record = profile.records.single()
        assertEquals("20011", record.gachaType)
        assertEquals("12345", record.scheduleId)
        assertEquals("250101", record.itemId)
        assertEquals("过来这边", record.name)
        assertEquals(3, record.rankType)

        val exported = GachaCodec.exportUigfV4(listOf(profile), appVersion = "0.1.0", exportTimestamp = 123)
        val root = Json.parseToJsonElement(exported).jsonObject
        assertEquals("v4.2", root["info"]!!.jsonObject["version"]!!.jsonPrimitive.content)
        val ugcList = root["hk4e_ugc"]!!.jsonArray.single().jsonObject["list"]!!.jsonArray
        val exportedRecord = ugcList.single().jsonObject
        assertEquals("250001", exportedRecord["id"]!!.jsonPrimitive.content)
        assertEquals("12345", exportedRecord["schedule_id"]!!.jsonPrimitive.content)
        assertEquals("250101", exportedRecord["item_id"]!!.jsonPrimitive.content)
        assertEquals("20011", exportedRecord["op_gacha_type"]!!.jsonPrimitive.content)
        assertEquals("过来这边", exportedRecord["item_name"]!!.jsonPrimitive.content)
        val roundTrip = GachaCodec.importText(exported).profiles.single()
        assertEquals(profile, roundTrip)

        val exported41 = GachaCodec.exportUigfV4(
            listOf(profile),
            appVersion = "0.1.0",
            exportTimestamp = 123,
            previousFormat = "UIGF v4.1",
            version = "v4.1",
        )
        val root41 = Json.parseToJsonElement(exported41).jsonObject
        assertEquals("v4.1", root41["info"]!!.jsonObject["version"]!!.jsonPrimitive.content)
        assertNull(root41["hk4e_ugc"])
    }

    @Test
    fun ugcStandardPoolUsesFourStarTopRarity() {
        val records = listOf(
            GachaRecord("1", "1000", "250101", name = "过来这边", rankType = 4, time = "2025-01-01 00:00:00"),
            GachaRecord("2", "1000", "250102", name = "单手叉腰", rankType = 3, time = "2025-01-02 00:00:00"),
            GachaRecord("3", "1000", "250103", name = "双手叉腰", rankType = 4, time = "2025-01-03 00:00:00"),
        )
        val stats = GachaStatsCalculator.computePool(
            game = Game.GENSHIN,
            poolKey = "1000",
            rawRecords = records,
            archive = GachaArchive.GENSHIN_UGC,
        )
        assertEquals("常驻颂愿", stats.pool.label)
        assertEquals(4, stats.pool.topRarity)
        assertEquals(2, stats.fiveStars.size)
        assertEquals(3, stats.totalPulls)
        assertEquals(0, stats.currentPity)
        assertEquals(1.5, stats.averagePity)
    }
}

class MiscModelTest {
    @Test
    fun detectsServersFromUid() {
        assertEquals("cn_gf01", Servers.detect("100000001", Game.GENSHIN))
        assertEquals("cn_qd01", Servers.detect("500000001", Game.GENSHIN))
        assertEquals("prod_qd_cn", Servers.detect("500000001", Game.STAR_RAIL))
        assertEquals("prod_gf_cn", Servers.detect("100000001", Game.STAR_RAIL))
        assertEquals("prod_gf_cn", Servers.detect("1000000030", Game.ZENLESS))
        assertEquals(Region.MIYOUSHE, Servers.region("prod_gf_cn"))
    }

    @Test
    fun validatesProfiles() {
        assertNull(ProfileValidation.uidError(Game.GENSHIN, "100000001"))
        assertNotNull(ProfileValidation.uidError(Game.GENSHIN, ""))
        assertNotNull(ProfileValidation.uidError(Game.GENSHIN, "abc"))
        assertNotNull(ProfileValidation.uidError(Game.ZENLESS, "1234567"))
    }

    @Test
    fun themeModesUseStandardMiuixSchemesOnly() {
        assertEquals(listOf("跟随系统", "浅色", "深色"), AppSettings.THEME_MODE_LABELS)
        assertEquals(0, AppSettings.normalizeThemeMode(0))
        assertEquals(1, AppSettings.normalizeThemeMode(1))
        assertEquals(2, AppSettings.normalizeThemeMode(2))
        assertEquals(0, AppSettings.normalizeThemeMode(3))
        assertEquals(1, AppSettings.normalizeThemeMode(4))
        assertEquals(2, AppSettings.normalizeThemeMode(5))
        assertEquals(0, AppSettings.normalizeThemeMode(99))
        assertEquals("深色", AppSettings(themeMode = 5).themeModeLabel)
    }

    @Test
    fun todayPageManagementNormalizesVisibilityAndDefaults() {
        val all = AppSettings()
        assertEquals(Game.entries, all.visibleTodayGames)
        assertEquals(Game.entries, all.visibleTodayGamePages)
        assertEquals(TodayPageMode.ALL_AND_GAMES, all.resolvedTodayPageMode)
        assertNull(all.resolvedTodayDefaultGame)

        // Hiding a game removes it from both the 全部 page and its game page.
        val hiddenGame = AppSettings(
            todayHiddenGames = listOf(Game.GENSHIN.name, "UNKNOWN"),
            todayDefaultGame = Game.GENSHIN.name,
            todayGameFilter = Game.GENSHIN.name,
        ).normalizedToday()
        assertEquals(listOf(Game.STAR_RAIL.name, Game.ZENLESS.name), hiddenGame.visibleTodayGames.map { it.name })
        assertEquals(listOf(Game.STAR_RAIL, Game.ZENLESS), hiddenGame.visibleTodayGamePages)
        assertNull(hiddenGame.todayDefaultGame)
        assertNull(hiddenGame.todayGameFilter)
        assertNull(hiddenGame.resolvedTodayDefaultGame)
        assertEquals(listOf(Game.GENSHIN.name), hiddenGame.todayHiddenGames)

        // 仅全部 keeps the selected games in 全部 and forces the default page to 全部.
        val onlyAll = AppSettings(
            todayHiddenGames = listOf(Game.GENSHIN.name),
            todayPageMode = TodayPageMode.ALL_ONLY.key,
            todayDefaultGame = Game.STAR_RAIL.name,
            todayGameFilter = Game.STAR_RAIL.name,
        ).normalizedToday()
        assertTrue(onlyAll.allPageEnabled)
        assertTrue(onlyAll.gamePagesEnabled.not())
        assertTrue(onlyAll.visibleTodayGamePages.isEmpty())
        assertEquals(listOf(Game.STAR_RAIL, Game.ZENLESS), onlyAll.visibleTodayGames)
        assertNull(onlyAll.todayDefaultGame)
        assertNull(onlyAll.todayGameFilter)

        // 仅游戏分页 falls back to the first visible game page.
        val gamesOnly = AppSettings(
            todayHiddenGames = listOf(Game.GENSHIN.name),
            todayPageMode = TodayPageMode.GAMES_ONLY.key,
            todayDefaultGame = Game.GENSHIN.name,
            todayGameFilter = Game.GENSHIN.name,
        ).normalizedToday()
        assertTrue(gamesOnly.allPageEnabled.not())
        assertEquals(listOf(Game.STAR_RAIL, Game.ZENLESS), gamesOnly.visibleTodayGamePages)
        assertEquals(Game.STAR_RAIL.name, gamesOnly.todayDefaultGame)
        assertEquals(Game.STAR_RAIL.name, gamesOnly.todayGameFilter)
        assertEquals(Game.STAR_RAIL, gamesOnly.resolvedTodayDefaultGame)

        // Unknown page mode values fall back to 全部与游戏分页.
        assertEquals(
            TodayPageMode.ALL_AND_GAMES,
            AppSettings(todayPageMode = "UNKNOWN").resolvedTodayPageMode,
        )

        val singleGame = AppSettings(
            todayHiddenGames = listOf(Game.GENSHIN.name, Game.STAR_RAIL.name),
            todayDefaultGame = Game.ZENLESS.name,
        ).normalizedToday()
        assertEquals(listOf(Game.ZENLESS), singleGame.visibleTodayGames)
        assertEquals(Game.ZENLESS, singleGame.resolvedTodayDefaultGame)

        val allScopeHidden = AppSettings(
            todayHiddenGames = Game.entries.map { it.name },
        ).normalizedToday()
        assertEquals(Game.entries, allScopeHidden.visibleTodayGames)
        assertTrue(allScopeHidden.todayHiddenGames.isEmpty())

        // Event list follows the active Today filter and hidden-game switches.
        assertEquals(Game.entries, all.todayEventGames)
        val filtered = AppSettings(todayGameFilter = Game.STAR_RAIL.name)
        assertEquals(listOf(Game.STAR_RAIL), filtered.todayEventGames)
        assertEquals(
            listOf(Game.STAR_RAIL, Game.ZENLESS),
            AppSettings(todayHiddenGames = listOf(Game.GENSHIN.name)).todayEventGames,
        )
        assertEquals(
            listOf(Game.STAR_RAIL, Game.ZENLESS),
            AppSettings(
                todayHiddenGames = listOf(Game.GENSHIN.name),
                todayPageMode = TodayPageMode.ALL_ONLY.key,
                todayGameFilter = Game.STAR_RAIL.name,
            ).normalizedToday().todayEventGames,
        )
        assertEquals(
            listOf(Game.STAR_RAIL),
            AppSettings(
                todayHiddenGames = listOf(Game.GENSHIN.name),
                todayPageMode = TodayPageMode.GAMES_ONLY.key,
            ).normalizedToday().todayEventGames,
        )
        assertEquals(
            listOf(Game.ZENLESS),
            AppSettings(
                todayHiddenGames = listOf(Game.GENSHIN.name),
                todayPageMode = TodayPageMode.GAMES_ONLY.key,
                todayGameFilter = Game.ZENLESS.name,
            ).normalizedToday().todayEventGames,
        )
    }

    @Test
    fun todayGamePageOrderFollowsProfilePriority() {
        val profiles = listOf(
            Profile(
                id = "a", game = Game.STAR_RAIL, uid = "1", server = "prod_gf_cn",
                name = "hsr", cookie = "", deviceFingerprint = "", deviceId = "", priority = 0,
            ),
            Profile(
                id = "b", game = Game.GENSHIN, uid = "2", server = "cn_gf01",
                name = "gi", cookie = "", deviceFingerprint = "", deviceId = "", priority = 1,
            ),
            Profile(
                id = "c", game = Game.STAR_RAIL, uid = "3", server = "prod_gf_cn",
                name = "hsr2", cookie = "", deviceFingerprint = "", deviceId = "", priority = 2,
            ),
        )
        assertEquals(
            listOf(Game.STAR_RAIL, Game.GENSHIN, Game.ZENLESS),
            orderTodayGamesByProfiles(profiles),
        )
    }

    @Test
    fun materialRotationMatchesServerDay() {
        // 2024-01-01 05:00 UTC = Monday 13:00 CN -> Mon/Thu group.
        assertEquals(0, GiMaterials.todayGroup(1704085200000L))
        // 2024-01-02 05:00 UTC = Tuesday -> Tue/Fri group.
        assertEquals(1, GiMaterials.todayGroup(1704171600000L))
        // 2024-01-03 05:00 UTC = Wednesday -> Wed/Sat group.
        assertEquals(2, GiMaterials.todayGroup(1704258000000L))
        // 2024-01-07 05:00 UTC = Sunday -> no rotation.
        assertNull(GiMaterials.todayGroup(1704603600000L))
        // Before 04:00 CN on Monday (2024-01-01 03:00 CN = 2023-12-31 19:00 UTC) still Sunday.
        assertNull(GiMaterials.todayGroup(1704049200000L))
        assertEquals(24, GiMaterials.all.count { !it.isWeapon })
        assertEquals(24, GiMaterials.all.count { it.isWeapon })
        assertTrue(GiMaterials.all.all { it.costedBy.isNotEmpty() })
        val freedom = GiMaterials.all.first { it.tag == "talentFreedom" }
        assertTrue("10000014" in freedom.costedBy)
        assertTrue(freedom.costedBy.all { it.length == 8 })
        val frost = GiMaterials.all.first { it.tag == "weaponFrostEmperor" }
        assertTrue(frost.costedBy.all { it.length == 5 })
    }
}


private class FakeHttpClient(
    private val handler: (url: String, headers: Map<String, String>, body: String?) -> HttpResult,
) : HttpClient() {
    val requests = mutableListOf<Triple<String, Map<String, String>, String?>>()

    override suspend fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
    ): HttpResult {
        requests += Triple(url, headers, body)
        return handler(url, headers, body)
    }
}

class InGameEventParserTest {
    @Test
    fun parsesCnDateTimeAndSummarizesActiveEvents() {
        assertEquals(1704052800000L, com.mt.wish.data.model.InGameEventParser.parseCnDateTime("2024-01-01 04:00:00"))
        val content = """
            {"retcode":0,"data":{"list":[
              {"ann_id":100,"title":"标题","banner":"https://example.com/banner.png","content":"<p>活动内容</p><p><img src=\"https://example.com/a.png\"></p><p>第二段</p>","lang":"zh-cn"}
            ],"pic_list":[]}}
        """.trimIndent()
        val meta = """
            {"retcode":0,"data":{"list":[{"type_id":1,"type_label":"活动","list":[
              {"ann_id":100,"title":"<b>版本活动</b>","subtitle":"副标题","banner":"","img":"","type":1,"end_time":"2030-01-01 04:00:00","lang":"zh-cn"},
              {"ann_id":101,"title":"非活动公告","type":2,"end_time":"2030-01-01 04:00:00"}
            ]}],"pic_list":[]}}
        """.trimIndent()
        val events = com.mt.wish.data.model.InGameEventParser.summarize(Game.GENSHIN, content, meta, nowMillis = 0L)
        assertEquals(1, events.size)
        assertEquals("版本活动", events[0].title)
        assertEquals("https://example.com/banner.png", events[0].banner)
        assertEquals(1893441600000L, events[0].endAtMillis)
        assertTrue(events[0].description.contains("<p>活动内容</p>"))
        assertTrue(events[0].description.contains("<img src=\"https://example.com/a.png\">"))
        assertEquals(3, events[0].blocks.size)
        assertEquals("活动内容", events[0].blocks[0].text)
        assertEquals("https://example.com/a.png", events[0].blocks[1].imageUrl)
        assertEquals("第二段", events[0].blocks[2].text)
    }

    @Test
    fun parsesRichAnnouncementHtmlIntoStructuredBlocks() {
        val richHtml = """
            <h1>活动说明</h1>
            <ul><li>第一项</li><li><strong>重点</strong></li></ul>
            <table>
              <tr><td>列1</td><td>列2</td></tr>
              <tr><td rowspan="2">A</td><td>B</td></tr>
            </table>
            <p>访问<a href="javascript:miHoYoGameJSSDK.openInBrowser('https://example.com/a?x=1&amp;y=2');">链接</a></p>
            <details><summary>更多</summary><p>展开内容</p></details>
        """.trimIndent()
        val escaped = richHtml.replace("\\", "\\\\").replace("\"", "\\\"")
        val content = """{"retcode":0,"data":{"list":[
            {"ann_id":200,"title":"标题","banner":"https://example.com/banner.png","content":"$escaped","lang":"zh-cn"}
        ],"pic_list":[]}}"""
        val meta = """{"retcode":0,"data":{"list":[{"type_id":1,"type_label":"活动","list":[
            {"ann_id":200,"title":"版本活动","type":1,"end_time":"2030-01-01 04:00:00","lang":"zh-cn"}
        ]}],"pic_list":[]}}"""
        val events = com.mt.wish.data.model.InGameEventParser.summarize(Game.GENSHIN, content, meta, nowMillis = 0L)
        val blocks = events.single().blocks
        assertEquals(com.mt.wish.data.model.EventContentBlockKind.HEADING, blocks[0].kind)
        assertEquals("活动说明", blocks[0].text)
        assertEquals(com.mt.wish.data.model.EventContentBlockKind.LIST_ITEM, blocks[1].kind)
        assertEquals("第一项", blocks[1].text)
        assertEquals(com.mt.wish.data.model.EventContentBlockKind.LIST_ITEM, blocks[2].kind)
        assertEquals("重点", blocks[2].text)
        assertTrue(blocks[2].spans.single().bold)
        val table = blocks.first { it.kind == com.mt.wish.data.model.EventContentBlockKind.TABLE }.table
        assertEquals(2, table.size)
        assertEquals("列1", table[0][0].text)
        assertEquals(2, table[1][0].rowspan)
        val paragraph = blocks.first { it.kind == com.mt.wish.data.model.EventContentBlockKind.PARAGRAPH }
        assertEquals("访问链接", paragraph.text)
        assertEquals("https://example.com/a?x=1&y=2", paragraph.spans.last().href)
        val summary = blocks.first { it.kind == com.mt.wish.data.model.EventContentBlockKind.SUMMARY }
        assertTrue(summary.detailsSummary)
        assertTrue(summary.detailsId > 0)
        assertEquals("更多", summary.text)
        val detailsContent = blocks.last()
        assertEquals(summary.detailsId, detailsContent.detailsId)
        assertEquals("展开内容", detailsContent.text)
    }

    @Test
    fun serializesCachedEventBlocksRoundTrip() {
        val event = com.mt.wish.data.model.InGameEvent(
            game = Game.GENSHIN,
            id = 300,
            title = "版本活动",
            description = "<p>正文</p>",
            blocks = listOf(
                com.mt.wish.data.model.EventContentBlock(
                    text = "正文",
                    kind = com.mt.wish.data.model.EventContentBlockKind.PARAGRAPH,
                    spans = listOf(com.mt.wish.data.model.EventTextSpan("正文", bold = true)),
                ),
                com.mt.wish.data.model.EventContentBlock(
                    kind = com.mt.wish.data.model.EventContentBlockKind.TABLE,
                    table = listOf(
                        listOf(
                            com.mt.wish.data.model.EventTableCell(
                                text = "A",
                                colspan = 2,
                                rowspan = 1,
                            ),
                        ),
                    ),
                ),
            ),
            banner = "https://example.com/b.png",
            endAtRaw = "2030-01-01 04:00:00",
            endAtMillis = 1893441600000L,
        )
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val decoded = json.decodeFromString<com.mt.wish.data.model.InGameEvent>(json.encodeToString(event))
        assertEquals(event, decoded)
    }
}

class PassportApiTest {
    @Test
    fun appSignDsMatchesFormula() {
        val expected = Signer.md5("salt=${Signer.MIYOUSHE_APP_SALT}&t=1700000000&r=abcdef")
        assertEquals("1700000000,abcdef,$expected", Signer.appSignDs(Signer.MIYOUSHE_APP_SALT, 1700000000, "abcdef"))
    }

    @Test
    fun signedBodyDsMatchesFormulaWithEscapedBody() {
        val body = "{\"dst_token_type\":2,\"src_token\":{\"token\":\"S\",\"token_type\":1},\"mid\":\"M\"}"
        val expected = Signer.md5("salt=${Signer.PASSPORT_EXCHANGE_SALT}&t=1700000000&r=abcdef&b=$body&q=")
        assertEquals(
            "1700000000,abcdef,$expected",
            Signer.signedBodyDs(Signer.PASSPORT_EXCHANGE_SALT, body, 1700000000, "abcdef"),
        )
    }

    @Test
    fun qrLoginCreateAndConfirmFlow() = runTest {
        val fake = FakeHttpClient { url, _, _ ->
            when {
                url.endsWith("/createQRLogin") -> HttpResult(200, """{"retcode":0,"data":{"url":"https://example.com/qr","ticket":"T1"}}""")
                url.endsWith("/queryQRLoginStatus") -> HttpResult(
                    200,
                    """{"retcode":0,"data":{"status":"Confirmed","tokens":[{"token_type":1,"token":"STOKEN"}],"user_info":{"aid":"10001","mid":"MID1"}}}""",
                )
                url.endsWith("/app/exchange") -> HttpResult(
                    200,
                    """{"retcode":0,"data":{"token":{"token":"EXCHANGED","token_type":2},"user_info":{"aid":"10001"},"expire_in_seconds":"3600"}}""",
                )
                else -> HttpResult(404, "")
            }
        }
        val api = MiHoYoPassportApi(fake)
        val ticket = api.createQrLogin("device-1")
        assertEquals("https://example.com/qr", ticket.url)
        assertEquals("T1", ticket.ticket)
        val status = api.queryQrLoginStatus("device-1", ticket.ticket)
        assertTrue(status is QrLoginStatus.Confirmed)
        status as QrLoginStatus.Confirmed
        assertEquals("10001", status.accountId)
        assertEquals("STOKEN", status.stoken)
        assertEquals("MID1", status.mid)
        val token = api.exchangePassportToken("STOKEN", "MID1", PassportTokenType.LTOKEN, "device-1")
        assertEquals("EXCHANGED", token.token)
        assertEquals("10001", token.uid)
        val exchangeRequest = fake.requests.last()
        assertTrue(exchangeRequest.first.endsWith("/account/ma-cn-session/app/exchange"))
        assertTrue(exchangeRequest.second.containsKey("DS"))
        assertEquals("application/json", exchangeRequest.second["Content-Type"])
    }

    @Test
    fun composesMiyousheV2Cookie() {
        val cookie = CookieComposer.composeMiyousheV2(
            accountId = "10001",
            mid = "MID1",
            stoken = "STOKEN",
            ltokenV2 = "LTOKEN",
            cookieTokenV2 = "CTOKEN",
        )
        assertEquals(
            "account_id_v2=10001;account_mid_v2=MID1;cookie_token_v2=CTOKEN;ltmid_v2=MID1;ltoken_v2=LTOKEN;ltuid_v2=10001;mid=MID1;stoken=STOKEN;stuid=10001;",
            cookie,
        )
        assertEquals(
            "mid=MID1;stoken=STOKEN;stuid=10001;",
            CookieComposer.appSigningCookie(cookie),
        )
        assertNull(CookieComposer.appSigningCookie("ltoken_v2=LTOKEN;ltuid_v2=10001;"))
    }

    @Test
    fun fetchesGameRolesByStoken() = runTest {
        val fake = FakeHttpClient { url, headers, _ ->
            when {
                url.endsWith("/binding/api/getUserGameRolesByStoken") -> HttpResult(
                    200,
                    """{"retcode":0,"message":"OK","data":{"list":[
                      {"game_biz":"hk4e_cn","game_uid":"100000001","nickname":"旅行者","level":"60","region":"cn_gf01","region_name":"天空岛"},
                      {"game_biz":"hkrpg_cn","game_uid":"100000002","nickname":"开拓者","level":70,"region":"prod_gf_cn","region_name":"星穹列车"},
                      {"game_biz":"nap_cn","game_uid":"100000003","nickname":"绳匠","level":50,"region":"prod_gf_cn","region_name":"国服"},
                      {"game_biz":"hk4e_global","game_uid":"800000001","nickname":"Traveler","level":60,"region":"os_usa","region_name":"America"}
                    ]}}""",
                )
                else -> HttpResult(404, "")
            }
        }
        val api = MiHoYoPassportApi(fake)
        val cookie = CookieComposer.composeMiyousheV2(
            accountId = "10001",
            mid = "MID1",
            stoken = "STOKEN",
            ltokenV2 = "LTOKEN",
            cookieTokenV2 = "CTOKEN",
        )
        val roles = api.getUserGameRolesByStoken(cookie, "device-1", "fp-1")
        assertEquals(3, roles.size)
        assertEquals(Game.GENSHIN, roles[0].game)
        assertEquals("100000001", roles[0].uid)
        assertEquals("旅行者", roles[0].nickname)
        assertEquals("cn_gf01", roles[0].server)
        assertEquals(Game.STAR_RAIL, roles[1].game)
        assertEquals("prod_gf_cn", roles[1].server)
        assertEquals(Game.ZENLESS, roles[2].game)
        val request = fake.requests.last()
        assertTrue(request.first.endsWith("/binding/api/getUserGameRolesByStoken"))
        assertEquals("mid=MID1;stoken=STOKEN;stuid=10001;", request.second["Cookie"])
        assertEquals("2", request.second["x-rpc-client_type"])
        assertEquals("device-1", request.second["x-rpc-device_id"])
        assertEquals("fp-1", request.second["x-rpc-device_fp"])
        assertTrue(request.second["DS"].orEmpty().isNotBlank())
    }
}

class CloudGachaTest {
    @Test
    fun providesCloudUrlsForGenshinAndStarRail() {
        assertEquals("https://ys.mihoyo.com/cloud/#/", CloudGacha.cloudUrl(Game.GENSHIN))
        assertEquals("https://sr.mihoyo.com/cloud/#/", CloudGacha.cloudUrl(Game.STAR_RAIL))
        assertNull(CloudGacha.cloudUrl(Game.ZENLESS))
    }

    @Test
    fun extractsGenshinWishHistoryUrl() {
        val url = "https://public-operation-hk4e.mihoyo.com/gacha_info/api/getGachaLog" +
            "?authkey_ver=1&sign_type=2&auth_appid=webview_gacha&authkey=abc%2Bdef%2F%3D&region=cn_gf01"
        assertEquals(url, CloudGacha.extractLink("GET $url HTTP/1.1"))
    }

    @Test
    fun extractsGenshinEventGachaUrl() {
        val url = "https://hk4e-api.mihoyo.com/event/gacha_info/api/getGachaLog" +
            "?authkey_ver=1&sign_type=2&authkey=xyz&region=cn_gf01"
        assertEquals(url, CloudGacha.extractLink(url))
    }

    @Test
    fun extractsGenshinUgcWishHistoryUrl() {
        val api = "https://public-operation-hk4e.mihoyo.com/gacha_info/api/getBeyondGachaLog" +
            "?authkey_ver=1&sign_type=2&auth_appid=webview_gacha&authkey=abc&region=cn_gf01"
        assertEquals(api, CloudGacha.extractLink("GET $api HTTP/1.1"))
        val web = "https://webstatic.mihoyo.com/hk4e/event/e20250716gacha/index.html" +
            "?authkey_ver=1&sign_type=2&authkey=xyz&region=cn_gf01"
        assertEquals(web, CloudGacha.extractLink(web))
    }

    @Test
    fun extractsStarRailWishHistoryUrl() {
        val url = "https://public-operation-hkrpg.mihoyo.com/common/gacha_record/api/getGachaLog" +
            "?authkey_ver=1&sign_type=2&auth_appid=webview_gacha&authkey=abc%2Bdef%2F%3D&region=prod_gf_cn"
        assertEquals(url, CloudGacha.extractLink("GET $url HTTP/1.1"))
    }

    @Test
    fun extractsWebstaticEventGachaUrl() {
        val url = "https://webstatic.mihoyo.com/hkrpg/event/e20211215gacha-v2/index.html" +
            "?authkey_ver=1&sign_type=2&authkey=xyz&region=prod_gf_cn"
        assertEquals(url, CloudGacha.extractLink(url))
    }

    @Test
    fun ignoresLinksWithoutAuthkeyOrNonCnHost() {
        assertNull(CloudGacha.extractLink("https://public-operation-hkrpg.mihoyo.com/common/gacha_record/api/getGachaLog?region=prod_gf_cn"))
        assertNull(CloudGacha.extractLink("https://public-operation-hkrpg.hoyoverse.com/common/gacha_record/api/getGachaLog?authkey=abc"))
        assertNull(CloudGacha.extractLink("https://example.com/gacha?authkey=abc"))
    }
}

class ProfileAvatarTest {
    @Test
    fun prefersCurHeadIconUrlAndNormalizesHttp() {
        val url = "https://act-webstatic.mihoyo.com/hk4e/avatar.png"
        val body = """{"retcode":0,"message":"OK","data":{
            "cur_head_icon_url":"http://act-webstatic.mihoyo.com/hk4e/avatar.png",
            "role":{"AvatarUrl":"https://example.com/other.png"}
        }}"""
        assertEquals(url, ProfileAvatarParser.parse(body))
    }

    @Test
    fun fallsBackToRoleAvatarAndHeadIconFields() {
        val hsr = """{"retcode":0,"message":"OK","data":{
            "cur_head_icon_url":"",
            "role":{"AvatarUrl":"https://act-webstatic.mihoyo.com/hkrpg/avatar.png"}
        }}"""
        assertEquals(
            "https://act-webstatic.mihoyo.com/hkrpg/avatar.png",
            ProfileAvatarParser.parse(hsr),
        )
        val gi = """{"retcode":0,"message":"OK","data":{
            "role":{"game_head_icon":"https://act-webstatic.mihoyo.com/hk4e/head.png"}
        }}"""
        assertEquals(
            "https://act-webstatic.mihoyo.com/hk4e/head.png",
            ProfileAvatarParser.parse(gi),
        )
    }

    @Test
    fun rejectsErrorResponse() {
        assertFailsWith<MiHoYoApiException> {
            ProfileAvatarParser.parse("""{"retcode":10001,"message":"Please login"}""")
        }
    }

    @Test
    fun resolvesGenshinMirrorPictureIdAndLegacyAvatarId() {
        val icons = mapOf("100210" to "UI_AvatarIcon_Neuvillette_Circle", "1" to "UI_AvatarIcon_PlayerBoy_Circle")
        val modern = """{"playerInfo":{"profilePicture":{"id":100210}}}"""
        assertEquals(
            "https://enka.network/ui/UI_AvatarIcon_Neuvillette_Circle.png",
            ProfileAvatarParser.parseGenshinMirror(modern, icons),
        )
        val legacy = """{"playerInfo":{"profilePicture":{"avatarId":10000005}}}"""
        assertEquals(
            "https://enka.network/ui/UI_AvatarIcon_PlayerBoy_Circle.png",
            ProfileAvatarParser.parseGenshinMirror(legacy, icons),
        )
    }

    @Test
    fun resolvesStarRailMirrorHeadIconAndParsesMappings() {
        val rawMap = """{"202042":{"Icon":"SpriteOutput/AvatarRoundIcon/Series/202042.png"}}"""
        val icons = ProfileAvatarParser.parseIconMap(rawMap, "Icon")
        val body = """{"detailInfo":{"headIcon":202042}}"""
        assertEquals(
            "https://enka.network/ui/hsr/SpriteOutput/AvatarRoundIcon/Series/202042.png",
            ProfileAvatarParser.parseStarRailMirror(body, icons),
        )
        val giMap = ProfileAvatarParser.parseIconMap(
            """{"1":{"iconPath":"UI_AvatarIcon_PlayerBoy_Circle"}}""",
            "iconPath",
        )
        assertEquals("UI_AvatarIcon_PlayerBoy_Circle", giMap["1"])
    }
}
