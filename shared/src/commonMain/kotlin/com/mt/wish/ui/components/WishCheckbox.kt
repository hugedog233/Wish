package com.mt.wish.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.CheckboxDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Miuix checkbox with the unchecked state as a hollow outlined circle instead of the default
 * gray filled disc; the checked state keeps Miuix's primary fill and animated checkmark.
 */
@Composable
fun WishCheckboxIndicator(
    checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val ringColor = if (enabled) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.45f)
    }
    val colors = CheckboxDefaults.checkboxColors(
        uncheckedBackgroundColor = Color.Transparent,
        uncheckedForegroundColor = Color.Transparent,
        disabledUncheckedBackgroundColor = Color.Transparent,
        disabledUncheckedForegroundColor = Color.Transparent,
    )
    Box(modifier = modifier.size(26.dp), contentAlignment = Alignment.Center) {
        if (!checked) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 1.5.dp.toPx()
                drawCircle(
                    color = ringColor,
                    radius = (size.minDimension - strokeWidth) / 2f,
                    style = Stroke(width = strokeWidth),
                )
            }
        }
        Checkbox(
            state = ToggleableState(checked),
            onClick = onClick,
            enabled = enabled,
            colors = colors,
        )
    }
}

/** Checkbox row using [WishCheckboxIndicator] for the circular unchecked state. */
@Composable
fun WishCheckboxPreference(
    title: String,
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
) {
    val toggle: (() -> Unit)? = if (onCheckedChange != null && enabled) {
        { onCheckedChange(!checked) }
    } else {
        null
    }
    BasicComponent(
        modifier = if (toggle != null) {
            modifier.clickable(
                interactionSource = null,
                indication = null,
                role = Role.Checkbox,
                onClick = toggle,
            )
        } else {
            modifier
        },
        title = title,
        summary = summary,
        startAction = {
            WishCheckboxIndicator(
                checked = checked,
                enabled = enabled,
                modifier = Modifier.padding(end = 5.dp),
            )
        },
        insideMargin = insideMargin,
        enabled = enabled,
    )
}

/** Compact checkbox row for rich (e.g. annotated link) content. */
@Composable
fun WishCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    insideMargin: PaddingValues = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
    content: @Composable () -> Unit,
) {
    val toggle: () -> Unit = { if (enabled) onCheckedChange(!checked) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Checkbox,
                enabled = enabled,
                onClick = toggle,
            )
            .padding(insideMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WishCheckboxIndicator(
            checked = checked,
            enabled = enabled,
            modifier = Modifier.padding(end = 5.dp),
        )
        content()
    }
}
