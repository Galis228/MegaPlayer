package com.megaplayer.shared.api

class PlaylistNotFoundException(
    val playlistId: String,
) : Exception()
