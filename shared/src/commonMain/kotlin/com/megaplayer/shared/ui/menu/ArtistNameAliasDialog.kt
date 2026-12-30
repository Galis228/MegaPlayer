@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.menu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.artist_name
import com.megaplayer.shared.generated.resources.cancel
import com.megaplayer.shared.generated.resources.clear_artist_alias
import com.megaplayer.shared.generated.resources.edit_artist
import com.megaplayer.shared.generated.resources.save
import com.megaplayer.shared.model.ArtistItem
import com.megaplayer.shared.settings.ArtistNameAliases
import com.megaplayer.shared.settings.displayTitle
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.TextButton
import org.jetbrains.compose.resources.stringResource

@Composable
fun ArtistNameAliasDialog(
    artist: ArtistItem,
    onDismiss: () -> Unit,
) {
    val name = remember(artist.id) { TextFieldState(artist.displayTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.edit_artist)) },
        text = {
            Column {
                OutlinedTextField(
                    state = name,
                    label = { Text(stringResource(Res.string.artist_name)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                TextButton(
                    onClick = {
                        ArtistNameAliases.clear(artist.id, artist.channelId, artist.title)
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.clear_artist_alias)) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.text.isNotBlank(),
                onClick = {
                    ArtistNameAliases.set(artist.id, artist.channelId, artist.displayTitle, name.text.toString().trim())
                    onDismiss()
                },
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(Res.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) } },
    )
}
