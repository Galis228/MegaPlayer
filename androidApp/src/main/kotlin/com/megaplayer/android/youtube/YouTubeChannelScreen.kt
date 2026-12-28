package com.megaplayer.android.youtube

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.shared.ui.icons.MegaPlayerIcons

class YouTubeChannelViewModel(
    private val channelId: String,
) : ViewModel() {
    var page by mutableStateOf<YouTubeChannelPage?>(null)
        private set
    var selected by mutableIntStateOf(0)
        private set
    val feed = YouTubeFeed(viewModelScope)

    init {
        feed.load(more = ::moreVideos) {
            YouTubeApi.channel(channelId).also { page = it }.videos
        }
    }

    val chips: List<String> get() = page?.let { page -> page.sorts.map { it.title } + listOf("Shorts", "Плейлисты") }.orEmpty()

    fun select(index: Int) {
        val page = page ?: return
        if (index == selected) return
        selected = index
        val sort = page.sorts.getOrNull(index)
        when {
            sort != null -> feed.load(more = ::moreVideos) { moreVideos(sort.token) }
            index == page.sorts.size -> feed.load(more = YouTubeApi::moreShortsOfChannel) { YouTubeApi.channelShorts(channelId) }
            else -> feed.load(more = YouTubeApi::moreBrowse) { YouTubeApi.channelPlaylists(channelId) }
        }
    }

    private suspend fun moreVideos(token: String): YouTubePage {
        val videos = YouTubeApi.moreBrowse(token)
        return page?.let { videos.withChannel(it.channel) } ?: videos
    }
}

@Composable
fun YouTubeChannelScreen(
    channelId: String,
    name: String,
    actions: YouTubeActions,
    onBack: () -> Unit,
    viewModel: YouTubeChannelViewModel = viewModel(key = "youtube-channel-$channelId") { YouTubeChannelViewModel(channelId) },
) {
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, viewModel.feed)
    val page = viewModel.page
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = LocalMiniPlayerBottomInset.current + 16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                Column {
                    if (page != null && page.banner == null) {
                        Spacer(Modifier.statusBarsPadding().height(56.dp))
                    } else {
                        AsyncImage(
                            page?.banner,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                    }
                    ChannelHeader(name, page)
                    page?.let {
                        SubscribeButton(it.channel, Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp))
                    }
                    if (page != null) {
                        PillChips(viewModel.chips, viewModel.selected, viewModel::select, Modifier.padding(bottom = 8.dp))
                    }
                }
            }
            feedItems(viewModel.feed, actions, largeVideos = true)
        }
        IconButton(
            onClick = onBack,
            modifier =
                Modifier
                    .statusBarsPadding()
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape),
        ) {
            Icon(MegaPlayerIcons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color.White)
        }
    }
}

@Composable
private fun ChannelHeader(
    name: String,
    page: YouTubeChannelPage?,
) {
    val title =
        page
            ?.channel
            ?.name
            .orEmpty()
            .ifBlank { name }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
        Avatar(title, page?.channel?.avatar, Modifier.size(68.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (page != null) {
                Text(
                    listOf(page.channel.subscribers, page.videoCount).filter(String::isNotBlank).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

class YouTubePlaylistViewModel(
    playlistId: String,
) : ViewModel() {
    var title by mutableStateOf("")
        private set
    val feed = YouTubeFeed(viewModelScope)

    init {
        feed.load(more = { YouTubeApi.moreBrowse(it) }) {
            YouTubeApi.playlist(playlistId).also { title = it.title }.videos
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubePlaylistScreen(
    playlistId: String,
    title: String,
    actions: YouTubeActions,
    onBack: () -> Unit,
    viewModel: YouTubePlaylistViewModel = viewModel(key = "youtube-playlist-$playlistId") { YouTubePlaylistViewModel(playlistId) },
) {
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, viewModel.feed)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(viewModel.title.ifBlank { title }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(MegaPlayerIcons.AutoMirrored.Filled.ArrowBack, "Назад") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding =
                PaddingValues(top = padding.calculateTopPadding(), bottom = LocalMiniPlayerBottomInset.current + 16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // The rest of the playlist plays after the chosen video.
            val queued =
                YouTubeActions(
                    onVideo = { video ->
                        val videos = viewModel.feed.items.filterIsInstance<YouTubeVideo>()
                        actions.onQueue(videos, videos.indexOfFirst { it.id == video.id })
                    },
                    onChannel = actions.onChannel,
                )
            feedItems(viewModel.feed, queued)
        }
    }
}
