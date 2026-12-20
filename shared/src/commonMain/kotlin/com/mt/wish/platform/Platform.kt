package com.mt.wish.platform

/** Current wall clock in milliseconds since the Unix epoch. */
expect fun nowMillis(): Long

/** Random UUID string for new profile identities. */
expect fun randomUuid(): String

/** True only on the JVM desktop target, where pager drag/wheel interception is disabled. */
expect fun isDesktopPlatform(): Boolean
