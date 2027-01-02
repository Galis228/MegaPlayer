package com.megaplayer.android.youtube

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.megaplayer.android.utils.startActivitySafely
import com.megaplayer.shared.ui.components.listAppearance
import com.megaplayer.shared.ui.components.loadingShimmer
import com.megaplayer.shared.ui.icons.MegaPlayerIcons

/** Tells whether [tab] of the channel can be opened, and opens it. */
internal class ChannelTabs(
    val has: (YouTubeChannelTab) -> Boolean,
    val open: (YouTubeChannelTab) -> Unit,
)

/** The first page of a channel or its posts. */
internal fun LazyGridScope.channelItems(
    feed: YouTubeFeed,
    actions: YouTubeActions,
    tabs: ChannelTabs,
    layout: FeedLayout,
) {
    val columns = layout.columns
    items(
        feed.items,
        key = { "${it::class.simpleName}:${it.id}" },
        span = { GridItemSpan(maxLineSpan) },
        contentType = { it::class },
    ) { item ->
        // A line is as wide as the list, its contents are as wide as they want.
        Column {
            when (item) {
                is YouTubeTrailer -> TrailerCard(item, actions, beside = columns > 1)
                is YouTubeShelf -> Shelf(item, actions, tabs, columns)
                is YouTubePost -> PostCard(item, actions)
                is YouTubeVideo -> VideoRow(item, actions, showChannel = false)
                else -> ShelfEntry(item, actions, Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
    }
    feedState(feed, isEmpty = feed.items.isEmpty(), "Здесь пока ничего нет")
}

/** The text is under the picture, or [beside] it where a picture across the list would not fit the screen. */
@Composable
private fun TrailerCard(
    trailer: YouTubeTrailer,
    actions: YouTubeActions,
    beside: Boolean,
) {
    val video = trailer.video
    val card = Modifier.listAppearance().clickable { actions.onVideo(video) }.padding(12.dp)
    val shape = RoundedCornerShape(12.dp)
    if (beside) {
        Row(card.fillMaxWidth()) {
            Thumbnail(video.thumbnail, video.length, shape, Modifier.weight(1f))
            TrailerText(trailer, Modifier.weight(1f).padding(start = 16.dp))
        }
    } else {
        Column(card) {
            Thumbnail(video.thumbnail, video.length, shape, Modifier.fillMaxWidth())
            TrailerText(trailer, Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun TrailerText(
    trailer: YouTubeTrailer,
    modifier: Modifier,
) {
    val video = trailer.video
    Column(modifier) {
        Text(
            video.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Detail(video.meta)
        if (video.sponsorsOnly) SponsorsOnlyLabel()
        Detail(
            trailer.description
                .lines()
                .filter(String::isNotBlank)
                .joinToString(" "),
            Modifier.padding(top = 4.dp),
            maxLines = 3,
        )
    }
}

@Composable
private fun Detail(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    textAlign: TextAlign? = null,
) {
    if (text.isBlank()) return
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        modifier = modifier,
    )
}

@Composable
private fun Shelf(
    shelf: YouTubeShelf,
    actions: YouTubeActions,
    tabs: ChannelTabs,
    columns: Int,
) {
    val single = shelf.items.singleOrNull() as? YouTubeVideo
    // A stream that is on air, or a video the channel puts first.
    if (shelf.title.isBlank() && single != null) {
        if (columns > 1) {
            VideoCard(single, actions, Modifier.padding(horizontal = 12.dp).fillMaxWidth(1f / columns), rounded = true)
        } else {
            VideoCard(single, actions)
        }
        return
    }
    val tab = shelf.tab?.takeIf(tabs.has)
    val open: (() -> Unit)? =
        when {
            shelf.playlistId != null -> ({ actions.onPlaylist(YouTubePlaylist(shelf.playlistId, shelf.title)) })
            tab != null -> ({ tabs.open(tab) })
            else -> null
        }
    Column(Modifier.padding(bottom = 16.dp)) {
        if (shelf.title.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable(enabled = open != null, onClickLabel = "Показать всё") { open?.invoke() },
            ) {
                SectionTitle(shelf.title, Modifier.weight(1f, fill = false))
                if (open != null) Icon(MegaPlayerIcons.Filled.ChevronRight, contentDescription = null)
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shelf.items, key = { "${it::class.simpleName}:${it.id}" }, contentType = { it::class }) { ShelfEntry(it, actions) }
        }
    }
}

@Composable
private fun ShelfEntry(
    item: YouTubeItem,
    actions: YouTubeActions,
    modifier: Modifier = Modifier,
) {
    when (item) {
        is YouTubeVideo -> {
            ShelfCard(
                item.thumbnail,
                item.length,
                item.title,
                item.meta,
                modifier,
                live = item.isLive,
                sponsorsOnly = item.sponsorsOnly,
                progress = item.watched?.let { it / 100f },
            ) { actions.onVideo(item) }
        }

        is YouTubePlaylist -> {
            ShelfCard(item.thumbnail, item.count, item.title, "Плейлист", modifier) { actions.onPlaylist(item) }
        }

        is YouTubeShort -> {
            ShortCard(item, { actions.onShort(item) }, modifier.width(130.dp), ratio = 9f / 16f)
        }

        is YouTubeChannel -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                    modifier
                        .listAppearance()
                        .width(112.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { actions.onChannel(item.id, item.name) }
                        .padding(vertical = 4.dp),
            ) {
                Avatar(item.name, item.avatar, Modifier.size(88.dp))
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Detail(item.subscribers, maxLines = 2, textAlign = TextAlign.Center)
            }
        }

        is YouTubePost -> {
            ShelfPost(item, actions, modifier)
        }

        // These are never inside a shelf.
        is YouTubeShelf, is YouTubeTrailer -> {
            Unit
        }
    }
}

@Composable
private fun ShelfCard(
    thumbnail: String?,
    badge: String,
    title: String,
    details: String,
    modifier: Modifier,
    live: Boolean = false,
    sponsorsOnly: Boolean = false,
    progress: Float? = null,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .listAppearance()
            .width(168.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Thumbnail(thumbnail, badge, RoundedCornerShape(10.dp), Modifier.fillMaxWidth(), live = live, progress = progress)
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Detail(details, maxLines = 2)
        if (sponsorsOnly) SponsorsOnlyLabel()
    }
}

/** A post in a shelf: only its beginning, the whole one is on the tab with the posts. */
@Composable
private fun ShelfPost(
    post: YouTubePost,
    actions: YouTubeActions,
    modifier: Modifier,
) {
    val picture = post.images.firstOrNull() ?: post.video?.thumbnail
    val video = post.video
    Row(
        modifier
            .listAppearance()
            .width(300.dp)
            .height(128.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = video != null) { video?.let(actions.onVideo) }
            .padding(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Detail(post.age)
            Text(
                post.text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (picture != null) {
            AsyncImage(
                picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.padding(start = 12.dp).size(92.dp).clip(RoundedCornerShape(8.dp)),
            )
        }
    }
}

private const val SHORT_POST_LINES = 5

/** A square picture across a screen on its side would be taller than the screen. */
private val WidePicture = 420.dp

@Composable
private fun PostCard(
    post: YouTubePost,
    actions: YouTubeActions,
) {
    Column(Modifier.listAppearance()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp).padding(top = 14.dp)) {
            Avatar(post.author, post.avatar, Modifier.size(36.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text(post.author, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Detail(post.age)
            }
        }
        if (post.text.isNotBlank()) PostText(post, actions)
        val pictures = Modifier.padding(top = 12.dp)
        when {
            post.images.size == 1 -> {
                PostImage(post.images.first(), pictures.padding(horizontal = 12.dp).widthIn(max = WidePicture).fillMaxWidth())
            }

            post.images.isNotEmpty() -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = pictures,
                ) {
                    items(post.images) { PostImage(it, Modifier.width(260.dp)) }
                }
            }
        }
        post.video?.let { VideoRow(it, actions) }
        post.choices.forEach { choice ->
            Text(
                choice,
                style = MaterialTheme.typography.bodyMedium,
                modifier =
                    Modifier
                        .padding(horizontal = 12.dp)
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .padding(12.dp),
            )
        }
        Detail(post.votes, Modifier.padding(horizontal = 12.dp).padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)) {
            Count(YouTubeIcons.ThumbUpOutlined, post.likes, "Нравится")
            Count(YouTubeIcons.Comment, post.comments, "Комментарии")
        }
        HorizontalDivider()
    }
}

/** A long text is cut until it is touched. */
@Composable
private fun PostText(
    post: YouTubePost,
    actions: YouTubeActions,
) {
    val context = LocalContext.current
    val color = linkColor
    var open by rememberSaveable(post.id) { mutableStateOf(false) }
    var cut by remember(post.id) { mutableStateOf(false) }
    val text =
        remember(post, color) { linkedText(post.text, post.links, color) { target, label -> openLink(context, actions, target, label) } }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = cut && !open, onClickLabel = "Показать полностью") { open = true }
            .padding(horizontal = 12.dp)
            .padding(top = 10.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (open) Int.MAX_VALUE else SHORT_POST_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!open) cut = it.hasVisualOverflow },
        )
        if (cut && !open) Text("Ещё", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun PostImage(
    url: String,
    modifier: Modifier,
) {
    AsyncImage(
        url,
        contentDescription = "Картинка записи",
        contentScale = ContentScale.Crop,
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
private fun Count(
    icon: ImageVector,
    count: String,
    label: String,
) {
    if (count.isBlank()) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, label, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text(count, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal fun openLink(
    context: Context,
    actions: YouTubeActions,
    target: YouTubeLinkTarget,
    label: String,
) {
    when (target) {
        is YouTubeLinkTarget.Web -> context.startActivitySafely(Intent(Intent.ACTION_VIEW, target.url.toUri()))

        is YouTubeLinkTarget.Video -> actions.onVideo(YouTubeVideo(id = target.id, title = label))

        is YouTubeLinkTarget.Channel -> actions.onChannel(target.id, label)

        // Only the text under a video leads to a place in it.
        is YouTubeLinkTarget.Moment -> Unit
    }
}

/** The outlines of a list that is still on its way. */
@Composable
internal fun ChannelPlaceholder(
    tab: YouTubeChannelTab?,
    layout: FeedLayout,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().loadingShimmer()) {
        when (tab) {
            YouTubeChannelTab.Shorts -> {
                repeat(2) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        repeat(layout.denseShorts) { Bone(Modifier.weight(1f).aspectRatio(9f / 16f), 12) }
                    }
                }
            }

            YouTubeChannelTab.Posts -> {
                repeat(2) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        Bone(Modifier.size(36.dp), 18)
                        Bone(Modifier.padding(start = 12.dp).width(140.dp).height(14.dp))
                    }
                    Bone(Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(14.dp))
                    Bone(
                        Modifier
                            .padding(12.dp)
                            .widthIn(max = WidePicture)
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                        12,
                    )
                }
            }

            YouTubeChannelTab.Home, null -> {
                Bone(
                    Modifier
                        .padding(12.dp)
                        .widthIn(max = WidePicture)
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                    12,
                )
                Bone(Modifier.padding(horizontal = 12.dp).fillMaxWidth(0.7f).height(16.dp))
                RowBones(2)
            }

            else -> {
                if (layout.columns > 1) CardBones(layout.columns) else RowBones(5)
            }
        }
    }
}

@Composable
private fun CardBones(columns: Int) =
    repeat(2) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            repeat(columns) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bone(Modifier.fillMaxWidth().aspectRatio(16f / 9f), 12)
                    Bone(Modifier.fillMaxWidth(0.8f).height(14.dp))
                }
            }
        }
    }

@Composable
private fun RowBones(count: Int) =
    repeat(count) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Bone(Modifier.width(158.dp).aspectRatio(16f / 9f), 10)
            Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Bone(Modifier.fillMaxWidth().height(14.dp))
                Bone(Modifier.fillMaxWidth(0.6f).height(12.dp))
            }
        }
    }

@Composable
internal fun Bone(
    modifier: Modifier,
    corner: Int = 6,
) = Box(modifier.clip(RoundedCornerShape(corner.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest))
