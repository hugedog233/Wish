package com.mt.wish.data.db

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.tencent.mmkv.kmp.MMKV
import com.tencent.mmkv.kmp.initialize
import kotlinx.coroutines.Dispatchers

/** Holds the Android application context needed by Room/MMKV, initialised from the app module. */
object AndroidPlatform {
    private var appContext: Context? = null

    fun init(context: Context) {
        val application = context.applicationContext
        if (appContext !== application) {
            appContext = application
            MMKV.initialize(application)
        }
    }

    internal fun requireContext(): Context =
        checkNotNull(appContext) { "AndroidPlatform.init(context) must be called from Application.onCreate" }
}

actual fun createWishDatabase(): WishDatabase =
    Room.databaseBuilder<WishDatabase>(AndroidPlatform.requireContext(), DATABASE_NAME)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .addMigrations(*WishDatabaseMigrations.ALL)
        .build()

private const val DATABASE_NAME = "wish.db"
