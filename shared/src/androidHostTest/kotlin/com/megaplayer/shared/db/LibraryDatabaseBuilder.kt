package com.megaplayer.shared.db

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import org.robolectric.RuntimeEnvironment
import java.io.File

/** The library in a file chosen by the test. */
internal fun libraryDatabaseBuilder(file: File): RoomDatabase.Builder<MusicDatabase> =
    Room
        .databaseBuilder<MusicDatabase>(RuntimeEnvironment.getApplication(), file.absolutePath)
        .configureMusicDatabase(AndroidSQLiteDriver())
