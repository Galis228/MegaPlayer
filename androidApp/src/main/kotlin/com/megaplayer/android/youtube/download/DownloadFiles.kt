package com.megaplayer.android.youtube.download

import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

private val videoIds = Regex("[A-Za-z0-9_-]{6,20}")

/**
 * Keeps every video in a directory of its own: the files, the picture and what is known about it. The app's caches are
 * elsewhere, so clearing them leaves the downloads alone.
 */
class DownloadFiles(
    private val root: File,
) {
    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

    fun directory(videoId: String): File {
        require(videoIds.matches(videoId)) { "Not a video id" }
        return File(root, videoId)
    }

    fun part(
        videoId: String,
        kind: PartKind,
    ): File = File(directory(videoId), kind.fileName)

    fun cover(videoId: String): File = File(directory(videoId), "cover.jpg")

    fun freeBytes(): Long {
        root.mkdirs()
        return root.usableSpace
    }

    @Synchronized
    fun save(download: VideoDownload) {
        val directory = directory(download.id)
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Could not create the download directory")
        // A half-written description would lose the whole video.
        val fresh = File(directory, "$INFO.new")
        fresh.writeText(json.encodeToString(VideoDownload.serializer(), download))
        if (!fresh.renameTo(File(directory, INFO))) throw IOException("Could not save the download")
    }

    @Synchronized
    fun delete(videoId: String) {
        directory(videoId).deleteRecursively()
    }

    /** Oldest first. Downloads cut off with the app wait in the queue again. */
    @Synchronized
    fun load(): List<VideoDownload> =
        root
            .listFiles { file -> file.isDirectory && videoIds.matches(file.name) }
            .orEmpty()
            .mapNotNull { directory ->
                val saved =
                    runCatching { json.decodeFromString(VideoDownload.serializer(), File(directory, INFO).readText()) }.getOrNull()
                if (saved == null || saved.id != directory.name) {
                    directory.deleteRecursively()
                    null
                } else {
                    checked(saved)
                }
            }.sortedBy { it.addedAt }

    private fun checked(saved: VideoDownload): VideoDownload {
        // What was not flushed before a crash is fetched again.
        val parts =
            saved.transfer.parts.map { part ->
                val length = part(saved.id, part.kind).length()
                when {
                    length >= part.received -> part
                    part.positionMs > 0 -> part.copy(received = length, positionMs = 0, done = false)
                    else -> part.copy(received = length, done = false)
                }
            }
        val whole = parts.isNotEmpty() && parts.all { it.done }
        val download = saved.copy(transfer = saved.transfer.copy(parts = parts), hasCover = cover(saved.id).length() > 0)
        return when (saved.state) {
            DownloadState.Running -> download.copy(state = DownloadState.Queued)
            DownloadState.Done if !whole -> download.copy(state = DownloadState.Failed, error = DownloadError.Missing)
            else -> download
        }
    }

    private companion object {
        const val INFO = "info.json"
    }
}
