package com.megaplayer.desktop.state.playback

import com.megaplayer.shared.model.RepeatMode
import com.megaplayer.shared.playback.MusicQueueSnapshot
import com.megaplayer.shared.playback.StoredQueueSnapshotSerializer
import kotlinx.serialization.Serializable

@Serializable
data class PersistedPlaybackState(
    @Serializable(with = StoredQueueSnapshotSerializer::class)
    val queue: MusicQueueSnapshot,
    val positionMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val revision: String? = null,
    val finite: Boolean = false,
    val explicitRadioQueue: Boolean = false,
    val recommendationsLocked: Boolean = false,
    val title: String? = null,
    val wasPlaying: Boolean = false,
    val mixingOrigin: String? = null,
)
