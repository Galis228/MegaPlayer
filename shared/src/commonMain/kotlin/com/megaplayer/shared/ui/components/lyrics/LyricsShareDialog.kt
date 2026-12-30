/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components.lyrics

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.app_name
import com.megaplayer.shared.generated.resources.background_color
import com.megaplayer.shared.generated.resources.blurred_artwork
import com.megaplayer.shared.generated.resources.customize_colors
import com.megaplayer.shared.generated.resources.gradient
import com.megaplayer.shared.generated.resources.logo
import com.megaplayer.shared.generated.resources.lyrics_share_artwork_failed
import com.megaplayer.shared.generated.resources.lyrics_share_auto_fit
import com.megaplayer.shared.generated.resources.lyrics_share_color
import com.megaplayer.shared.generated.resources.lyrics_share_content_scale
import com.megaplayer.shared.generated.resources.lyrics_share_failed
import com.megaplayer.shared.generated.resources.lyrics_share_square_image
import com.megaplayer.shared.generated.resources.lyrics_share_story_image
import com.megaplayer.shared.generated.resources.lyrics_share_story_style
import com.megaplayer.shared.generated.resources.lyrics_share_text
import com.megaplayer.shared.generated.resources.lyrics_share_text_size
import com.megaplayer.shared.generated.resources.player_background_style
import com.megaplayer.shared.generated.resources.preview
import com.megaplayer.shared.generated.resources.secondary_text_color
import com.megaplayer.shared.generated.resources.settings_solid
import com.megaplayer.shared.generated.resources.share
import com.megaplayer.shared.generated.resources.share_as_text
import com.megaplayer.shared.generated.resources.text_color
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.ContainedLoadingIndicator
import com.megaplayer.shared.ui.components.GroupSheetContent
import com.megaplayer.shared.ui.components.ModalBottomSheet
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PlayerMenuActionGroup
import com.megaplayer.shared.ui.components.SheetButtons
import com.megaplayer.shared.ui.components.SheetChips
import com.megaplayer.shared.ui.components.SheetLabel
import com.megaplayer.shared.ui.components.SheetSlider
import com.megaplayer.shared.ui.components.rememberWholeSheetState
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.utils.carouselScroll
import com.megaplayer.shared.ui.utils.toImageBitmap
import com.megaplayer.shared.ui.utils.verticalScrollWithDrag
import com.megaplayer.shared.utils.ShareUrls
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun LyricsShareDialog(
    text: String,
    songId: String,
    title: String,
    artist: String,
    artworkUrl: String?,
    exportLabel: String,
    storyMode: Boolean = false,
    isLocal: Boolean = false,
    onExport: suspend (ImageBitmap) -> Boolean,
    onShareText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var useStoryLayout by remember(songId) { mutableStateOf(storyMode) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val shareUrl = ShareUrls.song(songId).takeUnless { isLocal }
    val shareText = stringResource(Res.string.lyrics_share_text, text, title, artist, shareUrl.orEmpty())
    var style by remember {
        mutableStateOf(
            decodeLyricsImageStyle(
                Settings.shared.lyricsShareImageStyle,
                alignment =
                    when (Settings.shared.lyricsTextPosition) {
                        "LEFT" -> TextAlign.Left
                        "RIGHT" -> TextAlign.Right
                        else -> TextAlign.Center
                    },
            ),
        )
    }
    val latestStyle by rememberUpdatedState(style)
    DisposableEffect(Unit) { onDispose { Settings.shared.lyricsShareImageStyle = latestStyle.encodeForStorage() } }
    val context = LocalPlatformContext.current
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var blurredArtwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var palette by remember { mutableStateOf(emptyList<Color>()) }
    var loadingArtwork by remember { mutableStateOf(artworkUrl != null) }
    var artworkFailed by remember { mutableStateOf(false) }
    LaunchedEffect(artworkUrl) {
        try {
            if (artworkUrl != null) {
                val result =
                    SingletonImageLoader.get(context).execute(
                        ImageRequest
                            .Builder(context)
                            .data(artworkUrl)
                            .size(1024)
                            .build(),
                    )
                val image = result.image?.toImageBitmap()
                if (image != null) {
                    val prepared = withContext(Dispatchers.Default) { prepareLyricsArtwork(image) }
                    artwork = image
                    palette = prepared.first
                    blurredArtwork = prepared.second
                } else {
                    artworkFailed = true
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            artworkFailed = true
        } finally {
            loadingArtwork = false
        }
    }
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val renderMutex = remember { Mutex() }
    val logo = painterResource(Res.drawable.logo)
    val appName = stringResource(Res.string.app_name)
    val direction = LocalLayoutDirection.current
    val storyBackgroundColor = MaterialTheme.colorScheme.surface
    val storyCardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val storyTextColor = MaterialTheme.colorScheme.onSurface
    val storySecondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
    var bitmap by remember(
        text,
        style,
        artwork,
        useStoryLayout,
        storyBackgroundColor,
        storyCardColor,
    ) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(
        text,
        title,
        artist,
        appName,
        style,
        artwork,
        blurredArtwork,
        palette,
        loadingArtwork,
        direction,
        useStoryLayout,
        storyBackgroundColor,
        storyCardColor,
        storyTextColor,
        storySecondaryColor,
        shareUrl,
    ) {
        if (!loadingArtwork) {
            delay(80)
            failed = false
            try {
                bitmap =
                    withContext(Dispatchers.Default) {
                        renderMutex.withLock {
                            renderLyricsImage(
                                text,
                                title,
                                artist,
                                appName,
                                artwork,
                                blurredArtwork,
                                palette,
                                style,
                                measurer,
                                logo,
                                direction,
                                sizePx = 540,
                                story = useStoryLayout,
                                storyBackgroundColor = storyBackgroundColor,
                                storyCardColor = storyCardColor,
                                storyTextColor = storyTextColor,
                                storySecondaryColor = storySecondaryColor,
                                shareUrl = shareUrl,
                            )
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberWholeSheetState { !busy || it != SheetValue.Hidden }) {
        // The picture and its settings scroll; the buttons stay in place.
        GroupSheetContent(
            title = stringResource(if (useStoryLayout) Res.string.lyrics_share_story_style else Res.string.customize_colors),
            icon = MegaPlayerIcons.Outlined.Image,
            scrolls = false,
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScrollWithDrag(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .widthIn(max = if (useStoryLayout) 220.dp else 360.dp)
                            .fillMaxWidth()
                            .aspectRatio(if (useStoryLayout) 9f / 16f else 1f)
                            .clip(RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        bitmap?.let { Image(it, stringResource(Res.string.preview), Modifier.fillMaxWidth()) }
                        if (bitmap == null && !failed) ContainedLoadingIndicator()
                    }
                }
                SheetChips(
                    options =
                        listOf(
                            false to stringResource(Res.string.lyrics_share_square_image),
                            true to stringResource(Res.string.lyrics_share_story_image),
                        ),
                    selected = useStoryLayout,
                ) { if (!busy) useStoryLayout = it }
                if (artworkFailed) Text(stringResource(Res.string.lyrics_share_artwork_failed))
                if (!useStoryLayout) {
                    SheetChips(
                        options =
                            LyricsImageBackground.entries
                                .filter { it == LyricsImageBackground.SOLID || artwork != null }
                                .map { background ->
                                    background to
                                        stringResource(
                                            when (background) {
                                                LyricsImageBackground.SOLID -> Res.string.settings_solid
                                                LyricsImageBackground.BLUR -> Res.string.blurred_artwork
                                                LyricsImageBackground.GRADIENT -> Res.string.gradient
                                            },
                                        )
                                },
                        selected = style.background,
                        title = stringResource(Res.string.player_background_style),
                    ) { if (!busy) style = style.copy(background = it) }
                    LyricsColorSwatches(
                        stringResource(Res.string.background_color),
                        (palette + listOf(Color(0xFF242424), Color(0xFF121212), Color.White, Color.Black, Color(0xFFF5F5F5))).distinct(),
                        style.backgroundColor,
                        !busy,
                    ) { style = style.copy(backgroundColor = it) }
                    LyricsColorSwatches(
                        stringResource(Res.string.text_color),
                        (palette + listOf(Color.White, Color.Black, Color(0xFF1DB954))).distinct(),
                        style.textColor,
                        !busy,
                    ) { style = style.copy(textColor = it) }
                    LyricsColorSwatches(
                        stringResource(Res.string.secondary_text_color),
                        (
                            palette.map { it.copy(alpha = 0.7f) } +
                                listOf(Color.White.copy(alpha = 0.7f), Color.Black.copy(alpha = 0.7f), Color(0xFF1DB954))
                        ).distinct(),
                        style.secondaryColor,
                        !busy,
                    ) { style = style.copy(secondaryColor = it) }
                }
                SheetSlider(
                    title = stringResource(Res.string.lyrics_share_text_size, (style.textScale * 100).roundToInt()),
                    valueText = "",
                    value = style.textScale,
                    range = 0.5f..2f,
                    icon = MegaPlayerIcons.Outlined.FormatSize,
                    enabled = !busy,
                ) { style = style.copy(textScale = it) }
                SheetSlider(
                    title = stringResource(Res.string.lyrics_share_content_scale, (style.contentScale * 100).roundToInt()),
                    valueText = "",
                    value = style.contentScale,
                    range = 0.6f..1.35f,
                    icon = MegaPlayerIcons.Outlined.AspectRatio,
                    enabled = !busy,
                ) { style = style.copy(contentScale = it) }
                PlayerMenuActionGroup(
                    listOf(
                        PlayerMenuAction(
                            MegaPlayerIcons.Outlined.RestartAlt,
                            stringResource(Res.string.lyrics_share_auto_fit),
                            enabled = !busy,
                        ) { style = style.copy(textScale = 1f, contentScale = 1f) },
                    ),
                )
            }
            if (failed) Text(stringResource(Res.string.lyrics_share_failed), color = MaterialTheme.colorScheme.error)
            if (busy) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            SheetButtons(
                confirmText = if (storyMode && !useStoryLayout) stringResource(Res.string.share) else exportLabel,
                confirmIcon = MegaPlayerIcons.Outlined.Share,
                confirmEnabled = bitmap != null && !busy,
                dismissText = stringResource(Res.string.share_as_text),
                dismissEnabled = !busy,
                onDismiss = {
                    onShareText(shareText)
                    onDismiss()
                },
                onConfirm = {
                    busy = true
                    failed = false
                    scope.launch {
                        try {
                            val image =
                                withContext(Dispatchers.Default) {
                                    renderMutex.withLock {
                                        renderLyricsImage(
                                            text,
                                            title,
                                            artist,
                                            appName,
                                            artwork,
                                            blurredArtwork,
                                            palette,
                                            style,
                                            measurer,
                                            logo,
                                            direction,
                                            story = useStoryLayout,
                                            storyBackgroundColor = storyBackgroundColor,
                                            storyCardColor = storyCardColor,
                                            storyTextColor = storyTextColor,
                                            storySecondaryColor = storySecondaryColor,
                                            shareUrl = shareUrl,
                                        )
                                    }
                                }
                            if (onExport(image)) onDismiss()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            busy = false
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun LyricsColorSwatches(
    label: String,
    colors: List<Color>,
    selected: Color,
    enabled: Boolean,
    onSelect: (Color) -> Unit,
) {
    SheetLabel(label)
    val scrollState = rememberScrollState()
    Row(Modifier.fillMaxWidth().carouselScroll(scrollState).horizontalScroll(scrollState)) {
        colors.forEach { color ->
            val description = stringResource(Res.string.lyrics_share_color, label, color.toArgb().toUInt().toString(16))
            Box(
                Modifier
                    .size(56.dp)
                    .semantics { contentDescription = description }
                    .selectable(selected = color == selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(color) })
                    .padding(3.dp)
                    .background(color, CircleShape)
                    .border(
                        2.dp,
                        if (color ==
                            selected
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        CircleShape,
                    ),
            )
        }
    }
}
