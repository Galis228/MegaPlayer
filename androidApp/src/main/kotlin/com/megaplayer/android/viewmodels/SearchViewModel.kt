/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.android.viewmodels

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.megaplayer.android.youtube.YouTubeHistory
import com.megaplayer.shared.viewmodels.SearchViewModel as SharedSearchViewModel

class SearchViewModel(
    app: Application,
) : ViewModel() {
    val shared = SharedSearchViewModel(viewModelScope)
    val sides = SearchSides()
    var hasRequestedInitialFocus = false

    init {
        // Until version 1.0.6 the YouTube search kept a history of its own.
        shared.mergeSearchHistory(YouTubeHistory.takeQueries(app))
    }
}
