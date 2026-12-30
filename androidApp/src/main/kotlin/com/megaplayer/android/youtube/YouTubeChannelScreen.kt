package com.megaplayer.android.youtube

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.utils.startActivitySafely
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.components.loadingShimmer
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** One tab of a channel with its own list and order. */
@Stable
class YouTubeChannelTabState(
    val tab: YouTubeChannelTab,
    val feed: YouTubeFeed,
) {
    /** The list is asked for when the tab is first shown. */
    var opened by mutableStateOf(false)
        internal set
    var sorts by mutableStateOf<List<YouTubeSort>>(emptyList())
        private set
    var sort by mutableIntStateOf(0)
        internal set

    internal fun offer(sorts: List<YouTubeSort>) {
        this.sorts = sorts
        sort = sorts.indexOfFirst { it.selected }.coerceAtLeast(0)
    }
}

class YouTubeChannelViewModel(
    private val channelId: String,
) : ViewModel() {
    var page by mutableStateOf<YouTubeChannelPage?>(null)
        private set
    var tabs by mutableStateOf<List<YouTubeChannelTabState>>(emptyList())
        private set
    var about by mutableStateOf<YouTubeChannelAbout?>(null)
        private set
    var aboutFailed by mutableStateOf(false)
        private set

    /** The list of the tab the channel opens with; it arrives together with the page. */
    val start = YouTubeFeed(viewModelScope)

    init {
        start.load(more = { token -> more(page?.selected ?: YouTubeChannelTab.Videos, token) }) {
            val (page, list) = YouTubeApi.channelStart(channelId)
            this.page = page
            tabs =
                page.tabs.keys.map { tab ->
                    if (tab != page.selected) return@map YouTubeChannelTabState(tab, YouTubeFeed(viewModelScope))
                    YouTubeChannelTabState(tab, start).apply {
                        opened = true
                        offer(page.sorts)
                    }
                }
            list
        }
    }

    fun open(state: YouTubeChannelTabState) {
        val page = page ?: return
        if (state.opened) return
        state.opened = true
        state.feed.load(more = { more(state.tab, it) }) {
            val (sorts, list) = YouTubeApi.channelTab(page.channel, state.tab, page.tabs.getValue(state.tab))
            state.offer(sorts)
            list
        }
    }

    fun sort(
        state: YouTubeChannelTabState,
        index: Int,
    ) {
        val sort = state.sorts.getOrNull(index) ?: return
        if (index == state.sort) return
        state.sort = index
        state.feed.load(more = { more(state.tab, it) }) { more(state.tab, sort.token) }
    }

    /** The page has only the text of the channel; the links, the date and the views are asked for separately. */
    fun loadAbout() {
        val token = page?.aboutToken ?: return
        if (about != null) return
        aboutFailed = false
        viewModelScope.launch {
            try {
                about = YouTubeApi.channelAbout(token)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                aboutFailed = true
            }
        }
    }

    private suspend fun more(
        tab: YouTubeChannelTab,
        token: String,
    ): YouTubePage = YouTubeApi.moreOfChannel(page?.channel ?: YouTubeChannel(channelId, ""), tab, token)
}

/** Moves the header of a channel out of sight before its list scrolls, and back after the list has reached its start. */
@Stable
private class ChannelHeaderState(
    initial: Float = 0f,
) {
    var hidden by mutableFloatStateOf(initial)
        private set
    var height by mutableFloatStateOf(0f)

    val connection =
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset = if (available.y < 0f) move(available.y) else Offset.Zero

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset = if (available.y > 0f) move(available.y) else Offset.Zero
        }

    private fun move(delta: Float): Offset {
        val before = hidden.coerceAtMost(height)
        hidden = (before - delta).coerceIn(0f, height)
        return Offset(0f, before - hidden)
    }

    companion object {
        val Saver = Saver<ChannelHeaderState, Float>(save = { it.hidden }, restore = { ChannelHeaderState(it) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeChannelScreen(
    channelId: String,
    name: String,
    actions: YouTubeActions,
    onBack: () -> Unit,
    viewModel: YouTubeChannelViewModel = viewModel(key = "youtube-channel-$channelId") { YouTubeChannelViewModel(channelId) },
) {
    val context = LocalContext.current
    val page = viewModel.page
    val header = rememberSaveable(saver = ChannelHeaderState.Saver) { ChannelHeaderState() }
    var telling by rememberSaveable { mutableStateOf(false) }
    val title =
        page
            ?.channel
            ?.name
            .orEmpty()
            .ifBlank { name }
    val top: @Composable () -> Unit = {
        ChannelHeader(title, page, onAbout = {
            viewModel.loadAbout()
            telling = true
        })
    }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                // Below this the name in the header is still in sight.
                val passed by remember(header) { derivedStateOf { header.height > 0f && header.hidden > header.height * 0.6f } }
                val shown by animateFloatAsState(
                    if (passed) 1f else 0f,
                    MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "channelTitle",
                )
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.graphicsLayer { alpha = shown })
            },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(MegaPlayerIcons.AutoMirrored.Filled.ArrowBack, "Назад") }
            },
            actions = {
                IconButton(onClick = { context.shareText("https://www.youtube.com/channel/$channelId") }) {
                    Icon(MegaPlayerIcons.Outlined.Share, "Поделиться")
                }
                IconButton(onClick = actions.onSearch) { Icon(MegaPlayerIcons.Outlined.Search, "Поиск") }
            },
        )
        if (viewModel.tabs.isEmpty()) {
            LazyColumn(contentPadding = listPadding(), modifier = Modifier.fillMaxSize()) {
                item(key = "header") { top() }
                if (viewModel.start.failed) {
                    feedState(viewModel.start, isEmpty = true, "Здесь пока ничего нет")
                } else {
                    item(key = "placeholder") { ChannelPlaceholder(tab = null) }
                }
            }
        } else {
            ChannelTabsContent(viewModel, header, actions, top)
        }
    }
    if (telling && page != null) {
        AboutSheet(title, page, viewModel) { telling = false }
    }
}

@Composable
private fun listPadding() = PaddingValues(bottom = LocalMiniPlayerBottomInset.current + 16.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelTabsContent(
    viewModel: YouTubeChannelViewModel,
    header: ChannelHeaderState,
    actions: YouTubeActions,
    top: @Composable () -> Unit,
) {
    val tabs = viewModel.tabs
    val scope = rememberCoroutineScope()
    val start = tabs.indexOfFirst { it.tab == viewModel.page?.selected }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { tabs.size }
    // Kept here and not in the pages, because the header scrolls the list of the current page.
    val lists = tabs.map { state -> key(state.tab) { rememberLazyListState() } }
    LaunchedEffect(pager, tabs) {
        snapshotFlow { pager.targetPage }.collect { index -> tabs.getOrNull(index)?.let(viewModel::open) }
    }
    val links =
        remember(tabs, pager) {
            ChannelTabs(
                has = { tab -> tabs.any { it.tab == tab } },
                open = { tab -> scope.launch { pager.animateScrollToPage(tabs.indexOfFirst { it.tab == tab }) } },
            )
        }
    Layout(
        modifier = Modifier.fillMaxSize().clipToBounds().nestedScroll(header.connection),
        content = {
            Column(
                // The page also scrolls under a finger that starts on the header.
                Modifier.scrollable(lists[pager.currentPage.coerceIn(lists.indices)], Orientation.Vertical, reverseDirection = true),
            ) { top() }
            SecondaryScrollableTabRow(
                selectedTabIndex = pager.targetPage.coerceIn(tabs.indices),
                edgePadding = 0.dp,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                tabs.forEachIndexed { index, state ->
                    val current = index == pager.targetPage
                    Tab(
                        selected = current,
                        onClick = {
                            scope.launch { if (current) lists[index].animateScrollToItem(0) else pager.animateScrollToPage(index) }
                        },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        text = { Text(state.tab.title, maxLines = 1) },
                    )
                }
            }
            HorizontalPager(pager, key = { tabs[it].tab }, verticalAlignment = Alignment.Top) { index ->
                ChannelTabList(tabs[index], lists[index], actions, links, onSort = { viewModel.sort(tabs[index], it) })
            }
        },
    ) { (headerContent, tabRow, pages), constraints ->
        val loose = constraints.copy(minHeight = 0)
        val headerPart = headerContent.measure(loose.copy(maxHeight = Constraints.Infinity))
        val tabPart = tabRow.measure(loose)
        // As tall as with the header hidden, so that nothing is laid out anew while the header moves.
        val pagePart = pages.measure(constraints.copy(minHeight = 0, maxHeight = (constraints.maxHeight - tabPart.height).coerceAtLeast(0)))
        header.height = headerPart.height.toFloat()
        layout(constraints.maxWidth, constraints.maxHeight) {
            val y = -header.hidden.coerceAtMost(headerPart.height.toFloat()).roundToInt()
            headerPart.place(0, y)
            pagePart.place(0, y + headerPart.height + tabPart.height)
            tabPart.place(0, y + headerPart.height)
        }
    }
}

@Composable
private fun ChannelTabList(
    state: YouTubeChannelTabState,
    listState: LazyListState,
    actions: YouTubeActions,
    tabs: ChannelTabs,
    onSort: (Int) -> Unit,
) {
    val feed = state.feed
    LoadMoreEffect(listState, feed)
    LazyColumn(state = listState, contentPadding = listPadding(), modifier = Modifier.fillMaxSize()) {
        if (state.sorts.size > 1) {
            item(key = "sorts") {
                PillChips(state.sorts.map { it.title }, state.sort, onSort, Modifier.padding(vertical = 4.dp))
            }
        }
        when {
            !state.opened || (feed.loading && feed.items.isEmpty()) -> {
                item(key = "placeholder") { ChannelPlaceholder(state.tab) }
            }

            state.tab == YouTubeChannelTab.Home || state.tab == YouTubeChannelTab.Posts -> {
                channelItems(feed, actions, tabs)
            }

            else -> {
                feedItems(feed, actions, showChannel = false, shortsInRow = 3)
            }
        }
    }
}

@Composable
private fun ChannelHeader(
    title: String,
    page: YouTubeChannelPage?,
    onAbout: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (page?.banner != null) {
            AsyncImage(
                page.banner,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(BANNER_RATIO)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceContainerHigh),
            )
        } else if (page == null) {
            Bone(Modifier.loadingShimmer().fillMaxWidth().aspectRatio(BANNER_RATIO), 12)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 14.dp)) {
            Avatar(title, page?.channel?.avatar, Modifier.size(76.dp))
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (page?.verified == true) {
                        Icon(
                            MegaPlayerIcons.Filled.Verified,
                            "Подтверждённый канал",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp).size(18.dp),
                        )
                    }
                }
                if (page == null) {
                    Bone(
                        Modifier
                            .loadingShimmer()
                            .padding(top = 8.dp)
                            .width(160.dp)
                            .height(14.dp),
                    )
                } else {
                    if (page.handle.isNotBlank()) Text(page.handle, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text(
                        listOf(page.channel.subscribers, page.videoCount).filter(String::isNotBlank).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
        if (page == null) return@Column
        if (page.description.isNotBlank() || page.aboutToken != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "О канале", onClick = onAbout)
                    .padding(vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        page.description.lineSequence().firstOrNull(String::isNotBlank) ?: "О канале",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(MegaPlayerIcons.Filled.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant)
                }
                if (page.links.isNotBlank()) {
                    Text(
                        page.links,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        SubscribeButton(page.channel, Modifier.fillMaxWidth().padding(vertical = 8.dp))
    }
}

/** YouTube cuts the pictures over channels to this shape. */
private const val BANNER_RATIO = 1060f / 175f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutSheet(
    title: String,
    page: YouTubeChannelPage,
    viewModel: YouTubeChannelViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    // The sheet may be brought back with the page while the answer is not here any more.
    LaunchedEffect(page.aboutToken) { if (!viewModel.aboutFailed) viewModel.loadAbout() }
    val about = viewModel.about
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            AboutTitle("Описание")
            SelectionContainer {
                Text(
                    about
                        ?.description
                        .orEmpty()
                        .ifBlank { page.description }
                        .ifBlank { "Автор не добавил описание" },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (!about?.links.isNullOrEmpty()) AboutTitle("Ссылки")
            about?.links?.forEach { link ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { context.startActivitySafely(Intent(Intent.ACTION_VIEW, link.url.toUri())) }
                        .padding(vertical = 8.dp),
                ) {
                    Text(link.title, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        link.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = linkColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            AboutTitle("Подробнее")
            AboutLine(
                MegaPlayerIcons.Outlined.Language,
                about
                    ?.address
                    .orEmpty()
                    .substringAfter("://")
                    .ifBlank { page.handle },
            )
            AboutLine(MegaPlayerIcons.Outlined.Person, about?.subscribers.orEmpty().ifBlank { page.channel.subscribers })
            AboutLine(MegaPlayerIcons.Outlined.SmartDisplay, about?.videoCount.orEmpty().ifBlank { page.videoCount })
            AboutLine(MegaPlayerIcons.Outlined.BarChart, about?.views.orEmpty())
            AboutLine(MegaPlayerIcons.Outlined.Info, about?.joined.orEmpty())
            AboutLine(MegaPlayerIcons.Outlined.Home, about?.country.orEmpty())
            when {
                about != null || page.aboutToken == null -> {
                    Unit
                }

                viewModel.aboutFailed -> {
                    TextButton(onClick = viewModel::loadAbout) { Text("Не удалось загрузить. Повторить") }
                }

                else -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.loadingShimmer().padding(vertical = 8.dp),
                    ) {
                        repeat(3) { Bone(Modifier.width(200.dp).height(14.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))

@Composable
private fun AboutLine(
    icon: ImageVector,
    text: String,
) {
    if (text.isBlank()) return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

class YouTubePlaylistViewModel(
    playlistId: String,
) : ViewModel() {
    var title by mutableStateOf("")
        private set
    val feed = YouTubeFeed(viewModelScope)

    init {
        feed.load(more = { YouTubeApi.moreBrowse(it) }) {
            YouTubeApi.playlist(playlistId).also { title = it.title }.videos
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubePlaylistScreen(
    playlistId: String,
    title: String,
    actions: YouTubeActions,
    onBack: () -> Unit,
    viewModel: YouTubePlaylistViewModel = viewModel(key = "youtube-playlist-$playlistId") { YouTubePlaylistViewModel(playlistId) },
) {
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, viewModel.feed)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(viewModel.title.ifBlank { title }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(MegaPlayerIcons.AutoMirrored.Filled.ArrowBack, "Назад") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding =
                PaddingValues(top = padding.calculateTopPadding(), bottom = LocalMiniPlayerBottomInset.current + 16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // The rest of the playlist plays after the chosen video.
            val queued =
                YouTubeActions(
                    onVideo = { video ->
                        val videos = viewModel.feed.items.filterIsInstance<YouTubeVideo>()
                        actions.onQueue(videos, videos.indexOfFirst { it.id == video.id })
                    },
                    onChannel = actions.onChannel,
                )
            feedItems(viewModel.feed, queued)
        }
    }
}
