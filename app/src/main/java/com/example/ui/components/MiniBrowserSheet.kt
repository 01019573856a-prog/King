package com.example.ui.components

import android.annotation.SuppressLint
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.MediaType
import com.example.network.AdBlocker
import com.example.network.MediaStreamOption
import com.example.ui.screens.DESKTOP_USER_AGENT
import com.example.ui.screens.DOM_SNIFFER_SCRIPT
import com.example.ui.screens.MOBILE_BROWSER_USER_AGENT
import com.example.ui.screens.MediaSnifferJsBridge
import com.example.ui.screens.isSniffableMediaRequest
import com.example.ui.theme.EmeraldSuccess
import com.example.viewmodel.BrowserUiState

private val MINI_BROWSER_QUICK_SITES = listOf(
    "يوتيوب" to "https://m.youtube.com",
    "تيك توك" to "https://www.tiktok.com",
    "إنستغرام" to "https://www.instagram.com",
    "فيسبوك" to "https://m.facebook.com",
    "ديلي موشن" to "https://www.dailymotion.com",
    "أرشيف الفيديو" to "https://archive.org",
    "جوجل" to "https://www.google.com",
)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MiniBrowserSheet(
    state: BrowserUiState,
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    desktopMode: Boolean,
    onDismiss: () -> Unit,
    onExpandToFullBrowser: (String) -> Unit,
    onNavigationStarted: (String) -> Unit,
    onProgressChanged: (Int, String?, Boolean, Boolean) -> Unit,
    onMediaSniffed: (String, String?) -> Unit,
    onAdBlocked: () -> Unit,
    onQuickDownloadUrl: (String) -> Unit,
    onDownloadStream: (MediaStreamOption, String, String?, String, Boolean) -> Unit,
    onWatchFloating: (MediaStreamOption, String, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialUrl = state.currentUrl.ifBlank { "https://www.google.com" }
    var addressInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var activeUrl by remember { mutableStateOf(initialUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showDetectedDrawer by remember { mutableStateOf(false) }
    var rendererCrashed by remember { mutableStateOf(false) }
    var resetKey by remember { mutableIntStateOf(0) }
    var queuedNotice by remember { mutableStateOf<String?>(null) }

    val latestAdBlock by rememberUpdatedState(adBlockEnabled)
    val latestDesktopMode by rememberUpdatedState(desktopMode)

    LaunchedEffect(queuedNotice) {
        if (queuedNotice != null) {
            kotlinx.coroutines.delay(2500L)
            queuedNotice = null
        }
    }

    LaunchedEffect(desktopMode) {
        webViewRef?.let { wv ->
            wv.settings.userAgentString = if (desktopMode) DESKTOP_USER_AGENT else MOBILE_BROWSER_USER_AGENT
            wv.reload()
        }
    }

    LaunchedEffect(state.currentUrl) {
        if (state.currentUrl.isNotBlank() && state.currentUrl != activeUrl) {
            activeUrl = state.currentUrl
            addressInput = state.currentUrl
            webViewRef?.loadUrl(state.currentUrl)
        }
    }

    fun navigateTo(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return
        val resolved = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
        addressInput = resolved
        activeUrl = resolved
        rendererCrashed = false
        onNavigationStarted(resolved)
        webViewRef?.loadUrl(resolved)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding(),
        ) {
            // Compact Mini-Browser Header Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("mini_browser_close_button"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق المتصفح المصغر")
                        }

                        IconButton(
                            onClick = { webViewRef?.goBack() },
                            enabled = state.canGoBack,
                            modifier = Modifier.testTag("mini_browser_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "رجوع")
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 10.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                BasicTextField(
                                    value = addressInput,
                                    onValueChange = { addressInput = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mini_browser_url_input"),
                                )
                                IconButton(
                                    onClick = { webViewRef?.reload() },
                                    modifier = Modifier.testTag("mini_browser_reload_button"),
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
                            onClick = {
                                onExpandToFullBrowser(activeUrl)
                            },
                            modifier = Modifier.testTag("mini_browser_expand_button"),
                        ) {
                            Icon(Icons.Rounded.OpenInFull, contentDescription = "توسيع للمتصفح الكامل")
                        }
                    }

                    // Quick Website Pills + Live AdShield Counter
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (adBlockEnabled) {
                            item {
                                Surface(
                                    color = EmeraldSuccess.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = EmeraldSuccess,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = if (blockedAdsCount > 0) "حظر $blockedAdsCount" else "بدون إعلانات",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSuccess,
                                        )
                                    }
                                }
                            }
                        }

                        items(MINI_BROWSER_QUICK_SITES, key = { it.second }) { (label, siteUrl) ->
                            FilterChip(
                                selected = activeUrl.startsWith(siteUrl),
                                onClick = { navigateTo(siteUrl) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            )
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

            // Mini WebView Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (rendererCrashed) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("تعذر عرض الصفحة مؤقتاً", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = {
                            rendererCrashed = false
                            resetKey++
                        }) {
                            Text("إعادة تحميل")
                        }
                    }
                } else {
                    key(resetKey) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    val wv = this
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                                    }
                                    CookieManager.getInstance().apply {
                                        setAcceptCookie(true)
                                        setAcceptThirdPartyCookies(wv, true)
                                    }
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        databaseEnabled = true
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
                                            onQuickDownload = { u -> post { onQuickDownloadUrl(u) } },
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
                                            val reqUrl = request?.url?.toString().orEmpty()
                                            val scheme = request?.url?.scheme?.lowercase()
                                            if (scheme != "http" && scheme != "https") return true
                                            if (latestAdBlock && AdBlocker.isAdUrl(reqUrl)) {
                                                onAdBlocked()
                                                return true
                                            }
                                            return false
                                        }

                                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                            if (!url.isNullOrBlank() && url != "about:blank") {
                                                addressInput = url
                                                activeUrl = url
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
                                            if (isSniffableMediaRequest(reqUrl.lowercase())) {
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
                                    loadUrl(activeUrl)
                                    webViewRef = this
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )

                        DisposableEffect(resetKey) {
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

            // Live Discovered Video Links Bar for 1-Tap Direct Download
            HorizontalDivider()
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val videoStreams = remember(state.detectedStreams) {
                        state.detectedStreams.filter {
                            it.mediaType == MediaType.VIDEO || it.mediaType == MediaType.AUDIO || it.mediaType == MediaType.SUBTITLE
                        }
                    }

                    if (queuedNotice != null) {
                        Surface(
                            color = EmeraldSuccess.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "تم بدء التحميل: $queuedNotice",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSuccess,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                webViewRef?.evaluateJavascript(DOM_SNIFFER_SCRIPT, null)
                                if (videoStreams.isNotEmpty()) {
                                    showDetectedDrawer = !showDetectedDrawer
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = if (videoStreams.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (videoStreams.isEmpty()) {
                                    "تصفح أو شغّل الفيديو لاكتشاف رابطه تلقائياً"
                                } else {
                                    "تم اكتشاف ${videoStreams.size} رابط للتحميل المباشر"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (videoStreams.isNotEmpty()) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ) {
                                    Text("${videoStreams.size}")
                                }
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        val topStream = videoStreams.firstOrNull()
                        if (topStream != null) {
                            Button(
                                onClick = {
                                    onDownloadStream(
                                        topStream,
                                        activeUrl,
                                        null,
                                        "المتصفح المصغر",
                                        false,
                                    )
                                    queuedNotice = topStream.title
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("mini_browser_direct_download_button"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تحميل مباشر")
                            }
                        } else {
                            Button(
                                onClick = {
                                    webViewRef?.evaluateJavascript(DOM_SNIFFER_SCRIPT, null)
                                    onQuickDownloadUrl(activeUrl)
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("mini_browser_scan_page_button"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("فحص الصفحة")
                            }
                        }
                    }

                    if (showDetectedDrawer && videoStreams.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((videoStreams.size * 76).coerceAtMost(240).dp)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(videoStreams, key = { it.id }) { stream ->
                                StreamOptionRow(
                                    stream = stream,
                                    onDownloadClick = { audioOnly ->
                                        onDownloadStream(stream, activeUrl, null, "المتصفح المصغر", audioOnly)
                                        queuedNotice = stream.title
                                        showDetectedDrawer = false
                                    },
                                    onPlayFloatingClick = {
                                        onWatchFloating(stream, activeUrl, "المتصفح المصغر")
                                        onDismiss()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
