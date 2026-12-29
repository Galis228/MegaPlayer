package com.megaplayer.android.youtube

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.megaplayer.shared.ui.components.ChipShelf

/** The video side of the search. The words come from the field it shares with the music. */
class YouTubeSearchViewModel : ViewModel() {
    var filter by mutableStateOf(YouTubeSearchFilter.Videos)
        private set
    val results = YouTubeFeed(viewModelScope)

    private var query = ""

    fun search(query: String) {
        if (query != this.query) filter = YouTubeSearchFilter.Videos
        this.query = query
        load()
    }

    fun choose(filter: YouTubeSearchFilter) {
        if (this.filter == filter) return
        this.filter = filter
        load()
    }

    private fun load() {
        val query = query
        val filter = filter
        results.load(more = YouTubeApi::moreSearch) { YouTubeApi.search(query, filter) }
    }
}

@Composable
fun YouTubeSearchResults(
    viewModel: YouTubeSearchViewModel,
    actions: YouTubeActions,
    listState: LazyListState,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    LoadMoreEffect(listState, viewModel.results)
    LazyColumn(
        state = listState,
        // The rows keep 12 dp of their own; together this is the edge of the field and of the songs.
        contentPadding = PaddingValues(start = 4.dp, end = 4.dp, bottom = bottomPadding),
        modifier = modifier.fillMaxSize(),
    ) {
        // The same chips at the same height as over the songs.
        item(key = "filters") {
            Spacer(Modifier.height(12.dp))
            ChipShelf(
                options = YouTubeSearchFilter.entries - YouTubeSearchFilter.Videos,
                selectedOption = viewModel.filter.takeIf { it != YouTubeSearchFilter.Videos },
                onSelectionChange = { viewModel.choose(it ?: YouTubeSearchFilter.Videos) },
                label = { it.title },
                allLabel = YouTubeSearchFilter.Videos.title,
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        feedItems(viewModel.results, actions, emptyText = "Ничего не нашлось")
    }
}
