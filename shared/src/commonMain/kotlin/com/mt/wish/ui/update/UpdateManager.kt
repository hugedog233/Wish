package com.mt.wish.ui.update

import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.AppSettings
import com.mt.wish.data.update.AppUpdateApi
import com.mt.wish.data.update.AppUpdateCheckResult
import com.mt.wish.data.update.AppUpdateInfo
import com.mt.wish.data.update.currentUpdatePlatform
import com.mt.wish.platform.nowMillis
import com.mt.wish.ui.UpdateInstallResult
import com.mt.wish.ui.UpdatePlatformActions
import com.mt.wish.ui.about.LegalDocuments
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** State shared by the update prompt dialog and the update settings page. */
data class UpdateUiState(
    val checking: Boolean = false,
    val lastResult: AppUpdateCheckResult? = null,
    val prompt: AppUpdateInfo? = null,
    val installing: Boolean = false,
    val progress: Float? = null,
    val installError: String? = null,
)

/**
 * Shared update coordinator:
 * - foreground auto-check on app start (first foreground bypasses the stored interval),
 * - periodic background checks delegated to the platform when available,
 * - available-release notifications and a shared prompt dialog,
 * - stable/Beta channel selection persisted in settings.
 */
class UpdateManager(
    private val repository: WishRepository,
    private val appVersion: String,
    val platform: UpdatePlatformActions,
) {
    private val api = AppUpdateApi()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val checkMutex = Mutex()

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var cachedResult: AppUpdateCheckResult? = null
    private var foregroundChecked = false
    private var lastAttemptAt = 0L

    init {
        // Keeps periodic checks working on platforms without a background scheduler (desktop/iOS)
        // while their process stays alive; Android also has WorkManager's 12-hour periodic worker.
        scope.launch {
            while (isActive) {
                delay(CHECK_INTERVAL_MS)
                val settings = repository.settings.value
                if (!settings.autoUpdateCheck || !consentSatisfied(settings)) continue
                if (settings.updateLastCheckAt > 0L &&
                    nowMillis() - settings.updateLastCheckAt < CHECK_INTERVAL_MS
                ) {
                    continue
                }
                when (val result = check(force = false)) {
                    is AppUpdateCheckResult.Available -> {
                        platform.notifyUpdateAvailable(result.info)
                        if (repository.settings.value.updatePromptedVersion != result.info.promptKey) {
                            showPrompt(result.info)
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    fun onConsentChanged() {
        val settings = repository.settings.value
        platform.scheduleBackgroundUpdateCheck(settings.autoUpdateCheck, consentSatisfied(settings))
        if (!consentSatisfied(settings)) {
            _state.update { it.copy(prompt = null) }
            platform.cancelUpdateAvailableNotification()
        }
    }

    fun onForeground() {
        val settings = repository.settings.value
        if (!settings.autoUpdateCheck || !consentSatisfied(settings)) return
        val firstForeground = !foregroundChecked
        foregroundChecked = true
        platform.requestUpdateNotificationPermission()
        val now = nowMillis()
        if (!firstForeground &&
            now - settings.updateLastCheckAt < CHECK_INTERVAL_MS &&
            now - lastAttemptAt < RETRY_INTERVAL_MS
        ) {
            return
        }
        lastAttemptAt = now
        scope.launch {
            val result = check(force = firstForeground)
            if (result is AppUpdateCheckResult.Available) {
                platform.notifyUpdateAvailable(result.info)
                val latest = repository.settings.value
                if (firstForeground || latest.updatePromptedVersion != result.info.promptKey) {
                    showPrompt(result.info)
                }
            }
        }
    }

    fun manualCheck() {
        scope.launch {
            val result = check(force = true)
            when (result) {
                is AppUpdateCheckResult.Available -> {
                    platform.cancelUpdateAvailableNotification()
                    showPrompt(result.info)
                }
                else -> Unit
            }
        }
    }

    suspend fun check(force: Boolean = false): AppUpdateCheckResult = checkMutex.withLock {
        val settings = repository.settings.value
        val now = nowMillis()
        if (!force && settings.updateLastCheckAt > 0L &&
            now - settings.updateLastCheckAt < CHECK_INTERVAL_MS
        ) {
            cachedResult?.let { return@withLock it }
        }
        _state.update { it.copy(checking = true) }
        val result = api.checkForUpdate(
            currentVersion = appVersion,
            platform = currentUpdatePlatform(),
            includePreRelease = settings.updateBetaChannel,
        )
        if (result !is AppUpdateCheckResult.Failed) {
            repository.updateSettings { it.copy(updateLastCheckAt = now) }
        }
        cachedResult = result
        _state.update { state ->
            state.copy(
                checking = false,
                lastResult = result,
                prompt = if (result is AppUpdateCheckResult.Available) state.prompt else null,
            )
        }
        result
    }

    fun onNotificationOpened() {
        val settings = repository.settings.value
        if (!consentSatisfied(settings)) return
        val cached = cachedResult
        if (cached is AppUpdateCheckResult.Available) {
            showPrompt(cached.info)
            return
        }
        scope.launch {
            val result = check(force = true)
            if (result is AppUpdateCheckResult.Available) showPrompt(result.info)
        }
    }

    fun showPrompt(info: AppUpdateInfo) {
        repository.updateSettings { it.copy(updatePromptedVersion = info.promptKey) }
        platform.cancelUpdateAvailableNotification()
        _state.update { it.copy(prompt = info, installError = null) }
    }

    fun dismissPrompt() {
        if (_state.value.installing) return
        _state.update { it.copy(prompt = null, installError = null) }
    }

    fun setAutoCheck(enabled: Boolean) {
        repository.updateSettings { it.copy(autoUpdateCheck = enabled) }
        val settings = repository.settings.value
        platform.scheduleBackgroundUpdateCheck(enabled, consentSatisfied(settings))
        if (!enabled) {
            platform.cancelUpdateAvailableNotification()
            _state.update { it.copy(prompt = null) }
        } else {
            platform.requestUpdateNotificationPermission()
        }
    }

    fun setBetaChannel(enabled: Boolean) {
        repository.updateSettings {
            it.copy(
                updateBetaChannel = enabled,
                updateLastCheckAt = 0L,
                updatePromptedVersion = "",
            )
        }
        cachedResult = null
        platform.cancelUpdateAvailableNotification()
        _state.update { it.copy(prompt = null, lastResult = null, installError = null) }
    }

    fun install(info: AppUpdateInfo) {
        if (_state.value.installing) return
        _state.update { it.copy(installing = true, progress = null, installError = null) }
        scope.launch {
            val result = platform.downloadAndInstall(
                downloadUrls = info.downloadUrls,
                versionName = info.versionName,
                versionCode = info.versionCode,
                onProgress = { progress ->
                    _state.update { it.copy(progress = progress) }
                },
            )
            when (result) {
                UpdateInstallResult.Started -> _state.update {
                    it.copy(installing = false, progress = null, prompt = null, installError = null)
                }
                is UpdateInstallResult.Failed -> _state.update {
                    it.copy(
                        installing = false,
                        progress = null,
                        installError = result.message,
                    )
                }
            }
        }
    }

    fun requestNotificationPermission() {
        platform.requestUpdateNotificationPermission()
    }

    fun close() {
        api.close()
        scope.cancel()
    }

    private fun consentSatisfied(settings: AppSettings): Boolean =
        LegalDocuments.pendingDocuments(
            settings.acceptedUserAgreementVersion,
            settings.acceptedPrivacyPolicyVersion,
        ).isEmpty()

    companion object {
        const val CHECK_INTERVAL_MS = 12L * 60 * 60 * 1000
        private const val RETRY_INTERVAL_MS = 10L * 60 * 1000
    }
}
