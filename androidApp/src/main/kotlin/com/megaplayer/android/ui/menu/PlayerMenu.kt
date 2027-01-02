/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.ui.menu

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.megaplayer.android.LocalPlaylistAdder
import com.megaplayer.android.playback.AudioCacheManager
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.playback.SongDownloadManager
import com.megaplayer.android.playback.decodableVideoHeight
import com.megaplayer.android.playback.launchSystemEqualizer
import com.megaplayer.android.ui.component.AdaptiveModalBottomSheet
import com.megaplayer.android.ui.component.rememberMetroEqProfilePicker
import com.megaplayer.android.ui.download.rememberDownloadPermissionGate
import com.megaplayer.android.youtube.pictureSizes
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.action_download
import com.megaplayer.shared.generated.resources.blocked_artists_count
import com.megaplayer.shared.generated.resources.could_not_queue_download
import com.megaplayer.shared.generated.resources.disliked_song
import com.megaplayer.shared.generated.resources.download_not_found
import com.megaplayer.shared.generated.resources.music_video_quality_auto
import com.megaplayer.shared.generated.resources.music_video_quality_resolution
import com.megaplayer.shared.generated.resources.music_video_resolution
import com.megaplayer.shared.generated.resources.music_video_resolution_current
import com.megaplayer.shared.generated.resources.percent_symbol
import com.megaplayer.shared.generated.resources.playback_speed
import com.megaplayer.shared.generated.resources.queued_song
import com.megaplayer.shared.generated.resources.remove_download
import com.megaplayer.shared.generated.resources.removed_dislike
import com.megaplayer.shared.generated.resources.removed_download
import com.megaplayer.shared.generated.resources.sleep_timer
import com.megaplayer.shared.generated.resources.song_details
import com.megaplayer.shared.generated.resources.suggested_to_host
import com.megaplayer.shared.generated.resources.system_equalizer_unavailable
import com.megaplayer.shared.generated.resources.tempo_and_pitch
import com.megaplayer.shared.generated.resources.unknown
import com.megaplayer.shared.generated.resources.unknown_artist
import com.megaplayer.shared.generated.resources.volume
import com.megaplayer.shared.model.previewAspectRatio
import com.megaplayer.shared.playback.LocalPlayerSession
import com.megaplayer.shared.settings.MusicVideoQuality
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.displayName
import com.megaplayer.shared.settings.displayNames
import com.megaplayer.shared.settings.targetHeight
import com.megaplayer.shared.state.SongLikeState
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PopupVisibility
import com.megaplayer.shared.ui.components.SheetChoice
import com.megaplayer.shared.ui.components.SheetChoices
import com.megaplayer.shared.ui.components.SheetSlider
import com.megaplayer.shared.ui.components.SleepTimerDialog
import com.megaplayer.shared.ui.components.TempoPitchControls
import com.megaplayer.shared.ui.components.TileGrid
import com.megaplayer.shared.ui.components.TileHeaderIcon
import com.megaplayer.shared.ui.components.TilePills
import com.megaplayer.shared.ui.components.TileSheetContent
import com.megaplayer.shared.ui.components.images.AsyncImage
import com.megaplayer.shared.ui.components.isDislikedAsState
import com.megaplayer.shared.ui.components.rememberWholeSheetState
import com.megaplayer.shared.ui.components.squareArtworkSlot
import com.megaplayer.shared.ui.equalizer.EqualizerDialog
import com.megaplayer.shared.ui.equalizer.MetroEqSheet
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.menu.albumNavigationMenuAction
import com.megaplayer.shared.ui.menu.artistLinksText
import com.megaplayer.shared.ui.menu.artistNavigationMenuAction
import com.megaplayer.shared.ui.menu.blockArtistMenuAction
import com.megaplayer.shared.ui.menu.dislikeMenuAction
import com.megaplayer.shared.ui.menu.equalizerMenuAction
import com.megaplayer.shared.ui.menu.rememberDeleteUploadAction
import com.megaplayer.shared.ui.menu.songPrimaryActions
import com.megaplayer.shared.ui.menu.tempoPitchMenuAction
import com.megaplayer.shared.ui.navigation.acceptsInput
import com.megaplayer.shared.ui.navigation.blockInput
import com.megaplayer.shared.ui.navigation.rememberNavigationMotion
import com.megaplayer.shared.ui.utils.verticalScrollWithDrag
import com.megaplayer.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerMenu(
    playerViewModel: PlayerViewModel,
    hasSleepTimerButton: Boolean,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    playbackSpeed: Float,
    onPlaybackSpeedChange: (Float) -> Unit,
    playbackPitch: Float,
    onPlaybackPitchChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onShowSongDetails: () -> Unit = onDismiss,
    extraActions: List<PlayerMenuAction> = emptyList(),
) {
    val suggestedToHostText = stringResource(Res.string.suggested_to_host)

    val uiState by playerViewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val songTitle = currentSong?.title ?: stringResource(Res.string.unknown)
    val artistName =
        currentSong
            ?.artists
            .orEmpty()
            .displayNames()
            .ifBlank { stringResource(Res.string.unknown_artist) }
    val thumbnail = currentSong?.displayThumbnail
    val firstArtistId = currentSong?.artists?.firstOrNull()?.id
    val blockedArtistText = pluralStringResource(Res.plurals.blocked_artists_count, 1, 1)
    val dislikedText = stringResource(Res.string.disliked_song)
    val removedDislikeText = stringResource(Res.string.removed_dislike)
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val screenScope = LocalLifecycleOwner.current.lifecycleScope
    val database: MusicDatabase = koinInject()
    val deleteUploadAction = currentSong?.toSongItem()?.let { rememberDeleteUploadAction(it, database, onDismiss) }
    val downloadManager: SongDownloadManager = koinInject()
    val audioCacheManager: AudioCacheManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()

    val systemEqualizerUnavailable = stringResource(Res.string.system_equalizer_unavailable)
    val systemEqualizerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    val playerConnection = LocalPlayerConnection.current
    val currentPlaybackResource by playerConnection?.currentPlaybackResource?.collectAsState() ?: remember { mutableStateOf(null) }

    val addToPlaylist = LocalPlaylistAdder.current
    val menuSheetState = rememberWholeSheetState()
    var page by remember { mutableStateOf(PlayerMenuPage.Actions) }
    var showEqualizer by remember { mutableStateOf(false) }
    var addingToPlaylist by remember { mutableStateOf(false) }
    val playerSession = LocalPlayerSession.current
    var showSleepTimer by remember { mutableStateOf(false) }
    if (playerSession != null && showSleepTimer) {
        val timerState by playerSession.sleepTimerState.collectAsState()
        var visible by remember { mutableStateOf(true) }
        PopupVisibility(visible = visible, onHidden = onDismiss) {
            SleepTimerDialog(
                state = timerState,
                onDismiss = { visible = false },
                onStart = playerSession::startSleepTimer,
                onStopAfterCurrentSong = playerSession::stopAfterCurrentSong,
                onStopAtEndOfPlaylist = playerSession::stopAtEndOfPlaylist,
                onCancelTimer = playerSession::cancelSleepTimer,
                onBack = { showSleepTimer = false },
            )
        }
        return
    }
    if (showEqualizer) {
        EqualizerDialog(
            onDismiss = onDismiss,
            onBack = { showEqualizer = false },
            rememberProfilePicker = { onPicked -> rememberMetroEqProfilePicker(onPicked) },
            onOpenSystemEqualizer = {
                if (!launchSystemEqualizer(context, playerConnection?.audioSessionId ?: 0) {
                        systemEqualizerLauncher.launch(it)
                    }
                ) {
                    Toast.makeText(context, systemEqualizerUnavailable, Toast.LENGTH_SHORT).show()
                }
            },
            metroEqContent =
                { close, back, searchAutoEq ->
                    MetroEqSheet(
                        onDismiss = close,
                        varispeed = Settings.shared.varispeed,
                        rememberProfilePicker = { onPicked -> rememberMetroEqProfilePicker(onPicked) },
                        initialAutoEqSearch = searchAutoEq,
                        onBack = back,
                    ) { onBack ->
                        Column(Modifier.verticalScrollWithDrag(rememberScrollState())) {
                            TempoPitchControls(
                                speed = playbackSpeed,
                                pitch = playbackPitch,
                                onSpeedChange = onPlaybackSpeedChange,
                                onPitchChange = onPlaybackPitchChange,
                                varispeed = Settings.shared.varispeed,
                                onDone = onBack,
                            )
                        }
                    }
                },
        )
        return
    }
    // The chooser is drawn by the app over everything, and the menu waits in case of a way back.
    if (addingToPlaylist) return
    var downloadRefreshKey by remember { mutableIntStateOf(0) }
    var isDownloaded by remember(currentSong?.id) { mutableStateOf(false) }
    val isDisliked = currentSong?.id?.let { SongLikeState.isDislikedAsState(it) } ?: false

    LaunchedEffect(currentSong?.id, downloadRefreshKey) {
        val songId = currentSong?.id
        isDownloaded =
            if (songId == null) {
                false
            } else {
                audioCacheManager.isDownloaded(songId, readSpanProbe = true)
            }
    }

    val artistAction = artistNavigationMenuAction(currentSong?.artists.orEmpty(), onNavigateToArtist, onDismiss)

    /** The equalizer and the timer are sheets of their own, so the menu goes away first. */
    fun openInstead(open: () -> Unit) {
        coroutineScope.launch { if (menuSheetState.hide()) open() }
    }

    fun toggleDownload() {
        val song = currentSong?.toSongItem()
        if (song != null) {
            if (isDownloaded) {
                coroutineScope.launch {
                    val removed = downloadManager.removeDownload(song)
                    Toast
                        .makeText(
                            context,
                            getString(
                                if (removed) {
                                    Res.string.removed_download
                                } else {
                                    Res.string.download_not_found
                                },
                            ),
                            Toast.LENGTH_SHORT,
                        ).show()
                    downloadRefreshKey++
                    onDismiss()
                }
            } else {
                requireDownloadNotifications {
                    // The menu closes right away, so the download runs in the scope of the screen.
                    screenScope.launch {
                        val ok = downloadManager.download(song)
                        Toast
                            .makeText(
                                context,
                                if (ok) {
                                    getString(
                                        Res.string.queued_song,
                                        song.title,
                                    )
                                } else {
                                    getString(Res.string.could_not_queue_download)
                                },
                                Toast.LENGTH_SHORT,
                            ).show()
                        if (ok) downloadRefreshKey++
                    }
                    onDismiss()
                }
            }
        }
    }

    val pills =
        listOfNotNull(
            playerSession?.takeUnless { hasSleepTimerButton }?.let {
                PlayerMenuAction(
                    icon = MegaPlayerIcons.Outlined.Bedtime,
                    title = stringResource(Res.string.sleep_timer),
                    onClick = { openInstead { showSleepTimer = true } },
                )
            },
            tempoPitchMenuAction(Settings.shared.varispeed) { page = PlayerMenuPage.Tempo },
            equalizerMenuAction(onOpen = { openInstead { showEqualizer = true } }, showDescription = false),
        )
    val songActions =
        songPrimaryActions(
            onDismiss = onDismiss,
            onStartRadio = currentSong?.let { song -> { playerViewModel.startRadio(song.toSongItem()) } },
            onAddToPlaylist = {
                currentSong?.toSongItem()?.let { song ->
                    openInstead {
                        addingToPlaylist = true
                        addToPlaylist.open(listOf(song), onBack = { addingToPlaylist = false }, onClosed = onDismiss)
                    }
                }
            },
            onShare = playerViewModel::shareSong,
            onAltShare = { playerViewModel.copySongLink() },
        )
    // An odd pill would stand alone, so sharing, the last of the actions, joins it.
    val sharePills = if (pills.size % 2 == 1) songActions.takeLast(1) else emptyList()
    val tiles =
        buildList {
            addAll(extraActions)
            addAll(songActions - sharePills.toSet())
            add(
                PlayerMenuAction(
                    icon = if (isDownloaded) MegaPlayerIcons.Outlined.OfflinePin else MegaPlayerIcons.Outlined.Download,
                    title = stringResource(if (isDownloaded) Res.string.remove_download else Res.string.action_download),
                    onClick = ::toggleDownload,
                ),
            )
            artistAction?.let(::add)
            albumNavigationMenuAction(
                onDismiss,
                currentSong?.albumId?.let { albumId -> { onNavigateToAlbum(albumId) } },
                currentSong?.album?.takeIf { it.isNotBlank() },
            )?.let(::add)
            add(
                PlayerMenuAction(
                    icon = MegaPlayerIcons.Outlined.Info,
                    title = stringResource(Res.string.song_details),
                    opensMenu = true,
                    onClick = onShowSongDetails,
                ),
            )
            if (uiState.isVideoModeActive) {
                add(
                    PlayerMenuAction(
                        icon = MegaPlayerIcons.Outlined.HighQuality,
                        title = stringResource(Res.string.music_video_resolution),
                        value = currentPlaybackResource?.pictureSizes()?.current?.let { "${it}p" },
                        opensMenu = true,
                        onClick = { page = PlayerMenuPage.Resolution },
                    ),
                )
            }
            dislikeMenuAction(
                isDisliked,
                onDismiss,
                onDislike = {
                    playerViewModel.toggleDislikeCurrentSong()
                    Toast.makeText(context, if (isDisliked) removedDislikeText else dislikedText, Toast.LENGTH_SHORT).show()
                },
            )?.let(::add)
            deleteUploadAction?.let(::add)
            blockArtistMenuAction(
                onDismiss,
                onBlockArtist =
                    firstArtistId?.let {
                        {
                            playerViewModel.blockCurrentArtist()
                            Toast.makeText(context, blockedArtistText, Toast.LENGTH_SHORT).show()
                        }
                    },
                description = artistName,
            )?.let(::add)
        }

    AdaptiveModalBottomSheet(onDismissRequest = onDismiss, sheetState = menuSheetState, dragHandle = null) {
        val motion = rememberNavigationMotion()
        val back = { page = PlayerMenuPage.Actions }
        AnimatedContent(
            targetState = page,
            transitionSpec = { motion.transition(isPop = targetState == PlayerMenuPage.Actions) },
            label = "playerMenuPage",
        ) { shownPage ->
            Box(Modifier.blockInput(!transition.acceptsInput(EnterExitState.Visible))) {
                when (shownPage) {
                    PlayerMenuPage.Actions -> {
                        TileSheetContent(
                            title = songTitle,
                            supportingText = artistName,
                            supportingLinks =
                                artistLinksText(currentSong?.artists.orEmpty()) {
                                    onNavigateToArtist(it)
                                    onDismiss()
                                },
                            leading = {
                                AsyncImage(
                                    url = thumbnail,
                                    contentDescription = null,
                                    modifier =
                                        Modifier
                                            .squareArtworkSlot(72.dp, currentSong?.toSongItem()?.previewAspectRatio ?: 1f)
                                            .clip(RoundedCornerShape(20.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                            },
                        ) {
                            SheetSlider(
                                title = stringResource(Res.string.volume),
                                valueText =
                                    (volume.coerceIn(0f, 1f) * 100).roundToInt().toString() + stringResource(Res.string.percent_symbol),
                                value = volume,
                                range = 0f..1f,
                                icon = MegaPlayerIcons.AutoMirrored.Outlined.VolumeUp,
                                onValueChange = onVolumeChange,
                            )
                            TilePills(pills + sharePills)
                            TileGrid(tiles)
                        }
                    }

                    PlayerMenuPage.Tempo -> {
                        TileSheetContent(
                            title =
                                stringResource(
                                    if (Settings.shared.varispeed) Res.string.playback_speed else Res.string.tempo_and_pitch,
                                ),
                            supportingText = songTitle,
                            leading = { TileHeaderIcon(MegaPlayerIcons.Outlined.Speed) },
                            onBack = back,
                        ) {
                            TempoPitchControls(
                                speed = playbackSpeed,
                                pitch = playbackPitch,
                                onSpeedChange = onPlaybackSpeedChange,
                                onPitchChange = onPlaybackPitchChange,
                                varispeed = Settings.shared.varispeed,
                                onDone = back,
                            )
                        }
                    }

                    PlayerMenuPage.Resolution -> {
                        TileSheetContent(
                            title = stringResource(Res.string.music_video_resolution),
                            supportingText = songTitle,
                            leading = { TileHeaderIcon(MegaPlayerIcons.Outlined.HighQuality) },
                            onBack = back,
                        ) {
                            val pictures = remember(currentPlaybackResource) { currentPlaybackResource?.pictureSizes() }
                            VideoResolutions(
                                currentHeight = pictures?.current,
                                // The limit for music is the height itself, so a quality is not enough to pick a tall picture.
                                availableHeights =
                                    if (pictures?.isTall == true) {
                                        currentPlaybackResource?.availableVideoHeights.orEmpty()
                                    } else {
                                        pictures?.steps.orEmpty()
                                    },
                                selectedQuality = Settings.shared.musicVideoQuality,
                                onSelect = { quality ->
                                    playerViewModel.changeMusicVideoResolution(quality)
                                    onDismiss()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class PlayerMenuPage { Actions, Tempo, Resolution }

@Composable
private fun VideoResolutions(
    currentHeight: Int?,
    availableHeights: List<Int>,
    selectedQuality: MusicVideoQuality,
    onSelect: (MusicVideoQuality) -> Unit,
) {
    val selectableQualities =
        MusicVideoQuality.entries.filter { quality ->
            val height = quality.targetHeight
            height == null ||
                (height in availableHeights && height == decodableVideoHeight(height)) ||
                height == currentHeight
        }
    SheetChoices(
        options =
            selectableQualities.map { quality ->
                SheetChoice(
                    value = quality,
                    title = quality.displayName(),
                    description =
                        stringResource(Res.string.music_video_resolution_current)
                            .takeIf { quality.targetHeight != null && quality.targetHeight == currentHeight },
                )
            },
        selected = selectedQuality,
        onSelect = onSelect,
    )
}

@Composable
private fun MusicVideoQuality.displayName(): String =
    when (this) {
        MusicVideoQuality.AUTO -> stringResource(Res.string.music_video_quality_auto)
        MusicVideoQuality.P2160 -> "4K (2160p)"
        else -> stringResource(Res.string.music_video_quality_resolution, name.drop(1))
    }
