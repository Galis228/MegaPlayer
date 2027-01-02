package com.megaplayer.android.youtube

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import com.megaplayer.shared.auth.hasSupportedYouTubeAuthCookie
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.utils.Logger
import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.statement.HttpResponse
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.put
import java.io.IOException

/** What the signed-in Google account does on YouTube. The login is the one used for music. */
object YouTubeAccount {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val innerTube get() = GlobalYouTube.innerTube

    /** Changes made in the app since a page was loaded; they win over what the page says. */
    private val subscriptions = mutableStateMapOf<String, Boolean>()
    private val ratings = mutableStateMapOf<String, YouTubeRating>()
    private val bells = mutableStateMapOf<String, YouTubeBell>()

    var unseenNotifications by mutableIntStateOf(0)
        private set

    val isSignedIn: Boolean get() = hasSupportedYouTubeAuthCookie(Settings.shared.innerTubeCookie)

    /** Changes when another account or channel is chosen, so that the lists are loaded again. */
    val key: String?
        get() = if (isSignedIn) "${Settings.shared.innerTubeAuthUser}:${Settings.shared.dataSyncId}" else null

    fun reset() {
        subscriptions.clear()
        ratings.clear()
        bells.clear()
        unseenNotifications = 0
    }

    fun refreshNotifications() {
        if (!isSignedIn) return
        scope.launch { runCatching { YouTubeApi.unseenNotifications() }.onSuccess { unseenNotifications = it } }
    }

    fun notificationsSeen() {
        unseenNotifications = 0
    }

    fun isSubscribed(channel: YouTubeChannel): Boolean = subscriptions[channel.id] ?: channel.subscribed

    fun setSubscribed(
        context: Context,
        channel: YouTubeChannel,
        subscribed: Boolean,
    ) {
        val bell = bells[channel.id]
        change(
            context,
            apply = {
                subscriptions[channel.id] = subscribed
                // A new subscription starts with this choice.
                val fresh = (bell ?: channel.bell)?.copy(current = YouTubeBellLevel.Personalized)
                if (subscribed && fresh != null) bells[channel.id] = fresh
            },
            revert = {
                subscriptions[channel.id] = !subscribed
                if (bell == null) bells.remove(channel.id) else bells[channel.id] = bell
            },
            after = { if (subscribed) loadBell(channel.id) },
        ) {
            if (subscribed) {
                innerTube.subscribeChannel(YouTubeClient.WEB, channel.id)
            } else {
                innerTube.unsubscribeChannel(YouTubeClient.WEB, channel.id)
            }
        }
    }

    /** Null when there is nothing to choose: no account, no subscription, or YouTube did not send the choices. */
    fun bell(channel: YouTubeChannel): YouTubeBell? = if (isSignedIn && isSubscribed(channel)) bells[channel.id] ?: channel.bell else null

    fun setBell(
        context: Context,
        channel: YouTubeChannel,
        level: YouTubeBellLevel,
    ) {
        val before = bell(channel) ?: return
        val params = before.commands[level] ?: return
        if (level == before.current) return
        change(
            context,
            apply = { bells[channel.id] = before.copy(current = level) },
            // A choice made meanwhile stays.
            revert = { if (bells[channel.id]?.current == level) bells[channel.id] = before },
        ) { YouTubeRequests.post("notification/modify_channel_preference") { put("params", params) } }
    }

    private suspend fun loadBell(channelId: String) {
        val account = key
        val loaded =
            try {
                YouTubeApi.channel(channelId).channel.bell
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("YouTubeAccount", "No bell: ${error::class.simpleName}")
                null
            } ?: return
        if (key == account && subscriptions[channelId] == true) {
            bells[channelId] = loaded.copy(current = loaded.current ?: YouTubeBellLevel.Personalized)
        }
    }

    fun rating(
        videoId: String,
        loaded: YouTubeRating?,
    ): YouTubeRating = ratings[videoId] ?: loaded ?: YouTubeRating.None

    fun rate(
        context: Context,
        videoId: String,
        rating: YouTubeRating,
        before: YouTubeRating,
    ) = change(context, apply = { ratings[videoId] = rating }, revert = { ratings[videoId] = before }) {
        when (rating) {
            YouTubeRating.Like -> innerTube.likeVideo(YouTubeClient.WEB, videoId)
            YouTubeRating.Dislike -> innerTube.dislikeVideo(YouTubeClient.WEB, videoId)
            YouTubeRating.None -> innerTube.unlikeVideo(YouTubeClient.WEB, videoId)
        }
    }

    fun addToWatchLater(
        context: Context,
        videoId: String,
    ) = change(context, done = "Добавлено в «Посмотреть позже»") { innerTube.addToPlaylist(YouTubeClient.WEB, "WL", videoId) }

    fun setSaved(
        context: Context,
        videoId: String,
        target: YouTubeSaveTarget,
        saved: Boolean,
        revert: () -> Unit,
    ) = change(context, revert = revert) {
        if (saved) {
            innerTube.addToPlaylist(YouTubeClient.WEB, target.id, videoId)
        } else {
            YouTubeRequests.removeFromPlaylist(target.id, videoId)
        }
    }

    fun notInterested(
        context: Context,
        token: String,
    ) = change(context, done = "Понятно, такого будет меньше") { innerTube.feedback(YouTubeClient.WEB, listOf(token)) }

    fun likeComment(
        context: Context,
        action: String,
        revert: () -> Unit,
    ) = change(context, revert = revert) { innerTube.performCommentAction(YouTubeClient.WEB, action) }

    suspend fun comment(
        videoId: String,
        text: String,
    ) = innerTube.createComment(YouTubeClient.WEB, videoId, text).check()

    suspend fun reply(
        params: String,
        text: String,
    ) = innerTube.createCommentReply(YouTubeClient.WEB, params, text).check()

    /** False, with a hint, when there is no account to act for. */
    fun requireLogin(context: Context): Boolean {
        if (!isSignedIn) toast(context, "Сначала войдите в аккаунт Google: YouTube → «Вы»")
        return isSignedIn
    }

    /** Shows the change at once and takes it back when YouTube refuses. */
    private fun change(
        context: Context,
        apply: () -> Unit = {},
        revert: () -> Unit = {},
        done: String? = null,
        after: suspend () -> Unit = {},
        request: suspend () -> HttpResponse,
    ) {
        if (!requireLogin(context)) {
            revert()
            return
        }
        apply()
        val app = context.applicationContext
        scope.launch {
            try {
                request().check()
                done?.let { toast(app, it) }
                after()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("YouTubeAccount", "Action failed: ${error::class.simpleName}")
                revert()
                toast(app, "YouTube не принял действие. Попробуйте ещё раз.")
            }
        }
    }

    private fun HttpResponse.check() {
        if (!status.isSuccess()) throw IOException("YouTube: HTTP ${status.value}")
    }

    internal fun toast(
        context: Context,
        text: String,
    ) = Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
}
