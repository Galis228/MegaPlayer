package com.megaplayer.android.youtube

import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.utils.Logger
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.util.Locale

/**
 * Tells YouTube what is watched, so it shows up in the account's history with the place it was stopped at,
 * and the recommendations follow it.
 */
internal class YouTubeWatchReporter(
    private val scope: CoroutineScope,
) {
    private class Session(
        val videoId: String,
        val account: InnerTube.SessionSnapshot,
    ) {
        val nonce = (1..16).map { NONCE.random() }.joinToString("")
        val started = System.currentTimeMillis()
        val lock = Mutex()
        var opened = false
        var watchtimeUrl: String? = null
    }

    private var session: Session? = null
    private var from = 0L
    private var last = 0L

    private val enabled get() = YouTubeAccount.isSignedIn && !Settings.shared.pauseListenHistory

    /** Called a few times a second while [videoId] plays. */
    fun playing(
        videoId: String,
        positionMs: Long,
    ) {
        if (!enabled) return
        val current = session
        if (current == null || current.videoId != videoId) {
            flush()
            from = positionMs
            last = positionMs
            session = Session(videoId, GlobalYouTube.innerTube.sessionSnapshot()).also { open(it, positionMs) }
            return
        }
        // A jump ends the watched stretch.
        if (positionMs < last || positionMs - last > MAX_STEP_MS) {
            flush()
            from = positionMs
        }
        last = positionMs
        if (last - from >= FLUSH_MS) flush()
    }

    /** Reports what was watched since the last time: on pause, on a jump and before another video. */
    fun flush() {
        val current = session ?: return
        val start = from
        val end = last
        from = end
        if (end - start < 1_000) return
        val real = System.currentTimeMillis() - current.started
        report("watchtime") {
            current.lock.withLock {
                val url = current.watchtimeUrl ?: return@withLock
                GlobalYouTube.innerTube.registerWatchtimeWithSession(
                    client = YouTubeClient.WEB,
                    url = url,
                    cpn = current.nonce,
                    startTimes = seconds(start),
                    endTimes = seconds(end),
                    currentMediaTime = seconds(end),
                    realTime = seconds(real),
                    final = false,
                    format = null,
                    requestSession = current.account,
                )
            }
        }
    }

    private fun open(
        opened: Session,
        positionMs: Long,
    ) = report("playback") {
        opened.lock.withLock {
            if (opened.opened) return@withLock
            opened.opened = true
            val (playback, watchtime) = tracking(opened) ?: return@withLock
            opened.watchtimeUrl = watchtime
            GlobalYouTube.innerTube.registerPlaybackWithSession(
                client = YouTubeClient.WEB,
                url = playback,
                cpn = opened.nonce,
                playlistId = null,
                requestSession = opened.account,
                currentMediaTime = seconds(positionMs),
                final = false,
            )
        }
    }

    /** The web page is not always told the addresses, the mobile one and the music one often are. */
    private suspend fun tracking(session: Session): Pair<String, String?>? =
        listOf(YouTubeClient.WEB, YouTubeClient.MWEB, YouTubeClient.WEB_REMIX).firstNotNullOfOrNull { client ->
            try {
                val response =
                    GlobalYouTube.innerTube.playerWithSessionBound(
                        client = client,
                        videoId = session.videoId,
                        playlistId = null,
                        signatureTimestamp = null,
                        poToken = null,
                        requestVisitorData = null,
                        requestSession = session.account,
                    )
                val root = Json.parseToJsonElement(response.bodyAsText()).jsonObject
                YouTubeStoryboards.offer(session.videoId, YouTubeParser.storyboard(root))
                YouTubeParser.tracking(root)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }

    private fun report(
        what: String,
        block: suspend () -> Unit,
    ) {
        scope.launch(Dispatchers.IO) {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("YouTubeHistory", "Report $what failed: ${error::class.simpleName}")
            }
        }
    }

    private fun seconds(ms: Long) = String.format(Locale.ROOT, "%.3f", ms / 1000.0)

    private companion object {
        const val FLUSH_MS = 20_000L
        const val MAX_STEP_MS = 5_000L
        val NONCE = ('a'..'z') + ('A'..'Z') + ('0'..'9') + listOf('-', '_')
    }
}
