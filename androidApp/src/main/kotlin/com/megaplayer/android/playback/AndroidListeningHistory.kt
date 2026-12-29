package com.megaplayer.android.playback

import android.os.SystemClock
import androidx.compose.runtime.snapshotFlow
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.playback.ListeningHistoryClock
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class AndroidListeningHistory(
    private val player: AndroidPlaybackPlayer,
    private val scope: CoroutineScope,
    private val recordPlay: suspend (SongItem, Long) -> Unit,
    private val nowMs: () -> Long = SystemClock::elapsedRealtime,
    private val writerScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private var pendingWrite: Job? = null
    private var listeningSongId: String? = null
    private var lastListeningSong: SongItem? = null
    private var listeningClock = ListeningHistoryClock(nowMs)

    // The outgoing song keeps its own session while it fades out under the promoted track.
    private var tailSong: SongItem? = null
    private var tailClock: ListeningHistoryClock? = null
    private var listeningIsPlaying: Boolean = false

    fun start() {
        scope.launch {
            snapshotFlow { Settings.shared.pauseListenHistory }.collect(::onHistoryPausedChanged)
        }
        scope.launch {
            observePlaybackSessions(player, ::onPlaybackState)
        }
        scope.launch {
            player.fadingOutSongId.collect(::onFadingOutSongChanged)
        }
    }

    @Synchronized
    internal fun onPlaybackState(
        song: SongItem?,
        playing: Boolean,
        newPlayback: Boolean,
    ) {
        if (newPlayback || song?.id != listeningSongId) {
            val outgoing = lastListeningSong
            val tailPlayedMs = outgoing?.takeIf { tailSong == null }?.let { player.fadingOutPlayedSampler(it.id) }
            if (outgoing != null && tailPlayedMs != null) {
                tailSong = outgoing
                // The wall clock stops where the player reading starts, so no interval is counted twice.
                tailClock = listeningClock.also { it.followPlayed(tailPlayedMs) }
                listeningClock = ListeningHistoryClock(nowMs)
                listeningIsPlaying = false
            } else {
                finishSession()
            }
            lastListeningSong = song
            listeningSongId = song?.id
        }
        listeningIsPlaying = playing
        listeningClock.update(playing, Settings.shared.pauseListenHistory)
    }

    @Synchronized
    internal fun onHistoryPausedChanged(paused: Boolean) {
        listeningClock.update(listeningIsPlaying, paused)
        tailClock?.setHistoryPaused(paused)
    }

    @Synchronized
    private fun onFadingOutSongChanged(songId: String?) {
        if (songId != tailSong?.id) finishTailSession()
    }

    private fun finishTailSession() {
        val song = tailSong ?: return
        val playTime = tailClock?.elapsedMs() ?: 0L
        tailSong = null
        tailClock = null
        recordIfQualified(song, playTime)
    }

    private fun finishSession() {
        val song = lastListeningSong
        val playTime = listeningClock.elapsedMs()
        lastListeningSong = null
        listeningSongId = null
        listeningClock.reset()
        listeningIsPlaying = false
        recordIfQualified(song, playTime)
    }

    private fun recordIfQualified(
        song: SongItem?,
        playTime: Long,
    ) {
        if (song != null && !Settings.shared.pauseListenHistory && playTime >= Settings.shared.historyDuration * 1000L) {
            val previousWrite = pendingWrite
            pendingWrite =
                writerScope.launch {
                    previousWrite?.join()
                    recordLocalPlayIfQualified(song, playTime)
                }
        }
    }

    @Synchronized
    fun flush(): Job? {
        finishTailSession()
        finishSession()
        val write = pendingWrite
        if (write == null) writerScope.cancel() else write.invokeOnCompletion { writerScope.cancel() }
        return write
    }

    private suspend fun recordLocalPlayIfQualified(
        song: SongItem,
        playTimeMs: Long,
    ) {
        Logger.i(REPORTING_TAG, "local-history attempt")
        try {
            withContext(Dispatchers.IO) {
                recordPlay(song, playTimeMs)
            }
            Logger.i(REPORTING_TAG, "local-history outcome=success")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.w(REPORTING_TAG, "local-history outcome=failure type=${error::class.simpleName}")
        }
    }
}
