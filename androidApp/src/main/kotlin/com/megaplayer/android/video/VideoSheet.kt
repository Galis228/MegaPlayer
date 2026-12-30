package com.megaplayer.android.video

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.megaplayer.android.extensions.findActivity
import com.megaplayer.android.ui.theme.DarkStatusBarEffect
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.youtube.OverVideoTheme
import com.megaplayer.android.youtube.WatchDetails
import com.megaplayer.android.youtube.YouTubeActions
import com.megaplayer.android.youtube.YouTubeRed
import com.megaplayer.android.youtube.YouTubeSponsorBlock
import com.megaplayer.android.youtube.YouTubeStreams
import com.megaplayer.android.youtube.YouTubeWatchViewModel
import com.megaplayer.android.youtube.shareUrl
import com.megaplayer.android.youtube.toMediaItem
import com.megaplayer.android.youtube.youTubeVideo
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.theme.AppMotionDurationScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val VideoMiniPlayerHeight = 60.dp

/**
 * Always ends at [target]. A late movement of the finger can break the animation off, and then nothing would start it
 * again, so the sheet would stay halfway.
 */
internal suspend fun Animatable<Float, AnimationVector1D>.settleTo(
    target: Float,
    velocity: Float,
    held: () -> Boolean,
) {
    try {
        animateTo(target, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 500f), initialVelocity = velocity)
    } catch (interrupted: CancellationException) {
        currentCoroutineContext().ensureActive()
        if (!held()) snapTo(target)
    }
}

/** A finger let go with this speed, whichever way the video ends up going. */
private class Release(
    val velocity: Float,
)

/**
 * Shows [InAppVideo] over the app. The page and the bar are one thing: [collapsedBottom] is how far the bar stands
 * from the bottom of the screen, and pulling the picture moves it between the two places.
 */
@UnstableApi
@Composable
internal fun VideoSheet(
    actions: YouTubeActions,
    collapsedBottom: () -> Dp,
    modifier: Modifier = Modifier,
) {
    val activity = LocalContext.current.findActivity() as? ComponentActivity ?: return
    DisposableEffect(activity) {
        InAppVideo.hosted = true
        onDispose {
            InAppVideo.hosted = false
            if (activity.isFinishing) InAppVideo.close(activity)
        }
    }
    if (!InAppVideo.visible) return
    val player = VideoPlayerHolder.peek()
    if (player == null || player.mediaItemCount == 0) {
        LaunchedEffect(Unit) { InAppVideo.hide() }
        return
    }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        VideoSheetContent(activity, player, actions, collapsedBottom, modifier)
    }
}

@UnstableApi
@Composable
private fun VideoSheetContent(
    activity: ComponentActivity,
    player: ExoPlayer,
    actions: YouTubeActions,
    collapsedBottom: () -> Dp,
    modifier: Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val watch = viewModel { YouTubeWatchViewModel() }
    val videoWindow = remember(activity) { VideoWindow(activity) }
    val expanded = InAppVideo.expanded
    val inPip = rememberInPip(activity)
    var item by remember(player) { mutableStateOf(player.currentMediaItem) }
    var pictureAt by remember { mutableStateOf<LayoutCoordinates?>(null) }

    fun updatePip() {
        val picture = pictureAt?.takeIf { it.isAttached }?.boundsInWindow()
        val source = picture?.let { Rect(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt()) }
        videoWindow.updatePip(player, auto = InAppVideo.visible && Settings.shared.videoAutoPip && player.isPlaying, source)
    }

    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    item = mediaItem
                    watch.show(mediaItem?.youTubeVideo)
                    if (mediaItem == null) InAppVideo.hide()
                }
            }
        player.addListener(listener)
        watch.show(player.currentMediaItem?.youTubeVideo)
        onDispose { player.removeListener(listener) }
    }
    QueueNextVideo(player, watch)
    WindowEffects(activity, player, videoWindow, inPip)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val fullHeight = constraints.maxHeight.toFloat()
        val fullWidth = constraints.maxWidth.toFloat()
        val landscape = fullWidth > fullHeight
        val roomy = LocalConfiguration.current.smallestScreenWidthDp >= 600
        val showsFull = inPip || (expanded && (InAppVideo.fullscreen || (landscape && !roomy)))
        // Collapsed, the picture has the same shape as on the page.
        val pageHeight = minOf(fullWidth * 9 / 16, fullHeight * 0.6f)
        val barHeight = with(density) { VideoMiniPlayerHeight.toPx() }
        val statusBar = WindowInsets.statusBarsIgnoringVisibility.getTop(density).toFloat()
        val sides = WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
        val left = sides.getLeft(density, LocalLayoutDirection.current).toFloat()

        // 0 is the bar, 1 is the page.
        val progress = remember { Animatable(if (expanded) 1f else 0f) }
        // Moves all of it down out of sight, when the video appears and when the bar is swiped away.
        val hidden = remember { Animatable(if (expanded) fullHeight else barHeight) }
        val fullscreenMs = Settings.shared.videoFullscreenDurationMs
        val fullscreenSpec = tween<Float>(fullscreenMs, easing = FastOutSlowInEasing)
        val animatedFull = animateFloatAsState(if (showsFull) 1f else 0f, fullscreenSpec, label = "fullscreen")
        val full = { if (inPip) 1f else animatedFull.value }
        val shown = { if (inPip) 1f else progress.value }
        val barTop = { fullHeight - barHeight - with(density) { collapsedBottom().toPx() } }
        // What the finger holds has to stay on the screen until it is let go, or the gesture breaks off halfway.
        var dragging by remember { mutableStateOf(false) }
        var release by remember { mutableStateOf(Release(0f)) }

        LaunchedEffect(Unit) { hidden.animateTo(0f, tween(300, easing = FastOutSlowInEasing)) }
        LaunchedEffect(expanded, release) {
            progress.settleTo(if (expanded) 1f else 0f, release.velocity) { dragging }
            updatePip()
        }
        LaunchedEffect(showsFull, landscape) {
            delay((fullscreenMs * AppMotionDurationScale.scaleFactor).toLong() + 50)
            updatePip()
        }

        fun minimize() = InAppVideo.collapse(activity)

        fun dismiss() {
            val closing = player.currentMediaItem?.mediaId
            scope.launch {
                hidden.animateTo(barHeight + fullHeight - barTop(), tween(180))
                // Another video may have been opened while this one was leaving.
                if (player.currentMediaItem?.mediaId == closing) InAppVideo.close(activity) else hidden.snapTo(0f)
            }
        }

        val canExpand = item?.youTubeVideo != null
        var pulledUp by remember { mutableFloatStateOf(0f) }
        val fullscreenPull = with(density) { 72.dp.toPx() }

        fun settle(velocity: Float) {
            dragging = false
            val settings = Settings.shared
            if (hidden.value > 0f) {
                val away = velocity > SHEET_FLING || hidden.value > barHeight / 2
                if (!InAppVideo.expanded && settings.videoMiniSwipeClose && away) return dismiss()
                scope.launch { hidden.animateTo(0f) }
            }
            val open =
                videoSheetOpens(
                    expanded = InAppVideo.expanded,
                    progress = progress.value,
                    velocity = velocity,
                    mayMinimize = settings.videoGestureSwipeDownMinimize,
                    mayExpand = canExpand && settings.videoMiniSwipeExpand,
                )
            if (!open) {
                if (InAppVideo.expanded) minimize()
            } else if (!InAppVideo.expanded) {
                InAppVideo.expand()
            } else if (settings.videoGestureSwipeUpFullscreen && progress.value > 0.99f) {
                if (pulledUp > fullscreenPull || (pulledUp > 0f && velocity < -SHEET_FLING)) InAppVideo.showFullscreen(true, roomy)
            }
            release = Release(-velocity / barTop())
        }
        val dragState =
            rememberDraggableState { delta ->
                val settings = Settings.shared
                val mayOpenOrClose =
                    if (InAppVideo.expanded) settings.videoGestureSwipeDownMinimize else canExpand && settings.videoMiniSwipeExpand
                scope.launch {
                    // A movement that comes after the finger is gone would stop the sheet halfway.
                    if (!dragging) return@launch
                    val moved = progress.value - delta / barTop()
                    pulledUp = if (InAppVideo.expanded && moved >= 1f) pulledUp - delta else 0f
                    when {
                        // The bar can also be pushed down out of the screen.
                        !InAppVideo.expanded && (moved < 0f || hidden.value > 0f) -> {
                            if (settings.videoMiniSwipeClose) hidden.snapTo((hidden.value + delta).coerceAtLeast(0f))
                        }

                        mayOpenOrClose -> {
                            progress.snapTo(moved.coerceIn(0f, 1f))
                        }
                    }
                }
            }
        val dragAllowed =
            with(Settings.shared) {
                if (expanded) {
                    videoGestureSwipeDownMinimize || videoGestureSwipeUpFullscreen
                } else {
                    videoMiniSwipeExpand || videoMiniSwipeClose
                }
            }
        val drag =
            Modifier.draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                enabled = dragAllowed || dragging,
                onDragStarted = {
                    dragging = true
                    pulledUp = 0f
                },
                onDragStopped = { settle(it) },
            )
        // The small window takes the bar away from under the finger.
        LaunchedEffect(inPip) { if (inPip && dragging) settle(0f) }

        if (expanded) {
            // Registered anew each time, so that it stands above the pages opened while the video was in the bar.
            BackHandler {
                if (showsFull) InAppVideo.showFullscreen(false, roomy) else minimize()
            }
        }
        val host =
            remember(player, landscape, showsFull, roomy) {
                object : VideoScreenHost {
                    override var brightness: Float
                        get() = videoWindow.brightness
                        set(value) {
                            videoWindow.brightness = value
                        }

                    override fun onFullscreen() = InAppVideo.showFullscreen(!showsFull, roomy)

                    override fun onBack() = if (showsFull) InAppVideo.showFullscreen(false, roomy) else minimize()

                    override val onPip: (() -> Unit)?
                        get() = if (videoWindow.canEnterPip) ({ videoWindow.enterPip(player) }) else null

                    override fun onRotate() = InAppVideo.rotate(landscape)

                    // The videos of YouTube have no button for it.
                    override fun onPickSubtitle() = Unit

                    override fun onPlaybackChanged() = updatePip()

                    override fun onVideoSize(size: VideoSize) = updatePip()
                }
            }
        val collapsed by remember { derivedStateOf { progress.value == 0f } }
        val atRest = collapsed && !expanded && !inPip
        // Without this every frame of the way to the full screen would build the page anew.
        val fullDone by remember { derivedStateOf { animatedFull.value == 1f } }
        val pagePresent = !atRest && !(showsFull && fullDone) && !inPip
        val pageActions =
            remember(activity, actions) {
                YouTubeActions(
                    onVideo = { VideoPlayback.playNext(activity, it) },
                    onChannel = { id, name ->
                        InAppVideo.collapse(activity)
                        actions.onChannel(id, name)
                    },
                    onPlaylist = {
                        InAppVideo.collapse(activity)
                        actions.onPlaylist(it)
                    },
                    onShort = {
                        InAppVideo.close(activity)
                        actions.onShort(it)
                    },
                )
            }
        // The black strip above the picture needs light icons in the light theme too.
        if (expanded) DarkStatusBarEffect()
        val surface = MaterialTheme.colorScheme.surface
        val barColor = MaterialTheme.colorScheme.surfaceContainer

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = barTop() * (1f - shown()) + if (inPip) 0f else hidden.value }
                .drawWithContent {
                    clipRect(bottom = lerp(barHeight, size.height, shown())) {
                        drawRect(if (shown() == 0f) barColor else surface)
                        drawRect(Color.Black, size = Size(size.width, statusBar * shown()))
                        this@drawWithContent.drawContent()
                    }
                },
        ) {
            // The app below must not get the touches that nothing on the page takes.
            Column(Modifier.fillMaxSize().then(if (atRest) Modifier else Modifier.pointerInput(Unit) {})) {
                Box(
                    Modifier
                        .layout { measurable, constraints ->
                            val top = lerp(statusBar, 0f, full()).roundToInt()
                            val height = lerp(pageHeight, fullHeight, full()).roundToInt()
                            val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
                            layout(placeable.width, top + height) { placeable.place(0, top) }
                        }.graphicsLayer { translationY = -statusBar * (1f - full()) * (1f - shown()) }
                        // At rest only the bar takes touches: this box reaches below it.
                        .then(if ((atRest || showsFull) && !dragging) Modifier else drag),
                ) {
                    OverVideoTheme {
                        PlayerScreen(
                            player = player,
                            host = host,
                            youTube = item?.youTubeVideo,
                            chapters = watch.page?.chapters.orEmpty(),
                            compact = !showsFull,
                            pictureOnly = !expanded || inPip,
                            controlsAlpha = { ((shown() - 0.8f) / 0.2f).coerceIn(0f, 1f) },
                            modifier =
                                Modifier
                                    .onGloballyPositioned { pictureAt = it }
                                    .graphicsLayer {
                                        // The picture stays as wide as the screen until the page is almost down.
                                        val scale = lerp(barHeight / size.height, 1f, (shown() / 0.3f).coerceAtMost(1f))
                                        transformOrigin = TransformOrigin(0f, 0f)
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = left * (1f - shown())
                                    },
                        )
                    }
                }
                if (pagePresent) {
                    WatchDetails(
                        viewModel = watch,
                        actions = pageActions,
                        audioOnly = YouTubeStreams.audioOnly,
                        onAudioOnly = {
                            YouTubeStreams.audioOnly = !YouTubeStreams.audioOnly
                            VideoPlayback.reloadStreams(activity)
                        },
                        onPip = host.onPip,
                        onShare = { watch.video?.let { activity.shareText(shareUrl(it.id)) } },
                        onMoment = { position ->
                            player.seekTo(position)
                            player.play()
                        },
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .graphicsLayer { alpha = ((shown() - 0.2f) / 0.6f).coerceIn(0f, 1f) },
                    )
                }
            }
            val barPresent by remember { derivedStateOf { progress.value < 0.1f } }
            if ((barPresent || dragging) && !inPip) {
                MiniBar(
                    player = player,
                    item = item,
                    pictureWidth = with(density) { (fullWidth * barHeight / pageHeight).toDp() },
                    onOpen = {
                        if (canExpand) {
                            InAppVideo.expand()
                        } else {
                            // Still inside the app: before Android 12 the video would go into the small window.
                            activity.startActivity(
                                Intent(activity, VideoPlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION),
                            )
                        }
                    },
                    onClose = ::dismiss,
                    modifier =
                        Modifier
                            .graphicsLayer { alpha = 1f - (shown() / 0.1f).coerceAtMost(1f) }
                            .then(if (expanded && !dragging) Modifier else drag)
                            .windowInsetsPadding(sides),
                )
            }
        }
    }
}

@Composable
private fun rememberInPip(activity: ComponentActivity): Boolean {
    var inPip by remember(activity) {
        mutableStateOf(Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInPictureInPictureMode)
    }
    DisposableEffect(activity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
        activity.addOnPictureInPictureModeChangedListener(listener)
        onDispose { activity.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return inPip
}

/** Queues the first related video, so "next" works and playback goes on by itself. */
@UnstableApi
@Composable
private fun QueueNextVideo(
    player: ExoPlayer,
    watch: YouTubeWatchViewModel,
) {
    val related = watch.related.items
    LaunchedEffect(watch.video?.id, related) {
        if (watch.video == null || watch.video != player.currentMediaItem?.youTubeVideo || player.hasNextMediaItem()) {
            return@LaunchedEffect
        }
        val queued = (0 until player.mediaItemCount).mapNotNullTo(HashSet()) { player.getMediaItemAt(it).youTubeVideo?.id }
        watch.next(queued)?.let { player.addMediaItem(it.toMediaItem()) }
    }
}

/** Lends the window of the app to the video, and gives it back as it was. */
@UnstableApi
@Composable
private fun WindowEffects(
    activity: ComponentActivity,
    player: ExoPlayer,
    videoWindow: VideoWindow,
    inPip: Boolean,
) {
    val currentInPip by rememberUpdatedState(inPip)
    val expanded = InAppVideo.expanded
    val landscapePhone =
        LocalConfiguration.current.run { orientation == Configuration.ORIENTATION_LANDSCAPE && smallestScreenWidthDp < 600 }
    val barsHidden = expanded && !inPip && (InAppVideo.fullscreen || landscapePhone)

    DisposableEffect(InAppVideo.orientation) {
        activity.requestedOrientation = InAppVideo.orientation
        onDispose { activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    DisposableEffect(barsHidden) {
        if (barsHidden) videoWindow.hideBars()
        onDispose {
            if (barsHidden) {
                videoWindow.showBars()
                videoWindow.resetBrightness()
            }
        }
    }
    DisposableEffect(expanded) {
        val restore = if (expanded) videoWindow.useLightIcons() else null
        onDispose { restore?.invoke() }
    }
    DisposableEffect(player) {
        // Newer versions of Android do this by themselves.
        val leaving =
            Runnable {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && Settings.shared.videoAutoPip && player.isPlaying) {
                    videoWindow.enterPip(player)
                }
            }
        activity.addOnUserLeaveHintListener(leaving)
        onDispose {
            activity.removeOnUserLeaveHintListener(leaving)
            videoWindow.updatePip(player, auto = false)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        YouTubeSponsorBlock.forgetSkip()
        VideoPlayback.onShown(activity)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        // The player for the phone's videos may have taken over already.
        if (InAppVideo.visible && !activity.isChangingConfigurations) {
            VideoPlayback.onHidden(activity, YouTubeStreams.audioOnly)
        }
    }
}

/** The collapsed video: its title and the two buttons that matter, beside the small picture. */
@UnstableApi
@Composable
private fun MiniBar(
    player: ExoPlayer,
    item: MediaItem?,
    pictureWidth: Dp,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var playing by remember(player) { mutableStateOf(player.isPlaying) }
    var progress by remember(player) { mutableFloatStateOf(0f) }
    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playing = isPlaying
                }
            }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player, item, playing) {
        while (true) {
            val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 }
            progress = duration?.let { player.currentPosition.toFloat() / it } ?: 0f
            if (!playing) break
            delay(500)
        }
    }
    Box(modifier.fillMaxWidth().height(VideoMiniPlayerHeight).clickable(onClickLabel = "Развернуть видео", onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize().padding(start = pictureWidth)) {
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    item
                        ?.mediaMetadata
                        ?.title
                        ?.toString()
                        .orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    item?.youTubeVideo?.channel.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { player.togglePlayback() }) {
                Icon(
                    if (playing) MegaPlayerIcons.Rounded.Pause else MegaPlayerIcons.Rounded.PlayArrow,
                    if (playing) "Пауза" else "Продолжить",
                )
            }
            IconButton(onClick = onClose) { Icon(MegaPlayerIcons.Outlined.Close, "Закрыть видео") }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(2.dp)
                .background(YouTubeRed),
        )
    }
}
