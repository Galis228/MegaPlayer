package com.megaplayer.shared.playback.ffmpeg

import com.megaplayer.shared.youtube.playback.PlaybackResource
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DirectPlaybackCacheTest {
    @Test
    fun aSongWhoseFileWasClearedIsNotAvailableAndCanBeCapturedAgain() {
        val directory = File.createTempFile("captures", "").apply { delete() }
        val resource =
            PlaybackResource(
                videoId = "cleared-file",
                url = "https://example.com/audio",
                headers = emptyMap(),
                loudnessDb = null,
                expiresAt = null,
                contentLengthBytes = 2048L,
            )
        try {
            assertTrue(adopt(resource, directory))
            assertNotNull(DirectPlaybackCache.completeResource(resource.videoId))
            assertEquals(setOf(resource.videoId), DirectPlaybackCache.completeVideoIds(setOf(resource.videoId)))

            directory.listFiles().orEmpty().forEach { it.delete() }
            assertNull(DirectPlaybackCache.completeResource(resource.videoId))
            assertEquals(emptySet(), DirectPlaybackCache.completeVideoIds(setOf(resource.videoId)))
            assertFalse(DirectPlaybackCache.hasComplete(resource))

            assertTrue(adopt(resource, directory))
            assertTrue(DirectPlaybackCache.hasComplete(resource))
        } finally {
            DirectPlaybackCache.discard(resource.videoId)
            directory.deleteRecursively()
        }
    }

    private fun adopt(
        resource: PlaybackResource,
        directory: File,
    ): Boolean {
        val source = File.createTempFile("source", ".audio").apply { writeBytes(ByteArray(2048)) }
        return try {
            DirectPlaybackCache.adoptComplete(resource, source, directory, budgetBytes = 1024L * 1024)
        } finally {
            source.delete()
        }
    }
}
