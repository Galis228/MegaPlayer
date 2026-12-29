package com.megaplayer.shared.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.megaplayer.shared.cast.CastError
import com.megaplayer.shared.cast.CastProtocol
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.cast_background_expired
import com.megaplayer.shared.generated.resources.cast_connection_failed
import com.megaplayer.shared.generated.resources.cast_discovery_failed
import com.megaplayer.shared.generated.resources.cast_listen_together_active
import com.megaplayer.shared.generated.resources.cast_no_media
import com.megaplayer.shared.generated.resources.cast_playback_failed
import com.megaplayer.shared.generated.resources.cast_receiver_taken_over
import com.megaplayer.shared.generated.resources.cast_sonos_upnp_disabled
import com.megaplayer.shared.generated.resources.cast_stream_port_unavailable
import com.megaplayer.shared.generated.resources.cast_stream_unreachable
import com.megaplayer.shared.generated.resources.cast_unsupported_stream
import com.megaplayer.shared.generated.resources.dlna
import com.megaplayer.shared.generated.resources.fcast
import com.megaplayer.shared.generated.resources.google_cast
import com.megaplayer.shared.generated.resources.sendspin
import com.megaplayer.shared.generated.resources.sendspin_server
import com.megaplayer.shared.generated.resources.sonos
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun protocolName(protocol: CastProtocol): String =
    stringResource(
        when (protocol) {
            CastProtocol.FCAST -> Res.string.fcast
            CastProtocol.GOOGLE_CAST -> Res.string.google_cast
            CastProtocol.DLNA -> Res.string.dlna
            CastProtocol.SONOS -> Res.string.sonos
            CastProtocol.SENDSPIN -> Res.string.sendspin
            CastProtocol.SENDSPIN_SERVER -> Res.string.sendspin_server
        },
    )

internal val CastError.stringResource: StringResource
    get() =
        when (this) {
            CastError.DISCOVERY_FAILED -> Res.string.cast_discovery_failed
            CastError.NO_MEDIA -> Res.string.cast_no_media
            CastError.UNSUPPORTED_STREAM -> Res.string.cast_unsupported_stream
            CastError.CONNECTION_FAILED -> Res.string.cast_connection_failed
            CastError.PLAYBACK_FAILED -> Res.string.cast_playback_failed
            CastError.STREAM_PORT_UNAVAILABLE -> Res.string.cast_stream_port_unavailable
            CastError.STREAM_UNREACHABLE -> Res.string.cast_stream_unreachable
            CastError.BACKGROUND_EXPIRED -> Res.string.cast_background_expired
            CastError.LISTEN_TOGETHER_ACTIVE -> Res.string.cast_listen_together_active
            CastError.SONOS_UPNP_DISABLED -> Res.string.cast_sonos_upnp_disabled
            CastError.RECEIVER_TAKEN_OVER -> Res.string.cast_receiver_taken_over
        }
