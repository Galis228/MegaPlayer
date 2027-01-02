package com.megaplayer.android.youtube.download

import com.megaplayer.android.youtube.qualityStep
import com.megaplayer.shared.playback.ffmpeg.HttpRangeInputStream
import com.megaplayer.shared.playback.findPlaybackHttpStatusCode
import com.metrolist.innertubex.extraction.StreamResolveException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/** One file of a video and the way to get its bytes. */
class DownloadSource(
    val kind: PartKind,
    val format: StreamFormat,
    val access: Access,
)

sealed interface Access {
    /** An ordinary address that serves any range of bytes for a few hours. */
    class Address(
        val url: String,
        val headers: Map<String, String>,
        val chunkBytes: Int,
    ) : Access

    /** YouTube's own protocol, which serves the file in order from any moment of the video. */
    class Stream(
        val open: (positionMs: Long) -> Flow<Piece>,
    ) : Access
}

class Piece(
    val start: Long,
    val bytes: ByteArray,
    /** Where the piece ends in the video, when it is known. */
    val endMs: Long? = null,
)

class DownloadPlan(
    val sources: List<DownloadSource>,
    val durationMs: Long,
    val height: Int?,
    val step: Int? = height?.let { qualityStep(it) },
    /** Told about an error before the next try; [moved] means that the same plan had worked for a while. */
    val onFailure: suspend (error: Exception, moved: Boolean) -> Unit = { _, _ -> },
)

/** The connection is gone, or the only one left is not allowed for downloads. */
private class ConnectionLost : IOException("Connection lost")

private class OtherEncoding : IOException("YouTube offers another encoding")

private class MissingBytes(
    message: String,
) : IOException(message)

/**
 * Saves the files of one video. Goes on from where it stopped after a break, and asks for new addresses when the old ones
 * no longer work.
 */
class DownloadEngine(
    private val file: (PartKind) -> File,
    private val resolve: suspend (refresh: Boolean) -> DownloadPlan,
    private val connected: StateFlow<Boolean>,
    /** Returns when there is a connection, or throws to give up waiting. */
    private val awaitConnection: suspend () -> Unit,
    private val freeBytes: () -> Long,
    private val onProgress: (Transfer) -> Unit,
    /** Called when the received bytes are safely on the disk. */
    private val onSaved: suspend (Transfer) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
    private val openRanges: (address: Access.Address, size: Long) -> HttpRangeInputStream = ::openMediaRanges,
) {
    private var transfer = Transfer()

    suspend fun run(saved: Transfer): Transfer {
        transfer = saved
        var failures = 0
        var refresh = false
        var askedAgain = false
        var restarts = 0
        while (true) {
            awaitConnection()
            val before = transfer.received
            var plan: DownloadPlan? = null
            try {
                whileConnected {
                    val fresh = resolve(refresh)
                    plan = fresh
                    val offered = fresh.sources.map { it.kind to it.format }
                    if (transfer.losesTo(offered)) {
                        // Another look often finds the same encoding again.
                        if (!askedAgain) throw OtherEncoding()
                        if (++restarts > MAX_RESTARTS) throw DownloadException(DownloadError.Network)
                        askedAgain = false
                    }
                    transfer = transfer.adopt(offered).copy(durationMs = fresh.durationMs, height = fresh.height, step = fresh.step)
                    saved()
                    transfer.total?.let { checkSpace(it - transfer.received) }
                    fresh.sources.forEach { receive(it) }
                }
                return transfer
            } catch (lost: ConnectionLost) {
                saved()
            } catch (other: OtherEncoding) {
                askedAgain = true
                refresh = true
            } catch (error: Exception) {
                // An interrupted request of the resolver also ends in a cancellation, which is not ours.
                currentCoroutineContext().ensureActive()
                saved()
                val final = error.finalError(failures)
                if (final != null) throw DownloadException(final, error)
                val moved = transfer.received > before
                failures = if (moved) 1 else failures + 1
                if (failures > MAX_FAILURES) throw DownloadException(DownloadError.Network, error)
                plan?.onFailure?.invoke(error, moved)
                val status = error.findPlaybackHttpStatusCode()
                refresh = status == null || status !in TEMPORARY_STATUSES
                delay((1_000L shl failures.coerceAtMost(5)) / 2)
            }
        }
    }

    private suspend fun <T> whileConnected(block: suspend () -> T): T =
        coroutineScope {
            val watch =
                launch {
                    connected.first { !it }
                    throw ConnectionLost()
                }
            try {
                block()
            } finally {
                watch.cancel()
            }
        }

    private suspend fun receive(source: DownloadSource) {
        val part = transfer.parts.first { it.kind == source.kind }
        if (part.done) return
        val output = PartOutput(part)
        withContext(Dispatchers.IO) {
            try {
                when (val access = source.access) {
                    is Access.Address -> receiveRanges(output, access)
                    is Access.Stream -> receiveStream(output, access)
                }
                output.finish()
            } finally {
                output.close()
            }
        }
        saved()
    }

    private suspend fun receiveRanges(
        output: PartOutput,
        address: Access.Address,
    ) {
        val size = output.part.format.size
        if (size != null && output.part.received == size) return
        val input = openRanges(address, size ?: 0)
        try {
            val buffer = ByteArray(BUFFER_BYTES)
            while (true) {
                currentCoroutineContext().ensureActive()
                val position = output.part.received
                val count = runInterruptible { input.readAtMediaPosition(position, buffer, 0, buffer.size) }
                if (count <= 0) break
                val total = input.mediaSize.takeIf { it > 0 }
                if (size != null && total != null && total != size) throw MissingBytes("The file on the server has changed")
                output.write(buffer, 0, count, size = total)
                output.flushSometimes()
            }
        } finally {
            input.close()
        }
    }

    private suspend fun receiveStream(
        output: PartOutput,
        stream: Access.Stream,
    ) {
        val start = resumePosition(output.part, transfer.durationMs)
        try {
            receivePieces(output, stream, start)
        } catch (gap: MissingBytes) {
            // The guess was too far ahead. From the very beginning nothing can be missing.
            if (start == 0L) throw gap
            receivePieces(output, stream, 0)
        }
    }

    private suspend fun receivePieces(
        output: PartOutput,
        stream: Access.Stream,
        positionMs: Long,
    ) = stream.open(positionMs).collect { piece ->
        currentCoroutineContext().ensureActive()
        val received = output.part.received
        if (piece.start > received) throw MissingBytes("A piece of the stream is missing")
        val known = (received - piece.start).toInt()
        if (known < piece.bytes.size) output.write(piece.bytes, known, piece.bytes.size - known, endMs = piece.endMs)
        output.flushSometimes()
    }

    private fun checkSpace(needed: Long) {
        if (!fitsInto(freeBytes(), needed)) throw DownloadException(DownloadError.NoSpace)
    }

    private suspend fun saved() = onSaved(transfer)

    /** Appends to the file of [part] and keeps the count of it. */
    private inner class PartOutput(
        var part: DownloadPart,
    ) {
        private val output: RandomAccessFile
        private var unchecked = 0L
        private var flushedAt = clock()

        init {
            val target = file(part.kind)
            target.parentFile?.mkdirs()
            output = RandomAccessFile(target, "rw")
            output.setLength(part.received)
            output.seek(part.received)
        }

        fun write(
            bytes: ByteArray,
            offset: Int,
            length: Int,
            size: Long? = null,
            endMs: Long? = null,
        ) {
            val whole = part.format.size ?: size
            if (whole != null && part.received + length > whole) throw MissingBytes("More bytes than the file has")
            unchecked += length
            if (unchecked >= CHECK_SPACE_BYTES) {
                unchecked = 0
                checkSpace(0)
            }
            output.write(bytes, offset, length)
            part =
                part.copy(
                    format = part.format.copy(size = whole),
                    received = part.received + length,
                    positionMs = maxOf(part.positionMs, endMs ?: 0),
                )
            transfer = transfer.with(part)
            onProgress(transfer)
        }

        suspend fun flushSometimes() {
            if (clock() - flushedAt < FLUSH_MS) return
            flushedAt = clock()
            output.fd.sync()
            saved()
        }

        fun finish() {
            if (!isWhole(part, transfer.durationMs)) throw MissingBytes("The stream ended too early")
            output.fd.sync()
            part = part.copy(format = part.format.copy(size = part.received), done = true)
            transfer = transfer.with(part)
        }

        fun close() = output.close()
    }

    private companion object {
        const val BUFFER_BYTES = 256 * 1024
        const val CHECK_SPACE_BYTES = 8L * 1024 * 1024
        const val FLUSH_MS = 5_000L
        const val MAX_FAILURES = 6
        const val MAX_RESTARTS = 2
        val TEMPORARY_STATUSES = setOf(408, 429, 500, 502, 503, 504)
    }
}

/** Follows only YouTube's own media servers. */
private fun openMediaRanges(
    address: Access.Address,
    size: Long,
) = HttpRangeInputStream(
    url = address.url,
    requestHeaders = address.headers,
    mediaSize = size,
    chunkSize = address.chunkBytes,
    requestTimeoutMs = 30_000,
    prefetchAhead = true,
    targetRequestDurationMs = 10_000,
)

/** Where to go on in a stream that is asked for by time. Starting earlier is harmless: known bytes are skipped. */
internal fun resumePosition(
    part: DownloadPart,
    durationMs: Long,
): Long {
    if (part.received == 0L) return 0
    if (part.positionMs > 0) return part.positionMs
    val size = part.format.size ?: return 0
    if (size <= 0) return 0
    return (durationMs * (part.received.toDouble() / size)).toLong().minus(30_000).coerceAtLeast(0)
}

internal fun isWhole(
    part: DownloadPart,
    durationMs: Long,
): Boolean {
    if (part.received <= 0) return false
    part.format.size?.let { return part.received == it }
    return durationMs > 0 && part.positionMs >= durationMs - maxOf(2_000, durationMs / 100)
}

/** The error to stop at, or null when it is worth another try. */
internal fun Exception.finalError(failures: Int): DownloadError? {
    val causes = generateSequence<Throwable>(this) { it.cause }.take(10).toList()
    causes.firstNotNullOfOrNull { it as? DownloadException }?.let { return it.error }
    // Android names the full disk only in the message.
    if (causes.any { it is IOException && it.message.orEmpty().contains("ENOSPC") }) return DownloadError.NoSpace
    return when (causes.firstNotNullOfOrNull { it as? StreamResolveException }?.reason) {
        StreamResolveException.Reason.UNAVAILABLE,
        StreamResolveException.Reason.EXPLICIT_UNSUPPORTED,
        -> DownloadError.Unavailable

        StreamResolveException.Reason.AGE_RESTRICTED -> DownloadError.AgeRestricted

        StreamResolveException.Reason.NO_PLAYABLE_STREAM -> DownloadError.NoFile.takeIf { failures >= 2 }

        else -> null
    }
}
