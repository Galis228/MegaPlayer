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
          // Names of classes change often, so an offer is also known by its button and by lying over the page.
          var offer = /^(open|get|use|download|открыть|открой|скачать|установить|відкрити|завантажити|встановити)[\s\S]*(tiktok|app|приложени|застосун|додат)/i;
          var handled = new WeakSet();
          function isPage(node) {
            return node === document.body || node === document.documentElement || node.textContent.length > 500 ||
              node.querySelector('video, nav, input, [role="tablist"], [data-e2e*="nav"]') !== null;
          }
          function overlayOf(button) {
            var fixed = null;
            for (var node = button; node && !isPage(node); node = node.parentElement) {
              if (getComputedStyle(node).position === 'fixed') fixed = node;
            }
            return fixed;
          }
          // The dark ground may be an element of its own beside the window.
          function groundsOf(overlay) {
            return Array.from(overlay.parentElement.children).filter(function (node) {
              return node !== overlay && node.textContent.trim() === '' && !isPage(node) &&
                getComputedStyle(node).position === 'fixed' && node.offsetWidth >= innerWidth * 0.9 && node.offsetHeight >= innerHeight * 0.7;
            });
          }
          function closeButton(overlay) {
            var named = overlay.querySelector('[data-e2e*="close"], [aria-label*="close" i], [aria-label*="закрыть" i], [aria-label*="закрити" i]');
            if (named) return named.closest('button, [role="button"]') || named;
            return Array.from(overlay.querySelectorAll('svg')).filter(function (icon) {
              var box = icon.getBoundingClientRect();
              var holder = icon.parentElement;
              return box.width > 0 && box.width <= 40 && holder.textContent.trim() === '' && box.top < innerHeight / 3 && !icon.closest('a');
            })[0];
          }
          function hide(overlay, grounds) {
            grounds.concat(overlay).forEach(function (node) { node.style.setProperty('display', 'none', 'important'); });
            var lock = document.getElementById('tux-screen-lock');
            if (lock) lock.remove();
            [document.documentElement, document.body].forEach(function (node) {
              if (node.style.overflow === 'hidden') node.style.overflow = '';
              if (node.style.position === 'fixed') node.style.position = '';
            });
            var middle = document.elementsFromPoint(innerWidth / 2, innerHeight / 2);
            var video = middle.filter(function (node) { return node.tagName === 'VIDEO'; })[0];
            if (video && video.paused && !document.hidden) video.play().catch(function () {});
          }
          function dismissOffer(button) {
            var overlay = overlayOf(button);
            if (!overlay || handled.has(overlay)) return;
            handled.add(overlay);
            var grounds = groundsOf(overlay);
            grounds.concat(overlay).forEach(function (node) { node.style.setProperty('opacity', '0', 'important'); });
            var close = closeButton(overlay);
            // The page's own cross also lets its video go on; hiding is for when there is none or it does not help.
            if (close) close.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, view: window }));
            setTimeout(function () {
              handled.delete(overlay);
              if (overlay.isConnected) hide(overlay, grounds);
            }, 400);
          }
          function findOffers(root) {
            var texts = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
            var found = [];
            while (texts.nextNode()) {
              var holder = texts.currentNode.parentElement;
              if (!holder || texts.currentNode.length > 60 || holder.childNodes.length > 5) continue;
              var text = holder.textContent.trim();
              if (text.length <= 60 && offer.test(text)) found.push(holder);
            }
            found.forEach(dismissOffer);
          }
          var waiting = false;
          function dismiss() {
            waiting = false;
            var close = document.querySelector('[data-e2e="launch-popup-close"]');
            if (close) (close.closest('button') || close).click();
            var modal = document.querySelector('button[data-e2e="middle-cta-confirm-btn"]');
            var lock = document.getElementById('tux-screen-lock');
            if (modal && lock) lock.remove();
            if (document.body) findOffers(document.body);
          }
          dismiss();
          new MutationObserver(function (changes) {
            // New parts are looked at before they are drawn, so an offer does not flash.
            changes.forEach(function (change) {
              change.addedNodes.forEach(function (node) { if (node.nodeType === 1 && node.isConnected) findOffers(node); });
            });
            if (waiting) return;
            waiting = true;
            setTimeout(dismiss, 250);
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
