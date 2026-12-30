package com.megaplayer.android.video

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.megaplayer.android.youtube.YouTubeMediaSourceFactory
import com.megaplayer.android.youtube.YouTubePlaybackListener
import com.megaplayer.android.youtube.youTubeVideo

/**
 * One ExoPlayer for local and YouTube video, shared by the player screen and the background service,
 * so audio keeps going when the screen is off without rebuilding the player.
 */
@SuppressLint("StaticFieldLeak")
object VideoPlayerHolder {
    private var player: ExoPlayer? = null

    @UnstableApi
    internal var rules: VideoPlayerRules? = null
        private set

    @UnstableApi
    fun get(context: Context): ExoPlayer =
        player ?: ExoPlayer
            .Builder(context.applicationContext)
            .setMediaSourceFactory(YouTubeMediaSourceFactory(context.applicationContext))
            .setLoadControl(quickStartLoadControl())
            .setRenderersFactory(
                DefaultRenderersFactory(context.applicationContext)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                    .setEnableDecoderFallback(true),
            ).setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            ).setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
            .also {
                it.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                it.addListener(QueueProgressListener(context.applicationContext, it))
                it.addListener(YouTubePlaybackListener(context.applicationContext, it))
                player = it
                // Before the sleep timer, which forgets at the end of a video that it was waiting for it.
                rules = VideoPlayerRules(it).apply { start() }
                it.addListener(VideoSleepTimer.EndListener())
            }

    fun peek(): ExoPlayer? = player

    /** Remembers where the current video is, with [speed] when it differs from what plays right now. */
    @UnstableApi
    fun saveProgress(
        context: Context,
        speed: Float? = null,
    ) {
        val player = player ?: return
        val item = player.currentMediaItem ?: return
        val uri = item.localConfiguration?.uri ?: return
        // A live stream has no place to come back to.
        if (item.youTubeVideo?.isLive == true) return
        // A video that never loaded, for example without internet, must not erase what was saved about it.
        val loaded = player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_ENDED
        if (player.duration == C.TIME_UNSET && !loaded) return
        ResumeStore.save(
            context,
            uri,
            player.currentPosition,
            player.duration.takeIf { it != C.TIME_UNSET } ?: 0L,
            item.mediaMetadata.title
                ?.toString()
                .orEmpty(),
            speed ?: player.playbackParameters.speed,
        )
    }

    /** Ends playback and empties the player, which stays ready for the next video. */
    @UnstableApi
    fun stop(context: Context) {
        VideoSleepTimer.cancel(player)
        player?.stop()
        player?.clearMediaItems()
        context.stopService(Intent(context, VideoPlaybackService::class.java))
    }

    @UnstableApi
    fun release(context: Context) {
        VideoSleepTimer.cancel(player)
        context.stopService(Intent(context, VideoPlaybackService::class.java))
        rules?.stop()
        rules = null
        player?.release()
        player = null
    }
}

/**
 * Keeps each file's own position when the queue moves on, whether by the buttons, the notification or on its own.
 * Registered before any screen listener, so screens already see the restored position.
 */
private class QueueProgressListener(
    private val context: Context,
    private val player: ExoPlayer,
) : Player.Listener {
    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        if (reason != Player.DISCONTINUITY_REASON_AUTO_TRANSITION && reason != Player.DISCONTINUITY_REASON_SEEK) return
        if (oldPosition.mediaItemIndex == newPosition.mediaItemIndex) return
        val item = oldPosition.mediaItem ?: return
        val uri = item.localConfiguration?.uri ?: return
        if (item.youTubeVideo?.isLive == true) return
        val timeline = player.currentTimeline
        if (oldPosition.mediaItemIndex >= timeline.windowCount) return
        val saved = ResumeStore.get(context, uri)
        val duration =
            timeline
                .getWindow(oldPosition.mediaItemIndex, Timeline.Window())
                .durationMs
                .takeIf { it != C.TIME_UNSET } ?: saved?.durationMs ?: 0L
        // A file that never loaded has nothing to save and must not lose its old position.
        if (duration <= 0) return
        ResumeStore.save(
            context,
            uri,
            oldPosition.positionMs,
            duration,
            item.mediaMetadata.title
                ?.toString()
                .orEmpty(),
            saved?.speed ?: 1f,
        )
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) return
        val uri = mediaItem?.localConfiguration?.uri ?: return
        val start = ResumeStore.startPosition(context, uri)
        if (start > 0 && player.currentPosition < 1_000) player.seekTo(start)
        // An unplayable file leaves the player idle, and moving to the next one does not start it again.
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
    }
}

/** Starts with half a second of video instead of a whole one; after a stall it waits for more. */
@UnstableApi
internal fun quickStartLoadControl(): DefaultLoadControl =
    DefaultLoadControl
        .Builder()
        .setBufferDurationsMs(
            DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
            DefaultLoadControl.DEFAULT_MAX_BUFFER_MS,
            500,
            DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
        ).build()
