package com.mt.wish.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.darwin.NSObject
import platform.posix.memcpy

@Composable
actual fun rememberJsonFilePicker(): JsonFilePicker {
    val delegateHolder = remember { mutableStateOf<JsonPickerDelegate?>(null) }
    return remember {
        object : JsonFilePicker {
            override fun openJson(onResult: (String?) -> Unit) {
                val controller = topViewController()
                if (controller == null) {
                    onResult(null)
                    return
                }
                val delegate = JsonPickerDelegate { url ->
                    onResult(url?.let { readText(it) })
                }
                delegateHolder.value = delegate
                val picker = UIDocumentPickerViewController(
                    forOpeningContentTypes = listOf(UTTypeJSON),
                    asCopy = true,
                )
                picker.delegate = delegate
                controller.presentViewController(picker, animated = true, completion = null)
            }

            override fun saveJson(suggestedName: String, content: String, onResult: (Boolean) -> Unit) {
                val controller = topViewController()
                if (controller == null) {
                    onResult(false)
                    return
                }
                val path = NSTemporaryDirectory() + suggestedName
                if (!writeText(path, content)) {
                    onResult(false)
                    return
                }
                val delegate = JsonPickerDelegate { url -> onResult(url != null) }
                delegateHolder.value = delegate
                val picker = UIDocumentPickerViewController(
                    forExportingURLs = listOf(NSURL(fileURLWithPath = path)),
                    asCopy = true,
                )
                picker.delegate = delegate
                controller.presentViewController(picker, animated = true, completion = null)
            }
        }
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS has no system back button; the top bar provides the back control.
}

private class JsonPickerDelegate(
    private val onPicked: (NSURL?) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        onPicked(didPickDocumentsAtURLs.firstOrNull() as? NSURL)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        onPicked(null)
    }
}

private fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) {
        controller = controller.presentedViewController
    }
    return controller
}

@OptIn(ExperimentalForeignApi::class)
private fun readText(url: NSURL): String? {
    val path = url.path ?: return null
    val data = NSData.dataWithContentsOfFile(path) ?: return null
    val length = data.length.toInt()
    if (length <= 0) return ""
    val bytes = ByteArray(length)
    bytes.usePinned { pinned ->
        memcpy(pinned.addressOf(0), data.bytes, data.length)
    }
    return bytes.decodeToString()
}

@OptIn(ExperimentalForeignApi::class)
private fun writeText(path: String, content: String): Boolean {
    val bytes = content.encodeToByteArray()
    val data = if (bytes.isEmpty()) {
        NSData()
    } else {
        bytes.usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
        }
    }
    return data.writeToFile(path, atomically = true)
}
