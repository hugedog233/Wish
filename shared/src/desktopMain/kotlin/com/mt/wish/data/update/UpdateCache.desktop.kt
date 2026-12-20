package com.mt.wish.data.update

import com.mt.wish.WISH_APP_VERSION
import java.io.File

actual fun cleanupUpdateCache() {
    val suffixes = when (currentUpdatePlatform()) {
        UpdatePlatform.MACOS -> listOf(".dmg")
        UpdatePlatform.WINDOWS -> listOf(".msi", ".exe")
        UpdatePlatform.LINUX -> listOf(".deb", ".appimage")
        else -> emptyList()
    }
    cleanupDesktopUpdateDirectory(
        dir = File(File(System.getProperty("user.home"), ".wish"), "updates"),
        currentVersion = AppVersion.parse(WISH_APP_VERSION),
        suffixes = suffixes,
    )
}

/**
 * Removes partial downloads and installers for the installed version or older; newer packages are
 * kept for the current session, matching Android's update cache cleanup.
 */
internal fun cleanupDesktopUpdateDirectory(
    dir: File,
    currentVersion: AppVersion?,
    suffixes: List<String>,
) {
    if (!dir.isDirectory) return
    dir.listFiles()?.forEach { file ->
        if (!file.isFile) return@forEach
        val name = file.name
        if (name.endsWith(".part", ignoreCase = true)) {
            runCatching { file.delete() }
            return@forEach
        }
        if (suffixes.any { name.endsWith(it, ignoreCase = true) }) {
            val version = AppVersion.parse(name)
            if (version == null || currentVersion == null || version <= currentVersion) {
                runCatching { file.delete() }
            }
        }
    }
}
