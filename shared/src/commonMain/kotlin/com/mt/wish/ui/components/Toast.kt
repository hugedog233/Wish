package com.mt.wish.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.time.Duration.Companion.milliseconds

/**
 * Compact bottom-centre feedback pill: centred scale-and-fade, theme floating-surface colours and
 * a soft drop shadow.
 */
@Stable
class ToastHostState {
    internal data class ToastEntry(val id: Long, val message: String, val visible: Boolean = true)

    internal var current by mutableStateOf<ToastEntry?>(null)
        private set
    private var idCounter = 0L

    suspend fun show(message: String, duration: SnackbarDuration = toastDurationFor(message)) {
        val id = ++idCounter
        current = ToastEntry(id, message, visible = true)
        delay(duration.toTimeoutMillis().milliseconds)
        if (current?.id == id) {
            current = current?.copy(visible = false)
        }
    }

    internal fun onDismissed(id: Long) {
        if (current?.id == id) current = null
    }
}

@Composable
fun ToastHost(state: ToastHostState, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.BottomCenter) {
        state.current?.let { entry ->
            key(entry.id) {
                val visibleState = remember { MutableTransitionState(false) }
                visibleState.targetState = entry.visible
                if (!visibleState.targetState && visibleState.isIdle) {
                    LaunchedEffect(entry.id) { state.onDismissed(entry.id) }
                }
                AnimatedVisibility(
                    visibleState = visibleState,
                    enter = fadeIn(ToastFadeIn) + scaleIn(ToastScaleIn, initialScale = ToastEdgeScale),
                    exit = fadeOut(ToastFadeOut) + scaleOut(ToastScaleOut, targetScale = ToastEdgeScale),
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    ToastPill(entry.message)
                }
            }
        }
    }
}

@Composable
private fun ToastPill(message: String) {
    val shape = RoundedCornerShape(ToastCornerRadius)
    Box(
        modifier = Modifier
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 16.dp)
            .widthIn(max = ToastMaxWidth)
            .dropShadow(
                shape = shape,
                shadow = Shadow(radius = 10.dp, color = Color.Black, alpha = 0.1f),
            )
            .squircleBackground(
                color = MiuixTheme.colorScheme.surfaceContainer,
                cornerRadius = ToastCornerRadius,
            )
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            color = MiuixTheme.colorScheme.onSurface,
            style = MiuixTheme.textStyles.body2.copy(
                fontSize = ToastTextSize,
                lineHeight = 20.sp,
                fontWeight = ToastFontWeight,
            ),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun toastDurationFor(message: String): SnackbarDuration =
    SnackbarDuration.Custom((1200L + 60L * message.length).coerceIn(1200L, 3000L))

private fun SnackbarDuration.toTimeoutMillis(): Long = when (this) {
    SnackbarDuration.Indefinite -> Long.MAX_VALUE
    SnackbarDuration.Long -> 10_000L
    SnackbarDuration.Short -> 4_000L
    is SnackbarDuration.Custom -> durationMillis
}

private const val ToastEdgeScale = 0.85f
private val ToastScaleIn = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
)
private val ToastFadeIn = tween<Float>(durationMillis = 150, easing = LinearOutSlowInEasing)
private val ToastScaleOut = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMedium,
)
private val ToastFadeOut = tween<Float>(durationMillis = 130, easing = FastOutLinearInEasing)
private val ToastCornerRadius = 16.dp
private val ToastTextSize = 15.sp
private val ToastFontWeight = FontWeight.Medium
private val ToastMaxWidth = 320.dp
