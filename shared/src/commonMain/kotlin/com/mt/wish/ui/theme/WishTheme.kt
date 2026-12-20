package com.mt.wish.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.mt.wish.data.model.AppSettings
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.defaultTextStyles

fun colorModeFor(mode: Int): ColorSchemeMode = when (AppSettings.normalizeThemeMode(mode)) {
    1 -> ColorSchemeMode.Light
    2 -> ColorSchemeMode.Dark
    else -> ColorSchemeMode.System
}

@Composable
fun WishTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    val mode = colorModeFor(settings.themeMode)
    val controller = remember(mode) {
        ThemeController(colorSchemeMode = mode)
    }
    // Preference rows use headline1 (17sp) for titles and body2 (14sp) for summaries; remap them
    // to the app's card-title/body scale so settings rows match the rest of the UI.
    val textStyles = remember {
        val base = defaultTextStyles()
        base.copy(
            headline1 = base.body1,
            body2 = base.footnote1,
        )
    }
    MiuixTheme(controller = controller, textStyles = textStyles, content = content)
}

/** Whether the theme mode forces dark/light, or null when it follows the system. */
fun isDarkThemeForMode(mode: Int): Boolean? = when (colorModeFor(mode)) {
    ColorSchemeMode.Dark -> true
    ColorSchemeMode.Light -> false
    else -> null
}
