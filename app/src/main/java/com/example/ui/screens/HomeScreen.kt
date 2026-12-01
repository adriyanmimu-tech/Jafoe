package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import com.example.ui.components.HeroBannerCarousel
import com.example.ui.components.PosterCard
import com.example.ui.components.RemoteNoticeBanner
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.ShimmerPosterRow
import com.example.ui.components.SportsMatchCard
import com.example.ui.components.UpcomingReleaseCard
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinedorGradientColors
import com.example.ui.theme.CinedorMagenta
import com.example.ui.theme.CinedorPink
import com.example.ui.theme.CinedorTintedSurface
import com.example.ui.theme.CinedorViolet
import com.example.ui.theme.GlassHairline
import com.example.ui.theme.GlassPillSurface
import com.example.ui.theme.GlassSoftRim
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.HomeUiState
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay

private val HomeTopTabs = listOf(
    "All" to "Trending",
    "Movies" to "Movies",
    "Series" to "TV Series",
    "Anime" to "Anime",
    "Dramas" to "Dramas",
    "Live Sports" to "Sports",
    "Upcoming" to "Upcoming"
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
    val watchlistIds = watchlist.map { it.contentId }.toSet() + watchlist.map { it.id }.toSet()
    val reminderIds = reminders.map { it.contentId }.toSet() + reminders.map { it.id }.toSet()

    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 90 }
    }

    val selectedMovieSubTab = homeState.selectedMovieSubTab
    val selectedSeriesSubTab = homeState.selectedSeriesSubTab

    val tickerTitles = remember(homeState.feedState) {
        val feed = (homeState.feedState as? UiState.Success)?.data
        val titles = (feed?.trendingItems.orEmpty() + feed?.banners.orEmpty())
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

    val isFullHomeWithHero = homeState.selectedTab == "All" &&
        (homeState.feedState as? UiState.Success)?.data?.banners?.isNotEmpty() == true

    val context = LocalContext.current
    val successFeed = (homeState.feedState as? UiState.Success)?.data

    // Immediately warm Coil memory + disk cache for hero #0 & first visible posters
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

    val allPool = remember(successFeed) {
        if (successFeed == null) {
            emptyList()
        } else {
            (successFeed.trendingItems + successFeed.sections.flatMap { it.items })
                .distinctBy { "${it.source.lowercase()}:${it.id}" }
        }
    }
    val trendingMovies = remember(allPool, selectedMovieSubTab, homeState.subTabMovies) {
        if (selectedMovieSubTab != "Cinema" && homeState.subTabMovies.isNotEmpty()) {
            homeState.subTabMovies.take(12)
        } else {
            val moviesOnly = allPool.filter { it.mediaType == MediaCategoryType.MOVIE }.ifEmpty { allPool }
            when (selectedMovieSubTab) {
                "New Bengali" -> moviesOnly.filter {
                    it.title.contains("bengali", true) ||
                        it.title.contains("bangla", true) ||
                        it.languageBadge.contains("ben", true) ||
                        it.source.equals("movielinkbd", true)
                }.ifEmpty { moviesOnly.drop(3) }
                "Bollywood" -> moviesOnly.filter {
                    it.title.contains("hindi", true) ||
                        it.languageBadge.contains("hindi", true) ||
                        it.country.contains("india", true)
                }.ifEmpty { moviesOnly.drop(6) }
                "TOP Movies" -> moviesOnly.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
                else -> moviesOnly
            }.take(12)
        }
    }
    val trendingSeries = remember(allPool, selectedSeriesSubTab, homeState.subTabSeries) {
        if (selectedSeriesSubTab != "Top Series" && homeState.subTabSeries.isNotEmpty()) {
            homeState.subTabSeries.take(12)
        } else {
            val seriesOnly = allPool.filter {
                it.mediaType == MediaCategoryType.SERIES ||
                    it.mediaType == MediaCategoryType.ANIME ||
                    it.mediaType == MediaCategoryType.DRAMA
            }.ifEmpty { allPool.reversed() }
            when (selectedSeriesSubTab) {
                "Anime" -> seriesOnly.filter {
                    it.mediaType == MediaCategoryType.ANIME ||
                        it.genres.any { g -> g.contains("anim", true) }
                }.ifEmpty { seriesOnly.drop(2) }
                "Asian Drama" -> seriesOnly.filter {
                    it.country.contains("korea", true) ||
                        it.country.contains("china", true) ||
                        it.genres.any { g -> g.contains("drama", true) }
                }.ifEmpty { seriesOnly.drop(4) }
                "Indian Drama" -> seriesOnly.filter {
                    it.country.contains("india", true) ||
                        it.languageBadge.contains("hindi", true)
                }.ifEmpty { seriesOnly.drop(6) }
                else -> seriesOnly
            }.take(12)
        }
    }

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
                bottom = 116.dp
            )
        ) {
            when (val feedState = homeState.feedState) {
                is UiState.Loading -> {
                    item(key = "loading_hero") {
                        Spacer(modifier = Modifier.height(128.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.verticalGradient(listOf(ObsidianCard, ObsidianSurface))
                                )
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        ShimmerPosterRow()
                        Spacer(modifier = Modifier.height(22.dp))
                        ShimmerPosterRow()
                    }
                }

                is UiState.Error -> {
                    item(key = "home_error") {
                        Spacer(modifier = Modifier.height(12.dp))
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
                            val fromMatches = feed.sportsMatches.map { it.league.trim() }.filter { it.isNotBlank() }
                            val leagueTabs = (listOf("All") + (fromMatches + homeState.sportsLeagues).distinct()).take(16)
                            val filteredMatches = if (homeState.selectedSportsLeague == "All") {
                                feed.sportsMatches
                            } else {
                                feed.sportsMatches.filter {
                                    it.league.contains(homeState.selectedSportsLeague, ignoreCase = true)
                                }
                            }
                            item(key = "sports_only_header") {
                                SectionHeaderRow(title = "Live Sports")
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
                                    Text(
                                        text = if (homeState.selectedSportsLeague == "All") {
                                            "No live matches scheduled right now. Check back soon."
                                        } else {
                                            "No active matches in ${homeState.selectedSportsLeague} right now."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                                    )
                                }
                            } else {
                                items(filteredMatches, key = { it.id }) { match ->
                                    SportsMatchCard(
                                        match = match,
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
                                SectionHeaderRow(title = "Coming Soon")
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                            item(key = "upcoming_grid_rows") {
                                val chunked = feed.upcomingItems.chunked(3)
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    chunked.forEach { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            rowItems.forEach { item ->
                                                val docId = sanitizeLocalDocId(item.id, item.title)
                                                UpcomingReleaseCard(
                                                    item = item,
                                                    isReminded = reminderIds.contains(item.id) || reminderIds.contains(docId),
                                                    onToggleReminder = { onToggleReminder(item) },
                                                    onClick = { onOpenMedia(item) },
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

                        "Movies", "Series", "Anime", "Dramas" -> {
                            item(key = "filtered_header") {
                                SectionHeaderRow(title = "Top ${homeState.selectedTab}")
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                            if (homeState.isCategoryLoading) {
                                item(key = "cat_shimmer") {
                                    ShimmerPosterRow()
                                    Spacer(modifier = Modifier.height(14.dp))
                                    ShimmerPosterRow()
                                }
                            } else {
                                val list = homeState.filteredItems.ifEmpty {
                                    feed.sections.flatMap { it.items }
                                        .distinctBy { "${it.source.lowercase()}:${it.id}" }
                                        .take(24)
                                }
                                items(list.chunked(3)) { rowItems ->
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
                            // 1. Full-Bleed Editorial Hero Showcase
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

                            // 2. Continue Watching Shelf (Instant Resume Strip)
                            if (history.isNotEmpty()) {
                                item(key = "continue_watching_shelf") {
                                    SectionHeaderRow(title = "Continue Watching")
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

                            // 3. Live Sports Scoreboard Row
                            if (feed.sportsMatches.isNotEmpty()) {
                                item(key = "live_sports_shelf") {
                                    SectionHeaderRow(
                                        title = "Live Sports",
                                        actionLabel = "All",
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

                            // 4. Trending Movies with Sub-Filter Pills + Editorial Rank Numerals
                            if (trendingMovies.isNotEmpty()) {
                                item(key = "trending_movies_ranked") {
                                    SectionHeaderRow(
                                        title = "Trending Movies",
                                        actionLabel = "See all",
                                        onActionClick = { onSelectTab("Movies") }
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    ModernSubFilterRow(
                                        tabs = MovieSubTabs,
                                        selected = selectedMovieSubTab,
                                        onSelect = onSelectMovieSubTab
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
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
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }

                            // 5. Trending TV Series with Sub-Filter Pills
                            if (trendingSeries.isNotEmpty()) {
                                item(key = "trending_series_ranked") {
                                    SectionHeaderRow(
                                        title = "Trending TV Series",
                                        actionLabel = "See all",
                                        onActionClick = { onSelectTab("Series") }
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    ModernSubFilterRow(
                                        tabs = SeriesSubTabs,
                                        selected = selectedSeriesSubTab,
                                        onSelect = onSelectSeriesSubTab
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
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
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }

                            // 6. Curated Cinema Genres Strip (Warm Editorial Palette)
                            item(key = "moviebox_categories_strip") {
                                SectionHeaderRow(title = "Browse Genres")
                                Spacer(modifier = Modifier.height(12.dp))
                                val previews = allPool.mapNotNull { it.posterUrl.ifBlank { null } }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        CategoryBannerChip(
                                            label = "Explore All",
                                            previewImageUrl = previews.getOrNull(0),
                                            accentColors = listOf(Color(0xFF2B1A16), Color(0xFF16131B)),
                                            onClick = onOpenSearch
                                        )
                                    }
                                    item {
                                        CategoryBannerChip(
                                            label = "Blockbusters",
                                            previewImageUrl = previews.getOrNull(1),
                                            accentColors = listOf(Color(0xFF472017), Color(0xFF21161C)),
                                            onClick = { onSelectTab("Movies") }
                                        )
                                    }
                                    item {
                                        CategoryBannerChip(
                                            label = "Asian Dramas",
                                            previewImageUrl = previews.getOrNull(2),
                                            accentColors = listOf(Color(0xFF3A1A26), Color(0xFF1B1524)),
                                            onClick = { onSelectTab("Dramas") }
                                        )
                                    }
                                    item {
                                        CategoryBannerChip(
                                            label = "Top Anime",
                                            previewImageUrl = previews.getOrNull(3),
                                            accentColors = listOf(Color(0xFF1A2840), Color(0xFF141828)),
                                            onClick = { onSelectTab("Anime") }
                                        )
                                    }
                                    item {
                                        CategoryBannerChip(
                                            label = "Binge Series",
                                            previewImageUrl = previews.getOrNull(4),
                                            accentColors = listOf(Color(0xFF132D2A), Color(0xFF121822)),
                                            onClick = { onSelectTab("Series") }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(24.dp))
                            }

                            // 7. Fresh in Last 24h
                            if (homeState.updates24h.isNotEmpty()) {
                                item(key = "updates_24h") {
                                    SectionHeaderRow(
                                        title = "Fresh in Last 24h",
                                        actionLabel = "See all",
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

                            // 8. Dynamic API Sections
                            items(feed.sections, key = { it.id }) { section ->
                                SectionHeaderRow(
                                    title = section.title,
                                    actionLabel = "See all",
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

                            // 9. Coming Soon Premieres
                            if (feed.upcomingItems.isNotEmpty()) {
                                item(key = "coming_soon_shelf") {
                                    SectionHeaderRow(
                                        title = "Coming Soon",
                                        actionLabel = "See all",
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

                            // 10. Bottom "Most Popular" 3-Column Cinema Grid
                            if (allPool.size >= 6) {
                                item(key = "most_trending_header") {
                                    SectionHeaderRow(title = "Most Popular")
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                                items(allPool.take(18).chunked(3)) { rowItems ->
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

        // FLOATING FROSTED GLASS TOP HEADER (Brand + Pill Search Bar + Modern Pill Category Switcher)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    if (isScrolled || !isFullHomeWithHero) {
                        Brush.verticalGradient(
                            listOf(
                                ObsidianBackground.copy(alpha = 0.97f),
                                ObsidianBackground.copy(alpha = 0.92f),
                                ObsidianBackground.copy(alpha = 0.0f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                ObsidianBackground.copy(alpha = 0.80f),
                                ObsidianBackground.copy(alpha = 0.40f),
                                Color.Transparent
                            )
                        )
                    }
                )
                .statusBarsPadding()
                .padding(top = 8.dp, bottom = 10.dp)
        ) {
            // Row 1: Brand Emblem + Source Switcher + Frosted Glass Capsule Search Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val sourcePillLabel = when (preferences.source) {
                    ContentSource.ALL -> "ALL"
                    ContentSource.MOVIEBOX -> "S1"
                    ContentSource.MOVIELINKBD -> "S2"
                }
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val next = when (preferences.source) {
                                ContentSource.ALL -> ContentSource.MOVIEBOX
                                ContentSource.MOVIEBOX -> ContentSource.MOVIELINKBD
                                ContentSource.MOVIELINKBD -> ContentSource.ALL
                            }
                            onCycleSource(next)
                        }
                        .testTag("source_switcher_chip"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.cinedor_logo),
                        contentDescription = "CineDrop source switcher ($sourcePillLabel)",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(0.9.dp, GlassHairline, RoundedCornerShape(10.dp))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .clip(CircleShape)
                            .background(
                                when (preferences.source) {
                                    ContentSource.MOVIELINKBD -> CinedorViolet
                                    ContentSource.MOVIEBOX -> CinedorMagenta
                                    ContentSource.ALL -> ObsidianSurfaceVariant
                                }
                            )
                            .border(0.6.dp, ObsidianBackground, CircleShape)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = sourcePillLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 7.5.sp,
                                lineHeight = 8.5.sp
                            ),
                            color = if (preferences.source == ContentSource.ALL) TextPrimary else ObsidianBackground
                        )
                    }
                }

                // Modern Frosted Glass Pill Search Bar
                Surface(
                    shape = CircleShape,
                    color = if (isScrolled) ObsidianCard.copy(alpha = 0.96f) else GlassPillSurface,
                    border = BorderStroke(
                        width = 0.9.dp,
                        color = if (isScrolled) GlassHairline else Color.White.copy(alpha = 0.22f)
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
                            .padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = CinedorPink,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(9.dp))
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
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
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
                                .background(Brush.horizontalGradient(CinedorGradientColors))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Search",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.5.sp
                                ),
                                color = ObsidianBackground
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Row 2: Sleek Frosted Pill Category Switcher
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(HomeTopTabs) { (tabKey, displayLabel) ->
                    val selected = homeState.selectedTab == tabKey
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) {
                            TextPrimary
                        } else if (isScrolled) {
                            ObsidianCard.copy(alpha = 0.9f)
                        } else {
                            Color(0x8810131C)
                        },
                        label = "tab_bg_$tabKey"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) ObsidianBackground else TextPrimary.copy(alpha = 0.85f),
                        label = "tab_fg_$tabKey"
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(pillBg)
                            .border(
                                width = 0.8.dp,
                                color = if (selected) TextPrimary else GlassSoftRim,
                                shape = CircleShape
                            )
                            .clickable { onSelectTab(tabKey) }
                            .padding(horizontal = 15.dp, vertical = 7.dp)
                            .testTag("home_tab_${tabKey.lowercase().replace(" ", "_")}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                fontSize = 13.sp
                            ),
                            color = labelColor
                        )
                    }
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
                    .background(
                        if (isSelected) CinedorTintedSurface else ObsidianCard
                    )
                    .border(
                        width = 0.8.dp,
                        color = if (isSelected) CinemaCoral.copy(alpha = 0.65f) else GlassSoftRim,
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
                    color = if (isSelected) CinedorPink else TextSecondary
                )
            }
        }
    }
}
