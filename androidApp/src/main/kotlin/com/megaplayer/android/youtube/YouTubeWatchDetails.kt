@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.youtube

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.megaplayer.android.youtube.download.DownloadPill
import com.megaplayer.android.youtube.download.YouTubeDownloads
import com.megaplayer.android.youtube.download.offlineItems
import com.megaplayer.android.youtube.download.savedPage
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.TextButton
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
    onMoment: (positionMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val video = viewModel.video ?: return
    val downloads by YouTubeDownloads.all.collectAsState()
    val page = viewModel.page ?: remember(video.id, downloads.size) { downloads.firstOrNull { it.id == video.id }?.savedPage() }
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var saving by remember(video.id) { mutableStateOf(false) }
    var commenting by remember(video.id) { mutableStateOf(false) }
    var describing by remember(video.id) { mutableStateOf(false) }
    LaunchedEffect(video.id) { listState.scrollToItem(0) }
    LoadMoreEffect(listState, viewModel.related)
    Box(modifier) {
        LazyColumn(
            state = listState,
            contentPadding =
                PaddingValues(
                    top = 4.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp,
                ),
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
        ) {
            item(key = "details") {
                Column(Modifier.padding(horizontal = 12.dp)) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClickLabel = "Открыть описание") { describing = true }
                            .padding(top = 8.dp, bottom = 4.dp),
                    ) {
                        Text(
                            page?.title.orEmpty().ifBlank { video.title },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(Modifier.padding(top = 4.dp)) {
                            Text(
                                page?.meta.orEmpty().ifBlank { video.meta },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text("  …ещё", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        if (video.sponsorsOnly) SponsorsOnlyLabel()
                    }
                    ChannelRow(video, page?.channel, actions)
                }
            }
            item(key = "actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                ) {
                    RatingPill(video.id, page)
                    Pill(MegaPlayerIcons.Outlined.Share, "Поделиться", onClick = onShare)
                    DownloadPill(video, page?.description?.text) { icon, title, onClick -> Pill(icon, title, onClick = onClick) }
                    Pill(YouTubeIcons.Bookmark, "Сохранить") { if (YouTubeAccount.requireLogin(context)) saving = true }
                    Pill(
                        icon = if (audioOnly) MegaPlayerIcons.Outlined.SmartDisplay else MegaPlayerIcons.Outlined.Headphones,
                        title = if (audioOnly) "Вернуть видео" else "Только звук",
                        selected = audioOnly,
                        onClick = onAudioOnly,
                    )
                    if (onPip != null) Pill(MegaPlayerIcons.Filled.PictureInPicture, "В окошке", onClick = onPip)
                }
            }
            if (page?.commentsToken != null && Settings.shared.youtubeShowComments) {
                item(key = "comments") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .padding(12.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { commenting = true }
                                .padding(14.dp),
                    ) {
                        Text("Комментарии", style = MaterialTheme.typography.titleSmall)
                        Text(
                            page.commentCount,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                        Icon(MegaPlayerIcons.Filled.ChevronRight, contentDescription = null)
                    }
                }
            }
            item(key = "gap") { Spacer(Modifier.height(12.dp)) }
            if (!offlineItems(viewModel.related, video.id, downloads, actions)) {
                feedItems(viewModel.related, actions, largeVideos = true, canHide = true)
            }
        }
        if (saving) SaveSheet(video.id) { saving = false }
        WatchPanel(describing, "Описание", onClose = { describing = false }) { DescriptionPanel(video, page, actions, onMoment) }
        WatchPanel(commenting, commentsTitle(page?.commentCount.orEmpty()), onClose = { commenting = false }) {
            page?.commentsToken?.let { token ->
                CommentsList(
                    videoId = video.id,
                    token = token,
                    onChannel = actions.onChannel,
                    modifier = Modifier.fillMaxSize().navigationBarsPadding().imePadding(),
                    onMoment = onMoment,
                    durationMs = YouTubeChapters.parseTime(video.length),
                )
            }
        }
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = id != null, onClickLabel = "На канал") { id?.let { actions.onChannel(it, name) } },
        ) {
            Avatar(name, channel?.avatar ?: video.channelAvatar, Modifier.size(40.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                channel?.subscribers?.takeIf(String::isNotBlank)?.let {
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
        if (channel != null) SubscribeButton(channel)
    }
}

/** Like and dislike in one pill; tapping the chosen one takes it back. */
@Composable
private fun RatingPill(
    videoId: String,
    page: YouTubeWatchPage?,
) {
    val context = LocalContext.current
    val rating = YouTubeAccount.rating(videoId, page?.rating)

    fun rate(chosen: YouTubeRating) =
        YouTubeAccount.rate(context, videoId, if (rating == chosen) YouTubeRating.None else chosen, before = rating)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        PillPart(
            icon = if (rating == YouTubeRating.Like) YouTubeIcons.ThumbUp else YouTubeIcons.ThumbUpOutlined,
            title = page?.likes.orEmpty(),
            label = if (rating == YouTubeRating.Like) "Убрать отметку «Нравится»" else "Нравится",
        ) { rate(YouTubeRating.Like) }
        VerticalDivider(Modifier.height(22.dp))
        PillPart(
            icon = if (rating == YouTubeRating.Dislike) MegaPlayerIcons.Filled.ThumbDown else MegaPlayerIcons.Outlined.ThumbDown,
            title = "",
            label = if (rating == YouTubeRating.Dislike) "Убрать отметку «Не нравится»" else "Не нравится",
        ) { rate(YouTubeRating.Dislike) }
    }
}

@Composable
private fun Pill(
    icon: ImageVector,
    title: String,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalContentColor provides if (selected) colors.onPrimary else colors.onSurface) {
        Box(Modifier.clip(CircleShape).background(if (selected) colors.primary else colors.surfaceContainerHigh)) {
            PillPart(icon, title, label = null, onClick)
        }
    }
}

@Composable
private fun PillPart(
    icon: ImageVector,
    title: String,
    label: String?,
    onClick: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clickable(onClick = onClick).height(40.dp).padding(horizontal = 14.dp),
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
        if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** The account's playlists with a tick on those that have the video. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaveSheet(
    videoId: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var targets by remember { mutableStateOf<List<YouTubeSaveTarget>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(videoId, failed) {
        if (!failed) runCatching { YouTubeApi.saveTargets(videoId) }.onSuccess { targets = it }.onFailure { failed = true }
    }

    fun mark(
        target: YouTubeSaveTarget,
        saved: Boolean,
    ) {
        targets = targets?.map { if (it.id == target.id) it.copy(contains = saved) else it }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text("Сохранить в плейлист", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp))
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 12.dp)) {
            val list = targets
            when {
                failed -> {
                    item {
                        TextButton(onClick = { failed = false }, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text("Не удалось загрузить. Повторить")
                        }
                    }
                }

                list == null -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                    }
                }

                else -> {
                    items(list, key = { it.id }) { target ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .toggleable(target.contains, role = Role.Checkbox) { saved ->
                                        mark(target, saved)
                                        YouTubeAccount.setSaved(context, videoId, target, saved, revert = { mark(target, !saved) })
                                    }.padding(horizontal = 24.dp, vertical = 14.dp),
                        ) {
                            Checkbox(checked = target.contains, onCheckedChange = null)
                            Text(target.title, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
            }
        }
    }
}
