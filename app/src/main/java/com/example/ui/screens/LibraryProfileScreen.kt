package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.openExternalHttpsUrl
import com.example.data.local.DownloadStatus
import com.example.data.local.DownloadedMediaItem
import com.example.data.local.UpcomingReminder
import com.example.data.local.UserPreferences
import com.example.data.local.WatchHistoryItem
import com.example.data.local.WatchlistItem
import com.example.data.model.ContentLanguage
import com.example.data.model.MediaCategoryType
import com.example.data.model.MediaItem
import com.example.ui.components.EmptyLibraryCard
import com.example.ui.components.PosterCard
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinedorGradientColors
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.CinedorMagenta
import com.example.ui.theme.CinedorPink
import com.example.ui.theme.CinedorTintedSurface
import com.example.ui.theme.CinedorViolet
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class MeSheetType { NONE, MY_LIST, HISTORY, REMINDERS }

/**
 * Clean, consumer-only "Me" Hub in Obsidian Aurora design:
 * - Branded Profile & Quick Library Summary Card
 * - Watch History Card with Horizontal Resume Thumbnail Strip
 * - Grouped Library Menu Card (My List, Offline Downloads, Release Reminders)
 * - Clean User Settings Card (Preferred Language & Family-Safe Mode — zero admin/key clutter)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryProfileScreen(
    preferences: UserPreferences,
    watchlist: List<WatchlistItem>,
    history: List<WatchHistoryItem>,
    reminders: List<UpcomingReminder>,
    downloads: List<DownloadedMediaItem>,
    onOpenMedia: (MediaItem) -> Unit,
    onOpenDownloadsTab: () -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRemoveReminder: (UpcomingReminder) -> Unit,
    onUpdateLanguage: (ContentLanguage) -> Unit,
    onUpdateSafeMode: (Boolean) -> Unit,
    supportLabel: String = "",
    supportUrl: String = "",
    onOpenSecretControl: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeSheet by remember { mutableStateOf(MeSheetType.NONE) }
    var secretTapCount by remember { mutableIntStateOf(0) }
    var lastSecretTapMs by remember { mutableLongStateOf(0L) }
    val readyDownloadsCount = remember(downloads) { downloads.count { it.status == DownloadStatus.COMPLETED } }
    val activeDownloadsCount = remember(downloads) { downloads.count { it.isActive } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .testTag("me_profile_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Branded Cinema Hub Banner Card
        item(key = "me_hero_banner") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                CinedorViolet.copy(alpha = 0.55f),
                                ObsidianBorder,
                                CinedorPink.copy(alpha = 0.55f)
                            )
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    CinedorTintedSurface.copy(alpha = 0.55f),
                                    ObsidianCard,
                                    ObsidianSurface
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(ObsidianBackground)
                                    .border(1.5.dp, Brush.linearGradient(CinedorGradientColors), RoundedCornerShape(15.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        val now = System.currentTimeMillis()
                                        secretTapCount = if (now - lastSecretTapMs <= 2500L) secretTapCount + 1 else 1
                                        lastSecretTapMs = now
                                        if (secretTapCount >= 7) {
                                            secretTapCount = 0
                                            onOpenSecretControl()
                                        }
                                    }
                                    .padding(4.dp)
                                    .testTag("me_brand_logo"),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.cinedor_logo),
                                    contentDescription = stringResource(R.string.app_name),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(11.dp))
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 18.sp
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = CinedorIcons.VerifiedUser,
                                        contentDescription = null,
                                        tint = LiveEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "HD Streaming & Offline Cinema",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = LiveEmerald
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MeQuickStatTile(
                                count = readyDownloadsCount,
                                label = "Offline",
                                accent = CinedorPink,
                                onClick = onOpenDownloadsTab,
                                modifier = Modifier.weight(1f)
                            )
                            MeQuickStatTile(
                                count = watchlist.size,
                                label = "My List",
                                accent = CinedorMagenta,
                                onClick = { activeSheet = MeSheetType.MY_LIST },
                                modifier = Modifier.weight(1f)
                            )
                            MeQuickStatTile(
                                count = history.size,
                                label = "Watched",
                                accent = CinemaGold,
                                onClick = { activeSheet = MeSheetType.HISTORY },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 2. Watch History + My List + Offline Downloads + Reminders Grouped Card
        item(key = "me_library_group_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .border(1.dp, ObsidianBorder.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            ) {
                Column {
                    // Watch History Header Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeSheet = MeSheetType.HISTORY }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("me_watch_history_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = CinedorIcons.History,
                                contentDescription = null,
                                tint = CinedorMagenta,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Watch History",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.5.sp
                                ),
                                color = TextPrimary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${history.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Open watch history",
                                tint = TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Horizontal Thumbnail Strip
                    if (history.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(history.take(12), key = { it.id }) { entry ->
                                WatchHistoryThumbCard(
                                    entry = entry,
                                    onClick = { onResumeHistory(entry) }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Movies & episodes you watch will appear here for instant resume.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        )
                    }

                    HorizontalDivider(
                        color = ObsidianBorder.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    MeMenuRowItem(
                        icon = CinedorIcons.Bookmark,
                        iconTint = CinedorViolet,
                        title = "My List",
                        trailingCount = watchlist.size.toString(),
                        badgeText = null,
                        onClick = { activeSheet = MeSheetType.MY_LIST },
                        testTag = "me_my_list_row"
                    )

                    HorizontalDivider(
                        color = ObsidianBorder.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    MeMenuRowItem(
                        icon = CinedorIcons.DownloadForOffline,
                        iconTint = CinedorPink,
                        title = "Offline Downloads",
                        trailingCount = if (activeDownloadsCount > 0) "$activeDownloadsCount active" else "$readyDownloadsCount saved",
                        badgeText = "OFFLINE",
                        onClick = onOpenDownloadsTab,
                        testTag = "me_downloads_row"
                    )

                    HorizontalDivider(
                        color = ObsidianBorder.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    MeMenuRowItem(
                        icon = CinedorIcons.NotificationsActive,
                        iconTint = CinemaGold,
                        title = "Release Reminders",
                        trailingCount = reminders.size.toString(),
                        badgeText = null,
                        onClick = { activeSheet = MeSheetType.REMINDERS },
                        testTag = "me_reminders_row"
                    )

                    if (supportUrl.isNotBlank()) {
                        HorizontalDivider(
                            color = ObsidianBorder.copy(alpha = 0.55f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        MeMenuRowItem(
                            icon = CinedorIcons.Public,
                            iconTint = CinedorMagenta,
                            title = supportLabel.ifBlank { "Join Community" },
                            trailingCount = "",
                            badgeText = null,
                            onClick = { openExternalHttpsUrl(context, supportUrl) },
                            testTag = "me_support_row"
                        )
                    }
                }
            }
        }

        // 3. Clean User-Only Settings Card (NO admin panel / NO API key fields!)
        item(key = "me_user_settings_card") {
            UserSettingsCard(
                preferences = preferences,
                onUpdateLanguage = onUpdateLanguage,
                onUpdateSafeMode = onUpdateSafeMode
            )
        }

        // Subtle consumer app version footer
        item(key = "me_version_footer") {
            Text(
                text = "${stringResource(R.string.app_name)} • v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            )
        }
    }

    // Modal Bottom Sheets for My List, Full Watch History, and Reminders
    if (activeSheet != MeSheetType.NONE) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = MeSheetType.NONE },
            containerColor = ObsidianSurface,
            contentColor = TextPrimary
        ) {
            when (activeSheet) {
                MeSheetType.MY_LIST -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "My List (${watchlist.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        if (watchlist.isEmpty()) {
                            EmptyLibraryCard(
                                icon = CinedorIcons.Bookmark,
                                title = "Your Watchlist is Empty",
                                subtitle = "Tap + My List on any movie, series, or anime to save it here."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(420.dp),
                                contentPadding = PaddingValues(bottom = 16.dp)
                            ) {
                                items(watchlist.chunked(3)) { rowItems ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowItems.forEach { w ->
                                            PosterCard(
                                                item = w.toMediaItem(),
                                                onClick = {
                                                    activeSheet = MeSheetType.NONE
                                                    onOpenMedia(w.toMediaItem())
                                                },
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

                MeSheetType.HISTORY -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Watch History (${history.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            if (history.isNotEmpty()) {
                                TextButton(
                                    onClick = onClearHistory,
                                    modifier = Modifier.testTag("clear_history_button")
                                ) {
                                    Icon(
                                        imageVector = CinedorIcons.DeleteSweep,
                                        contentDescription = null,
                                        tint = CinedorMagenta,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Clear All", color = CinedorMagenta)
                                }
                            }
                        }
                        if (history.isEmpty()) {
                            EmptyLibraryCard(
                                icon = CinedorIcons.History,
                                title = "No Watch History Yet",
                                subtitle = "Start watching any title and your progress saves automatically."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(420.dp),
                                contentPadding = PaddingValues(bottom = 16.dp)
                            ) {
                                items(history, key = { it.id }) { h ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = ObsidianCard,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 5.dp)
                                            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                                            .clickable {
                                                activeSheet = MeSheetType.NONE
                                                onResumeHistory(h)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = h.posterUrl,
                                                contentDescription = h.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(width = 62.dp, height = 80.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(ObsidianSurface)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = h.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "S${h.season} E${h.episode} • ${(h.progressFraction * 100).toInt()}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                LinearProgressIndicator(
                                                    progress = { h.progressFraction.coerceAtLeast(0.04f) },
                                                    color = CinedorPink,
                                                    trackColor = ObsidianSurfaceVariant,
                                                    strokeCap = StrokeCap.Round,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(4.dp)
                                                )
                                            }
                                            IconButton(onClick = {
                                                activeSheet = MeSheetType.NONE
                                                onResumeHistory(h)
                                            }) {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = CinedorPink)
                                            }
                                            IconButton(onClick = { onRemoveHistory(h.id) }) {
                                                Icon(CinedorIcons.DeleteOutline, contentDescription = "Remove", tint = TextMuted)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                MeSheetType.REMINDERS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 18.dp)
                    ) {
                        Text(
                            text = "Release Reminders (${reminders.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        if (reminders.isEmpty()) {
                            EmptyLibraryCard(
                                icon = CinedorIcons.NotificationsActive,
                                title = "No Release Reminders",
                                subtitle = "Tap the bell icon on Coming Soon titles to track upcoming premieres."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(380.dp),
                                contentPadding = PaddingValues(bottom = 16.dp)
                            ) {
                                items(reminders, key = { it.id }) { rem ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = ObsidianCard,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 5.dp)
                                            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = rem.posterUrl,
                                                contentDescription = rem.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(width = 52.dp, height = 70.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(rem.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = rem.releaseDate.ifBlank { "Upcoming Release" },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = LiveEmerald
                                                )
                                            }
                                            IconButton(onClick = { onRemoveReminder(rem) }) {
                                                Icon(CinedorIcons.DeleteOutline, contentDescription = "Remove reminder", tint = TextMuted)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                MeSheetType.NONE -> Unit
            }
        }
    }
}

@Composable
private fun WatchHistoryThumbCard(
    entry: WatchHistoryItem,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianSurface)
        ) {
            AsyncImage(
                model = entry.posterUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = if (entry.mediaType == MediaCategoryType.MOVIE.wireValue) {
                        CinedorIcons.Movie
                    } else {
                        CinedorIcons.LiveTv
                    },
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
            LinearProgressIndicator(
                progress = { entry.progressFraction.coerceAtLeast(0.06f) },
                color = CinedorPink,
                trackColor = Color.White.copy(alpha = 0.25f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomCenter)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = entry.title,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MeMenuRowItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    trailingCount: String,
    badgeText: String?,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.5.sp
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!badgeText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Brush.horizontalGradient(CinedorGradientColors))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp
                        ),
                        color = ObsidianBackground
                    )
                }
            }
            Text(
                text = trailingCount,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = title,
                tint = TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun MeQuickStatTile(
    count: Int,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = ObsidianSurface.copy(alpha = 0.88f),
        modifier = modifier
            .border(1.dp, ObsidianBorder.copy(alpha = 0.75f), RoundedCornerShape(13.dp))
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = accent
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun UserSettingsCard(
    preferences: UserPreferences,
    onUpdateLanguage: (ContentLanguage) -> Unit,
    onUpdateSafeMode: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianCard,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .border(1.dp, ObsidianBorder.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = CinedorMagenta,
                    modifier = Modifier.size(21.dp)
                )
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp
                    ),
                    color = TextPrimary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("Preferred Language", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ContentLanguage.entries) { lang ->
                    val selected = preferences.language == lang
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateLanguage(lang) },
                        label = { Text(lang.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CinedorTintedSurface,
                            selectedLabelColor = CinedorPink,
                            containerColor = ObsidianSurface,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = ObsidianBorder,
                            selectedBorderColor = CinedorMagenta.copy(alpha = 0.7f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = CinedorIcons.Shield,
                        contentDescription = null,
                        tint = LiveEmerald,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Family-Safe Mode", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            text = "Hides mature 18+ categories and keeps feeds clean",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Switch(
                    checked = preferences.safeMode,
                    onCheckedChange = onUpdateSafeMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBackground,
                        checkedTrackColor = LiveEmerald
                    ),
                    modifier = Modifier.testTag("safe_mode_switch")
                )
            }
        }
    }
}
