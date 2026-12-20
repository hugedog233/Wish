package com.mt.wish.data.update

import android.content.Context
import com.mt.wish.data.db.AndroidPlatform
import java.io.File

actual fun cleanupUpdateCache() {
    cleanupAndroidUpdateCache(AndroidPlatform.requireContext())
}

/**
 * Removes partial downloads, stale update APKs for the installed version or older, and anything
 * left behind after the system installer finished. Newer APKs are kept for the current session.
 */
internal fun cleanupAndroidUpdateCache(context: Context) {
    val dir = File(context.filesDir, "updates")
    if (!dir.isDirectory) return
    val currentVersion = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
            ?.let(AppVersion::parse)
    }.getOrNull()
    dir.listFiles()?.forEach { file ->
        if (!file.isFile) return@forEach
        val name = file.name
        if (name.endsWith(".part")) {
            runCatching { file.delete() }
            return@forEach
        }
        if (name.endsWith(".apk", ignoreCase = true)) {
            val version = runCatching {
                name.removeSuffix(".apk").removePrefix("wish-").let(AppVersion::parse)
            }.getOrNull()
            if (version == null || currentVersion == null || version <= currentVersion) {
                runCatching { file.delete() }
            }
        }
    }
}
