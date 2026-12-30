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
                ::expressiveMiniPlayerShapeMotion,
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
                ::playVideosInMiniPlayer,
                ::keepScreenOnMode,
            )
        }

        SettingsPageId.GESTURES -> {
            listOf(
                ::videoGestureDoubleTapSeek,
                ::videoGestureDoubleTapPause,
                ::videoSeekStepSeconds,
                ::videoSeekAccumulate,
                ::videoGestureBrightness,
                ::videoGestureVolume,
                ::videoGestureSwapSides,
                ::videoGestureVerticalSensitivity,
                ::videoGestureSwipeSeek,
                ::videoSwipeSeekSpanSeconds,
                ::videoGestureLongPressSpeed,
                ::videoLongPressSpeed,
                ::videoGestureSwipeDownMinimize,
                ::videoGestureSwipeUpFullscreen,
                ::videoGesturePinchZoom,
                ::videoMiniSwipeExpand,
                ::videoMiniSwipeClose,
                ::miniPlayerSwipeTracks,
                ::miniPlayerSwipeExpand,
                ::miniPlayerSwipeDismiss,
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
                ::shortsDoubleTapLike,
                ::shortsLongPressSpeed,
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
                ::stopMusicOnTaskClear,
                ::podcastSeekOnSkip,
                ::replaceSystemPreviousWithLike,
                ::resumeOnBluetoothConnect,
                ::pauseOnMute,
                ::isQueueLocked,
                ::sleepTimerDefaultMinutes,
                ::sleepTimerDefaultFinishCurrentSong,
                ::sleepTimerDefaultFadeOut,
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
                ::youtubeSponsorBlock,
                ::sponsorBlockEnabled,
                ::sponsorBlockCategories,
                ::sponsorBlockAction,
                ::sponsorBlockUndoSeconds,
                ::sponsorBlockShowOnBar,
                ::youtubeHideShorts,
                ::youtubeHideShortsSection,
                ::shortsHideHeader,
                ::shortsEndAction,
                ::startSection,
                ::youtubeStartTab,
                ::youtubeShowComments,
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

        SettingsPageId.DATA -> {
            listOf(
                ::autoDownloadOnLike,
                ::autoDownloadSavedCollections,
                ::autoDownloadPlaylistAdditions,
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
            settings.offlineMode = OfflineMode.OFF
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

        else -> {}
    }
}

private fun <T> Settings.restoreDefault(preference: KMutableProperty0<T>) {
    preference.set(defaultValue(preference))
}
