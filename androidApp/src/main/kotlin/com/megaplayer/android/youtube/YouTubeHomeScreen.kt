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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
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
import com.megaplayer.android.ui.component.tabContentTopPadding
import com.megaplayer.android.video.ResumeState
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

    fun chooseTopic(index: Int) {
        topic = index
        val token = topics.getOrNull(index - 1)?.token
        if (token == null) loadRecommended() else recommended.load(more = YouTubeApi::moreBrowse) { YouTubeApi.moreBrowse(token) }
    }

    private fun loadRecommended() {
        topic = 0
        recommended.load(more = YouTubeApi::moreBrowse) {
            val (page, topics) = YouTubeApi.home()
            this@YouTubeHomeViewModel.topics = topics
            page
        }
    }

    /** Recommendations stay as they are until pulled down or until the account changes. */
    private fun updateAccount(force: Boolean): Boolean {
        val key = YouTubeAccount.key
        val changed = key != account
        account = key
        if (key == null) return false
        if (changed) topics = emptyList()
        if (changed || force) loadRecommended()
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
            val latest = watched.take(3).map { it.id }
            if (latest.isEmpty() || (!force && latest.toSet() == basedOn.toSet())) return@launch
            basedOn = latest
            val seen = watched.mapTo(HashSet()) { it.id }
            similar.load { similarTo(latest, seen) }
        }
    }

    private suspend fun similarTo(
        latest: List<String>,
        seen: Set<String>,
    ): YouTubePage =
        coroutineScope {
            val answers = latest.map { id -> async { runCatching { YouTubeApi.watch(id).related.items } } }.map { it.await() }
            // One video may have been deleted; only a failure of all of them means there is no connection.
            if (answers.all { it.isFailure }) throw checkNotNull(answers.first().exceptionOrNull())
            YouTubePage(interleave(answers.map { it.getOrDefault(emptyList()) }).filter { it is YouTubeVideo && it.id !in seen })
        }
}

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
    val listState = rememberLazyListState()
    LaunchedEffect(listState) {
        YouTubeSection.scrollToTop.collect { if (it == Screen.Home) listState.animateScrollToItem(0) }
    }
    val signedIn = YouTubeAccount.isSignedIn
    LoadMoreEffect(listState, viewModel.recommended)
    Column(Modifier.fillMaxSize()) {
        RefreshableList(listState, onRefresh = { viewModel.update(force = true) }, topPadding = tabContentTopPadding()) {
            item(key = "topics") {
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
                    largeVideos = true,
                    emptyText = "Рекомендаций пока нет. Посмотрите что-нибудь, и они появятся.",
                    canHide = true,
                )
                return@RefreshableList
            }
            if (viewModel.unfinished.isNotEmpty()) {
                item(key = "continue") { SectionTitle("Продолжить просмотр") }
                items(viewModel.unfinished, key = { "continue:${it.first.id}" }) { (video, resume) ->
                    VideoRow(
                        video = video,
                        actions =
                            YouTubeActions(actions.onVideo, actions.onChannel, onForget = {
                                YouTubeHistory.remove(context, it.id)
                                viewModel.update()
                            }),
                        progress = resume.positionMs.toFloat() / resume.durationMs,
                        note = timeLeft(resume.durationMs - resume.positionMs),
                    )
                }
            }
            when (viewModel.hasHistory) {
                true -> {
                    item(key = "similar") { SectionTitle("Похоже на то, что вы смотрели") }
                    feedItems(viewModel.similar, actions, largeVideos = true, canHide = true)
                }

                false -> {
                    item(key = "empty") { EmptyHome(actions.onSearch) }
                }

                null -> {
                    Unit
                }
            }
        }
    }
}

/** A list that loads again when pulled down. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RefreshableList(
    state: LazyListState,
    onRefresh: () -> Unit,
    topPadding: Dp = 0.dp,
    content: LazyListScope.() -> Unit,
) {
    val pull = rememberPullToRefreshState()
    PullToRefreshBox(
        // The list shows its own progress, so the indicator hides as soon as the finger is lifted.
        isRefreshing = false,
        onRefresh = onRefresh,
        state = pull,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pull,
                isRefreshing = false,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = topPadding),
            )
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(top = topPadding, bottom = LocalMiniPlayerBottomInset.current + 16.dp),
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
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
