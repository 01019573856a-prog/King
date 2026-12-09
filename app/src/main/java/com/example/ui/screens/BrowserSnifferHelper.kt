package com.example.ui.screens

import android.webkit.JavascriptInterface

internal class MediaSnifferJsBridge(
    private val onUrlFound: (String, String?) -> Unit,
    private val onQuickDownload: (String) -> Unit,
) {
    @JavascriptInterface
    fun reportMedia(url: String?, mime: String?) {
        if (!url.isNullOrBlank() && url.startsWith("http")) {
            onUrlFound(url, mime)
        }
    }

    @JavascriptInterface
    fun quickDownload(url: String?) {
        if (!url.isNullOrBlank() && url.startsWith("http")) {
            onQuickDownload(url)
        }
    }
}

internal fun isSniffableMediaRequest(lowerUrl: String): Boolean {
    val clean = lowerUrl.substringBefore('?').substringBefore('#')
    return clean.endsWith(".mp4") ||
        clean.endsWith(".mov") ||
        clean.endsWith(".mp3") ||
        clean.endsWith(".m4a") ||
        clean.endsWith(".webm") ||
        clean.endsWith(".aac") ||
        clean.endsWith(".ogg") ||
        clean.endsWith(".m3u8") ||
        clean.endsWith(".srt") ||
        clean.endsWith(".vtt") ||
        lowerUrl.contains("mime=video") ||
        lowerUrl.contains("mime=audio") ||
        lowerUrl.contains("videoplayback")
}

internal const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

internal const val MOBILE_BROWSER_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

internal const val DOM_SNIFFER_SCRIPT = """
(function() {
  try {
    var mediaPattern = /\.(mp4|mov|webm|m3u8|mp3|m4a|aac|ogg|srt|vtt)(\?|$|#)/i;
    var isMediaUrl = function(u) {
      if (!u || typeof u !== 'string' || u.indexOf('http') !== 0) return false;
      var low = u.toLowerCase();
      return mediaPattern.test(low) || low.indexOf('mime=video') >= 0 || low.indexOf('mime=audio') >= 0 || low.indexOf('videoplayback') >= 0;
    };
    var report = function(u, m) {
      if (u && typeof u === 'string' && u.indexOf('http') === 0) {
        window.MediaFlowBridge.reportMedia(u, m || '');
      }
    };
    var attachBadge = function(el, url, mime) {
      if (!url || url.indexOf('http') !== 0) return;
      var parent = el.parentElement;
      if (!parent || el.getAttribute('data-mf-badged') === '1') return;
      el.setAttribute('data-mf-badged', '1');
      if (getComputedStyle(parent).position === 'static') {
        parent.style.position = 'relative';
      }
      var btn = document.createElement('button');
      btn.type = 'button';
      btn.setAttribute('aria-label', 'تحميل');
      btn.style.cssText = 'position:absolute;top:10px;left:10px;z-index:2147483647;width:36px;height:36px;border-radius:50%;border:2px solid rgba(255,255,255,0.9);background:linear-gradient(135deg,#FF5A36,#FFB020);color:#fff;display:flex;align-items:center;justify-content:center;box-shadow:0 4px 12px rgba(0,0,0,0.45);cursor:pointer;padding:0;';
      btn.innerHTML = '<svg width="18" height="18" viewBox="0 0 24 24" fill="white"><path d="M5 20h14v-2H5v2zm7-18v10.17l3.59-3.58L17 10l-5 5-5-5 1.41-1.41L11 12.17V2h2z"/></svg>';
      btn.addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        window.MediaFlowBridge.quickDownload(url);
      }, true);
      parent.appendChild(btn);
    };
    var scanDom = function() {
      document.querySelectorAll('video, audio').forEach(function(el) {
        var src = el.currentSrc || el.src || el.getAttribute('data-src') || el.getAttribute('data-video-url');
        if (!src) {
          var s = el.querySelector('source');
          if (s) src = s.src;
        }
        var mime = el.tagName === 'AUDIO' ? 'audio/mpeg' : 'video/mp4';
        if (src) {
          report(src, mime);
          if (el.tagName === 'VIDEO') attachBadge(el, src, mime);
        }
        el.querySelectorAll('source').forEach(function(s) {
          report(s.src, s.type || '');
        });
        el.querySelectorAll('track').forEach(function(t) {
          report(t.src, 'application/x-subrip');
        });
      });
      document.querySelectorAll('track').forEach(function(t) {
        report(t.src, 'application/x-subrip');
      });
      document.querySelectorAll('a[href], [data-src], [data-video], [data-video-url]').forEach(function(node) {
        var candidate = node.href || node.getAttribute('data-src') || node.getAttribute('data-video') || node.getAttribute('data-video-url');
        if (isMediaUrl(candidate)) {
          report(candidate, '');
        }
      });
      document.querySelectorAll('img').forEach(function(img) {
        var w = img.naturalWidth || img.clientWidth || 0;
        var h = img.naturalHeight || img.clientHeight || 0;
        var src = img.currentSrc || img.src;
        if (w >= 220 && h >= 220 && src && src.indexOf('http') === 0) {
          report(src, 'image/jpeg');
          attachBadge(img, src, 'image/jpeg');
        }
      });
      document.querySelectorAll('meta[property="og:video"], meta[property="og:video:secure_url"], meta[property="og:audio"], meta[property="og:image"], meta[property="og:image:secure_url"]').forEach(function(m) {
        var prop = (m.getAttribute('property') || '').indexOf('image') >= 0 ? 'image/jpeg' : '';
        report(m.content, prop);
      });
    };
    scanDom();
    if (!window.__mfNetworkHooked) {
      window.__mfNetworkHooked = true;
      document.addEventListener('play', function(ev) {
        var t = ev.target;
        if (t && (t.tagName === 'VIDEO' || t.tagName === 'AUDIO')) {
          var src = t.currentSrc || t.src;
          if (src) report(src, t.tagName === 'AUDIO' ? 'audio/mpeg' : 'video/mp4');
        }
      }, true);
      if (window.fetch) {
        var origFetch = window.fetch;
        window.fetch = function(input) {
          try {
            var u = typeof input === 'string' ? input : (input && input.url);
            if (isMediaUrl(u)) report(u, '');
          } catch(e) {}
          return origFetch.apply(this, arguments);
        };
      }
      if (window.XMLHttpRequest) {
        var origOpen = XMLHttpRequest.prototype.open;
        XMLHttpRequest.prototype.open = function(method, url) {
          try {
            if (typeof url === 'string' && isMediaUrl(url)) report(url, '');
          } catch(e) {}
          return origOpen.apply(this, arguments);
        };
      }
    }
    if (!window.__mfObserverAttached) {
      window.__mfObserverAttached = true;
      var t = null;
      var debounced = function() {
        clearTimeout(t);
        t = setTimeout(scanDom, 500);
      };
      new MutationObserver(debounced).observe(document.body || document.documentElement, { childList: true, subtree: true });
      window.addEventListener('scroll', debounced, { passive: true });
    }
  } catch(e) {}
})();
"""
