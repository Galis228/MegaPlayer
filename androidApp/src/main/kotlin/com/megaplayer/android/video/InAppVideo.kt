package com.megaplayer.android.video

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.youtube.YouTubeVideo

/** The video inside the app: spread over the screen with its page, or collapsed into the bar at the bottom. */
@UnstableApi
object InAppVideo {
    var visible by mutableStateOf(false)
        private set
    var expanded by mutableStateOf(false)
        private set

    /** Asked for with the button; a phone held sideways shows the full screen without it. */
    internal var fullscreen by mutableStateOf(false)
        private set
    internal var orientation by mutableIntStateOf(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
        private set

    /** Whether the app is there to show the video. */
    internal var hosted = false

    /** Plays [videos] from [index]; the ones before it are left out, as "previous" is for what was watched. */
    fun open(
        context: Context,
        videos: List<YouTubeVideo>,
        index: Int = 0,
    ) {
        val queue = videos.drop(index).take(50)
        if (queue.isEmpty()) return
        VideoPlayerActivity.giveWay()
        leaveFullscreen()
        VideoPlayback.playYouTube(context, queue)
        VideoPlayback.setPicture(true)
        visible = true
        expanded = true
    }

    /** Shows what already plays in the bar. False when the app is not there to do it. */
    fun show(): Boolean {
        if (!hosted) return false
        expanded = false
        visible = true
        VideoPlayback.setPicture(true)
        return true
    }

    /** Puts the video that was open the last time into the bar, paused. */
    internal fun restore(context: Context) {
        if (visible || !VideoPlayback.restore(context)) return
        expanded = false
        visible = true
    }

    fun expand() {
        if (visible) expanded = true
    }

    /** One that failed to open is closed instead. */
    fun collapse(context: Context) {
        val player = VideoPlayerHolder.peek()
        leaveFullscreen()
        if (player == null || player.playerError != null || player.mediaItemCount == 0) close(context) else expanded = false
    }

    /** Only takes the picture away; the video goes on elsewhere. */
    fun hide() {
        leaveFullscreen()
        expanded = false
        visible = false
    }

    /** Ends the video that is shown here, for good. */
    fun close(context: Context) {
        if (!visible) return
        leave(context)
        VideoSession.clear(context)
    }

    /** The app is closed, not the video: it waits in the bar for the next time. */
    internal fun leave(context: Context) {
        if (!visible) return
        hide()
        VideoPlayback.saveProgress(context)
        VideoPlayerHolder.stop(context)
    }

    /** [roomy] screens show the page in any position, so leaving the full screen does not turn them. */
    internal fun showFullscreen(
        on: Boolean,
        roomy: Boolean,
    ) {
        fullscreen = on
        val size = VideoPlayerHolder.peek()?.videoSize
        orientation =
            when {
                !on && roomy -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

                !on -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

                // A vertical video fills the screen as it is held.
                size != null && size.height > size.width -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

                else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
    }

    internal fun rotate(landscape: Boolean) {
        fullscreen = true
        orientation =
            if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    private fun leaveFullscreen() {
        fullscreen = false
        orientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}
