package com.mt.wish.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val EmptyTextLight = Color(0xFF616161)
private val EmptyTextDark = Color(0xFF808080)

/**
 * Shared empty state: a 24%-ink Miuix symbol over a neutral line (plus an optional second-line
 * hint), centered without a card container. Callers decide the space: full-page list items use
 * `fillParentMaxSize`, in-card states use [compact].
 */
@Composable
fun WishEmptyState(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    compact: Boolean = false,
) {
    val dark = MiuixTheme.colorScheme.onSurface.luminance() > 0.5f
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.24f),
            modifier = Modifier.size(if (compact) 32.dp else 48.dp),
        )
        Spacer(Modifier.height(if (compact) 10.dp else 12.dp))
        Text(
            text = text,
            fontSize = if (compact) 13.sp else 14.sp,
            lineHeight = if (compact) 18.sp else 20.sp,
            color = if (dark) EmptyTextDark else EmptyTextLight,
            textAlign = TextAlign.Center,
        )
        if (hint != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = hint,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.36f else 0.42f),
                textAlign = TextAlign.Center,
            )
        }
    }
}
