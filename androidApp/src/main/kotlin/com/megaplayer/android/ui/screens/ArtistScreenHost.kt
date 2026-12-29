@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.megaplayer.android.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.ui.component.SwipeGestureHandler
import com.megaplayer.android.ui.components.AnimatedCoverVideo
import com.megaplayer.android.ui.components.handleItemClick
import com.megaplayer.android.ui.menu.AlbumMenu
import com.megaplayer.android.ui.menu.ArtistMenu
import com.megaplayer.android.ui.menu.PlaylistMenu
import com.megaplayer.android.ui.menu.SongMenu
import com.megaplayer.android.ui.theme.SystemBarAppearance
import com.megaplayer.android.ui.utils.withAlbumSongs
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.viewmodels.ArtistViewModel
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.error_occurred
import com.megaplayer.shared.generated.resources.retry
import com.megaplayer.shared.generated.resources.share_album
import com.megaplayer.shared.generated.resources.share_artist
import com.megaplayer.shared.generated.resources.share_playlist
import com.megaplayer.shared.model.AlbumItem
import com.megaplayer.shared.model.ArtistItem
import com.megaplayer.shared.model.ArtistPageResult
import com.megaplayer.shared.model.PlaylistItem
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.playback.fromPlaylist
import com.megaplayer.shared.playback.fullArtistShelfQueue
import com.megaplayer.shared.settings.BlockedContent
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.state.GlobalYouTubeRepository
import com.megaplayer.shared.state.SongLikeState
import com.megaplayer.shared.ui.LocalIsTv
import com.megaplayer.shared.ui.components.CollectionPreviews
import com.megaplayer.shared.ui.components.ContainedLoadingIndicator
import com.megaplayer.shared.ui.components.PopupContent
import com.megaplayer.shared.ui.components.isLikedAsState
import com.megaplayer.shared.ui.screens.ArtistScreen
import com.megaplayer.shared.utils.ShareUrls
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ArtistScreenHost(
    artistId: String,
    viewModel: ArtistViewModel =
        koinViewModel(
            key = artistId,
            parameters = { parametersOf(artistId) },
        ),
    onNavigateToAlbum: (String, String?) -> Unit = { _, _ -> },
    onNavigateToPlaylist: (String, String?) -> Unit = { _, _ -> },
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    onNavigateToAboutArtist: (ArtistItem) -> Unit = {},
    onBackClick: () -> Unit = {},
) {
    val shareArtistText = stringResource(Res.string.share_artist)
    val sharePlaylistText = stringResource(Res.string.share_playlist)
    val shareAlbumText = stringResource(Res.string.share_album)
    val subscriptionError = stringResource(Res.string.error_occurred)

    val playerConnection = LocalPlayerConnection.current
    val currentSong = playerConnection?.currentSong?.collectAsState()?.value
    val isPlaying = playerConnection?.isPlaying?.collectAsState()?.value == true
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val uiState by viewModel.shared.uiState.collectAsState()
    val playbackNetwork by PlaybackNetworkStateStore.state.collectAsState()
    val artworkAllowedOnNetwork = Settings.shared.isAnimatedArtworkAllowedOnNetwork(playbackNetwork)
    val info = uiState.artistInfo
    val sections = uiState.sections
    val sectionBrowseIds = uiState.sectionBrowseIds
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }
    var selectedMenuAlbum by remember { mutableStateOf<AlbumItem?>(null) }
    var selectedMenuPlaylist by remember { mutableStateOf<PlaylistItem?>(null) }
    var selectedMenuArtist by remember { mutableStateOf<ArtistItem?>(null) }
    var showArtistMenu by remember(artistId) { mutableStateOf(false) }
    val appleMusicImage = uiState.appleMusicArtworkUrl
    val showYouTubeImage =
        !Settings.shared.enableAppleMusicArtistImages ||
            (uiState.isAppleMusicImageLookupComplete && appleMusicImage == null)
    val displayArtist =
        remember(info, appleMusicImage, showYouTubeImage) {
            info?.copy(
                banner = appleMusicImage ?: info.banner.takeIf { showYouTubeImage },
                thumbnail = appleMusicImage ?: info.thumbnail.takeIf { showYouTubeImage },
            )
        }

    val initialArtist = remember(artistId) { CollectionPreviews.artist(artistId) ?: ArtistItem(artistId, "", null) }
    val menuArtist = displayArtist ?: initialArtist

    LaunchedEffect(
        info?.title,
        Settings.shared.enableAppleMusicArtistImages,
        Settings.shared.enableAppleMusicArtistVideos,
        Settings.shared.appleMusicArtistVideoResolution,
        Settings.shared.lastResolvedContentCountry,
        Settings.shared.lastResolvedContentLanguage,
    ) {
        viewModel.shared.refreshAppleMusicArtwork()
        viewModel.shared.refreshLastFmForLanguage()
    }

    val playbackErrorText = stringResource(Res.string.error_occurred)

    fun playArtistSongs(shuffle: Boolean) {
        val artist = menuArtist
        scope.launch {
            val songs =
                GlobalYouTubeRepository.instance.getArtistSongs(
                    artist.id,
                    ArtistPageResult(sections, sectionBrowseIds).takeIf {
                        info !=
                            null
                    },
                ) {
                    Toast.makeText(context, playbackErrorText, Toast.LENGTH_SHORT).show()
                }
            if (songs.isEmpty()) return@launch
            if (shuffle) {
                playerConnection?.shuffleQueue(songs, artist.title, songsOnly = true)
            } else {
                playerConnection?.playQueue(songs, 0, artist.title, shuffleModeEnabled = false, songsOnly = true)
            }
        }
    }

    fun refresh() = viewModel.shared.refresh {}

    val listState = rememberLazyListState()
    var appBarVisible by remember { mutableStateOf(false) }
    val headerVisible = !appBarVisible
    val hasHeaderImage = !menuArtist.banner.isNullOrBlank() || !menuArtist.thumbnail.isNullOrBlank()
    val view = LocalView.current
    LifecycleResumeEffect(view, headerVisible, hasHeaderImage) {
        val claimed = headerVisible && hasHeaderImage
        if (claimed) SystemBarAppearance.imageOwners++
        onPauseOrDispose {
            if (claimed) SystemBarAppearance.imageOwners--
        }
    }

    val likedSongIds by SongLikeState.likedSongIds.collectAsState()
    ArtistScreen(
        listState = listState,
        onItemsVisible = viewModel.shared::loadItemMetadata,
        artist = displayArtist,
        artistId = artistId,
        currentSongId = currentSong?.id,
        isPlaying = isPlaying,
        sections = sections,
        songContainer = { song, content ->
            SwipeGestureHandler(
                song = song,
                onAddToQueue = { playerConnection?.addToQueue(song) },
                onPlayNext = { playerConnection?.addToQueue(song, playNext = true) },
                enabled = playerConnection != null && Settings.shared.swipeToSong,
                content = content,
            )
        },
        sectionBrowseIds = sectionBrowseIds,
        loadableSections = uiState.loadableSections,
        sectionContinuation = { title ->
            LaunchedEffect(title, uiState.sectionContinuations[title]) {
                if (title !in uiState.failedSections) viewModel.shared.loadSection(title)
            }
            if (title in uiState.failedSections) {
                TextButton(
                    onClick = { viewModel.shared.loadSection(title) },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.retry)) }
            } else {
                ContainedLoadingIndicator()
            }
        },
        isLoading = uiState.isLoading,
        errorMessage = uiState.errorMessage,
        onRefresh = ::refresh,
        onAlbumArtworkClick = { album, token ->
            onNavigateToAlbum(album.id, token)
        },
        onItemClick = { sectionTitle, item ->
            if (item is SongItem) {
                scope.launch {
                    val tracks = fullArtistShelfQueue(item, sectionTitle, sections, sectionBrowseIds)
                    playerConnection?.playQueue(tracks, startIndex = tracks.indexOfFirst { it.id == item.id }, finite = true)
                }
            } else {
                handleItemClick(
                    item,
                    { id -> onNavigateToAlbum(id, null) },
                    onNavigateToArtist,
                    onNavigateToPlaylist,
                    onNavigateToPodcast,
                    playerConnection,
                    scope,
                )
            }
        },
        onItemLongClick = { item ->
            when (item) {
                is SongItem -> selectedMenuSong = item
                is AlbumItem -> selectedMenuAlbum = item
                is PlaylistItem -> selectedMenuPlaylist = item
                is ArtistItem -> selectedMenuArtist = item
                else -> Unit
            }
        },
        onSectionClick = onNavigateToBrowse,
        onPlayItem = { item ->
            if (item is AlbumItem) {
                playerConnection?.playAlbum(item.id, item.title)
            }
        },
        isSongLiked = { songId -> songId in likedSongIds },
        onLikeSong = { SongLikeState.toggleLike(it) },
        onBackClick = onBackClick,
        onMenuClick = { showArtistMenu = true },
        onPlayAllClick = { playArtistSongs(false) },
        onShuffleClick = { playArtistSongs(true) },
        onMixClick = {
            displayArtist?.let { artist ->
                scope.launch {
                    val songs = GlobalYouTubeRepository.instance.startArtistRadio(artist.id)
                    if (songs.isEmpty()) {
                        Toast.makeText(context, playbackErrorText, Toast.LENGTH_SHORT).show()
                    } else {
                        playerConnection?.playQueue(songs.fromPlaylist(id = null, title = artist.title), 0, artist.title)
                    }
                }
            }
        },
        onRefreshClick = if (LocalIsTv.current) ::refresh else null,
        isSubscribed = viewModel.shared.subscription.isSubscribed,
        subscribeSuccessCount = viewModel.shared.subscription.subscribeSuccessCount,
        showSubscribe = true,
        onSubscribeClick = {
            viewModel.shared.toggleSubscription {
                Toast.makeText(context, subscriptionError, Toast.LENGTH_SHORT).show()
            }
        },
        onUnblockClick = { displayArtist?.let { BlockedContent.unblockArtist(it.id) } },
        description = displayArtist?.description?.takeIf(String::isNotBlank) ?: uiState.lastFmBio,
        aboutImageUrl = uiState.lastFmPhotoUrl ?: info?.thumbnail ?: info?.banner,
        artistLogoUrl =
            uiState.appleMusicLogoUrl.takeIf {
                Settings.shared.enableAppleMusicArtistImages || Settings.shared.enableAppleMusicArtistVideos
            },
        onAboutClick = { info?.let { onNavigateToAboutArtist(it) } },
        headerVideoLayer =
            uiState.appleMusicVideoUrl
                ?.takeIf { Settings.shared.enableAppleMusicArtistVideos && artworkAllowedOnNetwork }
                ?.let { url -> { modifier -> AnimatedCoverVideo(url = url, modifier = modifier) } },
        contentPadding = PaddingValues(bottom = LocalMiniPlayerBottomInset.current),
        onAppBarVisibleChange = { appBarVisible = it },
        overlay = {
            PopupContent(selectedMenuArtist) { artist ->
                ArtistMenu(
                    artist = artist,
                    onDismiss = { selectedMenuArtist = null },
                    onShuffle = {
                        scope.launch {
                            val songs = GlobalYouTubeRepository.instance.getArtistSongs(artist.id)
                            playerConnection?.shuffleQueue(songs, artist.title, songsOnly = true)
                        }
                    },
                    onShare = {
                        context.shareText(ShareUrls.artist(artist.id), shareArtistText)
                    },
                )
            }
            PopupContent(selectedMenuPlaylist) { playlist ->
                PlaylistMenu(
                    playlist = playlist,
                    onDismiss = { selectedMenuPlaylist = null },
                    onPlay = { playerConnection?.playPlaylist(playlist.id, playlist.title) },
                    onShuffle = { playerConnection?.playPlaylist(playlist.id, playlist.title, shuffle = true) },
                    onShare = {
                        context.shareText(ShareUrls.playlist(playlist.id), sharePlaylistText)
                    },
                )
            }
            PopupContent(menuArtist.takeIf { showArtistMenu }) { displayArtist ->
                ArtistMenu(
                    artist = displayArtist.copy(description = displayArtist.description?.takeIf(String::isNotBlank) ?: uiState.lastFmBio),
                    onDismiss = { showArtistMenu = false },
                    onShuffle = { playArtistSongs(true) },
                    onShare = {
                        context.shareText(ShareUrls.artist(artistId), shareArtistText)
                    },
                )
            }
            PopupContent(selectedMenuAlbum) { album ->
                AlbumMenu(
                    album = album,
                    onDismiss = { selectedMenuAlbum = null },
                    onPlay = { playerConnection?.playAlbum(album.id, album.title) },
                    onShuffle = { playerConnection?.playAlbum(album.id, album.title, shuffle = true) },
                    onShare = {
                        context.shareText(ShareUrls.album(album.id), shareAlbumText)
                    },
                    onPlayNext = {
                        scope.withAlbumSongs(album) { songs ->
                            playerConnection?.addToQueue(songs, playNext = true)
                        }
                    },
                    onAddToQueue = {
                        scope.withAlbumSongs(album) { songs -> playerConnection?.addToQueue(songs) }
                    },
                    onGoToArtist = onNavigateToArtist,
                )
            }
            PopupContent(selectedMenuSong) { song ->
                SongMenu(
                    song = song,
                    isLiked = SongLikeState.isLikedAsState(song.id),
                    onDismiss = { selectedMenuSong = null },
                    onStartRadio = playerConnection?.let { connection -> { connection.startRadio(song) } },
                    onPlayNext = { playerConnection?.addToQueue(song, true) },
                    onAddToQueue = { playerConnection?.addToQueue(song) },
                    onLike = { SongLikeState.toggleLike(song) },
                    onGoToAlbum = { song.album?.id?.let { onNavigateToAlbum(it, null) } },
                    onGoToArtist = onNavigateToArtist,
                )
            }
        },
    )
}
