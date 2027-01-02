package com.megaplayer.shared.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.megaplayer.shared.auth.YouTubeSessionState
import com.megaplayer.shared.auth.YouTubeSyncPart
import com.megaplayer.shared.auth.YouTubeSyncState
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.try_again
import com.megaplayer.shared.generated.resources.youtube_sync_failed_parts
import com.megaplayer.shared.generated.resources.youtube_sync_part_account
import com.megaplayer.shared.generated.resources.youtube_sync_part_history
import com.megaplayer.shared.generated.resources.youtube_sync_part_library
import com.megaplayer.shared.generated.resources.youtube_sync_part_likes
import com.megaplayer.shared.generated.resources.youtube_sync_part_playlists
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** Names what is out of step with YouTube Music. It belongs to the music part of the app only. */
@Composable
fun YouTubeSyncSnackbar(snackbarHostState: SnackbarHostState) {
    LaunchedEffect(snackbarHostState) {
        YouTubeSyncState.visible
            .combine(PlaybackNetworkStateStore.state) { failures, network ->
                if (network.connected) failures.values.toList() else emptyList()
            }.distinctUntilChanged()
            .collectLatest { failures ->
                if (failures.isEmpty() || YouTubeSessionState.showExpiredSessionNotice.value) return@collectLatest
                val parts = failures.map { it.part }.distinct().sorted()
                val result =
                    snackbarHostState.showSnackbar(
                        message = getString(Res.string.youtube_sync_failed_parts, parts.map { getString(it.label) }.joinToString()),
                        actionLabel = getString(Res.string.try_again),
                        withDismissAction = true,
                        duration = SnackbarDuration.Long,
                    )
                when (result) {
                    SnackbarResult.Dismissed -> YouTubeSyncState.dismiss(failures)
                    SnackbarResult.ActionPerformed -> YouTubeSyncState.retryNow(failures)
                }
            }
    }
}

private val YouTubeSyncPart.label: StringResource
    get() =
        when (this) {
            YouTubeSyncPart.ACCOUNT -> Res.string.youtube_sync_part_account
            YouTubeSyncPart.LIBRARY -> Res.string.youtube_sync_part_library
            YouTubeSyncPart.LIKES -> Res.string.youtube_sync_part_likes
            YouTubeSyncPart.PLAYLISTS -> Res.string.youtube_sync_part_playlists
            YouTubeSyncPart.HISTORY -> Res.string.youtube_sync_part_history
        }
