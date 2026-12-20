package com.mt.wish.data.model

import kotlinx.serialization.Serializable

/** Wish 只支持国服米游社账号。 */
@Serializable
enum class Region {
    MIYOUSHE,
}

data class ServerOption(
    val rawValue: String,
    val label: String,
    val region: Region = Region.MIYOUSHE,
    val timeZoneDelta: Int = 8,
)

/**
 * 国服服务器列表与 UID 推断（仅支持米游社国服分支）。
 */
object Servers {
    fun options(game: Game): List<ServerOption> = when (game) {
        Game.GENSHIN -> listOf(
            ServerOption("cn_gf01", "天空岛"),
            ServerOption("cn_qd01", "世界树"),
        )

        Game.STAR_RAIL -> listOf(
            ServerOption("prod_gf_cn", "星穹列车"),
            ServerOption("prod_qd_cn", "无名客"),
        )

        Game.ZENLESS -> listOf(
            ServerOption("prod_gf_cn", "国服"),
        )
    }

    /** Infers the CN server from a UID; any unrecognised prefix falls back to the first CN server. */
    fun detect(uid: String, game: Game): String {
        val trimmed = uid.trim()
        if (trimmed.isEmpty()) return options(game).first().rawValue
        val first = trimmed.firstOrNull()?.digitToIntOrNull() ?: return options(game).first().rawValue
        return when (game) {
            Game.GENSHIN -> when (first) {
                in 1..4 -> "cn_gf01"
                5 -> "cn_qd01"
                else -> "cn_gf01"
            }

            Game.STAR_RAIL -> when (first) {
                in 1..4 -> "prod_gf_cn"
                5 -> "prod_qd_cn"
                else -> "prod_gf_cn"
            }

            Game.ZENLESS -> "prod_gf_cn"
        }
    }

    fun region(serverRaw: String): Region = Region.MIYOUSHE

    fun region(serverRaw: String, game: Game): Region = Region.MIYOUSHE

    fun timeZoneDelta(serverRaw: String): Int = 8

    fun label(game: Game, serverRaw: String): String =
        options(game).firstOrNull { it.rawValue == serverRaw }?.label ?: serverRaw
}
