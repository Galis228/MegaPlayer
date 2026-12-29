package com.megaplayer.shared.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.generated.resources.refresh
import com.megaplayer.shared.state.GlobalYouTubeRepository
import com.megaplayer.shared.viewmodels.DownloadPlaylistFilter
import kotlinx.coroutines.flow.map

@Composable
fun rememberDownloadPlaylistFilter(database: MusicDatabase): DownloadPlaylistFilter {
    val scope = rememberCoroutineScope()
    return remember(database, scope) {
        DownloadPlaylistFilter(
            scope,
            localMembership = { id -> database.dao().playlistSongs(id).map { rows -> rows.mapTo(mutableSetOf()) { it.song.id } } },
            remoteMembership = { id -> GlobalYouTubeRepository.instance.playlistSongIds(id, allowOfflineFallback = false, refresh = true) },
        )
    }
}
