package com.mt.wish.ui.about

import com.mt.wish.ui.components.DialogMessage
import com.mt.wish.ui.components.RetainedDialogState
import com.mt.wish.ui.components.pageScrollBar
import com.mt.wish.ui.components.TrackPageOverlay
import com.mt.wish.ui.components.WishCheckboxPreference
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mt.wish.data.update.AppUpdateCheckResult
import com.mt.wish.data.update.AppUpdateConfig
import com.mt.wish.resources.Res
import com.mt.wish.resources.wish_logo
import com.mt.wish.ui.update.UpdateManager
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AboutScreen(
    appVersion: String,
    updateManager: UpdateManager,
    listState: LazyListState,
    contentPadding: PaddingValues,
    pageBackdrop: Backdrop,
    onOpenUserAgreement: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenLicenses: () -> Unit,
    onWithdrawConsent: (Boolean) -> Unit,
) {
    val updateState by updateManager.state.collectAsState()
    val scope = rememberCoroutineScope()
    val messageState = remember { RetainedDialogState<DialogMessage>() }
    val uriHandler = LocalUriHandler.current
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var pendingWithdrawClearData by remember { mutableStateOf<Boolean?>(null) }
    var clearLocalDataOnWithdraw by remember { mutableStateOf(false) }
    TrackPageOverlay(showWithdrawDialog || messageState.visible)

    fun openUrl(url: String) {
        runCatching { uriHandler.openUri(url) }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "identity") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(Res.drawable.wish_logo),
                    contentDescription = "Wish",
                    modifier = Modifier.size(104.dp).clip(RoundedCornerShape(26.dp)),
                )
                Spacer(Modifier.size(16.dp))
                Text("Wish", style = MiuixTheme.textStyles.title2)
                Spacer(Modifier.size(4.dp))
                Text(
                    text = "版本 $appVersion",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        item(key = "update") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                ArrowPreference(
                    title = if (updateState.checking) "正在检查更新…" else "检查更新",
                    enabled = !updateState.checking,
                    onClick = {
                        if (!updateState.checking) {
                            scope.launch {
                                when (val result = updateManager.check(force = true)) {
                                    is AppUpdateCheckResult.Available ->
                                        updateManager.showPrompt(result.info)
                                    AppUpdateCheckResult.UpToDate -> messageState.show(
                                        DialogMessage(
                                            title = "已是最新版本",
                                            message = "当前版本 $appVersion 已经是最新版本。",
                                        ),
                                    )
                                    is AppUpdateCheckResult.Failed -> messageState.show(
                                        DialogMessage(title = "检查更新失败", message = result.message),
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
        item(key = "legal") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                ArrowPreference(
                    title = "项目 GitHub",
                    onClick = { openUrl(AppUpdateConfig.PROJECT_URL) },
                )
                ArrowPreference(title = "用户协议", onClick = onOpenUserAgreement)
                ArrowPreference(title = "隐私政策", onClick = onOpenPrivacyPolicy)
                ArrowPreference(title = "开放源代码许可", onClick = onOpenLicenses)
                ArrowPreference(
                    title = "撤回同意",
                    onClick = {
                        clearLocalDataOnWithdraw = false
                        pendingWithdrawClearData = null
                        showWithdrawDialog = true
                    },
                )
            }
        }
        item(key = "download-warning") {
            Text(
                text = "风险提示：请仅从本项目的官方 GitHub / Gitee 仓库或官方发布渠道获取安装包。任何从其他非官方仓库、第三方渠道下载、二次打包或修改的版本均与本项目无关，可能包含恶意代码或导致账号凭据泄露；请自行做好来源审查，注意防范盗号风险。",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }

    GlassDialog(
        show = messageState.visible,
        onDismissRequest = messageState::dismiss,
        onDismissFinished = messageState::onDismissFinished,
        backdrop = pageBackdrop,
        title = messageState.content?.title ?: "提示",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(messageState.content?.message.orEmpty(), style = MiuixTheme.textStyles.body1)
            GlassDialogButton(
                onClick = messageState::dismiss,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("知道了", style = MiuixTheme.textStyles.button)
            }
        }
    }

    GlassDialog(
        show = showWithdrawDialog,
        onDismissRequest = { showWithdrawDialog = false },
        onDismissFinished = {
            if (!showWithdrawDialog) {
                clearLocalDataOnWithdraw = false
                val clearData = pendingWithdrawClearData
                pendingWithdrawClearData = null
                if (clearData != null) onWithdrawConsent(clearData)
            }
        },
        backdrop = pageBackdrop,
        title = "撤回同意？",
        summary = "撤回后需要重新同意《用户协议》和《隐私政策》才能继续使用 Wish。",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WishCheckboxPreference(
                title = "同时清除本地账号、抽卡记录与缓存",
                checked = clearLocalDataOnWithdraw,
                onCheckedChange = { clearLocalDataOnWithdraw = it },
                insideMargin = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = { showWithdrawDialog = false },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("取消", style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = {
                        pendingWithdrawClearData = clearLocalDataOnWithdraw
                        showWithdrawDialog = false
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Destructive,
                ) {
                    Text("撤回", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }

}
