package com.megaplayer.android.youtube

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import coil3.compose.AsyncImage
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.video.VideoPlayerActivity
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.navigation.Navigator
import com.megaplayer.shared.ui.navigation.Screen

/** The "Музыка | YouTube" switch on top of the Home screen. */
@Composable
fun SectionSwitch(
    youTube: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                .padding(4.dp)
                .selectableGroup(),
    ) {
        SwitchHalf("Музыка", MegaPlayerIcons.Outlined.MusicNote, !youTube, Modifier.weight(1f)) { onSelect(false) }
        SwitchHalf("YouTube", MegaPlayerIcons.Rounded.PlayArrow, youTube, Modifier.weight(1f)) { onSelect(true) }
    }
}

@Composable
private fun SwitchHalf(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (selected) colors.onPrimary else colors.onSurface
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .height(48.dp)
                .clip(CircleShape)
                .background(if (selected) colors.primary else Color.Transparent)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Text(title, color = content, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
internal fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
internal fun PillChips(
    titles: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.selectableGroup(),
    ) {
        itemsIndexed(titles) { index, title ->
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(if (index == selected) colors.secondaryContainer else colors.surfaceContainerHigh)
                        .selectable(selected = index == selected, role = Role.Tab) { onSelect(index) }
                        .padding(horizontal = 16.dp),
            ) {
                Text(
                    title,
                    color = if (index == selected) colors.onSecondaryContainer else colors.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
internal fun Avatar(
    name: String,
    url: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Text(
            name.trim().take(1).uppercase(),
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            fontWeight = FontWeight.Bold,
        )
        if (url != null) {
            AsyncImage(url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun Thumbnail(
    url: String?,
    badge: String,
    shape: Shape,
    modifier: Modifier,
    live: Boolean = false,
    progress: Float? = null,
) {
    Box(
        modifier
            .aspectRatio(16f / 9f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        AsyncImage(url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        val label = if (live) "В эфире" else badge
        if (label.isNotBlank()) {
            Text(
                label,
                color = Color.White,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = if (progress == null) 8.dp else 10.dp)
                        .background(
                            if (live) Color(0xFFC62828) else Color.Black.copy(alpha = 0.8f),
                            RoundedCornerShape(6.dp),
                        ).padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress },
                trackColor = Color.White.copy(alpha = 0.35f),
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
            )
        }
    }
}

/** What can be done with a video from its menu; null hides the entry. */
class YouTubeActions(
    val onVideo: (YouTubeVideo) -> Unit,
    val onChannel: (id: String, name: String) -> Unit,
    val onPlaylist: (YouTubePlaylist) -> Unit = {},
    val onForget: ((YouTubeVideo) -> Unit)? = null,
    val onQueue: (videos: List<YouTubeVideo>, index: Int) -> Unit = { videos, index -> onVideo(videos[index]) },
)

@Composable
private fun VideoMenu(
    video: YouTubeVideo,
    actions: YouTubeActions,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(MegaPlayerIcons.Filled.MoreVert, "Действия с видео", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            video.channelId?.let { id ->
                DropdownMenuItem(text = { Text("На канал") }, onClick = {
                    open = false
                    actions.onChannel(id, video.channel)
                })
            }
            DropdownMenuItem(text = { Text("Поделиться") }, onClick = {
                open = false
                context.shareText(shareUrl(video.id))
            })
            actions.onForget?.let { forget ->
                DropdownMenuItem(text = { Text("Убрать из истории") }, onClick = {
                    open = false
                    forget(video)
                })
            }
        }
    }
}

internal fun shareUrl(videoId: String) = "https://youtu.be/$videoId"

/** A large card with the picture across the whole width. */
@Composable
internal fun VideoCard(
    video: YouTubeVideo,
    actions: YouTubeActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clickable { actions.onVideo(video) }
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
    ) {
        Thumbnail(video.thumbnail, video.length, RoundedCornerShape(16.dp), Modifier.fillMaxWidth(), live = video.isLive)
        Row(Modifier.padding(top = 10.dp)) {
            Avatar(video.channel, video.channelAvatar, Modifier.size(36.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(video.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(video.channel, video.meta).filter(String::isNotBlank).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            VideoMenu(video, actions, Modifier.width(32.dp))
        }
    }
}

/** A compact row with a small picture. [note] replaces the views, for example with the time left. */
@Composable
internal fun VideoRow(
    video: YouTubeVideo,
    actions: YouTubeActions,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    note: String? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable { actions.onVideo(video) }
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Thumbnail(
            video.thumbnail,
            video.length,
            RoundedCornerShape(12.dp),
            Modifier.width(148.dp),
            live = video.isLive,
            progress = progress,
        )
        RowText(video.title, listOf(video.channel, note ?: video.meta), Modifier.weight(1f))
        VideoMenu(video, actions, Modifier.width(36.dp))
    }
}

@Composable
private fun RowText(
    title: String,
    details: List<String>,
    modifier: Modifier,
) {
    Column(modifier.padding(start = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        details.filter(String::isNotBlank).forEach {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: YouTubePlaylist,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Thumbnail(playlist.thumbnail, playlist.count, RoundedCornerShape(12.dp), Modifier.width(148.dp))
        RowText(playlist.title, listOf(playlist.channel, "Плейлист"), Modifier.weight(1f))
    }
}

@Composable
private fun ChannelCard(
    channel: YouTubeChannel,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable(onClick = onClick)
                .padding(14.dp),
    ) {
        Avatar(channel.name, channel.avatar, Modifier.size(56.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(channel.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOf("Канал", channel.subscribers).filter(String::isNotBlank).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The entries of [feed], then its progress, error or "nothing found" line. */
internal fun LazyListScope.feedItems(
    feed: YouTubeFeed,
    actions: YouTubeActions,
    largeVideos: Boolean = false,
    emptyText: String = "Здесь пока ничего нет",
) {
    items(feed.items, key = { "${it::class.simpleName}:${it.id}" }, contentType = { it::class }) { item ->
        when (item) {
            is YouTubeVideo -> if (largeVideos) VideoCard(item, actions) else VideoRow(item, actions)
            is YouTubeChannel -> ChannelCard(item) { actions.onChannel(item.id, item.name) }
            is YouTubePlaylist -> PlaylistRow(item) { actions.onPlaylist(item) }
        }
    }
    item(key = "feed_state") {
        when {
            feed.loading -> {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }

            feed.failed -> {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Не удалось загрузить. Проверьте интернет.", textAlign = TextAlign.Center)
                    TextButton(onClick = feed::retry) { Text("Повторить") }
                }
            }

            feed.items.isEmpty() -> {
                Text(
                    emptyText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
        }
    }
}

/** Loads the next page shortly before the end of the list comes into view. */
@Composable
internal fun LoadMoreEffect(
    state: LazyListState,
    feed: YouTubeFeed,
) {
    LaunchedEffect(state, feed) {
        snapshotFlow {
            val last =
                state.layoutInfo.visibleItemsInfo
                    .lastOrNull()
                    ?.index ?: 0
            // A failed page waits for the button instead of being asked for on every scroll.
            feed.hasMore && !feed.loading && !feed.failed && last >= state.layoutInfo.totalItemsCount - 6
        }.collect { if (it) feed.loadMore() }
    }
}

/** Opens videos in the video player, with the music paused, and pages inside the app. */
@OptIn(UnstableApi::class)
@Composable
fun rememberYouTubeActions(navigator: Navigator): YouTubeActions {
    val context = LocalContext.current
    val music by rememberUpdatedState(LocalPlayerConnection.current)

    return remember(navigator, context) {
        fun play(
            videos: List<YouTubeVideo>,
            index: Int,
        ) {
            music?.pausePlayback()
            VideoPlayerActivity.openYouTube(context, videos, index)
        }
        YouTubeActions(
            onVideo = { play(listOf(it), 0) },
            onChannel = { id, name -> navigator.navigate(Screen.YouTubeChannel(id, name)) },
            onPlaylist = { navigator.navigate(Screen.YouTubePlaylist(it.id, it.title)) },
            onQueue = ::play,
        )
    }
}
