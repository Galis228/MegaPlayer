package com.megaplayer.android.youtube

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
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
import com.megaplayer.android.video.InAppVideo
import com.megaplayer.android.youtube.download.DownloadSheet
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.navigation.Navigator
import com.megaplayer.shared.ui.navigation.Screen

/** The "Музыка | YouTube | Shorts | TikTok" switch on top. */
@Composable
fun SectionSwitch(
    selected: AppSection,
    onSelect: (AppSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .background(colors.surfaceContainerHigh, CircleShape)
                .padding(3.dp)
                .selectableGroup(),
    ) {
        AppSection.entries.forEach { section ->
            val current = section == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(if (current) colors.primary else Color.Transparent)
                        .selectable(selected = current, role = Role.Tab) { onSelect(section) },
            ) {
                Text(
                    section.title,
                    color = if (current) colors.onPrimary else colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    softWrap = false,
                    // Four names are tight on a narrow phone or with large letters.
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.titleSmall.fontSize),
                    modifier = Modifier.padding(horizontal = 5.dp),
                )
            }
        }
    }
}

/** The switch with the bell and the search, on top of every page of the YouTube part. */
@Composable
internal fun YouTubeTopBar(
    selected: AppSection,
    actions: YouTubeActions,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .height(60.dp)
                .padding(start = 12.dp, end = 4.dp),
    ) {
        SectionSwitch(selected, actions.onSection, Modifier.weight(1f).widthIn(max = 420.dp))
        IconButton(onClick = actions.onNotifications, modifier = Modifier.padding(start = 2.dp)) {
            val unseen = YouTubeAccount.unseenNotifications
            BadgedBox(badge = {
                if (unseen > 0) {
                    Badge(containerColor = YouTubeRed, contentColor = Color.White) { Text(if (unseen > 99) "99+" else "$unseen") }
                }
            }) { Icon(MegaPlayerIcons.Outlined.NotificationsNone, "Уведомления", tint = MaterialTheme.colorScheme.onSurface) }
        }
        IconButton(onClick = actions.onSearch) {
            Icon(MegaPlayerIcons.Outlined.Search, "Поиск", tint = MaterialTheme.colorScheme.onSurface)
        }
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
        modifier = modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.selectableGroup(),
    ) {
        itemsIndexed(titles) { index, title ->
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .height(48.dp)
                        .selectable(
                            selected = index == selected,
                            interactionSource = null,
                            indication = null,
                            role = Role.Tab,
                        ) { onSelect(index) },
            ) {
                Text(
                    title,
                    color = if (index == selected) colors.onPrimary else colors.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    modifier =
                        Modifier
                            .background(
                                if (index == selected) colors.primary else colors.surfaceContainerHigh,
                                RoundedCornerShape(9.dp),
                            ).padding(horizontal = 13.dp, vertical = 8.dp),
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
internal fun Thumbnail(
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
                            if (live) Color(0xFFCC0000) else Color.Black.copy(alpha = 0.8f),
                            RoundedCornerShape(6.dp),
                        ).padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress },
                color = YouTubeRed,
                trackColor = Color.White.copy(alpha = 0.35f),
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
            )
        }
    }
}

/** Where the entries of YouTube lists lead. */
class YouTubeActions(
    val onVideo: (YouTubeVideo) -> Unit,
    val onChannel: (id: String, name: String) -> Unit,
    val onPlaylist: (YouTubePlaylist) -> Unit = {},
    val onForget: ((YouTubeVideo) -> Unit)? = null,
    val onQueue: (videos: List<YouTubeVideo>, index: Int) -> Unit = { videos, index -> onVideo(videos[index]) },
    val onShort: (YouTubeShort) -> Unit = {},
    val onSection: (AppSection) -> Unit = {},
    val onNotifications: () -> Unit = {},
    val onSearch: () -> Unit = {},
)

@Composable
private fun VideoMenu(
    video: YouTubeVideo,
    actions: YouTubeActions,
    onHide: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    @Composable
    fun entry(
        title: String,
        onClick: () -> Unit,
    ) = DropdownMenuItem(text = { Text(title) }, onClick = {
        open = false
        onClick()
    })
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(MegaPlayerIcons.Filled.MoreVert, "Действия с видео", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            entry("В «Посмотреть позже»") { YouTubeAccount.addToWatchLater(context, video.id) }
            entry("Скачать") { saving = true }
            entry("Поделиться") { context.shareText(shareUrl(video.id)) }
            video.channelId?.let { id -> entry("На канал") { actions.onChannel(id, video.channel) } }
            if (onHide != null) {
                entry("Не интересует") {
                    onHide()
                    video.dismissToken?.let { YouTubeAccount.notInterested(context, it) }
                }
            }
            actions.onForget?.let { forget -> entry("Убрать из истории") { forget(video) } }
        }
        if (saving) DownloadSheet(video) { saving = false }
    }
}

internal fun shareUrl(videoId: String) = "https://youtu.be/$videoId"

/** A large card with the picture from edge to edge. */
@Composable
internal fun VideoCard(
    video: YouTubeVideo,
    actions: YouTubeActions,
    modifier: Modifier = Modifier,
    onHide: (() -> Unit)? = null,
) {
    Column(modifier.clickable { actions.onVideo(video) }.padding(bottom = 18.dp)) {
        Thumbnail(
            video.thumbnail,
            video.length,
            RectangleShape,
            Modifier.fillMaxWidth(),
            live = video.isLive,
            progress = video.watched?.let { it / 100f },
        )
        Row(Modifier.padding(start = 12.dp, top = 12.dp)) {
            Avatar(
                video.channel,
                video.channelAvatar,
                Modifier.size(40.dp).clickable(enabled = video.channelId != null, onClickLabel = "На канал") {
                    video.channelId?.let { actions.onChannel(it, video.channel) }
                },
            )
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
                Text(
                    video.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(video.channel, video.meta).filter(String::isNotBlank).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            VideoMenu(video, actions, onHide, Modifier.width(44.dp))
        }
    }
}

/** A compact row with a small picture. [note] replaces the views, for example with the time left. */
@Composable
internal fun VideoRow(
    video: YouTubeVideo,
    actions: YouTubeActions,
    modifier: Modifier = Modifier,
    progress: Float? = video.watched?.let { it / 100f },
    note: String? = null,
    onHide: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable { actions.onVideo(video) }
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Thumbnail(
            video.thumbnail,
            video.length,
            RoundedCornerShape(10.dp),
            Modifier.width(158.dp),
            live = video.isLive,
            progress = progress,
        )
        RowText(video.title, listOf(video.channel, note ?: video.meta), Modifier.weight(1f))
        VideoMenu(video, actions, onHide, Modifier.width(44.dp))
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
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Thumbnail(playlist.thumbnail, playlist.count, RoundedCornerShape(10.dp), Modifier.width(158.dp))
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
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Avatar(channel.name, channel.avatar, Modifier.size(56.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(channel.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOf("Канал", channel.subscribers).filter(String::isNotBlank).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** White "Подписаться", or the quiet "Вы подписаны" that asks before leaving the channel. */
@Composable
internal fun SubscribeButton(
    channel: YouTubeChannel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var asking by remember { mutableStateOf(false) }
    if (YouTubeAccount.isSubscribed(channel)) {
        FilledTonalButton(onClick = { asking = true }, modifier = modifier) { Text("Вы подписаны", maxLines = 1) }
    } else {
        Button(onClick = { YouTubeAccount.setSubscribed(context, channel, true) }, modifier = modifier) {
            Text("Подписаться", maxLines = 1)
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Отписаться от канала?") },
            text = { Text(channel.name) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    YouTubeAccount.setSubscribed(context, channel, false)
                }) { Text("Отписаться") }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Отмена") } },
        )
    }
}

/** A picture of a short video with its title and views over it. */
@Composable
internal fun ShortCard(
    short: YouTubeShort,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .aspectRatio(9f / 15f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(short.thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                .padding(start = 10.dp, end = 10.dp, top = 34.dp, bottom = 10.dp),
        ) {
            Text(
                short.title,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (short.views.isNotBlank()) Text(short.views, color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }
}

@Composable
private fun ShortsShelf(
    shorts: List<YouTubeShort>,
    actions: YouTubeActions,
) {
    Column(Modifier.padding(bottom = 18.dp)) {
        SectionTitle("Shorts")
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shorts, key = { it.id }) { short -> ShortCard(short, { actions.onShort(short) }, Modifier.width(154.dp)) }
        }
    }
}

/** The entries of [feed] with its shelf of short videos, then its progress, error or "nothing found" line. */
internal fun LazyListScope.feedItems(
    feed: YouTubeFeed,
    actions: YouTubeActions,
    largeVideos: Boolean = false,
    emptyText: String = "Здесь пока ничего нет",
    canHide: Boolean = false,
    filter: (YouTubeVideo) -> Boolean = { true },
) {
    val all = feed.items.filter { it !is YouTubeVideo || filter(it) }
    val shown = all.filter { it !is YouTubeShort }

    fun entries(list: List<YouTubeItem>) =
        items(list, key = { "${it::class.simpleName}:${it.id}" }, contentType = { it::class }) { item ->
            when (item) {
                is YouTubeVideo -> {
                    val hide = if (canHide) ({ feed.remove(item) }) else null
                    if (largeVideos) VideoCard(item, actions, onHide = hide) else VideoRow(item, actions, onHide = hide)
                }

                is YouTubeChannel -> {
                    ChannelCard(item) { actions.onChannel(item.id, item.name) }
                }

                is YouTubePlaylist -> {
                    PlaylistRow(item) { actions.onPlaylist(item) }
                }

                // Shown in rows of two below.
                is YouTubeShort -> {
                    Unit
                }
            }
        }

    fun shorts(list: List<YouTubeShort>) =
        items(list.chunked(2), key = { "Shorts:${it.first().id}" }) { pair ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp),
            ) {
                pair.forEach { short -> ShortCard(short, { actions.onShort(short) }, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    val shortVideos = all.filterIsInstance<YouTubeShort>()
    if (shortVideos.isNotEmpty()) shorts(shortVideos)
    val beforeShorts = if (feed.shorts.isEmpty()) 0 else 1
    entries(shown.take(beforeShorts))
    if (feed.shorts.isNotEmpty()) item(key = "shorts") { ShortsShelf(feed.shorts, actions) }
    entries(shown.drop(beforeShorts))
    feedState(feed, isEmpty = all.isEmpty() && feed.shorts.isEmpty(), emptyText)
}

internal fun LazyListScope.feedState(
    feed: YouTubeFeed,
    isEmpty: Boolean,
    emptyText: String,
) = // Alone in the list it must not hold the scroll position, or the loaded entries would appear above the screen.
    item(key = if (isEmpty) "feed_empty" else "feed_state") {
        when {
            feed.loading -> {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }

            feed.failed -> {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (feed.signedOut) {
                            "YouTube не узнал ваш аккаунт. Выйдите и войдите заново во вкладке «Вы»."
                        } else {
                            "Не удалось загрузить. Проверьте интернет."
                        },
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = feed::retry) { Text("Повторить") }
                }
            }

            isEmpty && !feed.hasMore -> {
                Text(
                    emptyText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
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

/** Opens videos over the app, with the music paused, and pages inside the app. */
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
            InAppVideo.open(context, videos, index)
        }

        fun open(section: AppSection) {
            YouTubeSection.select(context, section)
            navigator.navigateToRoot(Screen.Home)
        }
        YouTubeActions(
            onVideo = { play(listOf(it), 0) },
            onChannel = { id, name -> navigator.navigate(Screen.YouTubeChannel(id, name)) },
            onPlaylist = { navigator.navigate(Screen.YouTubePlaylist(it.id, it.title)) },
            onQueue = ::play,
            onShort = {
                YouTubeSection.startShort = it
                open(AppSection.Shorts)
            },
            onSection = ::open,
            onNotifications = { navigator.navigate(Screen.YouTubeNotifications) },
            onSearch = { navigator.navigateToRoot(Screen.Search) },
        )
    }
}
