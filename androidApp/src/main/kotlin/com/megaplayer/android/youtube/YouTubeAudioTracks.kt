package com.megaplayer.android.youtube

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import com.megaplayer.shared.network.interceptedHttpClient
import com.megaplayer.shared.network.sharedOkHttpClient
import com.megaplayer.shared.state.GlobalInnerTube
import com.megaplayer.shared.utils.Logger
import com.megaplayer.shared.youtube.logging.MegaPlayerInnerTubeLogger
import com.megaplayer.shared.youtube.playback.DefaultStreamResolver
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import com.megaplayer.shared.youtube.playback.StreamResolver
import com.megaplayer.shared.youtube.playback.audioContentTag
import com.megaplayer.shared.youtube.strategy.ClientHealthTracker
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.strategy.ContentAwareFallbackStrategy
import com.metrolist.innertubex.models.YouTubeClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.koin.mp.KoinPlatform
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** A voice that a YouTube video can be heard with. */
data class YouTubeAudioTrack(
    val id: String,
    val title: String,
    val kind: Kind,
) {
    enum class Kind(
        val text: String?,
    ) {
        Original("Оригинал"),
        Dubbed("Дубляж"),
        AutoDubbed("Автоматический дубляж"),
        Descriptive("С описанием происходящего"),
        Other(null),
    }
}

/** What one client of YouTube tells about the voices of a video. */
internal class YouTubeSoundTracks(
    /** The tracks that come as files of their own. */
    val separate: List<YouTubeAudioTrack>,
    /** The address of the playlist, where the voices made by YouTube itself usually are. */
    val playlistUrl: String?,
)

/** A track that comes only in the playlist of [client]. */
internal class YouTubeVoicePlaylist(
    val url: String,
    val client: YouTubeClient,
)

/** The sound tracks of YouTube videos in several languages. The original one plays until another is chosen. */
object YouTubeAudioTracks {
    private const val KEPT = 50

    /** Each of them may know tracks that the others do not. */
    private val CLIENTS = listOf(YouTubeClient.VISIONOS, YouTubeClient.IOS, YouTubeClient.WEB)

    /** The ones with playlists that open without a token, the better one first. */
    private val PLAYLIST_CLIENTS = listOf(YouTubeClient.VISIONOS, YouTubeClient.IOS)
    private val RUSSIAN = Locale.forLanguageTag("ru")

    /** Empty for a video that has only one. */
    val tracks = mutableStateMapOf<String, List<YouTubeAudioTrack>>()

    /** The tracks chosen instead of the original ones, by the id of the video. */
    private val chosen = mutableStateMapOf<String, String>()

    private val loading = HashSet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun chosenId(videoId: String): String? = chosen[videoId]

    fun current(videoId: String): YouTubeAudioTrack? {
        val all = tracks[videoId].orEmpty()
        return all.firstOrNull { it.id == chosen[videoId] } ?: all.firstOrNull { it.kind == YouTubeAudioTrack.Kind.Original }
    }

    fun choose(
        videoId: String,
        track: YouTubeAudioTrack,
    ) {
        if (track.kind == YouTubeAudioTrack.Kind.Original) chosen -= videoId else chosen[videoId] = track.id
    }

    /** Goes back to the original when YouTube does not give the chosen track. */
    internal fun giveUp(
        context: Context,
        videoId: String,
        trackId: String,
    ) {
        scope.launch {
            broken -= videoId
            if (chosen[videoId] != trackId) return@launch
            chosen -= videoId
            YouTubeAccount.toast(context, "YouTube не отдал эту дорожку, играет оригинал")
        }
    }

    /** Looks up which tracks [videoId] has, once for a video unless it failed. */
    fun load(videoId: String) {
        if (videoId in tracks || !loading.add(videoId)) return
        scope.launch {
            try {
                val found = find(videoId)
                if (tracks.size >= KEPT) tracks.clear()
                tracks[videoId] = found
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("YouTubeAudioTracks", "Sound tracks not listed: ${error::class.simpleName}")
            } finally {
                loading -= videoId
            }
        }
    }

    private suspend fun find(videoId: String): List<YouTubeAudioTrack> =
        coroutineScope {
            val answers =
                CLIENTS
                    .map { client ->
                        async {
                            try {
                                val answer = YouTubeApi.soundTracks(videoId, client)
                                val voices = if (client in PLAYLIST_CLIENTS) playlistTracks(answer.playlistUrl, client) else emptyList()
                                Result.success(answer.separate to voices.map { it.first })
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                Logger.w("YouTubeAudioTracks", "${client.clientName} lists no tracks: ${error::class.simpleName}")
                                Result.failure(error)
                            }
                        }
                    }.awaitAll()
            val known = answers.mapNotNull { it.getOrNull() }
            if (known.isEmpty()) answers.firstNotNullOf { it.exceptionOrNull() }.let { throw it }
            separate[videoId] = known.flatMap { it.first }.mapTo(HashSet()) { it.id }
            merge(known.flatMap { it.first } + known.flatMap { it.second })
        }

    /** The tracks that come as files of their own; the others only play from a playlist. */
    private val separate = ConcurrentHashMap<String, Set<String>>()

    /** Every track once, the original one first. A lone track is no choice. */
    internal fun merge(all: List<YouTubeAudioTrack>): List<YouTubeAudioTrack> {
        val once =
            all.groupBy { it.id }.values.map { same ->
                same.firstOrNull { it.kind != YouTubeAudioTrack.Kind.Other } ?: same.first()
            }
        if (once.size < 2) return emptyList()
        return once
            .map { track -> if (once.count { it.title == track.title } > 1) track.copy(title = detailedTitle(track)) else track }
            .sortedWith(compareBy({ it.kind != YouTubeAudioTrack.Kind.Original }, { it.title }))
    }

    private fun detailedTitle(track: YouTubeAudioTrack): String = language(track.id, detailed = true, name = track.title)

    private suspend fun playlistTracks(
        url: String?,
        client: YouTubeClient,
    ): List<Pair<YouTubeAudioTrack, String>> {
        if (url == null) return emptyList()
        return withContext(Dispatchers.IO) {
            val request =
                Request
                    .Builder()
                    .url(url)
                    .header("User-Agent", client.userAgent)
                    .build()
            sharedOkHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("YouTube: HTTP ${response.code}")
                parsePlaylist(url, response.body.string())
            }
        }
    }

    /** The playlists that broke off while playing, by the video. */
    private val broken = ConcurrentHashMap<String, Set<String>>()

    internal fun avoid(
        videoId: String,
        playlist: YouTubeVoicePlaylist,
    ) {
        broken.merge(videoId, setOf(playlist.client.clientName)) { old, new -> old + new }
    }

    /** Whether [trackId] can be looked up as a file of its own. */
    internal fun isSeparate(
        videoId: String,
        trackId: String,
    ): Boolean = separate[videoId]?.contains(trackId) != false

    /** A fresh address of the chosen track from a playlist, or null when nobody gives it. */
    internal suspend fun playlist(
        videoId: String,
        trackId: String,
    ): YouTubeVoicePlaylist? {
        var offline: IOException? = null
        for (client in PLAYLIST_CLIENTS) {
            if (client.clientName in broken[videoId].orEmpty()) continue
            try {
                val found = playlistTracks(YouTubeApi.soundTracks(videoId, client).playlistUrl, client)
                found.lastOrNull { it.first.id == trackId }?.let { return YouTubeVoicePlaylist(it.second, client) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("YouTubeAudioTracks", "No playlist from ${client.clientName}: ${error::class.simpleName}")
                if (error is IOException) offline = error
            }
        }
        if (!PlaybackNetworkStateStore.current.connected) offline?.let { throw it }
        return null
    }

    internal fun parseAnswer(root: JsonObject) =
        YouTubeSoundTracks(parse(root), root["streamingData"]["hlsManifestUrl"].string()?.takeIf { it.isNotBlank() })

    private val attribute = Regex("""([A-Z0-9-]+)=("[^"]*"|[^,]*)""")

    /** The voices of a master playlist with their addresses; the better sounding ones come last. */
    internal fun parsePlaylist(
        url: String,
        text: String,
    ): List<Pair<YouTubeAudioTrack, String>> =
        text
            .lineSequence()
            .filter { it.startsWith("#EXT-X-MEDIA:") }
            .map { line -> attribute.findAll(line.substringAfter(':')).associate { it.groupValues[1] to it.groupValues[2].trim('"') } }
            .filter { it["TYPE"] == "AUDIO" }
            .sortedBy { it["GROUP-ID"]?.toIntOrNull() ?: 0 }
            .mapNotNull { media ->
                val address = media["URI"]?.let { url.toHttpUrlOrNull()?.resolve(it)?.toString() } ?: return@mapNotNull null
                val id = media["YT-EXT-AUDIO-CONTENT-ID"] ?: media["LANGUAGE"] ?: return@mapNotNull null
                val name = media["NAME"].orEmpty()
                val kind =
                    when {
                        "dubbed-auto" in name || id.endsWith(".10") -> YouTubeAudioTrack.Kind.AutoDubbed
                        "original" in name || id.endsWith(".4") -> YouTubeAudioTrack.Kind.Original
                        "descriptive" in name || id.endsWith(".2") -> YouTubeAudioTrack.Kind.Descriptive
                        "dubbed" in name || id.endsWith(".3") -> YouTubeAudioTrack.Kind.Dubbed
                        else -> YouTubeAudioTrack.Kind.Other
                    }
                YouTubeAudioTrack(id, language(id, detailed = false, name = name.substringBefore(" - ")), kind) to address
            }.toList()

    /** The tracks in an answer of the player, the original one first. */
    internal fun parse(root: JsonObject): List<YouTubeAudioTrack> {
        val formats =
            (root["streamingData"]["adaptiveFormats"] as? JsonArray)
                .orEmpty()
                .filter { it["audioTrack"]["id"].string() != null }
                .distinctBy { it["audioTrack"]["id"].string() }
        val contents = formats.map { format -> format["xtags"].string()?.let(::audioContentTag) }
        val marked = "original" in contents
        val languages = formats.map { language(it, detailed = false) }
        return formats
            .mapIndexed { i, format ->
                YouTubeAudioTrack(
                    id = format["audioTrack"]["id"].string().orEmpty(),
                    title = if (languages.count { it == languages[i] } > 1) language(format, detailed = true) else languages[i],
                    kind =
                        when (contents[i]) {
                            "original" -> YouTubeAudioTrack.Kind.Original
                            "dubbed" -> YouTubeAudioTrack.Kind.Dubbed
                            "dubbed-auto" -> YouTubeAudioTrack.Kind.AutoDubbed
                            "descriptive" -> YouTubeAudioTrack.Kind.Descriptive
                            null if !marked && format["audioTrack"]["audioIsDefault"].string() == "true" -> YouTubeAudioTrack.Kind.Original
                            else -> YouTubeAudioTrack.Kind.Other
                        },
                )
            }.sortedWith(compareBy({ it.kind != YouTubeAudioTrack.Kind.Original }, { it.title }))
    }

    private fun language(
        format: JsonElement,
        detailed: Boolean,
    ): String = language(format["audioTrack"]["id"].string().orEmpty(), detailed, format["audioTrack"]["displayName"].string())

    /** "Английский" for "en-US.4", or with the country when [detailed]; [name] is for a language the phone does not know. */
    private fun language(
        id: String,
        detailed: Boolean,
        name: String?,
    ): String {
        val tag = id.substringBefore('.')
        val locale = Locale.forLanguageTag(tag)
        val own = if (detailed) locale.getDisplayName(RUSSIAN) else locale.getDisplayLanguage(RUSSIAN)
        val known = own.isNotBlank() && !own.equals(locale.language, ignoreCase = true)
        val shown = if (known) own else name?.takeIf { it.isNotBlank() } ?: tag
        return shown.replaceFirstChar { it.titlecase(RUSSIAN) }
    }

    /** What the streams of a video were looked up with last; the resolver itself does not know about tracks. */
    private val resolved = ConcurrentHashMap<String, String>()

    /**
     * Finds streams with the track [trackId]. It is apart from the usual one, which serves the music too: here the answers
     * of YouTube are left with only the chosen track, so nothing else can be taken.
     */
    internal suspend fun resolver(
        videoId: String,
        trackId: String,
    ): StreamResolver {
        syncSession()
        if (resolved.size > KEPT) resolved.keys.retainAll(setOf(videoId))
        if (resolved.put(videoId, trackId) != trackId) dubbedResolver.clearPlaybackFailures(videoId)
        return dubbedResolver
    }

    private val dubbedTube by lazy { InnerTube(interceptedHttpClient(::keepChosenTrack), logger = MegaPlayerInnerTubeLogger) }

    private val dubbedResolver: StreamResolver by lazy {
        val koin = KoinPlatform.getKoin()
        val cipher = koin.get<YouTubeCipherService>()
        val tokens = koin.get<TokenProvider>()
        // A client that only lacks the track must not count as a broken one.
        val health = ClientHealthTracker(persistenceEnabled = false)
        val extractor =
            InnerTubeExtractor(
                configParser =
                    YtConfigParserImpl(
                        GlobalInnerTube.client,
                        dubbedTube,
                        koin.get<RemotePlayerConfigStore>(),
                        MegaPlayerInnerTubeLogger,
                        cipherService = cipher,
                    ),
                cipherService = cipher,
                innerTube = dubbedTube,
                fallbackStrategy = ContentAwareFallbackStrategy(health),
                tokenProvider = tokens,
                clientHealthMonitor = health,
                logger = MegaPlayerInnerTubeLogger,
            )
        DefaultStreamResolver(
            extractor = extractor,
            innerTube = dubbedTube,
            tokenProvider = tokens,
            clientHealthTracker = health,
            playerConfigRefresh = { cipher.refreshAfterStreamRejection() },
            originalAudioOnly = false,
        )
    }

    private var synced: InnerTube.SessionSnapshot? = null

    /** Setting the same session again would end the lookups that are going on. */
    @Synchronized
    private fun syncSession() {
        val session = GlobalInnerTube.instance.sessionSnapshot()
        if (session == synced) return
        synced = session
        dubbedTube.locale = session.locale
        dubbedTube.regionOverrideActive = session.regionOverrideActive
        dubbedTube.replaceSession(
            cookie = session.cookie,
            visitorData = session.visitorData,
            dataSyncId = session.dataSyncId,
            authUser = session.authUser,
            useLoginForBrowse = session.useLoginForBrowse,
            delegatedSessionId = session.delegatedSessionId,
        )
    }

    private fun keepChosenTrack(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!request.url.encodedPath.endsWith("/player")) return chain.proceed(request)
        // Without this header OkHttp unpacks the answer itself.
        val response = chain.proceed(request.newBuilder().removeHeader("Accept-Encoding").build())
        if (!response.isSuccessful) return response
        val type = response.body.contentType()
        val answer = keepTrack(response.body.string()) { resolved[it] }
        return response
            .newBuilder()
            .removeHeader("Content-Length")
            .body(answer.toResponseBody(type))
            .build()
    }

    /** Takes the other tracks out of an [answer] of the player, and everything that has the sound built in. */
    internal fun keepTrack(
        answer: String,
        trackOf: (videoId: String) -> String?,
    ): String {
        val root = runCatching { Json.parseToJsonElement(answer) }.getOrNull() as? JsonObject ?: return answer
        val streams = root["streamingData"] as? JsonObject ?: return answer
        val track = root["videoDetails"]["videoId"].string()?.let(trackOf) ?: return answer
        val formats =
            (streams["adaptiveFormats"] as? JsonArray).orEmpty().filter {
                it["mimeType"].string()?.startsWith("audio/") != true || it["audioTrack"]["id"].string() == track
            }
        val kept = streams - setOf("formats", "hlsManifestUrl", "dashManifestUrl") + ("adaptiveFormats" to JsonArray(formats))
        return JsonObject(root + ("streamingData" to JsonObject(kept))).toString()
    }

    private operator fun JsonElement?.get(name: String): JsonElement? = (this as? JsonObject)?.get(name)

    private fun JsonElement?.string(): String? = (this as? JsonPrimitive)?.contentOrNull
}
