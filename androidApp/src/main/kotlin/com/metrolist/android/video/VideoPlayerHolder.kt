package com.metrolist.android.video

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters

/**
 * One ExoPlayer for local video, shared by the player screen and the background service,
 * so audio keeps going when the screen is off without rebuilding the player.
 */
@SuppressLint("StaticFieldLeak")
object VideoPlayerHolder {
    private var player: ExoPlayer? = null

    @UnstableApi
    fun get(context: Context): ExoPlayer =
        player ?: ExoPlayer
            .Builder(context.applicationContext)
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
                player = it
            }

    fun peek(): ExoPlayer? = player

    fun release(context: Context) {
        context.stopService(Intent(context, VideoPlaybackService::class.java))
        player?.release()
        player = null
    }
}
