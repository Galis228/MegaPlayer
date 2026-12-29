package com.megaplayer.android.youtube

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import com.megaplayer.android.video.ResumeState
import com.megaplayer.android.video.ResumeStore
import com.megaplayer.android.youtube.download.YouTubeDownloads
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private const val SCHEME = "youtube-video"

/** The address a YouTube video has inside the video player and in the saved positions. */
internal fun youTubeVideoUri(videoId: String): Uri = Uri.parse("$SCHEME://watch/$videoId")

internal val Uri.youTubeVideoId: String? get() = lastPathSegment?.takeIf { scheme == SCHEME }

/** What was watched, kept only on this phone. */
object YouTubeHistory {
    private const val PREFS = "youtube_history"
    private const val WATCHED = "watched"
    private const val QUERIES = "queries"
    private const val MAX_WATCHED = 100

    private val json = Json { ignoreUnknownKeys = true }
    private val videos = ListSerializer(YouTubeVideo.serializer())
    private val strings = ListSerializer(String.serializer())

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Newest first. */
    fun watched(context: Context): List<YouTubeVideo> =
        runCatching { json.decodeFromString(videos, prefs(context).getString(WATCHED, null) ?: "[]") }.getOrDefault(emptyList())

    fun add(
        context: Context,
        video: YouTubeVideo,
    ) {
        val current = watched(context)
        val old = current.firstOrNull { it.id == video.id }
        // A video opened from a channel page knows less about itself than the same one opened from the search.
        val merged =
            video.copy(
                channel = video.channel.ifBlank { old?.channel.orEmpty() },
                channelId = video.channelId ?: old?.channelId,
                channelAvatar = video.channelAvatar ?: old?.channelAvatar,
                length = video.length.ifBlank { old?.length.orEmpty() },
            )
        val updated = listOf(merged) + current.filterNot { it.id == video.id }
        updated.drop(MAX_WATCHED).forEach {
            if (YouTubeDownloads.find(it.id) == null) ResumeStore.remove(context, youTubeVideoUri(it.id))
        }
        prefs(context).edit { putString(WATCHED, json.encodeToString(videos, updated.take(MAX_WATCHED))) }
    }

    fun remove(
        context: Context,
        videoId: String,
    ) {
        prefs(context).edit { putString(WATCHED, json.encodeToString(videos, watched(context).filterNot { it.id == videoId })) }
        ResumeStore.remove(context, youTubeVideoUri(videoId))
    }

    /** Videos stopped partway, newest first, with the place they were stopped at. */
    fun unfinished(context: Context): List<Pair<YouTubeVideo, ResumeState>> =
        watched(context).mapNotNull { video ->
            val uri = youTubeVideoUri(video.id)
            if (ResumeStore.startPosition(context, uri) <= 0) return@mapNotNull null
            ResumeStore.get(context, uri)?.takeIf { it.durationMs > 0 }?.let { video to it }
        }

    /** The queries saved before the search became common with the music; they are given out once. */
    fun takeQueries(context: Context): List<String> {
        val prefs = prefs(context)
        val saved = prefs.getString(QUERIES, null) ?: return emptyList()
        prefs.edit { remove(QUERIES) }
        return runCatching { json.decodeFromString(strings, saved) }.getOrDefault(emptyList())
    }
}
