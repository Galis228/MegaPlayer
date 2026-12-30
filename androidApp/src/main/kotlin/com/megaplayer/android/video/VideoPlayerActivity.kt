package com.megaplayer.android.video

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.megaplayer.android.youtube.youTubeVideo
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.RecoloredTheme

/** The player for videos from the phone. The ones from YouTube play in [VideoSheet], inside the app. */
@UnstableApi
class VideoPlayerActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer
    private lateinit var videoWindow: VideoWindow
    private var inPip by mutableStateOf(false)
    private var orientationLocked = false

    /** Closed by the user, and not by the system or by another screen that took the video over. */
    private var closed = false
    private var takenOver = false

    /** The file picker is open, and whether it was the picker that stopped the video. */
    private var picking = false
    private var pausedByPicker = false

    /** Choosing a file is not leaving the app, so before Android 12 the small window must not open for it. */
    private val subtitleFile =
        object : ActivityResultContracts.OpenDocument() {
            override fun createIntent(
                context: Context,
                input: Array<String>,
            ): Intent = super.createIntent(context, input).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        }

    private val pickSubtitle =
        registerForActivityResult(subtitleFile) { uri ->
            if (uri != null) VideoPlayback.attachSubtitle(this, uri)
            if (pausedByPicker && !takenOver) player.play()
            picking = false
            pausedByPicker = false
        }

    private val host =
        object : VideoScreenHost {
            override var brightness: Float
                get() = videoWindow.brightness
                set(value) {
                    videoWindow.brightness = value
                }

            override fun onFullscreen() = Unit

            override fun onBack() = close()

            override val onPip: (() -> Unit)?
                get() = if (videoWindow.canEnterPip) ({ videoWindow.enterPip(player) }) else null

            override fun onRotate() {
                orientationLocked = true
                requestedOrientation =
                    if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
            }

            override fun onPickSubtitle() {
                picking = true
                pickSubtitle.launch(arrayOf("application/x-subrip", "text/vtt", "text/*", "application/octet-stream", "*/*"))
            }

            override fun onPlaybackChanged() = updatePip()

            override fun onVideoSize(size: VideoSize) {
                if (size.width == 0 || size.height == 0) return
                if (!orientationLocked) {
                    requestedOrientation =
                        if (size.width * size.pixelWidthHeightRatio >= size.height) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        }
                }
                updatePip()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        videoWindow = VideoWindow(this)
        videoWindow.hideBars()
        // There is one player, so a second screen of it takes the place of the first.
        shown?.takeOver()
        shown = this
        player = VideoPlayerHolder.get(this)
        play(intent, fresh = savedInstanceState == null)

        setContent {
            val context = LocalContext.current
            val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            RecoloredTheme(colorScheme = if (dynamic) dynamicDarkColorScheme(context) else darkColorScheme()) {
                BackHandler(onBack = host::onBack)
                PlayerScreen(player, host, youTube = null, compact = false, pictureOnly = inPip)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        play(intent, fresh = true)
    }

    /** Without anything to play in [intent] this shows what already plays. */
    private fun play(
        intent: Intent,
        fresh: Boolean,
    ) {
        val uris = intent.getStringArrayListExtra(EXTRA_URIS)?.map(Uri::parse) ?: listOfNotNull(intent.data)
        if (uris.isNotEmpty() && (fresh || player.mediaItemCount == 0)) {
            VideoPlayback.playFiles(this, uris, intent.getStringArrayListExtra(EXTRA_TITLES), intent.getIntExtra(EXTRA_INDEX, 0))
            orientationLocked = false
        } else if (player.mediaItemCount == 0 || player.currentMediaItem?.youTubeVideo != null) {
            takenOver = player.mediaItemCount > 0
            finish()
        }
    }

    private fun updatePip() = videoWindow.updatePip(player, auto = !takenOver && Settings.shared.videoAutoPip && player.isPlaying)

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Newer versions of Android do this by themselves.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && Settings.shared.videoAutoPip && player.isPlaying && !isFinishing) {
            videoWindow.enterPip(player)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    override fun onStart() {
        super.onStart()
        if (takenOver) return
        InAppVideo.hide()
        VideoPlayback.onShown(this)
        videoWindow.hideBars()
    }

    override fun onStop() {
        super.onStop()
        if (isFinishing || isChangingConfigurations) return
        val wasGoing = player.isGoing
        VideoPlayback.onHidden(this, audioOnly = false)
        if (picking && wasGoing && !player.playWhenReady) pausedByPicker = true
    }

    override fun onDestroy() {
        if (shown === this) shown = null
        if (isFinishing && !takenOver) {
            VideoPlayback.saveProgress(this)
            // The icon of the app closes the screens above its first one; the video goes on in the small player there.
            if (closed || !player.isGoing || !InAppVideo.show()) VideoPlayerHolder.stop(this)
        }
        super.onDestroy()
    }

    private fun close() {
        closed = true
        finish()
    }

    private fun takeOver() {
        takenOver = true
        updatePip()
        finish()
    }

    companion object {
        private const val EXTRA_URIS = "uris"
        private const val EXTRA_TITLES = "titles"
        private const val EXTRA_INDEX = "index"

        private var shown: VideoPlayerActivity? = null

        /** Closes the screen without stopping the player, which another screen is about to use. */
        fun giveWay() {
            shown?.takeOver()
            shown = null
        }

        fun open(
            context: Context,
            videos: List<VideoItem>,
            index: Int,
        ) {
            val from = (index - 100).coerceAtLeast(0)
            val queue = videos.subList(from, minOf(videos.size, from + 300))
            context.startActivity(
                Intent(context, VideoPlayerActivity::class.java)
                    .putStringArrayListExtra(EXTRA_URIS, ArrayList(queue.map { it.uri.toString() }))
                    .putStringArrayListExtra(EXTRA_TITLES, ArrayList(queue.map { it.title }))
                    .putExtra(EXTRA_INDEX, index - from),
            )
        }
    }
}
