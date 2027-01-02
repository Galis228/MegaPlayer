package com.megaplayer.android.youtube.download

import com.megaplayer.android.playback.decodableVideoHeight
import com.megaplayer.android.youtube.pictureSizes
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.playback.PlaybackFailureClassifier
import com.megaplayer.shared.playback.findPlaybackHttpStatusCode
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.youtube.extraction.models.toContentHints
import com.megaplayer.shared.youtube.logging.MegaPlayerInnerTubeLogger
import com.megaplayer.shared.youtube.playback.PlaybackResource
import com.megaplayer.shared.youtube.playback.StreamResolver
import com.megaplayer.shared.youtube.playback.sabrAudioPlaybackChunks
import com.megaplayer.shared.youtube.playback.sabrVideoPlaybackChunks
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.sabr.SabrBootstrap
import com.metrolist.innertubex.sabr.SabrChunk
import com.metrolist.innertubex.sabr.SabrFailureKind
import com.metrolist.innertubex.sabr.SabrProtocolException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Asks YouTube for the files of a video, the same way the player does. */
internal class DownloadStreams(
    private val resolver: StreamResolver,
) {
    /** What can be chosen for the video. */
    suspend fun options(videoId: String): List<DownloadOption> {
        val resource = look(videoId, hints(videoId, MAX_HEIGHT), refresh = false)
        return downloadOptions(resource.facts())
            .filter { option -> option.step == null || decodableVideoHeight(option.step) >= option.step }
    }

    suspend fun plan(
        videoId: String,
        height: Int?,
        saved: Transfer,
        refresh: Boolean,
    ): DownloadPlan {
        val hints = hints(videoId, height)
        val resource = look(videoId, hints, refresh)
        val sources = resource.sources(wantVideo = height != null, saved)
        val taken = resource.pickedVideo(saved)?.selectedVideoHeight ?: resource.videoHeight
        return DownloadPlan(
            sources = sources,
            durationMs = resource.durationMs,
            height = taken,
            step = taken?.let(resource.pictureSizes()::stepOf),
        ) { error, moved -> report(resource, hints, error, moved) }
    }

    private suspend fun look(
        videoId: String,
        hints: ContentHints,
        refresh: Boolean,
    ): PlaybackResource {
        // One quality of sound, whatever the connection is, so that the file can be continued on another one.
        val resource = resolver.resolveRemote(videoId, hints, AudioQuality.HIGH, refresh = refresh)
        if (resource.isLive) throw DownloadException(DownloadError.Live)
        return resource
    }

    private suspend fun report(
        resource: PlaybackResource,
        hints: ContentHints,
        error: Exception,
        moved: Boolean,
    ) {
        val sabr = generateSequence<Throwable>(error) { it.cause }.firstNotNullOfOrNull { it as? SabrProtocolException }
        if (sabr?.kind == SabrFailureKind.ATTESTATION_REQUIRED) {
            resource.onSabrAttestationPending?.invoke()
            resolver.invalidateAttestation()
            return
        }
        // An address that worked and stopped has only expired; blaming the client for it would change the encoding.
        val status = error.findPlaybackHttpStatusCode()
        if (moved || (status == null && sabr == null)) return
        resolver.reportPlaybackFailure(
            videoId = resource.videoId,
            clientName = resource.clientName,
            responseCode = status,
            profileId = resource.profileId,
            hints = hints,
            category = PlaybackFailureClassifier.fromThrowable(error),
        )
    }

    private fun hints(
        videoId: String,
        height: Int?,
    ): ContentHints {
        val hints =
            SongItem(id = videoId, title = "", thumbnail = null, artists = emptyList(), album = null)
                .toContentHints(wantVideo = height != null)
                .copy(maxVideoHeight = height)
        return hints.withStreamCapabilities(
            allowHls = false,
            allowSabr = true,
            allowBoundedRange = true,
            allowProgressive = hints.allowProgressive,
            allowWebmVideo = hints.allowWebmVideo,
        )
    }

    private companion object {
        const val MAX_HEIGHT = 4320
    }
}

private val PlaybackResource.durationMs: Long
    get() = sabrBootstrap?.durationMs?.takeIf { it > 0 } ?: ((durationSeconds ?: 0) * 1000)

internal fun PlaybackResource.facts(): StreamFacts {
    val variants = sabrVideoBootstrap?.videoVariants.orEmpty()
    val sizes =
        buildMap {
            variants.forEach { variant ->
                val bytes = variant.contentLengthBytes ?: (variant.bitrate.toLong() * durationMs / 8_000)
                if (bytes > 0) put(variant.height, bytes)
            }
            val height = videoHeight
            val bytes = videoContentLengthBytes
            if (height != null && bytes != null && bytes > 0) put(height, bytes)
        }
    val audio =
        sabrBootstrap?.contentLengthBytes
            ?: contentLengthBytes?.takeIf { it > 0 }
            ?: bitrate?.let { it.toLong() * durationMs / 8_000 }?.takeIf { it > 0 }
    return StreamFacts(
        heights = (availableVideoHeights + listOfNotNull(videoHeight)).distinct(),
        videoBytes = sizes,
        // One file with everything in it has no sound of its own.
        audioBytes = if (videoUrl == url) 0 else audio,
        durationMs = durationMs,
        stepOf = pictureSizes()::stepOf,
    )
}

/** The encoding to take: the one already begun when YouTube still has it. */
private fun PlaybackResource.pickedVideo(saved: Transfer): SabrBootstrap? {
    val video = sabrVideoBootstrap?.takeIf { it.selectedVideoFormat != null } ?: return null
    val begun = saved.parts.firstOrNull { it.kind == PartKind.Video && it.received > 0 }?.format ?: return video
    val same = video.videoVariants.firstOrNull { it.format.itag == begun.itag && it.format.lastModified == begun.lastModified }
    return if (same == null) video else video.withVideoVariant(same)
}

internal fun PlaybackResource.sources(
    wantVideo: Boolean,
    saved: Transfer = Transfer(),
): List<DownloadSource> {
    if (!isSabr && !isDirectFile) throw DownloadException(DownloadError.NoFile)
    val single = isDirectFile && (isMuxedProgressive || (videoUrl != null && videoUrl == url))
    if (single) return listOf(DownloadSource(PartKind.Both, addressFormat(), address()))
    val audio =
        sabrBootstrap?.let { bootstrap ->
            DownloadSource(
                PartKind.Audio,
                StreamFormat(
                    bootstrap.audioFormat.itag,
                    bootstrap.audioFormat.lastModified,
                    bootstrap.contentLengthBytes ?: contentLengthBytes?.takeIf { it > 0 },
                    bootstrap.mimeType,
                ),
                Access.Stream { positionMs ->
                    sabrAudioPlaybackChunks(
                        httpClient = GlobalYouTube.client,
                        bootstrap = bootstrap,
                        playbackPositionMs = null,
                        initialPlayerTimeMs = positionMs,
                        logger = MegaPlayerInnerTubeLogger,
                        tokenSupplier = sabrTokenSupplier,
                        onAttestationPending = onSabrAttestationPending,
                    ).pieces()
                },
            )
        } ?: DownloadSource(PartKind.Audio, addressFormat(), address())
    if (!wantVideo) return listOf(audio)
    val picked = pickedVideo(saved)
    val video =
        when {
            picked != null -> {
                val format = checkNotNull(picked.selectedVideoFormat)
                DownloadSource(
                    PartKind.Video,
                    StreamFormat(
                        format.itag,
                        format.lastModified,
                        // The size next to the bootstrap belongs to the quality chosen first.
                        picked.selectedVideoContentLengthBytes
                            ?: videoContentLengthBytes?.takeIf { it > 0 && picked === sabrVideoBootstrap },
                        picked.selectedVideoMimeType ?: videoMimeType,
                    ),
                    Access.Stream { positionMs ->
                        sabrVideoPlaybackChunks(
                            httpClient = GlobalYouTube.client,
                            bootstrap = picked,
                            playbackPositionMs = null,
                            initialPlayerTimeMs = positionMs,
                            logger = MegaPlayerInnerTubeLogger,
                            tokenSupplier = sabrTokenSupplier,
                            onAttestationPending = onSabrAttestationPending,
                        ).pieces()
                    },
                )
            }

            hasDirectVideo -> {
                val address = checkNotNull(videoUrl)
                if (address.substringBefore('?').endsWith(".m3u8") || videoMimeType.orEmpty().contains("mpegurl", ignoreCase = true)) {
                    throw DownloadException(DownloadError.NoFile)
                }
                DownloadSource(
                    PartKind.Video,
                    addressFormat(address, videoItag, videoContentLengthBytes, videoMimeType),
                    Access.Address(address, videoHeaders ?: headers, chunkBytes()),
                )
            }

            else -> {
                throw DownloadException(DownloadError.NoFile)
            }
        }
    // The sound is small and useful by itself, so it goes first.
    return listOf(audio, video)
}

private fun PlaybackResource.address() = Access.Address(url, headers, chunkBytes())

private fun PlaybackResource.chunkBytes(): Int = rangeChunkSizeBytes.coerceIn(65_536, 4L * 1024 * 1024).toInt()

private fun PlaybackResource.addressFormat() = addressFormat(url, itag, contentLengthBytes, mimeType)

private fun addressFormat(
    url: String,
    itag: Int?,
    size: Long?,
    mimeType: String?,
) = StreamFormat(
    itag = itag ?: url.parameter("itag")?.toIntOrNull() ?: 0,
    lastModified = url.parameter("lmt")?.toLongOrNull() ?: 0,
    size = size?.takeIf { it > 0 } ?: url.parameter("clen")?.toLongOrNull()?.takeIf { it > 0 },
    mimeType = mimeType,
)

private fun String.parameter(name: String): String? = Regex("[?&]$name=([^&#]*)").find(this)?.groupValues?.get(1)

private fun Flow<SabrChunk>.pieces(): Flow<Piece> =
    map { chunk ->
        val start = chunk.startMs
        val duration = chunk.durationMs
        Piece(
            chunk.startRange,
            chunk.data,
            if (start != null && duration != null && start >= 0 &&
                duration >= 0
            ) {
                start + duration
            } else {
                null
            },
        )
    }
