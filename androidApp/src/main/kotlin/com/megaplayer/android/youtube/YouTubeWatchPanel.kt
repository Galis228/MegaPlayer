package com.megaplayer.android.youtube

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.megaplayer.android.utils.startActivitySafely
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.SheetCard
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.launch

/** Slides over the page under a video, which stays in sight above it. The header can be pulled down to close it. */
@Composable
internal fun WatchPanel(
    visible: Boolean,
    title: String,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it },
        exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
    ) {
        if (visible) BackHandler(onBack = onClose)
        val close by rememberUpdatedState(onClose)
        val scope = rememberCoroutineScope()
        val pulled = remember { Animatable(0f) }
        val far = with(LocalDensity.current) { 120.dp.toPx() }
        val pull = rememberDraggableState { delta -> scope.launch { pulled.snapTo((pulled.value + delta).coerceAtLeast(0f)) } }
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = pulled.value }
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                // Keeps touches away from the page beneath.
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Column(
                Modifier.fillMaxWidth().draggable(
                    state = pull,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        if (pulled.value > far || velocity > 1_500f) close() else pulled.animateTo(0f)
                    },
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .background(MaterialTheme.colorScheme.outline, CircleShape),
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClose) { Icon(MegaPlayerIcons.Outlined.Close, "Закрыть") }
                }
            }
            HorizontalDivider()
            content()
        }
    }
}

@Composable
internal fun DescriptionPanel(
    video: YouTubeVideo,
    page: YouTubeWatchPage?,
    actions: YouTubeActions,
    onMoment: (positionMs: Long) -> Unit,
) {
    val context = LocalContext.current
    val description = page?.description ?: YouTubeDescription()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(page?.title.orEmpty().ifBlank { video.title }, style = MaterialTheme.typography.titleMedium)
        // "1 234 просмотра" is a number and a word, and the word goes under the number.
        val views = description.views.ifBlank { video.views }
        val number = views.takeWhile { !it.isLetter() }.trim()
        val facts =
            listOf(
                page?.likes.orEmpty() to "Нравится",
                number to views.drop(number.length).trim().replaceFirstChar(Char::uppercase),
                description.date.ifBlank { video.age } to "Дата",
            ).filter { it.first.isNotBlank() }
        if (facts.isNotEmpty()) SheetCard { Row { facts.forEach { (value, label) -> Fact(value, label) } } }
        if (description.text.isBlank()) {
            Text(
                if (page == null) "Описание загружается…" else "Автор не добавил описание",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val color = textLinkColor
            val text =
                remember(description, color) {
                    linkedText(description.text, description.links, color) { target, label ->
                        when (target) {
                            is YouTubeLinkTarget.Web -> context.startActivitySafely(Intent(Intent.ACTION_VIEW, target.url.toUri()))
                            is YouTubeLinkTarget.Moment -> onMoment(target.positionMs)
                            is YouTubeLinkTarget.Video -> actions.onVideo(YouTubeVideo(id = target.id, title = label))
                            is YouTubeLinkTarget.Channel -> actions.onChannel(target.id, label)
                        }
                    }
                }
            SheetCard { SelectionContainer { Text(text, style = MaterialTheme.typography.bodyMedium) } }
        }
    }
}

internal fun linkedText(
    text: String,
    links: List<YouTubeLink>,
    color: Color,
    onOpen: (target: YouTubeLinkTarget, label: String) -> Unit,
): AnnotatedString =
    buildAnnotatedString {
        append(text)
        links.forEach { link ->
            val style = TextLinkStyles(SpanStyle(color = color))
            // YouTube puts an icon in front of some names and leaves a dot or a slash in the text for it.
            val label = text.substring(link.start, link.end).trim { it.isWhitespace() || it == '•' || it == '/' }
            addLink(LinkAnnotation.Clickable("link", style) { onOpen(link.target, label) }, link.start, link.end)
        }
    }

@Composable
private fun RowScope.Fact(
    value: String,
    label: String,
) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
