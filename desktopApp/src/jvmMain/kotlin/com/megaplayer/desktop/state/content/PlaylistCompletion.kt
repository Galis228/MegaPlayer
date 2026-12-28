package com.megaplayer.desktop.state.content

import com.megaplayer.shared.db.entities.PlaylistEntity
import com.megaplayer.shared.db.hasCompleteStoredSongs
import com.megaplayer.shared.model.SongItem
import kotlinx.coroutines.Job

internal fun hasCompleteStoredPlaylist(
    playlist: PlaylistEntity,
    songs: List<SongItem>,
): Boolean = playlist.hasCompleteStoredSongs(songs)

internal suspend fun awaitCompletePlaylist(
    loadJob: Job?,
    hasMore: () -> Boolean,
): Boolean {
    if (hasMore()) loadJob?.join()
    return !hasMore()
}
