@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.youtube

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.ModalBottomSheet
import com.megaplayer.shared.ui.components.SheetIcon
import com.megaplayer.shared.ui.components.SheetTitle
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.components.rememberWholeSheetState
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** A list of comments that is loaded page by page: the ones under a video or the replies to one of them. */
private data class CommentThread(
    val comments: List<YouTubeComment> = emptyList(),
    val continuation: String? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
)

private class YouTubeCommentsViewModel(
    private val videoId: String,
    token: String,
    private val shorts: Boolean,
) : ViewModel() {
    var main by mutableStateOf(CommentThread(continuation = token))
        private set

    /** Opened replies by the comment they answer. */
    val replies = mutableStateMapOf<String, CommentThread>()

    /** Likes changed here; they win over what was loaded. */
    val liked = mutableStateMapOf<String, Boolean>()
    var text by mutableStateOf("")

    /** The thread and the comment in it that is being answered. */
    var answering by mutableStateOf<Pair<YouTubeComment, YouTubeComment>?>(null)
    var sending by mutableStateOf(false)
        private set
    private var sent = 0

    init {
        loadMore()
    }

    fun loadMore() = load(parent = null)

    fun toggleReplies(comment: YouTubeComment) {
        if (replies.remove(comment.id) != null) return
        replies[comment.id] = CommentThread(continuation = comment.repliesToken)
        moreReplies(comment)
    }

    fun moreReplies(comment: YouTubeComment) = load(comment.id)

    private fun thread(parent: String?): CommentThread? = if (parent == null) main else replies[parent]

    private fun update(
        parent: String?,
        change: (CommentThread) -> CommentThread,
    ) {
        // Replies closed while they were loading stay closed.
        val changed = change(thread(parent) ?: return)
        if (parent == null) main = changed else replies[parent] = changed
    }

    private fun load(parent: String?) {
        val thread = thread(parent) ?: return
        val token = thread.continuation ?: return
        if (thread.loading) return
        update(parent) { it.copy(loading = true, failed = false) }
        viewModelScope.launch {
            try {
                val page = YouTubeApi.comments(token, shorts)
                update(parent) { current ->
                    CommentThread(
                        comments = (current.comments + page.comments).distinctBy { it.id },
                        continuation = page.continuation.takeIf { it != token && page.comments.isNotEmpty() },
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                update(parent) { it.copy(loading = false, failed = true) }
            }
        }
    }

    fun send(onFailed: () -> Unit) {
        val message = text.trim()
        if (message.isEmpty() || sending) return
        val answered = answering
        sending = true
        viewModelScope.launch {
            try {
                if (answered == null) {
                    YouTubeAccount.comment(videoId, message)
                } else {
                    YouTubeAccount.reply(answered.second.replyParams ?: return@launch onFailed(), message)
                }
                add(message, answered?.first)
                // The next one may have been started while this one was on its way.
                if (text.trim() == message) text = ""
                if (answering === answered) answering = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                onFailed()
            } finally {
                sending = false
            }
        }
    }

    private fun add(
        message: String,
        thread: YouTubeComment?,
    ) {
        val comment =
            YouTubeComment(
                id = "sent-${sent++}",
                author = Settings.shared.accountName.ifBlank { "Вы" },
                avatar = Settings.shared.accountThumbnail.ifBlank { null },
                channelId = null,
                text = message,
                age = "только что",
                likes = "",
                liked = false,
                replyCount = "",
            )
        if (thread == null) {
            main = main.copy(comments = listOf(comment) + main.comments)
        } else {
            val opened = replies[thread.id] ?: CommentThread(continuation = thread.repliesToken)
            replies[thread.id] = opened.copy(comments = listOf(comment) + opened.comments)
        }
    }
}

/** The comments under a video with their replies, and a field to write one. */
@Composable
internal fun CommentsList(
    videoId: String,
    token: String,
    onChannel: (id: String, name: String) -> Unit,
    modifier: Modifier = Modifier,
    shorts: Boolean = false,
    /** Opens a time written in a comment; without it the times are plain text. */
    onMoment: ((positionMs: Long) -> Unit)? = null,
    durationMs: Long? = null,
) {
    val open by rememberUpdatedState(onMoment)
    val color = textLinkColor
    val linked: (String) -> AnnotatedString =
        remember(onMoment != null, durationMs, color) {
            { text ->
                if (open == null) {
                    AnnotatedString(text)
                } else {
                    linkedText(text, YouTubeChapters.moments(text, durationMs), color) { target, _ ->
                        if (target is YouTubeLinkTarget.Moment) open?.invoke(target.positionMs)
                    }
                }
            }
        }
    val viewModel = viewModel(key = "youtube-comments-$videoId") { YouTubeCommentsViewModel(videoId, token, shorts) }
    val listState = rememberLazyListState()
    LaunchedEffect(viewModel) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            val nearEnd = last >= layout.totalItemsCount - 4
            nearEnd && viewModel.main.continuation != null && !viewModel.main.loading && !viewModel.main.failed
        }.collect { if (it) viewModel.loadMore() }
    }
    Column(modifier.fillMaxWidth()) {
        LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 12.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
            viewModel.main.comments.forEach { comment ->
                item(key = comment.id) {
                    CommentRow(comment, linked, viewModel, thread = comment, onChannel = onChannel)
                    if (comment.repliesToken != null || comment.id in viewModel.replies) RepliesToggle(comment, viewModel)
                }
                val replies = viewModel.replies[comment.id] ?: return@forEach
                items(replies.comments, key = { "${comment.id}/${it.id}" }) { reply ->
                    CommentRow(
                        reply,
                        linked,
                        viewModel,
                        thread = comment,
                        onChannel = onChannel,
                        modifier = Modifier.padding(start = 48.dp),
                    )
                }
                item(key = "${comment.id}/state") {
                    ThreadState(replies, onLoad = { viewModel.moreReplies(comment) }, more = "Ещё ответы")
                }
            }
            // With a key of its own the list would stay at it, and the comments that load would all end up above.
            item(key = if (viewModel.main.comments.isEmpty()) "loading" else "state") {
                val main = viewModel.main
                if (main.comments.isEmpty() && !main.loading && !main.failed && main.continuation == null) {
                    Text(
                        "Комментариев пока нет",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                } else {
                    ThreadState(main, onLoad = viewModel::loadMore)
                }
            }
        }
        HorizontalDivider()
        CommentField(viewModel)
    }
}

/** The comments over everything else, for the places that have no page to put them on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommentsSheet(
    videoId: String,
    token: String,
    count: String,
    onChannel: (id: String, name: String) -> Unit,
    onDismiss: () -> Unit,
    shorts: Boolean = false,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberWholeSheetState()) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.75f).imePadding()) {
            SheetTitle(
                "Комментарии",
                Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
                supportingText = count,
                leading = { SheetIcon(MegaPlayerIcons.Outlined.Forum) },
            )
            CommentsList(videoId, token, onChannel, Modifier.weight(1f), shorts)
        }
    }
}

internal fun commentsTitle(count: String) = listOf("Комментарии", count).filter(String::isNotBlank).joinToString(" · ")

@Composable
private fun ThreadState(
    thread: CommentThread,
    onLoad: () -> Unit,
    more: String? = null,
) {
    when {
        thread.loading -> {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                LoadingIndicator(Modifier.size(28.dp))
            }
        }

        thread.failed -> {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Не удалось загрузить комментарии", textAlign = TextAlign.Center)
                TextButton(onClick = onLoad) { Text("Повторить") }
            }
        }

        thread.continuation != null && more != null -> {
            TextButton(onClick = onLoad, modifier = Modifier.padding(start = 96.dp)) { Text(more, color = linkColor) }
        }
    }
}

@Composable
private fun RepliesToggle(
    comment: YouTubeComment,
    viewModel: YouTubeCommentsViewModel,
) {
    val title =
        when {
            comment.id in viewModel.replies -> "Скрыть ответы"
            comment.replyCount.any(Char::isDigit) -> "Показать ответы · ${comment.replyCount}"
            else -> "Показать ответы"
        }
    TextButton(onClick = { viewModel.toggleReplies(comment) }, modifier = Modifier.padding(start = 48.dp)) {
        Text(title, color = linkColor)
    }
}

@Composable
private fun CommentRow(
    comment: YouTubeComment,
    linked: (String) -> AnnotatedString,
    viewModel: YouTubeCommentsViewModel,
    thread: YouTubeComment,
    onChannel: (id: String, name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val liked = viewModel.liked[comment.id] ?: comment.liked
    var expanded by remember(comment.id) { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp)) {
        Avatar(
            comment.author.removePrefix("@"),
            comment.avatar,
            Modifier.size(36.dp).clickable(enabled = comment.channelId != null, onClickLabel = "На канал") {
                comment.channelId?.let { onChannel(it, comment.author) }
            },
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                listOf(comment.author, comment.age).filter(String::isNotBlank).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                remember(comment.text, linked) { linked(comment.text) },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp).clickable { expanded = !expanded },
            )
            // A comment just written has nothing to press until YouTube returns it with the list.
            if (comment.id.startsWith("sent-")) return@Column
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        val action = if (liked) comment.unlikeAction else comment.likeAction
                        if (YouTubeAccount.requireLogin(context) && action != null) {
                            viewModel.liked[comment.id] = !liked
                            YouTubeAccount.likeComment(context, action) { viewModel.liked[comment.id] = liked }
                        }
                    },
                ) {
                    Icon(
                        if (liked) YouTubeIcons.ThumbUp else YouTubeIcons.ThumbUpOutlined,
                        if (liked) "Убрать отметку «Нравится»" else "Нравится",
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(comment.likes, style = MaterialTheme.typography.bodySmall, color = muted)
                TextButton(
                    onClick = {
                        if (YouTubeAccount.requireLogin(context) && comment.replyParams != null) viewModel.answering = thread to comment
                    },
                    modifier = Modifier.padding(start = 8.dp),
                ) { Text("Ответить", color = MaterialTheme.colorScheme.onSurface) }
            }
        }
    }
}

@Composable
private fun CommentField(viewModel: YouTubeCommentsViewModel) {
    if (!YouTubeAccount.isSignedIn) {
        Text(
            "Войдите в аккаунт Google во вкладке «Вы», чтобы писать комментарии",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
        return
    }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    val answering = viewModel.answering
    LaunchedEffect(answering) { if (answering != null) runCatching { focus.requestFocus() } }
    Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
        if (answering != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Ответ: ${answering.second.author}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                IconButton(onClick = { viewModel.answering = null }) { Icon(MegaPlayerIcons.Outlined.Close, "Не отвечать") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = viewModel.text,
                onValueChange = { viewModel.text = it },
                placeholder = { Text(if (answering == null) "Написать комментарий" else "Написать ответ") },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
            IconButton(
                enabled = viewModel.text.isNotBlank() && !viewModel.sending,
                onClick = {
                    focusManager.clearFocus()
                    viewModel.send(onFailed = { YouTubeAccount.toast(context, "Не удалось отправить. Попробуйте ещё раз.") })
                },
            ) {
                if (viewModel.sending) LoadingIndicator(Modifier.size(22.dp)) else Icon(YouTubeIcons.Send, "Отправить")
            }
        }
    }
}
