package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.ui.draw.shadow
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
import com.example.data.local.sanitizeLocalDocId
import com.example.data.model.MediaCategoryType
import com.example.data.model.MediaItem
import com.example.data.model.SportsMatch
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinedorGradientColors
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.CinedorMagenta
import com.example.ui.theme.CinedorPink
import com.example.ui.theme.CinedorTintedSurface
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GlassHairline
import com.example.ui.theme.GlassPillSurface
import com.example.ui.theme.GlassSoftRim
import com.example.ui.theme.HotBadgeRed
import com.example.ui.theme.LiveEmerald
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
 * Flagship Full-Bleed Editorial Cinema Hero Carousel:
 * - Full-width swipeable poster/backdrop showcase with deep velvet top & bottom atmospheric fade
 * - Subtle warm cinema projector aura behind crisp editorial typography
 * - Dual-action Watch Now (Solar Amber-Coral gradient) + Frosted Glass Watchlist toggle
 * - Smooth animated capsule pagination dots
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
                delay(5800)
                val next = (pagerState.currentPage + 1) % banners.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    val context = LocalContext.current

    // Pre-warm the next 1 hero banner into Coil memory + disk cache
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
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(446.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = banners[page]
            val docId = remember(item.id, item.title) { sanitizeLocalDocId(item.id, item.title) }
            val inWatchlist = watchlistIds.contains(item.id) || watchlistIds.contains(docId)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onPlayClick(item) }
            ) {
                // Full-bleed HD Cinema Artwork
                CinedorPosterImage(
                    primaryUrl = item.backdropUrl.ifBlank { item.posterUrl },
                    fallbackUrl = item.posterUrl,
                    title = item.title,
                    targetWidthPx = 840,
                    targetHeightPx = 560,
                    modifier = Modifier.fillMaxSize()
                )

                // Top header legibility veil + deep Nocturne Velvet bottom blend
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to ObsidianBackground.copy(alpha = 0.82f),
                                    0.22f to ObsidianBackground.copy(alpha = 0.22f),
                                    0.46f to Color.Transparent,
                                    0.72f to ObsidianBackground.copy(alpha = 0.72f),
                                    0.92f to ObsidianBackground.copy(alpha = 0.96f),
                                    1.0f to ObsidianBackground
                                )
                            )
                        )
                )

                // Subtle Warm Cinema Projector Glow along bottom edge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    CinemaCoral.copy(alpha = 0.16f),
                                    Color.Transparent
                                ),
                                radius = 620f
                            )
                        )
                )

                // Editorial Content Overlay at Bottom
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 30.dp)
                ) {
                    // Metadata Pill Strip (Type / Quality + Rating + Year & Genre)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val badgeLabel = remember(item.qualityBadge, item.languageBadge, item.mediaType) {
                            formatShortPosterBadge(item.qualityBadge.ifBlank { item.languageBadge })
                                .ifBlank { item.mediaType.label.uppercase() }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CinemaCoral.copy(alpha = 0.24f))
                                .border(0.8.dp, CinemaAmber.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = badgeLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.6.sp
                                ),
                                color = CinedorPink,
                                maxLines = 1
                            )
                        }

                        val cleanRating = item.rating.trim()
                        if (cleanRating.isNotBlank() && cleanRating != "0" && cleanRating != "0.0") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.52f))
                                    .border(0.7.dp, GlassSoftRim, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = CinemaGold,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = cleanRating,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = TextPrimary
                                )
                            }
                        }

                        val metaSummary = remember(item.year, item.genres, item.mediaType) {
                            buildList {
                                if (item.year.isNotBlank()) add(item.year)
                                item.genres.firstOrNull()?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    ?: add(item.mediaType.label)
                            }.joinToString(" • ")
                        }
                        if (metaSummary.isNotBlank()) {
                            Text(
                                text = metaSummary,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp
                                ),
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Bold Editorial Display Title
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            lineHeight = 31.sp,
                            letterSpacing = (-0.5).sp
                        ),
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Dual-Action Cinema Controls: Watch Now + My List
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Primary Solar Coral-Amber Watch Now CTA
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .shadow(
                                    elevation = 14.dp,
                                    shape = CircleShape,
                                    ambientColor = CinemaCoral.copy(alpha = 0.55f),
                                    spotColor = CinemaCoral.copy(alpha = 0.45f)
                                )
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(CinedorGradientColors))
                                .clickable { onPlayClick(item) }
                                .testTag("hero_play_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.play_now),
                                    tint = ObsidianBackground,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = stringResource(R.string.play_now),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.5.sp,
                                        letterSpacing = 0.2.sp
                                    ),
                                    color = ObsidianBackground
                                )
                            }
                        }

                        // Secondary Frosted Glass Watchlist Pill
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (inWatchlist) {
                                        CinemaCoral.copy(alpha = 0.22f)
                                    } else {
                                        GlassPillSurface
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (inWatchlist) CinemaAmber.copy(alpha = 0.65f) else GlassHairline,
                                    shape = CircleShape
                                )
                                .clickable { onToggleWatchlist(item) }
                                .padding(horizontal = 18.dp)
                                .testTag("hero_watchlist_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (inWatchlist) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = if (inWatchlist) {
                                        stringResource(R.string.in_my_list)
                                    } else {
                                        stringResource(R.string.my_list)
                                    },
                                    tint = if (inWatchlist) CinedorPink else TextPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = if (inWatchlist) {
                                        stringResource(R.string.in_my_list)
                                    } else {
                                        stringResource(R.string.my_list)
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp
                                    ),
                                    color = if (inWatchlist) CinedorPink else TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sleek Animated Capsule Pagination Indicators centered cleanly along the bottom
        if (banners.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dotCount = banners.size.coerceAtMost(8)
                val activeDot = pagerState.currentPage % dotCount
                repeat(dotCount) { idx ->
                    val isActive = idx == activeDot
                    val dotWidth by animateDpAsState(
                        targetValue = if (isActive) 22.dp else 6.dp,
                        label = "hero_dot_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .size(width = dotWidth, height = 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isActive) {
                                    Brush.horizontalGradient(CinedorGradientColors)
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.28f))
                                    )
                                }
                            )
                    )
                }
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
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.18f),
        modifier = modifier.border(0.75.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(8.dp))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/**
 * Fast, resilient poster/backdrop image loader:
 * - Decodes directly to card pixel bounds with RGB_565 (cuts memory & decode latency ~60%)
 * - Shows smooth velvet shimmer while downloading
 * - Automatically falls back from primaryUrl -> fallbackUrl if primary fails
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
            .crossfade(90)
            .build()
    }

    Box(modifier = modifier.background(ObsidianCard)) {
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
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "poster_shimmer_alpha"
    )
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(
                    ObsidianSurfaceVariant.copy(alpha = alpha),
                    ObsidianCard.copy(alpha = (alpha + 0.2f).coerceAtMost(1f))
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
                    listOf(Color(0xFF1F1616), ObsidianCard)
                )
            )
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = CinedorIcons.Movie,
                contentDescription = null,
                tint = CinemaCoral.copy(alpha = 0.65f),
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
 * Frameless Modern Luxury Cinema Poster Card:
 * - Clean 14.dp rounded poster artwork with subtle glass hairline rim (no dated box footer)
 * - Floating frosted rating pill top-left & language/quality glass badge top-right
 * - Editorial golden-white gradient rank numeral for Top 10 charts
 * - Crisp title + subtle year/type micro-caption directly on the velvet canvas
 */
@Composable
fun PosterCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rankNumber: Int? = null
) {
    val posterShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .width(120.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("poster_card_${item.id.take(16)}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.67f)
                .clip(posterShape)
                .background(ObsidianCard)
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f))
                    ),
                    shape = posterShape
                )
        ) {
            CinedorPosterImage(
                primaryUrl = item.posterUrl,
                fallbackUrl = item.backdropUrl,
                title = item.title,
                targetWidthPx = 260,
                targetHeightPx = 390,
                modifier = Modifier.fillMaxSize()
            )

            // Subtle top-left rating badge when available
            val ratingText = remember(item.rating) {
                item.rating.trim().takeIf { it.isNotBlank() && it != "0" && it != "0.0" }.orEmpty()
            }
            if (ratingText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xB807080C))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = ratingText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1
                    )
                }
            }

            // Top-right frosted glass language/quality badge
            val badgeText = remember(item.languageBadge, item.qualityBadge) {
                formatShortPosterBadge(item.languageBadge.ifBlank { item.qualityBadge })
            }
            if (badgeText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xB807080C))
                        .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.5.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1
                    )
                }
            }

            // Editorial Rank Watermark at bottom-left over rich bottom scrim
            if (rankNumber != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(66.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xD907080C))
                            )
                        )
                )
                Text(
                    text = rankNumber.toString(),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 48.sp,
                        lineHeight = 48.sp,
                        brush = Brush.verticalGradient(
                            if (rankNumber <= 3) {
                                listOf(Color.White, CinemaAmber)
                            } else {
                                listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.32f))
                            }
                        )
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 7.dp, y = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                lineHeight = 16.sp
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        val subtitle = remember(item.year, item.genres, item.mediaType) {
            buildList {
                if (item.year.isNotBlank()) add(item.year)
                item.genres.firstOrNull()?.takeIf { it.isNotBlank() }?.let { add(it) }
                    ?: add(item.mediaType.label)
            }.joinToString(" • ")
        }
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(1.5.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Normal,
                    fontSize = 10.5.sp
                ),
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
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
 * Sleek Widescreen Cinema Continue Watching Card:
 * - Frameless 14.dp rounded 16:9 thumbnail with frosted play disc, embedded Solar-Amber progress bar,
 *   and crisp episode/progress footer
 */
@Composable
fun ContinueWatchingCard(
    history: WatchHistoryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .width(196.dp)
            .clip(cardShape)
            .clickable(onClick = onClick)
            .testTag("continue_watching_${history.id.take(16)}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(cardShape)
                .background(ObsidianCard)
                .border(0.8.dp, GlassSoftRim, cardShape)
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
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.14f),
                                Color.Black.copy(alpha = 0.38f),
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xA607080C))
                        .border(1.1.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Resume",
                        tint = TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            if (history.season > 0L && history.episode > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xC207080C))
                        .border(0.6.dp, GlassSoftRim, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "S${history.season} • E${history.episode}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CinedorPink
                    )
                }
            }

            // Embedded Solar Coral-Amber Progress Track inside bottom edge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(history.progressFraction.coerceIn(0.06f, 1f))
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(CinedorGradientColors))
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = history.title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

/**
 * Modern Stadium Scoreboard Glass Card for Live & Upcoming Sports
 */
@Composable
fun SportsMatchCard(
    match: SportsMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(18.dp)
    val cardBrush = if (match.isLive) {
        Brush.linearGradient(
            listOf(
                Color(0xFF281619),
                Color(0xFF151826),
                Color(0xFF10131E)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                ObsidianCard,
                ObsidianSurface
            )
        )
    }

    Box(
        modifier = modifier
            .width(282.dp)
            .clip(cardShape)
            .background(cardBrush)
            .border(
                width = 0.9.dp,
                color = if (match.isLive) CinemaCoral.copy(alpha = 0.45f) else GlassSoftRim,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column {
            // League Header + Live Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (match.isLive) HotBadgeRed else CinemaAmber)
                    )
                    Text(
                        text = match.league,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (match.isLive) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(HotBadgeRed.copy(alpha = 0.2f))
                            .border(0.7.dp, HotBadgeRed.copy(alpha = 0.55f), CircleShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.6.sp
                            ),
                            color = HotBadgeRed
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Teams & Bold Center Scoreboard
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TeamColumn(name = match.homeTeam, logoUrl = match.homeLogo, modifier = Modifier.weight(1f))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = match.scoreText.ifBlank { "VS" },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 21.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = if (match.isLive) CinedorPink else TextPrimary
                    )
                    if (!match.isLive && match.startTime.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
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
                            color = TextMuted
                        )
                    }
                }

                TeamColumn(name = match.awayTeam, logoUrl = match.awayLogo, modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Sleek Bottom Action Pill
            val hasPlayableLiveStream = match.streamOptions.isNotEmpty() ||
                match.streamUrl.startsWith("http", ignoreCase = true)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (hasPlayableLiveStream) {
                            Brush.horizontalGradient(CinedorGradientColors)
                        } else if (match.isLive) {
                            Brush.horizontalGradient(
                                listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.08f))
                            )
                        } else {
                            Brush.horizontalGradient(listOf(ObsidianSurfaceVariant, ObsidianSurfaceVariant))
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
                            tint = ObsidianBackground,
                            modifier = Modifier.size(17.dp)
                        )
                    } else if (!match.isLive) {
                        Icon(
                            imageVector = CinedorIcons.NotificationsNone,
                            contentDescription = null,
                            tint = CinedorPink,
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
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        ),
                        color = when {
                            hasPlayableLiveStream -> ObsidianBackground
                            match.isLive -> TextPrimary
                            else -> CinedorPink
                        }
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
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(0.8.dp, GlassSoftRim, CircleShape),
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
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = TextPrimary.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Modern Frosted Cinema Genre Banner Tile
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
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(accentColors))
            .border(0.8.dp, GlassHairline, shape)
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
                alpha = 0.34f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                accentColors.first().copy(alpha = 0.88f),
                                accentColors.last().copy(alpha = 0.58f)
                            )
                        )
                    )
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                letterSpacing = 0.15.sp
            ),
            color = TextPrimary,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 18.dp)
        )
    }
}

/**
 * Frameless Luxury Upcoming Premiere Card with Frosted Date Pill & Reminder Bell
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
    val posterShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .width(126.dp)
            .clip(posterShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.67f)
                .clip(posterShape)
                .background(ObsidianCard)
                .border(0.8.dp, GlassSoftRim, posterShape)
        ) {
            CinedorPosterImage(
                primaryUrl = item.posterUrl,
                fallbackUrl = item.backdropUrl,
                title = item.title,
                targetWidthPx = 320,
                targetHeightPx = 470,
                modifier = Modifier.fillMaxSize()
            )

            // Top-left Smoked-Amber Date Badge
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xD40E1018))
                    .border(0.7.dp, GlassHairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = topDateLine,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    ),
                    color = TextPrimary
                )
                if (bottomDateLine.isNotBlank()) {
                    Text(
                        text = bottomDateLine,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.5.sp
                        ),
                        color = CinedorPink
                    )
                }
            }

            // Top-right Glass Reminder Bell Toggle
            IconButton(
                onClick = onToggleReminder,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (isReminded) {
                            CinemaCoral
                        } else {
                            Color(0xB307080C)
                        }
                    )
                    .border(
                        0.7.dp,
                        if (isReminded) Color.White.copy(alpha = 0.45f) else GlassHairline,
                        CircleShape
                    )
            ) {
                Icon(
                    imageVector = if (isReminded) {
                        CinedorIcons.NotificationsActive
                    } else {
                        CinedorIcons.NotificationsNone
                    },
                    contentDescription = if (isReminded) "Remove reminder" else "Remind me",
                    tint = if (isReminded) ObsidianBackground else Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }

            // Bottom subtle release status gradient
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xE007080C))
                        )
                    )
                    .padding(vertical = 6.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isReminded) "Reminded ✓" else item.releaseDate.ifBlank { "Coming Soon" }.take(14),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (isReminded) LiveEmerald else TextPrimary.copy(alpha = 0.92f),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

/**
 * Editorial Cinema Section Header:
 * - Warm Solar Amber-Coral accent pillar on the left
 * - Bold Outfit heading
 * - Frosted glass "See all ›" capsule pill on the right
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
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 3.5.dp, height = 18.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(CinedorGradientColors))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    letterSpacing = (-0.2).sp
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionLabel != null && onActionClick != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ObsidianCard)
                    .border(0.75.dp, GlassSoftRim, CircleShape)
                    .clickable(onClick = onActionClick)
                    .padding(start = 11.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = TextSecondary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = CinedorPink,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun ShimmerPosterRow(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "shimmer_alpha"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(0.67f)
                    .clip(RoundedCornerShape(14.dp))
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
        shape = RoundedCornerShape(20.dp),
        color = ObsidianCard,
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .border(
                1.dp,
                if (isApiKeyMissing) CinemaGold.copy(alpha = 0.55f) else GlassHairline,
                RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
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
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onRetry,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonPrimary,
                    contentColor = ObsidianBackground
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("retry_api_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    stringResource(R.string.retry),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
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
        shape = RoundedCornerShape(18.dp),
        color = ObsidianCard,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .border(0.9.dp, GlassSoftRim, RoundedCornerShape(18.dp))
            .animateContentSize()
    ) {
        Column(
            modifier = Modifier.padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(CinedorTintedSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = CinedorPink,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
