package com.megaplayer.android.youtube

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A list that loads page by page. A new [load] replaces the one still running. */
class YouTubeFeed(
    private val scope: CoroutineScope,
) {
    var items by mutableStateOf<List<YouTubeItem>>(emptyList())
        private set

    /** The shelf of short videos between the ordinary ones. */
    var shorts by mutableStateOf<List<YouTubeShort>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    /** The account has to sign in again. */
    var signedOut by mutableStateOf(false)
        private set
    var hasMore by mutableStateOf(false)
        private set

    private var job: Job? = null
    private var continuation: String? = null
    private var more: (suspend (String) -> YouTubePage)? = null
    private var retry: () -> Unit = {}

    fun load(
        more: (suspend (String) -> YouTubePage)? = null,
        first: suspend () -> YouTubePage,
    ) {
        this.more = more
        continuation = null
        hasMore = false
        items = emptyList()
        shorts = emptyList()
        retry = { load(more, first) }
        run(first)
    }

    fun loadMore() {
        val token = continuation ?: return
        val load = more ?: return
        if (loading) return
        retry = ::loadMore
        run { load(token) }
    }

    fun retry() = retry.invoke()

    fun remove(item: YouTubeItem) {
        items = items - item
    }

    private fun run(page: suspend () -> YouTubePage) {
        job?.cancel()
        loading = true
        failed = false
        signedOut = false
        job =
            scope.launch {
                try {
                    val loaded = page()
                    val known = items.mapTo(HashSet()) { it::class to it.id }
                    val added = loaded.items.filter { known.add(it::class to it.id) }
                    items = items + added
                    if (shorts.isEmpty()) shorts = loaded.shorts
                    // A page that adds nothing would be asked for again and again.
                    continuation = loaded.continuation.takeIf { added.isNotEmpty() || loaded.shorts.isNotEmpty() }
                    hasMore = continuation != null && more != null
                    loading = false
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    loading = false
                    signedOut = error is YouTubeSignedOutException
                    failed = true
                }
            }
    }
}
