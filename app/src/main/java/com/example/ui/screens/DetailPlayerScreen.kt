package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.data.local.DownloadStatus
import com.example.data.local.DownloadedMediaItem
import com.example.data.local.buildDownloadId
import com.example.data.model.CaptionTrack
import com.example.data.model.CastMember
import com.example.data.model.DubOption
import com.example.data.model.MediaDetail
import com.example.data.model.MediaItem
import com.example.data.model.StaffDetail
import com.example.data.model.StreamOption
import com.example.data.remote.CinePulseJsonParser
import com.example.ui.components.AddSubtitleDialog
import com.example.ui.components.ApiErrorOrKeyCard
import com.example.ui.components.CinePulseVideoPlayer
import com.example.ui.components.CinedorPosterImage
import com.example.ui.components.PosterCard
import com.example.ui.components.VoiceSourceLanguage
import com.example.ui.components.rememberLiveVoicePermissionRequester
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaGradientColors
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.DetailUiState
import com.example.ui.viewmodel.UiState

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun DetailPlayerScreen(
    state: DetailUiState,
    isInWatchlist: Boolean,
    downloads: List<DownloadedMediaItem> = emptyList(),
    staffState: UiState<StaffDetail>? = null,
    subtitleScale: Float = 1.0f,
    autoPlayNextEpisode: Boolean = true,
    isInPipMode: Boolean = false,
    onEnterPip: (() -> Unit)? = null,
    onBack: () -> Unit,
    onToggleWatchlist: (MediaItem) -> Unit,
    onSelectEpisode: (season: Int, episode: Int) -> Unit,
    onSelectStream: (StreamOption) -> Unit,
    onSelectCaption: (CaptionTrack?) -> Unit,
    onAddSubtitleFile: (Uri, String, Boolean) -> Unit = { _, _, _ -> },
    onAddSubtitleUrl: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onAddSubtitleText: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onTranslateCaptionToBangla: (CaptionTrack) -> Unit = {},
    onSelectDub: (DubOption) -> Unit = {},
    onDownloadStream: (StreamOption) -> Unit = {},
    onPlayOffline: (DownloadedMediaItem) -> Unit = {},
    onViewDownloads: () -> Unit = {},
    onRetryStream: () -> Unit,
    onRetryDetail: () -> Unit,
    onOpenRelated: (MediaItem) -> Unit,
    onOpenStaff: (CastMember) -> Unit = {},
    onCloseStaff: () -> Unit = {},
    onProgressUpdate: (positionMs: Long, durationMs: Long, force: Boolean) -> Unit,
    onStreamExhausted: (StreamOption, Int?) -> Boolean
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val appName = stringResource(R.string.app_name)
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var infoExpanded by remember { mutableStateOf(false) }
    var subtitlesExpanded by remember { mutableStateOf(false) }
    var allEpisodesExpanded by remember { mutableStateOf(false) }
    var qualitySheetVisible by remember { mutableStateOf(false) }
    var languageSheetVisible by remember { mutableStateOf(false) }
    var resourceInfoDialogVisible by remember { mutableStateOf(false) }
    var sportsChannelDropdownExpanded by remember { mutableStateOf(false) }
    var seasonSheetVisible by remember { mutableStateOf(false) }
    var downloadSheetVisible by remember { mutableStateOf(false) }
    var addSubtitleDialogVisible by remember { mutableStateOf(false) }
    var selectedBottomTab by remember { mutableIntStateOf(0) }
    var liveVoiceTranslateEnabled by rememberSaveable { mutableStateOf(false) }
    var liveVoiceSourceLanguage by rememberSaveable { mutableStateOf(VoiceSourceLanguage.ENGLISH) }

    val requestLiveVoicePermission = rememberLiveVoicePermissionRequester { granted ->
        if (granted) {
            liveVoiceTranslateEnabled = true
        } else {
            liveVoiceTranslateEnabled = false
            Toast.makeText(
                context,
                "লাইভ কথা বাংলা অনুবাদের জন্য মাইক্রোফোন অনুমতি দিন",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val toggleLiveVoiceTranslate: () -> Unit = {
        if (liveVoiceTranslateEnabled) {
            liveVoiceTranslateEnabled = false
        } else if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Toast.makeText(
                context,
                "এই ডিভাইসে ভয়েস রেকগনিশন উপলব্ধ নয় — Add Subtitle → কথা / টেক্সট ব্যবহার করুন",
                Toast.LENGTH_LONG
            ).show()
        } else {
            requestLiveVoicePermission()
        }
    }

    // Smooth orientation & immersive bar control without flicker on toggle
    LaunchedEffect(isFullscreen) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        activity.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val window = activity.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isFullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(isFullscreen, isInPipMode) {
        if (isFullscreen || isInPipMode) {
            qualitySheetVisible = false
            languageSheetVisible = false
            resourceInfoDialogVisible = false
            sportsChannelDropdownExpanded = false
            seasonSheetVisible = false
            downloadSheetVisible = false
            onCloseStaff()
        }
        if (isInPipMode) {
            liveVoiceTranslateEnabled = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val activity = context.findActivity()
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
    val isLandscapeInline = !isFullscreen && !isInPipMode &&
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val effectivePlayerFull = isFullscreen || isInPipMode

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (effectivePlayerFull) Color.Black else ObsidianBackground)
            .then(
                if (effectivePlayerFull) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()
            )
    ) {
        // Unified Media3 Video Player Area
        Box(
            modifier = when {
                effectivePlayerFull -> Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                isLandscapeInline -> Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
                    .background(Color.Black)
                else -> Modifier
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

            if (activeStream != null) {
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
                    onOpenAddSubtitle = { addSubtitleDialogVisible = true },
                    onTranslateCaptionToBangla = onTranslateCaptionToBangla,
                    isTranslatingBangla = state.isTranslatingBangla,
                    liveVoiceTranslateEnabled = liveVoiceTranslateEnabled,
                    liveVoiceSourceLanguage = liveVoiceSourceLanguage,
                    onToggleLiveVoiceTranslate = toggleLiveVoiceTranslate,
                    onSelectVoiceSourceLanguage = { liveVoiceSourceLanguage = it },
                    onProgressUpdate = onProgressUpdate,
                    onStreamExhausted = onStreamExhausted,
                    onRefreshStream = onRetryStream,
                    hasNextEpisode = nextEpisodeTarget != null,
                    onNextEpisode = {
                        nextEpisodeTarget?.let { (nextS, nextE) ->
                            onSelectEpisode(nextS, nextE)
                        }
                    },
                    subtitleScale = subtitleScale,
                    autoPlayNextEpisode = autoPlayNextEpisode,
                    isInPipMode = isInPipMode,
                    onEnterPip = onEnterPip,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CinedorPosterImage(
                    primaryUrl = item.backdropUrl.ifBlank { item.posterUrl },
                    fallbackUrl = item.posterUrl,
                    title = item.title,
                    targetWidthPx = 720,
                    targetHeightPx = 420,
                    showTitleOnError = false,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.58f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isStreamLoading) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = CinemaCoral, strokeWidth = 3.dp)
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
                                    .background(Brush.horizontalGradient(CinemaGradientColors))
                                    .clickable(onClick = onRetryStream)
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ObsidianBackground)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Load Stream", style = MaterialTheme.typography.labelLarge, color = ObsidianBackground)
                                }
                            }
                        }
                    }
                }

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

        if (effectivePlayerFull) return@Column

        val currentDownloadId = remember(item.id, item.title, state.isMovie, state.selectedSeason, state.selectedEpisode) {
            buildDownloadId(item.id, item.title, state.isMovie, state.selectedSeason, state.selectedEpisode)
        }
        val currentDownloadRecord = remember(downloads, currentDownloadId) {
            downloads.firstOrNull { it.id == currentDownloadId }
        }
        val isPlayingOfflineNow = state.selectedStream?.url?.startsWith("file://", ignoreCase = true) == true
        val detail: MediaDetail? = (state.detailState as? UiState.Success)?.data
        val displayItem = detail?.item ?: item
        val isSportsLiveItem = displayItem.source.equals("sports", ignoreCase = true)
        val isYouTubeItem = displayItem.source.equals("youtube", ignoreCase = true) ||
            displayItem.id.startsWith("yt_")

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                item(key = "header_meta") {
                    DetailHeaderMetaSection(
                        displayItem = displayItem,
                        detail = detail,
                        infoExpanded = infoExpanded,
                        onToggleInfo = { infoExpanded = !infoExpanded },
                        isInWatchlist = isInWatchlist,
                        isSportsLiveItem = isSportsLiveItem,
                        isYouTubeItem = isYouTubeItem,
                        isPlayingOfflineNow = isPlayingOfflineNow,
                        currentDownloadRecord = currentDownloadRecord,
                        captions = state.captions,
                        selectedCaption = state.selectedCaption,
                        isTranslatingBangla = state.isTranslatingBangla,
                        onToggleWatchlist = { onToggleWatchlist(displayItem) },
                        onShare = {
                            runCatching {
                                val shareText = if (isYouTubeItem) {
                                    val vidId = com.example.data.remote.YouTubeFeedClient.extractRawVideoIdFromMedia(displayItem)
                                    "Watch ${displayItem.title} on $appName!\nhttps://www.youtube.com/watch?v=$vidId"
                                } else {
                                    "Watch ${displayItem.title} on $appName!"
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share via"))
                            }.onFailure {
                                Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDownloadClick = {
                            val isDone = currentDownloadRecord?.status == DownloadStatus.COMPLETED &&
                                currentDownloadRecord.localFilePath.isNotBlank()
                            val isActive = currentDownloadRecord?.isActive == true
                            when {
                                isDone && currentDownloadRecord != null && !isPlayingOfflineNow -> {
                                    onPlayOffline(currentDownloadRecord)
                                }
                                isActive -> onViewDownloads()
                                else -> downloadSheetVisible = true
                            }
                        },
                        onViewDownloads = onViewDownloads,
                        onRetryStream = onRetryStream,
                        onToggleSubtitlesPanel = { subtitlesExpanded = !subtitlesExpanded },
                        onOpenAddSubtitle = { addSubtitleDialogVisible = true },
                        onOpenStaff = onOpenStaff
                    )
                }

                item(key = "resources_section") {
                    DetailResourcesSection(
                        item = item,
                        state = state,
                        detail = detail,
                        downloads = downloads,
                        isSportsLiveItem = isSportsLiveItem,
                        isPlayingOfflineNow = isPlayingOfflineNow,
                        subtitlesExpanded = subtitlesExpanded,
                        allEpisodesExpanded = allEpisodesExpanded,
                        sportsChannelDropdownExpanded = sportsChannelDropdownExpanded,
                        liveVoiceTranslateEnabled = liveVoiceTranslateEnabled,
                        liveVoiceSourceLanguage = liveVoiceSourceLanguage,
                        onToggleSportsDropdown = { sportsChannelDropdownExpanded = it },
                        onOpenResourceInfo = { resourceInfoDialogVisible = true },
                        onOpenLanguageSheet = { languageSheetVisible = true },
                        onOpenQualitySheet = { qualitySheetVisible = true },
                        onOpenSeasonSheet = { seasonSheetVisible = true },
                        onToggleAllEpisodes = { allEpisodesExpanded = !allEpisodesExpanded },
                        onToggleSubtitlesPanel = { subtitlesExpanded = !subtitlesExpanded },
                        onSelectEpisode = onSelectEpisode,
                        onSelectStream = onSelectStream,
                        onSelectCaption = onSelectCaption,
                        onTranslateCaptionToBangla = onTranslateCaptionToBangla,
                        onToggleLiveVoiceTranslate = toggleLiveVoiceTranslate,
                        onSelectVoiceSourceLanguage = { liveVoiceSourceLanguage = it },
                        onOpenAddSubtitle = { addSubtitleDialogVisible = true }
                    )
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
                                CircularProgressIndicator(color = CinemaCoral, strokeWidth = 2.5.dp)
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
                        val loadedDetail = detailState.data
                        item(key = "detail_tabs") {
                            DetailBottomTabsHeader(
                                selectedBottomTab = selectedBottomTab,
                                totalCommentCount = maxOf(loadedDetail.totalCommentsCount, loadedDetail.comments.size),
                                onSelectTab = { selectedBottomTab = it }
                            )
                        }

                        if (selectedBottomTab == 0) {
                            if (loadedDetail.related.isEmpty()) {
                                item(key = "related_empty") {
                                    Text(
                                        text = "No similar titles listed yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                val rows = loadedDetail.related.chunked(3)
                                itemsIndexed(
                                    rows,
                                    key = { idx, row -> "rel_${idx}_${row.firstOrNull()?.id.orEmpty()}" }
                                ) { _, rowItems ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowItems.forEach { rel ->
                                            PosterCard(
                                                item = rel,
                                                onClick = { onOpenRelated(rel) },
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
                        } else {
                            if (loadedDetail.comments.isEmpty()) {
                                item(key = "comments_empty") {
                                    Text(
                                        text = "No viewer comments yet for this title.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                items(loadedDetail.comments, key = { it.id }) { comment ->
                                    CommentCard(comment = comment)
                                }
                            }
                        }
                    }
                }
            }

            if (!isSportsLiveItem) {
                val floatingIsDownloading = currentDownloadRecord?.isActive == true
                val floatingIsCompleted = currentDownloadRecord?.status == DownloadStatus.COMPLETED &&
                    currentDownloadRecord.localFilePath.isNotBlank()
                FloatingDownloadCta(
                    isPlayingOfflineNow = isPlayingOfflineNow,
                    currentDownloadRecord = currentDownloadRecord,
                    onClick = {
                        when {
                            isPlayingOfflineNow -> onViewDownloads()
                            floatingIsCompleted && currentDownloadRecord != null -> onPlayOffline(currentDownloadRecord)
                            floatingIsDownloading -> onViewDownloads()
                            else -> downloadSheetVisible = true
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    if (resourceInfoDialogVisible) {
        ResourceInfoDialog(onDismiss = { resourceInfoDialogVisible = false })
    }

    if (qualitySheetVisible && state.streams.isNotEmpty()) {
        StreamQualitySheet(
            streams = state.streams,
            selectedStream = state.selectedStream,
            onSelectStream = onSelectStream,
            onDismiss = { qualitySheetVisible = false }
        )
    }

    if (languageSheetVisible) {
        val detailForDubs: MediaDetail? = (state.detailState as? UiState.Success)?.data
        val sheetDubs = remember(detailForDubs, item) {
            val parsed = detailForDubs?.dubs.orEmpty()
            if (parsed.isNotEmpty()) {
                parsed.map { it.copy(label = CinePulseJsonParser.sanitizeDubLabel(it.label)) }
            } else {
                listOf(
                    DubOption(
                        subjectId = item.id,
                        label = CinePulseJsonParser.inferDubLabel(item.title, item.languageBadge),
                        detailPath = item.detailPath,
                        isCurrent = true
                    )
                )
            }
        }
        LanguageDubSheet(
            dubs = sheetDubs,
            onSelectDub = onSelectDub,
            onDismiss = { languageSheetVisible = false }
        )
    }

    if (seasonSheetVisible) {
        val detailForSeasons: MediaDetail? = (state.detailState as? UiState.Success)?.data
        val sheetSeasons = detailForSeasons?.seasons.orEmpty()
        if (sheetSeasons.isNotEmpty()) {
            SeasonPickerSheet(
                seasons = sheetSeasons,
                selectedSeason = state.selectedSeason,
                onSelectSeason = { se ->
                    val firstEp = se.episodes.firstOrNull()?.episode ?: 1
                    onSelectEpisode(se.seasonNumber, firstEp)
                },
                onDismiss = { seasonSheetVisible = false }
            )
        }
    }

    if (downloadSheetVisible) {
        DownloadQualitySheet(
            title = item.title,
            isMovie = state.isMovie,
            season = state.selectedSeason,
            episode = state.selectedEpisode,
            isStreamLoading = state.isStreamLoading,
            downloadableStreams = downloadableStreams,
            onDownloadStream = onDownloadStream,
            onRetryStream = onRetryStream,
            onDismiss = { downloadSheetVisible = false }
        )
    }

    if (staffState != null) {
        StaffProfileSheet(
            staffState = staffState,
            onOpenRelated = onOpenRelated,
            onDismiss = onCloseStaff
        )
    }

    if (addSubtitleDialogVisible) {
        AddSubtitleDialog(
            onAddSubtitleFile = onAddSubtitleFile,
            onAddSubtitleUrl = onAddSubtitleUrl,
            onAddSubtitleText = onAddSubtitleText,
            onStartLiveVoice = toggleLiveVoiceTranslate,
            onDismiss = { addSubtitleDialogVisible = false }
        )
    }
}
