package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.BookmarkEntity
import com.example.data.local.MediaType
import com.example.network.AdBlocker
import com.example.network.MediaStreamOption
import com.example.ui.components.StreamOptionRow
import com.example.ui.theme.EmeraldSuccess
import com.example.viewmodel.BrowserUiState
import kotlinx.coroutines.flow.Flow

private enum class SniffFilter(val label: String) {
    ALL("الكل"),
    VIDEO("فيديو"),
    IMAGE("صور"),
    AUDIO("صوتيات"),
    SUBTITLE("ترجمة SRT"),
}

private val QUICK_ACCESS_WEBSITES = listOf(
    "يوتيوب — فيديو وصوت" to "https://m.youtube.com",
    "تيك توك — مقاطع قصيرة" to "https://www.tiktok.com",
    "إنستغرام — ريلز وقصص" to "https://www.instagram.com",
    "فيسبوك — فيديوهات عامة" to "https://m.facebook.com",
    "تويتر / إكس — فيديوهات الأخبار" to "https://x.com",
    "تليجرام ويب — قنوات وملفات" to "https://web.telegram.org",
    "ساوندكلاود — صوتيات MP3" to "https://m.soundcloud.com",
    "ديلي موشن — فيديو HD" to "https://www.dailymotion.com",
    "فيميو — فيديو عالي الجودة" to "https://vimeo.com",
    "Archive.org — أفلام وترجمات SRT" to "https://archive.org",
    "بحث جوجل — دخول لأي موقع" to "https://www.google.com",
    "DuckDuckGo — تصفح خاص" to "https://duckduckgo.com",
)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    state: BrowserUiState,
    bookmarks: List<BookmarkEntity>,
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    desktopMode: Boolean,
    loadTrigger: Flow<String>,
    onNavigationStarted: (String) -> Unit,
    onProgressChanged: (Int, String?, Boolean, Boolean) -> Unit,
    onMediaSniffed: (String, String?) -> Unit,
    onAdBlocked: () -> Unit,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleDesktopMode: (Boolean) -> Unit,
    onQuickDownloadUrl: (String) -> Unit,
    onWatchFloating: (MediaStreamOption, String, String) -> Unit,
    onDownloadStream: (MediaStreamOption, String, String?, String, Boolean) -> Unit,
    onBookmarkPage: () -> Unit,
    onRemoveBookmark: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var addressInput by remember(state.currentUrl) { mutableStateOf(state.currentUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showSniffedSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var sniffFilter by remember { mutableStateOf(SniffFilter.ALL) }
    var rendererCrashed by remember { mutableStateOf(false) }
    var webViewResetKey by remember { mutableIntStateOf(0) }

    val latestAdBlock by rememberUpdatedState(adBlockEnabled)
    val latestDesktopMode by rememberUpdatedState(desktopMode)

    LaunchedEffect(loadTrigger) {
        loadTrigger.collect { targetUrl ->
            addressInput = targetUrl
            rendererCrashed = false
            onNavigationStarted(targetUrl)
            webViewRef?.loadUrl(targetUrl)
        }
    }

    LaunchedEffect(desktopMode) {
        webViewRef?.let { wv ->
            wv.settings.userAgentString = if (desktopMode) DESKTOP_USER_AGENT else MOBILE_BROWSER_USER_AGENT
            if (state.currentUrl.isNotBlank()) {
                wv.reload()
            }
        }
    }

    BackHandler(enabled = state.canGoBack || state.currentUrl.isNotBlank()) {
        if (state.canGoBack && webViewRef?.canGoBack() == true) {
            webViewRef?.goBack()
        } else {
            addressInput = ""
            rendererCrashed = false
            onNavigationStarted("")
        }
    }

    fun navigateToInput(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return
        val url = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
        addressInput = url
        rendererCrashed = false
        onNavigationStarted(url)
        webViewRef?.loadUrl(url)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Browser Top Toolbar + Website Capabilities Strip
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = { webViewRef?.goBack() },
                            enabled = state.canGoBack,
                            modifier = Modifier.testTag("browser_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "رجوع")
                        }

                        IconButton(
                            onClick = { webViewRef?.goForward() },
                            enabled = state.canGoForward,
                            modifier = Modifier.testTag("browser_forward_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "تقدم")
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (state.currentUrl.startsWith("https://")) Icons.Rounded.Lock else Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = if (state.currentUrl.startsWith("https://")) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                BasicTextField(
                                    value = addressInput,
                                    onValueChange = { addressInput = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(onGo = { navigateToInput(addressInput) }),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("browser_url_input"),
                                )
                                IconButton(
                                    onClick = {
                                        if (state.currentUrl.isNotBlank()) webViewRef?.reload()
                                        else navigateToInput(addressInput)
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = "تحديث",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onBookmarkPage,
                            modifier = Modifier.testTag("browser_bookmark_add_button"),
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = "حفظ في المفضلة")
                        }

                        IconButton(
                            onClick = { showBookmarksSheet = true },
                            modifier = Modifier.testTag("browser_bookmarks_list_button"),
                        ) {
                            Icon(Icons.Rounded.Bookmarks, contentDescription = "المواقع المحفوظة")
                        }
                    }

                    // Website Controls Strip: AdBlocker + Desktop/Mobile + Hub + External Browser
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = adBlockEnabled,
                                onClick = { onToggleAdBlock(!adBlockEnabled) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = if (adBlockEnabled) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    val label = if (adBlockEnabled) {
                                        if (blockedAdsCount > 0) "حظر الإعلانات ($blockedAdsCount)" else "حظر الإعلانات مفعّل"
                                    } else {
                                        "حظر الإعلانات متوقف"
                                    }
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                },
                                modifier = Modifier.testTag("browser_adblock_chip"),
                            )
                        }

                        item {
                            FilterChip(
                                selected = desktopMode,
                                onClick = { onToggleDesktopMode(!desktopMode) },
                                leadingIcon = {
                                    Icon(
                                        if (desktopMode) Icons.Rounded.Computer else Icons.Rounded.PhoneAndroid,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        if (desktopMode) "وضع الكمبيوتر" else "وضع الهاتف",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                modifier = Modifier.testTag("browser_desktop_mode_chip"),
                            )
                        }

                        if (state.currentUrl.isNotBlank()) {
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        addressInput = ""
                                        onNavigationStarted("")
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("دليل المواقع", style = MaterialTheme.typography.labelMedium) },
                                    modifier = Modifier.testTag("browser_hub_chip"),
                                )
                            }

                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(state.currentUrl)))
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("فتح خارجياً", style = MaterialTheme.typography.labelMedium) },
                                    modifier = Modifier.testTag("browser_external_open_chip"),
                                )
                            }
                        }
                    }

                    if (state.isLoading) {
                        LinearProgressIndicator(
                            progress = { (state.progress / 100f).coerceIn(0.05f, 1f) },
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                        )
                    }
                }
            }

            if (state.currentUrl.isBlank()) {
                // Native Compose Website Directory Hub
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(
                            text = "دخول سريع للمواقع الإلكترونية بدون إعلانات",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    items(QUICK_ACCESS_WEBSITES, key = { it.second }) { (label, url) ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { navigateToInput(url) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "فتح",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            } else if (rendererCrashed) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "تمت استعادة محرك التصفح بأمان",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "توقف عارض الصفحة مؤقتاً. اضغط لإعادة فتح الصفحة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                rendererCrashed = false
                                webViewResetKey++
                            },
                            modifier = Modifier.testTag("browser_recover_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("إعادة تحميل الصفحة")
                        }
                    }
                }
            } else {
                key(webViewResetKey) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                val webView = this
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                                }
                                CookieManager.getInstance().apply {
                                    setAcceptCookie(true)
                                    setAcceptThirdPartyCookies(webView, true)
                                }
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    databaseEnabled = true
                                    allowContentAccess = true
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    mediaPlaybackRequiresUserGesture = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    setSupportMultipleWindows(false)
                                    javaScriptCanOpenWindowsAutomatically = false
                                    userAgentString = if (latestDesktopMode) DESKTOP_USER_AGENT else MOBILE_BROWSER_USER_AGENT
                                }
                                addJavascriptInterface(
                                    MediaSnifferJsBridge(
                                        onUrlFound = onMediaSniffed,
                                        onQuickDownload = { url -> post { onQuickDownloadUrl(url) } },
                                    ),
                                    "MediaFlowBridge",
                                )
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        onProgressChanged(
                                            newProgress,
                                            view?.title,
                                            view?.canGoBack() ?: false,
                                            view?.canGoForward() ?: false,
                                        )
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val urlStr = request?.url?.toString().orEmpty()
                                        val scheme = request?.url?.scheme?.lowercase()
                                        if (scheme != "http" && scheme != "https") return true
                                        if (latestAdBlock && AdBlocker.isAdUrl(urlStr)) {
                                            post { onAdBlocked() }
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        if (!url.isNullOrBlank() && url != "about:blank") {
                                            addressInput = url
                                            onNavigationStarted(url)
                                        }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        if (url != "about:blank") {
                                            if (latestAdBlock) {
                                                view?.evaluateJavascript(AdBlocker.COSMETIC_FILTER_SCRIPT, null)
                                            }
                                            view?.evaluateJavascript(DOM_SNIFFER_SCRIPT, null)
                                        }
                                    }

                                    override fun shouldInterceptRequest(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): WebResourceResponse? {
                                        val reqUrl = request?.url?.toString().orEmpty()
                                        if (latestAdBlock && request?.isForMainFrame == false && AdBlocker.isAdUrl(reqUrl)) {
                                            onAdBlocked()
                                            return AdBlocker.createEmptyResponse()
                                        }
                                        val lower = reqUrl.lowercase()
                                        if (isSniffableMediaRequest(lower)) {
                                            onMediaSniffed(reqUrl, null)
                                        }
                                        return super.shouldInterceptRequest(view, request)
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?,
                                    ): Boolean {
                                        if (view != null) {
                                            (view.parent as? ViewGroup)?.removeView(view)
                                            runCatching {
                                                view.stopLoading()
                                                view.removeJavascriptInterface("MediaFlowBridge")
                                                view.destroy()
                                            }
                                        }
                                        webViewRef = null
                                        rendererCrashed = true
                                        return true
                                    }
                                }
                                loadUrl(state.currentUrl)
                                webViewRef = this
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )

                    DisposableEffect(webViewResetKey) {
                        onDispose {
                            webViewRef?.let { wv ->
                                runCatching {
                                    wv.stopLoading()
                                    wv.onPause()
                                    wv.removeJavascriptInterface("MediaFlowBridge")
                                    (wv.parent as? ViewGroup)?.removeView(wv)
                                    wv.destroy()
                                }
                            }
                            webViewRef = null
                        }
                    }
                }
            }
        }

        // Snaptube-Style Persistent Circular Download FAB (Videos, Photos & SRT)
        AnimatedVisibility(
            visible = state.currentUrl.isNotBlank() && !rendererCrashed,
            enter = scaleIn(),
            exit = scaleOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
        ) {
            ExtendedFloatingActionButton(
                onClick = {
                    webViewRef?.evaluateJavascript(DOM_SNIFFER_SCRIPT, null)
                    showSniffedSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier.testTag("sniffed_media_fab"),
                icon = {
                    Icon(Icons.Rounded.Download, contentDescription = "تحميل الوسائط")
                },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(if (state.detectedStreams.isEmpty()) "فحص وتحميل" else "تحميل")
                        if (state.detectedStreams.isNotEmpty()) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.onPrimary,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ) {
                                Text("${state.detectedStreams.size}")
                            }
                        }
                    }
                },
            )
        }
    }

    if (showSniffedSheet) {
        val filteredStreams = remember(state.detectedStreams, sniffFilter) {
            when (sniffFilter) {
                SniffFilter.ALL -> state.detectedStreams
                SniffFilter.VIDEO -> state.detectedStreams.filter { it.mediaType == MediaType.VIDEO }
                SniffFilter.IMAGE -> state.detectedStreams.filter { it.mediaType == MediaType.IMAGE }
                SniffFilter.AUDIO -> state.detectedStreams.filter { it.mediaType == MediaType.AUDIO }
                SniffFilter.SUBTITLE -> state.detectedStreams.filter { it.mediaType == MediaType.SUBTITLE }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showSniffedSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "الوسائط والترجمات المكتشفة (${state.detectedStreams.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    IconButton(onClick = { showSniffedSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SniffFilter.entries, key = { it.name }) { filter ->
                        FilterChip(
                            selected = filter == sniffFilter,
                            onClick = { sniffFilter = filter },
                            label = { Text(filter.label) },
                        )
                    }
                }

                if (filteredStreams.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "شغّل الفيديو أو افتح الصورة أو ملف الترجمة داخل الصفحة ليظهر هنا فوراً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                showSniffedSheet = false
                                onQuickDownloadUrl(state.currentUrl)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("تحليل رابط الصفحة الحالية")
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((filteredStreams.size * 76).coerceAtMost(360).dp),
                    ) {
                        items(filteredStreams, key = { it.id }) { stream ->
                            StreamOptionRow(
                                stream = stream,
                                onDownloadClick = { audioOnly ->
                                    onDownloadStream(
                                        stream,
                                        state.currentUrl,
                                        null,
                                        "المتصفح",
                                        audioOnly,
                                    )
                                    showSniffedSheet = false
                                },
                                onPlayFloatingClick = {
                                    onWatchFloating(stream, state.currentUrl, "المتصفح")
                                    showSniffedSheet = false
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showBookmarksSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBookmarksSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("المواقع المحفوظة", style = MaterialTheme.typography.titleMedium)
                if (bookmarks.isEmpty()) {
                    Text(
                        text = "لم تحفظ أي مواقع بعد. اضغط على أيقونة الإشارة المرجعية لحفظ الموقع الحالي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height((bookmarks.size * 68).coerceAtMost(320).dp),
                    ) {
                        items(bookmarks, key = { it.url }) { bookmark ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBookmarksSheet = false
                                        navigateToInput(bookmark.url)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bookmark.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = bookmark.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(onClick = { onRemoveBookmark(bookmark.url) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "حذف من المفضلة")
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
