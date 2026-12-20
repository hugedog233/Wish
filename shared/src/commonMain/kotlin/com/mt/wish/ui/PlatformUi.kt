package com.mt.wish.ui

import androidx.compose.runtime.Composable
import com.mt.wish.data.update.AppUpdateInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Cross-platform JSON document picker used by gacha import/export. */
interface JsonFilePicker {
    fun openJson(onResult: (String?) -> Unit)
    fun saveJson(suggestedName: String, content: String, onResult: (Boolean) -> Unit)
}

@Composable
expect fun rememberJsonFilePicker(): JsonFilePicker

interface QrPlatformActions {
    val supportsImageSave: Boolean
    val supportsOpenMiyoushe: Boolean
    fun saveImageToGallery(pngBytes: ByteArray, fileName: String, onResult: (Boolean) -> Unit)
    fun openMiyoushe(): Boolean
}

@Composable
expect fun rememberQrPlatformActions(): QrPlatformActions

sealed interface UpdateInstallResult {
    data object Started : UpdateInstallResult
    data class Failed(val message: String) : UpdateInstallResult
}

/** Platform update handoff: Android downloads, verifies and launches the APK installer. */
interface UpdatePlatformActions {
    val supportsInAppInstall: Boolean

    /** Whether the platform schedules periodic background update checks. */
    val supportsBackgroundUpdateCheck: Boolean get() = false

    /** Emits when the user taps an update notification that should open the prompt. */
    val updateOpenRequests: Flow<Unit> get() = emptyFlow()

    fun scheduleBackgroundUpdateCheck(enabled: Boolean, consentGranted: Boolean) {}

    fun notifyUpdateAvailable(info: AppUpdateInfo) {}

    fun cancelUpdateAvailableNotification() {}

    fun requestUpdateNotificationPermission() {}

    suspend fun downloadAndInstall(
        downloadUrls: List<String>,
        versionName: String,
        versionCode: Int,
        onProgress: (Float?) -> Unit,
    ): UpdateInstallResult
}

@Composable
expect fun rememberUpdatePlatformActions(): UpdatePlatformActions

/** Closes the app, used by the non-dismissable consent gate's 关闭 button. */
@Composable
expect fun rememberAppExitAction(): () -> Unit

@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
