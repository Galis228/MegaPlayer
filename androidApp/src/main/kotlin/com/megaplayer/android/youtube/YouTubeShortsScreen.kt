@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.youtube

import android.content.Context
import android.view.TextureView
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.ui.component.LocalAppHeaderState
import com.megaplayer.android.ui.theme.DarkStatusBarEffect
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.video.AudioTrackOptions
import com.megaplayer.android.video.CaptionOptions
import com.megaplayer.android.video.InAppVideo
import com.megaplayer.android.video.OptionPage
import com.megaplayer.android.video.QualityOptions
import com.megaplayer.android.video.ShortCaptions
import com.megaplayer.android.video.SpeedOptions
import com.megaplayer.android.video.VideoPlayback
import com.megaplayer.android.video.VideoSeekState
import com.megaplayer.android.video.audioTrackAction
import com.megaplayer.android.video.formatDuration
import com.megaplayer.android.video.isGoing
import com.megaplayer.android.video.qualityTitle
import com.megaplayer.android.video.quickStartLoadControl
import com.megaplayer.android.video.seekBy
import com.megaplayer.android.video.speedLabel
import com.megaplayer.android.video.speedText
import com.megaplayer.shared.settings.SHORTS_SEEK_SECONDS
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.ShortsEndAction
import com.megaplayer.shared.ui.components.GroupSheetContent
import com.megaplayer.shared.ui.components.ModalBottomSheet
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PlayerMenuActionGroup
import com.megaplayer.shared.ui.components.PlayerMenuPrimaryActions
import com.megaplayer.shared.ui.components.SheetChoice
import com.megaplayer.shared.ui.components.SheetPages
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.components.rememberWholeSheetState
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class YouTubeShortsViewModel : ViewModel() {
    var shorts by mutableStateOf<List<YouTubeShort>>(emptyList())
        private set
    var failed by mutableStateOf(false)
        private set

    /** Grows when the feed starts anew, so that the player and the pager start anew too. */
    var generation by mutableIntStateOf(0)
        private set

    /** The video being watched, kept while a channel page covers the feed. */
    var page = 0
    val details = mutableStateMapOf<String, YouTubeShortDetails>()
    private val requested = HashSet<String>()
    private var continuation: String? = null
    private var ended = false
    private var job: Job? = null

    /** Starts with [first] when a certain video was tapped; otherwise YouTube chooses. */
    fun start(first: YouTubeShort?) {
        job?.cancel()
        job = null
        shorts = listOfNotNull(first)
        continuation = null
        ended = false
        page = 0
        generation++
        loadMore()
    }

    fun loadMore() {
        if (ended || job?.isActive == true) return
        failed = false
        job =
            viewModelScope.launch {
                try {
                    // The first answer may hold nothing but its own video, so a second one follows it.
                    repeat(3) {
                        val loaded = YouTubeApi.shorts(continuation)
                        val known = shorts.mapTo(HashSet()) { it.id }
                        val added = loaded.shorts.filter { it.id !in known }.distinctBy { it.id }
                        ended = loaded.continuation == null || loaded.continuation == continuation
                        continuation = loaded.continuation
                        shorts = shorts + added
                        if (ended || shorts.size - page > PRELOAD) return@launch
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failed = true
                }
            }
    }

    fun shown(page: Int) {
        this.page = page
        if (shorts.size - page <= PRELOAD) loadMore()
        shorts.drop(page).take(2).forEach { loadDetails(it.id) }
    }

    private fun loadDetails(id: String) {
        if (!requested.add(id)) return
        viewModelScope.launch {
            runCatching { YouTubeApi.shortDetails(id) }
                .onSuccess { details[id] = it }
                .onFailure { requested -= id }
        }
    }

    private companion object {
        const val PRELOAD = 3
    }
}

/** What the player of the feed is doing, for the composables. */
private class ShortsPlayback {
    var playing by mutableStateOf(false)
    var buffering by mutableStateOf(true)
    var failed by mutableStateOf(false)
    var size by mutableStateOf(VideoSize.UNKNOWN)

    /** The video whose picture is on the screen; until then its still is shown. */
    var shownId by mutableStateOf<String?>(null)
    val seek = VideoSeekState(0L)
    var speed by mutableFloatStateOf(1f)

    /** Paused with a tap, so it does not go on by itself after another page. */
    var pausedByUser by mutableStateOf(false)

    /** Taps that ask for the header instead of a pause. */
    var headerCalls by mutableIntStateOf(0)

    /** A finger held on the picture plays it faster. */
    var boosted by mutableStateOf(false)

    /** Comments or settings of a video are open, so another video must not take their place. */
    var sheetOpen by mutableStateOf(false)
}

@OptIn(UnstableApi::class)
@Composable
fun YouTubeShortsScreen(actions: YouTubeActions) {
    val viewModel = viewModel { YouTubeShortsViewModel() }
    val context = LocalContext.current
    val music = LocalPlayerConnection.current
    LaunchedEffect(Unit) {
        music?.pausePlayback()
        InAppVideo.close(context)
        YouTubeStreams.audioOnly = false
    }
    val start = YouTubeSection.startShort
    LaunchedEffect(start) {
        if (start != null) {
            viewModel.start(start)
            YouTubeSection.startShort = null
        } else if (viewModel.generation == 0) {
            viewModel.start(null)
        }
    }
    val leaving = LocalSectionLeaving.current
    BackHandler(enabled = !leaving) { actions.onSection(AppSection.YouTube) }
    if (!leaving) DarkStatusBarEffect()
    OverVideoTheme { ShortsContent(viewModel, actions) }
}

@Composable
private fun ShortsContent(
    viewModel: YouTubeShortsViewModel,
    actions: YouTubeActions,
) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            viewModel.shorts.isNotEmpty() -> {
                key(viewModel.generation) { ShortsFeed(viewModel, actions) }
            }

            viewModel.failed -> {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Не удалось загрузить Shorts. Проверьте интернет.", color = Color.White, textAlign = TextAlign.Center)
                    TextButton(onClick = viewModel::loadMore) { Text("Повторить") }
                }
            }

            else -> {
                LoadingIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ShortsFeed(
    viewModel: YouTubeShortsViewModel,
    actions: YouTubeActions,
) {
    val context = LocalContext.current
    val playback = remember { ShortsPlayback() }
    val player = remember { createShortsPlayer(context.applicationContext) }
    val shorts = viewModel.shorts
    val pager = rememberPagerState(initialPage = viewModel.page) { viewModel.shorts.size }
    val scope = rememberCoroutineScope()

    DisposableEffect(player) {
        val listener =
            ShortsListener(player, playback) {
                val from = pager.settledPage
                val canGoOn = from + 1 < pager.pageCount && !playback.sheetOpen && !pager.isScrollInProgress
                if (canGoOn) {
                    scope.launch {
                        // A finger may stop the page on its way and bring it back.
                        runCatching { pager.animateScrollToPage(from + 1) }
                        snapshotFlow { pager.isScrollInProgress }.first { !it }
                        if (pager.settledPage == from) player.playAgain()
                    }
                }
                canGoOn
            }
        player.addListener(listener)
        onDispose {
            // The pause reports what was watched before the player is gone.
            player.pause()
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(shorts) {
        YouTubeStreams.expectTall(shorts.map { it.id })
        val items = shorts.drop(player.mediaItemCount).map { it.toVideo().toMediaItem() }
        if (player.mediaItemCount == 0) {
            player.setMediaItems(items, pager.settledPage.coerceIn(items.indices), 0L)
            player.prepare()
        } else {
            player.addMediaItems(items)
        }
    }
    // Also when the next one arrives later than the page is settled, as after a tap on a single short.
    val next = shorts.getOrNull(pager.settledPage + 1)?.id
    LaunchedEffect(pager.settledPage, next) {
        viewModel.shown(pager.settledPage)
        if (next != null) YouTubeStreams.prefetch(context, next)
    }
    // Without a next page there is nothing to swipe to, so nothing else would try again.
    LaunchedEffect(pager.settledPage, viewModel.failed) {
        if (!viewModel.failed) return@LaunchedEffect
        delay(5_000)
        viewModel.shown(pager.settledPage)
    }
    LaunchedEffect(pager.settledPage) {
        val page = pager.settledPage
        if (page != player.currentMediaItemIndex && page < player.mediaItemCount) {
            player.seekTo(page, 0L)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            playback.pausedByUser = false
            player.play()
        }
    }
    // Also stops the sound under a page opened from here.
    val leaving = LocalSectionLeaving.current
    LifecycleResumeEffect(player, leaving) {
        if (!playback.pausedByUser && !leaving) player.play()
        onPauseOrDispose { player.pause() }
    }
    LaunchedEffect(playback.playing) {
        while (playback.playing) {
            playback.seek.position = player.currentPosition
            playback.seek.duration = player.duration.coerceAtLeast(0L)
            delay(100)
        }
    }
    if (!leaving) HideHeaderWhileWatching(pager, playback)
    val view = LocalView.current
    DisposableEffect(view, playback.playing) {
        view.keepScreenOn = playback.playing
        onDispose { view.keepScreenOn = false }
    }

    VerticalPager(state = pager, key = { shorts.getOrNull(it)?.id ?: it }, modifier = Modifier.fillMaxSize()) { page ->
        val short = shorts.getOrNull(page) ?: return@VerticalPager
        ShortPage(short, page, pager, player, playback, viewModel.details[short.id], actions)
    }
}

private const val HEADER_SHOWN_MS = 2_500L

/** The header leaves the picture shortly after a video starts. A pause or a swipe back brings it back. */
@Composable
private fun HideHeaderWhileWatching(
    pager: PagerState,
    playback: ShortsPlayback,
) {
    val header = LocalAppHeaderState.current ?: return
    val context = LocalContext.current
    // A screen reader needs the switch between the sections to stay where it is.
    val spoken = remember(context) { context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true }
    val watching = Settings.shared.shortsHideHeader && !spoken && !playback.pausedByUser && !playback.failed
    val page = pager.settledPage
    val lastPage = remember { intArrayOf(page) }
    val calls = playback.headerCalls
    val lastCalls = remember { intArrayOf(calls) }
    LaunchedEffect(header, watching, page, calls) {
        val step = page - lastPage[0]
        val called = calls != lastCalls[0]
        lastPage[0] = page
        lastCalls[0] = calls
        if (!watching || step < 0 || called) header.awayFromVideo = false
        if (!watching) return@LaunchedEffect
        if (step <= 0) delay(HEADER_SHOWN_MS)
        header.awayFromVideo = true
    }
    DisposableEffect(header) { onDispose { header.awayFromVideo = false } }
}

@Composable
private fun ShortPage(
    short: YouTubeShort,
    page: Int,
    pager: PagerState,
    player: ExoPlayer,
    playback: ShortsPlayback,
    details: YouTubeShortDetails?,
    actions: YouTubeActions,
) {
    val active = pager.settledPage == page
    val bottom = LocalMiniPlayerBottomInset.current
    val context = LocalContext.current
    val settings = Settings.shared
    val heart = remember { LikeHeart() }
    val seekFlash = remember { ShortsSeekFlash() }
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .shortGestures(
                label = if (settings.shortsTapPause) "Пауза или продолжить" else "Показать шапку",
                onTap = {
                    // A pause from elsewhere still has to end with a tap.
                    if (settings.shortsTapPause || !player.playWhenReady) {
                        // Also while it loads, when it does not play yet but is about to.
                        val going = player.isGoing && player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
                        playback.pausedByUser = going
                        if (going) player.pause() else player.play()
                    } else {
                        playback.headerCalls++
                    }
                },
                onDoubleTap = { at ->
                    if (YouTubeAccount.requireLogin(context)) {
                        heart.show(at)
                        val before = YouTubeAccount.rating(short.id, details?.rating)
                        if (before != YouTubeRating.Like) YouTubeAccount.rate(context, short.id, YouTubeRating.Like, before)
                    }
                },
                onSeek = { direction ->
                    if (active) {
                        player.seekBy(direction * SHORTS_SEEK_SECONDS * 1000L)
                        seekFlash.next(direction)
                    }
                },
                onHold = {
                    val wanted = active && player.isPlaying
                    if (wanted) {
                        playback.boosted = true
                        player.setPlaybackSpeed(settings.videoLongPressSpeed)
                    }
                    wanted
                },
                onHoldEnd = {
                    playback.boosted = false
                    player.setPlaybackSpeed(playback.speed)
                },
            ),
    ) {
        if (active) ShortPicture(player, playback)
        if (!active || playback.shownId != short.id) {
            AsyncImage(short.thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(260.dp + bottom)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)))),
        )
        // Keeps the clock readable over a bright video.
        Box(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)))
                .statusBarsPadding()
                .height(16.dp),
        )
        if (active) {
            when {
                playback.failed -> {
                    val sponsorsOnly = rememberSponsorsOnly(short.id, failed = true)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 72.dp),
                    ) {
                        Text(
                            if (sponsorsOnly) SPONSORS_ONLY_MESSAGE else "Видео не открылось",
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        TextButton(onClick = {
                            playback.failed = false
                            player.prepare()
                            player.play()
                        }) { Text("Повторить") }
                    }
                }

                playback.pausedByUser -> {
                    Icon(
                        MegaPlayerIcons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                .padding(14.dp)
                                .size(44.dp),
                    )
                }

                playback.buffering -> {
                    ShortLoading(Modifier.align(Alignment.Center))
                }
            }
        }
        if (active) {
            ShortCaptions(short.id, player, bottom)
        }
        ShortButtons(
            short,
            details,
            actions,
            player,
            playback,
            Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = bottom + 28.dp),
        )
        ShortInfo(
            short,
            details,
            actions,
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 14.dp, end = 76.dp, bottom = bottom + 28.dp),
        )
        ShortsSeekFlashOverlay(seekFlash)
        LikeHeartOverlay(heart)
        if (active && playback.boosted) {
            Text(
                "${speedLabel(settings.videoLongPressSpeed)} ▶▶",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 24.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
        if (active) {
            playback.seek.scrub?.let {
                Text(
                    "${formatDuration(it)} / ${formatDuration(playback.seek.duration)}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = bottom + 44.dp)
                            .background(Color.Black.copy(alpha = 0.7f), CircleShape)
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                )
            }
            ShortSeekBar(
                playback.seek,
                onSeek = {
                    player.seekTo(it)
                    playback.seek.position = it
                },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottom),
            )
        }
    }
}

private const val LOADING_SHOWN_AFTER_MS = 500L

/** Shown by itself when the video stops to load; a moment of it is not worth a sign. */
@Composable
private fun ShortLoading(modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(LOADING_SHOWN_AFTER_MS)
        shown = true
    }
    if (!shown) return
    // The dark circle keeps it visible over a bright picture.
    Box(
        modifier
            .size(72.dp)
            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            .semantics { contentDescription = "Видео загружается" },
        contentAlignment = Alignment.Center,
    ) {
        LoadingIndicator(color = Color.White, modifier = Modifier.size(48.dp))
    }
}

/** A thin line that grows under a finger. A swipe up or down that starts on it still turns the page. */
@Composable
internal fun ShortSeekBar(
    seek: VideoSeekState,
    onSeek: (positionMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val seekTo by rememberUpdatedState(onSeek)

    fun positionAt(
        x: Float,
        width: Int,
    ) = (seek.duration * (x / width.coerceAtLeast(1)).coerceIn(0f, 1f).toDouble()).toLong()
    Canvas(
        modifier
            .fillMaxWidth()
            .height(24.dp)
            .semantics {
                contentDescription = "Перемотка"
                progressBarRangeInfo = ProgressBarRangeInfo(seek.fraction, 0f..1f)
                setProgress { part ->
                    seekTo((seek.duration * part.coerceIn(0f, 1f).toDouble()).toLong())
                    true
                }
            }.pointerInput(seek) {
                detectTapGestures { if (seek.duration > 0) seekTo(positionAt(it.x, size.width)) }
            }.pointerInput(seek) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        seek.scrub?.let { seekTo(it) }
                        seek.scrub = null
                    },
                    onDragCancel = { seek.scrub = null },
                ) { change, _ ->
                    change.consume()
                    if (seek.duration > 0) seek.scrub = positionAt(change.position.x, size.width)
                }
            },
    ) {
        val held = seek.scrub != null
        val line = (if (held) 5.dp else 2.dp).toPx()
        val top = size.height - line - if (held) 4.dp.toPx() else 0f
        drawRect(Color.White.copy(alpha = 0.3f), Offset(0f, top), Size(size.width, line))
        drawRect(YouTubeRed, Offset(0f, top), Size(size.width * seek.fraction, line))
        if (held) drawCircle(YouTubeRed, 7.dp.toPx(), Offset(size.width * seek.fraction, top + line / 2))
    }
}

/** A vertical video fills the page with its edges cut; a wide one is shown whole. */
@Composable
private fun ShortPicture(
    player: ExoPlayer,
    playback: ShortsPlayback,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val size = playback.size
        val ratio =
            if (size.width > 0 && size.height > 0) size.width * size.pixelWidthHeightRatio / size.height else 9f / 16f
        val fillWidth = (maxWidth / maxHeight > ratio) == (ratio < 1f)
        AndroidView(
            factory = { TextureView(it).also(player::setVideoTextureView) },
            onRelease = player::clearVideoTextureView,
            modifier =
                if (fillWidth) {
                    Modifier.requiredSize(maxWidth, maxWidth / ratio)
                } else {
                    Modifier.requiredSize(maxHeight * ratio, maxHeight)
                },
        )
    }
}

@Composable
private fun ShortButtons(
    short: YouTubeShort,
    details: YouTubeShortDetails?,
    actions: YouTubeActions,
    player: ExoPlayer,
    playback: ShortsPlayback,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var commentsOpen by remember(short.id) { mutableStateOf(false) }
    var settingsOpen by remember(short.id) { mutableStateOf(false) }
    val rating = YouTubeAccount.rating(short.id, details?.rating)

    fun rate(chosen: YouTubeRating) =
        YouTubeAccount.rate(context, short.id, if (rating == chosen) YouTubeRating.None else chosen, before = rating)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundButton(
            if (rating == YouTubeRating.Like) YouTubeIcons.ThumbUp else YouTubeIcons.ThumbUpOutlined,
            "Нравится",
            details?.likes.orEmpty(),
        ) { rate(YouTubeRating.Like) }
        RoundButton(
            if (rating == YouTubeRating.Dislike) MegaPlayerIcons.Filled.ThumbDown else MegaPlayerIcons.Outlined.ThumbDown,
            "Не нравится",
        ) { rate(YouTubeRating.Dislike) }
        if (details?.commentsToken != null && Settings.shared.youtubeShowComments) {
            RoundButton(YouTubeIcons.Comment, "Комментарии", details.comments) { commentsOpen = true }
        }
        RoundButton(MegaPlayerIcons.Outlined.Share, "Поделиться") { context.shareText(shareUrl(short.id)) }
        RoundButton(MegaPlayerIcons.Outlined.Tune, "Качество, скорость и субтитры") { settingsOpen = true }
    }
    if (commentsOpen || settingsOpen) {
        DisposableEffect(playback) {
            playback.sheetOpen = true
            onDispose { playback.sheetOpen = false }
        }
    }
    if (settingsOpen) ShortSettings(short.id, player, playback) { settingsOpen = false }
    val token = details?.commentsToken
    if (commentsOpen && token != null) {
        CommentsSheet(
            videoId = short.id,
            token = token,
            count = details.comments,
            onChannel = { id, name ->
                commentsOpen = false
                actions.onChannel(id, name)
            },
            onDismiss = { commentsOpen = false },
            shorts = true,
        )
    }
}

private enum class ShortSetting { Quality, Speed, Captions, Voice, End }

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
private fun ShortSettings(
    videoId: String,
    player: ExoPlayer,
    playback: ShortsPlayback,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var opened by remember { mutableStateOf<ShortSetting?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberWholeSheetState()) {
        val back = { opened = null }
        SheetPages(opened, isFirst = { it == null }) { page ->
            when (page) {
                null -> {
                    GroupSheetContent(
                        "Настройки Shorts",
                        icon = MegaPlayerIcons.Outlined.Tune,
                        supportingText = "${qualityTitle()} · ${speedText(playback.speed)}",
                    ) {
                        PlayerMenuPrimaryActions(
                            listOf(
                                PlayerMenuAction(MegaPlayerIcons.Outlined.HighQuality, "Качество") { opened = ShortSetting.Quality },
                                PlayerMenuAction(MegaPlayerIcons.Outlined.Speed, "Скорость", selected = playback.speed != 1f) {
                                    opened = ShortSetting.Speed
                                },
                                PlayerMenuAction(
                                    MegaPlayerIcons.Outlined.ClosedCaption,
                                    "Субтитры",
                                    selected = YouTubeCaptions.choice(context, videoId) != null,
                                ) { opened = ShortSetting.Captions },
                            ),
                        )
                        PlayerMenuActionGroup(
                            listOfNotNull(
                                audioTrackAction(videoId) { opened = ShortSetting.Voice },
                                PlayerMenuAction(
                                    MegaPlayerIcons.Outlined.Repeat,
                                    "Когда ролик кончился",
                                    value = endName(Settings.shared.shortsEndAction),
                                    opensMenu = true,
                                ) { opened = ShortSetting.End },
                            ),
                        )
                    }
                }

                ShortSetting.End -> {
                    OptionPage(
                        title = "Когда ролик кончился",
                        icon = MegaPlayerIcons.Outlined.Repeat,
                        options = ShortsEndAction.entries.map { SheetChoice(it, endName(it)) },
                        selected = Settings.shared.shortsEndAction,
                        onBack = back,
                    ) {
                        Settings.shared.shortsEndAction = it
                        opened = null
                    }
                }

                ShortSetting.Quality -> {
                    QualityOptions(videoId, back) {
                        VideoPlayback.reloadStreams(player)
                        // The next video may be open already, with the old quality.
                        val next = player.currentMediaItemIndex + 1
                        if (next < player.mediaItemCount) player.replaceMediaItem(next, player.getMediaItemAt(next))
                        onDismiss()
                    }
                }

                ShortSetting.Speed -> {
                    SpeedOptions(playback.speed, back) {
                        player.setPlaybackSpeed(it)
                        playback.speed = it
                    }
                }

                ShortSetting.Voice -> {
                    AudioTrackOptions(videoId, back) {
                        VideoPlayback.reloadStreams(player)
                        onDismiss()
                    }
                }

                ShortSetting.Captions -> {
                    CaptionOptions(videoId, back, onDismiss)
                }
            }
        }
    }
}

private fun endName(action: ShortsEndAction): String =
    when (action) {
        ShortsEndAction.LOOP -> "Повторить"
        ShortsEndAction.NEXT -> "Следующий"
        ShortsEndAction.STOP -> "Остановить"
    }

@Composable
private fun RoundButton(
    icon: ImageVector,
    description: String,
    label: String = "",
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(onClick = onClick),
        ) { Icon(icon, description, tint = Color.White, modifier = Modifier.size(24.dp)) }
        if (label.isNotBlank()) {
            Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun ShortInfo(
    short: YouTubeShort,
    details: YouTubeShortDetails?,
    actions: YouTubeActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        details?.channel?.let { channel ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false).clickable { actions.onChannel(channel.id, channel.name) },
                ) {
                    Avatar(channel.name, channel.avatar, Modifier.size(36.dp))
                    Text(
                        channel.name,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }
                SubscribeButton(channel)
            }
        }
        val title = details?.title.orEmpty().ifBlank { short.title }
        if (title.isNotBlank()) {
            Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

private fun YouTubeShort.toVideo() = YouTubeVideo(id = id, title = title, thumbnail = thumbnail, sponsorsOnly = sponsorsOnly)

@OptIn(UnstableApi::class)
private fun createShortsPlayer(context: Context): ExoPlayer =
    ExoPlayer
        .Builder(context)
        .setMediaSourceFactory(YouTubeMediaSourceFactory(context))
        .setLoadControl(quickStartLoadControl())
        .setAudioAttributes(
            AudioAttributes
                .Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true,
        ).setHandleAudioBecomingNoisy(true)
        .build()
        .also {
            // What follows the end of a video is chosen in the settings; the pages turn together with it.
            it.pauseAtEndOfMediaItems = true
            it.addListener(YouTubePlaybackListener(context, it, shorts = true))
        }

private fun Player.playAgain() {
    seekTo(currentMediaItemIndex, 0L)
    play()
}

private class ShortsListener(
    private val player: ExoPlayer,
    private val playback: ShortsPlayback,
    /** Turns to the next video; false if that is not possible now. */
    private val showNext: () -> Boolean,
) : Player.Listener {
    private fun ended() {
        when (Settings.shared.shortsEndAction) {
            ShortsEndAction.LOOP -> {
                player.playAgain()
            }

            ShortsEndAction.NEXT -> {
                if (!showNext()) player.playAgain()
            }

            ShortsEndAction.STOP -> {
                player.pause()
                player.seekTo(player.currentMediaItemIndex, 0L)
                playback.pausedByUser = true
            }
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        playback.playing = isPlaying
        if (isPlaying) {
            playback.failed = false
            playback.pausedByUser = false
        }
    }

    override fun onPlayWhenReadyChanged(
        playWhenReady: Boolean,
        reason: Int,
    ) {
        if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) ended()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        playback.buffering = playbackState == Player.STATE_BUFFERING
        if (playbackState != Player.STATE_IDLE) playback.failed = false
        if (playbackState == Player.STATE_ENDED && player.playWhenReady) ended()
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        playback.shownId = null
        playback.seek.position = 0L
        playback.seek.duration = 0L
        playback.seek.scrub = null
        playback.failed = false
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        if (videoSize.width > 0) playback.size = videoSize
    }

    override fun onRenderedFirstFrame() {
        playback.shownId = player.currentMediaItem?.youTubeVideo?.id
    }

    override fun onPlayerError(error: PlaybackException) {
        playback.failed = true
    }
}
