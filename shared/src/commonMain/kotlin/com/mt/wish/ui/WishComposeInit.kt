package com.mt.wish.ui

import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi

/**
 * Applies Compose foundation flags Wish relies on. Call once at process start before the first
 * composition: `SelectionContainer` otherwise claims mouse drags starting anywhere in its bounds
 * (including empty space), starving the `miuix-nav` right-swipe back on EventDetail. With
 * between-text mouse selection disabled, drags on text still select text, while empty areas fall
 * through to the navigation swipe.
 */
@OptIn(ExperimentalFoundationApi::class)
fun configureWishCompose() {
    ComposeFoundationFlags.isMouseSelectionBetweenTextEnabled = false
}
