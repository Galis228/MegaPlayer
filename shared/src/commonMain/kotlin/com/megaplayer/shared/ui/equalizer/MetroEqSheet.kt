package com.megaplayer.shared.ui.equalizer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.equalizer
import com.megaplayer.shared.generated.resources.playback_speed
import com.megaplayer.shared.generated.resources.tempo_and_pitch
import com.megaplayer.shared.ui.components.ModalBottomSheet
import com.megaplayer.shared.ui.components.PlayerMenuActionGroup
import com.megaplayer.shared.ui.components.SheetBackButton
import com.megaplayer.shared.ui.components.SheetCloseButton
import com.megaplayer.shared.ui.components.SheetHeader
import com.megaplayer.shared.ui.components.rememberModalSheetState
import com.megaplayer.shared.ui.components.rememberSheetBack
import com.megaplayer.shared.ui.menu.tempoPitchMenuAction
import com.megaplayer.shared.ui.navigation.PredictiveNavigationContent
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MetroEqSheet(
    onDismiss: () -> Unit,
    varispeed: Boolean,
    rememberProfilePicker: (@Composable (onPicked: (fileName: String, content: String) -> Unit) -> () -> Unit)? = null,
    isAudioProcessingAvailable: Boolean = true,
    initialAutoEqSearch: Boolean = false,
    onBack: (() -> Unit)? = null,
    tempoPitchContent: @Composable (onBack: () -> Unit) -> Unit,
) {
    var showTempoPitch by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalSheetState(enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val back = rememberSheetBack(sheetState, onBack)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        PredictiveNavigationContent(
            targetState = showTempoPitch,
            previousState = false,
            backEnabled = showTempoPitch,
            onBack = { showTempoPitch = false },
            isPop = !showTempoPitch,
            modifier = Modifier.heightIn(max = 800.dp).fillMaxHeight(0.9f),
        ) { tempoPitch ->
            // The handler of the content above already takes the gesture on the tempo page.
            val leave: (() -> Unit)? = if (tempoPitch) ({ showTempoPitch = false }) else back
            Column(Modifier.fillMaxSize()) {
                SheetHeader(
                    title =
                        stringResource(
                            if (tempoPitch) {
                                if (varispeed) Res.string.playback_speed else Res.string.tempo_and_pitch
                            } else {
                                Res.string.equalizer
                            },
                        ),
                    modifier = Modifier.padding(start = if (leave != null) 4.dp else 16.dp, end = 16.dp),
                    navigationIcon =
                        leave?.let { { SheetBackButton(it, handlesBack = !showTempoPitch) } },
                    actions = { SheetCloseButton(onClick = onDismiss) },
                )
                if (tempoPitch) {
                    Box(Modifier.weight(1f).padding(16.dp)) {
                        tempoPitchContent { showTempoPitch = false }
                    }
                } else {
                    Box(Modifier.weight(1f)) {
                        MetroEqScreen(
                            rememberProfilePicker = rememberProfilePicker,
                            isAudioProcessingAvailable = isAudioProcessingAvailable,
                            initialAutoEqSearch = initialAutoEqSearch,
                        )
                    }
                    Box(Modifier.padding(16.dp)) {
                        PlayerMenuActionGroup(
                            actions = listOf(tempoPitchMenuAction(varispeed) { showTempoPitch = true }),
                        )
                    }
                }
            }
        }
    }
}
