package com.megaplayer.android.tiktok

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Message
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import com.megaplayer.android.BuildConfig
import com.megaplayer.android.utils.startActivitySafely
import org.json.JSONTokener

/** Keeps the page of TikTok while other sections are open. */
internal class TikTokViewModel : ViewModel() {
    private var browser: TikTokBrowser? = null

    fun browser(context: Context): TikTokBrowser {
        val current = browser ?: TikTokBrowser(context).also { browser = it }
        current.attach(context)
        return current
    }

    override fun onCleared() {
        browser?.destroy()
        browser = null
    }
}

internal class TikTokBrowser(
    context: Context,
) {
    // The page outlives the activity, which is made anew when the theme of the phone changes, for example.
    private val context = MutableContextWrapper(context)
    private val prefs = context.applicationContext.getSharedPreferences("tiktok_settings", Context.MODE_PRIVATE)

    var progress by mutableFloatStateOf(0f)
        private set
    var failed by mutableStateOf(false)
        private set

    /** The video that a page spreads over the whole screen. */
    var fullscreen by mutableStateOf<View?>(null)
        private set
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    /** The window in which someone signs in through another service. */
    var popup by mutableStateOf<WebView?>(null)
        private set
    var popupHost by mutableStateOf("")
        private set

    /** The site made for computers, for when the one for phones does not give something. */
    var desktop by mutableStateOf(prefs.getBoolean(DESKTOP, false))
        private set

    /** Whether offers to open the app of TikTok are closed; off to see whether the feed gets stuck because of that. */
    var filtered by mutableStateOf(prefs.getBoolean(FILTERED, true))
        private set

    var view by mutableStateOf(createMain())
        private set
    private var paused = false

    /** Whether a page has been shown; until then the address of the view is only the one asked for. */
    private var shown = false

    fun attach(context: Context) {
        this.context.baseContext = context
    }

    /** Lets go of the screen that is closed, unless a new one already took over. */
    fun detach(context: Context) {
        if (this.context.baseContext !== context) return
        listOfNotNull(view, popup, fullscreen).forEach { (it.parent as? ViewGroup)?.removeView(it) }
        this.context.baseContext = context.applicationContext
    }

    fun open(url: String) {
        closePopup()
        failed = false
        view.loadUrl(url)
    }

    fun reload() {
        failed = false
        if (view.url == null) view.loadUrl(TikTokLinks.START) else view.reload()
    }

    fun openStart() = open(TikTokLinks.START)

    fun useDesktop(on: Boolean) {
        desktop = on
        prefs.edit { putBoolean(DESKTOP, on) }
        view.settings.userAgentString = userAgent()
        view.settings.setZoom()
        openStart()
    }

    fun useFilter(on: Boolean) {
        filtered = on
        prefs.edit { putBoolean(FILTERED, on) }
        openStart()
    }

    /** What the page looks like and what happened to the last swipes, to find out why the feed got stuck. */
    fun report(onReady: (String) -> Unit) {
        view.evaluateJavascript(TikTokPage.report) { answer ->
            val page = runCatching { JSONTokener(answer).nextValue() as String }.getOrDefault("no answer")
            onReady(
                "MegaPlayer ${BuildConfig.VERSION_NAME}, Android ${Build.VERSION.RELEASE}, ${Build.MODEL}\n" +
                    "${view.settings.userAgentString}\nfilter=$filtered desktop=$desktop\n$page",
            )
        }
    }

    /** Handles "back" inside the page. False when there is nowhere to go. */
    fun back(): Boolean =
        when {
            fullscreen != null -> {
                leaveFullscreen()
                true
            }

            popup != null -> {
                if (popup?.canGoBack() == true) popup?.goBack() else closePopup()
                true
            }

            view.canGoBack() && !failed -> {
                view.goBack()
                true
            }

            else -> {
                false
            }
        }

    fun resume() {
        view.onResume()
        popup?.onResume()
        if (paused) view.evaluateJavascript(TikTokPage.play, null)
        paused = false
        if (view.url == null) openStart()
    }

    fun pause() {
        paused = true
        view.evaluateJavascript(TikTokPage.pause, null)
        view.onPause()
        popup?.onPause()
        // The sign-in would be lost if the app were closed soon after it.
        CookieManager.getInstance().flush()
    }

    fun closePopup() {
        popup?.discard()
        popup = null
        popupHost = ""
    }

    fun destroy() {
        leaveFullscreen()
        closePopup()
        view.discard()
    }

    private fun leaveFullscreen() {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreen = null
    }

    private fun openOutside(url: String) {
        context.baseContext.startActivitySafely(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createMain(): WebView =
        create().apply {
            settings.setSupportMultipleWindows(true)
            webViewClient = MainClient()
            webChromeClient = MainChrome()
            // The app around must not take a swipe away halfway, the feed would stop between two videos.
            setOnTouchListener { touched, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) touched.parent?.requestDisallowInterceptTouchEvent(true)
                false
            }
        }

    @SuppressLint("SetJavaScriptEnabled")
    private fun create(): WebView =
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.BLACK)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = false
                useWideViewPort = true
                loadWithOverviewMode = true
                setZoom()
                userAgentString = userAgent()
            }
        }

    /** On the site for phones a slip of a second finger would move the page itself and tear the swipe. */
    private fun WebSettings.setZoom() {
        setSupportZoom(desktop)
        builtInZoomControls = desktop
        displayZoomControls = false
    }

    private fun userAgent(): String {
        val phone = WebSettings.getDefaultUserAgent(context)
        if (!desktop) return phone
        val chrome = Regex("""Chrome/[\d.]+""").find(phone)?.value ?: "Chrome/140.0.0.0"
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) $chrome Safari/537.36"
    }

    private fun WebView.discard() {
        (parent as? ViewGroup)?.removeView(this)
        stopLoading()
        destroy()
    }

    /** Android closes the page of an app in the background to free memory; without this the app would close with it. */
    private fun replaceGone(gone: WebView) {
        if (gone === popup) {
            closePopup()
            return
        }
        fullscreenCallback = null
        fullscreen = null
        closePopup()
        (gone.parent as? ViewGroup)?.removeView(gone)
        gone.destroy()
        shown = false
        view = createMain()
        // Out of sight the feed would start to play; it loads on the way back.
        if (paused) view.onPause() else openStart()
    }

    private inner class MainClient : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView,
            request: WebResourceRequest,
        ): Boolean {
            val url = request.url.toString()
            if (!request.isForMainFrame) return request.url.scheme !in frameSchemes
            when (val step = TikTokLinks.step(url, request.hasGesture())) {
                TikTokStep.Stay -> {
                    return false
                }

                // The very first address may already be a way to the app.
                TikTokStep.Ignore -> {
                    if (!shown) {
                        shown = true
                        view.post(::openStart)
                    }
                }

                is TikTokStep.Instead -> {
                    if (step.url != view.url) view.loadUrl(step.url)
                }

                is TikTokStep.Outside -> {
                    openOutside(step.url)
                }
            }
            return true
        }

        override fun onPageStarted(
            view: WebView,
            url: String?,
            favicon: Bitmap?,
        ) {
            failed = false
            if (url != null && TikTokLinks.isTikTok(url)) {
                view.evaluateJavascript(TikTokPage.watch, null)
                if (filtered) view.evaluateJavascript(TikTokPage.prepare, null)
            }
        }

        override fun onPageCommitVisible(
            view: WebView,
            url: String?,
        ) {
            shown = true
            clean(view, url)
        }

        override fun onPageFinished(
            view: WebView,
            url: String?,
        ) = clean(view, url)

        private fun clean(
            view: WebView,
            url: String?,
        ) {
            if (url != null && TikTokLinks.isTikTok(url)) {
                view.evaluateJavascript(TikTokPage.watch, null)
                if (filtered) view.evaluateJavascript(TikTokPage.clean, null)
            }
            // It finished loading after another section was opened.
            if (paused) view.evaluateJavascript(TikTokPage.pause, null)
        }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError,
        ) {
            if (request.isForMainFrame) failed = true
        }

        override fun onRenderProcessGone(
            view: WebView,
            detail: RenderProcessGoneDetail,
        ): Boolean {
            replaceGone(view)
            return true
        }
    }

    private inner class MainChrome : WebChromeClient() {
        override fun onProgressChanged(
            view: WebView,
            newProgress: Int,
        ) {
            progress = newProgress / 100f
        }

        override fun onShowCustomView(
            view: View,
            callback: CustomViewCallback,
        ) {
            fullscreen = view
            fullscreenCallback = callback
        }

        override fun onHideCustomView() {
            fullscreen = null
            fullscreenCallback = null
        }

        override fun onCreateWindow(
            view: WebView,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message,
        ): Boolean {
            if (!isUserGesture) return false
            closePopup()
            val window = create()
            window.webViewClient = PopupClient()
            window.webChromeClient =
                object : WebChromeClient() {
                    override fun onCloseWindow(window: WebView) {
                        if (window === popup) closePopup()
                    }
                }
            popup = window
            (resultMsg.obj as WebView.WebViewTransport).webView = window
            resultMsg.sendToTarget()
            return true
        }
    }

    /** Only signing in needs a window; other links that ask for one open in the page or in the browser. */
    private inner class PopupClient : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView,
            request: WebResourceRequest,
        ): Boolean {
            if (!request.isForMainFrame) return request.url.scheme !in frameSchemes
            val url = request.url.toString()
            when (val step = TikTokLinks.step(url, tapped = request.hasGesture() || popupHost.isEmpty())) {
                TikTokStep.Stay -> {
                    // A window that already led to another service comes back to the site to finish.
                    if (TikTokLinks.isSignIn(url) || url == "about:blank" || popupHost.isNotEmpty()) return false
                    close(view) { open(url) }
                }

                TikTokStep.Ignore -> {
                    if (popupHost.isEmpty()) close(view)
                }

                is TikTokStep.Instead -> {
                    close(view) { open(step.url) }
                }

                is TikTokStep.Outside -> {
                    openOutside(step.url)
                    if (popupHost.isEmpty()) close(view)
                }
            }
            return true
        }

        /** A page must not be destroyed while it asks where to go. */
        private fun close(
            window: WebView,
            then: () -> Unit = {},
        ) {
            window.post {
                if (window === popup) closePopup()
                then()
            }
        }

        override fun onPageStarted(
            view: WebView,
            url: String?,
            favicon: Bitmap?,
        ) {
            if (view === popup) popupHost = url?.toUri()?.host.orEmpty()
        }

        override fun onRenderProcessGone(
            view: WebView,
            detail: RenderProcessGoneDetail,
        ): Boolean {
            replaceGone(view)
            return true
        }
    }

    private companion object {
        const val DESKTOP = "desktop"
        const val FILTERED = "filtered"
        val frameSchemes = setOf("https", "http", "about", "blob", "data")
    }
}
