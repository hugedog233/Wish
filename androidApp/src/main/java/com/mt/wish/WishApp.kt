package com.mt.wish

import android.app.Application
import com.mt.wish.data.WishRepository
import com.mt.wish.data.db.AndroidPlatform
import com.mt.wish.data.db.createWishDatabase
import com.mt.wish.data.store.createSettingsStorage
import com.mt.wish.data.store.RoomWishStorage
import com.mt.wish.data.update.cleanupUpdateCache
import com.mt.wish.ui.configureWishCompose

class WishApp : Application() {
    lateinit var repository: WishRepository
        private set

    override fun onCreate() {
        super.onCreate()
        configureWishCompose()
        // MMKV must be initialised before any settings read; AndroidPlatform also keeps the
        // application context for Room's Android databaseBuilder.
        AndroidPlatform.init(this)
        // Remove the APK used by a completed update (and any partial download) on every launch.
        runCatching { cleanupUpdateCache() }
        val database = createWishDatabase()
        repository = WishRepository(
            storage = RoomWishStorage(database.wishDao()),
            settingsStorage = createSettingsStorage(),
        )
    }
}
