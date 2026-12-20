package com.mt.wish.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRowDefaults
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles

/**
 * [GlassSegmentedTabRow] with tab typography restored locally.
 *
 * WishTheme remaps `body2` to 13sp so preference summaries match footnote1, but
 * GlassSegmentedTabRow also uses `body2` for unselected tabs. That made unselected labels
 * smaller than the selected 14sp `subtitle`; restore the stock `body2` locally without changing
 * preferences.
 */
@Composable
fun WishSegmentedTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    surfaceAlpha: Float = 1f,
    shadow: GlassShadow? = GlassShadows.Float,
    trackColor: Color = GlassSegmentedTabRowDefaults.restingTrackColor(),
) {
    val current = MiuixTheme.textStyles
    val stockBody2 = remember { defaultTextStyles().body2 }
    val tabTextStyles = remember(current) { current.copy(body2 = stockBody2) }
    MiuixTheme(colors = MiuixTheme.colorScheme, textStyles = tabTextStyles) {
        GlassSegmentedTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = backdrop,
            modifier = modifier,
            surfaceAlpha = surfaceAlpha,
            shadow = shadow,
            trackColor = trackColor,
        )
    }
}
