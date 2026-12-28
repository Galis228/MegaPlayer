package com.megaplayer.shared.utils

import com.megaplayer.shared.BuildConfig

/** Nightlies and builds without a `SENTRY_DSN`, such as forks, never initialize Sentry or offer crash reporting. */
fun isCrashReportingAvailable(): Boolean = BuildConfig.SENTRY_DSN.isNotEmpty() && '+' !in BuildConfig.APP_VERSION
