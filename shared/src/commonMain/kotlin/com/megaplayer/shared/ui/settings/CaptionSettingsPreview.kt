package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.settings_captions_preview_line_1
import com.megaplayer.shared.generated.resources.settings_captions_preview_line_2
import com.megaplayer.shared.generated.resources.settings_captions_preview_off
import com.megaplayer.shared.generated.resources.settings_captions_preview_on
import com.megaplayer.shared.settings.CaptionPosition
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.captions.CaptionText
import com.megaplayer.shared.ui.captions.rememberCaptionLook
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** A frame with subtitles in the chosen look. */
@Composable
internal fun CaptionSettingsPreview(modifier: Modifier = Modifier) {
    val settings = Settings.shared
    var line by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_600)
            line = 1 - line
        }
    }
    val lines = sampleLines(settings.captionsPreferredLanguage)
    val top = settings.captionsPosition == CaptionPosition.TOP
    // The frame is smaller than a screen, so the distance is too.
    val offset = (10 + (settings.captionsOffsetDp - 24) * 0.6f).coerceAtLeast(2f).dp
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(max = 210.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black),
    ) {
        Canvas(Modifier.fillMaxSize()) { drawSampleScene() }
        PreviewPill(
            stringResource(
                if (settings.captionsDefaultOn) Res.string.settings_captions_preview_on else Res.string.settings_captions_preview_off,
            ),
            Modifier.align(if (top) Alignment.BottomStart else Alignment.TopStart).padding(8.dp),
        )
        CaptionText(
            lines[line],
            rememberCaptionLook(),
            baseSize = 14.sp,
            modifier =
                Modifier
                    .align(if (top) Alignment.TopCenter else Alignment.BottomCenter)
                    .padding(horizontal = 12.dp)
                    .padding(top = if (top) offset else 0.dp, bottom = if (top) 0.dp else offset),
        )
    }
}

/** Examples in the language itself; other languages get the one of the app. */
@Composable
private fun sampleLines(language: String): List<String> =
    when (language) {
        "ru" -> {
            listOf("Мы выехали ещё до рассвета,", "чтобы встретить солнце в горах.")
        }

        "uk" -> {
            listOf("Ми виїхали ще до світанку,", "щоб зустріти сонце в горах.")
        }

        "en" -> {
            listOf("We left before dawn", "to meet the sun in the mountains.")
        }

        "ja" -> {
            listOf("夜明け前に出発して", "山で朝日を迎えた。")
        }

        else -> {
            listOf(
                stringResource(Res.string.settings_captions_preview_line_1),
                stringResource(Res.string.settings_captions_preview_line_2),
            )
        }
    }
