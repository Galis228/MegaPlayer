@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.ui

import android.app.SearchManager
import android.content.Intent
import android.content.res.Configuration
import android.nfc.NfcAdapter
import android.os.Build
import android.provider.MediaStore
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.HostDefaultKey
import androidx.compose.runtime.HostDefaultProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LocalHostDefaultProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.zIndex
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.scene.NavigationBackHandler
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationEventDispatcherOwnerHostDefaultKey
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.megaplayer.android.App
import com.megaplayer.android.BuildConfig
import com.megaplayer.android.LocalIsGuestPlaybackLocked
import com.megaplayer.android.LocalListenTogetherManager
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.android.LocalPlayerExpanded
import com.megaplayer.android.LocalPlayerExpandedOrExpanding
import com.megaplayer.android.LocalPlaylistAdder
import com.megaplayer.android.LocalStartupPresentation
import com.megaplayer.android.MainActivity
import com.megaplayer.android.deviceconnect.AndroidDeviceConnect
import com.megaplayer.android.extensions.findActivity
import com.megaplayer.android.listentogether.AndroidListenTogetherManager
import com.megaplayer.android.locale.AppLocale
import com.megaplayer.android.playback.AndroidApiDownloads
import com.megaplayer.android.playback.AndroidPlaybackController
import com.megaplayer.android.playback.ListenTogetherPlaybackRequest
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.playback.PlayerConnection
import com.megaplayer.android.playback.SongDownloadManager
import com.megaplayer.android.playback.isRunnable
import com.megaplayer.android.playback.resolveIncomingPlaybackSong
import com.megaplayer.android.playback.voiceSearchRequest
import com.megaplayer.android.tiktok.TikTokHeader
import com.megaplayer.android.tiktok.TikTokLinks
import com.megaplayer.android.tiktok.TikTokMenu
import com.megaplayer.android.tiktok.TikTokScreen
import com.megaplayer.android.ui.component.AppHeader
import com.megaplayer.android.ui.component.AppHeaderState
import com.megaplayer.android.ui.component.AppHeaderStatus
import com.megaplayer.android.ui.component.LocalTabTopBarHeight
import com.megaplayer.android.ui.component.LocalUsesAppHeader
import com.megaplayer.android.ui.component.TabTopBarHeight
import com.megaplayer.android.ui.component.appHeaderHeight
import com.megaplayer.android.ui.components.AccountMenu
import com.megaplayer.android.ui.components.DesktopCaptionBar
import com.megaplayer.android.ui.components.DesktopMiniPlayerHeight
import com.megaplayer.android.ui.components.MiniPlayer
import com.megaplayer.android.ui.components.MiniPlayerHeight
import com.megaplayer.android.ui.components.calculateMiniPlayerInsets
import com.megaplayer.android.ui.components.calculateNavigationContentInset
import com.megaplayer.android.ui.components.shouldUseDesktopCaption
import com.megaplayer.android.ui.components.shouldUseDesktopMiniPlayer
import com.megaplayer.android.ui.player.AndroidPlayerPlatform
import com.megaplayer.android.ui.screens.AboutArtistScreen
import com.megaplayer.android.ui.screens.AlbumScreen
import com.megaplayer.android.ui.screens.ArtistScreenHost
import com.megaplayer.android.ui.screens.AutoPlaylistScreen
import com.megaplayer.android.ui.screens.BrowseScreen
import com.megaplayer.android.ui.screens.DownloadsScreen
import com.megaplayer.android.ui.screens.HistoryScreen
import com.megaplayer.android.ui.screens.HomeScreen
import com.megaplayer.android.ui.screens.HomeSectionScreen
import com.megaplayer.android.ui.screens.IntegrationsScreen
import com.megaplayer.android.ui.screens.LibraryScreen
import com.megaplayer.android.ui.screens.LoginScreen
import com.megaplayer.android.ui.screens.MusicYouLinks
import com.megaplayer.android.ui.screens.MusicYouScreen
import com.megaplayer.android.ui.screens.PlaylistScreen
import com.megaplayer.android.ui.screens.PodcastScreen
import com.megaplayer.android.ui.screens.RecognitionHistoryScreen
import com.megaplayer.android.ui.screens.RecognitionScreen
import com.megaplayer.android.ui.screens.SearchScreen
import com.megaplayer.android.ui.screens.SettingsScreen
import com.megaplayer.android.ui.screens.openRecognition
import com.megaplayer.android.ui.screens.settings.AndroidAboutScreen
import com.megaplayer.android.ui.screens.settings.AndroidAutoScreen
import com.megaplayer.android.ui.screens.settings.AndroidWrappedScreen
import com.megaplayer.android.ui.screens.settings.BackupRestoreScreen
import com.megaplayer.android.ui.screens.settings.DevtoolsSettingsScreen
import com.megaplayer.android.ui.screens.settings.ListenTogetherBlockedUsersScreen
import com.megaplayer.android.ui.screens.settings.ListenTogetherLogsScreen
import com.megaplayer.android.ui.screens.settings.ListenTogetherScreen
import com.megaplayer.android.ui.screens.settings.ListenTogetherServerScreen
import com.megaplayer.android.ui.screens.settings.ListenTogetherSettingsScreen
import com.megaplayer.android.ui.screens.settings.PlaybackBenchmarkSettingsScreen
import com.megaplayer.android.ui.screens.settings.PlaylistImportScreen
import com.megaplayer.android.ui.screens.settings.ReleaseNotesSheet
import com.megaplayer.android.ui.screens.settings.StatsDetailScreen
import com.megaplayer.android.ui.screens.settings.StatsScreen
import com.megaplayer.android.ui.screens.settings.StorageSettingsScreen
import com.megaplayer.android.ui.screens.settings.UpdateDetailsScreen
import com.megaplayer.android.ui.screens.settings.UpdatesScreen
import com.megaplayer.android.ui.theme.MegaPlayerTheme
import com.megaplayer.android.ui.utils.appBarScrollBehavior
import com.megaplayer.android.ui.utils.resetHeightOffset
import com.megaplayer.android.update.AppUpdateManager
import com.megaplayer.android.update.AppUpdateState
import com.megaplayer.android.update.GitHubRelease
import com.megaplayer.android.utils.isAndroidAutomotive
import com.megaplayer.android.utils.isAndroidTv
import com.megaplayer.android.utils.startActivitySafely
import com.megaplayer.android.video.InAppVideo
import com.megaplayer.android.video.VideoLibraryActivity
import com.megaplayer.android.video.VideoMiniPlayerHeight
import com.megaplayer.android.video.VideoSheet
import com.megaplayer.android.viewmodels.LibraryViewModel
import com.megaplayer.android.viewmodels.PlaybackViewModel
import com.megaplayer.android.widget.PlaylistWidgetReceiver
import com.megaplayer.android.youtube.AppSection
import com.megaplayer.android.youtube.SectionSwitch
import com.megaplayer.android.youtube.YouTubeAccount
import com.megaplayer.android.youtube.YouTubeChannelScreen
import com.megaplayer.android.youtube.YouTubeColorScheme
import com.megaplayer.android.youtube.YouTubeHomeScreen
import com.megaplayer.android.youtube.YouTubeNotificationsScreen
import com.megaplayer.android.youtube.YouTubePlaylistScreen
import com.megaplayer.android.youtube.YouTubePlaylistsScreen
import com.megaplayer.android.youtube.YouTubeSearchScreen
import com.megaplayer.android.youtube.YouTubeSection
import com.megaplayer.android.youtube.YouTubeShortsScreen
import com.megaplayer.android.youtube.YouTubeSubscriptionsScreen
import com.megaplayer.android.youtube.YouTubeWatchHistoryScreen
import com.megaplayer.android.youtube.YouTubeYouLinks
import com.megaplayer.android.youtube.YouTubeYouScreen
import com.megaplayer.android.youtube.rememberYouTubeActions
import com.megaplayer.shared.auth.AuthManager
import com.megaplayer.shared.auth.YouTubeSessionState
import com.megaplayer.shared.constants.ModernMiniPlayerBottomSpacing
import com.megaplayer.shared.constants.WideNavigationRailCollapsedWidth
import com.megaplayer.shared.constants.classicMiniPlayerHeight
import com.megaplayer.shared.constants.modernMiniPlayerHeight
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.db.isHistoryPlaylistId
import com.megaplayer.shared.deviceconnect.DeviceConnectPairingHost
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.action_login
import com.megaplayer.shared.generated.resources.action_not_now
import com.megaplayer.shared.generated.resources.back
import com.megaplayer.shared.generated.resources.cancel
import com.megaplayer.shared.generated.resources.continue_playback_message
import com.megaplayer.shared.generated.resources.continue_playback_title
import com.megaplayer.shared.generated.resources.devtools_title
import com.megaplayer.shared.generated.resources.downloads
import com.megaplayer.shared.generated.resources.error
import com.megaplayer.shared.generated.resources.filter_library
import com.megaplayer.shared.generated.resources.lastfm_session_expired_description
import com.megaplayer.shared.generated.resources.lastfm_session_expired_title
import com.megaplayer.shared.generated.resources.listen_together
import com.megaplayer.shared.generated.resources.listen_together_guest_choice_message
import com.megaplayer.shared.generated.resources.listen_together_guest_choice_title
import com.megaplayer.shared.generated.resources.listen_together_guest_queue
import com.megaplayer.shared.generated.resources.listen_together_guest_solo
import com.megaplayer.shared.generated.resources.menu_history
import com.megaplayer.shared.generated.resources.menu_stop
import com.megaplayer.shared.generated.resources.mysterious_fourth_tab
import com.megaplayer.shared.generated.resources.mysterious_fourth_tab_description
import com.megaplayer.shared.generated.resources.offline_mode
import com.megaplayer.shared.generated.resources.play
import com.megaplayer.shared.generated.resources.profile
import com.megaplayer.shared.generated.resources.search
import com.megaplayer.shared.generated.resources.update_pending
import com.megaplayer.shared.generated.resources.updates_action
import com.megaplayer.shared.generated.resources.updates_available_message
import com.megaplayer.shared.generated.resources.updates_available_title
import com.megaplayer.shared.generated.resources.updates_changelog_preview
import com.megaplayer.shared.generated.resources.updates_pending_parenthetical
import com.megaplayer.shared.generated.resources.youtube_music
import com.megaplayer.shared.generated.resources.youtube_session_expired_message
import com.megaplayer.shared.generated.resources.youtube_session_expired_title
import com.megaplayer.shared.listentogether.parseListenTogetherInvitation
import com.megaplayer.shared.model.ArtistTiny
import com.megaplayer.shared.model.BuiltinPlaylist
import com.megaplayer.shared.model.SearchFilter
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.musiclink.parseExternalMusicLink
import com.megaplayer.shared.playback.LocalPlayerSession
import com.megaplayer.shared.playback.PlaybackSnackbarEvents
import com.megaplayer.shared.playlist.PlaylistCollaboration
import com.megaplayer.shared.playlistimport.PlaylistImportProgressCard
import com.megaplayer.shared.playlistimport.PlaylistImportStatusManager
import com.megaplayer.shared.remoteapi.RemoteApiHost
import com.megaplayer.shared.scrobble.ScrobbleSessions
import com.megaplayer.shared.settings.MiniPlayerType
import com.megaplayer.shared.settings.ResumeOnOpenMode
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.defaultOpenTabRoot
import com.megaplayer.shared.settings.defaultOpenTabScreen
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.state.GlobalYouTubeRepository
import com.megaplayer.shared.state.UploadNotificationState
import com.megaplayer.shared.state.applyContentRegion
import com.megaplayer.shared.state.observeDownloadedSongIds
import com.megaplayer.shared.ui.LocalIsTv
import com.megaplayer.shared.ui.TokenLoginScreen
import com.megaplayer.shared.ui.YouTubeSyncSnackbar
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.BottomSheet
import com.megaplayer.shared.ui.components.DISMISSED_ANCHOR
import com.megaplayer.shared.ui.components.DynamicNotificationPill
import com.megaplayer.shared.ui.components.EXPANDED_ANCHOR
import com.megaplayer.shared.ui.components.HomeTitle
import com.megaplayer.shared.ui.components.LocalDownloadedSongIds
import com.megaplayer.shared.ui.components.PlaylistCollaborationDialogs
import com.megaplayer.shared.ui.components.PlaylistSaveFeedback
import com.megaplayer.shared.ui.components.PlaylistSnackbarHost
import com.megaplayer.shared.ui.components.PopupContent
import com.megaplayer.shared.ui.components.PopupVisibility
import com.megaplayer.shared.ui.components.SendspinPairingHost
import com.megaplayer.shared.ui.components.UnavailableSongSnackbar
import com.megaplayer.shared.ui.components.lyrics.LyricsTranslationSnackbar
import com.megaplayer.shared.ui.components.rememberBottomSheetState
import com.megaplayer.shared.ui.design.expressive.components.expressiveMiniPlayerHeight
import com.megaplayer.shared.ui.haptics.HapticEvent
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.listentogether.ListenTogetherGlobalEvents
import com.megaplayer.shared.ui.menu.ContentUndoHintsSnackbar
import com.megaplayer.shared.ui.menu.HiddenHomeItemsSnackbar
import com.megaplayer.shared.ui.menu.LocalContextMenuAnchor
import com.megaplayer.shared.ui.menu.contextMenuAnchor
import com.megaplayer.shared.ui.menu.rememberCursorContextMenuState
import com.megaplayer.shared.ui.menu.settingsPage
import com.megaplayer.shared.ui.mobile.rememberSongsPlaylistAdder
import com.megaplayer.shared.ui.navigation.AdaptiveFormFactor
import com.megaplayer.shared.ui.navigation.AdaptiveHeightBreakpoint
import com.megaplayer.shared.ui.navigation.AdaptiveWidthBreakpoint
import com.megaplayer.shared.ui.navigation.DesktopContentMaxWidth
import com.megaplayer.shared.ui.navigation.LocalAlbumArtworkSource
import com.megaplayer.shared.ui.navigation.LocalContentObscured
import com.megaplayer.shared.ui.navigation.LocalNavVisibilityScope
import com.megaplayer.shared.ui.navigation.LocalNavigationContainerState
import com.megaplayer.shared.ui.navigation.LocalNavigator
import com.megaplayer.shared.ui.navigation.LocalUseDesktopUi
import com.megaplayer.shared.ui.navigation.NavSharedTransitionLayout
import com.megaplayer.shared.ui.navigation.NavigationDestination
import com.megaplayer.shared.ui.navigation.Navigator
import com.megaplayer.shared.ui.navigation.Screen
import com.megaplayer.shared.ui.navigation.currentAdaptiveLayout
import com.megaplayer.shared.ui.navigation.isNavigationBar
import com.megaplayer.shared.ui.navigation.navigationPopupSource
import com.megaplayer.shared.ui.navigation.rememberNavigationMotion
import com.megaplayer.shared.ui.navigation.rememberNavigationState
import com.megaplayer.shared.ui.navigation.toEntries
import com.megaplayer.shared.ui.navigation.visibleSidebarScreens
import com.megaplayer.shared.ui.navigation.withPointerInput
import com.megaplayer.shared.ui.playback.LocalPlaybackController
import com.megaplayer.shared.ui.player.LocalPlayerPlatform
import com.megaplayer.shared.ui.player.PlayerScreen
import com.megaplayer.shared.ui.screens.pageKey
import com.megaplayer.shared.ui.screens.toHomeSection
import com.megaplayer.shared.ui.settings.SettingsPageId
import com.megaplayer.shared.ui.theme.LocalPlayerDarkThemeColorScheme
import com.megaplayer.shared.ui.theme.LocalYouTubeLook
import com.megaplayer.shared.ui.theme.resolveThemeSeedColor
import com.megaplayer.shared.ui.tv.tvFocusHighlight
import com.megaplayer.shared.ui.utils.LocalMouseScrollFactors
import com.megaplayer.shared.ui.utils.derivedInset
import com.megaplayer.shared.utils.BlockScreenshots
import com.megaplayer.shared.utils.WHITESPACE_REGEX
import com.megaplayer.shared.utils.extractListenTogetherRoomCode
import com.megaplayer.shared.utils.parseYouTubePodcastId
import com.megaplayer.shared.utils.parseYouTubeStartPositionMs
import com.megaplayer.shared.utils.parseYouTubeUrl
import com.megaplayer.shared.viewmodels.PlayerViewModel
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import com.metrolist.innertubex.utils.YouTubeUrlParser
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import coil3.compose.AsyncImage as CoilAsyncImage
import com.megaplayer.android.ui.screens.settings.IntegrationsScreen as SettingsIntegrationsScreen

private const val NAVIGATION_ROUTE_METADATA_KEY = "megaplayer:route"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MegaPlayerApp(
    navigationSaveKey: String,
    incomingIntent: Intent? = null,
    incomingPlaybackSong: Deferred<SongItem>? = null,
    onExitApp: () -> Unit = {},
    onIncomingIntentConsumed: (Intent) -> Unit = {},
) {
    val hasDynamicColorSdk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val directionToNavigationRail = if (isLtr) FocusDirection.Left else FocusDirection.Right
    val directionFromNavigationRail = if (isLtr) FocusDirection.Right else FocusDirection.Left
    val stopPlaybackLabel = stringResource(Res.string.menu_stop)
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val authManager = remember { AuthManager() }
    val playbackNetworkState by PlaybackNetworkStateStore.state.collectAsState()
    LifecycleStartEffect(Unit) {
        App.instance.playbackNetworkMonitor.refresh()
        onStopOrDispose { }
    }

    val materialYouEnabled = Settings.shared.materialYouEnabled
    val songArtworkColorsEnabled = materialYouEnabled && Settings.shared.dynamicTheme

    Settings.shared.systemInDarkTheme = isSystemInDarkTheme()
    val section = YouTubeSection.current(context)
    val inMusic = section == AppSection.Music

    val coroutineScope = rememberCoroutineScope()
    LaunchedEffect(authManager) {
        authManager.restorePersistedSession()
        authManager.restoreSession()
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val _ = runCatching { UploadNotificationState.refreshOnAppOpen(GlobalYouTubeRepository.instance) }
        }
    }

    val systemJvmLocale = AppLocale.systemLocale(context)
    val contentCountry = Settings.shared.contentCountry
    val contentLanguage = Settings.shared.contentLanguage
    // Not in composition: it writes settings that startup code also writes, which fails the snapshot apply.
    LaunchedEffect(contentCountry, contentLanguage, systemJvmLocale) {
        GlobalYouTube.applyContentRegion(
            contentCountry = contentCountry,
            contentLanguage = contentLanguage,
            systemLocale = systemJvmLocale,
        )
    }

    val playbackViewModel: PlaybackViewModel = koinViewModel()
    val libraryViewModel: LibraryViewModel = koinViewModel()
    LaunchedEffect(Settings.shared.dataSyncId, Settings.shared.accountEmail, Settings.shared.innerTubeAuthUser) {
        libraryViewModel.shared.refresh(force = false)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    if (Settings.shared.blockScreenshots) {
        BlockScreenshots()
    }

    val artworkSeedColor =
        playbackViewModel.seedColor
            .collectAsState()
            .value
            .takeIf { songArtworkColorsEnabled }
    MegaPlayerTheme(
        // Every section is dark; the chosen colours are left to the full-screen player and the widgets.
        darkTheme = true,
        dynamicColor = materialYouEnabled && hasDynamicColorSdk && artworkSeedColor == null,
        themeColor =
            resolveThemeSeedColor(
                materialYouEnabled = materialYouEnabled,
                songArtworkColorsEnabled = songArtworkColorsEnabled,
                selectedThemeColor = Settings.shared.selectedThemeColor,
                artworkSeedColor = artworkSeedColor,
            ),
        themeColorFromArtwork = artworkSeedColor != null,
        fixedColorScheme = YouTubeColorScheme,
    ) {
        val appBackground = MaterialTheme.colorScheme.surface
        val horizontalSystemBars = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
        val playerBackgroundOpaque = MaterialTheme.colorScheme.surfaceContainer.alpha == 1f
        val deviceConnectState by AndroidDeviceConnect.manager.state.collectAsState()
        SendspinPairingHost()
        DeviceConnectPairingHost(
            state = deviceConnectState,
            onApprovePairing = AndroidDeviceConnect.manager::approvePairing,
            onRejectPairing = AndroidDeviceConnect.manager::rejectPairing,
        )
        val musicStartRoute = remember { resolveAndPersistStartupScreen() }
        val initialStartRoute = remember { if (inMusic) musicStartRoute else Screen.Home }
        val topLevelRoutes =
            remember {
                setOf(
                    Screen.Home,
                    Screen.Search,
                    Screen.Library,
                    Screen.EasterEgg,
                    Screen.YouTubeSubscriptions,
                    Screen.YouTubeYou,
                )
            }
        val navigationState =
            key(navigationSaveKey) {
                rememberNavigationState(
                    startRoute = initialStartRoute,
                    topLevelRoutes = topLevelRoutes,
                    initialDestination = remember { if (inMusic) defaultOpenTabScreen(savedStartupTab()) else Screen.Home },
                )
            }

        val currentRoute = navigationState.backStacks[navigationState.topLevelRoute]?.last()
        val startupPresentation = LocalStartupPresentation.current
        SideEffect { startupPresentation?.homeRequired = inMusic && currentRoute == Screen.Home }
        val navigator = remember(navigationState) { Navigator(navigationState) }
        // Each part of the app has its own tabs; "back" leads to the first one of the open part.
        LaunchedEffect(section, navigationState.topLevelRoute) {
            navigationState.startRoute = if (inMusic) musicStartRoute else Screen.Home
            when (navigationState.topLevelRoute) {
                Screen.Library, Screen.EasterEgg -> {
                    if (!inMusic) YouTubeSection.select(context, AppSection.Music)
                }

                Screen.YouTubeSubscriptions -> {
                    if (inMusic) navigator.navigateToRoot(Screen.Home)
                }

                Screen.Search -> {
                    if (section.immersive) YouTubeSection.select(context, AppSection.YouTube)
                }

                else -> {
                    Unit
                }
            }
        }
        val homeScrollToTopEvents =
            remember {
                MutableSharedFlow<Long>(
                    replay = 1,
                    extraBufferCapacity = 1,
                    onBufferOverflow = BufferOverflow.DROP_OLDEST,
                )
            }
        val libraryScrollToTopEvents =
            remember {
                MutableSharedFlow<Long>(
                    replay = 1,
                    extraBufferCapacity = 1,
                    onBufferOverflow = BufferOverflow.DROP_OLDEST,
                )
            }

        var scrollToTopSequence by rememberSaveable { mutableLongStateOf(0L) }

        fun requestScrollToTop(screen: Screen) {
            scrollToTopSequence += 1
            when (screen) {
                Screen.Home -> homeScrollToTopEvents.tryEmit(scrollToTopSequence)
                Screen.Library -> libraryScrollToTopEvents.tryEmit(scrollToTopSequence)
                else -> Unit
            }
        }
        PopupVisibility(visible = YouTubeSessionState.showExpiredSessionNotice.collectAsState().value) {
            AlertDialog(
                onDismissRequest = YouTubeSessionState::dismissExpiredSessionNotice,
                title = { Text(stringResource(Res.string.youtube_session_expired_title)) },
                text = { Text(stringResource(Res.string.youtube_session_expired_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            YouTubeSessionState.dismissExpiredSessionNotice()
                            navigator.navigate(Screen.Login)
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(Res.string.action_login))
                    }
                },
                dismissButton = {
                    TextButton(onClick = YouTubeSessionState::dismissExpiredSessionNotice, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.action_not_now))
                    }
                },
            )
        }
        PopupVisibility(
            visible =
                ScrobbleSessions.showLastFmExpiredNotice.collectAsState().value &&
                    !YouTubeSessionState.showExpiredSessionNotice.collectAsState().value,
        ) {
            AlertDialog(
                onDismissRequest = ScrobbleSessions::dismissLastFmExpiredNotice,
                title = { Text(stringResource(Res.string.lastfm_session_expired_title)) },
                text = { Text(stringResource(Res.string.lastfm_session_expired_description)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            ScrobbleSessions.dismissLastFmExpiredNotice()
                            navigator.navigate(Screen.LastFm)
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(Res.string.action_login))
                    }
                },
                dismissButton = {
                    TextButton(onClick = ScrobbleSessions::dismissLastFmExpiredNotice, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.action_not_now))
                    }
                },
            )
        }
        var pendingSearchQuery by remember { mutableStateOf<String?>(null) }
        var pendingRoomCode by rememberSaveable { mutableStateOf<String?>(null) }
        var pendingCancelAllDownloads by rememberSaveable { mutableStateOf(false) }
        var continuePlaybackPromptHandled by rememberSaveable { mutableStateOf(false) }
        var showContinuePlaybackPrompt by rememberSaveable { mutableStateOf(false) }

        var updatePrompt by remember { mutableStateOf<GitHubRelease?>(null) }
        var installedReleaseNotes by remember { mutableStateOf<GitHubRelease?>(null) }
        val updateScope = rememberCoroutineScope()
        val appUpdateState by AppUpdateManager.state.collectAsState()
        val hasPendingUpdate =
            when (val state = appUpdateState) {
                is AppUpdateState.Available,
                is AppUpdateState.Downloading,
                is AppUpdateState.Downloaded,
                -> true

                is AppUpdateState.Error -> state.release != null

                else -> false
            }

        val latestPendingUpdate by rememberUpdatedState(hasPendingUpdate)

        LaunchedEffect(Unit) {
            if (!App.claimStartupUpdateCheck()) return@LaunchedEffect
            val previousVersion = Settings.shared.lastRunAppVersion
            val wasUpdated = previousVersion.isNotBlank() && previousVersion != BuildConfig.VERSION_NAME
            val available =
                AppUpdateManager.checkAtStartup(
                    context = context,
                    networkEnabled = Settings.shared.checkForUpdates,
                )
            if (available == null) {
                Settings.shared.updatePromptVersion = ""
                Settings.shared.launchesSinceUpdatePrompt = 0
            } else if (Settings.shared.autoInstallUpdates && AppUpdateManager.canInstallWithoutPrompt(context)) {
                updateScope.launch {
                    AppUpdateManager.autoInstall(
                        context,
                        available,
                        playbackViewModel.playerConnection.playbackActive(),
                    )
                }
            } else if (Settings.shared.updatePromptVersion != available.updateKey) {
                Settings.shared.updatePromptVersion = available.updateKey
                Settings.shared.launchesSinceUpdatePrompt = 0
                updatePrompt = available
            } else {
                val launches = Settings.shared.launchesSinceUpdatePrompt + 1
                if (launches >= 2) {
                    updatePrompt = available
                    Settings.shared.launchesSinceUpdatePrompt = 0
                } else {
                    Settings.shared.launchesSinceUpdatePrompt = launches
                }
            }
            if (wasUpdated) {
                installedReleaseNotes =
                    AppUpdateManager.pendingReleaseForInstalledVersion()
                        ?: AppUpdateManager.releaseForInstalledVersion()
            }
            if (!BuildConfig.UPDATER_ENABLED || !wasUpdated || installedReleaseNotes != null ||
                AppUpdateManager.releases.value.isNotEmpty()
            ) {
                Settings.shared.lastRunAppVersion = BuildConfig.VERSION_NAME
            }
        }

        LaunchedEffect(Unit) {
            // Recreating the activity cancels a pending automatic install; resume it instead of waiting for the next check.
            val pending =
                when (val state = AppUpdateManager.state.value) {
                    is AppUpdateState.Downloading -> state.release
                    is AppUpdateState.Downloaded -> state.release
                    else -> null
                }
            if (pending != null && AppUpdateManager.isBackgroundUpdate(pending)) {
                updateScope.launch {
                    AppUpdateManager.autoInstall(context, pending, playbackViewModel.playerConnection.playbackActive())
                }
            }
            // Hourly keeps nightly users current while staying far below GitHub's unauthenticated rate limit.
            while (true) {
                delay(1.hours)
                if (!Settings.shared.checkForUpdates) continue
                AppUpdateManager.checkAtStartup(context, networkEnabled = true)?.let { release ->
                    updateScope.launch {
                        AppUpdateManager.autoInstall(
                            context,
                            release,
                            playbackViewModel.playerConnection.playbackActive(),
                        )
                    }
                }
            }
        }

        PopupContent(updatePrompt) { release ->
            AlertDialog(
                onDismissRequest = { updatePrompt = null },
                title = { Text(stringResource(Res.string.updates_available_title, release.version)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(Res.string.updates_available_message))
                        Text(
                            text = stringResource(Res.string.updates_changelog_preview),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = release.changelogSnippet(),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 7,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            updatePrompt = null
                            navigator.navigate(Screen.UpdateDetails)
                            updateScope.launch { AppUpdateManager.download(context, release) }
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(Res.string.updates_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { updatePrompt = null }, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.action_not_now))
                    }
                },
            )
        }

        val playerConnection = playbackViewModel.playerConnection
        val playbackController = remember(playerConnection) { AndroidPlaybackController(playerConnection, coroutineScope) }
        var listenTogetherManager by remember(playerConnection) {
            mutableStateOf(AndroidListenTogetherManager.currentManager)
        }
        LaunchedEffect(playerConnection, currentRoute) {
            if (listenTogetherManager != null || Settings.shared.listenTogetherDesktopSession.isNotBlank() ||
                currentRoute in
                setOf(
                    Screen.ListenTogether,
                    Screen.ListenTogetherSettings,
                    Screen.ListenTogetherServer,
                    Screen.ListenTogetherBlockedUsers,
                    Screen.ListenTogetherLogs,
                )
            ) {
                listenTogetherManager = AndroidListenTogetherManager.initialize(context, playerConnection)
            }
        }
        val playerPlatform =
            remember(context, playerConnection, listenTogetherManager) {
                AndroidPlayerPlatform(context.findActivity(), playerConnection, listenTogetherManager)
            }
        val playerViewModel: PlayerViewModel = koinInject()
        val downloadManager: SongDownloadManager = koinInject()
        val database: MusicDatabase = koinInject()
        RemoteApiHost(
            database,
            playbackController,
            remember(database, downloadManager) { AndroidApiDownloads(database, downloadManager) },
            koinInject(),
        )
        val downloadedSongIds by
            remember(database) {
                database.observeDownloadedSongIds().distinctUntilChanged().map { ids ->
                    withContext(Dispatchers.Default) { ids.toSet() }
                }
            }.collectAsStateWithLifecycle(initialValue = emptySet())
        val snackbarHostState = remember { SnackbarHostState() }
        HiddenHomeItemsSnackbar(snackbarHostState)
        UnavailableSongSnackbar(snackbarHostState)
        YouTubeSyncSnackbar(snackbarHostState)
        PlaylistCollaborationDialogs(database)
        LyricsTranslationSnackbar(snackbarHostState, playerViewModel.lyricsTranslationFailures)
        listenTogetherManager?.let { manager ->
            ListenTogetherGlobalEvents(manager) { snackbarHostState.showSnackbar(it) }
        }
        PlaylistSaveFeedback(snackbarHostState)
        val addToPlaylist = rememberSongsPlaylistAdder(database)

        val currentSong by playerConnection.currentSong.collectAsState(initial = null)
        val isPlaying by playerConnection.isPlaying.collectAsState()
        val hasMedia = currentSong != null
        LaunchedEffect(Unit) {
            PlaybackSnackbarEvents.messages.collect { message ->
                snackbarHostState.showSnackbar(message)
            }
        }

        LaunchedEffect(playerConnection) {
            if (!continuePlaybackPromptHandled) {
                playerConnection.refreshPersistedPreview()
            }
        }

        val resumeOnOpenMode = Settings.shared.resumeOnOpenMode
        val pendingContinuePlayback = Settings.shared.pendingContinuePlayback
        LaunchedEffect(currentSong, isPlaying, pendingContinuePlayback, resumeOnOpenMode) {
            if (
                resumeOnOpenMode != ResumeOnOpenMode.NOTHING &&
                pendingContinuePlayback &&
                !continuePlaybackPromptHandled &&
                currentSong != null &&
                !isPlaying
            ) {
                continuePlaybackPromptHandled = true
                if (resumeOnOpenMode == ResumeOnOpenMode.CONTINUE) {
                    playerConnection.clearPendingContinuePlayback(consumePersistedState = false)
                    playerConnection.play()
                } else {
                    showContinuePlaybackPrompt = true
                }
            }
        }

        var searchResultsVisible by rememberSaveable { mutableStateOf(false) }
        val isAndroidTv = remember(context) { context.isAndroidTv() }
        val isAutomotive = remember(context) { context.isAndroidAutomotive() }
        val adaptiveFormFactor =
            when {
                isAutomotive -> AdaptiveFormFactor.AUTOMOTIVE
                isAndroidTv -> AdaptiveFormFactor.TELEVISION
                else -> AdaptiveFormFactor.TOUCH
            }
        val hasMouseDevice = rememberHasMouseDevice()
        val isDeskMode =
            LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK ==
                Configuration.UI_MODE_TYPE_DESK
        val useDesktopLayout = hasMouseDevice || isDeskMode
        val adaptiveLayout =
            currentAdaptiveLayout(
                adaptiveFormFactor,
                forceBottomNavBar = Settings.shared.forceBottomNavBar,
                slimNavBar = true,
            ).withPointerInput(useDesktopLayout)
        val useDesktopUi = adaptiveLayout.formFactor == AdaptiveFormFactor.DESKTOP
        val useDesktopMiniPlayer =
            shouldUseDesktopMiniPlayer(useDesktopUi, LocalConfiguration.current.smallestScreenWidthDp, Settings.shared.miniPlayerType)
        val captionBar = WindowInsets.captionBar
        val statusBars = WindowInsets.statusBars
        val captionHeight = derivedInset(captionBar) { captionBar.getTop(this) }
        val hasDesktopCaption =
            derivedInset(captionBar, statusBars, useDesktopLayout) {
                shouldUseDesktopCaption(Build.VERSION.SDK_INT, captionBar.getTop(this), useDesktopLayout, statusBars.getTop(this))
            }
        // A remote reaches the rail and the mini player only through the page's edge, so TV pages always keep the rail.
        val signOut: () -> Unit = {
            coroutineScope.launch {
                authManager.clearAllCredentials()
                YouTubeAccount.reset()
                context.packageManager
                    .getLaunchIntentForPackage(context.packageName)
                    ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK) }
                    ?.let(context::startActivitySafely)
            }
        }
        val shouldShowNavigationBar =
            isAndroidTv ||
                (
                    (useDesktopUi || currentRoute in topLevelRoutes) &&
                        !(currentRoute == Screen.Search && searchResultsVisible) &&
                        // The site has a menu of its own at the bottom.
                        !(currentRoute == Screen.Home && section == AppSection.TikTok)
                )
        val usesDirectionalNavigation = isAndroidTv || isAutomotive
        val navigationSuiteType = adaptiveLayout.navigationSuiteType
        val useNavigationRail = !navigationSuiteType.isNavigationBar
        val density = LocalDensity.current
        // Only compact-height layouts hide the mini player for the IME; avoid observing IME frames on standard phones.
        val isCompactHeight = adaptiveLayout.heightBreakpoint == AdaptiveHeightBreakpoint.COMPACT
        val imeInsets = if (isCompactHeight) WindowInsets.ime else null
        val isImeVisible by remember(imeInsets, density) {
            if (imeInsets == null) {
                mutableStateOf(false)
            } else {
                derivedStateOf { imeInsets.getBottom(density) > 0 }
            }
        }
        val shouldHideMiniPlayerForIme = isCompactHeight && isImeVisible
        // One bar at a time: a collapsed video takes the place of the song, and Shorts and TikTok need the whole screen.
        var isMusicPlayerOpen by remember { mutableStateOf(false) }
        val shouldShowVideoBar = InAppVideo.visible && !isMusicPlayerOpen
        val videosFillScreen = section == AppSection.Shorts || (section == AppSection.TikTok && currentRoute == Screen.Home)
        val shouldShowMiniPlayer = hasMedia && (isMusicPlayerOpen || (!shouldShowVideoBar && !videosFillScreen))
        val immersiveContent = remember { mutableStateOf(false) }
        val shouldRenderMiniPlayer = shouldShowMiniPlayer && !shouldHideMiniPlayerForIme
        val shouldRenderVideoBar = shouldShowVideoBar && !shouldHideMiniPlayerForIme
        val shouldRenderBar = shouldRenderMiniPlayer || shouldRenderVideoBar

        // A remote or a mouse keeps the bar it had in music; the other sections have the same header everywhere.
        val usesAppHeader = !usesDirectionalNavigation && !useDesktopUi && !hasDesktopCaption
        val showsAppHeader = usesAppHeader || !inMusic
        val lowWindow = adaptiveLayout.heightBreakpoint == AdaptiveHeightBreakpoint.COMPACT
        val topLevelScreens = remember { setOf(Screen.Home, Screen.Library, Screen.EasterEgg) }
        val headerScreens = remember { topLevelScreens + setOf(Screen.YouTubeSubscriptions, Screen.YouTubeYou) }
        val shouldShowTopBar =
            if (showsAppHeader) {
                navigationState.topLevelRoute in headerScreens && currentRoute in headerScreens &&
                    !(section == AppSection.TikTok && TikTokHeader.isFullscreen)
            } else {
                navigationState.topLevelRoute in topLevelScreens && currentRoute in topLevelScreens
            }
        val headerState = remember { AppHeaderState() }
        // Without the account button nothing else tells the splash screen that the header is complete.
        SideEffect { if (showsAppHeader) startupPresentation?.avatarReady = true }

        val topAppBarScrollBehavior = appBarScrollBehavior()
        val selectedRailFocusRequester = remember { FocusRequester() }
        val contentFocusRequester = remember { FocusRequester() }
        val railFocusGate = remember { TvRailFocusGate() }

        LaunchedEffect(usesDirectionalNavigation, useNavigationRail, shouldShowNavigationBar) {
            if (usesDirectionalNavigation && useNavigationRail && shouldShowNavigationBar) {
                withFrameNanos { }
                val _ = runCatching { selectedRailFocusRequester.requestFocus() }
            }
        }

        LaunchedEffect(navigationState.topLevelRoute, currentRoute) {
            if (currentRoute in topLevelScreens || currentRoute == Screen.Search) {
                topAppBarScrollBehavior.state.resetHeightOffset()
            }
        }
        LaunchedEffect(section, currentRoute, scrollToTopSequence) { headerState.show() }
        LaunchedEffect(headerState) { YouTubeSection.scrollToTop.collect { headerState.show() } }

        // Tab reselection bypasses nested scroll, so it must also reveal the collapsed top bar.
        LaunchedEffect(scrollToTopSequence) {
            if (scrollToTopSequence > 0L) {
                topAppBarScrollBehavior.state.contentOffset = 0f
                topAppBarScrollBehavior.state.resetHeightOffset()
            }
        }

        // Reserve navigation space while system bars return from immersive playback.
        val stableNavigationBars = WindowInsets.navigationBarsIgnoringVisibility
        val navigationBarBottomPadding = derivedInset(stableNavigationBars) { stableNavigationBars.getBottom(this).toDp() }
        var navigationBarContentInset by remember(navigationSuiteType, density) { mutableStateOf(0.dp) }
        val systemBars = WindowInsets.systemBars
        val displayCutout = WindowInsets.displayCutout
        val mandatoryGestures = WindowInsets.mandatorySystemGestures
        val safeBottomPadding =
            derivedInset(stableNavigationBars, systemBars, displayCutout, mandatoryGestures) {
                maxOf(
                    stableNavigationBars.getBottom(this),
                    systemBars.getBottom(this),
                    displayCutout.getBottom(this),
                    mandatoryGestures.getBottom(this),
                ).toDp()
            }
        val navigationVisibilityProgress =
            animateFloatAsState(
                targetValue = if (shouldShowNavigationBar) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                label = "navigationVisibility",
            )
        val hasBottomNavigation = navigationSuiteType.isNavigationBar
        val navigationBottomInset = if (hasBottomNavigation) navigationBarContentInset else 0.dp
        val miniPlayerHeight = if (useDesktopMiniPlayer) DesktopMiniPlayerHeight else MiniPlayerHeight
        val barHeight = if (shouldRenderVideoBar) VideoMiniPlayerHeight else miniPlayerHeight
        val miniPlayerInsets =
            calculateMiniPlayerInsets(
                systemBottomInset = if (shouldRenderBar) safeBottomPadding else navigationBarBottomPadding,
                navigationBottomInset = navigationBottomInset,
                navigationConsumesSpace = hasBottomNavigation,
                playerHeight = if (shouldRenderBar) barHeight else 0.dp,
                playerBottomSpacing = 0.dp,
            )
        // The song's sheet keeps its place under a collapsed video, otherwise it would count as half open.
        val miniPlayerCollapsedBound =
            if (!hasMedia || shouldHideMiniPlayerForIme) {
                0.dp
            } else {
                miniPlayerHeight + maxOf(safeBottomPadding, navigationBottomInset)
            }

        val hiddenMiniPlayerContentInset =
            if (shouldRenderBar) {
                barHeight + safeBottomPadding
            } else {
                navigationBarBottomPadding
            }
        val visibleMiniPlayerContentInset = if (shouldRenderBar) barHeight else 0.dp
        val miniPlayerTargetContentInset =
            maxOf(
                if (hasBottomNavigation && shouldShowNavigationBar) {
                    visibleMiniPlayerContentInset
                } else {
                    hiddenMiniPlayerContentInset
                },
                miniPlayerInsets.contentBottomInset,
            )
        val miniPlayerContentInset = {
            val animatedInset =
                if (hasBottomNavigation) {
                    hiddenMiniPlayerContentInset +
                        (visibleMiniPlayerContentInset - hiddenMiniPlayerContentInset) * navigationVisibilityProgress.value
                } else {
                    hiddenMiniPlayerContentInset
                }
            maxOf(animatedInset, miniPlayerInsets.contentBottomInset)
        }
        val floatingActionsMinInset =
            maxOf(navigationBottomInset, safeBottomPadding) -
                if (hasBottomNavigation) navigationBottomInset else 0.dp
        val miniPlayerRailPadding = {
            if (
                adaptiveFormFactor == AdaptiveFormFactor.TOUCH &&
                useNavigationRail
            ) {
                WideNavigationRailCollapsedWidth * navigationVisibilityProgress.value
            } else {
                0.dp
            }
        }
        val menuAnchor = rememberCursorContextMenuState()
        val navigationMotion = rememberNavigationMotion()
        // Stretch overscroll re-renders the whole list into an offscreen layer every frame at the edges.
        val overscrollFactory = LocalOverscrollFactory.current

        var tvAppHasFocus by remember { mutableStateOf(false) }
        var tvFocusDrops by remember { mutableIntStateOf(0) }
        val latestShouldShowNavigationBar by rememberUpdatedState(shouldShowNavigationBar)
        val latestUseNavigationRail by rememberUpdatedState(useNavigationRail)
        val tvAppHasFocusProvider = remember { { tvAppHasFocus } }
        val tvFocusDropsProvider = remember { { tvFocusDrops } }
        val tvNavigationFocusFallback =
            remember(selectedRailFocusRequester) {
                {
                    latestShouldShowNavigationBar && latestUseNavigationRail &&
                        runCatching { selectedRailFocusRequester.requestFocus() }.getOrDefault(false)
                }
            }
        val isGuestPlaybackLocked by AndroidListenTogetherManager.isGuestPlaybackLockedFlow.collectAsState()
        NavigationContentProvider(
            miniPlayerTargetContentInset,
            LocalTvAppHasFocus provides tvAppHasFocusProvider,
            LocalTvFocusDrops provides tvFocusDropsProvider,
            LocalTvNavigationFocusFallback provides tvNavigationFocusFallback,
            LocalIsGuestPlaybackLocked provides isGuestPlaybackLocked,
            LocalOverscrollFactory provides overscrollFactory,
            LocalNavigator provides navigator,
            LocalNavigationContainerState provides navigator.state.containers,
            LocalPlaybackController provides playbackController,
            LocalDownloadedSongIds provides downloadedSongIds,
            LocalPlayerConnection provides playerConnection,
            LocalPlayerSession provides playerConnection,
            LocalPlayerPlatform provides playerPlatform,
            LocalListenTogetherManager provides listenTogetherManager,
            LocalIsTv provides isAndroidTv,
            LocalUseDesktopUi provides useDesktopUi,
            LocalContextMenuAnchor provides menuAnchor,
            LocalMouseScrollFactors provides rememberMouseScrollFactors(),
            LocalPlaylistAdder provides addToPlaylist,
            LocalYouTubeLook provides true,
            LocalUsesAppHeader provides usesAppHeader,
            LocalTabTopBarHeight provides if (showsAppHeader) appHeaderHeight(lowWindow) else TabTopBarHeight,
        ) {
            val appAccountButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                val accountName = authManager.accountName
                val accountThumbnail = authManager.accountThumbnail
                var showAccountMenu by remember { mutableStateOf(false) }
                val updatePending = stringResource(Res.string.update_pending)
                Box {
                    IconButton(
                        onClick = { showAccountMenu = true },
                        modifier =
                            (
                                if (hasPendingUpdate) {
                                    buttonModifier.semantics { stateDescription = updatePending }
                                } else {
                                    buttonModifier
                                }
                            ).tvFocusHighlight(
                                CircleShape,
                                scale = 1.08f,
                                bringIntoView = false,
                            ).navigationPopupSource(),
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        TopBarProfileAvatar(
                            accountName = accountName,
                            accountThumbnail = accountThumbnail,
                            hasPendingUpdate = hasPendingUpdate,
                        )
                    }
                    if (showAccountMenu) {
                        AccountMenu(
                            onClose = { showAccountMenu = false },
                            onNavigateToLogin = { navigator.navigate(Screen.Login) },
                            onNavigateToTokenLogin = { navigator.navigate(Screen.TokenLogin) },
                            onNavigateToSwitchChannel = {
                                navigator.navigate(Screen.SwitchChannel)
                            },
                            onNavigateToStatistics = { navigator.navigate(Screen.Statistics) },
                            onNavigateToIntegrations = { navigator.navigate(Screen.Integrations) },
                            onNavigateToSettings = { navigator.navigate(Screen.Settings) },
                            onNavigateToVideos = {
                                context.startActivitySafely(Intent(context, VideoLibraryActivity::class.java))
                            },
                            onLogout = signOut,
                        )
                    }
                }
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (isAndroidTv) Modifier.onFocusChanged { tvAppHasFocus = it.hasFocus }.focusGroup() else Modifier)
                    .contextMenuAnchor(menuAnchor)
                    .drawBehind {
                        val left = horizontalSystemBars.getLeft(this, layoutDirection).toFloat()
                        val right = horizontalSystemBars.getRight(this, layoutDirection).toFloat()
                        if (left > 0f) drawRect(appBackground, size = Size(left, size.height))
                        if (right > 0f) drawRect(appBackground, topLeft = Offset(size.width - right, 0f), size = Size(right, size.height))
                    },
            ) {
                DesktopCaptionBar(
                    enabled = hasDesktopCaption,
                    darkTheme = true,
                    color = appBackground,
                ) {
                    val captionSize = with(LocalDensity.current) { captionHeight.toDp() }
                    appAccountButton(Modifier.size(captionSize).systemGestureExclusion())
                    BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (currentRoute != Screen.Search) {
                            if (maxWidth < 240.dp) {
                                IconButton(
                                    onClick = { navigator.navigateToRoot(Screen.Search) },
                                    modifier = Modifier.size(captionSize).systemGestureExclusion(),
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(MegaPlayerIcons.Outlined.Search, contentDescription = stringResource(Res.string.search))
                                }
                            } else {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth(0.6f)
                                            .height(captionSize)
                                            .systemGestureExclusion()
                                            .clickable { navigator.navigateToRoot(Screen.Search) }
                                            .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(MegaPlayerIcons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(stringResource(Res.string.search), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                ListenTogetherPlaybackRequestHandler(playerConnection)
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .then(
                            if (hasDesktopCaption) {
                                Modifier.consumeWindowInsets(WindowInsets.captionBar)
                            } else {
                                Modifier.windowInsetsPadding(WindowInsets.captionBar)
                            },
                        ),
                ) {
                    // BoxWithConstraints can still report the previous density's height when the pixel size stays the same.
                    val maxHeight = with(density) { constraints.maxHeight.toDp() }

                    val playerBottomSheetState =
                        rememberBottomSheetState(
                            dismissedBound = 0.dp,
                            collapsedBound = miniPlayerCollapsedBound,
                            expandedBound = maxHeight,
                            initialAnchor = DISMISSED_ANCHOR,
                        )
                    var lyricsSettingsOpenId by rememberSaveable { mutableLongStateOf(0L) }
                    ContentUndoHintsSnackbar(snackbarHostState) { page ->
                        coroutineScope.launch {
                            if (hasMedia) playerBottomSheetState.collapseSoft()
                            navigator.navigate(page.settingsPage?.let { Screen.SettingsPage(it) } ?: Screen.ListenTogetherBlockedUsers)
                        }
                    }
                    val calculateFloatingActionsBottomInset by rememberUpdatedState {
                        if (shouldShowMiniPlayer) {
                            (miniPlayerContentInset() - (miniPlayerCollapsedBound - playerBottomSheetState.value).coerceAtLeast(0.dp))
                                .coerceAtLeast(floatingActionsMinInset)
                        } else {
                            miniPlayerContentInset()
                        }
                    }
                    // Nav entries retain this State; keep its identity stable while updating the inputs.
                    // Read the sheet offset lazily so animation frames do not recompose the app root.
                    val floatingActionsBottomInset = remember { derivedStateOf { calculateFloatingActionsBottomInset() } }
                    var focusPlayPauseOnPlayerExpand by remember { mutableStateOf(false) }
                    var pendingOpenPlayer by rememberSaveable { mutableStateOf(false) }
                    val miniPlayerFocusRequester = remember { FocusRequester() }
                    val youtubeMusicLabel = stringResource(Res.string.youtube_music)
                    val focusManager = LocalFocusManager.current
                    val keyboardController = LocalSoftwareKeyboardController.current
                    val hapticManager = rememberMegaPlayerHaptics()

                    val isPlayerExpandedOrExpanding by remember(playerBottomSheetState) {
                        derivedStateOf {
                            playerBottomSheetState.isExpanded || playerBottomSheetState.progress > 0f
                        }
                    }

                    LaunchedEffect(isPlaying) { if (isPlaying) InAppVideo.close(context) }
                    LaunchedEffect(isPlayerExpandedOrExpanding) {
                        isMusicPlayerOpen = isPlayerExpandedOrExpanding
                        // The song takes the place of the video as soon as it is opened.
                        if (isMusicPlayerOpen) InAppVideo.close(context)
                    }

                    val contentObscured by remember(playerBottomSheetState) {
                        derivedStateOf { playerBackgroundOpaque && playerBottomSheetState.isSettledExpanded }
                    }
                    val libraryNeeded =
                        currentRoute == Screen.Library || (currentRoute is Screen.Playlist && isHistoryPlaylistId(currentRoute.id))
                    val libraryActive = libraryNeeded && !contentObscured
                    LifecycleStartEffect(libraryViewModel, libraryActive) {
                        libraryViewModel.shared.setActive(libraryActive)
                        onStopOrDispose { libraryViewModel.shared.setActive(false) }
                    }
                    val listenTogetherVisible = currentRoute == Screen.ListenTogether && !isPlayerExpandedOrExpanding
                    LifecycleResumeEffect(listenTogetherVisible) {
                        AndroidListenTogetherManager.setScreenVisible(listenTogetherVisible)
                        onPauseOrDispose { AndroidListenTogetherManager.setScreenVisible(false) }
                    }

                    val isPlayerExpanded = playerBottomSheetState.isExpanded
                    var lyricsVisible by remember { mutableStateOf(false) }
                    val hasActiveImport by remember {
                        PlaylistImportStatusManager.activeImport
                            .map { it != null }
                            .distinctUntilChanged()
                    }.collectAsState(initial = false)
                    MegaPlayerKeepScreenOnEffect(
                        isPlayerExpanded = isPlayerExpanded,
                        isPlaying = isPlaying,
                        lyricsVisible = lyricsVisible,
                        isImportRoute = currentRoute in setOf(Screen.PlaylistImport, Screen.BackupRestore),
                    )
                    LaunchedEffect(isPlayerExpanded, isLandscape) {
                        if (isPlayerExpanded) {
                            playerConnection.ensureConnected()
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                        }
                    }

                    DisposableEffect(lifecycleOwner, isPlayerExpanded) {
                        val observer =
                            LifecycleEventObserver { _, event ->
                                if (event == Lifecycle.Event.ON_RESUME && isPlayerExpanded) {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                }
                            }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    LaunchedEffect(Unit) {
                        playerBottomSheetState.snapTo(0.dp)
                    }

                    LaunchedEffect(incomingIntent) {
                        val intent = incomingIntent ?: return@LaunchedEffect
                        if (intent.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
                            if (section == AppSection.TikTok) YouTubeSection.select(context, AppSection.Music)
                            playerConnection.playFromSearch(
                                voiceSearchRequest(intent.getStringExtra(SearchManager.QUERY).orEmpty(), intent.extras),
                            )
                            onIncomingIntentConsumed(intent)
                            return@LaunchedEffect
                        }
                        if (intent.action == MainActivity.ACTION_VIDEO) {
                            InAppVideo.expand()
                            onIncomingIntentConsumed(intent)
                            return@LaunchedEffect
                        }
                        val destination = intent.toIncomingDestination()
                        if (!Settings.shared.listenTogetherEnabled &&
                            (destination is IncomingDestination.ListenTogether || destination == IncomingDestination.ListenTogetherRoom)
                        ) {
                            onIncomingIntentConsumed(intent)
                            return@LaunchedEffect
                        }
                        if (destination != null && destination !is IncomingDestination.Search) {
                            pendingSearchQuery = null
                        }
                        if (destination != null && destination !is IncomingDestination.Player &&
                            destination !is IncomingDestination.PlayVideo && destination !is IncomingDestination.PlaySearch
                        ) {
                            pendingOpenPlayer = false
                            if (hasMedia) playerBottomSheetState.collapseSoft()
                        }
                        if (destination != null) {
                            PlaylistCollaboration.offerInvite((destination as? IncomingDestination.Playlist)?.link)
                        }
                        // The site leaves no room for the player of the song.
                        if (section == AppSection.TikTok && destination?.isMusic == true) {
                            YouTubeSection.select(context, AppSection.Music)
                        }
                        when (destination) {
                            null -> {}

                            IncomingDestination.Home -> {
                                navigator.navigateToRoot(Screen.Home)
                            }

                            is IncomingDestination.TikTok -> {
                                YouTubeSection.startTikTok = destination.url
                                YouTubeSection.select(context, AppSection.TikTok)
                                navigator.navigateToRoot(Screen.Home)
                            }

                            IncomingDestination.Library -> {
                                navigator.navigateToRoot(Screen.Library)
                            }

                            IncomingDestination.Downloads -> {
                                navigator.navigate(Screen.Downloads)
                            }

                            IncomingDestination.CancelAllDownloads -> {
                                pendingCancelAllDownloads = true
                                navigator.navigate(Screen.Downloads)
                            }

                            IncomingDestination.ListenTogetherRoom -> {
                                pendingRoomCode = null
                                navigator.navigate(Screen.ListenTogether)
                            }

                            is IncomingDestination.Updates -> {
                                destination.installError?.let { error ->
                                    AppUpdateManager.restoreInstallFailure(error, destination.attemptToken)
                                }
                                navigator.navigate(Screen.UpdateDetails)
                            }

                            IncomingDestination.Settings -> {
                                navigator.navigate(Screen.Settings)
                            }

                            IncomingDestination.Login -> {
                                navigator.navigate(Screen.Login)
                            }

                            IncomingDestination.BackupRestore -> {
                                navigator.navigate(Screen.BackupRestore)
                            }

                            IncomingDestination.Recognition -> {
                                navigator.navigate(Screen.Recognition)
                            }

                            IncomingDestination.LastFm -> {
                                navigator.navigate(Screen.LastFm)
                            }

                            IncomingDestination.Player -> {
                                pendingOpenPlayer = true
                            }

                            is IncomingDestination.Search -> {
                                YouTubeSection.select(context, AppSection.Music)
                                pendingSearchQuery = destination.query
                                navigator.navigateToRoot(Screen.Search)
                            }

                            is IncomingDestination.PlaySearch -> {
                                val songs =
                                    runCatching {
                                        GlobalYouTubeRepository.instance
                                            .searchFiltered(destination.query, SearchFilter.SONG)
                                            .items
                                            .filterIsInstance<SongItem>()
                                    }.getOrDefault(emptyList())
                                if (songs.isNotEmpty()) {
                                    playerConnection.playQueue(songs, finite = true)
                                } else {
                                    YouTubeSection.select(context, AppSection.Music)
                                    pendingSearchQuery = destination.query
                                    pendingOpenPlayer = false
                                    if (hasMedia) playerBottomSheetState.collapseSoft()
                                    navigator.navigateToRoot(Screen.Search)
                                }
                            }

                            is IncomingDestination.Album -> {
                                navigator.navigate(Screen.Album(destination.id))
                            }

                            is IncomingDestination.Artist -> {
                                navigator.navigate(Screen.Artist(destination.id))
                            }

                            is IncomingDestination.Podcast -> {
                                navigator.navigate(Screen.Podcast(destination.id))
                            }

                            is IncomingDestination.Playlist -> {
                                navigator.navigate(Screen.Playlist(destination.id))
                            }

                            is IncomingDestination.AutoPlaylist -> {
                                navigator.navigate(Screen.AutoPlaylist(destination.type))
                            }

                            is IncomingDestination.Browse -> {
                                navigator.navigate(Screen.Browse(destination.id, destination.params, destination.title))
                            }

                            is IncomingDestination.ListenTogether -> {
                                pendingRoomCode = destination.roomCode
                                pendingOpenPlayer = false
                                if (hasMedia) playerBottomSheetState.collapseSoft()
                                navigator.navigate(Screen.ListenTogether)
                            }

                            is IncomingDestination.PlaylistImport -> {
                                navigator.navigate(Screen.PlaylistImport)
                                destination.resultMessage?.let { message ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(message) }
                                }
                            }

                            is IncomingDestination.PlayVideo -> {
                                val song =
                                    incomingPlaybackSong?.await() ?: resolveIncomingPlaybackSong(
                                        videoId = destination.videoId,
                                        fallbackArtist = youtubeMusicLabel,
                                        loadMetadata = GlobalYouTubeRepository.instance::getSongMetadata,
                                        loadPlayerInformation = GlobalYouTubeRepository.instance::getSongPlayerInformation,
                                    )
                                playerConnection.playSong(song, "", startPositionMs = destination.startPositionMs)
                            }
                        }
                        onIncomingIntentConsumed(intent)
                    }

                    LaunchedEffect(pendingOpenPlayer, hasMedia) {
                        if (pendingOpenPlayer && hasMedia) {
                            playerBottomSheetState.expandSoft()
                            pendingOpenPlayer = false
                        }
                    }

                    LaunchedEffect(miniPlayerCollapsedBound) {
                        if (hasMedia && !playerBottomSheetState.isExpanded &&
                            playerBottomSheetState.targetAnchor != EXPANDED_ANCHOR
                        ) {
                            playerBottomSheetState.collapse(
                                spring(dampingRatio = 0.9f, stiffness = 700f),
                            )
                        }
                    }

                    LaunchedEffect(currentSong?.id) {
                        when {
                            !hasMedia -> {
                                playerBottomSheetState.dismiss()
                            }

                            else -> {
                                if (hasMedia && !playerBottomSheetState.isExpanded &&
                                    playerBottomSheetState.targetAnchor != EXPANDED_ANCHOR
                                ) {
                                    playerBottomSheetState.collapseSoft()
                                }
                            }
                        }
                    }

                    Box(Modifier.fillMaxSize()) {
                        val playerHandlesBack by remember(playerBottomSheetState) {
                            derivedStateOf { playerBottomSheetState.progress > 0.2f && !playerBottomSheetState.isDismissed }
                        }
                        val routeBackDispatcher = rememberNavigationEventDispatcherOwner(enabled = !playerHandlesBack)
                        val hostDefaults = LocalHostDefaultProvider.current
                        val routeHostDefaults =
                            remember(hostDefaults, routeBackDispatcher) {
                                object : HostDefaultProvider {
                                    override fun <T> getHostDefault(key: HostDefaultKey<T>): T {
                                        if (key == NavigationEventDispatcherOwnerHostDefaultKey) {
                                            @Suppress("UNCHECKED_CAST")
                                            return routeBackDispatcher as T
                                        }
                                        return hostDefaults.getHostDefault(key)
                                    }
                                }
                            }
                        CompositionLocalProvider(
                            LocalContentObscured provides contentObscured,
                            LocalPlayerExpanded provides isPlayerExpanded,
                            LocalPlayerExpandedOrExpanding provides isPlayerExpandedOrExpanding,
                            LocalImmersiveContent provides immersiveContent,
                        ) {
                            MegaPlayerNavigationScaffold(
                                navigator = navigator,
                                navigationState = navigationState,
                                adaptiveLayout = adaptiveLayout,
                                navigationSuiteType = navigationSuiteType,
                                navigationVisible = shouldShowNavigationBar,
                                containerColor = MaterialTheme.colorScheme.surface,
                                onSearchLongClick = { navigator.openRecognition() },
                                searchInHeader = usesAppHeader,
                                selectedItemFocusRequester = selectedRailFocusRequester,
                                bottomExitFocusRequester =
                                    if (shouldRenderMiniPlayer) {
                                        miniPlayerFocusRequester
                                    } else {
                                        FocusRequester.Cancel
                                    },
                                contentFocusRequester = contentFocusRequester,
                                acceptsFocus = { !railFocusGate.closed },
                                onScrollToTop = ::requestScrollToTop,
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .windowInsetsPadding(horizontalSystemBars.only(WindowInsetsSides.Horizontal))
                                        .focusProperties {
                                            onEnter = {
                                                if (isPlayerExpandedOrExpanding) {
                                                    cancelFocusChange()
                                                } else if (isAndroidTv && requestedFocusDirection == FocusDirection.Down) {
                                                    // The focused item disappeared, so Android restarts from the first one, which is in the rail.
                                                    tvFocusDrops++
                                                }
                                            }
                                        }.focusGroup()
                                        .graphicsLayer {
                                            alpha =
                                                if (contentObscured) {
                                                    0f
                                                } else {
                                                    1f
                                                }
                                        }.then(
                                            if (isPlayerExpandedOrExpanding) {
                                                Modifier.clearAndSetSemantics { }
                                            } else {
                                                Modifier
                                            },
                                        ),
                            ) {
                                Column(
                                    // Measure the full content slot before the import card and top inset reduce the scaffold.
                                    Modifier
                                        .fillMaxSize()
                                        .onSizeChanged { size ->
                                            if (hasBottomNavigation) {
                                                navigationBarContentInset =
                                                    calculateNavigationContentInset(maxHeight, with(density) { size.height.toDp() })
                                            }
                                        }.then(
                                            if (hasActiveImport) {
                                                Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    PlaylistImportProgressCard()
                                    var lastVisibleTopBarRoute by remember { mutableStateOf(navigationState.topLevelRoute) }
                                    val displayedTopBarRoute =
                                        if (shouldShowTopBar) navigationState.topLevelRoute else lastVisibleTopBarRoute
                                    SideEffect {
                                        if (shouldShowTopBar) {
                                            lastVisibleTopBarRoute = navigationState.topLevelRoute
                                        }
                                    }
                                    val topBarEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                                    @Suppress("UnusedMaterial3ScaffoldPaddingParameter")
                                    Scaffold(
                                        containerColor = Color.Transparent,
                                        contentWindowInsets = WindowInsets(0),
                                        topBar = {
                                            AnimatedVisibility(
                                                visible = shouldShowTopBar,
                                                modifier =
                                                    if (usesDirectionalNavigation) {
                                                        Modifier
                                                            .onFocusChanged {
                                                                if (it.hasFocus) {
                                                                    coroutineScope.launch {
                                                                        topAppBarScrollBehavior.state.resetHeightOffset()
                                                                    }
                                                                }
                                                            }.focusProperties {
                                                                // The rail's first item is closer to the bar than the page's restored item.
                                                                onExit = {
                                                                    if (requestedFocusDirection == FocusDirection.Down) {
                                                                        contentFocusRequester.requestFocus()
                                                                    }
                                                                }
                                                            }.focusGroup()
                                                    } else {
                                                        Modifier
                                                    },
                                                enter = if (navigationMotion.enabled) fadeIn(topBarEffectsSpec) else EnterTransition.None,
                                                exit = if (navigationMotion.enabled) fadeOut(topBarEffectsSpec) else ExitTransition.None,
                                            ) {
                                                val isOffline = !playbackNetworkState.connected
                                                if (showsAppHeader) {
                                                    val actions = rememberYouTubeActions(navigator)
                                                    AppHeader(
                                                        section = section,
                                                        state = headerState,
                                                        lowWindow = lowWindow,
                                                        onSection = actions.onSection,
                                                        onNotifications = actions.onNotifications,
                                                        onSearch = actions.onSearch,
                                                        onRecognize =
                                                            if (inMusic && Settings.shared.voiceSearchEnabled) {
                                                                {
                                                                    hapticManager.perform(HapticEvent.LONG_PRESS)
                                                                    navigator.openRecognition()
                                                                }
                                                            } else {
                                                                null
                                                            },
                                                        status =
                                                            when {
                                                                isOffline -> {
                                                                    AppHeaderStatus(stringResource(Res.string.offline_mode))
                                                                }

                                                                hasPendingUpdate -> {
                                                                    AppHeaderStatus(
                                                                        stringResource(Res.string.update_pending),
                                                                        isWarning = true,
                                                                    ) {
                                                                        navigator.navigate(Screen.UpdateDetails)
                                                                    }
                                                                }

                                                                else -> {
                                                                    null
                                                                }
                                                            },
                                                        menu = if (section == AppSection.TikTok) ({ TikTokMenu() }) else null,
                                                    )
                                                    return@AnimatedVisibility
                                                }
                                                // Offline the update cannot be fetched anyway, and the account badge still shows it.
                                                val showUpdateWarning =
                                                    hasPendingUpdate && displayedTopBarRoute == Screen.Home && !isOffline
                                                // On phones the status text needs the space the app name would take.
                                                val showAppName =
                                                    adaptiveLayout.widthBreakpoint != AdaptiveWidthBreakpoint.COMPACT ||
                                                        !showUpdateWarning
                                                val topBarTitle: @Composable () -> Unit = {
                                                    AppTitleWithUpdateWarning(
                                                        title = {
                                                            when (displayedTopBarRoute) {
                                                                Screen.Home -> {
                                                                    HomeTitle(showName = showAppName)
                                                                }

                                                                Screen.Library -> {
                                                                    TopBarTitle(stringResource(Res.string.filter_library))
                                                                }

                                                                Screen.EasterEgg -> {
                                                                    TopBarTitle(
                                                                        stringResource(Res.string.mysterious_fourth_tab),
                                                                    )
                                                                }

                                                                else -> {}
                                                            }
                                                        },
                                                        showWarning = showUpdateWarning,
                                                    )
                                                }
                                                val topBarSubtitle: @Composable () -> Unit = {
                                                    if (displayedTopBarRoute == Screen.Home && isOffline) {
                                                        Text(
                                                            stringResource(Res.string.offline_mode),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                                // The desktop rail already lists these destinations, so the app bar must not repeat them.
                                                val railScreens =
                                                    if (useDesktopUi) {
                                                        visibleSidebarScreens(
                                                            Settings.shared.sidebarNavItems,
                                                        )
                                                    } else {
                                                        emptyList()
                                                    }
                                                val topBarActions: @Composable RowScope.() -> Unit = {
                                                    if (displayedTopBarRoute in setOf(Screen.Home, Screen.Library) &&
                                                        Screen.History !in railScreens
                                                    ) {
                                                        IconButton(
                                                            onClick = { navigator.navigate(Screen.History) },
                                                            modifier =
                                                                Modifier.tvFocusHighlight(
                                                                    CircleShape,
                                                                    scale = 1.08f,
                                                                    bringIntoView = false,
                                                                ),
                                                        ) {
                                                            Icon(
                                                                MegaPlayerIcons.Outlined.MusicHistory,
                                                                contentDescription = stringResource(Res.string.menu_history),
                                                                modifier = Modifier.size(24.dp),
                                                            )
                                                        }
                                                    }
                                                    if (displayedTopBarRoute == Screen.Library) {
                                                        LibraryDownloadsTopBarAction(
                                                            downloadManager = downloadManager,
                                                            onClick = { navigator.navigate(Screen.Downloads) },
                                                        )
                                                    }
                                                    if (Settings.shared.devtoolsUnlocked) {
                                                        IconButton(
                                                            onClick = { navigator.navigate(Screen.Devtools) },
                                                            modifier =
                                                                Modifier.tvFocusHighlight(
                                                                    CircleShape,
                                                                    scale = 1.08f,
                                                                    bringIntoView = false,
                                                                ),
                                                        ) {
                                                            Icon(
                                                                MegaPlayerIcons.Outlined.Settings,
                                                                contentDescription = stringResource(Res.string.devtools_title),
                                                                modifier = Modifier.size(24.dp),
                                                            )
                                                        }
                                                    }
                                                    if (Settings.shared.listenTogetherEnabled && Screen.ListenTogether !in railScreens) {
                                                        IconButton(
                                                            onClick = { navigator.navigate(Screen.ListenTogether) },
                                                            modifier =
                                                                Modifier.tvFocusHighlight(
                                                                    CircleShape,
                                                                    scale = 1.08f,
                                                                    bringIntoView = false,
                                                                ),
                                                        ) {
                                                            Icon(
                                                                MegaPlayerIcons.Outlined.Group,
                                                                contentDescription = stringResource(Res.string.listen_together),
                                                                modifier = Modifier.size(24.dp),
                                                            )
                                                        }
                                                    }
                                                    if (!hasDesktopCaption) {
                                                        appAccountButton(Modifier)
                                                    }
                                                }
                                                TopAppBar(
                                                    expandedHeight = TabTopBarHeight,
                                                    navigationIcon = {
                                                    },
                                                    title = topBarTitle,
                                                    subtitle = topBarSubtitle,
                                                    actions = topBarActions,
                                                    scrollBehavior = topAppBarScrollBehavior,
                                                    colors =
                                                        TopAppBarDefaults.topAppBarColors(
                                                            containerColor =
                                                                MaterialTheme.colorScheme.surfaceContainer,
                                                            scrolledContainerColor =
                                                                MaterialTheme.colorScheme.surfaceContainer,
                                                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                                                            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        ),
                                                )
                                            }
                                        },
                                        modifier =
                                            Modifier
                                                .nestedScroll(
                                                    if (showsAppHeader) {
                                                        headerState.connection
                                                    } else {
                                                        topAppBarScrollBehavior.nestedScrollConnection
                                                    },
                                                ),
                                    ) { _ ->
                                        // Top-level tabs apply tabContentTopPadding() directly; consuming scaffoldPadding strips
                                        // status-bar insets from exiting detail screens during back transitions.
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
                                        ) {
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .fillMaxSize(),
                                            ) {
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .fillMaxSize()
                                                            .then(
                                                                if (!isAndroidTv) {
                                                                    Modifier
                                                                        .focusProperties { canFocus = !isPlayerExpanded }
                                                                        .focusGroup()
                                                                } else {
                                                                    Modifier.tvSkipRailVertically(railFocusGate)
                                                                },
                                                            ).then(
                                                                if (useNavigationRail && shouldShowNavigationBar) {
                                                                    Modifier.focusProperties {
                                                                        onExit = {
                                                                            when (requestedFocusDirection) {
                                                                                directionToNavigationRail -> {
                                                                                    selectedRailFocusRequester.requestFocus()
                                                                                }

                                                                                // Nothing sits past this edge, so the search would pick the top bar.
                                                                                directionFromNavigationRail -> {
                                                                                    if (isAndroidTv) cancelFocusChange()
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                } else {
                                                                    Modifier
                                                                },
                                                            )
                                                            // A separate group, because the restorer replaces an exit rule set on its own group.
                                                            .focusGroup()
                                                            .focusRequester(contentFocusRequester)
                                                            .focusRestorer()
                                                            .focusGroup(),
                                                ) {
                                                    val navEntryProvider =
                                                        remember(
                                                            navigator,
                                                            authManager,
                                                            context,
                                                            coroutineScope,
                                                            floatingActionsBottomInset,
                                                            homeScrollToTopEvents,
                                                            libraryScrollToTopEvents,
                                                            libraryViewModel,
                                                        ) {
                                                            getEntryProvider(
                                                                navigator,
                                                                { pendingSearchQuery },
                                                                { pendingSearchQuery = null },
                                                                { pendingRoomCode },
                                                                { pendingCancelAllDownloads },
                                                                { pendingCancelAllDownloads = false },
                                                                floatingActionsBottomInset,
                                                                homeScrollToTopEvents,
                                                                libraryScrollToTopEvents,
                                                                libraryViewModel,
                                                                onSearchResultsVisible = { searchResultsVisible = it },
                                                                onSearchInApp = { query ->
                                                                    YouTubeSection.select(context, AppSection.Music)
                                                                    pendingSearchQuery = query
                                                                    navigator.navigateToRoot(Screen.Search)
                                                                },
                                                                onSignOut = signOut,
                                                                hasPendingUpdate = { latestPendingUpdate },
                                                            )
                                                        }
                                                    CompositionLocalProvider(LocalHostDefaultProvider provides routeHostDefaults) {
                                                        RootExitBackHandler(
                                                            enabled = !navigator.canGoBack && !playerHandlesBack,
                                                            onExit = onExitApp,
                                                        )
                                                        NavSharedTransitionLayout(Modifier.fillMaxSize(), Alignment.TopCenter) {
                                                            val onBack: () -> Unit = {
                                                                if (navigator.goBack() &&
                                                                    !navigationState.topLevelRoute.isVisibleNavigationScreen()
                                                                ) {
                                                                    val target = resolveAndPersistStartupScreen()
                                                                    navigationState.startRoute = target
                                                                    navigator.navigate(target)
                                                                }
                                                            }
                                                            val sceneState =
                                                                rememberSceneState(
                                                                    entries =
                                                                        navigationState.toEntries(navEntryProvider) {
                                                                            listOf(rememberDetailViewModelNavEntryDecorator())
                                                                        },
                                                                    sceneStrategies = remember { listOf(DialogSceneStrategy()) },
                                                                    onBack = onBack,
                                                                )
                                                            val backState = rememberNavigationEventState(sceneState)
                                                            val input = navigationState.containers.input
                                                            val backInProgress =
                                                                backState.transitionState is NavigationEventTransitionState.InProgress
                                                            SideEffect {
                                                                if (backInProgress) {
                                                                    input.beginBack()
                                                                } else {
                                                                    input.reset()
                                                                }
                                                            }
                                                            NavigationBackHandler(
                                                                sceneState = sceneState,
                                                                state = backState,
                                                                onBackCancelled = { input.cancelBack() },
                                                                onBackCompleted = onBack,
                                                            )
                                                            NavDisplay(
                                                                sceneState = sceneState,
                                                                navigationEventState = backState,
                                                                modifier =
                                                                    if (useDesktopUi) {
                                                                        Modifier
                                                                            .widthIn(
                                                                                max = DesktopContentMaxWidth,
                                                                            ).fillMaxSize()
                                                                    } else {
                                                                        Modifier
                                                                    },
                                                                transitionSpec = {
                                                                    val source =
                                                                        initialState.entries.lastOrNull()?.metadata?.get(
                                                                            NAVIGATION_ROUTE_METADATA_KEY,
                                                                        ) as? Screen
                                                                    val destination =
                                                                        targetState.entries.lastOrNull()?.metadata?.get(
                                                                            NAVIGATION_ROUTE_METADATA_KEY,
                                                                        ) as? Screen
                                                                    navigationMotion.transition(
                                                                        navigationState.containers.pagePattern(source, destination),
                                                                        origin = navigationState.containers.pageOrigin(destination),
                                                                    )
                                                                },
                                                                popTransitionSpec = {
                                                                    val source =
                                                                        targetState.entries.lastOrNull()?.metadata?.get(
                                                                            NAVIGATION_ROUTE_METADATA_KEY,
                                                                        ) as? Screen
                                                                    val destination =
                                                                        initialState.entries.lastOrNull()?.metadata?.get(
                                                                            NAVIGATION_ROUTE_METADATA_KEY,
                                                                        ) as? Screen
                                                                    navigationMotion.transition(
                                                                        navigationState.containers.pagePattern(source, destination),
                                                                        isPop = true,
                                                                        origin = navigationState.containers.pageOrigin(destination),
                                                                    )
                                                                },
                                                                predictivePopTransitionSpec = {
                                                                    val source =
                                                                        targetState.entries.lastOrNull()?.metadata?.get(
                                                                            NAVIGATION_ROUTE_METADATA_KEY,
                                                                        ) as? Screen
                                                                    val destination =
                                                                        initialState.entries.lastOrNull()?.metadata?.get(
                                                                            NAVIGATION_ROUTE_METADATA_KEY,
                                                                        ) as? Screen
                                                                    navigationMotion.predictiveBackTransition(
                                                                        navigationState.containers.pagePattern(source, destination),
                                                                        navigationState.containers.pageOrigin(destination),
                                                                    )
                                                                },
                                                            )
                                                        }
                                                    }
                                                }

                                                installedReleaseNotes?.let { release ->
                                                    ReleaseNotesSheet(
                                                        release = release,
                                                        onDismiss = {
                                                            installedReleaseNotes = null
                                                            AppUpdateManager.clearPendingRelease()
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        VideoSheet(
                            actions = rememberYouTubeActions(navigator),
                            collapsedBottom = {
                                val hidden = safeBottomPadding
                                if (shouldHideMiniPlayerForIme) {
                                    // Below the screen, out of the way of the keyboard.
                                    -VideoMiniPlayerHeight
                                } else {
                                    hidden + (miniPlayerInsets.bottomOffset - hidden) * navigationVisibilityProgress.value
                                }
                            },
                            modifier = Modifier.zIndex(50f),
                        )

                        BottomSheet(
                            state = playerBottomSheetState,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .drawWithContent {
                                        val bottomInset =
                                            if (hasBottomNavigation && playerBottomSheetState.progress <= 0f) {
                                                navigationBottomInset.toPx()
                                            } else {
                                                0f
                                            }
                                        clipRect(bottom = (size.height - bottomInset).coerceAtLeast(0f)) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }.then(
                                        if (!isAndroidTv ||
                                            (isLandscape && (Settings.shared.immersivePlayer || playerBottomSheetState.progress > 0f))
                                        ) {
                                            Modifier
                                        } else {
                                            Modifier.windowInsetsPadding(horizontalSystemBars.only(WindowInsetsSides.Horizontal))
                                        },
                                    ).zIndex(
                                        if (playerBottomSheetState.isDismissed || !shouldShowMiniPlayer || immersiveContent.value) {
                                            -1f
                                        } else {
                                            1f
                                        },
                                    ),
                            collapsedHeaderHeight = miniPlayerHeight,
                            background = {
                                if (hasMedia && !playerBottomSheetState.isCollapsed) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .drawBehind {
                                                    if (!playerBackgroundOpaque || !playerBottomSheetState.isSettledExpanded) {
                                                        drawRect(Color.Black.copy(alpha = 0.5f))
                                                    }
                                                },
                                    )
                                }
                            },
                            prepareDismissal = {
                                val stopDismissedRequest = playerConnection.prepareDismissal()
                                val onComplete: () -> Unit = {
                                    hapticManager.perform(HapticEvent.CONFIRM)
                                    stopDismissedRequest()
                                }
                                onComplete
                            },
                            isCollapsedContentClickable = false,
                            isExpandable = true,
                            isDraggableWhenCollapsed = true,
                            preserveContentWhenCollapsed = true,
                            morphCollapsedContainer = true,
                            collapsedContent = {
                                if (shouldRenderMiniPlayer) {
                                    MiniPlayer(
                                        useDesktopLayout = useDesktopMiniPlayer,
                                        isVisible = !immersiveContent.value && !playerBottomSheetState.isDismissed,
                                        onExpand = {
                                            focusManager.clearFocus(force = true)
                                            keyboardController?.hide()
                                            focusPlayPauseOnPlayerExpand = false
                                            playerBottomSheetState.expandSoft()
                                        },
                                        onDpadExpand = {
                                            focusManager.clearFocus(force = true)
                                            keyboardController?.hide()
                                            focusPlayPauseOnPlayerExpand = true
                                            playerBottomSheetState.expandSoft()
                                        },
                                        onClose = { playerBottomSheetState.dismiss(playerConnection.prepareDismissal()) },
                                        bottomSheetState = playerBottomSheetState,
                                        cardFocusRequester = miniPlayerFocusRequester,
                                        modifier =
                                            Modifier
                                                .windowInsetsPadding(horizontalSystemBars.only(WindowInsetsSides.Horizontal))
                                                .semantics {
                                                    customActions =
                                                        listOf(
                                                            CustomAccessibilityAction(stopPlaybackLabel) {
                                                                playerBottomSheetState.dismiss(playerConnection.prepareDismissal())
                                                                true
                                                            },
                                                        )
                                                }.onPreviewKeyEvent { event ->
                                                    if (isAndroidTv && event.key == Key.DirectionUp) {
                                                        event.type == KeyEventType.KeyUp ||
                                                            contentFocusRequester.requestFocus(FocusDirection.Up)
                                                    } else {
                                                        false
                                                    }
                                                }.layout { measurable, constraints ->
                                                    val start = miniPlayerRailPadding().roundToPx()
                                                    val child = measurable.measure(constraints.offset(horizontal = -start))
                                                    layout(child.width + start, child.height) { child.placeRelative(start, 0) }
                                                },
                                    )
                                }
                            },
                        ) {
                            val playerLifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
                            // The full-screen player keeps the colours of the cover or of the system.
                            MaterialTheme(colorScheme = LocalPlayerDarkThemeColorScheme.current ?: MaterialTheme.colorScheme) {
                                PlayerScreen(
                                    isScreenVisible = playerLifecycleState.isAtLeast(Lifecycle.State.STARTED),
                                    showCollapseButton = usesDirectionalNavigation,
                                    supportsLandscapeLyricsExpansion = !usesDirectionalNavigation,
                                    supportsLandscapeOverlayControls = !usesDirectionalNavigation,
                                    viewModel = playerViewModel,
                                    bottomSheetState = playerBottomSheetState,
                                    requestPlayPauseFocus = focusPlayPauseOnPlayerExpand,
                                    onPlayPauseFocusRequested = { focusPlayPauseOnPlayerExpand = false },
                                    onLyricsVisibleChange = { lyricsVisible = it },
                                    onOpenLyricsSettings = { page ->
                                        playerBottomSheetState.collapseSoft()
                                        lyricsSettingsOpenId += 1
                                        navigator.navigate(
                                            Screen.SettingsPage(
                                                page = page,
                                                launchId = lyricsSettingsOpenId,
                                            ),
                                        )
                                    },
                                    onClose = {
                                        playerBottomSheetState.collapseSoft()
                                        if (usesDirectionalNavigation) {
                                            coroutineScope.launch {
                                                delay(250.milliseconds)
                                                val _ = runCatching { miniPlayerFocusRequester.requestFocus() }
                                            }
                                        }
                                    },
                                    onNavigateToAlbum = { albumId ->
                                        playerBottomSheetState.collapseSoft()
                                        navigator.navigate(Screen.Album(albumId))
                                    },
                                    onNavigateToArtist = { artistId ->
                                        playerBottomSheetState.collapseSoft()
                                        navigator.navigate(Screen.Artist(artistId))
                                    },
                                    onNavigateToListenTogether = {
                                        playerBottomSheetState.collapseSoft()
                                        navigator.navigate(Screen.ListenTogether)
                                    },
                                    onNavigateToIntegrations = {
                                        playerBottomSheetState.collapseSoft()
                                        navigator.navigate(Screen.Integrations)
                                    },
                                )
                            }
                        }
                    }

                    PlaylistSnackbarHost(
                        hostState = snackbarHostState,
                        modifier =
                            Modifier
                                .align(
                                    if (isPlayerExpandedOrExpanding) {
                                        Alignment.TopCenter
                                    } else {
                                        Alignment.BottomCenter
                                    },
                                ).windowInsetsPadding(
                                    if (isPlayerExpandedOrExpanding) {
                                        WindowInsets.statusBars
                                            .union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                                            .union(horizontalSystemBars.only(WindowInsetsSides.Horizontal))
                                    } else {
                                        horizontalSystemBars.only(WindowInsetsSides.Horizontal)
                                    },
                                ).padding(
                                    if (isPlayerExpandedOrExpanding) {
                                        PaddingValues(top = 12.dp, start = 16.dp, end = 16.dp)
                                    } else {
                                        PaddingValues(
                                            bottom =
                                                16.dp +
                                                    if (shouldRenderVideoBar) {
                                                        VideoMiniPlayerHeight + miniPlayerInsets.bottomOffset
                                                    } else {
                                                        miniPlayerCollapsedBound
                                                    },
                                        )
                                    },
                                ).zIndex(100f),
                    ) { snackbarData ->
                        DynamicNotificationPill(snackbarData)
                    }

                    PopupVisibility(visible = showContinuePlaybackPrompt) {
                        AlertDialog(
                            onDismissRequest = {
                                playerConnection.clearPendingContinuePlayback(consumePersistedState = true)
                                showContinuePlaybackPrompt = false
                            },
                            title = { Text(stringResource(Res.string.continue_playback_title)) },
                            text = {
                                Text(
                                    stringResource(
                                        Res.string.continue_playback_message,
                                        currentSong?.title.orEmpty(),
                                    ),
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        playerConnection.clearPendingContinuePlayback(consumePersistedState = false)
                                        showContinuePlaybackPrompt = false
                                        playerConnection.play()
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Text(stringResource(Res.string.play))
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        playerConnection.clearPendingContinuePlayback(consumePersistedState = true)
                                        showContinuePlaybackPrompt = false
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Text(stringResource(Res.string.action_not_now))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListenTogetherPlaybackRequestHandler(playerConnection: PlayerConnection) {
    var request by remember { mutableStateOf<ListenTogetherPlaybackRequest?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(playerConnection) {
        playerConnection.listenTogetherPlaybackRequests.collect { request = it }
    }

    PopupContent(request) { pending ->
        AlertDialog(
            onDismissRequest = { request = null },
            icon = {
                Icon(
                    imageVector = MegaPlayerIcons.Filled.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text(stringResource(Res.string.listen_together_guest_choice_title)) },
            text = { Text(stringResource(Res.string.listen_together_guest_choice_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        AndroidListenTogetherManager.suggestTrack(pending.song)
                        request = null
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.listen_together_guest_queue))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { request = null }, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.cancel))
                    }
                    TextButton(
                        onClick = {
                            request = null
                            scope.launch {
                                if (AndroidListenTogetherManager.leaveRoomAndWait()) {
                                    if (pending.queue.isNotEmpty()) {
                                        playerConnection.playQueue(
                                            pending.queue,
                                            pending.startIndex,
                                            pending.queueTitle,
                                            shuffleModeEnabled = pending.shuffleModeEnabled,
                                        )
                                    } else {
                                        playerConnection.playSong(pending.song, "")
                                    }
                                }
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(Res.string.listen_together_guest_solo))
                    }
                }
            },
        )
    }
}

@Composable
private fun TopBarProfileAvatar(
    accountName: String,
    accountThumbnail: String,
    hasPendingUpdate: Boolean,
) {
    Box(modifier = Modifier.size(30.dp)) {
        Box(
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (accountName.isNotEmpty() && accountThumbnail.isNotEmpty()) {
                val context = LocalContext.current
                val startupPresentation = LocalStartupPresentation.current
                var avatarReady by remember(accountThumbnail) { mutableStateOf(false) }
                var avatarLoaded by remember(accountThumbnail) { mutableStateOf(false) }
                SideEffect { startupPresentation?.avatarReady = avatarReady }
                val request =
                    remember(context, accountThumbnail) {
                        ImageRequest
                            .Builder(context)
                            .data(accountThumbnail)
                            .crossfade(false)
                            .build()
                    }
                if (!avatarLoaded) {
                    Icon(
                        MegaPlayerIcons.Outlined.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
                CoilAsyncImage(
                    model = request,
                    contentDescription = stringResource(Res.string.profile),
                    onSuccess = {
                        avatarLoaded = true
                        avatarReady = true
                    },
                    onError = { avatarReady = true },
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            } else {
                Icon(
                    MegaPlayerIcons.Outlined.AccountCircle,
                    contentDescription = stringResource(Res.string.profile),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        if (hasPendingUpdate) {
            Box(
                modifier =
                    Modifier
                        .size(14.dp)
                        .align(Alignment.TopEnd)
                        .background(MaterialTheme.colorScheme.error, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "!",
                    color = MaterialTheme.colorScheme.onError,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun TopBarTitle(text: String) {
    Text(
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.titleLargeEmphasized,
    )
}

@Composable
private fun AppTitleWithUpdateWarning(
    title: @Composable () -> Unit,
    showWarning: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        title()
        if (showWarning) {
            Text(
                text = stringResource(Res.string.updates_pending_parenthetical),
                modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun GitHubRelease.changelogSnippet(): String {
    val lines =
        body
            .orEmpty()
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .toList()
    val versionHeading =
        lines.indexOfFirst { line ->
            line.trimStart('#', ' ').startsWith("Version $version", ignoreCase = true)
        }
    val firstChangesHeading =
        lines.indexOfFirst { line ->
            line.startsWith('#') && !line.contains("maintenance mode", ignoreCase = true)
        }
    val startIndex =
        when {
            versionHeading >= 0 -> versionHeading + 1
            firstChangesHeading >= 0 -> firstChangesHeading
            else -> 0
        }
    return lines
        .subList(startIndex, lines.size)
        .take(15)
        .joinToString("\n")
}

val navTabMetadata: Map<String, Any> = mapOf("nav_tab" to true)

sealed class IncomingDestination {
    data class Podcast(
        val id: String,
    ) : IncomingDestination()

    object Home : IncomingDestination()

    object Library : IncomingDestination()

    data class TikTok(
        val url: String,
    ) : IncomingDestination()

    object Downloads : IncomingDestination()

    object CancelAllDownloads : IncomingDestination()

    data class PlaylistImport(
        val resultMessage: String?,
    ) : IncomingDestination()

    object ListenTogetherRoom : IncomingDestination()

    data class Updates(
        val installError: String? = null,
        val attemptToken: String? = null,
    ) : IncomingDestination()

    object Settings : IncomingDestination()

    object Login : IncomingDestination()

    object BackupRestore : IncomingDestination()

    object Recognition : IncomingDestination()

    object LastFm : IncomingDestination()

    object Player : IncomingDestination()

    data class Search(
        val query: String?,
    ) : IncomingDestination()

    data class PlaySearch(
        val query: String,
    ) : IncomingDestination()

    data class Album(
        val id: String,
    ) : IncomingDestination()

    data class Artist(
        val id: String,
    ) : IncomingDestination()

    data class Playlist(
        val id: String,
        val link: String? = null,
    ) : IncomingDestination()

    data class AutoPlaylist(
        val type: String,
    ) : IncomingDestination()

    data class Browse(
        val id: String,
        val params: String?,
        val title: String?,
    ) : IncomingDestination()

    data class ListenTogether(
        val roomCode: String,
    ) : IncomingDestination()

    data class PlayVideo(
        val videoId: String,
        val playlistId: String?,
        val startPositionMs: Long = 0L,
    ) : IncomingDestination()
}

/** Leads to songs, whose player the music section shows. */
private val IncomingDestination.isMusic: Boolean
    get() =
        when (this) {
            is IncomingDestination.PlayVideo, is IncomingDestination.PlaySearch, is IncomingDestination.Album,
            is IncomingDestination.Artist, is IncomingDestination.Podcast, is IncomingDestination.Playlist,
            is IncomingDestination.AutoPlaylist, is IncomingDestination.Browse,
            -> true

            else -> false
        }

fun Intent.toIncomingDestination(): IncomingDestination? {
    if (action == MainActivity.ACTION_OPEN_WIDGET_TARGET) {
        return widgetTargetDestination()
    }

    val urls =
        when (action) {
            Intent.ACTION_VIEW, NfcAdapter.ACTION_NDEF_DISCOVERED -> {
                listOfNotNull(dataString)
            }

            Intent.ACTION_SEND -> {
                if (type == "text/plain") {
                    getCharSequenceExtra(Intent.EXTRA_TEXT)
                        ?.toString()
                        ?.trim()
                        ?.split(WHITESPACE_REGEX)
                        .orEmpty()
                } else {
                    emptyList()
                }
            }

            else -> {
                emptyList()
            }
        }
    urls.firstNotNullOfOrNull(::incomingUrlDestination)?.let { return it }

    return when (action) {
        MainActivity.ACTION_SEARCH -> {
            IncomingDestination.Search(null)
        }

        MainActivity.ACTION_LIBRARY -> {
            IncomingDestination.Library
        }

        MainActivity.ACTION_PLAYLIST_IMPORT -> {
            IncomingDestination.PlaylistImport(getStringExtra(MainActivity.EXTRA_IMPORT_RESULT_MESSAGE))
        }

        MainActivity.ACTION_DOWNLOADS -> {
            IncomingDestination.Downloads
        }

        MainActivity.ACTION_DOWNLOADS_CANCEL_ALL -> {
            IncomingDestination.CancelAllDownloads
        }

        MainActivity.ACTION_LISTEN_TOGETHER -> {
            IncomingDestination.ListenTogetherRoom
        }

        MainActivity.ACTION_UPDATES -> {
            if (BuildConfig.UPDATER_ENABLED) {
                IncomingDestination.Updates(
                    installError = getStringExtra(MainActivity.EXTRA_UPDATE_INSTALL_ERROR),
                    attemptToken = getStringExtra(MainActivity.EXTRA_UPDATE_INSTALL_ATTEMPT),
                )
            } else {
                null
            }
        }

        MainActivity.ACTION_LOGIN -> {
            IncomingDestination.Login
        }

        Intent.ACTION_APPLICATION_PREFERENCES -> {
            IncomingDestination.Settings
        }

        MainActivity.ACTION_BACKUP_RESTORE -> {
            IncomingDestination.BackupRestore
        }

        MainActivity.ACTION_RECOGNITION -> {
            IncomingDestination.Recognition
        }

        MainActivity.ACTION_LASTFM -> {
            IncomingDestination.LastFm
        }

        else -> {
            null
        }
    }
}

private fun incomingUrlDestination(rawUri: String): IncomingDestination? {
    TikTokLinks.incoming(rawUri)?.let { return IncomingDestination.TikTok(it) }
    parseYouTubePodcastId(rawUri)?.let { return IncomingDestination.Podcast(it) }
    parseListenTogetherInvitation(rawUri)?.let { return IncomingDestination.ListenTogether(it) }
    extractListenTogetherRoomCode(rawUri)?.let { return IncomingDestination.ListenTogether(it) }
    when (val parsed = parseYouTubeUrl(rawUri)) {
        is YouTubeUrlParser.ParsedUrl.Video -> {
            return IncomingDestination.PlayVideo(parsed.id, null, parseYouTubeStartPositionMs(rawUri))
        }

        is YouTubeUrlParser.ParsedUrl.Playlist -> {
            return IncomingDestination.Playlist(parsed.id, link = rawUri)
        }

        is YouTubeUrlParser.ParsedUrl.Album -> {
            return IncomingDestination.Album(parsed.id)
        }

        is YouTubeUrlParser.ParsedUrl.Artist -> {
            return IncomingDestination.Artist(parsed.id)
        }

        null -> {}
    }
    if (parseExternalMusicLink(rawUri) != null) return IncomingDestination.Search(rawUri)
    val uri = rawUri.toUri()
    val host = uri.host?.lowercase()
    if ((uri.scheme == "https" || uri.scheme == "http") &&
        (host == "youtube.com" || host?.endsWith(".youtube.com") == true) &&
        uri.path == "/search"
    ) {
        return uri
            .getQueryParameter("q")
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?.let(IncomingDestination::Search)
    }
    return null
}

fun Intent.widgetTargetDestination(): IncomingDestination? {
    val id = getStringExtra(MainActivity.EXTRA_WIDGET_TARGET_ID) ?: return null
    return when (getStringExtra(MainActivity.EXTRA_WIDGET_TARGET_TYPE)) {
        "ALBUM" -> IncomingDestination.Album(id)

        "ARTIST" -> IncomingDestination.Artist(id)

        "PLAYLIST" -> IncomingDestination.Playlist(id)

        "AUTO_PLAYLIST" -> IncomingDestination.AutoPlaylist(id)

        PlaylistWidgetReceiver.TARGET_TYPE_LOCAL,
        PlaylistWidgetReceiver.TARGET_TYPE_ONLINE,
        PlaylistWidgetReceiver.TARGET_TYPE_COLLECTION,
        -> IncomingDestination.Playlist(id)

        PlaylistWidgetReceiver.TARGET_TYPE_LIKED -> IncomingDestination.AutoPlaylist("liked")

        PlaylistWidgetReceiver.TARGET_TYPE_DOWNLOADED -> IncomingDestination.AutoPlaylist("downloaded")

        PlaylistWidgetReceiver.TARGET_TYPE_TOP -> IncomingDestination.AutoPlaylist("top100")

        "SONG" -> IncomingDestination.PlayVideo(id, null)

        else -> null
    }
}

fun String.sanitizeRoomCode(): String = filter { it.isLetterOrDigit() }.uppercase().take(8)

/** "MYSTERIOUS" was saved when every tab of the menu had been hidden, which is not possible any more. */
private fun savedStartupTab(): String = Settings.shared.defaultOpenTab.takeUnless { it == "MYSTERIOUS" } ?: "HOME"

fun resolveAndPersistStartupScreen(): Screen {
    Settings.shared.isExpanded = false
    return when (defaultOpenTabRoot(savedStartupTab())) {
        "SEARCH" -> Screen.Search
        "LIBRARY" -> Screen.Library
        else -> Screen.Home
    }
}

fun NavKey.isVisibleNavigationScreen(): Boolean =
    when (this) {
        Screen.Home, Screen.Search, Screen.Library, Screen.EasterEgg, Screen.YouTubeSubscriptions, Screen.YouTubeYou -> true
        else -> false
    }

fun getEntryProvider(
    navigator: Navigator,
    // Getters: nav3 keeps a retained entry's content across provider changes, so entries must read the current value.
    pendingSearchQuery: () -> String?,
    onSearchQueryConsumed: () -> Unit,
    pendingRoomCode: () -> String?,
    pendingCancelAllDownloads: () -> Boolean,
    onCancelAllDownloadsPromptShown: () -> Unit,
    floatingActionsBottomInset: State<Dp>,
    homeScrollToTopEvents: SharedFlow<Long>,
    libraryScrollToTopEvents: SharedFlow<Long>,
    libraryViewModel: LibraryViewModel,
    onSearchResultsVisible: (Boolean) -> Unit = {},
    onSearchInApp: (String) -> Unit = {},
    onSignOut: () -> Unit = {},
    hasPendingUpdate: () -> Boolean = { false },
): (NavKey) -> NavEntry<NavKey> =
    entryProvider<NavKey> {
        entry<Screen.Home>(metadata = navTabMetadata) {
            val context = LocalContext.current
            when (YouTubeSection.current(context)) {
                AppSection.YouTube -> {
                    YouTubeHomeScreen(rememberYouTubeActions(navigator))
                    return@entry
                }

                AppSection.Shorts -> {
                    YouTubeShortsScreen(rememberYouTubeActions(navigator))
                    return@entry
                }

                AppSection.TikTok -> {
                    val actions = rememberYouTubeActions(navigator)
                    TikTokScreen(actions.onSection)
                    return@entry
                }

                AppSection.Music -> {
                    Unit
                }
            }
            HomeScreen(
                topContent =
                    if (LocalUsesAppHeader.current) {
                        null
                    } else {
                        {
                            SectionSwitch(
                                selected = AppSection.Music,
                                onSelect = { YouTubeSection.select(context, it) },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    },
                floatingActionsBottomInset = floatingActionsBottomInset,
                onNavigateToAlbum = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                onNavigateToArtist = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onNavigateToPlaylist = { id, thumbnail -> navigator.navigate(Screen.Playlist(id, thumbnailHint = thumbnail)) },
                onNavigateToPodcast = { podcastId -> navigator.navigate(Screen.Podcast(podcastId)) },
                onNavigateToRecognition = { navigator.openRecognition() },
                onNavigateToWrapped = { navigator.navigate(Screen.Wrapped) },
                onNavigateToLibrary = { filter ->
                    filter?.let { Settings.shared.libraryFilter = it }
                    navigator.navigate(Screen.Library)
                },
                onNavigateToBrowse = { browseId, params, title ->
                    navigator.navigate(Screen.Browse(browseId, params, title))
                },
                onNavigateToVideoBrowse = { browseId, params, title ->
                    navigator.navigate(Screen.Browse(browseId, params, title))
                },
                onNavigateToHomeSection = { shelf ->
                    navigator.navigate(Screen.HomeSection(shelf.pageKey, shelf.title, shelf.toHomeSection()))
                },
                scrollToTopEvents = homeScrollToTopEvents,
            )
        }

        entry<Screen.EasterEgg>(metadata = navTabMetadata) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.mysterious_fourth_tab_description))
            }
        }

        entry<Screen.HomeSection>(metadata = navTabMetadata + detailViewModelMetadata) { section ->
            HomeSectionScreen(
                sectionKey = section.key,
                section = section.section,
                title = section.title,
                onBackClick = { navigator.goBack() },
                onNavigateToAlbum = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                onNavigateToArtist = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onNavigateToPlaylist = { id, thumbnail -> navigator.navigate(Screen.Playlist(id, thumbnailHint = thumbnail)) },
                onNavigateToPodcast = { podcastId -> navigator.navigate(Screen.Podcast(podcastId)) },
                onNavigateToBrowse = { browseId, params, title ->
                    navigator.navigate(Screen.Browse(browseId, params, title))
                },
            )
        }

        entry<Screen.Browse>(metadata = navTabMetadata + detailViewModelMetadata) { browse ->
            BrowseScreen(
                browseId = browse.browseId,
                params = browse.params,
                title = browse.title,
                startVideo = browse.startVideo,
                artistId = browse.artistId,
                onBackClick = { navigator.goBack() },
                onNavigateToAlbum = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                onNavigateToArtist = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onNavigateToPlaylist = { id, thumbnail -> navigator.navigate(Screen.Playlist(id, thumbnailHint = thumbnail)) },
                onNavigateToPodcast = { podcastId -> navigator.navigate(Screen.Podcast(podcastId)) },
                onNavigateToBrowse = { browseId, params, title ->
                    navigator.navigate(Screen.Browse(browseId, params, title))
                },
            )
        }

        entry<Screen.Library>(metadata = navTabMetadata) {
            LibraryScreen(
                viewModel = libraryViewModel,
                floatingActionsBottomInset = floatingActionsBottomInset,
                scrollToTopEvents = libraryScrollToTopEvents,
                onNavigateToAlbum = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                onNavigateToArtist = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onNavigateToPlaylist = { id, thumbnail -> navigator.navigate(Screen.Playlist(id, thumbnailHint = thumbnail)) },
                onNavigateToPodcast = { podcastId -> navigator.navigate(Screen.Podcast(podcastId)) },
                onNavigateToPlaylistImport = { navigator.navigate(Screen.PlaylistImport) },
                onNavigateToAutoPlaylist = { type ->
                    // Keep podcast auto playlists on the Library stack so Back returns to the podcast library.
                    navigator.navigate(Screen.Library)
                    navigator.navigate(Screen.AutoPlaylist(type))
                },
            )
        }

        entry<Screen.YouTubeSubscriptions>(metadata = navTabMetadata) {
            YouTubeSubscriptionsScreen(
                actions = rememberYouTubeActions(navigator),
                onLogin = { navigator.navigate(Screen.Login) },
            )
        }

        entry<Screen.YouTubeYou>(metadata = navTabMetadata) {
            val context = LocalContext.current
            val inMusic = YouTubeSection.current(context) == AppSection.Music
            val links =
                YouTubeYouLinks(
                    onLogin = { navigator.navigate(Screen.Login) },
                    onSwitchAccount = { navigator.navigate(Screen.SwitchChannel) },
                    onSignOut = onSignOut,
                    onHistory = { navigator.navigate(if (inMusic) Screen.History else Screen.YouTubeWatchHistory) },
                    onPlaylists = { navigator.navigate(Screen.YouTubePlaylists) },
                    onPhoneVideos = { context.startActivitySafely(Intent(context, VideoLibraryActivity::class.java)) },
                    onSettings = { navigator.navigate(Screen.Settings) },
                )
            if (!inMusic) {
                YouTubeYouScreen(rememberYouTubeActions(navigator), links)
                return@entry
            }
            MusicYouScreen(
                links =
                    MusicYouLinks(
                        account = links,
                        onTokenLogin = { navigator.navigate(Screen.TokenLogin) },
                        onUpdate = { navigator.navigate(Screen.UpdateDetails) },
                        onStatistics = { navigator.navigate(Screen.Statistics) },
                        onListenTogether = { navigator.navigate(Screen.ListenTogether) },
                        onDownloads = { navigator.navigate(Screen.Downloads) },
                        onImport = { navigator.navigate(Screen.PlaylistImport) },
                        onIntegrations = { navigator.navigate(Screen.Integrations) },
                        onDevtools = { navigator.navigate(Screen.Devtools) },
                    ),
                hasPendingUpdate = hasPendingUpdate(),
                isDownloading = isDownloading(koinInject<SongDownloadManager>()),
            )
        }

        entry<Screen.YouTubeWatchHistory>(metadata = navTabMetadata + detailViewModelMetadata) {
            YouTubeWatchHistoryScreen(rememberYouTubeActions(navigator), onBack = { navigator.goBack() })
        }

        entry<Screen.YouTubePlaylists>(metadata = navTabMetadata + detailViewModelMetadata) {
            YouTubePlaylistsScreen(rememberYouTubeActions(navigator), onBack = { navigator.goBack() })
        }

        entry<Screen.YouTubeNotifications>(metadata = navTabMetadata + detailViewModelMetadata) {
            YouTubeNotificationsScreen(
                actions = rememberYouTubeActions(navigator),
                onBack = { navigator.goBack() },
                onLogin = { navigator.navigate(Screen.Login) },
            )
        }

        entry<Screen.YouTubeChannel>(metadata = navTabMetadata + detailViewModelMetadata) { channel ->
            YouTubeChannelScreen(
                channelId = channel.id,
                name = channel.name,
                actions = rememberYouTubeActions(navigator),
                onBack = { navigator.goBack() },
            )
        }

        entry<Screen.YouTubePlaylist>(metadata = navTabMetadata + detailViewModelMetadata) { playlist ->
            YouTubePlaylistScreen(
                playlistId = playlist.id,
                title = playlist.title,
                actions = rememberYouTubeActions(navigator),
                onBack = { navigator.goBack() },
            )
        }

        entry<Screen.Search>(metadata = navTabMetadata) {
            val context = LocalContext.current
            if (YouTubeSection.current(context) != AppSection.Music) {
                YouTubeSearchScreen(
                    actions = rememberYouTubeActions(navigator),
                    onBack = { navigator.navigateToRoot(Screen.Home) },
                    onSearchMusic = { query ->
                        if (query.isEmpty()) YouTubeSection.select(context, AppSection.Music) else onSearchInApp(query)
                    },
                )
                return@entry
            }
            SearchScreen(
                navigator = navigator,
                floatingActionsBottomInset = floatingActionsBottomInset,
                initialQuery = pendingSearchQuery(),
                onInitialQueryConsumed = onSearchQueryConsumed,
                onSearchResultsVisible = onSearchResultsVisible,
            )
        }

        entry<Screen.Recognition>(metadata = navTabMetadata) {
            RecognitionScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToHistory = { navigator.navigate(Screen.RecognitionHistory) },
                onSearchInApp = onSearchInApp,
            )
        }
        entry<Screen.RecognitionHistory>(metadata = navTabMetadata) {
            RecognitionHistoryScreen(onNavigateBack = { navigator.goBack() })
        }
        entry<Screen.History>(metadata = navTabMetadata) {
            HistoryScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Login>(metadata = navTabMetadata) {
            LoginScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToTokenLogin = { navigator.navigate(Screen.TokenLogin) },
            )
        }

        entry<Screen.SwitchChannel>(metadata = navTabMetadata) {
            LoginScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToTokenLogin = { navigator.navigate(Screen.TokenLogin) },
                isSwitchingChannel = true,
            )
        }

        entry<Screen.TokenLogin>(metadata = navTabMetadata) {
            val miniPlayerInset = LocalMiniPlayerBottomInset.current
            TokenLoginScreen(
                onNavigateBack = { navigator.goBack() },
                bottomContentPadding = miniPlayerInset,
            )
        }

        entry<Screen.Album>(metadata = navTabMetadata + detailViewModelMetadata) { album ->
            CompositionLocalProvider(
                LocalNavVisibilityScope provides LocalNavAnimatedContentScope.current,
                LocalAlbumArtworkSource provides album.artworkSource,
            ) {
                AlbumScreen(
                    albumId = album.id,
                    onBackClick = { navigator.goBack() },
                    onArtistClick = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                    onAlbumClick = { newAlbumId -> navigator.navigate(Screen.Album(newAlbumId)) },
                    onAlbumArtworkClick = { id, token -> navigator.navigate(Screen.Album(id, artworkSource = token)) },
                )
            }
        }

        entry<Screen.Artist>(metadata = navTabMetadata + detailViewModelMetadata) { artist ->
            CompositionLocalProvider(LocalNavVisibilityScope provides LocalNavAnimatedContentScope.current) {
                ArtistScreenHost(
                    artistId = artist.id,
                    onBackClick = { navigator.goBack() },
                    onNavigateToAlbum = { albumId, token ->
                        navigator.navigateFrom(
                            artist,
                            Screen.Album(
                                id = albumId,
                                artworkSource = token,
                            ),
                        )
                    },
                    onNavigateToPlaylist = { id, thumbnail ->
                        navigator.navigateFrom(artist, Screen.Playlist(id, thumbnailHint = thumbnail))
                    },
                    onNavigateToArtist = { artistId -> navigator.navigateFrom(artist, Screen.Artist(artistId)) },
                    onNavigateToPodcast = { podcastId -> navigator.navigateFrom(artist, Screen.Podcast(podcastId)) },
                    onNavigateToBrowse = { browseId, params, title ->
                        navigator.navigateFrom(artist, Screen.Browse(browseId, params, title, artistId = artist.id))
                    },
                    onNavigateToAboutArtist = { item ->
                        navigator.navigateFrom(artist, Screen.AboutArtist(item.id, item.title, item))
                    },
                )
            }
        }

        entry<Screen.AboutArtist>(metadata = navTabMetadata + detailViewModelMetadata) { aboutArtist ->
            CompositionLocalProvider(LocalNavVisibilityScope provides LocalNavAnimatedContentScope.current) {
                AboutArtistScreen(
                    artistId = aboutArtist.id,
                    artistName = aboutArtist.name,
                    initialInfo = aboutArtist.artist,
                    onBackClick = { navigator.goBack() },
                )
            }
        }

        entry<Screen.Integrations>(metadata = navTabMetadata) {
            IntegrationsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToListenTogether = { navigator.navigate(Screen.ListenTogetherSettings) },
            )
        }

        entry<Screen.Playlist>(metadata = navTabMetadata + detailViewModelMetadata) { playlist ->
            val builtin = BuiltinPlaylist.fromId(playlist.id)
            val collectionType = builtin?.collectionType
            when {
                builtin == BuiltinPlaylist.HISTORY -> {
                    HistoryScreen(onNavigateBack = { navigator.goBack() })
                }

                collectionType != null -> {
                    AutoPlaylistScreen(
                        type = collectionType,
                        onBackClick = { navigator.goBack() },
                        onArtistClick = { navigator.navigate(Screen.Artist(it)) },
                        onAlbumClick = { navigator.navigate(Screen.Album(it)) },
                        onOpenDownloadQueue = { navigator.navigate(Screen.Downloads) },
                    )
                }

                else -> {
                    PlaylistScreen(
                        playlistId = playlist.id,
                        thumbnailHint = playlist.thumbnailHint,
                        onBackClick = { navigator.goBack() },
                        onArtistClick = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                        onAlbumClick = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                    )
                }
            }
        }

        entry<Screen.Podcast>(metadata = navTabMetadata) { podcast ->
            PodcastScreen(
                podcastId = podcast.id,
                onNavigateBack = { navigator.goBack() },
                onChannelClick = { navigator.navigate(Screen.Artist(it)) },
            )
        }

        entry<Screen.AutoPlaylist>(metadata = navTabMetadata) { autoPlaylist ->
            AutoPlaylistScreen(
                type = autoPlaylist.type,
                onBackClick = { navigator.goBack() },
                onArtistClick = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onAlbumClick = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                onOpenDownloadQueue = { navigator.navigate(Screen.Downloads) },
            )
        }

        entry<Screen.About>(metadata = navTabMetadata) {
            AndroidAboutScreen(
                onNavigateBack = { navigator.goBack() },
                onDevtoolsUnlocked = { navigator.navigate(Screen.Devtools) },
            )
        }

        // State saved by a standard build can restore these screens in the foss build that replaced it.
        entry<Screen.Updates>(metadata = navTabMetadata) {
            if (BuildConfig.UPDATER_ENABLED) {
                UpdatesScreen(
                    onNavigateBack = { navigator.goBack() },
                    onOpenDetails = { navigator.navigate(Screen.UpdateDetails) },
                )
            } else {
                LaunchedEffect(Unit) { navigator.goBack() }
            }
        }

        entry<Screen.UpdateDetails>(metadata = navTabMetadata) {
            if (BuildConfig.UPDATER_ENABLED) {
                UpdateDetailsScreen(onNavigateBack = { navigator.goBack() })
            } else {
                LaunchedEffect(Unit) { navigator.goBack() }
            }
        }

        entry<Screen.LastFm>(metadata = navTabMetadata) {
            SettingsIntegrationsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToListenTogether = { navigator.navigate(Screen.ListenTogetherSettings) },
                initialPage = SettingsPageId.SCROBBLING,
            )
        }

        entry<Screen.ListenBrainz>(metadata = navTabMetadata) {
            SettingsIntegrationsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToListenTogether = { navigator.navigate(Screen.ListenTogetherSettings) },
                initialPage = SettingsPageId.SCROBBLING,
            )
        }

        entry<Screen.ListenTogether>(metadata = navTabMetadata) {
            ListenTogetherScreen(
                initialRoomCode = pendingRoomCode(),
                onNavigateBack = { navigator.goBack() },
                onNavigateToSettings = { navigator.navigate(Screen.ListenTogetherSettings) },
            )
        }

        entry<Screen.ListenTogetherSettings>(metadata = navTabMetadata) {
            ListenTogetherSettingsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToServer = { navigator.navigate(Screen.ListenTogetherServer) },
                onNavigateToBlockedUsers = { navigator.navigate(Screen.ListenTogetherBlockedUsers) },
                onNavigateToLogs = { navigator.navigate(Screen.ListenTogetherLogs) },
            )
        }

        entry<Screen.ListenTogetherServer>(metadata = navTabMetadata) {
            ListenTogetherServerScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.ListenTogetherBlockedUsers>(metadata = navTabMetadata) {
            ListenTogetherBlockedUsersScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.ListenTogetherLogs>(metadata = navTabMetadata) {
            ListenTogetherLogsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.BackupRestore>(metadata = navTabMetadata) {
            BackupRestoreScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.PlaylistImport>(metadata = navTabMetadata) {
            PlaylistImportScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.AndroidAuto>(metadata = navTabMetadata) {
            AndroidAutoScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Settings>(metadata = navTabMetadata) {
            SettingsScreen(
                onNavigateBack = {
                    val target = resolveAndPersistStartupScreen()
                    navigator.state.startRoute = target
                    navigator.goBack()
                    if (!navigator.state.topLevelRoute.isVisibleNavigationScreen()) navigator.navigate(target)
                },
                onNavigateToDownloads = { navigator.navigate(Screen.AutoPlaylist("downloaded")) },
                onNavigateToArtist = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
            )
        }

        entry<Screen.SettingsPage>(metadata = navTabMetadata) { route ->
            SettingsScreen(
                initialPage = route.page,
                onNavigateBack = {
                    val target = resolveAndPersistStartupScreen()
                    navigator.state.startRoute = target
                    navigator.goBack()
                    if (!navigator.state.topLevelRoute.isVisibleNavigationScreen()) navigator.navigate(target)
                },
                onNavigateToDownloads = { navigator.navigate(Screen.AutoPlaylist("downloaded")) },
                onNavigateToArtist = { navigator.navigate(Screen.Artist(it)) },
            )
        }

        entry<Screen.Statistics>(metadata = navTabMetadata) {
            StatsScreen(
                onNavigateBack = { navigator.goBack() },
                onOpenAlbum = { navigator.navigateFrom(Screen.Statistics, Screen.Album(it)) },
                onOpenArtist = { navigator.navigateFrom(Screen.Statistics, Screen.Artist(it)) },
                onOpenDetail = {
                    detail,
                    period,
                    dateRange,
                    mode,
                    ->
                    navigator.navigate(Screen.StatisticsDetail(detail, period, dateRange, mode))
                },
            )
        }

        entry<Screen.Wrapped>(metadata = navTabMetadata) {
            AndroidWrappedScreen(onBack = { navigator.goBack() })
        }

        entry<Screen.StatisticsDetail>(metadata = navTabMetadata) { detail ->
            StatsDetailScreen(
                detail = detail.detail,
                period = detail.period,
                dateRange = detail.dateRange,
                mode = detail.mode,
                onNavigateBack = { navigator.goBack() },
                onOpenAlbum = { navigator.navigateFrom(detail, Screen.Album(it)) },
                onOpenArtist = { navigator.navigateFrom(detail, Screen.Artist(it)) },
            )
        }

        entry<Screen.Devtools>(metadata = navTabMetadata) {
            DevtoolsSettingsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToPlaybackBenchmark = { navigator.navigate(Screen.PlaybackBenchmark) },
            )
        }
        entry<Screen.PlaybackBenchmark>(metadata = navTabMetadata) {
            PlaybackBenchmarkSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Downloads>(metadata = navTabMetadata) {
            DownloadsScreen(
                onNavigateBack = { navigator.goBack() },
                requestCancelAllConfirmation = pendingCancelAllDownloads(),
                onCancelAllConfirmationShown = onCancelAllDownloadsPromptShown,
            )
        }

        entry<Screen.Storage>(metadata = navTabMetadata) {
            StorageSettingsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToDownloads = { navigator.navigate(Screen.AutoPlaylist("downloaded")) },
            )
        }
    }.let { provider ->
        { route ->
            val entry = provider(route)
            NavEntry(
                key = route,
                contentKey = entry.contentKey,
                metadata = entry.metadata + (NAVIGATION_ROUTE_METADATA_KEY to route),
            ) {
                TvNavigationFocus(
                    requestInitialFocus = !route.isVisibleNavigationScreen(),
                    hasFocusableContent = route != Screen.EasterEgg,
                ) {
                    NavigationDestination(route as Screen, LocalNavAnimatedContentScope.current) { entry.Content() }
                }
            }
        }
    }

@Composable
private fun NavigationContentProvider(
    miniPlayerInset: Dp,
    vararg values: ProvidedValue<*>,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalMiniPlayerBottomInset provides miniPlayerInset,
        *values,
    ) { NavSharedTransitionLayout(content = content) }
}

@Composable
private fun MegaPlayerKeepScreenOnEffect(
    isPlayerExpanded: Boolean,
    isPlaying: Boolean,
    lyricsVisible: Boolean,
    isImportRoute: Boolean,
) {
    val hostView = LocalView.current
    val importRunning by remember(isImportRoute) {
        if (!isImportRoute) {
            flowOf(false)
        } else {
            PlaylistImportStatusManager.activeImport
                .map { it?.isRunning == true }
                .distinctUntilChanged()
        }
    }.collectAsState(initial = false)
    val keepScreenOn =
        (isPlayerExpanded && Settings.shared.keepScreenOnMode.keepsAwake(isPlaying, lyricsVisible)) ||
            importRunning
    DisposableEffect(hostView, keepScreenOn) {
        hostView.keepScreenOn = keepScreenOn
        onDispose { hostView.keepScreenOn = false }
    }
}

@Composable
private fun isDownloading(downloadManager: SongDownloadManager): Boolean {
    val running by remember(downloadManager) {
        downloadManager.requests
            .map { requests -> requests.any { it.state.isRunnable } }
            .distinctUntilChanged()
    }.collectAsState(initial = false)
    return running
}

@Composable
private fun LibraryDownloadsTopBarAction(
    downloadManager: SongDownloadManager,
    onClick: () -> Unit,
) {
    if (isDownloading(downloadManager)) {
        IconButton(
            onClick = onClick,
        ) {
            Icon(
                MegaPlayerIcons.Outlined.Download,
                contentDescription = stringResource(Res.string.downloads),
            )
        }
    }
}

val LocalImmersiveContent = staticCompositionLocalOf<MutableState<Boolean>> { mutableStateOf(false) }

// The local intent stays true while buffering, and a Cast session holds the install even while paused because installing ends it.
private fun PlayerConnection.playbackActive() =
    combine(wantsPlaybackState, isPlaying, castState) { wants, playing, cast -> wants || playing || cast.isConnected }
