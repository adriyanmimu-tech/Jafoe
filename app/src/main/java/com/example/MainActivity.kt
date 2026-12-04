package com.example

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.CinePulseDatabase
import com.example.data.local.DownloadStatus
import com.example.data.local.LocalLibraryRepository
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VideoDownloadManager
import com.example.data.local.sanitizeLocalDocId
import com.example.data.model.MediaItem
import com.example.data.remote.CinePulseApiClient
import com.example.data.remote.MovieBoxDirectClient
import com.example.data.remote.RemoteConfigRepository
import com.example.ui.components.CineNovaLaunchSplash
import com.example.ui.components.CinedorNavDestination
import com.example.ui.components.CinedorPremium3DNavBar
import com.example.ui.components.MaintenanceOverlayScreen
import com.example.ui.components.RemoteUpdateDialog
import com.example.ui.components.SecretControlBottomSheet
import com.example.ui.screens.DetailPlayerScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryProfileScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.theme.CinePulseTheme
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaPeach
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.CinePulseViewModel
import com.example.ui.viewmodel.UiState
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private var isInPipModeState by mutableStateOf(false)
    private var canAutoEnterPip: Boolean = false

    companion object {
        @Volatile
        private var sharedImageLoader: ImageLoader? = null

        private fun getOrCreateImageLoader(context: android.content.Context): ImageLoader {
            sharedImageLoader?.let { return it }
            return synchronized(this) {
                sharedImageLoader?.let { return@synchronized it }
                val appCtx = context.applicationContext
                val imageOkHttp = OkHttpClient.Builder()
                    .dispatcher(
                        Dispatcher().apply {
                            maxRequests = 96
                            maxRequestsPerHost = 32
                        }
                    )
                    .connectionPool(ConnectionPool(32, 5, TimeUnit.MINUTES))
                    .dns(MovieBoxDirectClient.TENGINE_CDN_DNS)
                    .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
                    .connectTimeout(4, TimeUnit.SECONDS)
                    .readTimeout(8, TimeUnit.SECONDS)
                    .retryOnConnectionFailure(true)
                    .addInterceptor { chain ->
                        val orig = chain.request()
                        val host = orig.url.host.lowercase()
                        val req = orig.newBuilder()
                            .header("User-Agent", MovieBoxDirectClient.CHROME_USER_AGENT)
                            .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                        val isMovieBoxImageHost = host.contains("aoneroom") ||
                            host.contains("hakunaymatata") ||
                            host.contains("pbcdn") ||
                            host.contains("pacdn") ||
                            host.contains("moviebox") ||
                            host.contains("movie-box")
                        if (isMovieBoxImageHost) {
                            req.header("Referer", MovieBoxDirectClient.DEFAULT_REFERER)
                        } else if (host.contains("movielinkbd")) {
                            req.header("Referer", "https://${orig.url.host}/")
                        }
                        if (host.contains("inepulse-edge.siamvai9474737.workers.dev")) {
                            val activeKey = CinePulseApiClient.currentActiveApiKey
                            if (activeKey.isNotBlank()) {
                                req.header("x-api-key", activeKey)
                            }
                        }
                        chain.proceed(req.build())
                    }
                    .build()

                ImageLoader.Builder(appCtx)
                    .okHttpClient(imageOkHttp)
                    .allowRgb565(true)
                    .allowHardware(true)
                    .memoryCache {
                        MemoryCache.Builder(appCtx)
                            .maxSizePercent(0.32)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(appCtx.cacheDir.resolve("cinedor_image_cache"))
                            .maxSizeBytes(220L * 1024L * 1024L)
                            .build()
                    }
                    .respectCacheHeaders(false)
                    .crossfade(70)
                    .build()
                    .also { sharedImageLoader = it }
            }
        }
    }

    fun tryEnterPipMode(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }.getOrDefault(false)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (canAutoEnterPip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isInPipModeState) {
            tryEnterPipMode()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val loader = getOrCreateImageLoader(applicationContext)
        Coil.setImageLoader(loader)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            CinePulseTheme {
                CinedorMainShell(
                    isInPipMode = isInPipModeState,
                    onCanAutoPipChanged = { canAutoEnterPip = it },
                    onEnterPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        { tryEnterPipMode() }
                    } else null
                )
            }
        }
    }
}

private enum class CinedorTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    EXPLORE(R.string.nav_explore, CinedorIcons.Explore, CinedorIcons.ExploreOutlined, "nav_explore"),
    REELS(R.string.nav_reels, CinedorIcons.PlayCircle, CinedorIcons.PlayCircleOutlined, "nav_reels"),
    DOWNLOADS(R.string.nav_downloads, CinedorIcons.DownloadForOffline, CinedorIcons.DownloadForOfflineOutlined, "nav_downloads"),
    ME(R.string.nav_me, Icons.Rounded.Person, Icons.Outlined.Person, "nav_me")
}

@Composable
fun CinedorMainShell(
    isInPipMode: Boolean = false,
    onCanAutoPipChanged: (Boolean) -> Unit = {},
    onEnterPip: (() -> Unit)? = null
) {
    val viewModel: CinePulseViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = CinePulseDatabase.getInstance(app)
                val libraryRepo = LocalLibraryRepository(db.libraryDao())
                CinePulseViewModel(
                    apiClient = CinePulseApiClient(cacheDir = app.cacheDir),
                    libraryRepository = libraryRepo,
                    preferencesRepository = UserPreferencesRepository(app),
                    downloadManager = VideoDownloadManager(app, libraryRepo),
                    remoteConfigRepository = RemoteConfigRepository()
                )
            }
        }
    )

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val exploreState by viewModel.exploreState.collectAsStateWithLifecycle()
    val reelsState by viewModel.reelsState.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val watchlistState by viewModel.watchlistState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val remindersState by viewModel.remindersState.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadsState.collectAsStateWithLifecycle()
    val apiStatus by viewModel.apiStatus.collectAsStateWithLifecycle()
    val isDualSiteActive by viewModel.isDualSiteActive.collectAsStateWithLifecycle()
    val staffState by viewModel.staffState.collectAsStateWithLifecycle()
    val remoteConfigState by viewModel.remoteConfigState.collectAsStateWithLifecycle()

    val watchlist = (watchlistState as? UiState.Success)?.data.orEmpty()
    val watchlistIds = remember(watchlist) {
        watchlist.map { it.contentId }.toSet() + watchlist.map { it.id }.toSet()
    }
    val history = (historyState as? UiState.Success)?.data.orEmpty()
    val reminders = (remindersState as? UiState.Success)?.data.orEmpty()
    val activeDownloadCount = remember(downloads) { downloads.count { it.isActive } }
    val readyOfflineCount = remember(downloads) { downloads.count { it.status == DownloadStatus.COMPLETED } }
    val liveRecommendations = remember(homeState.feedState) {
        val feed = (homeState.feedState as? UiState.Success)?.data
        if (feed == null) {
            emptyList()
        } else {
            (feed.trendingItems + feed.sections.flatMap { it.items })
                .distinctBy { "${it.source.lowercase()}:${it.id}" }
                .take(12)
        }
    }

    val shortsThumbUrl = remember(reelsState.reelsState, homeState.feedState) {
        val reelThumb = (reelsState.reelsState as? UiState.Success)?.data?.firstOrNull()?.posterUrl
        val homeThumb = (homeState.feedState as? UiState.Success)?.data?.banners?.firstOrNull()?.posterUrl
            ?: (homeState.feedState as? UiState.Success)?.data?.trendingItems?.firstOrNull()?.posterUrl
        reelThumb?.ifBlank { null } ?: homeThumb
    }

    var currentTab by rememberSaveable { mutableStateOf(CinedorTab.HOME) }
    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }
    var isShortsFullScreen by remember { mutableStateOf(false) }
    var showSecretControl by remember { mutableStateOf(false) }
    var bypassMaintenanceForOffline by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val selectedDetail = detailState.selectedItem
    LaunchedEffect(selectedDetail, detailState.selectedStream) {
        onCanAutoPipChanged(selectedDetail != null && detailState.selectedStream != null)
    }

    if (selectedDetail != null) {
        val detailDocId = sanitizeLocalDocId(selectedDetail.id, selectedDetail.title)
        val inWatchlist = watchlist.any { it.id == detailDocId || it.contentId == selectedDetail.id }

        Scaffold(
            containerColor = ObsidianBackground,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            val subtitleContext = androidx.compose.ui.platform.LocalContext.current
            Box(modifier = Modifier.padding(innerPadding)) {
                DetailPlayerScreen(
                    state = detailState,
                    isInWatchlist = inWatchlist,
                    downloads = downloads,
                    staffState = staffState,
                    subtitleScale = preferences.subtitleScale,
                    autoPlayNextEpisode = preferences.autoPlayNextEpisode,
                    isInPipMode = isInPipMode,
                    onEnterPip = onEnterPip,
                    onBack = { viewModel.closeDetail() },
                    onToggleWatchlist = { viewModel.toggleWatchlist(it) },
                    onSelectEpisode = { se, ep -> viewModel.selectEpisode(se, ep) },
                    onSelectStream = { viewModel.selectStreamOption(it) },
                    onSelectCaption = { viewModel.selectCaptionTrack(it) },
                    onAddSubtitleFile = { uri, name, tr ->
                        viewModel.addCustomSubtitleFile(subtitleContext, uri, name, tr)
                    },
                    onAddSubtitleUrl = { url, label, tr ->
                        viewModel.addCustomSubtitleUrl(subtitleContext, url, label, tr)
                    },
                    onAddSubtitleText = { rawText, label, tr ->
                        viewModel.addCustomSubtitleText(subtitleContext, rawText, label, tr)
                    },
                    onTranslateCaptionToBangla = { track ->
                        viewModel.translateCaptionToBangla(subtitleContext, track)
                    },
                    onTranslateMovieToBangla = {
                        viewModel.translateBestAvailableToBangla(subtitleContext)
                    },
                    onSelectDub = { viewModel.switchDubLanguage(it) },
                    onDownloadStream = { viewModel.startOfflineDownload(it) },
                    onPlayOffline = { viewModel.openOfflineDownload(it) },
                    onViewDownloads = {
                        viewModel.closeDetail()
                        currentTab = CinedorTab.DOWNLOADS
                    },
                    onRetryStream = { viewModel.refreshCurrentStream() },
                    onRetryDetail = { viewModel.openMediaDetail(selectedDetail) },
                    onOpenRelated = { viewModel.openMediaDetail(it) },
                    onOpenStaff = { viewModel.openStaff(it) },
                    onCloseStaff = { viewModel.closeStaff() },
                    onProgressUpdate = { pos, dur, force -> viewModel.onPlaybackProgress(pos, dur, force) },
                    onStreamExhausted = { failed, httpCode -> viewModel.fallbackToNextStream(failed, httpCode) }
                )
            }
        }
        return
    }

    // Return cleanly to Home tab on system Back when on Explore/Shorts/Vault/Me
    BackHandler(enabled = currentTab != CinedorTab.HOME && !(currentTab == CinedorTab.REELS && isShortsFullScreen)) {
        currentTab = CinedorTab.HOME
    }

    val remoteConfig = remoteConfigState.config
    if (remoteConfig.maintenanceMode && !bypassMaintenanceForOffline) {
        MaintenanceOverlayScreen(
            config = remoteConfig,
            isRefreshing = remoteConfigState.isLoading,
            readyOfflineCount = readyOfflineCount,
            onRetry = { viewModel.refreshRemoteConfig(showToast = true) },
            onOpenOfflineDownloads = {
                bypassMaintenanceForOffline = true
                currentTab = CinedorTab.DOWNLOADS
            },
            onOpenSecretControl = { showSecretControl = true }
        )
        if (showSecretControl) {
            SecretControlBottomSheet(
                preferences = preferences,
                remoteState = remoteConfigState,
                apiStatus = apiStatus,
                isDualSiteActive = isDualSiteActive,
                onDismiss = { showSecretControl = false },
                onSyncRemoteConfig = { viewModel.refreshRemoteConfig(showToast = true) },
                onUpdateRemoteConfigUrl = { viewModel.updateRemoteConfigUrl(it) },
                onUpdateSource = { viewModel.updateSource(it) },
                onFollowRemoteSource = { viewModel.followRemoteSource() },
                onUpdateApiKey = { viewModel.updateCustomApiKey(it) },
                onPingEngine = { viewModel.checkApiStatus() }
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBackground,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (useNavRail) 12.dp else 92.dp)
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = ObsidianSurface,
                            contentColor = TextPrimary
                        ) {
                            CinedorTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val tabLabel = stringResource(tab.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tabLabel
                                        )
                                    },
                                    label = { Text(tabLabel) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = CinemaPeach,
                                        selectedTextColor = TextPrimary,
                                        indicatorColor = ObsidianCard,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(220)) +
                                    slideInVertically(animationSpec = tween(220)) { it / 28 })
                                    .togetherWith(fadeOut(animationSpec = tween(150)))
                            },
                            label = "MainTabTransition"
                        ) { activeTab ->
                            when (activeTab) {
                                CinedorTab.HOME -> HomeScreen(
                                homeState = homeState,
                                preferences = preferences,
                                watchlist = watchlist,
                                history = history,
                                reminders = reminders,
                                onSelectTab = { viewModel.selectHomeTab(it) },
                                onCycleSource = { viewModel.updateSource(it) },
                                onOpenSearch = { currentTab = CinedorTab.EXPLORE },
                                onOpenMedia = { viewModel.openMediaDetail(it) },
                                onResumeHistory = { entry ->
                                    viewModel.openMediaDetail(
                                        item = entry.toMediaItem(),
                                        initialSeason = entry.season.coerceAtLeast(1),
                                        initialEpisode = entry.episode.coerceAtLeast(1),
                                        resumeMs = entry.positionMs,
                                        explicitEpisodeSelection = true
                                    )
                                },
                                onToggleWatchlist = { viewModel.toggleWatchlist(it) },
                                onToggleReminder = { viewModel.toggleReminder(it) },
                                onSportsClick = { match -> viewModel.openSportsMatch(match) },
                                onRetry = { viewModel.loadHome(forceRefresh = true) },
                                onSelectSportsLeague = { viewModel.selectSportsLeague(it) },
                                onSelectMovieSubTab = { viewModel.selectMovieSubTab(it) },
                                onSelectSeriesSubTab = { viewModel.selectSeriesSubTab(it) },
                                onOpenSection = { title, path, items ->
                                    viewModel.openExploreSection(title, path, items)
                                    currentTab = CinedorTab.EXPLORE
                                },
                                activeNoticeConfig = remoteConfig.takeIf {
                                    it.hasActiveNotice && !remoteConfigState.noticeDismissed
                                },
                                onDismissNotice = { viewModel.dismissRemoteNotice() }
                            )

                            CinedorTab.EXPLORE -> ExploreScreen(
                                state = exploreState,
                                recentSearches = preferences.recentSearches,
                                onQueryChanged = { viewModel.onSearchQueryChanged(it) },
                                onExecuteSearch = { viewModel.executeSearch(it) },
                                onClearRecentSearches = { viewModel.clearRecentSearches() },
                                onResetSearchHub = { viewModel.resetExploreToHub() },
                                onBackToHome = { currentTab = CinedorTab.HOME },
                                onSelectPlatform = { key, label -> viewModel.selectPlatform(key, label) },
                                onSelectCategoryChip = { viewModel.selectExploreCategoryChip(it) },
                                onSelectCategoryGroup = { viewModel.selectExploreCategoryGroup(it) },
                                onSelectResultSourceFilter = { viewModel.setExploreResultSourceFilter(it) },
                                onUpdateFilter = { cat, genre, yr -> viewModel.updateFilter(cat, genre, yr) },
                                onLoadMore = { viewModel.loadFilteredCatalog(reset = false) },
                                onOpenMedia = { viewModel.openMediaDetail(it) },
                                onRetry = { viewModel.loadFilteredCatalog(reset = true) }
                            )

                            CinedorTab.REELS -> ReelsScreen(
                                state = reelsState,
                                trendingFallback = liveRecommendations,
                                watchlistIds = watchlistIds,
                                onEnsureLoaded = { viewModel.ensureReelsLoaded() },
                                onLoadMore = { viewModel.loadReels(reset = false) },
                                onOpenFullMedia = { viewModel.openMediaDetail(it) },
                                onToggleWatchlist = { viewModel.toggleWatchlist(it) },
                                onRetry = { viewModel.loadReels(reset = true) },
                                onFullScreenPlayerChanged = { isShortsFullScreen = it }
                            )

                            CinedorTab.DOWNLOADS -> DownloadsScreen(
                                downloads = downloads,
                                availableStorageBytes = remember(downloads.size) {
                                    viewModel.getAvailableStorageBytes()
                                },
                                forYouRecommendations = liveRecommendations,
                                onPlayOffline = { viewModel.openOfflineDownload(it) },
                                onPauseDownload = { viewModel.pauseOfflineDownload(it) },
                                onRetryDownload = { viewModel.retryOfflineDownload(it) },
                                onDeleteDownload = { viewModel.deleteOfflineDownload(it) },
                                onClearAllDownloads = { viewModel.clearAllDownloads() },
                                onExploreClick = { currentTab = CinedorTab.EXPLORE },
                                onOpenMedia = { viewModel.openMediaDetail(it) }
                            )

                            CinedorTab.ME -> LibraryProfileScreen(
                                preferences = preferences,
                                watchlist = watchlist,
                                history = history,
                                reminders = reminders,
                                downloads = downloads,
                                onOpenMedia = { viewModel.openMediaDetail(it) },
                                onOpenDownloadsTab = { currentTab = CinedorTab.DOWNLOADS },
                                onResumeHistory = { entry ->
                                    viewModel.openMediaDetail(
                                        item = entry.toMediaItem(),
                                        initialSeason = entry.season.coerceAtLeast(1),
                                        initialEpisode = entry.episode.coerceAtLeast(1),
                                        resumeMs = entry.positionMs,
                                        explicitEpisodeSelection = true
                                    )
                                },
                                onRemoveHistory = { viewModel.removeHistoryItem(it) },
                                onClearHistory = { viewModel.clearAllHistory() },
                                onRemoveReminder = { rem ->
                                    viewModel.toggleReminder(
                                        MediaItem(
                                            id = rem.contentId,
                                            title = rem.title,
                                            posterUrl = rem.posterUrl,
                                            releaseDate = rem.releaseDate
                                        )
                                    )
                                },
                                onUpdateLanguage = { viewModel.updateLanguage(it) },
                                onUpdateSafeMode = { viewModel.updateSafeMode(it) },
                                onUpdatePreferredQuality = { viewModel.updatePreferredQuality(it) },
                                onUpdateWifiOnlyDownloads = { viewModel.updateWifiOnlyDownloads(it) },
                                onUpdateAutoPlayNext = { viewModel.updateAutoPlayNextEpisode(it) },
                                onUpdateSubtitleScale = { viewModel.updateSubtitleScale(it) },
                                supportLabel = remoteConfig.supportLabel,
                                supportUrl = remoteConfig.supportUrl,
                                isCheckingUpdate = remoteConfigState.isLoading,
                                hasUpdateAvailable = remoteConfig.hasUpdateAvailable,
                                onCheckForUpdates = { viewModel.checkForAppUpdates() },
                                onOpenSecretControl = { showSecretControl = true }
                            )
                            }
                        }
                    }
                }

                if (!useNavRail && !(currentTab == CinedorTab.REELS && isShortsFullScreen)) {
                    val activeDestination = when (currentTab) {
                        CinedorTab.HOME -> CinedorNavDestination.HOME
                        CinedorTab.EXPLORE -> CinedorNavDestination.EXPLORE
                        CinedorTab.REELS -> CinedorNavDestination.REELS
                        CinedorTab.DOWNLOADS -> CinedorNavDestination.DOWNLOADS
                        CinedorTab.ME -> CinedorNavDestination.ME
                    }
                    CinedorPremium3DNavBar(
                        currentDestination = activeDestination,
                        shortsThumbUrl = shortsThumbUrl,
                        activeDownloadCount = activeDownloadCount,
                        onSelectDestination = { dest ->
                            currentTab = when (dest) {
                                CinedorNavDestination.HOME -> CinedorTab.HOME
                                CinedorNavDestination.EXPLORE -> CinedorTab.EXPLORE
                                CinedorNavDestination.REELS -> CinedorTab.REELS
                                CinedorNavDestination.DOWNLOADS -> CinedorTab.DOWNLOADS
                                CinedorNavDestination.ME -> CinedorTab.ME
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        if (showLaunchSplash && !isInPipMode) {
            CineNovaLaunchSplash(
                onFinished = { showLaunchSplash = false }
            )
        }
    }

    if (remoteConfig.hasUpdateAvailable && (remoteConfig.forceUpdate || !remoteConfigState.updateDismissed)) {
        RemoteUpdateDialog(
            config = remoteConfig,
            onDismiss = { viewModel.dismissUpdateDialog() }
        )
    }

    if (showSecretControl) {
        SecretControlBottomSheet(
            preferences = preferences,
            remoteState = remoteConfigState,
            apiStatus = apiStatus,
            isDualSiteActive = isDualSiteActive,
            onDismiss = { showSecretControl = false },
            onSyncRemoteConfig = { viewModel.refreshRemoteConfig(showToast = true) },
            onUpdateRemoteConfigUrl = { viewModel.updateRemoteConfigUrl(it) },
            onUpdateSource = { viewModel.updateSource(it) },
            onFollowRemoteSource = { viewModel.followRemoteSource() },
            onUpdateApiKey = { viewModel.updateCustomApiKey(it) },
            onPingEngine = { viewModel.checkApiStatus() }
        )
    }
}
