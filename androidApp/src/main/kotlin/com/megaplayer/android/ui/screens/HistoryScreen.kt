package com.megaplayer.android.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.android.deviceconnect.AndroidDeviceConnect
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.ui.menu.SongMenu
import com.megaplayer.android.viewmodels.HistoryError
import com.megaplayer.android.viewmodels.HistoryViewModel
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.delete_failed
import com.megaplayer.shared.generated.resources.device_connect_unshareable_queue
import com.megaplayer.shared.generated.resources.edit_history_entry
import com.megaplayer.shared.generated.resources.error_unknown
import com.megaplayer.shared.generated.resources.history
import com.megaplayer.shared.generated.resources.remove_from_history
import com.megaplayer.shared.model.BuiltinPlaylist
import com.megaplayer.shared.model.HistoryEntryUi
import com.megaplayer.shared.model.toSongItem
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.state.SongLikeState
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PopupContent
import com.megaplayer.shared.ui.components.isLikedAsState
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.menu.BuiltinPlaylistMenuButton
import com.megaplayer.shared.ui.screens.DeleteHistoryDialog
import com.megaplayer.shared.ui.screens.EditHistoryDialog
import com.megaplayer.shared.ui.screens.HistoryContent
import com.megaplayer.shared.utils.formatHistoryMonth
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun HistoryScreen(
    onNavigateBack: () -> Unit,
    viewModel: HistoryViewModel = koinViewModel(),
) {
    LaunchedEffect(
        Settings.shared.innerTubeCookie,
        Settings.shared.dataSyncId,
        Settings.shared.innerTubeAuthUser,
        Settings.shared.ytmSync,
        Settings.shared.pauseListenHistory,
    ) { viewModel.loadHistory() }
    val uiState by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current ?: return
    var menuEntry by remember { mutableStateOf<HistoryEntryUi?>(null) }
    var editEntry by remember { mutableStateOf<HistoryEntryUi?>(null) }
    var deleteEntry by remember { mutableStateOf<HistoryEntryUi?>(null) }
    val entries = uiState.uiEntries
    val displayedEntries = uiState.uiDisplayedEntries
    val historyTitle = stringResource(Res.string.history)
    val context = LocalContext.current
    val unshareableQueue = stringResource(Res.string.device_connect_unshareable_queue)

    HistoryContent(
        headerActions = { BuiltinPlaylistMenuButton(BuiltinPlaylist.HISTORY, koinInject<MusicDatabase>()) },
        entries = entries,
        onLoadMore = if (uiState.hasMore) viewModel::loadMore else null,
        displayedEntries = displayedEntries,
        query = uiState.query,
        sortMode = uiState.sortMode,
        sortDirection = uiState.sortDirection,
        onSortDirectionChange = viewModel::setSortDirection,
        selectedIds = uiState.selectedIds.mapTo(mutableSetOf(), Long::toString),
        isLoading = uiState.isLoading,
        isDeleting = uiState.isDeleting,
        error =
            when (uiState.error) {
                HistoryError.DELETE -> stringResource(Res.string.delete_failed)
                HistoryError.LOAD -> stringResource(Res.string.error_unknown)
                null -> null
            },
        canDeleteRemote = uiState.canDeleteRemote,
        onQueryChange = viewModel::setQuery,
        onSortChange = viewModel::setSortMode,
        onRefresh = viewModel::retry,
        onPlay = { entry ->
            val remote = AndroidDeviceConnect.manager.remote
            val isLocal = entry.songId.startsWith("local_")
            if (isLocal && remote.isActive) {
                Toast.makeText(context, unshareableQueue, Toast.LENGTH_SHORT).show()
                return@HistoryContent
            }
            val queueEntries =
                if (!isLocal && remote.willStartRemotePlayback) {
                    displayedEntries.filterNot { it.songId.startsWith("local_") }
                } else {
                    displayedEntries
                }
            val index = queueEntries.indexOfFirst { it.id == entry.id }
            if (index >= 0) {
                playerConnection.playQueue(
                    songs = queueEntries.map(HistoryEntryUi::toSongItem),
                    startIndex = index,
                    queueTitle = historyTitle,
                    finite = true,
                    shuffleModeEnabled = false,
                )
            }
        },
        onSongMenu = { menuEntry = it },
        onToggleSelection = { viewModel.toggleSelection(it.toLong()) },
        onSelectAll = { viewModel.selectAll(it.mapTo(mutableSetOf(), String::toLong)) },
        onUpdate = { entry, title, artists, album ->
            viewModel.updateEntry(entry.id.toLong(), title, artists, album)
        },
        onDelete = { entry, alsoRemote ->
            viewModel.deleteEntry(entry.id.toLong(), deleteRemote = alsoRemote)
        },
        onDeleteSelected = { ids, alsoRemote ->
            viewModel.deleteEntries(ids.mapTo(mutableSetOf(), String::toLong), deleteRemote = alsoRemote)
        },
        formatMonth = { formatHistoryMonth(it) },
        onNavigateBack = onNavigateBack,
        showInlineEntryMenu = false,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerBottomInset.current),
    )
    menuEntry?.let { entry ->
        val song = entry.toSongItem()
        SongMenu(
            song = song,
            isLiked = SongLikeState.isLikedAsState(song.id),
            onDismiss = { menuEntry = null },
            onStartRadio = { playerConnection.startRadio(song) },
            onPlayNext = { playerConnection.addToQueue(song, playNext = true) },
            onAddToQueue = { playerConnection.addToQueue(song) },
            onLike = { SongLikeState.toggleLike(song) },
            showEditAction = false,
            entryActions =
                listOf(
                    PlayerMenuAction(MegaPlayerIcons.Outlined.Edit, stringResource(Res.string.edit_history_entry)) {
                        menuEntry = null
                        editEntry = entry
                    },
                    PlayerMenuAction(MegaPlayerIcons.Outlined.Delete, stringResource(Res.string.remove_from_history)) {
                        menuEntry = null
                        deleteEntry = entry
                    },
                ),
        )
    }
    PopupContent(editEntry) { entry ->
        EditHistoryDialog(
            entry = entry,
            onDismiss = { editEntry = null },
            onSave = { title, artists, album ->
                viewModel.updateEntry(entry.id.toLong(), title, artists, album)
                editEntry = null
            },
        )
    }
    PopupContent(deleteEntry) { entry ->
        DeleteHistoryDialog(
            entry = entry,
            canDeleteRemote = uiState.canDeleteRemote && !entry.remoteFeedbackToken.isNullOrBlank(),
            onDismiss = { deleteEntry = null },
            onDelete = { alsoRemote ->
                viewModel.deleteEntry(entry.id.toLong(), deleteRemote = alsoRemote)
                deleteEntry = null
            },
        )
    }
}
