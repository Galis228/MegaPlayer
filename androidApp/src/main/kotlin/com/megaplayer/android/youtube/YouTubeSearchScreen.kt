package com.megaplayer.android.youtube

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.shared.ui.icons.MegaPlayerIcons

class YouTubeSearchViewModel(
    private val app: Application,
) : AndroidViewModel(app) {
    var text by mutableStateOf("")

    /** The query whose results are shown; blank while the recent queries are listed instead. */
    var submitted by mutableStateOf("")
        private set
    var filter by mutableStateOf(YouTubeSearchFilter.Videos)
        private set
    var recent by mutableStateOf(YouTubeHistory.queries(app))
        private set
    val results = YouTubeFeed(viewModelScope)

    fun submit(query: String = text) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        text = trimmed
        submitted = trimmed
        YouTubeHistory.addQuery(app, trimmed)
        recent = YouTubeHistory.queries(app)
        load()
    }

    fun choose(filter: YouTubeSearchFilter) {
        if (this.filter == filter) return
        this.filter = filter
        if (submitted.isNotEmpty()) load()
    }

    fun clear() {
        text = ""
        submitted = ""
    }

    fun forget(query: String) {
        YouTubeHistory.removeQuery(app, query)
        recent = YouTubeHistory.queries(app)
    }

    private fun load() {
        val query = submitted
        val filter = filter
        results.load(more = YouTubeApi::moreSearch) { YouTubeApi.search(query, filter) }
    }
}

@Composable
fun YouTubeSearchScreen(
    actions: YouTubeActions,
    onBack: () -> Unit,
    onSearchMusic: (String) -> Unit,
    viewModel: YouTubeSearchViewModel = viewModel(),
) {
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (viewModel.submitted.isEmpty()) runCatching { focus.requestFocus() } }
    LaunchedEffect(viewModel.submitted, viewModel.filter) { listState.scrollToItem(0) }
    LoadMoreEffect(listState, viewModel.results)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        SearchField(viewModel, focus, onBack)
        // "Музыка" hands the same words over to the music search.
        val filters = YouTubeSearchFilter.entries
        val titles = listOf(filters[0].title, "Музыка", filters[1].title, filters[2].title)
        PillChips(
            titles = titles,
            selected = if (viewModel.filter.ordinal == 0) 0 else viewModel.filter.ordinal + 1,
            onSelect = { index ->
                if (index == 1) onSearchMusic(viewModel.text.trim()) else viewModel.choose(filters[if (index == 0) 0 else index - 1])
            },
            modifier = Modifier.padding(vertical = 8.dp),
        )
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 4.dp, bottom = LocalMiniPlayerBottomInset.current + 16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (viewModel.submitted.isEmpty()) {
                items(viewModel.recent, key = { it }) { query ->
                    RecentQuery(query, onClick = { viewModel.submit(query) }, onForget = { viewModel.forget(query) })
                }
            } else {
                feedItems(viewModel.results, actions, emptyText = "Ничего не нашлось")
            }
        }
    }
}

@Composable
private fun SearchField(
    viewModel: YouTubeSearchViewModel,
    focus: FocusRequester,
    onBack: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                .fillMaxWidth()
                .height(56.dp)
                .background(colors.surfaceContainerHigh, CircleShape)
                .padding(horizontal = 4.dp),
    ) {
        IconButton(onClick = onBack) { Icon(MegaPlayerIcons.AutoMirrored.Filled.ArrowBack, "Назад") }
        BasicTextField(
            value = viewModel.text,
            onValueChange = { viewModel.text = it },
            singleLine = true,
            textStyle = LocalTextStyle.current.merge(MaterialTheme.typography.bodyLarge).copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions =
                KeyboardActions(onSearch = {
                    focusManager.clearFocus()
                    viewModel.submit()
                }),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (viewModel.text.isEmpty()) Text("Искать на YouTube", color = colors.onSurfaceVariant)
                    field()
                }
            },
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        if (viewModel.text.isNotEmpty()) {
            IconButton(onClick = {
                viewModel.clear()
                focus.requestFocus()
            }) { Icon(MegaPlayerIcons.Outlined.Close, "Очистить") }
        }
    }
}

@Composable
private fun RecentQuery(
    query: String,
    onClick: () -> Unit,
    onForget: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable {
                    focusManager.clearFocus()
                    onClick()
                }.padding(start = 20.dp, end = 8.dp),
    ) {
        Icon(MegaPlayerIcons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(query, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 16.dp))
        IconButton(onClick = onForget) {
            Icon(MegaPlayerIcons.Outlined.Close, "Убрать запрос", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
