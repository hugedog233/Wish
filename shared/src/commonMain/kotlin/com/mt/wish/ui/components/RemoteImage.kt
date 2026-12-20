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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap
import top.yukonga.miuix.kmp.theme.MiuixTheme

sealed interface RemoteImageState {
    data object Loading : RemoteImageState
    data class Loaded(val bitmap: ImageBitmap) : RemoteImageState
    data object Failed : RemoteImageState
}

/** Small in-memory remote image loader for official announcement assets (no third-party image lib). */
object RemoteImageLoader {
    private const val MAX_MEMORY_ENTRIES = 24
    private const val MAX_MEMORY_BYTES = 32L * 1024 * 1024

    private val http by lazy { HttpClient() }
    private val memory = RemoteImageLoadCache<ImageBitmap>(
        maxEntries = MAX_MEMORY_ENTRIES,
        maxBytes = MAX_MEMORY_BYTES,
        sizeOf = { it.width.toLong() * it.height.toLong() * 4L },
    )

    fun cached(url: String): ImageBitmap? = memory.cached(url)

    suspend fun load(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        return memory.load(url) { fetch(url) }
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
