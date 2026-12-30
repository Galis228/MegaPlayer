package com.megaplayer.shared.ui.captions

import android.view.accessibility.CaptioningManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.megaplayer.shared.settings.CaptionEdge

@Composable
internal actual fun systemCaptionLook(): CaptionLook? {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(CaptioningManager::class.java) } ?: return null
    var look by remember(manager) { mutableStateOf(manager.look()) }
    DisposableEffect(manager) {
        val listener =
            object : CaptioningManager.CaptioningChangeListener() {
                override fun onUserStyleChanged(userStyle: CaptioningManager.CaptionStyle) {
                    look = manager.look()
                }

                override fun onFontScaleChanged(fontScale: Float) {
                    look = manager.look()
                }
            }
        manager.addCaptioningChangeListener(listener)
        look = manager.look()
        onDispose { manager.removeCaptioningChangeListener(listener) }
    }
    return look
}

private fun CaptioningManager.look(): CaptionLook {
    val style = userStyle
    return CaptionLook(
        textColor = Color(style.foregroundColor),
        background = Color(style.backgroundColor),
        edge =
            when (style.edgeType) {
                CaptioningManager.CaptionStyle.EDGE_TYPE_OUTLINE -> CaptionEdge.OUTLINE

                CaptioningManager.CaptionStyle.EDGE_TYPE_DROP_SHADOW,
                CaptioningManager.CaptionStyle.EDGE_TYPE_RAISED,
                CaptioningManager.CaptionStyle.EDGE_TYPE_DEPRESSED,
                -> CaptionEdge.SHADOW

                else -> CaptionEdge.NONE
            },
        edgeColor = Color(style.edgeColor),
        font = style.typeface?.let(::FontFamily),
        bold = false,
        scale = fontScale,
    )
}
