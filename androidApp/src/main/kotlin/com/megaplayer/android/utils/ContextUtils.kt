package com.megaplayer.android.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import com.megaplayer.android.R

fun Context.startActivitySafely(intent: Intent): Boolean = launchActivitySafely { startActivity(intent) }

fun <I> ActivityResultLauncher<I>.launchSafely(
    context: Context,
    input: I,
    onUnavailable: () -> Unit = {},
) {
    if (!context.launchActivitySafely { launch(input) }) onUnavailable()
}

private inline fun Context.launchActivitySafely(launch: () -> Unit): Boolean {
    try {
        launch()
        return true
    } catch (_: ActivityNotFoundException) {
    } catch (_: SecurityException) {
    }
    Toast.makeText(this, R.string.external_activity_unavailable, Toast.LENGTH_LONG).show()
    return false
}
