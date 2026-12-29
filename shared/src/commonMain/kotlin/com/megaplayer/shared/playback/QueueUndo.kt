package com.megaplayer.shared.playback

/** Consecutive queue removals that one Undo action restores. */
data class QueueUndo(
    val removals: List<QueueRemoval>,
    val before: MusicQueueSnapshot,
    val after: MusicQueueSnapshot,
) {
    fun isCurrent(queue: MusicQueueSnapshot): Boolean = after == queue

    fun append(
        removal: QueueRemoval,
        before: MusicQueueSnapshot,
        after: MusicQueueSnapshot,
    ): QueueUndo =
        if (isCurrent(before)) {
            copy(removals = removals + removal, after = after)
        } else {
            QueueUndo(listOf(removal), before, after)
        }
}
