/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.db.entities.Playlist
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.add
import com.megaplayer.shared.generated.resources.add_to_playlist
import com.megaplayer.shared.generated.resources.already_in_playlist
import com.megaplayer.shared.generated.resources.new_playlist
import com.megaplayer.shared.generated.resources.playlist_update_failed
import com.megaplayer.shared.generated.resources.save
import com.megaplayer.shared.generated.resources.search
import com.megaplayer.shared.generated.resources.search_no_results
import com.megaplayer.shared.generated.resources.song_count
import com.megaplayer.shared.model.PlaylistPickerSort
import com.megaplayer.shared.model.sortedForPlaylistPicker
import com.megaplayer.shared.settings.LibraryContentSort
import com.megaplayer.shared.settings.LibraryFilterType
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.state.SongMetadataState
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.theme.ComponentShapes
import com.megaplayer.shared.ui.utils.DragScrollableColumn
import com.megaplayer.shared.utils.containsNormalized
import com.megaplayer.shared.utils.normalizeForSearch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaylistChooser(
    playlists: List<Playlist>,
    playtimes: Map<String, Long?>,
    membership: Set<String>,
    onChoosePlaylist: (Playlist) -> Unit,
    selectedIds: Set<String>,
    failedIds: Set<String>,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    onCreatePlaylist: () -> Unit,
    busy: Boolean = false,
    failed: Boolean = false,
    readOnlyPlaylists: List<Playlist> = emptyList(),
    removableIds: Set<String> = emptySet(),
    onBack: (() -> Unit)? = null,
) {
    val sort = Settings.shared.playlistPickerSort
    val direction = Settings.shared.playlistPickerSortDirection
    val librarySorting = Settings.shared.librarySorting(LibraryFilterType.PLAYLISTS)
    val lastPlays =
        if (sort == PlaylistPickerSort.LIBRARY && librarySorting.sort == LibraryContentSort.RECENTLY_PLAYED) {
            SongMetadataState.playlistLastPlays().orEmpty()
        } else {
            emptyMap()
        }
    val manualOrder = Settings.shared.libraryManualOrder
    val inPickerOrder: (List<Playlist>) -> List<Playlist> = { list ->
        list.sortedForPlaylistPicker(
            sort,
            direction,
            name = { it.title },
            addedAt = { it.playlist.bookmarkedAt ?: it.playlist.createdAt },
            lastUpdated = { it.playlist.lastUpdateTime },
            songCount = { it.songCount },
            id = { it.playlist.browseId ?: it.id },
            librarySorting = librarySorting,
            manualOrder = manualOrder,
            lastPlays = lastPlays,
            playtime = { playtimes[it.id] },
        )
    }
    // Read-only rows follow every selectable playlist, each group in the picker's order.
    val sortedPlaylists =
        remember(playlists, readOnlyPlaylists, sort, direction, librarySorting, lastPlays, manualOrder, playtimes) {
            inPickerOrder(playlists) + inPickerOrder(readOnlyPlaylists)
        }
    PlaylistChooserContent(
        playlists =
            sortedPlaylists.map { playlist ->
                PlaylistChoice(
                    id = playlist.id,
                    title = playlist.title,
                    artwork = libraryArtwork(playlist.id, playlist.thumbnailUrl, playlist.playlist.customThumbnailUrl),
                    songCount = playlist.songCount,
                )
            },
        membership = membership,
        onChoosePlaylist = { id -> playlists.firstOrNull { it.id == id }?.let(onChoosePlaylist) },
        selectedIds = selectedIds,
        failedIds = failedIds,
        onAdd = onAdd,
        modifier = modifier,
        onCreatePlaylist = onCreatePlaylist,
        busy = busy,
        failed = failed,
        readOnlyIds = remember(readOnlyPlaylists) { readOnlyPlaylists.mapTo(mutableSetOf()) { it.id } },
        removableIds = removableIds,
        onBack = onBack,
    )
}

data class PlaylistChoice(
    val id: String,
    val title: String,
    val artwork: String?,
    val songCount: Int?,
    val author: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistChooserContent(
    playlists: List<PlaylistChoice>,
    membership: Set<String>,
    onChoosePlaylist: (String) -> Unit,
    selectedIds: Set<String>,
    failedIds: Set<String>,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    onCreatePlaylist: () -> Unit,
    busy: Boolean = false,
    failed: Boolean = false,
    // Shown for membership only: greyed out and never selectable.
    readOnlyIds: Set<String> = emptySet(),
    // Already contain the song and start checked; confirming with one unchecked removes the song from it.
    removableIds: Set<String> = emptySet(),
    onBack: (() -> Unit)? = null,
) {
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val orderedPlaylists =
        remember(playlists, membership, readOnlyIds) {
            // Keep the picker sort within each group, including when membership loads after the list.
            playlists.sortedWith(compareBy<PlaylistChoice> { it.id in readOnlyIds }.thenByDescending { it.id in membership })
        }
    val visiblePlaylists =
        remember(orderedPlaylists, query) {
            val term = query.trim().normalizeForSearch()
            if (term.isEmpty()) orderedPlaylists else orderedPlaylists.filter { it.title.containsNormalized(term) }
        }
    GroupSheetContent(
        title = stringResource(Res.string.add_to_playlist),
        modifier = modifier,
        icon = MegaPlayerIcons.AutoMirrored.Outlined.PlaylistAdd,
        scrolls = false,
        onBack = onBack,
    ) {
        if (busy) {
            LinearWavyProgressIndicator(Modifier.fillMaxWidth())
        }

        if (failed) {
            Text(
                text = stringResource(Res.string.playlist_update_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(ComponentShapes.CardShape)
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        InlineSearchRow(
            isSearchOpen = searchOpen,
            query = query,
            onQueryChange = {
                query = it
                listState.requestScrollToItem(0)
            },
            onClose = {
                query = ""
                searchOpen = false
            },
            onSearchToggle = { searchOpen = true },
            placeholder = stringResource(Res.string.search),
        ) {
            PlaylistPickerOrderControls()
        }

        DragScrollableColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (query.isNotBlank() && playlists.isNotEmpty() && visiblePlaylists.isEmpty()) {
                item {
                    Text(
                        text = stringResource(Res.string.search_no_results),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            itemsIndexed(visiblePlaylists, key = { _, playlist -> playlist.id }) { index, playlist ->
                val selectable = !busy && playlist.id !in readOnlyIds
                val chosen = playlist.id in selectedIds
                val count =
                    if (playlist.id in failedIds) {
                        stringResource(Res.string.playlist_update_failed)
                    } else {
                        playlist.songCount?.let { pluralStringResource(Res.plurals.song_count, it, it) } ?: playlist.author
                    }
                val contained = stringResource(Res.string.already_in_playlist).takeIf { playlist.id in membership }
                SheetChoiceRow(
                    option =
                        SheetChoice(
                            value = playlist.id,
                            title = playlist.title,
                            description = listOfNotNull(count, contained).joinToString(" · ").ifEmpty { null },
                            enabled = selectable,
                        ) {
                            PlaylistCoverImage(
                                url = playlist.artwork,
                                modifier = Modifier.size(44.dp).clip(ComponentShapes.SmallThumbnailShape),
                            )
                        },
                    chosen = chosen,
                    index = index,
                    count = visiblePlaylists.size,
                    modifier = Modifier.toggleable(chosen, enabled = selectable, role = Role.Checkbox) { onChoosePlaylist(playlist.id) },
                ) { Checkbox(checked = chosen, onCheckedChange = null, enabled = selectable) }
            }
        }
        val removing = removableIds.any { it !in selectedIds }
        SheetButtons(
            confirmText = stringResource(if (removing) Res.string.save else Res.string.add),
            onConfirm = onAdd,
            confirmEnabled = !busy && (removing || selectedIds.any { it !in removableIds }),
            dismissText = stringResource(Res.string.new_playlist),
            dismissEnabled = !busy,
            onDismiss = onCreatePlaylist,
        )
    }
}
