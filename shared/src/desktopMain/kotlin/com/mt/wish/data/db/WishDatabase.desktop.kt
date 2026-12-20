package com.mt.wish.data.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import java.io.File

actual fun createWishDatabase(): WishDatabase {
    val dir = File(System.getProperty("user.home"), ".wish")
    if (!dir.exists()) dir.mkdirs()
    val path = File(dir, "wish.db").absolutePath
    return Room.databaseBuilder<WishDatabase>(name = path)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .addMigrations(*WishDatabaseMigrations.ALL)
        .build()
}
