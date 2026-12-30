package com.megaplayer.android.settings

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.megaplayer.android.di.appModule
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.state.coreModule
import com.megaplayer.shared.ui.settings.SettingsPageId
import com.megaplayer.shared.ui.settings.SettingsPlatform
import com.megaplayer.shared.ui.settings.SettingsUiRegistry
import com.megaplayer.shared.ui.settings.SharedSettingsHost
import com.megaplayer.shared.ui.settings.rememberMegaPlayerSettingsRegistry
import com.megaplayer.shared.youtube.di.sharedModule
import com.megaplayer.shared.youtube.playback.AndroidContextProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// The mix settings listen to the phone heating up, which Robolectric does not support on newer versions.
@Config(application = Application::class, sdk = [24])
class SettingsRegistryIdsTest {
    @After
    fun tearDown() = stopKoin()

    @Test
    fun everySettingIsRegisteredOnce() {
        AndroidContextProvider.applicationContext = RuntimeEnvironment.getApplication()
        startKoin {
            androidContext(RuntimeEnvironment.getApplication())
            modules(coreModule, sharedModule, appModule {}, module { single<MusicDatabase> { emptyDatabase() } })
        }
        var registry: SettingsUiRegistry? = null
        val host =
            SharedSettingsHost(platform = SettingsPlatform.ANDROID, onClose = {}, availablePages = SettingsPageId.entries.toSet())
        Robolectric.buildActivity(ComponentActivity::class.java).use { controller ->
            controller.setup()
            controller.get().setContent { registry = rememberMegaPlayerSettingsRegistry(host, settingsRevision = 0) }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
        val ids = checkNotNull(registry).pages.flatMap { page -> page.groups.flatMap { group -> group.items.map { it.id } } }
        assertEquals(
            emptyList<String>(),
            ids
                .groupBy { it }
                .filterValues { it.size > 1 }
                .keys
                .toList(),
        )
    }

    private fun emptyDatabase() =
        Room
            .inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), MusicDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
}
