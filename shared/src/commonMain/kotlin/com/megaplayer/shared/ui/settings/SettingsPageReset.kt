package com.megaplayer.shared.ui.settings

import com.megaplayer.shared.settings.BlockedContent
import com.megaplayer.shared.settings.OfflineMode
import com.megaplayer.shared.settings.Settings
import kotlin.reflect.KMutableProperty0

/**
 * The plain preferences of each section. Left out on purpose: accounts and keys, folders and size limits of downloads and caches,
 * automatic backup, fonts, the app icon, the app language, equalizer profiles and crash reports. Resetting those would lose data
 * or undo a decision that is not about looks or behaviour.
 */
private fun Settings.resettablePreferences(page: SettingsPageId): List<KMutableProperty0<*>> =
    when (page) {
        SettingsPageId.APPEARANCE -> {
            listOf(
                ::themeMode,
                ::materialYouEnabled,
                ::selectedThemeColor,
                ::dynamicTheme,
                ::themePaletteStyle,
                ::multilineSongTitles,
                ::densityScaleFactor,
                ::hideHeaderOnScroll,
                ::forceBottomNavBar,
                ::androidRefreshRateMode,
                ::enableLandscapeScaling,
            )
        }

        SettingsPageId.ANIMATIONS -> {
            listOf(
                ::reduceMotionMode,
                ::animationSpeed,
                ::animationStrength,
                ::pageTransition,
                ::pageOpenFromCard,
                ::predictiveBackAnimation,
                ::popupAnimation,
                ::tabTransition,
                ::sectionTransition,
                ::pressEffect,
                ::pressScalePercent,
                ::playerButtonMorph,
                ::enableHapticFeedback,
                ::hapticsGestures,
                ::hapticsTaps,
                ::listAppearance,
                ::listStaggerMs,
                ::playerExpandAnimation,
                ::artworkTransition,
                ::colorTransition,
                ::titleMarquee,
                ::videoFullscreenDurationMs,
                ::subscribeConfetti,
            )
        }

        SettingsPageId.PLAYER -> {
            listOf(
                ::showPlayerCollapseButton,
                ::musicVideoPlaybackEnabled,
                ::musicVideoQuality,
                ::showPlayerVideoButton,
                ::playerThumbnailStyle,
                ::playerType,
                ::playerActionsAtBottom,
                ::immersivePlayer,
                ::useRoundedRectPlayButton,
                ::monochromePlayerControls,
                ::playerBackgroundStyle,
                ::sliderStyle,
                ::sliderTrackThicknessDp,
                ::playerCanvasEnabled,
                ::enableAnimatedCovers,
                ::disableAnimatedArtworkOnMobileData,
                ::animatedCoverResolution,
                ::enableAppleMusicArtistImages,
                ::enableAppleMusicArtistVideos,
                ::appleMusicArtistVideoResolution,
                ::youtubeCanvasQuality,
                ::canvasContentOrder,
                ::keepScreenOnMode,
            )
        }

        SettingsPageId.GESTURES -> {
            listOf(
                ::videoGestureDoubleTapSeek,
                ::videoGestureDoubleTapPause,
                ::videoSeekStepSeconds,
                ::videoSeekAccumulate,
                ::videoGestureSwipeSeek,
                ::videoSwipeSeekSpanSeconds,
                ::videoGestureLongPressSpeed,
                ::videoLongPressSpeed,
                ::videoGestureSwipeDownMinimize,
                ::videoGestureSwipeUpFullscreen,
                ::videoGesturePinchZoom,
                ::playerGestureDoubleTapSeek,
                ::playerGestureSwipeDownCollapse,
                ::swipeSensitivity,
                ::swipeThumbnail,
                ::swipeToSong,
                ::swipeToRemoveSong,
                ::swipeToRemoveFromQueue,
                ::seekDurationSeconds,
                ::seekExtraSeconds,
                ::songSwipeRightAction,
                ::songSwipeLeftAction,
                ::songSwipeThresholdDp,
                ::libraryPinchEnabled,
                ::swipeBetweenTabs,
                ::swipeBetweenSections,
                ::tabReselectScrollTop,
                ::shortsTapPause,
                ::shortsDoubleTapSeek,
                ::shortsDoubleTapLike,
                ::shortsLongPressSpeed,
            )
        }

        SettingsPageId.VIDEO_LEVELS -> {
            listOf(
                ::videoGestureBrightness,
                ::videoGestureVolume,
                ::videoGestureSwapSides,
                ::videoGestureVerticalSensitivity,
                ::videoLevelZoneWidthPercent,
                ::videoLevelZoneHeightPercent,
                ::videoLevelHudSize,
                ::videoLevelHudPlace,
                ::videoLevelHudStyle,
                ::videoLevelHudOpacity,
            )
        }

        SettingsPageId.VIDEO_BUTTONS -> {
            listOf(::videoButtons, ::videoCompactButtons)
        }

        SettingsPageId.MINI_PLAYER -> {
            listOf(
                ::miniPlayerHeightDp,
                ::miniPlayerCornerDp,
                ::miniPlayerMarginDp,
                ::miniPlayerBackgroundStyle,
                ::miniPlayerOpacityPercent,
                ::miniPlayerProgress,
                ::expressiveMiniPlayerCookieArtwork,
                ::expressiveMiniPlayerArtworkPlayback,
                ::playVideosInMiniPlayer,
                ::miniPlayerButtonOrder,
                ::showMiniPlayerCloseButton,
                ::showExpressiveMiniPlayerPreviousButton,
                ::showExpressiveMiniPlayerPlayPauseButton,
                ::showExpressiveMiniPlayerNextButton,
                ::showExpressiveMiniPlayerLikeButton,
                ::showExpressiveMiniPlayerPlaylistButton,
                ::showExpressiveMiniPlayerSubscribeButton,
                ::miniPlayerSwipeTracks,
                ::miniPlayerSwipeExpand,
                ::miniPlayerSwipeDismiss,
                ::miniPlayerType,
                ::showMiniPlayerPlaylistButton,
                ::showMiniPlayerLikeButton,
                ::showMiniPlayerSubscribeButton,
                ::videoMiniHeightDp,
                ::videoMiniCornerDp,
                ::videoMiniMarginDp,
                ::videoMiniBackgroundStyle,
                ::videoMiniOpacityPercent,
                ::videoMiniProgress,
                ::videoMiniButtonOrder,
                ::videoMiniButtons,
                ::videoMiniSwipeExpand,
                ::videoMiniSwipeClose,
            )
        }

        SettingsPageId.SOUND -> {
            listOf(
                ::audioQuality,
                ::audioQualityMobile,
                ::skipSilence,
                ::skipSilenceInstant,
                ::keepPausedOnSongChange,
                ::playAlongsideOtherApps,
                ::autoSkipNextOnError,
                ::varispeed,
                ::audioTrackPlaybackParams,
                ::audioNormalization,
                ::loudnessLevel,
                ::crossfadeEnabled,
                ::crossfadeDuration,
                ::crossfadeGapless,
                ::stopMusicOnTaskClear,
                ::podcastSeekOnSkip,
                ::replaceSystemPreviousWithLike,
                ::resumeOnBluetoothConnect,
                ::pauseOnMute,
                ::playbackSpeed,
                ::playbackPitch,
            )
        }

        SettingsPageId.VIDEO -> {
            listOf(
                ::videoQualityWifi,
                ::videoQualityMobile,
                ::videoAutoplayNext,
                ::videoNextCountdownSeconds,
                ::videoDefaultSpeed,
                ::videoRememberSpeed,
                ::videoResume,
                ::videoControlsTimeoutMs,
                ::videoResizeMode,
                ::videoAutoPip,
                ::videoBackgroundPlay,
                ::videoRepeatMode,
                ::videoSeekPreviews,
                ::videoLibrarySort,
                ::startSection,
                ::youtubeStartTab,
                ::youtubeShowComments,
            )
        }

        // The counters, the ID and the consent to send marks are not looks to be put back.
        SettingsPageId.SPONSOR_BLOCK -> {
            listOf(
                ::youtubeSponsorBlock,
                ::sponsorBlockEnabled,
                ::sponsorBlockPodcastCategories,
                ::sponsorBlockActions,
                ::sponsorBlockColors,
                ::sponsorBlockUndoSeconds,
                ::sponsorBlockButtonSeconds,
                ::sponsorBlockSmallButton,
                ::sponsorBlockShortestSeconds,
                ::sponsorBlockShowOnBar,
                ::sponsorBlockShowRealLength,
                ::sponsorBlockServer,
            )
        }

        SettingsPageId.NOTIFICATIONS -> {
            listOf(
                ::videoNotifications,
                ::videoNotificationsIntervalMinutes,
                ::videoNotificationsOnlyWifi,
                ::videoNotificationsQuietHours,
                ::videoNotificationsQuietStartHour,
                ::videoNotificationsQuietEndHour,
                ::videoNotificationsThumbnail,
            )
        }

        SettingsPageId.CAPTIONS -> {
            listOf(
                ::captionsDefaultOn,
                ::captionsPreferredLanguage,
                ::captionsFallbackLanguage,
                ::captionsAllowAutomatic,
                ::captionsUseSystemStyle,
                ::captionsTextScale,
                ::captionsTextColor,
                ::captionsBackgroundColor,
                ::captionsBackgroundOpacity,
                ::captionsEdge,
                ::captionsFont,
                ::captionsBold,
                ::captionsPosition,
                ::captionsOffsetDp,
                ::captionsDelayMs,
            )
        }

        SettingsPageId.LYRICS -> {
            listOf(
                ::lyricsTextPosition,
                ::activeLyricsTextPosition,
                ::respectAgentPositioning,
                ::preferWordSyncedLyrics,
                ::globalLyricsOffsetMs,
                ::lyricsClickToSeek,
                ::lyricsAutoScroll,
                ::showLyricsOnPlayer,
                ::activeLyricsAboveArtwork,
                ::lyricsHideStatusBarInFullscreen,
                ::lyricsNeutralColor,
                ::lyricsAnimationStyle,
                ::lyricsTextSize,
                ::lyricsAlwaysShowBackgroundLines,
                ::lyricsLineSpacing,
                ::subtitleTextSize,
                ::lyricsActiveByRealTiming,
                ::lyricsProgressiveBlur,
                ::lyricsPlusLighter,
                ::lyricsShowTranslations,
                ::lyricsAiTranslationEnabled,
                ::lyricsAiTargetLanguage,
                ::lyricsRomanizationEnabled,
            )
        }

        SettingsPageId.LIBRARY -> {
            listOf(
                ::hideExplicit,
                ::explicitOnly,
                ::blockAiSlopArtists,
                ::skipSoundProofArtists,
                ::hideVideoSongs,
                ::hideNonMusicalVideos,
                ::hideShortSongs,
                ::minimumSongDurationSeconds,
                ::hidePodcasts,
                ::hidePlaylistRecommendations,
                ::songShareLink,
                ::showLikedPlaylist,
                ::showDownloadedPlaylist,
                ::showTopPlaylist,
                ::showUploadedPlaylist,
                ::showCachedPlaylist,
                ::showOnlySelectedHomeSections,
                ::homeSectionVisibility,
                ::defaultOpenTab,
                ::voiceSearchEnabled,
                ::gridItemSize,
                ::playlistEditLock,
            )
        }

        SettingsPageId.QUEUE -> {
            listOf(
                ::useLegacyShuffle,
                ::persistentQueue,
                ::resumeOnOpenMode,
                ::persistentShuffleAcrossQueues,
                ::addToQueueBeforeUpcoming,
                ::preventDuplicateTracksInQueue,
                ::autoLoadMore,
                ::classicRecommendations,
                ::rememberShuffleAndRepeat,
                ::automixMobileData,
                ::isQueueLocked,
                ::sleepTimerDefaultMinutes,
                ::sleepTimerDefaultFinishCurrentSong,
                ::sleepTimerDefaultFadeOut,
            )
        }

        SettingsPageId.SHORTS -> {
            listOf(
                ::youtubeHideShorts,
                ::youtubeHideShortsSection,
                ::shortsHideHeader,
                ::shortsEndAction,
            )
        }

        SettingsPageId.HISTORY -> {
            listOf(
                ::pauseListenHistory,
                ::historyPlaylistsEnabled,
                ::queueYouTubeHistoryWhenOffline,
                ::historyDuration,
                ::pauseSearchHistory,
                ::hideRecentSearches,
                ::blockScreenshots,
                ::ytmSync,
            )
        }

        SettingsPageId.DATA -> {
            listOf(
                ::autoDownloadOnLike,
                ::autoDownloadSavedCollections,
                ::autoDownloadPlaylistAdditions,
            )
        }

        else -> {
            emptyList()
        }
    }

internal fun canResetSettingsPage(page: SettingsPageId): Boolean = Settings.shared.resettablePreferences(page).isNotEmpty()

internal fun resetSettingsPage(
    page: SettingsPageId,
    host: SharedSettingsHost,
) {
    val settings = Settings.shared
    settings.resettablePreferences(page).forEach { settings.restoreDefault(it) }
    when (page) {
        SettingsPageId.APPEARANCE -> {
            host.onSeedColorSelected(settings.selectedThemeColor)
        }

        SettingsPageId.PLAYER -> {
            host.onSettingChanged(SettingsChangeEffect.VIDEO_PLAYBACK, settings.musicVideoPlaybackEnabled)
        }

        SettingsPageId.SOUND -> {
            host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            host.onFloatSettingChanged(SettingsChangeEffect.PLAYBACK_SPEED, settings.playbackSpeed)
            host.onFloatSettingChanged(SettingsChangeEffect.PLAYBACK_PITCH, settings.playbackPitch)
        }

        SettingsPageId.LIBRARY -> {
            settings.libraryGridColumns = DEFAULT_LIBRARY_COLUMNS
            settings.libraryPinchColumns = 0
            BlockedContent.contentFiltersChanged()
            host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
        }

        SettingsPageId.DATA -> {
            settings.offlineMode = OfflineMode.OFF
        }

        else -> {}
    }
}

private fun <T> Settings.restoreDefault(preference: KMutableProperty0<T>) {
    preference.set(defaultValue(preference))
}
