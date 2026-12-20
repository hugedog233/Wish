package com.mt.wish.data.model

import kotlinx.serialization.Serializable

/**
 * The three supported games and their platform identifiers.
 *
 * The enum names are serialized into stored profiles and gacha files, so never rename them without
 * a migration.
 */
@Serializable
enum class Game(
    val displayName: String,
    val shortName: String,
    val uidPrefix: String,
    val hoyoBizId: String,
) {
    GENSHIN("原神", "原神", "GI", "hk4e"),
    STAR_RAIL("崩坏：星穹铁道", "星铁", "SR", "hkrpg"),
    ZENLESS("绝区零", "绝区零", "ZZ", "nap");

    val maxStamina: Int
        get() = when (this) {
            GENSHIN -> 200
            STAR_RAIL -> 300
            ZENLESS -> 240
        }

    /** Seconds needed to recover one point of primary stamina. */
    val staminaRecoverySeconds: Int
        get() = when (this) {
            GENSHIN -> 8 * 60
            STAR_RAIL -> 6 * 60
            ZENLESS -> 6 * 60
        }

    fun withUid(uid: String): String = "$uidPrefix-$uid"
}
