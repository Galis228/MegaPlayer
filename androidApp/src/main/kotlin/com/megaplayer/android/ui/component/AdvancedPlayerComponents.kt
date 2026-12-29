/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.android.ui.component

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.megaplayer.android.LocalPlaylistAdder
import com.megaplayer.android.playback.SongDownloadManager
import com.megaplayer.android.ui.download.rememberDownloadPermissionGate
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.add_to_queue
import com.megaplayer.shared.generated.resources.downloaded
import com.megaplayer.shared.generated.resources.downloading
import com.megaplayer.shared.generated.resources.gestures_liked
import com.megaplayer.shared.generated.resources.gestures_unliked
import com.megaplayer.shared.generated.resources.play_next
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SongSwipeAction
import com.megaplayer.shared.state.SongLikeState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import com.megaplayer.shared.ui.components.SwipeGestureHandler as SharedSwipeGestureHandler

/** Runs the swipes chosen in the settings. Without a [song] the row stands for a whole collection, which can only be queued. */
@Composable
fun SwipeGestureHandler(
    song: SongItem?,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onRemove: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val addToPlaylist = LocalPlaylistAdder.current
    val settings = Settings.shared

    fun allowed(action: SongSwipeAction): SongSwipeAction {
        val queues = action == SongSwipeAction.PLAY_NEXT || action == SongSwipeAction.QUEUE
        return action.takeIf { settings.swipeToSong && (song != null || queues) } ?: SongSwipeAction.NONE
    }
    val startAction = allowed(settings.songSwipeRightAction)
    val endAction = if (onRemove == null) allowed(settings.songSwipeLeftAction) else SongSwipeAction.NONE
    val download =
        if (startAction == SongSwipeAction.DOWNLOAD || endAction == SongSwipeAction.DOWNLOAD) rememberSwipeDownload() else null

    fun toast(message: StringResource) {
        scope.launch { Toast.makeText(context, getString(message), Toast.LENGTH_SHORT).show() }
    }

    SharedSwipeGestureHandler(
        startAction = startAction,
        endAction = endAction,
        onAction = { action ->
            when (action) {
                SongSwipeAction.NONE -> {
                    Unit
                }

                SongSwipeAction.PLAY_NEXT -> {
                    onPlayNext()
                    toast(Res.string.play_next)
                }

                SongSwipeAction.QUEUE -> {
                    onAddToQueue()
                    toast(Res.string.add_to_queue)
                }

                SongSwipeAction.LIKE -> {
                    song?.let { toast(if (SongLikeState.toggleLike(it)) Res.string.gestures_liked else Res.string.gestures_unliked) }
                }

                SongSwipeAction.DOWNLOAD -> {
                    song?.let { download?.invoke(it) }
                }

                SongSwipeAction.PLAYLIST -> {
                    song?.let { addToPlaylist(listOf(it)) }
                }
            }
        },
        modifier = modifier,
        enabled = enabled,
        onRemove = onRemove,
        content = content,
    )
}

@Composable
private fun rememberSwipeDownload(): (SongItem) -> Unit {
    val context = LocalContext.current
    // The row may leave the list before the download is queued.
    val scope = LocalLifecycleOwner.current.lifecycleScope
    val downloadManager: SongDownloadManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    return { song ->
        requireDownloadNotifications {
            scope.launch {
                val added = downloadManager.download(song)
                val message = getString(if (added) Res.string.downloading else Res.string.downloaded)
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
