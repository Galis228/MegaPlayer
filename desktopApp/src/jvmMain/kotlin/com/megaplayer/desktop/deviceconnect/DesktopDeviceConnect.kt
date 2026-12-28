package com.megaplayer.desktop.deviceconnect

import com.megaplayer.desktop.state.playback.ListenTogetherState
import com.megaplayer.shared.deviceconnect.DeviceConnectDeviceType
import com.megaplayer.shared.deviceconnect.DeviceConnectManager

object DesktopDeviceConnect {
    val manager: DeviceConnectManager =
        DeviceConnectManager(localDeviceType = DeviceConnectDeviceType.DESKTOP).also {
            it.remote.transferBlocked = { ListenTogetherState.listenTogetherManager.hasActiveOrPendingRoom }
        }
}
