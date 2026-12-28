package com.megaplayer.desktop.state.content

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.megaplayer.desktop.state.app.AppState
import com.megaplayer.desktop.storage.DownloadManager
import com.megaplayer.desktop.storage.DownloadState
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.db.entities.PlaylistEntity
import com.megaplayer.shared.model.AlbumItem
import com.megaplayer.shared.model.ArtistItem
import com.megaplayer.shared.model.PlaylistItem
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.model.YTItem
import com.megaplayer.shared.playlist.PlaylistPartiallyUpdatedException
import com.megaplayer.shared.playlist.createStoredLocalPlaylist
import com.megaplayer.shared.playlist.deleteStoredPlaylist
import com.megaplayer.shared.playlist.loadPlaylistDescription
import com.megaplayer.shared.playlist.savePlaylistCover
import com.megaplayer.shared.playlist.updateStoredPlaylist
import com.megaplayer.shared.state.GlobalYouTubeRepository
import com.megaplayer.shared.utils.XdgUtils
import com.megaplayer.shared.viewmodels.LibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.context.GlobalContext
import java.io.File
import kotlin.time.Duration.Companion.seconds

private val CREATE_PLAYLIST_TIMEOUT = 60.seconds

object LibraryContentState {
    private val database: MusicDatabase by lazy { GlobalContext.get().get() }
    private val libraryViewModel =
        LibraryViewModel(
            AppState.scope,
            database,
            DownloadManager.downloadStates.map { states -> states.filterValues { it == DownloadState.DOWNLOADED }.keys },
            downloadedSongDates =
                combine(DownloadManager.downloadedFiles, DownloadManager.downloadStates) { files, states ->
                    files.filter { states[it.songId] == DownloadState.DOWNLOADED }.associate { it.songId to it.downloadDate }
                },
        )
    var libraryItems by mutableStateOf<List<YTItem>>(emptyList())
        private set
    var libraryAlbums by mutableStateOf<List<AlbumItem>>(emptyList())
        private set
    var libraryArtists by mutableStateOf<List<ArtistItem>>(emptyList())
        private set
    var downloadedSongs by mutableStateOf<List<SongItem>>(emptyList())
        private set
    var downloadedAlbums by mutableStateOf<List<AlbumItem>>(emptyList())
        private set
    var downloadedCollectionSongIds by mutableStateOf<Map<String, List<String>>>(emptyMap())
        private set
    var libraryError by mutableStateOf(false)
        private set
    var isLibraryLoading by mutableStateOf(true)
        private set
    var contentMatchedSongs by mutableStateOf<List<SongItem>>(emptyList())
        private set

    init {
        AppState.scope.launch {
            libraryViewModel.uiState.collect { state ->
                libraryItems = state.items
                libraryAlbums = state.albums
                libraryArtists = state.artists
                downloadedSongs = state.downloadedSongs
                downloadedAlbums = state.downloadedAlbums
                downloadedCollectionSongIds = state.downloadedCollectionSongIds
                isLibraryLoading = state.isLoading || state.isRefreshing
                libraryError = state.error
            }
        }
        AppState.scope.launch {
            libraryViewModel.contentMatchedSongs.collect { contentMatchedSongs = it }
        }
    }

    val contentSearchHasMore = libraryViewModel.contentSearchHasMore
    val presentation = libraryViewModel.presentation

    fun setActive(active: Boolean) {
        libraryViewModel.setActive(active)
    }

    fun loadMoreContentMatches() = libraryViewModel.loadMoreContentMatches()

    fun setSearchDescending(descending: Boolean) = libraryViewModel.setSearchDescending(descending)

    fun updateLibrarySearchQuery(query: String) {
        libraryViewModel.setSearchQuery(query)
    }

    fun fetchLibraryData(force: Boolean = false) {
        libraryViewModel.refresh(force)
    }

    fun createPlaylist(
        name: String,
        onResult: (Result<String>) -> Unit,
    ) {
        AppState.scope.launch {
            val local = !GlobalYouTubeRepository.instance.canManagePlaylists()
            val result =
                withTimeoutOrNull(CREATE_PLAYLIST_TIMEOUT) {
                    withContext(Dispatchers.IO) {
                        if (local) {
                            createStoredLocalPlaylist(database, name).map { it.id }
                        } else {
                            GlobalYouTubeRepository.instance.createPlaylist(name)
                        }
                    }
                } ?: Result.failure(IllegalStateException("Creating the playlist timed out"))
            result.onSuccess { playlistId ->
                if (!local) {
                    withContext(Dispatchers.IO) {
                        database.dao().insert(
                            PlaylistEntity(
                                name = name.trim(),
                                browseId = playlistId.removePrefix("VL"),
                                isEditable = true,
                                isAutoSync = true,
                            ),
                        )
                    }
                }
                fetchLibraryData(force = true)
            }
            onResult(result)
        }
    }

    suspend fun updatePlaylist(
        playlist: PlaylistItem,
        name: String,
        description: String,
    ): Result<Unit> {
        val result =
            withContext(Dispatchers.IO) {
                updateStoredPlaylist(
                    database = database,
                    repository = GlobalYouTubeRepository.instance,
                    id = playlist.id,
                    currentName = playlist.title,
                    currentDescription = playlist.description,
                    name = name,
                    description = description,
                )
            }
        if (result.isSuccess || result.exceptionOrNull() is PlaylistPartiallyUpdatedException) fetchLibraryData(force = true)
        return result
    }

    suspend fun loadPlaylistDescription(playlist: PlaylistItem): String? =
        withContext(Dispatchers.IO) { loadPlaylistDescription(database, GlobalYouTubeRepository.instance, playlist) }

    suspend fun savePlaylistCover(
        playlist: PlaylistItem,
        image: ByteArray?,
        uploadToYouTube: Boolean,
    ): Result<Unit> =
        savePlaylistCover(
            database,
            GlobalYouTubeRepository.instance,
            File(XdgUtils.getXdgDataHome(), "megaplayer/playlist_covers"),
            playlist,
            image,
            uploadToYouTube,
        ).onSuccess { fetchLibraryData(force = true) }

    fun deletePlaylist(
        playlist: PlaylistItem,
        onResult: (Result<Unit>) -> Unit,
    ) = AppState.scope.launch {
        val result =
            withContext(Dispatchers.IO) {
                deleteStoredPlaylist(database, GlobalYouTubeRepository.instance, playlist.id)
            }
        if (result.isSuccess) {
            libraryViewModel.onPlaylistDeleted(playlist.id)
            fetchLibraryData(force = true)
        }
        onResult(result)
    }
}
