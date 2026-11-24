package com.example.ui.screens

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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.data.model.MediaItem
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinedorEmerald
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DownloadsScreen(
    downloads: List<DownloadedMediaItem>,
    availableStorageBytes: Long,
    forYouRecommendations: List<MediaItem> = emptyList(),
    onPlayOffline: (DownloadedMediaItem) -> Unit,
    onPauseDownload: (String) -> Unit,
    onRetryDownload: (DownloadedMediaItem) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onClearAllDownloads: () -> Unit,
    onExploreClick: () -> Unit,
    onOpenMedia: (MediaItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableIntStateOf(0) } // 0=CineDrop (All), 1=Offline Ready, 2=In Progress
    var showClearConfirm by remember { mutableStateOf(false) }

    val completedCount = remember(downloads) { downloads.count { it.status == DownloadStatus.COMPLETED } }
    val inProgressCount = remember(downloads) { downloads.count { it.status != DownloadStatus.COMPLETED } }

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
        // Top Header Bar: Bold "Downloads" + sleek dark pill CTA on right
        item(key = "downloads_top_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Downloads",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 26.sp,
                        letterSpacing = (-0.3).sp
                    ),
                    color = TextPrimary
                )

                if (downloads.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF1E222A))
                            .clickable { showClearConfirm = true }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("downloads_clear_all_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = CinedorIcons.DeleteSweep,
                            contentDescription = "Clear all downloads",
                            tint = ErrorRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Clear All",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = ErrorRed
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF1E222A))
                            .clickable(onClick = onExploreClick)
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("downloads_top_explore_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = CinedorIcons.FolderCopy,
                            contentDescription = "Browse movies",
                            tint = CinedorEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Browse",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = CinedorEmerald
                        )
                    }
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 0.8.dp)
        }

        // Sub-Header Row: "Downloaded" + real live free device storage ("166.6GB available")
        item(key = "downloads_subheader") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Downloaded",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = TextPrimary
                )
                Text(
                    text = "${formatBytesDisplay(availableStorageBytes)} available",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = TextSecondary
                )
            }
        }

        // High-Contrast Pill Filter Row (Pure White Active Pill / Dark Charcoal Inactive Pills)
        item(key = "downloads_filter_pills") {
            val pills = listOf(
                "CineDrop",
                "Offline Ready $completedCount",
                "In Progress $inProgressCount"
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(pills.indices.toList()) { idx ->
                    val selected = selectedFilter == idx
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color(0xFF1C1F26))
                            .clickable { selectedFilter = idx }
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                            .testTag("downloads_filter_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = pills[idx],
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp
                            ),
                            color = if (selected) Color(0xFF0E1014) else Color(0xFFB4BAC6)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (filteredList.isEmpty()) {
            // Exact Clean Minimal Empty State matching Screenshot 3
            item(key = "downloads_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    EmptyVaultBoxIllustration(modifier = Modifier.size(118.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (downloads.isEmpty()) {
                            "Your downloads will show up here"
                        } else {
                            "No downloads in this category"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF23262E))
                            .clickable(onClick = onExploreClick)
                            .padding(horizontal = 22.dp, vertical = 12.dp)
                            .testTag("downloads_explore_cta"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Find more free sources",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp
                            ),
                            color = Color(0xFFD8DCE6)
                        )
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

        // Live "For You" Recommendation Shelf below (matching Screenshot 3!)
        if (forYouRecommendations.isNotEmpty()) {
            item(key = "downloads_for_you_section") {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "For You",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))

                val rows = remember(forYouRecommendations) {
                    forYouRecommendations.take(9).chunked(3)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { media ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onOpenMedia(media) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.68f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ObsidianCard)
                                    ) {
                                        AsyncImage(
                                            model = media.posterUrl,
                                            contentDescription = media.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (media.rating.isNotBlank() && media.rating != "0.0") {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(6.dp)
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(Color.Black.copy(alpha = 0.72f))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = media.rating,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp
                                                    ),
                                                    color = CinedorEmerald
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = media.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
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

/**
 * Minimalist dark isometric open box illustration with soft floor shadow & subtle signal arcs
 * matching reference Screenshot 3.
 */
@Composable
private fun EmptyVaultBoxIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Soft ambient floor shadow
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF232730).copy(alpha = 0.65f), Color.Transparent),
                center = Offset(w * 0.50f, h * 0.80f),
                radius = w * 0.44f
            ),
            topLeft = Offset(w * 0.10f, h * 0.68f),
            size = Size(w * 0.80f, h * 0.24f)
        )

        // Box back interior (darkest)
        val backFace = Path().apply {
            moveTo(w * 0.27f, h * 0.34f)
            lineTo(w * 0.72f, h * 0.28f)
            lineTo(w * 0.72f, h * 0.68f)
            lineTo(w * 0.27f, h * 0.74f)
            close()
        }
        drawPath(backFace, color = Color(0xFF20242C))

        // Box front face (mid slate)
        val frontFace = Path().apply {
            moveTo(w * 0.28f, h * 0.44f)
            lineTo(w * 0.64f, h * 0.48f)
            lineTo(w * 0.64f, h * 0.79f)
            lineTo(w * 0.28f, h * 0.74f)
            close()
        }
        drawPath(frontFace, color = Color(0xFF3A404D))

        // Box right side face (slightly darker)
        val rightFace = Path().apply {
            moveTo(w * 0.64f, h * 0.48f)
            lineTo(w * 0.76f, h * 0.38f)
            lineTo(w * 0.76f, h * 0.68f)
            lineTo(w * 0.64f, h * 0.79f)
            close()
        }
        drawPath(rightFace, color = Color(0xFF2C313C))

        // Open front flap (angled upward-left)
        val leftFlap = Path().apply {
            moveTo(w * 0.28f, h * 0.44f)
            lineTo(w * 0.15f, h * 0.35f)
            lineTo(w * 0.50f, h * 0.38f)
            lineTo(w * 0.64f, h * 0.48f)
            close()
        }
        drawPath(leftFlap, color = Color(0xFF4B5263))

        // Open right flap
        val rightFlap = Path().apply {
            moveTo(w * 0.64f, h * 0.48f)
            lineTo(w * 0.85f, h * 0.44f)
            lineTo(w * 0.76f, h * 0.38f)
            close()
        }
        drawPath(rightFlap, color = Color(0xFF3E4554))

        // Subtle signal arcs top-right
        drawArc(
            color = Color(0xFF4D5566),
            startAngle = -75f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = Offset(w * 0.68f, h * 0.16f),
            size = Size(w * 0.16f, w * 0.16f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xFF3A404D),
            startAngle = -75f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = Offset(w * 0.65f, h * 0.12f),
            size = Size(w * 0.23f, w * 0.23f),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        )

        // Small decorative floating diamond chips near base
        val chip1 = Path().apply {
            moveTo(w * 0.46f, h * 0.84f)
            lineTo(w * 0.51f, h * 0.87f)
            lineTo(w * 0.46f, h * 0.90f)
            lineTo(w * 0.41f, h * 0.87f)
            close()
        }
        drawPath(chip1, color = Color(0xFF444B5A))

        val chip2 = Path().apply {
            moveTo(w * 0.80f, h * 0.75f)
            lineTo(w * 0.84f, h * 0.77f)
            lineTo(w * 0.80f, h * 0.79f)
            lineTo(w * 0.76f, h * 0.77f)
            close()
        }
        drawPath(chip2, color = Color(0xFF3A404D))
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
        shape = RoundedCornerShape(14.dp),
        color = ObsidianCard,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(
                width = 1.dp,
                color = if (isReady) CinedorEmerald.copy(alpha = 0.24f) else ObsidianBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = isReady, onClick = onPlayOffline)
            .testTag("download_card_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 112.dp, height = 74.dp)
                    .clip(RoundedCornerShape(10.dp))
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

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.quality.ifBlank { "HD" },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CinedorEmerald
                    )
                }

                when {
                    isReady -> {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(CinedorEmerald),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play offline",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    isDownloading -> {
                        CircularProgressIndicator(
                            color = CinedorEmerald,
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
                        color = CinedorEmerald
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
                                tint = CinedorEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Offline Ready • Tap to Watch",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = CinedorEmerald
                            )
                        }
                    }
                    isDownloading -> {
                        LinearProgressIndicator(
                            progress = { item.progressFraction.coerceAtLeast(0.03f) },
                            color = CinedorEmerald,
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
                                tint = CinedorEmerald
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
