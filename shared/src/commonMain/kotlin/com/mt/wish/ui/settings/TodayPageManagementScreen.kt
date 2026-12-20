package com.mt.wish.ui.settings

import com.mt.wish.ui.components.Footnote
import com.mt.wish.ui.components.TrackPageOverlay
import com.mt.wish.ui.components.WishEmptyState
import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.Profile
import com.mt.wish.data.model.TodayPageMode
import com.mt.wish.data.model.orderTodayGamesByProfiles
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.DrawerListHandle
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun TodayPageManagementScreen(
    repository: WishRepository,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
    onEditProfile: (String) -> Unit,
) {
    val settings by repository.settings.collectAsState()
    val profiles by repository.profiles.collectAsState()
    var showClearCache by remember { mutableStateOf(false) }
    TrackPageOverlay(showClearCache)
    val orderedGames = remember(profiles) { orderTodayGamesByProfiles(profiles) }
    val sortedProfiles = remember(profiles) { profiles.sortedBy { it.priority } }
    val visibleScope = settings.visibleTodayGames
    val visibleScopeNames = remember(visibleScope) { visibleScope.map { it.name }.toSet() }
    val pageMode = settings.resolvedTodayPageMode
    val pageOptions: List<Game?> = remember(pageMode, orderedGames, visibleScopeNames) {
        buildList {
            if (pageMode != TodayPageMode.GAMES_ONLY) add(null)
            if (pageMode != TodayPageMode.ALL_ONLY) addAll(orderedGames.filter { it.name in visibleScopeNames })
        }
    }
    val defaultIndex = pageOptions
        .indexOfFirst { it?.name == settings.todayDefaultGame }
        .coerceAtLeast(0)
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { 64.dp.toPx() }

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
        item(key = "pages-title") { SmallTitle(text = "分页与默认页面") }
        item(key = "pages") {
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GlassDropdownPreference(
                        title = "分页显示",
                        items = TodayPageMode.entries.map { it.label },
                        selectedIndex = pageMode.ordinal,
                        onSelectedIndexChange = { index ->
                            val mode = TodayPageMode.entries.getOrNull(index) ?: TodayPageMode.ALL_AND_GAMES
                            repository.updateSettings { current ->
                                current.copy(todayPageMode = mode.key).normalizedToday()
                            }
                        },
                        backdrop = backdrop,
                    )
                    if (pageOptions.size > 1) {
                        GlassDropdownPreference(
                            title = "默认页面",
                            items = pageOptions.map { it?.displayName ?: "全部" },
                            selectedIndex = defaultIndex,
                            onSelectedIndexChange = { index ->
                                val selectedName = pageOptions.getOrNull(index)?.name
                                repository.updateSettings { current ->
                                    current.copy(
                                        todayDefaultGame = selectedName,
                                        todayGameFilter = selectedName,
                                    ).normalizedToday()
                                }
                            },
                            backdrop = backdrop,
                        )
                    }
                }
            }
        }

        item(key = "games-title") { SmallTitle(text = "首页展示") }
        item(key = "games") {
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Game.entries.forEach { game ->
                        val shown = game.name !in settings.todayHiddenGames
                        SwitchPreference(
                            title = game.displayName,
                            checked = shown,
                            enabled = !shown || visibleScope.size > 1,
                            onCheckedChange = { checked ->
                                repository.updateSettings { current ->
                                    val nextHidden = if (checked) {
                                        current.todayHiddenGames - game.name
                                    } else {
                                        (current.todayHiddenGames + game.name).distinct()
                                    }
                                    current.copy(todayHiddenGames = nextHidden).normalizedToday()
                                }
                            },
                        )
                        if (game == Game.GENSHIN && shown) {
                            SwitchPreference(
                                title = "原神今日材料",
                                checked = settings.todayShowMaterials,
                                onCheckedChange = { checked ->
                                    repository.updateSettings { it.copy(todayShowMaterials = checked) }
                                },
                            )
                        }
                    }
                }
            }
        }
        item(key = "games-footnote") {
            Footnote(text = "至少保留一个游戏")
        }

        item(key = "dynamic-title") { SmallTitle(text = "动态") }
        item(key = "dynamic") {
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        title = "默认展开动态详情",
                        checked = settings.todayExpanded,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(todayExpanded = checked) }
                        },
                    )
                    SwitchPreference(
                        title = "展示 UID",
                        checked = settings.todayShowUid,
                        onCheckedChange = { checked ->
                            repository.updateSettings { it.copy(todayShowUid = checked) }
                        },
                    )
                    ArrowPreference(
                        title = "清除动态缓存",
                        summary = "仅清除本地缓存的今日动态数据，不影响账号与抽卡记录",
                        onClick = { showClearCache = true },
                    )
                }
            }
        }

        if (sortedProfiles.isEmpty()) {
            item(key = "sort-empty") {
                WishEmptyState(
                    icon = MiuixIcons.Symbol.AccountsSync.toImageVector(),
                    text = "暂无可排序的账号",
                    modifier = Modifier.fillMaxWidth().heightIn(min = 190.dp),
                )
            }
        } else {
            item(key = "sort-title") { SmallTitle(text = "账号排序") }
            item(key = "sort") {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        sortedProfiles.forEach { profile ->
                            key(profile.id) {
                                val isDragging = draggingId == profile.id
                                SortableProfileRow(
                                    profile = profile,
                                    dimmed = profile.game.name in settings.todayHiddenGames,
                                    isDragging = isDragging,
                                    dragOffsetY = if (isDragging) dragOffsetY else 0f,
                                    onClick = { onEditProfile(profile.id) },
                                    onDragStart = {
                                        draggingId = profile.id
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { deltaY ->
                                        dragOffsetY += deltaY
                                        while (dragOffsetY >= rowHeightPx / 2f) {
                                            val order = repository.profiles.value.sortedBy { it.priority }
                                            val currentIndex = order.indexOfFirst { it.id == profile.id }
                                            if (currentIndex < 0 || currentIndex >= order.lastIndex) {
                                                dragOffsetY = dragOffsetY.coerceAtMost(rowHeightPx / 2f)
                                                break
                                            }
                                            repository.moveProfile(profile.id, up = false)
                                            dragOffsetY -= rowHeightPx
                                        }
                                        while (dragOffsetY <= -rowHeightPx / 2f) {
                                            val order = repository.profiles.value.sortedBy { it.priority }
                                            val currentIndex = order.indexOfFirst { it.id == profile.id }
                                            if (currentIndex <= 0) {
                                                dragOffsetY = dragOffsetY.coerceAtLeast(-rowHeightPx / 2f)
                                                break
                                            }
                                            repository.moveProfile(profile.id, up = true)
                                            dragOffsetY += rowHeightPx
                                        }
                                    },
                                    onDragEnd = {
                                        draggingId = null
                                        dragOffsetY = 0f
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    GlassDialog(
        show = showClearCache,
        onDismissRequest = { showClearCache = false },
        backdrop = pageBackdrop,
        title = "清除动态缓存？",
        summary = "本地缓存的今日动态会被清空，下次刷新会重新从服务器获取。",
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassDialogButton(
                onClick = { showClearCache = false },
                modifier = Modifier.weight(1f),
            ) {
                Text("取消", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    repository.clearNoteCache()
                    showClearCache = false
                },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Destructive,
            ) {
                Text("清除", style = MiuixTheme.textStyles.button)
            }
        }
    }
}

@Composable
private fun SortableProfileRow(
    profile: Profile,
    dimmed: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    onClick: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                val scale = if (isDragging) 1.02f else 1f
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (isDragging) {
                    Modifier
                        .background(
                            color = MiuixTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                        )
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = profile.name.ifBlank { profile.uid },
                style = MiuixTheme.textStyles.body1,
                color = if (dimmed) MiuixTheme.colorScheme.disabledOnSurface else MiuixTheme.colorScheme.onBackground,
            )
            Text(
                text = "${profile.game.shortName}｜${profile.uid}",
                style = MiuixTheme.textStyles.footnote1,
                color = if (dimmed) MiuixTheme.colorScheme.disabledOnSurface else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .pointerInput(profile.id) {
                    detectDragGestures(
                        onDragStart = { onDragStart() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDrag(dragAmount.y)
                        },
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragEnd,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.DrawerListHandle.toImageVector(),
                contentDescription = "拖拽排序",
                modifier = Modifier.size(20.dp),
                tint = if (dimmed) {
                    MiuixTheme.colorScheme.disabledOnSurface
                } else {
                    MiuixTheme.colorScheme.onSurfaceVariantActions
                },
            )
        }
    }
}
