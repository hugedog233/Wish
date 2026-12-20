package com.mt.wish.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.mt.wish.data.update.AppUpdateInfo
import com.mt.wish.data.update.UpdatePlatform
import com.mt.wish.data.update.currentUpdatePlatform
import com.mt.wish.ui.components.RetainedDialogState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Shared update prompt used by automatic checks, notification taps and the update settings page.
 * Content is retained through Miuix's exit animation via [RetainedDialogState].
 */
@Composable
fun UpdatePromptDialog(
    manager: UpdateManager,
    backdrop: Backdrop,
) {
    val state by manager.state.collectAsState()
    val retained = remember { RetainedDialogState<AppUpdateInfo>() }
    val prompt = state.prompt
    LaunchedEffect(prompt) {
        if (prompt != null) retained.show(prompt) else retained.dismiss()
    }
    val uriHandler = LocalUriHandler.current
    var urlError by remember { mutableStateOf<String?>(null) }

    fun openUrl(url: String) {
        if (runCatching { uriHandler.openUri(url) }.isSuccess) {
            urlError = null
            manager.dismissPrompt()
        } else {
            urlError = "无法打开浏览器，请手动访问：\n$url"
        }
    }

    GlassDialog(
        show = retained.visible,
        onDismissRequest = { if (!state.installing) manager.dismissPrompt() },
        onDismissFinished = retained::onDismissFinished,
        backdrop = backdrop,
        title = retained.content?.let { info ->
            if (info.isPreRelease) {
                "发现新版本 v${info.versionName}（测试版）"
            } else {
                "发现新版本 v${info.versionName}"
            }
        },
        summary = retained.content?.publishedAt?.takeIf { it.isNotBlank() }?.let { "发布时间 $it" },
    ) {
        val info = retained.content
        if (info != null) {
        val canInstallInApp = manager.platform.supportsInAppInstall && info.downloadUrls.isNotEmpty()
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (info.changelog.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    ChangelogMarkdownView(markdown = info.changelog)
                }
            } else {
                Text(
                    text = if (canInstallInApp) "发现新版本，是否下载并安装？" else "发现新版本，是否前往下载？",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (state.installing) {
                val percent = state.progress?.let { " ${(it * 100).toInt()}%" }.orEmpty()
                Text(
                    text = "正在下载更新…$percent",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            (state.installError ?: urlError)?.let { message ->
                Text(
                    text = message,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (!state.installing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassDialogButton(
                        onClick = {
                            urlError = null
                            manager.dismissPrompt()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("稍后", style = MiuixTheme.textStyles.button)
                    }
                    val useInstaller = canInstallInApp && state.installError == null && urlError == null
                    GlassDialogButton(
                        onClick = {
                            when {
                                useInstaller -> manager.install(info)
                                manager.platform.supportsInAppInstall -> openUrl(info.releaseUrl)
                                else -> {
                                    val url = if (currentUpdatePlatform() == UpdatePlatform.IOS) {
                                        info.releaseUrl
                                    } else {
                                        info.downloadUrls.firstOrNull() ?: info.releaseUrl
                                    }
                                    openUrl(url)
                                }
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
    }
}
