package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MediaFlowApp
import com.example.data.local.BookmarkEntity
import com.example.data.local.DownloadEntity
import com.example.data.local.MediaType
import com.example.network.AnalysisUiState
import com.example.network.MediaStreamOption
import com.example.network.SearchOption
import com.example.network.SearchUiState
import com.example.service.DownloadForegroundService
import com.example.service.WhatsAppStatusScanner
import com.example.service.WhatsappStatusItem
import com.example.ui.theme.AppThemeStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

enum class AppTab(val route: String) {
    HOME("home"),
    BROWSER("browser"),
    WHATSAPP("whatsapp"),
    DOWNLOADS("downloads"),
}

enum class DownloadFilter(val label: String) {
    ALL("الكل"),
    ACTIVE("قيد التحميل"),
    VIDEO("فيديو"),
    AUDIO("صوتيات"),
    STATUS("الحالات"),
    SUBTITLE("ترجمة SRT"),
}

enum class VideoPlayerMode {
    FULLSCREEN,
    FLOATING,
    SPLIT_SCREEN,
}

data class BrowserUiState(
    val currentUrl: String = "",
    val pageTitle: String = "المتصفح الذكي",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val detectedStreams: List<MediaStreamOption> = emptyList(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MediaFlowApp
    private val repository = app.repository
    private val analyzer = app.linkAnalyzer
    private val searcher = app.webVideoSearcher
    private val preferences = app.preferences

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _searchState = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _showShareSheet = MutableStateFlow(false)
    val showShareSheet: StateFlow<Boolean> = _showShareSheet.asStateFlow()

    private val _showMiniBrowser = MutableStateFlow(false)
    val showMiniBrowser: StateFlow<Boolean> = _showMiniBrowser.asStateFlow()

    private val _showThemeSheet = MutableStateFlow(false)
    val showThemeSheet: StateFlow<Boolean> = _showThemeSheet.asStateFlow()

    private val _browserState = MutableStateFlow(BrowserUiState())
    val browserState: StateFlow<BrowserUiState> = _browserState.asStateFlow()

    private val _blockedAdsCount = MutableStateFlow(0)
    val blockedAdsCount: StateFlow<Int> = _blockedAdsCount.asStateFlow()

    private val seenSniffedUrls = ConcurrentHashMap.newKeySet<String>()

    private val _browserLoadTrigger = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val browserLoadTrigger = _browserLoadTrigger.asSharedFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private val _downloadFilter = MutableStateFlow(DownloadFilter.ALL)
    val downloadFilter: StateFlow<DownloadFilter> = _downloadFilter.asStateFlow()

    private val _whatsappStatuses = MutableStateFlow<List<WhatsappStatusItem>>(emptyList())
    val whatsappStatuses: StateFlow<List<WhatsappStatusItem>> = _whatsappStatuses.asStateFlow()

    private val _isScanningStatuses = MutableStateFlow(false)
    val isScanningStatuses: StateFlow<Boolean> = _isScanningStatuses.asStateFlow()

    private val _playingItem = MutableStateFlow<DownloadEntity?>(null)
    val playingItem: StateFlow<DownloadEntity?> = _playingItem.asStateFlow()

    private val _playerMode = MutableStateFlow(VideoPlayerMode.FULLSCREEN)
    val playerMode: StateFlow<VideoPlayerMode> = _playerMode.asStateFlow()

    val darkTheme: StateFlow<Boolean> = preferences.darkThemeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true,
    )

    val themeStyle: StateFlow<AppThemeStyle> = preferences.themeStyleFlow
        .map { name -> runCatching { AppThemeStyle.valueOf(name) }.getOrDefault(AppThemeStyle.KING_CORAL) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppThemeStyle.KING_CORAL,
        )

    val wifiOnly: StateFlow<Boolean> = preferences.wifiOnlyFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false,
    )

    val adBlockEnabled: StateFlow<Boolean> = preferences.adBlockEnabledFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true,
    )

    val desktopMode: StateFlow<Boolean> = preferences.desktopModeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false,
    )

    val searchOption: StateFlow<SearchOption> = preferences.searchOptionFlow
        .map { name -> runCatching { SearchOption.valueOf(name) }.getOrDefault(SearchOption.BEST_AVAILABLE) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SearchOption.BEST_AVAILABLE,
        )

    val searchHistory: StateFlow<List<String>> = preferences.searchHistoryFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val whatsappTreeUri: StateFlow<String?> = preferences.whatsappTreeUriFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null,
    )

    val downloads: StateFlow<List<DownloadEntity>> = repository.allDownloads.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val activeDownloadCount: StateFlow<Int> = repository.activeDownloads
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    private val totalBlockedAdsCounter = AtomicInteger(0)
    @Volatile
    private var lastAdCountSyncMs = 0L

    init {
        viewModelScope.launch {
            app.preferences.adBlockEnabledFlow.collect { enabled ->
                app.isAdBlockEnabledRuntime = enabled
            }
        }
        viewModelScope.launch {
            val savedTree = preferences.whatsappTreeUriFlow.first()
            if (!savedTree.isNullOrBlank()) {
                refreshWhatsappStatuses(savedTree)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun updateUrlInput(value: String) {
        _urlInput.value = value
    }

    fun setDownloadFilter(filter: DownloadFilter) {
        _downloadFilter.value = filter
    }

    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch { preferences.setDarkTheme(enabled) }
    }

    fun openThemePicker() {
        _showThemeSheet.value = true
    }

    fun closeThemePicker() {
        _showThemeSheet.value = false
    }

    fun selectThemeStyle(style: AppThemeStyle) {
        viewModelScope.launch { preferences.setThemeStyle(style.name) }
        _snackbarMessage.tryEmit("تم تفعيل سمة: ${style.arabicName}")
    }

    fun toggleWifiOnly(enabled: Boolean) {
        viewModelScope.launch { preferences.setWifiOnly(enabled) }
    }

    fun toggleAdBlock(enabled: Boolean) {
        app.isAdBlockEnabledRuntime = enabled
        viewModelScope.launch { preferences.setAdBlockEnabled(enabled) }
        _snackbarMessage.tryEmit(
            if (enabled) "تم تفعيل مانع الإعلانات والنوافذ المنبثقة" else "تم إيقاف مانع الإعلانات مؤقتاً",
        )
    }

    fun toggleDesktopMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setDesktopMode(enabled) }
        _snackbarMessage.tryEmit(
            if (enabled) "تم التبديل لوضع سطح المكتب (الكمبيوتر)" else "تم التبديل لوضع الهاتف",
        )
    }

    fun onAdBlocked() {
        val updated = totalBlockedAdsCounter.incrementAndGet()
        val now = System.currentTimeMillis()
        if (updated <= 3 || now - lastAdCountSyncMs >= 450L) {
            lastAdCountSyncMs = now
            _blockedAdsCount.value = updated
        }
    }

    fun selectSearchOption(option: SearchOption) {
        viewModelScope.launch { preferences.setSearchOption(option.name) }
        val currentQuery = _urlInput.value.trim()
        if (currentQuery.isNotBlank() && _searchState.value !is SearchUiState.Idle) {
            submitSearchOrUrl(currentQuery, optionOverride = option)
        }
    }

    fun appendSearchModifier(modifierText: String) {
        val current = _urlInput.value.trim()
        val updated = when {
            current.isBlank() -> modifierText
            current.contains(modifierText, ignoreCase = true) -> current
            else -> "$current $modifierText"
        }
        _urlInput.value = updated
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch { preferences.removeSearchHistory(query) }
    }

    fun submitSearchOrUrl(
        rawInput: String = _urlInput.value,
        optionOverride: SearchOption? = null,
    ) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            _snackbarMessage.tryEmit("اكتب اسم الفيديو للبحث أو الصق رابطاً")
            return
        }

        _urlInput.value = trimmed

        val looksLikeUrl = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            (!trimmed.contains(' ') && trimmed.contains('.') && trimmed.substringAfter('.').length >= 2)

        if (looksLikeUrl) {
            analyzeInputUrl(trimmed, openSheet = true)
            return
        }

        val activeOption = optionOverride ?: searchOption.value
        val targets = searcher.buildPlatformSearchTargets(trimmed, activeOption)
        _searchState.value = SearchUiState.Loading(trimmed, activeOption, targets)
        viewModelScope.launch {
            preferences.addSearchHistory(trimmed)
            val webResults = searcher.searchWebVideos(trimmed, activeOption)
            _searchState.value = SearchUiState.Results(
                query = trimmed,
                option = activeOption,
                targets = targets,
                videos = webResults,
                queriedServersCount = 4,
            )
        }
    }

    fun clearSearchResults() {
        _searchState.value = SearchUiState.Idle
    }

    fun analyzeInputUrl(rawInput: String = _urlInput.value, openSheet: Boolean = true) {
        val extracted = analyzer.extractFirstUrl(rawInput)
        if (extracted == null) {
            _analysisState.value = AnalysisUiState.Error(rawInput, "الرجاء إدخال أو لصق رابط صحيح")
            if (openSheet) _showShareSheet.value = true
            return
        }

        _urlInput.value = extracted
        _analysisState.value = AnalysisUiState.Loading(extracted)
        if (openSheet) _showShareSheet.value = true

        viewModelScope.launch {
            runCatching { analyzer.analyze(extracted) }
                .onSuccess { analyzed ->
                    _analysisState.value = AnalysisUiState.Success(analyzed)
                }
                .onFailure { err ->
                    _analysisState.value = AnalysisUiState.Error(
                        extracted,
                        err.message ?: "تعذر تحليل الرابط، يمكنك فتحه في المتصفح الذكي",
                    )
                }
        }
    }

    fun dismissShareSheet() {
        _showShareSheet.value = false
    }

    fun openUrlInBrowser(url: String) {
        val target = analyzer.extractFirstUrl(url) ?: "https://www.google.com/search?q=${Uri.encode(url)}"
        _showShareSheet.value = false
        _showMiniBrowser.value = false
        _selectedTab.value = AppTab.BROWSER
        _browserState.value = _browserState.value.copy(
            currentUrl = target,
            detectedStreams = emptyList(),
        )
        _browserLoadTrigger.tryEmit(target)
    }

    fun openMiniBrowser(rawInput: String = "") {
        val trimmed = rawInput.trim()
        val target = when {
            trimmed.isBlank() -> _browserState.value.currentUrl.ifBlank { "https://www.google.com" }
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> analyzer.extractFirstUrl(trimmed) ?: "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
        seenSniffedUrls.clear()
        _showShareSheet.value = false
        _browserState.value = _browserState.value.copy(
            currentUrl = target,
            detectedStreams = emptyList(),
            canGoBack = false,
            canGoForward = false,
        )
        _showMiniBrowser.value = true
    }

    fun closeMiniBrowser() {
        _showMiniBrowser.value = false
    }

    fun promoteMiniBrowserToFullBrowser(url: String) {
        _showMiniBrowser.value = false
        openUrlInBrowser(url)
    }

    fun startDownload(
        stream: MediaStreamOption,
        sourceUrl: String,
        thumbnailUrl: String?,
        platformName: String,
        overrideAudioOnly: Boolean = false,
    ) {
        viewModelScope.launch {
            val type = if (overrideAudioOnly) MediaType.AUDIO else stream.mediaType
            val mime = if (overrideAudioOnly) "audio/mpeg" else stream.mimeType
            val label = if (overrideAudioOnly) "صوت MP3" else stream.qualityLabel
            repository.enqueueDownload(
                title = stream.title,
                sourceUrl = sourceUrl,
                mediaUrl = stream.mediaUrl,
                thumbnailUrl = thumbnailUrl,
                mediaType = type,
                mimeType = mime,
                qualityLabel = label,
                sourcePlatform = platformName,
                estimatedBytes = stream.sizeBytes,
            )
            _showShareSheet.value = false
            _snackbarMessage.tryEmit("بدأ التحميل: ${stream.title}")
        }
    }

    fun importLocalSrtFile(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                repository.importSharedMedia(
                    sourceUri = uri,
                    titleHint = "ترجمة SRT",
                    mimeTypeHint = "application/x-subrip",
                    sourcePlatform = "ملف محلي",
                )
            }.onSuccess { imported ->
                _downloadFilter.value = DownloadFilter.SUBTITLE
                _snackbarMessage.tryEmit("تم استيراد الترجمة: ${imported.title}")
            }.onFailure {
                _snackbarMessage.tryEmit("تعذر استيراد ملف الترجمة")
            }
        }
    }

    fun pauseDownload(id: String) = repository.pauseDownload(id)

    fun resumeDownload(id: String) = repository.resumeDownload(id)

    fun deleteDownload(entity: DownloadEntity) {
        viewModelScope.launch {
            repository.deleteDownload(entity)
            _snackbarMessage.tryEmit("تم حذف الملف")
        }
    }

    fun clearCompletedHistory() {
        viewModelScope.launch {
            repository.clearCompletedHistory()
            _snackbarMessage.tryEmit("تم مسح سجل المكتمل")
        }
    }

    fun openPlayer(item: DownloadEntity, mode: VideoPlayerMode = VideoPlayerMode.FULLSCREEN) {
        _playerMode.value = mode
        _playingItem.value = item
    }

    fun playStreamUrl(
        stream: MediaStreamOption,
        sourceUrl: String,
        platformName: String,
        mode: VideoPlayerMode = VideoPlayerMode.FLOATING,
    ) {
        _showShareSheet.value = false
        _playerMode.value = mode
        _playingItem.value = DownloadEntity(
            id = "stream_${stream.mediaUrl.hashCode()}",
            title = stream.title.ifBlank { "تشغيل مباشر" },
            sourceUrl = sourceUrl,
            mediaUrl = stream.mediaUrl,
            mediaType = stream.mediaType,
            mimeType = stream.mimeType,
            qualityLabel = stream.qualityLabel,
            sourcePlatform = platformName,
            fileName = stream.title.ifBlank { "stream.mp4" },
        )
    }

    fun setPlayerMode(mode: VideoPlayerMode) {
        _playerMode.value = mode
        if (mode == VideoPlayerMode.SPLIT_SCREEN && _selectedTab.value == AppTab.HOME && _browserState.value.currentUrl.isNotBlank()) {
            _selectedTab.value = AppTab.BROWSER
        }
    }

    fun closePlayer() {
        _playingItem.value = null
        _playerMode.value = VideoPlayerMode.FULLSCREEN
    }

    // --- Browser Sniffer callbacks ---

    fun onBrowserNavigationStarted(url: String) {
        seenSniffedUrls.clear()
        _browserState.value = _browserState.value.copy(
            currentUrl = url,
            isLoading = url.isNotBlank(),
            canGoBack = if (url.isBlank()) false else _browserState.value.canGoBack,
            canGoForward = if (url.isBlank()) false else _browserState.value.canGoForward,
            detectedStreams = emptyList(),
        )
    }

    fun onBrowserProgressChanged(progress: Int, title: String?, canGoBack: Boolean, canGoForward: Boolean) {
        val current = _browserState.value
        val nextTitle = title?.takeIf { it.isNotBlank() } ?: current.pageTitle
        val nextLoading = progress < 100
        if (current.progress == progress &&
            current.isLoading == nextLoading &&
            current.pageTitle == nextTitle &&
            current.canGoBack == canGoBack &&
            current.canGoForward == canGoForward
        ) {
            return
        }
        _browserState.value = current.copy(
            progress = progress,
            isLoading = nextLoading,
            pageTitle = nextTitle,
            canGoBack = canGoBack,
            canGoForward = canGoForward,
        )
    }

    fun onMediaSniffedInBrowser(rawUrl: String, mimeHint: String? = null) {
        val lower = rawUrl.lowercase()
        if (lower.startsWith("blob:") || lower.startsWith("data:")) return
        if (!seenSniffedUrls.add(rawUrl)) return
        if (seenSniffedUrls.size > 80) return

        val pageTitle = _browserState.value.pageTitle.ifBlank { "وسائط من المتصفح" }
        val pageUrl = _browserState.value.currentUrl

        viewModelScope.launch(Dispatchers.IO) {
            val cleanLower = lower.substringBefore('?').substringBefore('#')
            val isSub = mimeHint?.contains("subrip", ignoreCase = true) == true ||
                mimeHint?.contains("vtt", ignoreCase = true) == true ||
                cleanLower.endsWith(".srt") ||
                cleanLower.endsWith(".vtt")
            val isAudio = !isSub && (mimeHint?.startsWith("audio/") == true ||
                lower.contains(".mp3") || lower.contains(".m4a") || lower.contains(".aac"))
            val isImage = !isSub && (mimeHint?.startsWith("image/") == true ||
                cleanLower.let {
                    it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp")
                })
            val hint = when {
                isSub -> "ترجمة SRT"
                isAudio -> "صوت مكتشف"
                isImage -> "صورة مكتشفة"
                else -> ""
            }
            val quickStream = analyzer.probeSingleUrl(
                url = rawUrl,
                title = pageTitle,
                qualityHint = hint,
                referer = pageUrl,
            ) ?: return@launch

            withContext(Dispatchers.Main) {
                val current = _browserState.value.detectedStreams
                if (current.none { it.mediaUrl == quickStream.mediaUrl }) {
                    val sorted = (current + quickStream)
                        .sortedBy {
                            when (it.mediaType) {
                                MediaType.VIDEO -> 0
                                MediaType.AUDIO -> 1
                                MediaType.SUBTITLE -> 2
                                else -> 3
                            }
                        }
                        .take(25)
                    _browserState.value = _browserState.value.copy(detectedStreams = sorted)
                }
            }
        }
    }

    fun bookmarkCurrentPage() {
        val url = _browserState.value.currentUrl
        val title = _browserState.value.pageTitle
        if (url.startsWith("http")) {
            viewModelScope.launch {
                repository.saveBookmark(url, title)
                _snackbarMessage.tryEmit("تم حفظ الموقع في المفضلة")
            }
        }
    }

    fun removeBookmark(url: String) {
        viewModelScope.launch { repository.removeBookmark(url) }
    }

    // --- WhatsApp Statuses ---

    fun onWhatsappTreeSelected(treeUri: Uri) {
        WhatsAppStatusScanner.persistTreePermission(app, treeUri)
        val uriString = treeUri.toString()
        viewModelScope.launch {
            preferences.setWhatsappTreeUri(uriString)
            refreshWhatsappStatuses(uriString)
        }
    }

    fun refreshWhatsappStatuses(treeUriString: String? = whatsappTreeUri.value) {
        viewModelScope.launch {
            _isScanningStatuses.value = true
            val items = WhatsAppStatusScanner.scanStatuses(app, treeUriString)
            _whatsappStatuses.value = items
            _isScanningStatuses.value = false
        }
    }

    fun saveWhatsappStatus(item: WhatsappStatusItem) {
        viewModelScope.launch {
            runCatching {
                repository.importSharedMedia(
                    sourceUri = item.uri,
                    titleHint = item.name.substringBeforeLast('.'),
                    mimeTypeHint = item.mimeType,
                    sourcePlatform = "واتساب",
                    isWhatsappStatus = true,
                )
            }.onSuccess {
                _snackbarMessage.tryEmit("تم حفظ الحالة في المعرض والتنزيلات")
            }.onFailure {
                _snackbarMessage.tryEmit("تعذر حفظ الحالة")
            }
        }
    }

    // --- Android Share Intent Handling ---

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        if (intent.getBooleanExtra(DownloadForegroundService.EXTRA_OPEN_DOWNLOADS, false)) {
            _selectedTab.value = AppTab.DOWNLOADS
            return
        }

        when (intent.action) {
            Intent.ACTION_SEND -> {
                val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }

                if (streamUri != null) {
                    viewModelScope.launch {
                        runCatching {
                            repository.importSharedMedia(
                                sourceUri = streamUri,
                                titleHint = intent.getStringExtra(Intent.EXTRA_SUBJECT),
                                mimeTypeHint = intent.type,
                                sourcePlatform = "مشاركة خارجية",
                            )
                        }.onSuccess { imported ->
                            _selectedTab.value = AppTab.DOWNLOADS
                            _snackbarMessage.tryEmit("تم استيراد وحفظ: ${imported.title}")
                        }.onFailure {
                            _snackbarMessage.tryEmit("تعذر استيراد الملف المشارك")
                        }
                    }
                    return
                }

                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!sharedText.isNullOrBlank()) {
                    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
                    val extracted = analyzer.extractFirstUrl(sharedText)
                    if (extracted != null) {
                        analyzeInputUrl(extracted, openSheet = true)
                    } else {
                        _urlInput.value = sharedText
                        submitSearchOrUrl(sharedText)
                    }
                    if (!subject.isNullOrBlank() && _analysisState.value is AnalysisUiState.Success) {
                        val current = (_analysisState.value as AnalysisUiState.Success).result
                        _analysisState.value = AnalysisUiState.Success(current.copy(title = subject))
                    }
                }
            }
            Intent.ACTION_VIEW -> {
                val dataUri = intent.dataString
                if (!dataUri.isNullOrBlank()) {
                    analyzeInputUrl(dataUri, openSheet = true)
                }
            }
        }
    }
}
