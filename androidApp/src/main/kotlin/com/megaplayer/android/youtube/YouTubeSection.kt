package com.megaplayer.android.youtube

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.StartSection
import com.megaplayer.shared.settings.YouTubeStartTab
import com.megaplayer.shared.ui.navigation.Screen
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow

/** The parts of the app chosen with the switch on top. */
enum class AppSection(
    val title: String,
) {
    Music("Музыка"),
    YouTube("YouTube"),
    Shorts("Shorts"),
}

/** The parts offered on top. A short video tapped in a list still opens without the switch for it. */
internal fun visibleSections(): List<AppSection> =
    if (Settings.shared.youtubeHideShortsSection) AppSection.entries - AppSection.Shorts else AppSection.entries

/** The tab a part of the app opens with. */
internal val AppSection.startTab: Screen
    get() =
        when (Settings.shared.youtubeStartTab.takeIf { this == AppSection.YouTube }) {
            YouTubeStartTab.SUBSCRIPTIONS -> Screen.YouTubeSubscriptions
            YouTubeStartTab.YOU -> Screen.YouTubeYou
            else -> Screen.Home
        }

/** Which part of the app is open. Remembered between launches. */
object YouTubeSection {
    private const val PREFS = "youtube_settings"
    private const val SECTION = "section"

    /** Version 1.0.4 knew only music and YouTube. */
    private const val OLD_SELECTED = "section_selected"

    private var loaded = false
    private var state by mutableStateOf(AppSection.Music)

    /** The short video the Shorts section has to start with, when one was tapped elsewhere. */
    var startShort by mutableStateOf<YouTubeShort?>(null)

    /** A tab of the YouTube menu tapped again: its list goes back to the start. */
    val scrollToTop = MutableSharedFlow<Screen>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun current(context: Context): AppSection {
        if (!loaded) {
            loaded = true
            val prefs = prefs(context)
            val last =
                prefs.getString(SECTION, null)?.let { saved -> AppSection.entries.firstOrNull { it.name == saved } }
                    ?: if (prefs.getBoolean(OLD_SELECTED, false)) AppSection.YouTube else AppSection.Music
            state = firstSection(Settings.shared.startSection, last, Settings.shared.youtubeHideShortsSection)
        }
        return state
    }

    internal fun firstSection(
        start: StartSection,
        last: AppSection,
        shortsHidden: Boolean,
    ): AppSection {
        val section =
            when (start) {
                StartSection.LAST -> last
                StartSection.MUSIC -> AppSection.Music
                StartSection.YOUTUBE -> AppSection.YouTube
                StartSection.SHORTS -> AppSection.Shorts
            }
        return if (section == AppSection.Shorts && shortsHidden) AppSection.YouTube else section
    }

    fun select(
        context: Context,
        section: AppSection,
    ) {
        loaded = true
        state = section
        prefs(context).edit {
            putString(SECTION, section.name)
            remove(OLD_SELECTED)
        }
    }
}
