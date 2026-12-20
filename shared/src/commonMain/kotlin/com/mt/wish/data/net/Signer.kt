package com.mt.wish.data.net

import com.mt.wish.platform.nowMillis
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * 米游社 web-record DS signing.
 *
 *   verification = md5("salt=$salt&t=$time&r=$random&b=$body&q=$query")
 *   ds           = "$time,$random,$verification"
 */
object Signer {
    private const val MIYOUSHE_SALT = "xV8v4Qu54lUKrEYFZkJhB8cuOh9Asafs" // X4

    /** K2 app salt used by 米游社 App-end routes. */
    const val MIYOUSHE_APP_SALT = "24cf11fb14a84f0683e7cadf7c788ba2"

    /** Salt of the passport V2 `account/ma-cn-session/app/exchange` signed body. */
    const val PASSPORT_EXCHANGE_SALT = "JwYDpKvLj6MrMqqYU6jTKF17KNO2PXoS"

    fun md5(input: String): String = Md5.hex(input)

    fun buildDs(
        query: String,
        body: String = "",
        time: Long = nowMillis() / 1000,
        random: Int = Random.nextInt(100_000, 200_000),
    ): String {
        val verification = md5("salt=$MIYOUSHE_SALT&t=$time&r=$random&b=$body&q=$query")
        return "$time,$random,$verification"
    }

    fun generateDs(query: String, body: String = ""): String = buildDs(query, body)

    /** DS for App-end routes: md5("salt=$salt&t=$time&r=$nonce"). */
    fun appSignDs(
        salt: String = MIYOUSHE_APP_SALT,
        time: Long = nowMillis() / 1000,
        nonce: String = randomNonce(),
    ): String {
        val verification = md5("salt=$salt&t=$time&r=$nonce")
        return "$time,$nonce,$verification"
    }

    /** DS for signed-body routes: md5("salt=$salt&t=$time&r=$nonce&b=$body&q="). */
    fun signedBodyDs(
        salt: String,
        body: String,
        time: Long = nowMillis() / 1000,
        nonce: String = randomNonce(),
    ): String {
        val verification = md5("salt=$salt&t=$time&r=$nonce&b=$body&q=")
        return "$time,$nonce,$verification"
    }

    private fun randomNonce(): String {
        val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return buildString(6) { repeat(6) { append(chars[Random.nextInt(chars.length)]) } }
    }
}

/** RFC 1321 MD5 in pure Kotlin so the signer is shared by every KMP target. */
internal object Md5 {
    private val SHIFTS = intArrayOf(
        7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
        5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
        4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
        6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21,
    )

    private val K = IntArray(64) { i ->
        floor(abs(sin((i + 1).toDouble())) * 4294967296.0).toLong().toInt()
    }

    fun hex(input: String): String {
        val message = input.encodeToByteArray()
        val bitLength = message.size.toLong() * 8
        val paddedLength = (((message.size + 8) / 64) + 1) * 64
        val padded = ByteArray(paddedLength)
        message.copyInto(padded)
        padded[message.size] = 0x80.toByte()
        for (i in 0 until 8) {
            padded[paddedLength - 8 + i] = ((bitLength ushr (8 * i)) and 0xFF).toByte()
        }

        var a0 = 0x67452301
        var b0 = 0xEFCDAB89.toInt()
        var c0 = 0x98BADCFE.toInt()
        var d0 = 0x10325476

        val words = IntArray(16)
        var offset = 0
        while (offset < paddedLength) {
            for (i in 0 until 16) {
                val j = offset + i * 4
                words[i] = (padded[j].toInt() and 0xFF) or
                    ((padded[j + 1].toInt() and 0xFF) shl 8) or
                    ((padded[j + 2].toInt() and 0xFF) shl 16) or
                    ((padded[j + 3].toInt() and 0xFF) shl 24)
            }
            var a = a0
            var b = b0
            var c = c0
            var d = d0
            for (i in 0 until 64) {
                val f: Int
                val g: Int
                when {
                    i < 16 -> {
                        f = (b and c) or (b.inv() and d)
                        g = i
                    }
                    i < 32 -> {
                        f = (d and b) or (d.inv() and c)
                        g = (5 * i + 1) % 16
                    }
                    i < 48 -> {
                        f = b xor c xor d
                        g = (3 * i + 5) % 16
                    }
                    else -> {
                        f = c xor (b or d.inv())
                        g = (7 * i) % 16
                    }
                }
                val temp = d
                d = c
                c = b
                val sum = a + f + K[i] + words[g]
                b += (sum shl SHIFTS[i]) or (sum ushr (32 - SHIFTS[i]))
                a = temp
            }
            a0 += a
            b0 += b
            c0 += c
            d0 += d
            offset += 64
        }

        val output = ByteArray(16)
        val values = intArrayOf(a0, b0, c0, d0)
        for (i in 0 until 4) {
            val word = values[i]
            output[i * 4] = (word and 0xFF).toByte()
            output[i * 4 + 1] = ((word ushr 8) and 0xFF).toByte()
            output[i * 4 + 2] = ((word ushr 16) and 0xFF).toByte()
            output[i * 4 + 3] = ((word ushr 24) and 0xFF).toByte()
        }
        return buildString(32) {
            for (byte in output) {
                val value = byte.toInt() and 0xFF
                append(HEX[value shr 4])
                append(HEX[value and 0xF])
            }
        }
    }

    private const val HEX = "0123456789abcdef"
}
