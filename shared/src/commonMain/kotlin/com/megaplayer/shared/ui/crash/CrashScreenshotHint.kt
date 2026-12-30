package com.megaplayer.shared.ui.crash

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.crash_close
import com.megaplayer.shared.generated.resources.crash_copy_logs
import com.megaplayer.shared.generated.resources.crash_screenshot_description
import com.megaplayer.shared.generated.resources.crash_screenshot_title
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.PopupVisibility
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CrashScreenshotHint(
    onCopy: (() -> Unit)?,
    onShare: (() -> Unit)?,
    shareLabel: String,
) {
    var visible by remember { mutableStateOf(false) }
    ObserveCrashScreenshots { visible = true }
    CrashScreenshotDialog(visible, onDismiss = { visible = false }, onCopy, onShare, shareLabel)
}

@Composable
private fun CrashScreenshotDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onCopy: (() -> Unit)?,
    onShare: (() -> Unit)?,
    shareLabel: String,
) {
    PopupVisibility(visible) {
        AlertDialog(
            onDismissRequest = onDismiss,
            icon = { Icon(MegaPlayerIcons.Outlined.Image, contentDescription = null) },
            title = { Text(stringResource(Res.string.crash_screenshot_title)) },
            text = { Text(stringResource(Res.string.crash_screenshot_description)) },
            confirmButton = {
                if (onCopy != null) {
                    TextButton(onClick = {
                        onDismiss()
                        onCopy()
                    }) { Text(stringResource(Res.string.crash_copy_logs)) }
                }
                if (onShare != null) {
                    TextButton(onClick = {
                        onDismiss()
                        onShare()
                    }) { Text(shareLabel) }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.crash_close)) }
            },
        )
    }
}

@Composable
internal expect fun ObserveCrashScreenshots(onScreenshot: () -> Unit)
