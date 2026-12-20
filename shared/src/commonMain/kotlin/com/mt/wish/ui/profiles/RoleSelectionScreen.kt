package com.mt.wish.ui.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mt.wish.data.model.FetchedAccount
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.Servers
import com.mt.wish.ui.components.WishCheckboxPreference
import com.mt.wish.ui.components.pageScrollBar
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Full-page loading state used while fetching or saving a selected role (no inline progress row). */
@Composable
internal fun RoleLoadingScreen(
    message: String,
    contentPadding: PaddingValues,
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator()
            Text(
                text = message,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

/** Lists the 米游社 account's CN roles so the user can check multiple roles to add. */
@Composable
internal fun RoleSelectionScreen(
    roles: List<FetchedAccount>,
    existingKeys: Set<Pair<Game, String>>,
    selectedKeys: Set<Pair<Game, String>>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    backLabel: String,
    enabled: Boolean = true,
    onToggle: (FetchedAccount) -> Unit,
    onAddSelected: () -> Unit,
    onBack: () -> Unit,
) {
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "roles") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    roles.forEach { role ->
                        val key = role.game to role.uid
                        val alreadyAdded = key in existingKeys
                        WishCheckboxPreference(
                            title = role.nickname.ifBlank { role.uid },
                            summary = buildString {
                                append("${role.game.shortName}｜${role.uid} · ${Servers.label(role.game, role.server)}")
                                if (alreadyAdded) append(" · 已添加")
                            },
                            checked = key in selectedKeys,
                            onCheckedChange = if (alreadyAdded) {
                                null
                            } else {
                                { _: Boolean -> onToggle(role) }
                            },
                            enabled = enabled && !alreadyAdded,
                        )
                    }
                }
            }
        }
        item(key = "add") {
            Button(
                onClick = onAddSelected,
                enabled = enabled && selectedKeys.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("添加所选角色")
            }
        }
        item(key = "back") {
            TextButton(
                text = backLabel,
                onClick = onBack,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
