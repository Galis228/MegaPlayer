package com.megaplayer.android.youtube.download

import com.megaplayer.shared.playback.ffmpeg.HttpRangeInputStream
import com.metrolist.innertubex.extraction.StreamResolveException
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.Collections
import java.util.concurrent.Executors
import kotlin.random.Random

/** Downloads from a server on this machine that serves ranges, breaks off and expires addresses the way YouTube does. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34], application = android.app.Application::class)
class DownloadEngineTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val sound = Random(1).nextBytes(300_000)
    private val picture = Random(2).nextBytes(1_500_000)
    private val connected = MutableStateFlow(true)
    private val requests: MutableList<Pair<String, Long>> = Collections.synchronizedList(mutableListOf())
    private val refreshes = mutableListOf<Boolean>()
    private val failures = mutableListOf<Boolean>()
    private var free = Long.MAX_VALUE

    /** Answers instead of the usual range when it returns true. */
    @Volatile
    private var trouble: (HttpExchange, start: Long) -> Boolean = { _, _ -> false }

    private val client = OkHttpClient()
    private lateinit var server: HttpServer
    private val threads = Executors.newCachedThreadPool()

    @Before
    fun startServer() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0)
        server.executor = threads
        server.createContext("/") { exchange ->
            try {
                answer(exchange)
            } catch (_: IOException) {
                // The client may leave at any moment.
            } finally {
                exchange.close()
            }
        }
        server.start()
    }

    @After
    fun stopServer() {
        server.stop(0)
        threads.shutdownNow()
    }

    private fun answer(exchange: HttpExchange) {
        val path = exchange.requestURI.path
        val body = if (path.endsWith("audio")) sound else picture
        val header = exchange.requestHeaders.getFirst("Range")
        val query = Regex("range=(\\d+)-(\\d+)").find(exchange.requestURI.query.orEmpty())
        val (start, end) =
            if (header != null) {
                header.removePrefix("bytes=").split("-").let { it[0].toLong() to (it[1].toLongOrNull() ?: Long.MAX_VALUE) }
            } else {
                (query?.groupValues?.get(1)?.toLong() ?: 0L) to (query?.groupValues?.get(2)?.toLong() ?: Long.MAX_VALUE)
            }
        requests += path to start
        if (trouble(exchange, start)) return
        if (start >= body.size) {
            exchange.sendResponseHeaders(416, -1)
            return
        }
        val last = minOf(end, body.size - 1L)
        exchange.responseHeaders.add("Content-Range", "bytes $start-$last/${body.size}")
        exchange.sendResponseHeaders(206, last - start + 1)
        exchange.responseBody.write(body, start.toInt(), (last - start + 1).toInt())
    }

    private fun address(
        kind: PartKind,
        link: Int,
        itag: Int = 1,
    ): DownloadSource {
        val body = if (kind == PartKind.Audio) sound else picture
        val url = "http://127.0.0.1:${server.address.port}/$link/${kind.fileName}"
        return DownloadSource(kind, StreamFormat(itag, 7, body.size.toLong()), Access.Address(url, emptyMap(), 200_000))
    }

    private fun plan(vararg sources: DownloadSource) =
        DownloadPlan(sources.toList(), durationMs = 60_000, height = 720) { _, moved -> failures += moved }

    private fun file(kind: PartKind) = File(folder.root, kind.fileName)

    private fun engine(
        onSaved: suspend (Transfer) -> Unit = {},
        onProgress: (Transfer) -> Unit = {},
        resolve: suspend (link: Int) -> DownloadPlan,
    ) = DownloadEngine(
        file = ::file,
        resolve = { refresh ->
            refreshes += refresh
            resolve(refreshes.size)
        },
        connected = connected,
        awaitConnection = { connected.first { it } },
        freeBytes = { free },
        onProgress = onProgress,
        onSaved = onSaved,
        // The client of the app refuses every server that is not YouTube's.
        openRanges = { address, size ->
            HttpRangeInputStream(
                httpClient = client,
                url = address.url,
                requestHeaders = address.headers,
                mediaSize = size,
                chunkSize = address.chunkBytes,
                prefetchAhead = true,
                targetRequestDurationMs = 10_000,
            )
        },
    )

    private fun run(block: suspend () -> Unit) = runBlocking { withTimeout(60_000) { block() } }

    private fun assertWhole() {
        assertArrayEquals(sound, file(PartKind.Audio).readBytes())
        assertArrayEquals(picture, file(PartKind.Video).readBytes())
    }

    @Test
    fun `sound and picture are saved in ranges`() =
        run {
            val result = engine { plan(address(PartKind.Audio, it), address(PartKind.Video, it)) }.run(Transfer())
            assertWhole()
            assertTrue(result.parts.all { it.done })
            assertEquals(1_800_000L, result.received)
            assertTrue(requests.count { it.first.endsWith("video") } > 1)
        }

    @Test
    fun `an expired address is replaced and the file goes on from the same place`() =
        run {
            trouble = { exchange, start ->
                val expired = exchange.requestURI.path == "/1/video" && start >= 600_000
                if (expired) exchange.sendResponseHeaders(403, -1)
                expired
            }
            engine { plan(address(PartKind.Audio, it), address(PartKind.Video, it)) }.run(Transfer())
            assertWhole()
            assertEquals(listOf(false, true), refreshes)
            // It had worked, so the client is not to blame.
            assertEquals(listOf(true), failures)
            assertTrue(requests.none { it.first == "/2/audio" })
            assertTrue(requests.filter { it.first == "/2/video" }.minOf { it.second } >= 400_000)
        }

    @Test
    fun `a broken connection does not spoil the file`() =
        run {
            var breaks = 2
            trouble = { exchange, start ->
                if (start >= 400_000 && breaks > 0) {
                    breaks--
                    exchange.responseHeaders.add("Content-Range", "bytes $start-${start + 199_999}/${picture.size}")
                    exchange.sendResponseHeaders(206, 200_000)
                    exchange.responseBody.write(picture, start.toInt(), 70_000)
                    exchange.responseBody.flush()
                    true
                } else {
                    false
                }
            }
            engine { plan(address(PartKind.Audio, it), address(PartKind.Video, it)) }.run(Transfer())
            assertEquals(0, breaks)
            assertWhole()
        }

    @Test
    fun `a download goes on after the app was closed`() =
        run {
            file(PartKind.Audio).writeBytes(sound)
            // The end of the file was written but not yet counted.
            file(PartKind.Video).writeBytes(picture.copyOf(500_000) + ByteArray(1_000))
            val saved =
                Transfer(
                    listOf(
                        DownloadPart(PartKind.Audio, StreamFormat(1, 7, sound.size.toLong()), sound.size.toLong(), done = true),
                        DownloadPart(PartKind.Video, StreamFormat(1, 7, picture.size.toLong()), 500_000),
                    ),
                )
            engine { plan(address(PartKind.Audio, it), address(PartKind.Video, it)) }.run(saved)
            assertWhole()
            assertTrue(requests.none { it.first.endsWith("audio") })
            assertEquals(500_000L, requests.minOf { it.second })
        }

    @Test
    fun `another encoding is asked about once more and then starts over`() =
        run {
            file(PartKind.Video).writeBytes(ByteArray(500_000))
            val saved = Transfer(listOf(DownloadPart(PartKind.Video, StreamFormat(9, 7, 2_000_000), 500_000)))
            engine { plan(address(PartKind.Video, it)) }.run(saved)
            assertEquals(listOf(false, true), refreshes)
            assertArrayEquals(picture, file(PartKind.Video).readBytes())
        }

    @Test
    fun `a lost connection is waited for`() =
        run {
            val engine =
                engine(onProgress = { if (it.received in 700_000L..1_000_000L && refreshes.size == 1) connected.value = false }) {
                    plan(address(PartKind.Audio, it), address(PartKind.Video, it))
                }
            runBlocking {
                val result = async { engine.run(Transfer()) }
                connected.first { !it }
                delay(300)
                assertFalse(result.isCompleted)
                connected.value = true
                result.await()
            }
            assertWhole()
            assertEquals(emptyList<Boolean>(), failures)
        }

    @Test
    fun `a full phone stops the download before it begins`() =
        run {
            free = SPARE_BYTES + 1_000_000
            assertEquals(DownloadError.NoSpace, errorOf { engine { plan(address(PartKind.Video, it)) }.run(Transfer()) })
            assertTrue(requests.isEmpty())
        }

    @Test
    fun `an unavailable video is not asked for again`() =
        run {
            val closed: suspend (
                Int,
            ) -> DownloadPlan = { throw StreamResolveException(StreamResolveException.Reason.UNAVAILABLE, "closed") }
            assertEquals(DownloadError.Unavailable, errorOf { engine(resolve = closed).run(Transfer()) })
            assertEquals(1, refreshes.size)
        }

    @Test
    fun `a stream served by time skips what is known and fills what is missing`() =
        run {
            val asked = mutableListOf<Long>()
            val stream =
                Access.Stream { positionMs ->
                    asked += positionMs
                    flow {
                        // Pieces of 100 000 bytes and four seconds each; the first look starts too far ahead.
                        val first = if (asked.size == 1) 8 else (positionMs / 4_000).toInt()
                        for (index in first until 15) {
                            val start = index * 100_000
                            emit(Piece(start.toLong(), picture.copyOfRange(start, start + 100_000), (index + 1) * 4_000L))
                        }
                    }
                }
            val format = StreamFormat(1, 7)
            file(PartKind.Video).writeBytes(picture.copyOf(550_000))
            val saved = Transfer(listOf(DownloadPart(PartKind.Video, format, 550_000, positionMs = 22_000)))
            val result = engine { plan(DownloadSource(PartKind.Video, format, stream)) }.run(saved)
            assertArrayEquals(picture, file(PartKind.Video).readBytes())
            assertEquals(listOf(22_000L, 0L), asked)
            assertEquals(1_500_000L, result.total)
        }

    private suspend fun errorOf(action: suspend () -> Unit): DownloadError? {
        try {
            action()
        } catch (error: DownloadException) {
            return error.error
        }
        fail("The download was expected to fail")
        return null
    }
}
