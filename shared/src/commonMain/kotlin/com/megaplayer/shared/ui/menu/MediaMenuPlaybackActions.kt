package com.megaplayer.shared.ui.menu

import com.megaplayer.shared.model.AlbumItem
import com.megaplayer.shared.model.ArtistItem
import com.megaplayer.shared.model.PlaylistItem
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.model.YTItem
import com.megaplayer.shared.playback.fromPlaylist
import com.megaplayer.shared.playback.queuePlaylist
import com.megaplayer.shared.ui.playback.PlaybackController

class MediaMenuPlaybackActions(
    private val item: YTItem,
    private val playback: PlaybackController,
    private val withSongs: ((List<SongItem>) -> Unit) -> Unit,
    private val resetArtistShuffle: Boolean = false,
) {
    private fun playableSongs(songs: List<SongItem>) =
        songs.filterNot { it.isUnavailable }.fromPlaylist((item as? PlaylistItem)?.let { queuePlaylist(it.id, it.title) })

    fun play() = withSongs { songs -> play(playableSongs(songs), shuffle = false) }

    fun shuffle() = withSongs { songs -> play(playableSongs(songs), shuffle = true) }

    // Podcast episodes load newest first.
    fun playOldestFirst() = withSongs { songs -> play(playableSongs(songs).asReversed(), shuffle = false) }

    fun playNext() = withSongs { songs -> playableSongs(songs).takeIf { it.isNotEmpty() }?.let(playback::playNext) }

    fun addToQueue() = withSongs { songs -> playableSongs(songs).takeIf { it.isNotEmpty() }?.let(playback::addToQueue) }

    private fun play(
        songs: List<SongItem>,
        shuffle: Boolean,
    ) {
        if (songs.isEmpty()) return
        val songsOnly = item is ArtistItem
        if (!shuffle && songsOnly && resetArtistShuffle && playback.state.value.isShuffled) playback.toggleShuffle()
        if (shuffle) {
            playback.shuffleQueue(songs, songsOnly = songsOnly)
        } else if (item is AlbumItem) {
            playback.playQueue(songs)
        } else {
            playback.play(songs.first(), songs, songsOnly = songsOnly)
        }
    }
}
