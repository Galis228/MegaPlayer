@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.cancel
import com.megaplayer.shared.generated.resources.clear
import com.megaplayer.shared.generated.resources.lyrics_search_online_query
import com.megaplayer.shared.generated.resources.lyrics_song_artist
import com.megaplayer.shared.generated.resources.search
import com.megaplayer.shared.generated.resources.search_lyrics
import com.megaplayer.shared.generated.resources.search_online
import com.megaplayer.shared.generated.resources.song_title
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.Button
import com.megaplayer.shared.ui.components.FilledTonalButton
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.components.focusOutline
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.utils.verticalScrollWithDrag
import org.jetbrains.compose.resources.stringResource

@Composable
fun LyricsSearchDialog(
    initialTitle: String,
    initialArtist: String,
    onDismiss: () -> Unit,
    onSearch: (title: String, artist: String) -> Unit,
    onSearchOnline: ((query: String) -> Unit)? = null,
) {
    val title = remember(initialTitle) { TextFieldState(initialTitle) }
    val artist = remember(initialArtist) { TextFieldState(initialArtist) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val submitSearch = {
        if (title.text.isNotBlank()) {
            keyboardController?.hide()
            onSearch(
                title.text.toString().trim(),
                artist.text.toString().trim(),
            )
        }
    }
    val onlineQuery =
        onSearchOnline?.let {
            stringResource(
                Res.string.lyrics_search_online_query,
                artist.text.toString().trim(),
                title.text.toString().trim(),
            ).trim()
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(MegaPlayerIcons.Default.Search, contentDescription = null) },
        title = { Text(stringResource(Res.string.search_lyrics)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScrollWithDrag(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LyricsSearchTextField(
                    state = title,
                    label = stringResource(Res.string.song_title),
                    onSearch = submitSearch,
                )
                LyricsSearchTextField(
                    state = artist,
                    label = stringResource(Res.string.lyrics_song_artist),
                    onSearch = submitSearch,
                )
            }
        },
        confirmButton = {
            if (onSearchOnline != null && onlineQuery != null) {
                FilledTonalButton(
                    onClick = {
                        keyboardController?.hide()
                        onSearchOnline(onlineQuery)
                    },
                    enabled = title.text.isNotBlank(),
                ) { Text(stringResource(Res.string.search_online)) }
            }
            Button(onClick = submitSearch, enabled = title.text.isNotBlank()) { Text(stringResource(Res.string.search)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun LyricsSearchTextField(
    state: TextFieldState,
    label: String,
    onSearch: () -> Unit,
) {
    OutlinedTextField(
        state = state,
        label = { Text(label) },
        trailingIcon = {
            IconButton(onClick = state::clearText, shapes = IconButtonDefaults.shapes()) {
                Icon(MegaPlayerIcons.Default.Clear, stringResource(Res.string.clear))
            }
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { onSearch() },
        modifier =
            Modifier
                .fillMaxWidth()
                .focusOutline(),
    )
}
