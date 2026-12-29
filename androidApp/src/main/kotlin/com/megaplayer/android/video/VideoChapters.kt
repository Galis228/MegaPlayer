package com.megaplayer.android.video

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.megaplayer.android.youtube.YouTubeChapter
import com.megaplayer.android.youtube.indexAt
import com.megaplayer.shared.ui.icons.MegaPlayerIcons

/** The chapter that is shown now, beside the time. It opens the list of all of them. */
@Composable
internal fun ChapterButton(
    chapters: List<YouTubeChapter>,
    seek: VideoSeekState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by remember(chapters, seek) { derivedStateOf { chapters.getOrNull(chapters.indexAt(seek.shown)) } }
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        val chapter = current ?: return@Box
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "Список глав", onClick = onClick)
                    .height(36.dp)
                    .padding(horizontal = 6.dp),
        ) {
            Text(
                "·  " + chapter.title,
                color = Color.White,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(MegaPlayerIcons.Filled.ChevronRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun ChapterList(
    chapters: List<YouTubeChapter>,
    seek: VideoSeekState,
    frames: StoryboardFrames?,
    onSelect: (YouTubeChapter) -> Unit,
) {
    val current by remember(chapters, seek) { derivedStateOf { chapters.indexAt(seek.position) } }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (current - 1).coerceAtLeast(0))
    Text("Главы", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(chapters, key = { _, chapter -> chapter.startMs }) { index, chapter ->
            val selected = index == current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                        .selectable(selected) { onSelect(chapter) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                ChapterPicture(chapter, frames)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        chapter.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        formatDuration(chapter.startMs) + if (selected) "  ·  сейчас" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Chapters read from the description come without pictures; the preview frames have one for each. */
@Composable
private fun ChapterPicture(
    chapter: YouTubeChapter,
    frames: StoryboardFrames?,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(96.dp, 54.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (chapter.thumbnail != null) {
            AsyncImage(chapter.thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else if (frames != null) {
            var frame by remember(frames, chapter) { mutableStateOf<StoryboardFrame?>(null) }
            LaunchedEffect(frames, chapter) { frame = frames.single(chapter.startMs) }
            frame?.let { shown ->
                val shape = shown.size.width / shown.size.height.toFloat()
                Canvas(Modifier.size(54.dp * shape, 54.dp)) { drawFrame(shown) }
            }
        }
    }
}
