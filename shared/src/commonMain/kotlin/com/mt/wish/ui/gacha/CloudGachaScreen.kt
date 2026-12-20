package com.mt.wish.ui.gacha

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mt.wish.data.model.Game
import com.mt.wish.data.net.CloudGacha
import com.mt.wish.ui.components.TrackPageOverlay
import com.mt.wish.ui.components.WishEmptyState
import com.mt.wish.ui.components.pageScrollBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Cloud-gaming page used to obtain a Genshin Impact or Star Rail wish-history link. The embedded
 * browser reports intercepted request URLs automatically; the top bar's 获取 action consumes the
 * detected link.
 */
@Composable
fun CloudGachaScreen(
    game: Game,
    uiState: GachaUiState,
    contentPadding: PaddingValues,
    pageBackdrop: Backdrop,
    onCaptureLink: (String) -> Unit,
) {
    var showNoLinkHint by remember { mutableStateOf(false) }
    var showDetectedDialog by remember { mutableStateOf(false) }
    var pendingCaptureLink by remember { mutableStateOf<String?>(null) }
    var promptedLink by remember { mutableStateOf<String?>(null) }
    val detected = uiState.cloudDetectedUrl
    val cloudUrl = remember(game) { CloudGacha.cloudUrl(game) }
    val cloudName = when (game) {
        Game.GENSHIN -> "云·原神"
        Game.STAR_RAIL -> "云·星穹铁道"
        Game.ZENLESS -> "云·绝区零"
    }
    val noLinkHint = when (game) {
        Game.GENSHIN -> "请先在云·原神内进入祈愿页面，点击左下方「历史记录」打开抽卡历史；\n如果还没出现提示，可以多翻几页历史记录。"
        Game.STAR_RAIL -> "请先在云·星穹铁道内进入跃迁页面，点击左下方「查看详情」打开历史记录；\n如果还没出现提示，可以多翻几页历史记录。"
        Game.ZENLESS -> "请先进入抽卡历史记录页面；\n如果还没出现提示，可以多翻几页历史记录。"
    }

    LaunchedEffect(detected) {
        if (detected != null && detected != promptedLink) {
            promptedLink = detected
            pendingCaptureLink = null
            showDetectedDialog = true
        }
    }
    LaunchedEffect(uiState.cloudGetRequested) {
        if (uiState.cloudGetRequested) {
            uiState.cloudGetRequested = false
            if (uiState.cloudDetectedUrl == null) {
                showNoLinkHint = true
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            uiState.cloudDetectedUrl = null
            uiState.cloudGetRequested = false
        }
    }
    TrackPageOverlay(showNoLinkHint || showDetectedDialog)

    if (isCloudGachaSupported() && cloudUrl != null) {
        PlatformCloudGachaView(
            url = cloudUrl,
            onUrlDetected = { raw ->
                val link = CloudGacha.extractLink(raw)
                if (link != null && uiState.cloudDetectedUrl != link) {
                    uiState.cloudDetectedUrl = link
                }
            },
            modifier = Modifier.fillMaxSize().padding(contentPadding),
        )
    } else {
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
            overscrollEffect = null,
            contentPadding = contentPadding,
        ) {
            item(key = "unsupported") {
                WishEmptyState(
                    icon = MiuixIcons.Symbol.CloudFill.toImageVector(),
                    text = if (cloudUrl == null) "${cloudName}暂不支持云游戏获取链接" else "当前平台暂不支持云游戏获取链接",
                    modifier = Modifier.fillParentMaxSize(),
                )
            }
        }
    }

    GlassDialog(
        show = showDetectedDialog,
        onDismissRequest = { showDetectedDialog = false },
        onDismissFinished = {
            if (!showDetectedDialog) {
                val link = pendingCaptureLink
                pendingCaptureLink = null
                link?.let(onCaptureLink)
            }
        },
        backdrop = pageBackdrop,
        title = "已检测到抽卡链接",
        summary = "已自动探测到抽卡记录链接，是否立即使用？",
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassDialogButton(
                onClick = {
                    pendingCaptureLink = null
                    showDetectedDialog = false
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("继续浏览", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    pendingCaptureLink = detected
                    showDetectedDialog = false
                },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("使用链接", style = MiuixTheme.textStyles.button)
            }
        }
    }

    GlassDialog(
        show = showNoLinkHint,
        onDismissRequest = { showNoLinkHint = false },
        backdrop = pageBackdrop,
        title = "尚未检测到链接",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = noLinkHint,
                style = MiuixTheme.textStyles.body1,
            )
            GlassDialogButton(
                onClick = { showNoLinkHint = false },
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("知道了", style = MiuixTheme.textStyles.button)
            }
        }
    }
}
