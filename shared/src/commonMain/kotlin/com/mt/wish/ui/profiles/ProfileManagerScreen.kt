package com.mt.wish.ui.profiles

import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.Profile
import com.mt.wish.ui.components.RemoteImageState
import com.mt.wish.ui.components.WishEmptyState
import com.mt.wish.ui.components.rememberRemoteImageState
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Profile as ProfileIcon
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ProfileManagerScreen(
    repository: WishRepository,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onEdit: (String?) -> Unit,
) {
    val profiles by repository.profiles.collectAsState()

    LaunchedEffect(profiles.map { Triple(it.id, it.avatarUrl, it.cookie.isNotBlank()) }) {
        profiles
            .filter { it.cookie.isNotBlank() && it.avatarUrl.isBlank() }
            .forEach(repository::refreshProfileAvatar)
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (profiles.isEmpty()) {
            item(key = "empty") {
                WishEmptyState(
                    icon = MiuixIcons.Symbol.ProfileIcon.toImageVector(),
                    text = "还没有账号",
                    hint = "点击右上角的添加按钮登录米游社账号，\n即可自动添加绑定角色",
                    modifier = Modifier.fillParentMaxSize(),
                )
            }
        } else {
            items(profiles.size, key = { index -> profiles[index].id }) { index ->
                val profile = profiles[index]
                ProfileRowCard(
                    profile = profile,
                    onClick = { onEdit(profile.id) },
                )
            }
        }
    }
}

@Composable
private fun ProfileRowCard(
    profile: Profile,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(profile = profile)
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = profile.name.ifBlank { profile.uid },
                    style = MiuixTheme.textStyles.body1,
                )
                Text(
                    text = "${profile.game.shortName}｜${profile.uid} · ${profile.serverLabel}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (profile.cookie.isBlank()) {
                    Text(
                        text = "未登录",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            Icon(
                imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(18.dp).padding(start = 4.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        }
    }
}

@Composable
private fun ProfileAvatar(profile: Profile) {
    val state = rememberRemoteImageState(profile.avatarUrl)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            is RemoteImageState.Loaded -> Image(
                bitmap = state.bitmap,
                contentDescription = profile.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )

            else -> Icon(
                imageVector = MiuixIcons.Symbol.ProfileIcon.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
