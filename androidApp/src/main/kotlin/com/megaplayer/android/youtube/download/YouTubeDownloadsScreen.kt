package com.megaplayer.android.youtube.download

import androidx.annotation.OptIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.video.ResumeStore
import com.megaplayer.android.video.formatDuration
import com.megaplayer.android.youtube.SectionTitle
import com.megaplayer.android.youtube.Thumbnail
import com.megaplayer.android.youtube.YouTubeActions
import com.megaplayer.android.youtube.YouTubeDescription
import com.megaplayer.android.youtube.YouTubeFeed
import com.megaplayer.android.youtube.YouTubeListPage
import com.megaplayer.android.youtube.YouTubePage
import com.megaplayer.android.youtube.YouTubeStreams
import com.megaplayer.android.youtube.YouTubeWatchPage
import com.megaplayer.android.youtube.youTubeVideoUri
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons

@Composable
fun YouTubeDownloadsScreen(
    actions: YouTubeActions,
    onBack: () -> Unit,
) {
    val downloads by YouTubeDownloads.all.collectAsState()
    val waiting by YouTubeDownloads.waiting.collectAsState()
    DownloadsPage(
        downloads = downloads,
        waiting = waiting,
        onlyWiFi = YouTubeDownloads.onlyWiFi,
        onOnlyWiFi = YouTubeDownloads::allowOnlyWiFi,
        onBack = onBack,
        onPlay = { play(it, downloads, actions) },
        onRetry = { YouTubeDownloads.retry(it.id) },
        onRemove = { YouTubeDownloads.remove(it.id) },
    )
}

/** Plays [download] and then the ones listed under it. */
@OptIn(UnstableApi::class)
private fun play(
    download: VideoDownload,
    all: List<VideoDownload>,
    actions: YouTubeActions,
) {
    // Sound and picture are switched for the whole queue, so it holds only one kind.
    val queue = shownFirst(all).filter { it.state == DownloadState.Done && it.audioOnly == download.audioOnly }
    YouTubeDownloads.choose(queue.map { it.id })
    actions.onQueue(queue.map { it.video }, queue.indexOfFirst { it.id == download.id })
    if (download.audioOnly) YouTubeStreams.audioOnly = true
}

/** What is still being saved comes first, in the order of the queue, then the newest videos. */
internal fun shownFirst(all: List<VideoDownload>): List<VideoDownload> =
    all.filter { it.state != DownloadState.Done }.sortedBy { it.addedAt } +
        all.filter { it.state == DownloadState.Done }.sortedByDescending { it.addedAt }

@Composable
internal fun DownloadsPage(
    downloads: List<VideoDownload>,
    waiting: DownloadWait?,
    onlyWiFi: Boolean,
    onOnlyWiFi: (Boolean) -> Unit,
    onBack: () -> Unit,
    onPlay: (VideoDownload) -> Unit,
    onRetry: (VideoDownload) -> Unit,
    onRemove: (VideoDownload) -> Unit,
) {
    var removing by remember { mutableStateOf<VideoDownload?>(null) }
    YouTubeListPage("Скачанные видео", onBack) {
        item(key = "summary") {
            if (downloads.isNotEmpty()) {
                Text(
                    "${downloads.count { it.state == DownloadState.Done }} видео · занято ${sizeText(
                        downloads.sumOf { it.transfer.received },
                    )}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
            WiFiLine(onlyWiFi, onOnlyWiFi, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        if (downloads.isEmpty()) {
            item(key = "empty") {
                Text(
                    "Здесь появятся видео, которые можно смотреть без интернета.\nНажмите «Скачать» под видео или в его меню «⋮».",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
        }
        items(shownFirst(downloads), key = { it.id }) { download ->
            DownloadRow(
                download,
                waiting,
                onClick = {
                    when (download.state) {
                        DownloadState.Done -> onPlay(download)
                        DownloadState.Failed -> onRetry(download)
                        else -> removing = download
                    }
                },
                onRetry = { onRetry(download) },
                onRemove = { removing = download },
            )
        }
    }
    removing?.let { chosen ->
        // It may have been finished while the question was on the screen.
        val download = downloads.firstOrNull { it.id == chosen.id } ?: return@let
        AlertDialog(
            onDismissRequest = { removing = null },
            icon = {
                Icon(if (download.active) MegaPlayerIcons.Outlined.Close else MegaPlayerIcons.Outlined.Delete, contentDescription = null)
            },
            destructive = true,
            title = { Text(if (download.active) "Отменить скачивание?" else "Удалить видео с телефона?") },
            text = {
                val received = download.transfer.received
                Text(download.video.title + if (received > 0) "\n\nОсвободится ${sizeText(received)}." else "")
            },
            confirmButton = {
                TextButton(onClick = {
                    removing = null
                    onRemove(download)
                }) { Text(if (download.active) "Отменить" else "Удалить") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(if (download.active) "Продолжить" else "Оставить") } },
        )
    }
}

@Composable
private fun DownloadRow(
    download: VideoDownload,
    waiting: DownloadWait?,
    onClick: () -> Unit,
    onRetry: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val video = download.video
    val length =
        video.length.ifBlank {
            download.transfer.durationMs
                .takeIf { it > 0 }
                ?.let(::formatDuration)
                .orEmpty()
        }
    val watched =
        remember(download.id, download.state) {
            ResumeStore
                .get(context, youTubeVideoUri(download.id))
                ?.takeIf { download.state == DownloadState.Done && it.durationMs > 0 }
                ?.let { (it.positionMs.toFloat() / it.durationMs).coerceIn(0f, 1f) }
        }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Thumbnail(
            YouTubeDownloads.cover(download.id) ?: video.thumbnail,
            length,
            RoundedCornerShape(10.dp),
            Modifier.width(158.dp),
            progress = watched,
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                video.title.ifBlank { "Видео" },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (video.channel.isNotBlank()) Detail(video.channel, maxLines = 1)
            Detail(
                statusText(download, waiting),
                maxLines = if (download.state == DownloadState.Failed) 8 else 1,
                error = download.state == DownloadState.Failed,
            )
            if (download.active) DownloadProgress(download, running = waiting == null, Modifier.padding(top = 6.dp))
        }
        if (onRetry != null && download.state == DownloadState.Failed) {
            IconButton(onClick = onRetry) { Icon(MegaPlayerIcons.Outlined.Refresh, "Повторить") }
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(
                    if (download.active) MegaPlayerIcons.Outlined.Close else MegaPlayerIcons.Outlined.Delete,
                    if (download.active) "Отменить скачивание" else "Удалить с телефона",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Detail(
    text: String,
    maxLines: Int,
    error: Boolean = false,
) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

/** What was saved with the video, to be shown until YouTube answers or in its place. */
internal fun VideoDownload.savedPage(): YouTubeWatchPage? {
    val text = description ?: return null
    return YouTubeWatchPage(
        title = video.title,
        meta = video.meta,
        channel = null,
        related = YouTubePage(),
        description = YouTubeDescription(text = text),
    )
}

/**
 * Without internet the page of a video lists the other saved ones instead of an error. False when [related] is to be
 * shown as usual.
 */
internal fun LazyListScope.offlineItems(
    related: YouTubeFeed,
    videoId: String,
    downloads: List<VideoDownload>,
    actions: YouTubeActions,
): Boolean {
    val saved = downloads.filter { it.state == DownloadState.Done && !it.audioOnly }
    if (!related.failed || related.items.isNotEmpty() || related.signedOut || saved.isEmpty()) return false
    val others = shownFirst(saved).filter { it.id != videoId }
    item(key = "offline") {
        if (others.isNotEmpty()) SectionTitle("Скачанные видео", Modifier)
        Text(
            if (others.isEmpty()) {
                "Похожие видео появятся, когда вернётся интернет."
            } else {
                "Их можно смотреть без интернета. Похожие видео появятся, когда он вернётся."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        TextButton(onClick = related::retry, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Проверить ещё раз") }
    }
    items(others, key = { "saved:${it.id}" }) { download ->
        DownloadRow(download, waiting = null, onClick = { actions.onVideo(download.video) })
    }
    return true
}
