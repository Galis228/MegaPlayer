package com.megaplayer.shared.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.ui.components.images.AsyncImage
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.metrolist.innertubex.models.response.AccountsListResponse

@Composable
fun AccountPickerList(
    accounts: List<AccountsListResponse.Account>,
    selectedAccount: AccountsListResponse.Account?,
    onAccountSelected: (AccountsListResponse.Account) -> Unit,
    modifier: Modifier = Modifier,
) {
    SheetChoices(
        options =
            accounts.map { account ->
                SheetChoice(
                    value = account,
                    title = account.displayName,
                    description = listOfNotNull(account.channelHandle, account.byline).joinToString(" · ").ifEmpty { null },
                    leading = { AccountPickerAvatar(account.thumbnailUrl) },
                )
            },
        selected = selectedAccount,
        modifier = modifier,
        onSelect = onAccountSelected,
    )
}

@Composable
private fun AccountPickerAvatar(url: String?) {
    if (url != null) {
        AsyncImage(url = url, modifier = Modifier.size(40.dp).clip(CircleShape), shape = CircleShape)
    } else {
        Icon(MegaPlayerIcons.Outlined.AccountCircle, contentDescription = null, modifier = Modifier.size(40.dp))
    }
}
