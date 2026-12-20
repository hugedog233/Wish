package com.mt.wish

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.mt.wish.data.WishRepository
import com.mt.wish.data.db.createWishDatabase
import com.mt.wish.data.store.RoomWishStorage
import com.mt.wish.data.store.createSettingsStorage
import com.mt.wish.data.update.cleanupUpdateCache
import com.mt.wish.ui.WishRoot
import com.mt.wish.ui.configureWishCompose
import java.awt.Dimension

/** Compose Desktop entry point (macOS, and other JVM desktop platforms). */
fun main() {
    configureWishCompose()
    runCatching { cleanupUpdateCache() }
    application {
        val repository = remember {
            WishRepository(
                storage = RoomWishStorage(createWishDatabase().wishDao()),
                settingsStorage = createSettingsStorage(),
            )
        }
        val windowState = rememberWindowState(size = DpSize(1200.dp, 800.dp))
        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "Wish",
        ) {
            window.minimumSize = Dimension(380, 600)
            WishRoot(repository = repository, appVersion = WISH_APP_VERSION)
        }
    }
}
