package com.megaplayer.android.ui.components

import com.megaplayer.android.playback.PlayerConnection
import com.megaplayer.android.ui.utils.playSong
import com.megaplayer.shared.model.AlbumItem
import com.megaplayer.shared.model.ArtistItem
import com.megaplayer.shared.model.BrowseItem
import com.megaplayer.shared.model.EpisodeItem
import com.megaplayer.shared.model.PlaylistItem
import com.megaplayer.shared.model.PodcastItem
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.model.YTItem
import com.megaplayer.shared.model.toSongItem
import com.megaplayer.shared.ui.components.CollectionPreviews
import kotlinx.coroutines.CoroutineScope

fun handleItemClick(
    item: YTItem,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String, String?) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    songs: List<SongItem> = emptyList(),
    startVideo: Boolean = false,
) {
    when (item) {
        is SongItem -> {
            playSong(item, playerConnection, scope, songs, startVideo = startVideo)
        }

        is AlbumItem -> {
            onNavigateToAlbum(item.id)
        }

        is ArtistItem -> {
            CollectionPreviews.record(item)
            onNavigateToArtist(item.id)
        }

        is PlaylistItem -> {
            onNavigateToPlaylist(item.id, item.thumbnail)
        }

        is PodcastItem -> {
            onNavigateToPodcast(item.id)
        }

        is EpisodeItem -> {
            playSong(item.toSongItem(), playerConnection, scope, songs)
        }

        is BrowseItem -> {
            onNavigateToBrowse(item.id, item.params, item.title)
        }
    }
}
