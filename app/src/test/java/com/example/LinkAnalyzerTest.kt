package com.example

import com.example.data.local.MediaType
import com.example.network.LinkAnalyzer
import com.example.service.MediaStorageHelper
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkAnalyzerTest {

    private val analyzer = LinkAnalyzer(OkHttpClient())

    @Test
    fun extractFirstUrl_fromSharedArabicText_returnsCleanUrl() {
        val sharedText = "شاهد هذا الفيديو الرائع الآن https://www.youtube.com/watch?v=dQw4w9WgXcQ عبر التطبيق!"
        val extracted = analyzer.extractFirstUrl(sharedText)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", extracted)
    }

    @Test
    fun extractFirstUrl_invalidText_returnsNull() {
        assertNull(analyzer.extractFirstUrl("مرحباً بالجميع بدون أي رابط"))
    }

    @Test
    fun detectPlatform_identifiesMajorPlatformsInArabic() {
        assertEquals("يوتيوب", analyzer.detectPlatform("https://youtu.be/abc123"))
        assertEquals("تيك توك", analyzer.detectPlatform("https://www.tiktok.com/@user/video/123"))
        assertEquals("إنستغرام", analyzer.detectPlatform("https://www.instagram.com/reel/xyz/"))
        assertEquals("فيسبوك", analyzer.detectPlatform("https://fb.watch/abc/"))
    }

    @Test
    fun sanitizeFileName_removesIllegalCharsAndAddsExtension() {
        val sanitized = MediaStorageHelper.sanitizeFileName("فيديو: تجربة/جديدة* 2026", "mp4")
        assertTrue(sanitized.endsWith(".mp4"))
        assertTrue(!sanitized.contains(":"))
        assertTrue(!sanitized.contains("/"))
        assertTrue(!sanitized.contains("*"))
    }

    @Test
    fun inferExtension_usesUrlOrMediaTypeFallback() {
        assertEquals("mp3", MediaStorageHelper.inferExtension("https://cdn.site.com/song.mp3?token=1", null, MediaType.AUDIO))
        assertEquals("mp4", MediaStorageHelper.inferExtension("https://cdn.site.com/stream", null, MediaType.VIDEO))
        assertEquals("srt", MediaStorageHelper.inferExtension("https://cdn.site.com/movie.vtt", "text/vtt", MediaType.SUBTITLE))
    }

    @Test
    fun buildPlatformSearchTargets_coversAllRequestedPlatforms() {
        val searcher = com.example.network.WebVideoSearcher(OkHttpClient())
        val targets = searcher.buildPlatformSearchTargets("طبيعة", com.example.network.SearchOption.VIDEO_WITH_SRT)
        assertTrue(targets.any { it.kind == com.example.network.PlatformKind.YOUTUBE && it.searchUrl.contains("youtube.com") })
        assertTrue(targets.any { it.kind == com.example.network.PlatformKind.TIKTOK && it.searchUrl.contains("tiktok.com") })
        assertTrue(targets.any { it.kind == com.example.network.PlatformKind.FACEBOOK && it.searchUrl.contains("facebook.com") })
        assertTrue(targets.any { it.kind == com.example.network.PlatformKind.INSTAGRAM && it.searchUrl.contains("instagram.com") })
        assertTrue(targets.any { it.kind == com.example.network.PlatformKind.TELEGRAM && it.searchUrl.contains("t.me") })
        assertTrue(targets.any { it.kind == com.example.network.PlatformKind.TWITTER && it.searchUrl.contains("x.com") })
        assertTrue(targets.any { it.kind == com.example.network.PlatformKind.WEB && it.searchUrl.contains("google.com") })
        assertTrue(targets.any { it.searchUrl.contains("duckduckgo.com") })
        assertTrue(targets.any { it.searchUrl.contains("bing.com") })
    }

    @Test
    fun adBlocker_blocksAdNetworksAndAllowsVideoStreams() {
        assertTrue(com.example.network.AdBlocker.isAdUrl("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"))
        assertTrue(com.example.network.AdBlocker.isAdUrl("https://cdn.popads.net/pop.js"))
        assertTrue(com.example.network.AdBlocker.isAdUrl("https://example.com/adserver/banner.js"))
        assertTrue(!com.example.network.AdBlocker.isAdUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(!com.example.network.AdBlocker.isAdUrl("https://archive.org/download/sample/video.mp4"))
    }
}
