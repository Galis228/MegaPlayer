package com.megaplayer.android.video

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Stops the video after a while. Belongs to the app, so it goes on when the player is collapsed. */
@UnstableApi
internal object VideoSleepTimer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    /** What is left, or null when the timer is off. */
    var label by mutableStateOf<String?>(null)
        private set

    /** Waits for the end of the video. */
    var untilEnd = false
        private set

    /** Zero turns the timer off, a negative number waits for the end of the video. */
    fun set(
        player: ExoPlayer,
        minutes: Int,
    ) {
        cancel(player)
        when {
            minutes == 0 -> {
                Unit
            }

            minutes < 0 -> {
                untilEnd = true
                VideoPlayerRules.applyTo(player)
                label = "до конца видео"
            }

            else -> {
                val end = System.currentTimeMillis() + minutes * 60_000L
                job =
                    scope.launch {
                        while (isActive) {
                            val left = end - System.currentTimeMillis()
                            if (left <= 0) break
                            label = formatDuration(left)
                            delay(1000)
                        }
                        // Fade out over a few seconds instead of cutting the sound.
                        val start = player.volume
                        for (i in 10 downTo 0) {
                            player.volume = start * i / 10f
                            delay(300)
                        }
                        player.pause()
                        player.volume = start
                        label = null
                    }
            }
        }
    }

    fun cancel(player: ExoPlayer?) {
        job?.cancel()
        job = null
        label = null
        player?.volume = 1f
        untilEnd = false
        player?.let(VideoPlayerRules::applyTo)
    }

    /** "Until the end of the video" fires once; later videos play on as usual. */
    class EndListener(
        private val player: ExoPlayer,
    ) : Player.Listener {
        override fun onPlayWhenReadyChanged(
            playWhenReady: Boolean,
            reason: Int,
        ) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) onEndReached()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) onEndReached()
        }

        private fun onEndReached() {
            if (!untilEnd) return
            untilEnd = false
            VideoPlayerRules.applyTo(player)
            label = null
        }
    }
}
