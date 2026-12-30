/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.api.lyrics.AiModelCatalog
import com.megaplayer.shared.api.lyrics.AiModelInfo
import com.megaplayer.shared.api.lyrics.AiProviderGroup
import com.megaplayer.shared.api.lyrics.AiProviderPreset
import com.megaplayer.shared.api.lyrics.AiProviderPresets
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.ui.components.GroupSheetContent
import com.megaplayer.shared.ui.components.ModalBottomSheet
import com.megaplayer.shared.ui.components.SheetChoice
import com.megaplayer.shared.ui.components.SheetChoiceRow
import com.megaplayer.shared.ui.components.SheetIcon
import com.megaplayer.shared.ui.components.SheetLabel
import com.megaplayer.shared.ui.components.SheetTitle
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.components.rememberWholeSheetState
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.menu.ExpressiveSelectionMenu
import com.megaplayer.shared.ui.navigation.navigationPopupSource
import com.megaplayer.shared.ui.utils.DragScrollableColumn
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
internal fun AiPickerRow(
    title: String,
    value: String,
    description: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .alpha(if (enabled) 1f else 0.38f)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            description?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(MegaPlayerIcons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AiModelRow(
    title: String,
    description: String?,
    selected: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    SheetChoiceRow(
        option = SheetChoice(title, title, description),
        chosen = selected,
        index = index,
        count = count,
        modifier = Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick),
    ) { RadioButton(selected = selected, onClick = null) }
}

@Composable
internal fun AiProviderPicker(
    selected: AiProviderPreset,
    onSelected: (AiProviderPreset) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.navigationPopupSource()) {
        AiPickerRow(
            stringResource(Res.string.ai_provider),
            lyricsAiProviderLabel(selected.id),
            description = stringResource(Res.string.settings_translation_provider_summary),
        ) { open = true }
        ExpressiveSelectionMenu(
            expanded = open,
            onDismissRequest = { open = false },
            title = stringResource(Res.string.ai_provider),
            icon = MegaPlayerIcons.Outlined.Translate,
            options = AiProviderPresets.all,
            selectedOption = selected,
            optionLabel = { lyricsAiProviderLabel(it.id) },
            optionSupportingText = { preset ->
                stringResource(
                    when (preset.group) {
                        AiProviderGroup.GATEWAY -> Res.string.ai_provider_group_gateways
                        AiProviderGroup.DIRECT -> Res.string.ai_provider_group_direct
                        AiProviderGroup.CUSTOM -> Res.string.ai_provider_group_custom
                        AiProviderGroup.SERVICE -> Res.string.ai_provider_group_services
                    },
                )
            },
            onOptionSelected = onSelected,
        )
    }
}

private sealed interface ModelsState {
    data object Loading : ModelsState

    data object Failed : ModelsState

    data class Loaded(
        val models: List<AiModelInfo>,
    ) : ModelsState
}

@Composable
internal fun AiModelPicker(
    title: String,
    description: String? = null,
    preset: AiProviderPreset,
    model: String,
    apiKey: String,
    baseUrl: String,
    allowBlank: Boolean,
    enabled: Boolean = true,
    freeOnly: Boolean = false,
    onSelected: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val blankLabel = stringResource(Res.string.ai_model_same_as_translation)
    AiPickerRow(
        title,
        model.ifBlank { if (allowBlank) blankLabel else stringResource(Res.string.ai_provider_default) },
        description = description,
        enabled = enabled,
    ) {
        if (enabled) open = true
    }
    if (!open) return
    val catalog = remember { KoinPlatform.getKoin().get<AiModelCatalog>() }
    var reload by remember { mutableIntStateOf(0) }
    var showAll by remember { mutableStateOf(false) }
    val query = remember { TextFieldState() }
    val state by produceState<ModelsState>(ModelsState.Loading, preset.id, apiKey, baseUrl, reload) {
        value = ModelsState.Loading
        value = catalog.models(preset, apiKey, baseUrl, refresh = reload > 0).fold({ ModelsState.Loaded(it) }, { ModelsState.Failed })
    }
    val pick = { id: String ->
        open = false
        onSelected(id)
    }
    ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberWholeSheetState()) {
        GroupSheetContent(title = null, scrolls = false) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SheetTitle(title, Modifier.weight(1f), leading = { SheetIcon(MegaPlayerIcons.Outlined.Translate) })
                IconButton({ reload++ }, shapes = IconButtonDefaults.shapes()) {
                    Icon(MegaPlayerIcons.Outlined.Refresh, stringResource(Res.string.refresh))
                }
            }
            OutlinedTextField(
                state = query,
                label = { Text(stringResource(Res.string.ai_model_search)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            DragScrollableColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (allowBlank && query.text.isBlank()) {
                    item(key = "blank") {
                        AiModelRow(blankLabel, null, model.isBlank(), 0, 1) { pick("") }
                    }
                }
                val typed = query.text.toString().trim()
                val models = (state as? ModelsState.Loaded)?.models.orEmpty()
                if (!freeOnly && typed.isNotEmpty() && models.none { it.id == typed }) {
                    item(key = "custom") {
                        AiModelRow("${stringResource(Res.string.ai_model_custom_id)}: $typed", null, false, 0, 1) { pick(typed) }
                    }
                }
                when (val current = state) {
                    ModelsState.Loading -> {
                        items(5) { AiModelSkeleton() }
                    }

                    ModelsState.Failed -> {
                        item(key = "failed") {
                            Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
                                Text(
                                    stringResource(
                                        if (apiKey.isBlank() &&
                                            !preset.publicModelList
                                        ) {
                                            Res.string.ai_model_api_key_needed
                                        } else {
                                            Res.string.ai_model_load_failed
                                        },
                                    ),
                                    color = MaterialTheme.colorScheme.error,
                                )
                                TextButton({ reload++ }, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.retry)) }
                            }
                        }
                    }

                    is ModelsState.Loaded -> {
                        val shown =
                            current.models
                                .filter { model -> !freeOnly || preset.allowsFreeModel(model) }
                                .filter {
                                    typed.isEmpty() ||
                                        it.id.contains(
                                            typed,
                                            true,
                                        ) || it.name.contains(typed, true)
                                }
                        val (recommended, others) = shown.partition { preset.curatedModel(it.id) != null }
                        if (shown.isEmpty() && typed.isNotEmpty()) {
                            item(key = "empty") {
                                Text(
                                    stringResource(Res.string.ai_model_none_found),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                )
                            }
                        }
                        if (recommended.isNotEmpty()) {
                            item(key = "recommended") {
                                SheetLabel(stringResource(Res.string.ai_model_recommended))
                            }
                        }
                        itemsIndexed(recommended, key = { _, info -> info.id }) { index, info ->
                            AiModelRow(info.name, aiModelDetails(info, catalog, preset), info.id == model, index, recommended.size) {
                                pick(info.id)
                            }
                        }
                        // Search, and a model picked from the full list, must stay visible.
                        val othersVisible = showAll || typed.isNotEmpty() || recommended.isEmpty() || others.any { it.id == model }
                        if (others.isNotEmpty() && !othersVisible) {
                            item(key = "showAll") {
                                TextButton(
                                    onClick = { showAll = true },
                                    shapes = ButtonDefaults.shapes(),
                                ) { Text(stringResource(Res.string.ai_model_show_all)) }
                            }
                        }
                        if (others.isNotEmpty() && othersVisible) {
                            if (recommended.isNotEmpty()) {
                                item(key = "others") {
                                    SheetLabel(stringResource(Res.string.ai_model_others))
                                }
                            }
                            itemsIndexed(others, key = { _, info -> info.id }) { index, info ->
                                AiModelRow(info.name, aiModelDetails(info, catalog, preset), info.id == model, index, others.size) {
                                    pick(info.id)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiModelSkeleton() {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val shape = MaterialTheme.shapes.small
        Box(
            Modifier
                .fillMaxWidth(0.6f)
                .height(16.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Box(
            Modifier
                .fillMaxWidth(0.4f)
                .height(12.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
    }
}

/** The model's id, and its price and speed on a line below. */
@Composable
private fun aiModelDetails(
    info: AiModelInfo,
    catalog: AiModelCatalog,
    preset: AiProviderPreset,
): String {
    val speed by produceState<Double?>(null, info.id) { if (preset.id == "OpenRouter") value = catalog.throughput(info.id) }
    val price =
        when {
            info.free -> {
                stringResource(Res.string.ai_model_free)
            }

            info.inputUsdPerMTok != null && info.outputUsdPerMTok != null -> {
                stringResource(Res.string.ai_model_price, formatUsd(info.inputUsdPerMTok), formatUsd(info.outputUsdPerMTok))
            }

            else -> {
                null
            }
        }
    val tps = speed?.let { stringResource(Res.string.ai_model_speed, it.roundToInt().toString()) }
    return listOfNotNull(
        info.id.takeIf { it != info.name },
        listOfNotNull(price, tps).joinToString(" · ").takeIf { it.isNotEmpty() },
    ).joinToString("\n")
}

internal fun formatUsd(value: Double): String {
    val digits = if (value >= 1.0) 2 else 3
    val scale = 10.0.pow(digits).roundToLong()
    val scaled = (value * scale).roundToLong()
    return "\$${scaled / scale}.${(scaled % scale).toString().padStart(digits, '0')}"
}
