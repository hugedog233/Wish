package com.mt.wish.ui

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.mt.wish.data.update.AppUpdateInfo
import com.mt.wish.data.update.AppVersion
import com.mt.wish.data.update.cleanupAndroidUpdateCache
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@Composable
actual fun rememberJsonFilePicker(): JsonFilePicker {
    val context = LocalContext.current
    var openCallback by remember { mutableStateOf<((String?) -> Unit)?>(null) }
    var saveCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    var pendingContent by remember { mutableStateOf("") }

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val text = uri?.let { selected ->
            runCatching {
                context.contentResolver.openInputStream(selected)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
        }
        val callback = openCallback
        openCallback = null
        callback?.invoke(text)
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val ok = uri != null && runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(pendingContent) }
        }.isSuccess
        val callback = saveCallback
        saveCallback = null
        callback?.invoke(ok)
    }

    return object : JsonFilePicker {
        override fun openJson(onResult: (String?) -> Unit) {
            openCallback = onResult
            openLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }

        override fun saveJson(suggestedName: String, content: String, onResult: (Boolean) -> Unit) {
            pendingContent = content
            saveCallback = onResult
            saveLauncher.launch(suggestedName)
        }
    }
}

@Composable
actual fun rememberQrPlatformActions(): QrPlatformActions {
    val context = LocalContext.current
    return remember(context) {
        object : QrPlatformActions {
            override val supportsImageSave: Boolean = true
            override val supportsOpenMiyoushe: Boolean = true

            override fun saveImageToGallery(pngBytes: ByteArray, fileName: String, onResult: (Boolean) -> Unit) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Wish")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = runCatching {
                    resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                }.getOrNull()
                val ok = uri != null && runCatching {
                    val output = resolver.openOutputStream(uri)
                        ?: error("无法打开相册输出流")
                    output.use { it.write(pngBytes) }
                }.isSuccess
                if (uri != null) {
                    if (ok) {
                        val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                        runCatching { resolver.update(uri, done, null, null) }
                    } else {
                        runCatching { resolver.delete(uri, null, null) }
                    }
                }
                onResult(ok)
            }

            override fun openMiyoushe(): Boolean {
                val launch = context.packageManager.getLaunchIntentForPackage(MIYOUSHE_PACKAGE)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (runCatching { context.startActivity(launch) }.isSuccess) return true
                }
                val deepLink = Intent(Intent.ACTION_VIEW, Uri.parse("mihoyobbs://me"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching { context.startActivity(deepLink) }.isSuccess
            }
        }
    }
}

private const val MIYOUSHE_PACKAGE = "com.miHoYo.mhybbs"

@Composable
actual fun rememberUpdatePlatformActions(): UpdatePlatformActions {
    val context = LocalContext.current
    return remember(context) {
        object : UpdatePlatformActions {
            override val supportsInAppInstall: Boolean = true
            override val supportsBackgroundUpdateCheck: Boolean = true
            override val updateOpenRequests: Flow<Unit> = AndroidUpdateNotifications.openRequests

            override fun scheduleBackgroundUpdateCheck(enabled: Boolean, consentGranted: Boolean) {
                scheduleAndroidUpdateCheck(context, enabled, consentGranted)
            }

            override fun notifyUpdateAvailable(info: AppUpdateInfo) {
                AndroidUpdateNotifier.showAvailable(context, info)
            }

            override fun cancelUpdateAvailableNotification() {
                AndroidUpdateNotifier.cancelAvailable(context)
            }

            override fun requestUpdateNotificationPermission() {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    context.findActivity()?.requestPermissions(
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                        UPDATE_NOTIFICATION_PERMISSION_REQUEST,
                    )
                }
            }

            override suspend fun downloadAndInstall(
                downloadUrls: List<String>,
                versionName: String,
                versionCode: Int,
                onProgress: (Float?) -> Unit,
            ): UpdateInstallResult = withContext(Dispatchers.IO) {
                cleanupAndroidUpdateCache(context)
                AndroidUpdateNotifier.cancelAvailable(context)
                if (downloadUrls.isEmpty()) {
                    AndroidUpdateNotifier.showDownloadFailed(
                        context,
                        versionName,
                        "当前版本未提供 APK 安装包",
                    )
                    return@withContext UpdateInstallResult.Failed("当前版本未提供 APK 安装包，请前往发布页下载。")
                }
                AndroidUpdateNotifier.showDownloading(context, versionName, 0, indeterminate = true)
                val dir = File(context.filesDir, "updates").apply { mkdirs() }
                val safeVersion = versionName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "update" }
                val target = File(dir, "wish-$safeVersion.apk")
                var lastError: String? = null
                var downloaded = false
                for (url in downloadUrls) {
                    val part = File(dir, target.name + ".part")
                    runCatching { part.delete() }
                    try {
                        downloadUpdateFile(url, part, versionName) { progress ->
                            withContext(Dispatchers.Main.immediate) { onProgress(progress) }
                            val percent = progress?.let { (it * 100).toInt().coerceIn(0, 100) }
                            AndroidUpdateNotifier.showDownloading(
                                context,
                                versionName,
                                percent ?: 0,
                                indeterminate = percent == null,
                            )
                        }
                        if (part.length() <= 0L) error("文件为空")
                        if (target.exists()) target.delete()
                        if (!part.renameTo(target)) {
                            part.copyTo(target, overwrite = true)
                            part.delete()
                        }
                        downloaded = true
                        break
                    } catch (e: CancellationException) {
                        runCatching { part.delete() }
                        AndroidUpdateNotifier.cancelProgress(context)
                        throw e
                    } catch (e: Exception) {
                        runCatching { part.delete() }
                        lastError = e.message ?: "下载失败"
                    }
                }
                if (!downloaded) {
                    val message = "下载更新失败：${lastError ?: "请检查网络连接"}"
                    AndroidUpdateNotifier.showDownloadFailed(context, versionName, message)
                    return@withContext UpdateInstallResult.Failed(message)
                }

                val validation = verifyUpdateApk(context, target, versionName, versionCode)
                if (validation != null) {
                    runCatching { target.delete() }
                    AndroidUpdateNotifier.showDownloadFailed(context, versionName, validation)
                    return@withContext UpdateInstallResult.Failed(validation)
                }
                val result = launchUpdateInstaller(context, target)
                if (result is UpdateInstallResult.Started) {
                    AndroidUpdateNotifier.showDownloadComplete(context, versionName, target.absolutePath)
                } else {
                    AndroidUpdateNotifier.showDownloadFailed(
                        context,
                        versionName,
                        (result as? UpdateInstallResult.Failed)?.message.orEmpty(),
                    )
                }
                result
            }
        }
    }
}

private suspend fun downloadUpdateFile(
    urlString: String,
    target: File,
    versionName: String,
    onProgress: suspend (Float?) -> Unit,
) {
    val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Wish/$versionName")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) error("HTTP $code")
        val total = connection.contentLengthLong.takeIf { it > 0L }
        connection.inputStream.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var readTotal = 0L
                var lastReported = -1
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    readTotal += read
                    val percent = total?.let { ((readTotal * 100) / it).toInt().coerceIn(0, 100) }
                    if (percent != lastReported) {
                        lastReported = if (percent != null) percent else -1
                        onProgress(
                            if (total != null) {
                                (readTotal.toFloat() / total).coerceIn(0f, 1f)
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
    } finally {
        connection.disconnect()
    }
}

internal fun launchUpdateInstaller(context: Context, target: File): UpdateInstallResult = try {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        target,
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndTypeAndNormalize(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
    UpdateInstallResult.Started
} catch (e: Exception) {
    UpdateInstallResult.Failed("无法启动系统安装程序：${e.message ?: "未知错误"}")
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

private const val UPDATE_NOTIFICATION_PERMISSION_REQUEST = 8300

internal fun verifyUpdateApk(
    context: android.content.Context,
    file: File,
    expectedVersionName: String,
    expectedVersionCode: Int,
): String? {
    if (!file.exists() || file.length() == 0L) return "安装包文件为空"
    val flags = PackageManager.GET_SIGNING_CERTIFICATES
    val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
        ?: return "安装包无法解析"
    if (archive.packageName != context.packageName) {
        return if (context.packageName == "com.mt.wish.debug" && archive.packageName == "com.mt.wish") {
            "当前为调试版本，无法直接安装正式版更新，请前往发布页下载安装。"
        } else {
            "安装包应用标识与当前应用不匹配"
        }
    }
    val expected = AppVersion.parse(expectedVersionName)
    val actual = archive.versionName?.let(AppVersion::parse)
    if (expected != null && (actual == null || expected.numericKey != actual.numericKey)) {
        return "安装包版本与发布版本不一致"
    }
    if (expectedVersionCode > 0 && archive.longVersionCode != expectedVersionCode.toLong()) {
        return "安装包版本号与发布版本不一致"
    }
    val installed = signerDigests(
        context.packageManager.getPackageInfo(context.packageName, flags),
    )
    val downloaded = signerDigests(archive)
    if (installed.isEmpty() || downloaded.isEmpty() || installed != downloaded) {
        return "安装包签名与当前应用不一致，已取消安装"
    }
    return null
}

private fun signerDigests(info: PackageInfo): Set<String> = try {
    info.signingInfo?.apkContentsSigners
        ?.map { sha256(it.toByteArray()) }
        ?.toSet()
        .orEmpty()
} catch (_: Exception) {
    emptySet()
}

private fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }

@Composable
actual fun rememberAppExitAction(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        {
            val activity = context as? android.app.Activity
            if (activity != null) {
                activity.finishAndRemoveTask()
            }
        }
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}
