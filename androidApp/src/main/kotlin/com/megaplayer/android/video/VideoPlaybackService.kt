package com.megaplayer.android.video

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.megaplayer.android.MainActivity
import com.megaplayer.android.youtube.youTubeVideo

/** Keeps local video audio alive in the background with a media notification. */
@UnstableApi
class VideoPlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = VideoPlayerHolder.get(this)
        session =
            MediaSession
                .Builder(this, player)
                .setId("megaplayer-video")
                .setSessionActivity(screenOf(player.currentMediaItem))
                .build()
                .also { addSession(it) }
        player.addListener(itemListener)
    }

    private val itemListener =
        object : Player.Listener {
            override fun onMediaItemTransition(
                mediaItem: MediaItem?,
                reason: Int,
            ) {
                session?.setSessionActivity(screenOf(mediaItem))
            }
        }

    /** What the notification opens: the app for a video from YouTube, the player for one from the phone. */
    private fun screenOf(item: MediaItem?): PendingIntent {
        val youTube = item?.youTubeVideo != null
        val intent =
            if (youTube) {
                Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_VIDEO)
            } else {
                Intent(this, VideoPlayerActivity::class.java)
            }
        return PendingIntent.getActivity(
            this,
            if (youTube) 1 else 0,
            intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        VideoPlayerHolder.peek()?.removeListener(itemListener)
        session?.let {
            removeSession(it)
            it.release()
        }
        session = null
        super.onDestroy()
    }
}
