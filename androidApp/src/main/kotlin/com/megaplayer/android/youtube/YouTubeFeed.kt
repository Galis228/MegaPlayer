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
    var loading by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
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

    private fun run(page: suspend () -> YouTubePage) {
        job?.cancel()
        loading = true
        failed = false
        job =
            scope.launch {
                try {
                    val loaded = page()
                    val known = items.mapTo(HashSet()) { it::class to it.id }
                    val added = loaded.items.filter { known.add(it::class to it.id) }
                    items = items + added
                    // A page that adds nothing would be asked for again and again.
                    continuation = loaded.continuation.takeIf { added.isNotEmpty() }
                    hasMore = continuation != null && more != null
                    loading = false
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    loading = false
                    failed = true
                }
            }
    }
}
