
package com.megaplayer.shared.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.megaplayer.shared.generated.resources.cancel
import kotlinx.coroutines.Job
import kotlin.concurrent.Volatile

class PendingCollectionPlayState {
    @Volatile
    private var job: Job? = null

    fun cancel() {
        val current = job
        job = null
        current?.cancel()
    }

    fun track(launched: Job?) {
        cancel()
        if (launched != null && !launched.isCompleted) {
            job = launched
            launched.invokeOnCompletion {
                if (job === launched) job = null
            }
        }
    }
}

@Composable
fun rememberPendingCollectionPlayState(key: Any?): PendingCollectionPlayState =
    remember(key) { PendingCollectionPlayState() }.also { state ->
        DisposableEffect(state) {
            onDispose { state.cancel() }
        }
    }
