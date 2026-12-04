package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadStatus
import com.example.data.local.DownloadedMediaItem
import com.example.data.local.buildDownloadId
import com.example.data.model.CaptionTrack
import com.example.data.model.CastMember
import com.example.data.model.CommentItem
import com.example.data.model.DubOption
import com.example.data.model.MediaCategoryType
import com.example.data.model.MediaDetail
import com.example.data.model.MediaItem
import com.example.data.model.SeasonInfo
import com.example.data.model.StreamOption
import com.example.data.remote.BanglaSubtitleEngine
import com.example.data.remote.CinePulseJsonParser
import com.example.ui.components.CinedorPosterImage
import com.example.ui.components.VoiceSourceLanguage
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaGradientColors
import com.example.ui.theme.CinemaPeach
import com.example.ui.theme.CinemaTintedSurface
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.GlassHairline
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
import com.example.ui.viewmodel.DetailUiState

@Composable
internal fun DetailHeaderMetaSection(
    displayItem: MediaItem,
    detail: MediaDetail?,
    infoExpanded: Boolean,
    onToggleInfo: () -> Unit,
    isInWatchlist: Boolean,
    isSportsLiveItem: Boolean,
    isYouTubeItem: Boolean = false,
    isPlayingOfflineNow: Boolean,
    currentDownloadRecord: DownloadedMediaItem?,
    captions: List<CaptionTrack>,
    selectedCaption: CaptionTrack?,
    isTranslatingBangla: Boolean = false,
    onToggleWatchlist: () -> Unit,
    onShare: () -> Unit,
    onDownloadClick: () -> Unit,
    onViewDownloads: () -> Unit,
    onRetryStream: () -> Unit,
    onToggleSubtitlesPanel: () -> Unit,
    onOpenAddSubtitle: () -> Unit = {},
    onOpenStaff: (CastMember) -> Unit
) {
    val isDownloadDone = currentDownloadRecord?.status == DownloadStatus.COMPLETED &&
        currentDownloadRecord.localFilePath.isNotBlank()
    val isDownloadActive = currentDownloadRecord?.isActive == true

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = displayItem.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 21.sp
                ),
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ObsidianCard)
                    .border(0.75.dp, GlassSoftRim, CircleShape)
                    .clickable(onClick = onToggleInfo)
                    .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
            ) {
                Text(
                    text = if (infoExpanded) "Hide Info" else "Info",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Toggle info",
                    tint = CinemaPeach,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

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
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = CinemaGold,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = displayItem.rating,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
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
                val prefix = if (displayItem.rating.isNotBlank()) "• " else ""
                Text(
                    text = prefix + metaTail.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        AnimatedVisibility(visible = infoExpanded) {
            val synopsis = detail?.synopsis?.ifBlank { displayItem.description }.orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCard)
                    .border(0.8.dp, GlassSoftRim, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                if (displayItem.genres.isNotEmpty()) {
                    Text(
                        text = displayItem.genres.joinToString(" • "),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = CinemaPeach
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
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Cast & Crew",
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

        Spacer(modifier = Modifier.height(14.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                DetailActionPill(
                    icon = if (isInWatchlist) Icons.Rounded.Check else CinedorIcons.PlaylistAdd,
                    label = stringResource(if (isInWatchlist) R.string.in_my_list else R.string.my_list),
                    active = isInWatchlist,
                    onClick = onToggleWatchlist,
                    testTag = "detail_watchlist_button"
                )
            }
            item {
                DetailActionPill(
                    icon = Icons.Rounded.Share,
                    label = stringResource(R.string.share),
                    active = false,
                    onClick = onShare,
                    testTag = "detail_share_button"
                )
            }
            if (!isSportsLiveItem && !isYouTubeItem) {
                item {
                    val dlLabel = when {
                        isDownloadDone -> "Downloaded"
                        isDownloadActive -> "${currentDownloadRecord?.progressPercent ?: 0}%"
                        else -> stringResource(R.string.detail_download)
                    }
                    DetailActionPill(
                        icon = if (isDownloadDone) CinedorIcons.DownloadDone else CinedorIcons.Download,
                        label = dlLabel,
                        active = isDownloadDone || isDownloadActive,
                        onClick = onDownloadClick,
                        testTag = "detail_download_pill"
                    )
                }
                item {
                    DetailActionPill(
                        icon = CinedorIcons.FolderCopy,
                        label = stringResource(R.string.nav_downloads),
                        active = false,
                        onClick = onViewDownloads,
                        testTag = "detail_view_downloads_pill"
                    )
                }
            }
            if (!isPlayingOfflineNow && !isYouTubeItem) {
                item {
                    DetailActionPill(
                        icon = Icons.Rounded.Refresh,
                        label = if (isSportsLiveItem) "Refresh Live" else "Switch Server",
                        active = false,
                        onClick = onRetryStream,
                        testTag = "detail_refresh_stream"
                    )
                }
            }
            if (!isYouTubeItem) {
                item {
                    val ccPillLabel = when {
                        isTranslatingBangla -> "বাংলা হচ্ছে…"
                        selectedCaption != null -> selectedCaption.label
                        else -> stringResource(R.string.detail_subtitles)
                    }
                    DetailActionPill(
                        icon = CinedorIcons.ClosedCaption,
                        label = ccPillLabel,
                        active = selectedCaption != null || isTranslatingBangla,
                        onClick = onToggleSubtitlesPanel,
                        testTag = "detail_subtitles_toggle"
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailResourcesSection(
    item: MediaItem,
    state: DetailUiState,
    detail: MediaDetail?,
    downloads: List<DownloadedMediaItem>,
    isSportsLiveItem: Boolean,
    isPlayingOfflineNow: Boolean,
    subtitlesExpanded: Boolean,
    allEpisodesExpanded: Boolean,
    sportsChannelDropdownExpanded: Boolean,
    liveVoiceTranslateEnabled: Boolean = false,
    liveVoiceSourceLanguage: VoiceSourceLanguage = VoiceSourceLanguage.ENGLISH,
    onToggleSportsDropdown: (Boolean) -> Unit,
    onOpenResourceInfo: () -> Unit,
    onOpenLanguageSheet: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenSeasonSheet: () -> Unit,
    onToggleAllEpisodes: () -> Unit,
    onToggleSubtitlesPanel: () -> Unit = {},
    onSelectEpisode: (Int, Int) -> Unit,
    onSelectStream: (StreamOption) -> Unit,
    onSelectCaption: (CaptionTrack?) -> Unit,
    onTranslateCaptionToBangla: (CaptionTrack) -> Unit = {},
    onToggleLiveVoiceTranslate: () -> Unit = {},
    onSelectVoiceSourceLanguage: (VoiceSourceLanguage) -> Unit = {},
    onOpenAddSubtitle: () -> Unit = {}
) {
    val seasons = detail?.seasons.orEmpty()
    val currentSeason = seasons.firstOrNull { it.seasonNumber == state.selectedSeason }
        ?: seasons.firstOrNull()

    val availableDubs = remember(detail, item) {
        val parsed = detail?.dubs.orEmpty()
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
    val activeDub = availableDubs.firstOrNull { it.isCurrent } ?: availableDubs.first()

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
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
                !detail?.uploadedBy.isNullOrBlank() -> "Source: ${detail?.uploadedBy}"
                else -> "HD Stream"
            }
            Text(
                text = resourceSubtitle,
                style = MaterialTheme.typography.bodySmall,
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
                        .border(1.dp, TextSecondary.copy(alpha = 0.7f), CircleShape)
                        .clickable(onClick = onOpenResourceInfo)
                        .testTag("detail_resources_info_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "?",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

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
                        ResourceSelectorChip(
                            label = state.selectedStream?.label ?: "Select Channel",
                            onClick = { onToggleSportsDropdown(true) }
                        )
                        DropdownMenu(
                            expanded = sportsChannelDropdownExpanded,
                            onDismissRequest = { onToggleSportsDropdown(false) }
                        ) {
                            state.streams.forEach { opt ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = opt.label,
                                            color = if (state.selectedStream?.url == opt.url) CinemaPeach else TextPrimary
                                        )
                                    },
                                    onClick = {
                                        onToggleSportsDropdown(false)
                                        onSelectStream(opt)
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Direct Quality Selector Chip
                if (state.streams.isNotEmpty()) {
                    val qLabel = state.selectedStream?.quality?.ifBlank { "HD" } ?: "Auto"
                    ResourceSelectorChip(
                        label = "${stringResource(R.string.detail_quality)}: $qLabel",
                        highlighted = true,
                        onClick = onOpenQualitySheet,
                        testTag = "detail_quality_selector_button"
                    )
                }

                // Language / Dub Selector Chip
                ResourceSelectorChip(
                    label = activeDub.label,
                    onClick = onOpenLanguageSheet,
                    testTag = "detail_language_dub_button"
                )

                // Season Selector Chip
                if (seasons.size > 1 && currentSeason != null) {
                    ResourceSelectorChip(
                        label = formatSeasonTitle(currentSeason),
                        onClick = onOpenSeasonSheet,
                        testTag = "detail_season_selector_button"
                    )
                }

                // Quick Subtitle / Bangla CC Selector Chip
                val isYouTube = item.source.equals("youtube", ignoreCase = true) || item.id.startsWith("yt_")
                if (!isYouTube) {
                    val ccChipLabel = when {
                        state.isTranslatingBangla -> "CC: বাংলা হচ্ছে…"
                        state.selectedCaption != null -> "CC: ${state.selectedCaption.label}"
                        else -> "CC: বাংলা / Add"
                    }
                    ResourceSelectorChip(
                        label = ccChipLabel,
                        highlighted = state.selectedCaption != null || state.isTranslatingBangla,
                        onClick = onToggleSubtitlesPanel,
                        testTag = "detail_resources_subtitle_chip"
                    )
                }
            }
        }

        val isYouTubeItem = item.source.equals("youtube", ignoreCase = true) || item.id.startsWith("yt_")
        AnimatedVisibility(visible = subtitlesExpanded && !isYouTubeItem) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.isTranslatingBangla) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CinemaTintedSurface)
                            .border(0.75.dp, CinemaCoral.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = CinemaPeach,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = state.subtitleStatusMessage ?: "বাংলা সাবটাইটেল অনুবাদ হচ্ছে…",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = CinemaPeach
                        )
                    }
                } else if (!state.subtitleStatusMessage.isNullOrBlank()) {
                    Text(
                        text = state.subtitleStatusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onOpenAddSubtitle,
                        label = { Text("+ Add Subtitle", style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CinemaTintedSurface,
                            labelColor = CinemaPeach
                        ),
                        modifier = Modifier.testTag("detail_add_subtitle_chip")
                    )

                    val activeTrack = state.selectedCaption
                    if (activeTrack != null &&
                        !BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(activeTrack) &&
                        !state.isTranslatingBangla
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = { onTranslateCaptionToBangla(activeTrack) },
                            leadingIcon = {
                                Icon(
                                    imageVector = CinedorIcons.Translate,
                                    contentDescription = null,
                                    tint = ObsidianBackground,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "বাংলা অনুবাদ করুন",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CinemaPeach,
                                labelColor = ObsidianBackground
                            ),
                            modifier = Modifier.testTag("detail_translate_bangla_chip")
                        )
                    }

                    FilterChip(
                        selected = liveVoiceTranslateEnabled,
                        onClick = onToggleLiveVoiceTranslate,
                        leadingIcon = {
                            Icon(
                                imageVector = CinedorIcons.Mic,
                                contentDescription = null,
                                tint = if (liveVoiceTranslateEnabled) LiveEmerald else TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (liveVoiceTranslateEnabled) "লাইভ কথা → বাংলা ON" else "লাইভ কথা → বাংলা",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LiveEmerald.copy(alpha = 0.2f),
                            selectedLabelColor = LiveEmerald,
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("detail_live_voice_bangla_chip")
                    )

                    FilterChip(
                        selected = state.selectedCaption == null,
                        onClick = { onSelectCaption(null) },
                        label = { Text("Off", style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("detail_subtitle_off_chip")
                    )

                    state.captions.forEach { track ->
                        FilterChip(
                            selected = state.selectedCaption?.url == track.url,
                            onClick = { onSelectCaption(track) },
                            label = { Text(track.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CinemaTintedSurface,
                                selectedLabelColor = CinemaPeach,
                                containerColor = ObsidianCard,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                if (liveVoiceTranslateEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "কথার ভাষা:",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        VoiceSourceLanguage.entries.forEach { lang ->
                            val selected = liveVoiceSourceLanguage == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectVoiceSourceLanguage(lang) },
                                label = {
                                    Text(
                                        text = "${lang.shortLabel} • ${lang.displayLabel}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CinemaTintedSurface,
                                    selectedLabelColor = CinemaPeach,
                                    containerColor = ObsidianCard,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                } else if (state.captions.isEmpty() && !state.isTranslatingBangla) {
                    Text(
                        text = "এই মুভির অটো সাবটাইটেল পাওয়া যায়নি • + Add Subtitle দিয়ে ফাইল/লিঙ্ক/টেক্সট দিন অথবা লাইভ কথা → বাংলা চালু করুন।",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        // Passive Movie Resource Summary Card (no accidental stream reload on tap)
        if (!isSportsLiveItem && (currentSeason == null || currentSeason.episodes.isEmpty())) {
            Spacer(modifier = Modifier.height(12.dp))
            val displayItemForResource = detail?.item ?: item
            val baseResTitle = detail?.resourceTitle?.takeIf { it.isNotBlank() }
                ?: displayItemForResource.title
            val qualTag = state.selectedStream?.quality?.takeIf { it.isNotBlank() }
                ?: displayItemForResource.qualityBadge.takeIf { it.isNotBlank() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianCard)
                    .border(0.85.dp, GlassSoftRim, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("detail_original_resource_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = baseResTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(activeDub.label, qualTag, state.selectedStream?.format).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = CinemaPeach,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.streams.size > 1) {
                    Text(
                        text = "Switch",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = CinemaPeach,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CinemaTintedSurface)
                            .clickable(onClick = onOpenQualitySheet)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Episodes Strip + Rich Expanded Episode List
        if (currentSeason != null && currentSeason.episodes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Box(
                        modifier = Modifier
                            .size(width = 56.dp, height = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (allEpisodesExpanded) CinemaTintedSurface else ObsidianCard)
                            .border(
                                0.85.dp,
                                if (allEpisodesExpanded) CinemaCoral else GlassSoftRim,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable(onClick = onToggleAllEpisodes)
                            .testTag("episodes_all_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (allEpisodesExpanded) "Hide" else "All",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (allEpisodesExpanded) CinemaPeach else TextPrimary
                        )
                    }
                }
                items(currentSeason.episodes, key = { "${it.season}_${it.episode}" }) { ep ->
                    val selected = state.selectedSeason == ep.season && state.selectedEpisode == ep.episode
                    val epDownloadId = buildDownloadId(item.id, item.title, false, ep.season, ep.episode)
                    val epDownloaded = downloads.any { it.id == epDownloadId && it.status == DownloadStatus.COMPLETED }
                    Box(
                        modifier = Modifier
                            .size(width = 52.dp, height = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) CinemaTintedSurface else ObsidianCard)
                            .border(
                                0.9.dp,
                                if (selected) CinemaCoral else GlassSoftRim,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectEpisode(ep.season, ep.episode) }
                            .testTag("episode_chip_${ep.season}_${ep.episode}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ep.episode.toString().padStart(2, '0'),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = if (selected) CinemaPeach else TextPrimary
                        )
                        if (epDownloaded) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(LiveEmerald)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = allEpisodesExpanded) {
                val hasRichMetadata = remember(currentSeason.episodes) {
                    currentSeason.episodes.any {
                        it.title.isNotBlank() || it.thumbnailUrl.isNotBlank() || it.durationText.isNotBlank()
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianSurface)
                        .border(0.85.dp, GlassSoftRim, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${formatSeasonTitle(currentSeason)} • ${currentSeason.episodes.size} Episodes",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextSecondary
                    )
                    if (hasRichMetadata) {
                        currentSeason.episodes.forEach { ep ->
                            val selected = state.selectedSeason == ep.season && state.selectedEpisode == ep.episode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) CinemaTintedSurface else ObsidianCard)
                                    .border(
                                        0.8.dp,
                                        if (selected) CinemaCoral.copy(alpha = 0.7f) else GlassSoftRim,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        onSelectEpisode(ep.season, ep.episode)
                                        onToggleAllEpisodes()
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (ep.thumbnailUrl.isNotBlank()) {
                                    CinedorPosterImage(
                                        primaryUrl = ep.thumbnailUrl,
                                        title = ep.title,
                                        targetWidthPx = 180,
                                        targetHeightPx = 110,
                                        showTitleOnError = false,
                                        modifier = Modifier
                                            .size(width = 88.dp, height = 52.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ep.title.ifBlank { "Episode ${ep.episode}" },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = if (selected) CinemaPeach else TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = listOfNotNull(
                                        "EP ${ep.episode.toString().padStart(2, '0')}",
                                        ep.durationText.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Playing",
                                        tint = CinemaPeach,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    } else {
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
                                            .background(if (selected) CinemaTintedSurface else ObsidianCard)
                                            .border(
                                                0.8.dp,
                                                if (selected) CinemaCoral else GlassSoftRim,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable {
                                                onSelectEpisode(ep.season, ep.episode)
                                                onToggleAllEpisodes()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = ep.episode.toString().padStart(2, '0'),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (selected) CinemaPeach else TextPrimary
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
}

@Composable
internal fun DetailBottomTabsHeader(
    selectedBottomTab: Int,
    totalCommentCount: Int,
    onSelectTab: (Int) -> Unit
) {
    Spacer(modifier = Modifier.height(14.dp))
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .clickable { onSelectTab(0) }
                    .padding(bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.detail_related),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (selectedBottomTab == 0) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 16.5.sp
                    ),
                    color = if (selectedBottomTab == 0) TextPrimary else TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(
                            if (selectedBottomTab == 0) Brush.horizontalGradient(CinemaGradientColors)
                            else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        )
                )
            }

            Column(
                modifier = Modifier
                    .clickable { onSelectTab(1) }
                    .padding(bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    val countLabel = if (totalCommentCount > 99) "99+" else totalCommentCount.toString()
                    Text(
                        text = "${stringResource(R.string.detail_comments)} ($countLabel)",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (selectedBottomTab == 1) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 16.5.sp
                        ),
                        color = if (selectedBottomTab == 1) TextPrimary else TextSecondary
                    )
                    if (totalCommentCount > 0) {
                        Box(
                            modifier = Modifier
                                .padding(start = 4.dp, top = 2.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(HotBadgeRed)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(66.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(
                            if (selectedBottomTab == 1) Brush.horizontalGradient(CinemaGradientColors)
                            else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        )
                )
            }
        }
        HorizontalDivider(color = GlassSoftRim)
    }
    Spacer(modifier = Modifier.height(10.dp))
}

@Composable
internal fun FloatingDownloadCta(
    isPlayingOfflineNow: Boolean,
    currentDownloadRecord: DownloadedMediaItem?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val floatingIsDownloading = currentDownloadRecord?.isActive == true
    val floatingIsCompleted = currentDownloadRecord?.status == DownloadStatus.COMPLETED &&
        currentDownloadRecord.localFilePath.isNotBlank()

    Box(
        modifier = modifier
            .padding(bottom = 16.dp)
            .shadow(
                elevation = 18.dp,
                shape = CircleShape,
                ambientColor = CinemaCoral,
                spotColor = CinemaPeach
            )
            .clip(CircleShape)
            .background(Brush.horizontalGradient(CinemaGradientColors))
            .border(1.dp, Color.White.copy(alpha = 0.42f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 13.dp)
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
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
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
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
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
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = ObsidianBackground
                    )
                }
                else -> {
                    Icon(
                        imageVector = CinedorIcons.DownloadForOffline,
                        contentDescription = "Download video",
                        tint = ObsidianBackground,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.detail_download),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = ObsidianBackground
                    )
                }
            }
        }
    }
}

@Composable
private fun ResourceSelectorChip(
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) CinemaTintedSurface else ObsidianCard,
        modifier = Modifier
            .border(
                0.85.dp,
                if (highlighted) CinemaCoral.copy(alpha = 0.65f) else GlassHairline,
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (highlighted) CinemaPeach else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 160.dp)
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = if (highlighted) CinemaPeach else TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun DetailActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (active) CinemaTintedSurface else ObsidianCard,
        modifier = Modifier
            .height(38.dp)
            .border(
                0.8.dp,
                if (active) CinemaCoral.copy(alpha = 0.65f) else GlassSoftRim,
                CircleShape
            )
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) CinemaPeach else TextPrimary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.sp
                ),
                color = if (active) CinemaPeach else TextPrimary
            )
        }
    }
}

@Composable
internal fun CommentCard(comment: CommentItem) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianCard,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .border(0.75.dp, GlassSoftRim, RoundedCornerShape(14.dp))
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
                        color = CinemaPeach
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
