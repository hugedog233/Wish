package com.mt.wish.platform

import java.util.UUID

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun randomUuid(): String = UUID.randomUUID().toString()

actual fun isDesktopPlatform(): Boolean = false
