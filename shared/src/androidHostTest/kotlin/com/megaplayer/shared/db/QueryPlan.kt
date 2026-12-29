package com.megaplayer.shared.db

import android.database.sqlite.SQLiteDatabase
import java.io.File

/** The steps SQLite takes for [sql]. The Android driver cannot prepare EXPLAIN, so this asks the platform database. */
internal fun queryPlan(
    file: File,
    sql: String,
): String =
    SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
        database.rawQuery("EXPLAIN QUERY PLAN $sql", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(3)) }.joinToString("\n")
        }
    }
