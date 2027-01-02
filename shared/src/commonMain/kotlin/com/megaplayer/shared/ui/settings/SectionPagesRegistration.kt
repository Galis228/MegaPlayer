@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Short sections whose settings are registered with the features they belong to; [settingsSectionLayouts] brings them here. */
@Composable
internal fun SettingsUiRegistryBuilder.registerSectionPages() {
    @Composable
    fun section(
        id: SettingsPageId,
        title: StringResource,
        subtitle: StringResource,
        icon: ImageVector,
        tone: SettingsTone,
    ) = page(id = id, title = stringResource(title), subtitle = stringResource(subtitle), icon = icon, tone = tone) {}

    section(
        SettingsPageId.QUEUE,
        Res.string.settings_section_queue,
        Res.string.settings_summary_queue,
        MegaPlayerIcons.AutoMirrored.Filled.QueueMusic,
        SettingsTone.PURPLE,
    )
    section(
        SettingsPageId.SHORTS,
        Res.string.settings_section_shorts,
        Res.string.settings_summary_shorts,
        MegaPlayerIcons.Outlined.Bolt,
        SettingsTone.ORANGE,
    )
    section(
        SettingsPageId.HISTORY,
        Res.string.settings_section_history,
        Res.string.settings_summary_history,
        MegaPlayerIcons.Outlined.History,
        SettingsTone.CYAN,
    )
    section(
        SettingsPageId.BACKUP,
        Res.string.settings_section_backup,
        Res.string.settings_summary_backup,
        MegaPlayerIcons.Outlined.SettingsBackupRestore,
        SettingsTone.CYAN,
    )
}
