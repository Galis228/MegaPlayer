/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.shared.ui.settings

import androidx.compose.runtime.Composable
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.settings_home_section_dynamic
import com.megaplayer.shared.generated.resources.settings_home_section_items
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.screens.HomeShelfBuilder
import com.megaplayer.shared.ui.screens.homeContentText
import com.megaplayer.shared.viewmodels.HomeViewModel.HomeUiState
import org.jetbrains.compose.resources.stringResource

@Composable
fun settingsHomeSections(state: HomeUiState): List<SettingsHomeSection> =
    HomeShelfBuilder.build(state, homeContentText(), includeHidden = true).map { section ->
        SettingsHomeSection(
            id = section.key,
            preferenceKey = section.visibilityKey,
            title = section.title,
            description =
                if (section.items.isNotEmpty()) {
                    stringResource(Res.string.settings_home_section_items, section.items.size)
                } else {
                    stringResource(Res.string.settings_home_section_dynamic)
                },
            visible = Settings.shared.shouldShowHomeSection(section.visibilityKey, section.title, section.legacyVisibilityKey),
        )
    }
