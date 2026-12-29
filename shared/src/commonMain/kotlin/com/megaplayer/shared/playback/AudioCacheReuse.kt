package com.megaplayer.shared.playback

import com.megaplayer.shared.youtube.playback.PlaybackResource

fun canReuseCachedAudio(
    resource: PlaybackResource,
    itag: Int?,
    mimeType: String?,
    codecs: String?,
    fileSize: Long,
): Boolean =
    resource.isDirectFile && resource.itag != null && resource.itag == itag &&
        resource.mimeType != null && resource.mimeType.substringBefore(';') == mimeType?.substringBefore(';') &&
        resource.codecs == codecs && fileSize >= 1024 && resource.contentLengthBytes == fileSize
