package com.megaplayer.android.video

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.youtube.YouTubeCaptions
import com.megaplayer.android.youtube.YouTubeStreams
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.toMediaItem
import com.megaplayer.shared.settings.Settings
import java.util.Locale

/** What plays in the one video player, whichever screen shows it. */
@UnstableApi
internal object VideoPlayback {
    /** Where the video went on from, offered to be started over for a few seconds. */
    var resumedFrom by mutableStateOf<Long?>(null)

    /** The chosen speed, which holding a finger on the picture changes only for that moment. */
    var savedSpeed = 1f

    fun playYouTube(
        context: Context,
        videos: List<YouTubeVideo>,
    ) {
        YouTubeStreams.audioOnly = false
        // Streaming with the screen off also has to keep Wi-Fi awake.
        play(context, videos.map { it.toMediaItem() }, 0, C.WAKE_MODE_NETWORK)
    }

    fun playFiles(
        context: Context,
        uris: List<Uri>,
        titles: List<String>?,
        index: Int,
    ) {
        // Chosen for a video from YouTube, it would keep a file playing after its screen is gone.
        YouTubeStreams.audioOnly = false
        play(
            context,
            uris.mapIndexed { i, uri -> buildItem(uri, titles?.getOrNull(i) ?: displayName(context, uri)) },
            index,
            C.WAKE_MODE_LOCAL,
        )
    }

    private fun play(
        context: Context,
        items: List<MediaItem>,
        index: Int,
        wakeMode: Int,
    ) {
        if (items.isEmpty()) return
        saveProgress(context)
        val player = VideoPlayerHolder.get(context)
        context.startService(Intent(context, VideoPlaybackService::class.java))
        player.setWakeMode(wakeMode)
        val startIndex = index.coerceIn(items.indices)
        val uri = items[startIndex].localConfiguration!!.uri
        val startPosition = ResumeStore.startPosition(context, uri)
        val lastSpeed = if (Settings.shared.videoRememberSpeed) ResumeStore.get(context, uri)?.speed?.takeIf { it in 0.25f..4f } else null
        savedSpeed = lastSpeed ?: Settings.shared.videoDefaultSpeed
        YouTubeStreams.forgetPosition()
        player.setMediaItems(items, startIndex, startPosition)
        player.setPlaybackSpeed(savedSpeed)
        val languages = if (wakeMode == C.WAKE_MODE_LOCAL) YouTubeCaptions.fileLanguages(context) else emptyList()
        val wantedText = player.trackSelectionParameters
        // Without a wish of the user the languages come from the settings of Android.
        if (languages.isNotEmpty() || wantedText.selectUndeterminedTextLanguage) {
            val builder =
                wantedText
                    .buildUpon()
                    .setPreferredTextLanguages(*languages.toTypedArray())
                    .setSelectUndeterminedTextLanguage(languages.isNotEmpty())
            if (languages.isNotEmpty()) builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            player.trackSelectionParameters = builder.build()
        }
        player.prepare()
        player.play()
        resumedFrom = startPosition.takeIf { it > 0 }
    }

    /** Plays [video] next to the current one, which stays reachable with "previous". */
    fun playNext(
        context: Context,
        video: YouTubeVideo,
    ) {
        val player = VideoPlayerHolder.peek() ?: return
        saveProgress(context)
        player.removeMediaItems(player.currentMediaItemIndex + 1, player.mediaItemCount)
        player.addMediaItem(video.toMediaItem())
        player.seekToNextMediaItem()
        player.play()
    }

    /** Opens the current video again with another quality, or with and without the picture. */
    fun reloadStreams(context: Context) {
        saveProgress(context)
        reloadStreams(VideoPlayerHolder.peek() ?: return)
    }

    fun reloadStreams(player: Player) {
        val item = player.currentMediaItem ?: return
        val index = player.currentMediaItemIndex
        val position = player.currentPosition
        player.replaceMediaItem(index, item)
        player.seekTo(index, position)
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
    }

    fun saveProgress(context: Context) = VideoPlayerHolder.saveProgress(context, savedSpeed)

    /** With the screen off only the sound goes on, so frames that nobody sees are not decoded. */
    fun setPicture(on: Boolean) {
        val player = VideoPlayerHolder.peek() ?: return
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !on)
                .build()
    }

    /** The screen with the video is back. After a long pause the service with the controls in the shade is gone. */
    fun onShown(context: Context) {
        val player = VideoPlayerHolder.peek() ?: return
        setPicture(true)
        if (player.mediaItemCount == 0) return
        try {
            context.startService(Intent(context, VideoPlaybackService::class.java))
        } catch (_: IllegalStateException) {
            // The app went to the background again in the same moment; the video itself plays without the service.
        }
    }

    /** The screen with the video is gone: the sound goes on if that is wanted, otherwise the video waits. */
    fun onHidden(
        context: Context,
        audioOnly: Boolean,
    ) {
        val player = VideoPlayerHolder.peek() ?: return
        saveProgress(context)
        val goesOn = (Settings.shared.videoBackgroundPlay || audioOnly) && player.isGoing
        if (goesOn) setPicture(false) else player.pause()
    }

    private fun buildItem(
        uri: Uri,
        title: String,
    ): MediaItem =
        MediaItem
            .Builder()
            .setUri(uri)
            .setMediaId(uri.toString())
            .setMediaMetadata(
                MediaMetadata
                    .Builder()
                    .setTitle(title)
                    .setDisplayTitle(title)
                    .build(),
            ).build()

    private fun displayName(
        context: Context,
        uri: Uri,
    ): String =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()?.substringBeforeLast('.') ?: uri.lastPathSegment?.substringAfterLast('/') ?: ""

    /** Adds the subtitles in the file at [uri] to the current video and turns them on. */
    fun attachSubtitle(
        context: Context,
        uri: Uri,
    ) {
        val player = VideoPlayerHolder.peek() ?: return
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val name =
            displayName(context, uri).lowercase(Locale.ROOT) + "." +
                (uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase(Locale.ROOT) ?: "")
        val fullName =
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()?.lowercase(Locale.ROOT) ?: name
        val mime =
            when {
                fullName.endsWith(".vtt") -> MimeTypes.TEXT_VTT
                fullName.endsWith(".ass") || fullName.endsWith(".ssa") -> MimeTypes.TEXT_SSA
                fullName.endsWith(".ttml") || fullName.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
                else -> MimeTypes.APPLICATION_SUBRIP
            }
        val index = player.currentMediaItemIndex
        val current = player.currentMediaItem ?: return
        val position = player.currentPosition
        val subtitle =
            MediaItem.SubtitleConfiguration
                .Builder(uri)
                .setMimeType(mime)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .setLabel(fullName.substringBeforeLast('.'))
                .build()
        val updated =
            current
                .buildUpon()
                .setSubtitleConfigurations((current.localConfiguration?.subtitleConfigurations.orEmpty()) + subtitle)
                .build()
        val wasPlaying = player.playWhenReady
        player.replaceMediaItem(index, updated)
        player.seekTo(index, position)
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
        player.playWhenReady = wasPlaying
    }
}

/** Playing or about to: unlike [Player.isPlaying] this also holds while the video loads. */
internal val Player.isGoing: Boolean
    get() = playWhenReady && (playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_READY)
