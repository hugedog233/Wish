package com.mt.wish.ui.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.Game
import com.mt.wish.ui.components.DialogMessage
import com.mt.wish.ui.components.Footnote
import com.mt.wish.ui.components.FormFieldArea
import com.mt.wish.ui.components.FormFieldCard
import com.mt.wish.ui.components.FormFieldRow
import com.mt.wish.ui.components.RetainedDialogState
import com.mt.wish.ui.components.TrackPageOverlay
import com.mt.wish.ui.components.pageScrollBar
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.launch

/** Navigation-hosted advanced settings for an existing profile (manual Cookie + fingerprint). */
@Composable
fun ProfileEditAdvancedScreen(
    repository: WishRepository,
    profileId: String,
    listState: LazyListState,
    contentPadding: PaddingValues,
    pageBackdrop: Backdrop,
    onDone: () -> Unit,
) {
    val profiles by repository.profiles.collectAsState()
    val existing = remember(profileId, profiles) { profiles.firstOrNull { it.id == profileId } }
    val cookieState = rememberTextFieldState(initialText = existing?.cookie.orEmpty())
    val fingerprintState = rememberTextFieldState(initialText = existing?.deviceFingerprint.orEmpty())
    val game = existing?.game ?: Game.GENSHIN
    val deviceId = remember(existing?.deviceId, repository) {
        existing?.deviceId?.ifBlank { repository.deviceId() } ?: repository.deviceId()
    }
    val cookieText = cookieState.text.toString().trim()
    var loggingIn by remember { mutableStateOf(false) }
    var regenerating by remember { mutableStateOf(false) }
    val dialogState = remember { RetainedDialogState<DialogMessage>() }
    val scope = rememberCoroutineScope()
    TrackPageOverlay(dialogState.visible)

    fun showDialog(title: String, message: String) {
        dialogState.show(DialogMessage(title = title, message = message))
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
        item(key = "cookie") {
            FormFieldCard {
                FormFieldArea(
                    title = "个人 Cookie",
                    state = cookieState,
                    placeholder = "粘贴个人 Cookie",
                    minLines = 3,
                    maxLines = 6,
                )
            }
        }
        item(key = "fingerprint") {
            FormFieldCard {
                FormFieldRow(
                    title = "设备指纹",
                    state = fingerprintState,
                    placeholder = "自动生成",
                )
            }
        }
        item(key = "note") {
            Footnote(
                text = "Cookie 仅保存在本机，请勿分享给他人。设备指纹在登录时自动生成；如遇人机验证可重新生成。",
                listHorizontalPadding = 16.dp,
            )
        }
        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val target = existing
                        if (target == null) {
                            showDialog("登录失败", "找不到要更新的角色，请返回后重试")
                        } else if (!loggingIn) {
                            loggingIn = true
                            scope.launch {
                                runCatching {
                                    repository.reloginProfile(
                                        profile = target,
                                        cookie = cookieText,
                                        deviceId = deviceId,
                                        deviceFingerprint = fingerprintState.text.toString(),
                                    )
                                }.onSuccess {
                                    loggingIn = false
                                    onDone()
                                }.onFailure { failure ->
                                    loggingIn = false
                                    showDialog("登录失败", failure.message ?: "请重试")
                                }
                            }
                        }
                    },
                    enabled = cookieText.isNotEmpty() && !loggingIn,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (loggingIn) "正在更新登录凭据…" else "使用 Cookie 更新登录")
                }
                TextButton(
                    text = if (regenerating) "正在生成设备指纹…" else "重新生成设备指纹",
                    onClick = {
                        if (!regenerating && !loggingIn) {
                            regenerating = true
                            scope.launch {
                                runCatching {
                                    repository.regenerateDeviceFingerprint(deviceId, game)
                                }.onSuccess { fingerprint ->
                                    fingerprintState.setTextAndPlaceCursorAtEnd(fingerprint)
                                    existing?.let { target ->
                                        repository.saveProfile(target.copy(deviceFingerprint = fingerprint).normalized())
                                    }
                                    regenerating = false
                                }.onFailure { failure ->
                                    regenerating = false
                                    showDialog("生成失败", failure.message ?: "生成设备指纹失败")
                                }
                            }
                        }
                    },
                    enabled = !regenerating && !loggingIn,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    GlassDialog(
        show = dialogState.visible,
        onDismissRequest = dialogState::dismiss,
        onDismissFinished = dialogState::onDismissFinished,
        backdrop = pageBackdrop,
        title = dialogState.content?.title ?: "提示",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(dialogState.content?.message.orEmpty(), style = MiuixTheme.textStyles.body1)
            GlassDialogButton(
                onClick = dialogState::dismiss,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("知道了", style = MiuixTheme.textStyles.button)
            }
        }
    }
}
