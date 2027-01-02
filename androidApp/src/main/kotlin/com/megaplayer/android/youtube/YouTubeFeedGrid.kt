package com.megaplayer.android.youtube

import android.content.res.Configuration
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.settings.Settings

/** How many entries fit side by side: large cards, short videos and the narrower short videos of a channel. */
internal data class FeedLayout(
    val columns: Int,
    val shorts: Int,
    val denseShorts: Int,
)

/** Every count of [FeedLayout] divides it, so turning the screen changes only the spans and the list keeps its place. */
private const val FEED_CELLS = 12
private const val CARD_WIDTH = 230f
private const val SHORT_WIDTH = 165f
private const val DENSE_SHORT_WIDTH = 125f

internal fun feedLayout(
    widthDp: Float,
    uprightPhone: Boolean,
    fontScale: Float,
): FeedLayout {
    if (uprightPhone) return FeedLayout(columns = 1, shorts = 2, denseShorts = 3)

    fun inRow(
        width: Float,
        least: Int,
    ) = listOf(2, 3, 4, 6).last { it <= widthDp / width || it == least }
    // Large letters need wider cards, though not twice as wide: the picture takes most of them.
    val card = CARD_WIDTH * (1f + (fontScale - 1f).coerceAtLeast(0f) / 2f)
    return FeedLayout(
        columns = (widthDp / card).toInt().coerceIn(1, 3),
        shorts = inRow(SHORT_WIDTH, least = 2),
        denseShorts = inRow(DENSE_SHORT_WIDTH, least = 3),
    )
}

/** Start and end padding of a cell that leave equal cards, [edge] at the sides of the screen and [gap] between the cards. */
internal fun cellPadding(
    place: Int,
    inRow: Int,
    edge: Float,
    gap: Float,
): Pair<Float, Float> {
    val start = edge + place * (gap - 2 * edge) / inRow
    return start to (2 * edge + (inRow - 1) * gap) / inRow - start
}

private fun Modifier.cell(
    place: Int,
    inRow: Int,
    edge: Float = 12f,
    gap: Float = 16f,
): Modifier {
    val (start, end) = cellPadding(place, inRow, edge, gap)
    return padding(start = start.dp, end = end.dp)
}

private val YouTubeItem.isCard get() = this is YouTubeVideo || this is YouTubePlaylist

/** The column of every entry; the ones that are not cards take a whole line. */
internal fun cardPlaces(
    items: List<YouTubeItem>,
    columns: Int,
): List<Int> {
    var next = 0
    return items.map { item ->
        val place = if (item.isCard) next else 0
        next = if (item.isCard) (next + 1) % columns else 0
        place
    }
}

/** How many entries go above the shelf of short videos: one full line of cards. */
internal fun countBeforeShorts(
    items: List<YouTubeItem>,
    columns: Int,
): Int {
    if (columns == 1) return minOf(1, items.size)
    var cards = 0
    val last = items.indexOfFirst { it.isCard && ++cards == columns }
    return if (last < 0) items.size else last + 1
}

/** A list of YouTube with as many large cards in a line as fit. On an upright phone it is a plain list. */
@Composable
internal fun FeedGrid(
    state: LazyGridState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: LazyGridScope.(FeedLayout) -> Unit,
) {
    val configuration = LocalConfiguration.current
    val uprightPhone = configuration.smallestScreenWidthDp < 600 && configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxSize()) {
        val layout = feedLayout(maxWidth.value, uprightPhone, fontScale)
        LazyVerticalGrid(
            columns = GridCells.Fixed(FEED_CELLS),
            state = state,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) { content(layout) }
    }
}

/** An entry as wide as the list. */
internal fun LazyGridScope.fullLine(
    key: Any,
    content: @Composable () -> Unit,
) = item(key = key, span = { GridItemSpan(maxLineSpan) }) { Column { content() } }

/** The entries of [feed] with its shelf of short videos, then its progress, error or "nothing found" line. */
internal fun LazyGridScope.feedItems(
    feed: YouTubeFeed,
    actions: YouTubeActions,
    layout: FeedLayout,
    /** In one column: cards instead of rows. Several columns always have cards. */
    largeVideos: Boolean = false,
    emptyText: String = "Здесь пока ничего нет",
    canHide: Boolean = false,
    showChannel: Boolean = true,
    /** Narrower short videos on the page of a channel, as in YouTube itself. */
    denseShorts: Boolean = false,
    filter: (YouTubeVideo) -> Boolean = { true },
) {
    val columns = layout.columns
    val all = feed.items.filter { it !is YouTubeVideo || filter(it) }
    val shown = all.filter { it !is YouTubeShort }

    fun entries(list: List<YouTubeItem>) {
        val places = cardPlaces(list, columns)
        itemsIndexed(
            list,
            key = { _, item -> "${item::class.simpleName}:${item.id}" },
            span = { _, item -> GridItemSpan(if (item.isCard) maxLineSpan / columns else maxLineSpan) },
            contentType = { _, item -> item::class },
        ) { index, item ->
            when (item) {
                is YouTubeVideo -> {
                    val hide = if (canHide) ({ feed.remove(item) }) else null
                    FeedVideo(item, actions, places[index], columns, largeVideos, onHide = hide, showChannel = showChannel)
                }

                is YouTubePlaylist -> {
                    if (columns > 1) {
                        PlaylistCard(item, Modifier.cell(places[index], columns)) { actions.onPlaylist(item) }
                    } else {
                        PlaylistRow(item) { actions.onPlaylist(item) }
                    }
                }

                is YouTubeChannel -> {
                    ChannelCard(item) { actions.onChannel(item.id, item.name) }
                }

                // Short videos are shown below; the rest is only on the page of a channel, which shows it itself.
                is YouTubeShort, is YouTubeTrailer, is YouTubeShelf, is YouTubePost -> {
                    Unit
                }
            }
        }
    }

    fun shorts(list: List<YouTubeShort>) {
        val inRow = if (denseShorts) layout.denseShorts else layout.shorts
        val gap = if (denseShorts) 4f else 8f
        itemsIndexed(
            list,
            key = { _, short -> "YouTubeShort:${short.id}" },
            span = { _, _ -> GridItemSpan(maxLineSpan / inRow) },
            contentType = { _, _ -> YouTubeShort::class },
        ) { index, short ->
            ShortCard(
                short,
                { actions.onShort(short) },
                Modifier.cell(index % inRow, inRow, edge = if (denseShorts) 4f else 12f, gap = gap).padding(bottom = gap.dp),
                ratio = if (denseShorts) 9f / 16f else 9f / 15f,
            )
        }
    }
    // A list of nothing but short videos was opened for them.
    val hideShorts = Settings.shared.youtubeHideShorts
    val shortVideos = if (hideShorts && shown.isNotEmpty()) emptyList() else all.filterIsInstance<YouTubeShort>()
    val shelf = if (hideShorts) emptyList() else feed.shorts
    if (shortVideos.isNotEmpty()) shorts(shortVideos)
    val beforeShelf = if (shelf.isEmpty()) 0 else countBeforeShorts(shown, columns)
    entries(shown.take(beforeShelf))
    if (shelf.isNotEmpty()) fullLine("shorts") { ShortsShelf(shelf, actions) }
    entries(shown.drop(beforeShelf))
    feedState(feed, isEmpty = all.isEmpty() && shelf.isEmpty(), emptyText)
}

/** A video of a list: a row or a large card in one column, a card of its own in several. */
@Composable
internal fun FeedVideo(
    video: YouTubeVideo,
    actions: YouTubeActions,
    place: Int,
    columns: Int,
    largeVideos: Boolean,
    onHide: (() -> Unit)? = null,
    showChannel: Boolean = true,
    progress: Float? = video.watched?.let { it / 100f },
    note: String? = null,
) {
    if (columns > 1) {
        VideoCard(
            video,
            actions,
            Modifier.cell(place, columns),
            onHide = onHide,
            rounded = true,
            showChannel = showChannel,
            progress = progress,
            note = note,
        )
    } else if (largeVideos) {
        VideoCard(video, actions, onHide = onHide)
    } else {
        VideoRow(video, actions, progress = progress, note = note, onHide = onHide, showChannel = showChannel)
    }
}

// Alone in the list it must not hold the scroll position, or the loaded entries would appear above the screen.
internal fun LazyGridScope.feedState(
    feed: YouTubeFeed,
    isEmpty: Boolean,
    emptyText: String,
) = fullLine(if (isEmpty) "feed_empty" else "feed_state") { FeedState(feed, isEmpty, emptyText) }

@Composable
internal fun LoadMoreEffect(
    state: LazyGridState,
    feed: YouTubeFeed,
    /** With a filter: how many entries match it. The search for more stops when several pages in a row bring none. */
    matching: (() -> Int)? = null,
) = LoadMoreNearEnd(state, feed, matching) {
    val layout = state.layoutInfo
    (layout.visibleItemsInfo.lastOrNull()?.index ?: 0) >= layout.totalItemsCount - LOAD_BEFORE_END
}
