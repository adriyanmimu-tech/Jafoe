package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.local.UpcomingReminder
import com.example.data.local.UserPreferences
import com.example.data.local.WatchHistoryItem
import com.example.data.local.WatchlistItem
import com.example.data.local.sanitizeLocalDocId
import com.example.data.model.ContentSource
import com.example.data.model.HomeFeed
import com.example.data.model.MediaCategoryType
import com.example.data.model.MediaItem
import com.example.data.model.SportsMatch
import com.example.data.remote.RemoteAppConfig
import com.example.ui.components.ApiErrorOrKeyCard
import com.example.ui.components.CategoryBannerChip
import com.example.ui.components.ContinueWatchingCard
import com.example.ui.components.EmptyLibraryCard
import com.example.ui.components.HeroBannerCarousel
import com.example.ui.components.HeroLoadingSkeleton
import com.example.ui.components.PosterCard
import com.example.ui.components.ProvideCinemaShimmer
import com.example.ui.components.RemoteNoticeBanner
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.ShimmerPosterRow
import com.example.ui.components.SportsMatchCard
import com.example.ui.components.UpcomingReleaseCard
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaGradientColors
import com.example.ui.theme.CinemaPeach
import com.example.ui.theme.CinemaTintedSurface
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.GlassHairline
import com.example.ui.theme.GlassPillSurface
import com.example.ui.theme.GlassSoftRim
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.HomeUiState
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay

private val HomeTopTabs = listOf(
    "All" to R.string.home_tab_all,
    "Movies" to R.string.home_tab_movies,
    "Series" to R.string.home_tab_series,
    "Anime" to R.string.home_tab_anime,
    "Dramas" to R.string.home_tab_dramas,
    "Natok" to R.string.home_tab_natok,
    "Music" to R.string.home_tab_music,
    "Live Sports" to R.string.home_tab_sports,
    "Upcoming" to R.string.home_tab_upcoming
)

private val MovieSubTabs = listOf("Cinema", "TOP Movies", "New Bengali", "Bollywood")
private val SeriesSubTabs = listOf("Top Series", "Anime", "Asian Drama", "Indian Drama")

@Composable
fun HomeScreen(
    homeState: HomeUiState,
    preferences: UserPreferences,
    watchlist: List<WatchlistItem>,
    history: List<WatchHistoryItem>,
    reminders: List<UpcomingReminder>,
    onSelectTab: (String) -> Unit,
    onCycleSource: (ContentSource) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMedia: (MediaItem) -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit,
    onToggleWatchlist: (MediaItem) -> Unit,
    onToggleReminder: (MediaItem) -> Unit,
    onSportsClick: (SportsMatch) -> Unit,
    onRetry: () -> Unit,
    onSelectSportsLeague: (String) -> Unit = {},
    onSelectMovieSubTab: (String) -> Unit = {},
    onSelectSeriesSubTab: (String) -> Unit = {},
    onOpenSection: (title: String, categoryPath: String, items: List<MediaItem>) -> Unit = { _, _, _ -> },
    activeNoticeConfig: RemoteAppConfig? = null,
    onDismissNotice: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val watchlistIds = remember(watchlist) {
        watchlist.map { it.contentId }.toSet() + watchlist.map { it.id }.toSet()
    }
    val reminderIds = remember(reminders) {
        reminders.map { it.contentId }.toSet() + reminders.map { it.id }.toSet()
    }

    val listState = rememberLazyListState()
    val selectedMovieSubTab = homeState.selectedMovieSubTab
    val selectedSeriesSubTab = homeState.selectedSeriesSubTab

    val successFeed = (homeState.feedState as? UiState.Success)?.data
    val isFullHomeWithHero = homeState.selectedTab == "All" &&
        (homeState.feedState is UiState.Loading || successFeed?.banners?.isNotEmpty() == true)

    val context = LocalContext.current
    LaunchedEffect(successFeed) {
        val feed = successFeed ?: return@LaunchedEffect
        val loader = Coil.imageLoader(context)
        feed.banners.firstOrNull()?.let { firstBanner ->
            val heroUrl = firstBanner.backdropUrl.ifBlank { firstBanner.posterUrl }.trim()
            if (heroUrl.isNotBlank()) {
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(heroUrl)
                        .memoryCacheKey(heroUrl)
                        .diskCacheKey(heroUrl)
                        .size(840, 560)
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .allowHardware(true)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                )
            }
        }
        val firstVisiblePosters = (feed.trendingItems.take(6) + feed.sections.take(2).flatMap { it.items.take(5) })
            .distinctBy { it.posterUrl }
            .take(10)
        firstVisiblePosters.forEach { posterItem ->
            val url = posterItem.posterUrl.ifBlank { posterItem.backdropUrl }.trim()
            if (url.isNotBlank()) {
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .memoryCacheKey(url)
                        .diskCacheKey(url)
                        .size(260, 390)
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .allowHardware(true)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                )
            }
        }
    }

    val heroPool = remember(successFeed) {
        if (successFeed == null) {
            emptyList()
        } else {
            val trending = successFeed.trendingItems
            val sections = successFeed.sections.flatMap { it.items }
            (trending + sections).distinctBy { "${it.source.lowercase()}:${it.id}" }
        }
    }
    val genrePreviews = remember(heroPool) {
        heroPool.mapNotNull { it.posterUrl.ifBlank { null } }
    }

    val trendingMovies = remember(successFeed, heroPool, selectedMovieSubTab, homeState.subTabMovies) {
        if (selectedMovieSubTab != "Cinema" && homeState.subTabMovies.isNotEmpty()) {
            homeState.subTabMovies.take(15)
        } else {
            // Preserve true trending order first before topping up from sections
            val orderedTrending = successFeed?.trendingItems.orEmpty()
            val prioritizedPool = (orderedTrending + heroPool)
                .distinctBy { it.title.lowercase().trim() }
            val moviesOnly = prioritizedPool.filter {
                it.mediaType == MediaCategoryType.MOVIE ||
                    (it.mediaType != MediaCategoryType.SERIES &&
                        it.mediaType != MediaCategoryType.ANIME &&
                        it.mediaType != MediaCategoryType.DRAMA)
            }.ifEmpty { prioritizedPool }
            when (selectedMovieSubTab) {
                "New Bengali" -> moviesOnly.filter {
                    it.title.contains("bengali", true) ||
                        it.title.contains("bangla", true) ||
                        it.languageBadge.contains("ben", true) ||
                        it.source.equals("movielinkbd", true)
                }.ifEmpty { moviesOnly }
                "Bollywood" -> moviesOnly.filter {
                    it.title.contains("hindi", true) ||
                        it.languageBadge.contains("hindi", true) ||
                        it.country.contains("india", true)
                }.ifEmpty { moviesOnly }
                "TOP Movies" -> moviesOnly.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
                else -> moviesOnly
            }.take(12)
        }
    }

    val trendingSeries = remember(successFeed, heroPool, selectedSeriesSubTab, homeState.subTabSeries) {
        if (selectedSeriesSubTab != "Top Series" && homeState.subTabSeries.isNotEmpty()) {
            homeState.subTabSeries.take(15)
        } else {
            val orderedTrending = successFeed?.trendingItems.orEmpty()
            val prioritizedPool = (orderedTrending + heroPool)
                .distinctBy { it.title.lowercase().trim() }
            val seriesOnly = prioritizedPool.filter {
                it.mediaType == MediaCategoryType.SERIES ||
                    it.mediaType == MediaCategoryType.ANIME ||
                    it.mediaType == MediaCategoryType.DRAMA
            }
            when (selectedSeriesSubTab) {
                "Anime" -> seriesOnly.filter {
                    it.mediaType == MediaCategoryType.ANIME ||
                        it.genres.any { g -> g.contains("anim", true) }
                }.ifEmpty { seriesOnly }
                "Asian Drama" -> seriesOnly.filter {
                    it.country.contains("korea", true) ||
                        it.country.contains("china", true) ||
                        it.genres.any { g -> g.contains("drama", true) }
                }.ifEmpty { seriesOnly }
                "Indian Drama" -> seriesOnly.filter {
                    it.country.contains("india", true) ||
                        it.languageBadge.contains("hindi", true)
                }.ifEmpty { seriesOnly }
                else -> seriesOnly.ifEmpty { prioritizedPool.reversed() }
            }.take(12)
        }
    }

    // Items not yet shown in Trending Movies / Series so bottom Most Popular stays clean & non-repetitive
    val unseenPopularPool = remember(heroPool, trendingMovies, trendingSeries) {
        val shownKeys = (trendingMovies + trendingSeries).map { it.title.lowercase().trim() }.toSet()
        heroPool.filterNot { it.title.lowercase().trim() in shownKeys }
            .ifEmpty { heroPool }
            .distinctBy { it.title.lowercase().trim() }
    }

    val leagueTabs = remember(successFeed?.sportsMatches, homeState.sportsLeagues) {
        val fromMatches = successFeed?.sportsMatches.orEmpty().map { it.league.trim() }.filter { it.isNotBlank() }
        (listOf("All") + (fromMatches + homeState.sportsLeagues).distinct()).take(16)
    }

    val filteredMatches = remember(successFeed?.sportsMatches, homeState.selectedSportsLeague) {
        val matches = successFeed?.sportsMatches.orEmpty()
        if (homeState.selectedSportsLeague == "All") {
            matches
        } else {
            matches.filter { it.league.contains(homeState.selectedSportsLeague, ignoreCase = true) }
        }
    }

    val seeAllText = stringResource(R.string.see_all)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = if (isFullHomeWithHero) 0.dp else 132.dp,
                bottom = 118.dp
            )
        ) {
            when (val feedState = homeState.feedState) {
                is UiState.Loading -> {
                    item(key = "loading_hero") {
                        HeroLoadingSkeleton()
                    }
                }

                is UiState.Error -> {
                    item(key = "home_error") {
                        Spacer(modifier = Modifier.height(140.dp))
                        ApiErrorOrKeyCard(
                            message = feedState.message,
                            isApiKeyMissing = feedState.isApiKeyMissing,
                            onRetry = onRetry
                        )
                    }
                }

                is UiState.Success -> {
                    val feed: HomeFeed = feedState.data

                    when (homeState.selectedTab) {
                        "Live Sports" -> {
                            item(key = "sports_only_header") {
                                SectionHeaderRow(title = stringResource(R.string.live_sports))
                                Spacer(modifier = Modifier.height(12.dp))
                                if (leagueTabs.size > 1) {
                                    ModernSubFilterRow(
                                        tabs = leagueTabs,
                                        selected = homeState.selectedSportsLeague,
                                        onSelect = onSelectSportsLeague
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                            }
                            if (filteredMatches.isEmpty()) {
                                item(key = "sports_empty") {
                                    EmptyLibraryCard(
                                        icon = CinedorIcons.LiveTv,
                                        title = if (homeState.selectedSportsLeague == "All") {
                                            "No live matches right now"
                                        } else {
                                            "No active matches in ${homeState.selectedSportsLeague}"
                                        },
                                        subtitle = "Check back closer to kickoff for live streams and scores."
                                    )
                                }
                            } else {
                                items(filteredMatches, key = { it.id }) { match ->
                                    SportsMatchCard(
                                        match = match,
                                        cardWidth = null,
                                        onClick = { onSportsClick(match) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        "Upcoming" -> {
                            item(key = "upcoming_only_header") {
                                SectionHeaderRow(title = stringResource(R.string.coming_soon))
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                            if (feed.upcomingItems.isEmpty()) {
                                item(key = "upcoming_empty") {
                                    EmptyLibraryCard(
                                        icon = CinedorIcons.NotificationsNone,
                                        title = "No upcoming premieres listed yet",
                                        subtitle = "Pull down or tap another category to explore trending releases."
                                    )
                                }
                            } else {
                                val rows = feed.upcomingItems.chunked(3)
                                itemsIndexed(
                                    rows,
                                    key = { idx, row -> "up_row_${idx}_${row.firstOrNull()?.id.orEmpty()}" }
                                ) { _, rowItems ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowItems.forEach { item ->
                                            val docId = sanitizeLocalDocId(item.id, item.title)
                                            UpcomingReleaseCard(
                                                item = item,
                                                isReminded = reminderIds.contains(item.id) || reminderIds.contains(docId),
                                                onToggleReminder = { onToggleReminder(item) },
                                                onClick = { onOpenMedia(item) },
                                                cardWidth = null,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(3 - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        "Movies", "Series", "Anime", "Dramas", "Natok", "Music" -> {
                            item(key = "filtered_header") {
                                SectionHeaderRow(
                                    title = when (homeState.selectedTab) {
                                        "Natok" -> "Bangla Natok & Drama"
                                        "Music" -> "Bangla & Hindi Songs"
                                        else -> "Top ${homeState.selectedTab}"
                                    }
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                            if (homeState.isCategoryLoading) {
                                item(key = "cat_shimmer") {
                                    ProvideCinemaShimmer {
                                        ShimmerPosterRow()
                                        Spacer(modifier = Modifier.height(14.dp))
                                        ShimmerPosterRow()
                                    }
                                }
                            } else if (homeState.filteredItems.isEmpty()) {
                                item(key = "cat_empty") {
                                    EmptyLibraryCard(
                                        icon = CinedorIcons.Movie,
                                        title = "No ${homeState.selectedTab} found on this server",
                                        subtitle = "Try switching to All Servers at the top or open Explore to search."
                                    )
                                }
                            } else {
                                val rows = homeState.filteredItems.chunked(3)
                                itemsIndexed(
                                    rows,
                                    key = { idx, row -> "cat_${homeState.selectedTab}_${idx}_${row.firstOrNull()?.id.orEmpty()}" }
                                ) { _, rowItems ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowItems.forEach { media ->
                                            PosterCard(
                                                item = media,
                                                onClick = { onOpenMedia(media) },
                                                cardWidth = null,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(3 - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            if (feed.banners.isNotEmpty()) {
                                item(key = "hero_banner") {
                                    HeroBannerCarousel(
                                        banners = feed.banners,
                                        watchlistIds = watchlistIds,
                                        onPlayClick = onOpenMedia,
                                        onToggleWatchlist = onToggleWatchlist
                                    )
                                    Spacer(modifier = Modifier.height(18.dp))
                                }
                            } else {
                                item(key = "top_spacer") {
                                    Spacer(modifier = Modifier.height(132.dp))
                                }
                            }

                            if (activeNoticeConfig != null) {
                                item(key = "remote_notice_banner") {
                                    RemoteNoticeBanner(
                                        config = activeNoticeConfig,
                                        onDismiss = onDismissNotice
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                }
                            }

                            if (history.isNotEmpty()) {
                                item(key = "continue_watching_shelf") {
                                    SectionHeaderRow(title = stringResource(R.string.continue_watching))
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(history.take(10), key = { "cw_${it.id}" }) { entry ->
                                            ContinueWatchingCard(
                                                history = entry,
                                                onClick = { onResumeHistory(entry) }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(22.dp))
                                }
                            }

                            if (feed.sportsMatches.isNotEmpty()) {
                                item(key = "live_sports_shelf") {
                                    SectionHeaderRow(
                                        title = stringResource(R.string.live_sports),
                                        actionLabel = seeAllText,
                                        onActionClick = { onSelectTab("Live Sports") }
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(feed.sportsMatches.take(10), key = { it.id }) { match ->
                                            SportsMatchCard(match = match, onClick = { onSportsClick(match) })
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }

                            if (trendingMovies.isNotEmpty() || homeState.isSubTabMoviesLoading) {
                                item(key = "trending_movies_ranked") {
                                    SectionHeaderRow(
                                        title = stringResource(R.string.trending_movies),
                                        actionLabel = seeAllText,
                                        onActionClick = { onSelectTab("Movies") }
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    ModernSubFilterRow(
                                        tabs = MovieSubTabs,
                                        selected = selectedMovieSubTab,
                                        onSelect = onSelectMovieSubTab
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    if (homeState.isSubTabMoviesLoading) {
                                        ProvideCinemaShimmer { ShimmerPosterRow() }
                                    } else if (trendingMovies.isEmpty()) {
                                        Text(
                                            text = "No titles available for $selectedMovieSubTab right now.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                        )
                                    } else {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                                        ) {
                                            itemsIndexed(
                                                trendingMovies,
                                                key = { idx, item -> "tm_${selectedMovieSubTab}_${item.id}_$idx" }
                                            ) { idx, item ->
                                                PosterCard(
                                                    item = item,
                                                    rankNumber = idx + 1,
                                                    onClick = { onOpenMedia(item) }
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }

                            if (trendingSeries.isNotEmpty() || homeState.isSubTabSeriesLoading) {
                                item(key = "trending_series_ranked") {
                                    SectionHeaderRow(
                                        title = stringResource(R.string.trending_series),
                                        actionLabel = seeAllText,
                                        onActionClick = { onSelectTab("Series") }
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    ModernSubFilterRow(
                                        tabs = SeriesSubTabs,
                                        selected = selectedSeriesSubTab,
                                        onSelect = onSelectSeriesSubTab
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    if (homeState.isSubTabSeriesLoading) {
                                        ProvideCinemaShimmer { ShimmerPosterRow() }
                                    } else if (trendingSeries.isEmpty()) {
                                        Text(
                                            text = "No titles available for $selectedSeriesSubTab right now.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                        )
                                    } else {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                                        ) {
                                            itemsIndexed(
                                                trendingSeries,
                                                key = { idx, item -> "ts_${selectedSeriesSubTab}_${item.id}_$idx" }
                                            ) { idx, item ->
                                                PosterCard(
                                                    item = item,
                                                    rankNumber = idx + 1,
                                                    onClick = { onOpenMedia(item) }
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }

                                item(key = "moviebox_categories_strip") {
                                SectionHeaderRow(title = stringResource(R.string.browse_genres))
                                Spacer(modifier = Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        CategoryBannerChip(
                                            label = "Explore All",
                                            previewImageUrl = genrePreviews.getOrNull(0),
                                            accentColors = listOf(Color(0xFF3A1228), Color(0xFF141122)),
                                            onClick = onOpenSearch
                                        )
                                    }
                                    item {
                                        CategoryBannerChip(
                                            label = "Blockbusters",
                                            previewImageUrl = genrePreviews.getOrNull(1),
                                            accentColors = listOf(Color(0xFF421633), Color(0xFF181124)),
                                            onClick = { onSelectTab("Movies") }
                                        )
                                    }
                                    item {
                                        CategoryBannerChip(
                                            label = "Bangla Natok",
                                            previewImageUrl = genrePreviews.getOrNull(2),
                                            accentColors = listOf(Color(0xFF2B1845), Color(0xFF131326)),
                                            onClick = { onSelectTab("Natok") }
                                        )
                                    }
                                    item {
                                        CategoryBannerChip(
                                            label = "Songs & Music",
                                            previewImageUrl = genrePreviews.getOrNull(3),
                                            accentColors = listOf(Color(0xFF47152D), Color(0xFF191224)),
                                            onClick = { onSelectTab("Music") }
                                        )
                                    }
                                    item {
                                        CategoryBannerChip(
                                            label = "Asian Dramas",
                                            previewImageUrl = genrePreviews.getOrNull(4),
                                            accentColors = listOf(Color(0xFF2E163B), Color(0xFF141322)),
                                            onClick = { onSelectTab("Dramas") }
                                        )
                                    }
                                    item {
                                        CategoryBannerChip(
                                            label = "Top Anime",
                                            previewImageUrl = genrePreviews.getOrNull(5),
                                            accentColors = listOf(Color(0xFF182447), Color(0xFF111526)),
                                            onClick = { onSelectTab("Anime") }
                                        )
                                    }
                                    item {
                                        CategoryBannerChip(
                                            label = "Binge Series",
                                            previewImageUrl = genrePreviews.getOrNull(6),
                                            accentColors = listOf(Color(0xFF122E2C), Color(0xFF111622)),
                                            onClick = { onSelectTab("Series") }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(24.dp))
                            }

                            if (homeState.updates24h.isNotEmpty()) {
                                item(key = "updates_24h") {
                                    SectionHeaderRow(
                                        title = stringResource(R.string.fresh_24h),
                                        actionLabel = seeAllText,
                                        onActionClick = {
                                            onOpenSection("Fresh in Last 24h", "", homeState.updates24h)
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                                    ) {
                                        items(
                                            homeState.updates24h.take(15),
                                            key = { "u24_${it.source}_${it.id}" }
                                        ) { item ->
                                            PosterCard(item = item, onClick = { onOpenMedia(item) })
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }

                            items(feed.sections, key = { it.id }) { section ->
                                SectionHeaderRow(
                                    title = section.title,
                                    actionLabel = seeAllText,
                                    onActionClick = {
                                        onOpenSection(section.title, section.categoryPath, section.items)
                                    }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                                ) {
                                    itemsIndexed(
                                        section.items.take(15),
                                        key = { idx, item -> "${section.id}_${item.id}_$idx" }
                                    ) { idx, item ->
                                        PosterCard(
                                            item = item,
                                            rankNumber = if (section.isRanked && idx < 10) idx + 1 else null,
                                            onClick = { onOpenMedia(item) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(24.dp))
                            }

                            if (feed.upcomingItems.isNotEmpty()) {
                                item(key = "coming_soon_shelf") {
                                    SectionHeaderRow(
                                        title = stringResource(R.string.coming_soon),
                                        actionLabel = seeAllText,
                                        onActionClick = { onSelectTab("Upcoming") }
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                                    ) {
                                        items(feed.upcomingItems.take(12), key = { "up_${it.id}" }) { item ->
                                            val docId = sanitizeLocalDocId(item.id, item.title)
                                            UpcomingReleaseCard(
                                                item = item,
                                                isReminded = reminderIds.contains(item.id) || reminderIds.contains(docId),
                                                onToggleReminder = { onToggleReminder(item) },
                                                onClick = { onOpenMedia(item) }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }

                            if (unseenPopularPool.size >= 6) {
                                item(key = "most_trending_header") {
                                    SectionHeaderRow(title = stringResource(R.string.most_popular))
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                                val popularRows = unseenPopularPool.take(18).chunked(3)
                                itemsIndexed(
                                    popularRows,
                                    key = { idx, row -> "pop_${idx}_${row.firstOrNull()?.id.orEmpty()}" }
                                ) { _, rowItems ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowItems.forEach { media ->
                                            PosterCard(
                                                item = media,
                                                onClick = { onOpenMedia(media) },
                                                cardWidth = null,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(3 - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingHomeTopBar(
            listState = listState,
            isFullHomeWithHero = isFullHomeWithHero,
            successFeed = successFeed,
            selectedTab = homeState.selectedTab,
            source = preferences.source,
            onCycleSource = onCycleSource,
            onOpenSearch = onOpenSearch,
            onSelectTab = onSelectTab,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun FloatingHomeTopBar(
    listState: LazyListState,
    isFullHomeWithHero: Boolean,
    successFeed: HomeFeed?,
    selectedTab: String,
    source: ContentSource,
    onCycleSource: (ContentSource) -> Unit,
    onOpenSearch: () -> Unit,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 90 }
    }

    val tickerTitles = remember(successFeed) {
        val titles = (successFeed?.trendingItems.orEmpty() + successFeed?.banners.orEmpty())
            .map { it.title }
            .distinct()
            .take(10)
        titles.ifEmpty { listOf("Solo Leveling", "Squid Game", "Demon Slayer", "Avengers: Infinity War") }
    }
    var tickerIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(tickerTitles) {
        while (true) {
            delay(3400)
            tickerIndex = (tickerIndex + 1) % tickerTitles.size
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isScrolled || !isFullHomeWithHero) {
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBackground.copy(alpha = 0.98f),
                            ObsidianBackground.copy(alpha = 0.92f),
                            ObsidianBackground.copy(alpha = 0.0f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBackground.copy(alpha = 0.84f),
                            ObsidianBackground.copy(alpha = 0.42f),
                            Color.Transparent
                        )
                    )
                }
            )
            .statusBarsPadding()
            .padding(top = 8.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Clean Unified CineNova Brand Pill (merges all sources together without Server 1/2 split)
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(if (isScrolled) ObsidianCard.copy(alpha = 0.96f) else GlassPillSurface)
                    .border(
                        width = 0.9.dp,
                        color = GlassHairline,
                        shape = CircleShape
                    )
                    .padding(start = 5.dp, end = 12.dp)
                    .testTag("source_switcher_chip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.cinenova_logo),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .border(0.75.dp, GlassHairline, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(LiveEmerald)
                )
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1
                )
            }

            // Frosted Glass Search Pill
            Surface(
                shape = CircleShape,
                color = if (isScrolled) ObsidianCard.copy(alpha = 0.96f) else GlassPillSurface,
                border = BorderStroke(
                    width = 0.9.dp,
                    color = if (isScrolled) GlassHairline else Color.White.copy(alpha = 0.20f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clickable(onClick = onOpenSearch)
                    .testTag("home_search_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 13.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.search_action),
                        tint = CinemaPeach,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = tickerTitles[tickerIndex % tickerTitles.size],
                            transitionSpec = {
                                (slideInVertically { it } + fadeIn()) togetherWith
                                    (slideOutVertically { -it } + fadeOut())
                            },
                            label = "search_ticker"
                        ) { currentTitle ->
                            Text(
                                text = currentTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = TextPrimary.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(CinemaGradientColors))
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.search_action),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            ),
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(HomeTopTabs) { (tabKey, labelRes) ->
                val selected = selectedTab == tabKey
                val label = stringResource(labelRes)
                val pillBrush = if (selected) {
                    Brush.horizontalGradient(CinemaGradientColors)
                } else {
                    val base = if (isScrolled) ObsidianCard.copy(alpha = 0.92f) else ObsidianSurfaceVariant.copy(alpha = 0.70f)
                    Brush.horizontalGradient(listOf(base, base))
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillBrush)
                        .border(
                            width = 0.85.dp,
                            color = if (selected) CinemaCoral.copy(alpha = 0.65f) else GlassSoftRim,
                            shape = CircleShape
                        )
                        .clickable { onSelectTab(tabKey) }
                        .padding(horizontal = 15.dp, vertical = 7.dp)
                        .testTag("home_tab_${tabKey.lowercase().replace(" ", "_")}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = 13.sp
                        ),
                        color = TextPrimary.copy(alpha = if (selected) 1f else 0.86f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModernSubFilterRow(
    tabs: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(tabs) { tab ->
            val isSelected = selected == tab
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) CinemaTintedSurface else ObsidianCard)
                    .border(
                        width = 0.8.dp,
                        color = if (isSelected) CinemaCoral.copy(alpha = 0.68f) else GlassSoftRim,
                        shape = CircleShape
                    )
                    .clickable { onSelect(tab) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = tab,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.5.sp
                    ),
                    color = if (isSelected) CinemaPeach else TextSecondary
                )
            }
        }
    }
}
