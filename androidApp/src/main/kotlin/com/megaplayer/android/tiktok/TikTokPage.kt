package com.megaplayer.android.tiktok

/** Scripts for the pages of TikTok. */
internal object TikTokPage {
    /**
     * Offers to open or install the app of TikTok. The names come from the lists of AdGuard (GPL-3.0). Each one is a rule of
     * its own, since an unknown selector spoils the whole rule on older versions of WebView.
     */
    private val hidden =
        listOf(
            "div[class*=\"DivOpenTikTokButtonWrapper\"]",
            ".open-btn",
            "div[class*=\"-DivBottomBanner\"]",
            "div[class*=\"-DivTopBannerAB\"]",
            "div[class*=\"-DivBannerInVideo\"]",
            ".matrix-smart-wrapper > div[class*=\"-DivFloatButtonWrapper \"]",
            "div[class*=\"DivFloatBannerWrapper\"] .matrix-smart-wrapper",
            "body > div[class*=\"DivContainer\"]:has(div[data-e2e=\"bottom-cta-container\"])",
            "div[class*=\"-DivModalContainer\"]:has(button[data-e2e=\"middle-cta-confirm-btn\"])",
            "a[href*=\"onelink.me\"]",
        )

    /** Cleans the page; running it again on the same page does nothing. */
    val clean =
        """
        (function () {
          if (window.megaPlayerClean) return;
          window.megaPlayerClean = true;
          try { sessionStorage.setItem('webapp_first_open_cta', '1'); } catch (e) {}
          var css = `${hidden.joinToString("\n") { "$it { display: none !important; }" }}`;
          try {
            var sheet = new CSSStyleSheet();
            sheet.replaceSync(css);
            document.adoptedStyleSheets = Array.from(document.adoptedStyleSheets).concat(sheet);
          } catch (e) {
            var style = document.createElement('style');
            style.textContent = css;
            document.documentElement.appendChild(style);
          }
          var waiting = false;
          function dismiss() {
            waiting = false;
            var close = document.querySelector('[data-e2e="launch-popup-close"]');
            if (close) (close.closest('button') || close).click();
            var modal = document.querySelector('button[data-e2e="middle-cta-confirm-btn"]');
            var lock = document.getElementById('tux-screen-lock');
            if (modal && lock) lock.remove();
          }
          dismiss();
          new MutationObserver(function () {
            if (waiting) return;
            waiting = true;
            setTimeout(dismiss, 200);
          }).observe(document.documentElement, { childList: true, subtree: true });
        })();
        """.trimIndent()

    /** Remembers what played, so that [play] does not start what was paused by hand. */
    val pause =
        """
        (function () {
          var playing = Array.from(document.querySelectorAll('video, audio')).filter(function (m) { return !m.paused; });
          window.megaPlayerPaused = (window.megaPlayerPaused || []).concat(playing);
          playing.forEach(function (m) { m.pause(); });
        })();
        """.trimIndent()

    val play =
        """
        (function () {
          (window.megaPlayerPaused || []).forEach(function (m) { if (m.isConnected) m.play().catch(function () {}); });
          window.megaPlayerPaused = [];
        })();
        """.trimIndent()
}
