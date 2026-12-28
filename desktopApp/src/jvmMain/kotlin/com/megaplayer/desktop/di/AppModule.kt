/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.desktop.di

import com.megaplayer.desktop.state.playback.PlayerState
import com.megaplayer.desktop.storage.DownloadManager
import com.megaplayer.desktop.storage.SongCacheManager
import com.megaplayer.desktop.storage.desktopSongOfflineAvailability
import com.megaplayer.desktop.utils.ComposeTrayManager
import com.megaplayer.desktop.youtube.DesktopPageBoundTokenRuntime
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.db.OfflineSongAvailability
import com.megaplayer.shared.db.daos.DatabaseDao
import com.megaplayer.shared.db.getDatabaseBuilder
import com.megaplayer.shared.utils.OsUtil
import com.megaplayer.shared.youtube.playback.DesktopTokenProvider
import com.megaplayer.shared.youtube.playback.LocalAudioSource
import com.metrolist.innertubex.extraction.TokenProvider
import org.koin.dsl.module

val composeStateModule =
    module {
        single<MusicDatabase> { getDatabaseBuilder().build() }
        single<LocalAudioSource> {
            LocalAudioSource { id, song ->
                DownloadManager.getLocalPlaybackResource(id, song) ?: SongCacheManager.getCachedPlaybackResource(id, song)
            }
        }
        single<DatabaseDao> { get<MusicDatabase>().dao() }
        single<OfflineSongAvailability> { desktopSongOfflineAvailability(get()) }
        single {
            // Outside Windows the token WebView lives in the main window, which composes nothing while a --minimized
            // launch keeps it hidden, so playback goes without PO tokens until the window is first shown.
            DesktopPageBoundTokenRuntime(isHostAvailable = { OsUtil.isWindows || !ComposeTrayManager.isHiddenAtStart })
        }
        single<TokenProvider> {
            DesktopTokenProvider(get<DesktopPageBoundTokenRuntime>()) {
                val queue = PlayerState.queue.snapshots.value
                queue.displayedItems
                    .asSequence()
                    .drop(queue.currentIndex + 1)
                    .take(2)
                    .map { it.id }
                    .toList()
            }
        }
    }
