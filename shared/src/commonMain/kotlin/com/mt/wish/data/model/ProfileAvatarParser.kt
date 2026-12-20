package com.mt.wish.data.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** Extracts role avatar URLs from official CN game-record and profile mirror responses. */
object ProfileAvatarParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(body: String): String? {
        val data = DailyNoteParser.parseResponse(body).jsonObjectOrNull() ?: return null
        return extractOfficial(data)
    }

    fun extractOfficial(data: JsonObject): String? {
        normalize(data.str("cur_head_icon_url"))?.let { return it }
        val role = data["role"]?.jsonObjectOrNull() ?: return null
        return normalize(role.str("AvatarUrl"))
            ?: normalize(role.str("avatar_url"))
            ?: normalize(role.str("game_head_icon"))
    }

    fun parseGenshinMirror(body: String, profilePictures: Map<String, String>): String? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val info = root["playerInfo"]?.jsonObjectOrNull() ?: return null
        val picture = info["profilePicture"]?.jsonObjectOrNull() ?: return null
        val pictureId = picture.int("id")?.toString()
            ?: giCostumeReverse[picture.int("costumeId")]?.toString()
            ?: giCostumeReverse[picture.int("avatarId")]?.toString()
            ?: return null
        val iconPath = profilePictures[pictureId]?.takeIf { it.isNotBlank() } ?: return null
        return "https://enka.network/ui/$iconPath.png"
    }

    fun parseStarRailMirror(body: String, profileAvatars: Map<String, String>): String? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val info = root["detailInfo"]?.jsonObjectOrNull() ?: return null
        val headIcon = info.int("headIcon")?.toString() ?: return null
        val iconPath = profileAvatars[headIcon]?.takeIf { it.isNotBlank() } ?: return null
        return "https://enka.network/ui/hsr/$iconPath"
    }

    fun parseIconMap(raw: String, field: String): Map<String, String> {
        val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return emptyMap()
        return buildMap {
            root.forEach { (key, element) ->
                val icon = element.jsonObjectOrNull()?.str(field)?.takeIf { it.isNotBlank() } ?: return@forEach
                put(key, icon)
            }
        }
    }

    private fun normalize(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        return when {
            value.startsWith("https://") -> value
            value.startsWith("http://") -> "https://" + value.removePrefix("http://")
            else -> null
        }
    }

    private val giCostumeReverse: Map<Int, Int> = mapOf(
        10000002 to 3400, 10000003 to 1500, 10000005 to 1, 10000006 to 300, 10000007 to 2,
        10000014 to 400, 10000015 to 200, 10000016 to 1600, 10000020 to 500, 10000021 to 100,
        10000022 to 2000, 10000023 to 600, 10000024 to 700, 10000025 to 800, 10000026 to 2800,
        10000027 to 900, 10000029 to 2100, 10000030 to 2500, 10000031 to 1000, 10000032 to 1100,
        10000033 to 2300, 10000034 to 1200, 10000035 to 1700, 10000036 to 1300, 10000037 to 2700,
        10000038 to 2600, 10000039 to 2200, 10000041 to 1800, 10000042 to 1900, 10000043 to 1400,
        10000044 to 2400, 10000045 to 3000, 10000046 to 2900, 10000047 to 3300, 10000048 to 3100,
        10000049 to 3600, 10000050 to 4100, 10000051 to 3200, 10000052 to 3900, 10000053 to 3500,
        10000054 to 4000, 10000055 to 4200, 10000056 to 3800, 10000057 to 4300, 10000058 to 4600,
        10000059 to 5000, 10000060 to 4800, 10000061 to 6700, 10000062 to 3700, 10000063 to 4500,
        10000064 to 4400, 10000065 to 4900, 10000066 to 4700, 10000067 to 5100, 10000068 to 5300,
        10000069 to 5200, 10000070 to 5600, 10000071 to 5500, 10000072 to 5400, 10000073 to 5700,
        10000074 to 5800, 10000075 to 6000, 10000076 to 5900, 10000077 to 6100, 10000078 to 6200,
        10000079 to 6300, 10000080 to 6400, 10000081 to 6500, 10000082 to 6600, 10000083 to 6800,
        10000084 to 6900, 10000085 to 7000, 10000086 to 7200, 10000087 to 7100, 10000088 to 7300,
        10000089 to 7400, 10000090 to 7600, 10000091 to 7500, 10000092 to 7700, 10000093 to 7800,
        10000094 to 7900, 10000095 to 8300, 10000096 to 8000, 10000097 to 8200, 10000098 to 8100,
        10000099 to 8400,
        200201 to 3401, 200301 to 1502, 200302 to 1501, 200601 to 301, 201401 to 401,
        201501 to 201, 201601 to 1601, 202101 to 101, 202501 to 801, 202701 to 901,
        202901 to 2101, 203101 to 1001, 203701 to 2701, 204101 to 1801, 204201 to 1901,
        204501 to 3001, 206101 to 6701, 206301 to 4501, 207001 to 5601, 320001 to 99999,
        71045 to 100050, 71100 to 100160, 72105 to 100010, 72158 to 100020, 72173 to 100030,
        72177 to 100040, 73038 to 100060, 73055 to 100070, 73220 to 100080, 73232 to 100090,
        74004 to 100110, 74007 to 100100, 74028 to 100120, 74053 to 100130, 74078 to 100140,
        74085 to 100150, 74196 to 100170,
    )
}
