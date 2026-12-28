package com.megaplayer.shared.youtube.playback

import com.megaplayer.shared.network.HttpFailureLog
import com.megaplayer.shared.network.sharedHttpTransportHandlesFailures
import com.megaplayer.shared.network.sharedOkHttpClient
import com.megaplayer.shared.youtube.logging.MegaPlayerInnerTubeLogger
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.extraction.potoken.WebViewPoTokenService
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

/** Runs BotGuard in the `:potoken` process with the app's HTTP client and logs. */
class MegaPlayerPoTokenService : WebViewPoTokenService() {
    override val logger: InnerTubeLogger get() = MegaPlayerInnerTubeLogger

    override fun createHttpClient(): HttpClient =
        HttpClient(OkHttp) {
            engine { preconfigured = sharedOkHttpClient }
            install(HttpFailureLog) { transportHandledByEngine = sharedHttpTransportHandlesFailures }
        }
}
