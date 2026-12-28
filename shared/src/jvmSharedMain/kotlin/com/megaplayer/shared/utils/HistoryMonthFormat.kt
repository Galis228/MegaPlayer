package com.megaplayer.shared.utils

import com.megaplayer.shared.db.historyYearMonthPattern
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatHistoryMonth(
    playedAt: Long,
    locale: Locale = Locale.getDefault(),
): String =
    DateTimeFormatter
        .ofPattern(historyYearMonthPattern(locale), locale)
        .format(Instant.ofEpochMilli(playedAt).atZone(ZoneId.systemDefault()))
