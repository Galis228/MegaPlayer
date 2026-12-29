@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.youtube.download

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.megaplayer.android.ui.download.rememberDownloadPermissionGate
import com.megaplayer.android.youtube.YouTubeRed
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.shared.ui.components.Button
import com.megaplayer.shared.ui.components.FilledTonalButton
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.CancellationException

/** The button under a video: offers the download, then tells how it goes. */
@Composable
internal fun DownloadPill(
    video: YouTubeVideo,
    description: String?,
    pill: @Composable (icon: ImageVector, title: String, onClick: () -> Unit) -> Unit,
) {
    val downloads by YouTubeDownloads.all.collectAsState()
    var open by remember(video.id) { mutableStateOf(false) }
    val download = downloads.firstOrNull { it.id == video.id }
    val icon =
        when (download?.state) {
            DownloadState.Done -> MegaPlayerIcons.Outlined.CheckCircle
            DownloadState.Failed -> MegaPlayerIcons.Filled.Error
            else -> MegaPlayerIcons.Outlined.Download
        }
    pill(icon, pillTitle(download)) { open = true }
    if (open) DownloadSheet(video, description) { open = false }
}

internal fun pillTitle(download: VideoDownload?): String =
    when (download?.state) {
        null -> "Скачать"
        DownloadState.Queued -> "В очереди"
        DownloadState.Running -> "${percent(download)}%"
        DownloadState.Done -> "Скачано"
        DownloadState.Failed -> "Не скачалось"
    }

/** What is known about the choices for a download. */
internal sealed interface DownloadChoice {
    data object Loading : DownloadChoice

    data class Ready(
        val options: List<DownloadOption>,
        val freeBytes: Long,
    ) : DownloadChoice

    data class Failed(
        val text: String,
        val canRetry: Boolean,
    ) : DownloadChoice
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadSheet(
    video: YouTubeVideo,
    description: String? = null,
    onDismiss: () -> Unit,
) {
    val downloads by YouTubeDownloads.all.collectAsState()
    val waiting by YouTubeDownloads.waiting.collectAsState()
    val download = downloads.firstOrNull { it.id == video.id }
    val allowNotification = rememberDownloadPermissionGate()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        if (download != null) {
            SavedContent(
                download = download,
                waiting = waiting,
                onRetry = { YouTubeDownloads.retry(video.id) },
                onRemove = {
                    YouTubeDownloads.remove(video.id)
                    onDismiss()
                },
            )
        } else {
            var attempt by remember { mutableIntStateOf(0) }
            var choice by remember { mutableStateOf<DownloadChoice>(DownloadChoice.Loading) }
            LaunchedEffect(video.id, attempt) {
                choice = DownloadChoice.Loading
                choice = loadChoice(video)
            }
            ChoiceContent(
                title = video.title,
                choice = choice,
                onlyWiFi = YouTubeDownloads.onlyWiFi,
                onOnlyWiFi = YouTubeDownloads::allowOnlyWiFi,
                onRetry = { attempt++ },
                onChoose = { option ->
                    allowNotification {
                        YouTubeDownloads.add(video, option, description)
                        onDismiss()
                    }
                },
            )
        }
    }
}

private suspend fun loadChoice(video: YouTubeVideo): DownloadChoice =
    try {
        DownloadChoice.Ready(YouTubeDownloads.options(video), YouTubeDownloads.freeBytes())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        val known = error.finalError(failures = Int.MAX_VALUE)
        DownloadChoice.Failed(known?.text ?: "Не удалось узнать, что можно скачать. Проверьте интернет.", canRetry = known == null)
    }

@Composable
internal fun ChoiceContent(
    title: String,
    choice: DownloadChoice,
    onlyWiFi: Boolean,
    onOnlyWiFi: (Boolean) -> Unit,
    onRetry: () -> Unit,
    onChoose: (DownloadOption) -> Unit,
) = Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
    SheetTitle("Скачать видео", title)
    when (choice) {
        DownloadChoice.Loading -> {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
        }

        is DownloadChoice.Failed -> {
            Text(
                choice.text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
            if (choice.canRetry) TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Повторить") }
        }

        is DownloadChoice.Ready -> {
            choice.options.forEach { option ->
                if (option.height == null && choice.options.size > 1) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                OptionRow(option, enabled = fitsInto(choice.freeBytes, option.bytes ?: 0)) { onChoose(option) }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            WiFiLine(onlyWiFi, onOnlyWiFi)
            Text(
                "Свободно на телефоне: ${sizeText(choice.freeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun OptionRow(
    option: DownloadOption,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Скачать", onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Icon(
            if (option.height == null) MegaPlayerIcons.Outlined.Headphones else MegaPlayerIcons.Outlined.SmartDisplay,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.onSurface else muted,
            modifier = Modifier.size(22.dp),
        )
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(
                qualityName(option.height),
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else muted,
            )
            if (!enabled) Text("Не хватит места", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        option.bytes?.let {
            Text(if (option.exact) sizeText(it) else "≈ ${sizeText(it)}", style = MaterialTheme.typography.bodyMedium, color = muted)
        }
    }
}

@Composable
internal fun WiFiLine(
    onlyWiFi: Boolean,
    onChange: (Boolean) -> Unit,
) = Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
        Modifier
            .fillMaxWidth()
            .toggleable(onlyWiFi, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 24.dp, vertical = 8.dp),
) {
    Column(Modifier.weight(1f).padding(end = 16.dp)) {
        Text("Скачивать только по Wi-Fi", style = MaterialTheme.typography.bodyLarge)
        Text(
            "Видео не потратят мобильный интернет",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Switch(checked = onlyWiFi, onCheckedChange = null)
}

@Composable
internal fun SavedContent(
    download: VideoDownload,
    waiting: DownloadWait?,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) = Column(Modifier.padding(bottom = 24.dp)) {
    val title =
        when (download.state) {
            DownloadState.Queued, DownloadState.Running -> "Видео скачивается"
            DownloadState.Done -> "Видео скачано"
            DownloadState.Failed -> "Видео не скачалось"
        }
    SheetTitle(title, download.video.title)
    Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (download.active) DownloadProgress(download, running = waiting == null)
        Text(
            if (download.state == DownloadState.Done) {
                "${statusText(download, waiting)}. Его можно смотреть без интернета: «Вы» → «Скачанные видео»."
            } else {
                statusText(download, waiting)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (download.state == DownloadState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (download.state == DownloadState.Failed) Button(onClick = onRetry) { Text("Повторить") }
            FilledTonalButton(onClick = onRemove) {
                Text(if (download.active) "Отменить скачивание" else "Удалить с телефона")
            }
        }
    }
}

@Composable
internal fun DownloadProgress(
    download: VideoDownload,
    running: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress = download.transfer.progress
    // Until the first bytes there is nothing to measure, only a sign of life.
    if (running && download.state == DownloadState.Running && (progress == null || progress == 0f)) {
        LinearProgressIndicator(color = YouTubeRed, modifier = modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(
            progress = { progress ?: 0f },
            color = YouTubeRed,
            drawStopIndicator = {},
            modifier = modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ColumnScope.SheetTitle(
    title: String,
    video: String,
) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp))
    if (video.isNotBlank()) {
        Text(
            video,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp).padding(top = 2.dp, bottom = 8.dp),
        )
    }
}
