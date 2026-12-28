package com.megaplayer.android.youtube

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.megaplayer.shared.ui.icons.MegaPlayerIcons

/** What is written under the video being watched. */
class YouTubeWatchViewModel : ViewModel() {
    var video by mutableStateOf<YouTubeVideo?>(null)
        private set
    var page by mutableStateOf<YouTubeWatchPage?>(null)
        private set
    val related = YouTubeFeed(viewModelScope)

    fun show(video: YouTubeVideo?) {
        val same = video?.id == this.video?.id
        this.video = video
        if (same || video == null) return
        page = null
        related.load(more = YouTubeApi::moreRelated) {
            YouTubeApi.watch(video.id).also { page = it }.related
        }
    }

    /** What to play after this video when nothing else is queued. */
    fun next(queued: Set<String>): YouTubeVideo? =
        related.items.filterIsInstance<YouTubeVideo>().firstOrNull { it.id !in queued && !it.isLive }
}

@Composable
internal fun WatchDetails(
    viewModel: YouTubeWatchViewModel,
    actions: YouTubeActions,
    audioOnly: Boolean,
    onAudioOnly: () -> Unit,
    onPip: (() -> Unit)?,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val video = viewModel.video ?: return
    val page = viewModel.page
    val listState = rememberLazyListState()
    LaunchedEffect(video.id) { listState.scrollToItem(0) }
    LoadMoreEffect(listState, viewModel.related)
    LazyColumn(
        state = listState,
        contentPadding =
            PaddingValues(
                top = 12.dp,
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp,
            ),
        modifier = modifier.background(MaterialTheme.colorScheme.surface),
    ) {
        item(key = "details") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(
                    page?.title.orEmpty().ifBlank { video.title },
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    page?.meta.orEmpty().ifBlank { video.meta },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                ChannelRow(video, page?.channel, actions)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    Action(
                        icon = if (audioOnly) MegaPlayerIcons.Outlined.SmartDisplay else MegaPlayerIcons.Outlined.Headphones,
                        title = if (audioOnly) "Вернуть видео" else "Только звук",
                        selected = audioOnly,
                        modifier = Modifier.weight(1f),
                        onClick = onAudioOnly,
                    )
                    if (onPip != null) {
                        Action(MegaPlayerIcons.Filled.PictureInPicture, "В окошке", Modifier.weight(1f), onClick = onPip)
                    }
                    Action(MegaPlayerIcons.Outlined.Share, "Поделиться", Modifier.weight(1f), onClick = onShare)
                }
            }
        }
        item(key = "related") { SectionTitle("Похожие видео") }
        feedItems(viewModel.related, actions)
    }
}

@Composable
private fun ChannelRow(
    video: YouTubeVideo,
    channel: YouTubeChannel?,
    actions: YouTubeActions,
) {
    val name = channel?.name ?: video.channel
    val id = channel?.id ?: video.channelId
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 14.dp)) {
        Avatar(name, channel?.avatar ?: video.channelAvatar, Modifier.size(44.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            channel?.subscribers?.takeIf(String::isNotBlank)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (id != null) FilledTonalButton(onClick = { actions.onChannel(id, name) }) { Text("На канал") }
    }
}

@Composable
private fun Action(
    icon: ImageVector,
    title: String,
    modifier: Modifier,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
            modifier
                .clip(RoundedCornerShape(18.dp))
                .background(if (selected) colors.secondaryContainer else colors.surfaceContainerHigh)
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = LocalContentColor.current, modifier = Modifier.size(22.dp))
        Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
