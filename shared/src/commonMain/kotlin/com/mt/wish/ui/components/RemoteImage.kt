package com.mt.wish.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.mt.wish.data.net.HttpClient
import com.mt.wish.data.store.ImageDiskCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap
import top.yukonga.miuix.kmp.theme.MiuixTheme

sealed interface RemoteImageState {
    data object Loading : RemoteImageState
    data class Loaded(val bitmap: ImageBitmap) : RemoteImageState
    data object Failed : RemoteImageState
}

/**
 * Runs cache loads in a scope independent of the caller so scrolling a lazy item off-screen does
 * not cancel an in-flight fetch; the decoded bitmap still reaches the shared cache for re-entry.
 */
internal class DetachedImageLoader<V>(
    private val cache: RemoteImageLoadCache<V>,
    private val scope: CoroutineScope,
) {
    suspend fun load(key: String, fetch: suspend () -> V?): V? {
        if (key.isBlank()) return null
        cache.cached(key)?.let { return it }
        return scope.async { cache.load(key, fetch) }.await()
    }
}

/** Small in-memory remote image loader for official CDN assets (no third-party image lib). */
object RemoteImageLoader {
    private const val MAX_MEMORY_ENTRIES = 48
    private const val MAX_MEMORY_BYTES = 64L * 1024 * 1024

    private val http by lazy { HttpClient() }
    private val loaderScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val memory = RemoteImageLoadCache<ImageBitmap>(
        maxEntries = MAX_MEMORY_ENTRIES,
        maxBytes = MAX_MEMORY_BYTES,
        sizeOf = { it.width.toLong() * it.height.toLong() * 4L },
    )
    private val detached = DetachedImageLoader(memory, loaderScope)

    fun cached(url: String): ImageBitmap? = memory.cached(url)

    fun clearMemoryCache() {
        memory.clear()
    }

    suspend fun load(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        return detached.load(url) { fetch(url) }
    }

    private suspend fun fetch(url: String): ImageBitmap? {
        val diskBytes = try {
            ImageDiskCache.load(url)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            null
        }
        if (diskBytes != null) {
            val cachedBitmap = decode(diskBytes)
            if (cachedBitmap != null) return cachedBitmap
        }

        val bytes = try {
            http.executeBytes(
                method = "GET",
                url = url,
                headers = mapOf(
                    "User-Agent" to "Mozilla/5.0 (Linux; Android 12) Mobile miHoYoBBS/2.119.0",
                    "Referer" to "https://webstatic.mihoyo.com",
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            return null
        }
        val bitmap = decode(bytes) ?: return null
        ImageDiskCache.save(url, bytes)
        return bitmap
    }

    private suspend fun decode(bytes: ByteArray): ImageBitmap? = try {
        withContext(Dispatchers.Default) { bytes.decodeToImageBitmap() }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun rememberRemoteImageState(url: String): RemoteImageState {
    var state by remember(url) {
        mutableStateOf(
            when {
                url.isBlank() -> RemoteImageState.Failed
                else -> RemoteImageLoader.cached(url)?.let { RemoteImageState.Loaded(it) }
                    ?: RemoteImageState.Loading
            },
        )
    }
    LaunchedEffect(url) {
        if (state is RemoteImageState.Loading) {
            val bitmap = RemoteImageLoader.load(url)
            state = if (bitmap != null) RemoteImageState.Loaded(bitmap) else RemoteImageState.Failed
        }
    }
    return state
}

/**
 * Loads an official CDN image and fits it within the incoming width without forcing a fixed ratio.
 * Callers that need a placeholder aspect should inspect [rememberRemoteImageState] themselves.
 */
@Composable
fun RemoteImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    when (val state = rememberRemoteImageState(url)) {
        is RemoteImageState.Loaded -> {
            Image(
                bitmap = state.bitmap,
                contentDescription = contentDescription,
                modifier = modifier.aspectRatio(
                    state.bitmap.width.toFloat() / state.bitmap.height.coerceAtLeast(1).toFloat(),
                ),
                contentScale = contentScale,
            )
        }

        else -> {
            Box(
                modifier = modifier.background(MiuixTheme.colorScheme.surfaceContainer),
            ) {
                Box(modifier = Modifier.fillMaxSize())
            }
        }
    }
}
