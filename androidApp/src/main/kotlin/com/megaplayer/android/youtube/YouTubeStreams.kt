package com.megaplayer.android.youtube

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.megaplayer.android.playback.androidVideoMaxHeight
import com.megaplayer.android.playback.buildMediaSource
import com.megaplayer.android.playback.closePlaybackSource
import com.megaplayer.android.video.ResumeStore
import com.megaplayer.android.video.isGoing
import com.megaplayer.android.youtube.download.YouTubeDownloads
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.playback.PlaybackFailureClassifier
import com.megaplayer.shared.playback.SeekableMediaSource
import com.megaplayer.shared.settings.MusicVideoQuality
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.utils.Logger
import com.megaplayer.shared.youtube.extraction.models.automaticVideoMaxHeight
import com.megaplayer.shared.youtube.extraction.models.toContentHints
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import com.megaplayer.shared.youtube.playback.PlaybackResource
import com.megaplayer.shared.youtube.playback.StreamResolver
import com.metrolist.innertubex.extraction.ContentHints
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Heights the current video is available in and the one being played. */
data class YouTubeQuality(
    val available: List<Int>,
    val current: Int?,
)

/** Finds and opens the streams of ordinary YouTube videos for the video player. */
@UnstableApi
object YouTubeStreams {
    private class Playing(
        val resource: PlaybackResource,
        val hints: ContentHints,
        val sources: List<SeekableMediaSource>,
    ) {
        @Volatile var status: Int? = null
    }

    private val playing = ConcurrentHashMap<String, Playing>()
    private val needsFreshAddress: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val quality = mutableStateMapOf<String, YouTubeQuality>()

    private val sectionOpen = MutableStateFlow(false)
    private val going = MutableStateFlow<Set<Any>>(emptySet())

    /** While this holds, what YouTube wants for a video is kept ready; making it anew takes seconds. */
    val inUse: Flow<Boolean> = combine(sectionOpen, going) { section, players -> section || players.isNotEmpty() }

    /** The YouTube part of the app is on the screen, so the next tap probably opens a video. */
    fun onSectionShown(shown: Boolean) {
        sectionOpen.value = shown
        if (!shown) return
        scope.launch {
            PlaybackNetworkStateStore.state.first { it.connected }
            KoinPlatform.getKoin().get<StreamResolver>().prewarm()
        }
    }

    /** A paused video needs nothing kept ready. */
    internal fun onPlayerGoing(
        player: Any,
        isGoing: Boolean,
    ) = going.update { if (isGoing) it + player else it - player }

    /** What a video was looked up with ahead, and the choices of the user that led to it. */
    private class Ahead(
        val chosenHeight: Int?,
        val audioOnly: Boolean,
        val hints: ContentHints,
    )

    private val ahead = ConcurrentHashMap<String, Ahead>()

    /** Looks up the video that probably comes next, so that opening it only has to load it. */
    fun prefetch(
        context: Context,
        videoId: String,
    ) {
        val app = context.applicationContext
        val hints = hints(app, videoId, isLive = false)
        if (ahead.size > 20) ahead.clear()
        ahead[videoId] = Ahead(maxHeight(app), audioOnly, hints)
        scope.launch {
            try {
                KoinPlatform.getKoin().get<StreamResolver>().resolve(videoId, hints)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Opening it tries again and tells the user.
                Logger.d("YouTubeStreams", "Not looked up ahead: ${error::class.simpleName}")
            }
        }
    }

    /** Plays without the picture and without downloading it. */
    var audioOnly by mutableStateOf(false)

    /** The quality chosen for the present network; null picks one by the connection speed. */
    fun maxHeight(context: Context): Int? = YouTubeQualityChoice.maxHeight(YouTubeQualityChoice.onMobile(context))

    fun setMaxHeight(
        context: Context,
        height: Int?,
    ) = YouTubeQualityChoice.choose(YouTubeQualityChoice.onMobile(context), height)

    private fun hints(
        context: Context,
        videoId: String,
        isLive: Boolean,
    ): ContentHints {
        val mobile = YouTubeQualityChoice.onMobile(context)
        val chosen = YouTubeQualityChoice.maxHeight(mobile)
        val height =
            if (chosen == null) {
                val limit = if (mobile) YouTubeQualityChoice.AUTO_MOBILE_MAX_HEIGHT else Int.MAX_VALUE
                androidVideoMaxHeight(MusicVideoQuality.AUTO, automaticVideoMaxHeight().coerceAtMost(limit))
            } else {
                androidVideoMaxHeight(MusicVideoQuality.P1080, chosen)
            }
        return SongItem(id = videoId, title = "", thumbnail = null, artists = emptyList(), album = null)
            .toContentHints(wantVideo = !audioOnly)
            .copy(maxVideoHeight = height, isLive = true.takeIf { isLive })
    }

    internal suspend fun open(
        context: Context,
        videoId: String,
        isLive: Boolean,
    ): OpenedYouTubeVideo {
        YouTubeDownloads.open(context, videoId, audioOnly)?.let { (saved, height) ->
            scope.launch(Dispatchers.Main) { quality[videoId] = YouTubeQuality(listOfNotNull(height), height) }
            return saved
        }
        val resolver = KoinPlatform.getKoin().get<StreamResolver>()
        // The measured speed changes all the time, and a lookup for another height would start from the beginning.
        val hints =
            ahead
                .remove(videoId)
                ?.takeIf { !isLive && it.chosenHeight == maxHeight(context) && it.audioOnly == audioOnly }
                ?.hints ?: hints(context, videoId, isLive)
        val resource =
            if (needsFreshAddress.remove(videoId)) resolver.refresh(videoId, hints) else resolver.resolve(videoId, hints)
        val sources = CopyOnWriteArrayList<SeekableMediaSource>()
        lateinit var entry: Playing
        entry = Playing(resource, hints, sources)
        val source =
            buildMediaSource(
                context = context,
                resource = resource,
                httpClient = GlobalYouTube.client,
                onResponseStatus = { entry.status = it },
                onAudioSourceOpened = sources::add,
                onVideoSourceOpened = sources::add,
                initialPositionMs = if (isLive) 0L else openingPosition(context, videoId),
                // Long videos would push the songs out of the music cache.
                useSongCache = false,
            )
        playing[videoId] = entry
        scope.launch(Dispatchers.Main) {
            quality[videoId] = YouTubeQuality(resource.availableVideoHeights.distinct().sortedDescending(), resource.videoHeight)
        }
        return OpenedYouTubeVideo(source) {
            playing.remove(videoId, entry)
            sources.forEach { it.closePlaybackSource() }
        }
    }

    /** Where the last video is, for opening it again when the saved places are not to be used. */
    @Volatile private var lastPosition: Pair<String, Long>? = null

    /** A video opened by the user starts anew instead of where it was last. */
    internal fun forgetPosition() {
        lastPosition = null
    }

    private fun openingPosition(
        context: Context,
        videoId: String,
    ): Long =
        if (Settings.shared.videoResume) {
            ResumeStore.startPosition(context, youTubeVideoUri(videoId))
        } else {
            lastPosition?.takeIf { it.first == videoId }?.second ?: 0L
        }

    /** Streams are downloaded only a little ahead of the position, so they have to know it. */
    internal fun updatePosition(
        videoId: String,
        positionMs: Long,
    ) {
        lastPosition = videoId to positionMs
        playing[videoId]?.sources?.forEach { it.updatePlaybackPosition(positionMs) }
    }

    internal fun isOpen(videoId: String): Boolean = playing.containsKey(videoId)

    internal fun reportWorking(videoId: String) {
        val entry = playing[videoId] ?: return
        scope.launch { KoinPlatform.getKoin().get<StreamResolver>().reportPlaybackSuccess(entry.resource.profileId, entry.hints) }
    }

    /** The next opening looks the addresses up again instead of taking the rejected ones. */
    internal fun reject(
        videoId: String,
        error: PlaybackException,
    ) {
        if (YouTubeDownloads.reject(videoId)) return
        needsFreshAddress += videoId
        val entry = playing[videoId] ?: return
        scope.launch {
            KoinPlatform.getKoin().get<StreamResolver>().reportPlaybackFailure(
                videoId = videoId,
                clientName = entry.resource.clientName,
                responseCode = entry.status?.takeIf { it >= 400 },
                profileId = entry.resource.profileId,
                hints = entry.hints,
                category = PlaybackFailureClassifier.fromThrowable(error),
            )
        }
    }
}

internal fun YouTubeVideo.toMediaItem(): MediaItem =
    MediaItem
        .Builder()
        .setUri(youTubeVideoUri(id))
        .setMediaId(youTubeVideoUri(id).toString())
        .setTag(this)
        .setMediaMetadata(
            MediaMetadata
                .Builder()
                .setTitle(title)
                .setDisplayTitle(title)
                .setArtist(channel)
                .setArtworkUri((YouTubeDownloads.cover(id) ?: thumbnail)?.let(Uri::parse))
                .build(),
        ).build()

internal val MediaItem.youTubeVideo: YouTubeVideo? get() = localConfiguration?.tag as? YouTubeVideo

/** Opens YouTube videos by their id and leaves files on the phone to the usual factory. */
@UnstableApi
internal class YouTubeMediaSourceFactory(
    private val context: Context,
) : MediaSource.Factory {
    private val files = DefaultMediaSourceFactory(context)

    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider): MediaSource.Factory =
        apply { files.setDrmSessionManagerProvider(provider) }

    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy): MediaSource.Factory =
        apply { files.setLoadErrorHandlingPolicy(policy) }

    override fun getSupportedTypes(): IntArray = files.supportedTypes

    override fun createMediaSource(item: MediaItem): MediaSource {
        val videoId = item.localConfiguration?.uri?.youTubeVideoId ?: return files.createMediaSource(item)
        return YouTubeVideoSource(item) { YouTubeStreams.open(context, videoId, item.youTubeVideo?.isLive == true) }
    }
}

/** Keeps YouTube videos going: feeds them the position, replaces expired addresses and writes the history. */
@UnstableApi
internal class YouTubePlaybackListener(
    private val context: Context,
    private val player: ExoPlayer,
    /** Short videos stay out of the history on the phone and have no marked parts. */
    private val shorts: Boolean = false,
) : Player.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val reporter = YouTubeWatchReporter(scope)
    private var ticker: Job? = null
    private var retries = emptyList<Long>()

    private val videoId get() =
        player.currentMediaItem
            ?.localConfiguration
            ?.uri
            ?.youTubeVideoId

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        ticker?.cancel()
        if (!isPlaying) {
            reporter.flush()
            return
        }
        ticker =
            scope.launch {
                while (isActive && player.isPlaying) {
                    val id = videoId ?: break
                    YouTubeStreams.updatePosition(id, player.currentPosition)
                    reporter.playing(id, player.currentPosition)
                    if (!shorts) YouTubeSponsorBlock.skip(player, id)
                    delay(500)
                }
            }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        videoId?.let { YouTubeStreams.updatePosition(it, newPosition.positionMs) }
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        if (!shorts) {
            mediaItem?.youTubeVideo?.let {
                YouTubeHistory.add(context, it)
                YouTubeSponsorBlock.load(it.id, scope)
            }
        }
        if (videoId != null && player.isPlaying) onIsPlayingChanged(true)
        closeOtherStreams()
    }

    /** The player keeps the streams of watched queue entries open; a fresh entry in the same place has none. */
    private fun closeOtherStreams() {
        scope.launch {
            repeat(player.mediaItemCount) { index ->
                val item = player.getMediaItemAt(index)
                val id = item.localConfiguration?.uri?.youTubeVideoId
                if (index != player.currentMediaItemIndex && id != null && YouTubeStreams.isOpen(id)) player.replaceMediaItem(index, item)
            }
        }
    }

    override fun onEvents(
        player: Player,
        events: Player.Events,
    ) {
        if (events.containsAny(Player.EVENT_PLAYBACK_STATE_CHANGED, Player.EVENT_PLAY_WHEN_READY_CHANGED)) {
            YouTubeStreams.onPlayerGoing(this, videoId != null && player.isGoing)
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_READY) videoId?.let(YouTubeStreams::reportWorking)
    }

    override fun onPlayerError(error: PlaybackException) {
        val id = videoId ?: return
        YouTubeStreams.reject(id, error)
        // Without any streams a second look right away ends the same; the screen offers to try again.
        if (generateSequence<Throwable>(error) { it.cause }.any { it is YouTubeOpenException }) return
        val now = System.currentTimeMillis()
        retries = retries.filter { now - it < 60_000 }
        if (retries.size >= 2) return
        retries = retries + now
        player.prepare()
    }
}
