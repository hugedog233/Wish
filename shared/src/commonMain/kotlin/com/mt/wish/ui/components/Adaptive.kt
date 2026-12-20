package com.mt.wish.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

/**
 * A window is wide when it is at least 840dp wide, or at least 600dp wide with a landscape-ish
 * ratio.
 */
@Composable
fun rememberIsWideScreen(): Boolean {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    return remember(windowInfo, density) {
        computedStateOf {
            val containerSize = windowInfo.containerSize
            if (containerSize.width <= 0) return@computedStateOf false
            with(density) {
                val widthDp = containerSize.width.toDp()
                val heightDp = containerSize.height.toDp()
                widthDp >= 840.dp || (widthDp >= 600.dp && heightDp / widthDp < 1.2f)
            }
        }
    }.value
}

/**
 * Expand the rail once the 640dp page column plus the 250dp Miuix expanded rail and margins
 * fit comfortably: 640 + 250 + 24 margins + breathing room = 960dp.
 */
private val ExpandRailMinWidth = 960.dp

@Composable
fun rememberShouldExpandNavigationRail(): Boolean {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    return remember(windowInfo, density) {
        computedStateOf {
            val containerSize = windowInfo.containerSize
            if (containerSize.width <= 0) return@computedStateOf false
            with(density) {
                containerSize.width.toDp() >= ExpandRailMinWidth
            }
        }
    }.value
}
