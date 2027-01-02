/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.megaplayer.android.ui.menu

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.megaplayer.android.playback.PlayerConnection
import com.megaplayer.android.ui.component.AdaptiveModalBottomSheet
import com.megaplayer.android.utils.shareText
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.share_song
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.ui.components.rememberSheetBack
import com.megaplayer.shared.ui.components.rememberWholeSheetState
import com.megaplayer.shared.ui.menu.SongDetailsContent
import com.megaplayer.shared.utils.ShareUrls
import com.megaplayer.shared.youtube.playback.PlaybackResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun SongDetailsSheet(
    song: SongItem?,
    playbackResource: PlaybackResource? = null,
    volume: Float? = null,
    onBack: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val database: MusicDatabase = koinInject()
    val playerConnection: PlayerConnection = koinInject()
    val currentResource by playerConnection.currentPlaybackResource.collectAsState()
    val currentVolume by playerConnection.volume.collectAsState()
    val context = LocalContext.current
    val shareText = stringResource(Res.string.share_song)
    val sheetState = rememberWholeSheetState()
    val back = rememberSheetBack(sheetState, onBack)
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        SongDetailsContent(
            song = song,
            database = database,
            playbackResource = playbackResource ?: currentResource,
            volume = volume ?: currentVolume,
            onShare = song?.takeUnless { it.isLocal }?.let { { context.shareText(ShareUrls.song(it.id), shareText) } },
            onBack = back,
        )
    }
}
