/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.shared.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.api.ReturnYouTubeDislike
import com.megaplayer.shared.api.SongPlayerInformation
import com.megaplayer.shared.api.SongWatchInformation
import com.megaplayer.shared.api.VideoVotes
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.about
import com.megaplayer.shared.generated.resources.album
import com.megaplayer.shared.generated.resources.artist
import com.megaplayer.shared.generated.resources.bitrate
import com.megaplayer.shared.generated.resources.bitrate_value
import com.megaplayer.shared.generated.resources.cached_audio
import com.megaplayer.shared.generated.resources.client
import com.megaplayer.shared.generated.resources.codecs
import com.megaplayer.shared.generated.resources.description
import com.megaplayer.shared.generated.resources.detail_add_token
import com.megaplayer.shared.generated.resources.detail_available
import com.megaplayer.shared.generated.resources.detail_in_library
import com.megaplayer.shared.generated.resources.detail_remove_token
import com.megaplayer.shared.generated.resources.details
import com.megaplayer.shared.generated.resources.dislikes
import com.megaplayer.shared.generated.resources.duration
import com.megaplayer.shared.generated.resources.explicit
import com.megaplayer.shared.generated.resources.file_size
import com.megaplayer.shared.generated.resources.itag
import com.megaplayer.shared.generated.resources.likes
import com.megaplayer.shared.generated.resources.listening_times
import com.megaplayer.shared.generated.resources.local_file
import com.megaplayer.shared.generated.resources.loudness
import com.megaplayer.shared.generated.resources.loudness_value
import com.megaplayer.shared.generated.resources.media_id
import com.megaplayer.shared.generated.resources.mime_type
import com.megaplayer.shared.generated.resources.no
import com.megaplayer.shared.generated.resources.no_song_selected
import com.megaplayer.shared.generated.resources.percent_symbol
import com.megaplayer.shared.generated.resources.profile
import com.megaplayer.shared.generated.resources.sample_rate
import com.megaplayer.shared.generated.resources.sample_rate_value
import com.megaplayer.shared.generated.resources.share
import com.megaplayer.shared.generated.resources.source
import com.megaplayer.shared.generated.resources.statistics
import com.megaplayer.shared.generated.resources.subscribers
import com.megaplayer.shared.generated.resources.title
import com.megaplayer.shared.generated.resources.total_listening
import com.megaplayer.shared.generated.resources.total_time_listening
import com.megaplayer.shared.generated.resources.upload_date
import com.megaplayer.shared.generated.resources.video_stats_resolution
import com.megaplayer.shared.generated.resources.video_stats_video_codec
import com.megaplayer.shared.generated.resources.views
import com.megaplayer.shared.generated.resources.volume
import com.megaplayer.shared.generated.resources.yes
import com.megaplayer.shared.generated.resources.youtube_music
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.settings.displayNames
import com.megaplayer.shared.state.GlobalYouTubeRepository
import com.megaplayer.shared.ui.components.GroupSheetContent
import com.megaplayer.shared.ui.components.SheetButtons
import com.megaplayer.shared.ui.components.SheetCard
import com.megaplayer.shared.ui.components.SheetLabel
import com.megaplayer.shared.ui.components.images.AsyncImage
import com.megaplayer.shared.ui.components.loadingShimmer
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.screens.statisticsDuration
import com.megaplayer.shared.ui.statistics.StatisticsFormatter
import com.megaplayer.shared.ui.theme.currentAppLocaleList
import com.megaplayer.shared.ui.utils.rememberFileSizeFormatter
import com.megaplayer.shared.utils.formatDuration
import com.megaplayer.shared.utils.formatLoudness
import com.megaplayer.shared.utils.parseAudienceCount
import com.megaplayer.shared.youtube.playback.PlaybackResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun SongDetailsContent(
    song: SongItem?,
    database: MusicDatabase,
    playbackResource: PlaybackResource? = null,
    volume: Float? = null,
    durationMs: Long? = null,
    modifier: Modifier = Modifier,
    onShare: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    if (song == null) {
        Text(stringResource(Res.string.no_song_selected), modifier = modifier.padding(24.dp))
        return
    }
    key(song.id) {
        val formatFileSize = rememberFileSizeFormatter()
        val languageTag = currentAppLocaleList()[0].toLanguageTag()
        val numbers = remember(languageTag) { StatisticsFormatter(languageTag) }
        val runtimeResource = playbackResource?.takeIf { it.videoId == song.id }
        val localSong by remember(database, song.id) { database.dao().song(song.id) }.collectAsState(initial = null)
        val listeningStats by remember(database, song.id) { database.dao().songListeningTotals(song.id) }.collectAsState(initial = null)
        var playerInformation by remember { mutableStateOf<SongPlayerInformation?>(null) }
        var watchInformation by remember { mutableStateOf<SongWatchInformation?>(null) }
        var playerInformationLoading by remember { mutableStateOf(!song.isLocal) }
        var watchInformationLoading by remember { mutableStateOf(!song.isLocal) }
        var votes by remember { mutableStateOf<VideoVotes?>(null) }
        var votesLoading by remember { mutableStateOf(!song.isLocal) }
        LaunchedEffect(song.id) {
            if (!song.isLocal) {
                try {
                    playerInformation = GlobalYouTubeRepository.instance.getSongPlayerInformation(song.id)
                } finally {
                    playerInformationLoading = false
                }
            }
        }
        LaunchedEffect(song.id) {
            if (!song.isLocal) {
                try {
                    votes = ReturnYouTubeDislike.votes(song.id)
                } finally {
                    votesLoading = false
                }
            }
        }
        LaunchedEffect(song.id, languageTag) {
            if (!song.isLocal) {
                watchInformationLoading = true
                try {
                    watchInformation = GlobalYouTubeRepository.instance.getSongWatchInformation(song.id, languageTag)
                } finally {
                    watchInformationLoading = false
                }
            }
        }
        val storedSong = localSong?.song
        val storedFormat = localSong?.format
        val title = storedSong?.customTitle ?: storedSong?.title ?: song.title
        val artistText =
            storedSong?.customArtist?.takeIf(String::isNotBlank)
                ?: localSong
                    ?.orderedArtists
                    ?.joinToString(", ") { it.name }
                    ?.takeIf { it.isNotBlank() }
                ?: song.artists.displayNames()
        val albumText = storedSong?.albumName ?: localSong?.album?.title ?: song.album?.name
        val duration = storedSong?.duration?.takeIf { it >= 0 }?.toLong() ?: song.duration
        val durationText = (durationMs ?: duration?.times(1000))?.takeIf { it > 0 }?.let(::formatDuration)
        val thumbnail = storedSong?.thumbnailUrl ?: song.thumbnail
        val isExplicit = storedSong?.explicit ?: song.isExplicit
        val fileSize = runtimeResource?.contentLengthBytes ?: storedFormat?.contentLength?.takeIf { it > 0L }
        val loudnessDb = runtimeResource?.loudnessDb ?: storedFormat?.loudnessDb
        val details =
            buildList {
                title.takeIf { it.isNotBlank() }?.let { add(stringResource(Res.string.title) to it) }
                artistText.takeIf { it.isNotBlank() }?.let { add(stringResource(Res.string.artist) to it) }
                albumText?.takeIf { it.isNotBlank() }?.let { add(stringResource(Res.string.album) to it) }
                durationText?.let { add(stringResource(Res.string.duration) to it) }
                add(stringResource(Res.string.media_id) to song.id)
                add(stringResource(Res.string.explicit) to stringResource(if (isExplicit) Res.string.yes else Res.string.no))
                add(
                    stringResource(Res.string.source) to
                        if (song.isLocal) {
                            stringResource(Res.string.local_file)
                        } else {
                            runtimeResource?.let { streamSource(it) }
                                ?: stringResource(Res.string.youtube_music)
                        },
                )
                runtimeResource?.clientName?.takeIf { it.isNotBlank() && it != "unknown" }?.let {
                    add(
                        stringResource(Res.string.client) to it,
                    )
                }
                runtimeResource?.profileId?.takeIf { it.isNotBlank() && it != "unknown" }?.let {
                    add(
                        stringResource(Res.string.profile) to it,
                    )
                }
                (runtimeResource?.itag ?: storedFormat?.itag)?.let { add(stringResource(Res.string.itag) to it.toString()) }
                (runtimeResource?.mimeType ?: storedFormat?.mimeType)?.takeIf { it.isNotBlank() }?.let {
                    add(stringResource(Res.string.mime_type) to it)
                }
                (runtimeResource?.codecs ?: storedFormat?.codecs)?.takeIf { it.isNotBlank() }?.let {
                    add(stringResource(Res.string.codecs) to it)
                }
                (runtimeResource?.bitrate ?: storedFormat?.bitrate)?.takeIf { it > 0 }?.let {
                    add(stringResource(Res.string.bitrate) to stringResource(Res.string.bitrate_value, it / 1000))
                }
                (runtimeResource?.sampleRate ?: storedFormat?.sampleRate)?.takeIf { it > 0 }?.let {
                    add(stringResource(Res.string.sample_rate) to stringResource(Res.string.sample_rate_value, it))
                }
                loudnessDb?.let {
                    add(
                        stringResource(Res.string.loudness) to stringResource(Res.string.loudness_value, formatLoudness(it)),
                    )
                }
                if (runtimeResource != null && volume != null) {
                    add(
                        stringResource(Res.string.volume) to
                            "${numbers.number(
                                (volume * 100).roundToInt().coerceIn(0, 100).toLong(),
                            )}${stringResource(Res.string.percent_symbol)}",
                    )
                }
                fileSize?.takeIf { it > 0 }?.let { add(stringResource(Res.string.file_size) to formatFileSize(it)) }
                add(
                    stringResource(Res.string.detail_in_library) to
                        stringResource(
                            if (storedSong?.inLibrary != null || song.libraryAddToken != null ||
                                song.libraryRemoveToken != null
                            ) {
                                Res.string.yes
                            } else {
                                Res.string.no
                            },
                        ),
                )
                song.libraryAddToken?.let {
                    add(stringResource(Res.string.detail_add_token) to stringResource(Res.string.detail_available))
                }
                song.libraryRemoveToken?.let {
                    add(stringResource(Res.string.detail_remove_token) to stringResource(Res.string.detail_available))
                }
                runtimeResource?.let { resource ->
                    if (resource.videoWidth != null && resource.videoHeight != null) {
                        add(stringResource(Res.string.video_stats_resolution) to "${resource.videoWidth} × ${resource.videoHeight}")
                    }
                    resource.videoCodecs?.takeIf { it.isNotBlank() }?.let { add(stringResource(Res.string.video_stats_video_codec) to it) }
                }
            }

        val statistics =
            if (listeningStats?.playCount == 0) {
                emptyList()
            } else {
                listOf(
                    stringResource(Res.string.total_listening) to
                        listeningStats?.let {
                            pluralStringResource(Res.plurals.listening_times, it.playCount, numbers.number(it.playCount.toLong()))
                        },
                    stringResource(Res.string.total_time_listening) to listeningStats?.let { statisticsDuration(it.playTimeMs) },
                )
            }
        val information =
            buildList {
                fun addValue(
                    label: String?,
                    value: String?,
                    loading: Boolean,
                ) {
                    if (!value.isNullOrBlank() || loading) add(label to value?.takeIf { it.isNotBlank() })
                }
                val subscribers = parseAudienceCount(watchInformation?.subscriberCount)
                addValue(
                    stringResource(Res.string.subscribers).takeUnless { subscribers?.isCountOnly == false },
                    subscribers?.text,
                    watchInformationLoading,
                )
                addValue(
                    stringResource(Res.string.views),
                    (watchInformation?.viewCount ?: playerInformation?.viewCount)?.let(numbers::number),
                    playerInformationLoading || watchInformationLoading,
                )
                addValue(
                    stringResource(Res.string.likes),
                    (watchInformation?.likeCount ?: votes?.likes)?.let(numbers::number),
                    watchInformationLoading || votesLoading,
                )
                addValue(stringResource(Res.string.dislikes), votes?.dislikes?.let(numbers::number), votesLoading)
                addValue(stringResource(Res.string.upload_date), watchInformation?.uploadDate, watchInformationLoading)
                addValue(
                    stringResource(Res.string.artist),
                    watchInformation?.artist ?: playerInformation?.artist ?: artistText.takeIf { it.isNotBlank() },
                    playerInformationLoading || watchInformationLoading,
                )
                addValue(stringResource(Res.string.description), watchInformation?.description, watchInformationLoading)
            }
        val sections =
            listOf(
                Pair(stringResource(Res.string.statistics), statistics),
                Pair(stringResource(Res.string.details), details),
                Pair(stringResource(Res.string.about), information),
            ).filter { it.second.isNotEmpty() }
        SelectionContainer {
            GroupSheetContent(
                title = title,
                modifier = modifier,
                supportingText = artistText,
                leading = { SongDetailsThumbnail(thumbnail) },
                onBack = onBack,
            ) {
                sections.forEach { (sectionTitle, rows) ->
                    SheetLabel(sectionTitle)
                    SongDetailsSection(rows)
                }
                onShare?.let { SheetButtons(stringResource(Res.string.share), it, confirmIcon = MegaPlayerIcons.Outlined.Share) }
            }
        }
    }
}

@Composable
private fun SongDetailsThumbnail(url: String?) {
    Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (url != null) {
            AsyncImage(url = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun SongDetailsSection(rows: List<Pair<String?, String?>>) {
    SheetCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { (label, value) ->
                Column(Modifier.fillMaxWidth()) {
                    if (label != null) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (value == null) {
                        Box(
                            Modifier
                                .padding(top = 4.dp)
                                .width(120.dp)
                                .height(16.dp)
                                .loadingShimmer()
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(4.dp)),
                        )
                    } else {
                        Text(value, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun streamSource(resource: PlaybackResource): String =
    when {
        resource.profileId == "cached-audio" -> stringResource(Res.string.cached_audio)
        resource.url.startsWith("file:") -> stringResource(Res.string.local_file)
        else -> stringResource(Res.string.youtube_music)
    }
