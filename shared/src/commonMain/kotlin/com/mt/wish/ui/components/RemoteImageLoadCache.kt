package com.mt.wish.ui.components

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Bounded LRU cache for decoded remote images with single-flight loading.
 *
 * Successful results are retained up to [maxEntries] and [maxBytes]. Failures are never cached, so
 * a later composition (for example scrolling an item back into view or re-entering the page) can
 * retry. Concurrent loads for the same key share one fetch; if the owning coroutine is cancelled
 * the slot is cleared so the next caller can retry.
 */
internal class RemoteImageLoadCache<V>(
    private val maxEntries: Int,
    private val maxBytes: Long,
    private val sizeOf: (V) -> Long = { 0L },
) {
    private val cache = LinkedHashMap<String, V>()
    private var totalBytes = 0L
    private val inFlightLock = Mutex()
    private val inFlight = mutableMapOf<String, CompletableDeferred<V?>>()

    fun cached(key: String): V? {
        val value = cache.remove(key) ?: return null
        cache[key] = value
        return value
    }

    fun clear() {
        cache.clear()
        totalBytes = 0L
    }

    suspend fun load(key: String, fetch: suspend () -> V?): V? {
        cached(key)?.let { return it }
        var owner = false
        var cachedInLock: V? = null
        val flightOrNull = inFlightLock.withLock {
            val hit = cached(key)
            if (hit != null) {
                cachedInLock = hit
                null
            } else {
                inFlight[key] ?: CompletableDeferred<V?>().also { created ->
                    inFlight[key] = created
                    owner = true
                }
            }
        }
        cachedInLock?.let { return it }
        val flight = flightOrNull ?: return null
        if (!owner) return flight.await()
        return try {
            val value = fetch()
            if (value != null) put(key, value)
            inFlightLock.withLock {
                if (inFlight[key] === flight) inFlight.remove(key)
                flight.complete(value)
            }
            value
        } catch (error: Throwable) {
            inFlightLock.withLock {
                if (inFlight[key] === flight) inFlight.remove(key)
                flight.complete(null)
            }
            throw error
        }
    }

    private fun put(key: String, value: V) {
        cache.remove(key)?.let { totalBytes -= sizeOf(it) }
        cache[key] = value
        totalBytes += sizeOf(value)
        while (cache.size > maxEntries || (totalBytes > maxBytes && cache.size > 1)) {
            val oldestKey = cache.keys.firstOrNull() ?: break
            val removed = cache.remove(oldestKey) ?: break
            totalBytes -= sizeOf(removed)
        }
    }
}
