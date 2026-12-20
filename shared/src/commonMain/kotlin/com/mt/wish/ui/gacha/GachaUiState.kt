package com.mt.wish.ui.gacha

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.mt.wish.data.GachaImportSummary
import com.mt.wish.data.model.GachaArchive
import com.mt.wish.data.model.GachaCodec
import com.mt.wish.data.model.GachaProfile
import com.mt.wish.data.model.GachaPools
import com.mt.wish.data.model.Game

/** State for one online gacha fetch, shared by the progress and result routes. */
@Stable
class GachaFetchSession(
    val game: Game,
    val quickProfileKey: String?,
    val url: String,
    val archive: GachaArchive = GachaArchive.MAIN,
) {
    var progress by mutableStateOf("")
    var summary by mutableStateOf<GachaImportSummary?>(null)
    var errorMessage by mutableStateOf<String?>(null)
    var completed by mutableStateOf(false)
    var failed by mutableStateOf(false)
}

/** Shared selection state for the gacha pages and their pushed subpages. */
@Stable
class GachaUiState {
    var selectedProfileKey by mutableStateOf<String?>(null)
    var selectedPoolKey by mutableStateOf<String?>(null)
    var detailsPoolKey by mutableStateOf<String?>(null)
    var detailsRarity by mutableIntStateOf(5)
    var detailsShowDate by mutableStateOf(false)
    var bigChartPoolKey by mutableStateOf<String?>(null)
    /** Auto-detected wish-history link from the cloud gaming WebView. */
    var cloudDetectedUrl by mutableStateOf<String?>(null)
    /** Link confirmed with the cloud page's 获取 button, consumed by GachaFetchScreen. */
    var cloudCapturedUrl by mutableStateOf<String?>(null)
    /** Set by the cloud page's 获取 button when no link has been detected yet. */
    var cloudGetRequested by mutableStateOf(false)
    /** Pending fetch inputs carried from the URL route to the ready route. */
    var pendingFetchGame by mutableStateOf<Game?>(null)
    var pendingFetchArchive by mutableStateOf(GachaArchive.MAIN)
    var pendingFetchUrl by mutableStateOf("")
    var pendingFetchProfileKey by mutableStateOf<String?>(null)
    /** Active online fetch carried from the progress route to the result route. */
    var fetchSession by mutableStateOf<GachaFetchSession?>(null)
    /** Parsed file selection carried from the fetch page into the file-import page. */
    var pendingImportPreview by mutableStateOf<GachaCodec.ImportResult?>(null)

    fun ensureDefault(profiles: List<GachaProfile>) {
        val current = profiles.firstOrNull { it.uidWithGame == selectedProfileKey } ?: profiles.firstOrNull()
        if (current == null) {
            selectedProfileKey = null
            selectedPoolKey = null
            return
        }
        if (selectedProfileKey != current.uidWithGame) {
            selectedProfileKey = current.uidWithGame
            selectedPoolKey = null
        }
        val poolDefs = GachaPools.knownPoolDefs(current.game, current.archive)
        val defaultPool = poolDefs.firstOrNull()?.key ?: "301"
        if (selectedPoolKey == null || poolDefs.none { it.key == selectedPoolKey }) {
            selectedPoolKey = defaultPool
        }
        if (detailsPoolKey == null) detailsPoolKey = selectedPoolKey
        if (bigChartPoolKey == null) bigChartPoolKey = selectedPoolKey
    }
}

@Composable
fun rememberGachaUiState(): GachaUiState = remember { GachaUiState() }
