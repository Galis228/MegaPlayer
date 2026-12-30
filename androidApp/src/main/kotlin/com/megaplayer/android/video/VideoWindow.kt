package com.megaplayer.android.video

import android.app.Activity
import android.app.PictureInPictureParams
import android.graphics.Rect
import android.os.Build
import android.util.Rational
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import kotlin.math.roundToInt
import android.provider.Settings as SystemSettings

/** What a video changes in the window that shows it. */
internal class VideoWindow(
    private val activity: Activity,
) {
    private val window = activity.window
    private val bars = WindowCompat.getInsetsController(window, window.decorView)

    val canEnterPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

    /** As the eye sees it, 0..1. */
    var brightness: Float
        get() {
            val value = window.attributes.screenBrightness
            if (value >= 0f) return perceivedBrightness(value)
            return runCatching {
                val system = SystemSettings.System.getInt(activity.contentResolver, SystemSettings.System.SCREEN_BRIGHTNESS)
                perceivedBrightness(windowBrightnessOfSystem(system))
            }.getOrDefault(0.5f)
        }
        set(value) {
            window.attributes = window.attributes.apply { screenBrightness = windowBrightness(value) }
        }

    /** Gives the brightness back to the system. */
    fun resetBrightness() {
        window.attributes =
            window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
    }

    fun hideBars() {
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
    }

    fun showBars() = bars.show(WindowInsetsCompat.Type.systemBars())

    /** For a dark page over an app that may be light. Returns what puts the icons back. */
    fun useLightIcons(): () -> Unit {
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        return {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }

    /** With [auto] the video goes into the small window by itself when the app is left. */
    fun updatePip(
        player: Player,
        auto: Boolean,
        source: Rect? = null,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { activity.setPictureInPictureParams(pipParams(player, auto, source)) }
        }
    }

    fun enterPip(
        player: Player,
        source: Rect? = null,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { activity.enterPictureInPictureMode(pipParams(player, auto = true, source)) }
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
    private fun pipParams(
        player: Player,
        auto: Boolean,
        source: Rect?,
    ): PictureInPictureParams {
        val size = player.videoSize
        val ratio =
            if (size.width > 0 && size.height > 0) {
                val ratio = Rational((size.width * size.pixelWidthHeightRatio).roundToInt(), size.height)
                // Android rejects ratios outside 1:2.39..2.39:1.
                when {
                    ratio.toFloat() > 2.39f -> Rational(239, 100)
                    ratio.toFloat() < 1 / 2.39f -> Rational(100, 239)
                    else -> ratio
                }
            } else {
                Rational(16, 9)
            }
        val builder = PictureInPictureParams.Builder().setAspectRatio(ratio).setSourceRectHint(source)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(auto)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }
}
