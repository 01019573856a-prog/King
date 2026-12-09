package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

enum class PlatformKind {
    YOUTUBE,
    TIKTOK,
    INSTAGRAM,
    FACEBOOK,
    TELEGRAM,
    TWITTER,
    WHATSAPP,
    WEB,
}

enum class SearchOption(val label: String, val queryHint: String) {
    BEST_AVAILABLE("أفضل المتاح HD", "ترتيب تلقائي لأفضل جودة ومصدر متاح"),
    ALL_SERVERS("كل السيرفرات", "بحث متوازٍ في جميع السيرفرات والمنصات"),
    VIDEO_WITH_SRT("فيديو + SRT", "تضمين ملفات الترجمة والترجمات العربية"),
    AUDIO_MP3("صوت MP3", "التركيز على المقاطع الصوتية والموسيقى"),
}

data class PlatformSearchTarget(
    val kind: PlatformKind,
    val label: String,
    val searchUrl: String,
)

data class WebVideoResult(
    val id: String,
    val title: String,
    val pageUrl: String,
    val thumbnailUrl: String?,
    val sourceName: String,
    val serverName: String,
    val qualityBadge: String,
    val durationSeconds: Int,
    val directMediaUrl: String? = null,
    val isAudio: Boolean = false,
)

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data class Loading(
        val query: String,
        val option: SearchOption,
        val targets: List<PlatformSearchTarget>,
    ) : SearchUiState

    data class Results(
        val query: String,
        val option: SearchOption,
        val targets: List<PlatformSearchTarget>,
        val videos: List<WebVideoResult>,
        val queriedServersCount: Int,
    ) : SearchUiState
}

class WebVideoSearcher(private val client: OkHttpClient) {

    private val searchClient: OkHttpClient by lazy {
        client.newBuilder()
            .callTimeout(9, TimeUnit.SECONDS)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(7, TimeUnit.SECONDS)
            .build()
    }

    fun buildPlatformSearchTargets(
        query: String,
        option: SearchOption = SearchOption.BEST_AVAILABLE,
    ): List<PlatformSearchTarget> {
        val base = query.trim()
        val tunedQuery = when (option) {
            SearchOption.BEST_AVAILABLE -> base
            SearchOption.ALL_SERVERS -> base
            SearchOption.VIDEO_WITH_SRT -> if (base.contains("srt", ignoreCase = true) || base.contains("مترجم")) base else "$base مترجم srt"
            SearchOption.AUDIO_MP3 -> if (base.contains("mp3", ignoreCase = true) || base.contains("صوت")) base else "$base mp3 audio"
        }
        val encodedBase = encodeQuery(base)
        val encodedTuned = encodeQuery(tunedQuery)

        return listOf(
            PlatformSearchTarget(
                kind = PlatformKind.YOUTUBE,
                label = "يوتيوب",
                searchUrl = "https://m.youtube.com/results?search_query=$encodedTuned",
            ),
            PlatformSearchTarget(
                kind = PlatformKind.TIKTOK,
                label = "تيك توك",
                searchUrl = "https://www.tiktok.com/search?q=$encodedBase",
            ),
            PlatformSearchTarget(
                kind = PlatformKind.FACEBOOK,
                label = "فيسبوك",
                searchUrl = "https://www.facebook.com/watch/search/?q=$encodedBase",
            ),
            PlatformSearchTarget(
                kind = PlatformKind.INSTAGRAM,
                label = "إنستغرام",
                searchUrl = "https://www.google.com/search?q=site:instagram.com+$encodedBase&tbm=vid",
            ),
            PlatformSearchTarget(
                kind = PlatformKind.TELEGRAM,
                label = "تليجرام",
                searchUrl = "https://www.google.com/search?q=site:t.me+$encodedTuned",
            ),
            PlatformSearchTarget(
                kind = PlatformKind.TWITTER,
                label = "تويتر / إكس",
                searchUrl = "https://x.com/search?q=$encodedBase&f=video",
            ),
            PlatformSearchTarget(
                kind = PlatformKind.WEB,
                label = "كل المواقع (Google)",
                searchUrl = "https://www.google.com/search?q=$encodedTuned&tbm=vid",
            ),
            PlatformSearchTarget(
                kind = PlatformKind.WEB,
                label = "بينج فيديو",
                searchUrl = "https://www.bing.com/videos/search?q=$encodedTuned",
            ),
            PlatformSearchTarget(
                kind = PlatformKind.WEB,
                label = "DuckDuckGo",
                searchUrl = "https://duckduckgo.com/?q=$encodedTuned&ia=videos&iax=videos",
            ),
            PlatformSearchTarget(
                kind = PlatformKind.WEB,
                label = "ترجمات SRT",
                searchUrl = "https://www.google.com/search?q=$encodedBase+subtitles+srt+arabic",
            ),
        )
    }

    suspend fun searchWebVideos(
        query: String,
        option: SearchOption = SearchOption.BEST_AVAILABLE,
    ): List<WebVideoResult> = coroutineScope {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@coroutineScope emptyList()

        val dailymotionDeferred = async(Dispatchers.IO) { queryDailymotionServer(cleanQuery) }
        val archiveDeferred = async(Dispatchers.IO) { queryArchiveOrgServer(cleanQuery, option) }
        val itunesDeferred = async(Dispatchers.IO) { queryItunesServer(cleanQuery, option) }
        val wikimediaDeferred = async(Dispatchers.IO) { queryWikimediaServer(cleanQuery) }

        val merged = awaitAll(
            dailymotionDeferred,
            archiveDeferred,
            itunesDeferred,
            wikimediaDeferred,
        ).flatten()

        rankBestAvailable(merged, option)
    }

    private fun rankBestAvailable(
        items: List<WebVideoResult>,
        option: SearchOption,
    ): List<WebVideoResult> {
        return items
            .distinctBy { it.pageUrl }
            .sortedByDescending { item ->
                var score = 0
                if (!item.directMediaUrl.isNullOrBlank()) score += 45
                if (!item.thumbnailUrl.isNullOrBlank()) score += 20
                if (item.durationSeconds > 0) score += 15
                if (item.qualityBadge.contains("HD", ignoreCase = true) ||
                    item.qualityBadge.contains("مباشر")
                ) {
                    score += 20
                }
                when (option) {
                    SearchOption.AUDIO_MP3 -> if (item.isAudio) score += 60
                    SearchOption.VIDEO_WITH_SRT -> if (item.serverName == "Archive.org") score += 25
                    SearchOption.BEST_AVAILABLE -> if (!item.isAudio) score += 15
                    SearchOption.ALL_SERVERS -> score += 5
                }
                score
            }
            .take(24)
    }

    private suspend fun queryDailymotionServer(query: String): List<WebVideoResult> = withContext(Dispatchers.IO) {
        val encoded = encodeQuery(query)
        val apiUrl =
            "https://api.dailymotion.com/videos?search=$encoded&limit=10&sort=relevance&fields=id,title,thumbnail_360_url,url,duration,owner.screenname"
        runCatching {
            executeGetJson(apiUrl)?.let { root ->
                val list = root.optJSONArray("list") ?: return@let emptyList()
                buildList<WebVideoResult> {
                    for (i in 0 until list.length()) {
                        val obj = list.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        val title = obj.optString("title")
                        val pageUrl = obj.optString("url")
                        if (id.isBlank() || title.isBlank() || pageUrl.isBlank()) continue
                        add(
                            WebVideoResult(
                                id = "dm_$id",
                                title = title,
                                pageUrl = pageUrl,
                                thumbnailUrl = obj.optString("thumbnail_360_url").takeIf { it.isNotBlank() },
                                sourceName = obj.optString("owner.screenname").ifBlank { "Dailymotion" },
                                serverName = "Dailymotion",
                                qualityBadge = "HD • متصفح",
                                durationSeconds = obj.optInt("duration", 0),
                            ),
                        )
                    }
                }
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private suspend fun queryArchiveOrgServer(query: String, option: SearchOption): List<WebVideoResult> =
        withContext(Dispatchers.IO) {
            val mediaFilter = if (option == SearchOption.AUDIO_MP3) "audio" else "movies"
            val encoded = encodeQuery("($query) AND mediatype:$mediaFilter")
            val apiUrl =
                "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier,title,creator,mediatype&rows=8&page=1&output=json"
            runCatching {
                executeGetJson(apiUrl)?.let { root ->
                    val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: return@let emptyList()
                    buildList<WebVideoResult> {
                        for (i in 0 until docs.length()) {
                            val obj = docs.optJSONObject(i) ?: continue
                            val id = obj.optString("identifier")
                            val title = obj.optString("title").ifBlank { id }
                            if (id.isBlank()) continue
                            val pageUrl = "https://archive.org/details/$id"
                            val thumb = "https://archive.org/services/img/$id"
                            val creator = obj.optString("creator").ifBlank { "الأرشيف العالمي" }
                            add(
                                WebVideoResult(
                                    id = "ia_$id",
                                    title = title,
                                    pageUrl = pageUrl,
                                    thumbnailUrl = thumb,
                                    sourceName = creator,
                                    serverName = "Archive.org",
                                    qualityBadge = if (option == SearchOption.VIDEO_WITH_SRT) "فيديو + ترجمات" else "أرشيف مباشر",
                                    durationSeconds = 0,
                                    isAudio = mediaFilter == "audio",
                                ),
                            )
                        }
                    }
                } ?: emptyList()
            }.getOrDefault(emptyList())
        }

    private suspend fun queryItunesServer(query: String, option: SearchOption): List<WebVideoResult> =
        withContext(Dispatchers.IO) {
            val encoded = encodeQuery(query)
            val mediaParam = if (option == SearchOption.AUDIO_MP3) "music" else "musicVideo"
            val apiUrl = "https://itunes.apple.com/search?term=$encoded&media=$mediaParam&limit=8"
            runCatching {
                executeGetJson(apiUrl)?.let { root ->
                    val arr = root.optJSONArray("results") ?: return@let emptyList()
                    buildList<WebVideoResult> {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val trackId = obj.optLong("trackId", 0L)
                            val title = obj.optString("trackName").ifBlank { obj.optString("collectionName") }
                            val previewUrl = obj.optString("previewUrl")
                            val pageUrl = obj.optString("trackViewUrl").ifBlank { previewUrl }
                            if (title.isBlank() || previewUrl.isBlank()) continue
                            val thumb = obj.optString("artworkUrl100")
                                .replace("100x100", "300x300")
                                .takeIf { it.isNotBlank() }
                            val artist = obj.optString("artistName").ifBlank { "Apple Media" }
                            val durationSec = (obj.optLong("trackTimeMillis", 0L) / 1000L).toInt()
                            val isAudioTrack = previewUrl.lowercase().contains(".m4a") || mediaParam == "music"
                            add(
                                WebVideoResult(
                                    id = "it_${trackId}_$i",
                                    title = title,
                                    pageUrl = previewUrl,
                                    thumbnailUrl = thumb,
                                    sourceName = "$artist • $pageUrl".substringBefore(" • "),
                                    serverName = "Apple Media",
                                    qualityBadge = if (isAudioTrack) "صوت M4A مباشر" else "فيديو مباشر",
                                    durationSeconds = durationSec,
                                    directMediaUrl = previewUrl,
                                    isAudio = isAudioTrack,
                                ),
                            )
                        }
                    }
                } ?: emptyList()
            }.getOrDefault(emptyList())
        }

    private suspend fun queryWikimediaServer(query: String): List<WebVideoResult> = withContext(Dispatchers.IO) {
        val encoded = encodeQuery(query)
        val apiUrl =
            "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrsearch=$encoded+filetype:video&gsrlimit=6&prop=videoinfo|imageinfo&viprop=url|mime|duration&iiprop=url|mime&format=json"
        runCatching {
            executeGetJson(apiUrl)?.let { root ->
                val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return@let emptyList()
                val keys = pages.keys()
                buildList<WebVideoResult> {
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val page = pages.optJSONObject(key) ?: continue
                        val rawTitle = page.optString("title").removePrefix("File:").substringBeforeLast('.')
                        val infoArr = page.optJSONArray("videoinfo") ?: page.optJSONArray("imageinfo") ?: continue
                        val info = infoArr.optJSONObject(0) ?: continue
                        val mediaUrl = info.optString("url")
                        val mime = info.optString("mime").lowercase()
                        if (rawTitle.isBlank() || mediaUrl.isBlank() || (!mime.startsWith("video/") && !mime.startsWith("audio/"))) {
                            continue
                        }
                        add(
                            WebVideoResult(
                                id = "wm_$key",
                                title = rawTitle.replace('_', ' '),
                                pageUrl = mediaUrl,
                                thumbnailUrl = null,
                                sourceName = "Wikimedia Commons",
                                serverName = "Wikimedia",
                                qualityBadge = "رابط مباشر ${mime.substringAfter('/').uppercase()}",
                                durationSeconds = info.optDouble("duration", 0.0).toInt(),
                                directMediaUrl = mediaUrl,
                                isAudio = mime.startsWith("audio/"),
                            ),
                        )
                    }
                }
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun executeGetJson(url: String): JSONObject? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "AlKingDownloader/1.0 (Android)")
            .build()
        return searchClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) null else JSONObject(body)
        }
    }

    private fun encodeQuery(raw: String): String =
        URLEncoder.encode(raw.trim(), "UTF-8").replace("+", "%20")
}
