package com.mt.wish.data.model

import com.mt.wish.platform.nowMillis

data class GiMaterial(
    val tag: String,
    val name: String,
    val weekdayGroup: Int,
    val isWeapon: Boolean,
    val itemId: Int,
    val costedBy: List<String> = emptyList(),
)

/**
 * Genshin talent/weapon material rotation with Simplified Chinese names.
 *
 * [weekdayGroup]: 0 = 周一/周四, 1 = 周二/周五, 2 = 周三/周六; Sundays have no rotation.
 */
object GiMaterials {
    val groupLabels = listOf("周一 / 周四", "周二 / 周五", "周三 / 周六")
    val shortGroupLabels = listOf("周一＆四", "周二＆五", "周三＆六")
    val filterLabels = listOf("周日", "周一＆四", "周二＆五", "周三＆六")

    val all: List<GiMaterial> = listOf(
        GiMaterial("talentFreedom", "「自由」", 0, false, 104303, listOf("10000014", "10000021", "10000029", "10000033", "10000039", "10000043", "10000062", "10000128")),
        GiMaterial("talentResistance", "「抗争」", 1, false, 104306, listOf("10000003", "10000016", "10000020", "10000032", "10000034", "10000041", "10000051", "10000129", "10000132")),
        GiMaterial("talentBallad", "「诗文」", 2, false, 104309, listOf("10000006", "10000015", "10000022", "10000031", "10000038", "10000045", "10000080", "10000115", "10000123")),
        GiMaterial("talentProsperity", "「繁荣」", 0, false, 104312, listOf("10000026", "10000027", "10000035", "10000042", "10000060", "10000063", "10000092")),
        GiMaterial("talentDiligence", "「勤劳」", 1, false, 104315, listOf("10000023", "10000036", "10000037", "10000046", "10000047", "10000064", "10000077", "10000108")),
        GiMaterial("talentGold", "「黄金」", 2, false, 104318, listOf("10000024", "10000025", "10000030", "10000044", "10000048", "10000082", "10000093", "10000126")),
        GiMaterial("talentTransience", "「浮世」", 0, false, 104322, listOf("10000049", "10000050", "10000054", "10000059", "10000061", "10000109")),
        GiMaterial("talentElegance", "「风雅」", 1, false, 104325, listOf("10000002", "10000056", "10000057", "10000065", "10000066")),
        GiMaterial("talentLight", "「天光」", 2, false, 104328, listOf("10000052", "10000053", "10000055", "10000058", "10000094")),
        GiMaterial("talentAdmonition", "「诤言」", 0, false, 104331, listOf("10000069", "10000071", "10000072", "10000076")),
        GiMaterial("talentIngenuity", "「巧思」", 1, false, 104334, listOf("10000068", "10000073", "10000074", "10000078", "10000081")),
        GiMaterial("talentPraxis", "「笃行」", 2, false, 104337, listOf("10000067", "10000070", "10000075", "10000079", "10000097")),
        GiMaterial("talentEquity", "「公平」", 0, false, 104340, listOf("10000084", "10000087", "10000091", "10000095")),
        GiMaterial("talentJustice", "「正义」", 1, false, 104343, listOf("10000085", "10000088", "10000089", "10000098", "10000112")),
        GiMaterial("talentOrder", "「秩序」", 2, false, 104346, listOf("10000083", "10000086", "10000090", "10000096", "10000099")),
        GiMaterial("talentContention", "「角逐」", 0, false, 104349, listOf("10000102", "10000106", "10000110", "10000114")),
        GiMaterial("talentKindling", "「焚燔」", 1, false, 104352, listOf("10000101", "10000103", "10000105", "10000107")),
        GiMaterial("talentConflict", "「纷争」", 2, false, 104355, listOf("10000100", "10000104", "10000111", "10000113", "10000116")),
        GiMaterial("talentMoonlight", "「月光」", 0, false, 104358, listOf("10000119", "10000125")),
        GiMaterial("talentElysium", "「乐园」", 1, false, 104361, listOf("10000121", "10000122", "10000127", "10000131")),
        GiMaterial("talentVagrancy", "「浪迹」", 2, false, 104364, listOf("10000120", "10000124", "10000130", "10000133")),
        GiMaterial("talentCharity", "「慈爱」", 0, false, 104367, listOf("10000136", "10000149", "10000150")),
        GiMaterial("talentFortitude", "「坚忍」", 1, false, 104370, listOf("10000140", "10000148")),
        GiMaterial("talentGlory", "「荣光」", 2, false, 104373, listOf("10000137", "10000143", "10000147")),
        GiMaterial("weaponDecarabian", "「高塔孤王」", 0, true, 114004, listOf("11101", "11201", "11301", "11401", "11404", "11410", "11415", "11424", "11501", "11518", "12301", "12402", "12411", "12503", "13517", "14101", "14201", "14301", "14401", "14404", "15301", "15402", "15409", "15412")),
        GiMaterial("weaponBorealWolf", "「凛风奔狼」", 1, true, 114008, listOf("11302", "11402", "11409", "11412", "11502", "12101", "12201", "12302", "12403", "12501", "12515", "13405", "13409", "13419", "14302", "14402", "14410", "14413", "14426", "14501", "15101", "15201", "15302", "15403", "15501", "15503")),
        GiMaterial("weaponGladiator", "「狮牙斗士」", 2, true, 114012, listOf("11303", "11403", "11413", "11503", "12303", "12401", "12404", "12418", "12502", "13101", "13201", "13407", "13502", "14303", "14403", "14412", "14502", "15303", "15401", "15404", "15410", "15413", "15502", "15515")),
        GiMaterial("weaponGuyun", "「孤云寒林」", 0, true, 114016, listOf("11304", "11405", "11408", "11504", "12407", "12410", "13301", "13403", "13505", "14304", "14405", "14408", "14424", "14505", "15304", "15405", "15408", "15508")),
        GiMaterial("weaponElixir", "「雾海云间」", 1, true, 114020, listOf("11305", "11406", "11505", "12305", "12405", "12408", "12504", "13302", "13401", "13404", "13408", "13507", "14305", "14406", "14409", "14515", "15305", "15406")),
        GiMaterial("weaponAerosiderite", "「漆黑陨铁」", 2, true, 114024, listOf("11306", "11407", "11438", "11519", "12306", "12406", "12409", "12412", "13303", "13402", "13406", "13501", "13504", "14407", "14504", "15407", "15411", "15426", "15435")),
        GiMaterial("weaponDistantSea", "「远海夷地」", 0, true, 114028, listOf("11414", "11509", "11514", "12416", "14414", "14415", "14506")),
        GiMaterial("weaponNarukami", "「鸣神御灵」", 1, true, 114032, listOf("11422", "11510", "12414", "12510", "14518", "15414", "15415", "15416", "15509")),
        GiMaterial("weaponKijinMask", "「今昔剧画」", 2, true, 114036, listOf("11416", "13414", "13415", "13416", "13432", "13509", "14509", "15507")),
        GiMaterial("weaponTalisman", "「谧林涓露」", 0, true, 114040, listOf("11417", "11418", "11511", "11512", "12417", "13426", "14435", "15419")),
        GiMaterial("weaponOasisGarden", "「绿洲花园」", 1, true, 114044, listOf("12424", "13417", "13511", "14416", "14417", "14511", "14521")),
        GiMaterial("weaponScorchingMight", "「烈日威权」", 2, true, 114048, listOf("12415", "12511", "14512", "15417", "15418", "15424", "15511")),
        GiMaterial("weaponAncientChord", "「悠古弦音」", 0, true, 114052, listOf("11426", "11428", "11515", "12512", "13427", "15425", "15427", "15432", "15512")),
        GiMaterial("weaponDewdrop", "「纯圣露滴」", 1, true, 114056, listOf("11425", "11427", "11513", "12435", "13514", "14425", "14514", "15513")),
        GiMaterial("weaponPristineSea", "「无垢之海」", 2, true, 114060, listOf("12425", "12426", "12427", "13424", "13425", "13512", "13513", "14513")),
        GiMaterial("weaponSacrificialHeart", "「贡祭炽心」", 0, true, 114064, listOf("11430", "11431", "11435", "12431", "12438", "12514", "13515", "14430", "14516")),
        GiMaterial("weaponSacredLord", "「谵妄圣主」", 1, true, 114068, listOf("11432", "12432", "12513", "13430", "13431", "14431", "14517", "14519")),
        GiMaterial("weaponNightWind", "「神合秘烟」", 2, true, 114072, listOf("11516", "11517", "12430", "14427", "15430", "15431", "15434", "15514")),
        GiMaterial("weaponArtfulDevice", "「奇巧秘器」", 0, true, 114076, listOf("11433", "14433", "14434", "14520", "14523")),
        GiMaterial("weaponLongNightFlint", "「长夜燧火」", 1, true, 114080, listOf("13433", "13434", "13516", "15433", "15516")),
        GiMaterial("weaponFarNorthScions", "「终北遗嗣」", 2, true, 114084, listOf("11434", "12433", "12516", "14432", "14522")),
        GiMaterial("weaponPaleStarArmy", "「苍星军势」", 0, true, 114088, listOf("11436", "11522", "12436", "12517", "14436", "15436")),
        GiMaterial("weaponCellaredNectar", "「藏窖灵浆」", 1, true, 114092, listOf("11437", "11520", "13435", "14524")),
        GiMaterial("weaponFrostEmperor", "「凛雪帝皇」", 2, true, 114096, listOf("13436", "14437", "14525", "15437", "15517")),
    )

    private const val HOUR_MS = 3_600_000L
    private const val DAY_MS = 86_400_000L
    private const val CN_OFFSET_MS = 8 * HOUR_MS

    /** Rotation group for the current CN server day; resets at 04:00 (UTC+8). */
    fun todayGroup(nowMillis: Long = nowMillis()): Int? {
        // Server local time shifted so that the day starts at 04:00.
        val shifted = nowMillis + CN_OFFSET_MS - 4 * HOUR_MS
        val dayNumber = shifted / DAY_MS
        // 1970-01-01 was a Thursday, so Monday-based day-of-week = (dayNumber + 3) mod 7.
        val mondayBased = (((dayNumber + 3) % 7 + 7) % 7).toInt()
        return when (mondayBased) {
            0, 3 -> 0 // Mon / Thu
            1, 4 -> 1 // Tue / Fri
            2, 5 -> 2 // Wed / Sat
            else -> null // Sunday
        }
    }

    fun filtered(group: Int?, weapon: Boolean): List<GiMaterial> =
        all.filter { it.isWeapon == weapon && (group == null || it.weekdayGroup == group) }
}
