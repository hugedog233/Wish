package com.mt.wish.data.store

import com.mt.wish.data.model.AppSettings
import com.mt.wish.data.model.TodayPageMode
import com.mt.wish.platform.randomUuid
import java.util.prefs.Preferences

actual fun createSettingsStorage(): SettingsStorage = DesktopSettingsStorage()

/**
 * JVM desktop settings store. The keys mirror [MmkvSettingsStorage] so settings move unchanged
 * between targets; macOS stores them in the user preferences plist.
 */
class DesktopSettingsStorage(
    private val prefs: Preferences = Preferences.userRoot().node("com/mt/wish"),
) : SettingsStorage {
    override fun load(): AppSettings {
        val mode = prefs.get(KEY_TODAY_PAGE_MODE, "").takeIf { it.isNotBlank() } ?: run {
            val allHidden = prefs.getBoolean(KEY_TODAY_ALL_PAGE_HIDDEN, false)
            val gamesHidden = prefs.getBoolean(KEY_TODAY_GAME_PAGES_HIDDEN, false)
            when {
                allHidden -> TodayPageMode.GAMES_ONLY.key
                gamesHidden -> TodayPageMode.ALL_ONLY.key
                else -> TodayPageMode.ALL_AND_GAMES.key
            }
        }
        return AppSettings(
            themeMode = AppSettings.normalizeThemeMode(prefs.getInt(KEY_THEME_MODE, 0)),
            lastTab = prefs.getInt(KEY_LAST_TAB, 0),
            todayGameFilter = prefs.get(KEY_GAME_FILTER, "").takeIf { it.isNotBlank() },
            todayExpanded = prefs.getBoolean(KEY_TODAY_EXPANDED, true),
            todayShowUid = prefs.getBoolean(KEY_TODAY_SHOW_UID, true),
            todayShowMaterials = prefs.getBoolean(KEY_TODAY_SHOW_MATERIALS, true),
            todayHiddenGames = decodeNameList(prefs.get(KEY_TODAY_HIDDEN_GAMES, "")),
            todayDefaultGame = prefs.get(KEY_TODAY_DEFAULT_GAME, "").takeIf { it.isNotBlank() },
            todayPageMode = mode,
            acceptedUserAgreementVersion = prefs.getInt(KEY_USER_AGREEMENT_VERSION, 0),
            acceptedPrivacyPolicyVersion = prefs.getInt(KEY_PRIVACY_POLICY_VERSION, 0),
            autoUpdateCheck = prefs.getBoolean(KEY_AUTO_UPDATE_CHECK, true),
            updateBetaChannel = prefs.getBoolean(KEY_UPDATE_BETA_CHANNEL, false),
            updateLastCheckAt = prefs.getLong(KEY_UPDATE_LAST_CHECK_AT, 0L),
            updatePromptedVersion = prefs.get(KEY_UPDATE_PROMPTED_VERSION, ""),
        )
    }

    override fun save(settings: AppSettings) {
        prefs.putInt(KEY_THEME_MODE, AppSettings.normalizeThemeMode(settings.themeMode))
        prefs.putInt(KEY_LAST_TAB, settings.lastTab)
        prefs.put(KEY_GAME_FILTER, settings.todayGameFilter.orEmpty())
        prefs.putBoolean(KEY_TODAY_EXPANDED, settings.todayExpanded)
        prefs.putBoolean(KEY_TODAY_SHOW_UID, settings.todayShowUid)
        prefs.putBoolean(KEY_TODAY_SHOW_MATERIALS, settings.todayShowMaterials)
        prefs.put(KEY_TODAY_HIDDEN_GAMES, settings.todayHiddenGames.joinToString(","))
        prefs.put(KEY_TODAY_DEFAULT_GAME, settings.todayDefaultGame.orEmpty())
        prefs.put(KEY_TODAY_PAGE_MODE, settings.resolvedTodayPageMode.key)
        prefs.putInt(KEY_USER_AGREEMENT_VERSION, settings.acceptedUserAgreementVersion)
        prefs.putInt(KEY_PRIVACY_POLICY_VERSION, settings.acceptedPrivacyPolicyVersion)
        prefs.putBoolean(KEY_AUTO_UPDATE_CHECK, settings.autoUpdateCheck)
        prefs.putBoolean(KEY_UPDATE_BETA_CHANNEL, settings.updateBetaChannel)
        prefs.putLong(KEY_UPDATE_LAST_CHECK_AT, settings.updateLastCheckAt)
        prefs.put(KEY_UPDATE_PROMPTED_VERSION, settings.updatePromptedVersion)
    }

    override fun deviceId(): String {
        val existing = prefs.get(KEY_DEVICE_ID, "")
        if (existing.isNotBlank()) return existing
        val generated = randomUuid()
        prefs.put(KEY_DEVICE_ID, generated)
        return generated
    }

    private companion object {
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_LAST_TAB = "last_tab"
        const val KEY_GAME_FILTER = "today_game_filter"
        const val KEY_TODAY_EXPANDED = "today_expanded"
        const val KEY_TODAY_SHOW_UID = "today_show_uid"
        const val KEY_TODAY_SHOW_MATERIALS = "today_show_materials"
        const val KEY_TODAY_HIDDEN_GAMES = "today_hidden_games"
        const val KEY_TODAY_DEFAULT_GAME = "today_default_game"
        const val KEY_TODAY_PAGE_MODE = "today_page_mode"
        const val KEY_TODAY_ALL_PAGE_HIDDEN = "today_all_page_hidden"
        const val KEY_TODAY_GAME_PAGES_HIDDEN = "today_game_pages_hidden"
        const val KEY_USER_AGREEMENT_VERSION = "legal_user_agreement_version"
        const val KEY_PRIVACY_POLICY_VERSION = "legal_privacy_policy_version"
        const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
        const val KEY_UPDATE_BETA_CHANNEL = "update_beta_channel"
        const val KEY_UPDATE_LAST_CHECK_AT = "update_last_check_at"
        const val KEY_UPDATE_PROMPTED_VERSION = "update_prompted_version"
        const val KEY_DEVICE_ID = "device_id"

        private fun decodeNameList(raw: String?): List<String> =
            raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }
}
