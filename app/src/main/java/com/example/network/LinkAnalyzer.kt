package com.example.network

import com.example.data.local.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

data class MediaStreamOption(
    val id: String,
    val mediaUrl: String,
    val title: String,
    val mediaType: MediaType,
    val mimeType: String,
    val qualityLabel: String,
    val sizeBytes: Long = -1L,
)

data class AnalyzedLink(
    val sourceUrl: String,
    val title: String,
    val thumbnailUrl: String?,
    val platformName: String,
    val streams: List<MediaStreamOption>,
    val needsBrowserSniffer: Boolean = false,
)

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Loading(val url: String) : AnalysisUiState
    data class Success(val result: AnalyzedLink) : AnalysisUiState
    data class Error(val url: String, val message: String) : AnalysisUiState
}

class LinkAnalyzer(private val client: OkHttpClient) {

    private val fastProbeClient: OkHttpClient by lazy {
        client.newBuilder()
            .callTimeout(6, TimeUnit.SECONDS)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    fun extractFirstUrl(rawText: String): String? {
        val trimmed = rawText.trim()
        val urlRegex = Regex("""https?://[^\s<>"'()]+""", RegexOption.IGNORE_CASE)
        val match = urlRegex.find(trimmed)?.value?.trimEnd('.', ',', ';', ')', ']')
        if (match != null) return match

        if (trimmed.contains('.') && !trimmed.contains(' ')) {
            val withHttps = "https://$trimmed"
            if (withHttps.toHttpUrlOrNull() != null) return withHttps
        }
        return null
    }

    fun detectPlatform(url: String): String {
        val host = url.toHttpUrlOrNull()?.host?.lowercase().orEmpty()
        return when {
            host.contains("youtube.com") || host.contains("youtu.be") -> "يوتيوب"
            host.contains("tiktok.com") -> "تيك توك"
            host.contains("instagram.com") -> "إنستغرام"
            host.contains("facebook.com") || host.contains("fb.watch") -> "فيسبوك"
            host.contains("twitter.com") || host.contains("x.com") -> "إكس"
            host.contains("soundcloud.com") -> "ساوندكلاود"
            host.contains("vimeo.com") -> "فيميو"
            host.contains("dailymotion.com") -> "ديلي موشن"
            host.contains("t.me") || host.contains("telegram.org") -> "تليجرام"
            host.contains("whatsapp.com") -> "واتساب"
            else -> host.removePrefix("www.").ifBlank { "الويب" }
        }
    }

    fun isDirectMediaUrl(url: String): Boolean {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return DIRECT_EXTENSIONS.any { path.endsWith(".$it") }
    }

    suspend fun analyze(rawInput: String): AnalyzedLink = withContext(Dispatchers.IO) {
        val cleanUrl = extractFirstUrl(rawInput)
            ?: throw IllegalArgumentException("الرجاء إدخال رابط إلكتروني صحيح يبدأ بـ https://")

        val baseHttpUrl = cleanUrl.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("تنسيق الرابط غير صالح")

        val platform = detectPlatform(cleanUrl)

        val request = Request.Builder()
            .url(baseHttpUrl)
            .header("User-Agent", MOBILE_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,video/*,audio/*,*/*;q=0.8")
            .header("Accept-Language", "ar,en-US;q=0.9,en;q=0.8")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("تعذر الوصول للرابط (رمز الاستجابة ${response.code})")
            }

            val contentType = response.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase().orEmpty()
            val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
            val finalUrl = response.request.url.toString()

            if (contentType.startsWith("video/") ||
                contentType.startsWith("audio/") ||
                contentType.startsWith("image/") ||
                contentType.contains("subrip") ||
                contentType.contains("vtt") ||
                finalUrl.substringBefore('?').lowercase().let { it.endsWith(".srt") || it.endsWith(".vtt") }
            ) {
                val isSub = contentType.contains("subrip") ||
                    contentType.contains("vtt") ||
                    finalUrl.substringBefore('?').lowercase().let { it.endsWith(".srt") || it.endsWith(".vtt") }
                val mediaType = when {
                    isSub -> MediaType.SUBTITLE
                    contentType.startsWith("audio/") -> MediaType.AUDIO
                    contentType.startsWith("image/") -> MediaType.IMAGE
                    else -> MediaType.VIDEO
                }
                val fileNameTitle = URLDecoder.decode(
                    finalUrl.substringBefore('?').substringAfterLast('/').substringBeforeLast('.'),
                    "UTF-8",
                ).ifBlank { if (isSub) "ملف ترجمة SRT" else "ملف وسائط مباشر" }

                val quality = when (mediaType) {
                    MediaType.SUBTITLE -> "ترجمة SRT"
                    MediaType.AUDIO -> "صوت ${contentType.substringAfter('/').uppercase()}"
                    MediaType.IMAGE -> "صورة ${contentType.substringAfter('/').uppercase()}"
                    else -> "فيديو ${contentType.substringAfter('/').uppercase()}"
                }
                val finalMime = if (isSub) "application/x-subrip" else contentType

                return@withContext AnalyzedLink(
                    sourceUrl = finalUrl,
                    title = fileNameTitle,
                    thumbnailUrl = if (mediaType == MediaType.IMAGE) finalUrl else null,
                    platformName = platform,
                    streams = listOf(
                        MediaStreamOption(
                            id = finalUrl,
                            mediaUrl = finalUrl,
                            title = fileNameTitle,
                            mediaType = mediaType,
                            mimeType = finalMime,
                            qualityLabel = quality,
                            sizeBytes = contentLength,
                        ),
                    ),
                    needsBrowserSniffer = false,
                )
            }

            val html = response.body?.string()?.take(1_500_000).orEmpty()
            val title = extractTitle(html) ?: "وسائط من $platform"
            val thumbnail = extractMetaContent(html, listOf("og:image", "twitter:image", "og:image:secure_url"))
                ?.let { resolveUrl(baseHttpUrl.toString(), it) }

            val candidateUrls = linkedSetOf<Pair<String, String>>()

            // 1. OpenGraph & Twitter meta tags
            listOf(
                "og:video:secure_url" to "فيديو HD",
                "og:video:url" to "فيديو MP4",
                "og:video" to "فيديو",
                "twitter:player:stream" to "بث مباشر",
                "og:audio:secure_url" to "صوت",
                "og:audio:url" to "صوت",
                "og:audio" to "صوت",
                "og:image:secure_url" to "صورة أصلية",
                "og:image" to "صورة أصلية",
            ).forEach { (prop, label) ->
                extractMetaContent(html, listOf(prop))?.let { raw ->
                    resolveUrl(finalUrl, raw)?.let { resolved -> candidateUrls.add(resolved to label) }
                }
            }

            // 2. HTML <video>, <audio>, <source>, <track> tags
            val tagSrcRegex = Regex("""<(?:video|audio|source|track)\b[^>]*\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            tagSrcRegex.findAll(html).forEach { match ->
                resolveUrl(finalUrl, match.groupValues[1])?.let { resolved ->
                    candidateUrls.add(resolved to inferQualityFromUrl(resolved))
                }
            }

            // 3. Embedded JSON / JS direct media & subtitle URLs
            val jsonMediaRegex = Regex(
                """https?:\\?/\\?/[^\s"'<>\\]+?\.(?:mp4|m4a|mp3|webm|aac|ogg|srt|vtt)(?:\?[^\s"'<>\\]*)?""",
                RegexOption.IGNORE_CASE,
            )
            jsonMediaRegex.findAll(html).take(14).forEach { match ->
                val unescaped = unescapeJsonUrl(match.value)
                resolveUrl(finalUrl, unescaped)?.let { resolved ->
                    candidateUrls.add(resolved to inferQualityFromUrl(resolved))
                }
            }

            val probed = probeCandidateStreams(candidateUrls.take(8), title, finalUrl)

            AnalyzedLink(
                sourceUrl = finalUrl,
                title = title,
                thumbnailUrl = thumbnail,
                platformName = platform,
                streams = probed,
                needsBrowserSniffer = probed.isEmpty(),
            )
        }
    }

    private suspend fun probeCandidateStreams(
        candidates: List<Pair<String, String>>,
        title: String,
        referer: String,
    ): List<MediaStreamOption> = coroutineScope {
        candidates.map { (url, label) ->
            async(Dispatchers.IO) {
                probeSingleUrl(url, title, label, referer)
            }
        }.awaitAll().filterNotNull().distinctBy { it.mediaUrl }
    }

    fun probeSingleUrl(url: String, title: String, qualityHint: String, referer: String?): MediaStreamOption? {
        val httpUrl = url.toHttpUrlOrNull() ?: return null
        val lower = url.lowercase()
        val cleanLower = lower.substringBefore('?').substringBefore('#')
        if (lower.endsWith(".m3u8") || lower.contains(".m3u8?")) {
            return MediaStreamOption(
                id = url,
                mediaUrl = url,
                title = title,
                mediaType = MediaType.VIDEO,
                mimeType = "application/x-mpegURL",
                qualityLabel = "بث HLS",
                sizeBytes = -1L,
            )
        }
        if (cleanLower.endsWith(".srt") || cleanLower.endsWith(".vtt")) {
            return MediaStreamOption(
                id = url,
                mediaUrl = url,
                title = title,
                mediaType = MediaType.SUBTITLE,
                mimeType = "application/x-subrip",
                qualityLabel = qualityHint.ifBlank { "ترجمة SRT" },
                sizeBytes = -1L,
            )
        }

        val req = Request.Builder()
            .url(httpUrl)
            .head()
            .header("User-Agent", MOBILE_USER_AGENT)
            .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
            .build()

        return runCatching {
            fastProbeClient.newCall(req).execute().use { res ->
                val mime = res.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase().orEmpty()
                val length = res.header("Content-Length")?.toLongOrNull() ?: -1L

                if (mime.startsWith("text/html")) return@use null
                val isSub = mime.contains("subrip") || mime.contains("vtt") || cleanLower.endsWith(".srt") || cleanLower.endsWith(".vtt")
                val isImageExt = lower.contains(".jpg") || lower.contains(".jpeg") || lower.contains(".png") || lower.contains(".webp")
                val inferredType = when {
                    isSub -> MediaType.SUBTITLE
                    mime.startsWith("audio/") || lower.contains(".mp3") || lower.contains(".m4a") || lower.contains(".aac") -> MediaType.AUDIO
                    mime.startsWith("image/") || isImageExt -> MediaType.IMAGE
                    else -> MediaType.VIDEO
                }
                val finalMime = when {
                    isSub -> "application/x-subrip"
                    mime.contains('/') -> mime
                    inferredType == MediaType.AUDIO -> "audio/mpeg"
                    inferredType == MediaType.IMAGE -> "image/jpeg"
                    else -> "video/mp4"
                }

                MediaStreamOption(
                    id = url,
                    mediaUrl = url,
                    title = title,
                    mediaType = inferredType,
                    mimeType = finalMime,
                    qualityLabel = qualityHint.ifBlank { inferQualityFromUrl(url) },
                    sizeBytes = length,
                )
            }
        }.getOrElse {
            val isImageExt = lower.contains(".jpg") || lower.contains(".jpeg") || lower.contains(".png") || lower.contains(".webp")
            val isSub = cleanLower.endsWith(".srt") || cleanLower.endsWith(".vtt")
            val fallbackType = when {
                isSub -> MediaType.SUBTITLE
                lower.contains(".mp3") || lower.contains(".m4a") -> MediaType.AUDIO
                isImageExt -> MediaType.IMAGE
                else -> MediaType.VIDEO
            }
            MediaStreamOption(
                id = url,
                mediaUrl = url,
                title = title,
                mediaType = fallbackType,
                mimeType = when (fallbackType) {
                    MediaType.SUBTITLE -> "application/x-subrip"
                    MediaType.AUDIO -> "audio/mpeg"
                    MediaType.IMAGE -> "image/jpeg"
                    else -> "video/mp4"
                },
                qualityLabel = qualityHint.ifBlank { inferQualityFromUrl(url) },
                sizeBytes = -1L,
            )
        }
    }

    private fun extractTitle(html: String): String? {
        extractMetaContent(html, listOf("og:title", "twitter:title"))?.let { return decodeHtmlEntities(it) }
        val titleMatch = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)?.trim()
        return titleMatch?.takeIf { it.isNotBlank() }?.let { decodeHtmlEntities(it) }
    }

    private fun extractMetaContent(html: String, keys: List<String>): String? {
        for (key in keys) {
            val escaped = Regex.escape(key)
            val pattern1 = Regex(
                """<meta[^>]+(?:property|name)\s*=\s*["']$escaped["'][^>]+content\s*=\s*["']([^"']+)["']""",
                RegexOption.IGNORE_CASE,
            )
            pattern1.find(html)?.groupValues?.getOrNull(1)?.let { return decodeHtmlEntities(it) }

            val pattern2 = Regex(
                """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["']$escaped["']""",
                RegexOption.IGNORE_CASE,
            )
            pattern2.find(html)?.groupValues?.getOrNull(1)?.let { return decodeHtmlEntities(it) }
        }
        return null
    }

    private fun resolveUrl(base: String, raw: String): String? {
        val cleaned = raw.trim()
        if (cleaned.isBlank() || cleaned.startsWith("data:") || cleaned.startsWith("blob:")) return null
        return base.toHttpUrlOrNull()?.resolve(cleaned)?.toString()
    }

    private fun unescapeJsonUrl(raw: String): String =
        raw.replace("\\/", "/")
            .replace("\\u0026", "&")
            .replace("\\u003d", "=")
            .replace("\\u002F", "/")

    private fun decodeHtmlEntities(input: String): String =
        input.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()

    private fun inferQualityFromUrl(url: String): String {
        val lower = url.lowercase()
        val clean = lower.substringBefore('?').substringBefore('#')
        return when {
            clean.endsWith(".srt") || clean.endsWith(".vtt") -> "ترجمة SRT"
            lower.contains("2160") || lower.contains("4k") -> "4K UHD"
            lower.contains("1080") -> "FHD 1080p"
            lower.contains("720") -> "HD 720p"
            lower.contains("480") -> "SD 480p"
            lower.contains("360") -> "360p"
            lower.contains(".mp3") -> "صوت MP3"
            lower.contains(".m4a") -> "صوت M4A"
            lower.contains(".webm") -> "فيديو WebM"
            lower.contains(".jpg") || lower.contains(".jpeg") || lower.contains(".png") || lower.contains(".webp") -> "صورة أصلية"
            else -> "فيديو MP4"
        }
    }

    companion object {
        private val DIRECT_EXTENSIONS = listOf("mp4", "mp3", "m4a", "webm", "aac", "ogg", "wav", "mov", "mkv", "srt", "vtt")
        private const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
