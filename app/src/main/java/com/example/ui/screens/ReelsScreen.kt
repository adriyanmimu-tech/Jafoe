package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.MediaCategoryType
import com.example.data.model.ReelItem
import com.example.data.remote.CinePulseApiClient
import com.example.data.remote.MovieBoxDirectClient
import com.example.ui.components.ApiErrorOrKeyCard
import com.example.ui.components.CinedorLoadErrorHandlingPolicy
import com.example.ui.components.EmptyLibraryCard
import com.example.ui.components.edgePopMediaOkHttpClient
import com.example.ui.components.findHttpStatusCode
import com.example.ui.components.sharedMediaOkHttpClient
import com.example.ui.theme.CinedorEmerald
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ReelsUiState
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue
import com.example.data.model.MediaItem as CineMediaItem

private enum class ShortsFilterTab(val label: String) {
    LATEST("Latest"),
    HOTTEST("Hottest"),
    ALL("All")
}

private val PlaybackSpeedSteps = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@Composable
fun ReelsScreen(
    state: ReelsUiState,
    trendingFallback: List<CineMediaItem> = emptyList(),
    watchlistIds: Set<String> = emptySet(),
    onEnsureLoaded: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenFullMedia: (CineMediaItem) -> Unit,
    onToggleWatchlist: (CineMediaItem) -> Unit,
    onRetry: () -> Unit,
    onFullScreenPlayerChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activePlayerStartIndex by remember { mutableStateOf<Int?>(null) }
    var selectedFilter by remember { mutableStateOf(ShortsFilterTab.ALL) }

    LaunchedEffect(Unit) {
        onEnsureLoaded()
    }

    DisposableEffect(activePlayerStartIndex) {
        onFullScreenPlayerChanged(activePlayerStartIndex != null)
        onDispose {
            onFullScreenPlayerChanged(false)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .testTag("shorts_screen")
    ) {
        when (val reelsState = state.reelsState) {
            is UiState.Loading -> {
                CircularProgressIndicator(
                    color = CinedorEmerald,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBackground)
                        .statusBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    ApiErrorOrKeyCard(
                        message = reelsState.message,
                        isApiKeyMissing = reelsState.isApiKeyMissing,
                        onRetry = onRetry
                    )
                }
            }

            is UiState.Success -> {
                val allReels = reelsState.data
                val filteredReels = remember(allReels, selectedFilter) {
                    when (selectedFilter) {
                        ShortsFilterTab.LATEST -> allReels.reversed()
                        ShortsFilterTab.HOTTEST -> allReels.sortedByDescending {
                            (it.category.contains("short", ignoreCase = true) || it.videoUrl.isNotBlank())
                        }
                        ShortsFilterTab.ALL -> allReels
                    }
                }

                val playerStart = activePlayerStartIndex
                if (playerStart != null && filteredReels.isNotEmpty()) {
                    BackHandler {
                        activePlayerStartIndex = null
                    }
                    FullScreenShortsPlayer(
                        reels = filteredReels,
                        initialIndex = playerStart.coerceIn(0, filteredReels.lastIndex),
                        watchlistIds = watchlistIds,
                        onBack = { activePlayerStartIndex = null },
                        onLoadMore = onLoadMore,
                        onOpenFullMedia = onOpenFullMedia,
                        onToggleWatchlist = onToggleWatchlist
                    )
                } else {
                    ShortsDiscoveryHub(
                        reels = filteredReels,
                        trendingFallback = trendingFallback,
                        selectedFilter = selectedFilter,
                        onSelectFilter = { selectedFilter = it },
                        onPlayReelAt = { idx -> activePlayerStartIndex = idx },
                        onOpenMedia = onOpenFullMedia,
                        onRetry = onRetry
                    )
                }
            }
        }
    }
}

/**
 * Mode A — Shorts Discovery Hub matching Screenshot 2:
 * Atmospheric slate-to-obsidian background, 3-card peek-next vertical hero carousel with emerald play circle,
 * [Latest] [Hottest] [All] quick-filter cards, and clean Trending Now horizontal poster shelves.
 */
@Composable
private fun ShortsDiscoveryHub(
    reels: List<ReelItem>,
    trendingFallback: List<CineMediaItem>,
    selectedFilter: ShortsFilterTab,
    onSelectFilter: (ShortsFilterTab) -> Unit,
    onPlayReelAt: (Int) -> Unit,
    onOpenMedia: (CineMediaItem) -> Unit,
    onRetry: () -> Unit
) {
    val heroItems = remember(reels) { reels.take(10) }

    if (reels.isEmpty() && trendingFallback.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBackground)
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            EmptyLibraryCard(
                icon = CinedorIcons.Movie,
                title = "No Shorts Available",
                subtitle = "Vertical ShortTV dramas and HD trailers will appear here."
            )
        }
        return
    }

    val trendingPosters = remember(reels, trendingFallback, selectedFilter) {
        val fromReels = reels.mapIndexed { idx, r ->
            idx to CineMediaItem(
                id = r.subjectId.ifBlank { r.id },
                title = r.title,
                posterUrl = r.posterUrl,
                backdropUrl = r.posterUrl,
                mediaType = MediaCategoryType.SHORT,
                source = r.source,
                description = r.description
            )
        }
        val fromHome = trendingFallback.map { -1 to it }
        (fromReels.drop(3) + fromReels.take(3) + fromHome)
            .distinctBy { "${it.second.source}:${it.second.id}" }
            .take(18)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF34363C),
                        Color(0xFF191B20),
                        ObsidianBackground,
                        ObsidianBackground
                    )
                )
            ),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        // Hero 3-Card Peek-Next Vertical Carousel
        item(key = "shorts_hero_carousel") {
            Spacer(modifier = Modifier.statusBarsPadding())
            Spacer(modifier = Modifier.height(14.dp))

            if (heroItems.isNotEmpty()) {
                val pagerState = rememberPagerState(
                    initialPage = if (heroItems.size > 1) 1 else 0,
                    pageCount = { heroItems.size }
                )

                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 56.dp),
                    pageSpacing = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(386.dp)
                        .testTag("shorts_hero_pager")
                ) { page ->
                    val reel = heroItems[page]
                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val scale = lerp(0.90f, 1.0f, 1f - pageOffset.coerceIn(0f, 1f))
                                scaleX = scale
                                scaleY = scale
                                alpha = lerp(0.68f, 1.0f, 1f - pageOffset.coerceIn(0f, 1f))
                            }
                            .shadow(
                                elevation = if (pageOffset < 0.35f) 22.dp else 8.dp,
                                shape = RoundedCornerShape(18.dp),
                                ambientColor = CinedorEmerald.copy(alpha = 0.24f),
                                spotColor = Color.Black
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .background(ObsidianCard)
                            .border(
                                width = 0.9.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (pageOffset < 0.35f) 0.32f else 0.14f),
                                        Color.White.copy(alpha = 0.04f)
                                    )
                                ),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { onPlayReelAt(page) }
                            .testTag("shorts_hero_card_$page")
                    ) {
                        AsyncImage(
                            model = reel.posterUrl,
                            contentDescription = reel.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Soft bottom vignette for 3D emerald play orb pop
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                                    )
                                )
                        )

                        // Photorealistic 3D Glossy Emerald Play Gem bottom-right
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(14.dp)
                                .size(50.dp)
                                .shadow(12.dp, CircleShape, ambientColor = CinedorEmerald, spotColor = CinedorEmerald)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFA6FFD5),
                                            Color(0xFF00E676),
                                            Color(0xFF009B50)
                                        )
                                    )
                                )
                                .border(1.1.dp, Color.White.copy(alpha = 0.52f), CircleShape)
                                .clickable { onPlayReelAt(page) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play ${reel.title}",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }

        // Quick-Filter Card Row: [Latest] [Hottest] [All]
        item(key = "shorts_quick_filters") {
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShortsFilterCard(
                    label = "Latest",
                    selected = selectedFilter == ShortsFilterTab.LATEST,
                    icon = CinedorIcons.NewReleases,
                    iconTint = ElectricCyan,
                    iconBg = Color(0xFF152940),
                    onClick = { onSelectFilter(ShortsFilterTab.LATEST) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shorts_filter_latest")
                )
                ShortsFilterCard(
                    label = "Hottest",
                    selected = selectedFilter == ShortsFilterTab.HOTTEST,
                    icon = CinedorIcons.LocalFireDepartment,
                    iconTint = CinedorEmerald,
                    iconBg = Color(0xFF112D23),
                    onClick = { onSelectFilter(ShortsFilterTab.HOTTEST) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shorts_filter_hottest")
                )
                Box(
                    modifier = Modifier
                        .height(54.dp)
                        .width(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selectedFilter == ShortsFilterTab.ALL) Color(0xFF282C36) else ObsidianCard)
                        .border(
                            width = 1.dp,
                            color = if (selectedFilter == ShortsFilterTab.ALL) CinedorEmerald.copy(alpha = 0.65f) else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectFilter(ShortsFilterTab.ALL) }
                        .testTag("shorts_filter_all"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = if (selectedFilter == ShortsFilterTab.ALL) Color.White else TextSecondary
                    )
                }
            }
        }

        // Trending Now 🔥 Horizontal Poster Shelf
        item(key = "shorts_trending_now") {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Trending Now \uD83D\uDD25",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    ),
                    color = TextPrimary
                )
                if (reels.isNotEmpty()) {
                    Text(
                        text = "Watch Reels",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = CinedorEmerald,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onPlayReelAt(0) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = trendingPosters,
                    key = { index, pair -> "trending_${pair.second.source}_${pair.second.id}_$index" }
                ) { _, (reelIdx, mediaItem) ->
                    Column(
                        modifier = Modifier
                            .width(114.dp)
                            .clickable {
                                if (reelIdx >= 0 && reelIdx < reels.size) {
                                    onPlayReelAt(reelIdx)
                                } else {
                                    onOpenMedia(mediaItem)
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.67f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianCard)
                        ) {
                            AsyncImage(
                                model = mediaItem.posterUrl,
                                contentDescription = mediaItem.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = mediaItem.title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Second Shelf — Popular Vertical Dramas & Trailers
        if (reels.size > 4) {
            item(key = "shorts_popular_row") {
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = "Popular Shorts",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    ),
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(
                        items = reels.take(14),
                        key = { idx, item -> "pop_${item.id}_$idx" }
                    ) { idx, reel ->
                        Box(
                            modifier = Modifier
                                .width(114.dp)
                                .aspectRatio(0.67f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianCard)
                                .clickable { onPlayReelAt(idx) }
                        ) {
                            AsyncImage(
                                model = reel.posterUrl,
                                contentDescription = reel.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(CinedorEmerald.copy(alpha = 0.92f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play ${reel.title}",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortsFilterCard(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0xFF252933) else ObsidianCard)
            .border(
                width = 1.dp,
                color = if (selected) iconTint.copy(alpha = 0.65f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            ),
            color = Color.White,
            maxLines = 1
        )
    }
}

/**
 * Mode B — Full-Screen Vertical Shorts Player matching Screenshot 1:
 * Top `< EP01` header, right-side Download / Bookmark / Share bare-white icon stack,
 * bottom-left mini poster + bold title + expandable `More v` description + translucent Episode bar,
 * thin playback progress line, and pitch-black `[Speed] 1x   [HD] 720P` utility bar below.
 */
@Composable
private fun FullScreenShortsPlayer(
    reels: List<ReelItem>,
    initialIndex: Int,
    watchlistIds: Set<String>,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenFullMedia: (CineMediaItem) -> Unit,
    onToggleWatchlist: (CineMediaItem) -> Unit
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { reels.size })

    LaunchedEffect(pagerState.currentPage, reels.size) {
        if (pagerState.currentPage >= reels.size - 2) {
            onLoadMore()
        }
    }

    VerticalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) { page ->
        val reel = reels[page]
        val isActive = pagerState.currentPage == page
        val mediaId = reel.subjectId.ifBlank { reel.id }
        val isSaved = watchlistIds.contains(mediaId) || watchlistIds.contains(reel.id)
        val mediaObj = remember(reel) {
            CineMediaItem(
                id = mediaId,
                title = reel.title,
                posterUrl = reel.posterUrl,
                backdropUrl = reel.posterUrl,
                mediaType = MediaCategoryType.SHORT,
                source = reel.source,
                description = reel.description
            )
        }

        ReelVideoPage(
            reel = reel,
            episodeNumber = page + 1,
            totalEpisodes = reels.size,
            isActive = isActive,
            isSaved = isSaved,
            onBack = onBack,
            onWatchFull = { onOpenFullMedia(mediaObj) },
            onSaveToList = { onToggleWatchlist(mediaObj) }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ReelVideoPage(
    reel: ReelItem,
    episodeNumber: Int,
    totalEpisodes: Int,
    isActive: Boolean,
    isSaved: Boolean,
    onBack: () -> Unit,
    onWatchFull: () -> Unit,
    onSaveToList: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val refererCandidates = remember { MovieBoxDirectClient.WHITELISTED_STREAM_REFERERS + listOf("") }
    var isMuted by remember { mutableStateOf(false) }
    var isPausedByUser by remember { mutableStateOf(false) }
    var speedIndex by remember { mutableIntStateOf(1) } // 1.0f default
    var descriptionExpanded by remember { mutableStateOf(false) }
    var refererIndex by remember(reel.videoUrl) { mutableIntStateOf(0) }
    var retryNonce by remember(reel.videoUrl) { mutableIntStateOf(0) }
    var isBuffering by remember(reel.videoUrl, refererIndex, retryNonce) { mutableStateOf(true) }
    var reelError by remember(reel.videoUrl, refererIndex, retryNonce) { mutableStateOf<String?>(null) }
    var currentPosMs by remember(reel.videoUrl) { mutableLongStateOf(0L) }
    var durationMs by remember(reel.videoUrl) { mutableLongStateOf(1L) }

    val activeSpeed = PlaybackSpeedSteps[speedIndex]
    val episodeCode = remember(episodeNumber) { "EP%02d".format(episodeNumber) }
    val totalCode = remember(totalEpisodes) { "EP%02d".format(totalEpisodes.coerceAtLeast(episodeNumber)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Main Full-Bleed Video Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (reel.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = reel.posterUrl,
                    contentDescription = reel.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isActive && reel.videoUrl.startsWith("http") && reelError == null) {
                val activeReferer = refererCandidates[refererIndex.coerceIn(0, refererCandidates.lastIndex)]
                val player = remember(reel.videoUrl, refererIndex, retryNonce) {
                    val headers = buildMap {
                        putAll(MovieBoxDirectClient.CHROME_VIDEO_HEADERS)
                        if (activeReferer.isNotBlank()) put("Referer", activeReferer)
                        val activeApiKey = CinePulseApiClient.currentActiveApiKey
                        if (reel.videoUrl.startsWith(CinePulseApiClient.BASE_URL, ignoreCase = true) &&
                            activeApiKey.isNotBlank()
                        ) {
                            put("x-api-key", activeApiKey)
                        }
                    }
                    val dataSourceFactory: DataSource.Factory = when (refererIndex) {
                        1 -> DefaultHttpDataSource.Factory()
                            .setUserAgent(MovieBoxDirectClient.CHROME_USER_AGENT)
                            .setDefaultRequestProperties(headers)
                            .setAllowCrossProtocolRedirects(true)
                        2 -> OkHttpDataSource.Factory(edgePopMediaOkHttpClient)
                            .setUserAgent(MovieBoxDirectClient.CHROME_USER_AGENT)
                            .setDefaultRequestProperties(headers)
                        else -> OkHttpDataSource.Factory(sharedMediaOkHttpClient)
                            .setUserAgent(MovieBoxDirectClient.CHROME_USER_AGENT)
                            .setDefaultRequestProperties(headers)
                    }
                    val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
                        .setLoadErrorHandlingPolicy(CinedorLoadErrorHandlingPolicy())
                    val fastLoadControl = DefaultLoadControl.Builder()
                        .setBufferDurationsMs(10_000, 30_000, 1_000, 2_000)
                        .build()
                    ExoPlayer.Builder(context)
                        .setMediaSourceFactory(mediaSourceFactory)
                        .setLoadControl(fastLoadControl)
                        .build()
                        .apply {
                            setMediaItem(MediaItem.fromUri(Uri.parse(reel.videoUrl)))
                            repeatMode = Player.REPEAT_MODE_ONE
                            playWhenReady = true
                            prepare()
                        }
                }

                LaunchedEffect(isMuted) {
                    player.volume = if (isMuted) 0f else 1f
                }

                LaunchedEffect(activeSpeed) {
                    player.playbackParameters = PlaybackParameters(activeSpeed)
                }

                LaunchedEffect(isPausedByUser) {
                    if (isPausedByUser) player.pause() else player.play()
                }

                LaunchedEffect(player, isActive) {
                    while (isActive) {
                        currentPosMs = player.currentPosition.coerceAtLeast(0L)
                        val dur = player.duration
                        if (dur > 0L) durationMs = dur
                        delay(250)
                    }
                }

                DisposableEffect(player) {
                    val playerListener = object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            isBuffering = playbackState == Player.STATE_BUFFERING
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            val httpCode = findHttpStatusCode(error)
                            if ((httpCode == null || httpCode in setOf(429, 428, 426, 403, 401)) &&
                                refererIndex < refererCandidates.lastIndex
                            ) {
                                refererIndex += 1
                                return
                            }
                            isBuffering = false
                            reelError = if (httpCode != null) {
                                "Preview unavailable (HTTP $httpCode) • Tap to retry"
                            } else {
                                "Preview unavailable • Tap below to watch full"
                            }
                        }
                    }
                    player.addListener(playerListener)
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_PAUSE -> player.pause()
                            Lifecycle.Event.ON_RESUME -> if (!isPausedByUser) player.play()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        player.removeListener(playerListener)
                        player.release()
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(R.layout.cinedor_player_view, null, false) as PlayerView).apply {
                            this.player = player
                            keepScreenOn = true
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { view ->
                        if (view.player != player) {
                            view.player = player
                        }
                        view.keepScreenOn = isActive && !isPausedByUser
                    },
                    onRelease = { view ->
                        view.player = null
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { isPausedByUser = !isPausedByUser }
                )

                if (isBuffering && !isPausedByUser) {
                    CircularProgressIndicator(
                        color = CinedorEmerald,
                        strokeWidth = 3.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(36.dp)
                    )
                }
            }

            // Top soft scrim for Back + EP01 legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
            )

            // Bottom dark legibility gradient scrim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                        )
                    )
            )

            // Top Header: < EP01
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("shorts_player_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back to Shorts",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = episodeCode,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = Color.White
                )
            }

            // Center error or pause overlay
            val errMsg = reelError
            if (errMsg != null && isActive) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    onClick = {
                        reelError = null
                        retryNonce += 1
                    },
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Retry preview",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errMsg,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            } else if (isPausedByUser && isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Resume reel",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            // Right-Side Clean White Action Stack (Download / Bookmark / Share) — Matching Screenshot 1
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Download / Full HD Details
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onWatchFull)
                        .padding(4.dp)
                        .testTag("reel_download_button")
                ) {
                    Icon(
                        imageVector = CinedorIcons.Download,
                        contentDescription = "Download or Watch Full",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Bookmark / Save to Watchlist
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onSaveToList)
                        .padding(4.dp)
                        .testTag("reel_save_button")
                ) {
                    Icon(
                        imageVector = if (isSaved) CinedorIcons.Bookmark else CinedorIcons.BookmarkAdd,
                        contentDescription = if (isSaved) "Saved" else "Save to Watchlist",
                        tint = if (isSaved) CinedorEmerald else Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isSaved) "Saved" else "Save",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        ),
                        color = if (isSaved) CinedorEmerald else Color.White
                    )
                }

                // Native Android Share
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Watch \"${reel.title}\" on CineDrop!"
                                )
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share via"))
                        }
                        .padding(4.dp)
                        .testTag("reel_share_button")
                ) {
                    Icon(
                        imageVector = CinedorIcons.ShareForward,
                        contentDescription = "Share",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            // Bottom-Left Mini Poster + Title + Expandable Description + Translucent Episode Selector Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.80f)
                    .padding(start = 14.dp, bottom = 14.dp)
                    .animateContentSize()
            ) {
                // Mini Poster + Bold Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = onWatchFull)
                ) {
                    if (reel.posterUrl.isNotBlank()) {
                        AsyncImage(
                            model = reel.posterUrl,
                            contentDescription = reel.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 40.dp, height = 52.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(ObsidianCard)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Text(
                        text = reel.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (reel.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.clickable { descriptionExpanded = !descriptionExpanded }
                    ) {
                        Text(
                            text = "$episodeCode | ${reel.description}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            ),
                            color = Color.White.copy(alpha = 0.90f),
                            maxLines = if (descriptionExpanded) 6 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = if (descriptionExpanded) "Less" else "More ⌄",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Translucent Episode / Watch Full Bar: [Layers] EP01 / EP51   v
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable(onClick = onWatchFull)
                        .padding(horizontal = 12.dp)
                        .testTag("reel_watch_full_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = CinedorIcons.Layers,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "$episodeCode / $totalCode • Watch Full",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Open full episodes",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Thin Sleek Progress Bar along bottom edge of video
            val progressFraction = if (durationMs > 0L) {
                (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            LinearProgressIndicator(
                progress = { progressFraction },
                color = Color.White.copy(alpha = 0.9f),
                trackColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }

        // Dedicated Pitch-Black Bottom Control Strip: [Mute]        [Speed] 1x   [HD] 720P
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .navigationBarsPadding()
                .height(48.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { isMuted = !isMuted },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (isMuted) CinedorIcons.VolumeOff else CinedorIcons.VolumeUp,
                    contentDescription = if (isMuted) "Unmute" else "Mute",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Speed Toggle (Real ExoPlayer PlaybackParameters!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { speedIndex = (speedIndex + 1) % PlaybackSpeedSteps.size }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("reel_speed_button")
                ) {
                    Icon(
                        imageVector = CinedorIcons.Speed,
                        contentDescription = "Playback speed",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    val speedLabel = if (activeSpeed == 1.0f) "1x" else if (activeSpeed == 2.0f) "2x" else "${activeSpeed}x"
                    Text(
                        text = speedLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = Color.White
                    )
                }

                // HD Quality Badge -> Opens full media streams
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onWatchFull)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("reel_quality_button")
                ) {
                    Box(
                        modifier = Modifier
                            .border(1.4.dp, Color.White, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "HD",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp
                            ),
                            color = Color.White
                        )
                    }
                    Text(
                        text = "720P",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
}
