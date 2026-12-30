@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.explicit
import com.megaplayer.shared.generated.resources.show_less
import com.megaplayer.shared.generated.resources.show_more
import com.megaplayer.shared.ui.components.AutoPlaylistThumbnail
import com.megaplayer.shared.ui.components.ExpandableText
import com.megaplayer.shared.ui.components.MenuBottomSheet
import com.megaplayer.shared.ui.components.ModalSheetState
import com.megaplayer.shared.ui.components.PlayerMenuActionGroup
import com.megaplayer.shared.ui.components.PlayerMenuPrimaryActions
import com.megaplayer.shared.ui.components.images.AsyncImage
import com.megaplayer.shared.ui.components.isAutoPlaylistIcon
import com.megaplayer.shared.ui.components.playbackMarquee
import com.megaplayer.shared.ui.components.rememberModalSheetState
import com.megaplayer.shared.ui.components.squareArtworkSlot
import com.megaplayer.shared.ui.icons.SongStatusIcons
import com.megaplayer.shared.ui.utils.artistArtworkShape
import org.jetbrains.compose.resources.stringResource

/** A media item's menu in a modal bottom sheet. */
@Composable
fun MediaMenuSheet(
    model: MediaMenuModel,
    onDismiss: () -> Unit,
    sheetState: ModalSheetState = rememberModalSheetState(),
) {
    MenuBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        MediaMenuSheetContent(model)
    }
}

@Composable
fun MediaMenuSheetContent(model: MediaMenuModel) {
    ExpressiveMediaMenuHeader(
        title = model.title,
        subtitle = model.subtitle,
        subtitleLinks = model.subtitleLinks,
        thumbnail = model.thumbnail,
        thumbnailAspectRatio = model.thumbnailAspectRatio,
        fallbackIcon = model.fallbackIcon,
        isExplicit = model.isExplicit,
        artistId = model.artistId,
        modifier = Modifier.padding(top = 12.dp),
    )
    model.description?.takeIf(String::isNotBlank)?.let { description ->
        ExpandableText(
            text = description,
            showMoreText = stringResource(Res.string.show_more),
            showLessText = stringResource(Res.string.show_less),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }
    // More than four tiles cannot fit their labels on a phone. What leads to another menu has its place in the list anyway.
    val buttons = model.headerActions.sortedByDescending { it.prominent } + model.primaryActions
    val tiles =
        if (buttons.size > MAX_SHEET_TILES) buttons.sortedBy { it.opensMenu }.take(MAX_SHEET_TILES) else buttons
    if (tiles.isEmpty()) {
        Spacer(Modifier.height(12.dp))
    }
    PlayerMenuPrimaryActions(
        actions = tiles,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
    (listOf(buttons - tiles.toSet()) + model.actionGroups).filter { it.isNotEmpty() }.forEach { actions ->
        PlayerMenuActionGroup(actions = actions, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
    }
}

private const val MAX_SHEET_TILES = 4

@Composable
fun ExpressiveMediaMenuHeader(
    title: String,
    subtitle: String?,
    thumbnail: String?,
    modifier: Modifier = Modifier,
    thumbnailAspectRatio: Float = 1f,
    fallbackIcon: ImageVector? = null,
    isExplicit: Boolean = false,
    artistId: String? = null,
    subtitleLinks: AnnotatedString? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (thumbnail.isAutoPlaylistIcon()) {
            AutoPlaylistThumbnail(thumbnail, Modifier.size(64.dp), RoundedCornerShape(14.dp))
        } else if (thumbnail != null) {
            AsyncImage(
                url = thumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .squareArtworkSlot(if (artistId != null) 80.dp else 64.dp, thumbnailAspectRatio)
                        .clip(if (artistId != null) artistArtworkShape(artistId) else RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop,
            )
        } else if (fallbackIcon != null) {
            Box(
                modifier =
                    Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isExplicit && subtitle.isNullOrBlank()) {
                    MediaMenuExplicitBadge()
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = title,
                    style = if (artistId != null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .weight(
                                1f,
                                fill = false,
                            ).playbackMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
                )
            }
            subtitle?.takeIf { it.isNotBlank() }?.let {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isExplicit) {
                        MediaMenuExplicitBadge()
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = subtitleLinks ?: AnnotatedString(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .weight(1f, fill = false)
                                .then(
                                    if (subtitleLinks == null) {
                                        Modifier.playbackMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                    } else {
                                        Modifier
                                    },
                                ),
                    )
                }
            }
        }
    }
}

@Composable
internal fun MediaMenuExplicitBadge() {
    Icon(
        imageVector = SongStatusIcons.Explicit,
        contentDescription = stringResource(Res.string.explicit),
        tint = Color.Unspecified,
        modifier = Modifier.size(16.dp),
    )
}
