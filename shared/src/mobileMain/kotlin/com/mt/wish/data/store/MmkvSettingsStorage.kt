package com.mt.wish.data.store

import com.mt.wish.data.model.AppSettings
import com.mt.wish.data.model.TodayPageMode
import com.mt.wish.platform.randomUuid
import com.tencent.mmkv.kmp.MMKV

class MmkvSettingsStorage(
    private val kv: MMKV = MMKV.mmkvWithID(MMKV_ID),
) : SettingsStorage {
    override fun load(): AppSettings {
        val mode = kv.decodeString(KEY_TODAY_PAGE_MODE, null) ?: run {
            val allHidden = kv.decodeBool(KEY_TODAY_ALL_PAGE_HIDDEN, false)
            val gamesHidden = kv.decodeBool(KEY_TODAY_GAME_PAGES_HIDDEN, false)
            when {
                allHidden -> TodayPageMode.GAMES_ONLY.key
                gamesHidden -> TodayPageMode.ALL_ONLY.key
                else -> TodayPageMode.ALL_AND_GAMES.key
            }
        }
        return AppSettings(
            themeMode = AppSettings.normalizeThemeMode(kv.decodeInt(KEY_THEME_MODE, 0)),
            lastTab = kv.decodeInt(KEY_LAST_TAB, 0),
            todayGameFilter = kv.decodeString(KEY_GAME_FILTER, null)?.takeIf { it.isNotBlank() },
            todayExpanded = kv.decodeBool(KEY_TODAY_EXPANDED, true),
            todayShowUid = kv.decodeBool(KEY_TODAY_SHOW_UID, true),
            todayShowMaterials = kv.decodeBool(KEY_TODAY_SHOW_MATERIALS, true),
            todayHiddenGames = decodeNameList(kv.decodeString(KEY_TODAY_HIDDEN_GAMES, "")),
            todayDefaultGame = kv.decodeString(KEY_TODAY_DEFAULT_GAME, null)?.takeIf { it.isNotBlank() },
            todayPageMode = mode,
            acceptedUserAgreementVersion = kv.decodeInt(KEY_USER_AGREEMENT_VERSION, 0),
            acceptedPrivacyPolicyVersion = kv.decodeInt(KEY_PRIVACY_POLICY_VERSION, 0),
            autoUpdateCheck = kv.decodeBool(KEY_AUTO_UPDATE_CHECK, true),
            updateBetaChannel = kv.decodeBool(KEY_UPDATE_BETA_CHANNEL, false),
            updateLastCheckAt = kv.decodeLong(KEY_UPDATE_LAST_CHECK_AT, 0L),
            updatePromptedVersion = kv.decodeString(KEY_UPDATE_PROMPTED_VERSION, "").orEmpty(),
        )
    }

    override fun save(settings: AppSettings) {
        kv.encodeInt(KEY_THEME_MODE, AppSettings.normalizeThemeMode(settings.themeMode))
        kv.encodeInt(KEY_LAST_TAB, settings.lastTab)
        kv.encodeString(KEY_GAME_FILTER, settings.todayGameFilter.orEmpty())
        kv.encodeBool(KEY_TODAY_EXPANDED, settings.todayExpanded)
        kv.encodeBool(KEY_TODAY_SHOW_UID, settings.todayShowUid)
        kv.encodeBool(KEY_TODAY_SHOW_MATERIALS, settings.todayShowMaterials)
        kv.encodeString(KEY_TODAY_HIDDEN_GAMES, settings.todayHiddenGames.joinToString(","))
        kv.encodeString(KEY_TODAY_DEFAULT_GAME, settings.todayDefaultGame.orEmpty())
        kv.encodeString(KEY_TODAY_PAGE_MODE, settings.resolvedTodayPageMode.key)
        kv.encodeInt(KEY_USER_AGREEMENT_VERSION, settings.acceptedUserAgreementVersion)
        kv.encodeInt(KEY_PRIVACY_POLICY_VERSION, settings.acceptedPrivacyPolicyVersion)
        kv.encodeBool(KEY_AUTO_UPDATE_CHECK, settings.autoUpdateCheck)
        kv.encodeBool(KEY_UPDATE_BETA_CHANNEL, settings.updateBetaChannel)
        kv.encodeLong(KEY_UPDATE_LAST_CHECK_AT, settings.updateLastCheckAt)
        kv.encodeString(KEY_UPDATE_PROMPTED_VERSION, settings.updatePromptedVersion)
    }

    override fun deviceId(): String {
        val existing = kv.decodeString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = randomUuid()
        kv.encodeString(KEY_DEVICE_ID, generated)
        return generated
    }

    companion object {
        const val MMKV_ID = "wish_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LAST_TAB = "last_tab"
        private const val KEY_GAME_FILTER = "today_game_filter"
        private const val KEY_TODAY_EXPANDED = "today_expanded"
        private const val KEY_TODAY_SHOW_UID = "today_show_uid"
        private const val KEY_TODAY_SHOW_MATERIALS = "today_show_materials"
        private const val KEY_TODAY_HIDDEN_GAMES = "today_hidden_games"
        private const val KEY_TODAY_DEFAULT_GAME = "today_default_game"
        private const val KEY_TODAY_PAGE_MODE = "today_page_mode"
        private const val KEY_TODAY_ALL_PAGE_HIDDEN = "today_all_page_hidden"
        private const val KEY_TODAY_GAME_PAGES_HIDDEN = "today_game_pages_hidden"
        private const val KEY_USER_AGREEMENT_VERSION = "legal_user_agreement_version"
        private const val KEY_PRIVACY_POLICY_VERSION = "legal_privacy_policy_version"
        private const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
        private const val KEY_UPDATE_BETA_CHANNEL = "update_beta_channel"
        private const val KEY_UPDATE_LAST_CHECK_AT = "update_last_check_at"
        private const val KEY_UPDATE_PROMPTED_VERSION = "update_prompted_version"
        private const val KEY_DEVICE_ID = "device_id"

        private fun decodeNameList(raw: String?): List<String> =
            raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }
}
