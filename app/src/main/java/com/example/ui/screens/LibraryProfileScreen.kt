package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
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
import com.example.ui.components.openExternalHttpsUrl
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinedorEmerald
import com.example.ui.theme.CinedorGradientColors
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.CinedorPink
import com.example.ui.theme.CinedorTintedSurface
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

private enum class MeSheetType { NONE, MY_LIST, HISTORY, REMINDERS, SETTINGS }

private val MeCardSurface = ObsidianCard
private val MeDividerColor = Color(0x14FFFFFF)
private val MeIconTint = Color(0xFFF3F5FA)

/**
 * Clean Dark-Minimalist "Me" Hub matching the sleek grouped-card reference aesthetic:
 * - Compact Brand Header (with hidden 7-tap Secret Control on app icon)
 * - Group 1: Watch History (landscape resume strip) + My List + Release Reminders + Offline Downloads
 * - Group 2: Settings (Language & Preferences sheet) + Family-Safe Mode + Share / Community
 * - Clean bottom footer with emerald Copy/Share link action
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
    isCheckingUpdate: Boolean = false,
    hasUpdateAvailable: Boolean = false,
    onCheckForUpdates: () -> Unit = {},
    onOpenSecretControl: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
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
        contentPadding = PaddingValues(top = 12.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Editorial Velvet Profile Hero Card + 3-Column Quick Stats Strip (Preserves 7-tap Secret Control on Logo)
        item(key = "me_top_brand") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MeCardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(0.9.dp, GlassSoftRim, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(
                                    CinedorTintedSurface.copy(alpha = 0.72f),
                                    MeCardSurface,
                                    ObsidianSurface
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.cinedor_logo),
                                contentDescription = appName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, CinemaCoral.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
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
                                    .testTag("me_brand_logo")
                            )
                            Column {
                                Text(
                                    text = appName,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 20.sp
                                    ),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Nocturne OLED Cinema • v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinedorPink
                                )
                            }
                        }

                        IconButton(
                            onClick = { activeSheet = MeSheetType.SETTINGS },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(ObsidianSurfaceVariant.copy(alpha = 0.75f))
                                .border(0.7.dp, GlassSoftRim, CircleShape)
                                .testTag("me_top_settings_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = MeIconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 3-Column Glass Quick Stats Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileStatTile(
                            value = watchlist.size.toString(),
                            label = "My List",
                            accent = CinedorPink,
                            onClick = { activeSheet = MeSheetType.MY_LIST },
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            value = history.size.toString(),
                            label = "Watched",
                            accent = TextPrimary,
                            onClick = { activeSheet = MeSheetType.HISTORY },
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            value = readyDownloadsCount.toString(),
                            label = "Vault",
                            accent = LiveEmerald,
                            onClick = onOpenDownloadsTab,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // GROUP CARD 1: Watch History (with landscape preview strip) + My List + Reminders + Offline Downloads
        item(key = "me_group_library") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MeCardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(0.8.dp, GlassSoftRim, RoundedCornerShape(20.dp))
            ) {
                Column {
                    // Watch History Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeSheet = MeSheetType.HISTORY }
                            .padding(horizontal = 16.dp, vertical = 15.dp)
                            .testTag("me_watch_history_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = CinedorIcons.History,
                                contentDescription = null,
                                tint = MeIconTint,
                                modifier = Modifier.size(23.dp)
                            )
                            Text(
                                text = "Watch History",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp
                                ),
                                color = TextPrimary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open Watch History",
                            tint = TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Horizontal Landscape Watch History Strip inside the card
                    if (history.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(history.take(12), key = { it.id }) { entry ->
                                WatchHistoryLandscapeCard(
                                    entry = entry,
                                    onClick = { onResumeHistory(entry) }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Movies & shows you watch will appear here",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        )
                    }

                    HorizontalDivider(
                        color = MeDividerColor,
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    // My List
                    CleanMeRow(
                        icon = CinedorIcons.Bookmark,
                        title = "My List",
                        trailingText = watchlist.size.toString(),
                        onClick = { activeSheet = MeSheetType.MY_LIST },
                        testTag = "me_my_list_row"
                    )

                    HorizontalDivider(
                        color = MeDividerColor,
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    // Release Reminders (shows vibrant red circle count badge when > 0)
                    CleanMeRow(
                        icon = CinedorIcons.NotificationsNone,
                        title = "Release Reminders",
                        trailingText = if (reminders.isEmpty()) "0" else null,
                        redCircleCount = reminders.size.takeIf { it > 0 },
                        onClick = { activeSheet = MeSheetType.REMINDERS },
                        testTag = "me_reminders_row"
                    )

                    HorizontalDivider(
                        color = MeDividerColor,
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    // Offline Downloads (red badge when active/new, or saved count)
                    CleanMeRow(
                        icon = CinedorIcons.LiveTv,
                        title = "Offline Downloads",
                        trailingText = if (activeDownloadsCount == 0 && readyDownloadsCount > 0) "$readyDownloadsCount" else null,
                        redPillBadge = when {
                            activeDownloadsCount > 0 -> "$activeDownloadsCount LIVE"
                            readyDownloadsCount == 0 -> "OFFLINE"
                            else -> null
                        },
                        onClick = onOpenDownloadsTab,
                        testTag = "me_downloads_row"
                    )
                }
            }
        }

        // GROUP CARD 2: Community / Support (if configured) & My Activity Summary
        item(key = "me_group_activity") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MeCardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(0.8.dp, GlassSoftRim, RoundedCornerShape(20.dp))
            ) {
                Column {
                    if (supportUrl.isNotBlank()) {
                        CleanMeRow(
                            icon = CinedorIcons.Public,
                            title = supportLabel.ifBlank { "Community" },
                            trailingText = null,
                            onClick = { openExternalHttpsUrl(context, supportUrl) },
                            testTag = "me_support_row"
                        )
                        HorizontalDivider(
                            color = MeDividerColor,
                            thickness = 0.7.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    CleanMeRow(
                        icon = CinedorIcons.History,
                        title = "Watched Titles",
                        trailingText = history.size.toString(),
                        onClick = { activeSheet = MeSheetType.HISTORY },
                        testTag = "me_activity_row"
                    )
                }
            }
        }

        // GROUP CARD 3: Settings + Family-Safe Mode + Share App
        item(key = "me_group_settings") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MeCardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(0.8.dp, GlassSoftRim, RoundedCornerShape(20.dp))
            ) {
                Column {
                    CleanMeRow(
                        icon = Icons.Rounded.Settings,
                        title = "Settings",
                        trailingText = preferences.language.label,
                        onClick = { activeSheet = MeSheetType.SETTINGS },
                        testTag = "me_settings_row"
                    )

                    HorizontalDivider(
                        color = MeDividerColor,
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    // Family-Safe Mode inline toggle row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUpdateSafeMode(!preferences.safeMode) }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("me_safe_mode_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = CinedorIcons.Shield,
                                contentDescription = null,
                                tint = MeIconTint,
                                modifier = Modifier.size(23.dp)
                            )
                            Text(
                                text = "Family-Safe Mode",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp
                                ),
                                color = TextPrimary
                            )
                        }
                        Switch(
                            checked = preferences.safeMode,
                            onCheckedChange = onUpdateSafeMode,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CinedorEmerald,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = ObsidianSurfaceVariant
                            ),
                            modifier = Modifier.testTag("safe_mode_switch")
                        )
                    }

                    HorizontalDivider(
                        color = MeDividerColor,
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    CleanMeRow(
                        icon = CinedorIcons.SystemUpdate,
                        title = stringResource(R.string.check_for_updates),
                        trailingText = when {
                            isCheckingUpdate -> stringResource(R.string.checking_updates)
                            hasUpdateAvailable -> null
                            else -> "v${BuildConfig.VERSION_NAME}"
                        },
                        redPillBadge = if (hasUpdateAvailable && !isCheckingUpdate) {
                            stringResource(R.string.update_badge_new)
                        } else {
                            null
                        },
                        onClick = onCheckForUpdates,
                        testTag = "me_check_updates_row"
                    )

                    HorizontalDivider(
                        color = MeDividerColor,
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    CleanMeRow(
                        icon = CinedorIcons.ShareForward,
                        title = "Share $appName",
                        trailingText = null,
                        onClick = {
                            val shareText = if (supportUrl.isNotBlank()) {
                                "Watch HD movies, series, anime & shorts on $appName: $supportUrl"
                            } else {
                                "Watch HD movies, series, anime & shorts on $appName!"
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share $appName"))
                        },
                        testTag = "me_share_row"
                    )
                }
            }
        }

        // Bottom Official Footer Row with Emerald Copy/Share Link (matching Screenshot!)
        item(key = "me_footer_link") {
            val footerLink = supportUrl.ifBlank { "$appName v${BuildConfig.VERSION_NAME}" }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 8.dp, start = 16.dp, end = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (supportUrl.isNotBlank()) "Official link: $footerLink" else "$appName • v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (supportUrl.isNotBlank()) "Copy link" else "Share app",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    ),
                    color = CinedorEmerald,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            if (supportUrl.isNotBlank()) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText(appName, supportUrl))
                                Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                            } else {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Watch HD movies, series & shorts on $appName!")
                                }
                                context.startActivity(Intent.createChooser(intent, "Share $appName"))
                            }
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("me_footer_action")
                )
            }
        }
    }

    // Modal Bottom Sheets (My List, Full Watch History, Release Reminders, Settings)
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
                        Text(
                            text = "My List (${watchlist.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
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
                                        tint = CinedorEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Clear All", color = CinedorEmerald)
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
                                                    color = CinedorEmerald,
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
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = CinedorEmerald)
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
                                icon = CinedorIcons.NotificationsNone,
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
                                                    color = CinedorEmerald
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

                MeSheetType.SETTINGS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                            .padding(bottom = 22.dp)
                    ) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Preferred Language",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ContentLanguage.entries) { lang ->
                                val selected = preferences.language == lang
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateLanguage(lang) },
                                    label = { Text(lang.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CinedorTintedSurface,
                                        selectedLabelColor = CinedorEmerald,
                                        containerColor = ObsidianCard,
                                        labelColor = TextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = ObsidianBorder,
                                        selectedBorderColor = CinedorEmerald.copy(alpha = 0.7f)
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MeDividerColor)
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Family-Safe Mode",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Hide mature 18+ categories across browse & search",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = preferences.safeMode,
                                onCheckedChange = onUpdateSafeMode,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = CinedorEmerald,
                                    uncheckedThumbColor = TextSecondary,
                                    uncheckedTrackColor = ObsidianSurfaceVariant
                                )
                            )
                        }
                    }
                }

                MeSheetType.NONE -> Unit
            }
        }
    }
}

@Composable
private fun WatchHistoryLandscapeCard(
    entry: WatchHistoryItem,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(118.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianSurface)
        ) {
            AsyncImage(
                model = entry.posterUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Small crisp TV / Film badge top-left matching reference screenshot
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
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
                color = CinedorEmerald,
                trackColor = Color.White.copy(alpha = 0.25f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .align(Alignment.BottomCenter)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = entry.title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Normal
            ),
            color = Color(0xFFD0D5E0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileStatTile(
    value: String,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurface.copy(alpha = 0.85f))
            .border(0.75.dp, GlassSoftRim, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 19.sp
            ),
            color = accent
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun CleanMeRow(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    redCircleCount: Int? = null,
    redPillBadge: String? = null,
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
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianSurfaceVariant.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MeIconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (redCircleCount != null) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(HotBadgeRed),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (redCircleCount > 99) "99+" else redCircleCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = Color.White
                    )
                }
            }
            if (!redPillBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(HotBadgeRed)
                        .padding(horizontal = 8.dp, vertical = 2.5.dp)
                ) {
                    Text(
                        text = redPillBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.5.sp
                        ),
                        color = Color.White
                    )
                }
            }
            if (!trailingText.isNullOrBlank()) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                    color = TextSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = title,
                tint = TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
