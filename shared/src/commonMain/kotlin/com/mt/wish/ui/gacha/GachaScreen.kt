package com.mt.wish.ui.gacha

import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.GachaArchive
import com.mt.wish.data.model.GachaPools
import com.mt.wish.data.model.GachaProfile
import com.mt.wish.data.model.GachaStatsCalculator
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.PoolStats
import com.mt.wish.data.model.Profile
import com.mt.wish.ui.components.TrackPageOverlay
import com.mt.wish.ui.components.WishEmptyState
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.VolumeConversion
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/**
 * Gacha overview: profile switcher, pool picker, horizontal pity chart, stats/appraiser section,
 * and entries to the detailed chart/list pages.
 */
@Composable
fun GachaScreen(
    repository: WishRepository,
    uiState: GachaUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    onOpenBigChart: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    val gachaProfiles by repository.gachaProfiles.collectAsState()
    val accountProfiles by repository.profiles.collectAsState()
    val nameByGpid = remember(accountProfiles) { gachaAccountNames(accountProfiles) }
    LaunchedEffect(gachaProfiles) { uiState.ensureDefault(gachaProfiles) }

    val selected = gachaProfiles.firstOrNull { it.uidWithGame == uiState.selectedProfileKey }
        ?: gachaProfiles.firstOrNull()
    val game = selected?.game
    val archive = selected?.archive ?: GachaArchive.MAIN
    val poolDefs = remember(game, archive) {
        game?.let { GachaPools.knownPoolDefs(it, archive) }.orEmpty()
    }
    val defaultPoolKey = poolDefs.firstOrNull()?.key ?: "301"
    val poolKey = uiState.selectedPoolKey?.takeIf { key -> poolDefs.any { it.key == key } } ?: defaultPoolKey
    val currentPityByPool = selected?.currentPity.orEmpty()
    val stats = remember(selected?.records, currentPityByPool, game, archive) {
        if (selected == null || game == null) emptyList()
        else GachaStatsCalculator.compute(game, selected.records, selected.currentPity, archive)
    }
    val currentPoolStats = remember(game, archive, poolKey, stats, currentPityByPool) {
        if (game == null) null
        else stats.firstOrNull { it.pool.key == poolKey }
            ?: GachaStatsCalculator.computePool(game, poolKey, emptyList(), currentPityByPool[poolKey], archive)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (gachaProfiles.isNotEmpty()) {
            item(key = "profile-switcher") {
                GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    val selectedIndex = gachaProfiles.indexOfFirst { it.uidWithGame == selected?.uidWithGame }
                        .coerceAtLeast(0)
                    GlassDropdownPreference(
                        title = "抽卡人",
                        items = gachaProfiles.map { profile ->
                            profileLabel(profile, nameByGpid[profile.uidWithGame])
                        },
                        selectedIndex = selectedIndex,
                        onSelectedIndexChange = { index ->
                            uiState.selectedProfileKey = gachaProfiles.getOrNull(index)?.uidWithGame
                            uiState.selectedPoolKey = null
                        },
                        backdrop = backdrop,
                    )
                }
            }
        }

        if (selected == null || game == null) {
            item(key = "empty") {
                WishEmptyState(
                    icon = MiuixIcons.Symbol.VolumeConversion.toImageVector(),
                    text = "暂无抽卡记录",
                    hint = "使用右上角的添加按钮粘贴祈愿历史记录链接，\n或从导入页面选择 UIGF / SRGF / GIGF 文件",
                    modifier = Modifier.fillParentMaxSize(),
                )
            }
        } else {
            item(key = "pool-chart") {
                val poolIndex = poolDefs.indexOfFirst { it.key == poolKey }.coerceAtLeast(0)
                GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GlassDropdownPreference(
                            title = GachaPools.filterLabel(game, archive),
                            items = poolDefs.map { it.label },
                            selectedIndex = poolIndex,
                            onSelectedIndexChange = { index ->
                                uiState.selectedPoolKey = poolDefs.getOrNull(index)?.key ?: poolKey
                            },
                            backdrop = backdrop,
                        )
                        currentPoolStats?.let { poolStats ->
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                                GachaChartHorizontalForGame(poolStats, game)
                            }
                        }
                        HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                        ArrowPreference(
                            title = "详细图表",
                            onClick = {
                                uiState.bigChartPoolKey = poolKey
                                onOpenBigChart()
                            },
                        )
                    }
                }
            }

            item(key = "stats") {
                currentPoolStats?.let { poolStats ->
                    PoolStatsCard(
                        stats = poolStats,
                        game = game,
                    )
                }
            }

            item(key = "detail-list-link") {
                GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    ArrowPreference(
                        title = "详细记录",
                        onClick = {
                            uiState.detailsPoolKey = poolKey
                            onOpenDetails()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PoolStatsCard(
    stats: PoolStats,
    game: Game,
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val rarity = rarityDisplayName(stats.pool.topRarity)
            StatLine("垫数（自前次${rarity}起算）", "${stats.currentPity}抽")
            StatLine("总抽数", stats.totalPulls.toString())
            StatLine("${rarity}平均抽数", stats.averagePity?.toInt()?.toString() ?: "0")
            if (stats.pool.surinukable) {
                StatLine("非常驻五星平均抽数", stats.averageLimitedPity?.toString() ?: "0")
                stats.standardHitRate?.let { rate ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "常驻命中率",
                            style = MiuixTheme.textStyles.body2,
                            modifier = Modifier.weight(1f),
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatPercent(rate.rate), style = MiuixTheme.textStyles.body2)
                            if (rate.confidence != 3) {
                                Text(
                                    text = rate.confidenceLabel,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
                if (game != Game.ZENLESS) {
                    HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = when (game) {
                                Game.GENSHIN -> "派蒙的评价"
                                Game.STAR_RAIL -> "三月七的评价"
                                Game.ZENLESS -> "绳网评价"
                            },
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            (1..5).forEach { level ->
                                GachaAppraiserIcon(
                                    game = game,
                                    level = level,
                                    size = 50.dp,
                                    selected = level == stats.appraisedLevel,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
        Text(text = value, style = MiuixTheme.textStyles.body2)
    }
}

internal fun profileLabel(profile: GachaProfile, name: String?): String {
    val displayName = name?.takeIf { it.isNotBlank() }
    return if (displayName != null) {
        "${profile.uidPrefix}-${profile.uid} · $displayName"
    } else {
        "${profile.uidPrefix}-${profile.uid}"
    }
}

internal fun gachaAccountNames(profiles: List<Profile>): Map<String, String> = buildMap {
    for (profile in profiles) {
        put(profile.game.withUid(profile.uid), profile.name)
        if (profile.game == Game.GENSHIN) {
            put("${GachaArchive.GENSHIN_UGC.key}-${profile.uid}", profile.name)
        }
    }
}

internal fun rarityDisplayName(rarity: Int): String = when (rarity) {
    5 -> "五星"
    4 -> "四星"
    3 -> "三星"
    2 -> "二星"
    else -> "最高稀有度"
}

internal fun formatPercent(rate: Double): String {
    val scaled = (rate * 10000).roundToInt()
    val whole = scaled / 100
    val fraction = scaled % 100
    return when {
        fraction == 0 -> "$whole%"
        fraction % 10 == 0 -> "$whole.${fraction / 10}%"
        else -> "$whole.${fraction.toString().padStart(2, '0')}%"
    }
}

// Keep the unused import from being flagged if the clickable helper is removed later.
@Suppress("unused")
private fun Modifier.noIndicationClickable(onClick: () -> Unit): Modifier =
    clickable(interactionSource = null, indication = null, onClick = onClick)
