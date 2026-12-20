package com.mt.wish.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.basic.Text
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

@Composable
actual fun rememberJsonFilePicker(): JsonFilePicker = remember {
    object : JsonFilePicker {
        override fun openJson(onResult: (String?) -> Unit) {
            // AWT FileDialog maps to the native macOS/Windows/Linux file chooser.
            val dialog = FileDialog(null as Frame?, "导入抽卡记录（UIGF / SRGF / GIGF）", FileDialog.LOAD)
            dialog.isVisible = true
            val name = dialog.file
            val dir = dialog.directory
            if (name == null || dir == null) {
                onResult(null)
                return
            }
            val text = runCatching { File(dir, name).readText(Charsets.UTF_8) }.getOrNull()
            onResult(text)
        }

        override fun saveJson(suggestedName: String, content: String, onResult: (Boolean) -> Unit) {
            val dialog = FileDialog(null as Frame?, "导出抽卡记录（UIGF v4）", FileDialog.SAVE)
            dialog.file = suggestedName
            dialog.isVisible = true
            val name = dialog.file
            val dir = dialog.directory
            if (name == null || dir == null) {
                onResult(false)
                return
            }
            var target = File(dir, name)
            if (!target.name.lowercase().endsWith(".json")) {
                target = File(target.parentFile, target.name + ".json")
            }
            val ok = runCatching { target.writeText(content, Charsets.UTF_8) }.isSuccess
            onResult(ok)
        }
    }
}

@Composable
actual fun rememberQrPlatformActions(): QrPlatformActions = remember {
    object : QrPlatformActions {
        override val supportsImageSave: Boolean = false
        override val supportsOpenMiyoushe: Boolean = false
        override fun saveImageToGallery(pngBytes: ByteArray, fileName: String, onResult: (Boolean) -> Unit) {
            onResult(false)
        }

        override fun openMiyoushe(): Boolean = false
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
    { kotlin.system.exitProcess(0) }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Desktop navigation uses the on-screen back button in the top bar.
}
