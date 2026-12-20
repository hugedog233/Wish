package com.mt.wish.ui.today

import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.DailyNote
import com.mt.wish.data.model.EventsUiState
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.GiMaterial
import com.mt.wish.data.model.GiMaterials
import com.mt.wish.data.model.InGameEvent
import com.mt.wish.data.model.Expedition
import com.mt.wish.data.model.NoteFetchOutcome
import com.mt.wish.data.model.NoteRow
import com.mt.wish.data.model.Profile
import com.mt.wish.platform.nowMillis
import com.mt.wish.ui.components.RemoteImageState
import com.mt.wish.ui.components.WishEmptyState
import com.mt.wish.ui.components.formatClock
import com.mt.wish.ui.components.formatRemaining
import com.mt.wish.ui.components.rememberRemoteImageState
import com.mt.wish.ui.materials.materialIcon
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AfterSalesPolicy
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun TodayScreen(
    repository: WishRepository,
    listState: LazyListState,
    contentPadding: PaddingValues,
    selectedPage: Game?,
    allScopeGames: List<Game>,
    onAddProfile: () -> Unit,
    onOpenMaterials: () -> Unit,
    onOpenEvents: () -> Unit,
) {
    val profiles by repository.profiles.collectAsState()
    val outcomes by repository.outcomes.collectAsState()
    val refreshingIds by repository.refreshingIds.collectAsState()
    val settings by repository.settings.collectAsState()
    val loaded by repository.loaded.collectAsState()
    val eventsState by repository.events.collectAsState()

    var now by remember { mutableStateOf(nowMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            now = nowMillis()
        }
    }

    val allowedGames = remember(selectedPage, allScopeGames) {
        if (selectedPage != null) listOf(selectedPage) else allScopeGames
    }
    val visibleProfiles = remember(profiles, allowedGames) {
        profiles.filter { it.game in allowedGames }.sortedBy { it.priority }
    }

    if (!loaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "events") {
            EventsCard(
                state = eventsState,
                allowedGames = allowedGames,
                now = now,
                onOpenEvents = onOpenEvents,
            )
        }

        if (settings.todayShowMaterials && Game.GENSHIN in allowedGames) {
            item(key = "materials-section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SmallTitle(text = "今日材料", modifier = Modifier.weight(1f), insideMargin = PaddingValues(0.dp))
                        Text(
                            text = "查看全部",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable(
                                    interactionSource = null,
                                    indication = null,
                                    onClick = onOpenMaterials,
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    TodayMaterialsCard()
                }
            }
        }

        if (visibleProfiles.isEmpty()) {
            val emptyTitle = selectedPage?.let { "还没有添加${it.shortName}账号" } ?: "还没有添加账号"
            val emptyDescription = when (selectedPage) {
                null -> "添加原神、星穹铁道或绝区零账号后，这里会显示树脂、开拓力、每日委托等实时动态。"
                Game.GENSHIN -> "添加原神账号后，这里会显示树脂、每日委托等实时动态。"
                Game.STAR_RAIL -> "添加崩坏：星穹铁道账号后，这里会显示开拓力、每日实训等实时动态。"
                Game.ZENLESS -> "添加绝区零账号后，这里会显示电量、活跃度等实时动态。"
            }
            item(key = "empty") {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(emptyTitle, style = MiuixTheme.textStyles.body1)
                        Text(
                            text = emptyDescription,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Button(
                            onClick = onAddProfile,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("添加账号")
                        }
                    }
                }
            }
        } else {
            val firstProfile = visibleProfiles.first()
            item(key = "notes-section-${firstProfile.id}") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallTitle(
                        text = "实时动态",
                        insideMargin = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    )
                    NoteCard(
                        profile = firstProfile,
                        outcome = outcomes[firstProfile.id],
                        refreshing = firstProfile.id in refreshingIds,
                        defaultExpanded = settings.todayExpanded,
                        showUid = settings.todayShowUid,
                        now = now,
                        onRefresh = { repository.refreshProfile(firstProfile) },
                    )
                }
            }
            items(items = visibleProfiles.drop(1), key = { it.id }) { profile ->
                NoteCard(
                    profile = profile,
                    outcome = outcomes[profile.id],
                    refreshing = profile.id in refreshingIds,
                    defaultExpanded = settings.todayExpanded,
                    showUid = settings.todayShowUid,
                    now = now,
                    onRefresh = { repository.refreshProfile(profile) },
                )
            }
        }
    }
}

@Composable
private fun EventsCard(
    state: EventsUiState,
    allowedGames: List<Game>,
    now: Long,
    onOpenEvents: () -> Unit,
) {
    val events = remember(state.events, allowedGames, now) {
        state.events.filter {
            it.game in allowedGames &&
                (it.endAtMillis == null || it.endAtMillis >= now)
        }
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onOpenEvents,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("当前活动", style = MiuixTheme.textStyles.body1, modifier = Modifier.weight(1f))
                Icon(
                    imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
            when {
                (state.loading || !state.loaded) && events.isEmpty() -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), size = 16.dp, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("正在获取活动资讯…", style = MiuixTheme.textStyles.footnote1)
                    }
                }

                events.isEmpty() -> {
                    WishEmptyState(
                        icon = MiuixIcons.Symbol.AfterSalesPolicy.toImageVector(),
                        text = "活动资讯获取失败",
                        compact = true,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                }

                else -> {
                    events.take(3).forEach { event ->
                        EventRow(event = event, now = now)
                    }
                }
            }
        }
    }
}

@Composable
private fun EventRow(event: InGameEvent, now: Long) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = event.title,
            style = MiuixTheme.textStyles.footnote1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        val remaining = eventRemaining(event.endAtMillis, now)
        if (remaining.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = remaining,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

private fun eventRemaining(endAtMillis: Long?, now: Long): String {
    if (endAtMillis == null) return ""
    val remaining = endAtMillis - now
    if (remaining <= 0) return ""
    val days = remaining / 86_400_000L
    if (days > 0) return "剩 $days 天"
    val hours = remaining / 3_600_000L
    if (hours > 0) return "剩 $hours 小时"
    return ""
}

@Composable
private fun TodayMaterialsCard() {
    val today = remember { GiMaterials.todayGroup() }
    val label = today?.let { GiMaterials.groupLabels[it] } ?: "周日全部开放"
    val talents = remember(today) { GiMaterials.filtered(today, weapon = false) }
    val weapons = remember(today) { GiMaterials.filtered(today, weapon = true) }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(vertical = 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "天赋培养素材 · $label",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            MaterialIconRow(talents)
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MiuixTheme.colorScheme.dividerLine,
            )
            Text(
                text = "武器突破素材 · $label",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            MaterialIconRow(weapons)
        }
    }
}

@Composable
private fun MaterialIconRow(materials: List<GiMaterial>) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items = materials, key = { it.tag }) { material ->
            Column(
                modifier = Modifier.width(64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                materialIcon(material.tag)?.let { icon ->
                    Image(
                        painter = painterResource(icon),
                        contentDescription = null,
                        modifier = Modifier.size(46.dp),
                    )
                }
                Text(
                    text = material.name,
                    style = MiuixTheme.textStyles.footnote2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun NoteCard(
    profile: Profile,
    outcome: NoteFetchOutcome?,
    refreshing: Boolean,
    defaultExpanded: Boolean,
    showUid: Boolean,
    now: Long,
    onRefresh: () -> Unit,
) {
    var expanded by remember(profile.id, defaultExpanded) { mutableStateOf(defaultExpanded) }
    val note = outcome?.note
    val error = outcome?.error

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Section header stays outside the note card.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = profile.name,
                style = MiuixTheme.textStyles.body1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (showUid) {
                Text(
                    text = profile.uidWithGame,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            IconButton(onClick = onRefresh, enabled = !refreshing, modifier = Modifier.size(30.dp)) {
                if (refreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), size = 16.dp, strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                        contentDescription = "刷新",
                        modifier = Modifier.size(18.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            onClick = { if (note != null) expanded = !expanded },
        ) {
            Column {
                if (error != null) {
                    Text(
                        text = error,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (note != null) Spacer(Modifier.height(12.dp))
                }
                if (note != null) {
                    StaminaBlock(game = profile.game, note = note, now = now)
                    val detailRows = note.rows.filter { row ->
                        when (profile.game) {
                            Game.GENSHIN -> !(row.label == "探索派遣" && note.expeditions.isNotEmpty())
                            Game.STAR_RAIL -> row.label != "后备开拓力" &&
                                !(row.label == "模拟宇宙积分" && note.rows.any { it.label == "货币战争" })
                            Game.ZENLESS -> true
                        }
                    }
                    val showExpeditions = profile.game == Game.GENSHIN && note.expeditions.isNotEmpty()
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                            expandFrom = Alignment.Top,
                        ) + fadeIn(tween(140)),
                        exit = shrinkVertically(
                            animationSpec = tween(160, easing = FastOutSlowInEasing),
                            shrinkTowards = Alignment.Top,
                        ) + fadeOut(tween(100)),
                    ) {
                        if (detailRows.isNotEmpty() || showExpeditions) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                                detailRows.forEach { row ->
                                    NoteInfoRow(game = profile.game, row = row, now = now)
                                }
                                if (showExpeditions) {
                                    ExpeditionSection(
                                        expeditions = note.expeditions,
                                        summaryRow = note.rows.firstOrNull { it.label == "探索派遣" },
                                        now = now,
                                    )
                                }
                            }
                        }
                    }
                } else if (error == null) {
                    if (refreshing) {
                        Text(
                            text = "正在获取动态…",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        WishEmptyState(
                            icon = MiuixIcons.Symbol.Refresh.toImageVector(),
                            text = "尚未获取动态，点击右上角刷新",
                            compact = true,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StaminaBlock(game: Game, note: com.mt.wish.data.model.DailyNote, now: Long) {
    val title = when (game) {
        Game.GENSHIN -> "原粹树脂"
        Game.STAR_RAIL -> "开拓力"
        Game.ZENLESS -> "绝区电量"
    }
    val primaryIcon = remember(game) { NoteIcons.stamina(game) }
    val reserveRow = if (game == Game.STAR_RAIL) {
        note.rows.firstOrNull { it.label == "后备开拓力" }
    } else {
        null
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.subtitle,
                modifier = Modifier.weight(1f),
            )
            if (reserveRow != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    remember(game) { NoteIcons.secondaryStamina(game) }?.let { icon ->
                        Image(
                            painter = painterResource(icon),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = reserveRow.text.substringBefore(" · "),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (primaryIcon != null) {
                Image(
                    painter = painterResource(primaryIcon),
                    contentDescription = title,
                    modifier = Modifier.size(40.dp),
                )
            }
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = note.staminaCurrent.toString(),
                    style = MiuixTheme.textStyles.title2,
                    color = MiuixTheme.colorScheme.onBackground,
                )
                Text(
                    text = " / ${note.staminaMax}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
                Spacer(Modifier.weight(1f))
                val fullAt = note.staminaFullAt
                if (fullAt != null && fullAt > now) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = formatRemaining(fullAt - now),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Text(
                            text = formatClock(fullAt),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteInfoRow(game: Game, row: NoteRow, now: Long) {
    val icon = remember(game, row.label) { NoteIcons.rowIcon(game, row.label) }
    val done = row.done == true
    val label = displayNoteLabel(game, row.label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            modifier = Modifier.weight(1f),
        )
        val extraRewardPending = game == Game.GENSHIN &&
            row.label == "每日委托" &&
            done &&
            row.text.contains("未领取")
        when {
            extraRewardPending -> Text(
                text = "额外奖励待领取",
                style = MiuixTheme.textStyles.footnote1,
                color = Color(0xFFFF9500),
            )

            done -> Icon(
                imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                contentDescription = "已完成",
                modifier = Modifier.size(20.dp),
                tint = Color(0xFF34C759),
            )

            row.etaAt != null && row.etaAt > now -> Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                if (row.text.contains("/")) {
                    Text(
                        text = row.text,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Text(
                    text = formatRemaining(row.etaAt - now),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = formatClock(row.etaAt),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            else -> Text(
                text = displayNoteRowText(game, row),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

private fun displayNoteLabel(game: Game, label: String): String = when (game) {
    Game.GENSHIN -> when (label) {
        "周本树脂折扣" -> "征讨之花"
        else -> label
    }

    Game.STAR_RAIL -> when (label) {
        "模拟宇宙积分" -> "模拟宇宙"
        "货币战争" -> "旷宇纷争"
        else -> label
    }

    Game.ZENLESS -> when (label) {
        "活跃度" -> "今日活跃度"
        "录像店" -> "录像店经营"
        else -> label
    }
}

private fun displayNoteRowText(game: Game, row: NoteRow): String = when {
    game == Game.ZENLESS && row.label == "刮刮卡" -> if (row.done == true) "已刮取" else "可以刮"
    else -> row.text.substringBefore(" · ")
}

@Composable
private fun ExpeditionSection(
    expeditions: List<Expedition>,
    summaryRow: NoteRow?,
    now: Long,
) {
    val finishedCount = expeditions.count { it.isDone(now) }
    val allDone = summaryRow?.done == true || finishedCount == expeditions.size
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            remember { NoteIcons.rowIcon(Game.GENSHIN, "探索派遣") }?.let { icon ->
                Image(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = "探索派遣",
                style = MiuixTheme.textStyles.body2,
                modifier = Modifier.weight(1f),
            )
            if (allDone) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                    contentDescription = "已完成",
                    modifier = Modifier.size(20.dp),
                    tint = Color(0xFF34C759),
                )
            } else {
                Text(
                    text = "$finishedCount / ${expeditions.size}",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        ExpeditionGrid(expeditions = expeditions, now = now)
    }
}

@Composable
private fun ExpeditionGrid(expeditions: List<Expedition>, now: Long) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (expeditions.size > 1) Arrangement.SpaceBetween else Arrangement.Center,
        verticalAlignment = Alignment.Top,
    ) {
        expeditions.forEach { expedition ->
            ExpeditionCell(expedition = expedition, now = now)
        }
    }
}

private fun Expedition.isDone(now: Long): Boolean =
    finished || (finishAt?.let { it <= now } == true)

@Composable
private fun ExpeditionCell(expedition: Expedition, now: Long) {
    val state = rememberRemoteImageState(expedition.iconUrl)
    val finished = expedition.isDone(now)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (finished) Color(0xFF8E8E93).copy(alpha = 0.35f)
                    else MiuixTheme.colorScheme.surfaceContainerHigh,
                ),
            contentAlignment = Alignment.Center,
        ) {
            when (state) {
                is RemoteImageState.Loaded -> Image(
                    bitmap = state.bitmap,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.25f
                            scaleY = 1.25f
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        },
                    contentScale = ContentScale.Crop,
                )

                else -> Icon(
                    imageVector = MiuixIcons.Symbol.Profile.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Text(
            text = when {
                finished -> "已完成"
                expedition.finishAt == null -> "进行中"
                else -> formatRemaining(expedition.finishAt - now)
            },
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}
