package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DownloadedMediaItem
import com.example.data.local.LocalLibraryRepository
import com.example.data.local.UpcomingReminder
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VideoDownloadManager
import com.example.data.local.WatchHistoryItem
import com.example.data.local.WatchlistItem
import com.example.data.local.sanitizeLocalDocId
import java.io.File
import com.example.data.model.ApiStatusInfo
import com.example.data.model.CaptionTrack
import com.example.data.model.CastMember
import com.example.data.model.CategoryChip
import com.example.data.model.ContentLanguage
import com.example.data.model.ContentSource
import com.example.data.model.FilterOptions
import com.example.data.model.HomeFeed
import com.example.data.model.MediaDetail
import com.example.data.model.MediaItem
import com.example.data.model.ReelItem
import com.example.data.model.SportsMatch
import com.example.data.model.StaffDetail
import com.example.data.model.StreamOption
import com.example.data.remote.CinePulseApiClient
import com.example.data.remote.CinePulseApiException
import com.example.data.remote.MovieBoxDirectClient
import com.example.data.remote.RemoteAppConfig
import com.example.data.remote.RemoteConfigRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String, val isApiKeyMissing: Boolean = false) : UiState<Nothing>
}

data class HomeUiState(
    val selectedTab: String = "All",
    val feedState: UiState<HomeFeed> = UiState.Loading,
    val filteredItems: List<MediaItem> = emptyList(),
    val isCategoryLoading: Boolean = false,
    val updates24h: List<MediaItem> = emptyList()
)

data class ExploreUiState(
    val query: String = "",
    val hasSubmittedSearch: Boolean = false,
    val suggestions: List<String> = emptyList(),
    val hotSearches: List<String> = emptyList(),
    val categories: List<CategoryChip> = emptyList(),
    val filterOptions: FilterOptions = FilterOptions(),
    val rankedCharts: Map<String, List<MediaItem>> = emptyMap(),
    val selectedCategory: String = "movies",
    val selectedGenre: String = "All",
    val selectedYear: String = "All",
    val selectedPlatform: String? = null,
    val selectedCategoryChip: CategoryChip? = null,
    val activeCatalogTitle: String = "Discover Catalog",
    val itemsState: UiState<List<MediaItem>> = UiState.Loading,
    val page: Int = 1,
    val canLoadMore: Boolean = true,
    val isLoadingMore: Boolean = false
)

data class ReelsUiState(
    val reelsState: UiState<List<ReelItem>> = UiState.Loading,
    val page: Int = 1,
    val isLoadingMore: Boolean = false
)

data class DetailUiState(
    val selectedItem: MediaItem? = null,
    val detailState: UiState<MediaDetail> = UiState.Loading,
    val isMovie: Boolean = true,
    val selectedSeason: Int = 1,
    val selectedEpisode: Int = 1,
    val streams: List<StreamOption> = emptyList(),
    val selectedStream: StreamOption? = null,
    val failedStreamUrls: Set<String> = emptySet(),
    val captions: List<CaptionTrack> = emptyList(),
    val selectedCaption: CaptionTrack? = null,
    val isStreamLoading: Boolean = false,
    val streamError: String? = null,
    val resumePositionMs: Long = 0L
)

data class RemoteConfigUiState(
    val config: RemoteAppConfig = RemoteAppConfig(),
    val isLoading: Boolean = false,
    val isLiveSynced: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val activeUrl: String = RemoteConfigRepository.DEFAULT_CONFIG_URL,
    val lastError: String? = null,
    val noticeDismissed: Boolean = false,
    val updateDismissed: Boolean = false
)

class CinePulseViewModel(
    private val apiClient: CinePulseApiClient,
    private val libraryRepository: LocalLibraryRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val downloadManager: VideoDownloadManager,
    private val remoteConfigRepository: RemoteConfigRepository = RemoteConfigRepository()
) : ViewModel() {

    private val _isDualSiteActive = MutableStateFlow(apiClient.isApiKeyConfigured)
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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val historyState: StateFlow<UiState<List<WatchHistoryItem>>> = libraryRepository.observeHistory()
        .map<List<WatchHistoryItem>, UiState<List<WatchHistoryItem>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing watch history", error)
            emit(UiState.Error(error.message ?: "Failed to load history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val remindersState: StateFlow<UiState<List<UpcomingReminder>>> = libraryRepository.observeReminders()
        .map<List<UpcomingReminder>, UiState<List<UpcomingReminder>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing reminders", error)
            emit(UiState.Error(error.message ?: "Failed to load reminders"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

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

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _remoteConfigState = MutableStateFlow(RemoteConfigUiState())
    val remoteConfigState: StateFlow<RemoteConfigUiState> = _remoteConfigState.asStateFlow()

    private var suggestJob: Job? = null
    private var detailJob: Job? = null
    private var streamJob: Job? = null
    private var staffJob: Job? = null
    private var lastSavedProgressMs: Long = -1L

    init {
        viewModelScope.launch {
            var initialized = false
            preferencesRepository.preferencesFlow.collect { prefs ->
                apiClient.updateRuntimeApiKey(prefs.customApiKey)
                _isDualSiteActive.value = apiClient.isApiKeyConfigured
                if (!initialized) {
                    initialized = true
                    launch { refreshRemoteConfig(showToast = false) }
                    loadHome()
                    launch {
                        delay(250)
                        loadExploreMetadata()
                        loadFilteredCatalog(reset = true)
                    }
                }
            }
        }
    }

    fun refreshRemoteConfig(showToast: Boolean = false) {
        viewModelScope.launch {
            _remoteConfigState.update { it.copy(isLoading = true) }
            val customUrl = preferences.value.remoteConfigUrl
            val result = remoteConfigRepository.fetchConfig(customUrl)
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
            if (result.isLiveSuccess && result.config.defaultSource.isNotBlank() && !preferences.value.hasLocalSourceOverride) {
                val targetSource = ContentSource.fromApi(result.config.defaultSource)
                if (targetSource != preferences.value.source) {
                    preferencesRepository.setSource(targetSource, markLocalOverride = false)
                    delay(60)
                    loadHome(forceRefresh = true)
                    loadFilteredCatalog(reset = true)
                }
            }
            if (showToast) {
                _toastMessage.value = if (result.isLiveSuccess) {
                    "Remote config synced"
                } else {
                    "Remote config offline (${result.errorMessage ?: "using defaults"})"
                }
            }
        }
    }

    fun updateRemoteConfigUrl(rawUrl: String) {
        viewModelScope.launch {
            val trimmed = rawUrl.trim()
            if (trimmed.isNotBlank() && !trimmed.startsWith("https://", ignoreCase = true)) {
                _toastMessage.value = "Remote config URL must start with https://"
                return@launch
            }
            preferencesRepository.setRemoteConfigUrl(trimmed)
            delay(50)
            refreshRemoteConfig(showToast = true)
        }
    }

    fun followRemoteSource() {
        viewModelScope.launch {
            preferencesRepository.clearLocalSourceOverride()
            val remoteSrc = _remoteConfigState.value.config.defaultSource
            if (remoteSrc.isNotBlank()) {
                preferencesRepository.setSource(ContentSource.fromApi(remoteSrc), markLocalOverride = false)
                delay(60)
                loadHome(forceRefresh = true)
                loadFilteredCatalog(reset = true)
            }
            _toastMessage.value = "Following remote default source"
        }
    }

    fun dismissRemoteNotice() {
        _remoteConfigState.update { it.copy(noticeDismissed = true) }
    }

    fun dismissUpdateDialog() {
        _remoteConfigState.update { it.copy(updateDismissed = true) }
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun updateCustomApiKey(key: String) {
        viewModelScope.launch {
            val cleaned = key.trim()
            preferencesRepository.setCustomApiKey(cleaned)
            apiClient.updateRuntimeApiKey(cleaned)
            val active = apiClient.isApiKeyConfigured
            _isDualSiteActive.value = active
            _toastMessage.value = if (active) {
                "Dual-Site activated (MovieBox + MovieLinkBD)"
            } else {
                "Using Direct MovieBox mode"
            }
            loadHome(forceRefresh = true)
            loadExploreMetadata()
            loadFilteredCatalog(reset = true)
            checkApiStatus()
        }
    }

    fun updateSource(source: ContentSource) {
        viewModelScope.launch {
            preferencesRepository.setSource(source)
            delay(60)
            loadHome()
            loadFilteredCatalog(reset = true)
        }
    }

    fun updateLanguage(language: ContentLanguage) {
        viewModelScope.launch {
            preferencesRepository.setLanguage(language)
            delay(60)
            loadHome()
        }
    }

    fun updateSafeMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSafeMode(enabled)
            delay(60)
            loadHome()
            loadExploreMetadata()
            loadFilteredCatalog(reset = true)
        }
    }

    fun loadHome(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val prefs = preferences.value
            _homeState.update { it.copy(feedState = UiState.Loading) }
            try {
                val updatesJob = launch {
                    val updates = runCatching { apiClient.getUpdates24h(prefs.source, prefs.safeMode) }
                        .getOrDefault(emptyList())
                    _homeState.update { it.copy(updates24h = updates) }
                }
                val feed = apiClient.getHome(prefs.source, prefs.language, prefs.safeMode, forceRefresh)
                _homeState.update { it.copy(feedState = UiState.Success(feed)) }
                updatesJob.join()
            } catch (e: CancellationException) {
                throw e
            } catch (e: CinePulseApiException) {
                _homeState.update {
                    it.copy(feedState = UiState.Error(e.message ?: "API error", e.isAuthMissing))
                }
            } catch (e: Exception) {
                _homeState.update {
                    it.copy(feedState = UiState.Error(e.localizedMessage ?: "Failed to load home feed"))
                }
            }
        }
    }

    fun selectHomeTab(tab: String) {
        _homeState.update { it.copy(selectedTab = tab) }
        if (tab == "All" || tab == "Live Sports" || tab == "Upcoming") {
            _homeState.update { it.copy(filteredItems = emptyList(), isCategoryLoading = false) }
            return
        }
        viewModelScope.launch {
            val prefs = preferences.value
            _homeState.update { it.copy(isCategoryLoading = true) }
            val catParam = when (tab) {
                "Movies" -> "movies"
                "Series" -> "tv"
                "Anime" -> "anime"
                "Dramas" -> "drama"
                else -> "movies"
            }
            val items = runCatching {
                apiClient.filterCatalog(
                    source = prefs.source,
                    category = catParam,
                    genre = "",
                    year = "",
                    page = 1,
                    safeMode = prefs.safeMode
                )
            }.getOrDefault(emptyList())
            _homeState.update { it.copy(filteredItems = items, isCategoryLoading = false) }
        }
    }

    fun loadExploreMetadata() {
        viewModelScope.launch {
            val prefs = preferences.value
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
            // Populate ranked top charts for Movie, Series, Anime, Drama in parallel
            listOf("movies", "tv", "anime", "drama").forEach { catKey ->
                launch {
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
                    if (items.isNotEmpty()) {
                        _exploreState.update { cur ->
                            cur.copy(rankedCharts = cur.rankedCharts + (catKey to items.take(12)))
                        }
                    }
                }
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
        _exploreState.update {
            it.copy(
                query = "",
                hasSubmittedSearch = false,
                suggestions = emptyList(),
                selectedPlatform = null,
                selectedCategoryChip = null,
                selectedGenre = "All",
                selectedYear = "All",
                activeCatalogTitle = "Discover Catalog"
            )
        }
    }

    fun onSearchQueryChanged(newQuery: String) {
        _exploreState.update {
            it.copy(
                query = newQuery,
                hasSubmittedSearch = if (newQuery.isBlank()) false else it.hasSubmittedSearch
            )
        }
        suggestJob?.cancel()
        if (newQuery.trim().length < 2) {
            _exploreState.update { it.copy(suggestions = emptyList()) }
            if (newQuery.isBlank()) {
                loadFilteredCatalog(reset = true)
            }
            return
        }
        suggestJob = viewModelScope.launch {
            delay(280)
            val prefs = preferences.value
            val suggestions = runCatching {
                apiClient.suggest(newQuery.trim(), prefs.source, prefs.safeMode, prefs.language.code)
            }.getOrDefault(emptyList())
            _exploreState.update { it.copy(suggestions = suggestions) }
        }
    }

    fun executeSearch(explicitQuery: String? = null) {
        val q = (explicitQuery ?: _exploreState.value.query).trim()
        if (q.isBlank()) {
            resetExploreToHub()
            loadFilteredCatalog(reset = true)
            return
        }
        _exploreState.update {
            it.copy(
                query = q,
                hasSubmittedSearch = true,
                suggestions = emptyList(),
                selectedPlatform = null,
                selectedCategoryChip = null,
                activeCatalogTitle = "Results for \"$q\"",
                itemsState = UiState.Loading,
                page = 1
            )
        }
        viewModelScope.launch {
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
        _exploreState.update {
            it.copy(
                query = "",
                suggestions = emptyList(),
                selectedPlatform = platformKey,
                selectedCategoryChip = null,
                activeCatalogTitle = if (platformKey != null) "$platformLabel Catalog" else "Discover Catalog",
                page = 1
            )
        }
        if (platformKey == null) {
            loadFilteredCatalog(reset = true)
            return
        }
        viewModelScope.launch {
            val prefs = preferences.value
            _exploreState.update { it.copy(itemsState = UiState.Loading) }
            try {
                val items = apiClient.getPlatformCatalog(platformKey, 1, prefs.safeMode, prefs.language.code)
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

    fun selectExploreCategoryChip(chip: CategoryChip) {
        val togglingOff = _exploreState.value.selectedCategoryChip?.id == chip.id
        if (togglingOff) {
            _exploreState.update {
                it.copy(selectedCategoryChip = null, activeCatalogTitle = "Discover Catalog")
            }
            loadFilteredCatalog(reset = true)
            return
        }
        _exploreState.update {
            it.copy(
                query = "",
                suggestions = emptyList(),
                selectedPlatform = null,
                selectedCategoryChip = chip,
                activeCatalogTitle = chip.name,
                itemsState = UiState.Loading,
                page = 1
            )
        }
        viewModelScope.launch {
            val prefs = preferences.value
            try {
                val items = apiClient.getCatalog(chip.path, 1, prefs.source, prefs.safeMode)
                _exploreState.update {
                    it.copy(itemsState = UiState.Success(items), canLoadMore = items.size >= 10)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CinePulseApiException) {
                _exploreState.update {
                    it.copy(itemsState = UiState.Error(e.message ?: "Failed to load catalog", e.isAuthMissing))
                }
            } catch (e: Exception) {
                _exploreState.update {
                    it.copy(itemsState = UiState.Error(e.localizedMessage ?: "Failed to load catalog"))
                }
            }
        }
    }

    fun updateFilter(category: String? = null, genre: String? = null, year: String? = null) {
        _exploreState.update {
            it.copy(
                query = "",
                selectedPlatform = null,
                selectedCategoryChip = null,
                selectedCategory = category ?: it.selectedCategory,
                selectedGenre = genre ?: it.selectedGenre,
                selectedYear = year ?: it.selectedYear,
                activeCatalogTitle = "Discover Catalog"
            )
        }
        loadFilteredCatalog(reset = true)
    }

    fun loadFilteredCatalog(reset: Boolean) {
        val state = _exploreState.value
        val nextPage = if (reset) 1 else state.page + 1
        if (!reset && (state.isLoadingMore || !state.canLoadMore)) return

        viewModelScope.launch {
            val prefs = preferences.value
            if (reset) {
                _exploreState.update { it.copy(itemsState = UiState.Loading, page = 1) }
            } else {
                _exploreState.update { it.copy(isLoadingMore = true) }
            }

            try {
                val fetched = when {
                    state.query.isNotBlank() -> apiClient.search(state.query, nextPage, prefs.source, prefs.safeMode, prefs.language.code)
                    state.selectedPlatform != null -> apiClient.getPlatformCatalog(state.selectedPlatform, nextPage, prefs.safeMode, prefs.language.code)
                    state.selectedCategoryChip != null -> apiClient.getCatalog(state.selectedCategoryChip.path, nextPage, prefs.source, prefs.safeMode)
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
                val currentList = if (reset) emptyList() else (state.itemsState as? UiState.Success)?.data.orEmpty()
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
        val state = _reelsState.value
        val nextPage = if (reset) 1 else state.page + 1
        if (!reset && state.isLoadingMore) return

        viewModelScope.launch {
            if (reset) {
                _reelsState.update { it.copy(reelsState = UiState.Loading, page = 1) }
            } else {
                _reelsState.update { it.copy(isLoadingMore = true) }
            }
            try {
                val items = apiClient.getReels(nextPage, preferences.value.safeMode, preferences.value.language.code)
                val existing = if (reset) emptyList() else (state.reelsState as? UiState.Success)?.data.orEmpty()
                _reelsState.update {
                    it.copy(
                        reelsState = UiState.Success((existing + items).distinctBy { r -> r.videoUrl }),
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

    fun openSportsMatch(match: SportsMatch) {
        if (match.streamUrl.startsWith("http")) {
            openMediaDetail(
                item = MediaItem(
                    id = match.id,
                    title = "${match.homeTeam} vs ${match.awayTeam}",
                    backdropUrl = match.homeLogo.ifBlank { match.awayLogo },
                    posterUrl = match.homeLogo.ifBlank { match.awayLogo },
                    mediaType = com.example.data.model.MediaCategoryType.MOVIE,
                    source = "sports",
                    description = "${match.league} • ${match.statusText}"
                ),
                directStreamUrl = match.streamUrl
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
        }
    }

    fun openMediaDetail(
        item: MediaItem,
        initialSeason: Int = 1,
        initialEpisode: Int = 1,
        resumeMs: Long = 0L,
        directStreamUrl: String = ""
    ) {
        detailJob?.cancel()
        streamJob?.cancel()
        lastSavedProgressMs = -1L

        val historyMatch = (historyState.value as? UiState.Success)?.data?.firstOrNull {
            it.id == sanitizeLocalDocId(item.id, item.title) || it.contentId == item.id
        }
        val initialIsMovie = item.mediaType == com.example.data.model.MediaCategoryType.MOVIE
        val startSeason = if (initialSeason > 1) initialSeason else (historyMatch?.season?.coerceAtLeast(1) ?: 1)
        val startEpisode = if (initialEpisode > 1) initialEpisode else (historyMatch?.episode?.coerceAtLeast(1) ?: 1)
        val startPos = if (resumeMs > 0L) resumeMs else (historyMatch?.positionMs ?: 0L)

        if (directStreamUrl.startsWith("http")) {
            val directOption = StreamOption(
                id = "direct_${item.id}",
                label = "Live Stream • HD",
                quality = "HD",
                url = directStreamUrl,
                format = if (directStreamUrl.contains(".m3u8", ignoreCase = true)) "HLS" else "MP4",
                headers = mapOf(
                    "User-Agent" to MovieBoxDirectClient.CHROME_USER_AGENT,
                    "Referer" to MovieBoxDirectClient.DEFAULT_REFERER
                )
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
        // Start fetching playable stream IMMEDIATELY in parallel with details for instant start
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
            val lang = preferences.value.language.code
            try {
                val detail = apiClient.getDetails(item, preferences.value.safeMode, lang)
                val resolvedIsMovie = detail.seasons.isEmpty() &&
                    detail.item.mediaType == com.example.data.model.MediaCategoryType.MOVIE
                val firstSeasonNum = detail.seasons.firstOrNull()?.seasonNumber ?: 1
                val firstEpNum = detail.seasons.firstOrNull()?.episodes?.firstOrNull()?.episode ?: 1
                val effectiveSeason = if (resolvedIsMovie) 0 else if (detail.seasons.any { it.seasonNumber == startSeason }) startSeason else firstSeasonNum
                val effectiveEpisode = if (resolvedIsMovie) 0 else if (startEpisode > 1) startEpisode else firstEpNum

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

                if (paramsMismatch) {
                    loadStreamForEpisode(
                        item = detail.item,
                        season = effectiveSeason,
                        episode = effectiveEpisode,
                        isMovie = resolvedIsMovie,
                        fallbackStreams = detail.streams
                    )
                } else if (detail.streams.isNotEmpty() && currentStreams.isEmpty() && !_detailState.value.isStreamLoading) {
                    _detailState.update {
                        it.copy(
                            streams = detail.streams,
                            selectedStream = detail.streams.first(),
                            captions = detail.captions,
                            selectedCaption = null,
                            isStreamLoading = false,
                            streamError = null
                        )
                    }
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
                        isStreamLoading = false
                    )
                }
            } catch (e: Exception) {
                _detailState.update {
                    it.copy(
                        detailState = UiState.Error(e.localizedMessage ?: "Failed to load details"),
                        isStreamLoading = false
                    )
                }
            }
        }
    }

    fun selectEpisode(season: Int, episode: Int) {
        val item = _detailState.value.selectedItem ?: return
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
                _detailState.update {
                    it.copy(
                        streams = resolvedStreams,
                        selectedStream = resolvedStreams.firstOrNull(),
                        failedStreamUrls = emptySet(),
                        captions = captions,
                        selectedCaption = null,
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

                // Load subtitles asynchronously in background so video playback starts with ZERO delay!
                if (captions.isEmpty() && resolvedStreams.isNotEmpty() && item.id.isNotBlank()) {
                    val firstStreamId = resolvedStreams.firstOrNull { !it.id.startsWith("stream_") }?.id.orEmpty()
                    if (firstStreamId.isNotBlank()) {
                        launch {
                            val bgCaptions = runCatching {
                                apiClient.getCaptions(item.id, firstStreamId, item.detailPath)
                            }.getOrDefault(emptyList())
                            if (bgCaptions.isNotEmpty()) {
                                _detailState.update { cur ->
                                    if (cur.selectedItem?.id == item.id && cur.captions.isEmpty()) {
                                        cur.copy(captions = bgCaptions)
                                    } else {
                                        cur
                                    }
                                }
                            }
                        }
                    }
                }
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
     * - On HTTP 429 (CDN rate-limit), marks ALL streams on that exact throttled host as skipped
     *   and ONLY auto-switches to a stream on a DIFFERENT host (e.g., Worker proxy or MLBD mirror),
     *   preventing rapid 1080p -> 720p -> 480p -> 360p retry storms on the same 429 host.
     * - On other errors, prefers a different host first, then falls back to the next untried stream.
     */
    fun fallbackToNextStream(failedStream: StreamOption, httpCode: Int? = null): Boolean {
        val current = _detailState.value
        val failedHost = runCatching { Uri.parse(failedStream.url).host?.lowercase().orEmpty() }.getOrDefault("")
        val updatedFailed = current.failedStreamUrls + failedStream.url
        val remaining = current.streams.filter { it.url !in updatedFailed }

        // Always prefer a genuinely different CDN host first, then try remaining stream URLs
        val next = remaining.firstOrNull { candidate ->
            val candidateHost = runCatching { Uri.parse(candidate.url).host?.lowercase().orEmpty() }.getOrDefault("")
            candidateHost.isNotBlank() && candidateHost != failedHost
        } ?: remaining.firstOrNull()

        return if (next != null) {
            _detailState.update {
                it.copy(
                    failedStreamUrls = updatedFailed,
                    selectedStream = next
                )
            }
            _toastMessage.value = "Switching server to ${next.label}…"
            true
        } else {
            _detailState.update { it.copy(failedStreamUrls = updatedFailed) }
            false
        }
    }

    fun selectCaptionTrack(track: CaptionTrack?) {
        _detailState.update { it.copy(selectedCaption = track) }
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

    fun onPlaybackProgress(positionMs: Long, durationMs: Long) {
        val state = _detailState.value
        val item = state.selectedItem ?: return
        if (durationMs <= 0L || positionMs < 3000L) return
        if (lastSavedProgressMs >= 0L && kotlin.math.abs(positionMs - lastSavedProgressMs) < 15_000L) return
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
                _toastMessage.value = if (added) "Added \"${item.title}\" to My List" else "Removed from My List"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not update watchlist"
            }
        }
    }

    fun removeHistoryItem(docId: String) {
        viewModelScope.launch {
            libraryRepository.removeHistoryItem(docId).onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not remove history item"
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            libraryRepository.clearAllHistory().onSuccess {
                _toastMessage.value = "Watch history cleared"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not clear history"
            }
        }
    }

    fun toggleReminder(item: MediaItem) {
        val docId = sanitizeLocalDocId(item.id, item.title)
        val booked = (remindersState.value as? UiState.Success)?.data
            ?.any { it.id == docId || it.contentId == item.id } == true
        viewModelScope.launch {
            libraryRepository.toggleReminder(item, booked).onSuccess { nowBooked ->
                _toastMessage.value = if (nowBooked) "Reminder set for ${item.title}" else "Reminder removed"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not update reminder"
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
            episode = current.selectedEpisode
        )
        result.onSuccess {
            val epTag = if (!current.isMovie) " (S${current.selectedSeason} E${current.selectedEpisode})" else ""
            _toastMessage.value = "Downloading \"${item.title}\"$epTag in ${stream.quality.ifBlank { "HD" }}"
        }.onFailure { err ->
            _toastMessage.value = err.localizedMessage ?: "Cannot download this stream"
        }
    }

    fun pauseOfflineDownload(downloadId: String) {
        downloadManager.pauseDownload(downloadId)
        _toastMessage.value = "Download paused"
    }

    fun retryOfflineDownload(item: DownloadedMediaItem) {
        downloadManager.retryDownload(item)
        _toastMessage.value = "Resuming \"${item.title}\"…"
    }

    fun deleteOfflineDownload(downloadId: String) {
        downloadManager.deleteDownload(downloadId)
        _toastMessage.value = "Removed downloaded video"
    }

    fun clearAllDownloads() {
        downloadManager.deleteAllDownloads()
        _toastMessage.value = "All offline downloads cleared"
    }

    fun openOfflineDownload(download: DownloadedMediaItem) {
        val localFile = File(download.localFilePath)
        if (!localFile.exists() || localFile.length() <= 0L) {
            _toastMessage.value = "Offline video file not found. Tap Retry to download again."
            return
        }
        detailJob?.cancel()
        streamJob?.cancel()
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
        const val STOP_TIMEOUT_MS = 5000L
    }
}
