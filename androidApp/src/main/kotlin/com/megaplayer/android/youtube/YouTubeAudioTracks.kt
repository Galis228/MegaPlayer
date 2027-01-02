package com.megaplayer.android.youtube

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import com.megaplayer.shared.network.interceptedHttpClient
import com.megaplayer.shared.state.GlobalInnerTube
import com.megaplayer.shared.utils.Logger
import com.megaplayer.shared.youtube.logging.MegaPlayerInnerTubeLogger
import com.megaplayer.shared.youtube.playback.DefaultStreamResolver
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
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.koin.mp.KoinPlatform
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

/** The sound tracks of YouTube videos in several languages. The original one plays until another is chosen. */
object YouTubeAudioTracks {
    private const val KEPT = 50

    /** The first one that lists several tracks is enough. */
    private val CLIENTS = listOf(YouTubeClient.IOS, YouTubeClient.WEB)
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

    private suspend fun find(videoId: String): List<YouTubeAudioTrack> {
        var failure: Exception? = null
        for (client in CLIENTS) {
            try {
                YouTubeApi.audioTracks(videoId, client).takeIf { it.size > 1 }?.let { return it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failure = error
            }
        }
        return failure?.let { throw it } ?: emptyList()
    }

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

    /** "Английский" for "en-US.4", or with the country when [detailed]. */
    private fun language(
        format: JsonElement,
        detailed: Boolean,
    ): String {
        val tag = format["audioTrack"]["id"].string().orEmpty().substringBefore('.')
        val locale = Locale.forLanguageTag(tag)
        val name = if (detailed) locale.getDisplayName(RUSSIAN) else locale.getDisplayLanguage(RUSSIAN)
        val known = name.isNotBlank() && !name.equals(locale.language, ignoreCase = true)
        val shown = if (known) name else format["audioTrack"]["displayName"].string() ?: tag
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
