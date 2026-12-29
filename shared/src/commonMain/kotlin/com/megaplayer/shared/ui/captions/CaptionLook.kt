package com.megaplayer.shared.ui.captions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.caveat
import com.megaplayer.shared.settings.CaptionEdge
import com.megaplayer.shared.settings.CaptionFont
import com.megaplayer.shared.settings.Settings
import org.jetbrains.compose.resources.Font

/** How subtitles look. The players and the example in the settings all draw this one. */
@Immutable
data class CaptionLook(
    val textColor: Color,
    val background: Color,
    val edge: CaptionEdge,
    val edgeColor: Color,
    /** Null keeps the font of the app. */
    val font: FontFamily?,
    val bold: Boolean,
    val scale: Float,
)

/** The look chosen in the settings of Android; null where it cannot be read. Follows its changes. */
@Composable
internal expect fun systemCaptionLook(): CaptionLook?

@Composable
fun rememberCaptionLook(): CaptionLook {
    val settings = Settings.shared
    if (settings.captionsUseSystemStyle) systemCaptionLook()?.let { return it }
    val text = Color(settings.captionsTextColor.toInt())
    return CaptionLook(
        textColor = text,
        background =
            Color(
                settings.captionsBackgroundColor.toInt(),
            ).copy(alpha = settings.captionsBackgroundOpacity.coerceIn(0, 100) / 100f),
        edge = settings.captionsEdge,
        edgeColor = if (text.luminance() > 0.2f) Color.Black else Color.White,
        font = captionFont(settings.captionsFont),
        bold = settings.captionsBold,
        scale = settings.captionsTextScale.coerceIn(0.5f, 2f),
    )
}

@Composable
private fun captionFont(font: CaptionFont): FontFamily? =
    when (font) {
        CaptionFont.APP -> null

        CaptionFont.SANS -> FontFamily.SansSerif

        CaptionFont.SERIF -> FontFamily.Serif

        CaptionFont.MONO -> FontFamily.Monospace

        // The handwriting that comes with Android has no Cyrillic letters.
        CaptionFont.CASUAL -> FontFamily(Font(Res.font.caveat))
    }

/** Subtitles on a video. [baseSize] is the size at 100 %, which depends on how large the picture is. */
@Composable
fun CaptionText(
    text: String,
    look: CaptionLook,
    baseSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val size = baseSize * look.scale
    val base = LocalTextStyle.current
    val pixel = with(LocalDensity.current) { size.toPx() }
    val style =
        base.copy(
            color = look.textColor,
            fontSize = size,
            lineHeight = size * 1.3f,
            fontFamily = look.font ?: base.fontFamily,
            fontWeight = if (look.bold) FontWeight.Bold else base.fontWeight,
            textAlign = TextAlign.Center,
            shadow =
                if (look.edge == CaptionEdge.SHADOW) Shadow(look.edgeColor, Offset(0f, pixel * 0.08f), pixel * 0.2f) else null,
        )
    Box(
        modifier
            .widthIn(max = 640.dp)
            .background(look.background, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        if (look.edge == CaptionEdge.OUTLINE) {
            Text(
                text,
                style = style.copy(color = look.edgeColor, drawStyle = Stroke(width = pixel * 0.16f, join = StrokeJoin.Round)),
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        Text(text, style = style)
    }
}
