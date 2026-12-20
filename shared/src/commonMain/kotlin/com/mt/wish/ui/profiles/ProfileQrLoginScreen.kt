package com.mt.wish.ui.profiles

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.Game
import com.mt.wish.ui.components.TrackPageOverlay
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlinx.coroutines.launch

/**
 * Navigation-hosted QR page for updating an existing profile's login credentials. Only the
 * profile's current game + UID role is accepted; other profiles are untouched.
 */
@Composable
fun ProfileQrLoginScreen(
    repository: WishRepository,
    profileId: String,
    contentPadding: PaddingValues,
    pageBackdrop: Backdrop,
    onDone: () -> Unit,
) {
    val profiles by repository.profiles.collectAsState()
    val profile = remember(profileId, profiles) { profiles.firstOrNull { it.id == profileId } }
    val deviceId = remember(repository) { repository.deviceId() }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    TrackPageOverlay(error != null)

    QrLoginScreen(
        game = profile?.game ?: Game.GENSHIN,
        deviceId = deviceId,
        contentPadding = contentPadding,
        showHeader = false,
        showCancelButton = false,
        externalError = error,
        onExternalErrorDismiss = { error = null },
        dialogBackdrop = pageBackdrop,
        onSuccess = { cookie, fingerprint ->
            val target = profile
            if (target == null) {
                error = "找不到要更新的角色，请返回后重试"
            } else if (!saving) {
                saving = true
                scope.launch {
                    runCatching {
                        repository.reloginProfile(
                            profile = target,
                            cookie = cookie,
                            deviceId = deviceId,
                            deviceFingerprint = fingerprint,
                        )
                    }.onSuccess {
                        saving = false
                        onDone()
                    }.onFailure { failure ->
                        saving = false
                        error = failure.message ?: "登录失败"
                    }
                }
            }
        },
        onClose = {},
    )
}
