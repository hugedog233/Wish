package com.mt.wish.ui.utils

import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference

@Composable
fun UtilsScreen(
    listState: LazyListState,
    contentPadding: PaddingValues,
    onOpenGacha: () -> Unit,
    onOpenMaterials: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    fun openMap(url: String) {
        try {
            uriHandler.openUri(url)
        } catch (_: Exception) {
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = PaddingValues(
            start = 0.dp,
            end = 0.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(key = "tools") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    ArrowPreference(
                        title = "抽卡记录管理",
                        onClick = onOpenGacha,
                    )
                }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    ArrowPreference(
                        title = "原神每日材料",
                        onClick = onOpenMaterials,
                    )
                    ArrowPreference(
                        title = "原神互动地图",
                        onClick = { openMap(GENSHIN_MAP_URL) },
                    )
                    ArrowPreference(
                        title = "崩坏：星穹铁道互动地图",
                        onClick = { openMap(STAR_RAIL_MAP_URL) },
                    )
                }
            }
        }
    }
}

private const val GENSHIN_MAP_URL = "https://webstatic.mihoyo.com/ys/app/interactive-map/index.html"
private const val STAR_RAIL_MAP_URL = "https://webstatic.mihoyo.com/sr/app/interactive-map/index.html"
