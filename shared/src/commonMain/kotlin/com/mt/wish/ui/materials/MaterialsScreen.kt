package com.mt.wish.ui.materials

import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mt.wish.data.model.GachaMeta
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.GiMaterial
import com.mt.wish.data.model.GiMaterials
import com.mt.wish.ui.gacha.GachaItemBadge
import com.mt.wish.ui.gacha.gachaItemDrawable
import org.jetbrains.compose.resources.painterResource
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MaterialsScreen(
    listState: LazyListState,
    contentPadding: PaddingValues,
    isWeapon: Boolean,
    selectedGroup: Int?,
) {
    val materials = remember(selectedGroup, isWeapon) {
        GiMaterials.filtered(selectedGroup, isWeapon).reversed()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(materials.size, key = { index -> materials[index].tag }) { index ->
            MaterialCard(material = materials[index])
        }
    }
}

@Composable
private fun MaterialCard(material: GiMaterial) {
    GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(vertical = 12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.padding(start = 12.dp).width(74.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                materialIcon(material.tag)?.let { icon ->
                    Image(
                        painter = painterResource(icon),
                        contentDescription = material.name,
                        modifier = Modifier.size(64.dp),
                    )
                }
                Text(
                    text = GiMaterials.shortGroupLabels[material.weekdayGroup],
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = material.name,
                        style = MiuixTheme.textStyles.body1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${material.costedBy.size} ${if (material.isWeapon) "把武器" else "名角色"}",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    material.costedBy.reversed().forEach { itemId ->
                        MaterialOwnerIcon(itemId = itemId, isWeapon = material.isWeapon)
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialOwnerIcon(itemId: String, isWeapon: Boolean) {
    val drawable = remember(itemId) { gachaItemDrawable(Game.GENSHIN, itemId) }
    val label = GachaMeta.localizedName(Game.GENSHIN, itemId)
    if (isWeapon) {
        Box(
            modifier = Modifier.size(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (drawable != null) {
                Image(
                    painter = painterResource(drawable),
                    contentDescription = label,
                    modifier = Modifier.size(44.dp),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text(
                    text = label?.take(1) ?: "?",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    } else {
        GachaItemBadge(
            game = Game.GENSHIN,
            itemId = itemId,
            rank = 5,
            size = 42.dp,
            contentDescription = label,
        )
    }
}
