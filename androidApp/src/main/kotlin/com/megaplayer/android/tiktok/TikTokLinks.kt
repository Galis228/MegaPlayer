package com.megaplayer.android.tiktok

import android.net.Uri
import androidx.core.net.toUri

/** Where a link on the site of TikTok leads. */
internal sealed interface TikTokStep {
    /** Opens in the section. */
    data object Stay : TikTokStep

    /** Leads to the app of TikTok or its page in a store. */
    data object Ignore : TikTokStep

    /** The page of the site that stands for a link to the app. */
    data class Instead(
        val url: String,
    ) : TikTokStep

    /** Another site, for the browser. */
    data class Outside(
        val url: String,
    ) : TikTokStep
}

internal object TikTokLinks {
    const val START = "https://www.tiktok.com/foryou"

    /** Services that TikTok signs in with. */
    private val signIn =
        listOf("accounts.google.com", "facebook.com", "appleid.apple.com", "twitter.com", "x.com", "access.line.me", "kakao.com")

    private val signInPaths = setOf("login", "passport", "auth", "oauth")

    /** Services that only send a phone to an app. The site opens them by itself, without a tap. */
    private val appOpeners =
        listOf("onelink.me", "page.link", "app.link", "adjust.com", "play.google.com", "apps.apple.com", "itunes.apple.com")

    /** The address to open for a link shared with the app or tapped elsewhere, or null for a link of another site. */
    fun incoming(url: String): String? {
        if (!isTikTok(url)) return null
        return if (url.startsWith("http://", ignoreCase = true)) "https://" + url.substring("http://".length) else url
    }

    fun isTikTok(url: String): Boolean = webHost(url)?.isAt("tiktok.com") == true

    /** Whether [url] belongs to the window in which someone signs in, and not to the feed. */
    fun isSignIn(url: String): Boolean {
        val host = webHost(url) ?: return false
        if (signIn.any { host.isAt(it) }) return true
        return host.isAt("tiktok.com") && url.toUri().pathSegments.any { it in signInPaths }
    }

    /** What to do when the page goes to [url]. Without [tapped] the page does so by itself. */
    fun step(
        url: String,
        tapped: Boolean,
    ): TikTokStep {
        if (url == "about:blank") return TikTokStep.Stay
        val uri = url.toUri()
        if (uri.scheme.equals(
                "intent",
                ignoreCase = true,
            )
        ) {
            return instead(url.substringAfter("S.browser_fallback_url=", "").substringBefore(';'))
        }
        val host = webHost(url) ?: return TikTokStep.Ignore
        return when {
            host.isAt("tiktok.com") -> {
                // TikTok shows a page in between before it leaves for another site.
                val target = uri.takeIf { it.path.orEmpty().startsWith("/link/") }?.getQueryParameter("target")
                if (tapped && target != null && webHost(target) != null &&
                    !isTikTok(target)
                ) {
                    TikTokStep.Outside(target)
                } else {
                    TikTokStep.Stay
                }
            }

            signIn.any { host.isAt(it) } -> {
                TikTokStep.Stay
            }

            appOpeners.any { host.isAt(it) } -> {
                instead(uri.getQueryParameter("af_web_dp").orEmpty())
            }

            tapped -> {
                TikTokStep.Outside(url)
            }

            else -> {
                TikTokStep.Ignore
            }
        }
    }

    private fun instead(address: String): TikTokStep {
        val url = if (address.startsWith("http")) address else Uri.decode(address)
        val decoded = if ("%3A" in url.take(12)) Uri.decode(url) else url
        return incoming(decoded)?.let { TikTokStep.Instead(it) } ?: TikTokStep.Ignore
    }

    private fun webHost(url: String): String? {
        // Browsers read a backslash as a slash, and Android does not on every version.
        if ('\\' in url) return null
        val uri = url.toUri()
        val web = uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)
        return uri.host?.lowercase()?.takeIf { web && it.isNotEmpty() }
    }

    private fun String.isAt(domain: String) = this == domain || endsWith(".$domain")
}
