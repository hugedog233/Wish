package com.mt.wish.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mt.wish.data.WishRepository
import com.mt.wish.ui.components.Footnote
import com.mt.wish.ui.components.pageScrollBar
import com.mt.wish.ui.update.UpdateManager
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
fun UpdateSettingsScreen(
    repository: WishRepository,
    manager: UpdateManager,
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    val settings by repository.settings.collectAsState()

    LaunchedEffect(Unit) {
        if (settings.autoUpdateCheck) manager.requestNotificationPermission()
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
        item(key = "update-title") { SmallTitle(text = "更新") }
        item(key = "update") {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                SwitchPreference(
                    title = "自动检查更新",
                    checked = settings.autoUpdateCheck,
                    onCheckedChange = { manager.setAutoCheck(it) },
                )
                SwitchPreference(
                    title = "Beta版更新",
                    checked = settings.updateBetaChannel,
                    onCheckedChange = { manager.setBetaChannel(it) },
                )
            }
        }
        item(key = "update-note") {
            Footnote(
                text = "在此设备上接收Beta版更新，试用 Wish 预发布版本并提供反馈，协助开发者改进软件。预发行版本可能会存在不稳定的情况，开启需要谨慎",
            )
        }
    }
}
