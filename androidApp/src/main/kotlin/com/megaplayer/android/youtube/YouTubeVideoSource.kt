package com.megaplayer.android.youtube

import android.os.Handler
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.source.CompositeMediaSource
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.TimelineWithUpdatedMediaItem
import androidx.media3.exoplayer.upstream.Allocator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.io.IOException

/** The streams of one video; [close] frees their connections and temporary files. */
@UnstableApi
internal class OpenedYouTubeVideo(
    val source: MediaSource,
    val close: () -> Unit = {},
)

/** The streams could not be found at all, as opposed to breaking off during playback. */
internal class YouTubeOpenException(
    cause: Throwable,
) : IOException(cause.message, cause)

/**
 * Looks up the video's streams when the player gets to it. Stream addresses live only for a few hours,
 * so a queue holds just video ids, and preparing again after an error asks for fresh addresses.
 */
@UnstableApi
internal class YouTubeVideoSource(
    private val item: MediaItem,
    private val open: suspend () -> OpenedYouTubeVideo,
) : CompositeMediaSource<Unit>() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var opened: OpenedYouTubeVideo? = null
    private var error: IOException? = null

    // Preparing and releasing both happen on the playback thread; a late answer belongs to an older round.
    private var round = 0

    override fun getMediaItem(): MediaItem = item

    override fun prepareSourceInternal(mediaTransferListener: TransferListener?) {
        super.prepareSourceInternal(mediaTransferListener)
        val handler = Util.createHandlerForCurrentLooper()
        val current = ++round
        error = null
        job =
            scope.launch {
                try {
                    val video =
                        try {
                            open()
                        } catch (_: CancellationException) {
                            // The lookup may also be cancelled from inside, by a change of the network or of the session.
                            // Somebody still waits for the video then, and without an answer it would load forever.
                            ensureActive()
                            open()
                        }
                    if (!handler.post { accept(current, video) }) video.close()
                } catch (cancelled: CancellationException) {
                    ensureActive()
                    handler.fail(current, IOException("The lookup was interrupted", cancelled))
                } catch (failure: Exception) {
                    handler.fail(current, failure)
                }
            }
    }

    private fun accept(
        current: Int,
        video: OpenedYouTubeVideo,
    ) {
        if (current != round) {
            video.close()
            return
        }
        opened = video
        prepareChildSource(Unit, video.source)
    }

    private fun Handler.fail(
        current: Int,
        failure: Exception,
    ) = post { if (current == round) error = YouTubeOpenException(failure) }

    override fun maybeThrowSourceInfoRefreshError() {
        error?.let { throw it }
        super.maybeThrowSourceInfoRefreshError()
    }

    override fun onChildSourceInfoRefreshed(
        childSourceId: Unit,
        mediaSource: MediaSource,
        newTimeline: Timeline,
    ) {
        // The streams have entries of their own; the queue must keep showing the video's title and address.
        refreshSourceInfo(TimelineWithUpdatedMediaItem.create(newTimeline, item))
    }

    override fun createPeriod(
        id: MediaSource.MediaPeriodId,
        allocator: Allocator,
        startPositionUs: Long,
    ): MediaPeriod = checkNotNull(opened).source.createPeriod(id, allocator, startPositionUs)

    override fun releasePeriod(mediaPeriod: MediaPeriod) {
        opened?.source?.releasePeriod(mediaPeriod)
    }

    override fun releaseSourceInternal() {
        round++
        job?.cancel()
        job = null
        super.releaseSourceInternal()
        opened?.close?.invoke()
        opened = null
        error = null
    }
}
