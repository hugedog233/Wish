package com.mt.wish

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.mt.wish.ui.AndroidUpdateNotifications
import com.mt.wish.ui.WishRoot
import com.mt.wish.ui.theme.isDarkThemeForMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleUpdateIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        val repository = (application as WishApp).repository
        setContent {
            val settings by repository.settings.collectAsState()
            val forcedDark = isDarkThemeForMode(settings.themeMode)
            val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val dark = forcedDark ?: systemDark
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            WishRoot(repository = repository, appVersion = BuildConfig.VERSION_NAME)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleUpdateIntent(intent)
    }

    private fun handleUpdateIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(AndroidUpdateNotifications.EXTRA_SHOW_UPDATE_DIALOG, false) == true) {
            intent.removeExtra(AndroidUpdateNotifications.EXTRA_SHOW_UPDATE_DIALOG)
            AndroidUpdateNotifications.notifyOpened()
        }
    }
}
