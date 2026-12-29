package com.megaplayer.android.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class SearchSide(
    val title: String,
) {
    Music("Музыка"),
    Video("Видео"),
}

/** One query, two kinds of results. Each side is searched when it is opened, and once per query. */
class SearchSides {
    var side by mutableStateOf(SearchSide.Music)
        private set

    /** The query whose results are on screen; null while it is being typed. */
    var submitted by mutableStateOf<String?>(null)
        private set

    /** Results stay "open" while their query is edited; only "back" leaves them. */
    var resultsOpen by mutableStateOf(false)
        private set
    private var openedOn: SearchSide? = null
    private val loaded = mutableMapOf<SearchSide, String>()

    /** Opened from a part of the app: its own side comes first, but coming back from a page changes nothing. */
    fun open(from: SearchSide) {
        if (from == openedOn) return
        openedOn = from
        side = from
    }

    /** The page is gone. Without results left behind, the next visit starts anew. */
    fun leave() {
        if (!resultsOpen) openedOn = null
    }

    fun choose(side: SearchSide) {
        this.side = side
    }

    fun submit(query: String) {
        submitted = query
        resultsOpen = true
        // Asking again for the same words must bring new results on the open side.
        loaded.remove(side)
        // Searching for videos takes the songs' results away, because the field belongs to them.
        loaded.remove(SearchSide.Music)
    }

    /** The text of the field changed. The songs are tied to that text, the videos are not. */
    fun edit() {
        submitted = null
        loaded.remove(SearchSide.Music)
    }

    fun close() {
        submitted = null
        resultsOpen = false
        loaded.clear()
    }

    /** The query the open side still has to be searched for, given out only once. */
    fun takeQuery(): String? {
        val query = submitted?.takeIf { it != loaded[side] } ?: return null
        loaded[side] = query
        return query
    }

    /** The music search replaced a pasted link with the name of the song it leads to. */
    fun replaced(query: String) {
        submitted = query
        loaded[SearchSide.Music] = query
    }
}
