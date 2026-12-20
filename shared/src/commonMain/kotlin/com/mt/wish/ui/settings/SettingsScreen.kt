package com.mt.wish.ui.settings

import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.AppSettings
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.ArrowPreference

@Composable
fun SettingsScreen(
    repository: WishRepository,
    appVersion: String,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    onOpenTodayManagement: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenFaq: () -> Unit,
    onOpenUpdateSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    val profiles by repository.profiles.collectAsState()
    val settings by repository.settings.collectAsState()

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
        item(key = "account-title") { SmallTitle(text = "账号") }
        item(key = "account") {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                ArrowPreference(
                    title = "管理账号",
                    summary = if (profiles.isEmpty()) "还没有添加账号" else "已添加 ${profiles.size} 个账号",
                    onClick = onOpenProfiles,
                )
            }
        }

        item(key = "today-title") { SmallTitle(text = "今日页面") }
        item(key = "today") {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                ArrowPreference(
                    title = "今日页面管理",
                    summary = "首页游戏、页面开关与账号排序",
                    onClick = onOpenTodayManagement,
                )
            }
        }

        item(key = "appearance-title") { SmallTitle(text = "外观") }
        item(key = "appearance") {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                GlassDropdownPreference(
                    title = "主题模式",
                    items = AppSettings.THEME_MODE_LABELS,
                    selectedIndex = AppSettings.normalizeThemeMode(settings.themeMode)
                        .coerceIn(0, AppSettings.THEME_MODE_LABELS.lastIndex),
                    onSelectedIndexChange = { index ->
                        repository.updateSettings { it.copy(themeMode = index) }
                    },
                    backdrop = backdrop,
                )
            }
        }

        item(key = "other-title") { SmallTitle(text = "其他") }
        item(key = "other") {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                ArrowPreference(
                    title = "更新设置",
                    onClick = onOpenUpdateSettings,
                )
                ArrowPreference(
                    title = "常见问题",
                    onClick = onOpenFaq,
                )
                ArrowPreference(
                    title = "关于 Wish",
                    summary = "版本 $appVersion",
                    onClick = onAbout,
                )
            }
        }
    }
}
