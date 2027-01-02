@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.video

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.megaplayer.android.R
import com.megaplayer.android.youtube.SPONSORS_ONLY_MESSAGE
import com.megaplayer.android.youtube.YouTubeCaptions
import com.megaplayer.android.youtube.YouTubeChapter
import com.megaplayer.android.youtube.YouTubeStoryboards
import com.megaplayer.android.youtube.YouTubeStreams
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.download.YouTubeDownloads
import com.megaplayer.android.youtube.rememberSponsorsOnly
import com.megaplayer.android.youtube.within
import com.megaplayer.android.youtube.youTubeVideo
import com.megaplayer.shared.playback.PlaybackFailureCategory
import com.megaplayer.shared.playback.PlaybackFailureClassifier
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.VideoButton
import com.megaplayer.shared.settings.VideoButtonLayout
import com.megaplayer.shared.settings.VideoButtonRow
import com.megaplayer.shared.settings.VideoLevelHudPlace
import com.megaplayer.shared.settings.VideoResizeMode
import com.megaplayer.shared.settings.usualRowHeight
import com.megaplayer.shared.ui.components.FilledIconButton
import com.megaplayer.shared.ui.components.GroupSheetContent
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.ModalBottomSheet
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PlayerMenuActionGroup
import com.megaplayer.shared.ui.components.PlayerMenuPrimaryActions
import com.megaplayer.shared.ui.components.SheetChoice
import com.megaplayer.shared.ui.components.SheetChoiceRow
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.components.rememberWholeSheetState
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.video.PlacedVideoLevelHud
import com.megaplayer.shared.ui.video.VideoControlButton
import com.megaplayer.shared.ui.video.icon
import com.megaplayer.shared.ui.video.pauseIcon
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private enum class Sheet { None, Speed, Quality, Audio, Voice, Subtitles, Sleep, Settings, Repeat, Scale, SeekStep, Queue, Chapters, Marks }

/** What the player needs from the window it is shown in. */
internal interface VideoScreenHost {
    /** As the eye sees it: 0 is the dimmest the screen can do, 1 the brightest. */
    var brightness: Float

    fun onFullscreen()

    fun onBack()

    /** Null where the system has no picture-in-picture. */
    val onPip: (() -> Unit)?

    fun onRotate()

    fun onPickSubtitle()

    fun onPlaybackChanged()

    fun onVideoSize(size: VideoSize)
}

@UnstableApi
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerScreen(
    player: ExoPlayer,
    host: VideoScreenHost,
    youTube: YouTubeVideo?,
    compact: Boolean,
    modifier: Modifier = Modifier,
    chapters: List<YouTubeChapter> = emptyList(),
    pictureOnly: Boolean = false,
    controlsAlpha: () -> Float = { 1f },
) {
    val context = LocalContext.current
    val sleepLabel = VideoSleepTimer.label
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    val seek = remember(player) { VideoSeekState(player.currentPosition) }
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

    val rules = remember(player) { VideoPlayerHolder.rules }
    LifecycleStartEffect(rules, pictureOnly) {
        val viewer = Any()
        rules?.setSeen(viewer, !pictureOnly)
        onStopOrDispose { rules?.setSeen(viewer, false) }
    }
    val countdown = rules?.countdown?.left

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(openingResizeMode(compact)) }
    var sheet by remember { mutableStateOf(Sheet.None) }
    var fileView by remember { mutableStateOf<PlayerView?>(null) }
    var lastInteraction by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val videoId = youTube?.id
    var videoItem by remember { mutableStateOf(player.currentMediaItem?.mediaId) }
    var dragMode by remember { mutableStateOf(DragMode.None) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var dragLeft by remember { mutableStateOf(true) }
    var flash by remember { mutableStateOf<String?>(null) }
    var flashSide by remember { mutableIntStateOf(0) }
    var boosted by remember { mutableStateOf(false) }
    val zoom = remember(compact, videoItem) { VideoZoom() }
    val seekSeries = remember(player) { SeekSeries() }
    val currentHost by rememberUpdatedState(host)
    val step = Settings.shared.videoSeekStepSeconds

    val shownChapters = remember(chapters, seek.duration) { chapters.within(seek.duration) }
    val buttonLayout = remember(Settings.shared.videoButtons) { VideoButtonLayout.read(Settings.shared.videoButtons) }
    val playButton by rememberUpdatedState(compact || buttonLayout[VideoButton.PLAY].visible)
    var stalled by remember(player) { mutableStateOf(false) }
    LaunchedEffect(player, buffering) {
        // A moment of loading is not worth a sign.
        if (buffering) delay(500)
        stalled = buffering
    }
    val pastStart by remember(seek) { derivedStateOf { seek.position > 3_000 } }

    // Set by the first sign that somebody is about to seek: until then a video costs no traffic for its frames.
    var framesWanted by remember(videoId) { mutableStateOf(false) }
    val board = videoId?.let { YouTubeStoryboards.boards[it] }
    val frames = remember(board) { board?.let { StoryboardFrames(it, context) } }
    val seekFrames = frames.takeIf { Settings.shared.videoSeekPreviews }
    val previewing by remember(seek, seekFrames) { derivedStateOf { seekFrames != null && seek.target != null } }
    val besidePreview = Modifier.graphicsLayer { alpha = if (previewing) 0f else 1f }

    fun poke() {
        lastInteraction = System.currentTimeMillis()
    }

    fun scrub(position: Long) {
        poke()
        framesWanted = true
        seek.scrub = position
    }

    fun seekTo(position: Long) {
        player.seekTo(position)
        // The next look at the player is a moment away; without this the bar would jump back until then.
        seek.position = position
    }

    fun endScrub() {
        seek.scrub?.let(::seekTo)
        seek.scrub = null
    }

    // A layout that changes under a finger ends the gesture without telling its handler.
    DisposableEffect(compact, pictureOnly, locked) {
        onDispose {
            seek.swipe = null
            seek.scrub = null
            dragMode = DragMode.None
            if (boosted) {
                boosted = false
                player.setPlaybackSpeed(speed)
            }
        }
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
                    host.onPlaybackChanged()
                }

                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    videoItem = mediaItem?.mediaId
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
                        VideoPlayback.resumedFrom = player.currentPosition.takeIf { it > 5_000 }
                    }
                }

                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int,
                ) {
                    hasNext = player.hasNextMediaItem()
                    hasPrev = player.hasPreviousMediaItem()
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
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
                        VideoPlayback.savedSpeed = params.speed
                    }
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    host.onVideoSize(videoSize)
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
        onDispose { player.removeListener(listener) }
    }

    // Android 12 and later enter the small window by what was last told to the system, not by asking the setting.
    LaunchedEffect(Settings.shared.videoAutoPip) { currentHost.onPlaybackChanged() }

    LaunchedEffect(player) {
        var lastSave = 0L
        while (true) {
            seek.position = player.currentPosition
            seek.duration = player.knownDuration
            val now = System.currentTimeMillis()
            if (now - lastSave > 5_000 && player.isPlaying) {
                VideoPlayback.saveProgress(context)
                lastSave = now
            }
            if (controlsVisible && isPlaying && sheet == Sheet.None && seek.scrub == null &&
                now - lastInteraction > Settings.shared.videoControlsTimeoutMs
            ) {
                controlsVisible = false
            }
            delay(250)
        }
    }

    val loadsFrames = framesWanted && (Settings.shared.videoSeekPreviews || sheet == Sheet.Chapters)
    LaunchedEffect(videoId, loadsFrames) {
        if (loadsFrames && videoId != null && !youTube.isLive) YouTubeStoryboards.load(videoId)
    }
    LaunchedEffect(frames, loadsFrames) {
        if (loadsFrames) frames?.follow { seek.target ?: seek.position.takeIf { controlsVisible } }
    }

    LaunchedEffect(VideoPlayback.resumedFrom) {
        if (VideoPlayback.resumedFrom != null) {
            delay(6_000)
            VideoPlayback.resumedFrom = null
        }
    }

    SideEffect { seek.videoId = videoId }
    SponsorBlockUndoTimer()

    LaunchedEffect(countdown != null) {
        if (countdown != null) {
            sheet = Sheet.None
        } else if (rules?.finished == true) {
            controlsVisible = true
        }
    }

    LaunchedEffect(flash) {
        if (flash != null) {
            delay(700)
            flash = null
        }
    }

    if (!pictureOnly) {
        // Back must not close a locked player; it shows the unlock button instead.
        BackHandler(enabled = locked) {
            poke()
            controlsVisible = true
            flash = "Экран заблокирован"
            flashSide = 1
        }
    }
    LaunchedEffect(compact) {
        // The button that unlocks and the other sizes of the picture belong to the full screen.
        if (compact) locked = false
        resizeMode = openingResizeMode(compact)
    }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                if (youTube == null) {
                    PlayerView(ctx).apply {
                        useController = false
                        setKeepContentOnPlayerReset(true)
                    }
                } else {
                    // Only a texture follows the page when it is dragged and made smaller.
                    LayoutInflater.from(ctx).inflate(R.layout.music_video_player_view, null) as PlayerView
                }.apply {
                    if (youTube == null) fileView = this
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    this.player = player
                }
            },
            update = { view ->
                view.resizeMode = resizeMode
                view.showZoom(zoom)
                view.keepScreenOn = isPlaying || countdown != null
                if (view.player !== player) view.player = player
            },
            onRelease = { view ->
                view.player = null
                fileView = null
            },
            modifier = Modifier.fillMaxSize().clipToBounds(),
        )

        fileView?.let { FileCaptionLook(it, player) }

        if (youTube != null && YouTubeStreams.audioOnly) {
            AsyncImage(
                YouTubeDownloads.cover(youTube.id) ?: youTube.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(Color.Black),
            )
        } else if (youTube != null) {
            VideoStill(player, youTube)
        }

        if (pictureOnly) {
            if (stalled) SmallPictureLoading()
            return@Box
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = controlsAlpha() }) {
            // Gesture layer: taps, double taps, a hold for speed, drags for seek, brightness and volume, and a pinch.
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(player, locked) {
                        val settings = Settings.shared
                        detectVideoTaps(
                            takesDoubleTap = { !locked && settings.takesDoubleTap(tapZone(it.x, size.width), playButton) },
                            onTap = {
                                poke()
                                controlsVisible = !controlsVisible
                                if (controlsVisible) framesWanted = true
                            },
                            onDoubleTap = { offset ->
                                val side = tapZone(offset.x, size.width).direction
                                if (side == 0) {
                                    player.togglePlayback()
                                } else {
                                    val steps = seekSeries.next(side, SystemClock.uptimeMillis(), settings.videoSeekAccumulate)
                                    val seconds = steps * settings.videoSeekStepSeconds
                                    player.seekBy(side * seconds * 1000L)
                                    flash = if (side < 0) "−$seconds с" else "+$seconds с"
                                    flashSide = side
                                }
                            },
                            onHold = {
                                val wanted = !locked && player.isPlaying && settings.videoGestureLongPressSpeed
                                if (wanted) {
                                    boosted = true
                                    player.setPlaybackSpeed(settings.videoLongPressSpeed)
                                }
                                wanted
                            },
                            onHoldEnd = {
                                if (boosted) {
                                    boosted = false
                                    player.setPlaybackSpeed(speed)
                                }
                            },
                        )
                    }.pointerInput(player, locked, compact) {
                        if (locked) return@pointerInput
                        val settings = Settings.shared
                        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        var startValue = 0f
                        var startPosition = 0L
                        var startIndex = 0
                        detectVideoDrags(
                            onStart = { start, moved ->
                                // The finger already holds the picture for speed.
                                if (boosted) return@detectVideoDrags false
                                dragMode =
                                    videoDragMode(
                                        moved = moved,
                                        start = start,
                                        size = size,
                                        seek = settings.videoGestureSwipeSeek,
                                        // Pulling the small picture up or down moves the whole page.
                                        brightness = !compact && settings.videoGestureBrightness,
                                        volume = !compact && settings.videoGestureVolume,
                                        swapSides = settings.videoGestureSwapSides,
                                        zoneWidth = settings.videoLevelZoneWidthPercent,
                                        zoneHeight = settings.videoLevelZoneHeightPercent,
                                    )
                                dragLeft = start.x < size.width / 2f
                                startPosition = player.currentPosition
                                startIndex = player.currentMediaItemIndex
                                // The next video must not begin under a finger that looks for a place in this one.
                                if (dragMode == DragMode.Seek) rules?.countdown?.cancel()
                                if (dragMode == DragMode.Brightness) startValue = currentHost.brightness
                                if (dragMode == DragMode.Volume) {
                                    startValue = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                                }
                                dragMode != DragMode.None
                            },
                            onDrag = { total ->
                                val sensitivity = settings.videoGestureVerticalSensitivity
                                when (dragMode) {
                                    DragMode.Seek -> {
                                        framesWanted = true
                                        seek.swipe =
                                            swipeSeekTarget(
                                                startPosition,
                                                total.x,
                                                size.width,
                                                settings.videoSwipeSeekSpanSeconds,
                                                seek.duration,
                                            )
                                    }

                                    DragMode.Brightness -> {
                                        dragValue = levelAfterDrag(startValue, total.y, size.height, sensitivity)
                                        currentHost.brightness = dragValue
                                    }

                                    DragMode.Volume -> {
                                        dragValue = levelAfterDrag(startValue, total.y, size.height, sensitivity)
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
                            onEnd = { completed ->
                                if (completed && player.currentMediaItemIndex == startIndex) seek.swipe?.let(::seekTo)
                                seek.swipe = null
                                dragMode = DragMode.None
                            },
                        )
                    }.pointerInput(locked, zoom) {
                        if (!locked) detectVideoPinch({ Settings.shared.videoGesturePinchZoom }, zoom)
                    },
            )

            // Gesture feedback.
            val showsLevel = dragMode == DragMode.Brightness || dragMode == DragMode.Volume
            if (showsLevel) {
                PlacedVideoLevelHud(
                    brightness = dragMode == DragMode.Brightness,
                    value = dragValue,
                    left = dragLeft,
                    // Below the upper row of buttons while it is shown.
                    top = if (controlsVisible && !locked) 64.dp else 16.dp,
                    modifier = Modifier.fillMaxSize().statusBarsPadding(),
                )
            }
            val playShown = controlsVisible && !locked && error == null && playButton
            val centerTaken = (showsLevel && Settings.shared.videoLevelHudPlace == VideoLevelHudPlace.CENTER) || zoom.active
            if (stalled && !playShown && !centerTaken && dragMode != DragMode.Seek) VideoLoading(Modifier.align(Alignment.Center))
            if (zoom.active) Hud("Масштаб ${(zoom.scale * 100).roundToInt()}%", modifier = Modifier.align(Alignment.Center))
            if (boosted) {
                Hud(
                    "${speedLabel(Settings.shared.videoLongPressSpeed)} ▶▶",
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 24.dp),
                )
            }
            flash?.let { text ->
                Box(
                    Modifier
                        .align(if (flashSide < 0) Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal = 48.dp),
                ) { Hud(text) }
            }

            // Buttons made larger push the seek bar up, and what stands above it with it.
            val extraBottom = (buttonLayout.usualRowHeight(VideoButtonRow.BOTTOM) - 40).coerceAtLeast(0f).dp
            if (videoId != null) {
                VideoCaptions(
                    videoId,
                    player,
                    compact,
                    buttonsShown = controlsVisible && !locked,
                    extraTop = (buttonLayout.usualRowHeight(VideoButtonRow.TOP) - 48).coerceAtLeast(0f).dp,
                    extraBottom = extraBottom,
                )
            }

            // Between the two buttons of the top row, or above the seek bar: clear of the buttons either way.
            val noticeModifier =
                if (compact) {
                    Modifier.align(Alignment.TopCenter).padding(start = 52.dp, top = 8.dp, end = 52.dp)
                } else {
                    Modifier
                        .align(
                            Alignment.BottomStart,
                        ).navigationBarsPadding()
                        .padding(start = 24.dp, bottom = (if (shownChapters.isEmpty()) 108.dp else 126.dp) + extraBottom)
                }
            val resumedFrom = VideoPlayback.resumedFrom
            val sponsorOffer = rememberSponsorBlockOffer(videoId, buttonsShown = controlsVisible && !locked)
            if (sponsorOffer != null) {
                SponsorBlockNotice(sponsorOffer, player, noticeModifier) { sheet = Sheet.Marks }
            } else if (resumedFrom != null) {
                Notice("Продолжено с ${formatDuration(resumedFrom)}", "С начала", noticeModifier) {
                    player.seekTo(0)
                    VideoPlayback.resumedFrom = null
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
                            hasPrevious = hasPrev || pastStart,
                            hasNext = hasNext,
                            showButtons = error == null,
                            seek = seek,
                            chapters = shownChapters,
                            besidePreview = besidePreview,
                            seekBar = { modifier ->
                                SeekSlider(
                                    seek = seek,
                                    chapters = shownChapters,
                                    frames = seekFrames,
                                    videoId = videoId,
                                    compact = true,
                                    onScrub = ::scrub,
                                    onScrubbed = ::endScrub,
                                    onSeek = ::seekTo,
                                    modifier = modifier,
                                )
                            },
                            onChapters = { sheet = Sheet.Chapters },
                            onTouched = ::poke,
                            onBack = host::onBack,
                            onCaptions = { sheet = Sheet.Subtitles },
                            onSettings = { sheet = Sheet.Settings },
                            onFullscreen = host::onFullscreen,
                        )
                        return@Box
                    }
                    val present =
                        buildSet {
                            addAll(VideoButton.entries)
                            if (youTube != null) remove(VideoButton.AUDIO_TRACK)
                            if (player.mediaItemCount <= 1) remove(VideoButton.QUEUE)
                            if (host.onPip == null) remove(VideoButton.PIP)
                            // An error is shown in the middle, with buttons of its own.
                            if (error != null) removeAll { it.row == VideoButtonRow.CENTER }
                        }
                    FullControls(
                        layout = buttonLayout,
                        present = present,
                        title = title,
                        sleepLabel = sleepLabel,
                        besidePreview = besidePreview,
                        seekBar = {
                            TimeRow(
                                seek = seek,
                                chapters = shownChapters,
                                speed = speed,
                                onChapters = { sheet = Sheet.Chapters },
                                modifier = Modifier.graphicsLayer { alpha = if (previewing && seek.scrub != null) 0f else 1f },
                            )
                            SeekSlider(
                                seek = seek,
                                chapters = shownChapters,
                                frames = seekFrames,
                                videoId = videoId,
                                compact = false,
                                onScrub = ::scrub,
                                onScrubbed = ::endScrub,
                                onSeek = ::seekTo,
                            )
                        },
                    ) { button, size ->
                        val look = buttonLayout[button]

                        @Composable
                        fun Control(
                            description: String,
                            enabled: Boolean = true,
                            tint: Color = Color.White,
                            icon: ImageVector = button.icon(look.icon),
                            onClick: () -> Unit,
                        ) = VideoControlButton(
                            button,
                            look,
                            size,
                            description,
                            enabled = enabled,
                            tint = tint,
                            icon = icon,
                            onClick = onClick,
                        )

                        when (button) {
                            VideoButton.BACK -> {
                                Control("Назад", onClick = host::onBack)
                            }

                            VideoButton.SPEED -> {
                                Control("Скорость") { sheet = Sheet.Speed }
                            }

                            VideoButton.AUDIO_TRACK -> {
                                Control("Аудиодорожка") { sheet = Sheet.Audio }
                            }

                            VideoButton.CAPTIONS -> {
                                Control("Субтитры") { sheet = Sheet.Subtitles }
                            }

                            VideoButton.QUEUE -> {
                                Control("Очередь") { sheet = Sheet.Queue }
                            }

                            VideoButton.MORE -> {
                                Control("Ещё") { sheet = Sheet.Settings }
                            }

                            VideoButton.PREVIOUS -> {
                                Control("Предыдущее", enabled = hasPrev || pastStart) {
                                    poke()
                                    player.seekToPrevious()
                                }
                            }

                            VideoButton.STEP_BACK -> {
                                Control("Назад на $step с") {
                                    poke()
                                    player.seekBy(-step * 1000L)
                                }
                            }

                            VideoButton.PLAY -> {
                                VideoControlButton(
                                    button,
                                    look,
                                    size,
                                    description = null,
                                    content = {
                                        PlayIcon(
                                            isPlaying,
                                            buffering,
                                            finished = VideoPlayerHolder.rules?.finished == true,
                                            size = it,
                                            choice = look.icon,
                                        )
                                    },
                                ) {
                                    poke()
                                    player.togglePlayback()
                                }
                            }

                            VideoButton.STEP_FORWARD -> {
                                Control("Вперёд на $step с") {
                                    poke()
                                    player.seekBy(step * 1000L)
                                }
                            }

                            VideoButton.NEXT -> {
                                Control("Следующее", enabled = hasNext) {
                                    poke()
                                    player.seekToNextMediaItem()
                                }
                            }

                            VideoButton.LOCK -> {
                                Control("Заблокировать экран") {
                                    locked = true
                                    poke()
                                }
                            }

                            // A file has no page to go back to: there the button changes the size of the picture.
                            VideoButton.FULLSCREEN if youTube == null -> {
                                val whole = resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT
                                val icon = if (look.icon == 0 && whole) MegaPlayerIcons.Filled.Fullscreen else button.icon(look.icon)
                                Control("Масштаб", icon = icon, onClick = ::nextResizeMode)
                            }

                            VideoButton.FULLSCREEN -> {
                                Control("Свернуть экран", onClick = host::onFullscreen)
                            }

                            VideoButton.ROTATE -> {
                                Control("Повернуть") {
                                    poke()
                                    host.onRotate()
                                }
                            }

                            VideoButton.BACKGROUND -> {
                                val background = Settings.shared.videoBackgroundPlay
                                Control(
                                    if (background) "Фон: вкл" else "Фон: выкл",
                                    tint = if (background) MaterialTheme.colorScheme.primary else Color.White,
                                ) {
                                    poke()
                                    Settings.shared.videoBackgroundPlay = !background
                                    flash = if (background) "Звук в фоне: выкл" else "Звук в фоне: вкл"
                                    flashSide = 1
                                }
                            }

                            VideoButton.PIP -> {
                                Control("Картинка в картинке") { host.onPip?.invoke() }
                            }
                        }
                    }
                }
            }

            // Above the controls, whose dimming would spoil the frame.
            if (dragMode == DragMode.Seek) SwipeSeekHud(seek, seekFrames, shownChapters, compact, Modifier.align(Alignment.Center))

            if (sheet != Sheet.None) {
                ModalBottomSheet(
                    onDismissRequest = {
                        sheet = Sheet.None
                        poke()
                    },
                    sheetState = rememberWholeSheetState(),
                    sheetMaxWidth = 420.dp,
                ) {
                    val openedOn = remember { sheet }
                    // A page opened by a button of the player has no menu before it.
                    val back = { sheet = Sheet.Settings }.takeIf { openedOn == Sheet.Settings && sheet != Sheet.Settings }
                    when (sheet) {
                        Sheet.Speed -> {
                            SpeedOptions(speed, back) {
                                player.setPlaybackSpeed(it)
                                speed = it
                            }
                        }

                        Sheet.Quality -> {
                            QualityOptions(videoId, back) {
                                YouTubeStreams.audioOnly = false
                                VideoPlayback.reloadStreams(context)
                                sheet = Sheet.None
                            }
                        }

                        Sheet.Voice -> {
                            AudioTrackOptions(videoId.orEmpty(), back) {
                                VideoPlayback.reloadStreams(context)
                                sheet = Sheet.None
                            }
                        }

                        Sheet.Audio -> {
                            val groups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                            val options =
                                groups.flatMapIndexed { gi, group ->
                                    (0 until group.length).map { ti ->
                                        SheetChoice(gi to ti, trackLabel(group.getTrackFormat(ti), "Дорожка ${gi + 1}"))
                                    }
                                }
                            val selected =
                                groups
                                    .flatMapIndexed { gi, group ->
                                        (0 until group.length).filter { group.isTrackSelected(it) }.map { gi to it }
                                    }.firstOrNull()
                            OptionPage(
                                title = "Аудиодорожка",
                                icon = MegaPlayerIcons.Outlined.GraphicEq,
                                supportingText = if (options.isEmpty()) "В этом видео нет звука" else null,
                                options = options,
                                selected = selected,
                                onBack = back,
                            ) { (gi, ti) ->
                                player.trackSelectionParameters =
                                    player.trackSelectionParameters
                                        .buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(groups[gi].mediaTrackGroup, ti))
                                        .build()
                                sheet = Sheet.None
                            }
                        }

                        Sheet.Subtitles if videoId != null -> {
                            CaptionOptions(videoId, back) { sheet = Sheet.None }
                        }

                        Sheet.Subtitles -> {
                            val groups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                            val disabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
                            val options =
                                listOf(SheetChoice(-1 to -1, "Выключены")) +
                                    groups.flatMapIndexed { gi, group ->
                                        (0 until group.length).map { ti ->
                                            SheetChoice(gi to ti, trackLabel(group.getTrackFormat(ti), "Субтитры ${gi + 1}"))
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
                            OptionPage(
                                title = "Субтитры",
                                icon = MegaPlayerIcons.Outlined.ClosedCaption,
                                options = options,
                                selected = selected,
                                footer =
                                    listOf(
                                        PlayerMenuAction(MegaPlayerIcons.Outlined.UploadFile, "Загрузить файл субтитров") {
                                            sheet = Sheet.None
                                            host.onPickSubtitle()
                                        },
                                        captionSettingsAction { sheet = Sheet.None },
                                    ),
                                onBack = back,
                            ) { (gi, ti) ->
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
                            SleepOptions(sleepLabel, VideoSleepTimer.untilEnd, back) {
                                VideoSleepTimer.set(player, it)
                                sheet = Sheet.None
                            }
                        }

                        Sheet.Queue -> {
                            QueuePage(player, back) { sheet = Sheet.None }
                        }

                        Sheet.Chapters -> {
                            LaunchedEffect(Unit) { if (shownChapters.any { it.thumbnail == null }) framesWanted = true }
                            ChapterList(shownChapters, seek, frames, back) {
                                seekTo(it.startMs)
                                sheet = Sheet.None
                                poke()
                            }
                        }

                        Sheet.Marks -> {
                            if (videoId != null) SponsorBlockMarksPage(videoId, player, back) { sheet = Sheet.None }
                        }

                        Sheet.Settings -> {
                            SettingsPage(
                                youTube = youTube != null,
                                videoId = videoId,
                                captionsOn =
                                    if (videoId != null) {
                                        YouTubeCaptions.choice(context, videoId) != null
                                    } else {
                                        tracks.isTypeSelected(C.TRACK_TYPE_TEXT)
                                    },
                                speed = speed,
                                sleepLabel = sleepLabel,
                                repeatMode = player.repeatMode,
                                resizeMode = resizeMode.takeIf { !compact },
                            ) { sheet = it }
                        }

                        Sheet.Repeat -> {
                            OptionPage(
                                title = "Повтор",
                                icon = MegaPlayerIcons.Outlined.Repeat,
                                options =
                                    listOf(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ONE, Player.REPEAT_MODE_ALL)
                                        .map { SheetChoice(it, repeatName(it)) },
                                selected = player.repeatMode,
                                onBack = back,
                            ) {
                                player.repeatMode = it
                                sheet = Sheet.Settings
                            }
                        }

                        Sheet.Scale -> {
                            OptionPage(
                                title = "Масштаб",
                                icon = MegaPlayerIcons.Outlined.AspectRatio,
                                options =
                                    listOf(
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT to "Видно всё, по краям могут быть полосы",
                                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Без полос, края обрезаны",
                                        AspectRatioFrameLayout.RESIZE_MODE_FILL to "Без полос, картинка искажена",
                                    ).map { (mode, text) -> SheetChoice(mode, resizeName(mode), text) },
                                selected = resizeMode,
                                onBack = back,
                            ) {
                                resizeMode = it
                                sheet = Sheet.Settings
                            }
                        }

                        Sheet.SeekStep -> {
                            OptionPage(
                                title = "Шаг перемотки",
                                icon = MegaPlayerIcons.Outlined.FastForward,
                                options = listOf(5, 10, 15, 30).map { SheetChoice(it, "$it секунд") },
                                selected = step,
                                onBack = back,
                            ) {
                                Settings.shared.videoSeekStepSeconds = it
                                sheet = Sheet.Settings
                            }
                        }

                        Sheet.None -> {
                            Unit
                        }
                    }
                }
            }

            val sponsorsOnly = rememberSponsorsOnly(youTube?.id, failed = error != null)
            val next = rules?.next
            if (countdown != null && next != null) {
                VideoCountdownOverlay(countdown, next, compact, onCancel = rules.countdown::cancel, onNow = rules::goOn)
            }

            error?.let { code ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.align(Alignment.Center).padding(if (compact) 8.dp else 24.dp),
                ) {
                    Column(Modifier.padding(if (compact) 12.dp else 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            when {
                                youTube == null -> "Не удалось воспроизвести файл"
                                sponsorsOnly -> "Только для спонсоров"
                                else -> "Видео не открылось"
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(if (sponsorsOnly) SPONSORS_ONLY_MESSAGE else code, style = MaterialTheme.typography.bodySmall)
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
                            if (!compact) TextButton(onClick = host::onBack) { Text("Закрыть") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPage(
    youTube: Boolean,
    videoId: String?,
    captionsOn: Boolean,
    speed: Float,
    sleepLabel: String?,
    repeatMode: Int,
    /** Null where the picture has only one size. */
    resizeMode: Int?,
    onOpen: (Sheet) -> Unit,
) = GroupSheetContent(
    title = "Настройки видео",
    icon = MegaPlayerIcons.Outlined.Tune,
    supportingText =
        listOfNotNull(qualityTitle().takeIf { youTube }, speedText(speed), sleepLabel?.let { "сон: $it" }).joinToString(" · "),
) {
    val settings = Settings.shared
    PlayerMenuPrimaryActions(
        listOf(
            if (youTube) {
                PlayerMenuAction(MegaPlayerIcons.Outlined.HighQuality, "Качество") { onOpen(Sheet.Quality) }
            } else {
                PlayerMenuAction(MegaPlayerIcons.Outlined.GraphicEq, "Дорожка") { onOpen(Sheet.Audio) }
            },
            PlayerMenuAction(MegaPlayerIcons.Outlined.Speed, "Скорость", selected = speed != 1f) { onOpen(Sheet.Speed) },
            PlayerMenuAction(MegaPlayerIcons.Outlined.ClosedCaption, "Субтитры", selected = captionsOn) { onOpen(Sheet.Subtitles) },
            PlayerMenuAction(MegaPlayerIcons.Outlined.Bedtime, "Таймер", selected = sleepLabel != null) { onOpen(Sheet.Sleep) },
        ),
    )
    PlayerMenuActionGroup(
        listOfNotNull(
            PlayerMenuAction(
                MegaPlayerIcons.Outlined.Bolt,
                "Пропускать рекламу в роликах",
                description = "Вставки отмечают зрители SponsorBlock",
                selected = settings.youtubeSponsorBlock,
            ) { settings.youtubeSponsorBlock = !settings.youtubeSponsorBlock }.takeIf { youTube },
            PlayerMenuAction(
                MegaPlayerIcons.Outlined.Edit,
                "Отметки SponsorBlock",
                description = "Отметить вставку или проголосовать",
                opensMenu = true,
            ) { onOpen(Sheet.Marks) }.takeIf { youTube && settings.youtubeSponsorBlock && settings.sponsorBlockContribute },
            PlayerMenuAction(
                MegaPlayerIcons.Outlined.Headphones,
                "Звук в фоне",
                description = "Видео звучит при выключенном экране",
                selected = settings.videoBackgroundPlay,
            ) { settings.videoBackgroundPlay = !settings.videoBackgroundPlay },
            PlayerMenuAction(
                MegaPlayerIcons.Outlined.PictureInPicture,
                "Маленькое окно при выходе",
                description = "Когда видео идёт, а вы уходите на рабочий стол",
                selected = settings.videoAutoPip,
            ) { settings.videoAutoPip = !settings.videoAutoPip }.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.O },
        ),
    )
    PlayerMenuActionGroup(
        listOfNotNull(
            audioTrackAction(videoId) { onOpen(Sheet.Voice) },
            PlayerMenuAction(MegaPlayerIcons.Outlined.Repeat, "Повтор", value = repeatName(repeatMode), opensMenu = true) {
                onOpen(Sheet.Repeat)
            },
            resizeMode?.let {
                PlayerMenuAction(MegaPlayerIcons.Outlined.AspectRatio, "Масштаб", value = resizeName(it), opensMenu = true) {
                    onOpen(Sheet.Scale)
                }
            },
            PlayerMenuAction(
                MegaPlayerIcons.Outlined.FastForward,
                "Шаг перемотки",
                value = "${settings.videoSeekStepSeconds} с",
                opensMenu = true,
            ) { onOpen(Sheet.SeekStep) },
        ),
    )
}

private fun repeatName(mode: Int): String =
    when (mode) {
        Player.REPEAT_MODE_ONE -> "Это видео"
        Player.REPEAT_MODE_ALL -> "Вся очередь"
        else -> "Выключен"
    }

@UnstableApi
@Composable
private fun QueuePage(
    player: ExoPlayer,
    onBack: (() -> Unit)?,
    onChosen: () -> Unit,
) = GroupSheetContent("Очередь", icon = MegaPlayerIcons.AutoMirrored.Outlined.QueueMusic, scrolls = false, onBack = onBack) {
    val context = LocalContext.current
    val current = player.currentMediaItemIndex
    val count = player.mediaItemCount
    LazyColumn(
        state = rememberLazyListState(initialFirstVisibleItemIndex = (current - 1).coerceAtLeast(0)),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
    ) {
        items(count) { i ->
            val item = player.getMediaItemAt(i)
            SheetChoiceRow(
                option = SheetChoice(i, "${i + 1}. " + item.mediaMetadata.title),
                chosen = i == current,
                index = i,
                count = count,
                modifier =
                    Modifier.selectable(i == current) {
                        player.seekTo(i, ResumeStore.startPosition(context, item.localConfiguration!!.uri))
                        player.play()
                        onChosen()
                    },
            ) {}
        }
    }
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
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
    }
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
        modifier = Modifier.size(40.dp),
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.3f),
                contentColor = Color.White,
                disabledContentColor = Color.White.copy(alpha = 0.3f),
            ),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Hud(
    text: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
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
        }
    }
}

/** The small picture is always shown whole. */
private fun openingResizeMode(compact: Boolean): Int =
    when (Settings.shared.videoResizeMode.takeIf { !compact }) {
        VideoResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        VideoResizeMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

private fun resizeName(mode: Int): String =
    when (mode) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Заполнить"
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Растянуть"
        else -> "По размеру"
    }

internal fun Player.togglePlayback() {
    // Read once: seekTo and prepare change it at once, and a finished or failed video still "wants" to play.
    val state = playbackState
    if (state == Player.STATE_ENDED) seekTo(0)
    if (state == Player.STATE_IDLE) prepare()
    if (playWhenReady && state != Player.STATE_ENDED && state != Player.STATE_IDLE) pause() else play()
}

/** A step from here. The nearest key frame, enough for a finger on the bar, may be the one the video just came from. */
@UnstableApi
internal fun ExoPlayer.seekBy(offsetMs: Long) {
    val usual = seekParameters
    setSeekParameters(SeekParameters.EXACT)
    seekTo((currentPosition + offsetMs).coerceAtLeast(0))
    setSeekParameters(usual)
}

@Composable
private fun PlayIcon(
    isPlaying: Boolean,
    buffering: Boolean,
    finished: Boolean,
    size: Dp = 28.dp,
    /** Which of the icons of the play button is chosen. */
    choice: Int = 0,
) {
    if (buffering && !finished) {
        LoadingIndicator(color = LocalContentColor.current, modifier = Modifier.size(size * (6 / 7f)))
    } else {
        Icon(
            when {
                isPlaying -> pauseIcon(choice)
                finished -> MegaPlayerIcons.Outlined.Replay
                else -> VideoButton.PLAY.icon(choice)
            },
            contentDescription =
                when {
                    isPlaying -> "Пауза"
                    finished -> "Смотреть снова"
                    else -> "Играть"
                },
            modifier = Modifier.size(size),
        )
    }
}

/** The time under a finger or of the picture, the chapter and what is left. */
@Composable
private fun TimeRow(
    seek: VideoSeekState,
    chapters: List<YouTubeChapter>,
    speed: Float,
    onChapters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(formatDuration(seek.shown), color = Color.White, fontSize = 13.sp)
        ChapterButton(chapters, seek, onChapters, Modifier.weight(1f))
        if (speed != 1f) Text("$speed×  ", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
        Text("−" + formatDuration(seek.duration - seek.shown), color = Color.White, fontSize = 13.sp)
        RealLength(seek, 13.sp)
    }
}

@Composable
private fun SwipeSeekHud(
    seek: VideoSeekState,
    frames: StoryboardFrames?,
    chapters: List<YouTubeChapter>,
    compact: Boolean,
    modifier: Modifier,
) {
    if (frames != null) {
        val bounds = if (compact) DpSize(170.dp, 96.dp) else DpSize(240.dp, 135.dp)
        SeekPreview(seek, frames, chapters, bounds, modifier, showChange = true)
    } else {
        Hud(
            "${formatDuration(seek.shown)} / ${formatDuration(seek.duration)}",
            sub = signedDuration(seek.shown - seek.position),
            modifier = modifier,
        )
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.height(32.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.7f)),
    ) {
        Text(text, color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 14.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxHeight().clickable(onClick = onClick).padding(start = 10.dp, end = 14.dp),
        ) {
            Text(button, color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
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
    seek: VideoSeekState,
    chapters: List<YouTubeChapter>,
    besidePreview: Modifier,
    seekBar: @Composable (Modifier) -> Unit,
    onChapters: () -> Unit,
    onTouched: () -> Unit,
    onBack: () -> Unit,
    onCaptions: () -> Unit,
    onSettings: () -> Unit,
    onFullscreen: () -> Unit,
) {
    Row(
        Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .then(besidePreview)
            .padding(4.dp),
    ) {
        BarButton(MegaPlayerIcons.Rounded.KeyboardArrowDown, "Свернуть", onClick = onBack)
        Spacer(Modifier.weight(1f))
        BarButton(MegaPlayerIcons.Filled.ClosedCaption, "Субтитры", onClick = onCaptions)
        BarButton(MegaPlayerIcons.Outlined.Tune, "Качество и скорость", onClick = onSettings)
    }
    if (showButtons) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.align(Alignment.Center).then(besidePreview),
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
                modifier = Modifier.size(48.dp),
            ) { PlayIcon(isPlaying, buffering, finished = VideoPlayerHolder.rules?.finished == true) }
            CenterButton(MegaPlayerIcons.Rounded.SkipNext, "Следующее", enabled = hasNext) {
                onTouched()
                player.seekToNextMediaItem()
            }
        }
    }
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.then(besidePreview).padding(start = 12.dp, end = 4.dp),
        ) {
            CompactTime(seek)
            ChapterButton(chapters, seek, onChapters, Modifier.weight(1f))
            BarButton(MegaPlayerIcons.Filled.Fullscreen, "На весь экран", onClick = onFullscreen)
        }
        seekBar(Modifier.padding(horizontal = 8.dp))
    }
}

@Composable
private fun CompactTime(seek: VideoSeekState) {
    Row {
        Text("${formatDuration(seek.shown)} / ${formatDuration(seek.duration)}", color = Color.White, fontSize = 12.sp)
        RealLength(seek, 12.sp)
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
