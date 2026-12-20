package com.mt.wish

import com.mt.wish.ui.components.DetachedImageLoader
import com.mt.wish.ui.components.RemoteImageLoadCache
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RemoteImageLoadCacheTest {
    @Test
    fun cachesSuccessAndAvoidsRefetch() = runTest {
        val cache = RemoteImageLoadCache<String>(maxEntries = 4, maxBytes = 1024, sizeOf = { it.length.toLong() })
        var fetches = 0

        assertEquals("bitmap", cache.load("u") { fetches++; "bitmap" })
        assertEquals("bitmap", cache.load("u") { fetches++; "other" })

        assertEquals(1, fetches)
        assertEquals("bitmap", cache.cached("u"))
    }

    @Test
    fun failedLoadIsNotCachedAndCanRetry() = runTest {
        val cache = RemoteImageLoadCache<String>(maxEntries = 4, maxBytes = 1024, sizeOf = { it.length.toLong() })
        var fetches = 0

        assertNull(cache.load("u") { fetches++; null })
        assertEquals("bitmap", cache.load("u") { fetches++; "bitmap" })
        assertEquals("bitmap", cache.load("u") { fetches++; "other" })

        assertEquals(2, fetches)
    }

    @Test
    fun sharesConcurrentLoadForSameKey() = runTest {
        val cache = RemoteImageLoadCache<String>(maxEntries = 4, maxBytes = 1024, sizeOf = { it.length.toLong() })
        val gate = CompletableDeferred<Unit>()
        var fetches = 0

        val first = async { cache.load("u") { fetches++; gate.await(); "bitmap" } }
        val second = async { cache.load("u") { fetches++; "other" } }
        yield()
        gate.complete(Unit)

        assertEquals("bitmap", first.await())
        assertEquals("bitmap", second.await())
        assertEquals(1, fetches)
    }

    @Test
    fun cancelledOwnerClearsSlotForNextCaller() = runTest {
        val cache = RemoteImageLoadCache<String>(maxEntries = 4, maxBytes = 1024, sizeOf = { it.length.toLong() })
        val gate = CompletableDeferred<Unit>()
        var fetches = 0

        val owner = launch { cache.load("u") { fetches++; gate.await(); "first" } }
        yield()
        owner.cancel()
        owner.join()

        assertEquals("second", cache.load("u") { fetches++; "second" })
        assertEquals(2, fetches)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun cancelledCallerDoesNotCancelBackgroundLoad() = runTest {
        val cache = RemoteImageLoadCache<String>(maxEntries = 4, maxBytes = 1024, sizeOf = { it.length.toLong() })
        val loaderScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val loader = DetachedImageLoader(cache, loaderScope)
        val gate = CompletableDeferred<Unit>()
        var fetches = 0

        val caller = launch { loader.load("u") { fetches++; gate.await(); "bitmap" } }
        runCurrent()
        caller.cancel()
        caller.join()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals("bitmap", loader.load("u") { fetches++; "other" })
        assertEquals(1, fetches)
    }

    @Test
    fun evictsLeastRecentlyUsedEntryByCount() = runTest {
        val cache = RemoteImageLoadCache<String>(maxEntries = 2, maxBytes = 1024, sizeOf = { it.length.toLong() })

        assertEquals("aa", cache.load("a") { "aa" })
        assertEquals("bb", cache.load("b") { "bb" })
        assertEquals("aa", cache.cached("a"))
        assertEquals("cc", cache.load("c") { "cc" })

        assertNull(cache.cached("b"))
        assertEquals("aa", cache.cached("a"))
        assertEquals("cc", cache.cached("c"))
    }

    @Test
    fun evictsOldestEntryWhenByteBudgetExceeded() = runTest {
        val cache = RemoteImageLoadCache<String>(maxEntries = 10, maxBytes = 5, sizeOf = { it.length.toLong() })

        assertEquals("111", cache.load("a") { "111" })
        assertEquals("222", cache.load("b") { "222" })

        assertNull(cache.cached("a"))
        assertEquals("222", cache.cached("b"))
    }
}
