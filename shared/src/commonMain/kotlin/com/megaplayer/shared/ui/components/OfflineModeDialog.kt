@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.cancel
import com.megaplayer.shared.generated.resources.offline_lyrics_desc
import com.megaplayer.shared.generated.resources.offline_lyrics_download
import com.megaplayer.shared.generated.resources.offline_lyrics_failed
import com.megaplayer.shared.generated.resources.offline_lyrics_progress
import com.megaplayer.shared.generated.resources.offline_lyrics_saved
import com.megaplayer.shared.generated.resources.offline_mode
import com.megaplayer.shared.generated.resources.offline_mode_no_internet
import com.megaplayer.shared.generated.resources.offline_mode_no_internet_desc
import com.megaplayer.shared.generated.resources.offline_mode_off
import com.megaplayer.shared.generated.resources.offline_mode_sign_in
import com.megaplayer.shared.generated.resources.offline_mode_turn_off
import com.megaplayer.shared.generated.resources.offline_mode_wifi_only
import com.megaplayer.shared.generated.resources.offline_mode_wifi_only_desc
import com.megaplayer.shared.repository.OfflineLyricsDownload
import com.megaplayer.shared.settings.OfflineMode
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal fun OfflineMode.label(): StringResource =
    when (this) {
        OfflineMode.OFF -> Res.string.offline_mode_off
        OfflineMode.WIFI_ONLY -> Res.string.offline_mode_wifi_only
        OfflineMode.NO_INTERNET -> Res.string.offline_mode_no_internet
    }

private fun OfflineMode.description(): StringResource? =
    when (this) {
        OfflineMode.OFF -> null
        OfflineMode.WIFI_ONLY -> Res.string.offline_mode_wifi_only_desc
        OfflineMode.NO_INTERNET -> Res.string.offline_mode_no_internet_desc
    }

@Composable
internal fun OfflineModeDialog(onDismiss: () -> Unit) {
    val settings = Settings.shared
    GroupSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.offline_mode),
        icon = MegaPlayerIcons.Outlined.CloudOff,
        onBack = onDismiss,
    ) {
        SheetChoices(
            options =
                OfflineMode.entries.map { mode ->
                    SheetChoice(mode, stringResource(mode.label()), mode.description()?.let { stringResource(it) })
                },
            selected = settings.offlineMode,
        ) { settings.offlineMode = it }
        SheetCard { OfflineLyricsSection() }
    }
}

@Composable
private fun OfflineLyricsSection() {
    val state by OfflineLyricsDownload.state.collectAsState()
    val network by PlaybackNetworkStateStore.state.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val current = state
        Text(
            when (current) {
                OfflineLyricsDownload.State.Idle -> {
                    stringResource(Res.string.offline_lyrics_desc)
                }

                OfflineLyricsDownload.State.Failed -> {
                    stringResource(Res.string.offline_lyrics_failed)
                }

                is OfflineLyricsDownload.State.Finished -> {
                    pluralStringResource(Res.plurals.offline_lyrics_saved, current.saved, current.saved)
                }

                is OfflineLyricsDownload.State.Running -> {
                    current.total?.let { stringResource(Res.string.offline_lyrics_progress, current.checked, it) }
                        ?: stringResource(Res.string.offline_lyrics_desc)
                }
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        if (current is OfflineLyricsDownload.State.Running) {
            val total = current.total
            if (total == null || total == 0) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(progress = { current.checked.toFloat() / total }, modifier = Modifier.fillMaxWidth())
            }
            TextButton(onClick = OfflineLyricsDownload::cancel, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.cancel))
            }
        } else {
            FilledTonalButton(
                onClick = OfflineLyricsDownload::start,
                enabled = network.connected,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(Res.string.offline_lyrics_download))
            }
        }
    }
}

/** Offers to turn offline mode off in place of a sign-in page, which cannot load. Returns whether the page must stay closed. */
@Composable
fun signInBlockedByOfflineMode(onDismiss: () -> Unit): Boolean {
    val blocked by PlaybackNetworkStateStore.blocked.collectAsState()
    if (blocked) {
        AlertDialog(
            onDismissRequest = onDismiss,
            icon = { Icon(MegaPlayerIcons.Outlined.CloudOff, contentDescription = null) },
            title = { Text(stringResource(Res.string.offline_mode)) },
            text = { Text(stringResource(Res.string.offline_mode_sign_in)) },
            confirmButton = {
                TextButton(onClick = { Settings.shared.offlineMode = OfflineMode.OFF }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.offline_mode_turn_off))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
    return blocked
}
