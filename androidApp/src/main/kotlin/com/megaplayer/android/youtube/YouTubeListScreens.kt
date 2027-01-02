@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.youtube

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.launch

/** A page with a back arrow, a title and a list. */
@Composable
internal fun YouTubeListPage(
    title: String,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit,
) = YouTubeTitledPage(title, onBack) { padding ->
    LazyColumn(contentPadding = padding, modifier = Modifier.fillMaxSize(), content = content)
}

/** A page with a back arrow, a title and anything below them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun YouTubeTitledPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(MegaPlayerIcons.AutoMirrored.Filled.ArrowBack, "Назад") }
                },
            )
        },
    ) { padding ->
        content(PaddingValues(top = padding.calculateTopPadding(), bottom = LocalMiniPlayerBottomInset.current + 16.dp))
    }
}

class YouTubeHistoryViewModel(
    private val app: Application,
) : AndroidViewModel(app) {
    val feed = YouTubeFeed(viewModelScope)

    init {
        if (YouTubeAccount.isSignedIn) {
            feed.load(more = YouTubeApi::moreBrowse) { YouTubeApi.history() }
        } else {
            loadLocal()
        }
    }

    private fun loadLocal() = feed.load { YouTubePage(YouTubeHistory.watched(app)) }

    fun forget(video: YouTubeVideo) {
        YouTubeHistory.remove(app, video.id)
        feed.remove(video)
    }
}

@Composable
fun YouTubeWatchHistoryScreen(
    actions: YouTubeActions,
    onBack: () -> Unit,
    viewModel: YouTubeHistoryViewModel = viewModel(),
) {
    val listState = rememberLazyGridState()
    LoadMoreEffect(listState, viewModel.feed)
    val signedIn = YouTubeAccount.isSignedIn
    YouTubeTitledPage("История", onBack) { padding ->
        FeedGrid(listState, padding) { layout ->
            feedItems(
                viewModel.feed,
                YouTubeActions(
                    onVideo = actions.onVideo,
                    onChannel = actions.onChannel,
                    onShort = actions.onShort,
                    onForget = if (signedIn) null else viewModel::forget,
                ),
                layout,
                emptyText = "Вы ещё ничего не смотрели",
            )
        }
    }
}

class YouTubePlaylistsViewModel : ViewModel() {
    val feed = YouTubeFeed(viewModelScope).apply { load(more = YouTubeApi::moreBrowse) { YouTubeApi.playlists() } }
}

@Composable
fun YouTubePlaylistsScreen(
    actions: YouTubeActions,
    onBack: () -> Unit,
    viewModel: YouTubePlaylistsViewModel = viewModel(),
) {
    val listState = rememberLazyGridState()
    LoadMoreEffect(listState, viewModel.feed)
    YouTubeTitledPage("Плейлисты", onBack) { padding ->
        FeedGrid(listState, padding) { layout -> feedItems(viewModel.feed, actions, layout, emptyText = "Плейлистов пока нет") }
    }
}

class YouTubeNotificationsViewModel : ViewModel() {
    /** Null while loading. */
    var items by mutableStateOf<List<YouTubeNotification>?>(null)
        private set
    var failed by mutableStateOf(false)
        private set

    fun load() {
        failed = false
        viewModelScope.launch {
            runCatching { YouTubeApi.notifications() }
                .onSuccess {
                    items = it
                    YouTubeAccount.notificationsSeen()
                }.onFailure { failed = true }
        }
    }
}

@Composable
fun YouTubeNotificationsScreen(
    actions: YouTubeActions,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    viewModel: YouTubeNotificationsViewModel = viewModel(),
) {
    val signedIn = YouTubeAccount.isSignedIn
    LaunchedEffect(YouTubeAccount.key) { if (signedIn) viewModel.load() }
    YouTubeListPage("Уведомления", onBack) {
        val notifications = viewModel.items
        when {
            !signedIn -> {
                item { SignInCard(onLogin) }
            }

            viewModel.failed -> {
                item {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Не удалось загрузить уведомления", textAlign = TextAlign.Center)
                        TextButton(onClick = viewModel::load) { Text("Повторить") }
                    }
                }
            }

            notifications == null -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                }
            }

            notifications.isEmpty() -> {
                item {
                    Text(
                        "Уведомлений пока нет",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                }
            }

            else -> {
                items(notifications, key = { it.id }) { NotificationRow(it, actions) }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notification: YouTubeNotification,
    actions: YouTubeActions,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = notification.videoId != null) {
                notification.videoId?.let { actions.onVideo(YouTubeVideo(id = it, title = "", thumbnail = thumbnailUrl(it))) }
            }.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(
            Modifier
                .padding(top = 18.dp, end = 6.dp)
                .size(6.dp)
                .background(if (notification.unread) linkColor else Color.Transparent, CircleShape),
        )
        Avatar("", notification.avatar, Modifier.size(44.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(notification.text, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
            Text(notification.age, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (notification.thumbnail != null) Thumbnail(notification.thumbnail, "", RoundedCornerShape(8.dp), Modifier.width(96.dp))
    }
}
