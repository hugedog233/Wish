package com.mt.wish.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Standard standalone footnote: starts aligned with card row content, ends aligned with the card
 * edge, and keeps 6dp vertical breathing room. [listHorizontalPadding] is the surrounding
 * list/column's horizontal inset (16dp) so the visual alignment stays consistent across pages.
 */
@Composable
fun Footnote(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    listHorizontalPadding: Dp = 0.dp,
) {
    val start = if (listHorizontalPadding >= 32.dp) 0.dp else 32.dp - listHorizontalPadding
    val end = if (listHorizontalPadding >= 16.dp) 0.dp else 16.dp - listHorizontalPadding
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        color = color,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = start, end = end, top = 6.dp, bottom = 6.dp),
    )
}
