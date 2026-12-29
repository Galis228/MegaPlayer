package com.megaplayer.android.playback

import android.content.Context
import android.util.LruCache
import androidx.annotation.StringRes
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.megaplayer.android.R
import com.megaplayer.android.viewmodels.loadOrderedCachedSongs
import com.megaplayer.shared.api.PlaylistPage
import com.megaplayer.shared.api.YouTubeRepository
import com.megaplayer.shared.auth.hasSupportedYouTubeAuthCookie
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.db.daos.matchesNormalizedMetadata
import com.megaplayer.shared.db.entities.CachedAudioEntity
import com.megaplayer.shared.db.entities.KIND_DOWNLOAD
import com.megaplayer.shared.db.entities.Playlist
import com.megaplayer.shared.db.entities.toSongItem
import com.megaplayer.shared.db.refreshHistoryPlaylist
import com.megaplayer.shared.model.AlbumItem
import com.megaplayer.shared.model.AlbumTiny
import com.megaplayer.shared.model.ArtistItem
import com.megaplayer.shared.model.ArtistTiny
import com.megaplayer.shared.model.BuiltinPlaylist
import com.megaplayer.shared.model.MUSIC_VIDEO_TYPE_UNSPECIFIED_VIDEO
import com.megaplayer.shared.model.PlaylistItem
import com.megaplayer.shared.model.SearchFilter
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.model.isNonMusicalVideo
import com.megaplayer.shared.model.isVideoType
import com.megaplayer.shared.model.matchesSongQuery
import com.megaplayer.shared.playback.MusicQueueEntry
import com.megaplayer.shared.playback.fromPlaylist
import com.megaplayer.shared.playback.queuePlaylist
import com.megaplayer.shared.playback.spreadShuffled
import com.megaplayer.shared.settings.BlockedContent
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.displayName
import com.megaplayer.shared.settings.displayNames
import com.megaplayer.shared.settings.displayTitle
import com.megaplayer.shared.state.GlobalYouTubeRepository
import com.megaplayer.shared.state.SongLikeState
import com.megaplayer.shared.state.SongMetadataState
import com.megaplayer.shared.utils.normalizeForSearch
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

internal object MediaSessionIds {
    private const val SONG_PREFIX = "auto:song:"
    private const val QUEUE_SONG_PREFIX = "auto:queue:"

    data class QueueSong(
        val entryKey: Long,
        val songId: String,
    )

    fun song(id: String): String = SONG_PREFIX + encode(id)

    fun queueSong(
        entryKey: Long,
        songId: String,
    ): String = "$QUEUE_SONG_PREFIX$entryKey:${encode(songId)}"

    fun songId(mediaId: String): String? {
        if (!mediaId.startsWith(SONG_PREFIX)) return null
        return decode(mediaId.removePrefix(SONG_PREFIX))
    }

    fun queueSong(mediaId: String): QueueSong? {
        if (!mediaId.startsWith(QUEUE_SONG_PREFIX)) return null
        val parts = mediaId.removePrefix(QUEUE_SONG_PREFIX).split(':', limit = 2)
        val entryKey = parts.getOrNull(0)?.toLongOrNull()?.takeIf { it >= 0 } ?: return null
        val songId = parts.getOrNull(1)?.let(::decode)?.takeIf(String::isNotEmpty) ?: return null
        return QueueSong(entryKey, songId)
    }

    private fun encode(value: String): String =
        Base64
            .getUrlEncoder()
            .withoutPadding()
            .encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun decode(value: String): String? =
        runCatching { String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8) }.getOrNull()
}

internal fun mediaSessionQueueIndex(
    mediaId: String,
    entries: List<MusicQueueEntry>,
): Int? {
    val queued = MediaSessionIds.queueSong(mediaId) ?: return null
    return entries.indexOfFirst { it.key == queued.entryKey && it.song.id == queued.songId }.takeIf { it >= 0 }
}

internal fun List<SongItem>.withPlaylistTitle(title: String?): List<SongItem> =
    if (title.isNullOrBlank()) this else map { it.fromPlaylist(queuePlaylist(it.queuePlaylist?.id, title)) }

internal data class VoiceQueue(
    val songs: List<SongItem>,
    val playlistPage: PlaylistPage? = null,
)

internal class MediaSessionLibrary(
    private val context: Context,
    private val database: MusicDatabase,
    private val cachedSongIds: suspend (Set<String>) -> Set<String>,
    private val repository: YouTubeRepository = GlobalYouTubeRepository.instance,
    private val isNetworkConnected: () -> Boolean = { PlaybackNetworkStateStore.current.connected },
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private enum class VoiceCollection(
        @StringRes val title: Int,
    ) {
        LIKED(R.string.liked_songs),
        DOWNLOADED(R.string.downloads),
        TOP(R.string.my_top_100),
        CACHED(R.string.cached_playlist),
        UPLOADED(R.string.uploaded_playlist_name),
        PODCASTS(R.string.podcasts),
    }

    private data class LikeSource(
        val likes: List<SongItem>,
        val account: String,
        val signedOut: Boolean,
    )

    private data class CachedSearch(
        val songs: List<SongItem>,
        val cachedAtMs: Long,
        val remoteSucceeded: Boolean,
        val generation: Long,
    )

    private val mediaItems = LruCache<String, MediaItem>(MAX_CACHED_ITEMS)
    private val searchCacheLock = Any()
    private var searchGeneration = 0L
    private val searchResults = ConcurrentHashMap<String, CachedSearch>()
    private val signedOutLocalLibrary: Boolean
        get() = Settings.shared.dataSyncId.isBlank() && !hasSupportedYouTubeAuthCookie(Settings.shared.innerTubeCookie)
    private var cachedLikeSource = currentLikeSource()
    private var cachedIdentity = currentIdentity()

    private fun currentLikeSource() =
        LikeSource(
            SongLikeState.likedSongsFlow.value,
            Settings.shared.likedSongsOrderAccount,
            signedOutLocalLibrary,
        )

    private fun currentIdentity() =
        listOf(Settings.shared.dataSyncId, Settings.shared.innerTubeCookie, Settings.shared.contentLanguage, Settings.shared.contentCountry)

    /** Drops cached songs and searches that belong to another account, language or set of likes. */
    private fun invalidateStaleCaches() {
        val identity = currentIdentity()
        if (cachedIdentity != identity) {
            cachedIdentity = identity
            mediaItems.evictAll()
            invalidateSearchResults()
        }
        val source = currentLikeSource()
        if (cachedLikeSource != source) {
            cachedLikeSource = source
            invalidateSearchResults()
        }
    }

    private fun invalidateSearchResults() {
        synchronized(searchCacheLock) {
            searchGeneration += 1
            searchResults.clear()
        }
    }

    suspend fun searchSongs(
        query: String,
        album: String = "",
        artist: String = "",
    ): List<SongItem> {
        invalidateStaleCaches()
        val trimmed = query.trim()
        val key = trimmed.lowercase()
        if (key.isBlank()) return emptyList()
        val normalized = trimmed.normalizeForSearch().trim()
        if (normalized.isEmpty()) return emptyList()
        val connected = isNetworkConnected()
        val (generation, cached) =
            synchronized(searchCacheLock) {
                val current = searchGeneration
                current to
                    searchResults[key]?.takeIf {
                        it.generation == current &&
                            nowMs() - it.cachedAtMs < SEARCH_CACHE_TTL_MS &&
                            (!connected || it.remoteSucceeded)
                    }
            }
        cached?.let { return rankExactMatches(trimmed, playableSongs(filterSongs(it.songs)), album, artist) }

        val (songs, cachedCandidates, remoteSucceeded) =
            coroutineScope {
                val local =
                    async(Dispatchers.Default) {
                        val dao = database.dao()
                        val exactTitleIds = ArrayList<String>(SEARCH_LIMIT)
                        val titleIds = ArrayList<String>(SEARCH_LIMIT)
                        val metadataIds = ArrayList<String>(SEARCH_LIMIT)
                        for (row in dao.librarySongSearchRows()) {
                            val normalizedTitle = row.title.normalizeForSearch()
                            val normalizedCustomTitle = row.customTitle?.normalizeForSearch()
                            when {
                                normalizedTitle == normalized || normalizedCustomTitle == normalized -> {
                                    if (exactTitleIds.size < SEARCH_LIMIT) exactTitleIds.add(row.id)
                                }

                                normalizedTitle.contains(normalized) || normalizedCustomTitle?.contains(normalized) == true -> {
                                    if (exactTitleIds.size + titleIds.size < SEARCH_LIMIT) titleIds.add(row.id)
                                }

                                exactTitleIds.size + titleIds.size + metadataIds.size < SEARCH_LIMIT &&
                                    row.matchesNormalizedMetadata(normalized) -> {
                                    metadataIds.add(row.id)
                                }
                            }
                            if (exactTitleIds.size >= SEARCH_LIMIT) break
                        }
                        val matchedIds = (exactTitleIds + titleIds + metadataIds).take(SEARCH_LIMIT)
                        val searchSongs =
                            if (matchedIds.isEmpty()) {
                                emptyList()
                            } else {
                                val byId = dao.getSongsByIds(matchedIds).associateBy { it.id }
                                matchedIds.mapNotNull { byId[it]?.toSongItem() }
                            }
                        val matchingCustom =
                            dao
                                .customMetadataCandidates()
                                .first()
                                .groupBy { it.id }
                                .mapNotNull { (id, rows) ->
                                    val candidate = rows.first()
                                    val item =
                                        SongItem(
                                            id = id,
                                            title = candidate.title,
                                            thumbnail = null,
                                            artists =
                                                rows.mapNotNull { r ->
                                                    r.artistName?.let { ArtistTiny(null, it) }
                                                },
                                            album = candidate.albumName?.let { AlbumTiny(null, it) },
                                            customTitle = candidate.customTitle,
                                            customArtist = candidate.customArtist,
                                        )
                                    val title = item.customTitle?.takeIf(String::isNotBlank) ?: item.title
                                    val artists = item.artists.map { it.name } + listOfNotNull(item.customArtist)
                                    val displayedArtistNames =
                                        item.customArtist?.takeIf(String::isNotBlank)?.let(::listOf)
                                            ?: item.artists.map { it.name }
                                    val exactTitleMatch =
                                        VoiceSearchMatcher.exactNameMatch(title, trimmed) ||
                                            VoiceSearchMatcher.exactNameMatch(item.title, trimmed)
                                    val exactArtistMatch =
                                        artists.any { VoiceSearchMatcher.exactNameMatch(it, trimmed) } ||
                                            item.artists.any {
                                                VoiceSearchMatcher.exactNameMatch(it.displayName, trimmed)
                                            }
                                    val fuzzyArtistMatch =
                                        item.customArtist?.let { VoiceSearchMatcher.artistMatchesQuery(it, trimmed) } == true ||
                                            item.artists.any { VoiceSearchMatcher.artistMatchesQuery(it.name, trimmed) }
                                    val compoundMatch =
                                        listOf(title, item.title).any {
                                            VoiceSearchMatcher.matchesExactTitleAndArtist(trimmed, it, artists)
                                        }
                                    val strongTitleScore =
                                        listOf(title, item.title)
                                            .distinct()
                                            .maxOfOrNull {
                                                VoiceSearchMatcher.score(trimmed, it, displayedArtistNames, stripBrackets = true)
                                            } ?: 0.0
                                    val matched =
                                        compoundMatch ||
                                            item.matchesSongQuery(trimmed) ||
                                            exactTitleMatch ||
                                            exactArtistMatch ||
                                            fuzzyArtistMatch ||
                                            strongTitleMatch(trimmed, title, artists) ||
                                            strongTitleScore >= VoiceSearchMatcher.STRONG_MATCH_THRESHOLD
                                    id
                                        .takeIf { matched }
                                        ?.let {
                                            Triple(
                                                it,
                                                when {
                                                    compoundMatch -> 2
                                                    exactTitleMatch -> 3
                                                    exactArtistMatch -> 1
                                                    else -> 0
                                                },
                                                strongTitleScore,
                                            )
                                        }
                                }
                        val exactTitleCustomIds = matchingCustom.filter { it.second == 3 }.map { it.first }
                        val compoundCustomIds = matchingCustom.filter { it.second == 2 }.map { it.first }
                        val exactArtistCustomIds = matchingCustom.filter { it.second == 1 }.map { it.first }
                        val strongCustomIds =
                            matchingCustom
                                .filter { it.second == 0 && it.third >= VoiceSearchMatcher.STRONG_MATCH_THRESHOLD }
                                .sortedByDescending { it.third }
                                .map { it.first }
                        val strongIdSet = strongCustomIds.toSet()
                        val otherCustomIds =
                            matchingCustom.filter { it.second == 0 && it.first !in strongIdSet }.map { it.first }
                        val rawCustomCandidates = mutableListOf<SongItem>()
                        val rawCustomCandidateIds = hashSetOf<String>()
                        val songsCustomMetadata =
                            buildList {
                                suspend fun resolvePlayable(
                                    ids: List<String>,
                                    limit: Int,
                                ): List<SongItem> {
                                    if (ids.isEmpty()) return emptyList()
                                    val result = mutableListOf<SongItem>()
                                    for (chunk in ids.chunked(SEARCH_LIMIT)) {
                                        val songsById = dao.getSongsByIds(chunk).associateBy { it.id }
                                        val filtered = filterSongs(chunk.mapNotNull { songsById[it]?.toSongItem() })
                                        filtered.forEach { song ->
                                            if (rawCustomCandidateIds.add(song.id)) rawCustomCandidates += song
                                        }
                                        if (result.size < limit && size < SEARCH_LIMIT) {
                                            result +=
                                                playableSongs(filtered)
                                                    .take((limit - result.size).coerceAtMost(SEARCH_LIMIT - size))
                                        }
                                    }
                                    return result
                                }

                                val playableTitles = resolvePlayable(exactTitleCustomIds, SEARCH_LIMIT - size)
                                val playableCompounds = resolvePlayable(compoundCustomIds, SEARCH_LIMIT - size)
                                val playableStrong = resolvePlayable(strongCustomIds, SEARCH_LIMIT - size)
                                val compoundReserve = if (playableCompounds.isEmpty()) 0 else 1
                                val strongReserve = if (playableStrong.isEmpty()) 0 else 1
                                val titleSlots =
                                    if (exactArtistCustomIds.isEmpty()) {
                                        (SEARCH_LIMIT - compoundReserve - strongReserve).coerceAtLeast(1)
                                    } else {
                                        (SEARCH_LIMIT - exactArtistCustomIds.size - compoundReserve - strongReserve).coerceAtLeast(1)
                                    }
                                addAll(playableTitles.take(titleSlots))
                                addAll(playableCompounds.take(compoundReserve))
                                addAll(playableStrong.take(strongReserve))
                                addAll(resolvePlayable(exactArtistCustomIds, SEARCH_LIMIT - size))
                                addAll(playableTitles.drop(titleSlots).take((SEARCH_LIMIT - size).coerceAtLeast(0)))
                                addAll(playableCompounds.drop(compoundReserve).take((SEARCH_LIMIT - size).coerceAtLeast(0)))
                                addAll(playableStrong.drop(strongReserve).take((SEARCH_LIMIT - size).coerceAtLeast(0)))
                                addAll(resolvePlayable(otherCustomIds, SEARCH_LIMIT - size))
                            }
                        val likedSource = likedSongs()
                        val storedLikedById =
                            dao
                                .getSongsByIds(likedSource.map { it.id })
                                .associateBy { it.id }
                        val likedExplicitIds = likedSource.filter { it.isExplicit }.mapTo(hashSetOf()) { it.id }
                        val likedSongs =
                            likedSource
                                .map { song ->
                                    storedLikedById[song.id]
                                        ?.toSongItem()
                                        ?.let { stored ->
                                            val storedDuration = stored.duration?.takeIf { it > 0L }
                                            val likedDuration = song.duration?.takeIf { it > 0L }
                                            SongMetadataState.apply(
                                                stored.copy(
                                                    duration = storedDuration ?: likedDuration,
                                                    isExplicit = stored.isExplicit || song.isExplicit,
                                                    isUnavailable = song.isUnavailable,
                                                    musicVideoType = song.musicVideoType ?: stored.musicVideoType,
                                                ),
                                            )
                                        }
                                        ?: SongMetadataState.apply(song)
                                }.filter { song ->
                                    val exactMatch =
                                        song.matchesSongQuery(trimmed) ||
                                            VoiceSearchMatcher.exactNameMatch(song.title, trimmed) ||
                                            song.customArtist?.let { VoiceSearchMatcher.exactNameMatch(it, trimmed) } == true
                                    val fuzzyAliasMatch =
                                        song.customArtist?.let { VoiceSearchMatcher.artistMatchesQuery(it, trimmed) } == true
                                    val fuzzyArtistMatch =
                                        (song.artists + song.canonicalArtists.orEmpty())
                                            .any { VoiceSearchMatcher.artistMatchesQuery(it.name, trimmed) }
                                    exactMatch ||
                                        fuzzyAliasMatch ||
                                        fuzzyArtistMatch ||
                                        strongTitleMatch(trimmed, song.title, song.artists.map { it.name })
                                }
                        val localSongs =
                            songsCustomMetadata.map { song ->
                                if (song.id in likedExplicitIds && !song.isExplicit) song.copy(isExplicit = true) else song
                            } + likedSongs + searchSongs
                        val localMerged = mergeDuplicateSongMetadata(localSongs)
                        filterSongs(localMerged).distinctBy { it.id } to (rawCustomCandidates to localMerged)
                    }
                val remote =
                    async {
                        if (!connected) return@async null
                        repository.searchFiltered(trimmed, SearchFilter.SONG, applyContentFilters = false)
                    }
                val page = remote.await()
                val (localFiltered, customCacheData) = local.await()
                val (rawCustomCandidates, localMerged) = customCacheData
                val combinedSongs = localFiltered + page?.items.orEmpty().filterIsInstance<SongItem>()
                val combinedCandidates =
                    filterSongs(mergeDuplicateSongMetadata(combinedSongs + localMerged + rawCustomCandidates))
                        .distinctBy { it.id }
                val combined = rankExactMatches(query.trim(), playableSongs(combinedCandidates), album, artist)
                Triple(combined, combinedCandidates, page?.onlineSearchFailed == false)
            }
        songs.forEach { song(it) }
        synchronized(searchCacheLock) {
            if (searchGeneration == generation) {
                if (searchResults.size >= MAX_CACHED_SEARCHES) {
                    searchResults.keys.firstOrNull()?.let(searchResults::remove)
                }
                searchResults[key] = CachedSearch(cachedCandidates, nowMs(), remoteSucceeded, generation)
            }
        }
        return songs
    }

    private fun cachedSearchCandidates(query: String): List<SongItem> {
        val key = query.trim().lowercase()
        if (key.isBlank()) return emptyList()
        return synchronized(searchCacheLock) {
            val current = searchGeneration
            searchResults[key]
                ?.takeIf {
                    it.generation == current && nowMs() - it.cachedAtMs < SEARCH_CACHE_TTL_MS
                }?.songs
                .orEmpty()
        }
    }

    suspend fun resolveSong(mediaItem: MediaItem): SongItem? {
        invalidateStaleCaches()
        val query = mediaItem.requestMetadata.searchQuery?.takeIf { it.isNotBlank() }
        if (query != null) {
            val request = voiceSearchRequest(query, mediaItem.requestMetadata.extras)
            val album = request.album.takeIf { request.focus == VoiceSearchFocus.SONG }.orEmpty()
            val artist = request.artist.takeIf { request.focus == VoiceSearchFocus.SONG }.orEmpty()
            return request.bestMatch(searchSongs(query, album, artist))
        }
        return resolveSong(mediaItem.mediaId)
    }

    suspend fun resolveVoiceSearch(request: VoiceSearchRequest): VoiceQueue {
        if (request.matchQuery.isBlank()) {
            return database
                .dao()
                .songsByNameAsc()
                .first()
                .map { it.toSongItem() }
                .let(::filterSongs)
                .spreadShuffled()
                .let(::VoiceQueue)
        }
        if (request.focus == VoiceSearchFocus.ANY || request.focus == VoiceSearchFocus.PLAYLIST) {
            val collections =
                VoiceCollection.entries.map { PlaylistItem(it.name, context.getString(it.title), null) }
            request.bestMatch(collections)?.let { collection ->
                val songs =
                    voiceCollectionSongs(VoiceCollection.valueOf(collection.id)).withPlaylistTitle(collection.title)
                if (songs.isNotEmpty()) return VoiceQueue(songs)
            }
            val playlists = database.dao().playlistsByNameAsc().first()
            val match =
                request.bestMatch(
                    playlists.flatMap { playlist ->
                        val builtinTitle = storedBuiltinPlaylist(playlist)?.let { getString(it.title) }
                        listOfNotNull(playlist.title, builtinTitle).distinct().map { PlaylistItem(playlist.id, it, playlist.thumbnailUrl) }
                    },
                )
            val local = playlists.firstOrNull { it.id == match?.id }
            if (local != null) {
                if (!local.playlist.isLocal && local.playlist.browseId != null) {
                    val queue = remoteVoicePlaylist(local.playlist.browseId!!, match?.title)
                    if (queue.songs.isNotEmpty()) return queue
                }
                val songs =
                    if (local.playlist.isLocal || local.playlist.browseId == null) {
                        database.refreshHistoryPlaylist(local.id)
                        database
                            .dao()
                            .playlistSongs(local.id)
                            .first()
                            .map { it.song.toSongItem() }
                    } else {
                        emptyList()
                    }.let(::filterSongs)
                if (songs.isNotEmpty()) return VoiceQueue(songs.fromPlaylist(local.id, match?.title))
            }
        }
        var voiceSongs: List<SongItem> = emptyList()
        var artistQuery = false
        if (request.focus == VoiceSearchFocus.SONG || request.focus == VoiceSearchFocus.ANY) {
            val localSongs =
                database
                    .dao()
                    .songsByNameAsc()
                    .first()
                    .map { it.toSongItem() }
                    .let(::filterSongs)
            if (request.focus == VoiceSearchFocus.SONG) {
                request
                    .bestMatch(localSongs)
                    ?.takeIf { song ->
                        VoiceSearchMatcher.score(request.matchQuery, song.title, stripBrackets = true) == 1.0 &&
                            (
                                request.artist.isBlank() ||
                                    song.artists.any { VoiceSearchMatcher.exactNameMatch(it.name, request.artist) }
                            )
                    }?.let { return VoiceQueue(listOf(it)) }
            }
            val albumConstraint = request.album.takeIf { request.focus == VoiceSearchFocus.SONG }.orEmpty()
            val artistConstraint = request.artist.takeIf { request.focus == VoiceSearchFocus.SONG }.orEmpty()
            val searchedSongs =
                if (request.matchQuery.isNotBlank() && request.matchQuery != request.searchQuery) {
                    coroutineScope {
                        val byQuery = async { searchSongs(request.searchQuery, albumConstraint, artistConstraint) }
                        val byTitle = async { searchSongs(request.matchQuery, albumConstraint, artistConstraint) }
                        (byQuery.await() + byTitle.await()).distinctBy { it.id }
                    }
                } else {
                    searchSongs(request.searchQuery, albumConstraint, artistConstraint)
                }
            voiceSongs = filterSongs(mergeDuplicateSongMetadata(localSongs + searchedSongs)).distinctBy { it.id }
            val playableVoiceSongs = playableSongs(voiceSongs)
            val hasExactTitle =
                playableVoiceSongs.any {
                    VoiceSearchMatcher.exactNameMatch(it.title, request.searchQuery) ||
                        it.canonicalTitle?.let { canonicalTitle ->
                            VoiceSearchMatcher.exactNameMatch(canonicalTitle, request.searchQuery)
                        } == true
                }
            if (request.focus == VoiceSearchFocus.ANY) {
                val relevant =
                    mergeDuplicateSongMetadata(
                        localSongs.filter {
                            it.matchesSongQuery(request.searchQuery) ||
                                (it.artists + it.canonicalArtists.orEmpty()).any { a ->
                                    matchesArtistName(a.name, a.displayName, request.searchQuery)
                                }
                        } + searchedSongs,
                    ).distinctBy { it.id }
                val exactCustomArtistMatch =
                    relevant.any { song ->
                        song.customArtist?.let {
                            VoiceSearchMatcher.exactNameMatch(it, request.searchQuery)
                        } == true
                    }
                val exactArtistNameOrAliasMatch =
                    relevant.any { song ->
                        (song.artists + song.canonicalArtists.orEmpty()).any { artist ->
                            matchesArtistName(artist.name, artist.displayName, request.searchQuery)
                        }
                    }
                artistQuery =
                    !hasExactTitle &&
                    (
                        exactCustomArtistMatch ||
                            exactArtistNameOrAliasMatch ||
                            VoiceSearchMatcher.looksLikeArtistQuery(request.searchQuery, relevant)
                    )
            }
            if (!artistQuery) {
                request.bestMatch(playableSongs(voiceSongs))?.let { return VoiceQueue(listOf(it)) }
            }
            if (request.focus == VoiceSearchFocus.SONG) return VoiceQueue(emptyList())
        }
        var exactArtist: ArtistItem? = null
        var exactLibraryArtist: ArtistItem? = null
        if (request.focus == VoiceSearchFocus.ARTIST || request.focus == VoiceSearchFocus.ANY) {
            val blockedArtistIds = BlockedContent.artistIds()
            val artists =
                database
                    .dao()
                    .artistsByNameAsc(includeBookmarked = true)
                    .first()
                    .filterNot { it.id.isNotBlank() && it.id in blockedArtistIds }
                    .map { ArtistItem(it.id, it.title, it.thumbnailUrl) }
            exactLibraryArtist =
                artists.firstOrNull { matchesArtistName(it.title, it.displayTitle, request.searchQuery) }
            if (request.focus == VoiceSearchFocus.ARTIST) {
                exactLibraryArtist
                    ?.let { artistSongs(it.id) }
                    ?.takeIf { hasPlayableSongs(it) }
                    ?.let { return VoiceQueue(it) }
                voiceSongs = searchSongs(request.searchQuery)
            }
            val exactArtistSongs =
                (voiceSongs + cachedSearchCandidates(request.searchQuery))
                    .distinctBy { it.id }
            exactArtist = exactVoiceArtist(exactArtistSongs, request.searchQuery)
            val playableExactArtist = exactVoiceArtist(playableSongs(voiceSongs), request.searchQuery)
            val localArtist =
                exactArtist
                    ?: exactLibraryArtist
                    ?: request.bestMatch(artists)
            if (artistQuery || request.focus == VoiceSearchFocus.ARTIST) {
                val exactCustomArtistSongs =
                    voiceSongs.filter { song ->
                        song.customArtist?.let {
                            VoiceSearchMatcher.exactNameMatch(it, request.searchQuery)
                        } == true
                    }
                if (hasPlayableSongs(exactCustomArtistSongs)) return VoiceQueue(exactCustomArtistSongs)
            }
            if (request.focus != VoiceSearchFocus.ARTIST && exactArtist == null && exactLibraryArtist == null) {
                val exactNameSongs = artistSongsFromVoiceResults(voiceSongs, request.searchQuery)
                if (hasPlayableSongs(exactNameSongs)) return VoiceQueue(exactNameSongs)
            }
            val artistCandidates = listOfNotNull(localArtist, exactArtist, exactLibraryArtist).distinctBy { it.id }
            artistCandidates.forEach { artist ->
                val songs = artistSongs(artist.id)
                if (hasPlayableSongs(songs)) return VoiceQueue(songs)
            }
            if ((artistQuery || request.focus == VoiceSearchFocus.ARTIST) && !isNetworkConnected()) {
                val fallbackArtist = playableExactArtist ?: exactArtist ?: exactLibraryArtist
                val songs = artistSongsFromVoiceResults(voiceSongs, request.searchQuery, fallbackArtist)
                if (hasPlayableSongs(songs)) return VoiceQueue(songs)
                val fuzzySongs = fuzzyArtistSongs(voiceSongs, request.searchQuery) { listOfNotNull(it.customArtist) }
                if (fuzzySongs.isNotEmpty()) return VoiceQueue(fuzzySongs)
                if (exactArtist == null && exactLibraryArtist == null) {
                    val canonicalArtistSongs = fuzzyCanonicalArtistSongs(voiceSongs, request.searchQuery)
                    if (canonicalArtistSongs.isNotEmpty()) return VoiceQueue(canonicalArtistSongs)
                }
            }
        }
        val online = isNetworkConnected()
        val fuzzyArtistOnly = artistQuery && exactArtist == null && exactLibraryArtist == null
        var remoteArtistCandidates: List<ArtistItem>? = null
        if (fuzzyArtistOnly && online) {
            remoteArtistCandidates =
                repository
                    .searchFiltered(request.searchQuery, SearchFilter.ARTIST)
                    .items
                    .filterIsInstance<ArtistItem>()
        }
        val shouldTryLocalAlbum =
            request.focus == VoiceSearchFocus.ALBUM ||
                (request.focus == VoiceSearchFocus.ANY && (!artistQuery || !online))
        if (shouldTryLocalAlbum) {
            localAlbumSongs(request)
                .takeIf { hasPlayableSongs(it) }
                ?.let { return VoiceQueue(it) }
        }
        if (!online) {
            if (artistQuery) {
                request.bestMatch(playableSongs(voiceSongs))?.let { return VoiceQueue(listOf(it)) }
            }
            return VoiceQueue(emptyList())
        }
        val filters =
            if (artistQuery) {
                listOf(SearchFilter.ARTIST)
            } else {
                when (request.focus) {
                    VoiceSearchFocus.ARTIST -> listOf(SearchFilter.ARTIST)
                    VoiceSearchFocus.ALBUM -> listOf(SearchFilter.ALBUM)
                    VoiceSearchFocus.PLAYLIST -> listOf(SearchFilter.FEATURED_PLAYLIST, SearchFilter.COMMUNITY_PLAYLIST)
                    else -> listOf(SearchFilter.ARTIST, SearchFilter.ALBUM, SearchFilter.FEATURED_PLAYLIST, SearchFilter.COMMUNITY_PLAYLIST)
                }
            }
        val candidates =
            remoteArtistCandidates ?: filters.flatMap { repository.searchFiltered(request.searchQuery, it).items }
        if (artistQuery || request.focus == VoiceSearchFocus.ARTIST) {
            val remoteArtists = candidates.filterIsInstance<ArtistItem>()
            val exactRemoteArtists =
                remoteArtists.filter { matchesArtistName(it.title, it.displayTitle, request.searchQuery) }
            val exactArtists =
                (listOfNotNull(exactArtist, exactLibraryArtist) + exactRemoteArtists).distinctBy { it.id }
            exactArtists.forEach { artist ->
                val songs = filterSongs(repository.getArtistSongs(artist.id))
                if (songs.isNotEmpty()) return VoiceQueue(songs)
            }
            val songs =
                if (exactArtists.isEmpty()) {
                    artistSongsFromVoiceResults(voiceSongs, request.searchQuery)
                } else {
                    exactArtists
                        .asSequence()
                        .map { artist -> artistSongsFromVoiceResults(voiceSongs, request.searchQuery, artist) }
                        .firstOrNull { it.isNotEmpty() }
                        .orEmpty()
                }
            if (songs.isNotEmpty()) return VoiceQueue(songs)
            val fuzzySongs = fuzzyArtistSongs(voiceSongs, request.searchQuery) { listOfNotNull(it.customArtist) }
            if (fuzzySongs.isNotEmpty()) return VoiceQueue(fuzzySongs)
            val fallbackRemoteArtist =
                if (exactArtists.isEmpty()) {
                    request.bestMatch(remoteArtists)
                } else {
                    null
                }
            fallbackRemoteArtist?.let { artist ->
                val fallbackSongs =
                    filterSongs(repository.getArtistSongs(artist.id))
                        .ifEmpty { artistSongsFromVoiceResults(voiceSongs, request.searchQuery, artist) }
                if (fallbackSongs.isNotEmpty()) return VoiceQueue(fallbackSongs)
            }
            if (exactArtists.isEmpty()) {
                val canonicalArtistSongs = fuzzyCanonicalArtistSongs(voiceSongs, request.searchQuery)
                if (canonicalArtistSongs.isNotEmpty()) return VoiceQueue(canonicalArtistSongs)
            }
            if (request.focus == VoiceSearchFocus.ANY) {
                localAlbumSongs(request).takeIf { hasPlayableSongs(it) }?.let { return VoiceQueue(it) }
            }
            if (artistQuery) {
                request.bestMatch(playableSongs(voiceSongs))?.let { return VoiceQueue(listOf(it)) }
            }
            return VoiceQueue(emptyList())
        }
        return when (val match = request.bestMatch(candidates)) {
            is ArtistItem -> {
                filterSongs(repository.getArtistSongs(match.id))
                    .ifEmpty { filterSongs(repository.startArtistRadio(match.id)) }
            }

            is AlbumItem -> {
                repository.getAlbum(match.id)?.songs.orEmpty()
            }

            is PlaylistItem -> {
                return remoteVoicePlaylist(match.id, match.title)
            }

            else -> {
                emptyList()
            }
        }.let(::filterSongs).let(::VoiceQueue)
    }

    private suspend fun localAlbumSongs(request: VoiceSearchRequest): List<SongItem> {
        val albums =
            database
                .dao()
                .albumsByNameAsc(includeBookmarked = true)
                .first()
                .map { AlbumItem(it.id, it.title, it.thumbnailUrl, it.artists.map { artist -> ArtistTiny(artist.id, artist.name) }) }
        val album = request.bestMatch(albums) ?: return emptyList()
        return albumSongs(album.id)
    }

    private fun matchesArtistName(
        name: String,
        alias: String,
        query: String,
    ): Boolean =
        VoiceSearchMatcher.exactNameMatch(name, query) ||
            VoiceSearchMatcher.exactNameMatch(alias, query)

    private fun canonicalCredits(song: SongItem): List<ArtistTiny> = song.canonicalArtists?.takeIf { it.isNotEmpty() } ?: song.artists

    private fun exactVoiceArtist(
        songs: List<SongItem>,
        query: String,
    ): ArtistItem? =
        songs
            .asSequence()
            .flatMap { canonicalCredits(it).asSequence() }
            .firstNotNullOfOrNull { artist ->
                artist.id
                    ?.takeIf { matchesArtistName(artist.name, artist.displayName, query) }
                    ?.let { ArtistItem(it, artist.name, null) }
            }

    private fun artistSongsFromVoiceResults(
        songs: List<SongItem>,
        query: String,
        matchedArtist: ArtistItem? = null,
    ): List<SongItem> =
        songs.filter { song ->
            val artists =
                if (matchedArtist == null) {
                    song.artists + song.canonicalArtists.orEmpty()
                } else {
                    canonicalCredits(song)
                }
            artists.any { artist ->
                when {
                    matchedArtist == null -> {
                        matchesArtistName(artist.name, artist.displayName, query)
                    }

                    artist.id != null -> {
                        artist.id == matchedArtist.id
                    }

                    else -> {
                        matchesArtistName(artist.name, artist.displayName, matchedArtist.title) ||
                            matchesArtistName(artist.name, artist.displayName, matchedArtist.displayTitle)
                    }
                }
            }
        }

    private suspend fun remoteVoicePlaylist(
        id: String,
        title: String?,
    ): VoiceQueue {
        if (!isNetworkConnected()) return VoiceQueue(storedPlaylistSongs(id).let(::filterSongs).withPlaylistTitle(title))
        val page = repository.getPlaylistPages(id, applyContentFilters = false).first { filterSongs(it.songs).isNotEmpty() || !it.hasMore }
        return VoiceQueue(filterSongs(page.songs).fromPlaylist(id, title), page)
    }

    suspend fun resolveAddition(mediaItem: MediaItem): List<SongItem> = listOfNotNull(resolveSong(mediaItem))

    fun playableItem(song: SongItem): MediaItem = song(song)

    private fun cachedSong(mediaId: String): SongItem? = mediaItems[mediaId]?.localConfiguration?.tag as? SongItem

    fun resolveCachedSong(mediaItem: MediaItem): SongItem? {
        if (MediaSessionIds.queueSong(mediaItem.mediaId) != null) return null
        return cachedSong(MediaSessionIds.song(MediaSessionIds.songId(mediaItem.mediaId) ?: mediaItem.mediaId))
    }

    private suspend fun resolveSong(mediaId: String): SongItem? {
        val videoId =
            MediaSessionIds.songId(mediaId)
                ?: mediaId.takeIf { !it.startsWith("auto:") }
                ?: return null
        cachedSong(MediaSessionIds.song(videoId))?.let { return it }
        val local = database.dao().getSongById(videoId)?.toSongItem() ?: return null
        return local.takeUnless { it.isUnavailable || BlockedContent.isBlocked(it) }?.also { song(it) }
    }

    private suspend fun albumSongs(albumId: String): List<SongItem> {
        val stored =
            database
                .dao()
                .storedAlbumSongs(albumId)
                .first()
                .map { it.toSongItem() }
        val bookmarked =
            database
                .dao()
                .album(albumId)
                .first()
                ?.album
                ?.bookmarkedAt != null
        return collectionSongs(stored, bookmarked) { repository.getAlbum(albumId)?.songs.orEmpty() }
    }

    private suspend fun artistSongs(artistId: String): List<SongItem> {
        val bookmarked = database.dao().getArtistById(artistId)?.bookmarkedAt != null
        val stored =
            (if (bookmarked) database.dao().storedArtistSongs(artistId) else database.dao().artistSongsByNameAsc(artistId))
                .first()
                .map { it.toSongItem() }
        return collectionSongs(stored, bookmarked) { repository.getArtistSongs(artistId) }
    }

    private suspend fun collectionSongs(
        stored: List<SongItem>,
        remote: Boolean,
        load: suspend () -> List<SongItem>,
    ): List<SongItem> {
        if (!remote || !isNetworkConnected()) return filterSongs(stored)
        return try {
            filterSongs(load())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (stored.isEmpty()) throw error
            filterSongs(stored)
        }
    }

    /** The songs of a synced playlist that are in the database, for use without a connection. */
    private suspend fun storedPlaylistSongs(id: String): List<SongItem> {
        val playlist = database.dao().findPlaylistEntity(id) ?: return emptyList()
        database.refreshHistoryPlaylist(playlist.id)
        return database
            .dao()
            .playlistSongs(playlist.id)
            .first()
            .map { it.song.toSongItem() }
            .fromPlaylist(playlist.browseId?.takeUnless { playlist.isLocal } ?: playlist.id, title = null)
    }

    private fun storedBuiltinPlaylist(playlist: Playlist): BuiltinPlaylist? =
        BuiltinPlaylist.fromId(playlist.playlist.browseId ?: playlist.id)

    private suspend fun likedSongs(): List<SongItem> =
        SongLikeState.likedSongsFlow.value.ifEmpty {
            if (signedOutLocalLibrary) {
                database
                    .dao()
                    .likedSongsByCreateDateAsc()
                    .first()
                    .map { it.toSongItem() }
            } else {
                emptyList()
            }
        }

    private suspend fun voiceCollectionSongs(collection: VoiceCollection): List<SongItem> =
        when (collection) {
            VoiceCollection.LIKED -> {
                likedSongs()
            }

            VoiceCollection.DOWNLOADED -> {
                cachedSongs(KIND_DOWNLOAD)
            }

            VoiceCollection.TOP -> {
                database
                    .dao()
                    .mostPlayedSongs(0L, limit = 100)
                    .first()
                    .map { it.toSongItem() }
            }

            VoiceCollection.CACHED -> {
                loadOrderedCachedSongs(database) { entries ->
                    withContext(Dispatchers.IO) {
                        entries.filter(::isCachedAudioAvailable)
                    }
                }
            }

            VoiceCollection.UPLOADED -> {
                val remote =
                    runCatching { repository.getLibraryUploadSongs(limit = 500) }
                        .getOrDefault(emptyList())
                remote.ifEmpty {
                    database
                        .dao()
                        .uploadedSongsByNameAsc()
                        .first()
                        .map { it.toSongItem() }
                }
            }

            VoiceCollection.PODCASTS -> {
                database
                    .dao()
                    .savedPodcastEpisodesByCreateDateAsc()
                    .first()
                    .map { it.toSongItem() }
            }
        }.let(::filterSongs)

    private fun isCachedAudioAvailable(entry: CachedAudioEntity): Boolean {
        val legacy = LegacyAudioFile.fromPath(context, entry.filePath)
        return if (legacy != null) {
            runCatching { LegacyAudioFile.read(legacy).verify() }.isSuccess
        } else {
            File(entry.filePath).let { it.exists() && it.length() > 0L }
        }
    }

    private suspend fun cachedSongs(kind: String): List<SongItem> {
        val cached =
            database
                .dao()
                .cachedAudioByKind(kind)
                .first()
                .filter(::isCachedAudioAvailable)
        if (cached.isEmpty()) return emptyList()
        val localSongs = database.dao().getSongsByIds(cached.map { it.songId }).associateBy { it.id }
        return cached.map { entry ->
            localSongs[entry.songId]?.toSongItem()
                ?: SongItem(
                    id = entry.songId,
                    title = entry.title,
                    thumbnail = entry.thumbnailUrl,
                    artists =
                        entry.artist
                            .takeIf { it.isNotBlank() }
                            ?.let { listOf(ArtistTiny(null, it)) }
                            .orEmpty(),
                    album = entry.album?.let { AlbumTiny(null, it) },
                )
        }
    }

    private fun filterSongs(songs: List<SongItem>): List<SongItem> = BlockedContent.filterPlayableSongs(songs)

    private fun mergeDuplicateSongMetadata(songs: List<SongItem>): List<SongItem> {
        val explicitSongIds = songs.filter { it.isExplicit }.mapTo(hashSetOf()) { it.id }
        val videoTypes = mutableMapOf<String, String>()
        val videoRanks = mutableMapOf<String, Int>()
        val durations = mutableMapOf<String, Long>()
        val albums = mutableMapOf<String, AlbumTiny>()
        val artistCredits = mutableMapOf<String, List<ArtistTiny>>()
        songs.forEach { song ->
            val credits =
                song.canonicalArtists?.takeIf { it.isNotEmpty() }
                    ?: song.artists.takeIf { it.isNotEmpty() && song.customArtist.isNullOrBlank() }
            if (credits != null && (artistCredits[song.id]?.size ?: 0) < credits.size) {
                artistCredits[song.id] = credits
            }
            song.album?.let { album ->
                if (albums[song.id]?.name.isNullOrBlank()) albums[song.id] = album
            }
            song.duration?.takeIf { it > 0L }?.let { durations.putIfAbsent(song.id, it) }
            val musicVideoType = song.musicVideoType ?: return@forEach
            val rank =
                when {
                    song.isNonMusicalVideo -> 3
                    isVideoType(musicVideoType) -> 2
                    musicVideoType == MUSIC_VIDEO_TYPE_UNSPECIFIED_VIDEO -> 1
                    else -> 0
                }
            if (rank > (videoRanks[song.id] ?: -1)) {
                videoTypes[song.id] = musicVideoType
                videoRanks[song.id] = rank
            }
        }
        return songs.map { song ->
            val isExplicit = song.isExplicit || song.id in explicitSongIds
            val musicVideoType = videoTypes[song.id] ?: song.musicVideoType
            val duration = song.duration?.takeIf { it > 0L } ?: durations[song.id] ?: song.duration
            val album = if (song.album?.name.isNullOrBlank()) albums[song.id] ?: song.album else song.album
            val canonicalArtists =
                listOfNotNull(song.canonicalArtists?.takeIf { it.isNotEmpty() }, artistCredits[song.id])
                    .maxByOrNull { it.size }
            val artists = song.artists.takeIf { it.isNotEmpty() } ?: canonicalArtists ?: song.artists
            if (isExplicit == song.isExplicit && musicVideoType == song.musicVideoType && duration == song.duration &&
                album == song.album && artists == song.artists && canonicalArtists == song.canonicalArtists
            ) {
                song
            } else {
                song.copy(
                    isExplicit = isExplicit,
                    musicVideoType = musicVideoType,
                    duration = duration,
                    album = album,
                    artists = artists,
                    canonicalArtists = canonicalArtists,
                )
            }
        }
    }

    private suspend fun hasPlayableSongs(songs: List<SongItem>): Boolean {
        if (songs.isEmpty()) return false
        if (isNetworkConnected()) return true
        if (songs.any { it.isLocal || it.id.startsWith("local_") }) return true
        val ids = songs.mapTo(hashSetOf()) { it.id }
        return cachedSongIds(ids).isNotEmpty()
    }

    private suspend fun playableSongs(songs: List<SongItem>): List<SongItem> {
        if (songs.isEmpty() || isNetworkConnected()) return songs
        val cached = cachedSongIds(songs.mapTo(hashSetOf()) { it.id })
        return songs.filter { it.isLocal || it.id.startsWith("local_") || it.id in cached }
    }

    private suspend fun fuzzyArtistSongs(
        songs: List<SongItem>,
        query: String,
        names: (SongItem) -> List<String>,
    ): List<SongItem> =
        VoiceSearchMatcher
            .matchingArtistAliases(songs.flatMap { song -> names(song) }, query)
            .firstNotNullOfOrNull { alias ->
                val key = VoiceSearchMatcher.artistAliasKey(alias)
                songs
                    .filter { song -> names(song).any { VoiceSearchMatcher.artistAliasKey(it) == key } }
                    .takeIf { hasPlayableSongs(it) }
            }.orEmpty()

    private suspend fun fuzzyCanonicalArtistSongs(
        songs: List<SongItem>,
        query: String,
    ): List<SongItem> {
        val candidates = songs.filter { canonicalCredits(it).isNotEmpty() }
        return VoiceSearchMatcher
            .matchingArtistAliases(candidates.flatMap { song -> canonicalCredits(song).map { it.name } }, query)
            .firstNotNullOfOrNull { alias ->
                val key = VoiceSearchMatcher.artistAliasKey(alias)
                val matchingSongs =
                    candidates.filter { song ->
                        canonicalCredits(song).any { VoiceSearchMatcher.artistAliasKey(it.name) == key }
                    }
                val artistIds =
                    matchingSongs
                        .flatMap { canonicalCredits(it) }
                        .filter { VoiceSearchMatcher.artistAliasKey(it.name) == key }
                        .mapNotNull { it.id }
                        .distinct()
                artistIds
                    .firstNotNullOfOrNull { artistId ->
                        matchingSongs
                            .filter { song -> canonicalCredits(song).any { it.id == artistId } }
                            .takeIf { hasPlayableSongs(it) }
                    }
                    ?: matchingSongs.takeIf { hasPlayableSongs(it) }
            }.orEmpty()
    }

    private fun strongTitleMatch(
        query: String,
        title: String,
        artists: List<String>,
    ): Boolean = VoiceSearchMatcher.score(query, title, artists, stripBrackets = true) >= VoiceSearchMatcher.STRONG_MATCH_THRESHOLD

    private fun rankExactMatches(
        query: String,
        candidates: List<SongItem>,
        album: String = "",
        artist: String = "",
    ): List<SongItem> {
        val eligibleCandidates =
            if (album.isBlank() && artist.isBlank()) {
                candidates
            } else {
                candidates.filter { candidate ->
                    (
                        album.isBlank() ||
                            VoiceSearchMatcher.score(album, candidate.album?.name.orEmpty()) >= VoiceSearchMatcher.STRONG_MATCH_THRESHOLD
                    ) &&
                        (
                            artist.isBlank() ||
                                (candidate.artists + candidate.canonicalArtists.orEmpty()).any {
                                    VoiceSearchMatcher.score(artist, it.name) >= VoiceSearchMatcher.STRONG_MATCH_THRESHOLD
                                }
                        )
                }
            }
        val (artistTitleMatches, rest) =
            eligibleCandidates.partition { candidate ->
                val artistNames = candidate.artists.map { it.name } + candidate.canonicalArtists.orEmpty().map { it.name }
                listOfNotNull(candidate.title, candidate.canonicalTitle)
                    .filter(String::isNotBlank)
                    .distinct()
                    .any { VoiceSearchMatcher.matchesExactTitleAndArtist(query, it, artistNames) }
            }
        val (exactTitles, otherTitles) =
            rest.partition { candidate ->
                VoiceSearchMatcher.exactNameMatch(candidate.title, query) ||
                    candidate.canonicalTitle?.let { VoiceSearchMatcher.exactNameMatch(it, query) } == true
            }
        val (exactArtistMatches, otherMatches) =
            otherTitles.partition { candidate ->
                candidate.customArtist?.let {
                    VoiceSearchMatcher.exactNameMatch(it, query)
                } == true ||
                    (candidate.artists + candidate.canonicalArtists.orEmpty()).any { artist ->
                        VoiceSearchMatcher.exactNameMatch(artist.name, query) ||
                            VoiceSearchMatcher.exactNameMatch(artist.displayName, query)
                    }
            }
        val strongestTitleMatch =
            otherMatches
                .map { candidate ->
                    val artistNames = candidate.artists.map { it.name }
                    val score =
                        listOfNotNull(candidate.title, candidate.canonicalTitle)
                            .filter(String::isNotBlank)
                            .distinct()
                            .maxOfOrNull { VoiceSearchMatcher.score(query, it, artistNames, stripBrackets = true) }
                            ?: 0.0
                    candidate to score
                }.filter { (_, score) -> score >= VoiceSearchMatcher.STRONG_MATCH_THRESHOLD }
                .maxByOrNull { (_, score) -> score }
                ?.first
        // Reserve one slot per non-empty title category so exact artist matches
        // cannot starve compound, full-title, or strong title matches.
        val compoundReserve = if (artistTitleMatches.isEmpty()) 0 else 1
        val fullTitleReserve = if (exactTitles.isEmpty()) 0 else 1
        val strongTitleReserve = if (strongestTitleMatch == null) 0 else 1
        val aliasSlots =
            exactArtistMatches.size.coerceAtMost(SEARCH_LIMIT - (compoundReserve + fullTitleReserve + strongTitleReserve))
        val titleSlots = SEARCH_LIMIT - aliasSlots - strongTitleReserve
        val titles = artistTitleMatches.take(titleSlots - fullTitleReserve)
        val fullTitles = exactTitles.take(titleSlots - titles.size)
        val aliases = exactArtistMatches.take(aliasSlots)
        val remainingOther =
            if (strongestTitleMatch != null) {
                otherMatches.filterNot { it.id == strongestTitleMatch.id }
            } else {
                otherMatches
            }
        return (titles + fullTitles + listOfNotNull(strongestTitleMatch) + aliases + remainingOther).take(SEARCH_LIMIT)
    }

    private fun cacheMediaItem(item: MediaItem) =
        synchronized(mediaItems) {
            mediaItems.put(item.mediaId, item)
        }

    private fun song(song: SongItem): MediaItem {
        val mediaId = MediaSessionIds.song(song.id)
        return MediaItem
            .Builder()
            .setMediaId(mediaId)
            .setUri("metrolist://${song.id}")
            .setTag(song)
            .setCustomCacheKey(song.id)
            .setMediaMetadata(
                MediaMetadata
                    .Builder()
                    .setTitle(song.title)
                    .setDisplayTitle(song.title)
                    .setSubtitle(song.artists.displayNames())
                    .setArtist(song.artists.displayNames())
                    .setAlbumTitle(song.album?.name)
                    .setArtworkUri(mediaArtworkUri(context, song.thumbnail))
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .build(),
            ).build()
            .also { item ->
                // A later standalone request can reuse this song ID outside the playlist.
                val cached = if (song.queuePlaylist == null) item else item.buildUpon().setTag(song.copy(queuePlaylist = null)).build()
                cacheMediaItem(cached)
            }
    }

    private companion object {
        const val SEARCH_LIMIT = 100
        const val MAX_CACHED_SEARCHES = 32
        const val SEARCH_CACHE_TTL_MS = 2 * 60 * 1000L
        const val MAX_CACHED_ITEMS = 2_000
    }
}
