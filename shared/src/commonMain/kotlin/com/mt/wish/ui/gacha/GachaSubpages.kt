package com.mt.wish.ui.gacha

import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mt.wish.data.GachaImportSummary
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.GachaArchive
import com.mt.wish.data.model.GachaCodec
import com.mt.wish.data.model.GachaEntryView
import com.mt.wish.data.model.GachaPools
import com.mt.wish.data.model.GachaProfile
import com.mt.wish.data.model.GachaStatsCalculator
import com.mt.wish.data.model.GachaTime
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.Profile
import com.mt.wish.data.net.GachaApi
import com.mt.wish.data.net.GachaFetchOptions
import com.mt.wish.data.net.GachaFetchRange
import com.mt.wish.platform.nowMillis
import com.mt.wish.ui.components.Footnote
import com.mt.wish.ui.components.RetainedDialogState
import com.mt.wish.ui.components.TrackPageOverlay
import com.mt.wish.ui.components.WishCheckboxPreference
import com.mt.wish.ui.components.WishEmptyState
import com.mt.wish.ui.rememberJsonFilePicker
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.VolumeConversion
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val PageHorizontalPadding = 16.dp

@Composable
internal fun GachaSubpagePadding(contentPadding: PaddingValues, extraTop: Int = 4): PaddingValues = PaddingValues(
    start = PageHorizontalPadding,
    end = PageHorizontalPadding,
    top = contentPadding.calculateTopPadding() + extraTop.dp,
    bottom = contentPadding.calculateBottomPadding() + 28.dp,
)

@Composable
fun GachaDetailListScreen(
    repository: WishRepository,
    uiState: GachaUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backdrop: Backdrop,
) {
    val profiles by repository.gachaProfiles.collectAsState()
    LaunchedEffect(profiles) { uiState.ensureDefault(profiles) }
    val selected = profiles.firstOrNull { it.uidWithGame == uiState.selectedProfileKey } ?: profiles.firstOrNull()
    if (selected == null) {
        EmptyGachaPage(listState, contentPadding, "暂无抽卡记录")
        return
    }
    val game = selected.game
    val archive = selected.archive
    val poolDefs = remember(game, archive) { GachaPools.knownPoolDefs(game, archive) }
    val poolKey = uiState.detailsPoolKey?.takeIf { key -> poolDefs.any { it.key == key } } ?: poolDefs.first().key
    val rarityOptions = if (archive == GachaArchive.GENSHIN_UGC) listOf(5, 4, 3, 2) else listOf(5, 4, 3)
    val rarity = uiState.detailsRarity
        .let { if (archive == GachaArchive.GENSHIN_UGC && poolKey == "1000" && it == 5) 4 else it }
        .coerceIn(rarityOptions.last(), 5)
    val showDate = uiState.detailsShowDate
    val entries = remember(selected.records, selected.currentPity, poolKey, rarity, archive) {
        val poolRecords = selected.records.filter {
            GachaPools.canonicalPoolKey(game, it.gachaType, archive) == poolKey
        }
        GachaStatsCalculator.computePool(game, poolKey, poolRecords, selected.currentPity[poolKey], archive).entries
            .filter { it.record.rankType >= rarity }
    }
    val poolIndex = poolDefs.indexOfFirst { it.key == poolKey }.coerceAtLeast(0)
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = GachaSubpagePadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "filters") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GlassDropdownPreference(
                        title = GachaPools.filterLabel(game, archive),
                        items = poolDefs.map { it.label },
                        selectedIndex = poolIndex,
                        onSelectedIndexChange = { index ->
                            uiState.detailsPoolKey = poolDefs.getOrNull(index)?.key ?: poolKey
                        },
                        backdrop = backdrop,
                    )
                    GlassDropdownPreference(
                        title = "稀有等级",
                        items = rarityOptions.map(::rarityFilterLabel),
                        selectedIndex = rarityOptions.indexOf(rarity).coerceAtLeast(0),
                        onSelectedIndexChange = { index ->
                            uiState.detailsRarity = rarityOptions.getOrNull(index) ?: rarity
                        },
                        backdrop = backdrop,
                    )
                    SwitchPreference(
                        checked = showDate,
                        onCheckedChange = { uiState.detailsShowDate = it },
                        title = "显示时间戳",
                    )
                }
            }
        }
        if (entries.isEmpty()) {
            item(key = "empty") {
                WishEmptyState(
                    icon = MiuixIcons.Symbol.VolumeConversion.toImageVector(),
                    text = "当前筛选条件下没有记录",
                    modifier = Modifier.fillParentMaxSize(),
                )
            }
        } else {
            items(entries, key = { it.record.id }) { entry ->
                GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    GachaEntryRow(
                        entry = entry,
                        game = game,
                        showDate = showDate,
                        archive = archive,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

private fun rarityFilterLabel(minRarity: Int): String = when (minRarity) {
    5 -> "★★★★★"
    4 -> "★4 ★5"
    3 -> "★3 ★4 ★5"
    2 -> "★2 ★3 ★4 ★5"
    else -> "$minRarity★ 以上"
}

@Composable
fun GachaBigChartScreen(
    repository: WishRepository,
    uiState: GachaUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backdrop: Backdrop,
) {
    val profiles by repository.gachaProfiles.collectAsState()
    LaunchedEffect(profiles) { uiState.ensureDefault(profiles) }
    val selected = profiles.firstOrNull { it.uidWithGame == uiState.selectedProfileKey } ?: profiles.firstOrNull()
    if (selected == null) {
        EmptyGachaPage(listState, contentPadding, "暂无抽卡记录")
        return
    }
    val game = selected.game
    val archive = selected.archive
    val poolDefs = remember(game, archive) { GachaPools.knownPoolDefs(game, archive) }
    val poolKey = uiState.bigChartPoolKey?.takeIf { key -> poolDefs.any { it.key == key } } ?: poolDefs.first().key
    val poolIndex = poolDefs.indexOfFirst { it.key == poolKey }.coerceAtLeast(0)
    val stats = remember(selected.records, selected.currentPity, game, poolKey, archive) {
        val records = selected.records.filter {
            GachaPools.canonicalPoolKey(game, it.gachaType, archive) == poolKey
        }
        GachaStatsCalculator.computePool(game, poolKey, records, selected.currentPity[poolKey], archive)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = GachaSubpagePadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "filter") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                GlassDropdownPreference(
                    title = GachaPools.filterLabel(game, archive),
                    items = poolDefs.map { it.label },
                    selectedIndex = poolIndex,
                    onSelectedIndexChange = { index ->
                        uiState.bigChartPoolKey = poolDefs.getOrNull(index)?.key ?: poolKey
                    },
                    backdrop = backdrop,
                )
            }
        }
        item(key = "chart") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    GachaChartVertical(stats, game)
                }
            }
        }
    }
}

@Composable
fun GachaManagementScreen(
    repository: WishRepository,
    uiState: GachaUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
) {
    val profiles by repository.gachaProfiles.collectAsState()
    LaunchedEffect(profiles) {
        uiState.ensureDefault(profiles)
    }
    val selected = profiles.firstOrNull { it.uidWithGame == uiState.selectedProfileKey } ?: profiles.firstOrNull()
    val confirmDialogState = remember { RetainedDialogState<GachaProfile>() }
    TrackPageOverlay(confirmDialogState.visible)
    GlassDialog(
        show = confirmDialogState.visible,
        onDismissRequest = confirmDialogState::dismiss,
        onDismissFinished = confirmDialogState::onDismissFinished,
        backdrop = pageBackdrop,
        title = "请再次确认是否真的要清除该抽卡人的全部抽卡记录。",
        summary = confirmDialogState.content?.let { target ->
            "${target.displayGameName} · ${target.uidPrefix}-${target.uid}（${target.records.size} 条）"
        }.orEmpty(),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassDialogButton(
                onClick = confirmDialogState::dismiss,
                modifier = Modifier.weight(1f),
            ) {
                Text("取消", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    confirmDialogState.content?.let { target ->
                        repository.deleteGachaProfile(target.uidWithGame)
                        uiState.selectedProfileKey = null
                        uiState.selectedPoolKey = null
                    }
                    confirmDialogState.dismiss()
                },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Destructive,
            ) {
                Text("清除", style = MiuixTheme.textStyles.button)
            }
        }
    }
    if (selected == null) {
        EmptyGachaPage(listState, contentPadding, "暂无抽卡记录")
        return
    }
    val selectedIndex = profiles.indexOfFirst { it.uidWithGame == selected.uidWithGame }.coerceAtLeast(0)
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = GachaSubpagePadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "selector") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GlassDropdownPreference(
                        title = "要删除的抽卡人（游戏与 UID）",
                        items = profiles.map { "${it.displayGameName} · ${it.uidPrefix}-${it.uid}" },
                        selectedIndex = selectedIndex,
                        onSelectedIndexChange = { index ->
                            uiState.selectedProfileKey = profiles.getOrNull(index)?.uidWithGame
                        },
                        backdrop = backdrop,
                    )
                    Text(
                        text = "本地存储 [${selected.displayGameName}] UID ${selected.uid}：${selected.records.size} 条抽卡记录",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
        item(key = "delete") {
            Button(
                onClick = { confirmDialogState.show(selected) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("清除该抽卡人的全部抽卡记录")
            }
        }
    }
}

@Composable
fun GachaExportScreen(
    repository: WishRepository,
    appVersion: String,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
) {
    val profiles by repository.gachaProfiles.collectAsState()
    val accountProfiles by repository.profiles.collectAsState()
    val nameByGpid = remember(accountProfiles) { gachaAccountNames(accountProfiles) }
    val picker = rememberJsonFilePicker()
    var exportFormat by remember { mutableStateOf(0) }
    var exportSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    val dialogState = remember { RetainedDialogState<String>() }
    LaunchedEffect(profiles) {
        if (exportSelection.isEmpty()) exportSelection = profiles.map { it.uidWithGame }.toSet()
    }
    TrackPageOverlay(dialogState.visible)
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = GachaSubpagePadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "export-format") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                GlassDropdownPreference(
                    title = "导出格式",
                    items = listOf("UIGF v4.2", "UIGF v4.1"),
                    selectedIndex = exportFormat.coerceIn(0, 1),
                    onSelectedIndexChange = { index ->
                        exportFormat = index.coerceIn(0, 1)
                    },
                    backdrop = backdrop,
                )
            }
        }
        item(key = "export-warning") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Footnote(
                    text = "请勿将您的抽卡记录分享给可能会公开其统计结果的公共抽卡记录收集者。",
                    listHorizontalPadding = 16.dp,
                )
                if (exportFormat == 1) {
                    Footnote(
                        text = "UIGF v4.1 不支持导出千星奇域记录，请使用 UIGF v4.2。",
                        listHorizontalPadding = 16.dp,
                    )
                }
            }
        }
        if (profiles.isEmpty()) {
            item(key = "export-empty") {
                WishEmptyState(
                    icon = MiuixIcons.Symbol.VolumeConversion.toImageVector(),
                    text = "暂无抽卡记录",
                    modifier = Modifier.fillParentMaxSize(),
                )
            }
        } else {
            item(key = "export-title") {
                SmallTitle(
                    text = "选择抽卡人",
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                )
            }
            item(key = "export-profiles") {
                GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        profiles.forEach { profile ->
                            WishCheckboxPreference(
                                title = profileLabel(profile, nameByGpid[profile.uidWithGame]),
                                summary = "${profile.displayGameName} · ${profile.records.size} 条",
                                checked = profile.uidWithGame in exportSelection,
                                onCheckedChange = { checked ->
                                    exportSelection = if (checked) {
                                        exportSelection + profile.uidWithGame
                                    } else {
                                        exportSelection - profile.uidWithGame
                                    }
                                },
                            )
                        }
                    }
                }
            }
            item(key = "export-action") {
                Button(
                    onClick = {
                        val chosen = profiles.filter { it.uidWithGame in exportSelection }
                        if (chosen.isEmpty()) {
                            dialogState.show("请至少选择一个要导出的抽卡人")
                        } else if (exportFormat == 1 && chosen.any { it.archive == GachaArchive.GENSHIN_UGC }) {
                            dialogState.show("UIGF v4.1 不支持导出千星奇域记录，请改用 UIGF v4.2")
                        } else {
                            val version = if (exportFormat == 0) "v4.2" else "v4.1"
                            val content = repository.exportGachaUigf(chosen, appVersion, version)
                            val stamp = GachaTime.format(nowMillis(), 8).filter { it.isDigit() }.take(12)
                            val fileName = if (chosen.size == 1) {
                                val single = chosen.single()
                                val prefix = if (single.archive == GachaArchive.GENSHIN_UGC) {
                                    "hk4e_ugc"
                                } else {
                                    when (single.game) {
                                        Game.GENSHIN -> "hk4e"
                                        Game.STAR_RAIL -> "hkrpg"
                                        Game.ZENLESS -> "nap"
                                    }
                                }
                                "UIGFv4_${prefix}_${single.uid}_$stamp.json"
                            } else {
                                "UIGFv4_$stamp.json"
                            }
                            picker.saveJson(fileName, content) { ok ->
                                dialogState.show(
                                    if (ok) "已成功导出可交换型抽卡记录文件。" else "没能成功导出可交换型抽卡记录文件。",
                                )
                            }
                        }
                    },
                    enabled = exportSelection.isNotEmpty(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("导出抽卡记录")
                }
            }
        }
    }
    GlassDialog(
        show = dialogState.visible,
        onDismissRequest = dialogState::dismiss,
        onDismissFinished = dialogState::onDismissFinished,
        backdrop = pageBackdrop,
        title = "提示",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(dialogState.content.orEmpty(), style = MiuixTheme.textStyles.body1)
            GlassDialogButton(
                onClick = dialogState::dismiss,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("知道了", style = MiuixTheme.textStyles.button)
            }
        }
    }
}


@Composable
fun GachaImportScreen(
    repository: WishRepository,
    uiState: GachaUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
) {
    val accountProfiles by repository.profiles.collectAsState()
    val nameByGpid = remember(accountProfiles) { gachaAccountNames(accountProfiles) }
    val initialPreview = remember { uiState.pendingImportPreview }
    var importPreview by remember { mutableStateOf(initialPreview) }
    var importSelection by remember {
        mutableStateOf(initialPreview?.profiles?.map { it.uidWithGame }?.toSet().orEmpty())
    }
    var importOverride by remember { mutableStateOf(false) }
    val dialogState = remember { RetainedDialogState<String>() }
    TrackPageOverlay(dialogState.visible)
    LaunchedEffect(Unit) {
        uiState.pendingImportPreview = null
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = GachaSubpagePadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val preview = importPreview
        if (preview == null) {
            item(key = "import-empty") {
                WishEmptyState(
                    icon = MiuixIcons.Symbol.Document.toImageVector(),
                    text = "未读取到抽卡记录文件",
                    modifier = Modifier.fillParentMaxSize(),
                )
            }
        } else {
            item(key = "import-note") {
                Footnote(
                    text = "导入时会将记录时间换算到国服时区（UTC+8）。",
                    listHorizontalPadding = 16.dp,
                )
            }
            item(key = "import-info") {
                GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InfoRow("文件格式", preview.format)
                        preview.sourceApp?.let { InfoRow("文件来源", it) }
                        preview.exportedAt?.let { InfoRow("导出时间", it) }
                    }
                }
            }
            item(key = "import-profiles-title") {
                SmallTitle(
                    text = "选择抽卡人",
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                )
            }
            item(key = "import-profiles") {
                GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        preview.profiles.forEach { profile ->
                            WishCheckboxPreference(
                                title = profileLabel(profile, nameByGpid[profile.uidWithGame]),
                                summary = "${profile.displayGameName} · ${profile.records.size} 条",
                                checked = profile.uidWithGame in importSelection,
                                onCheckedChange = { checked ->
                                    importSelection = if (checked) {
                                        importSelection + profile.uidWithGame
                                    } else {
                                        importSelection - profile.uidWithGame
                                    }
                                },
                            )
                        }
                    }
                }
            }
            item(key = "import-override") {
                GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    GlassDropdownPreference(
                        title = "遇到重复记录时",
                        items = listOf("保留本地记录", "用新数据覆盖"),
                        selectedIndex = if (importOverride) 1 else 0,
                        onSelectedIndexChange = { index -> importOverride = index == 1 },
                        backdrop = backdrop,
                    )
                }
            }
            item(key = "import-action") {
                Button(
                    onClick = {
                        val chosen = preview.profiles.filter { it.uidWithGame in importSelection }
                        if (chosen.isEmpty()) {
                            dialogState.show("请至少选择一个要导入的抽卡人")
                        } else {
                            val summary = repository.importGachaProfiles(
                                profiles = chosen,
                                format = preview.format,
                                overrideDuplicates = importOverride,
                                sourceApp = preview.sourceApp,
                                exportedAt = preview.exportedAt,
                            )
                            val detail = summary.profileCounts.entries.joinToString("\n") { (key, count) ->
                                "$key：新增 $count 条"
                            }
                            dialogState.show(
                                "已成功从指定的文件导入了指定的抽卡人的抽卡记录。\n" +
                                    "新增 ${summary.records} 条" + if (detail.isNotBlank()) "\n$detail" else "",
                            )
                            importPreview = null
                            importSelection = emptySet()
                        }
                    },
                    enabled = importSelection.isNotEmpty(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("开始导入")
                }
            }
        }
    }
    GlassDialog(
        show = dialogState.visible,
        onDismissRequest = dialogState::dismiss,
        onDismissFinished = dialogState::onDismissFinished,
        backdrop = pageBackdrop,
        title = "提示",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(dialogState.content.orEmpty(), style = MiuixTheme.textStyles.body1)
            GlassDialogButton(
                onClick = dialogState::dismiss,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("知道了", style = MiuixTheme.textStyles.button)
            }
        }
    }
}

@Composable
private fun EmptyGachaPage(
    listState: LazyListState,
    contentPadding: PaddingValues,
    message: String,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = GachaSubpagePadding(contentPadding),
    ) {
        item(key = "empty") {
            WishEmptyState(
                icon = MiuixIcons.Symbol.VolumeConversion.toImageVector(),
                text = message,
                modifier = Modifier.fillParentMaxSize(),
            )
        }
    }
}

@Composable
internal fun GachaEntryRow(
    entry: GachaEntryView,
    game: Game,
    showDate: Boolean,
    modifier: Modifier = Modifier,
    archive: GachaArchive = GachaArchive.MAIN,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GachaItemBadge(
            game = game,
            itemId = entry.record.itemId,
            rank = entry.record.rankType,
            size = 36.dp,
            archive = archive,
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = entry.nameFor(game, archive),
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showDate) {
                Text(
                    text = entry.record.itemId,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (entry.record.rankType != 3) {
                Text(
                    text = entry.drawCount.toString(),
                    style = if (showDate) MiuixTheme.textStyles.footnote2 else MiuixTheme.textStyles.body1,
                )
            }
            if (showDate) {
                Text(
                    text = entry.record.time,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.width(76.dp),
        )
        Text(text = value, style = MiuixTheme.textStyles.footnote1, modifier = Modifier.weight(1f))
    }
}
