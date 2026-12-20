package com.mt.wish.data.update

/** Host platform used to pick the matching release asset during the manual update check. */
enum class UpdatePlatform {
    ANDROID,
    MACOS,
    WINDOWS,
    LINUX,
    IOS,
}

expect fun currentUpdatePlatform(): UpdatePlatform
