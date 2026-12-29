/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.android.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.megaplayer.android.extensions.findActivity
import com.megaplayer.android.utils.isAndroidTv
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.LocalIsTv
import com.megaplayer.shared.ui.components.FocusOutlineProvider
import com.megaplayer.shared.ui.components.PressFeedbackProvider
import com.megaplayer.shared.ui.haptics.MegaPlayerHapticsProvider
import com.megaplayer.shared.ui.theme.DefaultThemeColor
import com.megaplayer.shared.ui.theme.LocalPlayerDarkThemeColorScheme
import com.megaplayer.shared.ui.theme.MegaPlayerShapes
import com.megaplayer.shared.ui.theme.ThemeColorExtractor
import com.megaplayer.shared.ui.theme.animateColorScheme
import com.megaplayer.shared.ui.theme.orIfIllegible
import com.megaplayer.shared.ui.theme.pureBlack
import com.megaplayer.shared.ui.theme.rememberAppMotionScheme
import com.megaplayer.shared.ui.theme.rememberDynamicColorScheme
import com.megaplayer.shared.ui.theme.shouldUseSystemDynamicColors
import com.megaplayer.shared.ui.theme.themeColorScheme
import timber.log.Timber

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MegaPlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    pureBlack: Boolean = false,
    themeColor: Color = DefaultThemeColor,
    themeColorFromArtwork: Boolean = false,
    dynamicColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    /** Replaces the chosen colours, for a part of the app with a look of its own. */
    fixedColorScheme: ColorScheme? = null,
    /** Colours the app like the phone. The player still takes [themeColor], which follows the cover. */
    wallpaperColors: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    SystemBarIconContrast(darkTheme)
    val isTv = remember(context) { context.isAndroidTv() }

    val baseColorScheme = rememberAppColorScheme(darkTheme, themeColor, themeColorFromArtwork, dynamicColor)
    val playerDarkColorScheme =
        if (darkTheme) baseColorScheme else rememberAppColorScheme(true, themeColor, themeColorFromArtwork, dynamicColor)

    val appColorScheme =
        if (wallpaperColors && !dynamicColor) rememberAppColorScheme(darkTheme, themeColor, false, true) else baseColorScheme
    val colorScheme =
        remember(appColorScheme, fixedColorScheme, pureBlack, darkTheme) {
            if (fixedColorScheme != null) {
                fixedColorScheme
            } else if (darkTheme && pureBlack) {
                appColorScheme.pureBlack()
            } else {
                appColorScheme
            }
        }

    val motionScheme = rememberAppMotionScheme()
    val animatedColorScheme = animateColorScheme(colorScheme, motionScheme)
    val animatedPlayerColorScheme = animateColorScheme(playerDarkColorScheme, motionScheme)
    val background = colorScheme.surface.toArgb()
    DisposableEffect(context, background) {
        context.findActivity()?.window?.setBackgroundDrawable(background.toDrawable())
        onDispose { }
    }

    CompositionLocalProvider(LocalPlayerDarkThemeColorScheme provides animatedPlayerColorScheme) {
        MaterialExpressiveTheme(
            colorScheme = animatedColorScheme,
            typography = getAppTypography(),
            shapes = MegaPlayerShapes,
            motionScheme = motionScheme,
        ) {
            CompositionLocalProvider(LocalIsTv provides isTv) {
                MegaPlayerHapticsProvider {
                    PressFeedbackProvider { FocusOutlineProvider(enabled = isTv, content = content) }
                }
            }
        }
    }
}

@Composable
private fun rememberAppColorScheme(
    darkTheme: Boolean,
    themeColor: Color,
    themeColorFromArtwork: Boolean,
    dynamicColor: Boolean,
): ColorScheme {
    val context = LocalContext.current
    val contrast = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) rememberSystemContrast(context) else 0f
    if (!dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return rememberDynamicColorScheme(themeColor, darkTheme, themeColorFromArtwork, contrast)
    }
    val paletteStyle = Settings.shared.themePaletteStyle
    val configuration = LocalConfiguration.current
    val wallpaperSeed = colorResource(android.R.color.system_accent1_500)
    return remember(context, configuration, darkTheme, contrast, paletteStyle, wallpaperSeed) {
        val generated = { themeColorScheme(wallpaperSeed, darkTheme, paletteStyle, contrast.toDouble()) }
        if (shouldUseSystemDynamicColors(paletteStyle, wallpaperSeed)) {
            systemDynamicColorScheme(context, darkTheme).orIfIllegible(darkTheme) {
                Timber.w("System dynamic colors are illegible on %s; generating from the wallpaper seed", Build.MANUFACTURER)
                generated()
            }
        } else {
            generated()
        }
    }
}

/** Kept out of [MegaPlayerTheme], because opening the player or an artist changes these values and would recompose the whole app. */
@Composable
private fun SystemBarIconContrast(darkTheme: Boolean) {
    val context = LocalContext.current
    val view = LocalView.current
    val lightStatusBars = SystemBarAppearance.playerLightStatusBars ?: (!darkTheme && SystemBarAppearance.imageOwners == 0)
    SideEffect {
        context.findActivity()?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightStatusBars
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun rememberSystemContrast(context: Context): Float {
    val modeManager = remember(context) { context.getSystemService(UiModeManager::class.java) }
    var contrast by remember(modeManager) { mutableFloatStateOf(modeManager.contrast) }
    DisposableEffect(modeManager) {
        val listener = UiModeManager.ContrastChangeListener { contrast = it }
        modeManager.addContrastChangeListener(context.mainExecutor, listener)
        contrast = modeManager.contrast
        onDispose { modeManager.removeContrastChangeListener(listener) }
    }
    return contrast
}

fun Bitmap.extractThemeColor(): Color = ThemeColorExtractor().extractSeedColor(this)

internal object SystemBarAppearance {
    var imageOwners by mutableIntStateOf(0)
    var playerLightStatusBars by mutableStateOf<Boolean?>(null)
}

/** Light icons in the status bar while something dark reaches under it, whatever the theme. */
@Composable
internal fun DarkStatusBarEffect() {
    LifecycleResumeEffect(Unit) {
        SystemBarAppearance.imageOwners++
        onPauseOrDispose { SystemBarAppearance.imageOwners-- }
    }
}
