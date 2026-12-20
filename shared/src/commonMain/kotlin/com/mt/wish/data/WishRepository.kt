package com.mt.wish.data

import com.mt.wish.data.model.AppSettings
import com.mt.wish.data.model.CachedNote
import com.mt.wish.data.model.DailyNote
import com.mt.wish.data.model.EventsUiState
import com.mt.wish.data.model.FetchedAccount
import com.mt.wish.data.model.GachaArchive
import com.mt.wish.data.model.GachaCodec
import com.mt.wish.data.model.GachaMeta
import com.mt.wish.data.model.GachaPools
import com.mt.wish.data.model.GachaProfile
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.InGameEvent
import com.mt.wish.data.model.NoteFetchOutcome
import com.mt.wish.data.model.Profile
import com.mt.wish.data.model.Servers
import com.mt.wish.data.model.UgcGachaMeta
import com.mt.wish.data.net.GachaApi
import com.mt.wish.data.net.GachaFetchOptions
import com.mt.wish.data.net.HttpClient
import com.mt.wish.data.net.InGameEventApi
import com.mt.wish.data.net.MiHoYoApi
import com.mt.wish.data.net.MiHoYoPassportApi
import com.mt.wish.data.net.ProfileAvatarApi
import com.mt.wish.data.store.ImageDiskCache
import com.mt.wish.data.store.SettingsStorage
import com.mt.wish.data.store.WishStorage
import com.mt.wish.platform.nowMillis
import com.mt.wish.platform.randomUuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val AVATAR_FAILURE_COOLDOWN_MS = 10L * 60 * 1000

data class GachaImportSummary(
    val profiles: Int,
    val records: Int,
    val format: String,
    val profileCounts: Map<String, Int> = emptyMap(),
    val sourceApp: String? = null,
    val exportedAt: String? = null,
    val poolCounts: Map<String, Int> = emptyMap(),
)

class WishRepository(
    private val storage: WishStorage,
    private val settingsStorage: SettingsStorage,
    http: HttpClient = HttpClient(),
    private val api: MiHoYoApi = MiHoYoApi(http, { settingsStorage.deviceId() }),
    private val gachaApi: GachaApi = GachaApi(http),
    private val passportApi: MiHoYoPassportApi = MiHoYoPassportApi(http),
    private val eventApi: InGameEventApi = InGameEventApi(http),
    private val avatarApi: ProfileAvatarApi = ProfileAvatarApi(http),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val noteMutex = Mutex()
    private var gachaFetchJob: Job? = null

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _profiles = MutableStateFlow<List<Profile>>(emptyList())
    val profiles: StateFlow<List<Profile>> = _profiles.asStateFlow()

    private val _outcomes = MutableStateFlow<Map<String, NoteFetchOutcome>>(emptyMap())
    val outcomes: StateFlow<Map<String, NoteFetchOutcome>> = _outcomes.asStateFlow()

    private val _refreshingIds = MutableStateFlow<Set<String>>(emptySet())
    val refreshingIds: StateFlow<Set<String>> = _refreshingIds.asStateFlow()

    private val _refreshingAll = MutableStateFlow(false)
    val refreshingAll: StateFlow<Boolean> = _refreshingAll.asStateFlow()

    private val _avatarRefreshing = MutableStateFlow<Set<String>>(emptySet())
    private val _avatarFailedAt = MutableStateFlow<Map<String, Long>>(emptyMap())

    private val _gachaProfiles = MutableStateFlow<List<GachaProfile>>(emptyList())
    val gachaProfiles: StateFlow<List<GachaProfile>> = _gachaProfiles.asStateFlow()

    private val _gachaBusy = MutableStateFlow(false)
    val gachaBusy: StateFlow<Boolean> = _gachaBusy.asStateFlow()

    private val _settings = MutableStateFlow(settingsStorage.load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _events = MutableStateFlow(EventsUiState())
    val events: StateFlow<EventsUiState> = _events.asStateFlow()

    init {
        ImageDiskCache.attach(storage)
        scope.launch {
            // Room's flow-free DAO calls are suspend, so hydration runs once in the background.
            val rawProfiles = runCatching { storage.loadProfiles() }.getOrDefault(emptyList())
            val profiles = rawProfiles.map { profile ->
                if (profile.id.isBlank()) profile.copy(id = randomUuid()) else profile
            }
            if (profiles != rawProfiles) {
                // Repair profiles persisted by older builds without a stable id.
                runCatching { storage.replaceProfiles(profiles) }
            }
            _profiles.value = profiles
            val cached = runCatching { storage.loadCachedNotes() }.getOrDefault(emptyMap())
            _outcomes.value = profiles.mapNotNull { profile ->
                cached[profile.id]?.let { profile.id to NoteFetchOutcome(profile = profile, note = it.note, error = null) }
            }.toMap()
            _gachaProfiles.value = runCatching { storage.loadGachaProfiles() }.getOrDefault(emptyList())
            val cachedEvents = runCatching { storage.loadCachedEvents() }.getOrNull()
            if (cachedEvents != null) {
                _events.value = EventsUiState(
                    loading = false,
                    loaded = true,
                    events = cachedEvents.events,
                    fetchedAt = cachedEvents.fetchedAt,
                )
            }
            _loaded.value = true
            profiles.filter { it.avatarUrl.isBlank() && it.cookie.isNotBlank() }
                .forEach(::refreshProfileAvatar)
            val now = nowMillis()
            runCatching { storage.clearExpiredEvents(now - EVENT_CACHE_TTL_MS) }
            // Cached feeds within the TTL are used as-is; stale or missing feeds refresh here.
            refreshEvents(force = false)
        }
    }

    // ---- Version events (官方活动资讯) ---------------------------------------

    fun refreshEvents(force: Boolean = false) {
        val state = _events.value
        if (state.loading) return
        val now = nowMillis()
        if (!force && state.loaded && state.fetchedAt > 0 && now - state.fetchedAt < EVENT_CACHE_TTL_MS) {
            return
        }
        _events.value = state.copy(loading = true, error = null)
        scope.launch {
            runCatching { eventApi.fetchAll() }
                .onSuccess { events ->
                    val previousImages = eventImageUrls(_events.value.events)
                    val fetchedAt = nowMillis()
                    _events.value = EventsUiState(
                        loading = false,
                        loaded = true,
                        events = events,
                        fetchedAt = fetchedAt,
                    )
                    runCatching {
                        storage.saveCachedEvents(events, fetchedAt)
                        storage.clearExpiredEvents(fetchedAt - EVENT_CACHE_TTL_MS)
                    }
                    purgeUnreferencedImages(previousImages)
                }
                .onFailure { failure ->
                    _events.value = _events.value.copy(
                        loading = false,
                        error = failure.message ?: "活动资讯获取失败",
                    )
                }
        }
    }

    private companion object {
        const val EVENT_CACHE_TTL_MS: Long = 60L * 60 * 1000
    }

    // ---- Profiles ----------------------------------------------------------

    fun saveProfile(profile: Profile) {
        val withId = if (profile.id.isBlank()) profile.copy(id = randomUuid()) else profile
        val normalized = withId.normalized()
        val existing = _profiles.value
        val updated = if (existing.any { it.id == normalized.id }) {
            existing.map { if (it.id == normalized.id) normalized else it }
        } else {
            val nextPriority = (existing.maxOfOrNull { it.priority } ?: -1) + 1
            existing + normalized.copy(priority = normalized.priority.takeIf { it > 0 } ?: nextPriority)
        }.sortedBy { it.priority }
        commitProfiles(updated)
    }

    fun deleteProfile(profileId: String) {
        val removed = _profiles.value.firstOrNull { it.id == profileId }
        val removedNote = _outcomes.value[profileId]?.note
        val remaining = _profiles.value.filterNot { it.id == profileId }
        commitProfiles(remaining)
        _outcomes.update { it - profileId }
        val candidates = buildSet {
            if (removed != null && removed.avatarUrl.isNotBlank()) add(removed.avatarUrl)
            addAll(noteImageUrls(removedNote))
        }
        scope.launch {
            runCatching {
                storage.deleteProfile(profileId)
                storage.deleteCachedNote(profileId)
            }
        }
        purgeUnreferencedImages(candidates)
    }

    fun moveProfile(profileId: String, up: Boolean) {
        val list = _profiles.value.toMutableList()
        val index = list.indexOfFirst { it.id == profileId }
        if (index < 0) return
        val target = if (up) index - 1 else index + 1
        if (target !in list.indices) return
        val moved = list.removeAt(index)
        list.add(target, moved)
        commitProfiles(list.mapIndexed { i, p -> p.copy(priority = i) })
    }

    private fun commitProfiles(updated: List<Profile>) {
        _profiles.value = updated
        scope.launch { runCatching { storage.replaceProfiles(updated) } }
    }

    fun deviceId(): String = settingsStorage.deviceId()

    /** Requests a fresh device fingerprint for the profile's device/game pair. */
    suspend fun regenerateDeviceFingerprint(deviceId: String, game: Game): String {
        val effectiveDeviceId = deviceId.trim().ifBlank { deviceId() }
        return passportApi.getDeviceFingerprint(effectiveDeviceId, game)
    }

    /**
     * Re-authenticates an existing profile with a newly scanned or entered cookie. Only applies
     * when the account has the profile's current game + UID role; other games and profiles are
     * left untouched.
     */
    suspend fun reloginProfile(
        profile: Profile,
        cookie: String,
        deviceId: String,
        deviceFingerprint: String,
    ): Profile {
        val effectiveCookie = cookie.trim()
        if (effectiveCookie.isEmpty()) throw IllegalStateException("请先获取登录凭据")
        val effectiveDeviceId = deviceId.trim().ifBlank {
            profile.deviceId.ifBlank { deviceId() }
        }
        val providedFingerprint = deviceFingerprint.trim()
        val accounts = passportApi.getUserGameRolesByStoken(
            cookie = effectiveCookie,
            deviceId = effectiveDeviceId,
            deviceFingerprint = providedFingerprint,
        )
        val matched = accounts.firstOrNull { it.game == profile.game && it.uid == profile.uid }
            ?: throw IllegalStateException(
                "该米游社账号下未找到${profile.game.shortName}角色（UID ${profile.uid}）",
            )
        val effectiveFingerprint = providedFingerprint.ifBlank {
            runCatching {
                passportApi.getDeviceFingerprint(effectiveDeviceId, profile.game)
            }.getOrDefault(profile.deviceFingerprint)
        }
        val current = _profiles.value
        val latest = current.firstOrNull { it.id == profile.id } ?: profile
        val updated = latest.copy(
            cookie = effectiveCookie,
            deviceId = effectiveDeviceId,
            deviceFingerprint = effectiveFingerprint.ifBlank { latest.deviceFingerprint },
            server = latest.server.ifBlank { matched.server },
        ).normalized()
        commitProfiles(current.map { if (it.id == updated.id) updated else it }.sortedBy { it.priority })
        refreshProfile(updated)
        refreshProfileAvatar(updated, force = true)
        return updated
    }

    suspend fun fetchGameRoles(
        cookie: String,
        deviceId: String,
        deviceFingerprint: String,
    ): List<FetchedAccount> = passportApi.getUserGameRolesByStoken(
        cookie = cookie.trim(),
        deviceId = deviceId.trim().ifBlank { deviceId() },
        deviceFingerprint = deviceFingerprint.trim(),
    )

    /**
     * Saves the selected 米游社 roles as profiles (updating the same game + UID in place) and
     * refreshes each profile's note. Other roles returned by the account are ignored.
     */
    suspend fun addProfilesFromRoles(
        roles: List<FetchedAccount>,
        cookie: String,
        deviceId: String,
        deviceFingerprint: String = "",
    ): List<Profile> {
        if (roles.isEmpty()) return emptyList()
        val effectiveCookie = cookie.trim()
        if (effectiveCookie.isEmpty()) throw IllegalStateException("登录凭据为空")
        val effectiveDeviceId = deviceId.trim().ifBlank { deviceId() }
        val providedFingerprint = deviceFingerprint.trim()
        val saved = roles.groupBy { it.game }.flatMap { (game, gameRoles) ->
            val fingerprint = providedFingerprint.ifBlank {
                runCatching {
                    passportApi.getDeviceFingerprint(effectiveDeviceId, game)
                }.getOrDefault("")
            }
            upsertLoginProfiles(
                accounts = gameRoles,
                cookie = effectiveCookie,
                deviceId = effectiveDeviceId,
                deviceFingerprint = fingerprint,
            )
        }
        saved.forEach { profile ->
            refreshProfile(profile)
            refreshProfileAvatar(profile, force = true)
        }
        return saved
    }

    /** Saves a single selected 米游社 role as a profile. */
    suspend fun addProfileFromRole(
        role: FetchedAccount,
        cookie: String,
        deviceId: String,
        deviceFingerprint: String = "",
    ): Profile = addProfilesFromRoles(
        roles = listOf(role),
        cookie = cookie,
        deviceId = deviceId,
        deviceFingerprint = deviceFingerprint,
    ).first()

    private fun upsertLoginProfiles(
        accounts: List<FetchedAccount>,
        cookie: String,
        deviceId: String,
        deviceFingerprint: String,
    ): List<Profile> {
        val current = _profiles.value.toMutableList()
        var nextPriority = (current.maxOfOrNull { it.priority } ?: -1) + 1
        val saved = mutableListOf<Profile>()
        for (account in accounts) {
            val index = current.indexOfFirst { it.game == account.game && it.uid == account.uid }
            if (index >= 0) {
                val old = current[index]
                val updated = old.copy(
                    id = old.id.ifBlank { randomUuid() },
                    cookie = cookie,
                    deviceId = deviceId,
                    deviceFingerprint = deviceFingerprint.ifBlank { old.deviceFingerprint },
                    name = old.name.ifBlank { account.nickname.ifBlank { account.uid } },
                    server = old.server.ifBlank { account.server },
                ).normalized()
                current[index] = updated
                saved += updated
            } else {
                val profile = Profile(
                    id = randomUuid(),
                    game = account.game,
                    uid = account.uid,
                    server = account.server,
                    name = account.nickname.ifBlank { account.uid },
                    cookie = cookie,
                    deviceFingerprint = deviceFingerprint,
                    deviceId = deviceId,
                    priority = nextPriority++,
                ).normalized()
                current += profile
                saved += profile
            }
        }
        commitProfiles(current.sortedBy { it.priority })
        return saved
    }

    suspend fun validateProfile(profile: Profile): String? = runCatching {
        val result = api.fetchDailyNote(profile)
        if (result.note.game != profile.game) "返回的游戏类型不匹配" else null
    }.getOrElse { it.message ?: "账号验证失败" }

    // ---- Daily notes -------------------------------------------------------

    fun refreshProfile(profile: Profile) {
        scope.launch {
            fetchIntoState(profile)
        }
    }

    /**
     * Fetches and caches the role-card avatar URL for [profile], preferring the official
     * game-record endpoint and falling back to the CN profile mirrors when it fails. A failed
     * lookup is not retried on every page entry until the cooldown expires or [force] is used.
     */
    fun refreshProfileAvatar(profile: Profile, force: Boolean = false) {
        if (profile.cookie.isBlank() || profile.id.isBlank()) return
        if (profile.id in _avatarRefreshing.value) return
        if (!force) {
            val failedAt = _avatarFailedAt.value[profile.id]
            if (failedAt != null && nowMillis() - failedAt < AVATAR_FAILURE_COOLDOWN_MS) return
        }
        _avatarRefreshing.update { it + profile.id }
        scope.launch {
            try {
                val avatarUrl = runCatching {
                    api.fetchProfileAvatarUrl(profile)
                }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: runCatching {
                        avatarApi.fetchMirrorAvatarUrl(profile.game, profile.uid)
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                if (avatarUrl.isNullOrBlank()) {
                    _avatarFailedAt.update { it + (profile.id to nowMillis()) }
                    return@launch
                }
                _avatarFailedAt.update { it - profile.id }
                val current = _profiles.value.firstOrNull { it.id == profile.id } ?: return@launch
                if (current.avatarUrl == avatarUrl) return@launch
                val previousAvatarUrl = current.avatarUrl
                commitProfiles(
                    _profiles.value.map {
                        if (it.id == current.id) current.copy(avatarUrl = avatarUrl) else it
                    }.sortedBy { it.priority },
                )
                if (previousAvatarUrl.isNotBlank()) purgeUnreferencedImages(listOf(previousAvatarUrl))
            } finally {
                _avatarRefreshing.update { it - profile.id }
            }
        }
    }

    /**
     * Checks that [profile]'s saved login still contains its game + UID role, then refreshes only
     * that profile's daily note. Other games, missing roles and profiles are not touched.
     */
    fun refreshProfileRole(profile: Profile, onDone: (Result<Profile>) -> Unit = {}) {
        if (profile.cookie.isBlank()) {
            onDone(Result.failure(IllegalStateException("该账号尚未登录")))
            return
        }
        if (profile.id in _refreshingIds.value) return
        scope.launch {
            _refreshingIds.update { it + profile.id }
            val result = runCatching {
                val accounts = passportApi.getUserGameRolesByStoken(
                    cookie = profile.cookie.trim(),
                    deviceId = profile.deviceId,
                    deviceFingerprint = profile.deviceFingerprint,
                )
                val matched = accounts.firstOrNull { it.game == profile.game && it.uid == profile.uid }
                    ?: throw IllegalStateException(
                        "该米游社账号下未找到${profile.game.shortName}角色（UID ${profile.uid}）",
                    )
                val current = _profiles.value
                val latest = current.firstOrNull { it.id == profile.id } ?: profile
                val updated = latest.copy(
                    server = latest.server.ifBlank { matched.server },
                ).normalized()
                commitProfiles(current.map { if (it.id == updated.id) updated else it }.sortedBy { it.priority })
                updated
            }
            _refreshingIds.update { it - profile.id }
            result.onSuccess { updated ->
                refreshProfile(updated)
                refreshProfileAvatar(updated, force = true)
                onDone(Result.success(updated))
            }.onFailure { failure ->
                onDone(Result.failure(failure))
            }
        }
    }

    private suspend fun fetchIntoState(profile: Profile) {
        if (profile.id in _refreshingIds.value) return
        _refreshingIds.update { it + profile.id }
        val previous = _outcomes.value[profile.id]?.note
        try {
            val result = noteMutex.withLock {
                val fetched = api.fetchDailyNote(profile)
                delay(320)
                fetched
            }
            val outcome = NoteFetchOutcome(profile = profile, note = result.note, error = null)
            _outcomes.update { it + (profile.id to outcome) }
            persistNote(profile, result.note, result.rawJson)
            purgeUnreferencedImages(noteImageUrls(previous))
        } catch (e: Exception) {
            val message = e.message ?: "刷新失败"
            _outcomes.update {
                it + (profile.id to NoteFetchOutcome(profile = profile, note = previous, error = message))
            }
        } finally {
            _refreshingIds.update { it - profile.id }
        }
    }

    private suspend fun persistNote(profile: Profile, note: DailyNote, rawJson: String?) {
        runCatching {
            storage.saveCachedNote(
                profile.id,
                CachedNote(note = note, profileUidWithGame = profile.uidWithGame, rawJson = rawJson),
            )
        }
    }

    fun refreshAll() {
        if (_refreshingAll.value) return
        refreshEvents(force = true)
        scope.launch {
            _refreshingAll.value = true
            try {
                for (profile in _profiles.value) {
                    fetchIntoState(profile)
                    delay(350)
                }
            } finally {
                _refreshingAll.value = false
            }
        }
    }

    fun clearNoteCache() {
        val candidates = _outcomes.value.values.flatMapTo(mutableSetOf()) { outcome ->
            noteImageUrls(outcome.note)
        }
        _outcomes.update { map ->
            map.mapValues { (_, outcome) -> outcome.copy(note = null, error = null) }
        }
        scope.launch { runCatching { storage.clearCachedNotes() } }
        purgeUnreferencedImages(candidates)
    }

    // ---- Settings ----------------------------------------------------------

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        settingsStorage.save(updated)
    }

    /** Clears accounts, gacha records, caches and cached images; used by consent withdrawal. */
    fun clearAllLocalData() {
        _profiles.value = emptyList()
        _outcomes.value = emptyMap()
        _gachaProfiles.value = emptyList()
        _events.value = EventsUiState()
        _avatarFailedAt.value = emptyMap()
        scope.launch {
            runCatching {
                storage.replaceProfiles(emptyList())
                storage.replaceGachaProfiles(emptyList())
                storage.clearCachedNotes()
                storage.clearAllCachedEvents()
                storage.clearAllCachedImages()
            }
        }
    }

    // ---- Gacha -------------------------------------------------------------

    fun importGachaText(text: String, overrideDuplicates: Boolean = false): GachaImportSummary {
        val result = GachaCodec.importText(text)
        return importGachaProfiles(
            profiles = result.profiles,
            format = result.format,
            overrideDuplicates = overrideDuplicates,
            sourceApp = result.sourceApp,
            exportedAt = result.exportedAt,
        )
    }

    fun importGachaProfiles(
        profiles: List<GachaProfile>,
        format: String,
        overrideDuplicates: Boolean = false,
        sourceApp: String? = null,
        exportedAt: String? = null,
    ): GachaImportSummary {
        val current = _gachaProfiles.value.toMutableList()
        val counts = linkedMapOf<String, Int>()
        for (incoming in profiles) {
            val index = current.indexOfFirst {
                it.game == incoming.game && it.uid == incoming.uid && it.archive == incoming.archive
            }
            if (index >= 0) {
                val before = current[index].records.size
                val merged = GachaCodec.mergeRecords(current[index].records, incoming.records, overrideDuplicates)
                current[index] = current[index].copy(
                    records = merged,
                    timezone = incoming.timezone,
                    lang = incoming.lang,
                )
                counts[incoming.uidWithGame] = (merged.size - before).coerceAtLeast(0)
            } else {
                val merged = GachaCodec.mergeRecords(emptyList(), incoming.records, overrideDuplicates)
                current += incoming.copy(records = merged)
                counts[incoming.uidWithGame] = merged.size
            }
        }
        commitGacha(current.sortedWith(gachaProfileSort))
        return GachaImportSummary(
            profiles = profiles.size,
            records = counts.values.sum(),
            format = format,
            profileCounts = counts,
            sourceApp = sourceApp,
            exportedAt = exportedAt,
        )
    }

    fun exportGachaText(appVersion: String): String =
        GachaCodec.exportUigfV4(_gachaProfiles.value, appVersion)

    fun exportGachaUigf(
        profiles: List<GachaProfile>,
        appVersion: String,
        version: String = "v4.2",
    ): String = GachaCodec.exportUigfV4(
        profiles = profiles,
        appVersion = appVersion,
        previousFormat = if (version == "v4.1") "UIGF v4.1" else "UIGF v4.2",
        version = version,
    )

    private fun commitGacha(updated: List<GachaProfile>) {
        val normalized = updated.map { profile ->
            profile.copy(
                records = if (profile.archive == GachaArchive.GENSHIN_UGC) {
                    profile.records.map(UgcGachaMeta::repair)
                } else {
                    GachaMeta.repair(profile.game, profile.records)
                },
            )
        }
        _gachaProfiles.value = normalized
        scope.launch { runCatching { storage.replaceGachaProfiles(normalized) } }
    }

    private val gachaProfileSort = compareBy<GachaProfile>({ it.game.ordinal }, { it.archive.ordinal }, { it.uid })

    fun deleteGachaProfile(uidWithGame: String) {
        val target = _gachaProfiles.value.firstOrNull { it.uidWithGame == uidWithGame }
        val candidates = target?.let(::gachaImageUrls).orEmpty()
        commitGacha(_gachaProfiles.value.filterNot { it.uidWithGame == uidWithGame })
        purgeUnreferencedImages(candidates)
    }

    private fun gachaImageUrls(profile: GachaProfile): Set<String> = buildSet {
        if (profile.archive == GachaArchive.GENSHIN_UGC) return@buildSet
        for (record in profile.records) {
            GachaMeta.iconUrl(profile.game, record.itemId)?.takeIf { it.isNotBlank() }?.let(::add)
        }
    }

    private fun noteImageUrls(note: DailyNote?): Set<String> = buildSet {
        note?.expeditions?.forEach { expedition ->
            if (expedition.iconUrl.isNotBlank()) add(expedition.iconUrl)
        }
    }

    private fun eventImageUrls(events: List<InGameEvent>): Set<String> = buildSet {
        for (event in events) {
            if (event.banner.isNotBlank()) add(event.banner)
            for (block in event.blocks) {
                if (block.imageUrl.isNotBlank()) add(block.imageUrl)
            }
        }
    }

    private fun referencedImageUrls(): Set<String> = buildSet {
        _profiles.value.forEach { profile ->
            if (profile.avatarUrl.isNotBlank()) add(profile.avatarUrl)
            addAll(noteImageUrls(_outcomes.value[profile.id]?.note))
        }
        _gachaProfiles.value.forEach { addAll(gachaImageUrls(it)) }
        addAll(eventImageUrls(_events.value.events))
    }

    /** Removes cached images that were owned only by data the user just deleted. */
    private fun purgeUnreferencedImages(candidates: Collection<String>) {
        if (candidates.isEmpty()) return
        val referenced = referencedImageUrls()
        val orphaned = candidates.filterTo(mutableSetOf()) { it.isNotBlank() && it !in referenced }
        if (orphaned.isEmpty()) return
        scope.launch { runCatching { ImageDiskCache.delete(orphaned) } }
    }

    fun cancelGachaFetch() {
        gachaFetchJob?.cancel()
        gachaFetchJob = null
        _gachaBusy.value = false
    }

    fun generateGachaUrl(
        profile: Profile,
        archive: GachaArchive = GachaArchive.MAIN,
        onDone: (Result<String>) -> Unit,
    ) {
        scope.launch {
            val result = runCatching {
                gachaApi.generateGachaUrl(
                    cookie = profile.cookie,
                    uid = profile.uid,
                    server = profile.server,
                    game = profile.game,
                    deviceId = profile.deviceId.ifBlank { deviceId() },
                    archive = archive,
                )
            }
            onDone(result)
        }
    }

    fun fetchGachaFromUrl(
        url: String,
        game: Game,
        expectedUid: String?,
        options: GachaFetchOptions = GachaFetchOptions(),
        onProgress: (String) -> Unit,
        onDone: (Result<GachaImportSummary>) -> Unit,
        archive: GachaArchive = GachaArchive.MAIN,
    ) {
        if (_gachaBusy.value) return
        gachaFetchJob = scope.launch {
            _gachaBusy.value = true
            try {
                val fetched = gachaApi.fetchFromUrl(url, game, options, onProgress, archive)
                if (fetched.records.isEmpty()) {
                    onDone(Result.failure(IllegalStateException("没有获取到任何抽卡记录，请确认链接是否过期或所选时间范围")))
                    return@launch
                }
                val uid = expectedUid?.takeIf { it.isNotBlank() } ?: fetched.uid
                    ?: throw IllegalStateException("无法从记录中确定 UID，请先添加对应账号")
                val current = _gachaProfiles.value.toMutableList()
                val index = current.indexOfFirst {
                    it.game == game && it.uid == uid && it.archive == archive
                }
                val before = current.getOrNull(index)?.records?.size ?: 0
                val incoming = GachaProfile(
                    uid = uid,
                    game = game,
                    timezone = Servers.timeZoneDelta(Servers.detect(uid, game)),
                    records = fetched.records,
                    archive = archive,
                )
                if (index >= 0) {
                    current[index] = current[index].copy(
                        records = GachaCodec.mergeRecords(
                            current[index].records,
                            incoming.records,
                            overrideDuplicates = options.overrideDuplicates,
                        ),
                        timezone = incoming.timezone,
                    )
                } else {
                    current += incoming.copy(
                        records = GachaCodec.mergeRecords(
                            emptyList(),
                            incoming.records,
                            overrideDuplicates = options.overrideDuplicates,
                        ),
                    )
                }
                commitGacha(current.sortedWith(gachaProfileSort))
                val after = current.first { it.game == game && it.uid == uid && it.archive == archive }.records.size
                val poolCounts = fetched.records
                    .groupingBy { GachaPools.poolLabel(game, it.gachaType, archive) }
                    .eachCount()
                onDone(
                    Result.success(
                        GachaImportSummary(
                            profiles = 1,
                            records = (after - before).coerceAtLeast(0),
                            format = "在线获取",
                            profileCounts = mapOf(incoming.uidWithGame to (after - before).coerceAtLeast(0)),
                            poolCounts = poolCounts,
                        ),
                    ),
                )
            } catch (e: CancellationException) {
                onDone(Result.failure(IllegalStateException("已停止获取")))
            } catch (e: Exception) {
                onDone(Result.failure(e))
            } finally {
                _gachaBusy.value = false
                gachaFetchJob = null
            }
        }
    }

    fun fetchGachaFromUid(
        profile: Profile,
        options: GachaFetchOptions = GachaFetchOptions(),
        onProgress: (String) -> Unit,
        onDone: (Result<GachaImportSummary>) -> Unit,
    ) {
        if (_gachaBusy.value) return
        gachaFetchJob = scope.launch {
            _gachaBusy.value = true
            try {
                val fetched = gachaApi.fetchStarRailFromUid(
                    cookie = profile.cookie,
                    uid = profile.uid,
                    server = profile.server,
                    options = options,
                    onProgress = onProgress,
                )
                if (fetched.records.isEmpty()) {
                    onDone(Result.failure(IllegalStateException("没有获取到任何五星跃迁记录，请确认账号状态或所选时间范围")))
                    return@launch
                }
                val uid = fetched.uid ?: profile.uid
                val game = Game.STAR_RAIL
                val current = _gachaProfiles.value.toMutableList()
                val index = current.indexOfFirst { it.game == game && it.uid == uid }
                val before = current.getOrNull(index)?.records?.size ?: 0
                val incoming = GachaProfile(
                    uid = uid,
                    game = game,
                    timezone = Servers.timeZoneDelta(Servers.detect(uid, game)),
                    records = fetched.records,
                    currentPity = fetched.currentPity,
                )
                if (index >= 0) {
                    val existing = current[index]
                    current[index] = existing.copy(
                        records = GachaCodec.mergeRecords(
                            existing.records,
                            incoming.records,
                            overrideDuplicates = options.overrideDuplicates,
                        ),
                        timezone = incoming.timezone,
                        currentPity = existing.currentPity + fetched.currentPity,
                    )
                } else {
                    current += incoming.copy(
                        records = GachaCodec.mergeRecords(
                            emptyList(),
                            incoming.records,
                            overrideDuplicates = options.overrideDuplicates,
                        ),
                    )
                }
                commitGacha(current.sortedWith(compareBy({ it.game.ordinal }, { it.uid })))
                val after = current.first { it.game == game && it.uid == uid }.records.size
                val poolCounts = fetched.records
                    .groupingBy { GachaPools.poolLabel(game, it.gachaType) }
                    .eachCount()
                onDone(
                    Result.success(
                        GachaImportSummary(
                            profiles = 1,
                            records = (after - before).coerceAtLeast(0),
                            format = "在线获取",
                            profileCounts = mapOf(incoming.uidWithGame to (after - before).coerceAtLeast(0)),
                            poolCounts = poolCounts,
                        ),
                    ),
                )
            } catch (e: CancellationException) {
                onDone(Result.failure(IllegalStateException("已停止获取")))
            } catch (e: Exception) {
                onDone(Result.failure(e))
            } finally {
                _gachaBusy.value = false
                gachaFetchJob = null
            }
        }
    }

}
