package com.mt.wish.data.store

actual fun createSettingsStorage(): SettingsStorage = MmkvSettingsStorage()
