package com.mt.wish.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Profile(
    val id: String = "",
    val game: Game,
    val uid: String,
    val server: String,
    val name: String,
    val cookie: String = "",
    val deviceFingerprint: String = "",
    val deviceId: String = "",
    val priority: Int = 0,
    val allowNotification: Boolean = false,
    val sTokenV2: String? = null,
    val avatarUrl: String = "",
) {
    val uidWithGame: String get() = game.withUid(uid)

    val serverLabel: String get() = Servers.label(game, server)

    fun normalized(): Profile {
        val trimmedUid = uid.trim()
        return copy(
            uid = trimmedUid,
            name = name.trim().ifEmpty { trimmedUid },
            server = server.trim().ifEmpty { Servers.detect(trimmedUid, game) },
            cookie = cookie.trim(),
            deviceFingerprint = deviceFingerprint.trim(),
            deviceId = deviceId.trim(),
            avatarUrl = avatarUrl.trim(),
        )
    }
}

/** One game role returned by 米游社 `getUserGameRolesByStoken`. */
data class FetchedAccount(
    val game: Game,
    val uid: String,
    val nickname: String,
    val server: String,
    val level: Int = 0,
    val regionName: String = "",
)

/** Result of checking whether a profile is usable without calling the network. */
object ProfileValidation {
    fun uidError(game: Game, uid: String): String? {
        val value = uid.trim()
        if (value.isEmpty()) return "请输入 UID"
        if (!value.all { it.isDigit() }) return "UID 只能包含数字"
        val expectedMin = if (game == Game.ZENLESS) 8 else 9
        if (value.length < expectedMin) return "UID 长度不足"
        return null
    }
}
