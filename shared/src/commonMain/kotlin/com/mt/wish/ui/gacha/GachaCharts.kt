package com.mt.wish.ui.gacha

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mt.wish.data.model.GachaArchive
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.PoolStats
import com.mt.wish.ui.components.WishEmptyState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CoolFeatures
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/**
 * Chart bar colors: higher-saturation tones with slightly brighter variants in dark mode.
 */
private fun gachaBarColor(drawCount: Int, dark: Boolean): Color = when {
    drawCount < 0 -> if (dark) Color(0xFF98989D) else Color(0xFF8E8E93)
    drawCount < 50 -> if (dark) Color(0xFF39C6F2) else Color(0xFF2FC4F0)
    drawCount < 62 -> if (dark) Color(0xFF42D274) else Color(0xFF3FD16F)
    drawCount < 70 -> if (dark) Color(0xFFFFC94A) else Color(0xFFFFC93C)
    drawCount < 80 -> if (dark) Color(0xFFFFA84D) else Color(0xFFFF9F43)
    else -> if (dark) Color(0xFFFF6259) else Color(0xFFFF5A52)
}

@Composable
private fun NoFiveStarText(archive: GachaArchive, poolKey: String) {
    WishEmptyState(
        icon = MiuixIcons.Symbol.CoolFeatures.toImageVector(),
        text = when {
            archive == GachaArchive.GENSHIN_UGC && poolKey == "1000" -> "常驻颂愿最高为四星"
            archive == GachaArchive.GENSHIN_UGC -> "尚未搜索到五星颂愿物品"
            else -> "尚未搜索到五星角色或武器"
        },
        compact = true,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    )
}

@Composable
fun GachaChartHorizontalForGame(stats: PoolStats, game: Game) {
    val fiveStars = stats.fiveStars
    if (fiveStars.isEmpty()) {
        NoFiveStarText(stats.pool.archive, stats.pool.key)
        return
    }
    val average = fiveStars.sumOf { it.drawCount } / maxOf(fiveStars.size, 1)
    val averageRatio = (average.coerceIn(0, 100)) / 100f
    val dark = isGachaDarkTheme()
    val gridColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.12f)
    val averageLineColor = if (dark) Color(0xFF8E8E93) else Color(0xFFB8B8BD)
    val averageLabelColor = if (dark) Color(0xFF98989D) else Color(0xFFAEAEB2)
    val labelColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val chartHeight = 80.dp
    val cellWidth = 46.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "平均抽数: $average",
            style = MiuixTheme.textStyles.footnote2,
            color = averageLabelColor,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.End)
                .padding(bottom = 4.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Top,
        ) {
        // Ruler column: percentage labels 100/75/50/25 vertically, 0 below the chart.
        Column(
            modifier = Modifier.width(32.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Spacer(Modifier.height(12.dp))
            Box(modifier = Modifier.width(32.dp).height(chartHeight)) {
                listOf("100" to 0f, "75" to 0.25f, "50" to 0.5f, "25" to 0.75f).forEach { (label, fraction) ->
                    Text(
                        text = label,
                        style = MiuixTheme.textStyles.footnote2,
                        color = labelColor,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(y = chartHeight * fraction),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Box(modifier = Modifier.width(32.dp).height(32.dp)) {
                Text(
                    text = "0",
                    style = MiuixTheme.textStyles.footnote2,
                    color = labelColor,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-2).dp, y = (-8).dp),
                )
            }
        }

        fiveStars.forEach { entry ->
            val ratio = (entry.drawCount.coerceIn(0, 100)) / 100f
            Column(
                modifier = Modifier.width(cellWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(12.dp))
                Box(modifier = Modifier.width(cellWidth).height(chartHeight)) {
                    // Reference lines at 100 / 75 / 50 / 25 / 0.
                    for (index in 0..4) {
                        Box(
                            modifier = Modifier
                                .offset(y = chartHeight * (index * 0.25f))
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(gridColor),
                        )
                    }
                    // Draw count + bar anchored to the bottom.
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = entry.drawCount.toString(),
                            style = MiuixTheme.textStyles.footnote2,
                            color = labelColor,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .width(25.dp)
                                .height((chartHeight * ratio).coerceAtLeast(2.dp))
                                .squircleClip(4.dp)
                                .background(gachaBarColor(entry.drawCount, dark)),
                        )
                    }
                    // Average line sits above the bars.
                    Box(
                        modifier = Modifier
                            .offset(y = chartHeight * (1f - averageRatio))
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(averageLineColor),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier.width(cellWidth).height(32.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    GachaItemBadge(
                        game = game,
                        itemId = entry.record.itemId,
                        rank = entry.record.rankType,
                        size = 32.dp,
                        archive = stats.pool.archive,
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
fun GachaChartVertical(stats: PoolStats, game: Game) {
    val fiveStars = stats.fiveStars
    if (fiveStars.isEmpty()) {
        NoFiveStarText(stats.pool.archive, stats.pool.key)
        return
    }
    val average = fiveStars.sumOf { it.drawCount } / maxOf(fiveStars.size, 1)
    val averageRatio = (average.coerceIn(0, 100)) / 100f
    val dark = isGachaDarkTheme()
    val gridColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.12f)
    val averageLineColor = if (dark) Color(0xFF8E8E93) else Color(0xFFB8B8BD)
    val labelColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val averageLabelColor = if (dark) Color(0xFF98989D) else Color(0xFFAEAEB2)

    Column(modifier = Modifier.fillMaxWidth()) {
        // Header: average count label sits at the top, aligned to the average-line position.
        Row(
            modifier = Modifier.fillMaxWidth().height(22.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Spacer(Modifier.width(60.dp))
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val chartWidth = maxWidth
                val lineXPx = with(LocalDensity.current) { (chartWidth * averageRatio).toPx() }
                val labelShiftPx = with(LocalDensity.current) { 20.dp.roundToPx() }
                Text(
                    text = "平均抽数: $average",
                    style = MiuixTheme.textStyles.footnote2,
                    color = averageLabelColor,
                    maxLines = 1,
                    modifier = Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints.copy(minWidth = 0))
                        val x = (lineXPx - placeable.width + labelShiftPx).roundToInt().coerceAtLeast(0)
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.placeRelative(x, 0)
                        }
                    },
                )
            }
            Spacer(Modifier.width(30.dp))
        }

        // One row per 5★ entry. Rows touch vertically so the grid and average lines stay continuous.
        fiveStars.forEach { entry ->
            val ratio = (entry.drawCount.coerceIn(0, 100)) / 100f
            Row(
                modifier = Modifier.fillMaxWidth().height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.width(48.dp).fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    GachaItemBadge(
                        game = game,
                        itemId = entry.record.itemId,
                        rank = entry.record.rankType,
                        size = 48.dp,
                        archive = stats.pool.archive,
                    )
                }
                Spacer(Modifier.width(12.dp))
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val chartWidth = maxWidth
                    val lineMaxX = (chartWidth - 1.dp).coerceAtLeast(0.dp)
                    for (fraction in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
                        val x = (chartWidth * fraction).coerceIn(0.dp, lineMaxX)
                        Box(
                            modifier = Modifier
                                .offset(x = x)
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(gridColor),
                        )
                    }
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = entry.nameFor(game, stats.pool.archive),
                            style = MiuixTheme.textStyles.footnote2,
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier.wrapContentWidth(unbounded = true, align = Alignment.Start),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width((chartWidth * ratio).coerceAtLeast(2.dp))
                                    .height(22.dp)
                                    .squircleClip(4.dp)
                                    .background(gachaBarColor(entry.drawCount, dark)),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = entry.drawCount.toString(),
                                style = MiuixTheme.textStyles.footnote2,
                                color = labelColor,
                                maxLines = 1,
                            )
                            Box(
                                modifier = Modifier.width(35.dp).height(22.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (stats.pool.surinukable && entry.isSurinuked) {
                                    GachaAppraiserIcon(
                                        game = game,
                                        level = 1,
                                        size = 35.dp,
                                        selected = true,
                                    )
                                }
                            }
                        }
                    }
                    // Average line overlays the horizontal bar (and the rest of the row).
                    Box(
                        modifier = Modifier
                            .offset(x = (chartWidth * averageRatio).coerceIn(0.dp, lineMaxX))
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(averageLineColor),
                    )
                }
                Spacer(Modifier.width(30.dp))
            }
        }

        // Bottom ruler: 0/25/50/75/100 labels and the average line continues through it.
        Row(
            modifier = Modifier.fillMaxWidth().height(20.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Spacer(Modifier.width(60.dp))
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val chartWidth = maxWidth
                val lineMaxX = (chartWidth - 1.dp).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .offset(x = (chartWidth * averageRatio).coerceIn(0.dp, lineMaxX))
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(averageLineColor),
                )
                Row(modifier = Modifier.fillMaxSize()) {
                    listOf("25", "50", "75", "100").forEach { label ->
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            Text(
                                text = label,
                                style = MiuixTheme.textStyles.footnote2,
                                color = labelColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Text(
                    text = "0",
                    style = MiuixTheme.textStyles.footnote2,
                    color = labelColor,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
            Spacer(Modifier.width(30.dp))
        }
    }
}
