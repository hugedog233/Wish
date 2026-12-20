package com.mt.wish.ui.about

import com.mt.wish.ui.components.RetainedDialogState
import com.mt.wish.ui.components.pageScrollBar
import com.mt.wish.ui.components.TrackPageOverlay
import com.mt.wish.ui.UpdateInstallResult
import com.mt.wish.ui.components.WishCheckboxPreference
import com.mt.wish.ui.rememberUpdatePlatformActions
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.mt.wish.data.update.AppUpdateApi
import com.mt.wish.data.update.AppUpdateCheckResult
import com.mt.wish.data.update.AppUpdateConfig
import com.mt.wish.data.update.AppUpdateInfo
import com.mt.wish.data.update.UpdatePlatform
import com.mt.wish.data.update.currentUpdatePlatform
import com.mt.wish.resources.Res
import com.mt.wish.resources.wish_logo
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

private sealed interface UpdateDialogState {
    data class Available(val info: AppUpdateInfo) : UpdateDialogState
    data class Message(val title: String, val message: String) : UpdateDialogState
}

@Composable
fun AboutScreen(
    appVersion: String,
    listState: LazyListState,
    contentPadding: PaddingValues,
    pageBackdrop: Backdrop,
    onOpenUserAgreement: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenLicenses: () -> Unit,
    onWithdrawConsent: (Boolean) -> Unit,
) {
    val api = remember { AppUpdateApi() }
    DisposableEffect(api) {
        onDispose { api.close() }
    }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val updatePlatform = rememberUpdatePlatformActions()
    var checkingUpdate by remember { mutableStateOf(false) }
    val updateDialogState = remember { RetainedDialogState<UpdateDialogState>() }
    var installingUpdate by remember { mutableStateOf(false) }
    var installProgress by remember { mutableStateOf<Float?>(null) }
    var installError by remember { mutableStateOf<String?>(null) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var pendingWithdrawClearData by remember { mutableStateOf<Boolean?>(null) }
    var clearLocalDataOnWithdraw by remember { mutableStateOf(false) }
    TrackPageOverlay(updateDialogState.visible || showWithdrawDialog)

    fun openUrl(url: String) {
        if (runCatching { uriHandler.openUri(url) }.isSuccess) {
            updateDialogState.dismiss()
        } else {
            updateDialogState.show(
                UpdateDialogState.Message(
                    title = "无法打开浏览器",
                    message = "请手动访问：\n$url",
                ),
            )
        }
    }

    fun openRelease(info: AppUpdateInfo) = openUrl(info.releaseUrl)

    fun openDownload(info: AppUpdateInfo) {
        val url = if (currentUpdatePlatform() == UpdatePlatform.IOS) {
            info.releaseUrl
        } else {
            info.downloadUrls.firstOrNull() ?: info.releaseUrl
        }
        openUrl(url)
    }

    fun startInstall(info: AppUpdateInfo) {
        if (installingUpdate) return
        installingUpdate = true
        installProgress = null
        installError = null
        scope.launch {
            val result = updatePlatform.downloadAndInstall(
                downloadUrls = info.downloadUrls,
                versionName = info.versionName,
                versionCode = info.versionCode,
                onProgress = { progress -> installProgress = progress },
            )
            when (result) {
                UpdateInstallResult.Started -> {
                    installProgress = null
                    updateDialogState.dismiss()
                }
                is UpdateInstallResult.Failed -> {
                    installingUpdate = false
                    installProgress = null
                    installError = result.message
                }
            }
        }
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
                    title = if (checkingUpdate) "正在检查更新…" else "检查更新",
                    enabled = !checkingUpdate,
                    onClick = {
                        if (!checkingUpdate) {
                            checkingUpdate = true
                            scope.launch {
                                val result = api.checkForUpdate(appVersion)
                                checkingUpdate = false
                                val dialog = when (result) {
                                    is AppUpdateCheckResult.Available -> {
                                        installingUpdate = false
                                        installProgress = null
                                        installError = null
                                        UpdateDialogState.Available(result.info)
                                    }
                                    AppUpdateCheckResult.UpToDate -> UpdateDialogState.Message(
                                        title = "已是最新版本",
                                        message = "当前版本 $appVersion 已经是最新版本。",
                                    )
                                    is AppUpdateCheckResult.Failed -> UpdateDialogState.Message(
                                        title = "检查更新失败",
                                        message = result.message,
                                    )
                                }
                                updateDialogState.show(dialog)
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

    val dialog = updateDialogState.content
    val available = dialog as? UpdateDialogState.Available
    GlassDialog(
        show = updateDialogState.visible,
        onDismissRequest = { if (!installingUpdate) updateDialogState.dismiss() },
        onDismissFinished = {
            updateDialogState.onDismissFinished()
            if (!updateDialogState.visible) {
                installingUpdate = false
                installProgress = null
                installError = null
            }
        },
        backdrop = pageBackdrop,
        title = when (dialog) {
            is UpdateDialogState.Available -> "发现新版本 ${dialog.info.versionName}"
            is UpdateDialogState.Message -> dialog.title
            null -> null
        },
        summary = available?.info?.publishedAt?.takeIf { it.isNotBlank() }?.let { "发布时间 $it" },
    ) {
        when (dialog) {
            is UpdateDialogState.Available -> {
                val info = dialog.info
                val canInstallInApp = updatePlatform.supportsInAppInstall && info.downloadUrls.isNotEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (info.changelog.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            Text(
                                text = info.changelog,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    } else {
                        Text(
                            text = if (canInstallInApp) "发现新版本，是否下载并安装？" else "发现新版本，是否前往下载？",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (installingUpdate) {
                        val percent = installProgress?.let { " ${(it * 100).toInt()}%" }.orEmpty()
                        Text(
                            text = "正在下载更新…$percent",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    installError?.let { message ->
                        Text(
                            text = message,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (!installingUpdate) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GlassDialogButton(
                                onClick = { updateDialogState.dismiss() },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("稍后", style = MiuixTheme.textStyles.button)
                            }
                            val useInstaller = canInstallInApp && installError == null
                            GlassDialogButton(
                                onClick = {
                                    when {
                                        useInstaller -> startInstall(info)
                                        updatePlatform.supportsInAppInstall -> openRelease(info)
                                        else -> openDownload(info)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                role = GlassDialogButtonRole.Primary,
                            ) {
                                Text(
                                    text = when {
                                        useInstaller -> "下载并安装"
                                        canInstallInApp -> "前往发布页"
                                        else -> "前往下载"
                                    },
                                    style = MiuixTheme.textStyles.button,
                                )
                            }
                        }
                    }
                }
            }

            is UpdateDialogState.Message -> {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(text = dialog.message, style = MiuixTheme.textStyles.body1)
                    GlassDialogButton(
                        onClick = { updateDialogState.dismiss() },
                        modifier = Modifier.fillMaxWidth(),
                        role = GlassDialogButtonRole.Primary,
                    ) {
                        Text("知道了", style = MiuixTheme.textStyles.button)
                    }
                }
            }

            null -> Unit
        }
    }
}
