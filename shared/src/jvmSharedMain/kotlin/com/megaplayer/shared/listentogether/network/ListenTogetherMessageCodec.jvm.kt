package com.megaplayer.shared.listentogether.network

import com.megaplayer.listentogether.codec.MessageCodec

internal actual fun createListenTogetherMessageCodec(): ListenTogetherMessageCodec = MessageCodec()
