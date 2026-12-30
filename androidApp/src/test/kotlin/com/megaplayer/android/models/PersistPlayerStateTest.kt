package com.megaplayer.android.models

import com.megaplayer.shared.playback.StoredPlaylistBranch
import com.megaplayer.shared.playback.StoredPlaylistPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PersistPlayerStateTest {
    private val oldFormat =
        """{"playWhenReady":true,"repeatMode":2,"shuffleModeEnabled":false,"volume":1.0,"currentPosition":42000,""" +
            """"currentMediaItemIndex":3,"playbackState":3,"queueTitle":"Playlist","mixingOrigin":"PL1"}"""

    @Test
    fun aStateSavedBeforePlaylistPagesStillReads() {
        val state = read(oldFormat)
        assertEquals(42_000L, state.currentPosition)
        assertEquals("PL1", state.mixingOrigin)
        assertNull(state.playlistPage)
        assertFalse("playlistPage" in write(state))
    }

    @Test
    fun thePlaylistPlaceIsSavedWithTheQueue() {
        val page =
            StoredPlaylistPage(
                account = "account",
                playlistId = "PL1",
                loadedSongs = 100,
                lastSongIds = listOf("99", "100"),
                branches = listOf(StoredPlaylistBranch("token", "songs"), StoredPlaylistBranch("other")),
                visitorData = "visitor",
            )
        val state = read(oldFormat).copy(playlistPage = page)
        assertEquals(state, read(write(state)))
    }

    private fun read(json: String) = playbackPersistenceJson.decodeFromString(PersistPlayerState.serializer(), json)

    private fun write(state: PersistPlayerState) = playbackPersistenceJson.encodeToString(PersistPlayerState.serializer(), state)
}
