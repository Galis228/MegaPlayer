package com.megaplayer.shared.db.daos

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import com.megaplayer.shared.db.entities.PendingScrobble

@Dao
interface PendingScrobbleDao {
    @Query("SELECT * FROM pending_scrobble ORDER BY rowid")
    suspend fun all(): List<PendingScrobble>

    @Upsert
    suspend fun upsert(scrobbles: List<PendingScrobble>)
}
