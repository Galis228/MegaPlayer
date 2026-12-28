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

    /** Says that the offer of the app was already shown; the page asks this while it loads. */
    val prepare = "try { sessionStorage.setItem('webapp_first_open_cta', '1'); } catch (e) {}"

    /** Cleans the page; running it again on the same page does nothing. */
    val clean =
        """
        (function () {
          if (window.megaPlayerClean) return;
          window.megaPlayerClean = true;
          $prepare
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
          function closeButtons(overlay) {
            var named = overlay.querySelectorAll('[data-e2e*="close"], [aria-label*="close" i], [aria-label*="закрыть" i], [aria-label*="закрити" i]');
            var icons = Array.from(overlay.querySelectorAll('svg, img')).filter(function (icon) {
              var box = icon.getBoundingClientRect();
              return box.width > 0 && box.width <= 40 && icon.parentElement.textContent.trim() === '' &&
                box.top < innerHeight / 3 && !icon.closest('a');
            });
            return Array.from(named).concat(icons).slice(0, 3);
          }
          // The whole press, since the cross may listen to any part of it.
          function press(target) {
            var box = target.getBoundingClientRect();
            var x = box.left + box.width / 2, y = box.top + box.height / 2;
            var base = { bubbles: true, cancelable: true, composed: true, view: window, clientX: x, clientY: y };
            var finger = new Touch({ identifier: 77, target: target, clientX: x, clientY: y });
            function pointer(type) {
              target.dispatchEvent(new PointerEvent(type, Object.assign({ pointerId: 77, pointerType: 'touch', isPrimary: true }, base)));
            }
            function touch(type, touches) {
              target.dispatchEvent(new TouchEvent(type, Object.assign({ touches: touches, targetTouches: touches, changedTouches: [finger] }, base)));
            }
            pointer('pointerdown');
            touch('touchstart', [finger]);
            pointer('pointerup');
            touch('touchend', []);
            ['mousedown', 'mouseup', 'click'].forEach(function (type) { target.dispatchEvent(new MouseEvent(type, base)); });
          }
          var touching = false;
          var lifted = 0;
          ['touchstart', 'touchend', 'touchcancel'].forEach(function (type) {
            window.addEventListener(type, function (event) {
              if (!event.isTrusted) return;
              touching = event.touches.length > 0;
              lifted = Date.now();
            }, { capture: true, passive: true });
          });
          // Closing amid a swipe would leave the feed between two videos.
          function whenLifted(action) {
            if (touching || Date.now() - lifted < 350) setTimeout(whenLifted, 100, action); else action();
          }
          function dismissOffer(button) {
            var overlay = overlayOf(button);
            if (!overlay || handled.has(overlay)) return;
            handled.add(overlay);
            if (overlay.offsetHeight < innerHeight / 2 && groundsOf(overlay).length === 0) {
              overlay.style.setProperty('display', 'none', 'important');
              return;
            }
            var parts = groundsOf(overlay).concat(overlay);
            parts.forEach(function (node) { node.style.setProperty('opacity', '0', 'important'); });
            var buttons = closeButtons(overlay);
            function next() {
              if (!overlay.isConnected || overlay.offsetWidth === 0) {
                handled.delete(overlay);
                window.dispatchEvent(new Event('resize'));
              } else if (buttons.length > 0) {
                press(buttons.shift());
                setTimeout(next, 500);
              } else {
                // While the page believes the window is open it holds the feed, so it is given back to be closed by hand.
                parts.forEach(function (node) { node.style.removeProperty('opacity'); });
              }
            }
            whenLifted(next);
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
