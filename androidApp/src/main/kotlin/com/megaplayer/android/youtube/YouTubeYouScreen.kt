package com.megaplayer.android.youtube

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.megaplayer.android.ui.component.tabContentTopPadding
import com.megaplayer.android.youtube.download.YouTubeDownloads
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.FilledTonalButton
import com.megaplayer.shared.ui.components.SeeAllButton
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.components.listAppearance
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.navigation.Screen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class YouTubeYouViewModel(
    private val app: Application,
) : AndroidViewModel(app) {
    var history by mutableStateOf<List<YouTubeVideo>>(emptyList())
        private set
    var playlists by mutableStateOf<List<YouTubePlaylist>>(emptyList())
        private set
    var signedOut by mutableStateOf(false)
        private set

    /** The page was pulled down and its answers are still on the way. */
    var refreshing by mutableStateOf(false)
        private set
    private var account: String? = null
    private var job: Job? = null

    fun refresh() {
        refreshing = true
        update(asked = true)
    }

    /** The history grows with every video, so it is asked for on each visit. */
    fun update(asked: Boolean = false) {
        val key = YouTubeAccount.key
        if (refreshing && !asked && key == account) return
        if (key != account) {
            history = emptyList()
            playlists = emptyList()
            signedOut = false
        }
        account = key
        job?.cancel()
        job =
            viewModelScope.launch {
                if (key == null) {
                    history = withContext(Dispatchers.IO) { YouTubeHistory.watched(app) }
                } else {
                    val updated = listOf(async { updateHistory() }, async { updatePlaylists() }).awaitAll()
                    if (asked && !signedOut && false in updated) {
                        YouTubeAccount.toast(app, "Не удалось обновить. Проверьте интернет.")
                    }
                }
                refreshing = false
            }
    }

    private suspend fun updateHistory(): Boolean =
        answer { YouTubeApi.history() }
            .onSuccess { page ->
                history = page.items.filterIsInstance<YouTubeVideo>().take(20)
                signedOut = false
            }.onFailure { signedOut = it is YouTubeSignedOutException }
            .isSuccess

    private suspend fun updatePlaylists(): Boolean =
        answer { YouTubeApi.playlists() }
            .onSuccess { page ->
                playlists = page.items.filterIsInstance<YouTubePlaylist>().filter { it.id != "WL" && it.id != "LL" }
            }.isSuccess

    /** A replaced request must not count as a failed one. */
    private suspend fun answer(request: suspend () -> YouTubePage): Result<YouTubePage> =
        runCatching { request() }.onFailure { if (it is CancellationException) throw it }
}

class YouTubeYouLinks(
    val onLogin: () -> Unit,
    val onSwitchAccount: () -> Unit,
    val onSignOut: () -> Unit,
    val onHistory: () -> Unit,
    val onPlaylists: () -> Unit,
    val onDownloads: () -> Unit,
    val onPhoneVideos: () -> Unit,
    val onSettings: () -> Unit,
)

@Composable
fun YouTubeYouScreen(
    actions: YouTubeActions,
    links: YouTubeYouLinks,
    viewModel: YouTubeYouViewModel = viewModel(),
) {
    LifecycleResumeEffect(viewModel, YouTubeAccount.key) {
        viewModel.update()
        onPauseOrDispose { }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(listState) {
        YouTubeSection.scrollToTop.collect { if (it == Screen.YouTubeYou) listState.animateScrollToItem(0) }
    }
    val signedIn = YouTubeAccount.isSignedIn
    Column(Modifier.fillMaxSize()) {
        RefreshableList(listState, onRefresh = viewModel::refresh, refreshing = viewModel.refreshing, topPadding = tabContentTopPadding()) {
            item(key = "account") {
                if (signedIn) AccountHeader(links) else SignInCard(links.onLogin)
                if (viewModel.signedOut) {
                    Text(
                        "YouTube не узнал ваш аккаунт. Выйдите и войдите заново.",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            if (viewModel.history.isNotEmpty()) {
                item(key = "history") {
                    ShelfTitle("История", links.onHistory)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(viewModel.history, key = { it.id }) { video ->
                            SmallCard(video.title, video.channel, video.thumbnail, video.length, video.watched, video.sponsorsOnly) {
                                actions.onVideo(video)
                            }
                        }
                    }
                }
            }
            if (viewModel.playlists.isNotEmpty()) {
                item(key = "playlists") {
                    ShelfTitle("Плейлисты", links.onPlaylists)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(viewModel.playlists, key = { it.id }) { playlist ->
                            SmallCard(playlist.title, playlist.channel, playlist.thumbnail, playlist.count) { actions.onPlaylist(playlist) }
                        }
                    }
                }
            }
            item(key = "links") {
                Column(Modifier.padding(top = 12.dp)) {
                    if (signedIn) {
                        Line(MegaPlayerIcons.Outlined.History, "Посмотреть позже") {
                            actions.onPlaylist(YouTubePlaylist("WL", "Посмотреть позже"))
                        }
                        Line(YouTubeIcons.ThumbUpOutlined, "Понравившиеся") { actions.onPlaylist(YouTubePlaylist("LL", "Понравившиеся")) }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    SponsorBlockLine(Settings.shared.youtubeSponsorBlock) { Settings.shared.youtubeSponsorBlock = it }
                    DeviceVideosAndSettings(links)
                }
            }
        }
    }
}

/** The end of the "Вы" tab, the same in music and in YouTube. */
@Composable
internal fun DeviceVideosAndSettings(links: YouTubeYouLinks) {
    val downloads by YouTubeDownloads.all.collectAsState()
    val count = if (downloads.isEmpty()) "" else " · ${downloads.size}"
    Line(MegaPlayerIcons.Outlined.Download, "Скачанные видео$count", onClick = links.onDownloads)
    Line(MegaPlayerIcons.Outlined.SmartDisplay, "Видео с телефона", onClick = links.onPhoneVideos)
    Line(MegaPlayerIcons.Outlined.Settings, "Настройки", onClick = links.onSettings)
}

@Composable
internal fun AccountHeader(links: YouTubeYouLinks) {
    var leaving by remember { mutableStateOf(false) }
    val settings = Settings.shared
    val name = settings.accountName.ifBlank { "Ваш аккаунт" }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(name, settings.accountThumbnail.ifBlank { null }, Modifier.size(64.dp))
            Column(Modifier.padding(start = 16.dp)) {
                Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val detail = settings.accountChannelHandle.ifBlank { settings.accountEmail }
                if (detail.isNotBlank()) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(top = 12.dp),
        ) {
            FilledTonalButton(onClick = links.onSwitchAccount) { Text("Сменить аккаунт") }
            FilledTonalButton(onClick = { leaving = true }) { Text("Выйти") }
        }
    }
    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            icon = { Icon(MegaPlayerIcons.Outlined.Logout, contentDescription = null) },
            destructive = true,
            title = { Text("Выйти из аккаунта?") },
            text = { Text("Вход общий для музыки и YouTube. Скачанное останется на телефоне.") },
            confirmButton = {
                TextButton(onClick = {
                    leaving = false
                    links.onSignOut()
                }) { Text("Выйти") }
            },
            dismissButton = { TextButton(onClick = { leaving = false }) { Text("Отмена") } },
        )
    }
}

@Composable
internal fun ShelfTitle(
    title: String,
    onAll: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 12.dp, top = 8.dp)) {
        SectionTitle(title, Modifier.weight(1f))
        SeeAllButton(onAll)
    }
}

@Composable
internal fun SmallCard(
    title: String,
    details: String,
    picture: String?,
    badge: String,
    watched: Int? = null,
    sponsorsOnly: Boolean = false,
    onClick: () -> Unit,
) {
    Column(Modifier.listAppearance().width(156.dp).clickable(onClick = onClick)) {
        Thumbnail(picture, badge, RoundedCornerShape(10.dp), Modifier.fillMaxWidth(), progress = watched?.let { it / 100f })
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (details.isNotBlank()) {
            Text(
                details,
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
internal fun Line(
    icon: ImageVector,
    title: String,
    note: String? = null,
    color: Color = LocalContentColor.current,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Column(Modifier.padding(start = 18.dp)) {
            Text(title, color = color, style = MaterialTheme.typography.bodyLarge)
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SponsorBlockLine(
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(enabled, role = Role.Switch, onValueChange = onChange)
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(MegaPlayerIcons.Outlined.FastForward, contentDescription = null, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).padding(horizontal = 18.dp)) {
            Text("Пропускать рекламу в роликах", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Вставки отмечают зрители SponsorBlock",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = enabled, onCheckedChange = null)
    }
}
