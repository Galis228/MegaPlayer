package com.megaplayer.android.youtube.notifications

import android.content.Context
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.megaplayer.android.App
import com.megaplayer.android.youtube.YouTubeAccount
import com.megaplayer.android.youtube.YouTubeApi
import com.megaplayer.android.youtube.YouTubeSignedOutException
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.utils.Logger
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Looks for new videos of the account's subscriptions while the app is closed. Nothing is marked as read. */
internal object NewVideos {
    private const val WORK_NAME = "youtube-new-videos"
    private const val PREFS = "youtube_new_videos"
    private const val ACCOUNT = "account"
    private const val KNOWN = "known"
    private const val SHORTEST_MINUTES = 15

    private data class Schedule(
        val account: String,
        val minutes: Int,
        val onlyWifi: Boolean,
    )

    /** Keeps the checks in step with the settings and the account. */
    suspend fun follow(context: Context) {
        snapshotFlow {
            val settings = Settings.shared
            YouTubeAccount.key?.takeIf { settings.videoNotifications }?.let {
                Schedule(it, settings.videoNotificationsIntervalMinutes, settings.videoNotificationsOnlyWifi)
            }
        }.distinctUntilChanged().collect { apply(context, it) }
    }

    private fun apply(
        context: Context,
        schedule: Schedule?,
    ) {
        val workManager = WorkManager.getInstance(context)
        if (schedule == null) {
            workManager.cancelUniqueWork(WORK_NAME)
            // Turned on again, it starts from what is on the list by then.
            prefs(context).edit { clear() }
            return
        }
        NewVideoNotifier.ensureChannel(context)
        val network = if (schedule.onlyWifi) NetworkType.UNMETERED else NetworkType.CONNECTED
        val minutes = schedule.minutes.coerceAtLeast(SHORTEST_MINUTES).toLong()
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<NewVideosWorker>(minutes, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                .build(),
        )
    }

    suspend fun check(context: Context) {
        val settings = Settings.shared
        val account = YouTubeAccount.key ?: return
        if (!settings.videoNotifications || PlaybackNetworkStateStore.blocked.value || !NewVideoNotifier.isAllowed(context)) return
        val known = known(context, account)
        if (known != null && isQuietNow(settings)) return
        val plan = planNewVideos(YouTubeApi.notifications(), known)
        // Asked again: the answer may come after the person has turned this off or left the account.
        if (!settings.videoNotifications || YouTubeAccount.key != account) return
        NewVideoNotifier.show(context, plan.show)
        prefs(context).edit {
            putString(ACCOUNT, account)
            putString(KNOWN, plan.known.joinToString("\n"))
        }
    }

    private fun known(
        context: Context,
        account: String,
    ): List<String>? =
        prefs(context).run {
            if (getString(ACCOUNT, null) == account) getString(KNOWN, null)?.split('\n')?.filter(String::isNotBlank) else null
        }

    private fun isQuietNow(settings: Settings): Boolean =
        settings.videoNotificationsQuietHours &&
            isQuietHour(
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
                settings.videoNotificationsQuietStartHour,
                settings.videoNotificationsQuietEndHour,
            )

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

class NewVideosWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (!awaitStartup()) return retryOrWait()
        return try {
            NewVideos.check(applicationContext)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: YouTubeSignedOutException) {
            Result.success()
        } catch (error: Exception) {
            Logger.w("NewVideos", "Check failed: ${error::class.simpleName}")
            retryOrWait()
        }
    }

    // The next regular check comes soon anyway.
    private fun retryOrWait() = if (runAttemptCount < 2) Result.retry() else Result.success()

    // This can be what starts the process; the settings and the login are read off the main thread.
    private suspend fun awaitStartup(): Boolean {
        val app = applicationContext as App
        if (app.recovery.isRecovering) return false
        return try {
            app.startup.await()
            true
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
            false
        }
    }
}
