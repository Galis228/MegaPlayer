package com.megaplayer.android.di

import android.app.Application
import com.megaplayer.android.R
import com.megaplayer.android.data.PlayHistoryRepository
import com.megaplayer.android.playback.AndroidPlayerPlatformServices
import com.megaplayer.android.playback.PlayerConnection
import com.megaplayer.android.viewmodels.AboutArtistViewModel
import com.megaplayer.android.viewmodels.AlbumViewModel
import com.megaplayer.android.viewmodels.ArtistViewModel
import com.megaplayer.android.viewmodels.BrowseViewModel
import com.megaplayer.android.viewmodels.HistoryViewModel
import com.megaplayer.android.viewmodels.HomeViewModel
import com.megaplayer.android.viewmodels.LibraryViewModel
import com.megaplayer.android.viewmodels.PlaybackViewModel
import com.megaplayer.android.viewmodels.PlaylistViewModel
import com.megaplayer.android.viewmodels.SearchViewModel
import com.megaplayer.android.viewmodels.StatsViewModel
import com.megaplayer.shared.api.artwork.AnimatedArtworkService
import com.megaplayer.shared.api.artwork.DirectCanvasProvider
import com.megaplayer.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val viewModelsModule =
    module {
        singleOf(::PlayHistoryRepository)

        viewModel { StatsViewModel(get<PlayHistoryRepository>()) }

        viewModel { params ->
            AlbumViewModel(
                params.getOrNull(),
                get(),
                get(),
                get<CoroutineScope>(),
            )
        }

        singleOf(::AnimatedArtworkService)

        viewModel { params ->
            BrowseViewModel(params[0], params[1], params[2], params[3])
        }

        viewModel { params ->
            ArtistViewModel(params.getOrNull(), get(), get(), get<CoroutineScope>())
        }

        viewModel { (id: String, name: String) -> AboutArtistViewModel(id, name) }

        viewModel {
            PlaybackViewModel(
                androidContext().applicationContext as Application,
                get(),
                get(),
            )
        }

        viewModel { HistoryViewModel(get<PlayHistoryRepository>(), get<CoroutineScope>()) }
        viewModelOf(::LibraryViewModel)
        viewModel {
            HomeViewModel(
                database = get(),
                likedSongsName = androidContext().getString(R.string.liked_songs),
            )
        }
        viewModelOf(::SearchViewModel)
        single { DirectCanvasProvider(get()) }

        viewModel { params ->
            PlaylistViewModel(
                params.getOrNull(),
                get(),
                get<CoroutineScope>(),
                thumbnailHint = params[1],
            )
        }

        single {
            PlayerViewModel(
                playerConnection = get<PlayerConnection>(),
                imageLoader = get(),
                platformContext = androidContext().applicationContext,
                platform = AndroidPlayerPlatformServices(androidContext().applicationContext, get(), get()),
                lyricsRepository = get(),
                animatedArtworkService = get(),
                musicVideoResolver = get(),
                viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            )
        }
    }
