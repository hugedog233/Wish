package com.mt.wish.data.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import platform.Foundation.NSHomeDirectory
import kotlinx.coroutines.Dispatchers

actual fun createWishDatabase(): WishDatabase {
    val directory = NSHomeDirectory() + "/Library/Application Support"
    val path = "$directory/wish.db"
    return Room.databaseBuilder<WishDatabase>(name = path)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.Default)
        .addMigrations(*WishDatabaseMigrations.ALL)
        .build()
}
