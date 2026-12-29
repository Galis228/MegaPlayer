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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.util.UnstableApi
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.megaplayer.android.LocalListenTogetherManager
import com.megaplayer.android.LocalPlaylistAdder
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.ui.player.MusicVideoSurface
import com.megaplayer.android.ui.theme.PlayerColorExtractor
import com.megaplayer.android.video.VideoMiniPlayerHeight
import com.megaplayer.android.youtube.YouTubeRed
import com.megaplayer.shared.constants.ModernMiniPlayerHorizontalPadding
import com.megaplayer.shared.constants.classicMiniPlayerHeight
import com.megaplayer.shared.constants.modernMiniPlayerHeight
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.error_occurred
import com.megaplayer.shared.generated.resources.loading
import com.megaplayer.shared.generated.resources.menu_stop
import com.megaplayer.shared.generated.resources.mute
import com.megaplayer.shared.generated.resources.next
import com.megaplayer.shared.generated.resources.pause
import com.megaplayer.shared.generated.resources.play
import com.megaplayer.shared.generated.resources.previous
import com.megaplayer.shared.generated.resources.subscribed_to_artist
import com.megaplayer.shared.generated.resources.unknown_artist
import com.megaplayer.shared.generated.resources.unmute
import com.megaplayer.shared.listentogether.ListenTogetherRoomRole
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.model.isLive
import com.megaplayer.shared.model.previewThumbnailUrl
import com.megaplayer.shared.playback.interpolatePlaybackPosition
import com.megaplayer.shared.settings.MiniPlayerType
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.displayName
import com.megaplayer.shared.settings.displayNames
import com.megaplayer.shared.state.GlobalYouTubeRepository
import com.megaplayer.shared.state.SongLikeState
import com.megaplayer.shared.state.SongMetadataState
import com.megaplayer.shared.state.rememberArtistSubscription
import com.megaplayer.shared.state.toggleArtistSubscription
import com.megaplayer.shared.ui.LocalIsTv
import com.megaplayer.shared.ui.components.BlurredArtworkBackground
import com.megaplayer.shared.ui.components.BottomSheetState
import com.megaplayer.shared.ui.components.ContainedLoadingIndicator
import com.megaplayer.shared.ui.components.CrossfadeArtwork
import com.megaplayer.shared.ui.components.LiveBadge
import com.megaplayer.shared.ui.components.MiniPlayerActions
import com.megaplayer.shared.ui.components.PlayerSheetSurface
import com.megaplayer.shared.ui.components.focusOutline
import com.megaplayer.shared.ui.components.images.AsyncImage
import com.megaplayer.shared.ui.components.isLikedAsState
import com.megaplayer.shared.ui.components.rememberTrackMarquee
import com.megaplayer.shared.ui.components.sliders.collectPlaybackDisplayState
import com.megaplayer.shared.ui.components.sliders.progressAtPixel
import com.megaplayer.shared.ui.components.sliders.progressStepDelayMs
import com.megaplayer.shared.ui.design.expressive.components.ExpressiveMiniPlayer
import com.megaplayer.shared.ui.design.expressive.components.expressiveMiniPlayerHeight
import com.megaplayer.shared.ui.haptics.HapticEvent
import com.megaplayer.shared.ui.haptics.MegaPlayerHaptics
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.player.shouldShowMusicVideoSurface
import com.megaplayer.shared.ui.tv.tvFocusHighlight
import com.megaplayer.shared.ui.utils.nativeBlurCompat
import com.megaplayer.shared.ui.utils.supportsNativeBlur
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import timber.log.Timber
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** The bar of a song is as high as the one of a collapsed video. */
internal val MiniPlayerHeight = VideoMiniPlayerHeight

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
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(ListenTogetherRoomRole.NONE) }
    val isInListenTogetherRoom by listenTogetherManager?.isInRoom?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val isListenTogetherGuest = isInListenTogetherRoom && listenTogetherRole == ListenTogetherRoomRole.GUEST
    val isMuted = volume <= 0.01f
    val isPlaybackLoading by playerConnection.isPlaybackLoading.collectAsState(initial = false)
    val playbackResource by playerConnection.currentPlaybackResource.collectAsState(initial = null)
    val isLive = currentSong?.isLive == true || playbackResource?.isLive == true
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isSheetExpanded by remember(bottomSheetState) {
        derivedStateOf { bottomSheetState?.isExpanded == true }
    }
    val miniPlayerActive = !isSheetExpanded && lifecycleState == Lifecycle.State.RESUMED
    val progressActive = miniPlayerActive && !useDesktopLayout && !isLive
    var progressLengthPx by remember { mutableIntStateOf(0) }
    val duration by playerConnection.duration.collectAsState(initial = 0L)
    val playbackSpeed by playerConnection.playbackSpeedFlow.collectPlaybackDisplayState(progressActive) { it }
    val isCasting by playerConnection.castState.collectPlaybackDisplayState(progressActive) { it.isConnected }
    val interpolationSpeed = if (isCasting) 1f else playbackSpeed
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
                .height(if (useDesktopLayout) DesktopMiniPlayerHeight else MiniPlayerHeight)
                .miniPlayerGestures(
                    layoutDirection = layoutDirection,
                    hapticManager = hapticManager,
                    dragOffset = dragOffset,
                    onDragStart = {
                        offsetResetJob?.cancel()
                        dragOffset.value = Offset.Zero
                    },
                    onResetDragOffset = ::resetDragOffset,
                    swipeThreshold = swipeThreshold,
                    canSkipNext = canSwipeNext && !isListenTogetherGuest,
                    canSkipPrevious = canSkipPrevious && !isListenTogetherGuest,
                    onSkipNext = { playerConnection.skipToNextTrack() },
                    onSkipPrevious = { playerConnection.skipToPreviousTrack() },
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
                hapticManager.toggle(if (isListenTogetherGuest) isMuted else !isPlaying)
                if (isListenTogetherGuest) {
                    playerConnection.setVolume(if (volume > 0.01f) 0f else 1f)
                } else {
                    playerConnection.togglePlayPause()
                }
            },
            canSkipPrevious = canSkipPrevious && !isListenTogetherGuest,
            onSkipPrevious = { playerConnection.skipToPrevious() },
            canSkipNext = canSkipNext && !isListenTogetherGuest,
            onSkipNext = {
                hapticManager.perform(HapticEvent.PRESS)
                playerConnection.skipToNext()
            },
            onClose = {
                hapticManager.perform(HapticEvent.CONFIRM)
                onClose()
            },
            isListenTogetherGuest = isListenTogetherGuest,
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
            hapticManager.perform(HapticEvent.CONFIRM)
            onSkipPrevious()
        } else if (currentOffset < 0 && canSkipNext) {
            Timber.tag("Haptics").d("Trigger MiniPlayer swipe next")
            hapticManager.perform(HapticEvent.CONFIRM)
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
    isListenTogetherGuest: Boolean,
    isMuted: Boolean,
    onLike: (songId: String) -> Unit,
    videoPlayer: androidx.media3.common.Player?,
    showVideo: Boolean,
    focusRequester: FocusRequester?,
) {
    val miniPlayerBlurRadiusPx = with(LocalDensity.current) { 60.dp.toPx() }
    val previousLabel = stringResource(Res.string.previous)
    val nextLabel = stringResource(Res.string.next)
    val isTv = LocalIsTv.current
    val artworkUrl = currentSong.previewThumbnailUrl
    val useBlurMiniPlayer =
        useDesktopLayout && Settings.shared.miniPlayerBackgroundStyle == "BLURRED_ARTWORK" && artworkUrl != null
    val useGradientMiniPlayer =
        useDesktopLayout && Settings.shared.miniPlayerBackgroundStyle == "GRADIENT" && artworkUrl != null
    val useSolidBlackMiniPlayer = useDesktopLayout && Settings.shared.miniPlayerBackgroundStyle == "SOLID_BLACK"
    val context = LocalContext.current
    var gradientColors by remember(artworkUrl) { mutableStateOf<List<Color>>(emptyList()) }
    LaunchedEffect(artworkUrl, useGradientMiniPlayer, active) {
        if (!useGradientMiniPlayer) {
            gradientColors = emptyList()
        } else if (active) {
            gradientColors =
                try {
                    PlayerColorExtractor.extractColors(context, context.imageLoader, artworkUrl, Color.Black)?.gradient.orEmpty()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    emptyList()
                }
        }
    }
    val backgroundColor =
        when {
            useSolidBlackMiniPlayer -> Color.Black
            useDesktopLayout -> MaterialTheme.colorScheme.surfaceContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLow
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
            targetValue = if (isPressed) 0.98f else 1f,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "miniPlayerScale",
        )

    PlayerSheetSurface(
        modifier =
            modifier
                .fillMaxWidth()
                .height(if (useDesktopLayout) DesktopMiniPlayerHeight else MiniPlayerHeight)
                .graphicsLayer {
                    translationX = dragOffset.value.x
                    scaleX = animatedScale.value
                    scaleY = animatedScale.value
                }.clip(RectangleShape)
                .then(if (!isTv && focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .focusProperties { canFocus = !isTv }
                .testTag("mini_player_card")
                .focusOutline(RectangleShape, borderWidth = 4.dp)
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
        cornerRadius = 0.dp,
        elevation = 8.dp,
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
                val colors =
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
                            Brush.horizontalGradient(colors),
                        ).background(Color.Black.copy(alpha = 0.15f)),
                )
            }

            val subscribeDatabase: MusicDatabase = koinInject()
            val subscribeArtist = currentSong.artists.firstOrNull { !it.id.isNullOrBlank() }
            val subscribeArtistId = subscribeArtist?.id
            val isArtistSubscribed =
                if (active && useDesktopLayout && Settings.shared.showMiniPlayerSubscribeButton) {
                    rememberArtistSubscription(subscribeDatabase, subscribeArtistId)
                } else {
                    false
                }
            val subscribeScope = rememberCoroutineScope()
            val subscribeHaptics = rememberMegaPlayerHaptics()
            val subscribedMessage = stringResource(Res.string.subscribed_to_artist, subscribeArtist?.displayName.orEmpty())
            val subscriptionError = stringResource(Res.string.error_occurred)
            val addToPlaylist = LocalPlaylistAdder.current

            MiniPlayerContent(
                useDesktopLayout = useDesktopLayout,
                active = active,
                isLive = isLive,
                metadataModifier =
                    if (isTv) {
                        Modifier
                            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                            .tvFocusHighlight(scale = 1f, outlined = true)
                            .clickable(onClick = onDpadExpand)
                    } else {
                        Modifier
                    },
                currentSong = currentSong,
                marqueeModifier = marqueeModifier,
                artworkUrl = artworkUrl,
                nextArtworkUrl = nextArtworkUrl,
                artworkCrossfadeProgress = artworkCrossfadeProgress,
                isPlaying = isPlaying,
                isPlaybackLoading = isPlaybackLoading,
                contentColor = contentColor,
                secondaryContentColor = secondaryContentColor,
                buttonBorderColor = buttonBorderColor,
                onTogglePlayPause = onTogglePlayPause,
                canSkipNext = canSkipNext,
                onSkipNext = onSkipNext,
                onClose = onClose,
                isListenTogetherGuest = isListenTogetherGuest,
                isMuted = isMuted,
                onLike = onLike,
                onAddToPlaylist = { addToPlaylist(listOf(currentSong)) },
                artistId = subscribeArtistId,
                isArtistSubscribed = isArtistSubscribed,
                onSubscribeToggle =
                    if (subscribeArtistId != null) {
                        {
                            subscribeHaptics.toggle(!isArtistSubscribed)
                            toggleArtistSubscription(
                                subscribeScope,
                                subscribeDatabase,
                                GlobalYouTubeRepository.instance,
                                subscribeArtistId,
                                subscribeArtist.displayName,
                                onSubscriptionChanged = { subscribed ->
                                    if (subscribed) Toast.makeText(context, subscribedMessage, Toast.LENGTH_SHORT).show()
                                },
                                onError = { Toast.makeText(context, subscriptionError, Toast.LENGTH_SHORT).show() },
                            )
                        }
                    } else {
                        null
                    },
                videoPlayer = videoPlayer,
                showVideo = showVideo,
            )

            if (!useDesktopLayout) {
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(2.dp)
                        .graphicsLayer()
                        .drawBehind { drawRect(YouTubeRed, size = Size(size.width * progress().coerceIn(0f, 1f), size.height)) },
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerContent(
    useDesktopLayout: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier,
    isLive: Boolean = false,
    metadataModifier: Modifier,
    currentSong: SongItem,
    marqueeModifier: Modifier,
    artworkUrl: String?,
    nextArtworkUrl: String?,
    artworkCrossfadeProgress: () -> Float,
    isPlaying: Boolean,
    isPlaybackLoading: Boolean,
    contentColor: Color,
    secondaryContentColor: Color,
    buttonBorderColor: Color,
    onTogglePlayPause: () -> Unit,
    canSkipNext: Boolean,
    onSkipNext: () -> Unit,
    onClose: () -> Unit,
    isListenTogetherGuest: Boolean,
    isMuted: Boolean,
    onLike: (songId: String) -> Unit,
    onAddToPlaylist: () -> Unit,
    artistId: String?,
    isArtistSubscribed: Boolean,
    onSubscribeToggle: (() -> Unit)?,
    videoPlayer: androidx.media3.common.Player?,
    showVideo: Boolean,
) {
    if (useDesktopLayout) {
        DesktopMiniPlayerContent(
            song = currentSong,
            isPlaying = isPlaying,
            isLoading = isPlaybackLoading,
            isGuest = isListenTogetherGuest,
            isMuted = isMuted,
            active = active,
            onTogglePlayPause = onTogglePlayPause,
            marqueeModifier = marqueeModifier,
            contentColor = contentColor,
            secondaryContentColor = secondaryContentColor,
            modifier = modifier,
            artwork = {
                if (showVideo) {
                    MusicVideoSurface(
                        player = videoPlayer,
                        artworkUrl = artworkUrl,
                        fillContainer = true,
                        showControls = false,
                        modifier = Modifier.size(48.dp),
                    )
                } else {
                    CrossfadeArtwork(
                        currentUrl = artworkUrl,
                        nextUrl = nextArtworkUrl,
                        progress = artworkCrossfadeProgress,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                        animate = active,
                    )
                }
            },
            actions = {
                MiniPlayerActions(
                    isLiked = SongLikeState.isLikedAsState(currentSong.id),
                    isArtistSubscribed = isArtistSubscribed,
                    onAddToPlaylist = onAddToPlaylist,
                    onLike = { onLike(currentSong.id) },
                    onSubscribeToggle = onSubscribeToggle.takeIf { artistId != null },
                    borderColor = buttonBorderColor,
                    contentColor = secondaryContentColor,
                )
            },
        )
    } else {
        FlatMiniPlayerContent(
            modifier = modifier,
            metadataModifier = metadataModifier,
            currentSong = currentSong,
            isLive = isLive,
            marqueeModifier = marqueeModifier,
            artworkUrl = artworkUrl,
            nextArtworkUrl = nextArtworkUrl,
            artworkCrossfadeProgress = artworkCrossfadeProgress,
            isPlaying = isPlaying,
            isPlaybackLoading = isPlaybackLoading,
            contentColor = contentColor,
            secondaryContentColor = secondaryContentColor,
            onTogglePlayPause = onTogglePlayPause,
            canSkipNext = canSkipNext,
            onSkipNext = onSkipNext,
            onClose = onClose,
            isListenTogetherGuest = isListenTogetherGuest,
            isMuted = isMuted,
            videoPlayer = videoPlayer,
            showVideo = showVideo,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FlatMiniPlayerContent(
    modifier: Modifier = Modifier,
    metadataModifier: Modifier,
    currentSong: SongItem,
    isLive: Boolean = false,
    marqueeModifier: Modifier,
    artworkUrl: String?,
    nextArtworkUrl: String?,
    artworkCrossfadeProgress: () -> Float,
    isPlaying: Boolean,
    isPlaybackLoading: Boolean,
    contentColor: Color,
    secondaryContentColor: Color,
    onTogglePlayPause: () -> Unit,
    canSkipNext: Boolean,
    onSkipNext: () -> Unit,
    onClose: () -> Unit,
    isListenTogetherGuest: Boolean,
    isMuted: Boolean,
    videoPlayer: androidx.media3.common.Player?,
    showVideo: Boolean,
) {
    val isTv = LocalIsTv.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .fillMaxSize(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier.size(MiniPlayerHeight),
        ) {
            if (showVideo) {
                MusicVideoSurface(
                    player = videoPlayer,
                    artworkUrl = artworkUrl,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 0.dp,
                    fillContainer = true,
                )
            } else {
                CrossfadeArtwork(
                    currentUrl = artworkUrl,
                    nextUrl = nextArtworkUrl,
                    progress = artworkCrossfadeProgress,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f).then(metadataModifier),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isLive || currentSong.isLive) {
                    LiveBadge(compact = true)
                }
                Text(
                    text = currentSong.title,
                    color = contentColor,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = marqueeModifier,
                )
            }

            Text(
                text = currentSong.artists.displayNames().ifBlank { stringResource(Res.string.unknown_artist) },
                color = secondaryContentColor,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = marqueeModifier,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.testTag("mini_player_play").tvFocusHighlight(CircleShape, scale = 1f),
                shapes = IconButtonDefaults.shapes(),
            ) {
                if (isPlaybackLoading) {
                    val loadingText = stringResource(Res.string.loading)
                    LoadingIndicator(
                        modifier = Modifier.size(32.dp).semantics { contentDescription = loadingText },
                        color = contentColor,
                    )
                } else {
                    Icon(
                        imageVector =
                            when {
                                isListenTogetherGuest && isMuted -> MegaPlayerIcons.AutoMirrored.Filled.VolumeOff
                                isListenTogetherGuest -> MegaPlayerIcons.AutoMirrored.Filled.VolumeUp
                                isPlaying -> MegaPlayerIcons.Rounded.Pause
                                else -> MegaPlayerIcons.Rounded.PlayArrow
                            },
                        contentDescription =
                            stringResource(
                                when {
                                    isListenTogetherGuest && isMuted -> Res.string.unmute
                                    isListenTogetherGuest -> Res.string.mute
                                    isPlaying -> Res.string.pause
                                    else -> Res.string.play
                                },
                            ),
                        modifier = Modifier.size(28.dp),
                        tint = contentColor,
                    )
                }
            }

            if (isTv) {
                IconButton(
                    onClick = onSkipNext,
                    enabled = canSkipNext,
                    colors =
                        IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    modifier = Modifier.testTag("mini_player_skip_next").tvFocusHighlight(CircleShape, scale = 1f),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = MegaPlayerIcons.Rounded.SkipNext,
                        contentDescription = stringResource(Res.string.next),
                        modifier = Modifier.size(28.dp),
                    )
                }
            } else {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("mini_player_close"),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(MegaPlayerIcons.Outlined.Close, stringResource(Res.string.menu_stop), tint = contentColor)
                }
            }
        }
    }
}
