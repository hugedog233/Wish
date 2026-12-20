package com.mt.wish.data.update

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
actual fun cleanupUpdateCache() {
    val dir = platform.Foundation.NSTemporaryDirectory().trimEnd('/') + "/wish-updates"
    val versionRaw = platform.Foundation.NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString")
    val currentVersion = (versionRaw as? String)?.let(AppVersion::parse)
    val manager = platform.Foundation.NSFileManager.defaultManager
    val entries = manager.contentsOfDirectoryAtPath(dir, error = null) ?: return
    entries.forEach { entry ->
        val name = entry as? String ?: return@forEach
        val path = "$dir/$name"
        if (name.endsWith(".part", ignoreCase = true)) {
            manager.removeItemAtPath(path, error = null)
            return@forEach
        }
        if (name.endsWith(".ipa", ignoreCase = true)) {
            val version = AppVersion.parse(name)
            if (version == null || currentVersion == null || version <= currentVersion) {
                manager.removeItemAtPath(path, error = null)
            }
        }
    }
}
