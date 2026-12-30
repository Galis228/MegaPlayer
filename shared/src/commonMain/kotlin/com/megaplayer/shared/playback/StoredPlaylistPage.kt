package com.megaplayer.shared.playback

import com.megaplayer.shared.api.ContinuationBranch
import com.megaplayer.shared.api.PlaylistContinuation
import com.megaplayer.shared.api.PlaylistNotFoundException
import com.megaplayer.shared.api.PlaylistPage
import com.megaplayer.shared.api.YouTubeRepository
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.youtube.playback.playbackSessionIdentityFingerprint
import com.metrolist.innertubex.InnerTube
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlin.math.abs

private const val STORED_LAST_SONGS = 10

// How far songs added to the playlist meanwhile may push the saved place before the search for it ends.
private const val MAX_PLACE_SHIFT = 200

@Serializable
data class StoredPlaylistBranch(
    val token: String,
    val section: String? = null,
)

/** Where a partly loaded playlist goes on, so that the queue can load the rest after the app was closed. */
@Serializable
data class StoredPlaylistPage(
    val account: String,
    val playlistId: String? = null,
    val albumId: String? = null,
    val loadedSongs: Int = 0,
    val lastSongIds: List<String> = emptyList(),
    val branches: List<StoredPlaylistBranch> = emptyList(),
    val visitorData: String? = null,
) {
    /** A page without songs that stands for this place, or null when another account is signed in now. */
    fun toPage(session: InnerTube.SessionSnapshot): PlaylistPage? {
        if (session.playbackSessionIdentityFingerprint() != account) return null
        return PlaylistPage(
            sections = emptyMap(),
            pending = branches.map { ContinuationBranch(it.token, it.section) },
            seen = emptySet(),
            session = session,
            continuation = PlaylistContinuation(visitorData),
        )
    }

    /** The index of the last loaded song in the playlist as it is now. */
    internal fun placeIn(songIds: List<String>): Int? =
        lastSongIds.asReversed().firstNotNullOfOrNull { id ->
            songIds.indices.filter { songIds[it] == id }.minByOrNull { abs(it - (loadedSongs - 1)) }
        }
}

/** Songs loaded for a [StoredPlaylistPage]. [start] is the place [page] begins at, or null if it has the playlist's first songs. */
class ResumedPlaylist(
    val page: PlaylistPage,
    val songs: List<SongItem>,
    val start: StoredPlaylistPage?,
)

/** [start] is the place this page was continued from, if it lacks the playlist's first songs. */
fun PlaylistPage.toStored(
    playlistId: String?,
    start: StoredPlaylistPage? = null,
): StoredPlaylistPage? {
    if (!hasMore || (playlistId == null && album == null)) return null
    return StoredPlaylistPage(
        account = session.playbackSessionIdentityFingerprint(),
        playlistId = playlistId,
        albumId = album?.id,
        loadedSongs = (start?.loadedSongs ?: 0) + songs.size,
        lastSongIds = (start?.lastSongIds.orEmpty() + songs.takeLast(STORED_LAST_SONGS).map { it.id }).takeLast(STORED_LAST_SONGS),
        branches = pending.map { StoredPlaylistBranch(it.token, it.sectionTitle) },
        visitorData = continuation.visitorData,
    )
}

/** Null means that the playlist cannot go on from here. A failed request throws, so that it can be tried again. */
suspend fun StoredPlaylistPage.resume(
    repository: YouTubeRepository,
    session: () -> InnerTube.SessionSnapshot,
): ResumedPlaylist? =
    resume(
        session = session,
        firstPage = {
            when {
                albumId != null -> {
                    repository.getAlbumPlaybackPage(albumId)
                }

                playlistId != null -> {
                    repository.getPlaylistPageData(
                        playlistId,
                        applyContentFilters = false,
                        removeUnavailablePlaylistOnNotFound = false,
                    )
                }

                else -> {
                    null
                }
            }
        },
        nextPage = { repository.continuePlaylistPage(it, applyContentFilters = false) },
    )

internal suspend fun StoredPlaylistPage.resume(
    session: () -> InnerTube.SessionSnapshot,
    firstPage: suspend () -> PlaylistPage?,
    nextPage: suspend (PlaylistPage) -> PlaylistPage,
): ResumedPlaylist? {
    val saved = toPage(session()) ?: return null
    // An album numbers and stores its songs from the first one, so it always loads from the beginning.
    if (albumId == null && saved.hasMore) {
        try {
            val next = nextPage(saved)
            if (next.songs.isNotEmpty()) return ResumedPlaylist(next, next.songs, start = this)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // The token has expired, or there is no network and the request below fails as well.
        }
    }
    if (toPage(session()) == null) return null
    var page =
        try {
            firstPage() ?: return null
        } catch (_: PlaylistNotFoundException) {
            return null
        }
    while (true) {
        check(!page.isOffline) { "Playlist is only available offline" }
        // Offline an album comes back with its downloaded songs only.
        check(albumId == null || page.hasMore || page.songs.size > loadedSongs) { "Album is incomplete" }
        if (toPage(session()) == null) return null
        if (page.songs.size >= loadedSongs || !page.hasMore) {
            val place = placeIn(page.songs.map { it.id })
            if (place != null && (place < page.songs.lastIndex || !page.hasMore)) {
                return ResumedPlaylist(page, page.songs.drop(place + 1), start = null)
            }
            if (!page.hasMore || page.songs.size > loadedSongs + MAX_PLACE_SHIFT) return null
        }
        page = nextPage(page)
    }
}
