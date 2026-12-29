/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Interactive Search Screen - Complete stuff/app implementation with navigation and actions
 */

package com.megaplayer.android.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.android.LocalPlayerExpanded
import com.megaplayer.android.LocalPlaylistAdder
import com.megaplayer.android.extensions.findActivity
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.playback.resolveIncomingPlaybackSong
import com.megaplayer.android.ui.component.SwipeGestureHandler
import com.megaplayer.android.ui.menu.AlbumMenu
import com.megaplayer.android.ui.menu.ArtistMenu
import com.megaplayer.android.ui.menu.PlaylistMenu
import com.megaplayer.android.ui.menu.PodcastMenu
import com.megaplayer.android.ui.menu.SongMenu
import com.megaplayer.android.ui.utils.playSong
import com.megaplayer.android.ui.utils.withAlbumSongs
import com.megaplayer.android.utils.copyToClipboard
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.viewmodels.SearchSide
import com.megaplayer.android.viewmodels.SearchViewModel
import com.megaplayer.android.youtube.AppSection
import com.megaplayer.android.youtube.YouTubeColorScheme
import com.megaplayer.android.youtube.YouTubePlaylist
import com.megaplayer.android.youtube.YouTubeSearchResults
import com.megaplayer.android.youtube.YouTubeSearchViewModel
import com.megaplayer.android.youtube.YouTubeSection
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.rememberYouTubeActions
import com.megaplayer.android.youtube.thumbnailUrl
import com.megaplayer.shared.api.podcastLoadErrorMessage
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.album_link
import com.megaplayer.shared.generated.resources.artist_link
import com.megaplayer.shared.generated.resources.error_occurred
import com.megaplayer.shared.generated.resources.playlist_link
import com.megaplayer.shared.generated.resources.recognize_music
import com.megaplayer.shared.generated.resources.search_history_removal_failed
import com.megaplayer.shared.generated.resources.share_podcast
import com.megaplayer.shared.generated.resources.share_song
import com.megaplayer.shared.generated.resources.unable_to_load_podcast
import com.megaplayer.shared.generated.resources.voice_search_prompt
import com.megaplayer.shared.generated.resources.voice_search_unavailable
import com.megaplayer.shared.generated.resources.youtube_music
import com.megaplayer.shared.model.AlbumItem
import com.megaplayer.shared.model.ArtistItem
import com.megaplayer.shared.model.EpisodeItem
import com.megaplayer.shared.model.PlaylistItem
import com.megaplayer.shared.model.PodcastItem
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.model.YTItem
import com.megaplayer.shared.model.toSongItem
import com.megaplayer.shared.musiclink.MusicLinkTarget
import com.megaplayer.shared.musiclink.PendingPlaylistImport
import com.megaplayer.shared.musiclink.parseExternalMusicLink
import com.megaplayer.shared.playback.fromPlaylist
import com.megaplayer.shared.playlist.PlaylistCollaboration
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.state.GlobalYouTubeRepository
import com.megaplayer.shared.state.SongLikeState
import com.megaplayer.shared.ui.LocalIsTv
import com.megaplayer.shared.ui.components.CollectionPreviews
import com.megaplayer.shared.ui.components.PopupContent
import com.megaplayer.shared.ui.components.isLikedAsState
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.menu.loadMediaItemSongs
import com.megaplayer.shared.ui.menu.rememberSongWithAlbum
import com.megaplayer.shared.ui.navigation.ContentMaxWidth
import com.megaplayer.shared.ui.navigation.Navigator
import com.megaplayer.shared.ui.navigation.PredictiveNavigationContent
import com.megaplayer.shared.ui.navigation.Screen
import com.megaplayer.shared.ui.screens.SearchBar
import com.megaplayer.shared.ui.screens.SearchScreen
import com.megaplayer.shared.ui.screens.searchScreenText
import com.megaplayer.shared.ui.tv.tvFloatingButton
import com.megaplayer.shared.ui.tv.tvFocusHighlight
import com.megaplayer.shared.utils.ShareUrls
import com.megaplayer.shared.utils.parseYouTubeStartPositionMs
import com.megaplayer.shared.utils.parseYouTubeUrl
import com.metrolist.innertubex.utils.YouTubeUrlParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import com.megaplayer.shared.viewmodels.SearchViewModel as SharedSearchViewModel

/** One search for songs and videos. It looks the same wherever it was opened from. */
@Composable
fun SearchScreen(
    navigator: Navigator,
    floatingActionsBottomInset: State<Dp>,
    initialQuery: String? = null,
    onInitialQueryConsumed: () -> Unit = {},
    onSearchResultsVisible: (Boolean) -> Unit = {},
) {
    MaterialTheme(colorScheme = YouTubeColorScheme) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            SearchPage(navigator, floatingActionsBottomInset, initialQuery, onInitialQueryConsumed, onSearchResultsVisible)
        }
    }
}

/** The switch between the two kinds of results, in the manner of the one between the parts of the app. */
@Composable
internal fun SearchSideSwitch(
    selected: SearchSide,
    onSelect: (SearchSide) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.background(colors.surfaceContainerHigh, CircleShape).padding(3.dp).selectableGroup()) {
        SearchSide.entries.forEach { side ->
            val current = side == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(if (current) colors.primary else Color.Transparent)
                        .tvFocusHighlight(CircleShape, scale = 1f)
                        .selectable(selected = current, role = Role.Tab) { onSelect(side) },
            ) {
                Text(
                    side.title,
                    color = if (current) colors.onPrimary else colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchPage(
    navigator: Navigator,
    floatingActionsBottomInset: State<Dp>,
    initialQuery: String?,
    onInitialQueryConsumed: () -> Unit,
    onSearchResultsVisible: (Boolean) -> Unit,
    searchViewModel: SearchViewModel = koinViewModel(),
    videoViewModel: YouTubeSearchViewModel = viewModel(),
) {
    val voiceSearchPromptText = stringResource(Res.string.voice_search_prompt)
    val voiceSearchUnavailableText = stringResource(Res.string.voice_search_unavailable)
    val shareSongText = stringResource(Res.string.share_song)
    val albumLinkText = stringResource(Res.string.album_link)
    val artistLinkText = stringResource(Res.string.artist_link)
    val playlistLinkText = stringResource(Res.string.playlist_link)
    val youtubeMusicLabel = stringResource(Res.string.youtube_music)

    val searchUiState by searchViewModel.shared.uiState.collectAsState()
    val query = searchUiState.query
    val text = searchScreenText()
    val isQuerySubmitted = searchUiState.isQuerySubmitted
    val videoActions = rememberYouTubeActions(navigator)
    val songResults = rememberLazyListState()
    val videoResults = rememberLazyListState()
    val sides = searchViewModel.sides
    val openedFrom = if (YouTubeSection.current(LocalContext.current) == AppSection.Music) SearchSide.Music else SearchSide.Video
    remember(sides, openedFrom) { sides.open(openedFrom) }
    val isSubmitted = sides.submitted != null
    val isResultsPage = sides.resultsOpen

    fun searchOpenSide() {
        val wanted = sides.takeQuery() ?: return
        when (sides.side) {
            SearchSide.Music -> {
                songResults.requestScrollToItem(0)
                searchViewModel.shared.searchQuery(wanted)
            }

            SearchSide.Video -> {
                videoResults.requestScrollToItem(0)
                videoViewModel.search(wanted)
            }
        }
    }
    LaunchedEffect(openedFrom) { searchOpenSide() }
    LaunchedEffect(query, isQuerySubmitted) {
        if (isQuerySubmitted && isSubmitted && sides.side == SearchSide.Music && query != sides.submitted) sides.replaced(query)
    }
    val selectedFilterState = searchUiState.selectedFilter

    LaunchedEffect(isResultsPage) {
        onSearchResultsVisible(isResultsPage)
    }

    val playerConnection = LocalPlayerConnection.current
    val currentSong by playerConnection?.currentSong?.collectAsState() ?: remember { mutableStateOf(null) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState() ?: remember { mutableStateOf(false) }
    val itemContainer: @Composable (YTItem, @Composable () -> Unit) -> Unit = { item, content ->
        if (item is SongItem) {
            SwipeGestureHandler(
                onSwipeLeft = { playerConnection?.addToQueue(item) },
                onSwipeRight = { playerConnection?.addToQueue(item, playNext = true) },
                enabled = playerConnection != null && Settings.shared.swipeToSong,
                content = content,
            )
        } else {
            content()
        }
    }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val historyRemovalFailed = stringResource(Res.string.search_history_removal_failed)
    LaunchedEffect(searchUiState.historyMutationFailures) {
        if (searchUiState.historyMutationFailures > 0) Toast.makeText(context, historyRemovalFailed, Toast.LENGTH_LONG).show()
    }

    val addToPlaylist = LocalPlaylistAdder.current
    var showSongMenu by remember { mutableStateOf<SongItem?>(null) }
    var showAlbumMenu by remember { mutableStateOf<AlbumItem?>(null) }
    var showArtistMenu by remember { mutableStateOf<ArtistItem?>(null) }
    var showPlaylistMenu by remember { mutableStateOf<PlaylistItem?>(null) }
    var showPodcastMenu by remember { mutableStateOf<PodcastItem?>(null) }

    fun withPodcastSongs(
        podcast: PodcastItem,
        action: (List<SongItem>) -> Unit,
    ) {
        scope.launch {
            try {
                val songs = loadMediaItemSongs(podcast)
                if (songs.isEmpty()) {
                    Toast.makeText(context, getString(Res.string.unable_to_load_podcast), Toast.LENGTH_SHORT).show()
                } else {
                    action(songs)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Toast.makeText(context, getString(failure.podcastLoadErrorMessage), Toast.LENGTH_LONG).show()
            }
        }
    }

    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val isTv = LocalIsTv.current
    val density = LocalDensity.current
    val fullWindowWidth =
        with(density) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        }
    val safeStartPadding =
        WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .asPaddingValues()
            .calculateStartPadding(LocalLayoutDirection.current)
    val imeBottomInset = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val isImeVisible = imeBottomInset > 0.dp
    val bottomOverlayInset = maxOf(imeBottomInset, miniPlayerInset)
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val voiceSearchEnabled = Settings.shared.voiceSearchEnabled
    val isPlayerExpanded = LocalPlayerExpanded.current
    var showFloatingAction by remember { mutableStateOf(true) }

    val dismissKeyboardAndFocus = {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
    }

    DisposableEffect(searchViewModel, context) {
        onDispose {
            if (context.findActivity()?.isChangingConfigurations != true) {
                searchViewModel.hasRequestedInitialFocus = false
                searchViewModel.shared.cancelMusicLink()
                sides.leave()
            }
            dismissKeyboardAndFocus()
            onSearchResultsVisible(false)
        }
    }

    val fabNestedScrollConnection =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source == NestedScrollSource.UserInput) {
                        when {
                            available.y < -1f -> showFloatingAction = false
                            available.y > 1f -> showFloatingAction = true
                        }
                    }
                    return Offset.Zero
                }
            }
        }

    val returnToMainSearch = {
        dismissKeyboardAndFocus()
        sides.close()
        searchViewModel.hasRequestedInitialFocus = false
        selectedFilterState?.let { searchViewModel.shared.clearFilter() }
        searchViewModel.shared.resetSearch()
    }

    LaunchedEffect(Unit) {
        searchViewModel.shared.refreshSearchHistory()
    }

    val openVideoUrl: (YouTubeUrlParser.ParsedUrl) -> Unit = { parsed ->
        when (parsed) {
            is YouTubeUrlParser.ParsedUrl.Video -> {
                videoActions.onVideo(YouTubeVideo(parsed.id, title = "", thumbnail = thumbnailUrl(parsed.id)))
            }

            is YouTubeUrlParser.ParsedUrl.Playlist -> {
                videoActions.onPlaylist(YouTubePlaylist(parsed.id, title = ""))
            }

            is YouTubeUrlParser.ParsedUrl.Artist -> {
                videoActions.onChannel(parsed.id, "")
            }

            is YouTubeUrlParser.ParsedUrl.Album -> {
                navigator.navigate(Screen.Album(parsed.id))
            }
        }
    }

    val routeYouTubeUrl: (String) -> Boolean = route@{ text ->
        dismissKeyboardAndFocus()
        val parsed = parseYouTubeUrl(text)
        // On the video side a link opens as a video, unless it comes from YouTube Music.
        if (parsed != null && sides.side == SearchSide.Video && !text.contains("music.youtube.com", ignoreCase = true)) {
            searchViewModel.shared.resetSearch()
            openVideoUrl(parsed)
            return@route true
        }
        when (parsed) {
            null -> {
                false
            }

            is YouTubeUrlParser.ParsedUrl.Video -> {
                scope.launch {
                    val song =
                        resolveIncomingPlaybackSong(
                            videoId = parsed.id,
                            fallbackArtist = youtubeMusicLabel,
                            loadMetadata = GlobalYouTubeRepository.instance::getSongMetadata,
                            loadPlayerInformation = GlobalYouTubeRepository.instance::getSongPlayerInformation,
                        )
                    playerConnection?.playSong(song, "", startPositionMs = parseYouTubeStartPositionMs(text))
                }
                searchViewModel.shared.resetSearch()
                true
            }

            is YouTubeUrlParser.ParsedUrl.Playlist -> {
                searchViewModel.shared.resetSearch()
                PlaylistCollaboration.offerInvite(text)
                navigator.navigate(Screen.Playlist(parsed.id))
                true
            }

            is YouTubeUrlParser.ParsedUrl.Album -> {
                searchViewModel.shared.resetSearch()
                navigator.navigate(Screen.Album(parsed.id))
                true
            }

            is YouTubeUrlParser.ParsedUrl.Artist -> {
                searchViewModel.shared.resetSearch()
                navigator.navigate(Screen.Artist(parsed.id))
                true
            }
        }
    }

    val submitSearch: (String) -> Unit = { searchText ->
        val normalized = searchText.trim()
        if (normalized.isNotEmpty()) {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
            if (routeYouTubeUrl(normalized)) {
                sides.close()
            } else {
                // Links of other music services lead to songs only.
                if (parseExternalMusicLink(normalized) != null) sides.choose(SearchSide.Music)
                sides.submit(normalized)
                if (sides.side == SearchSide.Video) searchViewModel.shared.holdQuery(normalized)
                searchOpenSide()
            }
        }
    }

    val openItem: (YTItem) -> Unit = { item ->
        dismissKeyboardAndFocus()
        when (item) {
            is SongItem -> {
                searchViewModel.shared.addPlayedSearchSong(item)
                playSong(item, playerConnection, scope)
            }

            is AlbumItem -> {
                navigator.navigate(Screen.Album(item.id))
            }

            is ArtistItem -> {
                CollectionPreviews.record(item)
                navigator.navigate(Screen.Artist(item.id))
            }

            is PlaylistItem -> {
                navigator.navigate(Screen.Playlist(item.id, thumbnailHint = item.thumbnail))
            }

            is PodcastItem -> {
                navigator.navigate(Screen.Podcast(item.id))
            }

            is EpisodeItem -> {
                playSong(item.toSongItem(), playerConnection, scope)
            }

            else -> {}
        }
    }

    val musicLinkTarget = searchUiState.musicLinkTarget
    LaunchedEffect(musicLinkTarget, playerConnection) {
        // A shared link can start the app, so the player may connect after the link is ready.
        if (musicLinkTarget == null || playerConnection == null) return@LaunchedEffect
        returnToMainSearch()
        // Keep the keyboard closed, because this return is not the user asking for another search.
        searchViewModel.hasRequestedInitialFocus = true
        when (musicLinkTarget) {
            is MusicLinkTarget.Item -> {
                openItem(musicLinkTarget.item)
            }

            is MusicLinkTarget.Playlist -> {
                PendingPlaylistImport.open(musicLinkTarget.url)
                navigator.navigate(Screen.PlaylistImport)
            }

            is MusicLinkTarget.Search -> {
                submitSearch(musicLinkTarget.query)
            }
        }
    }

    val voiceSearchLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                    ?.let(submitSearch)
            }
        }

    val launchVoiceSearch = {
        val intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, voiceSearchPromptText)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
        if (intent.resolveActivity(context.packageManager) != null) {
            voiceSearchLauncher.launch(intent)
        } else {
            Toast.makeText(context, voiceSearchUnavailableText, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(initialQuery) {
        val queryFromIntent = initialQuery?.trim().orEmpty()
        if (queryFromIntent.isNotEmpty() && (queryFromIntent != query || sides.side != SearchSide.Music)) {
            // These requests come from other apps and from the recognition of music.
            sides.choose(SearchSide.Music)
            submitSearch(queryFromIntent)
        }
        // Clearing the request lets the same link search again after the query changes.
        if (initialQuery != null) onInitialQueryConsumed()
    }

    LaunchedEffect(isSubmitted, initialQuery, isTv, isPlayerExpanded) {
        if (isTv || isPlayerExpanded) {
            keyboardController?.hide()
        } else if (!isSubmitted && initialQuery.isNullOrBlank()) {
            if (!searchViewModel.hasRequestedInitialFocus && query.isEmpty()) {
                searchViewModel.hasRequestedInitialFocus = true
                focusRequester.requestFocus()
            }
        }
    }

    LaunchedEffect(isSubmitted) {
        if (isSubmitted) {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
    ) { paddingValues ->
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .nestedScroll(fabNestedScrollConnection),
            contentAlignment = Alignment.TopCenter,
        ) {
            val searchBarEndPadding =
                if (isResultsPage) {
                    safeStartPadding
                } else {
                    (fullWindowWidth - maxWidth).coerceAtLeast(0.dp)
                }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .widthIn(max = ContentMaxWidth)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .then(
                            if (isResultsPage) {
                                Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            } else {
                                Modifier
                            },
                        ),
            ) {
                SearchBar(
                    query = query,
                    onQueryChange = { text ->
                        sides.edit()
                        searchViewModel.shared.onQueryChange(text)
                    },
                    onSearch = submitSearch,
                    onClear = {
                        sides.edit()
                        searchViewModel.shared.onQueryChange("")
                        focusRequester.requestFocus()
                    },
                    onBack = {
                        if (isResultsPage) {
                            returnToMainSearch()
                        } else if (!navigator.goBack()) {
                            navigator.navigateToRoot(Screen.Home)
                        }
                    },
                    onMicrophoneClick =
                        if (voiceSearchEnabled || sides.side == SearchSide.Video) {
                            launchVoiceSearch
                        } else {
                            { navigator.openRecognition() }
                        },
                    microphoneContentDescription = text.microphoneContentDescription,
                    // Always with the arrow: the search is a page that is opened and left, not a tab.
                    isQuerySubmitted = true,
                    focusRequester = focusRequester,
                    placeholder = "Искать песни и видео",
                    backLabel = text.back,
                    clearLabel = text.clear,
                    modifier = Modifier.padding(top = 4.dp, end = searchBarEndPadding),
                )
                SearchSideSwitch(
                    selected = sides.side,
                    onSelect = { side ->
                        sides.choose(side)
                        searchOpenSide()
                    },
                    modifier =
                        Modifier
                            .padding(start = 16.dp, top = 8.dp, end = 16.dp + searchBarEndPadding)
                            .widthIn(max = 420.dp)
                            .fillMaxWidth(),
                )
                PredictiveNavigationContent(
                    targetState = isResultsPage,
                    previousState = false,
                    backEnabled = isResultsPage,
                    onBack = returnToMainSearch,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { results ->
                    if (results && isSubmitted && sides.side == SearchSide.Video) {
                        YouTubeSearchResults(videoViewModel, videoActions, videoResults, bottomPadding = bottomOverlayInset + 24.dp)
                        return@PredictiveNavigationContent
                    }
                    val shownState =
                        if (results || !isResultsPage) {
                            searchUiState
                        } else {
                            searchUiState.copy(query = "", isQuerySubmitted = false, hasSearched = false, searchSuggestions = null)
                        }
                    SearchScreen(
                        uiState = if (sides.side == SearchSide.Music) shownState else shownState.withoutSongs(),
                        text = text,
                        onQueryChange = {},
                        onSearch = submitSearch,
                        onBack = returnToMainSearch,
                        onVideoItemClick = { item ->
                            dismissKeyboardAndFocus()
                            if (item is SongItem) {
                                searchViewModel.shared.addPlayedSearchSong(item)
                                playSong(item, playerConnection, scope, startVideo = true)
                            }
                        },
                        onItemClick = openItem,
                        onPlaylistPlay = { playlist ->
                            dismissKeyboardAndFocus()
                            playerConnection?.playPlaylist(playlist.id, playlist.title)
                        },
                        onAlbumPlay = { album ->
                            dismissKeyboardAndFocus()
                            playerConnection?.playAlbum(album.id, album.title)
                        },
                        onItemLongClick = { item ->
                            when (item) {
                                is SongItem -> showSongMenu = item
                                is AlbumItem -> showAlbumMenu = item
                                is ArtistItem -> showArtistMenu = item
                                is PlaylistItem -> showPlaylistMenu = item
                                is PodcastItem -> showPodcastMenu = item
                                else -> Unit
                            }
                        },
                        onSongSave = { addToPlaylist(listOf(it)) },
                        onHistoryItemClick = submitSearch,
                        onHistoryItemInsert = { historyItem ->
                            sides.edit()
                            searchViewModel.shared.onQueryChange(historyItem)
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        },
                        onRemoveHistoryItem = searchViewModel.shared::removeSearchHistoryItem,
                        onClearHistory = searchViewModel.shared::clearSearchHistory,
                        onRemoveRecentItem = searchViewModel.shared::removeRecentPlayedSearchSong,
                        onClearRecentItems = searchViewModel.shared::clearRecentPlayedSearchSongs,
                        onFilterSelected = { filter ->
                            if (filter == null) searchViewModel.shared.clearFilter() else searchViewModel.shared.searchFiltered(filter)
                        },
                        onLoadMore = searchViewModel.shared::loadMoreFilteredResults,
                        onRetryLoadMore = searchViewModel.shared::retryLoadMoreFilteredResults,
                        currentSongId = currentSong?.id,
                        isPlaying = isPlaying,
                        contentPadding = PaddingValues(bottom = bottomOverlayInset + 24.dp),
                        onArtistClick = { artistId ->
                            dismissKeyboardAndFocus()
                            navigator.navigate(Screen.Artist(artistId))
                        },
                        onShuffleClick = { item ->
                            dismissKeyboardAndFocus()
                            if (item is ArtistItem) {
                                scope.launch {
                                    GlobalYouTubeRepository.instance.getArtistSongs(item.id).takeIf { it.isNotEmpty() }?.let {
                                        playerConnection?.shuffleQueue(it, item.title, songsOnly = true)
                                    }
                                }
                            }
                        },
                        onMixClick = { item ->
                            dismissKeyboardAndFocus()
                            if (item is ArtistItem) {
                                scope.launch {
                                    val songs = GlobalYouTubeRepository.instance.startArtistRadio(item.id)
                                    if (songs.isEmpty()) {
                                        Toast.makeText(context, getString(Res.string.error_occurred), Toast.LENGTH_SHORT).show()
                                    } else {
                                        val title = "${item.title} Radio"
                                        playerConnection?.playQueue(songs.fromPlaylist(id = null, title = title), 0, title)
                                    }
                                }
                            }
                        },
                        itemContainer = itemContainer,
                        showSearchBar = false,
                        resultsState = songResults,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            AnimatedVisibility(
                visible = sides.side == SearchSide.Music && !isSubmitted && (isTv || showFloatingAction) && !isImeVisible,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = maxOf(imeBottomInset, floatingActionsBottomInset.value) + 16.dp),
            ) {
                FloatingActionButton(
                    modifier = Modifier.tvFloatingButton(),
                    onClick = { navigator.openRecognition() },
                    shape = RoundedCornerShape(12.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = MegaPlayerIcons.Outlined.AudioCapture,
                        contentDescription = stringResource(Res.string.recognize_music),
                    )
                }
            }
        }
    }

    PopupContent(showSongMenu) { selectedSong ->
        val song = rememberSongWithAlbum(selectedSong)
        SongMenu(
            song = song,
            isLiked = SongLikeState.isLikedAsState(song.id),
            onDismiss = { showSongMenu = null },
            onStartRadio = playerConnection?.let { connection -> { connection.startRadio(song) } },
            onPlayNext = { playerConnection?.addToQueue(song, playNext = true) },
            onAddToQueue = { playerConnection?.addToQueue(song) },
            onLike = { SongLikeState.toggleLike(song) },
            onShare = {
                context.shareText(ShareUrls.song(song.id), shareSongText)
            },
            onGoToAlbum = song.album?.id?.let { albumId -> { navigator.navigate(Screen.Album(albumId)) } },
            onGoToArtist = { navigator.navigate(Screen.Artist(it)) },
        )
    }

    PopupContent(showAlbumMenu) { album ->
        AlbumMenu(
            album = album,
            onDismiss = { showAlbumMenu = null },
            onPlay = {
                showAlbumMenu = null
                playerConnection?.playAlbum(album.id, album.title)
            },
            onAddToQueue = {
                showAlbumMenu = null
                scope.withAlbumSongs(album) { songs -> playerConnection?.addToQueue(songs) }
            },
            onShare = {
                showAlbumMenu = null
                context.copyToClipboard(albumLinkText, ShareUrls.album(album.id))
            },
        )
    }

    showArtistMenu?.let { artist ->
        ArtistMenu(
            artist = artist,
            onDismiss = { showArtistMenu = null },
            onShuffle = {
                showArtistMenu = null
                scope.launch {
                    GlobalYouTubeRepository.instance.getArtistSongs(artist.id).takeIf { it.isNotEmpty() }?.let {
                        playerConnection?.shuffleQueue(it, artist.title, songsOnly = true)
                    }
                }
            },
            onShare = {
                showArtistMenu = null
                context.copyToClipboard(artistLinkText, ShareUrls.artist(artist.id))
            },
        )
    }

    showPodcastMenu?.let { podcast ->
        val sharePodcastText = stringResource(Res.string.share_podcast)
        PodcastMenu(
            podcast = podcast,
            onDismiss = { showPodcastMenu = null },
            onPlay = { withPodcastSongs(podcast) { playerConnection?.playQueue(it, queueTitle = podcast.title, finite = true) } },
            onShuffle = { withPodcastSongs(podcast) { playerConnection?.shuffleQueue(it, podcast.title, finite = true) } },
            onPlayNext = { withPodcastSongs(podcast) { playerConnection?.addToQueue(it, playNext = true) } },
            onAddToQueue = { withPodcastSongs(podcast) { playerConnection?.addToQueue(it) } },
            onShare = {
                context.shareText(ShareUrls.podcast(podcast.id), sharePodcastText)
            },
        )
    }

    showPlaylistMenu?.let { playlist ->
        PlaylistMenu(
            playlist = playlist,
            onDismiss = { showPlaylistMenu = null },
            onPlay = {
                showPlaylistMenu = null
                playerConnection?.playPlaylist(playlist.id, playlist.title)
            },
            onShuffle = {
                showPlaylistMenu = null
                playerConnection?.playPlaylist(playlist.id, playlist.title, shuffle = true)
            },
            onShare = {
                showPlaylistMenu = null
                context.copyToClipboard(
                    playlistLinkText,
                    ShareUrls.playlist(playlist.id),
                )
            },
        )
    }
}

/** The page with recent and suggested queries, which both sides share, for the videos. */
private fun SharedSearchViewModel.SearchUiState.withoutSongs() =
    copy(
        isQuerySubmitted = false,
        recentSearchItems = emptyList(),
        searchSuggestions = searchSuggestions?.copy(recommendedItems = emptyList()),
    )
