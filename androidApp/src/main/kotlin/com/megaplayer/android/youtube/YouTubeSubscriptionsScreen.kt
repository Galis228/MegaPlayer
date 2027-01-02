package com.megaplayer.android.youtube

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.megaplayer.android.ui.component.AppHeaderState
import com.megaplayer.android.ui.component.LocalAppHeaderState
import com.megaplayer.android.ui.component.tabContentTopPadding
import com.megaplayer.shared.ui.components.Button
import com.megaplayer.shared.ui.components.FilledTonalButton
import com.megaplayer.shared.ui.navigation.Screen
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class SubscriptionFilter(
    val title: String,
    val matches: (YouTubeVideo) -> Boolean,
) {
    All("Все", { true }),
    Today("Сегодня", { it.isLive || isFromToday(it.age) }),
    Live("Трансляции", { it.isLive }),
    Unfinished("Не досмотрено", { (it.watched ?: 0) in 1..94 }),
}

private val HOURS = Regex("""(\d+)\s*(ч(?!\p{L})|час|hour|hr)""", RegexOption.IGNORE_CASE)
private val MINUTES = Regex("""\d+\s*(мин|сек|minute|second|min\b|sec\b)""", RegexOption.IGNORE_CASE)

/** YouTube says only how long ago a video came out, so "today" means less than a day ago. */
internal fun isFromToday(age: String): Boolean = MINUTES.containsMatchIn(age) || HOURS.containsMatchIn(age)

class YouTubeSubscriptionsViewModel : ViewModel() {
    var channels by mutableStateOf<List<YouTubeChannel>>(emptyList())
        private set

    /** The channel whose videos are shown; null shows all subscriptions. */
    var channel by mutableStateOf<YouTubeChannel?>(null)
        private set
    var filter by mutableStateOf(SubscriptionFilter.All)
    val feed = YouTubeFeed(viewModelScope)
    private var account: String? = null

    fun update(force: Boolean = false) {
        val key = YouTubeAccount.key
        if (key == account && !force) return
        if (key != account) {
            channel = null
            channels = emptyList()
        }
        val changed = key != account
        account = key
        if (key == null) return
        load(refresh = !changed)
        viewModelScope.launch { runCatching { YouTubeApi.subscriptions() }.onSuccess { if (key == account) channels = it } }
    }

    fun choose(channel: YouTubeChannel?) {
        this.channel = channel.takeUnless { it?.id == this.channel?.id }
        filter = SubscriptionFilter.All
        load()
    }

    private fun load(refresh: Boolean = false) {
        val channel = channel
        val more: suspend (String) -> YouTubePage =
            { token -> YouTubeApi.moreBrowse(token).let { if (channel == null) it else it.withChannel(channel) } }
        val key = YouTubeAccount.key
        val first: suspend () -> YouTubePage = {
            if (channel == null) {
                YouTubeApi.subscriptionVideos().also {
                    if (key != null) YouTubeFeedCache.shared.write(YouTubeFeedCache.SUBSCRIPTIONS, key, it)
                }
            } else {
                YouTubeApi.channel(channel.id).videos
            }
        }
        val saved: (suspend () -> YouTubePage?)? =
            if (key != null && channel == null) ({ YouTubeFeedCache.shared.read(YouTubeFeedCache.SUBSCRIPTIONS, key) }) else null
        // The newest videos come first here, so a refresh keeps the order.
        if (refresh) feed.refresh(more, first = first) else feed.load(more, saved, first)
    }
}

@Composable
fun YouTubeSubscriptionsScreen(
    actions: YouTubeActions,
    onLogin: () -> Unit,
    viewModel: YouTubeSubscriptionsViewModel = viewModel(),
) {
    LifecycleResumeEffect(viewModel, YouTubeAccount.key) {
        viewModel.update()
        onPauseOrDispose { }
    }
    val listState = rememberLazyGridState()
    val header = LocalAppHeaderState.current
    val strip = remember(header) { ChannelStripState(header) }
    val stripHeight = if (viewModel.channels.isEmpty()) 0.dp else channelStripHeight()
    strip.height = with(LocalDensity.current) { stripHeight.toPx() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(listState) {
        YouTubeSection.scrollToTop.collect {
            if (it != Screen.YouTubeSubscriptions) return@collect
            launch { strip.show() }
            listState.animateScrollToItem(0)
        }
    }
    // A refreshed list is at its start without having been scrolled there.
    LaunchedEffect(viewModel.feed.refreshing) { strip.show() }

    fun choose(channel: YouTubeChannel?) {
        viewModel.choose(channel)
        // The other videos are seen from the first one, also when the channel was chosen far down the list.
        listState.requestScrollToItem(0)
        scope.launch { strip.show() }
        scope.launch { header?.show() }
    }
    val filter = viewModel.filter
    val matching =
        remember(filter) {
            { viewModel.feed.items.count { it is YouTubeVideo && filter.matches(it) } }.takeIf { filter != SubscriptionFilter.All }
        }
    LoadMoreEffect(listState, viewModel.feed, matching)
    RefreshEffect(listState, viewModel.feed)
    val topPadding = tabContentTopPadding()
    Column(Modifier.fillMaxSize()) {
        if (!YouTubeAccount.isSignedIn) {
            Column(Modifier.padding(top = topPadding)) { SignInCard(onLogin) }
            return@Column
        }
        Box(Modifier.nestedScroll(strip.connection)) {
            RefreshableGrid(
                listState,
                onRefresh = { viewModel.update(force = true) },
                refreshing = viewModel.feed.refreshing,
                topPadding = topPadding + stripHeight,
            ) { layout ->
                fullLine("filters") {
                    val channel = viewModel.channel
                    if (channel == null) {
                        PillChips(
                            titles = SubscriptionFilter.entries.map { it.title },
                            selected = viewModel.filter.ordinal,
                            onSelect = { viewModel.filter = SubscriptionFilter.entries[it] },
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 10.dp),
                        ) {
                            FilledTonalButton(onClick = { actions.onChannel(channel.id, channel.name) }) { Text("Открыть канал") }
                            FilledTonalButton(onClick = { choose(null) }) { Text("Все каналы") }
                        }
                    }
                }
                feedItems(
                    viewModel.feed,
                    actions,
                    layout,
                    largeVideos = true,
                    emptyText =
                        if (viewModel.filter == SubscriptionFilter.All) {
                            "Новых видео нет. Подпишитесь на каналы, и их видео появятся здесь."
                        } else {
                            "Среди загруженных видео таких нет"
                        },
                    filter = viewModel.filter.matches,
                )
                if (viewModel.filter != SubscriptionFilter.All && viewModel.feed.hasMore && !viewModel.feed.loading) {
                    fullLine("search_on") {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            FilledTonalButton(onClick = viewModel.feed::loadMore) { Text("Искать дальше") }
                        }
                    }
                }
            }
            if (viewModel.channels.isNotEmpty()) {
                ChannelStrip(
                    viewModel.channels,
                    viewModel.channel,
                    ::choose,
                    Modifier
                        .offset { IntOffset(0, topPadding.roundToPx() - strip.shift.roundToInt()) }
                        .height(stripHeight)
                        // The list goes on under a finger that starts on the channels.
                        .scrollable(listState, Orientation.Vertical, reverseDirection = true)
                        .background(MaterialTheme.colorScheme.surface),
                )
            }
        }
    }
}

/**
 * Hides the channels while the list goes down and brings them back as soon as it goes up, wherever it is.
 * They leave after the line with the app's name, under the header, and come back after it.
 */
@Stable
internal class ChannelStripState(
    private val header: AppHeaderState?,
) {
    var height = 0f
    private var hidden by mutableFloatStateOf(0f)
    private var scrolled = 0f

    /** The latest movement by itself; an earlier one gives way to it and to a finger. */
    private var move = 0
    private val limit get() = height + if (header?.canHide == true) header.limit else 0f

    /** How far above its place the strip is. It never lags behind the header and leaves no gap. */
    val shift: Float get() = maxOf(hidden, header?.hidden ?: 0f)

    val connection =
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                move++
                scrolled = if (available.y > 0f) 0f else (scrolled - consumed.y).coerceAtLeast(0f)
                hidden = (hidden - consumed.y - available.y.coerceAtLeast(0f)).coerceIn(0f, limit)
                return Offset.Zero
            }

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity {
                // Near the start of the list hidden channels would leave a hole.
                if (hidden > 0f && hidden < limit) moveTo(if (hidden > limit / 2 && scrolled >= limit) limit else 0f)
                return Velocity.Zero
            }
        }

    suspend fun show() {
        scrolled = 0f
        if (hidden != 0f) moveTo(0f)
    }

    private suspend fun moveTo(target: Float) {
        val mine = ++move
        animate(hidden, target) { value, _ -> if (mine == move) hidden = value }
    }
}

/** Known before the strip is measured, so that the list below does not jump. */
@Composable
private fun channelStripHeight(): Dp =
    82.dp +
        with(LocalDensity.current) {
            MaterialTheme.typography.bodySmall.lineHeight
                .toDp()
        }

@Composable
private fun ChannelStrip(
    channels: List<YouTubeChannel>,
    selected: YouTubeChannel?,
    onSelect: (YouTubeChannel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = 8.dp),
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
    ) {
        items(channels, key = { it.id }) { channel ->
            val current = channel.id == selected?.id
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                    Modifier
                        .width(76.dp)
                        .semantics { if (channel.hasNew) stateDescription = "Есть новые видео" }
                        .selectable(selected = current, role = Role.Tab) { onSelect(channel) }
                        .padding(4.dp),
            ) {
                Box {
                    Avatar(
                        channel.name,
                        channel.avatar,
                        Modifier
                            .size(56.dp)
                            .border(2.dp, if (current) colors.onSurface else Color.Transparent, CircleShape)
                            .padding(if (current) 4.dp else 0.dp),
                    )
                    if (channel.hasNew) {
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(16.dp)
                                .background(colors.surface, CircleShape)
                                .padding(3.dp)
                                .background(linkColor, CircleShape),
                        )
                    }
                }
                Text(
                    channel.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (current) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** Stands in for the pages that only an account has. */
@Composable
internal fun SignInCard(
    onLogin: () -> Unit,
    title: String = "Войдите, чтобы увидеть свой YouTube",
    text: String = "Подписки, рекомендации, история и плейлисты появятся здесь. Вход общий с музыкой.",
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 44.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp, bottom = 20.dp),
        )
        Button(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text("Войти через Google") }
    }
}
