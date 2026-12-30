@file:OptIn(ExperimentalMaterial3Api::class)

package com.megaplayer.shared.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.choose_cover_image
import com.megaplayer.shared.generated.resources.edit_playlist_cover
import com.megaplayer.shared.generated.resources.edit_playlist_cover_note
import com.megaplayer.shared.generated.resources.playlist_cover_local
import com.megaplayer.shared.generated.resources.playlist_cover_local_description
import com.megaplayer.shared.generated.resources.playlist_cover_update_failed
import com.megaplayer.shared.generated.resources.playlist_cover_youtube
import com.megaplayer.shared.generated.resources.remove_custom_image
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlaylistCoverMethodDialog(
    onDismiss: () -> Unit,
    onSelect: (uploadToYouTube: Boolean) -> Unit,
) {
    GroupSheet(onDismiss, title = stringResource(Res.string.edit_playlist_cover), icon = MegaPlayerIcons.Outlined.Image) {
        PlayerMenuActionGroup(
            listOf(
                PlayerMenuAction(
                    MegaPlayerIcons.Outlined.Image,
                    stringResource(Res.string.playlist_cover_local),
                    description = stringResource(Res.string.playlist_cover_local_description),
                ) { onSelect(false) },
                PlayerMenuAction(MegaPlayerIcons.Outlined.Sync, stringResource(Res.string.playlist_cover_youtube)) { onSelect(true) },
            ),
        )
        Text(
            stringResource(Res.string.edit_playlist_cover_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
fun CollectionCoverDialog(
    hasCover: Boolean,
    busy: Boolean,
    failed: Boolean,
    onChoose: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    GroupSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.edit_playlist_cover),
        icon = MegaPlayerIcons.Outlined.Image,
        sheetState = rememberWholeSheetState { !busy || it != SheetValue.Hidden },
    ) {
        PlayerMenuActionGroup(
            listOfNotNull(
                PlayerMenuAction(
                    MegaPlayerIcons.Outlined.Image,
                    stringResource(Res.string.choose_cover_image),
                    enabled = !busy,
                    onClick = onChoose,
                ),
                PlayerMenuAction(
                    MegaPlayerIcons.Outlined.Delete,
                    stringResource(Res.string.remove_custom_image),
                    enabled = !busy,
                    destructive = true,
                    onClick = onRemove,
                ).takeIf { hasCover },
            ),
        )
        if (failed) {
            Text(
                stringResource(Res.string.playlist_cover_update_failed),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
