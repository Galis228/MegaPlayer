package com.megaplayer.android.youtube

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.FilteringMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.megaplayer.android.playback.androidVideoMaxHeight
import com.megaplayer.android.playback.buildMediaSource
import com.megaplayer.android.playback.buildStreamingMediaSource
import com.megaplayer.android.playback.closePlaybackSource
import com.megaplayer.android.playback.withSabrVideoVariant
import com.megaplayer.android.video.ResumeStore
import com.megaplayer.android.video.VideoPlayback
import com.megaplayer.android.video.isGoing
import com.megaplayer.android.youtube.download.YouTubeDownloads
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.playback.PlaybackFailureCategory
import com.megaplayer.shared.playback.PlaybackFailureClassifier
import com.megaplayer.shared.playback.SeekableMediaSource
import com.megaplayer.shared.settings.MusicVideoQuality
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.utils.Logger
import com.megaplayer.shared.youtube.extraction.models.automaticVideoMaxHeight
import com.megaplayer.shared.youtube.extraction.models.toContentHints
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import com.megaplayer.shared.youtube.playback.PlaybackResource
import com.megaplayer.shared.youtube.playback.StreamResolver
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.StreamResolveException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform
import java.net.SocketTimeoutException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Qualities the current video is available in and the one being played, as [qualityStep] names them. */
data class YouTubeQuality(
    val available: List<Int>,
    val current: Int?,
)

/** Finds and opens the streams of ordinary YouTube videos for the video player. */
@UnstableApi
object YouTubeStreams {
    private class Found(
        val resolver: StreamResolver,
        val resource: PlaybackResource,
        val hints: ContentHints,
        /** Plays instead of the sound in [resource]. */
        val voice: YouTubeVoicePlaylist? = null,
    )

    private class Playing(
        val resolver: StreamResolver,
        val resource: PlaybackResource,
        val hints: ContentHints,
        val sources: List<SeekableMediaSource>,
        val network: String,
        val voice: YouTubeVoicePlaylist?,
    ) {
        @Volatile var status: Int? = null
    }

    private val playing = ConcurrentHashMap<String, Playing>()
    private val needsFreshAddress: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())

    /** Given up on: the next opening ends with an error, which the screens show with a button to try again. */
    private val stuck: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())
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
        val limit: Int?,
        val hints: ContentHints,
    )

    /** What the pictures of videos opened before look like. */
    private val sizes = ConcurrentHashMap<String, PictureSizes>()

    /** Shorts, which are nearly always tall. */
    private val tall: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())

    internal fun expectTall(videoIds: List<String>) {
        if (tall.size > 500) tall.clear()
        tall += videoIds
    }

    private val ahead = ConcurrentHashMap<String, Ahead>()

    /** Looks up the video that probably comes next, so that opening it only has to load it. */
    fun prefetch(
        context: Context,
        videoId: String,
    ) {
        val app = context.applicationContext
        val limit = qualityLimit(app)
        val hints = hints(videoId, limit, isLive = false)
        if (ahead.size > 20) ahead.clear()
        ahead[videoId] = Ahead(maxHeight(app), audioOnly, limit, hints)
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

    /** The best quality to play now, as [qualityStep] names it. */
    private fun qualityLimit(context: Context): Int? {
        val mobile = YouTubeQualityChoice.onMobile(context)
        val chosen = YouTubeQualityChoice.maxHeight(mobile)
        if (chosen != null) return androidVideoMaxHeight(MusicVideoQuality.P1080, chosen)
        val limit = if (mobile) YouTubeQualityChoice.AUTO_MOBILE_MAX_HEIGHT else Int.MAX_VALUE
        return androidVideoMaxHeight(MusicVideoQuality.AUTO, automaticVideoMaxHeight().coerceAtMost(limit))
    }

    private fun hints(
        videoId: String,
        limit: Int?,
        isLive: Boolean,
    ): ContentHints {
        // The streams are picked by the height of the picture, which is the quality only for ordinary shapes.
        val height = limit?.let { sizes[videoId]?.heightWithin(it) ?: if (videoId in tall) tallHeight(it) else it }
        return SongItem(id = videoId, title = "", thumbnail = null, artists = emptyList(), album = null)
            .toContentHints(wantVideo = !audioOnly)
            .copy(maxVideoHeight = height, isLive = true.takeIf { isLive })
    }

    /** Looks the streams up with the chosen voice, or with the original one when YouTube does not give the chosen. */
    private suspend fun find(
        context: Context,
        videoId: String,
        hints: ContentHints,
        limit: Int?,
        isLive: Boolean,
    ): Found {
        val refresh = needsFreshAddress.remove(videoId)
        val track = YouTubeAudioTracks.chosenId(videoId).takeIf { !isLive }
        if (track != null && YouTubeAudioTracks.isSeparate(videoId, track)) {
            try {
                val dubbed = hints.withStreamCapabilities(allowHls = false, allowWebmVideo = hints.allowWebmVideo)
                return find(YouTubeAudioTracks.resolver(videoId, track), videoId, dubbed, limit, refresh)
            } catch (error: StreamResolveException) {
                if (error.reason == StreamResolveException.Reason.NETWORK) throw error
                Logger.w("YouTubeStreams", "The chosen sound track was not found: ${error.reason}")
            }
        }
        val resolver = KoinPlatform.getKoin().get<StreamResolver>()
        if (track == null) return find(resolver, videoId, hints, limit, refresh)
        return coroutineScope {
            val voice = async { YouTubeAudioTracks.playlist(videoId, track) }
            val found = find(resolver, videoId, hints, limit, refresh)
            val playlist = voice.await()
            if (playlist == null) YouTubeAudioTracks.giveUp(context, videoId, track)
            Found(found.resolver, found.resource, found.hints, playlist)
        }
    }

    private suspend fun find(
        resolver: StreamResolver,
        videoId: String,
        hints: ContentHints,
        limit: Int?,
        refresh: Boolean,
    ): Found {
        val found = if (refresh) resolver.refresh(videoId, hints) else resolver.resolve(videoId, hints)
        val (resource, used) = fitted(resolver, videoId, found, hints, limit)
        return Found(resolver, resource, used)
    }

    /** Takes the right picture when the shape of the video, unknown before, made the wrong one come. */
    private suspend fun fitted(
        resolver: StreamResolver,
        videoId: String,
        found: PlaybackResource,
        hints: ContentHints,
        limit: Int?,
    ): Pair<PlaybackResource, ContentHints> {
        val height = found.videoHeight ?: return found to hints
        val pictures = found.pictureSizes()
        if (sizes.size > 100) sizes.clear()
        sizes[videoId] = pictures
        val wanted = limit?.let(pictures::heightWithin)
        if (wanted == null || pictures.stepOf(wanted) == pictures.stepOf(height)) return found to hints
        val variant = found.sabrVideoBootstrap?.videoVariants?.firstOrNull { it.height == wanted }
        if (variant != null) return found.withSabrVideoVariant(variant) to hints
        if (hints.maxVideoHeight == wanted) return found to hints
        val exact = hints.copy(maxVideoHeight = wanted)
        return try {
            resolver.resolve(videoId, exact) to exact
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Logger.d("YouTubeStreams", "The other quality was not found: ${error::class.simpleName}")
            found to hints
        }
    }

    internal suspend fun open(
        context: Context,
        videoId: String,
        isLive: Boolean,
    ): OpenedYouTubeVideo {
        if (stuck.remove(videoId)) throw SocketTimeoutException("No data arrived")
        YouTubeDownloads.open(context, videoId, audioOnly)?.let { (saved, step) ->
            scope.launch(Dispatchers.Main) { quality[videoId] = YouTubeQuality(listOfNotNull(step), step) }
            return saved
        }
        // The measured speed changes all the time, and a lookup for another height would start from the beginning.
        val known =
            ahead.remove(videoId)?.takeIf { !isLive && it.chosenHeight == maxHeight(context) && it.audioOnly == audioOnly }
        val limit = if (known != null) known.limit else qualityLimit(context)
        val asked = known?.hints ?: hints(videoId, limit, isLive)
        val network = PlaybackNetworkStateStore.current.scope
        val found = find(context, videoId, asked, limit, isLive)
        val resource = found.resource
        val sources = CopyOnWriteArrayList<SeekableMediaSource>()
        lateinit var entry: Playing
        entry = Playing(found.resolver, resource, found.hints, sources, network, found.voice)
        val streams =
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
        val source = if (found.voice == null) streams else withVoice(streams, found.voice, hasPicture = resource.hasVideo)
        playing[videoId] = entry
        scope.launch(Dispatchers.Main) {
            val pictures = if (resource.videoHeight == null) sizes[videoId] ?: resource.pictureSizes() else resource.pictureSizes()
            quality[videoId] = YouTubeQuality(pictures.steps, pictures.current.takeIf { resource.videoHeight != null })
        }
        return OpenedYouTubeVideo(source) {
            playing.remove(videoId, entry)
            sources.forEach { it.closePlaybackSource() }
        }
    }

    /** The picture of [streams] with the sound of [voice]. */
    private fun withVoice(
        streams: MediaSource,
        voice: YouTubeVoicePlaylist,
        hasPicture: Boolean,
    ): MediaSource {
        val network = DefaultHttpDataSource.Factory().setUserAgent(voice.client.userAgent)
        val sound = buildStreamingMediaSource(network, voice.url, MimeTypes.APPLICATION_M3U8)
        if (!hasPicture) return sound
        return MergingMediaSource(true, true, FilteringMediaSource(streams, C.TRACK_TYPE_VIDEO), sound)
    }

    /** Where the video in the player is. The saved place may be some seconds off, and streams opened there never get to it. */
    @Volatile private var lastPosition: Pair<String, Long>? = null

    /** A video opened by the user starts anew instead of where it was last. */
    internal fun forgetPosition() {
        lastPosition = null
    }

    /** The place kept while a video is opened again, when the player itself is at its beginning for a moment. */
    @Volatile private var reopening: Pair<String, Long>? = null

    internal fun reopenAt(
        videoId: String?,
        positionMs: Long,
        reopen: () -> Unit,
    ) {
        reopening = videoId?.let { it to positionMs }
        try {
            reopen()
        } finally {
            reopening = null
        }
    }

    internal fun openingPosition(
        context: Context,
        videoId: String,
    ): Long =
        (reopening ?: lastPosition)?.takeIf { it.first == videoId }?.second
            // Loaded ahead, while another video plays.
            ?: ResumeStore.startPosition(context, youTubeVideoUri(videoId))

    /** Streams are downloaded only a little ahead of the position, so they have to know it. */
    internal fun updatePosition(
        videoId: String,
        positionMs: Long,
    ) {
        lastPosition = videoId to positionMs
        playing[videoId]?.sources?.forEach { it.updatePlaybackPosition(positionMs) }
    }

    internal fun isOpen(videoId: String): Boolean = playing.containsKey(videoId)

    /** How far each stream of the video has got, or null while they are still looked up. */
    internal fun arrived(videoId: String): List<Long>? = playing[videoId]?.sources?.map { it.bufferedBytePosition }

    /** Whether the video needs new addresses to go on after a pause of [pausedMs]. */
    internal fun isStale(
        videoId: String,
        pausedMs: Long,
    ): Boolean {
        val entry = playing[videoId] ?: return false
        if (entry.resource.isLive) return false
        val network = PlaybackNetworkStateStore.current
        return streamsAreStale(
            nowMs = System.currentTimeMillis(),
            expiresAtMs = entry.resource.expiresAt?.toEpochMilliseconds(),
            openedOn = entry.network,
            network = network.scope,
            connected = network.connected,
            pausedMs = pausedMs,
        )
    }

    /** The next opening looks the addresses up again. With [avoidSource] it also asks YouTube in another way. */
    internal fun refresh(
        videoId: String,
        avoidSource: Boolean = false,
    ) {
        needsFreshAddress += videoId
        if (avoidSource) playing[videoId]?.let { failed(videoId, it, PlaybackFailureCategory.TIMEOUT) }
    }

    internal fun giveUp(videoId: String) {
        stuck += videoId
    }

    internal fun forgetGivenUp(videoId: String) {
        stuck -= videoId
    }

    internal fun reportWorking(videoId: String) {
        val entry = playing[videoId] ?: return
        scope.launch { entry.resolver.reportPlaybackSuccess(entry.resource.profileId, entry.hints) }
    }

    /** The next opening looks the addresses up again instead of taking the rejected ones. */
    internal fun reject(
        videoId: String,
        error: PlaybackException,
    ) {
        if (YouTubeDownloads.reject(videoId)) return
        needsFreshAddress += videoId
        playing[videoId]?.let { failed(videoId, it, PlaybackFailureClassifier.fromThrowable(error)) }
    }

    /** Anything that breaks off with a voice from a playlist is most likely the fault of the playlist. */
    private fun failed(
        videoId: String,
        entry: Playing,
        category: PlaybackFailureCategory,
    ) {
        if (entry.voice != null && PlaybackNetworkStateStore.current.connected) {
            YouTubeAudioTracks.avoid(videoId, entry.voice)
        } else {
            reportFailure(videoId, entry, category)
        }
    }

    private fun reportFailure(
        videoId: String,
        entry: Playing,
        category: PlaybackFailureCategory,
    ) {
        scope.launch {
            entry.resolver.reportPlaybackFailure(
                videoId = videoId,
                clientName = entry.resource.clientName,
                responseCode = entry.status?.takeIf { it >= 400 },
                profileId = entry.resource.profileId,
                hints = entry.hints,
                category = category,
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
    private val stall = StallWatch()
    private var watching: Job? = null
    private var pausedAt: Long? = null

    /** The video the attempts of [stall] belong to. */
    private var watched: String? = null

    /** The video that is already in the history. */
    private var recorded: String? = null

    private val videoId get() =
        player.currentMediaItem
            ?.localConfiguration
            ?.uri
            ?.youTubeVideoId

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        ticker?.cancel()
        if (!isPlaying) {
            updatePosition()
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
                    delay(TICK_MS)
                    stall.played(TICK_MS)
                }
            }
    }

    private fun updatePosition() {
        videoId?.let { YouTubeStreams.updatePosition(it, player.currentPosition) }
    }

    /** Looks after a video that loads: with no data coming in it would otherwise load forever. */
    private fun watchLoading(loading: Boolean) {
        watching?.cancel()
        if (!loading) return
        stall.restart()
        watching =
            scope.launch {
                while (isActive && player.playbackState == Player.STATE_BUFFERING) {
                    // Streams that do not know the place never load it, and they are told of it only during playback.
                    updatePosition()
                    val id = videoId
                    // Nobody waits for a paused video that is out of sight.
                    if (id != null && (player.playWhenReady || (!shorts && VideoPlayback.onScreen))) checkLoading(id) else stall.restart()
                    delay(TICK_MS)
                }
            }
    }

    private fun checkLoading(id: String) {
        val arrived = YouTubeStreams.arrived(id)?.let { it + player.bufferedPosition }
        when (stall.check(SystemClock.elapsedRealtime(), arrived, PlaybackNetworkStateStore.current.connected)) {
            StallWatch.Step.WAIT -> {
                return
            }

            StallWatch.Step.REFRESH -> {
                Logger.w("YouTubeStreams", "No data arrives, asking for fresh addresses (${stall.refreshes})")
                YouTubeStreams.refresh(id, avoidSource = stall.refreshes > 1)
            }

            StallWatch.Step.GIVE_UP -> {
                Logger.w("YouTubeStreams", "No data arrives, giving up")
                YouTubeStreams.giveUp(id)
            }
        }
        VideoPlayback.reloadStreams(player)
    }

    override fun onPlayWhenReadyChanged(
        playWhenReady: Boolean,
        reason: Int,
    ) {
        if (!playWhenReady) {
            pausedAt = SystemClock.elapsedRealtime()
            return
        }
        val paused = pausedAt?.let { SystemClock.elapsedRealtime() - it } ?: 0L
        pausedAt = null
        val id = videoId ?: return
        val loaded = player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING
        if (loaded && YouTubeStreams.isStale(id, paused)) {
            YouTubeStreams.refresh(id)
            VideoPlayback.reloadStreams(player)
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        updatePosition()
        stall.restart()
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        val id = videoId
        if (id != watched) {
            stall.reset()
            id?.let(YouTubeStreams::forgetGivenUp)
        }
        watched = id
        recorded = null
        pausedAt = if (player.playWhenReady) null else SystemClock.elapsedRealtime()
        updatePosition()
        if (player.playbackState != Player.STATE_IDLE) record()
        if (videoId != null && player.isPlaying) onIsPlayingChanged(true)
        closeOtherStreams()
    }

    /** A video that only waits in the bar after a start of the app is not watched yet. */
    private fun record() {
        val video = player.currentMediaItem?.youTubeVideo ?: return
        if (shorts || recorded == video.id) return
        recorded = video.id
        YouTubeHistory.add(context, video)
        YouTubeSponsorBlock.load(video.id, scope)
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
        if (playbackState != Player.STATE_IDLE) record()
        watchLoading(playbackState == Player.STATE_BUFFERING)
        if (playbackState == Player.STATE_READY) videoId?.let(YouTubeStreams::reportWorking)
    }

    override fun onPlayerError(error: PlaybackException) {
        val id = videoId ?: return
        updatePosition()
        YouTubeStreams.reject(id, error)
        // Without any streams a second look right away ends the same; the screen offers to try again.
        if (generateSequence<Throwable>(error) { it.cause }.any { it is YouTubeOpenException }) return
        val now = System.currentTimeMillis()
        retries = retries.filter { now - it < 60_000 }
        if (retries.size >= 2) return
        retries = retries + now
        player.prepare()
    }

    private companion object {
        const val TICK_MS = 500L
    }
}
