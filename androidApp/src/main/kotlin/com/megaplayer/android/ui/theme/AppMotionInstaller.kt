package com.megaplayer.android.ui.theme

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import com.megaplayer.shared.ui.theme.AppMotionDurationScale
import com.megaplayer.shared.ui.theme.SystemMotion

/** Has to run before the first window. A recomposer keeps the scale it was created with. */
@OptIn(InternalComposeUiApi::class)
internal fun installAppMotion(context: Context) {
    val resolver = context.contentResolver
    SystemMotion.durationScale = resolver.animatorScale()
    resolver.registerContentObserver(
        Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
        false,
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                SystemMotion.durationScale = resolver.animatorScale()
            }
        },
    )
    WindowRecomposerPolicy.setFactory { view -> view.createLifecycleAwareWindowRecomposer(AppMotionDurationScale) }
}

private fun ContentResolver.animatorScale() = Settings.Global.getFloat(this, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
