package com.megaplayer.android.youtube

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** Which half of the app is open: music or YouTube. Remembered between launches. */
object YouTubeSection {
    private const val PREFS = "youtube_settings"
    private const val SELECTED = "section_selected"

    private var loaded = false
    private var state by mutableStateOf(false)

    fun isSelected(context: Context): Boolean {
        if (!loaded) {
            loaded = true
            state = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SELECTED, false)
        }
        return state
    }

    fun select(
        context: Context,
        youTube: Boolean,
    ) {
        loaded = true
        state = youTube
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(SELECTED, youTube) }
    }
}
