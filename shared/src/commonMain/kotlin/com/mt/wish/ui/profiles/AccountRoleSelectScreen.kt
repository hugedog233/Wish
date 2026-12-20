package com.mt.wish.ui.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.FetchedAccount
import com.mt.wish.data.model.Game
import com.mt.wish.ui.components.RetainedDialogState
import com.mt.wish.ui.components.TrackPageOverlay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.launch

/** Credentials carried in memory from QR/Cookie login to the role picker route. */
data class PendingAccountLogin(
    val cookie: String,
    val deviceId: String,
    val deviceFingerprint: String,
)

private data class RoleDialog(val title: String, val message: String, val exitAfterDialog: Boolean)

/**
 * Navigation-hosted role picker: fetches the account's CN roles and adds the roles the user
 * checks. Lives on the app nav stack instead of swapping the add-account page in place.
 */
@Composable
fun AccountRoleSelectScreen(
    repository: WishRepository,
    pendingLogin: PendingAccountLogin?,
    contentPadding: PaddingValues,
    pageBackdrop: Backdrop,
    backLabel: String,
    onBack: () -> Unit,
    onAdded: () -> Unit,
) {
    val profiles by repository.profiles.collectAsState()
    val existingKeys = remember(profiles) { profiles.map { it.game to it.uid }.toSet() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var roles by remember(pendingLogin) { mutableStateOf<List<FetchedAccount>?>(null) }
    var selectedKeys by remember(roles) {
        mutableStateOf<Set<Pair<Game, String>>>(emptySet())
    }
    var loading by remember(pendingLogin) { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    val dialogState = remember { RetainedDialogState<RoleDialog>() }
    TrackPageOverlay(dialogState.visible)

    fun showDialog(title: String, message: String, exitOnDismiss: Boolean = false) {
        dialogState.show(RoleDialog(title = title, message = message, exitAfterDialog = exitOnDismiss))
    }

    LaunchedEffect(pendingLogin) {
        val login = pendingLogin
        if (login == null) {
            loading = false
            showDialog("提示", "登录信息已失效，请返回重试", exitOnDismiss = true)
            return@LaunchedEffect
        }
        loading = true
        runCatching {
            repository.fetchGameRoles(
                cookie = login.cookie,
                deviceId = login.deviceId,
                deviceFingerprint = login.deviceFingerprint,
            )
        }.onSuccess { fetched ->
            loading = false
            if (fetched.isEmpty()) {
                showDialog("提示", "该米游社账号下没有找到国服游戏角色", exitOnDismiss = true)
            } else {
                roles = fetched
            }
        }.onFailure { failure ->
            loading = false
            showDialog("获取角色失败", failure.message ?: "请重试", exitOnDismiss = true)
        }
    }

    fun dismissDialog() {
        dialogState.dismiss()
    }

    val fetched = roles
    when {
        loading || saving -> RoleLoadingScreen(
            message = if (loading) "正在获取角色列表…" else "正在添加角色…",
            contentPadding = contentPadding,
        )

        fetched != null -> RoleSelectionScreen(
            roles = fetched,
            existingKeys = existingKeys,
            selectedKeys = selectedKeys,
            listState = listState,
            contentPadding = contentPadding,
            backLabel = backLabel,
            enabled = !saving,
            onToggle = { role ->
                val key = role.game to role.uid
                selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
            },
            onAddSelected = {
                val login = pendingLogin
                val selected = fetched.filter { (it.game to it.uid) in selectedKeys }
                if (login != null && selected.isNotEmpty() && !saving) {
                    saving = true
                    scope.launch {
                        runCatching {
                            repository.addProfilesFromRoles(
                                roles = selected,
                                cookie = login.cookie,
                                deviceId = login.deviceId,
                            )
                        }.onSuccess {
                            onAdded()
                            saving = false
                        }.onFailure { failure ->
                            saving = false
                            showDialog("添加失败", failure.message ?: "请重试")
                        }
                    }
                }
            },
            onBack = onBack,
        )

        else -> Box(modifier = Modifier.fillMaxSize())
    }

    GlassDialog(
        show = dialogState.visible,
        onDismissRequest = ::dismissDialog,
        onDismissFinished = {
            if (!dialogState.visible) {
                val exitAfterDialog = dialogState.content?.exitAfterDialog == true
                dialogState.onDismissFinished()
                if (exitAfterDialog) onBack()
            }
        },
        backdrop = pageBackdrop,
        title = dialogState.content?.title ?: "提示",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = dialogState.content?.message.orEmpty(),
                style = MiuixTheme.textStyles.body1,
            )
            GlassDialogButton(
                onClick = ::dismissDialog,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text(
                    if (dialogState.content?.exitAfterDialog == true) "返回" else "知道了",
                    style = MiuixTheme.textStyles.button,
                )
            }
        }
    }
}
