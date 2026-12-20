package com.mt.wish.ui.gacha

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mt.wish.data.model.GachaRecord
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.gachaItemKind
import com.mt.wish.data.model.GachaItemKind
import com.mt.wish.resources.Res
import com.mt.wish.resources.allDrawableResources
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val drawableMap by lazy { Res.allDrawableResources }

private fun findGachaDrawable(key: String): DrawableResource? {
    drawableMap[key]?.let { return it }
    if (key.startsWith("gi_character_") || key.startsWith("hsr_character_")) {
        val prefix = "${key}_"
        val match = drawableMap.keys.firstOrNull { it.startsWith(prefix) } ?: return null
        return drawableMap[match]
    }
    return null
}

fun gachaItemDrawable(game: Game, itemId: String): DrawableResource? {
    if (itemId.isBlank()) return null
    val key = when (game) {
        Game.GENSHIN -> when (gachaItemKind(game, itemId)) {
            GachaItemKind.CHARACTER -> "gi_character_$itemId"
            GachaItemKind.WEAPON -> "gi_weapon_$itemId"
            else -> return null
        }

        Game.STAR_RAIL -> when (gachaItemKind(game, itemId)) {
            GachaItemKind.CHARACTER -> "hsr_character_$itemId"
            GachaItemKind.WEAPON -> "hsr_light_cone_$itemId"
            else -> return null
        }

        Game.ZENLESS -> return null
    }
    return findGachaDrawable(key)
}

fun appraiserDrawable(game: Game, level: Int): DrawableResource? {
    val prefix = when (game) {
        Game.GENSHIN -> "gi"
        Game.STAR_RAIL -> "hsr"
        Game.ZENLESS -> return null
    }
    return drawableMap["${prefix}_appraiser_$level"]
}

@Composable
fun isGachaDarkTheme(): Boolean = when (MiuixTheme.colorSchemeMode) {
    ColorSchemeMode.Dark -> true
    ColorSchemeMode.Light -> false
    else -> isSystemInDarkTheme()
}

@Composable
fun rankBadgeColor(@Suppress("UNUSED_PARAMETER") rank: Int): Color =
    if (isGachaDarkTheme()) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)

@Composable
fun GachaItemBadge(
    game: Game,
    itemId: String,
    rank: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val drawable = remember(game, itemId) { gachaItemDrawable(game, itemId) }
    val background = rankBadgeColor(rank)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (drawable != null) {
            Image(
                painter = painterResource(drawable),
                contentDescription = contentDescription,
                modifier = Modifier.size(size),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = if (itemId.isBlank()) "?" else itemId.takeLast(1),
                color = MiuixTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.38f).coerceAtLeast(10f).sp,
            )
        }
    }
}

@Composable
fun GachaAppraiserIcon(
    game: Game,
    level: Int,
    size: Dp,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val drawable = remember(game, level) { appraiserDrawable(game, level) } ?: return
    Image(
        painter = painterResource(drawable),
        contentDescription = null,
        modifier = modifier
            .size(size)
            .graphicsLayer { alpha = if (selected) 1f else 0.25f },
        contentScale = ContentScale.Fit,
    )
}
