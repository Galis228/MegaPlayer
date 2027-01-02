package com.megaplayer.android.video

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.megaplayer.android.youtube.YouTubeSponsorBlock
import com.megaplayer.android.youtube.youTubeVideo
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.VideoRepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** Keeps the video player in step with the settings, also while a video plays. */
@UnstableApi
internal class VideoPlayerRules(
    private val player: ExoPlayer,
) : Player.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Counts to the next video while its overlay is shown. */
    val countdown = VideoCountdown(scope, ::goOn)

    /** What the count leads to. */
    var next by mutableStateOf<MediaItem?>(null)
        private set

    /** The video is over and nothing followed it, so "play" starts it again. */
    var finished by mutableStateOf(false)
        private set

    /** The screens that show the picture. One may appear before the other is gone. */
    private val viewers = mutableSetOf<Any>()

    /** The same with the mini player and the small window, which have no room for the count. */
    private val shown = mutableSetOf<Any>()

    fun start() {
        player.addListener(this)
        scope.launch { snapshotFlow { Settings.shared.videoRepeatMode }.collect { player.repeatMode = it.player } }
        scope.launch {
            snapshotFlow { Settings.shared.videoAutoplayNext to Settings.shared.videoNextCountdownSeconds }.collect { update() }
        }
        scope.launch {
            snapshotFlow { Settings.shared.youtubeSponsorBlock }.filter { it }.collect {
                player.currentMediaItem?.youTubeVideo?.let { YouTubeSponsorBlock.load(it.id, scope) }
            }
        }
    }

    fun stop() {
        countdown.cancel()
        scope.cancel()
        player.removeListener(this)
    }

    fun setSeen(
        viewer: Any,
        seen: Boolean,
    ) {
        if (seen) viewers += viewer else viewers -= viewer
        update()
    }

    fun setShown(
        viewer: Any,
        isShown: Boolean,
    ) {
        if (isShown) shown += viewer else shown -= viewer
        update()
    }

    private fun end(seen: Boolean = viewers.isNotEmpty()): VideoEnd {
        val following = player.nextMediaItemIndex
        return videoEnd(
            sleeps = VideoSleepTimer.untilEnd,
            autoplay = Settings.shared.videoAutoplayNext,
            repeatMode = player.repeatMode,
            // A single video that repeats follows itself.
            hasNext = following != C.INDEX_UNSET && following != player.currentMediaItemIndex,
            seen = seen,
            countdownSeconds = Settings.shared.videoNextCountdownSeconds,
        )
    }

    /** Tells the player whether to wait at the end of the video. A count that has lost its reason ends without going on. */
    fun update() {
        player.pauseAtEndOfMediaItems = end() != VideoEnd.GO_ON
        if (countdown.left == null) return
        // A video put into the mini player while it counts still goes on with the next one.
        if (end(seen = shown.isNotEmpty()) ==
            VideoEnd.COUNT_DOWN
        ) {
            next = player.getMediaItemAt(player.nextMediaItemIndex)
        } else {
            countdown.cancel()
        }
    }

    /** Starts the next video. */
    fun goOn() {
        countdown.cancel()
        finished = false
        player.seekToNextMediaItem()
        player.play()
    }

    override fun onPlayWhenReadyChanged(
        playWhenReady: Boolean,
        reason: Int,
    ) {
        if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
            onEnd()
        } else if (playWhenReady && finished) {
            // The player itself would go on with the next video.
            countdown.cancel()
            finished = false
            player.seekTo(player.currentMediaItemIndex, 0L)
        }
    }

    private fun onEnd() {
        when (end()) {
            // The reason to wait went away in the last moment.
            VideoEnd.GO_ON -> {
                goOn()
            }

            VideoEnd.COUNT_DOWN -> {
                finished = true
                next = player.getMediaItemAt(player.nextMediaItemIndex)
                countdown.start(Settings.shared.videoNextCountdownSeconds)
            }

            VideoEnd.STOP -> {
                // In the morning after the sleep timer the next video is the wanted one.
                finished = !VideoSleepTimer.untilEnd
            }
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        countdown.cancel()
        finished = false
    }

    override fun onRepeatModeChanged(repeatMode: Int) = update()

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) = update()

    override fun onTimelineChanged(
        timeline: Timeline,
        reason: Int,
    ) = update()
}

private val VideoRepeatMode.player: Int
    get() =
        when (this) {
            VideoRepeatMode.OFF -> Player.REPEAT_MODE_OFF
            VideoRepeatMode.ONE -> Player.REPEAT_MODE_ONE
            VideoRepeatMode.ALL -> Player.REPEAT_MODE_ALL
        }
