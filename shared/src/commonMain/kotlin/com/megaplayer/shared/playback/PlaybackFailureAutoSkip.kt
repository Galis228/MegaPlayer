package com.megaplayer.shared.playback

/**
 * Every failure is eligible, because players report one only after their own recovery gave up. A song that times out while
 * the device is online is broken for the listener too; without a connection the next song could not play either.
 */
fun shouldSkipAfterPlaybackFailure(
    autoSkipNextOnError: Boolean,
    wantsPlayback: Boolean,
    networkConnected: Boolean,
    repeatOne: Boolean,
    stopsAfterCurrentSong: Boolean,
): Boolean = autoSkipNextOnError && wantsPlayback && networkConnected && !repeatOne && !stopsAfterCurrentSong
