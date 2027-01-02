package com.megaplayer.android.youtube

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.android.LocalStartupPresentation
import com.megaplayer.android.ui.component.LocalAppHeaderState
import com.megaplayer.android.ui.component.tabContentTopPadding
import com.megaplayer.android.video.ResumeState
import com.megaplayer.shared.ui.components.Button
import com.megaplayer.shared.ui.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class YouTubeHomeViewModel(
    private val app: Application,
) : AndroidViewModel(app) {
    var unfinished by mutableStateOf<List<Pair<YouTubeVideo, ResumeState>>>(emptyList())
        private set

    /** Null until the history has been read. */
    var hasHistory by mutableStateOf<Boolean?>(null)
        private set

    val similar = YouTubeFeed(viewModelScope)

    /** Recommendations of the signed-in account. */
    val recommended = YouTubeFeed(viewModelScope)
    var topics by mutableStateOf<List<YouTubeTopic>>(emptyList())
        private set
    var topic by mutableIntStateOf(0)
        private set
    private var account: String? = null

    /** What was on screen lately, so that a refresh begins with something else. */
    val seen = SeenVideos()

    /** Counts the refreshes without an account: each one starts from other watched videos. */
    private var round = 0

    fun chooseTopic(index: Int) {
        topic = index
        val token = topics.getOrNull(index - 1)?.token
        if (token == null) loadRecommended() else recommended.load(more = YouTubeApi::moreBrowse) { YouTubeApi.moreBrowse(token) }
    }

    private fun loadRecommended() {
        topic = 0
        val key = YouTubeAccount.key
        // Only at the start: a topic left again has to answer with something else than the last start did.
        val saved: (suspend () -> YouTubePage?)? =
            if (key != null && topics.isEmpty()) ({ YouTubeFeedCache.shared.read(YouTubeFeedCache.HOME, key) }) else null
        recommended.load(more = YouTubeApi::moreBrowse, saved = saved) {
            val (page, topics) = YouTubeApi.home()
            this@YouTubeHomeViewModel.topics = topics
            if (key != null) YouTubeFeedCache.shared.write(YouTubeFeedCache.HOME, key, page)
            page
        }
    }

    /** The chosen topic stays. Its address comes from a new home page, because the old one leads to the same videos. */
    private fun refreshRecommended() {
        val chosen = topics.getOrNull(topic - 1)
        recommended.refresh(more = YouTubeApi::moreBrowse, seen = seen) {
            val (page, fresh) = YouTubeApi.home()
            if (chosen == null) {
                topics = fresh
                YouTubeAccount.key?.let { YouTubeFeedCache.shared.write(YouTubeFeedCache.HOME, it, page) }
                return@refresh page
            }
            val index = fresh.indexOfFirst { it.title == chosen.title }
            val loaded = YouTubeApi.moreBrowse((fresh.getOrNull(index) ?: chosen).token)
            // A topic that YouTube no longer offers is kept with its old neighbours.
            if (index >= 0) {
                topics = fresh
                topic = index + 1
            }
            loaded
        }
    }

    /** Recommendations stay as they are until pulled down or until the account changes. */
    private fun updateAccount(force: Boolean): Boolean {
        val key = YouTubeAccount.key
        val changed = key != account
        account = key
        if (changed) seen.clear()
        if (key == null) {
            // What the account was offered must not stay on the phone after signing out.
            viewModelScope.launch { YouTubeFeedCache.shared.clear() }
            return false
        }
        if (changed) topics = emptyList()
        if (changed) {
            loadRecommended()
        } else if (force) {
            refreshRecommended()
        }
        YouTubeAccount.refreshNotifications()
        return true
    }

    private var basedOn: List<String> = emptyList()

    /** The list of similar videos changes only after something new was watched, so it stays put when coming back. */
    fun update(force: Boolean = false) {
        if (updateAccount(force)) return
        viewModelScope.launch {
            val (watched, stopped) =
                withContext(Dispatchers.IO) { YouTubeHistory.watched(app) to YouTubeHistory.unfinished(app).take(3) }
            unfinished = stopped
            hasHistory = watched.isNotEmpty()
            val ids = watched.map { it.id }
            val latest = ids.take(SEEDS)
            if (latest.isEmpty() || (!force && latest.toSet() == basedOn.toSet())) return@launch
            round = if (force && latest.toSet() == basedOn.toSet()) round + 1 else 0
            basedOn = latest
            val seeds = seeds(ids, round)
            val known = ids.toSet()
            similar.refresh(more = { moreSimilar(it, known) }, seen = seen) { similarTo(seeds, known) }
        }
    }

    private suspend fun similarTo(
        seeds: List<String>,
        watched: Set<String>,
    ): YouTubePage =
        coroutineScope {
            val answers = seeds.map { id -> async { runCatching { YouTubeApi.watch(id).related } } }.map { it.await() }
            // One video may have been deleted; only a failure of all of them means there is no connection.
            if (answers.all { it.isFailure }) throw checkNotNull(answers.first().exceptionOrNull())
            join(answers.mapNotNull { it.getOrNull() }, watched)
        }

    /** [tokens] are the continuations of several lists at once, put together by [join]. */
    private suspend fun moreSimilar(
        tokens: String,
        watched: Set<String>,
    ): YouTubePage =
        coroutineScope {
            val answers =
                tokens.split(' ').map { token -> async { runCatching { YouTubeApi.moreRelated(token) } } }.map { it.await() }
            if (answers.all { it.isFailure }) throw checkNotNull(answers.first().exceptionOrNull())
            join(answers.mapNotNull { it.getOrNull() }, watched)
        }
}

private const val SEEDS = 3

/** The watched videos whose neighbours are shown: the latest ones first, then others with every refresh. */
internal fun seeds(
    watched: List<String>,
    round: Int,
): List<String> {
    if (watched.isEmpty()) return emptyList()
    return List(minOf(SEEDS, watched.size)) { watched[(round * SEEDS + it) % watched.size] }
}

/** One list out of the lists of several videos, without what was already watched. */
internal fun join(
    pages: List<YouTubePage>,
    watched: Set<String>,
): YouTubePage =
    YouTubePage(
        items = interleave(pages.map { it.items }).filter { it is YouTubeVideo && it.id !in watched },
        continuation = pages.mapNotNull { it.continuation }.joinToString(" ").ifEmpty { null },
    )

/** Takes one entry from each list in turn, without repeats. */
internal fun interleave(lists: List<List<YouTubeItem>>): List<YouTubeItem> =
    (0 until (lists.maxOfOrNull { it.size } ?: 0))
        .flatMap { index -> lists.mapNotNull { it.getOrNull(index) } }
        .distinctBy { it.id }

@Composable
fun YouTubeHomeScreen(
    actions: YouTubeActions,
    viewModel: YouTubeHomeViewModel = viewModel(),
) {
    val context = LocalContext.current
    val startup = LocalStartupPresentation.current
    // The splash screen waits for the music page, which is not shown here.
    SideEffect {
        startup?.homeCacheReady = true
        startup?.homeLaidOut = true
    }
    LifecycleResumeEffect(viewModel, YouTubeAccount.key) {
        viewModel.update()
        onPauseOrDispose { }
    }
    val listState = rememberLazyGridState()
    LaunchedEffect(listState) {
        YouTubeSection.scrollToTop.collect { if (it == Screen.Home) listState.animateScrollToItem(0) }
    }
    val signedIn = YouTubeAccount.isSignedIn
    val feed = if (signedIn) viewModel.recommended else viewModel.similar
    LoadMoreEffect(listState, feed)
    RefreshEffect(listState, feed)
    SeenEffect(listState, viewModel.seen)
    Column(Modifier.fillMaxSize()) {
        RefreshableGrid(listState, onRefresh = {
            viewModel.update(force = true)
        }, refreshing = feed.refreshing, topPadding = tabContentTopPadding()) { layout ->
            fullLine("topics") {
                // The list keeps its place by its first entry, so the entry is there before the topics are known.
                Spacer(Modifier.height(1.dp))
                if (signedIn && viewModel.topics.isNotEmpty()) {
                    PillChips(listOf("Все") + viewModel.topics.map { it.title }, viewModel.topic, viewModel::chooseTopic)
                }
            }
            if (signedIn) {
                feedItems(
                    viewModel.recommended,
                    actions,
                    layout,
                    largeVideos = true,
                    emptyText = "Рекомендаций пока нет. Посмотрите что-нибудь, и они появятся.",
                    canHide = true,
                )
                return@RefreshableGrid
            }
            if (viewModel.unfinished.isNotEmpty()) {
                fullLine("continue") { SectionTitle("Продолжить просмотр") }
                itemsIndexed(
                    viewModel.unfinished,
                    key = { _, (video, _) -> "continue:${video.id}" },
                    span = { _, _ -> GridItemSpan(maxLineSpan / layout.columns) },
                ) { index, (video, resume) ->
                    FeedVideo(
                        video = video,
                        actions =
                            YouTubeActions(actions.onVideo, actions.onChannel, onForget = {
                                YouTubeHistory.remove(context, it.id)
                                viewModel.update()
                            }),
                        place = index % layout.columns,
                        columns = layout.columns,
                        largeVideos = false,
                        progress = resume.positionMs.toFloat() / resume.durationMs,
                        note = timeLeft(resume.durationMs - resume.positionMs),
                    )
                }
            }
            when (viewModel.hasHistory) {
                true -> {
                    fullLine("similar") { SectionTitle("Похоже на то, что вы смотрели") }
                    feedItems(viewModel.similar, actions, layout, largeVideos = true, canHide = true)
                }

                false -> {
                    fullLine("empty") { EmptyHome(actions.onSearch) }
                }

                null -> {
                    Unit
                }
            }
        }
    }
}

/** Notes the entries that came into view at least by half. */
@Composable
private fun SeenEffect(
    state: LazyGridState,
    seen: SeenVideos,
) {
    LaunchedEffect(state, seen) {
        snapshotFlow {
            val layout = state.layoutInfo
            layout.visibleItemsInfo
                .filter { it.offset.y + it.size.height / 2 in layout.viewportStartOffset..layout.viewportEndOffset }
                .mapNotNull { (it.key as? String)?.substringAfter(':', "")?.ifEmpty { null } }
        }.collect { it.forEach(seen::add) }
    }
}

/** After a refresh shows the start of the new list, or says why the old one is still there. */
@Composable
internal fun RefreshEffect(
    state: LazyGridState,
    feed: YouTubeFeed,
) {
    val context = LocalContext.current
    // Read here and not in the effect: that is what makes the effect run again.
    val refreshes = feed.refreshes
    var handled by remember(feed) { mutableIntStateOf(refreshes) }
    // Before the new entries are laid out: otherwise the list would follow the old first entry down.
    SideEffect {
        if (handled == refreshes) return@SideEffect
        handled = refreshes
        if (feed.refreshResult == RefreshResult.Updated || feed.refreshResult == RefreshResult.NothingNew) state.requestScrollToItem(0)
        when (feed.refreshResult) {
            RefreshResult.Updated -> Unit
            RefreshResult.NothingNew -> YouTubeAccount.toast(context, "Нового пока нет")
            RefreshResult.Failed -> YouTubeAccount.toast(context, "Не удалось обновить. Проверьте интернет.")
            RefreshResult.SignedOut -> YouTubeAccount.toast(context, "YouTube не узнал ваш аккаунт. Выйдите и войдите заново.")
        }
    }
}

/** A list that loads again when pulled down. */
@Composable
internal fun RefreshableList(
    state: LazyListState,
    onRefresh: () -> Unit,
    refreshing: Boolean,
    topPadding: Dp = 0.dp,
    content: LazyListScope.() -> Unit,
) = Refreshable(onRefresh, refreshing, topPadding) { padding ->
    LazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize(), content = content)
}

/** [FeedGrid] that loads again when pulled down. */
@Composable
internal fun RefreshableGrid(
    state: LazyGridState,
    onRefresh: () -> Unit,
    refreshing: Boolean,
    topPadding: Dp = 0.dp,
    content: LazyGridScope.(FeedLayout) -> Unit,
) = Refreshable(onRefresh, refreshing, topPadding) { padding -> FeedGrid(state, padding, content = content) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Refreshable(
    onRefresh: () -> Unit,
    refreshing: Boolean,
    topPadding: Dp,
    content: @Composable (PaddingValues) -> Unit,
) {
    val pull = rememberPullToRefreshState()
    val header = LocalAppHeaderState.current
    // The list jumps to its start without a scroll, so a header hidden by scrolling has to be told.
    LaunchedEffect(refreshing) { header?.show() }
    PullToRefreshBox(
        // An empty list shows its own progress, the indicator is for the one that stays on screen.
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        state = pull,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pull,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = topPadding),
            )
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        content(PaddingValues(top = topPadding, bottom = LocalMiniPlayerBottomInset.current + 16.dp))
    }
}

@Composable
private fun EmptyHome(onSearch: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
    ) {
        Text("Найдите первое видео", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            "Когда вы что-нибудь посмотрите, здесь появятся похожие видео и то, что не досмотрено.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
        )
        Button(onClick = onSearch) { Text("Искать на YouTube") }
    }
}

internal fun timeLeft(leftMs: Long): String {
    val minutes = ((leftMs + 30_000) / 60_000).coerceAtLeast(1)
    val hours = minutes / 60
    if (hours > 0) return "Осталось $hours ч ${minutes % 60} мин"
    val word =
        when {
            minutes % 100 in 11..14 -> "минут"
            minutes % 10 == 1L -> "минута"
            minutes % 10 in 2..4 -> "минуты"
            else -> "минут"
        }
    return if (word == "минута") "Осталась $minutes $word" else "Осталось $minutes $word"
}
