package com.megaplayer.android.video

import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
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

    fun start() {
        player.addListener(this)
        scope.launch { snapshotFlow { Settings.shared.videoRepeatMode }.collect { player.repeatMode = it.player } }
        scope.launch { snapshotFlow { Settings.shared.videoAutoplayNext }.collect { applyTo(player) } }
        scope.launch {
            snapshotFlow { Settings.shared.youtubeSponsorBlock }.filter { it }.collect {
                player.currentMediaItem?.youTubeVideo?.let { YouTubeSponsorBlock.load(it.id, scope) }
            }
        }
    }

    fun stop() {
        scope.cancel()
        player.removeListener(this)
    }

    override fun onRepeatModeChanged(repeatMode: Int) = applyTo(player)

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) = applyTo(player)

    companion object {
        /** Whether the player waits at the end of a video instead of going on by itself. */
        fun applyTo(player: ExoPlayer) {
            player.pauseAtEndOfMediaItems =
                stopsAtEnd(VideoSleepTimer.untilEnd, Settings.shared.videoAutoplayNext, player.repeatMode)
        }

        internal fun stopsAtEnd(
            sleeps: Boolean,
            autoplay: Boolean,
            repeatMode: Int,
        ): Boolean = sleeps || (!autoplay && repeatMode == Player.REPEAT_MODE_OFF)
    }
}

private val VideoRepeatMode.player: Int
    get() =
        when (this) {
            VideoRepeatMode.OFF -> Player.REPEAT_MODE_OFF
            VideoRepeatMode.ONE -> Player.REPEAT_MODE_ONE
            VideoRepeatMode.ALL -> Player.REPEAT_MODE_ALL
        }
