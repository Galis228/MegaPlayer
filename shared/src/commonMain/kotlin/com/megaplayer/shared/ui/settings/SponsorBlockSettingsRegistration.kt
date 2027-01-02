@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.byValue
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.playback.sponsorblock.MAX_SPONSOR_BLOCK_NOTICE_SECONDS
import com.megaplayer.shared.playback.sponsorblock.MAX_SPONSOR_BLOCK_SHORTEST_SECONDS
import com.megaplayer.shared.playback.sponsorblock.SPONSOR_BLOCK_SERVER
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockContributor
import com.megaplayer.shared.playback.sponsorblock.applySponsorBlockConfig
import com.megaplayer.shared.playback.sponsorblock.chosenSponsorBlockCategories
import com.megaplayer.shared.playback.sponsorblock.exportSponsorBlockConfig
import com.megaplayer.shared.playback.sponsorblock.hexColor
import com.megaplayer.shared.playback.sponsorblock.isSponsorBlockUserId
import com.megaplayer.shared.playback.sponsorblock.normalizeSponsorBlockServer
import com.megaplayer.shared.playback.sponsorblock.parseHexColor
import com.megaplayer.shared.playback.sponsorblock.parseSponsorBlockConfig
import com.megaplayer.shared.playback.sponsorblock.saveSponsorBlockBehaviors
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockBehaviors
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockBehaviorsFor
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockCategoryIds
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockColors
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockKindIds
import com.megaplayer.shared.playback.sponsorblock.withSponsorBlockColor
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockBehavior
import com.megaplayer.shared.ui.components.GroupSheet
import com.megaplayer.shared.ui.components.PopupVisibility
import com.megaplayer.shared.ui.components.SheetCard
import com.megaplayer.shared.ui.components.SheetChoice
import com.megaplayer.shared.ui.components.SheetChoices
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.utils.setText
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val offeredColors =
    listOf(0x1FC46A, 0xE8D33C, 0xFF9A3C, 0xFF4D4D, 0xFF1684, 0xD56BFF, 0x8A6CFF, 0x3C8CFF, 0x00C9D6, 0xFFFFFF)

/** Parts of YouTube videos and podcasts that viewers have marked: what to do with them and how to mark more. */
@Composable
internal fun SettingsUiRegistryBuilder.registerSponsorBlockSettings(
    @Suppress("UNUSED_PARAMETER") host: SharedSettingsHost,
) {
    val settings = Settings.shared
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var confirmsIdExport by remember { mutableStateOf(false) }

    fun copySettings(withUserId: Boolean) {
        scope.launch { clipboard.setText(exportSponsorBlockConfig(settings, withUserId)) }
    }

    page(
        id = SettingsPageId.SPONSOR_BLOCK,
        title = stringResource(Res.string.settings_sponsorblock_group),
        subtitle = stringResource(Res.string.settings_sponsorblock_subtitle),
        icon = MegaPlayerIcons.Outlined.FastForward,
        tone = SettingsTone.GREEN,
        searchTerms = listOf("SponsorBlock", "ReVanced"),
        preview = { modifier -> SponsorBlockPreview(modifier) },
    ) {
        val inVideos = settings.youtubeSponsorBlock
        val behaviors = sponsorBlockBehaviors(settings.sponsorBlockActions)
        group("sponsorBlockVideos", "YouTube") {
            switch(
                id = "youtubeSponsorBlock",
                title = stringResource(Res.string.settings_sponsorblock_videos),
                checked = inVideos,
            ) { settings.youtubeSponsorBlock = it }
            switch(
                id = "sponsorBlockShowOnBar",
                title = stringResource(Res.string.settings_sponsorblock_bar),
                checked = settings.sponsorBlockShowOnBar,
                enabled = inVideos,
            ) { settings.sponsorBlockShowOnBar = it }
            switch(
                id = "sponsorBlockShowRealLength",
                title = stringResource(Res.string.settings_sponsorblock_real_length),
                description = stringResource(Res.string.settings_sponsorblock_real_length_desc),
                checked = settings.sponsorBlockShowRealLength,
                enabled = inVideos,
            ) { settings.sponsorBlockShowRealLength = it }
        }
        group(
            "sponsorBlockKinds",
            stringResource(Res.string.settings_sponsorblock_kinds),
            description = stringResource(Res.string.settings_sponsorblock_kinds_hint),
        ) {
            sponsorBlockKindIds.forEach { category ->
                custom(
                    id = "sponsorBlockKind_$category",
                    title = sponsorBlockLabel(category),
                    description = stringResource(sponsorBlockDescription(category)),
                    enabled = inVideos,
                ) { onSettingValueChanged ->
                    SponsorBlockKind(category, behaviors.getValue(category), inVideos, onSettingValueChanged)
                }
            }
        }
        group("sponsorBlockButton", stringResource(Res.string.settings_sponsorblock_button_group)) {
            val offers = inVideos && behaviors.values.any { it == SponsorBlockBehavior.BUTTON || it == SponsorBlockBehavior.ONCE }
            val skips = inVideos && behaviors.values.any { it == SponsorBlockBehavior.ALWAYS || it == SponsorBlockBehavior.ONCE }
            switch(
                id = "sponsorBlockSmallButton",
                title = stringResource(Res.string.settings_sponsorblock_small_button),
                checked = settings.sponsorBlockSmallButton,
                enabled = offers,
            ) { settings.sponsorBlockSmallButton = it }
            secondsSlider(
                id = "sponsorBlockButtonSeconds",
                title = stringResource(Res.string.settings_sponsorblock_button_seconds),
                description = stringResource(Res.string.settings_sponsorblock_button_seconds_desc),
                zero = stringResource(Res.string.settings_sponsorblock_button_never),
                seconds = settings.sponsorBlockButtonSeconds,
                usual = settings.defaultValue(settings::sponsorBlockButtonSeconds),
                max = MAX_SPONSOR_BLOCK_NOTICE_SECONDS,
                enabled = offers,
            ) { settings.sponsorBlockButtonSeconds = it }
            secondsSlider(
                id = "sponsorBlockUndoSeconds",
                title = stringResource(Res.string.settings_sponsorblock_undo),
                zero = stringResource(Res.string.settings_sponsorblock_undo_never),
                seconds = settings.sponsorBlockUndoSeconds,
                usual = settings.defaultValue(settings::sponsorBlockUndoSeconds),
                max = MAX_SPONSOR_BLOCK_NOTICE_SECONDS,
                enabled = skips,
            ) { settings.sponsorBlockUndoSeconds = it }
            secondsSlider(
                id = "sponsorBlockShortestSeconds",
                title = stringResource(Res.string.settings_sponsorblock_shortest),
                zero = stringResource(Res.string.settings_sponsorblock_shortest_any),
                seconds = settings.sponsorBlockShortestSeconds,
                usual = settings.defaultValue(settings::sponsorBlockShortestSeconds),
                max = MAX_SPONSOR_BLOCK_SHORTEST_SECONDS,
                enabled = offers || skips,
            ) { settings.sponsorBlockShortestSeconds = it }
        }
        group("sponsorBlockPodcasts", stringResource(Res.string.settings_sponsorblock_podcasts_group)) {
            switch(
                id = "sponsorBlockEnabled",
                title = stringResource(Res.string.settings_sponsorblock_podcasts),
                description = stringResource(Res.string.sponsorblock_podcasts_description),
                checked = settings.sponsorBlockEnabled,
            ) { settings.sponsorBlockEnabled = it }
            custom(
                id = "sponsorBlockPodcastCategories",
                title = stringResource(Res.string.settings_sponsorblock_categories),
                enabled = settings.sponsorBlockEnabled,
            ) { onSettingValueChanged -> PodcastCategories(settings.sponsorBlockEnabled, onSettingValueChanged) }
        }
        group("sponsorBlockContribute", stringResource(Res.string.settings_sponsorblock_contribute_group)) {
            switch(
                id = "sponsorBlockContribute",
                title = stringResource(Res.string.settings_sponsorblock_contribute),
                description = stringResource(Res.string.settings_sponsorblock_contribute_desc),
                checked = settings.sponsorBlockContribute,
                enabled = inVideos,
            ) { settings.sponsorBlockContribute = it }
            if (inVideos && settings.sponsorBlockContribute) {
                custom(
                    id = "sponsorBlockServerStats",
                    title = stringResource(Res.string.settings_sponsorblock_server_stats),
                ) { ServerStats() }
            }
        }
        group("sponsorBlockStats", stringResource(Res.string.settings_sponsorblock_stats_group)) {
            val minutes = (settings.sponsorBlockSavedMs / 60_000).toInt()
            custom("sponsorBlockSkippedCount", stringResource(Res.string.settings_sponsorblock_stats_count)) {
                TapRow(
                    title = stringResource(Res.string.settings_sponsorblock_stats_count),
                    value = settings.sponsorBlockSkippedCount.toString(),
                )
            }
            custom("sponsorBlockSavedMs", stringResource(Res.string.settings_sponsorblock_stats_time)) {
                TapRow(
                    title = stringResource(Res.string.settings_sponsorblock_stats_time),
                    value =
                        if (minutes >= 60) {
                            stringResource(Res.string.statistics_duration_hours_minutes, minutes / 60, minutes % 60)
                        } else {
                            stringResource(Res.string.statistics_duration_minutes, minutes)
                        },
                )
            }
            action(
                id = "sponsorBlockStatsReset",
                title = stringResource(Res.string.settings_sponsorblock_stats_reset),
                confirmationMessage = stringResource(Res.string.settings_sponsorblock_stats_reset_confirm),
                enabled = settings.sponsorBlockSkippedCount > 0 || settings.sponsorBlockSavedMs > 0,
            ) {
                settings.sponsorBlockSkippedCount = 0
                settings.sponsorBlockSavedMs = 0
            }
        }
        group("sponsorBlockAdvanced", stringResource(Res.string.settings_sponsorblock_advanced_group)) {
            val serverError = stringResource(Res.string.settings_sponsorblock_server_error)
            val importError = stringResource(Res.string.settings_sponsorblock_import_error)
            text(
                id = "sponsorBlockServer",
                title = stringResource(Res.string.settings_sponsorblock_server),
                description = settings.sponsorBlockServer,
                value = settings.sponsorBlockServer,
                placeholder = SPONSOR_BLOCK_SERVER,
                textError = { if (normalizeSponsorBlockServer(it) == null) serverError else null },
            ) { text -> normalizeSponsorBlockServer(text)?.let { settings.sponsorBlockServer = it } }
            if (settings.sponsorBlockServer != SPONSOR_BLOCK_SERVER) {
                action(
                    id = "sponsorBlockServerReset",
                    title = stringResource(Res.string.settings_sponsorblock_server_reset),
                ) { settings.sponsorBlockServer = SPONSOR_BLOCK_SERVER }
            }
            text(
                id = "sponsorBlockUserId",
                title = stringResource(Res.string.settings_sponsorblock_user_id),
                description = stringResource(Res.string.settings_sponsorblock_user_id_desc),
                value = settings.sponsorBlockUserId,
                enabled = !settings.credentialsPending,
                secret = true,
                // The dialog shows no message for a secret; it only does not take a wrong one.
                textError = { text -> "".takeIf { text.isNotBlank() && !isSponsorBlockUserId(text.trim()) } },
            ) { settings.sponsorBlockUserId = it.trim() }
            action(
                id = "sponsorBlockExport",
                title = stringResource(Res.string.settings_sponsorblock_export),
                description = stringResource(Res.string.settings_sponsorblock_export_desc),
            ) { copySettings(withUserId = false) }
            if (isSponsorBlockUserId(settings.sponsorBlockUserId)) {
                action(
                    id = "sponsorBlockExportWithId",
                    title = stringResource(Res.string.settings_sponsorblock_export_id),
                ) { confirmsIdExport = true }
            }
            text(
                id = "sponsorBlockImport",
                title = stringResource(Res.string.settings_sponsorblock_import),
                description = stringResource(Res.string.settings_sponsorblock_import_desc),
                value = "",
                multiline = true,
                textError = { if (parseSponsorBlockConfig(it) == null) importError else null },
            ) { text -> parseSponsorBlockConfig(text)?.let(settings::applySponsorBlockConfig) }
        }
    }

    PopupVisibility(confirmsIdExport) {
        SettingsConfirmDialog(
            title = stringResource(Res.string.settings_sponsorblock_export_id),
            message = stringResource(Res.string.settings_sponsorblock_export_id_confirm),
            confirmLabel = stringResource(Res.string.copy),
            onConfirm = { copySettings(withUserId = true) },
            onDismiss = { confirmsIdExport = false },
            icon = MegaPlayerIcons.Outlined.Key,
        )
    }
}

@Composable
private fun SettingsGroupRegistryBuilder.secondsSlider(
    id: String,
    title: String,
    zero: String,
    seconds: Int,
    usual: Int,
    max: Int,
    enabled: Boolean,
    description: String? = null,
    onSeconds: (Int) -> Unit,
) = inlineSlider(
    id = id,
    title = title,
    description = description,
    valueLabel = if (seconds > 0) stringResource(Res.string.settings_seconds_short, seconds.toString()) else zero,
    value = seconds.coerceIn(0, max).toFloat(),
    defaultValue = usual.toFloat(),
    range = 0f..max.toFloat(),
    steps = max - 1,
    enabled = enabled,
) { onSeconds(it.roundToInt()) }

/** A row of this page, to press or only to read. */
@Composable
private fun TapRow(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    value: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (onClick == null) {
                        Modifier.semantics(mergeDescendants = true) {}
                    } else {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    },
                ).heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            description?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        value?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
private fun ColorDot(
    color: Color,
    modifier: Modifier = Modifier,
) = Box(modifier.size(24.dp).background(color, CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))

/** One kind of marks: its color, name and action. A press opens the choice. */
@Composable
private fun SponsorBlockKind(
    category: String,
    behavior: SponsorBlockBehavior,
    enabled: Boolean,
    onSettingValueChanged: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    TapRow(
        title = sponsorBlockLabel(category),
        description = stringResource(behavior.label),
        leading = { ColorDot(sponsorBlockColor(category)) },
        onClick = { open = true }.takeIf { enabled },
    )
    PopupVisibility(open) {
        SponsorBlockKindSheet(category, behavior, onSettingValueChanged) { open = false }
    }
}

@Composable
private fun SponsorBlockKindSheet(
    category: String,
    behavior: SponsorBlockBehavior,
    onSettingValueChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val settings = Settings.shared
    GroupSheet(
        onDismissRequest = onDismiss,
        title = sponsorBlockLabel(category),
        supportingText = stringResource(sponsorBlockDescription(category)),
        leading = { ColorDot(sponsorBlockColor(category), Modifier.size(40.dp)) },
    ) {
        SheetChoices(
            options =
                sponsorBlockBehaviorsFor(category).map {
                    SheetChoice(
                        value = it,
                        title = stringResource(it.label),
                        description =
                            if (it == SponsorBlockBehavior.ONCE) {
                                stringResource(Res.string.settings_sponsorblock_behavior_once_desc)
                            } else {
                                null
                            },
                    )
                },
            selected = behavior,
        ) {
            settings.sponsorBlockActions = saveSponsorBlockBehaviors(sponsorBlockBehaviors() + (category to it))
            onSettingValueChanged()
        }
        SheetCard {
            ColorChoice(
                rgb = sponsorBlockColors().getValue(category),
                usual = sponsorBlockColors("").getValue(category),
            ) {
                settings.sponsorBlockColors = withSponsorBlockColor(settings.sponsorBlockColors, category, it)
                onSettingValueChanged()
            }
        }
    }
}

@Composable
private fun ColorChoice(
    rgb: Int,
    usual: Int,
    onColor: (Int) -> Unit,
) {
    val hex = rememberTextFieldState(hexColor(rgb))
    val current by rememberUpdatedState(rgb)
    val choose by rememberUpdatedState(onColor)
    LaunchedEffect(hex) {
        snapshotFlow { hex.text.toString() }.collect { text -> parseHexColor(text)?.takeIf { it != current }?.let { choose(it) } }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.settings_sponsorblock_color),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        SettingsResetButton(enabled = rgb != usual) { hex.setTextAndPlaceCursorAtEnd(hexColor(usual)) }
    }
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (listOf(usual) + (offeredColors - usual)).forEach { offered ->
            val color = Color(0xFF000000.toInt() or offered)
            val label = stringResource(Res.string.settings_sponsorblock_color_item, "#" + hexColor(offered))
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .selectable(offered == rgb, role = Role.RadioButton) { hex.setTextAndPlaceCursorAtEnd(hexColor(offered)) }
                        .semantics { contentDescription = label }
                        .padding(5.dp)
                        .background(color, CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
            ) {
                if (offered == rgb) {
                    Icon(
                        MegaPlayerIcons.Filled.Check,
                        contentDescription = null,
                        tint = if (color.luminance() > 0.4f) Color.Black else Color.White,
                    )
                }
            }
        }
    }
    OutlinedTextField(
        state = hex,
        inputTransformation =
            InputTransformation.byValue { _, proposed ->
                proposed
                    .filter { it.digitToIntOrNull(16) != null }
                    .take(6)
                    .toString()
                    .uppercase()
            },
        label = { Text(stringResource(Res.string.settings_color_hex)) },
        prefix = { Text("#") },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

@Composable
private fun PodcastCategories(
    enabled: Boolean,
    onSettingValueChanged: () -> Unit,
) {
    val settings = Settings.shared
    val chosen = chosenSponsorBlockCategories(settings.sponsorBlockPodcastCategories)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(Res.string.settings_sponsorblock_categories), style = MaterialTheme.typography.bodyLarge)
        SettingsToggleChips(
            choices = sponsorBlockCategoryIds.map { SettingsChoice(it, sponsorBlockLabel(it)) },
            selectedIds = chosen,
            enabled = enabled,
        ) { category, wanted ->
            val now = if (wanted) chosen + category else chosen - category
            settings.sponsorBlockPodcastCategories = sponsorBlockCategoryIds.filter { it in now }.joinToString(",")
            onSettingValueChanged()
        }
    }
}

/** What the server knows about the marks of the user. Asked for only by a press. */
@Composable
private fun ServerStats() {
    val settings = Settings.shared
    val scope = rememberCoroutineScope()
    val nothing = stringResource(Res.string.settings_sponsorblock_server_stats_none)
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    val known = result
    val userId = settings.sponsorBlockUserId
    TapRow(
        title = stringResource(Res.string.settings_sponsorblock_server_stats),
        description =
            when {
                !isSponsorBlockUserId(userId) -> {
                    nothing
                }

                loading -> {
                    stringResource(Res.string.loading)
                }

                failed -> {
                    stringResource(Res.string.settings_sponsorblock_server_stats_failed)
                }

                known != null -> {
                    stringResource(Res.string.settings_sponsorblock_server_stats_result, known.first, known.second, known.third)
                }

                else -> {
                    stringResource(Res.string.settings_sponsorblock_server_stats_ask)
                }
            },
        onClick =
            {
                loading = true
                scope.launch {
                    val stats = SponsorBlockContributor.shared.stats(userId)
                    result = stats?.let { Triple(it.segments.toString(), it.views.toString(), it.minutesSaved.roundToInt().toString()) }
                    failed = stats == null
                    loading = false
                }
                Unit
            }.takeIf { !loading && isSponsorBlockUserId(userId) },
    )
}

private val SponsorBlockBehavior.label: StringResource
    get() =
        when (this) {
            SponsorBlockBehavior.ALWAYS -> Res.string.settings_sponsorblock_behavior_always
            SponsorBlockBehavior.ONCE -> Res.string.settings_sponsorblock_behavior_once
            SponsorBlockBehavior.BUTTON -> Res.string.settings_sponsorblock_behavior_button
            SponsorBlockBehavior.MARK -> Res.string.settings_sponsorblock_behavior_mark
            SponsorBlockBehavior.OFF -> Res.string.settings_sponsorblock_behavior_off
        }

@Composable
internal fun sponsorBlockLabel(category: String): String =
    stringResource(
        when (category) {
            "sponsor" -> Res.string.settings_sponsorblock_sponsor
            "selfpromo" -> Res.string.settings_sponsorblock_selfpromo
            "interaction" -> Res.string.settings_sponsorblock_interaction
            "intro" -> Res.string.settings_sponsorblock_intro
            "outro" -> Res.string.settings_sponsorblock_outro
            "preview" -> Res.string.settings_sponsorblock_preview
            "hook" -> Res.string.settings_sponsorblock_hook
            "filler" -> Res.string.settings_sponsorblock_filler
            "music_offtopic" -> Res.string.settings_sponsorblock_music_offtopic
            else -> Res.string.settings_sponsorblock_poi_highlight
        },
    )

private fun sponsorBlockDescription(category: String): StringResource =
    when (category) {
        "sponsor" -> Res.string.settings_sponsorblock_sponsor_desc
        "selfpromo" -> Res.string.settings_sponsorblock_selfpromo_desc
        "interaction" -> Res.string.settings_sponsorblock_interaction_desc
        "intro" -> Res.string.settings_sponsorblock_intro_desc
        "outro" -> Res.string.settings_sponsorblock_outro_desc
        "preview" -> Res.string.settings_sponsorblock_preview_desc
        "hook" -> Res.string.settings_sponsorblock_hook_desc
        "filler" -> Res.string.settings_sponsorblock_filler_desc
        "music_offtopic" -> Res.string.settings_sponsorblock_music_offtopic_desc
        else -> Res.string.settings_sponsorblock_poi_highlight_desc
    }
