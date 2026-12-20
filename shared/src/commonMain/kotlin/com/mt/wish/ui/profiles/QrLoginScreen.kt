package com.mt.wish.ui.profiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mt.wish.data.model.Game
import com.mt.wish.data.net.CookieComposer
import com.mt.wish.data.net.HttpClient
import com.mt.wish.data.net.MiHoYoPassportApi
import com.mt.wish.data.net.PassportTokenType
import com.mt.wish.data.net.QrLoginStatus
import com.mt.wish.platform.nowMillis
import com.mt.wish.ui.components.RetainedDialogState
import com.mt.wish.ui.components.ToastHost
import com.mt.wish.ui.components.ToastHostState
import com.mt.wish.ui.components.TrackPageOverlay
import com.mt.wish.ui.components.pageScrollBar
import com.mt.wish.ui.rememberQrPlatformActions
import io.github.alexzhirkevich.qrose.ImageFormat
import io.github.alexzhirkevich.qrose.options.QrBrush
import io.github.alexzhirkevich.qrose.options.QrOptions
import io.github.alexzhirkevich.qrose.options.solid
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import io.github.alexzhirkevich.qrose.toByteArray
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 米游社 App 扫码登录：生成二维码并轮询扫码状态；确认后用 `stoken` 走通行证 V2 换票取得
 * `ltoken_v2` / `cookie_token_v2`，最终拼成标准化 Cookie。
 */
@Composable
fun QrLoginScreen(
    game: Game,
    deviceId: String,
    contentPadding: PaddingValues,
    showHeader: Boolean = true,
    showCancelButton: Boolean = true,
    externalError: String? = null,
    onExternalErrorDismiss: () -> Unit = {},
    dialogBackdrop: Backdrop,
    topContent: @Composable (() -> Unit)? = null,
    onSuccess: (cookie: String, deviceFingerprint: String) -> Unit,
    onClose: () -> Unit,
) {
    val platformActions = rememberQrPlatformActions()
    val waitingHint = if (platformActions.supportsImageSave) "长按保存到相册" else "等待扫码…"
    var retryKey by remember { mutableIntStateOf(0) }
    var qrUrl by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("正在生成二维码…") }
    var loading by remember { mutableStateOf(true) }
    val manualChecks = remember { Channel<Unit>(Channel.CONFLATED) }
    val toastHostState = remember { ToastHostState() }
    val scope = rememberCoroutineScope()
    val showToast: (String) -> Unit = { message ->
        scope.launch { toastHostState.show(message) }
    }
    val dialogState = remember { RetainedDialogState<String>() }
    TrackPageOverlay(dialogState.visible)

    fun showError(message: String) {
        dialogState.show(message)
    }

    LaunchedEffect(externalError) {
        if (externalError != null) dialogState.show(externalError)
    }

    LaunchedEffect(game, deviceId, retryKey) {
        val http = HttpClient()
        val api = MiHoYoPassportApi(http)
        try {
            loading = true
            qrUrl = null
            status = "正在生成二维码…"
            val qr = api.createQrLogin(deviceId)
            qrUrl = qr.url
            status = waitingHint
            loading = false
            var pollImmediately = true
            while (isActive) {
                val manual = if (pollImmediately) {
                    pollImmediately = false
                    false
                } else {
                    withTimeoutOrNull(3_000L) { manualChecks.receive() } != null
                }
                if (manual) status = "正在检查扫码状态…"
                val result = runCatching { api.queryQrLoginStatus(deviceId, qr.ticket) }
                if (result.isFailure) {
                    showError(result.exceptionOrNull()?.message ?: "查询二维码状态失败")
                    status = ""
                    break
                }
                when (val qrStatus = result.getOrThrow()) {
                    is QrLoginStatus.Unscanned -> {
                        status = if (manual) "尚未检测到扫码，请先使用米游社 App 扫码" else waitingHint
                    }

                    is QrLoginStatus.Scanned -> status = "已扫码，请在米游社 App 中确认登录"
                    is QrLoginStatus.Confirmed -> {
                        status = "已确认，正在换取登录凭据…"
                        loading = true
                        val fingerprint = runCatching { api.getDeviceFingerprint(deviceId, game) }
                            .getOrDefault("")
                        val ltoken = api.exchangePassportToken(
                            stoken = qrStatus.stoken,
                            mid = qrStatus.mid,
                            target = PassportTokenType.LTOKEN,
                            deviceId = deviceId,
                            deviceFingerprint = fingerprint,
                        )
                        val cookieToken = api.exchangePassportToken(
                            stoken = qrStatus.stoken,
                            mid = qrStatus.mid,
                            target = PassportTokenType.COOKIE_TOKEN,
                            deviceId = deviceId,
                            deviceFingerprint = fingerprint,
                        )
                        val cookie = CookieComposer.composeMiyousheV2(
                            accountId = qrStatus.accountId,
                            mid = qrStatus.mid,
                            stoken = qrStatus.stoken,
                            ltokenV2 = ltoken.token,
                            cookieTokenV2 = cookieToken.token,
                            cookieTokenUid = cookieToken.uid ?: ltoken.uid ?: qrStatus.accountId,
                        )
                        loading = false
                        onSuccess(cookie, fingerprint)
                        return@LaunchedEffect
                    }
                }
            }
        } catch (e: Exception) {
            showError(e.message ?: "扫码登录失败")
            loading = false
        } finally {
            http.close()
        }
    }

    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .pageScrollBar(scrollState)
                .verticalScroll(scrollState)
                .padding(contentPadding)
                .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        topContent?.invoke()
        if (showHeader) {
            Text(
                text = "米游社扫码登录",
                style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Medium),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 18.dp),
            )
        }
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier.size(280.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val url = qrUrl
                    if (url != null) {
                        val painter = rememberQrCodePainter(
                            data = url,
                            options = QrOptions {
                                colors {
                                    dark = QrBrush.solid(Color.Black)
                                    light = QrBrush.solid(Color.White)
                                }
                                background {
                                    fill = SolidColor(Color.White)
                                }
                            },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White)
                                .padding(12.dp)
                                .pointerInput(url) {
                                    detectTapGestures(
                                        onLongPress = {
                                            if (!platformActions.supportsImageSave) return@detectTapGestures
                                            val bytes = runCatching {
                                                painter.toByteArray(800, 800, ImageFormat.PNG)
                                            }.getOrNull()
                                            if (bytes == null) {
                                                showToast("保存到相册失败")
                                            } else {
                                                platformActions.saveImageToGallery(
                                                    pngBytes = bytes,
                                                    fileName = "wish_miyoushe_qr_${nowMillis()}.png",
                                                ) { ok ->
                                                    showToast(if (ok) "已保存到相册" else "保存到相册失败")
                                                }
                                            }
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painter,
                                contentDescription = "米游社登录二维码",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else if (loading) {
                        CircularProgressIndicator()
                    } else {
                        Text(
                            "二维码不可用",
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                    }
                }
                when {
                    loading && qrUrl != null -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), size = 18.dp, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(status, style = MiuixTheme.textStyles.footnote1)
                        }
                    }

                    status.isNotBlank() -> {
                        Text(
                            status,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        Button(
            onClick = { retryKey += 1 },
            enabled = !loading,
            colors = ButtonDefaults.buttonColorsPrimary(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("重新生成二维码")
        }
        TextButton(
            text = "我已扫描",
            onClick = { manualChecks.trySend(Unit) },
            enabled = qrUrl != null && !loading,
            modifier = Modifier.fillMaxWidth(),
        )
        if (platformActions.supportsOpenMiyoushe) {
            TextButton(
                text = "跳转到米游社",
                onClick = {
                    if (!platformActions.openMiyoushe()) {
                        showToast("未安装米游社 App")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (showCancelButton) {
            TextButton(
                text = "取消",
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        }
        ToastHost(
            state = toastHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(contentPadding),
        )
    }
    val dismissDialog: () -> Unit = {
        onExternalErrorDismiss()
        dialogState.dismiss()
    }
    GlassDialog(
        show = dialogState.visible,
        onDismissRequest = dismissDialog,
        onDismissFinished = dialogState::onDismissFinished,
        backdrop = dialogBackdrop,
        title = "提示",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = dialogState.content.orEmpty(),
                style = MiuixTheme.textStyles.body1,
            )
            GlassDialogButton(
                onClick = dismissDialog,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("知道了", style = MiuixTheme.textStyles.button)
            }
        }
    }
}
