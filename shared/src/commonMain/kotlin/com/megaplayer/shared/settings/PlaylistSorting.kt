package com.megaplayer.shared.settings

import com.megaplayer.shared.model.CollectionSort
import com.megaplayer.shared.model.PlaylistSongSort
import com.megaplayer.shared.model.SortDirection
import kotlinx.serialization.Serializable

@Serializable
data class SavedPlaylistSongSorting(
    val sort: PlaylistSongSort,
    val direction: SortDirection,
)

@Serializable
data class SavedPlaylistCollectionSorting(
    val sort: CollectionSort,
    val direction: SortDirection,
)
