package com.mt.wish.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.mt.wish.data.update.ChangelogBlock
import com.mt.wish.data.update.ChangelogMarkdown
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Compact Markdown renderer for release notes inside the update prompt dialog. */
@Composable
fun ChangelogMarkdownView(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(markdown) { ChangelogMarkdown.blocks(markdown) }
    val uriHandler = LocalUriHandler.current
    val bodyStyle = MiuixTheme.textStyles.body2
    val bodyColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val titleColor = MiuixTheme.colorScheme.onBackground
    val linkColor = MiuixTheme.colorScheme.primary
    val codeBackground = MiuixTheme.colorScheme.surfaceContainer
    val openLink: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
                is ChangelogBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold)
                        2 -> MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium)
                        else -> bodyStyle.copy(fontWeight = FontWeight.Medium)
                    }
                    Text(
                        text = rememberInline(block.text, bodyColor, linkColor, codeBackground, openLink),
                        style = style,
                        color = titleColor,
                    )
                }

                is ChangelogBlock.Paragraph -> {
                    Text(
                        text = rememberInline(block.text, bodyColor, linkColor, codeBackground, openLink),
                        style = bodyStyle,
                        color = bodyColor,
                    )
                }

                is ChangelogBlock.Bullet -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text = "•", style = bodyStyle, color = bodyColor)
                        Text(
                            text = rememberInline(block.text, bodyColor, linkColor, codeBackground, openLink),
                            style = bodyStyle,
                            color = bodyColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is ChangelogBlock.Ordered -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text = block.marker, style = bodyStyle, color = bodyColor)
                        Text(
                            text = rememberInline(block.text, bodyColor, linkColor, codeBackground, openLink),
                            style = bodyStyle,
                            color = bodyColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is ChangelogBlock.Quote -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MiuixTheme.colorScheme.dividerLine),
                        )
                        Text(
                            text = rememberInline(block.text, bodyColor, linkColor, codeBackground, openLink),
                            style = bodyStyle,
                            color = bodyColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is ChangelogBlock.CodeBlock -> {
                    Text(
                        text = block.code,
                        style = MiuixTheme.textStyles.footnote1.copy(fontFamily = FontFamily.Monospace),
                        color = bodyColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(codeBackground)
                            .padding(10.dp),
                    )
                }

                ChangelogBlock.Divider -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MiuixTheme.colorScheme.dividerLine),
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberInline(
    text: String,
    bodyColor: Color,
    linkColor: Color,
    codeBackground: Color,
    onOpenUrl: (String) -> Unit,
): AnnotatedString = remember(text, bodyColor, linkColor, codeBackground) {
    buildAnnotatedString {
        appendInlineMarkdown(text, linkColor, codeBackground, onOpenUrl)
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    linkColor: Color,
    codeBackground: Color,
    onOpenUrl: (String) -> Unit,
) {
    var index = 0
    while (index < text.length) {
        val rest = text.substring(index)
        when {
            rest.startsWith("`") -> {
                val end = text.indexOf('`', index + 1)
                if (end > index + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBackground,
                        ),
                    ) { append(text.substring(index + 1, end)) }
                    index = end + 1
                } else {
                    append('`')
                    index++
                }
            }

            rest.startsWith("**") || rest.startsWith("__") -> {
                val marker = rest.take(2)
                val end = text.indexOf(marker, index + 2)
                if (end > index + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        appendInlineMarkdown(text.substring(index + 2, end), linkColor, codeBackground, onOpenUrl)
                    }
                    index = end + 2
                } else {
                    append(marker)
                    index += 2
                }
            }

            rest.startsWith("~~") -> {
                val end = text.indexOf("~~", index + 2)
                if (end > index + 2) {
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                        appendInlineMarkdown(text.substring(index + 2, end), linkColor, codeBackground, onOpenUrl)
                    }
                    index = end + 2
                } else {
                    append("~~")
                    index += 2
                }
            }

            rest.startsWith("![") || rest.startsWith("[") -> {
                val isImage = rest.startsWith("![")
                val labelStart = index + if (isImage) 2 else 1
                val labelEnd = text.indexOf("](", labelStart)
                val urlEnd = if (labelEnd >= 0) text.indexOf(')', labelEnd + 2) else -1
                if (labelEnd > labelStart && urlEnd > labelEnd + 2) {
                    val label = text.substring(labelStart, labelEnd)
                    val url = text.substring(labelEnd + 2, urlEnd)
                    if (isImage) {
                        append(label)
                    } else {
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = url,
                                linkInteractionListener = { onOpenUrl(url) },
                            ),
                        ) {
                            withStyle(
                                SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ) { appendInlineMarkdown(label, linkColor, codeBackground, onOpenUrl) }
                        }
                    }
                    index = urlEnd + 1
                } else {
                    append(text[index])
                    index++
                }
            }

            rest.startsWith("*") || rest.startsWith("_") -> {
                val marker = text[index]
                val end = text.indexOf(marker, index + 1)
                if (end > index + 1 && text[index + 1] != ' ') {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendInlineMarkdown(text.substring(index + 1, end), linkColor, codeBackground, onOpenUrl)
                    }
                    index = end + 1
                } else {
                    append(marker)
                    index++
                }
            }

            else -> {
                val next = text.indexOfAny(charArrayOf('`', '*', '_', '~', '[', '!'), index + 1)
                val end = if (next < 0) text.length else next
                append(text.substring(index, end))
                index = end
            }
        }
    }
}
