package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.local.DownloadStatus
import com.example.data.local.MediaType
import com.example.ui.components.ActiveMediaSessionHost
import com.example.ui.components.LinkAnalysisSheet
import com.example.ui.components.MiniBrowserSheet
import com.example.ui.components.ThemeSelectorSheet
import com.example.ui.components.enterVideoPipMode
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.WhatsappStatusesScreen
import com.example.ui.theme.MediaFlowTheme
import com.example.viewmodel.AppTab
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.VideoPlayerMode
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object BrowserRoute
@Serializable data object WhatsappRoute
@Serializable data object DownloadsRoute

private data class NavItemSpec(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val NAV_ITEMS = listOf(
    NavItemSpec(AppTab.HOME, "الرئيسية", Icons.Rounded.Home, Icons.Outlined.Home),
    NavItemSpec(AppTab.BROWSER, "المتصفح", Icons.Rounded.Language, Icons.Outlined.Language),
    NavItemSpec(AppTab.WHATSAPP, "واتساب", Icons.Rounded.PhotoLibrary, Icons.Outlined.PhotoLibrary),
    NavItemSpec(AppTab.DOWNLOADS, "التنزيلات", Icons.Rounded.Download, Icons.Outlined.Download),
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var isInPipModeState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            viewModel.handleIncomingIntent(intent)
        }

        setContent {
            val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
            val themeStyle by viewModel.themeStyle.collectAsStateWithLifecycle()
            MediaFlowTheme(darkTheme = darkTheme, themeStyle = themeStyle) {
                MediaFlowRoot(
                    viewModel = viewModel,
                    isInPipMode = isInPipModeState,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIncomingIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            val activeMedia = viewModel.playingItem.value
            if (activeMedia != null && activeMedia.mediaType != MediaType.AUDIO && activeMedia.mediaType != MediaType.IMAGE && activeMedia.mediaType != MediaType.SUBTITLE) {
                enterVideoPipMode(videoSize = null)
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }
}

@Composable
private fun MediaFlowRoot(
    viewModel: MainViewModel,
    isInPipMode: Boolean,
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val searchOption by viewModel.searchOption.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val showShareSheet by viewModel.showShareSheet.collectAsStateWithLifecycle()
    val showMiniBrowser by viewModel.showMiniBrowser.collectAsStateWithLifecycle()
    val showThemeSheet by viewModel.showThemeSheet.collectAsStateWithLifecycle()
    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val adBlockEnabled by viewModel.adBlockEnabled.collectAsStateWithLifecycle()
    val blockedAdsCount by viewModel.blockedAdsCount.collectAsStateWithLifecycle()
    val desktopMode by viewModel.desktopMode.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val activeCount by viewModel.activeDownloadCount.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val whatsappTreeUri by viewModel.whatsappTreeUri.collectAsStateWithLifecycle()
    val whatsappStatuses by viewModel.whatsappStatuses.collectAsStateWithLifecycle()
    val isScanningStatuses by viewModel.isScanningStatuses.collectAsStateWithLifecycle()
    val downloadFilter by viewModel.downloadFilter.collectAsStateWithLifecycle()
    val wifiOnly by viewModel.wifiOnly.collectAsStateWithLifecycle()
    val playingItem by viewModel.playingItem.collectAsStateWithLifecycle()
    val playerMode by viewModel.playerMode.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val themeStyle by viewModel.themeStyle.collectAsStateWithLifecycle()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Graceful: downloads still run in foreground service */ },
    )

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(selectedTab) {
        val targetRoute: Any = when (selectedTab) {
            AppTab.HOME -> HomeRoute
            AppTab.BROWSER -> BrowserRoute
            AppTab.WHATSAPP -> WhatsappRoute
            AppTab.DOWNLOADS -> DownloadsRoute
        }
        navController.navigate(targetRoute) {
            popUpTo(HomeRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val availableSubtitles = remember(downloads) {
        downloads.filter {
            it.mediaType == MediaType.SUBTITLE &&
                it.status == DownloadStatus.COMPLETED &&
                !it.localUri.isNullOrBlank()
        }
    }

    ActiveMediaSessionHost(
        playingItem = playingItem,
        playerMode = playerMode,
        isInPipMode = isInPipMode,
        availableSubtitles = availableSubtitles,
        onChangePlayerMode = viewModel::setPlayerMode,
        onDismiss = viewModel::closePlayer,
    ) { containerModifier ->
        BoxWithConstraints(modifier = containerModifier) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val isSelected = selectedTab == item.tab
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        NavTabIcon(
                                            item = item,
                                            selected = isSelected,
                                            activeDownloadCount = activeCount,
                                        )
                                    },
                                    label = { Text(item.label) },
                                    modifier = Modifier.testTag("nav_tab_${item.tab.route}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val isSelected = selectedTab == item.tab
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        NavTabIcon(
                                            item = item,
                                            selected = isSelected,
                                            activeDownloadCount = activeCount,
                                        )
                                    },
                                    label = { Text(item.label) },
                                    modifier = Modifier.testTag("rail_tab_${item.tab.route}"),
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        modifier = Modifier.weight(1f),
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                urlInput = urlInput,
                                searchState = searchState,
                                searchOption = searchOption,
                                searchHistory = searchHistory,
                                adBlockEnabled = adBlockEnabled,
                                blockedAdsCount = blockedAdsCount,
                                darkTheme = darkTheme,
                                themeStyle = themeStyle,
                                recentDownloads = downloads,
                                onUrlChange = viewModel::updateUrlInput,
                                onSelectSearchOption = viewModel::selectSearchOption,
                                onAppendModifier = viewModel::appendSearchModifier,
                                onSelectHistoryQuery = { q -> viewModel.submitSearchOrUrl(q) },
                                onRemoveHistoryQuery = viewModel::removeSearchHistoryItem,
                                onToggleAdBlock = viewModel::toggleAdBlock,
                                onSearchOrAnalyzeClick = { viewModel.submitSearchOrUrl() },
                                onClearSearch = viewModel::clearSearchResults,
                                onAnalyzeDirectUrl = { url -> viewModel.analyzeInputUrl(url, openSheet = true) },
                                onOpenPlatformInBrowser = viewModel::openUrlInBrowser,
                                onOpenMiniBrowser = viewModel::openMiniBrowser,
                                onOpenWhatsappTab = { viewModel.selectTab(AppTab.WHATSAPP) },
                                onOpenDownloadsTab = { viewModel.selectTab(AppTab.DOWNLOADS) },
                                onPlayMedia = { item -> viewModel.openPlayer(item) },
                                onToggleTheme = { viewModel.toggleDarkTheme(!darkTheme) },
                                onSelectThemeStyle = viewModel::selectThemeStyle,
                                onOpenThemePicker = viewModel::openThemePicker,
                            )
                        }
                        composable<BrowserRoute> {
                            BrowserScreen(
                                state = browserState,
                                bookmarks = bookmarks,
                                adBlockEnabled = adBlockEnabled,
                                blockedAdsCount = blockedAdsCount,
                                desktopMode = desktopMode,
                                loadTrigger = viewModel.browserLoadTrigger,
                                onNavigationStarted = viewModel::onBrowserNavigationStarted,
                                onProgressChanged = viewModel::onBrowserProgressChanged,
                                onMediaSniffed = viewModel::onMediaSniffedInBrowser,
                                onAdBlocked = viewModel::onAdBlocked,
                                onToggleAdBlock = viewModel::toggleAdBlock,
                                onToggleDesktopMode = viewModel::toggleDesktopMode,
                                onQuickDownloadUrl = { url -> viewModel.analyzeInputUrl(url, openSheet = true) },
                                onWatchFloating = { stream, sourceUrl, platform ->
                                    viewModel.playStreamUrl(stream, sourceUrl, platform, VideoPlayerMode.FLOATING)
                                },
                                onDownloadStream = viewModel::startDownload,
                                onBookmarkPage = viewModel::bookmarkCurrentPage,
                                onRemoveBookmark = viewModel::removeBookmark,
                            )
                        }
                        composable<WhatsappRoute> {
                            WhatsappStatusesScreen(
                                treeUri = whatsappTreeUri,
                                statuses = whatsappStatuses,
                                isScanning = isScanningStatuses,
                                onTreeSelected = viewModel::onWhatsappTreeSelected,
                                onRefresh = { viewModel.refreshWhatsappStatuses() },
                                onSaveStatus = viewModel::saveWhatsappStatus,
                                onPreviewStatus = { item -> viewModel.openPlayer(item) },
                            )
                        }
                        composable<DownloadsRoute> {
                            DownloadsScreen(
                                downloads = downloads,
                                selectedFilter = downloadFilter,
                                wifiOnly = wifiOnly,
                                onSelectFilter = viewModel::setDownloadFilter,
                                onToggleWifiOnly = viewModel::toggleWifiOnly,
                                onImportSrtUri = viewModel::importLocalSrtFile,
                                onPause = viewModel::pauseDownload,
                                onResume = viewModel::resumeDownload,
                                onDelete = viewModel::deleteDownload,
                                onPlay = { item -> viewModel.openPlayer(item) },
                                onClearCompleted = viewModel::clearCompletedHistory,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMiniBrowser) {
        MiniBrowserSheet(
            state = browserState,
            adBlockEnabled = adBlockEnabled,
            blockedAdsCount = blockedAdsCount,
            desktopMode = desktopMode,
            onDismiss = viewModel::closeMiniBrowser,
            onExpandToFullBrowser = viewModel::promoteMiniBrowserToFullBrowser,
            onNavigationStarted = viewModel::onBrowserNavigationStarted,
            onProgressChanged = viewModel::onBrowserProgressChanged,
            onMediaSniffed = viewModel::onMediaSniffedInBrowser,
            onAdBlocked = viewModel::onAdBlocked,
            onQuickDownloadUrl = { url -> viewModel.analyzeInputUrl(url, openSheet = true) },
            onDownloadStream = viewModel::startDownload,
            onWatchFloating = { stream, sourceUrl, platform ->
                viewModel.playStreamUrl(stream, sourceUrl, platform, VideoPlayerMode.FLOATING)
            },
        )
    }

    if (showThemeSheet) {
        ThemeSelectorSheet(
            currentStyle = themeStyle,
            darkTheme = darkTheme,
            onSelectStyle = viewModel::selectThemeStyle,
            onToggleDarkTheme = viewModel::toggleDarkTheme,
            onDismiss = viewModel::closeThemePicker,
        )
    }

    if (showShareSheet) {
        LinkAnalysisSheet(
            state = analysisState,
            onDismiss = viewModel::dismissShareSheet,
            onDownloadStream = viewModel::startDownload,
            onOpenInBrowser = viewModel::openUrlInBrowser,
            onWatchFloating = { stream, sourceUrl, platform ->
                viewModel.playStreamUrl(stream, sourceUrl, platform, VideoPlayerMode.FLOATING)
            },
        )
    }
}

@Composable
private fun NavTabIcon(
    item: NavItemSpec,
    selected: Boolean,
    activeDownloadCount: Int,
) {
    val icon = if (selected) item.selectedIcon else item.unselectedIcon
    if (item.tab == AppTab.DOWNLOADS && activeDownloadCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text("$activeDownloadCount")
                }
            },
        ) {
            Icon(icon, contentDescription = item.label)
        }
    } else {
        Icon(icon, contentDescription = item.label)
    }
}
