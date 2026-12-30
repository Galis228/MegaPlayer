package com.megaplayer.android.youtube

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.utils.Logger
import com.megaplayer.shared.youtube.lyrics.InnerTubeLyricsApi
import com.metrolist.innertubex.models.YouTubeClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.IOException
import java.util.Locale

/** Subtitles that a video offers: written by people or, when [automatic], heard by YouTube. */
data class YouTubeCaptionTrack(
    val id: String,
    val title: String,
    val language: String,
    val automatic: Boolean,
    val url: String,
)

data class YouTubeCaption(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

/** The subtitles of YouTube videos. They are asked for only when somebody wants them. */
object YouTubeCaptions {
    private const val PREFS = "youtube_settings"
    private const val TRACK = "captions_track"
    private const val LANGUAGE = "captions_language"
    private const val LAST_LANGUAGE = "captions_last_language"
    private const val LAST = "LAST"
    private const val NONE = "NONE"
    private const val ANY = "ANY"
    private const val KEPT = 20

    /** Shown together at most: the lines YouTube hears overlap each other. */
    private const val LINES = 2

    /** The web version lists nothing for a guest, and its addresses are not always answered. */
    private val CLIENTS = listOf(YouTubeClient.IOS, YouTubeClient.WEB)

    /** What was chosen last. It holds for the next videos too, for as long as they have the language. */
    data class Choice(
        val trackId: String,
        val language: String,
        /** Picked in the menu for the video that plays, so the rules of the settings do not matter. */
        val picked: Boolean = false,
    )

    /** The last pick in the menu: until another one it is what the video shows, whatever the settings say. */
    private data class Picked(
        val videoId: String,
        val choice: Choice?,
    )

    val tracks = mutableStateMapOf<String, List<YouTubeCaptionTrack>>()
    val failed = mutableStateMapOf<String, Boolean>()

    private val texts = HashMap<String, List<YouTubeCaption>>()
    private val loading = HashSet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var loaded = false
    private var state by mutableStateOf<Choice?>(null)
    private var lastLanguage by mutableStateOf<String?>(null)
    private var picked by mutableStateOf<Picked?>(null)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun read(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = prefs(context)
        state = prefs.getString(LANGUAGE, null)?.let { Choice(prefs.getString(TRACK, null).orEmpty(), it) }
        lastLanguage = prefs.getString(LAST_LANGUAGE, null) ?: state?.language
    }

    /** What [videoId] should show; null while subtitles are off. */
    fun choice(
        context: Context,
        videoId: String?,
    ): Choice? {
        read(context)
        picked?.takeIf { it.videoId == videoId }?.let { return it.choice }
        val settings = Settings.shared
        return choice(state, lastLanguage, settings.captionsDefaultOn, settings.captionsPreferredLanguage, systemLanguage())
    }

    internal fun choice(
        remembered: Choice?,
        lastLanguage: String?,
        defaultOn: Boolean,
        preferred: String,
        systemLanguage: String,
    ): Choice? =
        when {
            !defaultOn && remembered == null -> null
            preferred != LAST -> Choice("", preferred)
            else -> remembered ?: Choice("", lastLanguage ?: systemLanguage)
        }

    private fun systemLanguage() = Locale.getDefault().toLanguageTag()

    /** The languages for subtitles inside a file on the phone, best first; empty leaves the choice to the file. */
    fun fileLanguages(context: Context): List<String> {
        val settings = Settings.shared
        if (!settings.captionsDefaultOn) return emptyList()
        read(context)
        val first = settings.captionsPreferredLanguage.takeIf { it != LAST } ?: lastLanguage ?: systemLanguage()
        return listOfNotNull(first, settings.captionsFallbackLanguage.takeIf { it != NONE && it != ANY })
    }

    fun choose(
        context: Context,
        videoId: String,
        track: YouTubeCaptionTrack?,
    ) {
        read(context)
        state = track?.let { Choice(it.id, it.language) }
        picked = Picked(videoId, state?.copy(picked = true))
        if (track != null) lastLanguage = track.language
        prefs(context).edit {
            putString(LAST_LANGUAGE, lastLanguage)
            putString(TRACK, track?.id)
            putString(LANGUAGE, track?.language)
        }
    }

    /** Looks up what subtitles [videoId] has, once for a video unless it failed. */
    fun load(videoId: String) {
        if (videoId in tracks || !loading.add(videoId)) return
        failed -= videoId
        scope.launch {
            try {
                val found = find(videoId)
                if (tracks.size >= KEPT) tracks.clear()
                tracks[videoId] = found
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("YouTubeCaptions", "Subtitles not listed: ${error::class.simpleName}")
                failed[videoId] = true
            } finally {
                loading -= videoId
            }
        }
    }

    private suspend fun find(videoId: String): List<YouTubeCaptionTrack> {
        var failure: Exception? = null
        for (client in CLIENTS) {
            try {
                YouTubeApi.captionTracks(videoId, client).takeIf { it.isNotEmpty() }?.let { return it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failure = error
            }
        }
        return failure?.let { throw it } ?: emptyList()
    }

    /** The lines of [track]. An address that is not answered is looked up again. */
    suspend fun text(
        videoId: String,
        track: YouTubeCaptionTrack,
    ): List<YouTubeCaption> {
        val key = "$videoId/${track.id}"
        texts[key]?.let { return it }
        val found =
            download(track)
                ?: CLIENTS.firstNotNullOfOrNull { client ->
                    attempt { YouTubeApi.captionTracks(videoId, client) }?.firstOrNull { it.id == track.id }?.let { download(it) }
                }
                ?: throw IOException("YouTube: no subtitles")
        if (texts.size >= KEPT) texts.clear()
        texts[key] = found
        return found
    }

    private suspend fun download(track: YouTubeCaptionTrack): List<YouTubeCaption>? =
        attempt {
            withContext(Dispatchers.IO) { parseText(InnerTubeLyricsApi(GlobalYouTube.innerTube).getText(textUrl(track.url))) }
        }?.takeIf { it.isNotEmpty() }

    private suspend fun <T> attempt(action: suspend () -> T): T? =
        try {
            action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

    internal fun textUrl(url: String): String {
        val address = url.replace(Regex("&fmt=[^&]*"), "").replace(Regex("""\?fmt=[^&]*&?"""), "?")
        return address + (if ('?' in address) "&" else "?") + "fmt=json3"
    }

    internal fun parseTracks(root: JsonObject): List<YouTubeCaptionTrack> {
        val list = root["captions"]["playerCaptionsTracklistRenderer"]["captionTracks"] as? JsonArray ?: return emptyList()
        return list.mapNotNull { track ->
            val language = track["languageCode"].string() ?: return@mapNotNull null
            val automatic = track["kind"].string() == "asr"
            val name = track["name"]
            YouTubeCaptionTrack(
                id = track["vssId"].string() ?: ((if (automatic) "a." else ".") + language),
                title =
                    (name["simpleText"].string() ?: (name["runs"] as? JsonArray)?.joinToString("") { it["text"].string().orEmpty() })
                        .orEmpty()
                        .ifBlank { language },
                language = language,
                automatic = automatic,
                url = track["baseUrl"].string()?.takeIf { it.startsWith("https://") } ?: return@mapNotNull null,
            )
        }
    }

    internal fun parseText(json: String): List<YouTubeCaption> {
        val events = Json.parseToJsonElement(json)["events"] as? JsonArray ?: return emptyList()
        return events
            .mapNotNull { event ->
                val start = event["tStartMs"].long() ?: return@mapNotNull null
                val length = event["dDurationMs"].long() ?: return@mapNotNull null
                val text =
                    (event["segs"] as? JsonArray)
                        ?.joinToString("") { it["utf8"].string().orEmpty() }
                        ?.replace("\u200B", "")
                        ?.trim()
                        ?.takeIf(String::isNotEmpty) ?: return@mapNotNull null
                YouTubeCaption(start, start + length, text)
            }.sortedBy { it.startMs }
    }

    /** The subtitles of the chosen language; the ones written by people are better. */
    internal fun pick(
        tracks: List<YouTubeCaptionTrack>,
        choice: Choice?,
        fallback: String = Settings.shared.captionsFallbackLanguage,
        allowAutomatic: Boolean = Settings.shared.captionsAllowAutomatic,
    ): YouTubeCaptionTrack? {
        if (choice == null) return null
        val usable = tracks.filter { allowAutomatic || !it.automatic }

        fun best(language: String): YouTubeCaptionTrack? =
            usable
                .filter { it.language.substringBefore('-') == language.substringBefore('-') }
                .minByOrNull { (if (it.automatic) 2 else 0) + if (it.language == language) 0 else 1 }
        return (if (choice.picked) tracks else usable).firstOrNull { it.id == choice.trackId }
            ?: best(choice.language)
            ?: when (fallback) {
                NONE -> null
                ANY -> usable.minByOrNull { if (it.automatic) 1 else 0 }
                else -> best(fallback)
            }
    }

    /** What is said at [positionMs]; empty in a pause. */
    internal fun at(
        captions: List<YouTubeCaption>,
        positionMs: Long,
    ): String {
        val next = captions.binarySearch { if (it.startMs <= positionMs) -1 else 1 }.let { if (it < 0) -it - 1 else it }
        return captions
            .subList((next - LINES).coerceAtLeast(0), next)
            .filter { positionMs < it.endMs }
            .joinToString("\n") { it.text }
    }

    private operator fun JsonElement?.get(name: String): JsonElement? = (this as? JsonObject)?.get(name)

    private fun JsonElement?.string(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun JsonElement?.long(): Long? = string()?.toLongOrNull()
}
