package com.megaplayer.android.ui.menu

import androidx.compose.runtime.Composable
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.model.YTItem
import com.megaplayer.shared.ui.menu.SpeedDialToggle
import org.koin.compose.koinInject
import com.megaplayer.shared.ui.menu.rememberSpeedDialToggle as rememberSharedSpeedDialToggle

@Composable
internal fun rememberSpeedDialToggle(item: YTItem): SpeedDialToggle = rememberSharedSpeedDialToggle(item, koinInject<MusicDatabase>())
