package com.megaplayer.shared.playback

import com.megaplayer.shared.api.ContinuationBranch
import com.megaplayer.shared.api.PlaylistNotFoundException
import com.megaplayer.shared.api.PlaylistPage
import com.megaplayer.shared.model.SongItem
import com.metrolist.innertubex.InnerTube
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class StoredPlaylistPageTest {
    private val account = InnerTube.SessionSnapshot(cookie = "first")
    private val stored = assertNotNull(page(1..100, "second-page").toStored("PL1"))

    @Test
    fun survivesBeingSaved() {
        val read = Json.decodeFromString(StoredPlaylistPage.serializer(), Json.encodeToString(StoredPlaylistPage.serializer(), stored))
        assertEquals(stored, read)
        val page = assertNotNull(read.toPage(account))
        assertEquals(listOf(ContinuationBranch("second-page", "songs")), page.pending)
    }

    @Test
    fun aFullyLoadedPlaylistHasNothingToContinue() {
        assertNull(page(1..100, null).toStored("PL1"))
        assertNull(page(1..100, "second-page").toStored(null))
    }

    @Test
    fun goesOnFromTheSavedToken() =
        runTest {
            val resumed = assertNotNull(stored.resume({ account }, { error("Not needed") }) { page(101..150, "third-page") })
            assertEquals(ids(101..150), resumed.songs.map { it.id })
            assertEquals(stored, resumed.start)

            val next = assertNotNull(resumed.page.toStored("PL1", resumed.start))
            assertEquals(150, next.loadedSongs)
            assertEquals(ids(141..150), next.lastSongIds)
        }

    @Test
    fun reloadsThePlaylistWhenTheTokenExpired() =
        runTest {
            var tokenRequests = 0
            val resumed =
                stored.resume(
                    session = { account },
                    // Two songs were added to the top meanwhile.
                    firstPage = { page(-1..98, "new-page") },
                    nextPage = {
                        if (tokenRequests++ == 0) error("Expired")
                        page(-1..198, null)
                    },
                )
            assertEquals(ids(101..198), resumed?.songs?.map { it.id })
            assertNull(resumed?.start)
        }

    @Test
    fun fallsBackToAnEarlierSongWhenTheLastOneWasRemoved() {
        assertEquals(98, stored.placeIn(ids(1..99) + ids(101..120)))
        // Of two occurrences the one near the saved place counts.
        assertEquals(99, stored.placeIn(listOf("100") + ids(2..100) + ids(101..120)))
        assertNull(stored.placeIn(ids(200..300)))
    }

    @Test
    fun anotherAccountDoesNotLoadThePlaylist() =
        runTest {
            val other = InnerTube.SessionSnapshot(cookie = "second")
            assertNull(stored.toPage(other))
            assertNull(stored.resume({ other }, { error("Not allowed") }) { error("Not allowed") })
        }

    @Test
    fun stopsForAMissingPlaylistButNotForAFailedRequest() =
        runTest {
            assertNull(stored.resume({ account }, { throw PlaylistNotFoundException("PL1") }) { error("Expired") })
            assertNull(stored.resume({ account }, { page(200..400, null) }) { error("Expired") })
            assertFailsWith<IllegalStateException> { stored.resume({ account }, { error("No network") }) { error("No network") } }
        }

    private fun ids(range: IntRange) = range.map { it.toString() }

    private fun page(
        songs: IntRange,
        token: String?,
    ) = PlaylistPage(
        sections = mapOf("songs" to ids(songs).map { SongItem(it, it, null, emptyList(), null) }),
        pending = listOfNotNull(token?.let { ContinuationBranch(it, "songs") }),
        seen = emptySet(),
        session = account,
    )
}
