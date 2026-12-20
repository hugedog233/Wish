package com.mt.wish.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
enum class EventContentBlockKind {
    PARAGRAPH,
    HEADING,
    SUMMARY,
    LIST_ITEM,
    IMAGE,
    TABLE,
    DIVIDER,
}

@Serializable
data class EventTextSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val href: String = "",
)

@Serializable
data class EventTableCell(
    val text: String = "",
    val spans: List<EventTextSpan> = emptyList(),
    val header: Boolean = false,
    val colspan: Int = 1,
    val rowspan: Int = 1,
)

/** One paragraph, heading, list item, image, table or divider from an announcement body. */
@Serializable
data class EventContentBlock(
    val text: String = "",
    val imageUrl: String = "",
    val kind: EventContentBlockKind = EventContentBlockKind.PARAGRAPH,
    val level: Int = 0,
    val ordered: Boolean = false,
    val listNumber: Int = 1,
    val spans: List<EventTextSpan> = emptyList(),
    val table: List<List<EventTableCell>> = emptyList(),
    val detailsId: Int = 0,
    val detailsSummary: Boolean = false,
)

/**
 * One version activity from the CN official announcement feeds.
 * [description] keeps the cleaned announcement HTML.
 */
@Serializable
data class InGameEvent(
    val game: Game,
    val id: Int,
    val title: String,
    val subtitle: String = "",
    val description: String = "",
    val blocks: List<EventContentBlock> = emptyList(),
    val banner: String = "",
    val endAtRaw: String = "",
    val endAtMillis: Long? = null,
    val lang: String = "zh-cn",
)

data class EventsUiState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val events: List<InGameEvent> = emptyList(),
    val error: String? = null,
    val fetchedAt: Long = 0L,
)

/** Pure parser for `/common/{game_biz}/announcement/api/getAnnContent` + `getAnnList`. */
object InGameEventParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val dateTimeRegex = Regex("""(\d{4})-(\d{2})-(\d{2}) (\d{2}):(\d{2}):(\d{2})""")
    private val tagRegex = Regex("""<[^>]+>""")
    private val tokenRegex = Regex("""<!--.*?-->|<\s*/?\s*[A-Za-z][^>]*>""", RegexOption.DOT_MATCHES_ALL)
    private val attrRegex = Regex(
        """([A-Za-z_:][-A-Za-z0-9_:.]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>/]+))""",
    )
    private val numericEntityRegex = Regex("""&#(x?[0-9A-Fa-f]+);""")
    private val fontSizeRegex = Regex("""font-size:.*?rem""")
    private val colorRegex = Regex("""color:\s*rgba?\(.*?\)""")
    private val contentEditableRegex = Regex("""\s*contenteditable="false"""")
    private val tlcTagRegex = Regex("""(?s)<t\s+class="t_lc"[^>]*?>""")
    private const val CN_OFFSET_MS = 8 * 3_600_000L

    private data class ContentEntry(
        val annId: Int,
        val title: String,
        val banner: String?,
        val content: String?,
        val lang: String,
    )

    private data class TagToken(
        val name: String,
        val closing: Boolean,
        val attrs: Map<String, String>,
    )

    private class ListContext(val ordered: Boolean) {
        var counter: Int = 0
    }

    fun validEventTypes(game: Game): Set<Int> = when (game) {
        Game.GENSHIN -> setOf(1)
        Game.STAR_RAIL -> setOf(3)
        Game.ZENLESS -> setOf(1, 3)
    }

    @Suppress("UNUSED_PARAMETER")
    fun summarize(game: Game, contentBody: String, metaBody: String, nowMillis: Long): List<InGameEvent> {
        val contentRoot = runCatching { json.parseToJsonElement(contentBody).jsonObject }.getOrNull() ?: return emptyList()
        val metaRoot = runCatching { json.parseToJsonElement(metaBody).jsonObject }.getOrNull() ?: return emptyList()
        val contentData = contentRoot["data"]?.let { runCatching { it.jsonObject }.getOrNull() } ?: return emptyList()
        val metaData = metaRoot["data"]?.let { runCatching { it.jsonObject }.getOrNull() } ?: return emptyList()

        val contentMap = mutableMapOf<Int, ContentEntry>()
        (contentData["list"] as? JsonArray)?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }?.forEach { item ->
            val annId = item.int("ann_id") ?: return@forEach
            contentMap[annId] = ContentEntry(
                annId = annId,
                title = item.str("title").orEmpty(),
                banner = item.str("banner"),
                content = item.str("content"),
                lang = item.str("lang").orEmpty(),
            )
        }
        (contentData["pic_list"] as? JsonArray)?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }?.forEach { item ->
            val annId = item.int("ann_id") ?: return@forEach
            val banner = item["pic_list"]?.let { runCatching { it.jsonArray }.getOrNull() }
                ?.firstOrNull()?.let { runCatching { it.jsonObject }.getOrNull()?.str("img") }
            contentMap[annId] = ContentEntry(
                annId = annId,
                title = item.str("title").orEmpty(),
                banner = banner,
                content = item.str("content"),
                lang = item.str("lang").orEmpty(),
            )
        }

        val metas = mutableListOf<JsonObject>()
        fun collectTypes(array: JsonArray?) {
            array?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }?.forEach { type ->
                (type["list"] as? JsonArray)?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }?.let(metas::addAll)
            }
        }
        collectTypes(metaData["list"] as? JsonArray)
        (metaData["pic_list"] as? JsonArray)?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }?.forEach { pic ->
            collectTypes(pic["type_list"] as? JsonArray)
        }

        val validTypes = validEventTypes(game)
        val result = mutableListOf<InGameEvent>()
        for (meta in metas) {
            val typeId = meta.int("type")
            if (typeId == null || typeId !in validTypes) continue
            val annId = meta.int("ann_id") ?: continue
            val content = contentMap[annId] ?: continue
            val rawContent = content.content.orEmpty()
            if (rawContent.isEmpty()) continue
            val description = bleachHtml(rawContent)
            val title = stripTags(bleachHtml(meta.str("title").orEmpty()))
            val banner = meta.str("img")?.takeIf { it.isNotBlank() }
                ?: meta.str("banner")?.takeIf { it.isNotBlank() }
                ?: content.banner?.takeIf { it.isNotBlank() }
                ?: continue
            val endAtRaw = meta.str("end_time").orEmpty()
            val endAtMillis = parseCnDateTime(endAtRaw) ?: continue
            result += InGameEvent(
                game = game,
                id = annId,
                title = title,
                subtitle = bleachHtml(meta.str("subtitle").orEmpty().ifBlank { content.title }),
                description = description,
                blocks = parseBlocks(description),
                banner = banner,
                endAtRaw = endAtRaw,
                endAtMillis = endAtMillis,
                lang = content.lang.ifBlank { "zh-cn" },
            )
        }
        return result.sortedWith(compareBy<InGameEvent> { it.endAtMillis ?: Long.MAX_VALUE }.thenBy { it.id })
    }

    /** Parses `yyyy-MM-dd HH:mm:ss` in UTC+8 into epoch milliseconds without platform time APIs. */
    fun parseCnDateTime(raw: String): Long? {
        val match = dateTimeRegex.find(raw.trim()) ?: return null
        val values = match.groupValues.drop(1).map { it.toIntOrNull() ?: return null }
        val year = values[0]
        val month = values[1]
        val day = values[2]
        val hour = values[3]
        val minute = values[4]
        val second = values[5]
        if (month !in 1..12 || day !in 1..31 || hour !in 0..23 || minute !in 0..59 || second !in 0..59) return null
        val days = daysFromCivil(year, month, day)
        return days * 86_400_000L + (hour * 3600L + minute * 60L + second) * 1000L - CN_OFFSET_MS
    }

    private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        var y = year.toLong()
        val m = month.toLong()
        if (m <= 2) y -= 1
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val mp = if (m > 2) m - 3 else m + 9
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    /** Normalizes escaped announcement HTML while keeping supported tags. */
    private fun bleachHtml(input: String): String = input
        .replace("\\u003c", "<")
        .replace("\\u003e", ">")
        .replace("\\\"", "\"")
        .replace("\\u0026lt;", "<")
        .replace("\\u0026gt;", ">")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(fontSizeRegex, "font-size:unset")
        .replace(colorRegex, "color:unset")
        .replace(contentEditableRegex, "")
        .replace(tlcTagRegex, "")
        .replace("</t>", "")

    private fun stripTags(input: String): String = tagRegex.replace(input, "")

    /** Parses the bleached announcement HTML into ordered blocks (paragraphs, lists, tables, images). */
    private fun parseBlocks(html: String): List<EventContentBlock> {
        if (html.isBlank()) return emptyList()
        val blocks = mutableListOf<EventContentBlock>()
        val main = InlineBuilder()
        var currentKind = EventContentBlockKind.PARAGRAPH
        var currentLevel = 0
        var currentOrdered = false
        var currentNumber = 1
        var currentDetailsSummary = false
        var detailsCounter = 0
        val detailsStack = mutableListOf<Int>()
        val listStack = mutableListOf<ListContext>()
        var boldDepth = 0
        var italicDepth = 0
        val hrefStack = mutableListOf<String>()

        var tableRows: MutableList<MutableList<EventTableCell>>? = null
        var currentRow: MutableList<EventTableCell>? = null
        var cellBuilder: InlineBuilder? = null
        var cellHeader = false
        var cellColspan = 1
        var cellRowspan = 1

        fun addBlock(block: EventContentBlock) {
            blocks += block.copy(detailsId = detailsStack.lastOrNull() ?: 0)
        }

        fun flushMain() {
            main.flush(currentKind, currentLevel, currentOrdered, currentNumber)?.let { block ->
                addBlock(block.copy(detailsSummary = currentDetailsSummary))
            }
            currentKind = EventContentBlockKind.PARAGRAPH
            currentLevel = 0
            currentOrdered = false
            currentNumber = 1
            currentDetailsSummary = false
        }

        fun ensureRow(): MutableList<EventTableCell> =
            currentRow ?: mutableListOf<EventTableCell>().also { currentRow = it }

        fun finishCell() {
            val builder = cellBuilder ?: return
            cellBuilder = null
            val block = builder.flush(EventContentBlockKind.PARAGRAPH)
            ensureRow().add(
                EventTableCell(
                    text = block?.text.orEmpty(),
                    spans = block?.spans.orEmpty(),
                    header = cellHeader,
                    colspan = cellColspan,
                    rowspan = cellRowspan,
                ),
            )
            cellHeader = false
            cellColspan = 1
            cellRowspan = 1
        }

        fun finishRow() {
            finishCell()
            val row = currentRow
            if (row != null && row.isNotEmpty()) {
                tableRows?.add(row)
            }
            currentRow = mutableListOf()
        }

        fun pushText(raw: String) {
            if (raw.isEmpty()) return
            val builder = cellBuilder ?: main
            builder.append(
                raw = raw,
                bold = boldDepth > 0,
                italic = italicDepth > 0,
                href = hrefStack.lastOrNull().orEmpty(),
            )
        }

        fun handleTag(tag: TagToken) {
            val name = tag.name
            if (tableRows != null) {
                when (name) {
                    "table" -> {
                        if (tag.closing) {
                            finishRow()
                            val rows = tableRows.orEmpty().filter { it.isNotEmpty() }
                            if (rows.isNotEmpty()) {
                                addBlock(EventContentBlock(kind = EventContentBlockKind.TABLE, table = rows))
                            }
                            tableRows = null
                            currentRow = null
                            cellBuilder = null
                        } else {
                            flushMain()
                        }
                    }

                    "tr" -> {
                        if (tag.closing) {
                            finishRow()
                        } else {
                            finishRow()
                        }
                    }

                    "td", "th" -> {
                        if (tag.closing) {
                            finishCell()
                        } else {
                            finishCell()
                            cellBuilder = InlineBuilder()
                            cellHeader = name == "th"
                            cellColspan = tag.attrs["colspan"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                            cellRowspan = tag.attrs["rowspan"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        }
                    }

                    "br" -> if (!tag.closing) cellBuilder?.newline()
                    "img" -> if (!tag.closing) {
                        val alt = tag.attrs["alt"].orEmpty()
                        if (alt.isNotBlank()) cellBuilder?.append(" [${alt}] ", false, false, "")
                    }

                    "strong", "b" -> if (tag.closing) boldDepth = (boldDepth - 1).coerceAtLeast(0) else boldDepth += 1
                    "em", "i" -> if (tag.closing) italicDepth = (italicDepth - 1).coerceAtLeast(0) else italicDepth += 1
                    "a" -> if (tag.closing) hrefStack.removeLastOrNull() else hrefStack += resolveHref(tag.attrs["href"])
                    "p", "div" -> if (tag.closing) cellBuilder?.newline()
                }
                return
            }
            when (name) {
                "table" -> {
                    if (!tag.closing) {
                        flushMain()
                        tableRows = mutableListOf()
                        currentRow = mutableListOf()
                        cellBuilder = null
                    }
                }

                "br" -> if (!tag.closing) main.newline()
                "hr" -> if (!tag.closing) {
                    flushMain()
                    addBlock(EventContentBlock(kind = EventContentBlockKind.DIVIDER))
                }

                "img" -> if (!tag.closing) {
                    flushMain()
                    val src = tag.attrs["src"].orEmpty().trim()
                    if (src.startsWith("https://") || src.startsWith("http://")) {
                        addBlock(EventContentBlock(kind = EventContentBlockKind.IMAGE, imageUrl = src))
                    }
                }

                "strong", "b" -> if (tag.closing) boldDepth = (boldDepth - 1).coerceAtLeast(0) else boldDepth += 1
                "em", "i" -> if (tag.closing) italicDepth = (italicDepth - 1).coerceAtLeast(0) else italicDepth += 1
                "a" -> if (tag.closing) {
                    hrefStack.removeLastOrNull()
                } else {
                    hrefStack += resolveHref(tag.attrs["href"])
                }

                "h1", "h2", "h3", "h4", "h5", "h6" -> {
                    if (tag.closing) {
                        flushMain()
                    } else {
                        flushMain()
                        currentKind = EventContentBlockKind.HEADING
                        currentLevel = name.substring(1).toIntOrNull() ?: 1
                    }
                }

                "summary" -> {
                    if (tag.closing) {
                        flushMain()
                    } else {
                        flushMain()
                        currentKind = EventContentBlockKind.SUMMARY
                        currentDetailsSummary = true
                    }
                }

                "details" -> {
                    if (tag.closing) {
                        flushMain()
                        detailsStack.removeLastOrNull()
                    } else {
                        flushMain()
                        detailsStack += ++detailsCounter
                    }
                }
                "ul", "ol" -> {
                    if (tag.closing) {
                        flushMain()
                        listStack.removeLastOrNull()
                    } else {
                        flushMain()
                        listStack += ListContext(ordered = name == "ol")
                    }
                }

                "li" -> {
                    if (tag.closing) {
                        flushMain()
                    } else {
                        flushMain()
                        val context = listStack.lastOrNull()
                        val number = if (context?.ordered == true) {
                            context.counter += 1
                            context.counter
                        } else {
                            1
                        }
                        currentKind = EventContentBlockKind.LIST_ITEM
                        currentLevel = (listStack.size - 1).coerceAtLeast(0)
                        currentOrdered = context?.ordered == true
                        currentNumber = number
                    }
                }

                "p", "div" -> flushMain()
            }
        }

        var position = 0
        for (match in tokenRegex.findAll(html)) {
            if (match.range.first > position) {
                pushText(html.substring(position, match.range.first))
            }
            val raw = match.value
            if (!raw.startsWith("<!--")) {
                parseTag(raw)?.let(::handleTag)
            }
            position = match.range.last + 1
        }
        if (position < html.length) {
            pushText(html.substring(position))
        }

        tableRows?.let {
            finishRow()
            val rows = it.filter { row -> row.isNotEmpty() }
            if (rows.isNotEmpty()) {
                addBlock(EventContentBlock(kind = EventContentBlockKind.TABLE, table = rows))
            }
        }
        flushMain()
        return blocks
    }

    private class InlineBuilder {
        private val spans = mutableListOf<EventTextSpan>()

        fun append(raw: String, bold: Boolean, italic: Boolean, href: String) {
            val text = normalizeInline(raw)
            if (text.isEmpty()) return
            val last = spans.lastOrNull()
            if (last != null && last.bold == bold && last.italic == italic && last.href == href) {
                spans[spans.lastIndex] = last.copy(text = last.text + text)
            } else {
                spans += EventTextSpan(text = text, bold = bold, italic = italic, href = href)
            }
        }

        fun newline() {
            if (spans.isNotEmpty() && spans.last().text.endsWith("\n")) return
            spans += EventTextSpan(text = "\n")
        }

        fun flush(
            kind: EventContentBlockKind,
            level: Int = 0,
            ordered: Boolean = false,
            listNumber: Int = 1,
        ): EventContentBlock? {
            val lines = spans.toMutableList()
            while (lines.isNotEmpty()) {
                val first = lines.first()
                val trimmed = first.text.trimStart()
                if (trimmed.isEmpty()) {
                    lines.removeAt(0)
                    continue
                }
                if (trimmed.length != first.text.length) lines[0] = first.copy(text = trimmed)
                break
            }
            while (lines.isNotEmpty()) {
                val last = lines.last()
                val trimmed = last.text.trimEnd()
                if (trimmed.isEmpty()) {
                    lines.removeAt(lines.lastIndex)
                    continue
                }
                if (trimmed.length != last.text.length) lines[lines.lastIndex] = last.copy(text = trimmed)
                break
            }
            spans.clear()
            if (lines.isEmpty()) return null
            return EventContentBlock(
                text = lines.joinToString("") { it.text },
                kind = kind,
                level = level,
                ordered = ordered,
                listNumber = listNumber,
                spans = lines.toList(),
            )
        }
    }

    private fun parseTag(raw: String): TagToken? {
        val trimmed = raw.removePrefix("<").trimStart()
        val closing = trimmed.startsWith("/")
        val body = if (closing) trimmed.removePrefix("/").trimStart() else trimmed
        val name = body.takeWhile { it.isLetterOrDigit() || it == ':' || it == '-' || it == '_' }.lowercase()
        if (name.isEmpty()) return null
        val attrs = mutableMapOf<String, String>()
        if ('=' in raw) {
            for (match in attrRegex.findAll(raw)) {
                val key = match.groupValues[1].lowercase()
                val value = match.groups[2]?.value ?: match.groups[3]?.value ?: match.groups[4]?.value ?: ""
                attrs[key] = decodeText(value)
            }
        }
        return TagToken(name = name, closing = closing, attrs = attrs)
    }

    private fun resolveHref(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return ""
        if (value.startsWith("http://", true) || value.startsWith("https://", true)) return value
        val markers = listOf(
            "openInBrowser('",
            "openInWebview('",
            "openInBrowser(\"",
            "openInWebview(\"",
        )
        for (marker in markers) {
            val start = value.indexOf(marker, ignoreCase = true)
            if (start < 0) continue
            val contentStart = start + marker.length
            val quote = if (marker.endsWith("('")) '\'' else '"'
            val end = value.indexOf(quote, contentStart)
            if (end <= contentStart) continue
            val inner = value.substring(contentStart, end)
            if (inner.startsWith("http://", true) || inner.startsWith("https://", true)) return inner
        }
        return ""
    }

    private fun normalizeInline(raw: String): String {
        val text = decodeText(raw)
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '\r' -> {
                    if (i + 1 < text.length && text[i + 1] == '\n') i += 1
                    appendNewline(out)
                }

                c == '\n' -> appendNewline(out)
                c == ' ' || c == '\t' || c == '\u00A0' || c == '\u3000' -> {
                    if (out.isNotEmpty() && out.last() != ' ' && out.last() != '\n') out.append(' ')
                }

                else -> out.append(c)
            }
            i += 1
        }
        return out.toString()
    }

    private fun appendNewline(out: StringBuilder) {
        if (out.length >= 2 && out[out.length - 1] == '\n' && out[out.length - 2] == '\n') return
        out.append('\n')
    }

    private fun decodeText(raw: String): String {
        if ('&' !in raw) return raw
        var text = raw
            .replace("&nbsp;", " ")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
        text = numericEntityRegex.replace(text) { match ->
            val value = match.groupValues[1]
            val code = if (value.startsWith("x", ignoreCase = true)) {
                value.substring(1).toIntOrNull(16)
            } else {
                value.toIntOrNull()
            }
            if (code != null && code in 0..0xFFFF) code.toChar().toString() else match.value
        }
        return text
    }
}
