package com.mt.wish.data.db

import androidx.room3.ConstructedBy
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.migration.Migration
import androidx.sqlite.execSQL

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val game: String,
    val uid: String,
    val server: String,
    val name: String,
    val cookie: String,
    val deviceFingerprint: String,
    val deviceId: String,
    val priority: Int,
    val allowNotification: Boolean,
    val sTokenV2: String?,
    val avatarUrl: String = "",
)

@Entity(tableName = "gacha_records", primaryKeys = ["game", "uid", "recordId"])
data class GachaRecordEntity(
    val game: String,
    val uid: String,
    val recordId: String,
    val gachaType: String,
    val itemId: String,
    val itemType: String?,
    val name: String?,
    val rankType: Int,
    val time: String,
    val gachaId: String,
    val count: Int,
    val pity: Int?,
)

@Entity(tableName = "gacha_profile_meta", primaryKeys = ["game", "uid"])
data class GachaProfileMetaEntity(
    val game: String,
    val uid: String,
    val currentPityJson: String,
)

@Entity(tableName = "ugc_gacha_records", primaryKeys = ["uid", "recordId"])
data class UgcGachaRecordEntity(
    val uid: String,
    val recordId: String,
    val scheduleId: String?,
    val gachaType: String,
    val itemId: String,
    val itemType: String?,
    val name: String?,
    val rankType: Int,
    val time: String,
)

@Entity(tableName = "cached_notes")
data class CachedNoteEntity(
    @PrimaryKey val profileId: String,
    val profileUidWithGame: String,
    val fetchedAt: Long,
    val noteJson: String,
    val rawJson: String?,
)

@Entity(tableName = "cached_events")
data class CachedEventsEntity(
    @PrimaryKey val cacheKey: String,
    val fetchedAt: Long,
    val payloadJson: String,
)

@Entity(tableName = "cached_images")
data class CachedImageEntity(
    @PrimaryKey val url: String,
    val bytes: ByteArray,
    val fetchedAt: Long,
)

@Dao
interface WishDao {
    @Query("SELECT * FROM profiles ORDER BY priority ASC")
    suspend fun loadProfiles(): List<ProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfiles(items: List<ProfileEntity>)

    @Query("DELETE FROM profiles")
    suspend fun deleteAllProfiles()

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun deleteProfile(id: String)

    @Query("SELECT * FROM gacha_records ORDER BY game ASC, uid ASC, time ASC")
    suspend fun loadGachaRecords(): List<GachaRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGachaRecords(items: List<GachaRecordEntity>)

    @Query("DELETE FROM gacha_records")
    suspend fun deleteAllGachaRecords()

    @Query("SELECT * FROM gacha_profile_meta")
    suspend fun loadGachaProfileMeta(): List<GachaProfileMetaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGachaProfileMeta(items: List<GachaProfileMetaEntity>)

    @Query("DELETE FROM gacha_profile_meta")
    suspend fun deleteAllGachaProfileMeta()

    @Query("SELECT * FROM ugc_gacha_records ORDER BY uid ASC, time ASC")
    suspend fun loadUgcGachaRecords(): List<UgcGachaRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUgcGachaRecords(items: List<UgcGachaRecordEntity>)

    @Query("DELETE FROM ugc_gacha_records")
    suspend fun deleteAllUgcGachaRecords()

    @Query("SELECT * FROM cached_notes")
    suspend fun loadCachedNotes(): List<CachedNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedNote(item: CachedNoteEntity)

    @Query("DELETE FROM cached_notes WHERE profileId = :profileId")
    suspend fun deleteCachedNote(profileId: String)

    @Query("DELETE FROM cached_notes")
    suspend fun deleteAllCachedNotes()

    @Query("SELECT * FROM cached_events WHERE cacheKey = :key")
    suspend fun loadCachedEvents(key: String): CachedEventsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedEvents(item: CachedEventsEntity)

    @Query("DELETE FROM cached_events WHERE fetchedAt < :cutoff")
    suspend fun deleteExpiredEvents(cutoff: Long)

    @Query("DELETE FROM cached_events")
    suspend fun deleteAllCachedEvents()

    @Query("SELECT * FROM cached_images WHERE url = :url")
    suspend fun loadCachedImage(url: String): CachedImageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedImage(item: CachedImageEntity)

    @Query("DELETE FROM cached_images WHERE url IN (:urls)")
    suspend fun deleteCachedImages(urls: List<String>)

    @Query("DELETE FROM cached_images")
    suspend fun deleteAllCachedImages()
}

object WishDatabaseMigrations {
    val MIGRATION_1_2: Migration = Migration(1, 2) { connection ->
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `cached_events` (" +
                "`cacheKey` TEXT NOT NULL, `fetchedAt` INTEGER NOT NULL, `payloadJson` TEXT NOT NULL, " +
                "PRIMARY KEY(`cacheKey`))",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `cached_images` (" +
                "`url` TEXT NOT NULL, `bytes` BLOB NOT NULL, `fetchedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`url`))",
        )
    }

    val MIGRATION_2_3: Migration = Migration(2, 3) { connection ->
        connection.execSQL("ALTER TABLE `gacha_records` ADD COLUMN `pity` INTEGER")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `gacha_profile_meta` (" +
                "`game` TEXT NOT NULL, `uid` TEXT NOT NULL, `currentPityJson` TEXT NOT NULL, " +
                "PRIMARY KEY(`game`, `uid`))",
        )
    }

    val MIGRATION_3_4: Migration = Migration(3, 4) { connection ->
        connection.execSQL("ALTER TABLE `profiles` ADD COLUMN `avatarUrl` TEXT NOT NULL DEFAULT ''")
    }

    val MIGRATION_4_5: Migration = Migration(4, 5) { connection ->
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `ugc_gacha_records` (" +
                "`uid` TEXT NOT NULL, `recordId` TEXT NOT NULL, `scheduleId` TEXT, " +
                "`gachaType` TEXT NOT NULL, `itemId` TEXT NOT NULL, `itemType` TEXT, " +
                "`name` TEXT, `rankType` INTEGER NOT NULL, `time` TEXT NOT NULL, " +
                "PRIMARY KEY(`uid`, `recordId`))",
        )
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
}

@Database(
    entities = [
        ProfileEntity::class,
        GachaRecordEntity::class,
        GachaProfileMetaEntity::class,
        UgcGachaRecordEntity::class,
        CachedNoteEntity::class,
        CachedEventsEntity::class,
        CachedImageEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
@ConstructedBy(WishDatabaseConstructor::class)
abstract class WishDatabase : RoomDatabase() {
    abstract fun wishDao(): WishDao
}

@Suppress("KotlinNoActualForExpect")
expect object WishDatabaseConstructor : RoomDatabaseConstructor<WishDatabase> {
    override fun initialize(): WishDatabase
}

/** Built by each platform entry point because Room needs a platform-specific database path. */
expect fun createWishDatabase(): WishDatabase
