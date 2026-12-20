package com.mt.wish.ui.events

import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.EventContentBlock
import com.mt.wish.data.model.EventContentBlockKind
import com.mt.wish.data.model.EventTableCell
import com.mt.wish.data.model.EventTextSpan
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.InGameEvent
import com.mt.wish.platform.nowMillis
import com.mt.wish.ui.WishRoute
import com.mt.wish.ui.components.RemoteImageState
import com.mt.wish.ui.components.WishEmptyState
import com.mt.wish.ui.components.rememberRemoteImageState
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AfterSalesPolicy
import top.yukonga.miuix.kmp.icon.symbol.Blacklist
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.Schedule
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun EventsScreen(
    repository: WishRepository,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onOpenEvent: (InGameEvent) -> Unit,
) {
    val state by repository.events.collectAsState()
    val settings by repository.settings.collectAsState()
    val allowedGames = settings.todayEventGames
    var now by remember { mutableStateOf(nowMillis()) }
    LaunchedEffect(Unit) {
        repository.refreshEvents()
        while (true) {
            delay(60_000)
            now = nowMillis()
        }
    }
    val activeEvents = remember(state.events, allowedGames, now) {
        state.events.filter {
            it.game in allowedGames &&
                (it.endAtMillis == null || it.endAtMillis >= now)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (activeEvents.isEmpty()) {
            val loading = state.loading || !state.loaded
            item(key = if (loading) "loading" else "empty") {
                if (loading) {
                    EventsLoadingCard()
                } else {
                    WishEmptyState(
                        icon = MiuixIcons.Symbol.AfterSalesPolicy.toImageVector(),
                        text = "活动资讯获取失败",
                        modifier = Modifier.fillParentMaxSize(),
                    )
                }
            }
        } else {
            items(activeEvents, key = { "${it.game.name}-${it.id}" }) { event ->
                EventBannerCard(event = event, now = now, onClick = { onOpenEvent(event) })
            }
        }
    }
}

@Composable
fun EventDetailScreen(
    repository: WishRepository,
    game: Game?,
    eventId: Int,
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    val state by repository.events.collectAsState()
    val event = remember(state.events, game, eventId) {
        state.events.firstOrNull { it.id == eventId && (game == null || it.game == game) }
    }
    if (event == null) {
        val loading = state.loading || !state.loaded
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
            overscrollEffect = null,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "missing") {
                if (loading) {
                    EventsLoadingCard()
                } else {
                    WishEmptyState(
                        icon = MiuixIcons.Symbol.Blacklist.toImageVector(),
                        text = "未找到该活动",
                        modifier = Modifier.fillParentMaxSize(),
                    )
                }
            }
        }
        return
    }
    val blocks = remember(event) {
        event.blocks.ifEmpty {
            event.description
                .replace(Regex("""<[^>]+>"""), "\n")
                .split('\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { EventContentBlock(text = it) }
        }
    }
    val expandedDetails = remember(event) { mutableStateMapOf<Int, Boolean>() }
    val visibleBlocks = blocks.filter { block ->
        block.detailsId == 0 || block.detailsSummary || expandedDetails[block.detailsId] == true
    }
    // One selection container spans the whole article so dragging can select across paragraphs
    // and list items; each block remains its own lazy item for cheap first-frame composition.
    SelectionContainer(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
            overscrollEffect = null,
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 36.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "banner") {
                EventDetailBanner(event = event)
            }
            if (blocks.isEmpty()) {
                item(key = "empty-content") {
                    WishEmptyState(
                        icon = MiuixIcons.Symbol.Document.toImageVector(),
                        text = "该活动暂无详细说明",
                        modifier = Modifier.fillParentMaxSize(),
                    )
                }
            } else {
                itemsIndexed(
                    items = visibleBlocks,
                    key = { index, block -> "${block.kind.name}-${block.detailsId}-$index-${block.imageUrl}" },
                ) { _, block ->
                    val expanded = block.detailsId > 0 && expandedDetails[block.detailsId] == true
                    EventBlockView(
                        block = block,
                        detailsExpanded = expanded,
                        onToggleDetails = if (block.detailsSummary) {
                            {
                                val id = block.detailsId
                                expandedDetails[id] = !(expandedDetails[id] == true)
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EventBlockView(
    block: EventContentBlock,
    detailsExpanded: Boolean = false,
    onToggleDetails: (() -> Unit)? = null,
) {
    val bodyStyle = MiuixTheme.textStyles.body2.copy(lineHeight = 1.65.em)
    when (block.kind) {
        EventContentBlockKind.IMAGE -> {
            if (block.imageUrl.isNotBlank()) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    EventContentImage(url = block.imageUrl)
                }
            }
        }

        EventContentBlockKind.TABLE -> {
            if (block.table.isNotEmpty()) {
                EventTableView(block.table)
            }
        }

        EventContentBlockKind.DIVIDER -> {
            HorizontalDivider(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                color = MiuixTheme.colorScheme.dividerLine,
            )
        }

        EventContentBlockKind.LIST_ITEM -> {
            val indent = 16.dp + 14.dp * block.level.coerceAtLeast(0)
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = indent, end = 16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = if (block.ordered) "${block.listNumber}." else "•",
                    style = bodyStyle,
                    modifier = Modifier.width(22.dp),
                )
                EventSpanText(
                    spans = block.spans,
                    fallbackText = block.text,
                    style = bodyStyle,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        EventContentBlockKind.HEADING -> {
            val style = when (block.level) {
                1 -> MiuixTheme.textStyles.title3.copy(lineHeight = 1.35.em)
                2 -> MiuixTheme.textStyles.title4.copy(lineHeight = 1.35.em)
                else -> MiuixTheme.textStyles.body1.copy(lineHeight = 1.45.em)
            }
            EventSpanText(
                spans = block.spans,
                fallbackText = block.text,
                style = style,
                forceBold = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp),
            )
        }

        EventContentBlockKind.SUMMARY -> {
            val summaryModifier = if (onToggleDetails != null) {
                Modifier.fillMaxWidth().clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onToggleDetails,
                )
            } else {
                Modifier.fillMaxWidth()
            }
            Row(
                modifier = summaryModifier.padding(horizontal = 16.dp).padding(top = 2.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (block.detailsId > 0) {
                    Text(
                        text = if (detailsExpanded) "▾" else "▸",
                        style = MiuixTheme.textStyles.body1,
                        modifier = Modifier.width(18.dp),
                    )
                }
                EventSpanText(
                    spans = block.spans,
                    fallbackText = block.text,
                    style = MiuixTheme.textStyles.body1,
                    forceBold = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        EventContentBlockKind.PARAGRAPH -> {
            EventSpanText(
                spans = block.spans,
                fallbackText = block.text,
                style = bodyStyle,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun EventSpanText(
    spans: List<EventTextSpan>,
    fallbackText: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    forceBold: Boolean = false,
) {
    val isRich = forceBold || spans.any { it.bold || it.italic || it.href.isNotBlank() }
    if (!isRich) {
        val plain = if (spans.isEmpty()) fallbackText else spans.joinToString("") { it.text }
        Text(text = plain, style = style, modifier = modifier)
        return
    }
    val linkColor = MiuixTheme.colorScheme.primary
    val annotated = remember(spans, fallbackText, linkColor, forceBold) {
        buildEventAnnotatedString(spans, fallbackText, linkColor, forceBold)
    }
    Text(text = annotated, style = style, modifier = modifier)
}

private fun buildEventAnnotatedString(
    spans: List<EventTextSpan>,
    fallbackText: String,
    linkColor: androidx.compose.ui.graphics.Color,
    forceBold: Boolean,
): AnnotatedString {
    val effective = spans.ifEmpty {
        if (fallbackText.isNotEmpty()) listOf(EventTextSpan(fallbackText)) else emptyList()
    }
    val builder = AnnotatedString.Builder()
    for (span in effective) {
        if (span.text.isEmpty()) continue
        val start = builder.length
        builder.append(span.text)
        val end = builder.length
        if (span.bold || forceBold) {
            builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
        }
        if (span.italic) {
            builder.addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
        }
        if (span.href.isNotBlank()) {
            builder.addLink(LinkAnnotation.Url(span.href), start, end)
            builder.addStyle(
                SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                start,
                end,
            )
        }
    }
    return builder.toAnnotatedString()
}

private data class EventTableSlot(
    val cell: EventTableCell? = null,
    val placeholder: Boolean = false,
)

private fun buildEventTableGrid(rows: List<List<EventTableCell>>, maxCols: Int): List<List<EventTableSlot>> {
    val starts = Array(rows.size) { arrayOfNulls<EventTableCell>(maxCols) }
    val occupied = Array(rows.size) { BooleanArray(maxCols) }
    for (r in rows.indices) {
        var col = 0
        for (cell in rows[r]) {
            while (col < maxCols && occupied[r][col]) col++
            if (col >= maxCols) break
            val colspan = cell.colspan.coerceIn(1, maxCols - col)
            val rowspan = cell.rowspan.coerceIn(1, rows.size - r)
            starts[r][col] = cell.copy(colspan = colspan, rowspan = rowspan)
            for (rr in r until r + rowspan) {
                for (cc in col until col + colspan) {
                    occupied[rr][cc] = true
                }
            }
            col += colspan
        }
    }
    return rows.indices.map { r ->
        val slots = mutableListOf<EventTableSlot>()
        var col = 0
        while (col < maxCols) {
            val cell = starts[r][col]
            if (cell != null) {
                slots += EventTableSlot(cell = cell)
                col += cell.colspan
            } else {
                slots += EventTableSlot(placeholder = true)
                col += 1
            }
        }
        slots
    }
}

@Composable
private fun EventTableView(rows: List<List<EventTableCell>>) {
    val maxCols = remember(rows) {
        rows.maxOfOrNull { row -> row.sumOf { it.colspan.coerceAtLeast(1) } }?.coerceAtLeast(1) ?: 1
    }
    val cellWidth = remember(maxCols) {
        when {
            maxCols <= 2 -> 280.dp
            maxCols == 3 -> 190.dp
            maxCols == 4 -> 145.dp
            else -> 110.dp
        }
    }
    val grid = remember(rows, maxCols) { buildEventTableGrid(rows, maxCols) }
    val borderColor = MiuixTheme.colorScheme.dividerLine
    val headerFill = MiuixTheme.colorScheme.surfaceContainerHigh
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .horizontalScroll(rememberScrollState()),
    ) {
        Column(modifier = Modifier.width(cellWidth * maxCols)) {
            grid.forEachIndexed { rowIndex, row ->
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    row.forEach { slot ->
                        val cell = slot.cell
                        if (cell != null) {
                            val header = cell.header || rowIndex == 0
                            Box(
                                modifier = Modifier
                                    .width(cellWidth * cell.colspan.coerceAtLeast(1))
                                    .fillMaxHeight()
                                    .border(1.dp, borderColor)
                                    .background(if (header) headerFill else Color.Transparent)
                                    .padding(10.dp),
                                contentAlignment = Alignment.TopStart,
                            ) {
                                EventSpanText(
                                    spans = cell.spans,
                                    fallbackText = cell.text,
                                    style = MiuixTheme.textStyles.footnote1.copy(lineHeight = 1.5.em),
                                    forceBold = header,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(cellWidth)
                                    .fillMaxHeight()
                                    .border(1.dp, borderColor),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventDetailBanner(event: InGameEvent) {
    val state = rememberRemoteImageState(event.banner)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .squircleClip(16.dp),
    ) {
        when (state) {
            is RemoteImageState.Loaded -> {
                Image(
                    bitmap = state.bitmap,
                    contentDescription = event.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(state.bitmap.width.toFloat() / state.bitmap.height.coerceAtLeast(1).toFloat()),
                    contentScale = ContentScale.Fit,
                )
            }

            RemoteImageState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(MiuixTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), size = 22.dp, strokeWidth = 2.dp)
                }
            }

            RemoteImageState.Failed -> Unit
        }
    }
}

@Composable
private fun EventContentImage(url: String) {
    val state = rememberRemoteImageState(url)
    when (state) {
        is RemoteImageState.Loaded -> {
            Image(
                bitmap = state.bitmap,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(state.bitmap.width.toFloat() / state.bitmap.height.coerceAtLeast(1).toFloat()),
                contentScale = ContentScale.Fit,
            )
        }

        RemoteImageState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .squircleClip(8.dp)
                    .background(MiuixTheme.colorScheme.surfaceContainer),
            )
        }

        RemoteImageState.Failed -> Unit
    }
}

@Composable
private fun EventBannerCard(event: InGameEvent, now: Long, onClick: () -> Unit) {
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    val imageState = rememberRemoteImageState(event.banner)
    val destination = remember(event.game, event.id) {
        WishRoute.EventDetail(event.game.name, event.id)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navTransitionSource(
                route = destination,
                cornerRadius = 20.dp,
                containerColor = MiuixTheme.colorScheme.surfaceContainer,
                sourceKey = "event-${event.game.name}-${event.id}",
            )
            .squircleClip(20.dp)
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .clickable(
                interactionSource = null,
                indication = null,
                onClick = onClick,
            )
            .onSizeChanged { cardSize = it },
    ) {
        when (imageState) {
            is RemoteImageState.Loaded -> {
                Image(
                    bitmap = imageState.bitmap,
                    contentDescription = event.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(imageState.bitmap.width.toFloat() / imageState.bitmap.height.coerceAtLeast(1).toFloat()),
                    contentScale = ContentScale.Fit,
                )
            }

            RemoteImageState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 96.dp)
                        .padding(16.dp)
                        .padding(bottom = 24.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = event.title,
                        style = MiuixTheme.textStyles.body1,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), size = 22.dp, strokeWidth = 2.dp)
                }
            }

            RemoteImageState.Failed -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 120.dp)
                        .padding(16.dp)
                        .padding(bottom = 24.dp),
                ) {
                    Text(event.title, style = MiuixTheme.textStyles.body1)
                }
            }
        }

        val cardRatio = if (cardSize.height > 0) {
            cardSize.width.toFloat() / cardSize.height
        } else {
            2f
        }
        if (cardRatio < 1.7f && cardSize.height > 0) {
            val bandHeight = with(LocalDensity.current) { (cardSize.height / 2.6f).toDp() }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bandHeight)
                    .background(Color.Black.copy(alpha = 0.5f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(bandHeight)
                    .padding(16.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                Text(
                    text = event.title,
                    color = Color.White,
                    style = MiuixTheme.textStyles.title3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val remaining = eventRemaining(event.endAtMillis, now)
        if (remaining.isNotBlank()) {
            // The 24dp capsule has a 12dp radius; an 8dp inset shares the 20dp card corner's
            // centre, keeping the badge concentric with the bottom-left corner.
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, bottom = 8.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.86f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Schedule.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = remaining,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun EventsLoadingCard() {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), size = 18.dp, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text("正在获取活动资讯…", style = MiuixTheme.textStyles.footnote1)
        }
    }
}

/** Formats remaining days/hours; very short tails show nothing. */
fun eventRemaining(endAtMillis: Long?, now: Long): String {
    if (endAtMillis == null) return ""
    val remaining = endAtMillis - now
    if (remaining <= 0) return ""
    val days = remaining / 86_400_000L
    if (days > 0) return "剩 $days 天"
    val hours = remaining / 3_600_000L
    if (hours > 0) return "剩 $hours 小时"
    return ""
}
