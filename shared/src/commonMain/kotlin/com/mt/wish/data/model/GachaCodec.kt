package com.mt.wish.data.model

import com.mt.wish.platform.nowMillis
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * UIGF v4 / SRGF v1 / GIGF (UIGF v2-v3 JSON) import and UIGF v4 export.
 * Plain JSON elements keep compatibility with string or numeric identifiers from third-party tools.
 */
object GachaCodec {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val prettyJson = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true }

    data class ImportResult(
        val profiles: List<GachaProfile>,
        val format: String,
        val sourceApp: String? = null,
        val exportedAt: String? = null,
    )

    fun importText(text: String): ImportResult {
        val root = json.parseToJsonElement(text).jsonObjectOrNull()
            ?: throw IllegalArgumentException("文件内容不是 JSON 对象")
        val info = root["info"]?.jsonObjectOrNull()
        val sourceApp = scalar(info?.get("export_app"))
        val exportedAt = scalar(info?.get("export_timestamp")) ?: scalar(info?.get("export_time"))

        val gameBuckets = listOf("hk4e" to Game.GENSHIN, "hkrpg" to Game.STAR_RAIL, "nap" to Game.ZENLESS)
            .filter { root.containsKey(it.first) }
        val hasUgcBucket = root.containsKey("hk4e_ugc")
        val version = info?.get("version")?.let { scalar(it) }
        if (gameBuckets.isNotEmpty() || hasUgcBucket || version?.startsWith("v4") == true) {
            val profiles = mutableListOf<GachaProfile>()
            for ((bucket, game) in gameBuckets) {
                val array = root[bucket]?.jsonArrayOrNull() ?: continue
                for (profileElement in array) {
                    val profileObj = profileElement.jsonObjectOrNull() ?: continue
                    val uid = scalar(profileObj["uid"]) ?: continue
                    val serverTz = Servers.timeZoneDelta(Servers.detect(uid, game))
                    val timezone = intScalar(profileObj["timezone"]) ?: serverTz
                    val lang = scalar(profileObj["lang"]) ?: "zh-cn"
                    val records = parseRecords(profileObj["list"], game, timezone, serverTz)
                    profiles += GachaProfile(
                        uid = uid,
                        game = game,
                        timezone = serverTz,
                        lang = lang,
                        records = records,
                    )
                }
            }
            val ugcArray = root["hk4e_ugc"]?.jsonArrayOrNull()
            if (ugcArray != null) {
                for (profileElement in ugcArray) {
                    val profileObj = profileElement.jsonObjectOrNull() ?: continue
                    val uid = scalar(profileObj["uid"]) ?: continue
                    val serverTz = Servers.timeZoneDelta(Servers.detect(uid, Game.GENSHIN))
                    val timezone = intScalar(profileObj["timezone"]) ?: serverTz
                    val lang = scalar(profileObj["lang"]) ?: "zh-cn"
                    val records = parseUgcRecords(profileObj["list"], timezone, serverTz)
                    profiles += GachaProfile(
                        uid = uid,
                        game = Game.GENSHIN,
                        timezone = serverTz,
                        lang = lang,
                        records = records,
                        archive = GachaArchive.GENSHIN_UGC,
                    )
                }
            }
            if (profiles.isEmpty()) throw IllegalArgumentException("UIGF 文件中没有可导入的抽卡记录")
            return ImportResult(
                profiles = profiles,
                format = "UIGF v4",
                sourceApp = sourceApp,
                exportedAt = exportedAt,
            )
        }

        // SRGF v1: { "info": { "uid", "srgf_version", "region_time_zone", ... }, "list": [...] }
        if (info != null && root.containsKey("list") &&
            (info.containsKey("srgf_version") || (info.containsKey("region_time_zone") && !isGigfInfo(info)))
        ) {
            val uid = scalar(info["uid"]) ?: throw IllegalArgumentException("SRGF 文件缺少 UID")
            val lang = scalar(info["lang"]) ?: "zh-cn"
            val serverTz = Servers.timeZoneDelta(Servers.detect(uid, Game.STAR_RAIL))
            val timezone = intScalar(info["region_time_zone"]) ?: serverTz
            val records = parseRecords(root["list"], Game.STAR_RAIL, timezone, serverTz)
            return ImportResult(
                profiles = listOf(
                    GachaProfile(uid = uid, game = Game.STAR_RAIL, timezone = serverTz, lang = lang, records = records),
                ),
                format = "SRGF v1",
                sourceApp = sourceApp,
                exportedAt = exportedAt,
            )
        }

        // GIGF JSON (UIGF v2 / v3): Genshin only.
        if (info != null && root.containsKey("list")) {
            val uid = scalar(info["uid"]) ?: throw IllegalArgumentException("GIGF 文件缺少 UID")
            val lang = scalar(info["lang"]) ?: "zh-cn"
            val serverTz = Servers.timeZoneDelta(Servers.detect(uid, Game.GENSHIN))
            val timezone = intScalar(info["region_time_zone"]) ?: serverTz
            val records = parseRecords(root["list"], Game.GENSHIN, timezone, serverTz)
            return ImportResult(
                profiles = listOf(
                    GachaProfile(uid = uid, game = Game.GENSHIN, timezone = serverTz, lang = lang, records = records),
                ),
                format = "GIGF (UIGF v2/v3 JSON)",
                sourceApp = sourceApp,
                exportedAt = exportedAt,
            )
        }

        throw IllegalArgumentException("无法识别的抽卡记录文件格式（支持 UIGF v4、SRGF v1、GIGF JSON）")
    }

    private fun isGigfInfo(info: JsonObject): Boolean =
        info.containsKey("uigf_version") || info.containsKey("export_time")

    fun exportUigfV4(
        profiles: List<GachaProfile>,
        appVersion: String,
        exportTimestamp: Long = nowMillis() / 1000,
        previousFormat: String = "UIGF v4.2",
        version: String = "v4.2",
    ): String {
        val root = buildJsonObject {
            put("info", buildJsonObject {
                put("export_app", "Wish")
                put("export_app_version", appVersion)
                put("export_timestamp", exportTimestamp.toString())
                put("version", version)
                put("previous_format", previousFormat)
            })
            for ((bucket, game) in listOf("hk4e" to Game.GENSHIN, "hkrpg" to Game.STAR_RAIL, "nap" to Game.ZENLESS)) {
                val gameProfiles = profiles.filter {
                    it.archive == GachaArchive.MAIN && it.game == game
                }
                if (gameProfiles.isEmpty()) continue
                put(bucket, buildJsonArray {
                    for (profile in gameProfiles) {
                        val serverTz = Servers.timeZoneDelta(Servers.detect(profile.uid, game))
                        add(buildJsonObject {
                            put("uid", profile.uid)
                            put("lang", profile.lang)
                            put("timezone", serverTz)
                            put("list", buildJsonArray {
                                for (record in sortedForExport(profile.records)) {
                                    add(recordToUigfJson(game, record))
                                }
                            })
                        })
                    }
                })
            }
            if (version == "v4.2") {
                val ugcProfiles = profiles.filter { it.archive == GachaArchive.GENSHIN_UGC }
                if (ugcProfiles.isNotEmpty()) {
                    put("hk4e_ugc", buildJsonArray {
                        for (profile in ugcProfiles) {
                            val serverTz = Servers.timeZoneDelta(Servers.detect(profile.uid, Game.GENSHIN))
                            add(buildJsonObject {
                                put("uid", profile.uid)
                                put("lang", profile.lang)
                                put("timezone", serverTz)
                                put("list", buildJsonArray {
                                    for (record in sortedForExport(profile.records)) {
                                        add(recordToUgcJson(record))
                                    }
                                })
                            })
                        }
                    })
                }
            }
        }
        return prettyJson.encodeToString(JsonElement.serializer(), root)
    }

    private fun sortedForExport(records: List<GachaRecord>): List<GachaRecord> =
        records.sortedWith(
            compareBy<GachaRecord> { GachaTime.toMillis(it.time, 8) }
                .thenBy { it.id.toLongOrNull() ?: Long.MAX_VALUE },
        )

    private fun recordToUgcJson(record: GachaRecord): JsonObject = buildJsonObject {
        put("id", record.id)
        put("schedule_id", record.scheduleId.orEmpty())
        put("item_type", record.itemType?.takeIf { it.isNotBlank() } ?: UgcGachaMeta.typeLabel(record.itemId).orEmpty())
        put("item_id", record.itemId)
        put("item_name", UgcGachaMeta.localizedName(record.itemId) ?: record.name.orEmpty())
        put("rank_type", record.rankType.toString())
        put("time", record.time)
        put("op_gacha_type", record.gachaType)
    }

    private fun parseUgcRecords(
        element: JsonElement?,
        importedTimezone: Int,
        serverTimezone: Int,
    ): List<GachaRecord> {
        val array = element?.jsonArrayOrNull() ?: return emptyList()
        return array.mapNotNull { parseUgcRecord(it, importedTimezone, serverTimezone) }
    }

    private fun parseUgcRecord(
        element: JsonElement,
        importedTimezone: Int,
        serverTimezone: Int,
    ): GachaRecord? {
        val obj = element.jsonObjectOrNull() ?: return null
        val id = scalar(obj["id"])?.takeIf { it.isNotBlank() } ?: return null
        val opType = scalar(obj["op_gacha_type"]) ?: return null
        val itemId = scalar(obj["item_id"]) ?: ""
        val rawTime = scalar(obj["time"]) ?: return null
        val time = GachaTime.shift(rawTime, importedTimezone, serverTimezone) ?: rawTime
        val rawRank = intScalar(obj["rank_type"]) ?: UgcGachaMeta.rank(itemId) ?: 3
        return GachaRecord(
            id = id,
            gachaType = opType,
            itemId = itemId,
            itemType = scalar(obj["item_type"]) ?: UgcGachaMeta.typeLabel(itemId),
            name = scalar(obj["item_name"]) ?: scalar(obj["name"]),
            rankType = rawRank.coerceIn(2, 5),
            time = time,
            gachaId = "0",
            count = 1,
            scheduleId = scalar(obj["schedule_id"]),
        )
    }

    private fun recordToUigfJson(game: Game, record: GachaRecord): JsonObject = buildJsonObject {
        put("count", record.count.toString())
        if (game != Game.GENSHIN) {
            put("gacha_id", record.gachaId)
        }
        put("gacha_type", record.gachaType)
        if (game == Game.GENSHIN) {
            put("uigf_gacha_type", GachaPools.canonicalPoolKey(game, record.gachaType))
        }
        put("id", record.id)
        put("item_id", record.itemId)
        record.itemType?.let { put("item_type", it) }
        record.name?.let { put("name", it) }
        val rank = if (game == Game.ZENLESS) record.rankType - 1 else record.rankType
        put("rank_type", rank.toString())
        put("time", record.time)
    }

    private fun parseRecords(
        element: JsonElement?,
        game: Game,
        importedTimezone: Int,
        serverTimezone: Int,
    ): List<GachaRecord> {
        val array = element?.jsonArrayOrNull() ?: return emptyList()
        return array.mapNotNull { parseRecord(it, game, importedTimezone, serverTimezone) }
    }

    private fun parseRecord(
        element: JsonElement,
        game: Game,
        importedTimezone: Int,
        serverTimezone: Int,
    ): GachaRecord? {
        val obj = element.jsonObjectOrNull() ?: return null
        val id = scalar(obj["id"])?.takeIf { it.isNotBlank() } ?: return null
        val gachaType = scalar(obj["gacha_type"]) ?: return null
        val itemId = scalar(obj["item_id"]) ?: ""
        val rawTime = scalar(obj["time"]) ?: return null
        val time = GachaTime.shift(rawTime, importedTimezone, serverTimezone) ?: rawTime
        val rawRank = intScalar(obj["rank_type"]) ?: 3
        val rank = (if (game == Game.ZENLESS) rawRank + 1 else rawRank).coerceIn(3, 5)
        return GachaRecord(
            id = id,
            gachaType = gachaType,
            itemId = itemId,
            itemType = scalar(obj["item_type"]),
            name = scalar(obj["name"]),
            rankType = rank,
            time = time,
            gachaId = scalar(obj["gacha_id"]) ?: "0",
            count = intScalar(obj["count"]) ?: 1,
        )
    }

    fun mergeRecords(
        existing: List<GachaRecord>,
        incoming: List<GachaRecord>,
        overrideDuplicates: Boolean = true,
    ): List<GachaRecord> {
        val merged = LinkedHashMap<String, GachaRecord>()
        for (record in existing) merged[record.id] = record
        for (record in incoming) {
            if (!overrideDuplicates && merged.containsKey(record.id)) continue
            merged[record.id] = record
        }
        return merged.values.sortedWith(
            compareBy<GachaRecord> { GachaTime.toMillis(it.time, 8) }
                .thenBy { it.id.toLongOrNull() ?: Long.MAX_VALUE },
        )
    }

    private fun scalar(element: JsonElement?): String? {
        val primitive = element as? JsonPrimitive ?: return null
        val value = primitive.contentOrNull?.trim() ?: return null
        return value.ifEmpty { null }
    }

    private fun intScalar(element: JsonElement?): Int? {
        val primitive = element as? JsonPrimitive ?: return null
        return primitive.contentOrNull?.trim()?.toIntOrNull()
            ?: primitive.contentOrNull?.trim()?.toDoubleOrNull()?.toInt()
    }
}
