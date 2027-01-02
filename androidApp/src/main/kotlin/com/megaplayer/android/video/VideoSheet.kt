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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.megaplayer.android.extensions.findActivity
import com.megaplayer.android.ui.components.rememberMiniPlayerGradient
import com.megaplayer.android.ui.theme.DarkStatusBarEffect
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.youtube.OverVideoTheme
import com.megaplayer.android.youtube.WatchDetails
import com.megaplayer.android.youtube.YouTubeActions
import com.megaplayer.android.youtube.YouTubeSponsorBlock
import com.megaplayer.android.youtube.YouTubeStreams
import com.megaplayer.android.youtube.YouTubeWatchViewModel
import com.megaplayer.android.youtube.shareUrl
import com.megaplayer.android.youtube.toMediaItem
import com.megaplayer.android.youtube.youTubeVideo
import com.megaplayer.shared.settings.MiniPlayerButton
import com.megaplayer.shared.settings.MiniPlayerLook
import com.megaplayer.shared.settings.MiniPlayerProgress
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.videoMiniLook
import com.megaplayer.shared.ui.components.BlurredArtworkBackground
import com.megaplayer.shared.ui.components.MiniPlayerBackdrop
import com.megaplayer.shared.ui.components.MiniPlayerButtonState
import com.megaplayer.shared.ui.components.MiniPlayerColors
import com.megaplayer.shared.ui.components.MiniPlayerPictureInset
import com.megaplayer.shared.ui.components.MiniPlayerProgressBar
import com.megaplayer.shared.ui.components.MiniPlayerRow
import com.megaplayer.shared.ui.components.miniPlayerColors
import com.megaplayer.shared.ui.components.pictureCorner
import com.megaplayer.shared.ui.components.pictureHeight
import com.megaplayer.shared.ui.components.withArtwork
import com.megaplayer.shared.ui.theme.AppMotionDurationScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Rect as ComposeRect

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
 * from the bottom of the screen, and pulling the picture moves it between the two places. The bar stays beside the
 * navigation, which takes [navigationWidth] at the start of the screen.
 */
@UnstableApi
@Composable
internal fun VideoSheet(
    actions: YouTubeActions,
    collapsedBottom: () -> Dp,
    modifier: Modifier = Modifier,
    navigationWidth: () -> Dp = { 0.dp },
) {
    val activity = LocalContext.current.findActivity() as? ComponentActivity ?: return
    DisposableEffect(activity) {
        InAppVideo.hosted = true
        InAppVideo.restore(activity)
        onDispose {
            InAppVideo.hosted = false
            if (activity.isFinishing) InAppVideo.leave(activity)
        }
    }
    if (!InAppVideo.visible) return
    val player = VideoPlayerHolder.peek()
    if (player == null || player.mediaItemCount == 0) {
        LaunchedEffect(Unit) { InAppVideo.hide() }
        return
    }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        VideoSheetContent(activity, player, actions, collapsedBottom, navigationWidth, modifier)
    }
}

@UnstableApi
@Composable
private fun VideoSheetContent(
    activity: ComponentActivity,
    player: ExoPlayer,
    actions: YouTubeActions,
    collapsedBottom: () -> Dp,
    navigationWidth: () -> Dp,
    modifier: Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val watch = viewModel { YouTubeWatchViewModel() }
    val videoWindow = remember(activity) { VideoWindow(activity) }
    val expanded = InAppVideo.expanded
    val inPip = rememberInPip(activity)
    var item by remember(player) { mutableStateOf(player.currentMediaItem) }
    var started by remember(player) { mutableStateOf(player.playbackState != Player.STATE_IDLE) }
    var aspect by remember(player) { mutableFloatStateOf(player.videoSize.aspect) }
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

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState != Player.STATE_IDLE) started = true
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    aspect = videoSize.aspect
                }
            }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    // A video that only waits in the bar after a start of the app needs no page yet.
    LaunchedEffect(player, started || expanded) {
        if (started || expanded) watch.show(player.currentMediaItem?.youTubeVideo)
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
        val artworkUrl =
            item
                ?.mediaMetadata
                ?.artworkUri
                ?.toString()
        val look = Settings.shared.videoMiniLook().withArtwork(artworkUrl != null)
        val barHeight = with(density) { look.heightDp.dp.toPx() }
        val statusBar = WindowInsets.statusBarsIgnoringVisibility.getTop(density).toFloat()
        val sides = WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
        val layoutDirection = LocalLayoutDirection.current
        val margin = with(density) { look.marginDp.dp.toPx() }
        val left = sides.getLeft(density, layoutDirection) + margin
        val right = fullWidth - sides.getRight(density, layoutDirection) - margin
        val navigation = { with(density) { navigationWidth().toPx() } }
        // The card between the edges of the screen or, on that side, of the navigation.
        val cardLeft = { if (layoutDirection == LayoutDirection.Ltr) left + navigation() else left }
        val cardRight = { if (layoutDirection == LayoutDirection.Ltr) right else right - navigation() }
        val miniPicture =
            with(density) { fitInside(Size((right - left) * 0.4f, look.pictureHeight.toPx()), aspect) }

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
        val barColors = miniPlayerColors(look)
        val cardShadow = if (look.opacityPercent < 100) 0.dp else 3.dp
        val barPresent by remember { derivedStateOf { progress.value < 0.1f } }
        val showsBar = (barPresent || dragging) && !inPip
        val bar = if (showsBar) rememberMiniBarState(player, item, look) else null
        val barAlpha = Modifier.graphicsLayer { alpha = 1f - (shown() / 0.1f).coerceAtMost(1f) }
        val onCard =
            Modifier.layout { measurable, constraints ->
                val start = cardLeft().roundToInt()
                val width = (cardRight().roundToInt() - start).coerceAtLeast(0)
                val placeable = measurable.measure(Constraints.fixed(width, barHeight.roundToInt()))
                layout(constraints.maxWidth, placeable.height) { placeable.place(start, 0) }
            }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val open = shown()
                    translationY = barTop() * (1f - open) + if (inPip) 0f else hidden.value
                    clip = open < 1f
                    if (clip) {
                        shape =
                            RoundedRectShape(
                                ComposeRect(
                                    left = lerp(cardLeft(), 0f, open),
                                    top = 0f,
                                    right = lerp(cardRight(), size.width, open),
                                    bottom = lerp(barHeight, size.height, open),
                                ),
                                radius = look.cornerDp.dp.toPx() * (1f - open),
                            )
                        shadowElevation = cardShadow.toPx() * (1f - open)
                    } else {
                        shape = RectangleShape
                        shadowElevation = 0f
                    }
                }.drawWithContent {
                    val open = shown()
                    if (open < 1f) drawRect(barColors.container)
                    // A see-through bar turns solid as soon as it moves.
                    if (open > 0f) drawRect(surface, alpha = (open / 0.03f).coerceAtMost(1f))
                    drawRect(Color.Black, size = Size(size.width, statusBar * open))
                    drawContent()
                },
        ) {
            if (bar != null) {
                val blurRadius = with(density) { 60.dp.toPx() }
                val gradient = rememberMiniPlayerGradient(look, artworkUrl, active = true)
                Box(onCard.then(barAlpha)) {
                    MiniPlayerBackdrop(look, gradient) {
                        BlurredArtworkBackground(artworkUrl, it, blurRadiusPx = blurRadius, crossfade = true)
                    }
                    MiniPlayerProgressBar(look, barColors.progress) { bar.progress }
                }
            }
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
                                        val open = (shown() / 0.3f).coerceAtMost(1f)
                                        // In the bar only the video itself is seen, without the black beside it.
                                        val video = fitInside(size, aspect)
                                        val scale = lerp(miniPicture.width / video.width, 1f, open)
                                        val seen =
                                            ComposeRect(
                                                Offset((size.width - video.width) / 2, (size.height - video.height) / 2) * (1f - open),
                                                Size(lerp(video.width, size.width, open), lerp(video.height, size.height, open)),
                                            )
                                        val inset = MiniPlayerPictureInset.toPx()
                                        val fromCard =
                                            if (layoutDirection == LayoutDirection.Ltr) {
                                                inset
                                            } else {
                                                cardRight() - cardLeft() - miniPicture.width - inset
                                            }
                                        transformOrigin = TransformOrigin(0f, 0f)
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = cardLeft() * (1f - shown()) + fromCard * (1f - open) - seen.left * scale
                                        translationY = (barHeight - miniPicture.height) / 2 * (1f - open) - seen.top * scale
                                        clip = open < 1f
                                        shape =
                                            if (clip) {
                                                RoundedRectShape(seen, look.pictureCorner.toPx() * (1f - open) / scale)
                                            } else {
                                                RectangleShape
                                            }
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
            if (bar != null) {
                val pip = host.onPip
                MiniBar(
                    item = item,
                    // A phone without the small window needs no button for it.
                    look = if (pip == null) look.copy(buttons = look.buttons - MiniPlayerButton.WINDOW) else look,
                    colors = barColors,
                    state = bar,
                    pictureWidth = with(density) { miniPicture.width.toDp() },
                    onButton = { button ->
                        when (button) {
                            MiniPlayerButton.PLAY -> player.togglePlayback()
                            MiniPlayerButton.PREVIOUS -> player.moveOn { seekToPrevious() }
                            MiniPlayerButton.NEXT -> player.moveOn { seekToNextMediaItem() }
                            MiniPlayerButton.WINDOW -> pip?.invoke()
                            MiniPlayerButton.CLOSE -> dismiss()
                            else -> Unit
                        }
                    },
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
                    modifier = onCard.then(barAlpha).then(if (expanded && !dragging) Modifier else drag),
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

/** A video that was only brought back after a start of the app begins to play. */
private fun Player.moveOn(move: Player.() -> Unit) {
    move()
    if (playbackState == Player.STATE_IDLE) prepare()
    play()
}

@UnstableApi
private class MiniBarState(
    player: Player,
) {
    /** Playing or about to. */
    var going by mutableStateOf(player.isGoing)
    var loading by mutableStateOf(player.playbackState == Player.STATE_BUFFERING)
    var hasNext by mutableStateOf(player.hasNextMediaItem())
    var progress by mutableFloatStateOf(0f)
}

@UnstableApi
@Composable
private fun rememberMiniBarState(
    player: Player,
    item: MediaItem?,
    look: MiniPlayerLook,
): MiniBarState {
    val state = remember(player) { MiniBarState(player) }
    var playing by remember(player) { mutableStateOf(player.isPlaying) }
    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onEvents(
                    player: Player,
                    events: Player.Events,
                ) {
                    playing = player.isPlaying
                    state.going = player.isGoing
                    state.loading = player.playbackState == Player.STATE_BUFFERING
                    state.hasNext = player.hasNextMediaItem()
                }
            }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val wanted = look.progress != MiniPlayerProgress.NONE
    LaunchedEffect(player, item, playing, wanted) {
        while (wanted) {
            val duration = player.knownDuration.takeIf { it > 0 }
            state.progress = duration?.let { player.currentPosition.toFloat() / it } ?: 0f
            if (!playing) break
            delay(500)
        }
    }
    return state
}

/** The collapsed video: its title and buttons beside the small picture. */
@UnstableApi
@Composable
private fun MiniBar(
    item: MediaItem?,
    look: MiniPlayerLook,
    colors: MiniPlayerColors,
    state: MiniBarState,
    pictureWidth: Dp,
    onButton: (MiniPlayerButton) -> Unit,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clickable(onClickLabel = "Развернуть видео", onClick = onOpen)
            // The button for it can be taken away, and the swipe is out of reach for TalkBack.
            .semantics {
                customActions =
                    listOf(
                        CustomAccessibilityAction("Закрыть видео") {
                            onClose()
                            true
                        },
                    )
            },
    ) {
        MiniPlayerRow(
            look = look,
            colors = colors,
            title =
                item
                    ?.mediaMetadata
                    ?.title
                    ?.toString()
                    .orEmpty(),
            subtitle = item?.youTubeVideo?.channel.orEmpty(),
            state = MiniPlayerButtonState(playing = state.going, loading = state.loading && state.going, canGoOn = state.hasNext),
            onButton = onButton,
            pictureWidth = pictureWidth,
            // The picture itself lies underneath and grows into the page.
            picture = {},
        )
    }
}

/** A video whose size is not known yet has the usual shape. */
private val VideoSize.aspect: Float
    get() = if (width > 0 && height > 0) width * pixelWidthHeightRatio / height else 16f / 9

/** The largest size with this ratio of the sides that fits into [box]. */
internal fun fitInside(
    box: Size,
    aspect: Float,
): Size = if (box.width / aspect <= box.height) Size(box.width, box.width / aspect) else Size(box.height * aspect, box.height)

private data class RoundedRectShape(
    val rect: ComposeRect,
    val radius: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Rounded(RoundRect(rect, CornerRadius(radius)))
}
