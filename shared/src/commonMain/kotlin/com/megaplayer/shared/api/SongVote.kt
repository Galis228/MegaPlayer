package com.megaplayer.shared.api

import kotlinx.serialization.Serializable

@Serializable
internal enum class SongVote { LIKE, DISLIKE, INDIFFERENT }

/** YouTube understood the request and will not take it, as happens to a video that is gone. */
internal class SongVoteRefusedException(
    val status: Int,
) : IllegalStateException("Song vote refused with HTTP $status")
