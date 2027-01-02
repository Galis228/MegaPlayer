@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.video

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.MainActivity
import com.megaplayer.android.youtube.YouTubeAccount
import com.megaplayer.android.youtube.YouTubeAudioTracks
import com.megaplayer.android.youtube.YouTubeCaption
import com.megaplayer.android.youtube.YouTubeCaptions
import com.megaplayer.android.youtube.YouTubeStreams
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.captions.CaptionText
import com.megaplayer.shared.ui.captions.rememberCaptionLook
import com.megaplayer.shared.ui.components.GroupSheetContent
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PlayerMenuActionGroup
import com.megaplayer.shared.ui.components.SheetButtons
import com.megaplayer.shared.ui.components.SheetCard
import com.megaplayer.shared.ui.components.SheetChips
import com.megaplayer.shared.ui.components.SheetChoice
import com.megaplayer.shared.ui.components.SheetChoices
import com.megaplayer.shared.ui.components.SheetSlider
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/** The chosen subtitles of a YouTube video, in step with [player]. */
@Composable
internal fun CaptionsOverlay(
    videoId: String,
    player: Player,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val choice = YouTubeCaptions.choice(context, videoId)
    val track = YouTubeCaptions.pick(YouTubeCaptions.tracks[videoId].orEmpty(), choice)
    var captions by remember(videoId, track?.id) { mutableStateOf<List<YouTubeCaption>>(emptyList()) }
    var shown by remember(videoId, track?.id) { mutableStateOf("") }
    LaunchedEffect(videoId, choice != null) { if (choice != null) YouTubeCaptions.load(videoId) }
    LaunchedEffect(videoId, track?.id) {
        if (track == null) return@LaunchedEffect
        try {
            captions = YouTubeCaptions.text(videoId, track)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            YouTubeAccount.toast(context, "Не удалось загрузить субтитры")
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(captions, lifecycle) {
        if (captions.isEmpty()) return@LaunchedEffect
        // Nobody reads them with the screen off.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                shown = YouTubeCaptions.at(captions, player.currentPosition - Settings.shared.captionsDelayMs)
                delay(100)
            }
        }
    }
    if (shown.isEmpty()) return
    CaptionText(shown, rememberCaptionLook(), fontSize, modifier)
}

/** A page of a sheet with one of several to choose. */
@Composable
internal fun <T> OptionPage(
    title: String,
    icon: ImageVector,
    options: List<SheetChoice<T>>,
    selected: T?,
    supportingText: String? = null,
    footer: List<PlayerMenuAction> = emptyList(),
    onBack: (() -> Unit)? = null,
    onSelect: (T) -> Unit,
) = GroupSheetContent(title, icon = icon, supportingText = supportingText, onBack = onBack) {
    SheetChoices(options, selected, onSelect = onSelect)
    PlayerMenuActionGroup(footer)
}

/** The subtitles to choose from in a sheet. */
@Composable
internal fun CaptionOptions(
    videoId: String,
    onBack: (() -> Unit)? = null,
    onChosen: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(videoId) { YouTubeCaptions.load(videoId) }
    val tracks = YouTubeCaptions.tracks[videoId]
    val settings = captionSettingsAction(onChosen)
    if (!tracks.isNullOrEmpty()) {
        OptionPage(
            title = "Субтитры",
            icon = MegaPlayerIcons.Outlined.ClosedCaption,
            options = listOf(SheetChoice<String?>(null, "Выключены")) + tracks.map { SheetChoice(it.id, it.title) },
            selected = YouTubeCaptions.pick(tracks, YouTubeCaptions.choice(context, videoId))?.id,
            footer = listOf(settings),
            onBack = onBack,
        ) { id ->
            YouTubeCaptions.choose(context, videoId, tracks.firstOrNull { it.id == id })
            onChosen()
        }
        return
    }
    GroupSheetContent("Субтитры", icon = MegaPlayerIcons.Outlined.ClosedCaption, onBack = onBack) {
        when {
            tracks != null -> {
                SheetCard { Text("У этого видео нет субтитров") }
            }

            YouTubeCaptions.failed[videoId] == true -> {
                SheetCard { Text("Не удалось загрузить субтитры") }
                SheetButtons("Повторить", onConfirm = { YouTubeCaptions.load(videoId) })
            }

            else -> {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
            }
        }
        PlayerMenuActionGroup(listOf(settings))
    }
}

/** Opens the look and the language of subtitles in the settings of the app. */
@Composable
internal fun captionSettingsAction(onOpen: () -> Unit): PlayerMenuAction {
    val context = LocalContext.current
    return PlayerMenuAction(MegaPlayerIcons.Outlined.Palette, "Язык и вид субтитров", opensMenu = true) {
        onOpen()
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_CAPTION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                // Still inside the app: before Android 12 the video would go into the small window.
                .addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION),
        )
    }
}

/** The heights a YouTube video has. The chosen one is kept for all videos, and [onChosen] opens the streams again. */
@UnstableApi
@Composable
internal fun QualityOptions(
    videoId: String?,
    onBack: (() -> Unit)? = null,
    onChosen: () -> Unit,
) {
    val context = LocalContext.current
    val quality = YouTubeStreams.quality[videoId]
    OptionPage(
        title = "Качество",
        icon = MegaPlayerIcons.Outlined.HighQuality,
        supportingText = quality?.current?.let { "Сейчас ${it}p" },
        options =
            listOf(SheetChoice<Int?>(null, "Авто", "Подбирается по скорости сети")) +
                quality?.available.orEmpty().map { SheetChoice(it, "${it}p", heightName(it)) },
        selected = YouTubeStreams.maxHeight(context),
        onBack = onBack,
    ) {
        YouTubeStreams.setMaxHeight(context, it)
        onChosen()
    }
}

/** The way to [AudioTrackOptions]; null for a video with only one sound track or a saved one. */
@UnstableApi
@Composable
internal fun audioTrackAction(
    videoId: String?,
    onOpen: () -> Unit,
): PlayerMenuAction? {
    LaunchedEffect(videoId) { if (videoId != null && YouTubeStreams.isOpen(videoId)) YouTubeAudioTracks.load(videoId) }
    if (videoId == null || YouTubeAudioTracks.tracks[videoId].orEmpty().size < 2) return null
    if (!YouTubeStreams.isOpen(videoId) && YouTubeAudioTracks.chosenId(videoId) == null) return null
    return PlayerMenuAction(
        MegaPlayerIcons.Outlined.GraphicEq,
        "Звуковая дорожка",
        value = YouTubeAudioTracks.current(videoId)?.title,
        opensMenu = true,
        onClick = onOpen,
    )
}

/** The voices of a YouTube video. The choice is for this video only, and [onChosen] opens the streams again. */
@Composable
internal fun AudioTrackOptions(
    videoId: String,
    onBack: (() -> Unit)? = null,
    onChosen: () -> Unit,
) {
    val tracks = YouTubeAudioTracks.tracks[videoId].orEmpty()
    OptionPage(
        title = "Звуковая дорожка",
        icon = MegaPlayerIcons.Outlined.GraphicEq,
        supportingText = "Только для этого видео",
        options = tracks.map { SheetChoice(it, it.title, it.kind.text) },
        selected = YouTubeAudioTracks.current(videoId),
        onBack = onBack,
    ) {
        YouTubeAudioTracks.choose(videoId, it)
        onChosen()
    }
}

private fun heightName(height: Int): String? =
    when (height) {
        2160 -> "4K"
        1440 -> "2K"
        1080 -> "Full HD"
        720 -> "HD"
        else -> null
    }

/** The chosen quality in a few letters. */
@Composable
internal fun qualityTitle(): String = YouTubeStreams.maxHeight(LocalContext.current)?.let { "${it}p" } ?: "Авто"

/** The sheet stays open, for the speed is chosen by ear. */
@Composable
internal fun SpeedOptions(
    speed: Float,
    onBack: (() -> Unit)? = null,
    onChange: (Float) -> Unit,
) = GroupSheetContent("Скорость", icon = MegaPlayerIcons.Outlined.Speed, onBack = onBack) {
    BigValue(speedText(speed))
    SheetSlider(
        title = "Точная скорость",
        valueText = speedText(speed),
        value = speed,
        range = MIN_SPEED..MAX_SPEED,
        steps = ((MAX_SPEED - MIN_SPEED) * SPEED_PARTS).roundToInt() - 1,
    ) {
        val rounded = (it * SPEED_PARTS).roundToInt() / SPEED_PARTS
        if (rounded != speed) onChange(rounded)
    }
    SheetChips(listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f).map { it to speedText(it) }, speed, onSelect = onChange)
}

private const val MIN_SPEED = 0.25f
private const val MAX_SPEED = 3f

/** The slider stops this many times between two whole numbers. */
private const val SPEED_PARTS = 20f

/** "1×", "1.25×": without the zeros nobody needs. */
internal fun speedText(speed: Float): String = String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.') + "×"

/** Zero turns the timer off, a negative number waits for the end of the video. */
@Composable
internal fun SleepOptions(
    label: String?,
    untilEnd: Boolean,
    onBack: (() -> Unit)? = null,
    onSet: (minutes: Int) -> Unit,
) = GroupSheetContent(
    title = "Таймер сна",
    icon = MegaPlayerIcons.Outlined.Bedtime,
    supportingText = "Видео остановится само",
    onBack = onBack,
) {
    if (label != null) BigValue(label.replaceFirstChar(Char::uppercase))
    SheetChips(
        listOf(15 to "15 минут", 30 to "30 минут", 45 to "45 минут", 60 to "1 час", -1 to "До конца видео"),
        selected = if (label != null && untilEnd) -1 else null,
        onSelect = onSet,
    )
    if (label != null) SheetButtons("Выключить таймер", onConfirm = { onSet(0) })
}

@Composable
private fun BigValue(text: String) =
    Text(
        text,
        style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
