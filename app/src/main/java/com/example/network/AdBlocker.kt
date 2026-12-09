package com.example.network

import android.webkit.WebResourceResponse
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.ByteArrayInputStream

/**
 * Lightweight, zero-overhead host & URL pattern ad/tracker/popup blocker for both WebView and OkHttp.
 * Drops heavy ad scripts, video ad tags (VAST/VMAP/IMA), and trackers before opening sockets so they
 * consume zero CPU, battery, RAM, or mobile data.
 */
object AdBlocker {

    private val BLOCKED_HOSTS = hashSetOf(
        "doubleclick.net",
        "googleads.g.doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "ade.googlesyndication.com",
        "afs.googlesyndication.com",
        "imasdk.googleapis.com",
        "ads.google.com",
        "google-analytics.com",
        "ssl.google-analytics.com",
        "googletagmanager.com",
        "taboola.com",
        "outbrain.com",
        "mgid.com",
        "revcontent.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "adsterratools.com",
        "highcpmrevenuegate.com",
        "topcreativeformat.com",
        "exoclick.com",
        "juicyads.com",
        "trafficjunky.com",
        "adnxs.com",
        "appnexus.com",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "adsrvr.org",
        "casalemedia.com",
        "smartadserver.com",
        "scorecardresearch.com",
        "quantserve.com",
        "hotjar.com",
        "yandexadexchange.net",
        "an.yandex.ru",
        "mc.yandex.ru",
        "amazon-adsystem.com",
        "moatads.com",
        "adcolony.com",
        "applovin.com",
        "unityads.unity3d.com",
        "chartboost.com",
        "vungle.com",
        "ironsrc.com",
        "bidswitch.net",
        "sharethrough.com",
        "triplelift.com",
        "indexexchange.com",
        "spotxchange.com",
        "springserve.com",
        "zedo.com",
        "adform.net",
        "serving-sys.com",
        "onclickads.net",
        "onclkds.com",
        "hilltopads.net",
        "a-ads.com",
        "coin-hive.com",
        "coinhive.com",
        "browser-update.org",
        "pushwoosh.com",
        "onesignal.com",
    )

    private val BLOCKED_URL_FRAGMENTS = arrayOf(
        "/pagead/",
        "/adserver/",
        "/adsense/",
        "/doubleclick/",
        "/popunder",
        "/popupad",
        "/prebid.",
        "/ima3.js",
        "/gpt.js",
        "googlesyndication.com/pagead",
        "adservice.google.",
        "youtube.com/api/stats/ads",
        "ad_status.js",
        "show_ads.js",
        "vast.xml",
        "vmap.xml",
    )

    fun isAdUrl(url: String): Boolean {
        if (url.length < 10) return false
        val lower = url.lowercase()
        val startIdx = when {
            lower.startsWith("https://") -> 8
            lower.startsWith("http://") -> 7
            else -> return false
        }

        val host = extractHostFast(lower, startIdx)
        if (host.isNotEmpty() && isHostBlocked(host)) {
            return true
        }
        for (fragment in BLOCKED_URL_FRAGMENTS) {
            if (lower.contains(fragment)) return true
        }
        return false
    }

    fun isAdHost(host: String): Boolean = isHostBlocked(host.lowercase())

    private fun isHostBlocked(host: String): Boolean {
        var idx = 0
        while (idx < host.length) {
            val candidate = if (idx == 0) host else host.substring(idx)
            if (BLOCKED_HOSTS.contains(candidate)) return true
            val dot = host.indexOf('.', idx)
            if (dot < 0) break
            idx = dot + 1
        }
        return false
    }

    private fun extractHostFast(lowerUrl: String, startIdx: Int): String {
        var endIdx = lowerUrl.length
        for (i in startIdx until lowerUrl.length) {
            when (lowerUrl[i]) {
                '/', '?', '#' -> {
                    endIdx = i
                    break
                }
            }
        }
        val atIdx = lowerUrl.lastIndexOf('@', endIdx - 1)
        val authStart = if (atIdx >= startIdx) atIdx + 1 else startIdx
        val colonIdx = lowerUrl.indexOf(':', authStart)
        val hostEnd = if (colonIdx in authStart until endIdx) colonIdx else endIdx
        return if (hostEnd > authStart) lowerUrl.substring(authStart, hostEnd) else ""
    }

    fun createEmptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    const val COSMETIC_FILTER_SCRIPT = """
        (function() {
          try {
            if (!document.getElementById('mf-adblock-style')) {
              var style = document.createElement('style');
              style.id = 'mf-adblock-style';
              style.textContent = [
                'ins.adsbygoogle, .adsbygoogle, [id^="google_ads_"], [id^="div-gpt-ad"],',
                '[class*="ad-banner"], [class*="ad_banner"], [class*="popup-ad"], [class*="overlay-ad"],',
                '[id*="taboola"], [class*="taboola"], [class*="outbrain"], .mgbox,',
                '.ytp-ad-module, .ytp-ad-overlay-container, ytd-ad-slot-renderer,',
                'iframe[src*="doubleclick.net"], iframe[src*="googlesyndication"], iframe[src*="adsterra"],',
                'iframe[src*="popads"], iframe[src*="exoclick"] {',
                '  display: none !important; visibility: hidden !important; height: 0 !important; width: 0 !important; pointer-events: none !important;',
                '}'
              ].join(' ');
              (document.head || document.documentElement).appendChild(style);
            }
            window.open = function() { return null; };
          } catch(e) {}
        })();
    """
}

class AdBlockerInterceptor(
    private val isEnabled: () -> Boolean,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (isEnabled() && AdBlocker.isAdUrl(request.url.toString())) {
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(204)
                .message("Blocked by Al-King AdShield")
                .body(ByteArray(0).toResponseBody("text/plain".toMediaType()))
                .build()
        }
        return chain.proceed(request)
    }
}
