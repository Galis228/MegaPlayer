package com.megaplayer.android.video

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.megaplayer.android.MainActivity
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.youtube.AppSection
import com.megaplayer.android.youtube.WatchDetails
import com.megaplayer.android.youtube.YouTubeActions
import com.megaplayer.android.youtube.YouTubeColorScheme
import com.megaplayer.android.youtube.YouTubeRed
import com.megaplayer.android.youtube.YouTubeSection
import com.megaplayer.android.youtube.YouTubeShort
import com.megaplayer.android.youtube.YouTubeSponsorBlock
import com.megaplayer.android.youtube.YouTubeStreams
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.YouTubeWatchViewModel
import com.megaplayer.android.youtube.shareUrl
import com.megaplayer.android.youtube.toMediaItem
import com.megaplayer.android.youtube.youTubeVideo
import com.megaplayer.shared.playback.PlaybackFailureCategory
import com.megaplayer.shared.playback.PlaybackFailureClassifier
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.delay
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import android.provider.Settings as SystemSettings

@UnstableApi
class VideoPlayerActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer
    private var inPip by mutableStateOf(false)

    /** Playback goes on in the small player inside the app, so closing this screen must not stop it. */
    private var handedOver = false

    /** YouTube videos show their page under the picture until the full screen is asked for. */
    private var fullscreen by mutableStateOf(false)
    private var pageShown = false
    private val watch by viewModels<YouTubeWatchViewModel>()

    private val queueListener =
        object : Player.Listener {
            override fun onMediaItemTransition(
                mediaItem: MediaItem?,
                reason: Int,
            ) = watch.show(mediaItem?.youTubeVideo)
        }

    private val pickSubtitle =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) attachSubtitle(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        hideSystemBars()

        player = VideoPlayerHolder.get(this)
        startService(Intent(this, VideoPlaybackService::class.java))
        player.addListener(queueListener)
        if (VideoMiniPlayer.visible) saveProgress()
        loadFromIntent(intent, fresh = savedInstanceState == null)
        watch.show(player.currentMediaItem?.youTubeVideo)

        setContent {
            val context = LocalContext.current
            val scheme =
                when {
                    watch.video != null -> YouTubeColorScheme
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicDarkColorScheme(context)
                    else -> darkColorScheme()
                }
            MaterialTheme(colorScheme = scheme) {
                val portrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
                val youTube = watch.video != null
                val showPage = youTube && portrait && !fullscreen && !inPip
                LaunchedEffect(showPage) {
                    pageShown = showPage
                    updateSystemBars()
                }
                QueueNextVideo()
                Column(Modifier.fillMaxSize().background(Color.Black)) {
                    // One place for the picture in both layouts, so switching them does not interrupt it.
                    Box(if (showPage) Modifier.statusBarsPadding().fillMaxWidth().aspectRatio(16f / 9f) else Modifier.weight(1f)) {
                        PlayerScreen(
                            player = player,
                            inPip = inPip,
                            sleepLabel = VideoSleepTimer.label,
                            youTube = watch.video,
                            compact = showPage,
                            onFullscreen = { showFullscreen(showPage) },
                            onBack = {
                                when {
                                    showPage -> minimize()
                                    youTube -> showFullscreen(false)
                                    else -> finishPlayback()
                                }
                            },
                            onPip = { enterPip() },
                            onPickSubtitle = {
                                pickSubtitle.launch(
                                    arrayOf("application/x-subrip", "text/vtt", "text/*", "application/octet-stream", "*/*"),
                                )
                            },
                            onSleep = { minutes -> VideoSleepTimer.set(player, minutes) },
                            onRotate = { rotate() },
                        )
                    }
                    if (showPage) {
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                            WatchDetails(
                                viewModel = watch,
                                actions = YouTubeActions(onVideo = ::playRelated, onChannel = ::openChannel, onShort = ::openShort),
                                audioOnly = YouTubeStreams.audioOnly,
                                onAudioOnly = {
                                    YouTubeStreams.audioOnly = !YouTubeStreams.audioOnly
                                    reloadStreams()
                                },
                                onPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ({ enterPip() }) else null,
                                onShare = { watch.video?.let { shareText(shareUrl(it.id)) } },
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }

    /** Queues the first related video, so "next" works and playback goes on by itself. */
    @Composable
    private fun QueueNextVideo() {
        val related = watch.related.items
        LaunchedEffect(watch.video?.id, related) {
            if (watch.video == null || watch.video != player.currentMediaItem?.youTubeVideo ||
                player.hasNextMediaItem()
            ) {
                return@LaunchedEffect
            }
            val queued = (0 until player.mediaItemCount).mapNotNullTo(HashSet()) { player.getMediaItemAt(it).youTubeVideo?.id }
            watch.next(queued)?.let { player.addMediaItem(it.toMediaItem()) }
        }
    }

    /** Plays [video] next to the current one, which stays reachable with "previous". */
    private fun playRelated(video: YouTubeVideo) {
        saveProgress()
        player.removeMediaItems(player.currentMediaItemIndex + 1, player.mediaItemCount)
        player.addMediaItem(video.toMediaItem())
        player.seekToNextMediaItem()
        player.play()
    }

    /** Opens the current video again with another quality, or with and without the picture. */
    internal fun reloadStreams() {
        val item = player.currentMediaItem ?: return
        saveProgress()
        val index = player.currentMediaItemIndex
        val position = player.currentPosition
        player.replaceMediaItem(index, item)
        player.seekTo(index, position)
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
    }

    private fun showFullscreen(on: Boolean) {
        fullscreen = on
        val size = player.videoSize
        requestedOrientation =
            when {
                !on -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

                // A vertical video fills the screen as it is held.
                size.height > size.width -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

                else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
    }

    /** Collapses the video into the bar at the bottom of the app. One that failed to open is closed. */
    private fun minimize() {
        if (player.playerError != null || player.mediaItemCount == 0) finishPlayback() else handOver(appIntent())
    }

    private fun openChannel(
        id: String,
        name: String,
    ) = handOver(MainActivity.youTubeChannelIntent(this, id, name))

    private fun openShort(short: YouTubeShort) {
        YouTubeSection.startShort = short
        YouTubeSection.select(this, AppSection.Shorts)
        startActivity(appIntent())
        finishPlayback()
    }

    private fun appIntent() =
        Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    /** Opens the app with the video going on in its small player. */
    private fun handOver(app: Intent) {
        saveProgress()
        handedOver = true
        // Otherwise Android would put the video into its own small window as well.
        updatePipParams()
        VideoMiniPlayer.show()
        startActivity(app)
        finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.data != null || intent.hasExtra(EXTRA_URIS) || intent.hasExtra(EXTRA_YOUTUBE)) {
            saveProgress()
            loadFromIntent(intent, fresh = true)
        }
    }

    private fun loadFromIntent(
        intent: Intent,
        fresh: Boolean,
    ) {
        val uris = intent.getStringArrayListExtra(EXTRA_URIS)?.map(Uri::parse)
        val titles = intent.getStringArrayListExtra(EXTRA_TITLES)
        val index = intent.getIntExtra(EXTRA_INDEX, 0)
        val videos =
            intent.getStringExtra(EXTRA_YOUTUBE)?.let { json ->
                runCatching { Json.decodeFromString(ListSerializer(YouTubeVideo.serializer()), json) }.getOrNull()
            }
        val items =
            when {
                !videos.isNullOrEmpty() -> videos.map { it.toMediaItem() }
                !uris.isNullOrEmpty() -> uris.mapIndexed { i, uri -> buildItem(uri, titles?.getOrNull(i) ?: displayName(uri)) }
                intent.data != null -> listOf(buildItem(intent.data!!, displayName(intent.data!!)))
                else -> emptyList()
            }
        if (items.isEmpty()) {
            if (player.mediaItemCount == 0) finish()
            savedSpeed = player.playbackParameters.speed
            return
        }
        if (!fresh && player.mediaItemCount > 0) {
            savedSpeed = player.playbackParameters.speed
            return
        }
        val startIndex = index.coerceIn(0, items.lastIndex)
        if (videos != null) {
            YouTubeStreams.audioOnly = false
            fullscreen = false
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        // Streaming with the screen off also has to keep Wi-Fi awake.
        player.setWakeMode(if (videos != null) C.WAKE_MODE_NETWORK else C.WAKE_MODE_LOCAL)
        val resume = ResumeStore.get(this, items[startIndex].localConfiguration!!.uri)
        val startPos = ResumeStore.startPosition(this, items[startIndex].localConfiguration!!.uri)
        player.setMediaItems(items, startIndex, startPos)
        savedSpeed = resume?.speed?.takeIf { it in 0.25f..4f } ?: 1f
        player.setPlaybackSpeed(savedSpeed)
        player.prepare()
        player.play()
        resumedFrom = if (startPos > 0) startPos else null
        orientationLocked = false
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

    private fun displayName(uri: Uri): String =
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()?.substringBeforeLast('.') ?: uri.lastPathSegment?.substringAfterLast('/') ?: ""

    private fun attachSubtitle(uri: Uri) {
        runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val name =
            displayName(uri).lowercase(Locale.ROOT) + "." +
                (uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase(Locale.ROOT) ?: "")
        val fullName =
            runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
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

    private var orientationLocked = false

    private fun rotate() {
        orientationLocked = true
        requestedOrientation =
            if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
    }

    internal fun onVideoSize(size: VideoSize) {
        if (size.width == 0 || size.height == 0) return
        if (!orientationLocked && watch.video == null) {
            requestedOrientation =
                if (size.width * size.pixelWidthHeightRatio >= size.height) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                }
        }
        updatePipParams()
    }

    private fun pipParams(): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val size = player.videoSize
        val ratio =
            if (size.width > 0 && size.height > 0) {
                val w = (size.width * size.pixelWidthHeightRatio).roundToInt()
                Rational(w, size.height).let {
                    // Android rejects ratios outside 1:2.39..2.39:1.
                    val value = it.toFloat()
                    when {
                        value > 2.39f -> Rational(239, 100)
                        value < 1 / 2.39f -> Rational(100, 239)
                        else -> it
                    }
                }
            } else {
                Rational(16, 9)
            }
        val builder = PictureInPictureParams.Builder().setAspectRatio(ratio)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(!handedOver && VideoSettings.autoPip(this) && player.isPlaying)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    internal fun updatePipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            pipParams()?.let { runCatching { setPictureInPictureParams(it) } }
        }
    }

    private fun enterPip(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val params = pipParams() ?: return false
        return runCatching { enterPictureInPictureMode(params) }.getOrDefault(false)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S &&
            !handedOver && VideoSettings.autoPip(this) && player.isPlaying
        ) {
            enterPip()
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
        VideoMiniPlayer.hide()
        YouTubeSponsorBlock.forgetSkip()
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                .build()
        updateSystemBars()
    }

    override fun onStop() {
        super.onStop()
        saveProgress()
        if (isFinishing) return
        if (inPip || isInPictureInPictureModeCompat()) {
            // Closing the PiP window stops the activity; treat that as leaving the video.
            if (!VideoSettings.backgroundPlay(this) && !playsAudioOnly()) player.pause()
            return
        }
        if ((VideoSettings.backgroundPlay(this) || playsAudioOnly()) && player.isPlaying) {
            // Audio only while the screen is off: skip decoding frames nobody sees.
            player.trackSelectionParameters =
                player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .build()
        } else {
            player.pause()
        }
    }

    private fun playsAudioOnly() = watch.video != null && YouTubeStreams.audioOnly

    private fun isInPictureInPictureModeCompat() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode

    override fun onDestroy() {
        player.removeListener(queueListener)
        if (isFinishing && !handedOver) {
            // Leaving the player (back or close) ends playback; only home or screen-off keeps it going.
            saveProgress()
            VideoPlayerHolder.stop(this)
        }
        super.onDestroy()
    }

    private fun finishPlayback() = finish()

    internal var resumedFrom: Long? by mutableStateOf(null)
    internal var savedSpeed = 1f

    internal fun saveProgress() = VideoPlayerHolder.saveProgress(this, savedSpeed)

    private fun updateSystemBars() {
        if (pageShown) {
            WindowInsetsControllerCompat(window, window.decorView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
                show(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            hideSystemBars()
        }
    }

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    internal fun setKeepScreenOn(on: Boolean) {
        if (on) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    internal fun currentBrightness(): Float {
        val value = window.attributes.screenBrightness
        if (value >= 0f) return value
        return runCatching {
            SystemSettings.System.getInt(contentResolver, SystemSettings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(0.5f)
    }

    internal fun setBrightness(value: Float) {
        window.attributes = window.attributes.apply { screenBrightness = value.coerceIn(0.01f, 1f) }
    }

    companion object {
        const val EXTRA_URIS = "uris"
        const val EXTRA_TITLES = "titles"
        const val EXTRA_INDEX = "index"
        const val EXTRA_YOUTUBE = "youtube"

        /** Plays [videos] from [index]; the ones before it are left out, as "previous" is for what was watched. */
        fun openYouTube(
            context: Context,
            videos: List<YouTubeVideo>,
            index: Int = 0,
        ) {
            val queue = videos.drop(index).take(50)
            context.startActivity(
                Intent(context, VideoPlayerActivity::class.java)
                    .putExtra(EXTRA_YOUTUBE, Json.encodeToString(ListSerializer(YouTubeVideo.serializer()), queue)),
            )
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

private val SponsorGreen = Color(0xFF00D400)

private enum class Sheet { None, Speed, Quality, Audio, Subtitles, Sleep, Settings, Queue }

private enum class DragMode { None, Seek, Brightness, Volume }

@UnstableApi
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerScreen(
    player: ExoPlayer,
    inPip: Boolean,
    sleepLabel: String?,
    youTube: YouTubeVideo?,
    compact: Boolean,
    onFullscreen: () -> Unit,
    onBack: () -> Unit,
    onPip: () -> Unit,
    onPickSubtitle: () -> Unit,
    onSleep: (Int) -> Unit,
    onRotate: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as VideoPlayerActivity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var position by remember { mutableLongStateOf(player.currentPosition) }
    var duration by remember { mutableLongStateOf(0L) }
    var buffered by remember { mutableLongStateOf(0L) }
    var title by remember {
        mutableStateOf(
            player.mediaMetadata.title
                ?.toString()
                .orEmpty(),
        )
    }
    var tracks by remember { mutableStateOf(player.currentTracks) }
    var speed by remember { mutableFloatStateOf(player.playbackParameters.speed) }
    var hasNext by remember { mutableStateOf(player.hasNextMediaItem()) }
    var hasPrev by remember { mutableStateOf(player.hasPreviousMediaItem()) }
    var error by remember { mutableStateOf<String?>(null) }
    var buffering by remember { mutableStateOf(player.playbackState == Player.STATE_BUFFERING) }

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var sheet by remember { mutableStateOf(Sheet.None) }
    var lastInteraction by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var dragMode by remember { mutableStateOf(DragMode.None) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var seekTarget by remember { mutableLongStateOf(0L) }
    var flash by remember { mutableStateOf<String?>(null) }
    var flashSide by remember { mutableIntStateOf(0) }
    var boosted by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf<Float?>(null) }
    val step = VideoSettings.seekStepSec(context)

    fun poke() {
        lastInteraction = System.currentTimeMillis()
    }

    fun nextResizeMode() {
        poke()
        resizeMode =
            when (resizeMode) {
                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        flash = resizeName(resizeMode)
        flashSide = 1
    }

    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                    activity.setKeepScreenOn(playing)
                    activity.updatePipParams()
                }

                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    title =
                        mediaItem
                            ?.mediaMetadata
                            ?.title
                            ?.toString()
                            .orEmpty()
                    hasNext = player.hasNextMediaItem()
                    hasPrev = player.hasPreviousMediaItem()
                    error = null
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
                        activity.resumedFrom = player.currentPosition.takeIf { it > 5_000 }
                    }
                }

                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int,
                ) {
                    hasNext = player.hasNextMediaItem()
                    hasPrev = player.hasPreviousMediaItem()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    buffering = playbackState == Player.STATE_BUFFERING
                    // Playback was started again, by the button or by fresh stream addresses.
                    if (playbackState != Player.STATE_IDLE) error = null
                }

                override fun onTracksChanged(newTracks: Tracks) {
                    tracks = newTracks
                }

                override fun onPlaybackParametersChanged(params: androidx.media3.common.PlaybackParameters) {
                    if (!boosted) {
                        speed = params.speed
                        activity.savedSpeed = params.speed
                    }
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    activity.onVideoSize(videoSize)
                }

                override fun onPlayerError(e: PlaybackException) {
                    error = if (player.currentMediaItem?.youTubeVideo == null) e.errorCodeName else youTubeFailure(e)
                }
            }
        player.addListener(listener)
        title =
            player.mediaMetadata.title
                ?.toString()
                .orEmpty()
        activity.setKeepScreenOn(player.isPlaying)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player) {
        var lastSave = 0L
        while (true) {
            position = player.currentPosition
            buffered = player.bufferedPosition
            duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
            val now = System.currentTimeMillis()
            if (now - lastSave > 5_000 && player.isPlaying) {
                activity.saveProgress()
                lastSave = now
            }
            if (controlsVisible && isPlaying && sheet == Sheet.None && scrubbing == null &&
                now - lastInteraction > 3_500
            ) {
                controlsVisible = false
            }
            delay(250)
        }
    }

    LaunchedEffect(activity.resumedFrom) {
        if (activity.resumedFrom != null) {
            delay(6_000)
            activity.resumedFrom = null
        }
    }

    val skip = YouTubeSponsorBlock.lastSkip?.takeIf { it.videoId == youTube?.id }
    LaunchedEffect(skip) {
        if (skip != null) {
            delay(5_000)
            YouTubeSponsorBlock.forgetSkip()
        }
    }

    LaunchedEffect(flash) {
        if (flash != null) {
            delay(700)
            flash = null
        }
    }

    BackHandler(enabled = youTube != null && !compact, onBack = onFullscreen)

    // Back must not close a locked player; it shows the unlock button instead.
    BackHandler(enabled = locked) {
        poke()
        controlsVisible = true
        flash = "Экран заблокирован"
        flashSide = 1
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    setKeepContentOnPlayerReset(true)
                    this.player = player
                }
            },
            update = { view ->
                view.resizeMode = resizeMode
                if (view.player !== player) view.player = player
            },
            onRelease = { view -> view.player = null },
            modifier = Modifier.fillMaxSize(),
        )

        if (youTube != null && YouTubeStreams.audioOnly) {
            AsyncImage(
                youTube.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(Color.Black),
            )
        }

        if (inPip) return@Box

        // Gesture layer: taps, double taps, long press for 2x, and drags for seek, brightness and volume.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(locked, step) {
                    detectTapGestures(
                        onTap = {
                            poke()
                            controlsVisible = !controlsVisible
                        },
                        onDoubleTap = { offset ->
                            if (locked) return@detectTapGestures
                            val third = size.width / 3f
                            when {
                                offset.x < third -> {
                                    player.seekTo((player.currentPosition - step * 1000L).coerceAtLeast(0))
                                    flash = "−$step с"
                                    flashSide = -1
                                }

                                offset.x > third * 2 -> {
                                    player.seekTo(player.currentPosition + step * 1000L)
                                    flash = "+$step с"
                                    flashSide = 1
                                }

                                else -> {
                                    if (player.isPlaying) player.pause() else player.play()
                                }
                            }
                        },
                        onLongPress = {
                            if (!locked && player.isPlaying) {
                                boosted = true
                                player.setPlaybackSpeed(2f)
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (boosted) {
                                boosted = false
                                player.setPlaybackSpeed(speed)
                            }
                        },
                    )
                }.pointerInput(locked) {
                    if (locked) return@pointerInput
                    var startX = 0f
                    var accX = 0f
                    var accY = 0f
                    var startValue = 0f
                    var startPosition = 0L
                    val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    detectDragGestures(
                        onDragStart = { offset ->
                            startX = offset.x
                            accX = 0f
                            accY = 0f
                            dragMode = DragMode.None
                        },
                        onDragEnd = {
                            if (dragMode == DragMode.Seek) player.seekTo(seekTarget)
                            dragMode = DragMode.None
                        },
                        onDragCancel = { dragMode = DragMode.None },
                        onDrag = { change, amount ->
                            change.consume()
                            accX += amount.x
                            accY += amount.y
                            if (dragMode == DragMode.None) {
                                dragMode =
                                    when {
                                        abs(accX) > abs(accY) -> DragMode.Seek
                                        startX < size.width / 2f -> DragMode.Brightness
                                        else -> DragMode.Volume
                                    }
                                startPosition = player.currentPosition
                                startValue =
                                    when (dragMode) {
                                        DragMode.Brightness -> {
                                            activity.currentBrightness()
                                        }

                                        DragMode.Volume -> {
                                            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                                        }

                                        else -> {
                                            0f
                                        }
                                    }
                            }
                            when (dragMode) {
                                DragMode.Seek -> {
                                    // A full-width swipe covers 90 s, or the whole video if it is shorter.
                                    val span = minOf(90_000L, duration.takeIf { it > 0 } ?: 90_000L)
                                    seekTarget =
                                        (startPosition + (accX / size.width * span).toLong())
                                            .coerceIn(0L, duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
                                }

                                DragMode.Brightness -> {
                                    dragValue = (startValue - accY / (size.height * 0.8f)).coerceIn(0.01f, 1f)
                                    activity.setBrightness(dragValue)
                                }

                                DragMode.Volume -> {
                                    dragValue = (startValue - accY / (size.height * 0.8f)).coerceIn(0f, 1f)
                                    audioManager.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        (dragValue * maxVolume).roundToInt(),
                                        0,
                                    )
                                }

                                DragMode.None -> {
                                    Unit
                                }
                            }
                        },
                    )
                },
        )

        // Gesture feedback.
        when (dragMode) {
            DragMode.Seek -> {
                Hud(
                    "${formatDuration(seekTarget)} / ${formatDuration(duration)}",
                    sub = (if (seekTarget >= position) "+" else "−") + formatDuration(abs(seekTarget - position)),
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            DragMode.Brightness -> {
                Hud("Яркость ${(dragValue * 100).roundToInt()}%", progress = dragValue, modifier = Modifier.align(Alignment.Center))
            }

            DragMode.Volume -> {
                Hud("Громкость ${(dragValue * 100).roundToInt()}%", progress = dragValue, modifier = Modifier.align(Alignment.Center))
            }

            DragMode.None -> {
                Unit
            }
        }
        if (boosted) {
            Hud("2× ▶▶", modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 24.dp))
        }
        flash?.let { text ->
            Box(
                Modifier
                    .align(if (flashSide < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 48.dp),
            ) { Hud(text) }
        }

        val noticeModifier =
            Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 24.dp, bottom = if (compact) 56.dp else 120.dp)
        val resumedFrom = activity.resumedFrom
        if (skip != null) {
            Notice("Вставка пропущена", "Вернуть", noticeModifier) { YouTubeSponsorBlock.undo(player) }
        } else if (resumedFrom != null) {
            Notice("Продолжено с ${formatDuration(resumedFrom)}", "С начала", noticeModifier) {
                player.seekTo(0)
                activity.resumedFrom = null
            }
        }

        if (locked) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp),
            ) {
                FilledIconButton(onClick = {
                    locked = false
                    poke()
                }, modifier = Modifier.size(56.dp)) {
                    Icon(MegaPlayerIcons.Rounded.Lock, contentDescription = "Разблокировать")
                }
            }
            return@Box
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f)),
            ) {
                if (compact) {
                    CompactControls(
                        player = player,
                        isPlaying = isPlaying,
                        buffering = buffering,
                        hasPrevious = hasPrev || position > 3_000,
                        hasNext = hasNext,
                        showButtons = error == null,
                        position = scrubbing?.toLong() ?: position,
                        duration = duration,
                        videoId = youTube?.id,
                        onScrub = {
                            poke()
                            scrubbing = it
                        },
                        onScrubbed = {
                            scrubbing?.let { player.seekTo(it.toLong()) }
                            scrubbing = null
                        },
                        onTouched = ::poke,
                        onBack = onBack,
                        onSettings = { sheet = Sheet.Settings },
                        onFullscreen = onFullscreen,
                    )
                    return@Box
                }
                // Top bar.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(MegaPlayerIcons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        sleepLabel?.let { Text("Сон: $it", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp) }
                    }
                    BarButton(MegaPlayerIcons.Filled.Speed, "Скорость") { sheet = Sheet.Speed }
                    if (youTube == null) {
                        BarButton(MegaPlayerIcons.Outlined.Equalizer, "Аудиодорожка") { sheet = Sheet.Audio }
                        BarButton(MegaPlayerIcons.Filled.ClosedCaption, "Субтитры") { sheet = Sheet.Subtitles }
                    }
                    if (player.mediaItemCount > 1) {
                        BarButton(MegaPlayerIcons.AutoMirrored.Filled.QueueMusic, "Очередь") { sheet = Sheet.Queue }
                    }
                    BarButton(MegaPlayerIcons.Filled.MoreVert, "Ещё") { sheet = Sheet.Settings }
                }

                // Center controls. An error is shown in their place, with buttons of its own.
                if (error == null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        CenterButton(MegaPlayerIcons.Rounded.SkipPrevious, "Предыдущее", enabled = hasPrev || position > 3_000) {
                            poke()
                            player.seekToPrevious()
                        }
                        CenterButton(MegaPlayerIcons.Outlined.Replay, "Назад на $step с") {
                            poke()
                            player.seekTo((player.currentPosition - step * 1000L).coerceAtLeast(0))
                        }
                        FilledIconButton(
                            onClick = {
                                poke()
                                player.togglePlayback()
                            },
                            modifier = Modifier.size(72.dp),
                        ) { PlayIcon(isPlaying, buffering) }
                        CenterButton(MegaPlayerIcons.Outlined.FastForward, "Вперёд на $step с") {
                            poke()
                            player.seekTo(player.currentPosition + step * 1000L)
                        }
                        CenterButton(MegaPlayerIcons.Rounded.SkipNext, "Следующее", enabled = hasNext) {
                            poke()
                            player.seekToNextMediaItem()
                        }
                    }
                }

                // Bottom bar.
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    val shown = scrubbing?.toLong() ?: position
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDuration(shown), color = Color.White, fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
                        if (speed != 1f) Text("$speed×  ", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                        Text("−" + formatDuration(duration - shown), color = Color.White, fontSize = 13.sp)
                    }
                    SeekSlider(
                        position = shown,
                        duration = duration,
                        videoId = youTube?.id,
                        onScrub = {
                            poke()
                            scrubbing = it
                        },
                        onScrubbed = {
                            scrubbing?.let { player.seekTo(it.toLong()) }
                            scrubbing = null
                        },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BarButton(MegaPlayerIcons.Rounded.LockOpen, "Заблокировать экран") {
                            locked = true
                            poke()
                        }
                        if (youTube != null) {
                            BarButton(MegaPlayerIcons.Filled.FullscreenExit, "Свернуть экран", onClick = onFullscreen)
                        } else {
                            BarButton(
                                if (resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
                                    MegaPlayerIcons.Filled.Fullscreen
                                } else {
                                    MegaPlayerIcons.Filled.FullscreenExit
                                },
                                "Масштаб",
                                onClick = ::nextResizeMode,
                            )
                        }
                        BarButton(MegaPlayerIcons.Outlined.Sync, "Повернуть") {
                            poke()
                            onRotate()
                        }
                        Spacer(Modifier.weight(1f))
                        val bg = VideoSettings.backgroundPlay(context)
                        var background by remember { mutableStateOf(bg) }
                        BarButton(
                            MegaPlayerIcons.Outlined.Headphones,
                            if (background) "Фон: вкл" else "Фон: выкл",
                            tint = if (background) MaterialTheme.colorScheme.primary else Color.White,
                        ) {
                            poke()
                            background = !background
                            VideoSettings.setBackgroundPlay(context, background)
                            flash = if (background) "Звук в фоне: вкл" else "Звук в фоне: выкл"
                            flashSide = 1
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            BarButton(MegaPlayerIcons.Filled.PictureInPicture, "Картинка в картинке") { onPip() }
                        }
                    }
                }
            }
        }

        if (sheet != Sheet.None) {
            ModalBottomSheet(onDismissRequest = {
                sheet = Sheet.None
                poke()
            }) {
                when (sheet) {
                    Sheet.Speed -> {
                        OptionList(
                            title = "Скорость",
                            options = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f).map { "$it×" to it },
                            selected = speed,
                        ) {
                            player.setPlaybackSpeed(it)
                            speed = it
                            sheet = Sheet.None
                        }
                    }

                    Sheet.Quality -> {
                        val quality = youTube?.let { YouTubeStreams.quality[it.id] }
                        val chosen = YouTubeStreams.maxHeight(context)
                        val auto = if (chosen == null) quality?.current?.let { "Авто (сейчас ${it}p)" } else null
                        OptionList(
                            title = "Качество",
                            options = listOf((auto ?: "Авто") to null) + quality?.available.orEmpty().map { "${it}p" to it },
                            selected = chosen,
                        ) {
                            YouTubeStreams.setMaxHeight(context, it)
                            YouTubeStreams.audioOnly = false
                            activity.reloadStreams()
                            sheet = Sheet.None
                        }
                    }

                    Sheet.Audio -> {
                        val groups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                        val options =
                            groups.flatMapIndexed { gi, group ->
                                (0 until group.length).map { ti ->
                                    trackLabel(group.getTrackFormat(ti), "Дорожка ${gi + 1}") to (gi to ti)
                                }
                            }
                        val selected =
                            groups
                                .flatMapIndexed { gi, group ->
                                    (0 until group.length).filter { group.isTrackSelected(it) }.map { gi to it }
                                }.firstOrNull()
                        if (options.isEmpty()) {
                            Text("Нет аудиодорожек", Modifier.padding(24.dp))
                        } else {
                            OptionList("Аудиодорожка", options, selected) { (gi, ti) ->
                                player.trackSelectionParameters =
                                    player.trackSelectionParameters
                                        .buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(groups[gi].mediaTrackGroup, ti))
                                        .build()
                                sheet = Sheet.None
                            }
                        }
                    }

                    Sheet.Subtitles -> {
                        val groups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                        val disabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
                        val options =
                            listOf("Выключены" to (-1 to -1)) +
                                groups.flatMapIndexed { gi, group ->
                                    (0 until group.length).map { ti ->
                                        trackLabel(group.getTrackFormat(ti), "Субтитры ${gi + 1}") to (gi to ti)
                                    }
                                }
                        val selected =
                            if (disabled) {
                                -1 to -1
                            } else {
                                groups
                                    .flatMapIndexed { gi, group ->
                                        (0 until group.length).filter { group.isTrackSelected(it) }.map { gi to it }
                                    }.firstOrNull() ?: (-1 to -1)
                            }
                        OptionList("Субтитры", options, selected, footer = {
                            TextButton(onClick = {
                                sheet = Sheet.None
                                onPickSubtitle()
                            }, modifier = Modifier.padding(horizontal = 16.dp)) { Text("Загрузить файл субтитров…") }
                        }) { (gi, ti) ->
                            val builder = player.trackSelectionParameters.buildUpon()
                            if (gi < 0) {
                                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            } else {
                                builder
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(groups[gi].mediaTrackGroup, ti))
                            }
                            player.trackSelectionParameters = builder.build()
                            sheet = Sheet.None
                        }
                    }

                    Sheet.Sleep -> {
                        OptionList(
                            "Таймер сна",
                            listOf(
                                "Выключен" to 0,
                                "15 минут" to 15,
                                "30 минут" to 30,
                                "45 минут" to 45,
                                "1 час" to 60,
                                "До конца видео" to -1,
                            ),
                            selected = null,
                        ) {
                            onSleep(it)
                            sheet = Sheet.None
                        }
                    }

                    Sheet.Queue -> {
                        Text(
                            "Очередь",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                        )
                        LazyColumn(Modifier.fillMaxHeight(0.6f)) {
                            items((0 until player.mediaItemCount).toList()) { i ->
                                val item = player.getMediaItemAt(i)
                                val current = i == player.currentMediaItemIndex
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                player.seekTo(i, ResumeStore.startPosition(context, item.localConfiguration!!.uri))
                                                player.play()
                                                sheet = Sheet.None
                                            }.padding(horizontal = 24.dp, vertical = 12.dp),
                                ) {
                                    Text(
                                        "${i + 1}. " + item.mediaMetadata.title,
                                        color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Sheet.Settings -> {
                        if (youTube != null) {
                            val chosen = YouTubeStreams.maxHeight(context)
                            SheetRow("Качество", chosen?.let { "${it}p" } ?: "Авто") { sheet = Sheet.Quality }
                            SheetRow("Скорость", "$speed×") { sheet = Sheet.Speed }
                            if (!compact) SheetRow("Масштаб", resizeName(resizeMode), onClick = ::nextResizeMode)
                            SwitchRow(
                                "Пропускать рекламу в роликах",
                                "Вставки отмечают зрители SponsorBlock",
                                YouTubeSponsorBlock.enabled(context),
                            ) {
                                YouTubeSponsorBlock.setEnabled(context, it)
                                if (it) YouTubeSponsorBlock.load(context, youTube.id, activity.lifecycleScope)
                            }
                        }
                        SettingsSheet(
                            onSleep = { sheet = Sheet.Sleep },
                            sleepLabel = sleepLabel,
                            onRepeat = {
                                player.repeatMode =
                                    when (player.repeatMode) {
                                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
                                        Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
                                        else -> Player.REPEAT_MODE_OFF
                                    }
                            },
                            repeatMode = player.repeatMode,
                        )
                    }

                    Sheet.None -> {
                        Unit
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }

        error?.let { code ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.align(Alignment.Center).padding(if (compact) 8.dp else 24.dp),
            ) {
                Column(Modifier.padding(if (compact) 12.dp else 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (youTube == null) "Не удалось воспроизвести файл" else "Видео не открылось",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(code, style = MaterialTheme.typography.bodySmall)
                    Row {
                        if (youTube != null) {
                            TextButton(onClick = {
                                player.prepare()
                                player.play()
                            }) { Text("Повторить") }
                        }
                        if (hasNext) {
                            TextButton(onClick = {
                                player.seekToNextMediaItem()
                                player.play()
                            }) { Text("Следующее") }
                        }
                        if (!compact) TextButton(onClick = onBack) { Text("Закрыть") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSheet(
    onSleep: () -> Unit,
    sleepLabel: String?,
    onRepeat: () -> Unit,
    repeatMode: Int,
) {
    val context = LocalContext.current
    var autoPip by remember { mutableStateOf(VideoSettings.autoPip(context)) }
    var background by remember { mutableStateOf(VideoSettings.backgroundPlay(context)) }
    var step by remember { mutableIntStateOf(VideoSettings.seekStepSec(context)) }
    var repeat by remember { mutableIntStateOf(repeatMode) }
    Column {
        SheetRow("Таймер сна", sleepLabel ?: "Выключен", onClick = onSleep)
        SheetRow(
            "Повтор",
            when (repeat) {
                Player.REPEAT_MODE_ONE -> "Это видео"
                Player.REPEAT_MODE_ALL -> "Вся очередь"
                else -> "Выключен"
            },
        ) {
            onRepeat()
            repeat =
                when (repeat) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
                    Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
                    else -> Player.REPEAT_MODE_OFF
                }
        }
        SheetRow("Шаг перемотки", "$step с") {
            step =
                when (step) {
                    5 -> 10
                    10 -> 15
                    15 -> 30
                    else -> 5
                }
            VideoSettings.setSeekStepSec(context, step)
        }
        SwitchRow("Звук в фоне", "Видео продолжает звучать при выключенном экране", background) {
            background = it
            VideoSettings.setBackgroundPlay(context, it)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            SwitchRow("Авто «картинка в картинке»", "При выходе на рабочий стол во время просмотра", autoPip) {
                autoPip = it
                VideoSettings.setAutoPip(context, it)
            }
        }
    }
}

@Composable
private fun SheetRow(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Text(title, Modifier.weight(1f))
        Text(value, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onChange(!checked) }
                .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun <T> OptionList(
    title: String,
    options: List<Pair<String, T>>,
    selected: T?,
    footer: (@Composable () -> Unit)? = null,
    onSelect: (T) -> Unit,
) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
    LazyColumn(Modifier.fillMaxWidth()) {
        items(options) { (label, value) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(value) }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                RadioButton(selected = value == selected, onClick = { onSelect(value) })
                Spacer(Modifier.width(8.dp))
                Text(label)
            }
        }
    }
    footer?.invoke()
}

private fun trackLabel(
    format: androidx.media3.common.Format,
    fallback: String,
): String {
    val parts = mutableListOf<String>()
    format.label?.takeIf { it.isNotBlank() }?.let { parts += it }
    format.language
        ?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
        ?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { c -> c.titlecase() } }
        ?.takeIf { it !in parts }
        ?.let { parts += it }
    if (format.channelCount > 0) parts += "${format.channelCount} кан."
    return parts.joinToString(" · ").ifEmpty { fallback }
}

@Composable
private fun BarButton(
    icon: ImageVector,
    description: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = description, tint = tint) }
}

@Composable
private fun CenterButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(52.dp),
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.3f),
                contentColor = Color.White,
                disabledContentColor = Color.White.copy(alpha = 0.3f),
            ),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun Hud(
    text: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    progress: Float? = null,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Black.copy(alpha = 0.65f),
        contentColor = Color.White,
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            sub?.let { Text(it, fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f)) }
            progress?.let {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { it },
                    modifier = Modifier.width(140.dp).height(4.dp),
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                    drawStopIndicator = {},
                )
            }
        }
    }
}

private fun resizeName(mode: Int): String =
    when (mode) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Заполнить"
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Растянуть"
        else -> "По размеру"
    }

internal fun Player.togglePlayback() {
    if (playbackState == Player.STATE_ENDED) seekTo(0)
    if (playbackState == Player.STATE_IDLE) prepare()
    if (playWhenReady && playbackState != Player.STATE_ENDED) pause() else play()
}

@Composable
private fun PlayIcon(
    isPlaying: Boolean,
    buffering: Boolean,
) {
    if (buffering) {
        CircularProgressIndicator(color = LocalContentColor.current, modifier = Modifier.size(32.dp))
    } else {
        Icon(
            if (isPlaying) MegaPlayerIcons.Rounded.Pause else MegaPlayerIcons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "Пауза" else "Играть",
            modifier = Modifier.size(40.dp),
        )
    }
}

/** The seek bar. Green marks on it are the parts that SponsorBlock skips. */
@Composable
private fun SeekSlider(
    position: Long,
    duration: Long,
    videoId: String?,
    onScrub: (Float) -> Unit,
    onScrubbed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val marks =
        if (videoId != null && duration > 0 && YouTubeSponsorBlock.enabled(context)) {
            YouTubeSponsorBlock.segments[videoId].orEmpty().filter { it.last <= duration + 1_000 }
        } else {
            emptyList()
        }
    val accent = if (videoId != null) YouTubeRed else MaterialTheme.colorScheme.primary
    Box(modifier, contentAlignment = Alignment.Center) {
        Slider(
            value = position.toFloat().coerceIn(0f, duration.coerceAtLeast(1).toFloat()),
            onValueChange = onScrub,
            onValueChangeFinished = onScrubbed,
            valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
            colors =
                SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                ),
        )
        if (marks.isNotEmpty()) {
            // The track is shorter than the slider by the width of the thumb.
            Canvas(Modifier.matchParentSize().padding(horizontal = 2.dp)) {
                val height = 6.dp.toPx()
                marks.forEach { mark ->
                    val from = size.width * (mark.first.toFloat() / duration).coerceIn(0f, 1f)
                    val to = size.width * (mark.last.toFloat() / duration).coerceIn(0f, 1f)
                    drawRect(
                        color = SponsorGreen,
                        topLeft = Offset(from, (size.height - height) / 2),
                        size = Size((to - from).coerceAtLeast(2.dp.toPx()), height),
                    )
                }
            }
        }
    }
}

/** A line over the video that can be answered with one button. */
@Composable
private fun Notice(
    text: String,
    button: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onClick) { Text(button) }
        }
    }
}

/** The controls that fit over a small picture above the video's page. */
@Composable
private fun BoxScope.CompactControls(
    player: Player,
    isPlaying: Boolean,
    buffering: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    showButtons: Boolean,
    position: Long,
    duration: Long,
    videoId: String?,
    onScrub: (Float) -> Unit,
    onScrubbed: () -> Unit,
    onTouched: () -> Unit,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onFullscreen: () -> Unit,
) {
    Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(4.dp)) {
        BarButton(MegaPlayerIcons.Rounded.KeyboardArrowDown, "Свернуть", onClick = onBack)
        Spacer(Modifier.weight(1f))
        BarButton(MegaPlayerIcons.Outlined.Tune, "Качество и скорость", onClick = onSettings)
    }
    if (showButtons) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.align(Alignment.Center),
        ) {
            CenterButton(MegaPlayerIcons.Rounded.SkipPrevious, "Предыдущее", enabled = hasPrevious) {
                onTouched()
                player.seekToPrevious()
            }
            FilledIconButton(
                onClick = {
                    onTouched()
                    player.togglePlayback()
                },
                modifier = Modifier.size(64.dp),
            ) { PlayIcon(isPlaying, buffering) }
            CenterButton(MegaPlayerIcons.Rounded.SkipNext, "Следующее", enabled = hasNext) {
                onTouched()
                player.seekToNextMediaItem()
            }
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 16.dp, end = 4.dp),
    ) {
        Text(formatDuration(position), color = Color.White, fontSize = 13.sp)
        SeekSlider(position, duration, videoId, onScrub, onScrubbed, Modifier.weight(1f).padding(horizontal = 12.dp))
        Text(formatDuration(duration), color = Color.White, fontSize = 13.sp)
        BarButton(MegaPlayerIcons.Filled.Fullscreen, "На весь экран", onClick = onFullscreen)
    }
}

private fun youTubeFailure(error: PlaybackException): String =
    when (PlaybackFailureClassifier.fromThrowable(error)) {
        PlaybackFailureCategory.NETWORK, PlaybackFailureCategory.TIMEOUT -> "Проверьте интернет и попробуйте ещё раз."
        PlaybackFailureCategory.RATE_LIMIT -> "YouTube ограничил запросы. Попробуйте позже."
        PlaybackFailureCategory.PLAYABILITY, PlaybackFailureCategory.UNAVAILABLE -> "Видео удалено или доступно только после входа."
        PlaybackFailureCategory.DECODER, PlaybackFailureCategory.RENDERER -> "Телефон не справился с этим качеством. Выберите другое."
        else -> "YouTube не отдал видео (${error.errorCodeName})."
    }
