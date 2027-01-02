/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.ui.components

import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.util.UnstableApi
import coil3.imageLoader
import com.megaplayer.android.LocalPlaylistAdder
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.ui.player.MusicVideoSurface
import com.megaplayer.android.ui.theme.PlayerColorExtractor
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.error_occurred
import com.megaplayer.shared.generated.resources.next
import com.megaplayer.shared.generated.resources.pause
import com.megaplayer.shared.generated.resources.play
import com.megaplayer.shared.generated.resources.previous
import com.megaplayer.shared.generated.resources.subscribed_to_artist
import com.megaplayer.shared.generated.resources.unknown_artist
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.model.isLive
import com.megaplayer.shared.model.previewThumbnailUrl
import com.megaplayer.shared.playback.interpolatePlaybackPosition
import com.megaplayer.shared.settings.MiniPlayerBackground
import com.megaplayer.shared.settings.MiniPlayerButton
import com.megaplayer.shared.settings.MiniPlayerLook
import com.megaplayer.shared.settings.MiniPlayerProgress
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.displayName
import com.megaplayer.shared.settings.displayNames
import com.megaplayer.shared.settings.musicMiniLook
import com.megaplayer.shared.state.GlobalYouTubeRepository
import com.megaplayer.shared.state.SongLikeState
import com.megaplayer.shared.state.SongMetadataState
import com.megaplayer.shared.state.rememberArtistSubscription
import com.megaplayer.shared.state.toggleArtistSubscription
import com.megaplayer.shared.ui.components.BlurredArtworkBackground
import com.megaplayer.shared.ui.components.BottomSheetState
import com.megaplayer.shared.ui.components.CrossfadeArtwork
import com.megaplayer.shared.ui.components.LiveBadge
import com.megaplayer.shared.ui.components.MiniPlayerActions
import com.megaplayer.shared.ui.components.MiniPlayerBackdrop
import com.megaplayer.shared.ui.components.MiniPlayerButtonState
import com.megaplayer.shared.ui.components.MiniPlayerProgressBar
import com.megaplayer.shared.ui.components.MiniPlayerRow
import com.megaplayer.shared.ui.components.PlayerSheetSurface
import com.megaplayer.shared.ui.components.currentSongArtworkShape
import com.megaplayer.shared.ui.components.focusOutline
import com.megaplayer.shared.ui.components.isLikedAsState
import com.megaplayer.shared.ui.components.miniPlayerColors
import com.megaplayer.shared.ui.components.pictureCorner
import com.megaplayer.shared.ui.components.pictureHeight
import com.megaplayer.shared.ui.components.rememberMiniPlayerPressScale
import com.megaplayer.shared.ui.components.rememberTrackMarquee
import com.megaplayer.shared.ui.components.sliders.collectPlaybackDisplayState
import com.megaplayer.shared.ui.components.sliders.progressAtPixel
import com.megaplayer.shared.ui.components.sliders.progressStepDelayMs
import com.megaplayer.shared.ui.components.withArtwork
import com.megaplayer.shared.ui.haptics.HapticEvent
import com.megaplayer.shared.ui.haptics.MegaPlayerHaptics
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics
import com.megaplayer.shared.ui.player.shouldShowMusicVideoSurface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import timber.log.Timber
import kotlin.math.absoluteValue

@UnstableApi
@Composable
fun MiniPlayer(
    useDesktopLayout: Boolean,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    onExpand: () -> Unit = {},
    onDpadExpand: () -> Unit = onExpand,
    onClose: () -> Unit = {},
    bottomSheetState: BottomSheetState? = null,
    cardFocusRequester: FocusRequester? = null,
) {
    val playerConnection = LocalPlayerConnection.current ?: return

    val currentSong by playerConnection.currentSong.collectAsState(initial = null)
    val isPlaying by playerConnection.isPlaying.collectAsState(initial = false)
    val volume by playerConnection.volume.collectAsState(initial = 1f)
    val isMuted = volume <= 0.01f
    val isPlaybackLoading by playerConnection.isPlaybackLoading.collectAsState(initial = false)
    val playbackResource by playerConnection.currentPlaybackResource.collectAsState(initial = null)
    val isLive = currentSong?.isLive == true || playbackResource?.isLive == true
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isSheetExpanded by remember(bottomSheetState) {
        derivedStateOf { bottomSheetState?.isExpanded == true }
    }
    val miniPlayerActive = !isSheetExpanded && lifecycleState == Lifecycle.State.RESUMED
    val look = Settings.shared.musicMiniLook()
    val progressActive = miniPlayerActive && !useDesktopLayout && !isLive && look.progress != MiniPlayerProgress.NONE
    var progressLengthPx by remember { mutableIntStateOf(0) }
    val duration by playerConnection.duration.collectAsState(initial = 0L)
    val playbackSpeed by playerConnection.playbackSpeedFlow.collectPlaybackDisplayState(progressActive) { it }
    val interpolationSpeed = playbackSpeed
    val isProgressAnimating = progressActive && duration > 0L && isPlaying && !isPlaybackLoading
    val progress =
        key(
            playerConnection,
            currentSong?.id,
            progressActive,
            isLive,
            duration,
            interpolationSpeed,
            isProgressAnimating,
            progressLengthPx,
        ) {
            fun positionProgress(position: Long): Float =
                if (isLive) {
                    1f
                } else if (duration > 0L) {
                    progressAtPixel(position.toFloat() / duration, progressLengthPx)
                } else {
                    0f
                }

            produceState(remember { positionProgress(playerConnection.currentPosition.value) }) {
                if (!progressActive || duration <= 0L) return@produceState
                if (isProgressAnimating) {
                    var sampledPosition = playerConnection.currentPosition.value
                    var sampleAtMs = SystemClock.elapsedRealtime()
                    val stepDelayMs = progressStepDelayMs(duration, progressLengthPx, interpolationSpeed)
                    while (true) {
                        val nowMs = SystemClock.elapsedRealtime()
                        val newSample = playerConnection.currentPosition.value
                        if (newSample != sampledPosition) {
                            sampledPosition = newSample
                            sampleAtMs = nowMs
                        }
                        value =
                            positionProgress(
                                interpolatePlaybackPosition(
                                    sampledPositionMs = sampledPosition,
                                    elapsedRealtimeMs = (nowMs - sampleAtMs).coerceAtLeast(0L),
                                    playbackSpeed = interpolationSpeed,
                                    durationMs = duration,
                                ),
                            )
                        delay(stepDelayMs)
                    }
                } else {
                    playerConnection.currentPosition.collect { value = positionProgress(it) }
                }
            }
        }
    val canSwipeNext by playerConnection.canSkipNext.collectAsState()
    val canSkipNext by playerConnection.canPressNext.collectAsState()
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState(initial = false)
    val crossfadeState = if (miniPlayerActive) playerConnection.crossfadeState.collectAsState() else remember { mutableStateOf(null) }
    val isVideoModeActive by playerConnection.isVideoModeActive.collectAsState()
    val isVideoViewerVisible by playerConnection.isVideoViewerVisible.collectAsState()

    if (currentSong == null) return
    val metadataRevision by SongMetadataState.revision.collectAsState()
    val song = remember(currentSong, metadataRevision) { SongMetadataState.apply(currentSong!!) }
    val nextArtworkUrl by remember(crossfadeState, song.id) {
        derivedStateOf {
            val transition = crossfadeState.value ?: return@derivedStateOf null
            if (transition.progress >= 1f) {
                null
            } else if (transition.nextSong.id == song.id) {
                transition.outgoingSong?.previewThumbnailUrl
            } else {
                transition.nextSong.previewThumbnailUrl
            }
        }
    }
    val artworkCrossfadeProgress =
        remember(crossfadeState, song.id) {
            {
                val transition = crossfadeState.value
                if (transition?.nextSong?.id == song.id) 1f - transition.progress else transition?.progress ?: 0f
            }
        }

    val coroutineScope = rememberCoroutineScope()
    val hapticManager = rememberMegaPlayerHaptics()
    val context = LocalContext.current

    val layoutDirection = LocalLayoutDirection.current
    val dragOffset = remember { mutableStateOf(Offset.Zero) }
    var offsetResetJob by remember { mutableStateOf<Job?>(null) }
    val animationSpec = remember { spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow) }

    fun resetDragOffset() {
        offsetResetJob?.cancel()
        val startOffset = dragOffset.value
        offsetResetJob =
            coroutineScope.launch {
                Animatable(0f).animateTo(1f, animationSpec) {
                    dragOffset.value = startOffset * (1f - value)
                }
                dragOffset.value = Offset.Zero
            }
    }

    // At 73 percent sensitivity the multiplier is 1; it ranges from 1.73 at 0 to 0.73 at 100.
    val sensitivityFactor = (173f - Settings.shared.swipeSensitivity) / 100f
    val swipeThreshold = with(LocalDensity.current) { 100.dp.toPx() } * sensitivityFactor

    val marqueeModifier = rememberTrackMarquee(song.id, miniPlayerActive, 10_000L)
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .then(if (useDesktopLayout) Modifier else Modifier.padding(horizontal = look.marginDp.dp))
                .height(if (useDesktopLayout) DesktopMiniPlayerHeight else look.heightDp.dp)
                .then(
                    if (Settings.shared.miniPlayerSwipeTracks) {
                        Modifier.miniPlayerGestures(
                            layoutDirection = layoutDirection,
                            hapticManager = hapticManager,
                            dragOffset = dragOffset,
                            onDragStart = {
                                offsetResetJob?.cancel()
                                dragOffset.value = Offset.Zero
                            },
                            onResetDragOffset = ::resetDragOffset,
                            swipeThreshold = swipeThreshold,
                            canSkipNext = canSwipeNext,
                            canSkipPrevious = canSkipPrevious,
                            onSkipNext = { playerConnection.skipToNextTrack() },
                            onSkipPrevious = { playerConnection.skipToPreviousTrack() },
                        )
                    } else {
                        Modifier
                    },
                ),
    ) {
        MiniPlayerCard(
            useDesktopLayout = useDesktopLayout,
            currentSong = song,
            isLive = isLive,
            modifier = Modifier.onSizeChanged { progressLengthPx = it.width },
            marqueeModifier = marqueeModifier,
            nextArtworkUrl = nextArtworkUrl,
            active = miniPlayerActive,
            artworkCrossfadeProgress = artworkCrossfadeProgress,
            isPlaying = isPlaying,
            isPlaybackLoading = isPlaybackLoading && miniPlayerActive,
            progress = { progress.value },
            dragOffset = dragOffset,
            onExpand = {
                hapticManager.perform(HapticEvent.PRESS)
                onExpand()
            },
            onDpadExpand = {
                hapticManager.perform(HapticEvent.PRESS)
                onDpadExpand()
            },
            onTogglePlayPause = {
                hapticManager.toggle(!isPlaying)
                playerConnection.togglePlayPause()
            },
            canSkipPrevious = canSkipPrevious,
            onSkipPrevious = { playerConnection.skipToPrevious() },
            canSkipNext = canSkipNext,
            onSkipNext = {
                hapticManager.perform(HapticEvent.PRESS)
                playerConnection.skipToNext()
            },
            onClose = {
                hapticManager.perform(HapticEvent.CONFIRM)
                onClose()
            },
            isMuted = isMuted,
            onLike = { songId ->
                hapticManager.toggle(!SongLikeState.isLiked(songId))
                SongLikeState.toggleLike(song)
            },
            videoPlayer = playerConnection.videoPlayer,
            showVideo =
                shouldShowMusicVideoSurface(
                    isVideoModeActive = isVideoModeActive,
                    isVideoViewerVisible = isVideoViewerVisible,
                    hasVideo = playbackResource?.hasVideo == true,
                    presentationAllowed =
                        Settings.shared.playVideosInMiniPlayer &&
                            miniPlayerActive && isVisible,
                ),
            focusRequester = cardFocusRequester,
        )
    }
}

private fun Modifier.miniPlayerGestures(
    layoutDirection: LayoutDirection,
    hapticManager: MegaPlayerHaptics,
    dragOffset: MutableState<Offset>,
    onDragStart: () -> Unit,
    onResetDragOffset: () -> Unit,
    swipeThreshold: Float,
    canSkipNext: Boolean,
    canSkipPrevious: Boolean,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
) = pointerInput(layoutDirection, swipeThreshold, canSkipNext, canSkipPrevious) {
    var accumulatedX = 0f

    detectHorizontalDragGestures(
        onDragStart = {
            accumulatedX = 0f
            onDragStart()
        },
        onDragCancel = {
            onResetDragOffset()
        },
        onHorizontalDrag = { change, dragAmount ->
            val adjustedDragAmount =
                if (layoutDirection == LayoutDirection.Rtl) -dragAmount else dragAmount
            val tryingToSwipeRight = adjustedDragAmount > 0
            val tryingToSwipeLeft = adjustedDragAmount < 0
            val allowLeft = tryingToSwipeLeft && canSkipNext
            val allowRight = tryingToSwipeRight && canSkipPrevious

            val canReturnToCenter =
                (tryingToSwipeRight && !canSkipPrevious && dragOffset.value.x < 0) ||
                    (tryingToSwipeLeft && !canSkipNext && dragOffset.value.x > 0)

            if (allowLeft || allowRight || canReturnToCenter) {
                accumulatedX += adjustedDragAmount
                dragOffset.value = Offset(accumulatedX, 0f)
                change.consume()
            }
        },
        onDragEnd = {
            onHorizontalDragEnd(
                currentOffset = dragOffset.value.x,
                swipeThreshold = swipeThreshold,
                hapticManager = hapticManager,
                canSkipNext = canSkipNext,
                canSkipPrevious = canSkipPrevious,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
            )
            onResetDragOffset()
        },
    )
}

private fun onHorizontalDragEnd(
    currentOffset: Float,
    swipeThreshold: Float,
    hapticManager: MegaPlayerHaptics,
    canSkipNext: Boolean,
    canSkipPrevious: Boolean,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
) {
    if (currentOffset.absoluteValue > swipeThreshold) {
        if (currentOffset > 0 && canSkipPrevious) {
            Timber.tag("Haptics").d("Trigger MiniPlayer swipe previous")
            hapticManager.performGesture(HapticEvent.CONFIRM)
            onSkipPrevious()
        } else if (currentOffset < 0 && canSkipNext) {
            Timber.tag("Haptics").d("Trigger MiniPlayer swipe next")
            hapticManager.performGesture(HapticEvent.CONFIRM)
            onSkipNext()
        }
    }
}

@UnstableApi
@Composable
internal fun MiniPlayerCard(
    useDesktopLayout: Boolean,
    currentSong: SongItem,
    modifier: Modifier = Modifier,
    isLive: Boolean = false,
    marqueeModifier: Modifier,
    nextArtworkUrl: String? = null,
    artworkCrossfadeProgress: () -> Float = { 0f },
    active: Boolean = true,
    isPlaying: Boolean,
    isPlaybackLoading: Boolean,
    progress: () -> Float,
    dragOffset: State<Offset>,
    onExpand: () -> Unit,
    onDpadExpand: () -> Unit,
    canSkipPrevious: Boolean,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    canSkipNext: Boolean,
    onSkipNext: () -> Unit,
    onClose: () -> Unit,
    isMuted: Boolean,
    onLike: (songId: String) -> Unit,
    videoPlayer: androidx.media3.common.Player?,
    showVideo: Boolean,
    focusRequester: FocusRequester?,
) {
    val look = Settings.shared.musicMiniLook().withArtwork(currentSong.previewThumbnailUrl != null)
    val colors = miniPlayerColors(look)
    val miniPlayerBlurRadiusPx = with(LocalDensity.current) { 60.dp.toPx() }
    val previousLabel = stringResource(Res.string.previous)
    val nextLabel = stringResource(Res.string.next)
    val artworkUrl = currentSong.previewThumbnailUrl
    val useBlurMiniPlayer = useDesktopLayout && look.background == MiniPlayerBackground.BLURRED_ARTWORK
    val useGradientMiniPlayer = useDesktopLayout && look.background == MiniPlayerBackground.GRADIENT
    val useSolidBlackMiniPlayer = useDesktopLayout && look.background == MiniPlayerBackground.SOLID_BLACK
    val context = LocalContext.current
    val gradientColors = rememberMiniPlayerGradient(look, artworkUrl, active)
    val backgroundColor =
        when {
            useSolidBlackMiniPlayer -> Color.Black
            useDesktopLayout -> MaterialTheme.colorScheme.surfaceContainer
            else -> colors.container
        }
    val contentColor =
        if (useSolidBlackMiniPlayer || useGradientMiniPlayer || useBlurMiniPlayer) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryContentColor = contentColor.copy(alpha = 0.7f)
    val buttonBorderColor = contentColor.copy(alpha = 0.3f)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    val animatedScale =
        animateFloatAsState(
            targetValue = if (isPressed) rememberMiniPlayerPressScale() else 1f,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "miniPlayerScale",
        )

    val cornerRadius = if (useDesktopLayout) 0.dp else look.cornerDp.dp
    val cardShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    PlayerSheetSurface(
        modifier =
            modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = dragOffset.value.x
                    scaleX = animatedScale.value
                    scaleY = animatedScale.value
                }.clip(cardShape)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .testTag("mini_player_card")
                .focusOutline(cardShape, borderWidth = 4.dp)
                .semantics { selected = isFocused }
                .onPreviewKeyEvent { event ->
                    if (isFocused && event.type == KeyEventType.KeyUp && (event.key == Key.Enter || event.key == Key.DirectionCenter)) {
                        onDpadExpand()
                        true
                    } else {
                        false
                    }
                }.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onExpand,
                ).semantics {
                    customActions =
                        buildList {
                            if (canSkipPrevious) {
                                add(
                                    CustomAccessibilityAction(previousLabel) {
                                        onSkipPrevious()
                                        true
                                    },
                                )
                            }
                            if (canSkipNext) {
                                add(
                                    CustomAccessibilityAction(nextLabel) {
                                        onSkipNext()
                                        true
                                    },
                                )
                            }
                        }
                },
        cornerRadius = cornerRadius,
        // A shadow would show through a card that is not solid.
        elevation =
            when {
                useDesktopLayout -> 8.dp
                look.opacityPercent < 100 -> 0.dp
                else -> 3.dp
            },
        color = backgroundColor,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (useBlurMiniPlayer) {
                BlurredArtworkBackground(
                    url = artworkUrl,
                    modifier = Modifier.matchParentSize(),
                    blurRadiusPx = miniPlayerBlurRadiusPx,
                    crossfade = true,
                )
                Box(
                    modifier =
                        Modifier
                            .matchParentSize()
                            .background(
                                Color.Black.copy(alpha = 0.45f),
                            ),
                )
            }

            if (useGradientMiniPlayer) {
                val gradient =
                    if (gradientColors.isNotEmpty()) {
                        gradientColors
                    } else {
                        listOf(
                            MaterialTheme.colorScheme.surfaceContainer,
                            MaterialTheme.colorScheme.surfaceContainer,
                        )
                    }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(gradient),
                        ).background(Color.Black.copy(alpha = 0.15f)),
                )
            }

            val subscribeDatabase: MusicDatabase = koinInject()
            val subscribeArtist = currentSong.artists.firstOrNull { !it.id.isNullOrBlank() }
            val subscribeArtistId = subscribeArtist?.id
            val showsSubscribe =
                if (useDesktopLayout) Settings.shared.showMiniPlayerSubscribeButton else MiniPlayerButton.SUBSCRIBE in look.buttons
            val isArtistSubscribed =
                if (active && showsSubscribe) {
                    rememberArtistSubscription(subscribeDatabase, subscribeArtistId)
                } else {
                    false
                }
            val subscribeScope = rememberCoroutineScope()
            val subscribeHaptics = rememberMegaPlayerHaptics()
            val subscribedMessage = stringResource(Res.string.subscribed_to_artist, subscribeArtist?.displayName.orEmpty())
            val subscriptionError = stringResource(Res.string.error_occurred)
            val addToPlaylist = LocalPlaylistAdder.current

            val onSubscribeToggle: (() -> Unit)? =
                subscribeArtistId?.let { artistId ->
                    {
                        subscribeHaptics.toggle(!isArtistSubscribed)
                        toggleArtistSubscription(
                            subscribeScope,
                            subscribeDatabase,
                            GlobalYouTubeRepository.instance,
                            artistId,
                            subscribeArtist?.displayName.orEmpty(),
                            onSubscriptionChanged = { subscribed ->
                                if (subscribed) Toast.makeText(context, subscribedMessage, Toast.LENGTH_SHORT).show()
                            },
                            onError = { Toast.makeText(context, subscriptionError, Toast.LENGTH_SHORT).show() },
                        )
                    }
                }
            val artwork: @Composable (Modifier) -> Unit = { artworkModifier ->
                if (showVideo) {
                    MusicVideoSurface(
                        player = videoPlayer,
                        artworkUrl = artworkUrl,
                        fillContainer = true,
                        showControls = false,
                        cornerRadius = 0.dp,
                        modifier = artworkModifier,
                    )
                } else {
                    CrossfadeArtwork(
                        currentUrl = artworkUrl,
                        nextUrl = nextArtworkUrl,
                        progress = artworkCrossfadeProgress,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = artworkModifier,
                        animate = active,
                    )
                }
            }

            if (useDesktopLayout) {
                DesktopMiniPlayerContent(
                    song = currentSong,
                    isPlaying = isPlaying,
                    isLoading = isPlaybackLoading,
                    isMuted = isMuted,
                    active = active,
                    onTogglePlayPause = onTogglePlayPause,
                    marqueeModifier = marqueeModifier,
                    contentColor = contentColor,
                    secondaryContentColor = secondaryContentColor,
                    artwork = { artwork(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))) },
                    actions = {
                        MiniPlayerActions(
                            isLiked = SongLikeState.isLikedAsState(currentSong.id),
                            isArtistSubscribed = isArtistSubscribed,
                            onAddToPlaylist = { addToPlaylist(listOf(currentSong)) },
                            onLike = { onLike(currentSong.id) },
                            onSubscribeToggle = onSubscribeToggle,
                            borderColor = buttonBorderColor,
                            contentColor = secondaryContentColor,
                        )
                    },
                )
            } else {
                MiniPlayerBackdrop(look, gradientColors) {
                    BlurredArtworkBackground(artworkUrl, it, blurRadiusPx = miniPlayerBlurRadiusPx, crossfade = true)
                }
                MiniPlayerProgressBar(look, colors.progress, progress)
                MiniPlayerRow(
                    look = look,
                    colors = colors,
                    title = currentSong.title,
                    subtitle = currentSong.artists.displayNames().ifBlank { stringResource(Res.string.unknown_artist) },
                    state =
                        MiniPlayerButtonState(
                            playing = isPlaying,
                            loading = isPlaybackLoading,
                            liked = SongLikeState.isLikedAsState(currentSong.id),
                            subscribed = isArtistSubscribed,
                            canGoBack = canSkipPrevious,
                            canGoOn = canSkipNext,
                        ),
                    onButton = { button ->
                        when (button) {
                            MiniPlayerButton.PLAY -> onTogglePlayPause()
                            MiniPlayerButton.CLOSE -> onClose()
                            MiniPlayerButton.NEXT -> onSkipNext()
                            MiniPlayerButton.PREVIOUS -> onSkipPrevious()
                            MiniPlayerButton.LIKE -> onLike(currentSong.id)
                            MiniPlayerButton.PLAYLIST -> addToPlaylist(listOf(currentSong))
                            MiniPlayerButton.SUBSCRIBE -> onSubscribeToggle?.invoke()
                            MiniPlayerButton.WINDOW -> Unit
                        }
                    },
                    pictureWidth = look.pictureHeight,
                    textModifier = marqueeModifier,
                    badge =
                        if (isLive || currentSong.isLive) {
                            { LiveBadge(compact = true) }
                        } else {
                            null
                        },
                ) {
                    val cookie = Settings.shared.expressiveMiniPlayerCookieArtwork
                    val shape = if (cookie) currentSongArtworkShape() else RoundedCornerShape(look.pictureCorner)
                    val playLabel = stringResource(if (isPlaying) Res.string.pause else Res.string.play)
                    artwork(
                        Modifier
                            .fillMaxSize()
                            .clip(shape)
                            .then(
                                if (Settings.shared.expressiveMiniPlayerArtworkPlayback) {
                                    Modifier.clickable(onClickLabel = playLabel, role = Role.Button, onClick = onTogglePlayPause)
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
            }
        }
    }
}

/** The colours of the artwork, once they are known and while [look] asks for them. */
@Composable
internal fun rememberMiniPlayerGradient(
    look: MiniPlayerLook,
    artworkUrl: String?,
    active: Boolean,
): List<Color> {
    val context = LocalContext.current
    val wanted = look.background == MiniPlayerBackground.GRADIENT
    var colors by remember(artworkUrl, wanted) { mutableStateOf<List<Color>>(emptyList()) }
    LaunchedEffect(artworkUrl, wanted, active) {
        if (!wanted || !active || artworkUrl == null) return@LaunchedEffect
        try {
            colors = PlayerColorExtractor.extractColors(context, context.imageLoader, artworkUrl, Color.Black)?.gradient.orEmpty()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            colors = emptyList()
        }
    }
    return colors
}
