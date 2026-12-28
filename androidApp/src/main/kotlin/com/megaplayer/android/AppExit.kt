package com.megaplayer.android

import android.app.Activity
import com.megaplayer.android.utils.isAndroidTv
import com.megaplayer.shared.settings.Settings

internal fun Activity.exitApp() {
    if (isAndroidTv() && Settings.shared.stopMusicOnTaskClear) {
        // TV has no recents gesture; a confirmed root Back exit removes the task instead.
        finishAndRemoveTask()
    } else {
        finish()
    }
}
