package com.mt.wish.data.store

import com.mt.wish.data.db.CachedEventsEntity
import com.mt.wish.data.db.CachedImageEntity
import com.mt.wish.data.db.CachedNoteEntity
import com.mt.wish.data.db.GachaProfileMetaEntity
import com.mt.wish.data.db.GachaRecordEntity
import com.mt.wish.data.db.ProfileEntity
import com.mt.wish.data.db.UgcGachaRecordEntity
import com.mt.wish.data.db.WishDao
import com.mt.wish.data.model.AppSettings
import com.mt.wish.data.model.CachedNote
import com.mt.wish.data.model.DailyNote
import com.mt.wish.data.model.GachaArchive
import com.mt.wish.data.model.GachaMeta
import com.mt.wish.data.model.GachaProfile
import com.mt.wish.data.model.GachaRecord
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.InGameEvent
import com.mt.wish.data.model.Profile
import com.mt.wish.data.model.Servers
import com.mt.wish.data.model.UgcGachaMeta
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class CachedEventsData(
    val fetchedAt: Long,
    val events: List<InGameEvent>,
)

data class CachedImageData(
    val bytes: ByteArray,
    val fetchedAt: Long,
)

interface WishStorage {
    suspend fun loadProfiles(): List<Profile>
    suspend fun replaceProfiles(profiles: List<Profile>)
    suspend fun deleteProfile(profileId: String)

    suspend fun loadGachaProfiles(): List<GachaProfile>
    suspend fun replaceGachaProfiles(profiles: List<GachaProfile>)

    suspend fun loadCachedNotes(): Map<String, CachedNote>
    suspend fun saveCachedNote(profileId: String, note: CachedNote)
    suspend fun deleteCachedNote(profileId: String)
    suspend fun clearCachedNotes()

    suspend fun loadCachedEvents(): CachedEventsData?
    suspend fun saveCachedEvents(events: List<InGameEvent>, fetchedAt: Long)
    suspend fun clearExpiredEvents(cutoff: Long)
    suspend fun clearAllCachedEvents()

    suspend fun loadCachedImage(url: String): CachedImageData?
    suspend fun saveCachedImage(url: String, bytes: ByteArray, fetchedAt: Long)
    suspend fun deleteCachedImages(urls: Collection<String>)
    suspend fun clearAllCachedImages()
}

/** App preferences and switches, backed by MMKV on every platform. */
interface SettingsStorage {
    fun load(): AppSettings
    fun save(settings: AppSettings)
    fun deviceId(): String
}

class RoomWishStorage(private val dao: WishDao) : WishStorage {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true }

    override suspend fun loadProfiles(): List<Profile> =
        dao.loadProfiles().map { it.toModel() }

    override suspend fun replaceProfiles(profiles: List<Profile>) {
        dao.deleteAllProfiles()
        dao.insertProfiles(profiles.map { toProfileEntity(it) })
    }

    override suspend fun deleteProfile(profileId: String) {
        dao.deleteProfile(profileId)
    }

    override suspend fun loadGachaProfiles(): List<GachaProfile> {
        val records = dao.loadGachaRecords()
        val metaByProfile = dao.loadGachaProfileMeta().associate { entity ->
            (entity.game to entity.uid) to runCatching {
                json.decodeFromString<Map<String, Int>>(entity.currentPityJson)
            }.getOrDefault(emptyMap())
        }
        val mainProfiles = records.groupBy { it.game to it.uid }
            .map { (key, rows) ->
                val game = runCatching { Game.valueOf(key.first) }.getOrDefault(Game.GENSHIN)
                val uid = key.second
                GachaProfile(
                    uid = uid,
                    game = game,
                    timezone = Servers.timeZoneDelta(Servers.detect(uid, game)),
                    records = GachaMeta.repair(game, rows.map { it.toModel() }),
                    currentPity = metaByProfile[key].orEmpty(),
                )
            }
        val ugcProfiles = dao.loadUgcGachaRecords().groupBy { it.uid }
            .map { (uid, rows) ->
                GachaProfile(
                    uid = uid,
                    game = Game.GENSHIN,
                    timezone = Servers.timeZoneDelta(Servers.detect(uid, Game.GENSHIN)),
                    records = rows.map { UgcGachaMeta.repair(it.toModel()) },
                    archive = GachaArchive.GENSHIN_UGC,
                )
            }
        return (mainProfiles + ugcProfiles)
            .sortedWith(compareBy({ it.game.ordinal }, { it.archive.ordinal }, { it.uid }))
    }

    override suspend fun replaceGachaProfiles(profiles: List<GachaProfile>) {
        dao.deleteAllGachaRecords()
        dao.deleteAllGachaProfileMeta()
        dao.deleteAllUgcGachaRecords()
        val mainProfiles = profiles.filter { it.archive == GachaArchive.MAIN }
        val rows = mainProfiles.flatMap { profile ->
            profile.records.map { record ->
                GachaRecordEntity(
                    game = profile.game.name,
                    uid = profile.uid,
                    recordId = record.id,
                    gachaType = record.gachaType,
                    itemId = record.itemId,
                    itemType = record.itemType,
                    name = record.name,
                    rankType = record.rankType,
                    time = record.time,
                    gachaId = record.gachaId,
                    count = record.count,
                    pity = record.pity,
                )
            }
        }
        if (rows.isNotEmpty()) dao.insertGachaRecords(rows)
        val metaRows = mainProfiles.filter { it.currentPity.isNotEmpty() }.map { profile ->
            GachaProfileMetaEntity(
                game = profile.game.name,
                uid = profile.uid,
                currentPityJson = json.encodeToString(profile.currentPity),
            )
        }
        if (metaRows.isNotEmpty()) dao.insertGachaProfileMeta(metaRows)
        val ugcRows = profiles.filter { it.archive == GachaArchive.GENSHIN_UGC }.flatMap { profile ->
            profile.records.map { record ->
                UgcGachaRecordEntity(
                    uid = profile.uid,
                    recordId = record.id,
                    scheduleId = record.scheduleId,
                    gachaType = record.gachaType,
                    itemId = record.itemId,
                    itemType = record.itemType,
                    name = record.name,
                    rankType = record.rankType,
                    time = record.time,
                )
            }
        }
        if (ugcRows.isNotEmpty()) dao.insertUgcGachaRecords(ugcRows)
    }

    override suspend fun loadCachedNotes(): Map<String, CachedNote> =
        dao.loadCachedNotes().mapNotNull { entity ->
            val note = runCatching { json.decodeFromString(DailyNote.serializer(), entity.noteJson) }.getOrNull()
                ?: return@mapNotNull null
            entity.profileId to CachedNote(
                note = note,
                profileUidWithGame = entity.profileUidWithGame,
                rawJson = entity.rawJson,
            )
        }.toMap()

    override suspend fun saveCachedNote(profileId: String, note: CachedNote) {
        dao.upsertCachedNote(
            CachedNoteEntity(
                profileId = profileId,
                profileUidWithGame = note.profileUidWithGame,
                fetchedAt = note.note.fetchedAt,
                noteJson = json.encodeToString(DailyNote.serializer(), note.note),
                rawJson = note.rawJson,
            ),
        )
    }

    override suspend fun deleteCachedNote(profileId: String) {
        dao.deleteCachedNote(profileId)
    }

    override suspend fun clearCachedNotes() {
        dao.deleteAllCachedNotes()
    }

    override suspend fun loadCachedEvents(): CachedEventsData? {
        val entity = dao.loadCachedEvents(EVENTS_CACHE_KEY) ?: return null
        val events = runCatching { json.decodeFromString<List<InGameEvent>>(entity.payloadJson) }.getOrNull()
            ?: return null
        return CachedEventsData(fetchedAt = entity.fetchedAt, events = events)
    }

    override suspend fun saveCachedEvents(events: List<InGameEvent>, fetchedAt: Long) {
        dao.upsertCachedEvents(
            CachedEventsEntity(
                cacheKey = EVENTS_CACHE_KEY,
                fetchedAt = fetchedAt,
                payloadJson = json.encodeToString(events),
            ),
        )
    }

    override suspend fun clearExpiredEvents(cutoff: Long) {
        dao.deleteExpiredEvents(cutoff)
    }

    override suspend fun clearAllCachedEvents() {
        dao.deleteAllCachedEvents()
    }

    override suspend fun loadCachedImage(url: String): CachedImageData? {
        val entity = dao.loadCachedImage(url) ?: return null
        return CachedImageData(bytes = entity.bytes, fetchedAt = entity.fetchedAt)
    }

    override suspend fun saveCachedImage(url: String, bytes: ByteArray, fetchedAt: Long) {
        dao.upsertCachedImage(
            CachedImageEntity(
                url = url,
                bytes = bytes,
                fetchedAt = fetchedAt,
            ),
        )
    }

    override suspend fun deleteCachedImages(urls: Collection<String>) {
        if (urls.isEmpty()) return
        urls.toList().chunked(500).forEach { dao.deleteCachedImages(it) }
    }

    override suspend fun clearAllCachedImages() {
        dao.deleteAllCachedImages()
    }

    private companion object {
        const val EVENTS_CACHE_KEY = "events"
    }
}

private fun ProfileEntity.toModel() = Profile(
    id = id,
    game = runCatching { Game.valueOf(game) }.getOrDefault(Game.GENSHIN),
    uid = uid,
    server = server,
    name = name,
    cookie = cookie,
    deviceFingerprint = deviceFingerprint,
    deviceId = deviceId,
    priority = priority,
    allowNotification = allowNotification,
    sTokenV2 = sTokenV2,
    avatarUrl = avatarUrl,
)

private fun toProfileEntity(profile: Profile) = ProfileEntity(
    id = profile.id,
    game = profile.game.name,
    uid = profile.uid,
    server = profile.server,
    name = profile.name,
    cookie = profile.cookie,
    deviceFingerprint = profile.deviceFingerprint,
    deviceId = profile.deviceId,
    priority = profile.priority,
    allowNotification = profile.allowNotification,
    sTokenV2 = profile.sTokenV2,
    avatarUrl = profile.avatarUrl,
)

private fun GachaRecordEntity.toModel() = GachaRecord(
    id = recordId,
    gachaType = gachaType,
    itemId = itemId,
    itemType = itemType,
    name = name,
    rankType = rankType,
    time = time,
    gachaId = gachaId,
    count = count,
    pity = pity,
)

private fun UgcGachaRecordEntity.toModel() = GachaRecord(
    id = recordId,
    gachaType = gachaType,
    itemId = itemId,
    itemType = itemType,
    name = name,
    rankType = rankType,
    time = time,
    gachaId = "0",
    count = 1,
    scheduleId = scheduleId,
)
