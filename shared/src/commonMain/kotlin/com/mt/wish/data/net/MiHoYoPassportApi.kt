package com.mt.wish.data.net

import com.mt.wish.data.model.FetchedAccount
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.MiHoYoApiException
import com.mt.wish.data.model.Servers
import com.mt.wish.data.model.int
import com.mt.wish.data.model.jsonArrayOrNull
import com.mt.wish.data.model.jsonObjectOrNull
import com.mt.wish.data.model.str
import com.mt.wish.platform.nowMillis
import com.mt.wish.platform.randomUuid
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random

data class QrLoginTicket(val url: String, val ticket: String)

sealed interface QrLoginStatus {
    data object Unscanned : QrLoginStatus
    data object Scanned : QrLoginStatus
    data class Confirmed(
        val accountId: String,
        val stoken: String,
        val mid: String,
    ) : QrLoginStatus
}

enum class PassportTokenType(val rawValue: Int) {
    LTOKEN(2),
    COOKIE_TOKEN(4),
}

data class PassportToken(
    val token: String,
    val uid: String? = null,
    val expireInSeconds: Int? = null,
)

/**
 * 米游社 App 通行证登录接口。QR 登录只拿到 `stoken`，网页端与便笺接口使用的 `ltoken_v2` /
 * `cookie_token_v2` 需经 `account/ma-cn-session/app/exchange` 换票取得。
 */
class MiHoYoPassportApi(
    private val http: HttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val lifecycleId: String = randomUuid().lowercase()

    suspend fun createQrLogin(deviceId: String): QrLoginTicket {
        val body = "{}"
        val response = http.execute(
            method = "POST",
            url = QR_CREATE_URL,
            headers = qrHeaders(deviceId),
            body = body,
        )
        val data = parseData(response)
        val url = data.str("url") ?: throw MiHoYoApiException(-1, "二维码响应缺少 url")
        val ticket = data.str("ticket") ?: throw MiHoYoApiException(-1, "二维码响应缺少 ticket")
        return QrLoginTicket(url = url, ticket = ticket)
    }

    suspend fun queryQrLoginStatus(deviceId: String, ticket: String): QrLoginStatus {
        val body = buildJsonObject { put("ticket", ticket) }.toString()
        val response = http.execute(
            method = "POST",
            url = QR_QUERY_URL,
            headers = qrHeaders(deviceId),
            body = body,
        )
        val data = parseData(response)
        return when (val status = data.str("status")) {
            "Confirmed" -> {
                val tokens = data["tokens"]?.jsonArrayOrNull().orEmpty()
                val stoken = tokens.firstOrNull()?.jsonObjectOrNull()?.str("token").orEmpty()
                val userInfo = data["user_info"]?.jsonObjectOrNull()
                val accountId = userInfo?.str("aid")
                    ?: userInfo?.str("uid")
                    ?: userInfo?.str("account_id")
                    ?: throw MiHoYoApiException(-1, "扫码确认响应缺少账号 ID")
                val mid = userInfo?.str("mid").orEmpty()
                if (stoken.isBlank() || mid.isBlank()) {
                    throw MiHoYoApiException(-1, "扫码确认响应缺少登录凭据")
                }
                QrLoginStatus.Confirmed(accountId = accountId, stoken = stoken, mid = mid)
            }

            "Scanned" -> QrLoginStatus.Scanned
            "Init", "Created", "Unscanned" -> QrLoginStatus.Unscanned
            null -> QrLoginStatus.Unscanned
            else -> throw MiHoYoApiException(-1, "未识别的扫码状态：$status")
        }
    }

    suspend fun exchangePassportToken(
        stoken: String,
        mid: String,
        target: PassportTokenType,
        deviceId: String,
        deviceFingerprint: String = "",
    ): PassportToken {
        val rawBody = buildString {
            append("{\"dst_token_type\":")
            append(target.rawValue)
            append(",\"src_token\":{\"token\":")
            append(jsonString(stoken))
            append(",\"token_type\":1},\"mid\":")
            append(jsonString(mid))
            append('}')
        }
        val body = escapeExchangeBody(rawBody)
        val headers = buildMap {
            put("Accept", "application/json")
            put("Content-Type", "application/json")
            put("User-Agent", MIYOUSHE_APP_UA)
            put("x-rpc-app_version", MIYOUSHE_APP_VERSION)
            put("x-rpc-client_type", "2")
            put("x-rpc-app_id", "bll8iq97cem8")
            put("x-rpc-game_biz", "bbs_cn")
            put("x-rpc-device_id", deviceId)
            put("x-rpc-device_model", "Android")
            put("x-rpc-sys_version", MIYOUSHE_SYS_VERSION)
            put("x-rpc-sdk_version", PASSPORT_SDK_VERSION)
            put("x-rpc-account_version", PASSPORT_SDK_VERSION)
            put("x-rpc-lifecycle_id", lifecycleId)
            if (deviceFingerprint.isNotBlank()) put("x-rpc-device_fp", deviceFingerprint)
            put("DS", Signer.signedBodyDs(Signer.PASSPORT_EXCHANGE_SALT, body))
        }
        val response = http.execute(
            method = "POST",
            url = TOKEN_EXCHANGE_URL,
            headers = headers,
            body = body,
        )
        val data = parseData(response)
        val tokenObj = data["token"]?.jsonObjectOrNull() ?: throw MiHoYoApiException(-1, "换票响应缺少 token")
        val token = tokenObj.str("token")?.trim().orEmpty()
        if (token.isBlank()) throw MiHoYoApiException(-1, "换票响应缺少有效凭据")
        val userInfo = data["user_info"]?.jsonObjectOrNull()
        val uid = userInfo?.str("aid") ?: userInfo?.str("uid")
        return PassportToken(
            token = token,
            uid = uid,
            expireInSeconds = data.str("expire_in_seconds")?.toIntOrNull(),
        )
    }

    /**
     * Fetches every CN game role bound to the account behind [cookie] using the stoken route
     * (`api-takumi.miyoushe.com/binding/api/getUserGameRolesByStoken`).
     */
    suspend fun getUserGameRolesByStoken(
        cookie: String,
        deviceId: String,
        deviceFingerprint: String = "",
    ): List<FetchedAccount> {
        val signingCookie = CookieComposer.appSigningCookie(cookie)
            ?: throw MiHoYoApiException(-9999, "登录凭据不完整，请重新登录后重试。")
        val headers = buildMap {
            put("User-Agent", MIYOUSHE_APP_UA)
            put("Referer", "https://webstatic.mihoyo.com")
            put("X-Requested-With", "com.mihoyo.hyperion")
            put("x-rpc-app_version", MIYOUSHE_APP_VERSION)
            put("x-rpc-client_type", "2")
            put("x-rpc-device_id", deviceId)
            put("DS", Signer.appSignDs(Signer.MIYOUSHE_APP_SALT))
            put("Cookie", signingCookie)
            if (deviceFingerprint.isNotBlank()) put("x-rpc-device_fp", deviceFingerprint)
        }
        val response = http.execute("GET", ROLES_URL, headers)
        val data = parseData(response)
        return data["list"]?.jsonArrayOrNull().orEmpty().mapNotNull { element ->
            val item = element.jsonObjectOrNull() ?: return@mapNotNull null
            val game = when (item.str("game_biz").orEmpty().lowercase()) {
                "hk4e_cn" -> Game.GENSHIN
                "hkrpg_cn" -> Game.STAR_RAIL
                "nap_cn" -> Game.ZENLESS
                else -> null
            } ?: return@mapNotNull null
            val uid = item.str("game_uid")?.trim().orEmpty()
            if (uid.isEmpty()) return@mapNotNull null
            FetchedAccount(
                game = game,
                uid = uid,
                nickname = item.str("nickname").orEmpty().trim(),
                server = Servers.detect(uid, game),
                level = item.int("level") ?: item.str("level")?.toIntOrNull() ?: 0,
                regionName = item.str("region_name").orEmpty(),
            )
        }
    }

    /** Fetches the device fingerprint used as `x-rpc-device_fp` on 米游社 record requests. */
    suspend fun getDeviceFingerprint(deviceId: String, game: Game): String {
        val seedId = buildString(16) {
            repeat(16) { append(HEX[Random.nextInt(HEX.length)]) }
        }
        val fpDeviceId = Signer.md5(deviceId + "0.0")
        val seedTime = "${nowMillis()}000"
        val initialFp = Signer.md5(fpDeviceId + "seed").take(13)
        val extFields = miyousheExtFields(deviceId)
        val body = buildJsonObject {
            put("seed_id", seedId)
            put("device_id", fpDeviceId)
            put("platform", "1")
            put("seed_time", seedTime)
            put("ext_fields", extFields)
            put("app_name", game.hoyoBizId + "_cn")
            put("device_fp", initialFp)
        }.toString()
        val response = http.execute(
            method = "POST",
            url = DEVICE_FP_URL,
            headers = mapOf(
                "Content-Type" to "application/json",
                "User-Agent" to MIYOUSHE_APP_UA,
            ),
            body = body,
        )
        val data = parseData(response)
        return data.str("device_fp").orEmpty()
    }

    private fun qrHeaders(deviceId: String): Map<String, String> = mapOf(
        "Content-Type" to "application/json",
        "x-rpc-app_id" to QR_APP_ID,
        "x-rpc-client_type" to "3",
        "x-rpc-device_id" to deviceId,
        "User-Agent" to QR_USER_AGENT,
    )

    private fun parseData(response: HttpResult): JsonObject {
        if (response.code !in 200..299) {
            throw MiHoYoApiException(response.code, "HTTP ${response.code}：请求失败")
        }
        val root = runCatching { json.parseToJsonElement(response.body).jsonObject }.getOrNull()
            ?: throw MiHoYoApiException(-1, "响应不是有效的 JSON")
        val retcode = root.int("retcode") ?: 0
        if (retcode != 0) {
            val message = root.str("message").orEmpty()
            throw MiHoYoApiException(retcode, message.ifBlank { "请求失败（$retcode）" })
        }
        return root["data"]?.jsonObjectOrNull() ?: root
    }

    private fun miyousheExtFields(deviceId: String): String = buildString {
        append("{\"ramCapacity\":\"3746\",\"hasVpn\":\"0\",\"proxyStatus\":\"0\",")
        append("\"screenBrightness\":\"0.550\",\"packageName\":\"com.miHoYo.mhybbs\",")
        append("\"romRemain\":\"100513\",\"deviceName\":\"Android\",\"isJailBreak\":\"0\",")
        append("\"buildTime\":\"1706406805675\",\"ramRemain\":\"97\",\"cpuCores\":\"6\",")
        append("\"cpuType\":\"CPU_TYPE_ARM64\",\"packageVersion\":\"2.20.1\",")
        append("\"batteryStatus\":\"45\",\"appUpdateTimeDiff\":\"1707130080397\",")
        append("\"appMemory\":\"57\",\"screenSize\":\"1080x2400\",\"vendor\":\"--\",")
        append("\"model\":\"Android\",\"IDFV\":\"")
        append(deviceId.uppercase())
        append("\",\"romCapacity\":\"488153\",\"isPushEnabled\":\"1\",")
        append("\"appInstallTimeDiff\":\"1696756955347\",\"osVersion\":\"12\",")
        append("\"chargeStatus\":\"1\",\"isSimInserted\":\"1\",\"networkType\":\"WIFI\"}")
    }

    private fun jsonString(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
        append('"')
    }

    private fun escapeExchangeBody(body: String): String = buildString(body.length + 16) {
        for (ch in body) {
            when (ch) {
                '\'', '\u2028', '\u2029', '&', '<', '=', '>' ->
                    append("\\u").append(ch.code.toString(16).padStart(4, '0'))

                else -> append(ch)
            }
        }
    }

    companion object {
        private const val QR_APP_ID = "ddxf5dufpuyo"
        private const val QR_USER_AGENT = "HYPContainer/1.3.3.182"
        private const val QR_CREATE_URL =
            "https://passport-api.mihoyo.com/account/ma-cn-passport/app/createQRLogin"
        private const val QR_QUERY_URL =
            "https://passport-api.mihoyo.com/account/ma-cn-passport/app/queryQRLoginStatus"
        private const val TOKEN_EXCHANGE_URL =
            "https://passport-api.mihoyo.com/account/ma-cn-session/app/exchange"
        private const val ROLES_URL =
            "https://api-takumi.miyoushe.com/binding/api/getUserGameRolesByStoken"
        private const val DEVICE_FP_URL = "https://public-data-api.mihoyo.com/device-fp/api/getFp"
        private const val MIYOUSHE_APP_UA =
            "Mozilla/5.0 (Linux; Android 12) Mobile miHoYoBBS/2.119.0"
        private const val MIYOUSHE_APP_VERSION = "2.119.0"
        private const val MIYOUSHE_SYS_VERSION = "12"
        private const val PASSPORT_SDK_VERSION = "2.44.0"
        private const val HEX = "0123456789abcdef"
    }
}
