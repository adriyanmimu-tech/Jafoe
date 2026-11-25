package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.local.WatchHistoryItem
import com.example.data.model.MediaCategoryType
import com.example.data.model.MediaItem
import com.example.data.model.SportsMatch
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinedorGradientColors
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.CinedorMagenta
import com.example.ui.theme.CinedorPink
import com.example.ui.theme.CinedorTintedSurface
import com.example.ui.theme.CinedorViolet
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/**
 * 100% MovieBox-faithful Hero Banner with overlapping floating mini-poster play card carousel,
 * styled with Cinedor's Violet -> Magenta -> Pink gradient accent.
 */
@Composable
fun HeroBannerCarousel(
    banners: List<MediaItem>,
    watchlistIds: Set<String>,
    onPlayClick: (MediaItem) -> Unit,
    onToggleWatchlist: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (banners.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { banners.size })

    LaunchedEffect(banners.size) {
        if (banners.size > 1) {
            while (true) {
                delay(5500)
                val next = (pagerState.currentPage + 1) % banners.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    val context = LocalContext.current
    val currentItem = banners[pagerState.currentPage.coerceIn(0, banners.lastIndex)]

    // Pre-warm the next 1 hero banner into Coil memory + disk cache without competing with shelf posters
    LaunchedEffect(pagerState.currentPage, banners) {
        if (banners.size > 1) {
            val loader = Coil.imageLoader(context)
            val nextBanner = banners[(pagerState.currentPage + 1) % banners.size]
            val nextUrl = nextBanner.backdropUrl.ifBlank { nextBanner.posterUrl }.trim()
            if (nextUrl.isNotBlank()) {
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(nextUrl)
                        .memoryCacheKey(nextUrl)
                        .diskCacheKey(nextUrl)
                        .size(840, 480)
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(352.dp)
    ) {
        // Full-bleed HD Hero Artwork synced with active card (fast decode + shared cache key)
        CinedorPosterImage(
            primaryUrl = currentItem.backdropUrl,
            fallbackUrl = currentItem.posterUrl,
            title = currentItem.title,
            targetWidthPx = 840,
            targetHeightPx = 480,
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .clickable { onPlayClick(currentItem) }
        )

        // Top & bottom MovieBox atmospheric vignette blending cleanly into dark background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianBackground.copy(alpha = 0.72f),
                            0.25f to Color.Transparent,
                            0.62f to Color.Transparent,
                            0.88f to ObsidianBackground.copy(alpha = 0.88f),
                            1.0f to ObsidianBackground
                        )
                    )
                )
        )

        // Subtle pagination indicator dots right above the floating hero card
        if (banners.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 92.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dotCount = banners.size.coerceAtMost(8)
                val activeDot = pagerState.currentPage % dotCount
                repeat(dotCount) { idx ->
                    val isActive = idx == activeDot
                    Box(
                        modifier = Modifier
                            .size(width = if (isActive) 16.dp else 5.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isActive) CinedorMagenta else Color.White.copy(alpha = 0.38f)
                            )
                    )
                }
            }
        }

        // Overlapping MovieBox Floating Mini-Poster Card Carousel (peeking next card on the right!)
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(start = 12.dp, end = 52.dp),
            pageSpacing = 10.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(bottom = 4.dp)
        ) { page ->
            val item = banners[page]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clickable { onPlayClick(item) }
                    .testTag("hero_play_button")
            ) {
                // Dark rounded glass card body with subtle top specular rim
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianCard.copy(alpha = 0.94f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(68.dp)
                        .border(
                            width = 0.85.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.18f), ObsidianBorder.copy(alpha = 0.45f))
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 74.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.mediaType == MediaCategoryType.MOVIE) {
                                        CinedorIcons.Movie
                                    } else {
                                        CinedorIcons.LiveTv
                                    },
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                val metaParts = buildList {
                                    if (item.year.isNotBlank()) add(item.year)
                                    add(
                                        item.genres.firstOrNull()?.takeIf { it.isNotBlank() }
                                            ?: item.mediaType.label
                                    )
                                }
                                Text(
                                    text = "| ${metaParts.joinToString(" | ")}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        // 3D Glossy Emerald Play Gem
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFF8CFFC9),
                                            Color(0xFF00E676),
                                            Color(0xFF009B50)
                                        )
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.48f), CircleShape)
                                .clickable { onPlayClick(item) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.play_now),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Protruding HD Mini-Poster Thumbnail on Left
                CinedorPosterImage(
                    primaryUrl = item.posterUrl,
                    fallbackUrl = item.backdropUrl,
                    title = item.title,
                    targetWidthPx = 180,
                    targetHeightPx = 260,
                    showTitleOnError = false,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, bottom = 6.dp)
                        .size(width = 52.dp, height = 74.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianSurfaceVariant)
                        .border(0.85.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(8.dp))
                )
            }
        }
    }
}

@Composable
fun GlassBadge(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.2f),
        modifier = modifier.border(0.75.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

/**
 * Fast, resilient poster/backdrop image loader:
 * - Decodes directly to card pixel bounds with RGB_565 (cuts memory & decode latency ~60%)
 * - Shows smooth dark shimmer while downloading
 * - Automatically falls back from primaryUrl -> fallbackUrl if primary fails
 * - Renders a clean Cinedor-styled title card fallback instead of blank gray boxes
 */
@Composable
fun CinedorPosterImage(
    primaryUrl: String,
    fallbackUrl: String = "",
    title: String,
    targetWidthPx: Int = 360,
    targetHeightPx: Int = 540,
    showTitleOnError: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedPrimary = primaryUrl.trim()
    val resolvedFallback = fallbackUrl.trim().takeIf { it.isNotBlank() && it != resolvedPrimary }.orEmpty()
    val initialUrl = resolvedPrimary.ifBlank { resolvedFallback }

    if (initialUrl.isBlank()) {
        PosterErrorPlaceholder(title = title, showTitle = showTitleOnError, modifier = modifier)
        return
    }

    var useFallback by remember(resolvedPrimary, resolvedFallback) { mutableStateOf(false) }
    var imageState by remember(resolvedPrimary, resolvedFallback) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }

    val activeUrl = if (useFallback && resolvedFallback.isNotBlank()) resolvedFallback else initialUrl
    val useFastRgb565 = targetWidthPx <= 860

    val request = remember(activeUrl, targetWidthPx, targetHeightPx, useFastRgb565) {
        ImageRequest.Builder(context)
            .data(activeUrl)
            .memoryCacheKey(activeUrl)
            .diskCacheKey(activeUrl)
            .size(targetWidthPx, targetHeightPx)
            .precision(Precision.INEXACT)
            .allowRgb565(useFastRgb565)
            .allowHardware(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(70)
            .build()
    }

    Box(modifier = modifier.background(ObsidianSurfaceVariant)) {
        if (imageState is AsyncImagePainter.State.Error && (useFallback || resolvedFallback.isBlank())) {
            PosterErrorPlaceholder(
                title = title,
                showTitle = showTitleOnError,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            if (imageState is AsyncImagePainter.State.Loading || imageState is AsyncImagePainter.State.Empty) {
                PosterLoadingShimmer(modifier = Modifier.fillMaxSize())
            }
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                onState = { state ->
                    if (state is AsyncImagePainter.State.Error && !useFallback && resolvedPrimary.isNotBlank() && resolvedFallback.isNotBlank()) {
                        useFallback = true
                    } else {
                        imageState = state
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun PosterLoadingShimmer(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "poster_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "poster_shimmer_alpha"
    )
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(
                    ObsidianSurfaceVariant.copy(alpha = alpha),
                    ObsidianCard.copy(alpha = (alpha + 0.18f).coerceAtMost(1f))
                )
            )
        )
    )
}

@Composable
private fun PosterErrorPlaceholder(
    title: String,
    showTitle: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF231932), ObsidianCard)
                )
            )
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = CinedorIcons.Movie,
                contentDescription = null,
                tint = CinedorMagenta.copy(alpha = 0.6f),
                modifier = Modifier.size(if (showTitle) 24.dp else 18.dp)
            )
            if (showTitle && title.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * 100% MovieBox-faithful Poster Card:
 * - Rounded card fusing the 2:3 poster image + dark #1B1E23 caption footer strip
 * - Top-right translucent dark language/dub badge ("Hindi", "Punjabi", "Bengali")
 * - Giant semi-transparent rank watermark ("1", "2", "3") at bottom-right of poster
 * - Clean single-line title inside the fused dark footer
 */
@Composable
fun PosterCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rankNumber: Int? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianCard,
        modifier = modifier
            .width(116.dp)
            .border(
                width = 0.7.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.15f), Color.White.copy(alpha = 0.03f))
                ),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .testTag("poster_card_${item.id.take(16)}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .background(ObsidianSurfaceVariant)
            ) {
                CinedorPosterImage(
                    primaryUrl = item.posterUrl,
                    fallbackUrl = item.backdropUrl,
                    title = item.title,
                    targetWidthPx = 260,
                    targetHeightPx = 380,
                    modifier = Modifier.fillMaxSize()
                )

                // Top-right clean dark translucent language/quality badge (never truncated mid-bracket!)
                val badgeText = remember(item.languageBadge, item.qualityBadge) {
                    formatShortPosterBadge(item.languageBadge.ifBlank { item.qualityBadge })
                }
                if (badgeText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.sp
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                // Giant Translucent Rank Watermark at bottom-right (MovieBox "1", "2", "3" style)
                if (rankNumber != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                                )
                            )
                    )
                    Text(
                        text = rankNumber.toString(),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 54.sp,
                            lineHeight = 54.sp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.62f),
                                    CinedorMagenta.copy(alpha = 0.28f)
                                )
                            )
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-4).dp, y = 6.dp)
                    )
                }
            }

            // Fused MovieBox Dark Caption Footer Strip
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = Color(0xFFE2E6EE),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianCard)
                    .padding(horizontal = 7.dp, vertical = 7.dp)
            )
        }
    }
}

internal fun formatShortPosterBadge(raw: String): String {
    val cleaned = raw.trim()
    if (cleaned.isBlank()) return ""
    val lower = cleaned.lowercase()
    return when {
        lower.contains("hindi") && (lower.contains("multi") || lower.contains("dual")) -> "Hindi+"
        lower.contains("multi") -> "Multi"
        lower.contains("dual") -> "Dual"
        lower.contains("bangla") || lower.contains("bengali") -> "Bangla"
        lower.contains("hindi") -> "Hindi"
        lower.contains("english") -> "English"
        lower.contains("tamil") -> "Tamil"
        lower.contains("telugu") -> "Telugu"
        lower.contains("urdu") -> "Urdu"
        lower.contains("punjabi") -> "Punjabi"
        lower.contains("korean") -> "Korean"
        lower.contains("japanese") -> "Japanese"
        lower.contains("arabic") -> "Arabic"
        lower.contains("turkish") -> "Turkish"
        lower.contains("chinese") -> "Chinese"
        lower.contains("indonesian") -> "Indo"
        lower.contains("4k") || lower.contains("2160") -> "4K"
        lower.contains("1080") -> "1080p"
        lower.contains("720") -> "720p"
        lower.contains("hd") -> "HD"
        else -> cleaned
            .substringBefore("[")
            .substringBefore("(")
            .substringBefore("|")
            .trim()
            .take(8)
    }
}

/**
 * MovieBox-style wide landscape card (used for Viral Shorts / Music / Kids / Continue Watching).
 */
@Composable
fun ContinueWatchingCard(
    history: WatchHistoryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianCard,
        modifier = modifier
            .width(184.dp)
            .clickable(onClick = onClick)
            .testTag("continue_watching_${history.id.take(16)}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(102.dp)
            ) {
                CinedorPosterImage(
                    primaryUrl = history.posterUrl,
                    title = history.title,
                    targetWidthPx = 420,
                    targetHeightPx = 240,
                    showTitleOnError = false,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(CinedorGradientColors)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Resume",
                            tint = ObsidianBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                if (history.season > 0L && history.episode > 0L) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "S${history.season} E${history.episode}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White
                        )
                    }
                }
            }

            // Cinedor Gradient Progress Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(ObsidianSurfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(history.progressFraction.coerceIn(0.05f, 1f))
                        .height(2.5.dp)
                        .background(Brush.horizontalGradient(CinedorGradientColors))
                )
            }

            Text(
                text = history.title,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = Color(0xFFDCE0E8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
            )
        }
    }
}

/**
 * 100% MovieBox-faithful Live Sports Match Card with Cinedor Violet-Magenta accent gradient!
 */
@Composable
fun SportsMatchCard(
    match: SportsMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardBrush = if (match.isLive) {
        Brush.horizontalGradient(
            listOf(
                Color(0xFF3A1230),
                Color(0xFF1F1634),
                Color(0xFF142238)
            )
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                Color(0xFF1A1C24),
                Color(0xFF1E1B2B)
            )
        )
    }

    Box(
        modifier = modifier
            .width(276.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(cardBrush)
            .border(0.75.dp, ObsidianBorder.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column {
            // Centered League Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (match.isLive) CinedorPink else CinedorViolet)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = match.league,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = Color(0xFFD5D8E2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Teams & Big Center Score
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TeamColumn(name = match.homeTeam, logoUrl = match.homeLogo, modifier = Modifier.weight(1f))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = match.scoreText.ifBlank { "VS" },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = if (match.isLive) CinedorMagenta else TextPrimary
                    )
                    if (!match.isLive && match.startTime.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        val formattedTime = remember(match.startTime) {
                            val raw = match.startTime.trim()
                            val numeric = raw.toLongOrNull()
                            if (numeric != null && numeric > 1_000_000_000L) {
                                val millis = if (numeric < 10_000_000_000L) numeric * 1000L else numeric
                                runCatching {
                                    java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault())
                                        .format(java.util.Date(millis))
                                }.getOrDefault(raw.take(12))
                            } else {
                                raw.take(14)
                            }
                        }
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextSecondary
                        )
                    }
                }

                TeamColumn(name = match.awayTeam, logoUrl = match.awayLogo, modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom Full-Width Action Pill ("Watch Live" when stream ready, else "Notify Me")
            val hasPlayableLiveStream = match.streamOptions.isNotEmpty() ||
                match.streamUrl.startsWith("http", ignoreCase = true)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (hasPlayableLiveStream) {
                            Brush.horizontalGradient(
                                listOf(CinedorViolet.copy(alpha = 0.72f), CinedorMagenta.copy(alpha = 0.72f))
                            )
                        } else if (match.isLive) {
                            Brush.horizontalGradient(
                                listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.10f))
                            )
                        } else {
                            Brush.horizontalGradient(listOf(CinedorTintedSurface, CinedorTintedSurface))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (hasPlayableLiveStream) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (!match.isLive) {
                        Icon(
                            imageVector = CinedorIcons.NotificationsNone,
                            contentDescription = null,
                            tint = CinedorMagenta,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = when {
                            hasPlayableLiveStream -> "Watch Live"
                            match.isLive -> "Live Score"
                            else -> "Notify Me"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        ),
                        color = if (hasPlayableLiveStream || match.isLive) TextPrimary else CinedorMagenta
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamColumn(
    name: String,
    logoUrl: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            if (logoUrl.isNotBlank()) {
                CinedorPosterImage(
                    primaryUrl = logoUrl,
                    title = name,
                    targetWidthPx = 96,
                    targetHeightPx = 96,
                    showTitleOnError = false,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = name.take(2).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = Color(0xFFD5D8E2),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * 100% MovieBox-faithful Categories Photo-Backed Banner Chip ("All", "All Movies", "All Dramas", etc.)
 */
@Composable
fun CategoryBannerChip(
    label: String,
    previewImageUrl: String?,
    accentColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Brush.horizontalGradient(accentColors))
            .clickable(onClick = onClick)
    ) {
        if (!previewImageUrl.isNullOrBlank()) {
            val chipRequest = remember(previewImageUrl) {
                ImageRequest.Builder(context)
                    .data(previewImageUrl)
                    .memoryCacheKey(previewImageUrl)
                    .diskCacheKey(previewImageUrl)
                    .size(240, 120)
                    .precision(Precision.INEXACT)
                    .allowRgb565(true)
                    .allowHardware(true)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
            AsyncImage(
                model = chipRequest,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                alpha = 0.35f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                accentColors.first().copy(alpha = 0.85f),
                                accentColors.last().copy(alpha = 0.55f)
                            )
                        )
                    )
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            ),
            color = Color.White,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 16.dp)
        )
    }
}

/**
 * 100% MovieBox-faithful Coming Soon Card:
 * - Top-left 2-line Cinedor-tinted date block (e.g. "Dec\n12")
 * - Top-right outline/filled reminder bell button
 * - Bottom-center booked/release text over fade
 * - Fused dark caption strip underneath
 */
@Composable
fun UpcomingReleaseCard(
    item: MediaItem,
    isReminded: Boolean,
    onToggleReminder: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateTokens = item.releaseDate.trim().split(" ", "-", "/").filter { it.isNotBlank() }
    val topDateLine = dateTokens.firstOrNull()?.take(4) ?: "Soon"
    val bottomDateLine = dateTokens.getOrNull(1)?.take(4) ?: ""

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = ObsidianCard,
        modifier = modifier
            .width(120.dp)
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .background(ObsidianSurfaceVariant)
            ) {
                CinedorPosterImage(
                    primaryUrl = item.posterUrl,
                    fallbackUrl = item.backdropUrl,
                    title = item.title,
                    targetWidthPx = 320,
                    targetHeightPx = 470,
                    modifier = Modifier.fillMaxSize()
                )

                // Top-left MovieBox stacked Date Ribbon (in Cinedor deep violet-magenta!)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(bottomEnd = 8.dp))
                        .background(CinedorTintedSurface.copy(alpha = 0.92f))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = topDateLine,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = Color.White
                    )
                    if (bottomDateLine.isNotBlank()) {
                        Text(
                            text = bottomDateLine,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = CinedorMagenta
                        )
                    }
                }

                // Top-right Reminder Bell Icon
                IconButton(
                    onClick = onToggleReminder,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (isReminded) {
                                CinedorMagenta
                            } else {
                                Color.Black.copy(alpha = 0.45f)
                            }
                        )
                ) {
                    Icon(
                        imageVector = if (isReminded) {
                            CinedorIcons.NotificationsActive
                        } else {
                            CinedorIcons.NotificationsNone
                        },
                        contentDescription = if (isReminded) "Remove reminder" else "Remind me",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Bottom-center subtle fade + status
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isReminded) "Reminded ✓" else item.releaseDate.ifBlank { "Coming Soon" }.take(14),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = if (isReminded) CinedorMagenta else Color.White.copy(alpha = 0.9f),
                        maxLines = 1
                    )
                }
            }

            // Fused MovieBox dark footer caption
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = Color(0xFFDCE0E8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianCard)
                    .padding(horizontal = 7.dp, vertical = 8.dp)
            )
        }
    }
}

/**
 * 100% MovieBox-faithful Section Header: Clean bold white title left + "All >" chevron link right
 */
@Composable
fun SectionHeaderRow(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onActionClick != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                    color = TextSecondary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun ShimmerPosterRow(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "shimmer_alpha"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(0.66f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(ObsidianCard.copy(alpha = alpha))
            )
        }
    }
}

@Composable
fun ApiErrorOrKeyCard(
    message: String,
    isApiKeyMissing: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianCard,
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .border(
                1.dp,
                if (isApiKeyMissing) CinemaGold.copy(alpha = 0.6f) else ObsidianBorder,
                RoundedCornerShape(16.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        (if (isApiKeyMissing) CinemaGold else CrimsonPrimary).copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isApiKeyMissing) CinedorIcons.Key else Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = if (isApiKeyMissing) CinemaGold else CrimsonPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (isApiKeyMissing) stringResource(R.string.api_key_missing_title) else "Unable to Load Content",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isApiKeyMissing) stringResource(R.string.api_key_missing_body) else message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("retry_api_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.retry), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun EmptyLibraryCard(
    icon: ImageVector = CinedorIcons.Bookmark,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianCard,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(38.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
