package com.megaplayer.shared.settings

import androidx.compose.ui.text.intl.Locale
import com.megaplayer.shared.state.GlobalYouTube

internal fun resolveAppLanguageTag(
    configuredLanguage: String,
    systemLanguageTags: List<String>,
): String {
    val selectedLanguage = configuredLanguage.trim()
    val requested =
        if (selectedLanguage.isBlank() || selectedLanguage.equals(GlobalYouTube.SYSTEM, ignoreCase = true)) {
            systemLanguageTags.firstOrNull().orEmpty()
        } else {
            selectedLanguage
        }
    return requested
        .trim()
        .replace('_', '-')
        .takeIf(String::isNotBlank)
        ?.let { Locale(canonicalAppLanguageTag(it)).toLanguageTag() }
        .orEmpty()
}
