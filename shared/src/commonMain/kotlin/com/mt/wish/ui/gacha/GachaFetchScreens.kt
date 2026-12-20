package com.mt.wish.ui.gacha

import com.mt.wish.ui.components.Footnote
import com.mt.wish.ui.components.FormFieldArea
import com.mt.wish.ui.components.FormFieldCard
import com.mt.wish.ui.components.RetainedDialogState
import com.mt.wish.ui.components.TrackPageOverlay
import com.mt.wish.ui.components.WishCheckboxPreference
import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import com.mt.wish.data.GachaImportSummary
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.GachaArchive
import com.mt.wish.data.model.GachaCodec
import com.mt.wish.data.model.GachaPools
import com.mt.wish.data.model.Game
import com.mt.wish.data.net.GachaApi
import com.mt.wish.data.net.GachaFetchOptions
import com.mt.wish.data.net.GachaFetchRange
import com.mt.wish.ui.rememberJsonFilePicker
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class FetchGameOption(val game: Game, val archive: GachaArchive, val label: String)

@Composable
fun GachaFetchScreen(
    repository: WishRepository,
    uiState: GachaUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
    onOpenReady: () -> Unit,
    onOpenCloud: (Game) -> Unit,
    onOpenImport: () -> Unit,
) {
    val gachaProfiles by repository.gachaProfiles.collectAsState()
    val accountProfiles by repository.profiles.collectAsState()
    val gachaBusy by repository.gachaBusy.collectAsState()
    val picker = rememberJsonFilePicker()
    val clipboard = LocalClipboardManager.current
    val selected = gachaProfiles.firstOrNull { it.uidWithGame == uiState.selectedProfileKey }
        ?: gachaProfiles.firstOrNull()
    val fetchOptions = remember {
        listOf(
            FetchGameOption(Game.GENSHIN, GachaArchive.MAIN, "原神"),
            FetchGameOption(Game.GENSHIN, GachaArchive.GENSHIN_UGC, "千星奇域"),
            FetchGameOption(Game.STAR_RAIL, GachaArchive.MAIN, "星穹铁道"),
            FetchGameOption(Game.ZENLESS, GachaArchive.MAIN, "绝区零"),
        )
    }
    var fetchGame by remember { mutableStateOf(selected?.game ?: Game.GENSHIN) }
    var fetchArchive by remember { mutableStateOf(selected?.archive ?: GachaArchive.MAIN) }
    val urlState = rememberTextFieldState(initialText = "")
    val url = urlState.text.toString()
    val dialogState = remember { RetainedDialogState<String>() }
    var generatingUrl by remember { mutableStateOf(false) }
    TrackPageOverlay(dialogState.visible)

    fun openReady(game: Game, archive: GachaArchive, urlText: String, profileId: String?) {
        uiState.pendingFetchGame = game
        uiState.pendingFetchArchive = archive
        uiState.pendingFetchUrl = urlText
        uiState.pendingFetchProfileKey = profileId
        onOpenReady()
    }

    fun prepareReady(candidate: String) {
        val trimmed = candidate.trim()
        if (trimmed.isEmpty()) {
            dialogState.show("请先输入祈愿历史记录链接")
            return
        }
        if (!trimmed.contains("authkey=")) {
            dialogState.show("抽卡链接缺少 authkey 参数")
            return
        }
        val target = GachaApi.detectTarget(trimmed)
        if (target != null) {
            fetchGame = target.first
            fetchArchive = target.second
        }
        openReady(fetchGame, fetchArchive, trimmed, null)
    }

    fun pickImportFile() {
        picker.openJson { text ->
            if (text == null) return@openJson
            runCatching { GachaCodec.importText(text) }
                .onSuccess { result ->
                    uiState.pendingImportPreview = result
                    onOpenImport()
                }
                .onFailure { error ->
                    dialogState.show("读取失败：${error.message ?: "文件格式不正确"}")
                }
        }
    }

    val pendingCloudLink = uiState.cloudCapturedUrl
    LaunchedEffect(pendingCloudLink) {
        if (pendingCloudLink != null) {
            uiState.cloudCapturedUrl = null
            prepareReady(pendingCloudLink)
        }
    }

    val quickProfiles = accountProfiles.filter {
        if (fetchArchive == GachaArchive.GENSHIN_UGC) {
            it.game == Game.GENSHIN
        } else {
            it.game == fetchGame
        }
    }
    val showCloudLink = (fetchGame == Game.GENSHIN || fetchGame == Game.STAR_RAIL) &&
        isCloudGachaSupported()
    val hasQuickActions = quickProfiles.isNotEmpty() || showCloudLink
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = GachaSubpagePadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "game-selector") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                val selectedOptionIndex = fetchOptions
                    .indexOfFirst { it.game == fetchGame && it.archive == fetchArchive }
                    .coerceAtLeast(0)
                GlassDropdownPreference(
                    title = "游戏",
                    items = fetchOptions.map { it.label },
                    selectedIndex = selectedOptionIndex,
                    onSelectedIndexChange = { index ->
                        val option = fetchOptions.getOrNull(index) ?: return@GlassDropdownPreference
                        fetchGame = option.game
                        fetchArchive = option.archive
                    },
                    backdrop = backdrop,
                )
            }
        }
        if (hasQuickActions) {
            item(key = "quick-fetch-title") {
                SmallTitle(
                    text = "快速获取",
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                )
            }
            if (fetchGame == Game.STAR_RAIL && fetchArchive == GachaArchive.MAIN && quickProfiles.isNotEmpty()) {
                item(key = "quick-fetch-notice") {
                    Footnote(
                        text = "星穹铁道账号直取仅包含五星跃迁记录与垫数，不包含三星、四星记录；建议使用云游戏或链接获取完整记录。",
                        listHorizontalPadding = 16.dp,
                    )
                }
            }
            item(key = "quick-fetch") {
                GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        quickProfiles.forEach { profile ->
                            ArrowPreference(
                                title = profile.name.ifBlank { profile.uid },
                                summary = "${profile.uid} · ${profile.serverLabel}",
                                enabled = !generatingUrl && !gachaBusy,
                                onClick = {
                                    if (profile.game == Game.STAR_RAIL && fetchArchive == GachaArchive.MAIN) {
                                        openReady(
                                            game = profile.game,
                                            archive = GachaArchive.MAIN,
                                            urlText = "",
                                            profileId = profile.id,
                                        )
                                    } else {
                                        generatingUrl = true
                                        repository.generateGachaUrl(profile, archive = fetchArchive) { result ->
                                            generatingUrl = false
                                            result.onSuccess { generated ->
                                                openReady(
                                                    game = profile.game,
                                                    archive = fetchArchive,
                                                    urlText = generated,
                                                    profileId = null,
                                                )
                                            }.onFailure { error ->
                                                dialogState.show(error.message ?: "生成抽卡链接失败")
                                            }
                                        }
                                    }
                                },
                            )
                        }
                        if (showCloudLink) {
                            ArrowPreference(
                                title = "通过云游戏获取链接",
                                summary = if (fetchGame == Game.GENSHIN) {
                                    "打开云·原神的祈愿或千星奇域历史记录，自动探测链接"
                                } else {
                                    "打开云·星穹铁道的跃迁历史记录，自动探测链接"
                                },
                                enabled = !generatingUrl && !gachaBusy,
                                onClick = { onOpenCloud(fetchGame) },
                            )
                        }
                    }
                }
            }
        }
        item(key = "file-fetch-title") {
            SmallTitle(
                text = "从文件获取",
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            )
        }
        item(key = "file-fetch") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                ArrowPreference(
                    title = "选择抽卡记录文件",
                    summary = "支持 UIGF v4.2、v4.1、SRGF v1.0、GIGF",
                    onClick = ::pickImportFile,
                )
            }
        }
        item(key = "url-fetch-title") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallTitle(
                    text = "使用链接获取",
                    modifier = Modifier.weight(1f),
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                )
                Text(
                    text = "粘贴",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = {
                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                if (pasted.isNotEmpty()) {
                                    urlState.setTextAndPlaceCursorAtEnd(pasted)
                                }
                            },
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        item(key = "url-input") {
            FormFieldCard {
                FormFieldArea(
                    state = urlState,
                    placeholder = "抽卡记录 URL",
                    minLines = 2,
                    maxLines = 4,
                )
            }
        }
        item(key = "url-note") {
            Footnote(
                text = "链接具有时效性，过期后需要重新获取。",
                listHorizontalPadding = 16.dp,
            )
        }
        item(key = "url-next") {
            Button(
                onClick = { prepareReady(urlState.text.toString()) },
                enabled = url.isNotBlank() && !gachaBusy,
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("下一步")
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
            Text(
                text = dialogState.content.orEmpty(),
                style = MiuixTheme.textStyles.body1,
            )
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
fun GachaFetchReadyScreen(
    repository: WishRepository,
    uiState: GachaUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backdrop: Backdrop,
    onBackToUrl: () -> Unit,
    onOpenProgress: () -> Unit,
) {
    val accountProfiles by repository.profiles.collectAsState()
    val gachaBusy by repository.gachaBusy.collectAsState()
    val quickProfile = uiState.pendingFetchProfileKey?.let { id ->
        accountProfiles.firstOrNull { it.id == id }
    }
    val fetchGame = quickProfile?.game ?: uiState.pendingFetchGame ?: Game.GENSHIN
    val fetchArchive = uiState.pendingFetchArchive
    val pendingUrl = uiState.pendingFetchUrl
    var chosenPools by remember(fetchGame, fetchArchive) {
        mutableStateOf(GachaApi.validPoolCodes(fetchGame, fetchArchive).toSet())
    }
    var range by remember { mutableStateOf(GachaFetchRange.ALL) }
    var override by remember { mutableStateOf(true) }

    fun startFetch() {
        val session = GachaFetchSession(
            game = fetchGame,
            quickProfileKey = quickProfile?.id,
            url = pendingUrl,
            archive = fetchArchive,
        )
        session.progress = "准备获取…"
        uiState.fetchSession = session
        val options = GachaFetchOptions(
            chosenPools = chosenPools,
            range = range,
            overrideDuplicates = override,
        )
        val onProgress: (String) -> Unit = { session.progress = it }
        val onDone: (Result<GachaImportSummary>) -> Unit = { result ->
            result.onSuccess {
                session.summary = it
                session.completed = true
            }.onFailure { error ->
                session.errorMessage = error.message ?: "获取失败"
                session.failed = true
            }
        }
        if (quickProfile != null && fetchArchive == GachaArchive.MAIN) {
            repository.fetchGachaFromUid(
                profile = quickProfile,
                options = options,
                onProgress = onProgress,
                onDone = onDone,
            )
        } else {
            repository.fetchGachaFromUrl(
                url = pendingUrl.trim(),
                game = fetchGame,
                expectedUid = null,
                options = options,
                onProgress = onProgress,
                onDone = onDone,
                archive = fetchArchive,
            )
        }
        onOpenProgress()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = GachaSubpagePadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "ready") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Footnote(
                            text = "您有责任在获取抽卡记录之前主动备份本地数据。",
                            listHorizontalPadding = 16.dp,
                        )
                        GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                GlassDropdownPreference(
                                    title = "时间范围",
                                    items = GachaFetchRange.entries.map { it.label },
                                    selectedIndex = range.ordinal,
                                    onSelectedIndexChange = { index ->
                                        range = GachaFetchRange.entries.getOrNull(index) ?: GachaFetchRange.ALL
                                    },
                                    backdrop = backdrop,
                                    enabled = !gachaBusy,
                                )
                                GlassDropdownPreference(
                                    title = "遇到重复记录时",
                                    items = listOf("用新数据覆盖（推荐）", "保留本地记录"),
                                    selectedIndex = if (override) 0 else 1,
                                    onSelectedIndexChange = { index -> override = index == 0 },
                                    backdrop = backdrop,
                                    enabled = !gachaBusy,
                                )
                            }
                        }
                        Footnote(
                            text = GachaPools.filterLabel(fetchGame, fetchArchive),
                            listHorizontalPadding = 16.dp,
                        )
                        GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                GachaApi.validPoolCodes(fetchGame, fetchArchive).forEach { code ->
                                    WishCheckboxPreference(
                                        title = GachaApi.poolDisplayName(fetchGame, code, fetchArchive),
                                        checked = code in chosenPools,
                                        onCheckedChange = { checked ->
                                            chosenPools = if (checked) chosenPools + code else chosenPools - code
                                        },
                                        enabled = !gachaBusy,
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = ::startFetch,
                            enabled = chosenPools.isNotEmpty() && !gachaBusy,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("开始")
                        }
                        TextButton(
                            text = if (quickProfile != null && fetchArchive == GachaArchive.MAIN) {
                                "更换获取方式或粘贴记录 URL"
                            } else {
                                "粘贴另一个抽卡历史记录 URL"
                            },
                            onClick = onBackToUrl,
                            enabled = !gachaBusy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
    }
}

@Composable
fun GachaFetchProgressScreen(
    repository: WishRepository,
    uiState: GachaUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onResultReady: () -> Unit,
) {
    val session = uiState.fetchSession
    LaunchedEffect(session?.completed, session?.failed) {
        if (session?.completed == true || session?.failed == true) {
            onResultReady()
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = GachaSubpagePadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "fetching") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), size = 20.dp, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = session?.progress?.ifBlank { "正在获取抽卡记录……" } ?: "正在获取抽卡记录……",
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                    Text(
                        text = "为了保护服务器，每页请求之间会间隔约 0.65–1 秒；遇到频率限制时会自动等待并重试。",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    TextButton(
                        text = "停止",
                        onClick = { repository.cancelGachaFetch() },
                        enabled = session?.completed != true && session?.failed != true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
fun GachaFetchResultScreen(
    uiState: GachaUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRetry: () -> Unit,
    onBackToUrl: () -> Unit,
    onFinished: () -> Unit,
) {
    val session = uiState.fetchSession
    val summary = session?.summary
    val failed = session?.failed == true
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = GachaSubpagePadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = if (failed) "error" else "done") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (failed) 12.dp else 10.dp),
                ) {
                    if (failed) {
                        Text(
                            text = session?.errorMessage ?: "获取失败",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRetry,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("重试")
                            }
                            Button(
                                onClick = onBackToUrl,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("更换 URL")
                            }
                        }
                    } else {
                        Text("获取抽卡记录成功", style = MiuixTheme.textStyles.body1)
                        Text(
                            text = "新增 ${summary?.records ?: 0} 条记录",
                            style = MiuixTheme.textStyles.body2,
                        )
                        summary?.poolCounts?.entries?.sortedBy { it.key }?.forEach { (label, count) ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(label, style = MiuixTheme.textStyles.footnote1, modifier = Modifier.weight(1f))
                                Text(count.toString(), style = MiuixTheme.textStyles.footnote1)
                            }
                        }
                        Button(
                            onClick = onFinished,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("完成")
                        }
                    }
                }
            }
        }
    }
}
