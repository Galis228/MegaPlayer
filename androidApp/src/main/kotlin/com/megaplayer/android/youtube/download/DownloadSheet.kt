@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.youtube.download

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.megaplayer.android.ui.download.rememberDownloadPermissionGate
import com.megaplayer.android.youtube.YouTubeRed
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.shared.ui.components.GroupSheetContent
import com.megaplayer.shared.ui.components.ModalBottomSheet
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PlayerMenuActionGroup
import com.megaplayer.shared.ui.components.SheetButtons
import com.megaplayer.shared.ui.components.SheetCard
import com.megaplayer.shared.ui.components.rememberSheetBack
import com.megaplayer.shared.ui.components.rememberWholeSheetState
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
    onBack: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val downloads by YouTubeDownloads.all.collectAsState()
    val waiting by YouTubeDownloads.waiting.collectAsState()
    val download = downloads.firstOrNull { it.id == video.id }
    val allowNotification = rememberDownloadPermissionGate()
    val sheetState = rememberWholeSheetState()
    val back = rememberSheetBack(sheetState, onBack)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        if (download != null) {
            SavedContent(
                download = download,
                waiting = waiting,
                onBack = back,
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
                onBack = back,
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
    onBack: (() -> Unit)? = null,
    onRetry: () -> Unit,
    onChoose: (DownloadOption) -> Unit,
) = GroupSheetContent("Скачать видео", icon = MegaPlayerIcons.Outlined.Download, supportingText = title, onBack = onBack) {
    when (choice) {
        DownloadChoice.Loading -> {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
        }

        is DownloadChoice.Failed -> {
            SheetCard { Text(choice.text, style = MaterialTheme.typography.bodyMedium) }
            if (choice.canRetry) SheetButtons("Повторить", onConfirm = onRetry)
        }

        is DownloadChoice.Ready -> {
            val (sound, pictures) = choice.options.partition { it.height == null }
            listOf(pictures, sound).forEach { options ->
                PlayerMenuActionGroup(options.map { option -> optionAction(option, choice.freeBytes) { onChoose(option) } })
            }
            WiFiLine(onlyWiFi, onOnlyWiFi)
            Text(
                "Свободно на телефоне: ${sizeText(choice.freeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

private fun optionAction(
    option: DownloadOption,
    freeBytes: Long,
    onClick: () -> Unit,
): PlayerMenuAction {
    val fits = fitsInto(freeBytes, option.bytes ?: 0)
    return PlayerMenuAction(
        icon = if (option.height == null) MegaPlayerIcons.Outlined.Headphones else MegaPlayerIcons.Outlined.SmartDisplay,
        title = qualityName(option.step),
        description = if (fits) null else "Не хватит места",
        enabled = fits,
        value = option.bytes?.let { if (option.exact) sizeText(it) else "≈ ${sizeText(it)}" },
        onClick = onClick,
    )
}

@Composable
internal fun WiFiLine(
    onlyWiFi: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) = PlayerMenuActionGroup(
    listOf(
        PlayerMenuAction(
            MegaPlayerIcons.Outlined.Wifi,
            "Скачивать только по Wi-Fi",
            description = "Видео не потратят мобильный интернет",
            selected = onlyWiFi,
        ) { onChange(!onlyWiFi) },
    ),
    modifier,
)

@Composable
internal fun SavedContent(
    download: VideoDownload,
    waiting: DownloadWait?,
    onBack: (() -> Unit)? = null,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    val (title, icon) =
        when (download.state) {
            DownloadState.Queued, DownloadState.Running -> "Видео скачивается" to MegaPlayerIcons.Outlined.Download
            DownloadState.Done -> "Видео скачано" to MegaPlayerIcons.Outlined.CheckCircle
            DownloadState.Failed -> "Видео не скачалось" to MegaPlayerIcons.Outlined.Info
        }
    GroupSheetContent(title, icon = icon, supportingText = download.video.title, onBack = onBack) {
        SheetCard {
            if (download.active) DownloadProgress(download, running = waiting == null, Modifier.padding(vertical = 8.dp))
            Text(
                if (download.state == DownloadState.Done) {
                    "${statusText(download, waiting)}. Его можно смотреть без интернета: «Вы» → «Скачанные видео»."
                } else {
                    statusText(download, waiting)
                },
                style = MaterialTheme.typography.bodyMedium,
                color =
                    if (download.state == DownloadState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (download.state == DownloadState.Failed) {
            SheetButtons("Повторить", onConfirm = onRetry, dismissText = "Удалить", onDismiss = onRemove)
        } else {
            SheetButtons(
                if (download.active) "Отменить скачивание" else "Удалить с телефона",
                onConfirm = onRemove,
                destructive = true,
            )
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
