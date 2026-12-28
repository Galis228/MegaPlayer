/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.api.ScrobbleApiException
import com.megaplayer.shared.api.ScrobbleFailureDisposition
import com.megaplayer.shared.api.lastfm.LastFM
import com.megaplayer.shared.api.lastfm.LastFmLoginFailure
import com.megaplayer.shared.api.lastfm.lastFmLoginFailure
import com.megaplayer.shared.api.listenbrainz.ListenBrainz
import com.megaplayer.shared.api.teal.TealFm
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.listentogether.ListenTogetherManager
import com.megaplayer.shared.remoteapi.remoteApiSupported
import com.megaplayer.shared.scrobble.ScrobbleAccount
import com.megaplayer.shared.scrobble.ScrobbleProvider
import com.megaplayer.shared.scrobble.ScrobbleSessions
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.PopupContent
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.mobile.MobileListenTogetherScreen
import com.megaplayer.shared.ui.navigation.NavigationBackHandler
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

data class SharedIntegrationsHost(
    val platform: SettingsPlatform,
    val onClose: () -> Unit,
    val bottomContentPadding: Dp = 0.dp,
    val initialPage: SettingsPageId? = null,
    val deviceConnect: DeviceConnectSettingsHost? = null,
    val listenTogetherManager: ListenTogetherManager? = null,
    val onOpenListenTogether: (() -> Unit)? = null,
    val onOpenUrl: (String) -> Unit = {},
    val onCopyText: (String, String) -> Unit = { _, _ -> },
    /** Copies a secret. Hosts that can mark clipboard content as sensitive do so; others copy it as normal text. */
    val onCopySensitiveText: (String, String) -> Unit = onCopyText,
    /** Asks for the permission other devices need to reach this one, then reports whether it was granted. Null when none is needed. */
    val onRequestLocalNetworkAccess: (((Boolean) -> Unit) -> Unit)? = null,
    val onShareText: ((String) -> Unit)? = null,
    val onMessage: (String) -> Unit = {},
    val carLightsSettings: List<SettingsGroupRegistration>? = null,
)

private var ScrobbleProvider.scrobbleEnabled: Boolean
    get() =
        when (this) {
            ScrobbleProvider.LAST_FM -> Settings.shared.lastFmEnabled
            ScrobbleProvider.LISTEN_BRAINZ -> Settings.shared.listenBrainzEnabled
            ScrobbleProvider.SONOSPHERE -> Settings.shared.sonosphereEnabled
            ScrobbleProvider.TEAL -> Settings.shared.tealEnabled
        }
    set(value) {
        when (this) {
            ScrobbleProvider.LAST_FM -> Settings.shared.lastFmEnabled = value
            ScrobbleProvider.LISTEN_BRAINZ -> Settings.shared.listenBrainzEnabled = value
            ScrobbleProvider.SONOSPHERE -> Settings.shared.sonosphereEnabled = value
            ScrobbleProvider.TEAL -> Settings.shared.tealEnabled = value
        }
    }

private var ScrobbleProvider.scrobbleNowPlaying: Boolean
    get() =
        when (this) {
            ScrobbleProvider.LAST_FM -> Settings.shared.lastFmUseNowPlaying
            ScrobbleProvider.LISTEN_BRAINZ -> Settings.shared.listenBrainzUseNowPlaying
            ScrobbleProvider.SONOSPHERE -> Settings.shared.sonosphereUseNowPlaying
            ScrobbleProvider.TEAL -> Settings.shared.tealUseNowPlaying
        }
    set(value) {
        when (this) {
            ScrobbleProvider.LAST_FM -> Settings.shared.lastFmUseNowPlaying = value
            ScrobbleProvider.LISTEN_BRAINZ -> Settings.shared.listenBrainzUseNowPlaying = value
            ScrobbleProvider.SONOSPHERE -> Settings.shared.sonosphereUseNowPlaying = value
            ScrobbleProvider.TEAL -> Settings.shared.tealUseNowPlaying = value
        }
    }

@Composable
private fun scrobbleProviderName(provider: ScrobbleProvider): String =
    stringResource(
        when (provider) {
            ScrobbleProvider.LAST_FM -> Res.string.brand_lastfm
            ScrobbleProvider.LISTEN_BRAINZ -> Res.string.brand_listenbrainz
            ScrobbleProvider.SONOSPHERE -> Res.string.brand_sonosphere
            ScrobbleProvider.TEAL -> Res.string.brand_teal
        },
    )

@Composable
fun SharedIntegrationsScreen(
    host: SharedIntegrationsHost,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var accountRevision by remember { mutableIntStateOf(0) }
    var loginProvider by remember { mutableStateOf<ScrobbleProvider?>(null) }

    var showListenTogether by remember { mutableStateOf(host.initialPage == SettingsPageId.LISTEN_TOGETHER) }
    if (showListenTogether && host.listenTogetherManager != null) {
        NavigationBackHandler(onBack = { showListenTogether = false })
        MobileListenTogetherScreen(
            manager = host.listenTogetherManager,
            onBack = { showListenTogether = false },
            onCopyText = host.onCopyText,
            onShareText = host.onShareText,
            onMessage = host.onMessage,
            bottomInset = host.bottomContentPadding,
            initialSettings = true,
        )
        return
    }

    val settingsHost =
        SharedSettingsHost(
            platform = host.platform,
            onClose = host.onClose,
            title = stringResource(Res.string.integrations),
            bottomContentPadding = host.bottomContentPadding,
            initialPage = host.initialPage?.takeUnless { it == SettingsPageId.LISTEN_TOGETHER },
            singlePane = true,
            externalPages = setOf(SettingsPageId.LISTEN_TOGETHER),
            onOpenPage = { page ->
                when (page) {
                    SettingsPageId.LISTEN_TOGETHER -> host.onOpenListenTogether?.invoke() ?: run { showListenTogether = true }
                    else -> Unit
                }
            },
        )

    SharedSettingsRegistryScreen(
        host = settingsHost,
        modifier = modifier,
    ) { settingsRevision ->
        buildIntegrationsRegistry(
            host = host,
            revision = settingsRevision + accountRevision,
            onOpenLogin = { loginProvider = it },
            onDisconnectScrobble = { provider ->
                scope.launch {
                    ScrobbleSessions.disconnect(provider)
                    accountRevision++
                }
            },
        )
    }

    PopupContent(loginProvider) { provider ->
        ScrobbleLoginDialog(
            provider = provider,
            onOpenUrl = host.onOpenUrl,
            onDismiss = { loginProvider = null },
            onConnected = {
                loginProvider = null
                accountRevision++
            },
        )
    }
}

@Composable
private fun buildIntegrationsRegistry(
    host: SharedIntegrationsHost,
    @Suppress("UNUSED_PARAMETER") revision: Int,
    onOpenLogin: (ScrobbleProvider) -> Unit,
    onDisconnectScrobble: (ScrobbleProvider) -> Unit,
): SettingsUiRegistry {
    val settings = Settings.shared
    val builder = SettingsUiRegistryBuilder()
    val scrobbleAccounts =
        mapOf(
            ScrobbleProvider.LAST_FM to ScrobbleSessions.lastFmAccount.collectAsState().value,
            ScrobbleProvider.LISTEN_BRAINZ to ScrobbleSessions.listenBrainzAccount.collectAsState().value,
            ScrobbleProvider.SONOSPHERE to ScrobbleSessions.sonosphereAccount.collectAsState().value,
            ScrobbleProvider.TEAL to ScrobbleSessions.tealAccount.collectAsState().value,
        )
    val scrobbleProviderNames = ScrobbleProvider.entries.associateWith { scrobbleProviderName(it) }
    val activeScrobblers = ScrobbleProvider.entries.filter { it.scrobbleEnabled && scrobbleAccounts[it] != null }
    val scrobbleTimingEnabled = settings.scrobblingEnabled && activeScrobblers.isNotEmpty()

    builder.page(
        id = SettingsPageId.SCROBBLING,
        title = stringResource(Res.string.scrobbling),
        subtitle =
            settingsPageSubtitle(
                stringResource(Res.string.settings_lastfm_overview),
                integrationStatus(
                    settings.scrobblingEnabled && ScrobbleProvider.entries.any { it.scrobbleEnabled },
                    activeScrobblers.joinToString { scrobbleProviderNames.getValue(it) },
                    requiresAccount = true,
                ),
            ),
        icon = MegaPlayerIcons.Outlined.MusicHistory,
        tone = SettingsTone.ROSE,
        searchTerms = scrobbleProviderNames.values.toList(),
    ) {
        group("scrobbleMaster", "") {
            mainSwitch(
                id = "scrobblingEnabled",
                title = stringResource(Res.string.scrobble_enable),
                checked = settings.scrobblingEnabled,
                description = stringResource(Res.string.scrobbling_description),
            ) { settings.scrobblingEnabled = it }
        }
        ScrobbleProvider.entries.forEach { provider ->
            group("scrobbleProvider${provider.name}", scrobbleProviderNames.getValue(provider), enabled = settings.scrobblingEnabled) {
                scrobbleProviderItems(
                    provider = provider,
                    account = scrobbleAccounts[provider],
                    onOpenLogin = { onOpenLogin(provider) },
                    onDisconnect = { onDisconnectScrobble(provider) },
                )
            }
        }
        group("scrobbleTiming", stringResource(Res.string.advanced), enabled = scrobbleTimingEnabled) {
            slider(
                id = "lastFmDelay",
                title = stringResource(Res.string.scrobble_delay),
                description = stringResource(Res.string.scrobble_delay_description),
                valueLabel =
                    stringResource(
                        Res.string.lastfm_scrobble_percentage,
                        (settings.lastFmDelayPercent * 100).roundToInt(),
                        stringResource(Res.string.percent_symbol),
                    ),
                value = settings.lastFmDelayPercent,
                range = 0.1f..1f,
                steps = 89,
                enabled = scrobbleTimingEnabled,
                valueFormatter = {
                    stringResource(
                        Res.string.lastfm_scrobble_percentage,
                        (it * 100).roundToInt(),
                        stringResource(Res.string.percent_symbol),
                    )
                },
            ) { settings.lastFmDelayPercent = it }
            slider(
                id = "lastFmMinDuration",
                title = stringResource(Res.string.minimum_song_duration),
                description = stringResource(Res.string.scrobble_min_duration_description),
                valueLabel = pluralStringResource(Res.plurals.seconds, settings.lastFmMinDuration, settings.lastFmMinDuration),
                value = settings.lastFmMinDuration.toFloat(),
                range = 10f..600f,
                steps = 589,
                enabled = scrobbleTimingEnabled,
                valueFormatter = { pluralStringResource(Res.plurals.seconds, it.toInt(), it.toInt()) },
            ) { settings.lastFmMinDuration = it.toInt() }
            slider(
                id = "lastFmMaxDelay",
                title = stringResource(Res.string.scrobble_max_delay),
                description = stringResource(Res.string.scrobble_max_delay_description),
                valueLabel = pluralStringResource(Res.plurals.seconds, settings.lastFmMaxDelay, settings.lastFmMaxDelay),
                value = settings.lastFmMaxDelay.toFloat(),
                range = 30f..600f,
                steps = 569,
                enabled = scrobbleTimingEnabled,
                valueFormatter = { pluralStringResource(Res.plurals.seconds, it.toInt(), it.toInt()) },
            ) { settings.lastFmMaxDelay = it.toInt() }
        }
    }

    host.deviceConnect?.let { builder.deviceConnectPage(it) }
    if (remoteApiSupported) {
        builder.remoteApiPage(host.onCopyText, host.onCopySensitiveText, host.onRequestLocalNetworkAccess, host.onMessage)
    }
    if (host.listenTogetherManager != null || host.onOpenListenTogether != null) {
        builder.customPage(
            SettingsPageId.LISTEN_TOGETHER,
            stringResource(Res.string.listen_together),
            settingsPageSubtitle(
                stringResource(Res.string.settings_listen_together_overview),
                integrationStatus(settings.listenTogetherEnabled, settings.listenTogetherUsername, requiresAccount = true),
            ),
            MegaPlayerIcons.Outlined.Headphones,
            SettingsTone.BLUE,
            searchTerms =
                listOf(
                    stringResource(Res.string.listen_together_description),
                    stringResource(Res.string.username),
                    stringResource(Res.string.listen_together_server),
                    stringResource(Res.string.listen_together_blocked_users),
                    stringResource(Res.string.listen_together_auto_approval_joins),
                    stringResource(Res.string.listen_together_auto_approval_suggestions),
                    stringResource(Res.string.listen_together_sync_volume),
                    stringResource(Res.string.server_logs),
                ),
        )
    }
    host.carLightsSettings?.let { carLightsGroups ->
        builder.page(
            SettingsPageId.CAR_LIGHTS,
            stringResource(Res.string.car_lights_title),
            stringResource(Res.string.settings_car_lights_overview),
            MegaPlayerIcons.Outlined.DirectionsCar,
            SettingsTone.ORANGE,
            searchTerms =
                listOf(
                    stringResource(Res.string.car_lights_enable),
                    stringResource(Res.string.car_lights_auto_connect),
                    stringResource(Res.string.car_lights_search),
                    stringResource(Res.string.car_lights_zone_central),
                    stringResource(Res.string.car_lights_zone_doors),
                    stringResource(Res.string.car_lights_zone_rear),
                    stringResource(Res.string.car_lights_vivid),
                ),
        ) {
            groups(carLightsGroups)
        }
    }
    builder.rootGroup(
        stringResource(Res.string.integrations),
        *listOfNotNull(
            SettingsPageId.SCROBBLING,
            SettingsPageId.DEVICE_CONNECT.takeIf { host.deviceConnect != null },
            SettingsPageId.REMOTE_API.takeIf { remoteApiSupported },
            SettingsPageId.LISTEN_TOGETHER.takeIf { host.listenTogetherManager != null || host.onOpenListenTogether != null },
            SettingsPageId.CAR_LIGHTS.takeIf { host.carLightsSettings != null },
        ).toTypedArray(),
    )
    return builder.build()
}

@Composable
private fun SettingsGroupRegistryBuilder.scrobbleProviderItems(
    provider: ScrobbleProvider,
    account: ScrobbleAccount?,
    onOpenLogin: () -> Unit,
    onDisconnect: () -> Unit,
) {
    switch(
        id = "scrobbleEnabled${provider.name}",
        title = stringResource(Res.string.scrobble_enable),
        description =
            stringResource(
                when (provider) {
                    ScrobbleProvider.LAST_FM -> Res.string.lastfm_enable_description
                    ScrobbleProvider.LISTEN_BRAINZ -> Res.string.listenbrainz_enable_description
                    ScrobbleProvider.SONOSPHERE -> Res.string.sonosphere_enable_description
                    ScrobbleProvider.TEAL -> Res.string.teal_enable_description
                },
            ),
        checked = provider.scrobbleEnabled,
    ) { provider.scrobbleEnabled = it }
    if (!provider.scrobbleEnabled) return
    if (account == null) {
        action(
            id = "scrobbleLogin${provider.name}",
            title =
                stringResource(
                    when (provider) {
                        ScrobbleProvider.LAST_FM -> Res.string.lastfm_connect_account
                        ScrobbleProvider.LISTEN_BRAINZ -> Res.string.listenbrainz_connect_token
                        ScrobbleProvider.SONOSPHERE -> Res.string.sonosphere_connect_token
                        ScrobbleProvider.TEAL -> Res.string.teal_connect_account
                    },
                ),
            description =
                stringResource(
                    when (provider) {
                        ScrobbleProvider.LAST_FM -> Res.string.lastfm_connect_description
                        ScrobbleProvider.LISTEN_BRAINZ -> Res.string.listenbrainz_description
                        ScrobbleProvider.SONOSPHERE -> Res.string.sonosphere_connect_description
                        ScrobbleProvider.TEAL -> Res.string.teal_connect_description
                    },
                ),
            onClick = onOpenLogin,
        )
        return
    }
    if (provider == ScrobbleProvider.LAST_FM && Settings.shared.lastFmSessionExpired) {
        action(
            id = "lastFmReauth",
            title = stringResource(Res.string.lastfm_session_expired),
            description = stringResource(Res.string.lastfm_session_expired_description),
            onClick = onOpenLogin,
        )
    }
    action(
        id = "scrobbleLogout${provider.name}",
        title =
            stringResource(
                when (provider) {
                    ScrobbleProvider.LAST_FM -> Res.string.lastfm_logged_in_as
                    ScrobbleProvider.LISTEN_BRAINZ -> Res.string.listenbrainz_connected_as
                    ScrobbleProvider.SONOSPHERE, ScrobbleProvider.TEAL -> Res.string.scrobble_connected_as
                },
                account.account,
            ),
        description = stringResource(Res.string.scrobble_tap_to_disconnect),
        valueLabel = stringResource(Res.string.logout),
        confirmationMessage = stringResource(Res.string.account_logout_confirm),
        onClick = onDisconnect,
    )
    switch(
        id = "scrobbleNowPlaying${provider.name}",
        title = stringResource(Res.string.scrobble_now_playing),
        description =
            stringResource(
                when (provider) {
                    ScrobbleProvider.LAST_FM -> Res.string.lastfm_now_playing_description
                    ScrobbleProvider.LISTEN_BRAINZ -> Res.string.listenbrainz_now_playing_description
                    ScrobbleProvider.SONOSPHERE -> Res.string.sonosphere_now_playing_description
                    ScrobbleProvider.TEAL -> Res.string.teal_now_playing_description
                },
            ),
        checked = provider.scrobbleNowPlaying,
    ) { provider.scrobbleNowPlaying = it }
}

@Composable
internal fun integrationStatus(
    enabled: Boolean,
    account: String? = null,
    requiresAccount: Boolean = false,
): String =
    when {
        !enabled -> stringResource(Res.string.integration_off)
        !account.isNullOrBlank() -> stringResource(Res.string.integration_on_account, account)
        requiresAccount -> stringResource(Res.string.integration_on_signed_out)
        else -> stringResource(Res.string.integration_on)
    }

@Composable
private fun ScrobbleLoginDialog(
    provider: ScrobbleProvider,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
    onConnected: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val username = remember(provider) { TextFieldState() }
    val credentialState = remember(provider) { TextFieldState("") }
    val credential = credentialState.text.toString()
    val serverUrl = remember(provider) { TextFieldState(Settings.shared.listenBrainzApiUrl) }
    var connecting by remember(provider) { mutableStateOf(false) }
    var error by remember(provider) { mutableStateOf<String?>(null) }
    val needsUsername = provider == ScrobbleProvider.LAST_FM || provider == ScrobbleProvider.TEAL
    val invalidLastFm = stringResource(Res.string.lastfm_invalid_credentials)
    val connectionFailed = stringResource(Res.string.scrobble_connection_failed)
    val lastFmServiceError = stringResource(Res.string.lastfm_service_error)
    val invalidLastFmSession = stringResource(Res.string.lastfm_login_session_invalid)
    val listenBrainzFailed = stringResource(Res.string.listenbrainz_connect_failed)
    val invalidServerUrl = stringResource(Res.string.listenbrainz_invalid_server_url)
    val invalidTeal = stringResource(Res.string.teal_invalid_credentials)
    val tokenUrl =
        when (provider) {
            ScrobbleProvider.LAST_FM -> null
            ScrobbleProvider.LISTEN_BRAINZ -> "https://listenbrainz.org/settings/"
            ScrobbleProvider.SONOSPHERE -> "https://sonosphere.fm/settings/applications"
            ScrobbleProvider.TEAL -> "https://bsky.app/settings/app-passwords"
        }

    AlertDialog(
        onDismissRequest = { if (!connecting) onDismiss() },
        title = {
            Text(
                stringResource(
                    when (provider) {
                        ScrobbleProvider.LAST_FM -> Res.string.lastfm_connect_title
                        ScrobbleProvider.LISTEN_BRAINZ -> Res.string.listenbrainz_connect_title
                        ScrobbleProvider.SONOSPHERE -> Res.string.sonosphere_connect_title
                        ScrobbleProvider.TEAL -> Res.string.teal_connect_title
                    },
                ),
            )
        },
        text = {
            Column(modifier = Modifier.width(IntrinsicSize.Min), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (provider == ScrobbleProvider.TEAL) {
                    Text(stringResource(Res.string.teal_public_notice), style = MaterialTheme.typography.bodyMedium)
                }
                if (needsUsername) {
                    OutlinedTextField(
                        state = username,
                        modifier = Modifier.semantics { contentType = ContentType.Username },
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                        label = {
                            Text(stringResource(if (provider == ScrobbleProvider.TEAL) Res.string.teal_handle else Res.string.username))
                        },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        enabled = !connecting,
                    )
                }
                OutlinedSecureTextField(
                    state = credentialState,
                    modifier = Modifier.semantics { contentType = ContentType.Password },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    label = {
                        Text(
                            stringResource(
                                when (provider) {
                                    ScrobbleProvider.LAST_FM -> Res.string.password
                                    ScrobbleProvider.LISTEN_BRAINZ -> Res.string.listenbrainz_user_token
                                    ScrobbleProvider.SONOSPHERE -> Res.string.sonosphere_token
                                    ScrobbleProvider.TEAL -> Res.string.teal_app_password
                                },
                            ),
                        )
                    },
                    enabled = !connecting,
                    textObfuscationMode = TextObfuscationMode.Hidden,
                )
                if (provider == ScrobbleProvider.LISTEN_BRAINZ) {
                    OutlinedTextField(
                        state = serverUrl,
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
                        label = { Text(stringResource(Res.string.listenbrainz_server_url)) },
                        placeholder = { Text(ListenBrainz.DEFAULT_API_ROOT) },
                        supportingText = { Text(stringResource(Res.string.listenbrainz_server_url_description)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        enabled = !connecting,
                    )
                }
                tokenUrl?.let { url ->
                    TextButton(onClick = { onOpenUrl(url) }, shapes = ButtonDefaults.shapes()) {
                        Text(
                            stringResource(
                                when (provider) {
                                    ScrobbleProvider.SONOSPHERE -> Res.string.sonosphere_token
                                    ScrobbleProvider.TEAL -> Res.string.teal_app_password
                                    else -> Res.string.listenbrainz_user_token
                                },
                            ),
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(MegaPlayerIcons.AutoMirrored.Filled.OpenInNew, stringResource(Res.string.open_website))
                    }
                }
                TextButton(
                    onClick = {
                        onOpenUrl(
                            when (provider) {
                                ScrobbleProvider.LAST_FM -> "https://www.last.fm/join"
                                ScrobbleProvider.LISTEN_BRAINZ -> "https://listenbrainz.org/login/musicbrainz/?login_hint=register"
                                ScrobbleProvider.SONOSPHERE -> "https://sonosphere.fm/join"
                                ScrobbleProvider.TEAL -> "https://bsky.app/"
                            },
                        )
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.scrobble_create_account))
                    Spacer(Modifier.width(8.dp))
                    Icon(MegaPlayerIcons.AutoMirrored.Filled.OpenInNew, stringResource(Res.string.open_website))
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !connecting && credential.isNotBlank() && (!needsUsername || username.text.isNotBlank()),
                onClick = {
                    connecting = true
                    error = null
                    scope.launch {
                        when (provider) {
                            ScrobbleProvider.LAST_FM -> {
                                LastFM
                                    .getMobileSession(GlobalYouTube.client, username.text.toString().trim(), credential)
                                    .onSuccess { response ->
                                        val session = response.session
                                        if (session == null) {
                                            error = invalidLastFmSession
                                        } else {
                                            ScrobbleSessions.connectLastFm(session.name, session.key)
                                            onConnected()
                                        }
                                    }.onFailure {
                                        error =
                                            when (it.lastFmLoginFailure()) {
                                                LastFmLoginFailure.INVALID_CREDENTIALS -> invalidLastFm
                                                LastFmLoginFailure.CONNECTION -> connectionFailed
                                                LastFmLoginFailure.SERVICE -> lastFmServiceError
                                            }
                                    }
                            }

                            ScrobbleProvider.LISTEN_BRAINZ -> {
                                val apiRoot = ListenBrainz.normalizeApiRoot(serverUrl.text.toString())
                                if (apiRoot == null) {
                                    error = invalidServerUrl
                                } else {
                                    ListenBrainz
                                        .validateToken(GlobalYouTube.client, credential.trim(), apiRoot)
                                        .onSuccess { user ->
                                            ScrobbleSessions.connectListenBrainz(user.username, credential.trim(), apiRoot)
                                            onConnected()
                                        }.onFailure {
                                            error = listenBrainzFailed
                                        }
                                }
                            }

                            ScrobbleProvider.SONOSPHERE -> {
                                ListenBrainz
                                    .validateToken(GlobalYouTube.client, credential.trim(), ListenBrainz.SONOSPHERE_API_ROOT)
                                    .onSuccess { user ->
                                        ScrobbleSessions.connectSonosphere(user.username, credential.trim())
                                        onConnected()
                                    }.onFailure {
                                        error = connectionFailed
                                    }
                            }

                            ScrobbleProvider.TEAL -> {
                                TealFm
                                    .login(GlobalYouTube.client, username.text.toString(), credential.trim())
                                    .onSuccess { session ->
                                        ScrobbleSessions.connectTeal(session, credential.trim())
                                        onConnected()
                                    }.onFailure {
                                        error =
                                            if (it is ScrobbleApiException && it.disposition != ScrobbleFailureDisposition.RETRY) {
                                                invalidTeal
                                            } else {
                                                connectionFailed
                                            }
                                    }
                            }
                        }
                        connecting = false
                    }
                },
                shapes = ButtonDefaults.shapes(),
            ) {
                if (connecting) {
                    LoadingIndicator(Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(stringResource(Res.string.connect))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !connecting,
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(Res.string.cancel)) }
        },
    )
}
