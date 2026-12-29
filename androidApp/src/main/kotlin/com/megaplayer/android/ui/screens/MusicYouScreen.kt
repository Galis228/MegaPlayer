package com.megaplayer.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.megaplayer.android.deviceconnect.AndroidDeviceConnect
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.ui.component.tabContentTopPadding
import com.megaplayer.android.viewmodels.HistoryViewModel
import com.megaplayer.android.youtube.AccountHeader
import com.megaplayer.android.youtube.DeviceVideosAndSettings
import com.megaplayer.android.youtube.Line
import com.megaplayer.android.youtube.RefreshableList
import com.megaplayer.android.youtube.ShelfTitle
import com.megaplayer.android.youtube.SignInCard
import com.megaplayer.android.youtube.YouTubeAccount
import com.megaplayer.android.youtube.YouTubeSection
import com.megaplayer.android.youtube.YouTubeYouLinks
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.account_login_with_token
import com.megaplayer.shared.generated.resources.devtools_title
import com.megaplayer.shared.generated.resources.downloads
import com.megaplayer.shared.generated.resources.history
import com.megaplayer.shared.generated.resources.import_playlist
import com.megaplayer.shared.generated.resources.integrations
import com.megaplayer.shared.generated.resources.listen_together
import com.megaplayer.shared.generated.resources.statistics
import com.megaplayer.shared.generated.resources.update_pending
import com.megaplayer.shared.model.HistoryEntryUi
import com.megaplayer.shared.model.toSongItem
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.images.AsyncImage
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.navigation.Screen
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel

private const val HISTORY_SHELF_SIZE = 20

class MusicYouLinks(
    val account: YouTubeYouLinks,
    val onTokenLogin: () -> Unit,
    val onUpdate: () -> Unit,
    val onStatistics: () -> Unit,
    val onListenTogether: () -> Unit,
    val onDownloads: () -> Unit,
    val onImport: () -> Unit,
    val onIntegrations: () -> Unit,
    val onDevtools: () -> Unit,
)

/** The account, the history and everything else of the music part that has no place in the header. */
@Composable
fun MusicYouScreen(
    links: MusicYouLinks,
    hasPendingUpdate: Boolean,
    isDownloading: Boolean,
    viewModel: HistoryViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val player = LocalPlayerConnection.current
    val historyTitle = stringResource(Res.string.history)
    val recent = remember(state.uiEntries) { state.uiEntries.distinctBy { it.songId }.take(HISTORY_SHELF_SIZE) }

    fun play(entry: HistoryEntryUi) {
        // Another device has no access to the files of this phone.
        val playable = if (AndroidDeviceConnect.manager.remote.isActive) recent.filterNot { it.songId.startsWith("local_") } else recent
        val index = playable.indexOf(entry)
        if (index < 0) return
        player?.playQueue(
            songs = playable.map(HistoryEntryUi::toSongItem),
            startIndex = index,
            queueTitle = historyTitle,
            finite = true,
            shuffleModeEnabled = false,
        )
    }

    val listState = rememberLazyListState()
    LaunchedEffect(listState) {
        YouTubeSection.scrollToTop.collect { if (it == Screen.YouTubeYou) listState.animateScrollToItem(0) }
    }
    val signedIn = YouTubeAccount.isSignedIn
    // The history also loads on each visit; the indicator is only for a page that was pulled down.
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(state.isLoading) { if (!state.isLoading) pulled = false }
    RefreshableList(
        listState,
        onRefresh = {
            pulled = true
            viewModel.loadHistory()
        },
        refreshing = pulled && state.isLoading,
        topPadding = tabContentTopPadding(),
    ) {
        item(key = "account") {
            if (signedIn) {
                AccountHeader(links.account)
            } else {
                SignInCard(
                    links.account.onLogin,
                    title = "Войдите, чтобы увидеть свою музыку",
                    text = "Библиотека, история и подборки появятся здесь. Вход общий с YouTube.",
                )
                Line(MegaPlayerIcons.Outlined.Key, stringResource(Res.string.account_login_with_token), onClick = links.onTokenLogin)
            }
            if (hasPendingUpdate) {
                Line(
                    MegaPlayerIcons.Outlined.Update,
                    stringResource(Res.string.update_pending),
                    color = MaterialTheme.colorScheme.error,
                    onClick = links.onUpdate,
                )
            }
        }
        item(key = "history") {
            ShelfTitle(historyTitle, links.account.onHistory)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(recent, key = { it.songId }) { entry -> SongTile(entry) { play(entry) } }
            }
        }
        item(key = "links") {
            Column(Modifier.padding(top = 12.dp)) {
                Line(MegaPlayerIcons.Outlined.SsidChart, stringResource(Res.string.statistics), onClick = links.onStatistics)
                if (Settings.shared.listenTogetherEnabled) {
                    Line(MegaPlayerIcons.Outlined.Group, stringResource(Res.string.listen_together), onClick = links.onListenTogether)
                }
                Line(
                    MegaPlayerIcons.Outlined.Download,
                    stringResource(Res.string.downloads),
                    note = if (isDownloading) "Идёт загрузка" else null,
                    onClick = links.onDownloads,
                )
                Line(MegaPlayerIcons.Outlined.LibraryAdd, stringResource(Res.string.import_playlist), onClick = links.onImport)
                Line(MegaPlayerIcons.Outlined.Link, stringResource(Res.string.integrations), onClick = links.onIntegrations)
                if (Settings.shared.devtoolsUnlocked) {
                    Line(MegaPlayerIcons.Outlined.Settings, stringResource(Res.string.devtools_title), onClick = links.onDevtools)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                DeviceVideosAndSettings(links.account)
            }
        }
    }
}

@Composable
private fun SongTile(
    entry: HistoryEntryUi,
    onClick: () -> Unit,
) {
    Column(Modifier.width(140.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))) {
            AsyncImage(entry.thumbnailUrl, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Text(
            entry.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            entry.artists,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 4.dp),
        )
    }
}
