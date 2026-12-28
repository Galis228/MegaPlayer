package com.megaplayer.android.utils

import com.megaplayer.android.BuildConfig
import com.megaplayer.shared.utils.isCrashReportingAvailable

/** The FOSS flavor ships without the Sentry SDK, so it never offers crash reporting. */
internal fun isAndroidCrashReportingAvailable(): Boolean = BuildConfig.FLAVOR != "foss" && isCrashReportingAvailable()
