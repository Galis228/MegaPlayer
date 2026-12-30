package com.megaplayer.android.youtube.download

import android.annotation.SuppressLint
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import com.megaplayer.android.playback.buildStreamingMediaSource
import com.megaplayer.android.youtube.OpenedYouTubeVideo
import com.megaplayer.android.youtube.YouTubeApi
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.thumbnailUrl
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import com.megaplayer.shared.youtube.playback.StreamResolver
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.mp.KoinPlatform
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/** What the queue is waiting for. */
enum class DownloadWait(
    val text: String,
) {
    WiFi("Ждёт Wi-Fi"),
    Internet("Ждёт интернет"),
}

/** The videos of YouTube kept on this phone and the queue of those still being saved. */
@SuppressLint("StaticFieldLeak")
@OptIn(UnstableApi::class)
object YouTubeDownloads {
    private const val PREFS = "youtube_settings"
    private const val WIFI_ONLY = "download_wifi_only"

    /** A short break keeps the service; after a longer one the system wakes the queue when the connection is back. */
    private const val WAIT_MS = 60_000L
    private const val PROGRESS_INTERVAL_MS = 300L
    private const val MAX_COVER_BYTES = 5_000_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val list = MutableStateFlow<List<VideoDownload>>(emptyList())
    private val loaded = CompletableDeferred<Unit>()
    private val wifiOnly = MutableStateFlow(true)
    private val draining = Mutex()
    private val changing = Mutex()
    private val chosen: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())
    private val broken: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())
    private val opened: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())

    private lateinit var app: Context
    private lateinit var files: DownloadFiles

    @Volatile
    private var current: Saving? = null

    /** Oldest first. */
    val all: StateFlow<List<VideoDownload>> = list.asStateFlow()

    val connected: StateFlow<Boolean> =
        combine(PlaybackNetworkStateStore.state, wifiOnly) { network, wifi ->
            network.connected && !(wifi && (network.isCellular || network.scope.isEmpty()))
        }.stateIn(scope, SharingStarted.Eagerly, false)

    /** Why nothing can be downloaded right now, for the videos that wait in the queue. */
    val waiting: StateFlow<DownloadWait?> =
        combine(PlaybackNetworkStateStore.state, connected) { network, connected ->
            when {
                connected -> null
                network.connected -> DownloadWait.WiFi
                else -> DownloadWait.Internet
            }
        }.stateIn(scope, SharingStarted.Eagerly, null)

    var onlyWiFi by mutableStateOf(true)
        private set

    /** Reads what is saved and goes on with the queue. Later calls do nothing. */
    @Synchronized
    fun start(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        // Left out of the phone's backups, which have no room for videos.
        files = DownloadFiles(File(app.noBackupFilesDir, "youtube-downloads"))
        onlyWiFi = prefs().getBoolean(WIFI_ONLY, true)
        wifiOnly.value = onlyWiFi
        scope.launch(Dispatchers.IO) {
            list.value = runCatching { files.load() }.getOrDefault(emptyList())
            loaded.complete(Unit)
            connected.collect { if (it && list.value.nextQueued() != null) kick() }
        }
    }

    private fun prefs() = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun allowOnlyWiFi(value: Boolean) {
        onlyWiFi = value
        wifiOnly.value = value
        prefs().edit { putBoolean(WIFI_ONLY, value) }
        // The system still waits for the kind of connection chosen before.
        if (list.value.nextQueued() != null) DownloadWorker.schedule(app, value, replace = true)
    }

    fun find(videoId: String): VideoDownload? = list.value.firstOrNull { it.id == videoId }

    /** The saved picture of a video, as an address for the image loader and the notification. */
    fun cover(videoId: String): String? = find(videoId)?.takeIf { it.hasCover }?.let { files.cover(videoId).toUri().toString() }

    fun freeBytes(): Long = files.freeBytes()

    internal suspend fun options(video: YouTubeVideo): List<DownloadOption> =
        withContext(Dispatchers.Default) {
            if (video.isLive) throw DownloadException(DownloadError.Live)
            streams().options(video.id)
        }

    private fun streams() = DownloadStreams(KoinPlatform.getKoin().get<StreamResolver>())

    fun add(
        video: YouTubeVideo,
        option: DownloadOption,
        description: String? = null,
    ) {
        val download =
            VideoDownload(
                video = video,
                height = option.height,
                expectedBytes = option.bytes,
                description = description,
                addedAt = System.currentTimeMillis(),
            )
        change {
            loaded.await()
            if (find(video.id) != null) return@change
            files.save(download)
            list.edit { it + download }
            kick()
        }
    }

    fun retry(videoId: String) =
        change {
            val failed = find(videoId)?.takeIf { it.state == DownloadState.Failed } ?: return@change
            val lost = failed.error == DownloadError.Missing
            store(videoId) {
                it.copy(state = DownloadState.Queued, error = null, transfer = if (lost) Transfer() else it.transfer)
            }
            kick()
        }

    /** Stops the download if it is still going and deletes the files. */
    fun remove(videoId: String) =
        change {
            list.edit { all -> all.filterNot { it.id == videoId } }
            current?.takeIf { it.id == videoId }?.let {
                it.download.cancel()
                // The same video added again right away must not get the end of this download.
                it.whole.join()
            }
            files.delete(videoId)
        }

    private fun change(action: suspend () -> Unit) {
        scope.launch(Dispatchers.IO) {
            try {
                changing.withLock { action() }
            } catch (error: IOException) {
                Timber.tag(TAG).w(error, "download list could not be changed")
            }
        }
    }

    private inline fun MutableStateFlow<List<VideoDownload>>.edit(change: (List<VideoDownload>) -> List<VideoDownload>) {
        while (true) {
            val before = value
            if (compareAndSet(before, change(before))) return
        }
    }

    private fun update(
        videoId: String,
        change: (VideoDownload) -> VideoDownload,
    ) = list.edit { all -> all.map { if (it.id == videoId) change(it) else it } }

    private fun store(
        videoId: String,
        change: (VideoDownload) -> VideoDownload = { it },
    ) {
        update(videoId, change)
        try {
            find(videoId)?.let(files::save)
        } catch (error: IOException) {
            // A full phone must not end the app; after a restart the download goes on from the state saved before.
            Timber.tag(TAG).w(error, "download state not saved")
        }
    }

    private fun kick() {
        if (!YouTubeDownloadService.start(app)) DownloadWorker.schedule(app, onlyWiFi)
    }

    /**
     * Saves everything in the queue, one video after another. Returns whether nothing is left to do; otherwise there was
     * no suitable connection for too long.
     */
    internal suspend fun drain(): Boolean {
        loaded.await()
        return draining.withLock {
            val power = app.getSystemService(Context.POWER_SERVICE) as PowerManager
            val awake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "megaplayer:video-download")
            awake.setReferenceCounted(false)
            try {
                while (true) {
                    val next = list.value.nextQueued() ?: break
                    // Renewed for every video, as a forgotten lock would drain the battery.
                    awake.acquire(3 * 60 * 60 * 1000L)
                    if (!save(next)) return@withLock false
                }
                true
            } finally {
                awake.release()
            }
        }
    }

    private class NoConnection : Exception()

    /** The video being saved: its [download], and the [whole] turn, which also writes down how that ended. */
    private class Saving(
        val id: String,
        val download: Job,
        val whole: Job,
    )

    /** False when the connection did not come back. */
    private suspend fun save(download: VideoDownload): Boolean {
        val id = download.id
        val streams = streams()
        var prepared = false
        var published = 0L
        val engine =
            DownloadEngine(
                file = { files.part(id, it) },
                resolve = { refresh ->
                    if (!prepared) {
                        prepare(id)
                        prepared = true
                    }
                    streams.plan(id, download.height, find(id)?.transfer ?: Transfer(), refresh)
                },
                connected = connected,
                awaitConnection = ::awaitConnection,
                freeBytes = files::freeBytes,
                onProgress = { transfer ->
                    // It comes with every written block, and every screen with downloads is drawn anew after it.
                    val now = SystemClock.elapsedRealtime()
                    if (now - published >= PROGRESS_INTERVAL_MS) {
                        published = now
                        update(id) { it.copy(transfer = transfer) }
                    }
                },
                onSaved = { transfer -> store(id) { it.copy(transfer = transfer) } },
            )
        store(id) { it.copy(state = DownloadState.Running, error = null) }
        return coroutineScope {
            val job = async(Dispatchers.IO) { runCatching { engine.run(download.transfer) } }
            current = Saving(id, job, coroutineContext.job)
            // Removed a moment ago, before there was anything to stop.
            if (find(id) == null) job.cancel()
            try {
                val result = job.await()
                currentCoroutineContext().ensureActive()
                result.fold(
                    onSuccess = { transfer ->
                        store(id) { it.copy(state = DownloadState.Done, transfer = transfer) }
                        broken -= id
                        true
                    },
                    onFailure = { error ->
                        when (error) {
                            is NoConnection -> {
                                store(id) { it.copy(state = DownloadState.Queued) }
                                false
                            }

                            is DownloadException -> {
                                Timber.tag(TAG).w(error, "video download failed: %s", error.error)
                                store(id) { it.copy(state = DownloadState.Failed, error = error.error) }
                                true
                            }

                            else -> {
                                throw error
                            }
                        }
                    },
                )
            } catch (error: Exception) {
                // Cancelled by [remove], or together with the whole queue, which then goes on later.
                withContext(NonCancellable) { store(id) { it.copy(state = DownloadState.Queued) } }
                currentCoroutineContext().ensureActive()
                if (find(id) != null) {
                    Timber.tag(TAG).w(error, "video download failed")
                    store(id) { it.copy(state = DownloadState.Failed, error = DownloadError.Network) }
                }
                true
            } finally {
                // Still reachable for [remove], so that a video added again does not lose its new files here.
                if (find(id) == null) files.delete(id)
                current = null
            }
        }
    }

    private suspend fun awaitConnection() {
        if (withTimeoutOrNull(WAIT_MS) { connected.first { it } } == null) throw NoConnection()
    }

    /** The picture and the text, without which the video is still worth saving. */
    private suspend fun prepare(videoId: String) {
        val download = find(videoId) ?: return
        val video = download.video
        if (!download.hasCover) {
            attempt {
                val bytes =
                    listOfNotNull(video.thumbnail, thumbnailUrl(videoId)).distinct().firstNotNullOfOrNull { address ->
                        val response = GlobalYouTube.client.get(address)
                        if (response.status.isSuccess()) response.body<ByteArray>().takeIf { it.size in 1..MAX_COVER_BYTES } else null
                    } ?: return@attempt
                files.directory(videoId).mkdirs()
                files.cover(videoId).writeBytes(bytes)
                store(videoId) { it.copy(hasCover = true) }
            }
        }
        if (download.description == null || video.title.isBlank() || video.channel.isBlank()) {
            attempt {
                val page = YouTubeApi.watch(videoId)
                store(videoId) {
                    it.copy(
                        description = page.description.text,
                        video =
                            it.video.copy(
                                title = it.video.title.ifBlank { page.title },
                                channel = it.video.channel.ifBlank { page.channel?.name.orEmpty() },
                                channelId = it.video.channelId ?: page.channel?.id,
                            ),
                    )
                }
            }
        }
    }

    private suspend fun attempt(action: suspend () -> Unit) {
        try {
            withTimeoutOrNull(15_000) { action() }
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            Timber.tag(TAG).d("video details not saved: %s", error.javaClass.simpleName)
        }
    }

    /** The next opening of these videos takes the saved files, even if those have only the sound. */
    fun choose(videoIds: List<String>) {
        chosen += videoIds
    }

    /** The saved files as a source for the player, or null when the video has to come from YouTube. */
    internal suspend fun open(
        context: Context,
        videoId: String,
        audioOnly: Boolean,
    ): Pair<OpenedYouTubeVideo, Int?>? {
        if (!::app.isInitialized) return null
        loaded.await()
        val picked = chosen.remove(videoId)
        opened -= videoId
        val download = find(videoId) ?: return null
        val online = PlaybackNetworkStateStore.current.connected
        if (videoId in broken || !download.replacesStream(audioOnly, online, picked)) return null
        val parts = download.transfer.parts
        if (parts.any { files.part(videoId, it.kind).length() < it.received }) {
            store(videoId) { it.copy(state = DownloadState.Failed, error = DownloadError.Missing) }
            return null
        }
        val sources = parts.filter { !(audioOnly && it.kind == PartKind.Video) }.map { source(context, videoId, it) }
        opened += videoId
        val source = sources.singleOrNull() ?: MergingMediaSource(true, true, *sources.toTypedArray())
        return OpenedYouTubeVideo(source) to (download.transfer.height ?: download.height).takeUnless { download.audioOnly }
    }

    private fun source(
        context: Context,
        videoId: String,
        part: DownloadPart,
    ): MediaSource =
        buildStreamingMediaSource(
            DefaultDataSource.Factory(context),
            files.part(videoId, part.kind).toUri().toString(),
            part.format.mimeType,
        )

    /** The player could not play the saved files: the next try asks YouTube. False when the video was not from a file. */
    internal fun reject(videoId: String): Boolean {
        if (!opened.remove(videoId)) return false
        broken += videoId
        return true
    }

    private const val TAG = "YouTubeDownloads"
}
