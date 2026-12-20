package com.mt.wish.data.model

import kotlinx.serialization.Serializable

/** Gacha record archive; `hk4e_ugc` is Genshin's 千星奇域颂愿, stored separately from normal wishes. */
@Serializable
enum class GachaArchive(val key: String) {
    MAIN(""),
    GENSHIN_UGC("hk4e_ugc"),
}

/**
 * One gacha entry in normalized UIGF form. `rankType` is 2/3/4/5; ZZZ's raw 2/3/4 values
 * are converted on import/export (see [GachaCodec]).
 */
@Serializable
data class GachaRecord(
    val id: String,
    val gachaType: String,
    val itemId: String,
    val itemType: String? = null,
    val name: String? = null,
    val rankType: Int = 3,
    val time: String,
    val gachaId: String = "0",
    val count: Int = 1,
    /** Explicit 5★ pity count when the source only returns five-star rows (HSR mini program). */
    val pity: Int? = null,
    /** 千星奇域卡池排期 ID (`schedule_id` in UIGF 4.2). */
    val scheduleId: String? = null,
) {
    val rankLabel: String
        get() = when (rankType) {
            5 -> "5★"
            4 -> "4★"
            2 -> "2★"
            else -> "3★"
        }
}

@Serializable
data class GachaProfile(
    val uid: String,
    val game: Game,
    val timezone: Int = 8,
    val lang: String = "zh-cn",
    val records: List<GachaRecord> = emptyList(),
    /** Current pity per pool from the HSR mini-program API when only five-star rows are available. */
    val currentPity: Map<String, Int> = emptyMap(),
    val archive: GachaArchive = GachaArchive.MAIN,
) {
    val isUgc: Boolean get() = archive == GachaArchive.GENSHIN_UGC

    val uidPrefix: String get() = if (isUgc) "UGC" else game.uidPrefix

    val displayGameName: String get() = if (isUgc) "千星奇域" else game.displayName

    val uidWithGame: String get() = when (archive) {
        GachaArchive.MAIN -> game.withUid(uid)
        GachaArchive.GENSHIN_UGC -> "${archive.key}-$uid"
    }
}

enum class GachaItemKind {
    CHARACTER,
    WEAPON,
    BANGBOO,
    UNKNOWN,
}

fun gachaItemKind(game: Game, itemId: String): GachaItemKind {
    if (itemId.toIntOrNull() == null) return GachaItemKind.UNKNOWN
    return when (game) {
        Game.GENSHIN -> when (itemId.length) {
            8 -> GachaItemKind.CHARACTER
            5 -> GachaItemKind.WEAPON
            else -> GachaItemKind.UNKNOWN
        }

        Game.STAR_RAIL -> when (itemId.length) {
            4 -> GachaItemKind.CHARACTER
            5 -> GachaItemKind.WEAPON
            else -> GachaItemKind.UNKNOWN
        }

        Game.ZENLESS -> when (itemId.length) {
            4 -> GachaItemKind.CHARACTER
            5 -> if ((itemId.toIntOrNull() ?: 0) >= 50000) GachaItemKind.BANGBOO else GachaItemKind.WEAPON
            else -> GachaItemKind.UNKNOWN
        }
    }
}

/** Pure UTC+offset clock helper used for UIGF `yyyy-MM-dd HH:mm:ss` fields. */
object GachaTime {
    private val regex = Regex("""^(\d{4})-(\d{2})-(\d{2}) (\d{2}):(\d{2}):(\d{2})$""")

    fun parse(raw: String, offsetHours: Int = 8): Long? {
        val match = regex.find(raw.trim()) ?: return null
        val values = match.groupValues.drop(1).map { it.toIntOrNull() ?: return null }
        val year = values[0]
        val month = values[1]
        val day = values[2]
        val hour = values[3]
        val minute = values[4]
        val second = values[5]
        if (month !in 1..12 || day !in 1..31 || hour !in 0..23 || minute !in 0..59 || second !in 0..59) return null
        val days = daysFromCivil(year, month, day)
        return days * 86_400_000L + (hour * 3600L + minute * 60L + second) * 1000L - offsetHours * 3_600_000L
    }

    fun format(epochMillis: Long, offsetHours: Int = 8): String {
        val local = epochMillis + offsetHours * 3_600_000L
        val days = floorDiv(local, 86_400_000L)
        val millisOfDay = local - days * 86_400_000L
        val (year, month, day) = civilFromDays(days)
        val secondsOfDay = (millisOfDay / 1000L).toInt()
        val hour = secondsOfDay / 3600
        val minute = (secondsOfDay % 3600) / 60
        val second = secondsOfDay % 60
        return "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-" +
            "${day.toString().padStart(2, '0')} ${hour.toString().padStart(2, '0')}:" +
            "${minute.toString().padStart(2, '0')}:${second.toString().padStart(2, '0')}"
    }

    fun shift(raw: String, fromOffsetHours: Int, toOffsetHours: Int): String? {
        if (fromOffsetHours == toOffsetHours) return raw
        val millis = parse(raw, fromOffsetHours) ?: return null
        return format(millis, toOffsetHours)
    }

    fun toMillis(raw: String, offsetHours: Int = 8): Long = parse(raw, offsetHours) ?: Long.MIN_VALUE

    private fun floorDiv(value: Long, divisor: Long): Long =
        if (value >= 0) value / divisor else -((-value + divisor - 1) / divisor)

    private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        var y = year.toLong()
        val m = month.toLong()
        if (m <= 2) y -= 1
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val mp = if (m > 2) m - 3 else m + 9
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    private fun civilFromDays(daysSinceEpoch: Long): Triple<Int, Int, Int> {
        val z = daysSinceEpoch + 719468
        val era = (if (z >= 0) z else z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val day = doy - (153 * mp + 2) / 5 + 1
        val month = mp + (if (mp < 10) 3 else -9)
        val year = y + (if (month <= 2) 1 else 0)
        return Triple(year.toInt(), month.toInt(), day.toInt())
    }
}

data class GachaPoolDef(
    val key: String,
    val label: String,
    val game: Game,
    val surinukable: Boolean = false,
    val sortOrder: Int = 0,
    val archive: GachaArchive = GachaArchive.MAIN,
    val topRarity: Int = 5,
)

data class GachaPool(
    val key: String,
    val label: String,
    val surinukable: Boolean = false,
    val archive: GachaArchive = GachaArchive.MAIN,
    val topRarity: Int = 5,
) {
    val isCharacterPool: Boolean
        get() = label.contains("角色") || label.contains("独家") || label.contains("联动")
}

object GachaPools {
    private val giPools = listOf(
        GachaPoolDef("301", "角色活动祈愿", Game.GENSHIN, surinukable = true, sortOrder = 0),
        GachaPoolDef("302", "武器活动祈愿", Game.GENSHIN, surinukable = true, sortOrder = 1),
        GachaPoolDef("500", "集录祈愿&溯光祈愿", Game.GENSHIN, sortOrder = 2),
        GachaPoolDef("200", "常驻祈愿", Game.GENSHIN, sortOrder = 3),
        GachaPoolDef("100", "初行者推荐祈愿", Game.GENSHIN, sortOrder = 4),
    )
    private val hsrPools = listOf(
        GachaPoolDef("11", "角色活动跃迁", Game.STAR_RAIL, surinukable = true, sortOrder = 0),
        GachaPoolDef("12", "光锥活动跃迁", Game.STAR_RAIL, surinukable = true, sortOrder = 1),
        GachaPoolDef("21", "联动角色跃迁", Game.STAR_RAIL, surinukable = true, sortOrder = 2),
        GachaPoolDef("22", "联动光锥跃迁", Game.STAR_RAIL, surinukable = true, sortOrder = 3),
        GachaPoolDef("1", "群星跃迁", Game.STAR_RAIL, sortOrder = 4),
        GachaPoolDef("2", "始发跃迁", Game.STAR_RAIL, sortOrder = 5),
    )
    private val zzzPools = listOf(
        GachaPoolDef("2", "独家频段", Game.ZENLESS, surinukable = true, sortOrder = 0),
        GachaPoolDef("3", "音擎频段", Game.ZENLESS, surinukable = true, sortOrder = 1),
        GachaPoolDef("5", "邦布频段", Game.ZENLESS, sortOrder = 2),
        GachaPoolDef("1", "常驻频段", Game.ZENLESS, sortOrder = 3),
    )
    private val ugcPools = listOf(
        GachaPoolDef(
            "1000",
            "常驻颂愿",
            Game.GENSHIN,
            sortOrder = 0,
            archive = GachaArchive.GENSHIN_UGC,
            topRarity = 4,
        ),
        GachaPoolDef(
            "2000",
            "活动颂愿",
            Game.GENSHIN,
            sortOrder = 1,
            archive = GachaArchive.GENSHIN_UGC,
            topRarity = 5,
        ),
    )

    fun knownPoolDefs(game: Game, archive: GachaArchive = GachaArchive.MAIN): List<GachaPoolDef> =
        if (archive == GachaArchive.GENSHIN_UGC) {
            ugcPools
        } else {
            when (game) {
                Game.GENSHIN -> giPools
                Game.STAR_RAIL -> hsrPools
                Game.ZENLESS -> zzzPools
            }
        }

    fun poolsFor(game: Game, archive: GachaArchive = GachaArchive.MAIN): List<GachaPool> =
        knownPoolDefs(game, archive).map {
            GachaPool(it.key, it.label, it.surinukable, it.archive, it.topRarity)
        }

    /** Raw API pool code -> the pity pool it shares (GI 400 is the second character banner). */
    fun canonicalPoolKey(game: Game, gachaType: String, archive: GachaArchive = GachaArchive.MAIN): String =
        if (archive == GachaArchive.GENSHIN_UGC) {
            when (gachaType) {
                "1000" -> "1000"
                "2000", "20011", "20012", "20021", "20022" -> "2000"
                else -> if (gachaType.startsWith("200")) "2000" else gachaType
            }
        } else {
            when (game) {
                Game.GENSHIN -> if (gachaType == "400") "301" else gachaType
                else -> gachaType
            }
        }

    /** Raw API gacha_type code expected by the API for a canonical pool. */
    fun apiGachaType(game: Game, poolKey: String, archive: GachaArchive = GachaArchive.MAIN): String =
        if (archive == GachaArchive.GENSHIN_UGC) {
            when (poolKey) {
                "1000" -> "1000"
                "2000" -> "2000"
                else -> poolKey
            }
        } else {
            poolKey
        }

    fun poolLabel(game: Game, gachaType: String, archive: GachaArchive = GachaArchive.MAIN): String {
        val key = canonicalPoolKey(game, gachaType, archive)
        return knownPoolDefs(game, archive).firstOrNull { it.key == key }?.label
            ?: unknownLabel(game, archive)
    }

    fun unknownLabel(game: Game, archive: GachaArchive = GachaArchive.MAIN): String =
        if (archive == GachaArchive.GENSHIN_UGC) {
            "未知颂愿"
        } else {
            when (game) {
                Game.GENSHIN -> "未知祈愿"
                Game.STAR_RAIL -> "未知跃迁"
                Game.ZENLESS -> "未知频段"
            }
        }

    fun filterLabel(game: Game, archive: GachaArchive = GachaArchive.MAIN): String =
        if (archive == GachaArchive.GENSHIN_UGC) {
            "颂愿种类"
        } else {
            when (game) {
                Game.GENSHIN -> "祈愿种类"
                Game.STAR_RAIL -> "跃迁种类"
                Game.ZENLESS -> "频道种类"
            }
        }

    fun isSurinukable(game: Game, gachaType: String, archive: GachaArchive = GachaArchive.MAIN): Boolean {
        if (archive == GachaArchive.GENSHIN_UGC) return false
        val key = canonicalPoolKey(game, gachaType, archive)
        return knownPoolDefs(game, archive).firstOrNull { it.key == key }?.surinukable == true
    }
}

data class FiveStarPull(
    val record: GachaRecord,
    val pity: Int,
)

data class GachaEntryView(
    val record: GachaRecord,
    val poolKey: String,
    val poolLabel: String,
    val drawCount: Int,
    val isSurinuked: Boolean,
) {
    val name: String get() = record.name?.takeIf { it.isNotBlank() } ?: record.itemId
    val pity: Int get() = drawCount

    fun nameFor(game: Game, archive: GachaArchive = GachaArchive.MAIN): String =
        if (archive == GachaArchive.GENSHIN_UGC) {
            UgcGachaMeta.localizedName(record.itemId) ?: name
        } else {
            GachaMeta.localizedName(game, record.itemId) ?: name
        }
}

data class StandardHitRate(
    val rate: Double,
    val cases: Int,
    val confidence: Int, // 0 insufficient, 1 low, 2 medium, 3 high
) {
    val confidenceLabel: String
        get() = when (confidence) {
            3 -> "可信度高"
            2 -> "可信度中等"
            1 -> "可信度低"
            else -> "数据量不足"
        }
}

data class PoolStats(
    val pool: GachaPool,
    val entries: List<GachaEntryView>,
    val totalPulls: Int,
    val fiveStarCount: Int,
    val currentPity: Int,
    val averagePity: Double?,
    val averageLimitedPity: Int?,
    val standardHitRate: StandardHitRate?,
    val appraisedLevel: Int,
    val fiveStars: List<GachaEntryView>,
) {
    val appraiserLabel: String
        get() = when (appraisedLevel) {
            5 -> "欧皇"
            4 -> "小欧"
            3 -> "正常"
            2 -> "非酋"
            else -> "非酋本酋"
        }
}

object GachaStatsCalculator {
    /** Full per-pool stats for every pool with at least one record, in canonical display order. */
    fun compute(
        game: Game,
        records: List<GachaRecord>,
        currentPity: Map<String, Int> = emptyMap(),
        archive: GachaArchive = GachaArchive.MAIN,
    ): List<PoolStats> {
        val byPool = LinkedHashMap<String, MutableList<GachaRecord>>()
        for (record in records) {
            val key = GachaPools.canonicalPoolKey(game, record.gachaType, archive)
            byPool.getOrPut(key) { mutableListOf() }.add(record)
        }
        val known = GachaPools.knownPoolDefs(game, archive)
        val orderedKeys = (known.map { it.key } + byPool.keys.filter { key ->
            known.none { it.key == key }
        }).distinct().filter { byPool[it]?.isNotEmpty() == true }

        return orderedKeys.map { key ->
            computePool(game, key, byPool.getValue(key), currentPity[key], archive)
        }
    }

    fun computePool(
        game: Game,
        poolKey: String,
        rawRecords: List<GachaRecord>,
        explicitCurrentPity: Int? = null,
        archive: GachaArchive = GachaArchive.MAIN,
    ): PoolStats {
        val repaired = if (archive == GachaArchive.GENSHIN_UGC) {
            rawRecords.map(UgcGachaMeta::repair)
        } else {
            GachaMeta.repair(game, rawRecords)
        }
        val sortedNewestFirst = repaired.sortedWith(
            compareByDescending<GachaRecord> { GachaTime.toMillis(it.time, 8) }
                .thenByDescending { it.id.toLongOrNull() ?: Long.MIN_VALUE }
                .thenByDescending { it.id },
        )
        val def = GachaPools.knownPoolDefs(game, archive).firstOrNull { it.key == poolKey }
        val topRarity = def?.topRarity ?: 5
        val entries = withDrawCounts(game, poolKey, sortedNewestFirst, archive)
        val fiveStars = entries.filter { it.record.rankType >= topRarity }
        val limited = fiveStars.filter { !it.isSurinuked }
        val hasNonTopRarity = sortedNewestFirst.any { it.rankType < topRarity }
        val hasExplicitPity = fiveStars.isNotEmpty() && fiveStars.all { it.record.pity != null }
        val total = when {
            sortedNewestFirst.isEmpty() -> explicitCurrentPity ?: 0
            hasExplicitPity && !hasNonTopRarity ->
                fiveStars.sumOf { it.drawCount } + (explicitCurrentPity ?: 0)
            else -> entries.size
        }
        val currentPity = explicitCurrentPity
            ?: entries.indexOfFirst { it.record.rankType >= topRarity }.let { if (it < 0) total else it }
        val sumDraws = fiveStars.sumOf { it.drawCount }
        val average = if (fiveStars.isNotEmpty()) sumDraws.toDouble() / fiveStars.size else null
        val averageLimited = if (fiveStars.isNotEmpty()) sumDraws / maxOf(limited.size, 1) else null
        val surinukable = GachaPools.isSurinukable(game, poolKey, archive)
        val rate = standardHitRate(fiveStars, surinukable)
        val judged = appraisedLevel(averageLimited ?: 0, surinukable)
        return PoolStats(
            pool = GachaPool(
                key = poolKey,
                label = def?.label ?: GachaPools.poolLabel(game, poolKey, archive),
                surinukable = def?.surinukable ?: false,
                archive = archive,
                topRarity = topRarity,
            ),
            entries = entries,
            totalPulls = total,
            fiveStarCount = fiveStars.size,
            currentPity = currentPity,
            averagePity = average,
            averageLimitedPity = averageLimited,
            standardHitRate = rate,
            appraisedLevel = judged,
            fiveStars = fiveStars,
        )
    }

    private fun withDrawCounts(
        game: Game,
        poolKey: String,
        newestFirst: List<GachaRecord>,
        archive: GachaArchive,
    ): List<GachaEntryView> {
        val surinukable = GachaPools.isSurinukable(game, poolKey, archive)
        val label = GachaPools.poolLabel(game, poolKey, archive)
        return newestFirst.mapIndexed { index, record ->
            val explicitPity = if (record.rankType >= 5) record.pity?.takeIf { it > 0 } else null
            val drawCount = if (explicitPity != null) {
                explicitPity
            } else {
                var computed = newestFirst.size - index
                for (next in index + 1 until newestFirst.size) {
                    if (newestFirst[next].rankType >= record.rankType) {
                        computed = next - index
                        break
                    }
                }
                computed
            }
            GachaEntryView(
                record = record,
                poolKey = poolKey,
                poolLabel = label,
                drawCount = drawCount,
                isSurinuked = isSurinuked(game, poolKey, surinukable, record),
            )
        }
    }

    private fun appraisedLevel(limitedAverage: Int, surinukable: Boolean): Int {
        if (!surinukable) return 1
        return when {
            limitedAverage <= 80 -> 5
            limitedAverage < 90 -> 4
            limitedAverage < 100 -> 3
            limitedAverage < 110 -> 2
            else -> 1
        }
    }

    private fun standardHitRate(fiveStarsNewestFirst: List<GachaEntryView>, surinukable: Boolean): StandardHitRate? {
        if (!surinukable) return null
        if (fiveStarsNewestFirst.isEmpty()) return StandardHitRate(0.0, 0, 0)
        val cases = mutableListOf<Boolean>()
        var previousWasSurinuked = false
        for (entry in fiveStarsNewestFirst.reversed()) {
            val current = entry.isSurinuked
            if (current) {
                cases += true
            } else if (!previousWasSurinuked) {
                cases += false
            }
            previousWasSurinuked = current
        }
        val rate = if (cases.size >= 3) cases.count { it }.toDouble() / cases.size else 0.0
        // Confidence is derived from the total number of 5★ entries, not from the deduplicated
        // hit-rate cases (guaranteed pulls after a loss are still 5★ entries).
        var confidence = when {
            fiveStarsNewestFirst.size >= 10 -> 3
            fiveStarsNewestFirst.size >= 5 -> 2
            fiveStarsNewestFirst.size >= 3 -> 1
            else -> 0
        }
        if (confidence == 3 && rate > 0.515) confidence = 2
        return StandardHitRate(rate = rate, cases = cases.size, confidence = confidence)
    }

    /** Whether a 5★ was a standard/off-banner ("歪了") pull. */
    fun isSurinuked(
        game: Game,
        gachaType: String,
        record: GachaRecord,
        archive: GachaArchive = GachaArchive.MAIN,
    ): Boolean {
        val surinukable = GachaPools.isSurinukable(game, gachaType, archive)
        return isSurinuked(game, gachaType, surinukable, record)
    }

    private fun isSurinuked(game: Game, gachaType: String, surinukable: Boolean, record: GachaRecord): Boolean {
        if (record.rankType < 5 || !surinukable) return true
        return when (game) {
            Game.STAR_RAIL -> record.itemId in HSR_STANDARD_FIVE_STARS
            Game.GENSHIN -> when (record.itemId) {
                in GI_STANDARD_FIVE_STARS -> true
                "10000042" -> !inRange(record.time, "2021-02-17 00:00:00", "2021-03-16 00:00:00")
                "10000069" -> !inRange(record.time, "2022-08-24 00:00:00", "2022-09-27 00:00:00")
                "10000079" -> !inRange(record.time, "2023-03-01 00:00:00", "2023-03-21 00:00:00")
                "10000109" -> !inRange(record.time, "2025-02-12 00:00:00", "2025-03-25 00:00:00")
                else -> false
            }

            Game.ZENLESS -> false
        }
    }

    private fun inRange(time: String, start: String, end: String): Boolean {
        val t = GachaTime.toMillis(time, 8)
        if (t == Long.MIN_VALUE) return false
        val s = GachaTime.toMillis(start, 8)
        val e = GachaTime.toMillis(end, 8)
        return t in s..e
    }

    private val HSR_STANDARD_FIVE_STARS = setOf(
        "1003", "1004", "1101", "1104", "1107", "1209", "1211",
        "23000", "23002", "23003", "23004", "23005", "23012", "23013",
    )

    private val GI_STANDARD_FIVE_STARS = setOf(
        "15502", "15501", "14502", "14501", "13505", "13502",
        "12502", "12501", "11501", "11502",
        "10000016", "10000003", "10000035", "10000041",
    )
}
