package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.DownloadStatus
import com.example.data.local.DownloadedMediaItem
import com.example.data.local.formatBytesDisplay
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinedorGradientColors
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.CinedorMagenta
import com.example.ui.theme.CinedorPink
import com.example.ui.theme.CinedorTintedSurface
import com.example.ui.theme.CinedorViolet
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun DownloadsScreen(
    downloads: List<DownloadedMediaItem>,
    availableStorageBytes: Long,
    onPlayOffline: (DownloadedMediaItem) -> Unit,
    onPauseDownload: (String) -> Unit,
    onRetryDownload: (DownloadedMediaItem) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onClearAllDownloads: () -> Unit,
    onExploreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Offline Ready, 2=Active
    var showClearConfirm by remember { mutableStateOf(false) }

    val completedCount = remember(downloads) { downloads.count { it.status == DownloadStatus.COMPLETED } }
    val activeCount = remember(downloads) { downloads.count { it.isActive } }
    val totalUsedBytes = remember(downloads) {
        downloads.sumOf { item ->
            val diskLen = item.localFilePath.takeIf { it.isNotBlank() }?.let { File(it).length() } ?: 0L
            if (diskLen > 0L) diskLen else item.downloadedBytes.coerceAtLeast(0L)
        }
    }

    val filteredList = remember(downloads, selectedFilter) {
        when (selectedFilter) {
            1 -> downloads.filter { it.status == DownloadStatus.COMPLETED }
            2 -> downloads.filter { it.status != DownloadStatus.COMPLETED }
            else -> downloads
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .testTag("downloads_screen"),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        // Top Header Bar
        item(key = "downloads_top_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Downloads",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = TextPrimary
                    )
                    Text(
                        text = "Watch saved movies & episodes anytime offline",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                if (downloads.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.testTag("downloads_clear_all_button")
                    ) {
                        Icon(
                            imageVector = CinedorIcons.DeleteSweep,
                            contentDescription = "Clear all downloads",
                            tint = ErrorRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", color = ErrorRed, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Obsidian Aurora Storage & Offline Vault Summary Card
        item(key = "downloads_storage_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                CinedorViolet.copy(alpha = 0.45f),
                                ObsidianBorder,
                                CinedorPink.copy(alpha = 0.45f)
                            )
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Brush.linearGradient(CinedorGradientColors)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = CinedorIcons.Storage,
                                    contentDescription = null,
                                    tint = ObsidianBackground,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Offline Vault",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Used: ${formatBytesDisplay(totalUsedBytes)} • Free: ${formatBytesDisplay(availableStorageBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = CinedorTintedSurface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = CinedorIcons.CloudDone,
                                    contentDescription = null,
                                    tint = CinedorPink,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "$completedCount Ready",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CinedorPink
                                )
                            }
                        }
                    }

                    if (activeCount > 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = CinedorMagenta,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$activeCount video${if (activeCount > 1) "s" else ""} currently downloading…",
                                style = MaterialTheme.typography.labelMedium,
                                color = CinedorMagenta
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Filter Chips
        if (downloads.isNotEmpty()) {
            item(key = "downloads_filter_row") {
                val filterLabels = listOf(
                    "All (${downloads.size})",
                    "Offline Ready ($completedCount)",
                    "In Progress (${downloads.size - completedCount})"
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filterLabels.indices.toList()) { idx ->
                        val selected = selectedFilter == idx
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFilter = idx },
                            label = {
                                Text(
                                    text = filterLabels[idx],
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            },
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
                                selectedBorderColor = CinedorMagenta.copy(alpha = 0.65f)
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        if (filteredList.isEmpty()) {
            item(key = "downloads_empty") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ObsidianCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 34.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(CinedorTintedSurface)
                                .border(1.5.dp, Brush.linearGradient(CinedorGradientColors), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CinedorIcons.DownloadForOffline,
                                contentDescription = null,
                                tint = CinedorPink,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (downloads.isEmpty()) "No Offline Videos Yet" else "No Videos in This Filter",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Open any movie, series, or anime and tap the glowing Download button to save it for zero-data offline viewing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (downloads.isEmpty()) {
                            Spacer(modifier = Modifier.height(18.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Brush.horizontalGradient(CinedorGradientColors))
                                    .clickable(onClick = onExploreClick)
                                    .padding(horizontal = 22.dp, vertical = 11.dp)
                                    .testTag("downloads_explore_cta")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = CinedorIcons.Explore,
                                        contentDescription = null,
                                        tint = ObsidianBackground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Browse Titles",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = ObsidianBackground
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredList, key = { it.id }) { item ->
                DownloadItemCard(
                    item = item,
                    onPlayOffline = { onPlayOffline(item) },
                    onPause = { onPauseDownload(item.id) },
                    onRetry = { onRetryDownload(item) },
                    onDelete = { onDeleteDownload(item.id) }
                )
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = ObsidianCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Delete all downloads?") },
            text = { Text("This will permanently remove all downloaded videos from your device storage.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearAllDownloads()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White)
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadedMediaItem,
    onPlayOffline: () -> Unit,
    onPause: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val isReady = item.status == DownloadStatus.COMPLETED
    val isDownloading = item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED
    val isFailed = item.status == DownloadStatus.FAILED

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianCard,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(
                width = 1.dp,
                color = if (isReady) CinedorMagenta.copy(alpha = 0.28f) else ObsidianBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(enabled = isReady, onClick = onPlayOffline)
            .testTag("download_card_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Wide 16:10 Poster Preview with Quality Badge + Play/Progress Overlay
            Box(
                modifier = Modifier
                    .size(width = 112.dp, height = 74.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(ObsidianSurface),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (isReady) 0.26f else 0.52f))
                )

                // Quality pill top-left
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.quality.ifBlank { "HD" },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CinedorPink
                    )
                }

                when {
                    isReady -> {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(CinedorGradientColors)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play offline",
                                tint = ObsidianBackground,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    isDownloading -> {
                        CircularProgressIndicator(
                            color = CinedorPink,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    isFailed -> {
                        Icon(
                            imageVector = CinedorIcons.ErrorOutline,
                            contentDescription = "Failed",
                            tint = ErrorRed,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = CinedorIcons.Pause,
                            contentDescription = "Paused",
                            tint = CinemaGold,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.episodeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = CinedorMagenta
                    )
                    Text("•", color = TextMuted, fontSize = 11.sp)
                    Text(
                        text = item.sizeSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(7.dp))

                when {
                    isReady -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = CinedorPink,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Offline Ready • Tap to Watch",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = CinedorPink
                            )
                        }
                    }
                    isDownloading -> {
                        LinearProgressIndicator(
                            progress = { item.progressFraction.coerceAtLeast(0.03f) },
                            color = CinedorPink,
                            trackColor = ObsidianSurfaceVariant,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (item.status == DownloadStatus.QUEUED) "Connecting…" else "Downloading ${item.progressPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    isFailed -> {
                        Text(
                            text = item.errorMessage.ifBlank { "Download failed • Tap retry" },
                            style = MaterialTheme.typography.labelSmall,
                            color = ErrorRed,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    else -> {
                        LinearProgressIndicator(
                            progress = { item.progressFraction },
                            color = CinemaGold,
                            trackColor = ObsidianSurfaceVariant,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Paused at ${item.progressPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinemaGold
                        )
                    }
                }
            }

            // Action Controls (48dp touch targets)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when {
                    isDownloading -> {
                        IconButton(onClick = onPause) {
                            Icon(
                                imageVector = CinedorIcons.Pause,
                                contentDescription = "Pause download",
                                tint = TextPrimary
                            )
                        }
                    }
                    !isReady -> {
                        IconButton(onClick = onRetry) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Resume download",
                                tint = CinedorPink
                            )
                        }
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = CinedorIcons.DeleteOutline,
                        contentDescription = "Delete download",
                        tint = TextMuted
                    )
                }
            }
        }
    }
}
