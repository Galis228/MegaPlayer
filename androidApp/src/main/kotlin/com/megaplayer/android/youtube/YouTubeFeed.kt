package com.megaplayer.android.youtube

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class RefreshResult { Updated, NothingNew, Failed, SignedOut }

private const val ENOUGH_UNSEEN = 10
private const val MAX_EXTRA_PAGES = 2

/** Whether the beginning of the list, which is what the user sees after a refresh, stayed the same. */
internal fun sameStart(
    old: List<YouTubeItem>,
    new: List<YouTubeItem>,
): Boolean = old.take(2).map { it.id } == new.take(2).map { it.id }

/** Remembers what was on screen lately. */
class SeenVideos {
    private val ids = LinkedHashSet<String>()

    fun add(id: String) {
        // Seen again: it becomes the newest one.
        ids.remove(id)
        ids += id
        if (ids.size > MAX_SEEN) ids.remove(ids.first())
    }

    fun clear() = ids.clear()

    operator fun contains(id: String) = id in ids

    /** What was not on screen yet in the given order, then the rest beginning with what was seen longest ago. */
    fun <T : YouTubeItem> unseenFirst(items: List<T>): List<T> {
        val (seen, unseen) = items.partition { it.id in ids }
        val order = ids.withIndex().associate { (index, id) -> id to index }
        return unseen + seen.sortedBy { order.getValue(it.id) }
    }

    private companion object {
        const val MAX_SEEN = 500
    }
}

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

    /** The list on screen is being replaced by a newer one and stays in place until that one arrives. */
    var refreshing by mutableStateOf(false)
        private set

    /** Grows with every finished [refresh], so that the page can go back to the start and tell how it ended. */
    var refreshes by mutableIntStateOf(0)
        private set
    var refreshResult by mutableStateOf(RefreshResult.Updated)
        private set

    private var job: Job? = null

    /** Videos the user said are not interesting: a refresh must not bring them back. */
    private val hidden = mutableSetOf<String>()
    private var continuation: String? = null
    private var more: (suspend (String) -> YouTubePage)? = null
    private var retry: () -> Unit = {}

    /** With [saved] the list from the last time stands there until the new one arrives. */
    fun load(
        more: (suspend (String) -> YouTubePage)? = null,
        saved: (suspend () -> YouTubePage?)? = null,
        first: suspend () -> YouTubePage,
    ) {
        this.more = more
        hidden.clear()
        refreshing = false
        continuation = null
        hasMore = false
        items = emptyList()
        shorts = emptyList()
        retry = { load(more, first = first) }
        if (saved == null) {
            run(first)
            return
        }
        job?.cancel()
        loading = true
        failed = false
        signedOut = false
        job =
            scope.launch {
                val old = saved()
                if (old == null || old.items.isEmpty()) {
                    run(first)
                } else {
                    items = old.items
                    shorts = old.shorts
                    refresh(more, quiet = true, first = first)
                }
            }
    }

    /**
     * Loads the list again and shows the old one until the new one is there. A failure leaves the old list as it was.
     * With [seen] the entries already looked at go below the others: YouTube often answers with the same list again.
     */
    fun refresh(
        more: (suspend (String) -> YouTubePage)? = null,
        seen: SeenVideos? = null,
        /** Nobody asked for it, so nobody has to know that it brought nothing new. */
        quiet: Boolean = false,
        first: suspend () -> YouTubePage,
    ) {
        if (items.isEmpty() && shorts.isEmpty()) {
            load(more, first = first)
            return
        }
        job?.cancel()
        loading = false
        refreshing = true
        // Nothing may be added to a list that is about to be replaced.
        hasMore = false
        job =
            scope.launch {
                try {
                    val page = withUnseen(first(), more, seen)
                    val old = items
                    val arranged = page.items.filterNot { it.id in hidden }.let { seen?.unseenFirst(it) ?: it }
                    items = arranged
                    shorts = seen?.unseenFirst(page.shorts) ?: page.shorts
                    this@YouTubeFeed.more = more
                    continuation = page.continuation
                    retry = { load(more, first = first) }
                    failed = false
                    signedOut = false
                    finishRefresh(if (!quiet && sameStart(old, arranged)) RefreshResult.NothingNew else RefreshResult.Updated)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    finishRefresh(if (error is YouTubeSignedOutException) RefreshResult.SignedOut else RefreshResult.Failed)
                }
            }
    }

    private fun finishRefresh(result: RefreshResult) {
        hasMore = continuation != null && more != null
        refreshing = false
        refreshResult = result
        refreshes++
    }

    /** Adds the next pages while there is too little that was not looked at yet. */
    private suspend fun withUnseen(
        first: YouTubePage,
        more: (suspend (String) -> YouTubePage)?,
        seen: SeenVideos?,
    ): YouTubePage {
        var page = first
        if (more == null || seen == null) return page
        repeat(MAX_EXTRA_PAGES) {
            val token = page.continuation ?: return page
            if (page.items.count { it.id !in seen && it.id !in hidden } >= ENOUGH_UNSEEN) return page
            val next =
                try {
                    more(token)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    return page
                }
            page =
                YouTubePage(
                    items = (page.items + next.items).distinctBy { it::class to it.id },
                    continuation = next.continuation.takeIf { next.items.isNotEmpty() },
                    shorts = (page.shorts + next.shorts).distinctBy { it.id },
                )
        }
        return page
    }

    fun loadMore() {
        if (refreshing) return
        val token = continuation ?: return
        val load = more ?: return
        if (loading) return
        retry = ::loadMore
        run { load(token) }
    }

    fun retry() = retry.invoke()

    fun remove(item: YouTubeItem) {
        hidden += item.id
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
