package com.megaplayer.shared.cast

internal enum class CastReceiverPolicy { UNRESTRICTED, AUDIO_ONLY }

internal expect fun authenticateCastReceiver(socket: CastSocket): CastReceiverPolicy
