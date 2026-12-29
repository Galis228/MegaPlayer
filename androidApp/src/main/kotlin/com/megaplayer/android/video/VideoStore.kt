package com.megaplayer.android.video

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.edit
import com.megaplayer.shared.settings.Settings

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val folder: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
)

object VideoStore {
    fun loadVideos(context: Context): List<VideoItem> {
        val collection =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        val projection =
            arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.DATE_ADDED,
            )
        val result = mutableListOf<VideoItem>()
        context.contentResolver
            .query(collection, projection, null, null, "${MediaStore.Video.Media.DATE_ADDED} DESC")
            ?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    result +=
                        VideoItem(
                            id = id,
                            uri = ContentUris.withAppendedId(collection, id),
                            title = cursor.getString(nameCol).orEmpty().substringBeforeLast('.'),
                            folder = cursor.getString(bucketCol).orEmpty(),
                            durationMs = cursor.getLong(durationCol),
                            sizeBytes = cursor.getLong(sizeCol),
                            width = cursor.getInt(widthCol),
                            height = cursor.getInt(heightCol),
                            dateAddedSec = cursor.getLong(dateCol),
                        )
                }
            }
        return result
    }
}

/** Per-file playback state: position, duration, track choices and speed. */
data class ResumeState(
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    val title: String,
    val speed: Float,
)

object ResumeStore {
    private const val PREFS = "video_resume"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun get(
        context: Context,
        uri: Uri,
    ): ResumeState? {
        val raw = prefs(context).getString(uri.toString(), null) ?: return null
        val parts = raw.split('|', limit = 5)
        if (parts.size < 5) return null
        return ResumeState(
            positionMs = parts[0].toLongOrNull() ?: return null,
            durationMs = parts[1].toLongOrNull() ?: 0L,
            updatedAt = parts[2].toLongOrNull() ?: 0L,
            speed = parts[3].toFloatOrNull() ?: 1f,
            title = parts[4],
        )
    }

    fun save(
        context: Context,
        uri: Uri,
        positionMs: Long,
        durationMs: Long,
        title: String,
        speed: Float,
    ) {
        val finished = durationMs > 0 && positionMs >= durationMs - 15_000
        prefs(context).edit {
            if (finished) {
                // Keep a finished marker so the library can show it as watched.
                putString(uri.toString(), "$durationMs|$durationMs|${System.currentTimeMillis()}|$speed|$title")
            } else {
                putString(uri.toString(), "$positionMs|$durationMs|${System.currentTimeMillis()}|$speed|$title")
            }
        }
    }

    /** Where to start a file: the saved spot, or the beginning if barely started or already watched. */
    fun startPosition(
        context: Context,
        uri: Uri,
    ): Long =
        get(context, uri)
            ?.takeIf { it.positionMs > 5_000 && (it.durationMs == 0L || it.positionMs < it.durationMs - 15_000) }
            ?.positionMs ?: 0L

    fun all(context: Context): Map<String, ResumeState> =
        prefs(context)
            .all.keys
            .mapNotNull { key ->
                get(context, Uri.parse(key))?.let { key to it }
            }.toMap()

    fun remove(
        context: Context,
        uri: Uri,
    ) = prefs(context).edit { remove(uri.toString()) }
}

object VideoSettings {
    private const val PREFS = "video_settings"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun backgroundPlay(context: Context) = prefs(context).getBoolean("background_play", false)

    fun setBackgroundPlay(
        context: Context,
        value: Boolean,
    ) = prefs(context).edit { putBoolean("background_play", value) }

    fun autoPip(context: Context) = prefs(context).getBoolean("auto_pip", true)

    fun setAutoPip(
        context: Context,
        value: Boolean,
    ) = prefs(context).edit { putBoolean("auto_pip", value) }

    fun librarySort(context: Context): String? = prefs(context).getString("library_sort", null)

    fun setLibrarySort(
        context: Context,
        value: String,
    ) = prefs(context).edit { putString("library_sort", value) }

    fun seekStepSec() = Settings.shared.videoSeekStepSeconds

    fun setSeekStepSec(value: Int) {
        Settings.shared.videoSeekStepSeconds = value
    }

    /** The step moved into the common settings; what was chosen before stays. */
    fun migrateSeekStep(context: Context) {
        val prefs = prefs(context)
        if (!prefs.contains(OLD_SEEK_STEP)) return
        Settings.shared.videoSeekStepSeconds = prefs.getInt(OLD_SEEK_STEP, 10)
        prefs.edit { remove(OLD_SEEK_STEP) }
    }

    private const val OLD_SEEK_STEP = "seek_step"
}

fun formatDuration(ms: Long): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
