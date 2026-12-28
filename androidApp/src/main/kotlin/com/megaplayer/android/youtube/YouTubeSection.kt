package com.megaplayer.android.youtube

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.megaplayer.shared.ui.navigation.Screen
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow

/** The parts of the app chosen with the switch on top. */
enum class AppSection(
    val title: String,
    /** Its videos take the whole screen, so the small players make way for them. */
    val immersive: Boolean = false,
) {
    Music("Музыка"),
    YouTube("YouTube"),
    Shorts("Shorts", immersive = true),
    TikTok("TikTok", immersive = true),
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

    /** The address the TikTok section has to open, when a link to it was tapped elsewhere. */
    var startTikTok by mutableStateOf<String?>(null)

    /** A tab of the YouTube menu tapped again: its list goes back to the start. */
    val scrollToTop = MutableSharedFlow<Screen>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun current(context: Context): AppSection {
        if (!loaded) {
            loaded = true
            val prefs = prefs(context)
            state = prefs.getString(SECTION, null)?.let { saved -> AppSection.entries.firstOrNull { it.name == saved } }
                ?: if (prefs.getBoolean(OLD_SELECTED, false)) AppSection.YouTube else AppSection.Music
        }
        return state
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
