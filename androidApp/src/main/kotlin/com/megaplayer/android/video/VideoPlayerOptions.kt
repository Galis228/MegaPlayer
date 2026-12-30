@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.video

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.MainActivity
import com.megaplayer.android.youtube.YouTubeAccount
import com.megaplayer.android.youtube.YouTubeCaption
import com.megaplayer.android.youtube.YouTubeCaptions
import com.megaplayer.android.youtube.YouTubeStreams
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.captions.CaptionText
import com.megaplayer.shared.ui.captions.rememberCaptionLook
import com.megaplayer.shared.ui.components.TextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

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

/** The subtitles to choose from in a sheet. */
@Composable
internal fun CaptionOptions(
    videoId: String,
    onChosen: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(videoId) { YouTubeCaptions.load(videoId) }
    val tracks = YouTubeCaptions.tracks[videoId]
    when {
        !tracks.isNullOrEmpty() -> {
            OptionList(
                title = "Субтитры",
                options = listOf("Выключены" to null) + tracks.map { it.title to it.id },
                selected = YouTubeCaptions.pick(tracks, YouTubeCaptions.choice(context, videoId))?.id,
                footer = { CaptionSettingsLink(onChosen) },
            ) { id ->
                YouTubeCaptions.choose(context, videoId, tracks.firstOrNull { it.id == id })
                onChosen()
            }
        }

        tracks != null -> {
            Text("У этого видео нет субтитров", Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            CaptionSettingsLink(onChosen)
        }

        YouTubeCaptions.failed[videoId] == true -> {
            TextButton(onClick = { YouTubeCaptions.load(videoId) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text("Не удалось загрузить субтитры. Повторить")
            }
        }

        else -> {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
        }
    }
}

/** Opens the look and the language of subtitles in the settings of the app. */
@Composable
internal fun CaptionSettingsLink(onOpen: () -> Unit) {
    val context = LocalContext.current
    TextButton(
        onClick = {
            onOpen()
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .setAction(MainActivity.ACTION_CAPTION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
        modifier = Modifier.padding(horizontal = 8.dp),
    ) { Text("Язык и вид субтитров…") }
}

@Composable
internal fun captionsTitle(videoId: String?): String {
    val choice = YouTubeCaptions.choice(LocalContext.current, videoId) ?: return "Выключены"
    val tracks = YouTubeCaptions.tracks[videoId] ?: return "Включены"
    return YouTubeCaptions.pick(tracks, choice)?.title ?: "Нет на этом языке"
}

/** The heights a YouTube video has. The chosen one is kept for all videos, and [onChosen] opens the streams again. */
@UnstableApi
@Composable
internal fun QualityOptions(
    videoId: String?,
    onChosen: () -> Unit,
) {
    val context = LocalContext.current
    val quality = YouTubeStreams.quality[videoId]
    val chosen = YouTubeStreams.maxHeight(context)
    val auto = if (chosen == null) quality?.current?.let { "Авто (сейчас ${it}p)" } else null
    OptionList(
        title = "Качество",
        options = listOf((auto ?: "Авто") to null) + quality?.available.orEmpty().map { "${it}p" to it },
        selected = chosen,
    ) {
        YouTubeStreams.setMaxHeight(context, it)
        onChosen()
    }
}

@Composable
internal fun SpeedOptions(
    speed: Float,
    onChosen: (Float) -> Unit,
) = OptionList(
    title = "Скорость",
    options = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f).map { "$it×" to it },
    selected = speed,
    onSelect = onChosen,
)
