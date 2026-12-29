package com.megaplayer.shared

import android.app.Application
import com.megaplayer.shared.youtube.playback.AndroidContextProvider

/** Gives shared code the application context that the app assigns at startup. */
class TestApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AndroidContextProvider.applicationContext = this
    }
}
