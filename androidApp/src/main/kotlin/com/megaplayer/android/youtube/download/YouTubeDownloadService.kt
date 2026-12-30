package com.megaplayer.android.youtube.download

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.PendingIntentCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.megaplayer.android.App
import com.megaplayer.android.MainActivity
import com.megaplayer.android.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import timber.log.Timber

/** Keeps the app running while videos are saved and shows how far they are. Songs have a service of their own. */
class YouTubeDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            while (true) {
                delay(1_000)
                if (YouTubeDownloads.all.value.any { it.active }) show(NOTIFICATION_ID, notification())
            }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        // Every startForegroundService() call needs its own startForeground(), even while already in the foreground.
        if (!enterForeground() || !(application as App).infrastructureReady) {
            leave(startId)
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_CANCEL) intent.getStringExtra(EXTRA_VIDEO)?.let(YouTubeDownloads::remove)
        scope.launch {
            val before =
                YouTubeDownloads.all.value
                    .filter { it.active }
                    .map { it.id }
            val finished = drainAfterStartup()
            if (!finished) DownloadWorker.schedule(this@YouTubeDownloadService, YouTubeDownloads.onlyWiFi)
            announce(before)
            leave(startId)
        }
        return START_NOT_STICKY
    }

    private fun enterForeground(): Boolean =
        try {
            createChannel(this)
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
            )
            true
        } catch (error: RuntimeException) {
            // Android 12 and newer refuse this in the background, and Android 15 after six hours a day.
            Timber.tag(TAG).w(error, "video download service could not enter the foreground")
            DownloadWorker.schedule(this, YouTubeDownloads.onlyWiFi)
            false
        }

    /** A newer start keeps the service; its own turn at the queue ends later. */
    private fun leave(startId: Int) {
        if (!stopSelfResult(startId)) return
        // The next look at the progress would bring the notification back, and nothing would remove it.
        scope.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    override fun onTimeout(
        startId: Int,
        fgsType: Int,
    ) {
        // Android 15 allows six hours a day. The rest goes on in the background when the system permits.
        DownloadWorker.schedule(this, YouTubeDownloads.onlyWiFi)
        scope.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification(): Notification {
        val queue = YouTubeDownloads.all.value.filter { it.active }
        val current = queue.firstOrNull { it.state == DownloadState.Running } ?: queue.firstOrNull()
        val percent = ((current?.transfer?.progress ?: 0f) * 100).toInt().coerceIn(0, 100)
        val builder =
            NotificationCompat
                .Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(current?.video?.title?.ifBlank { null } ?: "Скачивание видео")
                .setContentText(current?.let { statusText(it, YouTubeDownloads.waiting.value) } ?: "Подготовка…")
                .setContentIntent(openApp())
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setStyle(
                    NotificationCompat
                        .ProgressStyle()
                        .setProgress(percent)
                        .setProgressIndeterminate(percent == 0),
                )
                // Android 16 keeps it in the status bar and on the lock screen while it runs.
                .setRequestPromotedOngoing(true)
        if (percent > 0) builder.setShortCriticalText("$percent%")
        if (queue.size > 1) builder.setSubText("Ещё в очереди: ${queue.size - 1}")
        if (current != null) builder.addAction(R.drawable.ic_notification_close, "Отменить", cancel(current.id))
        return builder.build()
    }

    /** One line about the videos of this round that are done or failed. */
    private fun announce(videoIds: List<String>) {
        val round = YouTubeDownloads.all.value.filter { it.id in videoIds }
        val done = round.filter { it.state == DownloadState.Done }
        val failed = round.filter { it.state == DownloadState.Failed }
        if (done.isEmpty() && failed.isEmpty()) return
        val only = (done + failed).singleOrNull()
        val title =
            when {
                failed.isEmpty() -> if (only != null) "Видео скачано" else "Скачано видео: ${done.size}"
                done.isEmpty() -> if (only != null) "Видео не скачалось" else "Не скачалось видео: ${failed.size}"
                else -> "Скачано видео: ${done.size}, не скачалось: ${failed.size}"
            }
        show(
            RESULT_ID,
            NotificationCompat
                .Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(only?.video?.title ?: "Они во вкладке «Вы» → «Скачанные видео»")
                .setContentIntent(openApp())
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun show(
        id: Int,
        notification: Notification,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        NotificationManagerCompat.from(this).notify(id, notification)
    }

    private fun openApp(): PendingIntent? =
        PendingIntentCompat.getActivity(
            this,
            REQUEST_OPEN,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT,
            false,
        )

    private fun cancel(videoId: String): PendingIntent {
        val intent = Intent(this, YouTubeDownloadService::class.java).setAction(ACTION_CANCEL).putExtra(EXTRA_VIDEO, videoId)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(this, videoId.hashCode(), intent, flags)
        } else {
            PendingIntent.getService(this, videoId.hashCode(), intent, flags)
        }
    }

    companion object {
        private const val TAG = "YouTubeDownloadService"
        private const val CHANNEL = "video_downloads"
        private const val ACTION_CANCEL = "com.megaplayer.android.action.VIDEO_DOWNLOAD_CANCEL"
        private const val EXTRA_VIDEO = "video"
        private const val NOTIFICATION_ID = 20_100
        private const val RESULT_ID = 20_101
        private const val REQUEST_OPEN = 20_100

        /** False when Android does not let the service start now. */
        fun start(context: Context): Boolean =
            try {
                ContextCompat.startForegroundService(context, Intent(context, YouTubeDownloadService::class.java))
                true
            } catch (error: RuntimeException) {
                Timber.tag(TAG).w(error, "video download service start deferred")
                false
            }

        private fun createChannel(context: Context) =
            NotificationManagerCompat.from(context).createNotificationChannel(
                NotificationChannelCompat
                    .Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
                    .setName("Скачивание видео")
                    .build(),
            )

        private suspend fun drainAfterStartup(): Boolean {
            App.instance.startup.await()
            return YouTubeDownloads.drain()
        }
    }
}

/** Goes on with the queue when the connection is back and the app is not open: a service may not start then. */
class DownloadWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        // Crash recovery never finishes the startup.
        if (app.recovery.isRecovering) return Result.retry()
        try {
            app.startup.await()
        } catch (error: CancellationException) {
            currentCoroutineContext().ensureActive()
            return Result.retry()
        }
        // The system ends a job after ten minutes and starts it again later; the saved part stays.
        return if (YouTubeDownloads.drain()) Result.success() else Result.retry()
    }

    companion object {
        private const val NAME = "video-downloads"

        fun schedule(
            context: Context,
            wifiOnly: Boolean,
            replace: Boolean = false,
        ) {
            val network = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            val request =
                OneTimeWorkRequestBuilder<DownloadWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                    .build()
            WorkManager
                .getInstance(context)
                .enqueueUniqueWork(NAME, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
        }
    }
}

/** "42% · 120 МБ из 340 МБ" */
internal fun statusText(
    download: VideoDownload,
    waiting: DownloadWait?,
): String {
    val transfer = download.transfer
    return when (download.state) {
        DownloadState.Queued -> {
            waiting?.text ?: "В очереди"
        }

        DownloadState.Running -> {
            val total = transfer.total ?: download.expectedBytes?.takeIf { it > transfer.received }
            when {
                waiting != null -> waiting.text
                transfer.received == 0L -> "Подготовка…"
                total != null -> "${percent(download)}% · ${sizeText(transfer.received)} из ${sizeText(total)}"
                else -> sizeText(transfer.received)
            }
        }

        DownloadState.Done -> {
            listOf(download.quality, sizeText(transfer.received)).joinToString(" · ")
        }

        DownloadState.Failed -> {
            download.error?.text ?: "Не удалось скачать"
        }
    }
}

/** Below 100 until everything is really there. */
internal fun percent(download: VideoDownload): Int = ((download.transfer.progress ?: 0f) * 100).toInt().coerceAtMost(99)
