package com.mt.wish.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.delay

/**
 * Tracks whether the current page has a glass dialog or bottom sheet visible so the root Scaffold
 * only records the page backdrop into an offscreen layer while an overlay actually needs it. The
 * release is delayed so the dialog/sheet exit animation still samples the recorded page.
 */
val LocalPageOverlayActive = staticCompositionLocalOf<MutableState<Boolean>?> { null }

@Composable
fun TrackPageOverlay(visible: Boolean) {
    val state = LocalPageOverlayActive.current ?: return
    LaunchedEffect(visible) {
        if (visible) {
            state.value = true
        } else {
            delay(450)
            state.value = false
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            state.value = false
        }
    }
}
