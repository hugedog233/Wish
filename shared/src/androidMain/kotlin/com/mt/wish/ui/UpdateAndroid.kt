package com.mt.wish.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mt.wish.data.db.AndroidPlatform
import com.mt.wish.data.store.SettingsStorage
import com.mt.wish.data.store.createSettingsStorage
import com.mt.wish.data.update.AppUpdateApi
import com.mt.wish.data.update.AppUpdateCheckResult
import com.mt.wish.data.update.AppUpdateInfo
import com.mt.wish.data.update.AppVersion
import com.mt.wish.data.update.ChangelogMarkdown
import com.mt.wish.data.update.UpdatePlatform
import com.mt.wish.platform.nowMillis
import com.mt.wish.ui.about.LegalDocuments
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

/** In-process handoff from a notification tap to the Compose update prompt. */
object AndroidUpdateNotifications {
    const val EXTRA_SHOW_UPDATE_DIALOG = "com.mt.wish.SHOW_UPDATE_DIALOG"

    private val requests = Channel<Unit>(Channel.CONFLATED)
    val openRequests: Flow<Unit> = requests.receiveAsFlow()

    fun notifyOpened() {
        requests.trySend(Unit)
    }
}

/** Notification channel and posts for automatic update discovery and background download status. */
internal object AndroidUpdateNotifier {
    private const val CHANNEL_ID = "wish_app_updates"
    private const val CHANNEL_NAME = "应用更新"
    private const val CHANNEL_DESC = "新版本提醒与更新下载进度"

    private const val ID_AVAILABLE = 8301
    private const val ID_PROGRESS = 8302
    private const val ID_RESULT = 8303

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = CHANNEL_DESC
                setShowBadge(true)
            },
        )
    }

    fun showAvailable(context: Context, info: AppUpdateInfo) {
        if (!canPost(context)) return
        ensureChannel(context)
        val summary = ChangelogMarkdown.toPlain(info.changelog, maxLines = 3, maxChars = 240)
            .ifBlank { "点按查看更新内容" }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("发现新版本 v${info.versionName}")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(openPromptIntent(context))
            .setAutoCancel(true)
            .build()
        notify(context, ID_AVAILABLE, notification)
    }

    fun showDownloading(context: Context, versionName: String, progress: Int, indeterminate: Boolean) {
        if (!canPost(context)) return
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("正在下载 Wish v$versionName")
            .setContentText(if (indeterminate) "正在下载安装包" else "$progress%")
            .setProgress(100, progress.coerceIn(0, 100), indeterminate)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openPromptIntent(context))
            .build()
        notify(context, ID_PROGRESS, notification)
    }

    fun showDownloadComplete(context: Context, versionName: String, apkPath: String) {
        cancelProgress(context)
        if (!canPost(context)) return
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Wish v$versionName 下载完成")
            .setContentText("点按安装更新")
            .setContentIntent(openPromptIntent(context))
            .setAutoCancel(true)
            .addAction(
                android.R.drawable.stat_sys_download_done,
                "安装",
                installIntent(context, apkPath),
            )
            .build()
        notify(context, ID_RESULT, notification)
    }

    fun showDownloadFailed(context: Context, versionName: String, message: String) {
        cancelProgress(context)
        if (!canPost(context)) return
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Wish v$versionName 下载失败")
            .setContentText(message.ifBlank { "点按重试" })
            .setContentIntent(openPromptIntent(context))
            .setAutoCancel(true)
            .build()
        notify(context, ID_RESULT, notification)
    }

    fun cancelAvailable(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(ID_AVAILABLE) }
    }

    fun cancelProgress(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(ID_PROGRESS) }
    }

    private fun canPost(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun notify(context: Context, id: Int, notification: android.app.Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the binder call.
        }
    }

    private fun openPromptIntent(context: Context): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: return null
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        intent.putExtra(AndroidUpdateNotifications.EXTRA_SHOW_UPDATE_DIALOG, true)
        return PendingIntent.getActivity(
            context,
            ID_AVAILABLE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun installIntent(context: Context, apkPath: String): PendingIntent {
        val intent = Intent(context, UpdateInstallReceiver::class.java).apply {
            action = UpdateInstallReceiver.ACTION_INSTALL
            putExtra(UpdateInstallReceiver.EXTRA_APK_PATH, apkPath)
        }
        return PendingIntent.getBroadcast(
            context,
            ID_RESULT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/** Periodic background update checker; runs only while fresh consent and auto-check are enabled. */
class UpdateCheckWorker(
    context: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(context, workerParameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        // A background worker can start before the app's own initializer in a fresh process.
        AndroidPlatform.init(applicationContext)
        val storage: SettingsStorage = createSettingsStorage()
        val settings = storage.load()
        if (!settings.autoUpdateCheck) return@withContext Result.success()
        if (LegalDocuments.pendingDocuments(
                settings.acceptedUserAgreementVersion,
                settings.acceptedPrivacyPolicyVersion,
            ).isNotEmpty()
        ) {
            return@withContext Result.success()
        }
        val appVersion = runCatching {
            applicationContext.packageManager.getPackageInfo(applicationContext.packageName, 0).versionName
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@withContext Result.success()
        val api = AppUpdateApi()
        try {
            val result = api.checkForUpdate(
                currentVersion = appVersion,
                platform = UpdatePlatform.ANDROID,
                includePreRelease = settings.updateBetaChannel,
            )
            if (result !is AppUpdateCheckResult.Failed) {
                storage.save(settings.copy(updateLastCheckAt = nowMillis()))
            }
            if (result is AppUpdateCheckResult.Available) {
                AndroidUpdateNotifier.showAvailable(applicationContext, result.info)
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.retry()
        } finally {
            api.close()
        }
    }
}

/** Installs the APK referenced by a download-complete notification after re-verification. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val appContext = context?.applicationContext ?: return
        if (intent?.action != ACTION_INSTALL) return
        val path = intent.getStringExtra(EXTRA_APK_PATH) ?: return
        val file = File(path)
        if (!file.exists()) return
        val version = AppVersion.parse(file.name.removeSuffix(".apk").removePrefix("wish-"))
        val validation = verifyUpdateApk(
            appContext,
            file,
            version?.displayName.orEmpty(),
            version?.code ?: 0,
        )
        if (validation == null) {
            launchUpdateInstaller(appContext, file)
        } else {
            runCatching { file.delete() }
        }
    }

    companion object {
        const val ACTION_INSTALL = "com.mt.wish.action.INSTALL_UPDATE"
        const val EXTRA_APK_PATH = "apk_path"
    }
}

internal fun scheduleAndroidUpdateCheck(context: Context, enabled: Boolean, consentGranted: Boolean) {
    val workManager = WorkManager.getInstance(context)
    if (!enabled || !consentGranted) {
        runCatching { workManager.cancelUniqueWork(UPDATE_CHECK_WORK) }
        return
    }
    val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(12, TimeUnit.HOURS)
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build(),
        )
        .build()
    runCatching {
        workManager.enqueueUniquePeriodicWork(
            UPDATE_CHECK_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}

private const val UPDATE_CHECK_WORK = "wish-app-update-check"
