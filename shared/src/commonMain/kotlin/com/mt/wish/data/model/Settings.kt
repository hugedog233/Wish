package com.mt.wish.data.model

import kotlinx.serialization.Serializable

/**
 * Persisted app preferences. [themeMode] uses the standard Miuix colour schemes:
 * 0 System, 1 Light, 2 Dark.
 */
@Serializable
enum class TodayPageMode(val key: String, val label: String) {
    ALL_AND_GAMES("ALL_AND_GAMES", "全部与游戏分页"),
    ALL_ONLY("ALL_ONLY", "仅全部"),
    GAMES_ONLY("GAMES_ONLY", "仅游戏分页"),
    ;

    companion object {
        fun fromKey(raw: String?): TodayPageMode =
            entries.firstOrNull { it.key == raw } ?: ALL_AND_GAMES
    }
}

@Serializable
data class AppSettings(
    val themeMode: Int = 0,
    val lastTab: Int = 0,
    val todayGameFilter: String? = null,
    val todayExpanded: Boolean = true,
    /** Whether Today note cards show the account UID next to the profile name. */
    val todayShowUid: Boolean = true,
    /** Whether the Today page shows the Genshin today-materials card. */
    val todayShowMaterials: Boolean = true,
    /** Games excluded from the Today page and the 全部 page content. */
    val todayHiddenGames: List<String> = emptyList(),
    /** Default Today page: null means 全部, otherwise a Game name. */
    val todayDefaultGame: String? = null,
    /** How the top Today page switcher groups 全部 and game pages. */
    val todayPageMode: String = TodayPageMode.ALL_AND_GAMES.key,
    /** Accepted user agreement version; 0 means not yet accepted. */
    val acceptedUserAgreementVersion: Int = 0,
    /** Accepted privacy policy version; 0 means not yet accepted. */
    val acceptedPrivacyPolicyVersion: Int = 0,
    /** Whether the app checks for updates in the foreground and in the background. */
    val autoUpdateCheck: Boolean = true,
    /** Whether update checks include GitHub pre-releases. */
    val updateBetaChannel: Boolean = false,
    /** Last completed update check time in epoch milliseconds; 0 means never. */
    val updateLastCheckAt: Long = 0L,
    /** Release prompt key already shown to the user. */
    val updatePromptedVersion: String = "",
) {
    val themeModeLabel: String
        get() = THEME_MODE_LABELS.getOrElse(normalizeThemeMode(themeMode)) { THEME_MODE_LABELS[0] }

    val resolvedTodayPageMode: TodayPageMode
        get() = TodayPageMode.fromKey(todayPageMode)

    val allPageEnabled: Boolean get() = resolvedTodayPageMode != TodayPageMode.GAMES_ONLY

    val gamePagesEnabled: Boolean get() = resolvedTodayPageMode != TodayPageMode.ALL_ONLY

    /** Games whose profiles/events/materials are shown on Today. */
    val visibleTodayGames: List<Game>
        get() {
            val hidden = todayHiddenGames.toSet()
            val visible = Game.entries.filterNot { it.name in hidden }
            return visible.ifEmpty { Game.entries }
        }

    /** Enabled game pages/tabs (visible games only; empty in 仅全部 mode). */
    val visibleTodayGamePages: List<Game>
        get() = if (gamePagesEnabled) visibleTodayGames else emptyList()

    /** Default Today page: null means 全部; disabled defaults fall back to an enabled page. */
    val resolvedTodayDefaultGame: Game?
        get() {
            val pages = visibleTodayGamePages
            todayDefaultGame?.let { name ->
                pages.firstOrNull { it.name == name }?.let { return it }
            }
            return if (!allPageEnabled) pages.firstOrNull() else null
        }

    /** Games whose events should be shown for the current Today page filter. */
    val todayEventGames: List<Game>
        get() {
            val explicit = if (gamePagesEnabled) {
                todayGameFilter?.let { name -> visibleTodayGames.firstOrNull { it.name == name } }
            } else {
                null
            }
            val selected = explicit ?: if (!allPageEnabled) {
                resolvedTodayDefaultGame ?: visibleTodayGamePages.firstOrNull()
            } else {
                null
            }
            return selected?.let { listOf(it) } ?: visibleTodayGames
        }

    /** Keeps game visibility, page mode, default and current page consistent. */
    fun normalizedToday(): AppSettings {
        val validNames = Game.entries.map { it.name }.toSet()
        val hiddenScope = todayHiddenGames.filter { it in validNames }.distinct()
        val scopeVisible = Game.entries.filterNot { it.name in hiddenScope }
        val normalizedHiddenScope = if (scopeVisible.isEmpty()) emptyList() else hiddenScope
        val visibleGames = Game.entries.filterNot { it.name in normalizedHiddenScope }
        val mode = resolvedTodayPageMode
        val allPage = mode != TodayPageMode.GAMES_ONLY
        val gamePages = if (mode != TodayPageMode.ALL_ONLY) visibleGames else emptyList()
        val requestedDefault = todayDefaultGame?.takeIf { name -> gamePages.any { it.name == name } }
        val normalizedDefault = when {
            requestedDefault != null -> requestedDefault
            allPage -> null
            else -> gamePages.first().name
        }
        val requestedCurrent = todayGameFilter?.takeIf { name -> gamePages.any { it.name == name } }
        val normalizedCurrent = when {
            requestedCurrent != null -> requestedCurrent
            todayGameFilter == null && allPage -> null
            else -> normalizedDefault
        }
        return copy(
            todayHiddenGames = normalizedHiddenScope,
            todayPageMode = mode.key,
            todayDefaultGame = normalizedDefault,
            todayGameFilter = normalizedCurrent,
        )
    }

    companion object {
        val THEME_MODE_LABELS = listOf("跟随系统", "浅色", "深色")

        /** Keeps previously saved dynamic-colour modes (3/4/5) mapped onto standard light/dark modes. */
        fun normalizeThemeMode(mode: Int): Int = when (mode) {
            0, 1, 2 -> mode
            3 -> 0
            4 -> 1
            5 -> 2
            else -> 0
        }
    }
}

/** Games ordered by the first occurrence in profile priority, then remaining games in fixed order. */
fun orderTodayGamesByProfiles(profiles: List<Profile>): List<Game> {
    val ordered = profiles.sortedBy { it.priority }.map { it.game }.distinct()
    return ordered + Game.entries.filterNot { it in ordered }
}
