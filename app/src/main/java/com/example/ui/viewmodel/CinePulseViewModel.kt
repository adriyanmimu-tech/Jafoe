package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.local.DownloadedMediaItem
import com.example.data.local.LocalLibraryRepository
import com.example.data.local.UpcomingReminder
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VideoDownloadManager
import com.example.data.local.WatchHistoryItem
import com.example.data.local.WatchlistItem
import com.example.data.local.sanitizeLocalDocId
import com.example.data.model.ApiStatusInfo
import com.example.data.model.CaptionTrack
import com.example.data.model.CastMember
import com.example.data.model.CategoryChip
import com.example.data.model.ContentLanguage
import com.example.data.model.ContentSource
import com.example.data.model.DubOption
import com.example.data.model.FilterOptions
import com.example.data.model.MediaCategoryType
import com.example.data.model.MediaDetail
import com.example.data.model.MediaItem
import com.example.data.model.SportsMatch
import com.example.data.model.StaffDetail
import com.example.data.model.StreamOption
import com.example.data.remote.BanglaSubtitleEngine
import com.example.data.remote.CinePulseApiClient
import com.example.data.remote.CinePulseApiException
import com.example.data.remote.MovieBoxDirectClient
import com.example.data.remote.RemoteConfigRepository
import com.example.data.remote.YouTubeFeedClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

class CinePulseViewModel(
    private val apiClient: CinePulseApiClient,
    private val libraryRepository: LocalLibraryRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val downloadManager: VideoDownloadManager,
    private val remoteConfigRepository: RemoteConfigRepository = RemoteConfigRepository()
) : ViewModel() {

    private val _isDualSiteActive = MutableStateFlow(true)
    val isDualSiteActive: StateFlow<Boolean> = _isDualSiteActive.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val watchlistState: StateFlow<UiState<List<WatchlistItem>>> = libraryRepository.observeWatchlist()
        .map<List<WatchlistItem>, UiState<List<WatchlistItem>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing watchlist", error)
            emit(UiState.Error(error.message ?: "Failed to load watchlist"))
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    val historyState: StateFlow<UiState<List<WatchHistoryItem>>> = libraryRepository.observeHistory()
        .map<List<WatchHistoryItem>, UiState<List<WatchHistoryItem>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing watch history", error)
            emit(UiState.Error(error.message ?: "Failed to load history"))
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    val remindersState: StateFlow<UiState<List<UpcomingReminder>>> = libraryRepository.observeReminders()
        .map<List<UpcomingReminder>, UiState<List<UpcomingReminder>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing reminders", error)
            emit(UiState.Error(error.message ?: "Failed to load reminders"))
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    val downloadsState: StateFlow<List<DownloadedMediaItem>> = libraryRepository.observeDownloads()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing downloads", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun getAvailableStorageBytes(): Long = downloadManager.getAvailableDeviceBytes()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _exploreState = MutableStateFlow(ExploreUiState())
    val exploreState: StateFlow<ExploreUiState> = _exploreState.asStateFlow()

    private val _reelsState = MutableStateFlow(ReelsUiState())
    val reelsState: StateFlow<ReelsUiState> = _reelsState.asStateFlow()

    private val _detailState = MutableStateFlow(DetailUiState())
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

    private val _apiStatus = MutableStateFlow<ApiStatusInfo?>(null)
    val apiStatus: StateFlow<ApiStatusInfo?> = _apiStatus.asStateFlow()

    private val _staffState = MutableStateFlow<UiState<StaffDetail>?>(null)
    val staffState: StateFlow<UiState<StaffDetail>?> = _staffState.asStateFlow()

    private val _toastChannel = Channel<String>(Channel.BUFFERED)
    val toastEvents: Flow<String> = _toastChannel.receiveAsFlow()

    private val _remoteConfigState = MutableStateFlow(RemoteConfigUiState())
    val remoteConfigState: StateFlow<RemoteConfigUiState> = _remoteConfigState.asStateFlow()

    private var homeJob: Job? = null
    private var homeTabJob: Job? = null
    private var movieSubTabJob: Job? = null
    private var seriesSubTabJob: Job? = null
    private var exploreMetaJob: Job? = null
    private var exploreCatalogJob: Job? = null
    private var reelsJob: Job? = null
    private var remoteConfigJob: Job? = null
    private var suggestJob: Job? = null
    private var detailJob: Job? = null
    private var streamJob: Job? = null
    private var captionResolveJob: Job? = null
    private var staffJob: Job? = null
    private var userDisabledCaptionForSession: Boolean = false
    private var lastSavedProgressMs: Long = -1L

    init {
        viewModelScope.launch {
            var initialized = false
            preferencesRepository.preferencesFlow.collect { prefs ->
                apiClient.updateRuntimeApiKey(prefs.customApiKey)
                _isDualSiteActive.value = prefs.source == ContentSource.ALL || apiClient.isApiKeyConfigured
                if (!initialized) {
                    initialized = true
                    refreshRemoteConfig(showToast = false, prefsOverride = prefs)
                    loadHome(forceRefresh = false, prefsOverride = prefs)
                    launch {
                        // Let Home hero & first visible posters warm up before fetching Explore charts
                        delay(1100)
                        loadExploreMetadata(prefsOverride = prefs)
                    }
                }
            }
        }
    }

    private fun emitToast(message: String) {
        if (message.isNotBlank()) {
            _toastChannel.trySend(message)
        }
    }

    fun refreshRemoteConfig(
        showToast: Boolean = false,
        prefsOverride: UserPreferences? = null
    ) {
        remoteConfigJob?.cancel()
        remoteConfigJob = viewModelScope.launch {
            val prefs = prefsOverride ?: preferences.value
            _remoteConfigState.update { it.copy(isLoading = true) }
            val result = remoteConfigRepository.fetchConfig(prefs.remoteConfigUrl)
            _remoteConfigState.update { prev ->
                val noticeChanged = prev.config.noticeMessage != result.config.noticeMessage ||
                    prev.config.noticeTitle != result.config.noticeTitle
                prev.copy(
                    config = if (result.isLiveSuccess) result.config else prev.config,
                    isLoading = false,
                    isLiveSynced = result.isLiveSuccess,
                    lastSyncedAtMs = if (result.isLiveSuccess) result.fetchedAtMs else prev.lastSyncedAtMs,
                    activeUrl = result.resolvedUrl,
                    lastError = result.errorMessage,
                    noticeDismissed = if (noticeChanged) false else prev.noticeDismissed
                )
            }
            if (result.isLiveSuccess && result.config.defaultSource.isNotBlank() && !prefs.hasLocalSourceOverride) {
                val targetSource = ContentSource.fromApi(result.config.defaultSource)
                if (targetSource != prefs.source) {
                    preferencesRepository.setSource(targetSource, markLocalOverride = false)
                    val updated = prefs.copy(source = targetSource, hasLocalSourceOverride = false)
                    loadHome(forceRefresh = true, prefsOverride = updated)
                    loadFilteredCatalog(reset = true, prefsOverride = updated)
                }
            }
            if (showToast) {
                emitToast(
                    if (result.isLiveSuccess) {
                        "Remote config synced"
                    } else {
                        "Remote config offline (${result.errorMessage ?: "using defaults"})"
                    }
                )
            }
        }
    }

    fun updateRemoteConfigUrl(rawUrl: String) {
        viewModelScope.launch {
            val trimmed = rawUrl.trim()
            if (trimmed.isNotBlank() && !trimmed.startsWith("https://", ignoreCase = true)) {
                emitToast("Remote config URL must start with https://")
                return@launch
            }
            preferencesRepository.setRemoteConfigUrl(trimmed)
            refreshRemoteConfig(
                showToast = true,
                prefsOverride = preferences.value.copy(remoteConfigUrl = trimmed)
            )
        }
    }

    fun followRemoteSource() {
        viewModelScope.launch {
            preferencesRepository.clearLocalSourceOverride()
            val remoteSrc = _remoteConfigState.value.config.defaultSource
            if (remoteSrc.isNotBlank()) {
                val target = ContentSource.fromApi(remoteSrc)
                preferencesRepository.setSource(target, markLocalOverride = false)
                val updated = preferences.value.copy(source = target, hasLocalSourceOverride = false)
                loadHome(forceRefresh = true, prefsOverride = updated)
                loadFilteredCatalog(reset = true, prefsOverride = updated)
            }
            emitToast("Following remote default source")
        }
    }

    fun dismissRemoteNotice() {
        _remoteConfigState.update { it.copy(noticeDismissed = true) }
    }

    fun dismissUpdateDialog() {
        _remoteConfigState.update { it.copy(updateDismissed = true) }
    }

    fun checkForAppUpdates() {
        remoteConfigJob?.cancel()
        remoteConfigJob = viewModelScope.launch {
            _remoteConfigState.update { it.copy(isLoading = true) }
            val result = remoteConfigRepository.fetchConfig(preferences.value.remoteConfigUrl)
            _remoteConfigState.update { prev ->
                val nextConfig = if (result.isLiveSuccess) result.config else prev.config
                val noticeChanged = prev.config.noticeMessage != result.config.noticeMessage ||
                    prev.config.noticeTitle != result.config.noticeTitle
                prev.copy(
                    config = nextConfig,
                    isLoading = false,
                    isLiveSynced = result.isLiveSuccess,
                    lastSyncedAtMs = if (result.isLiveSuccess) result.fetchedAtMs else prev.lastSyncedAtMs,
                    activeUrl = result.resolvedUrl,
                    lastError = result.errorMessage,
                    noticeDismissed = if (noticeChanged) false else prev.noticeDismissed,
                    updateDismissed = if (result.isLiveSuccess && result.config.hasUpdateAvailable) false else prev.updateDismissed
                )
            }
            emitToast(
                when {
                    !result.isLiveSuccess -> "Couldn't check for updates (${result.errorMessage ?: "Network error"})"
                    result.config.hasUpdateAvailable -> "New update v${result.config.latestVersionName} available!"
                    else -> "CineNova v${BuildConfig.VERSION_NAME} is up to date"
                }
            )
        }
    }

    fun updateCustomApiKey(key: String) {
        viewModelScope.launch {
            val cleaned = key.trim()
            preferencesRepository.setCustomApiKey(cleaned)
            apiClient.updateRuntimeApiKey(cleaned)
            val updated = preferences.value.copy(customApiKey = cleaned)
            val active = apiClient.isApiKeyConfigured
            _isDualSiteActive.value = updated.source == ContentSource.ALL || active
            emitToast(
                if (active) "Cloud + Multi-Server Direct active" else "Multi-Server Direct active"
            )
            loadHome(forceRefresh = true, prefsOverride = updated)
            loadExploreMetadata(prefsOverride = updated)
            loadFilteredCatalog(reset = true, prefsOverride = updated)
            checkApiStatus()
        }
    }

    fun updateSource(source: ContentSource) {
        viewModelScope.launch {
            preferencesRepository.setSource(source)
            val updated = preferences.value.copy(source = source, hasLocalSourceOverride = true)
            _isDualSiteActive.value = source == ContentSource.ALL || apiClient.isApiKeyConfigured
            emitToast(
                when (source) {
                    ContentSource.ALL -> "Catalog: All Servers"
                    ContentSource.MOVIEBOX -> "Catalog: Server 1"
                    ContentSource.MOVIELINKBD -> "Catalog: Server 2"
                }
            )
            loadHome(forceRefresh = true, prefsOverride = updated)
            loadExploreMetadata(prefsOverride = updated)
            val curTab = _homeState.value.selectedTab
            if (curTab in setOf("Movies", "Series", "Anime", "Dramas")) {
                selectHomeTab(curTab, prefsOverride = updated)
            }
        }
    }

    fun updateLanguage(language: ContentLanguage) {
        viewModelScope.launch {
            preferencesRepository.setLanguage(language)
            val updated = preferences.value.copy(language = language)
            emitToast("Content language: ${language.label}")
            loadHome(forceRefresh = true, prefsOverride = updated)
            loadExploreMetadata(prefsOverride = updated)
            val curTab = _homeState.value.selectedTab
            if (curTab in setOf("Movies", "Series", "Anime", "Dramas")) {
                selectHomeTab(curTab, prefsOverride = updated)
            }
        }
    }

    fun updateSafeMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSafeMode(enabled)
            val updated = preferences.value.copy(safeMode = enabled)
            loadHome(forceRefresh = true, prefsOverride = updated)
            loadExploreMetadata(prefsOverride = updated)
            loadFilteredCatalog(reset = true, prefsOverride = updated)
        }
    }

    fun updatePreferredQuality(quality: String) {
        viewModelScope.launch {
            preferencesRepository.setPreferredQuality(quality)
            emitToast("Default quality: $quality")
        }
    }

    fun updateWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setWifiOnlyDownloads(enabled)
        }
    }

    fun updateAutoPlayNextEpisode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoPlayNextEpisode(enabled)
        }
    }

    fun updateSubtitleScale(scale: Float) {
        viewModelScope.launch {
            preferencesRepository.setSubtitleScale(scale)
        }
    }

    fun loadHome(
        forceRefresh: Boolean = false,
        prefsOverride: UserPreferences? = null
    ) {
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            val prefs = prefsOverride ?: preferences.value
            val cachedFeed = if (!forceRefresh) {
                runCatching { apiClient.getCachedHome(prefs.source, prefs.language, prefs.safeMode) }.getOrNull()
            } else {
                null
            }
            if (cachedFeed != null) {
                _homeState.update {
                    it.copy(
                        feedState = UiState.Success(cachedFeed),
                        subTabMovies = emptyList(),
                        subTabSeries = emptyList()
                    )
                }
            } else {
                _homeState.update {
                    it.copy(
                        feedState = UiState.Loading,
                        subTabMovies = emptyList(),
                        subTabSeries = emptyList()
                    )
                }
            }
            try {
                supervisorScope {
                    val updatesJob = launch {
                        val updates = runCatching { apiClient.getUpdates24h(prefs.source, prefs.safeMode) }
                            .getOrDefault(emptyList())
                        _homeState.update { it.copy(updates24h = updates) }
                    }
                    val leaguesJob = launch {
                        val leagues = runCatching { apiClient.getSportsLeagues() }.getOrDefault(emptyList())
                        if (leagues.isNotEmpty()) {
                            _homeState.update { it.copy(sportsLeagues = leagues) }
                        }
                    }
                    val feed = apiClient.getHome(prefs.source, prefs.language, prefs.safeMode, forceRefresh)
                    _homeState.update { it.copy(feedState = UiState.Success(feed)) }
                    updatesJob.join()
                    leaguesJob.join()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CinePulseApiException) {
                if (cachedFeed == null) {
                    _homeState.update {
                        it.copy(feedState = UiState.Error(e.message ?: "API error", e.isAuthMissing))
                    }
                }
            } catch (e: Exception) {
                if (cachedFeed == null) {
                    _homeState.update {
                        it.copy(feedState = UiState.Error(e.localizedMessage ?: "Failed to load home feed"))
                    }
                }
            }
        }
    }

    fun selectSportsLeague(league: String) {
        _homeState.update { it.copy(selectedSportsLeague = league) }
    }

    fun selectMovieSubTab(subTab: String) {
        movieSubTabJob?.cancel()
        _homeState.update {
            it.copy(
                selectedMovieSubTab = subTab,
                isSubTabMoviesLoading = subTab != "Cinema"
            )
        }
        if (subTab == "Cinema") {
            _homeState.update { it.copy(subTabMovies = emptyList(), isSubTabMoviesLoading = false) }
            return
        }
        movieSubTabJob = viewModelScope.launch {
            val prefs = preferences.value
            val items = runCatching {
                when (subTab) {
                    "TOP Movies" -> apiClient.getRanking(prefs.source, prefs.safeMode, prefs.language.code)
                        .ifEmpty { apiClient.filterCatalog(prefs.source, "movies", "", "", 1, prefs.safeMode, prefs.language.code) }
                    "New Bengali" -> apiClient.getCatalog("/lang/bengali", 1, prefs.source, prefs.safeMode, prefs.language.code)
                        .ifEmpty { apiClient.search("Bengali", 1, prefs.source, prefs.safeMode, "bn") }
                    "Bollywood" -> apiClient.getCatalog("/lang/hindi", 1, prefs.source, prefs.safeMode, prefs.language.code)
                        .ifEmpty { apiClient.search("Hindi", 1, prefs.source, prefs.safeMode, "hi") }
                    else -> emptyList()
                }
            }.getOrDefault(emptyList())
            if (_homeState.value.selectedMovieSubTab == subTab) {
                _homeState.update {
                    it.copy(
                        subTabMovies = items.take(15),
                        isSubTabMoviesLoading = false
                    )
                }
            }
        }
    }

    fun selectSeriesSubTab(subTab: String) {
        seriesSubTabJob?.cancel()
        _homeState.update {
            it.copy(
                selectedSeriesSubTab = subTab,
                isSubTabSeriesLoading = subTab != "Top Series"
            )
        }
        if (subTab == "Top Series") {
            _homeState.update { it.copy(subTabSeries = emptyList(), isSubTabSeriesLoading = false) }
            return
        }
        seriesSubTabJob = viewModelScope.launch {
            val prefs = preferences.value
            val items = runCatching {
                when (subTab) {
                    "Anime" -> apiClient.filterCatalog(prefs.source, "anime", "", "", 1, prefs.safeMode, prefs.language.code)
                    "Asian Drama" -> apiClient.filterCatalog(prefs.source, "drama", "", "", 1, prefs.safeMode, prefs.language.code)
                    "Indian Drama" -> apiClient.getCatalog("/lang/hindi", 1, prefs.source, prefs.safeMode, "hi")
                        .ifEmpty { apiClient.filterCatalog(prefs.source, "tv", "", "", 1, prefs.safeMode, "hi") }
                    else -> emptyList()
                }
            }.getOrDefault(emptyList())
            if (_homeState.value.selectedSeriesSubTab == subTab) {
                _homeState.update {
                    it.copy(
                        subTabSeries = items.take(15),
                        isSubTabSeriesLoading = false
                    )
                }
            }
        }
    }

    fun selectHomeTab(tab: String, prefsOverride: UserPreferences? = null) {
        homeTabJob?.cancel()
        _homeState.update { it.copy(selectedTab = tab) }
        if (tab == "All" || tab == "Live Sports" || tab == "Upcoming") {
            _homeState.update { it.copy(filteredItems = emptyList(), isCategoryLoading = false) }
            return
        }
        homeTabJob = viewModelScope.launch {
            val prefs = prefsOverride ?: preferences.value
            _homeState.update { it.copy(isCategoryLoading = true) }
            val catParam = when (tab) {
                "Movies" -> "movies"
                "Series" -> "tv"
                "Anime" -> "anime"
                "Dramas" -> "drama"
                "Natok" -> "natok"
                "Music" -> "music"
                else -> "movies"
            }
            val items = runCatching {
                apiClient.filterCatalog(
                    source = prefs.source,
                    category = catParam,
                    genre = "",
                    year = "",
                    page = 1,
                    safeMode = prefs.safeMode,
                    lang = prefs.language.code
                )
            }.getOrDefault(emptyList())
            if (_homeState.value.selectedTab == tab) {
                _homeState.update { it.copy(filteredItems = items, isCategoryLoading = false) }
            }
        }
    }

    fun openExploreSection(
        title: String,
        categoryPath: String = "",
        fallbackItems: List<MediaItem> = emptyList()
    ) {
        val cleanPath = categoryPath.trim()
        if (cleanPath.isNotBlank()) {
            val syntheticChip = CategoryChip(
                id = "section_${cleanPath.hashCode()}",
                name = title,
                path = cleanPath,
                group = "Section"
            )
            selectExploreCategoryChip(syntheticChip, fallbackItems)
            return
        }
        if (fallbackItems.isNotEmpty()) {
            exploreCatalogJob?.cancel()
            _exploreState.update {
                it.copy(
                    query = "",
                    hasSubmittedSearch = false,
                    suggestions = emptyList(),
                    selectedPlatform = null,
                    selectedCategoryChip = null,
                    customSectionActive = true,
                    resultSourceFilter = ContentSource.ALL,
                    activeCatalogTitle = title,
                    itemsState = UiState.Success(fallbackItems),
                    page = 1,
                    canLoadMore = false,
                    isLoadingMore = false
                )
            }
        } else {
            resetExploreToHub()
        }
    }

    fun selectExploreCategoryGroup(group: String) {
        _exploreState.update { it.copy(selectedCategoryGroup = group) }
    }

    fun setExploreResultSourceFilter(filter: ContentSource) {
        _exploreState.update { it.copy(resultSourceFilter = filter) }
    }

    fun loadExploreMetadata(prefsOverride: UserPreferences? = null) {
        exploreMetaJob?.cancel()
        exploreMetaJob = viewModelScope.launch {
            val prefs = prefsOverride ?: preferences.value
            _exploreState.update { it.copy(isChartsLoading = true) }
            supervisorScope {
                launch {
                    val hot = runCatching { apiClient.getHotSearch(prefs.safeMode, prefs.language.code) }.getOrDefault(emptyList())
                    val cats = runCatching { apiClient.getCategories(prefs.safeMode) }.getOrDefault(emptyList())
                    val filterOpts = runCatching { apiClient.getFilterOptions(prefs.safeMode, prefs.language.code) }.getOrDefault(FilterOptions())
                    _exploreState.update {
                        it.copy(
                            hotSearches = hot,
                            categories = cats,
                            filterOptions = filterOpts
                        )
                    }
                }
                val chartJobs = mutableListOf<Job>()
                chartJobs += launch {
                    val rankedMovies = runCatching {
                        apiClient.getRanking(prefs.source, prefs.safeMode, prefs.language.code)
                    }.getOrDefault(emptyList()).ifEmpty {
                        runCatching {
                            apiClient.filterCatalog(prefs.source, "movies", "", "", 1, prefs.safeMode, prefs.language.code)
                        }.getOrDefault(emptyList())
                    }
                    _exploreState.update { cur ->
                        cur.copy(rankedCharts = cur.rankedCharts + ("movies" to rankedMovies.take(12)))
                    }
                }
                listOf("tv", "anime", "drama").forEach { catKey ->
                    chartJobs += launch {
                        val items = runCatching {
                            apiClient.filterCatalog(
                                source = prefs.source,
                                category = catKey,
                                genre = "",
                                year = "",
                                page = 1,
                                safeMode = prefs.safeMode,
                                lang = prefs.language.code
                            )
                        }.getOrDefault(emptyList())
                        _exploreState.update { cur ->
                            cur.copy(rankedCharts = cur.rankedCharts + (catKey to items.take(12)))
                        }
                    }
                }
                chartJobs.forEach { it.join() }
                _exploreState.update { it.copy(isChartsLoading = false) }
            }
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            preferencesRepository.clearRecentSearches()
        }
    }

    fun resetExploreToHub() {
        suggestJob?.cancel()
        exploreCatalogJob?.cancel()
        _exploreState.update {
            it.copy(
                query = "",
                hasSubmittedSearch = false,
                suggestions = emptyList(),
                suggestedMovies = emptyList(),
                isSuggestLoading = false,
                selectedPlatform = null,
                selectedCategoryChip = null,
                customSectionActive = false,
                resultSourceFilter = ContentSource.ALL,
                selectedGenre = "All",
                selectedYear = "All",
                activeCatalogTitle = "Discover Catalog"
            )
        }
    }

    private fun localMediaCatalogPool(): List<MediaItem> {
        val homeFeed = (_homeState.value.feedState as? UiState.Success)?.data
        val fromHome = if (homeFeed != null) {
            homeFeed.banners + homeFeed.trendingItems + homeFeed.sections.flatMap { it.items } + homeFeed.upcomingItems
        } else {
            emptyList()
        }
        val fromSubTabs = _homeState.value.subTabMovies + _homeState.value.subTabSeries
        val fromCharts = _exploreState.value.rankedCharts.values.flatten()
        val fromUpdates = _homeState.value.updates24h
        return (fromHome + fromSubTabs + fromCharts + fromUpdates)
            .filter { it.title.isNotBlank() }
            .distinctBy { "${it.source.lowercase()}:${it.id.ifBlank { it.title.lowercase() }}" }
    }

    private fun rankMediaSuggestions(items: List<MediaItem>, query: String): List<MediaItem> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        return items
            .filter { item ->
                val t = item.title.lowercase()
                t.contains(q) || (tokens.size > 1 && tokens.all { t.contains(it) })
            }
            .distinctBy { it.title.lowercase().trim() }
            .sortedWith(
                compareByDescending<MediaItem> { it.title.lowercase().startsWith(q) }
                    .thenByDescending { it.title.lowercase().contains(" $q") }
                    .thenByDescending { it.posterUrl.isNotBlank() }
                    .thenByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
            )
            .take(6)
    }

    private fun rankNameSuggestions(names: List<String>, query: String): List<String> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        return names
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sortedWith(
                compareByDescending<String> { it.lowercase().startsWith(q) }
                    .thenByDescending { it.lowercase().contains(q) }
                    .thenBy { it.length }
            )
            .take(8)
    }

    fun onSearchQueryChanged(newQuery: String) {
        val trimmed = newQuery.trim()
        suggestJob?.cancel()

        if (trimmed.isEmpty()) {
            _exploreState.update {
                it.copy(
                    query = newQuery,
                    hasSubmittedSearch = false,
                    suggestions = emptyList(),
                    suggestedMovies = emptyList(),
                    isSuggestLoading = false
                )
            }
            return
        }

        val localPool = localMediaCatalogPool()
        val localMovies = rankMediaSuggestions(localPool, trimmed)
        val localNames = rankNameSuggestions(
            (localMovies.map { it.title } +
                _exploreState.value.hotSearches.filter { it.contains(trimmed, ignoreCase = true) } +
                preferences.value.recentSearches.filter { it.contains(trimmed, ignoreCase = true) }),
            trimmed
        )

        _exploreState.update {
            it.copy(
                query = newQuery,
                hasSubmittedSearch = false,
                suggestions = localNames,
                suggestedMovies = localMovies,
                isSuggestLoading = trimmed.length >= 2
            )
        }

        if (trimmed.length < 2) return

        suggestJob = viewModelScope.launch {
            delay(180)
            val prefs = preferences.value
            val (remoteNames, remoteMovies) = supervisorScope {
                val namesDef = async {
                    withTimeoutOrNull(2200L) {
                        runCatching {
                            apiClient.suggest(trimmed, prefs.source, prefs.safeMode, prefs.language.code)
                        }.getOrDefault(emptyList())
                    }.orEmpty()
                }
                val moviesDef = async {
                    withTimeoutOrNull(2600L) {
                        runCatching {
                            apiClient.quickSuggestMovies(trimmed, prefs.safeMode, prefs.language.code)
                        }.getOrDefault(emptyList())
                    }.orEmpty()
                }
                namesDef.await() to moviesDef.await()
            }

            if (_exploreState.value.query.trim() != trimmed || _exploreState.value.hasSubmittedSearch) {
                return@launch
            }

            val mergedMovies = (remoteMovies + localMovies)
                .filter { it.title.isNotBlank() }
                .distinctBy { it.title.lowercase().trim() }
                .sortedWith(
                    compareByDescending<MediaItem> { it.title.lowercase().startsWith(trimmed.lowercase()) }
                        .thenByDescending { it.title.lowercase().contains(trimmed.lowercase()) }
                        .thenByDescending { it.posterUrl.isNotBlank() }
                )
                .take(8)

            val mergedNames = rankNameSuggestions(
                remoteNames + mergedMovies.map { it.title } + localNames,
                trimmed
            )

            _exploreState.update {
                it.copy(
                    suggestions = mergedNames,
                    suggestedMovies = mergedMovies,
                    isSuggestLoading = false
                )
            }
        }
    }

    fun executeSearch(explicitQuery: String? = null) {
        val q = (explicitQuery ?: _exploreState.value.query).trim()
        if (q.isBlank()) {
            resetExploreToHub()
            return
        }
        if (q.startsWith("http", ignoreCase = true) && YouTubeFeedClient.extractVideoId(q) != null) {
            viewModelScope.launch {
                val ytItem = runCatching { apiClient.resolveDirectYouTubeItem(q) }.getOrNull()
                if (ytItem != null) {
                    openMediaDetail(ytItem)
                } else {
                    emitToast("Unable to load YouTube video")
                }
            }
            return
        }
        if (q.startsWith("http", ignoreCase = true) && q.contains("movielinkbd", ignoreCase = true)) {
            val cleanUri = runCatching { Uri.parse(q) }.getOrNull()
            val path = cleanUri?.path.orEmpty().trim()
            val slug = path.trimEnd('/').substringAfterLast('/').ifBlank { q }
            val mediaType = when {
                path.contains("/series/", ignoreCase = true) || path.contains("/tv/", ignoreCase = true) ->
                    MediaCategoryType.SERIES
                path.contains("/anime/", ignoreCase = true) -> MediaCategoryType.ANIME
                path.contains("/drama/", ignoreCase = true) -> MediaCategoryType.DRAMA
                else -> MediaCategoryType.MOVIE
            }
            if (!apiClient.isApiKeyConfigured) {
                emitToast("Direct link requires API key in Settings")
                return
            }
            openMediaDetail(
                MediaItem(
                    id = slug,
                    title = slug.replace('-', ' ').replace('_', ' '),
                    mediaType = mediaType,
                    source = "movielinkbd",
                    detailPath = q
                )
            )
            return
        }
        suggestJob?.cancel()
        exploreCatalogJob?.cancel()
        _exploreState.update {
            it.copy(
                query = q,
                hasSubmittedSearch = true,
                suggestions = emptyList(),
                suggestedMovies = emptyList(),
                isSuggestLoading = false,
                selectedPlatform = null,
                selectedCategoryChip = null,
                customSectionActive = false,
                resultSourceFilter = ContentSource.ALL,
                activeCatalogTitle = "Results for \"$q\"",
                itemsState = UiState.Loading,
                page = 1,
                isLoadingMore = false
            )
        }
        exploreCatalogJob = viewModelScope.launch {
            preferencesRepository.addRecentSearch(q)
            val prefs = preferences.value
            try {
                val results = apiClient.search(q, 1, prefs.source, prefs.safeMode, prefs.language.code)
                _exploreState.update {
                    it.copy(
                        itemsState = UiState.Success(results),
                        canLoadMore = results.size >= 10
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CinePulseApiException) {
                _exploreState.update {
                    it.copy(itemsState = UiState.Error(e.message ?: "Search failed", e.isAuthMissing))
                }
            } catch (e: Exception) {
                _exploreState.update {
                    it.copy(itemsState = UiState.Error(e.localizedMessage ?: "Search failed"))
                }
            }
        }
    }

    fun selectPlatform(platformKey: String?, platformLabel: String) {
        suggestJob?.cancel()
        exploreCatalogJob?.cancel()
        _exploreState.update {
            it.copy(
                query = "",
                hasSubmittedSearch = false,
                suggestions = emptyList(),
                suggestedMovies = emptyList(),
                isSuggestLoading = false,
                selectedPlatform = platformKey,
                selectedCategoryChip = null,
                customSectionActive = false,
                resultSourceFilter = ContentSource.ALL,
                activeCatalogTitle = if (platformKey != null) "$platformLabel Catalog" else "Discover Catalog",
                page = 1,
                isLoadingMore = false
            )
        }
        if (platformKey == null) return

        exploreCatalogJob = viewModelScope.launch {
            val prefs = preferences.value
            _exploreState.update { it.copy(itemsState = UiState.Loading) }
            try {
                val items = apiClient.getPlatformCatalog(
                    platform = platformKey,
                    page = 1,
                    safeMode = prefs.safeMode,
                    lang = prefs.language.code,
                    source = prefs.source
                )
                _exploreState.update {
                    it.copy(itemsState = UiState.Success(items), canLoadMore = items.size >= 10)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CinePulseApiException) {
                _exploreState.update {
                    it.copy(itemsState = UiState.Error(e.message ?: "Failed to load platform", e.isAuthMissing))
                }
            } catch (e: Exception) {
                _exploreState.update {
                    it.copy(itemsState = UiState.Error(e.localizedMessage ?: "Failed to load platform"))
                }
            }
        }
    }

    fun selectExploreCategoryChip(chip: CategoryChip, fallbackItems: List<MediaItem> = emptyList()) {
        val togglingOff = _exploreState.value.selectedCategoryChip?.id == chip.id
        if (togglingOff) {
            resetExploreToHub()
            return
        }
        suggestJob?.cancel()
        exploreCatalogJob?.cancel()
        _exploreState.update {
            it.copy(
                query = "",
                hasSubmittedSearch = false,
                suggestions = emptyList(),
                suggestedMovies = emptyList(),
                isSuggestLoading = false,
                selectedPlatform = null,
                selectedCategoryChip = chip,
                customSectionActive = false,
                resultSourceFilter = ContentSource.ALL,
                activeCatalogTitle = chip.name,
                itemsState = UiState.Loading,
                page = 1,
                isLoadingMore = false
            )
        }
        exploreCatalogJob = viewModelScope.launch {
            val prefs = preferences.value
            try {
                val items = apiClient.getCatalog(chip.path, 1, prefs.source, prefs.safeMode, prefs.language.code)
                    .ifEmpty { fallbackItems }
                _exploreState.update {
                    it.copy(itemsState = UiState.Success(items), canLoadMore = items.size >= 10)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CinePulseApiException) {
                if (fallbackItems.isNotEmpty()) {
                    _exploreState.update { it.copy(itemsState = UiState.Success(fallbackItems), canLoadMore = false) }
                } else {
                    _exploreState.update {
                        it.copy(itemsState = UiState.Error(e.message ?: "Failed to load catalog", e.isAuthMissing))
                    }
                }
            } catch (e: Exception) {
                if (fallbackItems.isNotEmpty()) {
                    _exploreState.update { it.copy(itemsState = UiState.Success(fallbackItems), canLoadMore = false) }
                } else {
                    _exploreState.update {
                        it.copy(itemsState = UiState.Error(e.localizedMessage ?: "Failed to load catalog"))
                    }
                }
            }
        }
    }

    fun updateFilter(category: String? = null, genre: String? = null, year: String? = null) {
        _exploreState.update {
            it.copy(
                query = "",
                hasSubmittedSearch = false,
                selectedPlatform = null,
                selectedCategoryChip = null,
                customSectionActive = false,
                resultSourceFilter = ContentSource.ALL,
                selectedCategory = category ?: it.selectedCategory,
                selectedGenre = genre ?: it.selectedGenre,
                selectedYear = year ?: it.selectedYear,
                activeCatalogTitle = "Discover Catalog"
            )
        }
        loadFilteredCatalog(reset = true)
    }

    fun loadFilteredCatalog(
        reset: Boolean,
        prefsOverride: UserPreferences? = null
    ) {
        val preSnapshot = _exploreState.value
        if (!reset && (preSnapshot.isLoadingMore || !preSnapshot.canLoadMore)) return

        exploreCatalogJob?.cancel()
        exploreCatalogJob = viewModelScope.launch {
            if (reset) {
                _exploreState.update { it.copy(itemsState = UiState.Loading, page = 1, isLoadingMore = false) }
            } else {
                _exploreState.update { it.copy(isLoadingMore = true) }
            }

            val state = _exploreState.value
            val nextPage = if (reset) 1 else state.page + 1
            val prefs = prefsOverride ?: preferences.value

            try {
                val fetched = when {
                    state.query.isNotBlank() -> apiClient.search(state.query, nextPage, prefs.source, prefs.safeMode, prefs.language.code)
                    state.selectedPlatform != null -> apiClient.getPlatformCatalog(
                        platform = state.selectedPlatform,
                        page = nextPage,
                        safeMode = prefs.safeMode,
                        lang = prefs.language.code,
                        source = prefs.source
                    )
                    state.selectedCategoryChip != null -> apiClient.getCatalog(
                        category = state.selectedCategoryChip.path,
                        page = nextPage,
                        source = prefs.source,
                        safeMode = prefs.safeMode,
                        lang = prefs.language.code
                    )
                    else -> apiClient.filterCatalog(
                        source = prefs.source,
                        category = state.selectedCategory,
                        genre = state.selectedGenre,
                        year = state.selectedYear,
                        page = nextPage,
                        safeMode = prefs.safeMode,
                        lang = prefs.language.code
                    )
                }
                val currentList = if (reset) emptyList() else (_exploreState.value.itemsState as? UiState.Success)?.data.orEmpty()
                val merged = (currentList + fetched).distinctBy { "${it.source}:${it.id}:${it.title}" }
                _exploreState.update {
                    it.copy(
                        itemsState = UiState.Success(merged),
                        page = nextPage,
                        canLoadMore = fetched.size >= 8,
                        isLoadingMore = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CinePulseApiException) {
                _exploreState.update {
                    it.copy(
                        itemsState = if (reset) UiState.Error(e.message ?: "Filter failed", e.isAuthMissing) else it.itemsState,
                        isLoadingMore = false
                    )
                }
            } catch (e: Exception) {
                _exploreState.update {
                    it.copy(
                        itemsState = if (reset) UiState.Error(e.localizedMessage ?: "Failed to load catalog") else it.itemsState,
                        isLoadingMore = false
                    )
                }
            }
        }
    }

    fun ensureReelsLoaded() {
        val current = _reelsState.value.reelsState
        if (current is UiState.Success && current.data.isNotEmpty()) return
        loadReels(reset = true)
    }

    fun loadReels(reset: Boolean) {
        val current = _reelsState.value
        if (!reset && current.isLoadingMore) return
        reelsJob?.cancel()
        reelsJob = viewModelScope.launch {
            val nextPage = if (reset) 1 else current.page + 1
            if (reset) {
                _reelsState.update { it.copy(reelsState = UiState.Loading, page = 1, isLoadingMore = false) }
            } else {
                _reelsState.update { it.copy(isLoadingMore = true) }
            }
            try {
                val items = apiClient.getReels(nextPage, preferences.value.safeMode, preferences.value.language.code)
                val existing = if (reset) emptyList() else (_reelsState.value.reelsState as? UiState.Success)?.data.orEmpty()
                _reelsState.update {
                    it.copy(
                        reelsState = UiState.Success((existing + items).distinctBy { r -> r.id.ifBlank { r.videoUrl } }),
                        page = nextPage,
                        isLoadingMore = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CinePulseApiException) {
                _reelsState.update {
                    it.copy(
                        reelsState = if (reset) UiState.Error(e.message ?: "Reels error", e.isAuthMissing) else it.reelsState,
                        isLoadingMore = false
                    )
                }
            } catch (e: Exception) {
                _reelsState.update {
                    it.copy(
                        reelsState = if (reset) UiState.Error(e.localizedMessage ?: "Failed to load reels") else it.reelsState,
                        isLoadingMore = false
                    )
                }
            }
        }
    }

    private fun buildSportsStreamOptions(match: SportsMatch): List<StreamOption> {
        val rawOptions = if (match.streamOptions.isNotEmpty()) {
            match.streamOptions
        } else if (match.streamUrl.startsWith("http", ignoreCase = true)) {
            val lower = match.streamUrl.lowercase()
            val fmt = when {
                lower.contains(".m3u8") || lower.contains("/hls/") -> "HLS"
                lower.contains(".mpd") -> "DASH"
                lower.contains(".mp4") -> "MP4"
                else -> "HLS"
            }
            listOf(
                StreamOption(
                    id = "sport_stream_${match.id}",
                    label = "Live Channel 1",
                    quality = "HD",
                    url = match.streamUrl,
                    format = fmt
                )
            )
        } else {
            emptyList()
        }

        val activeKey = CinePulseApiClient.currentActiveApiKey
        return rawOptions
            .filter { it.url.startsWith("http", ignoreCase = true) }
            .distinctBy { it.url }
            .map { opt ->
                val headers = LinkedHashMap<String, String>(opt.headers).apply {
                    if (!containsKey("User-Agent")) {
                        put("User-Agent", MovieBoxDirectClient.CHROME_USER_AGENT)
                    }
                    if (opt.url.startsWith(CinePulseApiClient.BASE_URL, ignoreCase = true) && activeKey.isNotBlank()) {
                        put("x-api-key", activeKey)
                    }
                }
                opt.copy(headers = headers)
            }
    }

    fun openSportsMatch(match: SportsMatch) {
        val options = buildSportsStreamOptions(match)
        if (options.isNotEmpty()) {
            detailJob?.cancel()
            streamJob?.cancel()
            lastSavedProgressMs = -1L

            val sportsItem = MediaItem(
                id = match.id,
                title = "${match.homeTeam} vs ${match.awayTeam}",
                backdropUrl = match.homeLogo.ifBlank { match.awayLogo },
                posterUrl = match.homeLogo.ifBlank { match.awayLogo },
                mediaType = MediaCategoryType.MOVIE,
                source = "sports",
                description = listOf(match.league, match.statusText, match.scoreText)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
            )
            _detailState.value = DetailUiState(
                selectedItem = sportsItem,
                detailState = UiState.Success(MediaDetail(item = sportsItem, synopsis = sportsItem.description)),
                isMovie = true,
                streams = options,
                selectedStream = options.first(),
                isStreamLoading = false,
                streamError = null,
                resumePositionMs = 0L
            )
        } else {
            toggleReminder(
                MediaItem(
                    id = "sport_${match.id}",
                    title = "${match.homeTeam} vs ${match.awayTeam}",
                    posterUrl = match.homeLogo.ifBlank { match.awayLogo },
                    releaseDate = match.league
                )
            )
            emitToast(
                if (match.isLive) {
                    "Live video feed not available for this match yet"
                } else {
                    "Match hasn't started yet — reminder updated"
                }
            )
        }
    }

    private fun pickPreferredStream(streams: List<StreamOption>): StreamOption? {
        if (streams.isEmpty()) return null
        val preferred = preferences.value.preferredQuality.trim()
        if (preferred.isBlank() || preferred.equals("Auto", ignoreCase = true)) {
            return streams.first()
        }
        val digits = preferred.filter { it.isDigit() }
        return streams.firstOrNull { opt ->
            opt.quality.contains(preferred, ignoreCase = true) ||
                opt.label.contains(preferred, ignoreCase = true) ||
                (digits.isNotBlank() && (opt.quality.contains(digits) || opt.label.contains(digits)))
        } ?: streams.first()
    }

    fun openMediaDetail(
        item: MediaItem,
        initialSeason: Int = 1,
        initialEpisode: Int = 1,
        resumeMs: Long = 0L,
        directStreamUrl: String = "",
        explicitEpisodeSelection: Boolean = false
    ) {
        detailJob?.cancel()
        streamJob?.cancel()
        captionResolveJob?.cancel()
        userDisabledCaptionForSession = false
        lastSavedProgressMs = -1L

        val historyMatch = (historyState.value as? UiState.Success)?.data?.firstOrNull {
            it.id == sanitizeLocalDocId(item.id, item.title) || it.contentId == item.id
        }
        val initialIsMovie = item.mediaType == MediaCategoryType.MOVIE
        val useExplicit = explicitEpisodeSelection || resumeMs > 0L || initialSeason > 1 || initialEpisode > 1
        val startSeason = if (useExplicit) initialSeason.coerceAtLeast(1) else (historyMatch?.season?.coerceAtLeast(1) ?: 1)
        val startEpisode = if (useExplicit) initialEpisode.coerceAtLeast(1) else (historyMatch?.episode?.coerceAtLeast(1) ?: 1)
        val startPos = if (resumeMs > 0L) resumeMs else (historyMatch?.positionMs ?: 0L)

        if (directStreamUrl.startsWith("http")) {
            val lower = directStreamUrl.lowercase()
            val detectedFormat = when {
                lower.contains(".m3u8") || lower.contains("/hls/") -> "HLS"
                lower.contains(".mpd") -> "DASH"
                lower.contains(".mp4") -> "MP4"
                item.source.equals("sports", ignoreCase = true) -> "HLS"
                else -> "MP4"
            }
            val directHeaders = buildMap {
                put("User-Agent", MovieBoxDirectClient.CHROME_USER_AGENT)
                if (directStreamUrl.contains("hakunaymatata.com", ignoreCase = true) ||
                    directStreamUrl.contains("aoneroom.com", ignoreCase = true)
                ) {
                    put("Referer", MovieBoxDirectClient.DEFAULT_REFERER)
                }
                val activeKey = CinePulseApiClient.currentActiveApiKey
                if (directStreamUrl.startsWith(CinePulseApiClient.BASE_URL, ignoreCase = true) && activeKey.isNotBlank()) {
                    put("x-api-key", activeKey)
                }
            }
            val directOption = StreamOption(
                id = "direct_${item.id}",
                label = "Live Stream • HD",
                quality = "HD",
                url = directStreamUrl,
                format = detectedFormat,
                headers = directHeaders
            )
            _detailState.value = DetailUiState(
                selectedItem = item,
                detailState = UiState.Success(MediaDetail(item = item, synopsis = item.description)),
                isMovie = true,
                streams = listOf(directOption),
                selectedStream = directOption,
                isStreamLoading = false,
                resumePositionMs = startPos
            )
            return
        }

        _detailState.value = DetailUiState(
            selectedItem = item,
            detailState = UiState.Loading,
            isMovie = initialIsMovie,
            selectedSeason = startSeason,
            selectedEpisode = startEpisode,
            isStreamLoading = true,
            resumePositionMs = startPos
        )

        val speculativeSe = if (initialIsMovie) 0 else startSeason
        val speculativeEp = if (initialIsMovie) 0 else startEpisode
        val speculativeStarted = item.id.isNotBlank() && item.id.all(Char::isDigit)
        if (speculativeStarted) {
            loadStreamForEpisode(
                item = item,
                season = speculativeSe,
                episode = speculativeEp,
                isMovie = initialIsMovie
            )
        }

        detailJob = viewModelScope.launch {
            val prefs = preferences.value
            try {
                val detail = apiClient.getDetails(item, prefs.safeMode, prefs.language.code)
                val resolvedIsMovie = detail.seasons.isEmpty() &&
                    detail.item.mediaType == MediaCategoryType.MOVIE
                val firstSeasonNum = detail.seasons.firstOrNull()?.seasonNumber ?: 1
                val firstEpNum = detail.seasons.firstOrNull()?.episodes?.firstOrNull()?.episode ?: 1
                val effectiveSeason = if (resolvedIsMovie) 0 else if (detail.seasons.any { it.seasonNumber == startSeason }) startSeason else firstSeasonNum
                val effectiveEpisode = if (resolvedIsMovie) 0 else if (useExplicit || startEpisode > 1) startEpisode else firstEpNum

                _detailState.update {
                    it.copy(
                        selectedItem = detail.item,
                        detailState = UiState.Success(detail),
                        isMovie = resolvedIsMovie,
                        selectedSeason = effectiveSeason.coerceAtLeast(1),
                        selectedEpisode = effectiveEpisode.coerceAtLeast(1)
                    )
                }

                val currentStreams = _detailState.value.streams
                val paramsMismatch = speculativeStarted && (
                    resolvedIsMovie != initialIsMovie ||
                        effectiveSeason != speculativeSe ||
                        effectiveEpisode != speculativeEp ||
                        (currentStreams.isEmpty() && !_detailState.value.isStreamLoading && item.detailPath.isBlank() && detail.item.detailPath.isNotBlank())
                    )

                val canUseEmbeddedStreams = detail.streams.isNotEmpty() &&
                    currentStreams.isEmpty() &&
                    (resolvedIsMovie || (effectiveSeason == firstSeasonNum && effectiveEpisode == firstEpNum))

                if (paramsMismatch) {
                    loadStreamForEpisode(
                        item = detail.item,
                        season = effectiveSeason,
                        episode = effectiveEpisode,
                        isMovie = resolvedIsMovie,
                        fallbackStreams = detail.streams
                    )
                } else if (canUseEmbeddedStreams && (!speculativeStarted || !_detailState.value.isStreamLoading)) {
                    val orderedEmbedded = BanglaSubtitleEngine.orderCaptionsWithBengaliFirst(detail.captions)
                    val initialAutoCap = if (!userDisabledCaptionForSession) {
                        orderedEmbedded.firstOrNull { BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(it) }
                    } else {
                        null
                    }
                    _detailState.update {
                        it.copy(
                            streams = detail.streams,
                            selectedStream = pickPreferredStream(detail.streams),
                            captions = orderedEmbedded,
                            selectedCaption = initialAutoCap,
                            isStreamLoading = false,
                            streamError = null
                        )
                    }
                    startBanglaCaptionResolution(
                        item = detail.item,
                        season = effectiveSeason,
                        episode = effectiveEpisode,
                        isMovie = resolvedIsMovie,
                        initialCaptions = orderedEmbedded,
                        streams = detail.streams
                    )
                } else if (!speculativeStarted || (currentStreams.isEmpty() && !_detailState.value.isStreamLoading)) {
                    loadStreamForEpisode(
                        item = detail.item,
                        season = effectiveSeason,
                        episode = effectiveEpisode,
                        isMovie = resolvedIsMovie,
                        fallbackStreams = detail.streams
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CinePulseApiException) {
                _detailState.update {
                    it.copy(
                        detailState = UiState.Error(e.message ?: "Failed to load details", e.isAuthMissing),
                        isStreamLoading = if (streamJob?.isActive == true) it.isStreamLoading else false
                    )
                }
            } catch (e: Exception) {
                _detailState.update {
                    it.copy(
                        detailState = UiState.Error(e.localizedMessage ?: "Failed to load details"),
                        isStreamLoading = if (streamJob?.isActive == true) it.isStreamLoading else false
                    )
                }
            }
        }
    }

    fun switchDubLanguage(dub: DubOption) {
        val current = _detailState.value
        val currentItem = current.selectedItem ?: return
        if (dub.subjectId.isNotBlank() && dub.subjectId != currentItem.id) {
            val targetItem = currentItem.copy(
                id = dub.subjectId,
                detailPath = dub.detailPath.ifBlank { currentItem.detailPath },
                languageBadge = dub.label
            )
            val resumeMs = if (lastSavedProgressMs > 0L) lastSavedProgressMs else current.resumePositionMs
            emitToast("Switching to ${dub.label}…")
            openMediaDetail(
                item = targetItem,
                initialSeason = current.selectedSeason,
                initialEpisode = current.selectedEpisode,
                resumeMs = resumeMs,
                explicitEpisodeSelection = true
            )
            return
        }
        val langToken = dub.label.removeSuffix(" dub").trim()
        val matchingStream = current.streams.firstOrNull { opt ->
            opt.audioLanguage.contains(langToken, ignoreCase = true) ||
                opt.label.contains(langToken, ignoreCase = true)
        }
        if (matchingStream != null && matchingStream.url != current.selectedStream?.url) {
            selectStreamOption(matchingStream)
            emitToast("Audio: ${dub.label}")
        }
    }

    fun selectEpisode(season: Int, episode: Int) {
        val item = _detailState.value.selectedItem ?: return
        userDisabledCaptionForSession = false
        captionResolveJob?.cancel()
        _detailState.update {
            it.copy(
                isMovie = false,
                selectedSeason = season,
                selectedEpisode = episode,
                resumePositionMs = 0L
            )
        }
        loadStreamForEpisode(item, season, episode, isMovie = false)
    }

    fun playNextEpisodeIfAvailable(): Boolean {
        val current = _detailState.value
        if (current.isMovie) return false
        val detail = (current.detailState as? UiState.Success)?.data ?: return false
        val seasons = detail.seasons
        if (seasons.isEmpty()) return false
        val curSeasonIdx = seasons.indexOfFirst { it.seasonNumber == current.selectedSeason }.takeIf { it >= 0 } ?: 0
        val curSeason = seasons[curSeasonIdx]
        val curEpIdx = curSeason.episodes.indexOfFirst { it.episode == current.selectedEpisode }
        if (curEpIdx >= 0 && curEpIdx + 1 < curSeason.episodes.size) {
            val nextEp = curSeason.episodes[curEpIdx + 1]
            selectEpisode(curSeason.seasonNumber, nextEp.episode)
            emitToast("Playing S${curSeason.seasonNumber} E${nextEp.episode}")
            return true
        }
        if (curSeasonIdx + 1 < seasons.size) {
            val nextSeason = seasons[curSeasonIdx + 1]
            val firstEp = nextSeason.episodes.firstOrNull() ?: return false
            selectEpisode(nextSeason.seasonNumber, firstEp.episode)
            emitToast("Playing S${nextSeason.seasonNumber} E${firstEp.episode}")
            return true
        }
        return false
    }

    fun loadStreamForEpisode(
        item: MediaItem,
        season: Int,
        episode: Int,
        isMovie: Boolean = _detailState.value.isMovie,
        fallbackStreams: List<StreamOption> = emptyList(),
        forceRefresh: Boolean = false
    ) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            _detailState.update { it.copy(isStreamLoading = true, streamError = null) }
            try {
                val lang = preferences.value.language.code
                val (fetchedStreams, captions) = apiClient.getStreams(
                    item = item,
                    isMovie = isMovie,
                    season = season,
                    episode = episode,
                    lang = lang,
                    forceRefresh = forceRefresh
                )
                val detailFallback = fallbackStreams.ifEmpty {
                    (_detailState.value.detailState as? UiState.Success)?.data?.streams.orEmpty()
                }
                val resolvedStreams = fetchedStreams.ifEmpty { detailFallback }
                val orderedCaptions = BanglaSubtitleEngine.orderCaptionsWithBengaliFirst(captions)
                val initialAutoCap = if (!userDisabledCaptionForSession) {
                    orderedCaptions.firstOrNull { BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(it) }
                } else {
                    null
                }
                _detailState.update {
                    it.copy(
                        streams = resolvedStreams,
                        selectedStream = pickPreferredStream(resolvedStreams),
                        failedStreamUrls = emptySet(),
                        captions = orderedCaptions,
                        selectedCaption = initialAutoCap,
                        isStreamLoading = false,
                        streamError = if (resolvedStreams.isEmpty()) {
                            if (isMovie) {
                                "No playable stream available yet for this movie."
                            } else {
                                "No playable stream found for S${season} E${episode}. Try another episode."
                            }
                        } else {
                            null
                        }
                    )
                }

                startBanglaCaptionResolution(
                    item = item,
                    season = season,
                    episode = episode,
                    isMovie = isMovie,
                    initialCaptions = orderedCaptions,
                    streams = resolvedStreams
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _detailState.update {
                    it.copy(
                        isStreamLoading = false,
                        streamError = e.localizedMessage ?: "Failed to fetch stream URL"
                    )
                }
            }
        }
    }

    fun selectStreamOption(option: StreamOption) {
        _detailState.update {
            it.copy(
                selectedStream = option,
                failedStreamUrls = it.failedStreamUrls - option.url
            )
        }
    }

    fun refreshCurrentStream() {
        val current = _detailState.value
        val item = current.selectedItem ?: return
        if (item.source.equals("sports", ignoreCase = true)) {
            streamJob?.cancel()
            streamJob = viewModelScope.launch {
                _detailState.update { it.copy(isStreamLoading = true, streamError = null) }
                val refreshedMatches = runCatching { apiClient.getSportsMatches() }.getOrDefault(emptyList())
                val matched = refreshedMatches.firstOrNull { m ->
                    m.id == item.id || "${m.homeTeam} vs ${m.awayTeam}".equals(item.title, ignoreCase = true)
                }
                val freshOptions = matched?.let { buildSportsStreamOptions(it) }.orEmpty()
                if (freshOptions.isNotEmpty()) {
                    _detailState.update {
                        it.copy(
                            streams = freshOptions,
                            selectedStream = freshOptions.first(),
                            failedStreamUrls = emptySet(),
                            isStreamLoading = false,
                            streamError = null
                        )
                    }
                    emitToast("Refreshed live sports channel")
                } else {
                    _detailState.update {
                        it.copy(
                            isStreamLoading = false,
                            streamError = "Live stream is temporarily unavailable. Try another match or retry shortly."
                        )
                    }
                }
            }
            return
        }
        apiClient.rotateDirectHost()
        loadStreamForEpisode(
            item = item,
            season = current.selectedSeason,
            episode = current.selectedEpisode,
            isMovie = current.isMovie,
            forceRefresh = true
        )
    }

    /**
     * Host-aware stream failover:
     * - On HTTP 429 (CDN rate-limit), marks ALL streams on that exact throttled host as failed
     *   and ONLY auto-switches to a stream on a DIFFERENT host.
     */
    fun fallbackToNextStream(failedStream: StreamOption, httpCode: Int? = null): Boolean {
        val current = _detailState.value
        val failedHost = runCatching { Uri.parse(failedStream.url).host?.lowercase().orEmpty() }.getOrDefault("")
        val sameHostUrls = if (httpCode == 429 && failedHost.isNotBlank()) {
            current.streams
                .filter { runCatching { Uri.parse(it.url).host?.lowercase().orEmpty() }.getOrDefault("") == failedHost }
                .map { it.url }
                .toSet()
        } else {
            emptySet()
        }
        val updatedFailed = current.failedStreamUrls + failedStream.url + sameHostUrls
        val remaining = current.streams.filter { it.url !in updatedFailed }

        val differentHostCandidate = remaining.firstOrNull { candidate ->
            val candidateHost = runCatching { Uri.parse(candidate.url).host?.lowercase().orEmpty() }.getOrDefault("")
            candidateHost.isNotBlank() && candidateHost != failedHost
        }
        val next = if (httpCode == 429 && failedHost.isNotBlank()) {
            differentHostCandidate
        } else {
            differentHostCandidate ?: remaining.firstOrNull()
        }

        return if (next != null) {
            _detailState.update {
                it.copy(
                    failedStreamUrls = updatedFailed,
                    selectedStream = next
                )
            }
            emitToast("Switching server to ${next.label}…")
            true
        } else {
            _detailState.update { it.copy(failedStreamUrls = updatedFailed) }
            false
        }
    }

    private fun startBanglaCaptionResolution(
        item: MediaItem,
        season: Int,
        episode: Int,
        isMovie: Boolean,
        initialCaptions: List<CaptionTrack>,
        streams: List<StreamOption>
    ) {
        if (initialCaptions.any { BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(it) }) {
            _detailState.update { it.copy(isTranslatingBangla = false, subtitleStatusMessage = null) }
            return
        }
        captionResolveJob?.cancel()
        val firstStreamId = streams.firstOrNull { !it.id.startsWith("stream_") }?.id.orEmpty()
        captionResolveJob = viewModelScope.launch {
            _detailState.update {
                it.copy(
                    isTranslatingBangla = true,
                    subtitleStatusMessage = "বাংলা সাবটাইটেল তৈরি হচ্ছে…"
                )
            }
            val result = runCatching {
                apiClient.ensureBanglaCaptionsDetailed(
                    item = item,
                    season = season,
                    episode = episode,
                    isMovie = isMovie,
                    existingCaptions = initialCaptions,
                    firstStreamId = firstStreamId
                )
            }.getOrNull()

            _detailState.update { cur ->
                if (cur.selectedItem?.id != item.id ||
                    (!isMovie && (cur.selectedSeason != season || cur.selectedEpisode != episode))
                ) {
                    return@update cur
                }
                if (result == null || result.captions.isEmpty()) {
                    return@update cur.copy(
                        isTranslatingBangla = false,
                        subtitleStatusMessage = null
                    )
                }
                val mergedList = BanglaSubtitleEngine.orderCaptionsWithBengaliFirst(
                    result.captions + cur.captions
                )
                val verifiedBangla = result.banglaTrack
                    ?: result.captions.firstOrNull { BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(it) }
                val autoPick = when {
                    userDisabledCaptionForSession -> null
                    verifiedBangla != null && (cur.selectedCaption == null || cur.selectedCaption.url == verifiedBangla.url || !BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(cur.selectedCaption)) -> verifiedBangla
                    else -> cur.selectedCaption
                }
                cur.copy(
                    captions = mergedList,
                    selectedCaption = autoPick,
                    isTranslatingBangla = false,
                    subtitleStatusMessage = if (verifiedBangla == null && result.errorMessage != null) result.errorMessage else null
                )
            }
        }
    }

    fun selectCaptionTrack(track: CaptionTrack?) {
        userDisabledCaptionForSession = (track == null)
        _detailState.update { it.copy(selectedCaption = track) }
    }

    fun translateCaptionToBangla(context: Context, track: CaptionTrack) {
        val current = _detailState.value
        val item = current.selectedItem ?: return
        userDisabledCaptionForSession = false
        emitToast("বাংলায় অনুবাদ হচ্ছে…")
        viewModelScope.launch {
            attachCustomTrackAndMaybeTranslate(
                item = item,
                season = current.selectedSeason,
                episode = current.selectedEpisode,
                rawTrack = track,
                translateToBangla = true,
                cacheDir = apiClient.subtitleCacheDir ?: context.cacheDir,
                forceTranslate = true
            )
        }
    }

    fun translateBestAvailableToBangla(context: Context) {
        val current = _detailState.value
        val item = current.selectedItem ?: return
        userDisabledCaptionForSession = false

        val active = current.selectedCaption
        if (active != null && !BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(active)) {
            translateCaptionToBangla(context, active)
            return
        }

        val candidate = current.captions.firstOrNull { BanglaSubtitleEngine.isEnglishTrack(it) }
            ?: current.captions.firstOrNull { !BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(it) }
        if (candidate != null) {
            translateCaptionToBangla(context, candidate)
            return
        }

        if (active != null && BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(active)) {
            emitToast("বাংলা সাবটাইটেল ইতিমধ্যেই চালু আছে")
            return
        }

        // No tracks loaded yet — search cross-source captions by title and translate
        val firstStreamId = current.streams.firstOrNull { !it.id.startsWith("stream_") }?.id.orEmpty()
        captionResolveJob?.cancel()
        captionResolveJob = viewModelScope.launch {
            _detailState.update {
                it.copy(
                    isTranslatingBangla = true,
                    subtitleStatusMessage = "মুভির সাবটাইটেল খুঁজে বাংলা করা হচ্ছে…"
                )
            }
            val result = runCatching {
                apiClient.ensureBanglaCaptionsDetailed(
                    item = item,
                    season = current.selectedSeason,
                    episode = current.selectedEpisode,
                    isMovie = current.isMovie,
                    existingCaptions = current.captions,
                    firstStreamId = firstStreamId
                )
            }.getOrNull()

            val bnTrack = result?.banglaTrack
            if (result != null && bnTrack != null) {
                _detailState.update { cur ->
                    if (cur.selectedItem?.id != item.id) return@update cur
                    val merged = BanglaSubtitleEngine.orderCaptionsWithBengaliFirst(result.captions + cur.captions)
                    cur.copy(
                        captions = merged,
                        selectedCaption = bnTrack,
                        isTranslatingBangla = false,
                        subtitleStatusMessage = null
                    )
                }
                emitToast("বাংলা সাবটাইটেল প্রস্তুত (${bnTrack.label})")
            } else {
                _detailState.update { cur ->
                    if (cur.selectedItem?.id != item.id) return@update cur
                    cur.copy(
                        isTranslatingBangla = false,
                        subtitleStatusMessage = "অনলাইন সাবটাইটেল পাওয়া যায়নি — ভিডিওর নিজস্ব ক্যাপশন থাকলে লাইভ বাংলা হবে অথবা + Add Subtitle দিন।"
                    )
                }
                emitToast("অনলাইন সাবটাইটেল ফাইল পাওয়া যায়নি")
            }
        }
    }

    fun addCustomSubtitleFile(
        context: Context,
        uri: Uri,
        displayName: String,
        translateToBangla: Boolean
    ) {
        val current = _detailState.value
        val item = current.selectedItem ?: return
        val season = current.selectedSeason
        val episode = current.selectedEpisode
        userDisabledCaptionForSession = false
        emitToast(if (translateToBangla) "ফাইল থেকে বাংলা সাবটাইটেল তৈরি হচ্ছে…" else "সাবটাইটেল যুক্ত হচ্ছে…")

        viewModelScope.launch {
            val savedFile = withContext(Dispatchers.IO) {
                runCatching {
                    val subDir = File(context.cacheDir, "subs_custom").apply { mkdirs() }
                    val ext = displayName.substringAfterLast('.', "").lowercase()
                        .takeIf { it in setOf("srt", "vtt", "ass", "ssa") } ?: "srt"
                    val safeStem = displayName.substringBeforeLast('.').ifBlank { "custom" }
                        .replace(Regex("[^A-Za-z0-9._-]"), "_").take(36)
                    val out = File(subDir, "${System.currentTimeMillis()}_${safeStem}.$ext")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@runCatching null
                    if (out.length() > 0L) out else null
                }.getOrNull()
            }

            if (savedFile == null) {
                emitToast("Could not read subtitle file")
                return@launch
            }

            val baseLabel = displayName.substringBeforeLast('.').ifBlank { "Custom" }.take(24)
            val rawTrack = CaptionTrack(
                id = "custom_${System.currentTimeMillis()}",
                language = "und",
                label = baseLabel,
                url = Uri.fromFile(savedFile).toString()
            )
            attachCustomTrackAndMaybeTranslate(
                item = item,
                season = season,
                episode = episode,
                rawTrack = rawTrack,
                translateToBangla = translateToBangla,
                cacheDir = apiClient.subtitleCacheDir ?: context.cacheDir,
                forceTranslate = false
            )
        }
    }

    fun addCustomSubtitleUrl(
        context: Context,
        url: String,
        label: String,
        translateToBangla: Boolean
    ) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true)) {
            emitToast("Enter a valid subtitle link")
            return
        }
        val current = _detailState.value
        val item = current.selectedItem ?: return
        userDisabledCaptionForSession = false
        emitToast(if (translateToBangla) "লিংক থেকে বাংলা সাবটাইটেল তৈরি হচ্ছে…" else "সাবটাইটেল লোড হচ্ছে…")
        val rawTrack = CaptionTrack(
            id = "custom_url_${System.currentTimeMillis()}",
            language = "und",
            label = label.ifBlank { "Custom" }.take(24),
            url = cleanUrl
        )
        viewModelScope.launch {
            attachCustomTrackAndMaybeTranslate(
                item = item,
                season = current.selectedSeason,
                episode = current.selectedEpisode,
                rawTrack = rawTrack,
                translateToBangla = translateToBangla,
                cacheDir = apiClient.subtitleCacheDir ?: context.cacheDir,
                forceTranslate = false
            )
        }
    }

    fun addCustomSubtitleText(
        context: Context,
        rawText: String,
        label: String,
        translateToBangla: Boolean
    ) {
        val current = _detailState.value
        val item = current.selectedItem ?: return
        if (rawText.isBlank()) {
            emitToast("Enter dialogue or subtitle text")
            return
        }
        userDisabledCaptionForSession = false
        emitToast(if (translateToBangla) "কথা বাংলায় অনুবাদ হচ্ছে…" else "সাবটাইটেল তৈরি হচ্ছে…")
        viewModelScope.launch {
            _detailState.update {
                it.copy(
                    isTranslatingBangla = translateToBangla,
                    subtitleStatusMessage = if (translateToBangla) "বাংলায় অনুবাদ হচ্ছে…" else null
                )
            }
            val dir = apiClient.subtitleCacheDir ?: context.cacheDir
            val result = BanglaSubtitleEngine.createTrackFromDialogueText(
                cacheDir = dir,
                rawText = rawText,
                label = label,
                translateToBangla = translateToBangla
            )
            val createdTrack = result.banglaTrack
            if (createdTrack == null) {
                _detailState.update { it.copy(isTranslatingBangla = false, subtitleStatusMessage = null) }
                emitToast(result.errorMessage ?: "Could not create subtitle")
                return@launch
            }
            _detailState.update { cur ->
                if (cur.selectedItem?.id != item.id) return@update cur
                val merged = BanglaSubtitleEngine.orderCaptionsWithBengaliFirst(listOf(createdTrack) + cur.captions)
                cur.copy(
                    captions = merged,
                    selectedCaption = createdTrack,
                    isTranslatingBangla = false,
                    subtitleStatusMessage = null
                )
            }
            emitToast("Subtitle ready: ${createdTrack.label}")
        }
    }

    private suspend fun attachCustomTrackAndMaybeTranslate(
        item: MediaItem,
        season: Int,
        episode: Int,
        rawTrack: CaptionTrack,
        translateToBangla: Boolean,
        cacheDir: File?,
        forceTranslate: Boolean
    ) {
        _detailState.update { cur ->
            if (cur.selectedItem?.id != item.id) return@update cur
            val merged = (listOf(rawTrack) + cur.captions).distinctBy { it.url }
            cur.copy(
                captions = merged,
                selectedCaption = rawTrack,
                isTranslatingBangla = translateToBangla,
                subtitleStatusMessage = if (translateToBangla) "বাংলায় অনুবাদ হচ্ছে…" else null
            )
        }

        if (translateToBangla && cacheDir != null) {
            val result = runCatching {
                BanglaSubtitleEngine.ensureBanglaSubtitleDetailed(
                    cacheDir = cacheDir,
                    captions = listOf(rawTrack),
                    mediaTitle = item.title,
                    season = season,
                    episode = episode,
                    forceTranslate = forceTranslate
                )
            }.getOrNull()

            val bnTrack = result?.banglaTrack
            if (result != null && result.translatedSuccess && bnTrack != null) {
                _detailState.update { cur ->
                    if (cur.selectedItem?.id != item.id) return@update cur
                    val merged = BanglaSubtitleEngine.orderCaptionsWithBengaliFirst(result.captions + cur.captions)
                    cur.copy(
                        captions = merged,
                        selectedCaption = bnTrack,
                        isTranslatingBangla = false,
                        subtitleStatusMessage = null
                    )
                }
                emitToast("বাংলা সাবটাইটেল প্রস্তুত (${bnTrack.label})")
            } else {
                _detailState.update { cur ->
                    if (cur.selectedItem?.id != item.id) return@update cur
                    cur.copy(isTranslatingBangla = false, subtitleStatusMessage = null)
                }
                emitToast(result?.errorMessage ?: "বাংলায় অনুবাদ করা যায়নি — ইন্টারনেট চেক করুন")
            }
        } else {
            _detailState.update { cur ->
                if (cur.selectedItem?.id != item.id) return@update cur
                cur.copy(isTranslatingBangla = false, subtitleStatusMessage = null)
            }
            emitToast("Subtitle ready: ${rawTrack.label}")
        }
    }

    fun openStaff(member: CastMember) {
        staffJob?.cancel()
        _staffState.value = UiState.Loading
        staffJob = viewModelScope.launch {
            try {
                val detail = apiClient.getStaffDetail(member, preferences.value.safeMode)
                _staffState.value = UiState.Success(detail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _staffState.value = UiState.Error(e.localizedMessage ?: "Failed to load cast profile")
            }
        }
    }

    fun closeStaff() {
        staffJob?.cancel()
        _staffState.value = null
    }

    fun closeDetail() {
        detailJob?.cancel()
        streamJob?.cancel()
        staffJob?.cancel()
        _staffState.value = null
        _detailState.update { it.copy(selectedItem = null) }
    }

    fun onPlaybackProgress(positionMs: Long, durationMs: Long, force: Boolean = false) {
        val state = _detailState.value
        val item = state.selectedItem ?: return
        if (durationMs <= 0L || positionMs < 3000L) return
        if (!force && lastSavedProgressMs >= 0L && kotlin.math.abs(positionMs - lastSavedProgressMs) < 8_000L) return
        lastSavedProgressMs = positionMs
        viewModelScope.launch {
            libraryRepository.saveWatchProgress(
                item = item,
                season = state.selectedSeason,
                episode = state.selectedEpisode,
                positionMs = positionMs,
                durationMs = durationMs
            )
        }
    }

    fun toggleWatchlist(item: MediaItem) {
        val docId = sanitizeLocalDocId(item.id, item.title)
        val currentlyInList = (watchlistState.value as? UiState.Success)?.data
            ?.any { it.id == docId || it.contentId == item.id } == true
        viewModelScope.launch {
            val result = libraryRepository.toggleWatchlist(item, currentlyInList)
            result.onSuccess { added ->
                emitToast(if (added) "Added \"${item.title}\" to My List" else "Removed from My List")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Could not update watchlist")
            }
        }
    }

    fun removeHistoryItem(docId: String) {
        viewModelScope.launch {
            libraryRepository.removeHistoryItem(docId).onFailure { err ->
                emitToast(err.localizedMessage ?: "Could not remove history item")
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            libraryRepository.clearAllHistory().onSuccess {
                emitToast("Watch history cleared")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Could not clear history")
            }
        }
    }

    fun toggleReminder(item: MediaItem) {
        val docId = sanitizeLocalDocId(item.id, item.title)
        val booked = (remindersState.value as? UiState.Success)?.data
            ?.any { it.id == docId || it.contentId == item.id } == true
        viewModelScope.launch {
            libraryRepository.toggleReminder(item, booked).onSuccess { nowBooked ->
                emitToast(if (nowBooked) "Reminder set for ${item.title}" else "Reminder removed")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Could not update reminder")
            }
        }
    }

    fun startOfflineDownload(stream: StreamOption) {
        val current = _detailState.value
        val item = current.selectedItem ?: return
        val result = downloadManager.startDownload(
            media = item,
            stream = stream,
            isMovie = current.isMovie,
            season = current.selectedSeason,
            episode = current.selectedEpisode,
            wifiOnly = preferences.value.wifiOnlyDownloads
        )
        result.onSuccess {
            val epTag = if (!current.isMovie) " (S${current.selectedSeason} E${current.selectedEpisode})" else ""
            emitToast("Downloading \"${item.title}\"$epTag in ${stream.quality.ifBlank { "HD" }}")
        }.onFailure { err ->
            emitToast(err.localizedMessage ?: "Cannot download this stream")
        }
    }

    fun pauseOfflineDownload(downloadId: String) {
        downloadManager.pauseDownload(downloadId)
        emitToast("Download paused")
    }

    fun retryOfflineDownload(item: DownloadedMediaItem) {
        val res = downloadManager.retryDownload(item, wifiOnly = preferences.value.wifiOnlyDownloads)
        res.onSuccess {
            emitToast("Resuming \"${item.title}\"…")
        }.onFailure { err ->
            emitToast(err.localizedMessage ?: "Cannot resume download")
        }
    }

    fun deleteOfflineDownload(downloadId: String) {
        downloadManager.deleteDownload(downloadId)
        emitToast("Removed downloaded video")
    }

    fun clearAllDownloads() {
        downloadManager.deleteAllDownloads()
        emitToast("All offline downloads cleared")
    }

    fun openOfflineDownload(download: DownloadedMediaItem) {
        val localFile = File(download.localFilePath)
        if (!localFile.exists() || localFile.length() <= 0L) {
            emitToast("Offline video file not found. Tap Retry to download again.")
            return
        }
        detailJob?.cancel()
        streamJob?.cancel()
        captionResolveJob?.cancel()
        userDisabledCaptionForSession = false
        lastSavedProgressMs = -1L

        val historyMatch = (historyState.value as? UiState.Success)?.data?.firstOrNull {
            it.id == sanitizeLocalDocId(download.contentId, download.title) || it.contentId == download.contentId
        }
        val mediaItem = download.toMediaItem()
        val offlineOption = StreamOption(
            id = "offline_${download.id}",
            label = "Offline • ${download.quality.ifBlank { "HD" }}",
            quality = download.quality.ifBlank { "HD" },
            url = Uri.fromFile(localFile).toString(),
            format = "OFFLINE",
            sizeText = download.sizeSummary
        )
        val isMovie = download.season <= 0
        _detailState.value = DetailUiState(
            selectedItem = mediaItem,
            detailState = UiState.Success(
                MediaDetail(
                    item = mediaItem,
                    synopsis = "Saved locally on your device (${download.sizeSummary}). Plays anytime with zero internet connection."
                )
            ),
            isMovie = isMovie,
            selectedSeason = download.season.coerceAtLeast(1),
            selectedEpisode = download.episode.coerceAtLeast(1),
            streams = listOf(offlineOption),
            selectedStream = offlineOption,
            isStreamLoading = false,
            streamError = null,
            resumePositionMs = historyMatch?.positionMs ?: 0L
        )
    }

    fun checkApiStatus() {
        viewModelScope.launch {
            try {
                _apiStatus.value = apiClient.getStatus()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _apiStatus.value = ApiStatusInfo(
                    isOnline = false,
                    statusText = e.localizedMessage ?: "Offline / Key Missing"
                )
            }
        }
    }

    private companion object {
        const val TAG = "CinePulseVM"
    }
}
