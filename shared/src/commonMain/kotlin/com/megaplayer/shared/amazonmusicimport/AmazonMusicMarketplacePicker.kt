@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.amazonmusicimport

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.amazon_music_marketplace
import com.megaplayer.shared.playlistimport.AmazonMusicPlaylistImporter
import com.megaplayer.shared.ui.components.GroupSheet
import com.megaplayer.shared.ui.components.SheetChoice
import com.megaplayer.shared.ui.components.SheetChoices
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun AmazonMusicMarketplacePicker(
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    GroupSheet(onDismiss, title = stringResource(Res.string.amazon_music_marketplace), icon = MegaPlayerIcons.Outlined.Language) {
        SheetChoices(
            options = AmazonMusicPlaylistImporter.marketplaceHosts.map { SheetChoice(it, it) },
            selected = null,
            onSelect = onSelect,
        )
    }
}
