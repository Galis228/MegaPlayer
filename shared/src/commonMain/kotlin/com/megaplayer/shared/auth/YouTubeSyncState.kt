package com.megaplayer.shared.auth

import com.megaplayer.shared.youtube.logging.YtLogger
import com.megaplayer.shared.youtube.playback.PlaybackNetworkState
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What is kept in step with YouTube Music, as people know it. */
enum class YouTubeSyncPart { ACCOUNT, LIBRARY, LIKES, PLAYLISTS, HISTORY }

internal fun youTubeSyncPart(operation: String): YouTubeSyncPart =
    when (operation.substringBefore(':')) {
        "account" -> YouTubeSyncPart.ACCOUNT
        "likes", "votes" -> YouTubeSyncPart.LIKES
        "playlist-membership" -> YouTubeSyncPart.PLAYLISTS
        "history" -> YouTubeSyncPart.HISTORY
        else -> YouTubeSyncPart.LIBRARY
    }

object YouTubeSyncState {
    class Failure internal constructor(
        val operation: String,
        val retry: suspend () -> Unit,
    ) {
        val part: YouTubeSyncPart get() = youTubeSyncPart(operation)
    }

    private val retries = YouTubeSyncRetries(CoroutineScope(SupervisorJob() + Dispatchers.Default), PlaybackNetworkStateStore.state)

    /** Everything that is out of step, including what is still being retried quietly. */
    val failures: StateFlow<Map<String, Failure>> = retries.failures

    /** What a person should hear about. */
    val visible: StateFlow<Map<String, Failure>> = retries.visible

    /**
     * [byUser] is for something a person has just asked for, [retried] for work that has already repeated itself.
     * Anything else is first repeated in the background, and only then becomes [visible].
     */
    fun failed(
        operation: String,
        replaceExisting: Boolean = false,
        byUser: Boolean = false,
        retried: Boolean = false,
        retry: suspend () -> Unit,
    ) = retries.failed(Failure(operation, retry), replaceExisting, byUser, retried)

    fun succeeded(operation: String) = retries.succeeded(operation)

    /** Repeats what a person asked to repeat; another failure is shown at once. */
    fun retryNow(failures: Collection<Failure>) = retries.retryNow(failures)

    /** Not shown again until it works once or a person asks for it. */
    fun dismiss(failures: Collection<Failure>) = retries.dismiss(failures)

    fun clear() = retries.clear()
}

internal class YouTubeSyncRetries(
    private val scope: CoroutineScope,
    private val network: StateFlow<PlaybackNetworkState>,
    private val delays: List<Duration> = listOf(10.seconds, 45.seconds, 3.minutes),
) {
    private class Progress {
        var attempts = 0
        var waiting: Job? = null
        var askedByUser = false
        var dismissed = false
    }

    private val lock = SynchronizedObject()
    private val progress = mutableMapOf<String, Progress>()
    private val _failures = MutableStateFlow<Map<String, YouTubeSyncState.Failure>>(emptyMap())
    private val _visible = MutableStateFlow<Map<String, YouTubeSyncState.Failure>>(emptyMap())
    val failures = _failures.asStateFlow()
    val visible = _visible.asStateFlow()

    fun failed(
        failure: YouTubeSyncState.Failure,
        replaceExisting: Boolean,
        byUser: Boolean,
        retried: Boolean,
    ) = synchronized(lock) {
        val operation = failure.operation
        val state = progress.getOrPut(operation, ::Progress)
        val current = _failures.value[operation]?.takeUnless { replaceExisting } ?: failure
        _failures.update { it + (operation to current) }
        if (operation in _visible.value) _visible.update { it + (operation to current) }
        if (byUser) {
            state.askedByUser = true
            state.dismissed = false
        }
        // Without a connection there is nothing to tell yet: it is repeated as soon as there is one.
        val tellNow = state.askedByUser && network.value.connected
        when {
            tellNow || retried -> {
                state.askedByUser = false
                show(state, current)
            }

            state.waiting != null -> {
                Unit
            }

            else -> {
                val pause = delays.getOrNull(state.attempts)
                if (pause == null) show(state, current) else retryLater(state, operation, pause)
            }
        }
    }

    private fun show(
        state: Progress,
        failure: YouTubeSyncState.Failure,
    ) {
        state.waiting?.cancel()
        state.waiting = null
        if (!state.dismissed) _visible.update { it + (failure.operation to failure) }
    }

    private fun retryLater(
        state: Progress,
        operation: String,
        pause: Duration,
    ) {
        state.waiting =
            scope.launch {
                delay(pause)
                network.first { it.connected }
                val failure =
                    synchronized(lock) {
                        if (progress[operation] === state) {
                            state.waiting = null
                            state.attempts++
                            _failures.value[operation]
                        } else {
                            null
                        }
                    }
                failure?.let { run(it) }
            }
    }

    private suspend fun run(failure: YouTubeSyncState.Failure) {
        try {
            failure.retry()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            YtLogger.w("YouTubeSync", "Retry of ${failure.part} failed type=${error::class.simpleName}")
            failed(failure, replaceExisting = false, byUser = false, retried = false)
        }
    }

    fun succeeded(operation: String) =
        synchronized(lock) {
            progress.remove(operation)?.waiting?.cancel()
            _failures.update { it - operation }
            _visible.update { it - operation }
        }

    fun retryNow(failures: Collection<YouTubeSyncState.Failure>) =
        failures.forEach { failure ->
            synchronized(lock) {
                val state = progress.getOrPut(failure.operation, ::Progress)
                state.waiting?.cancel()
                state.waiting = null
                state.askedByUser = true
                state.dismissed = false
                _visible.update { it - failure.operation }
            }
            scope.launch { run(failure) }
        }

    fun dismiss(failures: Collection<YouTubeSyncState.Failure>) =
        synchronized(lock) {
            failures.forEach { failure ->
                progress[failure.operation]?.dismissed = true
                _visible.update { it - failure.operation }
            }
        }

    fun clear() =
        synchronized(lock) {
            progress.values.forEach { it.waiting?.cancel() }
            progress.clear()
            _failures.value = emptyMap()
            _visible.value = emptyMap()
        }
}
