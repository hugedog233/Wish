package com.mt.wish

import androidx.compose.ui.window.ComposeUIViewController
import com.mt.wish.data.WishRepository
import com.mt.wish.data.db.createWishDatabase
import com.mt.wish.data.store.RoomWishStorage
import com.mt.wish.data.store.createSettingsStorage
import com.mt.wish.data.update.cleanupUpdateCache
import com.mt.wish.ui.WishRoot
import com.mt.wish.ui.configureWishCompose
import com.tencent.mmkv.kmp.MMKV
import com.tencent.mmkv.kmp.initialize

/** Compose Multiplatform iOS entry point; call from SwiftUI as MainViewControllerKt.MainViewController(). */
fun MainViewController(): platform.UIKit.UIViewController {
    configureWishCompose()
    runCatching { cleanupUpdateCache() }
    MMKV.initialize()
    val repository = WishRepository(
        storage = RoomWishStorage(createWishDatabase().wishDao()),
        settingsStorage = createSettingsStorage(),
    )
    val info = platform.Foundation.NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString")
    val appVersion = (info as? String)?.takeIf { it.isNotBlank() } ?: "1.0.0"
    return ComposeUIViewController {
        WishRoot(repository = repository, appVersion = appVersion)
    }
}
