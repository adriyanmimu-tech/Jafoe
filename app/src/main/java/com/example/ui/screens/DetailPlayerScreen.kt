package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.shadow
import com.example.data.local.DownloadStatus
import com.example.data.local.DownloadedMediaItem
import com.example.data.local.buildDownloadId
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CaptionTrack
import com.example.data.model.CastMember
import com.example.data.model.CommentItem
import com.example.data.model.DubOption
import com.example.data.model.MediaCategoryType
import com.example.data.model.MediaDetail
import com.example.data.model.MediaItem
import com.example.data.model.StaffDetail
import com.example.data.model.StreamOption
import com.example.ui.components.ApiErrorOrKeyCard
import com.example.ui.components.CinePulseVideoPlayer
import com.example.ui.components.PosterCard
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinedorGradientColors
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.CinedorMagenta
import com.example.ui.theme.CinedorPink
import com.example.ui.theme.CinedorTintedSurface
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DetailUiState
import com.example.ui.viewmodel.UiState

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * 100% MovieBox-faithful Detail & Video Player Screen (matching screenshots 132502 & 132504),
 * using Cinedor's Violet -> Magenta -> Pink logo accents.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailPlayerScreen(
    state: DetailUiState,
    isInWatchlist: Boolean,
    downloads: List<DownloadedMediaItem> = emptyList(),
    staffState: UiState<StaffDetail>? = null,
    onBack: () -> Unit,
    onToggleWatchlist: (MediaItem) -> Unit,
    onSelectEpisode: (season: Int, episode: Int) -> Unit,
    onSelectStream: (StreamOption) -> Unit,
    onSelectCaption: (CaptionTrack?) -> Unit,
    onSelectDub: (DubOption) -> Unit = {},
    onDownloadStream: (StreamOption) -> Unit = {},
    onPlayOffline: (DownloadedMediaItem) -> Unit = {},
    onViewDownloads: () -> Unit = {},
    onRetryStream: () -> Unit,
    onRetryDetail: () -> Unit,
    onOpenRelated: (MediaItem) -> Unit,
    onOpenStaff: (CastMember) -> Unit = {},
    onCloseStaff: () -> Unit = {},
    onProgressUpdate: (positionMs: Long, durationMs: Long) -> Unit,
    onStreamExhausted: (StreamOption, Int?) -> Boolean
) {
    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
    var isFullscreen by remember { mutableStateOf(false) }
    var infoExpanded by remember { mutableStateOf(false) }
    var subtitlesExpanded by remember { mutableStateOf(false) }
    var allEpisodesExpanded by remember { mutableStateOf(false) }
    var languageSheetVisible by remember { mutableStateOf(false) }
    var resourceInfoDialogVisible by remember { mutableStateOf(false) }
    var sportsChannelDropdownExpanded by remember { mutableStateOf(false) }
    var qualityDropdownExpanded by remember { mutableStateOf(false) }
    var seasonSheetVisible by remember { mutableStateOf(false) }
    var downloadSheetVisible by remember { mutableStateOf(false) }
    var selectedBottomTab by remember { mutableIntStateOf(0) }

    DisposableEffect(isFullscreen) {
        val activity = context.findActivity()
        activity?.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { w ->
                WindowCompat.getInsetsController(w, w.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
    }

    val item = state.selectedItem ?: return
    val downloadableStreams = remember(state.streams) {
        state.streams.filter { opt ->
            val u = opt.url.trim()
            u.startsWith("http", ignoreCase = true) &&
                !u.contains(".m3u8", ignoreCase = true) &&
                !u.contains(".mpd", ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else ObsidianBackground)
            .then(
                if (isFullscreen) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()
            )
    ) {
        // Single unified Media3 Video Player Area — stays mounted across fullscreen toggles without reloading!
        Box(
            modifier = if (isFullscreen) {
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            }
        ) {
            val activeStream = state.selectedStream
            val detailForTitle: MediaDetail? = (state.detailState as? UiState.Success)?.data
            val playerTitle = buildString {
                append((detailForTitle?.item ?: item).title)
                if ((detailForTitle?.seasons?.isNotEmpty() == true) || state.selectedSeason > 1 || state.selectedEpisode > 1) {
                    append(" • S${state.selectedSeason} E${state.selectedEpisode}")
                }
            }
            val nextEpisodeTarget = remember(detailForTitle, state.selectedSeason, state.selectedEpisode) {
                val seasons = detailForTitle?.seasons.orEmpty()
                if (seasons.isEmpty()) return@remember null
                val curSeasonIdx = seasons.indexOfFirst { it.seasonNumber == state.selectedSeason }
                if (curSeasonIdx < 0) return@remember null
                val curEps = seasons[curSeasonIdx].episodes
                val curEpIdx = curEps.indexOfFirst { it.episode == state.selectedEpisode }
                when {
                    curEpIdx >= 0 && curEpIdx + 1 < curEps.size -> {
                        val nextEp = curEps[curEpIdx + 1]
                        nextEp.season to nextEp.episode
                    }
                    curSeasonIdx + 1 < seasons.size -> {
                        seasons[curSeasonIdx + 1].episodes.firstOrNull()?.let { it.season to it.episode }
                    }
                    else -> null
                }
            }
            when {
                activeStream != null -> {
                    CinePulseVideoPlayer(
                        title = playerTitle,
                        stream = activeStream,
                        streams = state.streams,
                        caption = state.selectedCaption,
                        captions = state.captions,
                        initialPositionMs = state.resumePositionMs,
                        isFullscreen = isFullscreen,
                        onBack = {
                            if (isFullscreen) isFullscreen = false else onBack()
                        },
                        onToggleFullscreen = { isFullscreen = !isFullscreen },
                        onSelectStream = onSelectStream,
                        onSelectCaption = onSelectCaption,
                        onProgressUpdate = onProgressUpdate,
                        onStreamExhausted = onStreamExhausted,
                        onRefreshStream = onRetryStream,
                        hasNextEpisode = nextEpisodeTarget != null,
                        onNextEpisode = {
                            nextEpisodeTarget?.let { (nextS, nextE) ->
                                onSelectEpisode(nextS, nextE)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                else -> {
                    AsyncImage(
                        model = item.backdropUrl.ifBlank { item.posterUrl },
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isStreamLoading) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = CinedorMagenta, strokeWidth = 3.dp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Fetching HD stream…",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            ) {
                                Text(
                                    text = state.streamError ?: "Tap retry to load stream",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Brush.horizontalGradient(CinedorGradientColors))
                                        .clickable(onClick = onRetryStream)
                                        .padding(horizontal = 18.dp, vertical = 10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = TextPrimary)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Load Stream", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                    }
                                }
                            }
                        }
                    }

                    // Back chevron shown while stream is loading/unavailable (during playback, player overlay handles it & auto-hides cleanly)
                    IconButton(
                        onClick = {
                            if (isFullscreen) isFullscreen = false else onBack()
                        },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(if (isFullscreen) 14.dp else 4.dp)
                            .size(48.dp)
                            .testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isFullscreen) "Exit fullscreen" else "Back",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        if (isFullscreen) return@Column

        val currentDownloadId = remember(item.id, item.title, state.isMovie, state.selectedSeason, state.selectedEpisode) {
            buildDownloadId(item.id, item.title, state.isMovie, state.selectedSeason, state.selectedEpisode)
        }
        val currentDownloadRecord = remember(downloads, currentDownloadId) {
            downloads.firstOrNull { it.id == currentDownloadId }
        }
        val isPlayingOfflineNow = state.selectedStream?.url?.startsWith("file://", ignoreCase = true) == true
        val isSportsLiveItem = ((state.detailState as? UiState.Success)?.data?.item ?: item)
            .source.equals("sports", ignoreCase = true)

        // Scrollable Detail Body + Floating Luminous Bottom "Download" Pill (matching Screenshot 2!)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 92.dp)
        ) {
            item(key = "header_meta") {
                val detail: MediaDetail? = (state.detailState as? UiState.Success)?.data
                val displayItem = detail?.item ?: item

                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    // MovieBox Title + inline "Info >" Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = displayItem.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { infoExpanded = !infoExpanded }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Info",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = TextSecondary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Toggle info",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Exact MovieBox Pipe-Separated Metadata Line: 📺 | ⭐ 5.8 | 2019 | Japan | Anime | 1 seasons
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (displayItem.mediaType == MediaCategoryType.MOVIE) {
                                CinedorIcons.Movie
                            } else {
                                CinedorIcons.LiveTv
                            },
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        if (displayItem.rating.isNotBlank()) {
                            Text("|", color = ObsidianBorder, fontSize = 12.sp)
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = CinemaGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = displayItem.rating,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = CinemaGold
                            )
                        }
                        val metaTail = buildList {
                            if (displayItem.year.isNotBlank()) add(displayItem.year)
                            if (displayItem.country.isNotBlank()) add(displayItem.country)
                            displayItem.genres.firstOrNull()?.takeIf { it.isNotBlank() }?.let { add(it) }
                            val seasonCount = maxOf(detail?.seasons?.size ?: 0, detail?.seasonCount ?: 0)
                            if (seasonCount > 0) {
                                add("$seasonCount season${if (seasonCount > 1) "s" else ""}")
                            } else if (detail?.durationText?.isNotBlank() == true) {
                                add(detail.durationText)
                            }
                        }
                        if (metaTail.isNotEmpty()) {
                            Text(
                                text = "| ${metaTail.joinToString(" | ")}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Expandable Info Drawer (Synopsis + Cast, hidden by default just like MovieBox!)
                    AnimatedVisibility(visible = infoExpanded) {
                        val synopsis = detail?.synopsis?.ifBlank { displayItem.description }.orEmpty()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianCard)
                                .padding(12.dp)
                        ) {
                            if (displayItem.genres.isNotEmpty()) {
                                Text(
                                    text = displayItem.genres.joinToString(" • "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CinedorMagenta
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            if (synopsis.isNotBlank()) {
                                Text(
                                    text = synopsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            if (detail != null && detail.cast.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Cast & Stars",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(detail.cast, key = { it.id }) { member ->
                                        Column(
                                            modifier = Modifier
                                                .width(68.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onOpenStaff(member) }
                                                .padding(vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(ObsidianSurfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (member.avatarUrl.isNotBlank()) {
                                                    AsyncImage(
                                                        model = member.avatarUrl,
                                                        contentDescription = member.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Text(
                                                        text = member.name.take(2).uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSecondary
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = member.name,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Screenshot 2 Action Pills Row: Share • Download • View downloads • My List • Switch Server • Subtitles
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            MovieBoxActionPill(
                                icon = Icons.Rounded.Share,
                                label = stringResource(R.string.share),
                                active = false,
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Watch ${displayItem.title} on $appName!")
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share via"))
                                },
                                testTag = "detail_share_button"
                            )
                        }
                        if (!isSportsLiveItem) {
                            item {
                                val dlActive = currentDownloadRecord?.isActive == true
                                val dlDone = currentDownloadRecord?.isCompleted == true
                                val dlLabel = when {
                                    dlDone -> "Downloaded"
                                    dlActive -> "${currentDownloadRecord?.progressPercent ?: 0}%"
                                    else -> "Download"
                                }
                                MovieBoxActionPill(
                                    icon = when {
                                        dlDone -> CinedorIcons.DownloadDone
                                        else -> CinedorIcons.Download
                                    },
                                    label = dlLabel,
                                    active = dlDone || dlActive,
                                    onClick = {
                                        when {
                                            dlDone && currentDownloadRecord != null && !isPlayingOfflineNow -> {
                                                onPlayOffline(currentDownloadRecord)
                                            }
                                            dlActive -> onViewDownloads()
                                            else -> downloadSheetVisible = true
                                        }
                                    },
                                    testTag = "detail_download_pill"
                                )
                            }
                            item {
                                MovieBoxActionPill(
                                    icon = CinedorIcons.FolderCopy,
                                    label = "View downloads",
                                    active = false,
                                    onClick = onViewDownloads,
                                    testTag = "detail_view_downloads_pill"
                                )
                            }
                        }
                        item {
                            MovieBoxActionPill(
                                icon = if (isInWatchlist) Icons.Rounded.Check else CinedorIcons.PlaylistAdd,
                                label = if (isInWatchlist) "In list" else "My List",
                                active = isInWatchlist,
                                onClick = { onToggleWatchlist(displayItem) },
                                testTag = "detail_watchlist_button"
                            )
                        }
                        if (!isPlayingOfflineNow) {
                            item {
                                MovieBoxActionPill(
                                    icon = Icons.Rounded.Refresh,
                                    label = if (isSportsLiveItem) "Refresh Live" else "Switch Server",
                                    active = false,
                                    onClick = onRetryStream,
                                    testTag = "detail_refresh_stream"
                                )
                            }
                        }
                        if (state.captions.isNotEmpty()) {
                            item {
                                MovieBoxActionPill(
                                    icon = CinedorIcons.ClosedCaption,
                                    label = state.selectedCaption?.label ?: "Subtitles",
                                    active = state.selectedCaption != null,
                                    onClick = { subtitlesExpanded = !subtitlesExpanded },
                                    testTag = "detail_subtitles_toggle"
                                )
                            }
                        }
                    }
                }
            }

            // MovieBox "Resources" Section (Quality/Audio dropdown + Season dropdown + Subtitles + Episode Squares!)
            item(key = "resources_section") {
                val detail: MediaDetail? = (state.detailState as? UiState.Success)?.data
                val seasons = detail?.seasons.orEmpty()
                val currentSeason = seasons.firstOrNull { it.seasonNumber == state.selectedSeason }
                    ?: seasons.firstOrNull()

                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isSportsLiveItem) "Live Channels" else "Resources",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = TextPrimary
                        )
                        val resourceSubtitle = when {
                            isSportsLiveItem -> "Live Sports Feed"
                            isPlayingOfflineNow -> "Saved Offline"
                            !detail?.uploadedBy.isNullOrBlank() -> "Uploaded by ${detail?.uploadedBy}"
                            else -> "Original Resource"
                        }
                        Text(
                            text = resourceSubtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!isSportsLiveItem) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .border(1.1.dp, TextSecondary.copy(alpha = 0.72f), CircleShape)
                                    .clickable { resourceInfoDialogVisible = true }
                                    .testTag("detail_resources_info_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "?",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    ),
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Dropdown selectors row: Language/Dub selector ("Hindi dub v" / "Original Audio v") + Season dropdown
                    val availableDubs = remember(detail, item) {
                        val parsed = detail?.dubs.orEmpty()
                        if (parsed.isNotEmpty()) {
                            parsed
                        } else {
                            val bracket = Regex("\\[([^\\]]+)]").find(item.title)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                            val hint = bracket.ifBlank { item.languageBadge.trim() }
                            val label = when {
                                hint.isBlank() -> "Original Audio"
                                hint.contains("original", true) -> "Original Audio"
                                hint.contains("dub", true) -> hint
                                else -> "$hint dub"
                            }
                            listOf(
                                DubOption(
                                    subjectId = item.id,
                                    label = label,
                                    detailPath = item.detailPath,
                                    isCurrent = true
                                )
                            )
                        }
                    }
                    val activeDub = availableDubs.firstOrNull { it.isCurrent } ?: availableDubs.first()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSportsLiveItem) {
                            if (state.streams.size > 1) {
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ObsidianSurface,
                                        modifier = Modifier
                                            .border(1.dp, ObsidianBorder, RoundedCornerShape(8.dp))
                                            .clickable { sportsChannelDropdownExpanded = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = state.selectedStream?.label ?: "Select Channel",
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                                color = TextPrimary
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Select channel",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = sportsChannelDropdownExpanded,
                                        onDismissRequest = { sportsChannelDropdownExpanded = false }
                                    ) {
                                        state.streams.forEach { opt ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = opt.label,
                                                        color = if (state.selectedStream?.url == opt.url) CinedorMagenta else TextPrimary
                                                    )
                                                },
                                                onClick = {
                                                    sportsChannelDropdownExpanded = false
                                                    onSelectStream(opt)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // 1. Language / Original Audio Selector ("Original Audio ⌄" / "Hindi dub ⌄")
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF13161C),
                                modifier = Modifier
                                    .border(1.dp, Color(0xFF2E3340), RoundedCornerShape(8.dp))
                                    .clickable { languageSheetVisible = true }
                                    .testTag("detail_language_dub_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = activeDub.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = TextPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Select language",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // 2. Season Selector ("Season 01 ⌄") — always shown right beside Audio for series/anime/dramas
                            if (seasons.isNotEmpty() && currentSeason != null) {
                                val formattedSeasonLabel = remember(currentSeason) {
                                    val raw = currentSeason.title.trim()
                                    val digits = Regex("^Season\\s+(\\d+)$", RegexOption.IGNORE_CASE)
                                        .find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                    if (digits != null) {
                                        "Season ${digits.toString().padStart(2, '0')}"
                                    } else {
                                        raw.ifBlank { "Season ${currentSeason.seasonNumber.toString().padStart(2, '0')}" }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF13161C),
                                    modifier = Modifier
                                        .border(1.dp, Color(0xFF2E3340), RoundedCornerShape(8.dp))
                                        .clickable { seasonSheetVisible = true }
                                        .testTag("detail_season_selector_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = formattedSeasonLabel,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = TextPrimary
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Select season",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // 3. Original Resource Quality / Stream Selector
                            if (state.streams.size > 1 && !isPlayingOfflineNow) {
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ObsidianSurface,
                                        modifier = Modifier
                                            .border(1.dp, ObsidianBorder, RoundedCornerShape(8.dp))
                                            .clickable { qualityDropdownExpanded = true }
                                            .testTag("detail_resource_quality_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = CinedorIcons.HighQuality,
                                                contentDescription = null,
                                                tint = CinedorPink,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = state.selectedStream?.quality?.ifBlank { "HD" } ?: "Quality",
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                                color = TextPrimary
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Select quality",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = qualityDropdownExpanded,
                                        onDismissRequest = { qualityDropdownExpanded = false },
                                        modifier = Modifier.background(ObsidianCard)
                                    ) {
                                        state.streams.forEach { opt ->
                                            val cleanLbl = com.example.data.model.BrandSanitizer.cleanStreamLabel(
                                                raw = opt.label,
                                                quality = opt.quality,
                                                format = opt.format
                                            )
                                            val selected = state.selectedStream?.url == opt.url
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = cleanLbl,
                                                        color = if (selected) CinedorMagenta else TextPrimary,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    qualityDropdownExpanded = false
                                                    onSelectStream(opt)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Expandable Subtitles Pill Strip
                    AnimatedVisibility(visible = subtitlesExpanded && state.captions.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = state.selectedCaption == null,
                                    onClick = { onSelectCaption(null) },
                                    label = { Text("Off", style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                            items(state.captions, key = { it.url }) { track ->
                                FilterChip(
                                    selected = state.selectedCaption?.url == track.url,
                                    onClick = { onSelectCaption(track) },
                                    label = { Text(track.label, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CinedorTintedSurface,
                                        selectedLabelColor = CinedorMagenta,
                                        containerColor = ObsidianCard,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }

                    // Original Movie Resource Banner Card (matching screenshot: full-width teal-emerald gradient card with cyan->emerald text)
                    if (!isSportsLiveItem && (currentSeason == null || currentSeason.episodes.isEmpty())) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val displayItemForResource = detail?.item ?: item
                        val baseResTitle = detail?.resourceTitle?.takeIf { it.isNotBlank() }
                            ?: displayItemForResource.title
                        val hasBrackets = baseResTitle.contains("[") && baseResTitle.contains("]")
                        val resourceBannerText = remember(baseResTitle, activeDub.label, state.selectedStream?.quality, displayItemForResource.qualityBadge) {
                            if (hasBrackets) {
                                baseResTitle
                            } else {
                                buildString {
                                    append(baseResTitle)
                                    val langTag = activeDub.label
                                        .removeSuffix(" dub")
                                        .removeSuffix(" Dub")
                                        .takeIf { it.isNotBlank() && !it.equals("Original Audio", ignoreCase = true) }
                                    if (!langTag.isNullOrBlank()) {
                                        append(" [$langTag]")
                                    }
                                    val qualTag = state.selectedStream?.quality?.takeIf { it.isNotBlank() }
                                        ?: displayItemForResource.qualityBadge.takeIf { it.isNotBlank() }
                                    if (!qualTag.isNullOrBlank()) {
                                        append("[$qualTag]")
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xFF0E2A36),
                                            Color(0xFF0E342D),
                                            Color(0xFF103E26)
                                        )
                                    )
                                )
                                .border(
                                    width = 0.9.dp,
                                    color = Color(0xFF00E676).copy(alpha = 0.24f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (state.streams.size > 1 && !isPlayingOfflineNow) {
                                        qualityDropdownExpanded = true
                                    } else {
                                        onRetryStream()
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .testTag("detail_original_resource_card")
                        ) {
                            Text(
                                text = resourceBannerText,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xFF29B6F6),
                                            Color(0xFF1CE0A8),
                                            Color(0xFF00E676)
                                        )
                                    )
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Square Episode Row ("All" | "01" | "02" | "03"...) + Expandable Full Episode Grid
                    if (currentSeason != null && currentSeason.episodes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .size(width = 54.dp, height = 50.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (allEpisodesExpanded) CinedorTintedSurface else ObsidianCard)
                                        .then(
                                            if (allEpisodesExpanded) {
                                                Modifier.border(
                                                    1.dp,
                                                    CinedorMagenta.copy(alpha = 0.55f),
                                                    RoundedCornerShape(8.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { allEpisodesExpanded = !allEpisodesExpanded }
                                        .testTag("episodes_all_toggle"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (allEpisodesExpanded) "Hide" else "All",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (allEpisodesExpanded) CinedorMagenta else TextPrimary
                                    )
                                }
                            }
                            items(currentSeason.episodes, key = { "${it.season}_${it.episode}" }) { ep ->
                                val selected = state.selectedSeason == ep.season && state.selectedEpisode == ep.episode
                                val epDownloadId = buildDownloadId(item.id, item.title, false, ep.season, ep.episode)
                                val epDownloaded = downloads.any { it.id == epDownloadId && it.status == DownloadStatus.COMPLETED }
                                Box(
                                    modifier = Modifier
                                        .size(width = 54.dp, height = 50.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (selected) CinedorTintedSurface else ObsidianCard
                                        )
                                        .then(
                                            if (selected) {
                                                Modifier.border(
                                                    1.dp,
                                                    CinedorMagenta.copy(alpha = 0.5f),
                                                    RoundedCornerShape(8.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { onSelectEpisode(ep.season, ep.episode) }
                                        .testTag("episode_chip_${ep.season}_${ep.episode}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = ep.episode.toString().padStart(2, '0'),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) CinedorMagenta else TextPrimary
                                    )
                                    if (epDownloaded) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(CinedorPink)
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = allEpisodesExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ObsidianSurface)
                                    .border(1.dp, ObsidianBorder.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${currentSeason.title} • ${currentSeason.episodes.size} Episodes",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                                currentSeason.episodes.chunked(6).forEach { rowEps ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowEps.forEach { ep ->
                                            val selected = state.selectedSeason == ep.season && state.selectedEpisode == ep.episode
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(44.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (selected) CinedorTintedSurface else ObsidianCard)
                                                    .then(
                                                        if (selected) {
                                                            Modifier.border(
                                                                1.dp,
                                                                CinedorMagenta.copy(alpha = 0.55f),
                                                                RoundedCornerShape(8.dp)
                                                            )
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                                    .clickable {
                                                        onSelectEpisode(ep.season, ep.episode)
                                                        allEpisodesExpanded = false
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = ep.episode.toString().padStart(2, '0'),
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = if (selected) CinedorMagenta else TextPrimary
                                                )
                                            }
                                        }
                                        repeat(6 - rowEps.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (val detailState = state.detailState) {
                is UiState.Loading -> {
                    item(key = "detail_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = CinedorMagenta, strokeWidth = 2.5.dp)
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "detail_error") {
                        ApiErrorOrKeyCard(
                            message = detailState.message,
                            isApiKeyMissing = detailState.isApiKeyMissing,
                            onRetry = onRetryDetail
                        )
                    }
                }

                is UiState.Success -> {
                    val detail = detailState.data

                    // Left-aligned MovieBox Tabs: "For you" (white underline) | "Comments(71)•"
                    item(key = "detail_tabs") {
                        Spacer(modifier = Modifier.height(14.dp))
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .clickable { selectedBottomTab = 0 }
                                        .padding(bottom = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "For you",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = if (selectedBottomTab == 0) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 17.sp
                                        ),
                                        color = if (selectedBottomTab == 0) Color.White else TextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(54.dp)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selectedBottomTab == 0) Color.White else Color.Transparent
                                            )
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .clickable { selectedBottomTab = 1 }
                                        .padding(bottom = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(verticalAlignment = Alignment.Top) {
                                        val totalCommentCount = maxOf(detail.totalCommentsCount, detail.comments.size)
                                        val commentCountLabel = if (totalCommentCount > 99) "99+" else totalCommentCount.toString()
                                        Text(
                                            text = "Comments($commentCountLabel)",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = if (selectedBottomTab == 1) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 17.sp
                                            ),
                                            color = if (selectedBottomTab == 1) Color.White else TextSecondary
                                        )
                                        if (totalCommentCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(start = 3.dp, top = 2.dp)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFFF4D4F))
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(64.dp)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selectedBottomTab == 1) Color.White else Color.Transparent
                                            )
                                    )
                                }
                            }
                            HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.5f))
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (selectedBottomTab == 0) {
                        if (detail.related.isEmpty()) {
                            item(key = "related_empty") {
                                Text(
                                    text = "No similar titles listed yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(detail.related.chunked(3)) { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { rel ->
                                        PosterCard(
                                            item = rel,
                                            onClick = { onOpenRelated(rel) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        if (detail.comments.isEmpty()) {
                            item(key = "comments_empty") {
                                Text(
                                    text = "No viewer comments yet for this title.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(detail.comments, key = { it.id }) { comment ->
                                CommentCard(comment = comment)
                            }
                        }
                    }
                }
            }
        }

            // Floating Luminous Bottom "Download" Pill CTA (hidden for Live Sports streams)
            if (!isSportsLiveItem) {
            val floatingIsDownloading = currentDownloadRecord?.isActive == true
            val floatingIsCompleted = currentDownloadRecord?.isCompleted == true
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .shadow(
                        elevation = 18.dp,
                        shape = CircleShape,
                        ambientColor = CinedorMagenta,
                        spotColor = CinedorPink
                    )
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(CinedorGradientColors))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .clickable {
                        when {
                            isPlayingOfflineNow -> onViewDownloads()
                            floatingIsCompleted && currentDownloadRecord != null -> onPlayOffline(currentDownloadRecord)
                            floatingIsDownloading -> onViewDownloads()
                            else -> downloadSheetVisible = true
                        }
                    }
                    .padding(horizontal = 30.dp, vertical = 13.dp)
                    .testTag("detail_floating_download_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when {
                        isPlayingOfflineNow -> {
                            Icon(
                                imageVector = CinedorIcons.OfflinePin,
                                contentDescription = "Offline saved",
                                tint = ObsidianBackground,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Offline Mode",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.5.sp
                                ),
                                color = ObsidianBackground
                            )
                        }
                        floatingIsDownloading -> {
                            CircularProgressIndicator(
                                color = ObsidianBackground,
                                strokeWidth = 2.2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Downloading ${currentDownloadRecord?.progressPercent ?: 0}%",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                ),
                                color = ObsidianBackground
                            )
                        }
                        floatingIsCompleted -> {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Play offline",
                                tint = ObsidianBackground,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Play Offline",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.5.sp
                                ),
                                color = ObsidianBackground
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = CinedorIcons.DownloadForOffline,
                                contentDescription = "Download video",
                                tint = ObsidianBackground,
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = "Download",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                ),
                                color = ObsidianBackground
                            )
                        }
                    }
                }
            }
            }
        }
    }

    // Resource Info Dialog when tapping (?) next to Resources
    if (resourceInfoDialogVisible) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { resourceInfoDialogVisible = false },
            containerColor = ObsidianSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    text = "About Resources",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = "Resources show the original media file and audio track currently loaded for playback. Use the language or quality selector to switch audio tracks or resolutions anytime.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { resourceInfoDialogVisible = false }) {
                    Text("Got it", color = CinedorMagenta, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // "Select language" Modal Sheet
    if (languageSheetVisible) {
        val detailForDubs: MediaDetail? = (state.detailState as? UiState.Success)?.data
        val sheetDubs = remember(detailForDubs, item) {
            val parsed = detailForDubs?.dubs.orEmpty()
            if (parsed.isNotEmpty()) {
                parsed
            } else {
                val bracket = Regex("\\[([^\\]]+)]").find(item.title)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val hint = bracket.ifBlank { item.languageBadge.trim() }
                val label = when {
                    hint.isBlank() -> "Original Audio"
                    hint.contains("original", true) -> "Original Audio"
                    hint.contains("dub", true) -> hint
                    else -> "$hint dub"
                }
                listOf(
                    DubOption(
                        subjectId = item.id,
                        label = label,
                        detailPath = item.detailPath,
                        isCurrent = true
                    )
                )
            }
        }
        ModalBottomSheet(
            onDismissRequest = { languageSheetVisible = false },
            containerColor = Color(0xFF101218),
            contentColor = TextPrimary,
            dragHandle = null,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 26.dp)
                    .testTag("select_language_sheet")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Select language",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = Color.White
                    )
                    IconButton(
                        onClick = { languageSheetVisible = false },
                        modifier = Modifier.testTag("close_select_language_sheet")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close language selector",
                            tint = Color(0xFF8C92A4),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                HorizontalDivider(color = Color(0xFF232630), thickness = 0.8.dp)
                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    sheetDubs.forEach { dub ->
                        val isSelected = dub.isCurrent
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) {
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF142E32), Color(0xFF16422C))
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF23252C), Color(0xFF23252C))
                                        )
                                    }
                                )
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            1.dp,
                                            Color(0xFF00E676).copy(alpha = 0.35f),
                                            RoundedCornerShape(10.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable {
                                    languageSheetVisible = false
                                    if (!isSelected) {
                                        onSelectDub(dub)
                                    }
                                }
                                .testTag("dub_option_${dub.label.lowercase().replace(" ", "_")}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dub.label,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 15.5.sp
                                ),
                                color = if (isSelected) Color(0xFF00E676) else Color(0xFFB4BAC8)
                            )
                        }
                    }
                }
            }
        }
    }

    // "Select season" Modal Sheet
    if (seasonSheetVisible) {
        val detailForSeasons: MediaDetail? = (state.detailState as? UiState.Success)?.data
        val sheetSeasons = detailForSeasons?.seasons.orEmpty()
        if (sheetSeasons.isNotEmpty()) {
            ModalBottomSheet(
                onDismissRequest = { seasonSheetVisible = false },
                containerColor = Color(0xFF101218),
                contentColor = TextPrimary,
                dragHandle = null,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 26.dp)
                        .testTag("select_season_sheet")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Select season (${sheetSeasons.size})",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = Color.White
                        )
                        IconButton(
                            onClick = { seasonSheetVisible = false },
                            modifier = Modifier.testTag("close_select_season_sheet")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close season selector",
                                tint = Color(0xFF8C92A4),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = Color(0xFF232630), thickness = 0.8.dp)
                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        sheetSeasons.forEach { se ->
                            val isSelected = se.seasonNumber == state.selectedSeason
                            val paddedTitle = run {
                                val raw = se.title.trim()
                                val num = Regex("^Season\\s+(\\d+)$", RegexOption.IGNORE_CASE)
                                    .find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                if (num != null) "Season ${num.toString().padStart(2, '0')}"
                                else raw.ifBlank { "Season ${se.seasonNumber.toString().padStart(2, '0')}" }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelected) {
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFF142E32), Color(0xFF16422C))
                                            )
                                        } else {
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFF23252C), Color(0xFF23252C))
                                            )
                                        }
                                    )
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                1.dp,
                                                Color(0xFF00E676).copy(alpha = 0.38f),
                                                RoundedCornerShape(10.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        seasonSheetVisible = false
                                        if (!isSelected) {
                                            val firstEp = se.episodes.firstOrNull()?.episode ?: 1
                                            onSelectEpisode(se.seasonNumber, firstEp)
                                        }
                                    }
                                    .padding(horizontal = 16.dp)
                                    .testTag("season_option_${se.seasonNumber}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = paddedTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 15.5.sp
                                        ),
                                        color = if (isSelected) Color(0xFF00E676) else Color(0xFFE4E7EF)
                                    )
                                    Text(
                                        text = "• ${se.episodes.size} Ep${if (se.episodes.size != 1) "s" else ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) Color(0xFF00E676).copy(alpha = 0.85f) else Color(0xFF8C92A4)
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected season",
                                        tint = Color(0xFF00E676),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Download Quality Picker Bottom Sheet
    if (downloadSheetVisible) {
        ModalBottomSheet(
            onDismissRequest = { downloadSheetVisible = false },
            containerColor = ObsidianSurface,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Download for Offline",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val epLabel = if (state.isMovie) "Full Movie" else "Season ${state.selectedSeason} • Episode ${state.selectedEpisode}"
                        Text(
                            text = "${item.title} ($epLabel)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                when {
                    state.isStreamLoading && downloadableStreams.isEmpty() -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                color = CinedorMagenta,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Loading available video qualities…", color = TextSecondary)
                        }
                    }

                    downloadableStreams.isEmpty() -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp)
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "No direct MP4 stream loaded yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tap Refresh Stream to fetch downloadable MP4 resolutions.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Brush.horizontalGradient(CinedorGradientColors))
                                        .clickable {
                                            downloadSheetVisible = false
                                            onRetryStream()
                                        }
                                        .padding(horizontal = 18.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = "Refresh Stream",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = ObsidianBackground
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        downloadableStreams.forEach { opt ->
                            val qualityTag = when {
                                opt.quality.contains("1080", ignoreCase = true) -> "Full HD • Sharpest"
                                opt.quality.contains("720", ignoreCase = true) -> "HD • Recommended"
                                opt.quality.contains("480", ignoreCase = true) -> "Balanced • Fast"
                                opt.quality.contains("360", ignoreCase = true) -> "Data Saver"
                                else -> "Direct MP4"
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                                    .border(1.dp, ObsidianBorder.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
                                    .clickable {
                                        downloadSheetVisible = false
                                        onDownloadStream(opt)
                                    }
                                    .testTag("download_quality_${opt.quality}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(CinedorTintedSurface)
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = opt.quality.ifBlank { "HD" },
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                color = CinedorPink
                                            )
                                        }
                                        Column {
                                            val cleanDownloadLabel = com.example.data.model.BrandSanitizer.cleanStreamLabel(
                                                raw = opt.label,
                                                quality = opt.quality,
                                                format = opt.format
                                            )
                                            Text(
                                                text = cleanDownloadLabel,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append(qualityTag)
                                                    if (opt.sizeText.isNotBlank()) append(" • ${opt.sizeText}")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = CinedorIcons.Download,
                                        contentDescription = "Download ${opt.quality}",
                                        tint = CinedorPink,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
            }
        }
    }

    if (staffState != null) {
        ModalBottomSheet(
            onDismissRequest = onCloseStaff,
            containerColor = ObsidianSurface,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                when (staffState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = CinedorMagenta)
                        }
                    }

                    is UiState.Error -> {
                        Text(
                            text = staffState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    }

                    is UiState.Success -> {
                        val staff = staffState.data
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianCard),
                                contentAlignment = Alignment.Center
                            ) {
                                if (staff.member.avatarUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = staff.member.avatarUrl,
                                        contentDescription = staff.member.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = staff.member.name.take(2).uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = staff.member.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                if (staff.member.role.isNotBlank()) {
                                    Text(
                                        text = staff.member.role,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CinedorMagenta
                                    )
                                }
                            }
                        }

                        if (staff.bio.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = staff.bio,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Known For",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (staff.works.isEmpty()) {
                            Text(
                                text = "No filmography titles found yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 16.dp)
                            ) {
                                items(staff.works.take(12), key = { "${it.source}:${it.id}:${it.title}" }) { work ->
                                    PosterCard(
                                        item = work,
                                        onClick = {
                                            onCloseStaff()
                                            onOpenRelated(work)
                                        },
                                        modifier = Modifier.width(114.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MovieBoxActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (active) CinedorTintedSurface else ObsidianCard,
        modifier = Modifier
            .height(38.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) CinedorMagenta else TextPrimary,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                ),
                color = if (active) CinedorMagenta else TextPrimary
            )
        }
    }
}

@Composable
private fun CommentCard(comment: CommentItem) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianCard,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .border(0.7.dp, ObsidianBorder.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ObsidianSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (comment.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = comment.avatarUrl,
                        contentDescription = comment.author,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = comment.author.take(1).uppercase().ifBlank { "C" },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = CinedorMagenta
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = comment.author,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (comment.timeText.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = comment.timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                if (comment.likes > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "♥ ${comment.likes}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }
    }
}
