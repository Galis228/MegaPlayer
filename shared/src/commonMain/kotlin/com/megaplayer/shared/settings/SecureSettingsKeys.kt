package com.megaplayer.shared.settings

import com.megaplayer.shared.constants.DelegatedSessionDataSyncIdKey
import com.megaplayer.shared.constants.DelegatedSessionIdKey
import com.megaplayer.shared.constants.DiscordPendingAuthSessionKey
import com.megaplayer.shared.constants.LyricsOpenRouterOAuthKey
import com.megaplayer.shared.constants.LyricsOpenRouterOAuthSessionKey
import com.megaplayer.shared.constants.RemoteApiClientsKey
import com.megaplayer.shared.constants.SendspinCredentialsKey
import com.megaplayer.shared.constants.SonosphereTokenKey
import com.megaplayer.shared.constants.TealAppPasswordKey

internal val secureSettingsKeys =
    setOf(
        DiscordPendingAuthSessionKey,
        "innerTubeCookie",
        "visitorData",
        "dataSyncId",
        DelegatedSessionIdKey,
        DelegatedSessionDataSyncIdKey,
        "innerTubeAuthUser",
        "lastFmSession",
        "listenBrainzToken",
        SonosphereTokenKey,
        TealAppPasswordKey,
        "lyricsAiApiKey",
        "lyricsAiApiKeys",
        LyricsOpenRouterOAuthKey,
        LyricsOpenRouterOAuthSessionKey,
        "lyricsDeepLApiKey",
        "accountName",
        "accountEmail",
        "accountChannelHandle",
        "accountThumbnail",
        "discordAccessToken",
        "discordRefreshToken",
        "listenTogetherDesktopSession",
        "listenTogetherServerUrl",
        "listenTogetherCustomServers",
        "listenTogetherServerMetadata",
        "deviceConnectPairedDevices",
        RemoteApiClientsKey,
        "listenTogetherPairedRoomCode",
        "spotifySession",
        SendspinCredentialsKey,
    )
