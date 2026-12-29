package com.megaplayer.android.youtube

import com.megaplayer.android.App
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** The first page of a list as it was last time, so that the app opens with it instead of an empty screen. */
internal class YouTubeFeedCache(
    private val directory: () -> File,
) {
    @Serializable
    private class Saved(
        val account: Int,
        val page: YouTubePage,
    )

    private val json = Json { ignoreUnknownKeys = true }

    private fun file(name: String) = File(directory(), "$name.json")

    /** Null when there is nothing or it belongs to another account. */
    suspend fun read(
        name: String,
        account: String,
    ): YouTubePage? =
        attempt {
            val file = file(name)
            if (!file.exists()) return@attempt null
            val saved = json.decodeFromString<Saved>(file.readText())
            // Its address for more entries is old by now; the new page brings its own.
            saved.page.takeIf { saved.account == account.hashCode() }?.copy(continuation = null)
        }

    suspend fun write(
        name: String,
        account: String,
        page: YouTubePage,
    ) {
        if (page.items.isEmpty() && page.shorts.isEmpty()) return
        attempt {
            val file = file(name)
            file.parentFile?.mkdirs()
            val draft = File(file.path + ".new")
            draft.writeText(json.encodeToString(Saved(account.hashCode(), page)))
            draft.renameTo(file)
        }
    }

    suspend fun clear() {
        attempt { directory().deleteRecursively() }
    }

    private suspend fun <T> attempt(block: () -> T?): T? =
        withContext(Dispatchers.IO) {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Only a shortcut: without it the list comes from the network as usual.
                null
            }
        }

    companion object {
        const val HOME = "home"
        const val SUBSCRIPTIONS = "subscriptions"
        val shared = YouTubeFeedCache { File(App.instance.cacheDir, "youtube_feeds") }
    }
}
