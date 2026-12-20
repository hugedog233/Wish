package com.mt.wish

import com.mt.wish.data.model.GachaMeta
import com.mt.wish.data.model.GachaRecord
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.UgcGachaMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ZzzGachaMetaTest {
    @Test
    fun resolvesAgentNamesAndIconByCatalogAndTemplate() {
        assertEquals("安比", GachaMeta.localizedName(Game.ZENLESS, "1011"))
        assertEquals("1011", GachaMeta.resolveId(Game.ZENLESS, "安比"))
        assertEquals(
            "https://act-webstatic.mihoyo.com/game_record/zzzv2/role_square_avatar/role_square_avatar_1011.png",
            GachaMeta.iconUrl(Game.ZENLESS, "1011"),
        )
        // Agents missing from the bundled catalog still derive the official square avatar URL.
        assertEquals(
            "https://act-webstatic.mihoyo.com/game_record/zzzv2/role_square_avatar/role_square_avatar_1999.png",
            GachaMeta.iconUrl(Game.ZENLESS, "1999"),
        )
    }

    @Test
    fun resolvesWEngineAndBangbooIconsFromCatalog() {
        val weaponIcon = GachaMeta.iconUrl(Game.ZENLESS, "12001").orEmpty()
        assertTrue(weaponIcon.startsWith("https://act-webstatic.mihoyo.com/darkmatter/nap/prod_gf_cn/"))
        assertTrue(weaponIcon.endsWith(".png"))
        val bangbooIcon = GachaMeta.iconUrl(Game.ZENLESS, "53001")
        assertTrue(bangbooIcon?.startsWith("https://act-webstatic.mihoyo.com/darkmatter/nap/prod_gf_cn/") == true)
        assertEquals("企鹅布", GachaMeta.localizedName(Game.ZENLESS, "53001"))
        assertNull(GachaMeta.iconUrl(Game.ZENLESS, "99999"))
        assertNull(GachaMeta.iconUrl(Game.GENSHIN, "1011"))
    }

    @Test
    fun repairsLegacyZzzRecordByBundledName() {
        val record = GachaRecord(
            id = "1",
            gachaType = "2",
            itemId = "",
            name = "安比",
            rankType = 5,
            time = "2026-01-01 00:00:00",
        )
        assertEquals("1011", GachaMeta.repair(Game.ZENLESS, record).itemId)
    }

    @Test
    fun resolvesBundledUgcCatalog() {
        assertEquals("过来这边", UgcGachaMeta.localizedName("250101"))
        assertEquals("ugc_ui_ugc_actionicon_uaggression01", UgcGachaMeta.iconResourceKey("250101"))
        assertEquals("250101", UgcGachaMeta.resolveId("过来这边"))
        val repaired = UgcGachaMeta.repair(
            GachaRecord(
                id = "1",
                gachaType = "20011",
                itemId = "",
                name = "过来这边",
                rankType = 3,
                time = "2025-01-01 00:00:00",
            ),
        )
        assertEquals("250101", repaired.itemId)
        assertEquals("互动动作", repaired.itemType)
    }
}
