package com.mt.wish.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Photos.PHAssetChangeRequest
import platform.Photos.PHPhotoLibrary
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

@Composable
actual fun rememberQrPlatformActions(): QrPlatformActions = remember {
    object : QrPlatformActions {
        override val supportsImageSave: Boolean = true
        override val supportsOpenMiyoushe: Boolean = true

        override fun saveImageToGallery(pngBytes: ByteArray, fileName: String, onResult: (Boolean) -> Unit) {
            val image = UIImage.imageWithData(pngBytes.toNSData())
            if (image == null) {
                onResult(false)
                return
            }
            PHPhotoLibrary.sharedPhotoLibrary().performChanges(
                changeBlock = {
                    PHAssetChangeRequest.creationRequestForAssetFromImage(image)
                },
                completionHandler = { success, _ ->
                    dispatch_async(dispatch_get_main_queue()) {
                        onResult(success)
                    }
                },
            )
        }

        override fun openMiyoushe(): Boolean {
            val application = UIApplication.sharedApplication
            val appUrl = NSURL.URLWithString("mihoyobbs://me")
            if (appUrl != null && application.canOpenURL(appUrl)) {
                application.openURL(
                    url = appUrl,
                    options = emptyMap<Any?, Any>(),
                    completionHandler = null,
                )
                return true
            }
            val storeUrl = NSURL.URLWithString("https://apps.apple.com/cn/app/id1470182559") ?: return false
            application.openURL(
                url = storeUrl,
                options = emptyMap<Any?, Any>(),
                completionHandler = null,
            )
            return true
        }
    }
}

@Composable
actual fun rememberUpdatePlatformActions(): UpdatePlatformActions = remember {
    object : UpdatePlatformActions {
        override val supportsInAppInstall: Boolean = false

        override suspend fun downloadAndInstall(
            downloadUrls: List<String>,
            versionName: String,
            versionCode: Int,
            onProgress: (Float?) -> Unit,
        ): UpdateInstallResult = UpdateInstallResult.Failed("当前平台不支持应用内安装，请前往发布页下载。")
    }
}

@Composable
actual fun rememberAppExitAction(): () -> Unit = remember {
    { platform.posix.exit(0) }
}

@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toNSData(): NSData =
    if (isEmpty()) {
        NSData()
    } else {
        usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
        }
    }
