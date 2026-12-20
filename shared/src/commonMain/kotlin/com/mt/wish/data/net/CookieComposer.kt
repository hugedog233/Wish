package com.mt.wish.data.net

/** Assembles the normalized 米游社 Cookie text produced by QR login + passport token exchange. */
object CookieComposer {
    fun composeMiyousheV2(
        accountId: String,
        mid: String,
        stoken: String,
        ltokenV2: String,
        cookieTokenV2: String,
        cookieTokenUid: String? = null,
    ): String {
        val accountIDV2 = cookieTokenUid?.takeIf { it.isNotBlank() } ?: accountId
        val fields = listOf(
            "account_id_v2" to accountIDV2,
            "account_mid_v2" to mid,
            "cookie_token_v2" to cookieTokenV2,
            "ltmid_v2" to mid,
            "ltoken_v2" to ltokenV2,
            "ltuid_v2" to accountId,
            "mid" to mid,
            "stoken" to stoken,
            "stuid" to accountId,
        ).sortedBy { it.first }
        return fields
            .filter { it.second.isNotBlank() }
            .joinToString("") { "${it.first}=${it.second};" }
    }

    /** Parses a Cookie header into a key/value map, ignoring whitespace and empty values. */
    fun parse(cookie: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        cookie.split(';', '\n', '\r').forEach { segment ->
            val index = segment.indexOf('=')
            if (index <= 0) return@forEach
            val key = segment.substring(0, index).trim()
            val value = segment.substring(index + 1).trim()
            if (key.isNotEmpty() && value.isNotEmpty()) result[key] = value
        }
        return result
    }

    /**
     * Reads one cookie value from `Set-Cookie` response headers (case-insensitive name and header
     * lookup). Used for the short-lived `e_hkrpg_token` cookie issued by the badge role login.
     */
    fun cookieValueFromSetCookieHeaders(headers: Map<String, List<String>>, name: String): String? {
        val pattern = Regex("(?:^|[,\\s])" + Regex.escape(name) + "=([^;,\\s]+)")
        return headers.entries
            .filter { it.key.equals("Set-Cookie", ignoreCase = true) }
            .flatMap { it.value }
            .firstNotNullOfOrNull { header -> pattern.find(header)?.groupValues?.get(1)?.takeIf { it.isNotBlank() } }
    }

    /**
     * Cookie header needed by the 米游社 App-end signed routes (`getUserGameRolesByStoken`):
     * only `mid`, `stoken` and `stuid` are sent, sorted. Returns null when stoken credentials are
     * incomplete.
     */
    fun appSigningCookie(cookie: String): String? {
        val fields = parse(cookie)
        val mid = fields["mid"] ?: fields["account_mid_v2"] ?: fields["ltmid_v2"]
        val stoken = fields["stoken"]
        val stuid = fields["stuid"] ?: fields["ltuid_v2"] ?: fields["account_id_v2"] ?: fields["ltuid"]
        if (mid.isNullOrBlank() || stoken.isNullOrBlank() || stuid.isNullOrBlank()) return null
        val map = mapOf("mid" to mid, "stoken" to stoken, "stuid" to stuid)
        return map.keys.sorted().joinToString("") { "$it=${map[it]};" }
    }
}
