package com.mt.wish.data.update

/** A parsed block from a GitHub release changelog. */
sealed interface ChangelogBlock {
    data class Paragraph(val text: String) : ChangelogBlock
    data class Heading(val level: Int, val text: String) : ChangelogBlock
    data class Bullet(val text: String) : ChangelogBlock
    data class Ordered(val marker: String, val text: String) : ChangelogBlock
    data class Quote(val text: String) : ChangelogBlock
    data class CodeBlock(val code: String) : ChangelogBlock
    data object Divider : ChangelogBlock
}

/**
 * Small, dependency-free Markdown helper for update notes.
 *
 * Release bodies are Markdown; notifications need plain text (see [toPlain]) while the update
 * prompt renders the parsed blocks. Kept in commonMain so it is shared by every target and
 * testable on the host.
 */
object ChangelogMarkdown {
    private val heading = Regex("^(#{1,6})\\s+(.*)$")
    private val quote = Regex("^>\\s?(.*)$")
    private val bullet = Regex("^\\s*[-*+]\\s+(.*)$")
    private val ordered = Regex("^\\s*(\\d+[.)])\\s+(.*)$")
    private val taskBox = Regex("^\\[([ xX])]\\s*(.*)$")
    private val horizontalRule = Regex("^\\s*([-*_])(?:\\s*\\1){2,}\\s*$")

    private val fencedCode = Regex("(?s)```.*?```")
    private val image = Regex("!\\[([^\\]]*)]\\([^)]*\\)")
    private val link = Regex("\\[([^\\]]*)]\\([^)]*\\)")
    private val htmlTag = Regex("<[^>]+>")
    private val markdownHeading = Regex("^#{1,6}\\s*")
    private val markdownQuote = Regex("^>\\s?")
    private val markdownBullet = Regex("^\\s*[-*+]\\s+")
    private val markdownOrdered = Regex("^\\s*\\d+[.)]\\s+")
    private val markdownTaskBox = Regex("^\\[[ xX]]\\s*")
    private val markdownRule = Regex("^\\s*([-*_])\\1{2,}\\s*$")
    private val emphasis = Regex("(\\*\\*|__|~~|`|\\*|_)")

    fun blocks(raw: String): List<ChangelogBlock> {
        if (raw.isBlank()) return emptyList()
        val lines = raw.replace("\r\n", "\n").replace('\r', '\n').lines()
        val result = mutableListOf<ChangelogBlock>()
        val paragraph = StringBuilder()
        var index = 0

        fun flushParagraph() {
            if (paragraph.isNotEmpty()) {
                result += ChangelogBlock.Paragraph(paragraph.toString().trim())
                paragraph.clear()
            }
        }

        while (index < lines.size) {
            val line = lines[index]
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                flushParagraph()
                val language = trimmed.removePrefix("```").trim()
                val code = StringBuilder()
                index++
                while (index < lines.size && !lines[index].trim().startsWith("```")) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[index])
                    index++
                }
                if (index < lines.size) index++
                result += ChangelogBlock.CodeBlock(code.toString().trimEnd())
                continue
            }
            when {
                trimmed.isEmpty() -> flushParagraph()
                horizontalRule.matches(line) -> {
                    flushParagraph()
                    result += ChangelogBlock.Divider
                }
                heading.matches(trimmed) -> {
                    flushParagraph()
                    val match = heading.find(trimmed)!!
                    val level = match.groupValues[1].length.coerceIn(1, 6)
                    result += ChangelogBlock.Heading(level, match.groupValues[2].trim())
                }
                quote.matches(trimmed) -> {
                    flushParagraph()
                    result += ChangelogBlock.Quote(quote.find(trimmed)!!.groupValues[1].trim())
                }
                bullet.matches(line) -> {
                    flushParagraph()
                    var text = bullet.find(line)!!.groupValues[1].trim()
                    val task = taskBox.find(text)
                    if (task != null) {
                        val checked = task.groupValues[1].equals("x", ignoreCase = true)
                        text = (if (checked) "☑ " else "☐ ") + task.groupValues[2]
                    }
                    result += ChangelogBlock.Bullet(text)
                }
                ordered.matches(line) -> {
                    flushParagraph()
                    val match = ordered.find(line)!!
                    result += ChangelogBlock.Ordered(match.groupValues[1], match.groupValues[2].trim())
                }
                else -> {
                    if (paragraph.isNotEmpty()) paragraph.append('\n')
                    paragraph.append(trimmed)
                }
            }
            index++
        }
        flushParagraph()
        return result
    }

    /**
     * Plain notification summary: strips fenced blocks, images,
     * links, HTML tags, headings, quotes, list markers, task boxes, rules and emphasis markers.
     */
    fun toPlain(input: String, maxLines: Int = 4, maxChars: Int = 280): String {
        if (input.isBlank()) return ""
        val withoutBlocks = fencedCode.replace(input.replace("\r\n", "\n"), "")
        val lines = withoutBlocks.lineSequence()
            .map { line ->
                line.replace(image, "$1")
                    .replace(link, "$1")
                    .replace(htmlTag, "")
                    .replace(markdownHeading, "")
                    .replace(markdownQuote, "")
                    .replace(markdownBullet, "")
                    .replace(markdownOrdered, "")
                    .replace(markdownTaskBox, "")
                    .trim()
            }
            .filter { it.isNotEmpty() && !markdownRule.matches(it) }
            .map { line -> emphasis.replace(line, "").replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }
            .take(maxLines)
            .toList()
        val joined = lines.joinToString("\n")
        return if (joined.length <= maxChars) joined else joined.take(maxChars).trimEnd() + "…"
    }
}
