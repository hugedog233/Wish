package com.mt.wish.ui.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Registry of each page's vertical scroll state, keyed by route/tab. Each page's scaffold looks up
 * its own state for top-bar scroll effects and the desktop scrollbar overlay.
 */
@OptIn(ExperimentalScrollBarApi::class)
class PageScrollBarHost {
    private val states = mutableStateMapOf<Any, ScrollableState>()

    fun stateFor(key: Any?): ScrollableState? = key?.let { states[it] }

    fun register(key: Any, state: ScrollableState) {
        states[key] = state
    }

    fun unregister(key: Any, state: ScrollableState) {
        if (states[key] === state) states.remove(key)
    }
}

val LocalPageScrollBarHost = compositionLocalOf<PageScrollBarHost?> { null }
val LocalPageScrollKey = compositionLocalOf<Any?> { null }
val LocalPageScrollBehavior = compositionLocalOf<ScrollBehavior?> { null }

/**
 * Registers a page's vertical ScrollableState with [PageScrollBarHost] and applies overscroll and
 * haptic modifiers (callers pass `overscrollEffect = null` on the LazyColumn so the platform
 * effect does not double up). The actual scrollbar overlay is rendered by WishRoot at the full
 * scaffold edge.
 */
@Composable
fun Modifier.pageScrollBar(
    state: ScrollableState,
    @Suppress("UNUSED_PARAMETER") trackPadding: PaddingValues = PaddingValues(0.dp),
): Modifier {
    val host = LocalPageScrollBarHost.current
    val key = LocalPageScrollKey.current
    val scrollBehavior = LocalPageScrollBehavior.current
    if (host != null && key != null) {
        DisposableEffect(host, key, state) {
            host.register(key, state)
            onDispose { host.unregister(key, state) }
        }
    }
    val overscrollModifier = this.scrollEndHaptic().overScrollVertical(
        onOffsetChanged = scrollBehavior?.let { behavior ->
            { offset: Float -> behavior.state.overscrollOffset = offset }
        },
    )
    return if (scrollBehavior != null) {
        overscrollModifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    } else {
        overscrollModifier
    }
}
