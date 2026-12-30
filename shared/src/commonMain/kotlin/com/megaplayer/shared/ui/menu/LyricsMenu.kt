/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.menu

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboard
import com.megaplayer.shared.api.lyrics.LyricsUtils
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.copied
import com.megaplayer.shared.generated.resources.copy
import com.megaplayer.shared.generated.resources.edit
import com.megaplayer.shared.generated.resources.lyrics_offset
import com.megaplayer.shared.generated.resources.lyrics_romanization_show_original
import com.megaplayer.shared.generated.resources.lyrics_romanize_title
import com.megaplayer.shared.generated.resources.lyrics_show_translations
import com.megaplayer.shared.generated.resources.lyrics_translation_again
import com.megaplayer.shared.generated.resources.no_provider_results_found
import com.megaplayer.shared.generated.resources.offset_ms
import com.megaplayer.shared.generated.resources.open_lyrics_settings
import com.megaplayer.shared.generated.resources.refetch
import com.megaplayer.shared.generated.resources.sources
import com.megaplayer.shared.model.LyricsProviderResult
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.model.previewAspectRatio
import com.megaplayer.shared.model.previewThumbnailUrl
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.displayNames
import com.megaplayer.shared.ui.components.GroupSheetContent
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PlayerMenuActionGroup
import com.megaplayer.shared.ui.components.PlayerMenuPrimaryActions
import com.megaplayer.shared.ui.components.PopupVisibility
import com.megaplayer.shared.ui.components.lyrics.LyricsEditorScreen
import com.megaplayer.shared.ui.components.lyrics.LyricsTranslationControl
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.player.LocalPlayerPlatform
import com.megaplayer.shared.ui.settings.SettingsPageId
import com.megaplayer.shared.ui.utils.setText
import com.megaplayer.shared.viewmodels.LyricsUiState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsMenu(
    song: SongItem,
    lyricsUiState: LyricsUiState,
    onDismiss: () -> Unit,
    onRefetch: (customTitle: String?, customArtist: String?) -> Unit,
    onLoadProviders: (customTitle: String?, customArtist: String?) -> Unit,
    onSelectProvider: (LyricsProviderResult) -> Unit,
    onShowLyricsOffset: () -> Unit,
    onLyricsChanged: () -> Unit,
    onTranslate: (enabled: Boolean, retranslate: Boolean) -> Unit,
    onOpenLyricsSettings: (SettingsPageId) -> Unit,
    onWebSearch: ((String) -> Boolean)? = null,
    onCopied: (() -> Unit)? = null,
) {
    val platform = LocalPlayerPlatform.current
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()

    var editorSong by remember { mutableStateOf(song.id to song.title) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showProviderDialog by rememberSaveable { mutableStateOf(false) }
    var showSearchDialog by rememberSaveable { mutableStateOf(false) }

    val queryTitle = lyricsUiState.queryTitle ?: song.title
    val queryArtist = lyricsUiState.queryArtist ?: song.artists.joinToString { it.name }
    // Word-timed lyrics can exceed the size limit of Android's saved state.
    var editText by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }
    val copiedMessage = stringResource(Res.string.copied)
    val romanizeAsMain = Settings.shared.isLyricsRomanizationActive && Settings.shared.lyricsRomanizeAsMain
    val toggleChecked =
        if (romanizeAsMain) {
            Settings.shared.lyricsShowOriginalLyrics
        } else {
            Settings.shared.lyricsRomanizationEnabled
        }
    val translation = LyricsTranslationControl(lyricsUiState.lyrics, lyricsUiState.translationProgress, onTranslate = onTranslate)

    PopupVisibility(visible = showEditDialog) {
        LyricsEditorScreen(
            songId = editorSong.first,
            songTitle = editorSong.second,
            rawLyrics = editText,
            onChanged = onLyricsChanged,
            onDismiss = {
                showEditDialog = false
                onDismiss()
            },
            rememberFilePicker = { onPicked -> platform.rememberLyricsFilePicker(onPicked) },
        )
    }

    PopupVisibility(visible = showSearchDialog) {
        LyricsSearchDialog(
            initialTitle = queryTitle,
            initialArtist = queryArtist,
            onDismiss = { showSearchDialog = false },
            onSearch = { title, artist ->
                onLoadProviders(title, artist)
                showSearchDialog = false
                showProviderDialog = true
            },
            onSearchOnline =
                onWebSearch?.let { search ->
                    { query ->
                        if (search(query)) {
                            showSearchDialog = false
                            onDismiss()
                        }
                    }
                },
        )
    }

    PopupVisibility(visible = showProviderDialog) {
        LyricsProviderDialog(
            search = lyricsUiState.providerSearch,
            noResultsText = stringResource(Res.string.no_provider_results_found),
            onDismiss = { showProviderDialog = false },
            onSelect = { result ->
                onSelectProvider(result)
                showProviderDialog = false
                onDismiss()
            },
        )
    }

    platform.ModalSheet(onDismissRequest = onDismiss) {
        GroupSheetContent(title = null) {
            ExpressiveMediaMenuHeader(
                title = song.title,
                subtitle = song.artists.displayNames(),
                thumbnail = song.previewThumbnailUrl,
                thumbnailAspectRatio = song.previewAspectRatio,
            )

            PlayerMenuPrimaryActions(
                actions =
                    listOf(
                        PlayerMenuAction(
                            icon = MegaPlayerIcons.Outlined.Edit,
                            title = stringResource(Res.string.edit),
                            onClick = {
                                editText = LyricsUtils.lyricsForEditing(lyricsUiState.rawLyrics, lyricsUiState.lyrics)
                                editorSong = song.id to song.title
                                showEditDialog = true
                            },
                        ),
                        PlayerMenuAction(
                            icon = MegaPlayerIcons.Outlined.Cached,
                            title = stringResource(Res.string.refetch),
                            onClick = {
                                onRefetch(queryTitle, queryArtist)
                                onDismiss()
                            },
                        ),
                        PlayerMenuAction(
                            icon = MegaPlayerIcons.Outlined.Search,
                            title = stringResource(Res.string.sources),
                            onClick = {
                                showSearchDialog = true
                            },
                        ),
                        PlayerMenuAction(
                            icon = MegaPlayerIcons.Outlined.ContentCopy,
                            title = stringResource(Res.string.copy),
                            enabled = lyricsUiState.lyrics.isNotEmpty(),
                            onClick = {
                                val textToCopy = LyricsUtils.toPlainText(lyricsUiState.lyrics)
                                coroutineScope.launch {
                                    clipboard.setText(textToCopy)
                                    if (onCopied != null) {
                                        onCopied()
                                    } else {
                                        snackbarHostState.showSnackbar(copiedMessage)
                                    }
                                }
                            },
                        ),
                    ),
            )

            PlayerMenuActionGroup(
                listOfNotNull(
                    PlayerMenuAction(
                        icon = MegaPlayerIcons.Outlined.Translate,
                        title = stringResource(Res.string.lyrics_show_translations),
                        description = stringResource(translation.status),
                        selected = if (translation.needsSetup) null else translation.checked,
                        opensMenu = translation.needsSetup,
                        isLoading = translation.isTranslating,
                    ) {
                        if (translation.needsSetup) {
                            onDismiss()
                            onOpenLyricsSettings(SettingsPageId.LYRICS_AI_SETUP)
                        } else {
                            translation.setChecked(!translation.checked)
                        }
                    }.takeIf { lyricsUiState.lyrics.isNotEmpty() },
                    // The row stays while translating, so the rows below do not move under a finger.
                    PlayerMenuAction(
                        icon = MegaPlayerIcons.Outlined.Cached,
                        title = stringResource(Res.string.lyrics_translation_again),
                        description = stringResource(translation.retranslationStatus),
                        enabled = !translation.isTranslating,
                        onClick = translation::retranslate,
                    ).takeIf { translation.offersRetranslation },
                    PlayerMenuAction(
                        icon = MegaPlayerIcons.Outlined.Abc,
                        title =
                            stringResource(
                                if (romanizeAsMain) Res.string.lyrics_romanization_show_original else Res.string.lyrics_romanize_title,
                            ),
                        selected = toggleChecked,
                    ) {
                        if (romanizeAsMain) {
                            Settings.shared.lyricsShowOriginalLyrics = !toggleChecked
                        } else {
                            Settings.shared.lyricsRomanizationEnabled = !toggleChecked
                        }
                    },
                    PlayerMenuAction(
                        icon = MegaPlayerIcons.Outlined.Timer,
                        title = stringResource(Res.string.lyrics_offset),
                        value =
                            (if (lyricsUiState.timingOffsetMs > 0) "+" else "") +
                                stringResource(Res.string.offset_ms, lyricsUiState.timingOffsetMs),
                        opensMenu = true,
                    ) {
                        onDismiss()
                        onShowLyricsOffset()
                    }.takeIf { lyricsUiState.lyrics.any { it.time > 0L } },
                ),
            )

            PlayerMenuActionGroup(
                listOf(
                    PlayerMenuAction(
                        icon = MegaPlayerIcons.Outlined.Settings,
                        title = stringResource(Res.string.open_lyrics_settings),
                        opensMenu = true,
                    ) {
                        onDismiss()
                        onOpenLyricsSettings(SettingsPageId.LYRICS)
                    },
                ),
            )

            SnackbarHost(snackbarHostState)
        }
    }
}
