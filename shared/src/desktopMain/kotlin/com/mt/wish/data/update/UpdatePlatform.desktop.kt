package com.mt.wish.data.update

actual fun currentUpdatePlatform(): UpdatePlatform {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    return when {
        os.contains("mac") || os.contains("darwin") -> UpdatePlatform.MACOS
        os.contains("win") -> UpdatePlatform.WINDOWS
        else -> UpdatePlatform.LINUX
    }
}
