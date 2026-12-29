package com.megaplayer.shared.network

import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.io.IOException

/** Offline mode refused a request, so the device's network was never used. */
class OfflineModeException : IOException("Offline mode blocks internet access")

/** Local devices and services on this machine stay reachable because they use no internet data. */
fun isBlockedByOfflineMode(host: String): Boolean = PlaybackNetworkStateStore.blocked.value && !isLocalNetworkHost(host)

fun ensureAllowedByOfflineMode(host: String) {
    if (isBlockedByOfflineMode(host)) throw OfflineModeException()
}

/** Runs [block], and ends it with an [OfflineModeException] as soon as offline mode blocks the internet. */
suspend fun <T> endWhenOfflineModeBlocks(block: suspend () -> T): T =
    coroutineScope {
        if (PlaybackNetworkStateStore.blocked.value) throw OfflineModeException()
        // Undispatched, so the watcher is active before the block runs.
        val watcher =
            launch(start = CoroutineStart.UNDISPATCHED) {
                PlaybackNetworkStateStore.blocked.first { it }
                throw OfflineModeException()
            }
        try {
            block()
        } finally {
            watcher.cancel()
        }
    }

internal fun isLocalNetworkHost(host: String): Boolean {
    val name = host.removeSurrounding("[", "]").lowercase()
    return name == "localhost" || name.endsWith(".local") || isLanHost(name, allowLoopback = true)
}

private fun isLanHost(
    value: String,
    allowLoopback: Boolean,
): Boolean {
    val host = value.substringBefore('%')
    if ('%' in value) {
        val zone = value.substringAfter('%')
        if (':' !in host || zone.isEmpty() || zone.any { !it.isLetterOrDigit() && it !in "._-" }) return false
    }
    val ipv4 = host.split('.')
    if (
        ipv4.size == 4 &&
        ipv4.all { part ->
            part.isNotEmpty() &&
                part.all(Char::isDigit) &&
                (part == "0" || !part.startsWith('0')) &&
                part.toIntOrNull()?.let { it in 0..255 } == true
        }
    ) {
        val first = ipv4[0].toInt()
        val second = ipv4[1].toInt()
        return first == 10 || (first == 172 && second in 16..31) || (first == 192 && second == 168) ||
            (first == 100 && second in 64..127) || (allowLoopback && first == 127)
    }
    if (':' !in host || host.any { it !in "0123456789abcdefABCDEF:" }) return false
    val halves = host.split("::")
    if (halves.size > 2) return false
    val hextets = halves.flatMap { if (it.isEmpty()) emptyList() else it.split(':') }
    if (hextets.any { it.length !in 1..4 }) return false
    if (if (halves.size == 2) hextets.size !in 1..7 else hextets.size != 8) return false
    if (allowLoopback && host.substringAfterLast(':').toIntOrNull(16) == 1 &&
        hextets.dropLast(1).all { it.toInt(16) == 0 }
    ) {
        return true
    }
    val firstHextet = host.substringBefore(':').toIntOrNull(16) ?: return false
    return firstHextet and 0xfe00 == 0xfc00 || firstHextet and 0xffc0 == 0xfe80
}

/** For clients that do not share the guarded OkHttp transport. Also ends requests and sockets that are open when the block starts. */
val OfflineModeGuard =
    createClientPlugin("OfflineModeGuard") {
        on(Send) { request ->
            val host = request.url.host
            if (isLocalNetworkHost(host)) return@on proceed(request)
            ensureAllowedByOfflineMode(host)
            val requestJob = request.executionContext
            val watcher =
                client.launch(Dispatchers.Default) {
                    PlaybackNetworkStateStore.blocked.first { it }
                    val cause = OfflineModeException()
                    requestJob.cancel(CancellationException(cause.message, cause))
                }
            requestJob.invokeOnCompletion { watcher.cancel() }
            proceed(request)
        }
    }
