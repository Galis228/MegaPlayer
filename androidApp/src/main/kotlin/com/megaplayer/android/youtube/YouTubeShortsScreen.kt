package com.megaplayer.android.youtube

import android.content.Context
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.video.VideoMiniPlayer
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    var progress by mutableFloatStateOf(0f)

    /** Paused with a tap, so it does not go on by itself after another page. */
    var pausedByUser by mutableStateOf(false)
}

@OptIn(UnstableApi::class)
@Composable
fun YouTubeShortsScreen(actions: YouTubeActions) {
    val viewModel = viewModel { YouTubeShortsViewModel() }
    val context = LocalContext.current
    val music = LocalPlayerConnection.current
    LaunchedEffect(Unit) {
        music?.pausePlayback()
        VideoMiniPlayer.close(context)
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
    BackHandler { actions.onSection(AppSection.YouTube) }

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
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
        YouTubeTopBar(
            AppSection.Shorts,
            actions,
            Modifier.background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))),
        )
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

    DisposableEffect(player) {
        val listener = ShortsListener(player, playback)
        player.addListener(listener)
        onDispose {
            // The pause reports what was watched before the player is gone.
            player.pause()
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(shorts) {
        val items = shorts.drop(player.mediaItemCount).map { it.toVideo().toMediaItem() }
        if (player.mediaItemCount == 0) {
            player.setMediaItems(items, pager.settledPage.coerceIn(items.indices), 0L)
            player.prepare()
        } else {
            player.addMediaItems(items)
        }
    }
    LaunchedEffect(pager.settledPage) {
        val page = pager.settledPage
        viewModel.shown(page)
        if (page != player.currentMediaItemIndex && page < player.mediaItemCount) {
            player.seekTo(page, 0L)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            playback.pausedByUser = false
            player.play()
        }
    }
    // Also stops the sound under a page opened from here.
    LifecycleResumeEffect(player) {
        if (!playback.pausedByUser) player.play()
        onPauseOrDispose { player.pause() }
    }
    LaunchedEffect(playback.playing) {
        while (playback.playing) {
            val duration = player.duration
            playback.progress = if (duration > 0) (player.currentPosition.toFloat() / duration).coerceIn(0f, 1f) else 0f
            delay(100)
        }
    }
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
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .clickable(interactionSource = null, indication = null, onClickLabel = "Пауза или продолжить") {
                playback.pausedByUser = player.isPlaying
                if (player.isPlaying) player.pause() else player.play()
            },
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
        if (active) {
            when {
                playback.failed -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 72.dp),
                    ) {
                        Text("Видео не открылось", color = Color.White, textAlign = TextAlign.Center)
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
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
                }
            }
        }
        ShortButtons(short, details, actions, Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = bottom + 20.dp))
        ShortInfo(
            short,
            details,
            actions,
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 14.dp, end = 76.dp, bottom = bottom + 20.dp),
        )
        if (active) {
            LinearProgressIndicator(
                progress = { playback.progress },
                color = YouTubeRed,
                trackColor = Color.White.copy(alpha = 0.3f),
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bottom)
                        .fillMaxWidth()
                        .height(2.dp),
            )
        }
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
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var commentsOpen by remember(short.id) { mutableStateOf(false) }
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
        if (details?.commentsToken != null) {
            RoundButton(YouTubeIcons.Comment, "Комментарии", details.comments) { commentsOpen = true }
        }
        RoundButton(MegaPlayerIcons.Outlined.Share, "Поделиться") { context.shareText(shareUrl(short.id)) }
    }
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

private fun YouTubeShort.toVideo() = YouTubeVideo(id = id, title = title, thumbnail = thumbnail)

@OptIn(UnstableApi::class)
private fun createShortsPlayer(context: Context): ExoPlayer =
    ExoPlayer
        .Builder(context)
        .setMediaSourceFactory(YouTubeMediaSourceFactory(context))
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
            // The end of a video starts it again instead of going on to the next one.
            it.pauseAtEndOfMediaItems = true
            it.addListener(YouTubePlaybackListener(context, it, shorts = true))
        }

private class ShortsListener(
    private val player: ExoPlayer,
    private val playback: ShortsPlayback,
) : Player.Listener {
    private fun again() {
        player.seekTo(player.currentMediaItemIndex, 0L)
        player.play()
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
        if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) again()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        playback.buffering = playbackState == Player.STATE_BUFFERING
        if (playbackState != Player.STATE_IDLE) playback.failed = false
        if (playbackState == Player.STATE_ENDED && player.playWhenReady) again()
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        playback.shownId = null
        playback.progress = 0f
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
