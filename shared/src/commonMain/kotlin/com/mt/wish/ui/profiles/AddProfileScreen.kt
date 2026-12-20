package com.mt.wish.ui.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.Game
import com.mt.wish.ui.components.Footnote
import com.mt.wish.ui.components.FormFieldArea
import com.mt.wish.ui.components.FormFieldCard
import com.mt.wish.ui.components.pageScrollBar
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Add-account entry: scans the 米游社 QR (or reuses a logged-in account), then pushes the role
 * picker route so the user checks the roles to add instead of importing every game.
 */
@Composable
fun AddProfileScreen(
    repository: WishRepository,
    contentPadding: PaddingValues,
    pageBackdrop: Backdrop,
    onOpenRoleSelect: (PendingAccountLogin) -> Unit,
) {
    val profiles by repository.profiles.collectAsState()
    val loggedInAccounts = remember(profiles) {
        profiles
            .filter { it.cookie.isNotBlank() }
            .groupBy { it.cookie }
            .values
            .map { group ->
                val first = group.first()
                LoggedInAccount(
                    cookie = first.cookie,
                    deviceId = first.deviceId,
                    deviceFingerprint = first.deviceFingerprint,
                    label = first.name.ifBlank { first.uid },
                )
            }
    }
    val deviceId = remember(repository) { repository.deviceId() }

    QrLoginScreen(
        game = Game.GENSHIN,
        deviceId = deviceId,
        contentPadding = contentPadding,
        showHeader = true,
        showCancelButton = false,
        dialogBackdrop = pageBackdrop,
        topContent = if (loggedInAccounts.isEmpty()) {
            null
        } else {
            {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Footnote(
                        text = "已登录的米游社账号",
                        listHorizontalPadding = 16.dp,
                    )
                    GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            loggedInAccounts.forEach { account ->
                                ArrowPreference(
                                    title = "使用 ${account.label} 继续",
                                    summary = "点击选择角色",
                                    onClick = {
                                        onOpenRoleSelect(
                                            PendingAccountLogin(
                                                cookie = account.cookie,
                                                deviceId = account.deviceId.ifBlank { deviceId },
                                                deviceFingerprint = account.deviceFingerprint,
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    }
                    Footnote(
                        text = "或使用其他账号扫码登录",
                        listHorizontalPadding = 16.dp,
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        },
        onSuccess = { cookie, fingerprint ->
            onOpenRoleSelect(
                PendingAccountLogin(
                    cookie = cookie,
                    deviceId = deviceId,
                    deviceFingerprint = fingerprint,
                ),
            )
        },
        onClose = {},
    )
}

private data class LoggedInAccount(
    val cookie: String,
    val deviceId: String,
    val deviceFingerprint: String,
    val label: String,
)

/**
 * Advanced account entry: manual Cookie login, reached from the QR page's top-right menu. The
 * role picker route performs the fetch and selection.
 */
@Composable
fun AdvancedOptionsScreen(
    repository: WishRepository,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onOpenRoleSelect: (PendingAccountLogin) -> Unit,
) {
    val cookieState = rememberTextFieldState(initialText = "")
    val cookieText = cookieState.text.toString().trim()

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
        item(key = "cookie-note") {
            Footnote(
                text = "扫码不可用时使用。Cookie 仅保存在本机，请勿分享给他人。",
                listHorizontalPadding = 16.dp,
            )
        }
        item(key = "cookie-action") {
            Button(
                onClick = {
                    onOpenRoleSelect(
                        PendingAccountLogin(
                            cookie = cookieText,
                            deviceId = repository.deviceId(),
                            deviceFingerprint = "",
                        ),
                    )
                },
                enabled = cookieText.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("选择角色")
            }
        }
    }
}
