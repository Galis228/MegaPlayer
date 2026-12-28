package com.megaplayer.shared.utils

import kotlin.time.Clock

object MegaPlayerClock {
    fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()
}
