package com.megaplayer.shared.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.file_size_unit_byte
import com.megaplayer.shared.generated.resources.file_size_unit_gigabyte
import com.megaplayer.shared.generated.resources.file_size_unit_kilobyte
import com.megaplayer.shared.generated.resources.file_size_unit_megabyte
import com.megaplayer.shared.generated.resources.file_size_unit_terabyte
import com.megaplayer.shared.utils.FileSizeUnits
import com.megaplayer.shared.utils.formatFileSize
import org.jetbrains.compose.resources.stringResource

@Composable
fun rememberFileSizeFormatter(): (Long) -> String {
    val units =
        FileSizeUnits(
            byte = stringResource(Res.string.file_size_unit_byte),
            kilobyte = stringResource(Res.string.file_size_unit_kilobyte),
            megabyte = stringResource(Res.string.file_size_unit_megabyte),
            gigabyte = stringResource(Res.string.file_size_unit_gigabyte),
            terabyte = stringResource(Res.string.file_size_unit_terabyte),
        )
    return remember(units) { { bytes -> formatFileSize(bytes, units) } }
}
