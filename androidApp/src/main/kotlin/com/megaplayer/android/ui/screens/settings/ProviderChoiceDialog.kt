@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.ui.screens.settings

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.import_action_start
import com.megaplayer.shared.generated.resources.menu_paste
import com.megaplayer.shared.generated.resources.or
import com.megaplayer.shared.ui.components.GroupSheet
import com.megaplayer.shared.ui.components.SheetButtons
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ProviderChoiceDialog(
    titleRes: StringResource,
    accountActionRes: StringResource,
    descriptionRes: StringResource,
    linkPromptRes: StringResource,
    linkHintRes: StringResource,
    input: TextFieldState,
    onConnect: () -> Unit,
    onImportLink: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    GroupSheet(
        onDismissRequest = onDismiss,
        title = stringResource(titleRes),
        icon = MegaPlayerIcons.Outlined.Download,
        supportingText = stringResource(descriptionRes),
    ) {
        SheetButtons(
            confirmText = stringResource(accountActionRes),
            onConfirm = {
                onDismiss()
                onConnect()
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f))
            Text(
                text = stringResource(Res.string.or),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
        }
        OutlinedTextField(
            state = input,
            label = { Text(stringResource(linkPromptRes)) },
            placeholder = { Text(stringResource(linkHintRes)) },
            trailingIcon = {
                TextButton(
                    onClick = {
                        val text =
                            clipboard
                                ?.primaryClip
                                ?.getItemAt(0)
                                ?.coerceToText(context)
                                ?.toString()
                        if (!text.isNullOrBlank()) input.setTextAndPlaceCursorAtEnd(text)
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.menu_paste))
                }
            },
            lineLimits = TextFieldLineLimits.SingleLine,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        )
        SheetButtons(
            confirmText = stringResource(Res.string.import_action_start),
            confirmEnabled = input.text.isNotBlank(),
            onConfirm = {
                val link = input.text.toString()
                onDismiss()
                onImportLink(link)
            },
        )
    }
}
