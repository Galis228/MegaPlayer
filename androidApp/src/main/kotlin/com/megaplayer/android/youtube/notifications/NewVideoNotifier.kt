package com.megaplayer.android.youtube.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.megaplayer.android.MainActivity
import com.megaplayer.android.R
import com.megaplayer.android.youtube.YouTubeNotification
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.thumbnailUrl
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.utils.Logger
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** New videos in the notification shade; a tap plays the video in the app. */
internal object NewVideoNotifier {
    const val CHANNEL = "youtube_new_videos"
    private const val GROUP = "youtube_new_videos"
    private const val VIDEO = 20_110
    private const val SUMMARY = 20_111
    private const val MAX_SHOWN = 5
    private const val REQUEST_TIMEOUT = 8_000L

    private class Entry(
        val video: YouTubeVideo,
        val text: String,
        val avatar: String?,
    )

    fun ensureChannel(context: Context) =
        NotificationManagerCompat.from(context).createNotificationChannel(
            NotificationChannelCompat
                .Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName("Новые видео")
                .setDescription("Новые видео с ваших подписок на YouTube")
                .build(),
        )

    fun isAllowed(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannelCompat(CHANNEL)?.importance != NotificationManagerCompat.IMPORTANCE_NONE
    }

    /** [found] has the newest first. */
    suspend fun show(
        context: Context,
        found: List<YouTubeNotification>,
    ) {
        if (found.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        val shown =
            context
                .getSystemService(NotificationManager::class.java)
                .activeNotifications
                .filter { it.id == VIDEO }
                .mapNotNullTo(mutableSetOf()) { it.tag }
        val entries = found.take(MAX_SHOWN).mapNotNull { entry(it) }
        val total = (shown + found.mapNotNull { it.videoId }).size
        val grouped = total > 1
        entries.asReversed().forEach { manager.notify(it.video.id, VIDEO, notification(context, it, grouped)) }
        if (grouped) manager.notify(SUMMARY, summary(context, entries, total))
    }

    private suspend fun notification(
        context: Context,
        entry: Entry,
        grouped: Boolean,
    ): Notification {
        val picture = if (Settings.shared.videoNotificationsThumbnail) bitmap(context, entry.video.thumbnail) else null
        val title = entry.video.channel.ifBlank { "Новое видео" }
        return builder(context)
            .setContentTitle(title)
            .setContentText(entry.text)
            .setLargeIcon(bitmap(context, entry.avatar))
            .setStyle(
                if (picture == null) {
                    NotificationCompat.BigTextStyle().bigText(entry.text)
                } else {
                    NotificationCompat.BigPictureStyle().bigPicture(picture).setSummaryText(entry.text)
                },
            ).setGroupAlertBehavior(
                if (grouped) NotificationCompat.GROUP_ALERT_SUMMARY else NotificationCompat.GROUP_ALERT_ALL,
            ).setContentIntent(
                PendingIntent.getActivity(
                    context,
                    entry.video.id.hashCode(),
                    entry.video.putInto(Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_NEW_VIDEO)),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            ).build()
    }

    private fun summary(
        context: Context,
        entries: List<Entry>,
        total: Int,
    ): Notification {
        val text = "Новых видео: $total"
        val lines = NotificationCompat.InboxStyle().setSummaryText(text)
        entries.forEach { lines.addLine(listOf(it.video.channel, it.text).filter(String::isNotBlank).joinToString(": ")) }
        return builder(context)
            .setContentTitle("Новые видео")
            .setContentText(text)
            .setStyle(lines)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    SUMMARY,
                    Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_SUBSCRIPTIONS),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            ).build()
    }

    private fun builder(context: Context) =
        NotificationCompat
            .Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setGroup(GROUP)
            .setAutoCancel(true)

    /** The list has only a ready sentence, so the name of the channel and the title are asked for; without them it is shown as is. */
    private suspend fun entry(notification: YouTubeNotification): Entry? {
        val id = notification.videoId ?: return null
        val about = withTimeoutOrNull(REQUEST_TIMEOUT) { titleAndChannel(id) }
        val video =
            YouTubeVideo(
                id = id,
                title = about?.first ?: notification.text,
                channel = about?.second.orEmpty(),
                channelAvatar = notification.avatar,
                thumbnail = notification.thumbnail ?: thumbnailUrl(id),
            )
        return Entry(video, video.title, notification.avatar)
    }

    private suspend fun titleAndChannel(videoId: String): Pair<String, String>? =
        try {
            val response =
                GlobalYouTube.client.get("https://www.youtube.com/oembed") {
                    parameter("url", "https://www.youtube.com/watch?v=$videoId")
                    parameter("format", "json")
                }
            if (response.status.isSuccess()) {
                val answer = Json.parseToJsonElement(response.bodyAsText()).jsonObject
                val title = answer["title"]?.jsonPrimitive?.contentOrNull
                val channel = answer["author_name"]?.jsonPrimitive?.contentOrNull
                if (title.isNullOrBlank() || channel.isNullOrBlank()) null else title to channel
            } else {
                null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Logger.w("NewVideos", "No title: ${error::class.simpleName}")
            null
        }

    private suspend fun bitmap(
        context: Context,
        url: String?,
    ): Bitmap? {
        if (url == null) return null
        val request =
            ImageRequest
                .Builder(context)
                .data(url)
                .allowHardware(false)
                .build()
        return withTimeoutOrNull(REQUEST_TIMEOUT) {
            (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
        }
    }
}

private const val EXTRA_ID = "new_video_id"
private const val EXTRA_TITLE = "new_video_title"
private const val EXTRA_CHANNEL = "new_video_channel"
private const val EXTRA_AVATAR = "new_video_avatar"
private const val EXTRA_THUMBNAIL = "new_video_thumbnail"
private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")

private fun YouTubeVideo.putInto(intent: Intent): Intent =
    intent
        .putExtra(EXTRA_ID, id)
        .putExtra(EXTRA_TITLE, title)
        .putExtra(EXTRA_CHANNEL, channel)
        .putExtra(EXTRA_AVATAR, channelAvatar)
        .putExtra(EXTRA_THUMBNAIL, thumbnail)

/** The video of a tapped notification. */
internal fun Intent.newVideo(): YouTubeVideo? {
    // Other apps can start this screen too.
    val id = getStringExtra(EXTRA_ID)?.takeIf(VIDEO_ID::matches) ?: return null
    return YouTubeVideo(
        id = id,
        title = getStringExtra(EXTRA_TITLE).orEmpty(),
        channel = getStringExtra(EXTRA_CHANNEL).orEmpty(),
        channelAvatar = getStringExtra(EXTRA_AVATAR),
        thumbnail = getStringExtra(EXTRA_THUMBNAIL),
    )
}
