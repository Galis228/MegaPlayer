package com.megaplayer.android.video

import android.content.Context
import androidx.core.content.edit
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.youTubeVideo
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The open video from YouTube and what follows it. */
@Serializable
internal data class SavedVideoSession(
    val videos: List<YouTubeVideo>,
    val positionMs: Long,
    val durationMs: Long,
)

/** Remembers the open video, so that it is still there after the app was removed from memory. */
@UnstableApi
internal object VideoSession {
    private const val PREFS = "video_session"
    private const val OPEN = "open"
    private const val MAX_VIDEOS = 10
    private const val END_MS = 15_000L

    private val json = Json { ignoreUnknownKeys = true }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Null when there is nothing to come back to: a live stream or a video watched to its end. */
    fun of(
        videos: List<YouTubeVideo>,
        positionMs: Long,
        durationMs: Long,
    ): SavedVideoSession? {
        val current = videos.firstOrNull() ?: return null
        if (current.isLive || (durationMs > 0 && positionMs >= durationMs - END_MS)) return null
        return SavedVideoSession(videos.take(MAX_VIDEOS), positionMs.coerceAtLeast(0), durationMs.coerceAtLeast(0))
    }

    /** Saves what [player] has open. A file from the phone takes the place of the video. */
    fun save(
        context: Context,
        player: Player,
    ) {
        if (player.currentMediaItem == null) return
        val current = player.currentMediaItemIndex
        val videos = (current until minOf(player.mediaItemCount, current + MAX_VIDEOS)).map { player.getMediaItemAt(it).youTubeVideo }
        val session = of(videos.takeWhile { it != null }.filterNotNull(), player.currentPosition, player.knownDuration)
        if (session == null) clear(context) else save(context, session)
    }

    fun save(
        context: Context,
        session: SavedVideoSession,
    ) = prefs(context).edit { putString(OPEN, json.encodeToString(SavedVideoSession.serializer(), session)) }

    fun load(context: Context): SavedVideoSession? {
        val saved = prefs(context).getString(OPEN, null) ?: return null
        val session = runCatching { json.decodeFromString(SavedVideoSession.serializer(), saved) }.getOrNull() ?: return null
        return of(session.videos, session.positionMs, session.durationMs)
    }

    fun clear(context: Context) = prefs(context).edit { remove(OPEN) }
}
