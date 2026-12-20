package com.mt.wish.data.store

/**
 * Platform settings-store entry point. Android and iOS use MMKV (via `mobileMain`); desktop JVM
 * uses a Preferences-backed store because MMKV KMP publishes no JVM artifact.
 */
expect fun createSettingsStorage(): SettingsStorage
