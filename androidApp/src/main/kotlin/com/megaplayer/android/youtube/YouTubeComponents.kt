@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.youtube

import androidx.annotation.OptIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import coil3.compose.AsyncImage
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.video.InAppVideo
import com.megaplayer.android.youtube.download.DownloadSheet
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.Button
import com.megaplayer.shared.ui.components.FilledTonalButton
import com.megaplayer.shared.ui.components.GroupSheet
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PlayerMenuActionGroup
import com.megaplayer.shared.ui.components.PlayerMenuPrimaryActions
import com.megaplayer.shared.ui.components.PopupVisibility
import com.megaplayer.shared.ui.components.SheetChoice
import com.megaplayer.shared.ui.components.SheetChoices
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.components.listAppearance
import com.megaplayer.shared.ui.components.pressEffect
import com.megaplayer.shared.ui.haptics.HapticEvent
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.navigation.Navigator
import com.megaplayer.shared.ui.navigation.Screen

/** The "Музыка | YouTube | Shorts" switch on top. */
@Composable
fun SectionSwitch(
    selected: AppSection,
    onSelect: (AppSection) -> Unit,
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    // Beyond this size the names stop fitting and would each shrink to a different size.
    val switchDensity = remember(density) { Density(density.density, density.fontScale.coerceAtMost(1.2f)) }
    CompositionLocalProvider(LocalDensity provides switchDensity) {
        val haptics = rememberMegaPlayerHaptics()
        // Buttons of one group, as in Material 3: the chosen one is round, the others keep to their neighbours.
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = modifier.selectableGroup(),
        ) {
            val sections = visibleSections()
            sections.forEachIndexed { index, section ->
                val current = section == selected
                val color by animateColorAsState(
                    if (current) colors.primary else background,
                    MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "sectionColor",
                )
                val inner by animateDpAsState(
                    if (current) 24.dp else 8.dp,
                    MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "sectionCorner",
                )
                val corner = inner.coerceAtLeast(0.dp)
                val start = if (index == 0) 24.dp else corner
                val end = if (index == sections.lastIndex) 24.dp else corner
                val shape = RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(shape)
                            .selectable(selected = current, role = Role.Tab) {
                                if (!current) haptics.perform(HapticEvent.TOGGLE_ON)
                                onSelect(section)
                            }.background(color, shape),
                ) {
                    Text(
                        section.title,
                        color = if (current) colors.onPrimary else colors.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        softWrap = false,
                        // The names are tight on a narrow phone.
                        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.titleSmall.fontSize),
                        modifier = Modifier.padding(horizontal = 5.dp),
                    )
                }
            }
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
    val haptics = rememberMegaPlayerHaptics()
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.selectableGroup(),
    ) {
        itemsIndexed(titles) { index, title ->
            val color by animateColorAsState(
                if (index == selected) colors.primary else colors.surfaceContainerHigh,
                MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "chipColor",
            )
            val corner by animateDpAsState(
                if (index == selected) 18.dp else 9.dp,
                MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "chipCorner",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .height(48.dp)
                        .pressEffect()
                        .selectable(
                            selected = index == selected,
                            interactionSource = null,
                            indication = null,
                            role = Role.Tab,
                        ) {
                            if (index != selected) haptics.perform(HapticEvent.TOGGLE_ON)
                            onSelect(index)
                        },
            ) {
                Text(
                    title,
                    color = if (index == selected) colors.onPrimary else colors.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    modifier =
                        Modifier
                            .background(color, RoundedCornerShape(corner.coerceAtLeast(0.dp)))
                            .padding(horizontal = 13.dp, vertical = 8.dp),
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

    fun entry(
        icon: ImageVector,
        title: String,
        destructive: Boolean = false,
        onClick: () -> Unit,
    ) = PlayerMenuAction(icon, title, destructive = destructive) {
        open = false
        onClick()
    }
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(MegaPlayerIcons.Filled.MoreVert, "Действия с видео", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PopupVisibility(open) {
            GroupSheet(
                onDismissRequest = { open = false },
                title = video.title,
                supportingText = video.channel,
                leading = { Thumbnail(video.thumbnail, "", RoundedCornerShape(12.dp), Modifier.width(92.dp)) },
            ) {
                PlayerMenuPrimaryActions(
                    listOf(
                        entry(MegaPlayerIcons.Outlined.Schedule, "Позже") { YouTubeAccount.addToWatchLater(context, video.id) },
                        entry(MegaPlayerIcons.Outlined.Download, "Скачать") { saving = true },
                        entry(MegaPlayerIcons.Outlined.Share, "Поделиться") { context.shareText(shareUrl(video.id)) },
                    ),
                )
                PlayerMenuActionGroup(
                    listOfNotNull(
                        video.channelId?.let { id ->
                            entry(MegaPlayerIcons.Outlined.AccountCircle, "На канал") { actions.onChannel(id, video.channel) }
                        },
                    ),
                )
                PlayerMenuActionGroup(
                    listOfNotNull(
                        onHide?.let { hide ->
                            entry(MegaPlayerIcons.Outlined.Block, "Не интересует") {
                                hide()
                                video.dismissToken?.let { YouTubeAccount.notInterested(context, it) }
                            }
                        },
                        actions.onForget?.let { forget ->
                            entry(MegaPlayerIcons.Outlined.History, "Убрать из истории", destructive = true) { forget(video) }
                        },
                    ),
                )
            }
        }
        if (saving) {
            DownloadSheet(
                video,
                onBack = {
                    saving = false
                    open = true
                },
            ) { saving = false }
        }
    }
}

internal fun shareUrl(videoId: String) = "https://youtu.be/$videoId"

/** A large card with the picture from edge to edge, or [rounded] next to others. [note] replaces the views. */
@Composable
internal fun VideoCard(
    video: YouTubeVideo,
    actions: YouTubeActions,
    modifier: Modifier = Modifier,
    onHide: (() -> Unit)? = null,
    rounded: Boolean = false,
    /** False on the page of the channel itself. */
    showChannel: Boolean = true,
    progress: Float? = video.watched?.let { it / 100f },
    note: String? = null,
) {
    val shape = if (rounded) RoundedCornerShape(12.dp) else RectangleShape
    Column(
        modifier
            .listAppearance()
            .clip(shape)
            .clickable { actions.onVideo(video) }
            .padding(bottom = 18.dp),
    ) {
        Thumbnail(
            video.thumbnail,
            video.length,
            shape,
            Modifier.fillMaxWidth(),
            live = video.isLive,
            progress = progress,
        )
        Row(Modifier.padding(start = if (rounded) 4.dp else 12.dp, top = 12.dp)) {
            if (showChannel) {
                Avatar(
                    video.channel,
                    video.channelAvatar,
                    Modifier.size(40.dp).clickable(enabled = video.channelId != null, onClickLabel = "На канал") {
                        video.channelId?.let { actions.onChannel(it, video.channel) }
                    },
                )
            }
            Column(Modifier.weight(1f).padding(start = if (showChannel) 12.dp else 0.dp, end = 4.dp)) {
                Text(
                    video.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(if (showChannel) video.channel else "", note ?: video.meta).filter(String::isNotBlank).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
                if (video.sponsorsOnly) SponsorsOnlyLabel()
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
    /** False on the page of the channel itself. */
    showChannel: Boolean = true,
) {
    Row(
        modifier
            .listAppearance()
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
        RowText(video.title, listOf(if (showChannel) video.channel else "", note ?: video.meta), Modifier.weight(1f), video.sponsorsOnly)
        VideoMenu(video, actions, onHide, Modifier.width(44.dp))
    }
}

@Composable
private fun RowText(
    title: String,
    details: List<String>,
    modifier: Modifier,
    sponsorsOnly: Boolean = false,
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
        if (sponsorsOnly) SponsorsOnlyLabel()
    }
}

@Composable
internal fun PlaylistCard(
    playlist: YouTubePlaylist,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .listAppearance()
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(bottom = 18.dp),
    ) {
        Thumbnail(playlist.thumbnail, playlist.count, shape, Modifier.fillMaxWidth())
        Column(Modifier.padding(start = 4.dp, top = 10.dp, end = 4.dp)) {
            Text(playlist.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(playlist.channel, "Плейлист").filter(String::isNotBlank).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@Composable
internal fun PlaylistRow(
    playlist: YouTubePlaylist,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .listAppearance()
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Thumbnail(playlist.thumbnail, playlist.count, RoundedCornerShape(10.dp), Modifier.width(158.dp))
        RowText(playlist.title, listOf(playlist.channel, "Плейлист"), Modifier.weight(1f))
    }
}

@Composable
internal fun ChannelCard(
    channel: YouTubeChannel,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .listAppearance()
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

/**
 * White "Подписаться", or the quiet "Вы подписаны" that asks before leaving the channel. With a bell it opens the choice of
 * notifications instead; [compact] then leaves only the bell, for a row shared with the name of the channel.
 */
@Composable
internal fun SubscribeButton(
    channel: YouTubeChannel,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
) {
    val context = LocalContext.current
    var asking by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    val bell = YouTubeAccount.bell(channel)
    if (bell != null) {
        BellButton(bell.current, compact, modifier) { choosing = true }
    } else if (YouTubeAccount.isSubscribed(channel)) {
        FilledTonalButton(onClick = { asking = true }, modifier = modifier) { Text("Вы подписаны", maxLines = 1) }
    } else {
        Button(onClick = { YouTubeAccount.setSubscribed(context, channel, true) }, modifier = modifier) {
            Text("Подписаться", maxLines = 1)
        }
    }
    PopupVisibility(choosing && bell != null) {
        BellSheet(
            channel = channel,
            bell = bell,
            onUnsubscribe = {
                choosing = false
                asking = true
            },
            onDismiss = { choosing = false },
        )
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            icon = { Icon(MegaPlayerIcons.Outlined.PersonRemove, contentDescription = null) },
            destructive = true,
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

@Composable
private fun BellButton(
    level: YouTubeBellLevel?,
    compact: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val state = "Вы подписаны. Уведомления: ${level?.title ?: "не выбрано"}"
    FilledTonalButton(
        onClick = onClick,
        contentPadding = if (compact) PaddingValues(horizontal = 14.dp) else ButtonDefaults.ContentPadding,
        modifier = modifier.heightIn(min = 48.dp).semantics { contentDescription = state },
    ) {
        Icon(level.icon, contentDescription = null, modifier = Modifier.size(20.dp))
        if (!compact) {
            Text(
                "Вы подписаны",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(horizontal = 8.dp).clearAndSetSemantics {},
            )
        }
        Icon(MegaPlayerIcons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun BellSheet(
    channel: YouTubeChannel,
    bell: YouTubeBell?,
    onUnsubscribe: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    GroupSheet(
        onDismissRequest = onDismiss,
        title = "Уведомления канала",
        supportingText = channel.name,
        icon = bell?.current.icon,
    ) {
        SheetChoices(
            options =
                YouTubeBellLevel.entries.filter { it in bell?.commands.orEmpty() }.map { level ->
                    SheetChoice(
                        value = level,
                        title = level.title,
                        description = level.description,
                        leading = { Icon(level.icon, contentDescription = null) },
                    )
                },
            selected = bell?.current,
        ) { level ->
            YouTubeAccount.setBell(context, channel, level)
            onDismiss()
        }
        PlayerMenuActionGroup(
            listOf(
                PlayerMenuAction(
                    icon = MegaPlayerIcons.Outlined.PersonRemove,
                    title = "Отписаться",
                    destructive = true,
                    onClick = onUnsubscribe,
                ),
            ),
        )
    }
}

private val YouTubeBellLevel?.icon: ImageVector
    get() =
        when (this) {
            YouTubeBellLevel.All -> YouTubeIcons.BellActive
            YouTubeBellLevel.Off -> YouTubeIcons.BellOff
            YouTubeBellLevel.Personalized, null -> MegaPlayerIcons.Outlined.NotificationsNone
        }

/** A picture of a short video with its title and views over it. */
@Composable
internal fun ShortCard(
    short: YouTubeShort,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ratio: Float = 9f / 15f,
) {
    Box(
        modifier
            .listAppearance()
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp)),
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
            if (short.sponsorsOnly) SponsorsOnlyLabel(color = GreenOnDark)
        }
    }
}

@Composable
internal fun ShortsShelf(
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

/** The videos of [feed] next to the one being watched, as large cards, then its progress or error. */
internal fun LazyListScope.relatedItems(
    feed: YouTubeFeed,
    actions: YouTubeActions,
) {
    fun entries(list: List<YouTubeItem>) =
        items(list, key = { "${it::class.simpleName}:${it.id}" }, contentType = { it::class }) { item ->
            when (item) {
                is YouTubeVideo -> VideoCard(item, actions, onHide = { feed.remove(item) })

                is YouTubeChannel -> ChannelCard(item) { actions.onChannel(item.id, item.name) }

                is YouTubePlaylist -> PlaylistRow(item) { actions.onPlaylist(item) }

                // These are not offered next to a video.
                is YouTubeShort, is YouTubeTrailer, is YouTubeShelf, is YouTubePost -> Unit
            }
        }
    val shelf = if (Settings.shared.youtubeHideShorts) emptyList() else feed.shorts
    val isEmpty = feed.items.isEmpty() && shelf.isEmpty()
    val beforeShorts = if (shelf.isEmpty()) 0 else 1
    entries(feed.items.take(beforeShorts))
    if (shelf.isNotEmpty()) item(key = "shorts") { ShortsShelf(shelf, actions) }
    entries(feed.items.drop(beforeShorts))
    // Alone in the list it must not hold the scroll position, or the loaded entries would appear above the screen.
    item(key = if (isEmpty) "feed_empty" else "feed_state") { FeedState(feed, isEmpty, "Здесь пока ничего нет") }
}

/** The last line of a list: its progress, its error or [emptyText]. */
@Composable
internal fun FeedState(
    feed: YouTubeFeed,
    isEmpty: Boolean,
    emptyText: String,
) {
    when {
        feed.loading -> {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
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

private const val MAX_FRUITLESS_PAGES = 3

/** So many entries before the end of a list its next page is asked for. */
internal const val LOAD_BEFORE_END = 6

@Composable
internal fun LoadMoreEffect(
    state: LazyListState,
    feed: YouTubeFeed,
) = LoadMoreNearEnd(state, feed, matching = null) {
    val layout = state.layoutInfo
    (layout.visibleItemsInfo.lastOrNull()?.index ?: 0) >= layout.totalItemsCount - LOAD_BEFORE_END
}

/** Loads the next page shortly before the end of the list comes into view; [nearEnd] is asked about the list of [state]. */
@Composable
internal fun LoadMoreNearEnd(
    state: Any,
    feed: YouTubeFeed,
    matching: (() -> Int)?,
    nearEnd: () -> Boolean,
) {
    LaunchedEffect(state, feed, matching) {
        var before = -1
        var fruitless = 0
        snapshotFlow {
            // A failed page waits for the button instead of being asked for on every scroll.
            feed.hasMore && !feed.loading && !feed.failed && nearEnd()
        }.collect { wanted ->
            if (!wanted) return@collect
            if (matching != null) {
                val now = matching()
                fruitless = if (now == before) fruitless + 1 else 0
                before = now
                if (fruitless >= MAX_FRUITLESS_PAGES) return@collect
            }
            feed.loadMore()
        }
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
            navigator.navigateToRoot(section.startTab)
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
