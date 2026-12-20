package com.mt.wish.data.net

import io.ktor.client.HttpClient as KtorHttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod

data class HttpResult(
    val code: Int,
    val body: String,
    /** Response headers keyed by name; repeated headers keep every value in order. */
    val headers: Map<String, List<String>> = emptyMap(),
)

/**
 * Cross-platform HTTP wrapper on Ktor Client. Platform source sets only supply the engine
 * (OkHttp on Android, Darwin on iOS); the API code in commonMain never branches by platform.
 */
open class HttpClient {
    private val clientLazy = lazy { KtorHttpClient() }
    private val client: KtorHttpClient by clientLazy

    open suspend fun execute(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        body: String? = null,
    ): HttpResult {
        val response = client.request(url) {
            this.method = HttpMethod.parse(method)
            headers.forEach { (key, value) -> header(key, value) }
            if (body != null) setBody(body)
        }
        val responseHeaders = buildMap<String, List<String>> {
            response.headers.names().forEach { name ->
                put(name, response.headers.getAll(name).orEmpty())
            }
        }
        return HttpResult(
            code = response.status.value,
            body = response.bodyAsText(),
            headers = responseHeaders,
        )
    }

    open suspend fun executeBytes(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): ByteArray {
        val response = client.request(url) {
            this.method = HttpMethod.parse(method)
            headers.forEach { (key, value) -> header(key, value) }
        }
        if (response.status.value !in 200..299) {
            throw IllegalStateException("HTTP ${response.status.value}")
        }
        return response.body()
    }

    fun close() {
        if (clientLazy.isInitialized()) client.close()
    }
}

object UrlCodec {
    private const val HEX = "0123456789ABCDEF"

    fun encodeComponent(value: String): String {
        val bytes = value.encodeToByteArray()
        val builder = StringBuilder(bytes.size * 3)
        for (byte in bytes) {
            val c = byte.toInt() and 0xFF
            val unreserved = (c in 'A'.code..'Z'.code) || (c in 'a'.code..'z'.code) ||
                (c in '0'.code..'9'.code) || c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code
            if (unreserved) {
                builder.append(c.toChar())
            } else {
                builder.append('%')
                builder.append(HEX[c shr 4])
                builder.append(HEX[c and 0xF])
            }
        }
        return builder.toString()
    }

    fun decodeComponent(value: String): String {
        val out = ArrayList<Byte>(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '%' && i + 2 < value.length) {
                val hi = value[i + 1].digitToIntOrNull(16)
                val lo = value[i + 2].digitToIntOrNull(16)
                if (hi != null && lo != null) {
                    out.add(((hi shl 4) or lo).toByte())
                    i += 3
                    continue
                }
            }
            if (ch == '+') {
                out.add(' '.code.toByte())
            } else {
                out.add(ch.code.toByte())
            }
            i += 1
        }
        return out.toByteArray().decodeToString()
    }

    fun buildQuery(params: List<Pair<String, String>>): String =
        params.joinToString("&") { (key, value) -> "${encodeComponent(key)}=${encodeComponent(value)}" }

    data class ParsedUrl(
        val scheme: String,
        val host: String,
        val path: String,
        val query: List<Pair<String, String>>,
    )

    fun parseUrl(url: String): ParsedUrl? {
        val trimmed = url.trim()
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = trimmed.substring(0, schemeEnd)
        val rest = trimmed.substring(schemeEnd + 3)
        val pathStart = rest.indexOf('/')
        val host = if (pathStart < 0) rest else rest.substring(0, pathStart)
        if (host.isEmpty()) return null
        val afterHost = if (pathStart < 0) "/" else rest.substring(pathStart)
        val queryStart = afterHost.indexOf('?')
        val path = if (queryStart < 0) afterHost else afterHost.substring(0, queryStart)
        val queryString = if (queryStart < 0) "" else afterHost.substring(queryStart + 1)
        val query = if (queryString.isEmpty()) {
            emptyList()
        } else {
            queryString.split('&').mapNotNull { part ->
                if (part.isEmpty()) {
                    null
                } else {
                    val eq = part.indexOf('=')
                    if (eq < 0) {
                        decodeComponent(part) to ""
                    } else {
                        decodeComponent(part.substring(0, eq)) to decodeComponent(part.substring(eq + 1))
                    }
                }
            }
        }
        return ParsedUrl(scheme = scheme, host = host, path = path, query = query)
    }

    fun buildUrl(parsed: ParsedUrl, query: List<Pair<String, String>>): String {
        val encoded = buildQuery(query)
        val base = "${parsed.scheme}://${parsed.host}${parsed.path}"
        return if (encoded.isEmpty()) base else "$base?$encoded"
    }

    fun replaceQueryParam(query: List<Pair<String, String>>, key: String, value: String): List<Pair<String, String>> {
        var replaced = false
        val result = query.map { (k, v) ->
            if (k == key) {
                replaced = true
                key to value
            } else {
                k to v
            }
        }
        return if (replaced) result else result + (key to value)
    }

    fun queryParam(query: List<Pair<String, String>>, key: String): String? =
        query.firstOrNull { it.first == key }?.second
}
