package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BrandSanitizer
import com.example.data.model.CaptionTrack
import com.example.data.model.StreamOption
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinedorEmerald
import com.example.ui.theme.CinedorGradientColors
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.CinedorPink
import com.example.ui.theme.CinedorTintedSurface
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class GestureHudType {
    BRIGHTNESS,
    VOLUME
}

internal fun brightnessIconFor(level: Float): ImageVector = when {
    level <= 0.30f -> CinedorIcons.BrightnessLow
    level <= 0.72f -> CinedorIcons.BrightnessMedium
    else -> CinedorIcons.BrightnessHigh
}

internal fun volumeIconFor(level: Float): ImageVector = when {
    level <= 0.01f -> CinedorIcons.VolumeOff
    level < 0.50f -> CinedorIcons.VolumeDown
    else -> CinedorIcons.VolumeUp
}

internal fun formatSleepTimer(remainingSeconds: Int): String {
    val safe = remainingSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format("%02d:%02d", mins, secs)
}

/**
 * Cinema-grade glassmorphic vertical meter pill shown during swipe-to-adjust Brightness or Volume.
 */
@Composable
internal fun SmartVerticalMeterHud(
    visible: Boolean,
    type: GestureHudType,
    level: Float,
    isFullscreen: Boolean,
    modifier: Modifier = Modifier
) {
    val clamped = level.coerceIn(0f, 1f)
    val animatedLevel by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hud_meter_level"
    )
    val isBrightness = type == GestureHudType.BRIGHTNESS
    val accentColor = if (isBrightness) CinemaGold else CinedorEmerald
    val accentGradient = if (isBrightness) {
        listOf(Color(0xFFF59E0B), CinemaGold, Color(0xFFFDE68A))
    } else {
        CinedorGradientColors
    }
    val icon = if (isBrightness) brightnessIconFor(clamped) else volumeIconFor(clamped)
    val percentText = "${(clamped * 100f).roundToInt()}%"
    val titleText = if (isBrightness) "Bright" else if (clamped <= 0.01f) "Muted" else "Sound"

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.92f, animationSpec = tween(140)),
        exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.94f, animationSpec = tween(200)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xD90B0E14))
                .border(
                    width = 1.dp,
                    color = accentColor.copy(alpha = 0.36f),
                    shape = RoundedCornerShape(22.dp)
                )
                .padding(
                    horizontal = if (isFullscreen) 14.dp else 11.dp,
                    vertical = if (isFullscreen) 14.dp else 10.dp
                )
                .testTag(if (isBrightness) "player_brightness_hud" else "player_volume_hud"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = titleText,
                tint = accentColor,
                modifier = Modifier.size(if (isFullscreen) 22.dp else 19.dp)
            )

            // Crisp vertical gauge with rounded glow track
            Canvas(
                modifier = Modifier
                    .width(if (isFullscreen) 7.dp else 6.dp)
                    .height(if (isFullscreen) 118.dp else 78.dp)
            ) {
                val radius = CornerRadius(size.width / 2f, size.width / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = radius
                )
                val fillHeight = (size.height * animatedLevel).coerceIn(0f, size.height)
                if (fillHeight > 0.5f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = accentGradient.reversed(),
                            startY = size.height - fillHeight,
                            endY = size.height
                        ),
                        topLeft = Offset(0f, size.height - fillHeight),
                        size = Size(size.width, fillHeight),
                        cornerRadius = radius
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = percentText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isFullscreen) 12.sp else 11.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White
                )
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = TextSecondary
                )
            }
        }
    }
}

/**
 * Sleek center glass preview card shown during horizontal swipe-to-seek or timeline scrubbing.
 */
@Composable
internal fun GestureSeekPreviewHud(
    visible: Boolean,
    targetPositionMs: Long,
    durationMs: Long,
    deltaMs: Long,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val fraction = (targetPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val deltaSec = (deltaMs / 1000L).toInt()
    val deltaText = when {
        deltaSec > 0 -> "+${deltaSec}s"
        deltaSec < 0 -> "${deltaSec}s"
        else -> "0s"
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(90)) + scaleIn(initialScale = 0.94f, animationSpec = tween(120)),
        exit = fadeOut(tween(180)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xDE0B0E14))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .testTag("player_gesture_seek_hud"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = formatPlayerTime(targetPositionMs),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White
                )
                Text(
                    text = "/ ${formatPlayerTime(durationMs)}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = TextSecondary
                )
                if (deltaMs != 0L) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (deltaSec >= 0) CinedorEmerald.copy(alpha = 0.18f)
                                else CinemaGold.copy(alpha = 0.20f)
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = deltaText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (deltaSec >= 0) CinedorEmerald else CinemaGold
                        )
                    }
                }
            }

            // Mini visual timeline preview bar
            Canvas(
                modifier = Modifier
                    .width(156.dp)
                    .height(4.dp)
            ) {
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.2f),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = corner
                )
                val fillW = (size.width * fraction).coerceIn(0f, size.width)
                if (fillW > 0f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(CinedorGradientColors),
                        topLeft = Offset.Zero,
                        size = Size(fillW, size.height),
                        cornerRadius = corner
                    )
                }
            }
        }
    }
}

/**
 * Floating top-center pill while pressing & holding anywhere for instant 2x Speed Boost.
 */
@Composable
internal fun SpeedBoostHoldPill(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(100)) + scaleIn(initialScale = 0.9f, animationSpec = tween(130)),
        exit = fadeOut(tween(160)),
        modifier = modifier
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xDF0B0E14),
            modifier = Modifier
                .border(1.dp, CinedorEmerald.copy(alpha = 0.65f), CircleShape)
                .testTag("player_2x_boost_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = CinedorIcons.FastForward,
                    contentDescription = "2x speed boost",
                    tint = CinedorEmerald,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "2.0x Speed",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White
                )
            }
        }
    }
}

/**
 * Curved side ripple overlay shown when double-tapping left (-10s) or right (+10s).
 */
@Composable
internal fun DoubleTapSeekOverlay(
    visible: Boolean,
    isForward: Boolean,
    accumulatedSeconds: Int,
    isFullscreen: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(90)) + scaleIn(initialScale = 0.9f, animationSpec = tween(120)),
        exit = fadeOut(tween(240)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .clip(
                    if (isForward) {
                        RoundedCornerShape(topStart = 90.dp, bottomStart = 90.dp)
                    } else {
                        RoundedCornerShape(topEnd = 90.dp, bottomEnd = 90.dp)
                    }
                )
                .background(
                    Brush.horizontalGradient(
                        colors = if (isForward) {
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.16f))
                        } else {
                            listOf(Color.White.copy(alpha = 0.16f), Color.Transparent)
                        }
                    )
                )
                .padding(
                    horizontal = if (isFullscreen) 44.dp else 22.dp,
                    vertical = if (isFullscreen) 32.dp else 18.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isForward) CinedorIcons.Forward10 else CinedorIcons.Replay10,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (isFullscreen) 34.dp else 26.dp)
                )
                Text(
                    text = if (isForward) "+${abs(accumulatedSeconds)}s" else "-${abs(accumulatedSeconds)}s",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White
                )
            }
        }
    }
}

/**
 * In-player glassmorphic smart settings drawer — works seamlessly inside both Portrait and Fullscreen Landscape
 * without exiting immersive mode or clipping dropdown menus!
 */
@Composable
internal fun SmartPlayerSettingsDrawer(
    visible: Boolean,
    isFullscreen: Boolean,
    brightnessLevel: Float,
    volumeLevel: Float,
    playbackSpeed: Float,
    resizeOption: VideoResizeOption,
    sleepTimerMinutes: Int,
    sleepRemainingSec: Int,
    streams: List<StreamOption>,
    selectedStream: StreamOption,
    captions: List<CaptionTrack>,
    selectedCaption: CaptionTrack?,
    onBrightnessChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectResize: (VideoResizeOption) -> Unit,
    onSelectSleepTimer: (Int) -> Unit,
    onSelectStream: (StreamOption) -> Unit,
    onSelectCaption: (CaptionTrack?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val speedOptions = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f) }
    val sleepOptions = remember { listOf(0, 15, 30, 45, 60) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + slideInHorizontally(initialOffsetX = { it / 3 }, animationSpec = tween(190)),
        exit = fadeOut(tween(150)) + slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(170)),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                color = Color(0xF011141B),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .widthIn(min = 240.dp, max = if (isFullscreen) 340.dp else 290.dp)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("player_smart_settings_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = CinedorIcons.Tune,
                                contentDescription = null,
                                tint = CinedorEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Smart Player",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("player_settings_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close player settings",
                                tint = TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1. Brightness & Volume Precision Sliders
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = brightnessIconFor(brightnessLevel),
                                        contentDescription = "Brightness",
                                        tint = CinemaGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Brightness",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary
                                    )
                                }
                                Text(
                                    text = "${(brightnessLevel * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = CinemaGold
                                )
                            }
                            Slider(
                                value = brightnessLevel.coerceIn(0f, 1f),
                                onValueChange = onBrightnessChange,
                                colors = SliderDefaults.colors(
                                    thumbColor = CinemaGold,
                                    activeTrackColor = CinemaGold,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .testTag("player_brightness_slider")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = volumeIconFor(volumeLevel),
                                        contentDescription = "Volume",
                                        tint = CinedorEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Sound",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary
                                    )
                                }
                                Text(
                                    text = "${(volumeLevel * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = CinedorEmerald
                                )
                            }
                            Slider(
                                value = volumeLevel.coerceIn(0f, 1f),
                                onValueChange = onVolumeChange,
                                colors = SliderDefaults.colors(
                                    thumbColor = CinedorEmerald,
                                    activeTrackColor = CinedorEmerald,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .testTag("player_volume_slider")
                            )
                        }

                        // 2. Playback Speed
                        SettingsSectionHeader(
                            icon = CinedorIcons.Speed,
                            title = "Playback Speed",
                            badge = "${playbackSpeed}x"
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(speedOptions) { spd ->
                                val active = abs(playbackSpeed - spd) < 0.01f
                                SmartSettingPill(
                                    text = if (spd == 1.0f) "1.0x" else "${spd}x",
                                    selected = active,
                                    onClick = { onSelectSpeed(spd) }
                                )
                            }
                        }

                        // 3. Video Quality & Original Streams
                        if (streams.isNotEmpty()) {
                            SettingsSectionHeader(
                                icon = CinedorIcons.HighQuality,
                                title = "Quality & Stream",
                                badge = selectedStream.quality.ifBlank { "HD" }
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                streams.forEach { opt ->
                                    val isCurrent = opt.url == selectedStream.url
                                    val cleanLabel = BrandSanitizer.cleanStreamLabel(
                                        raw = opt.label,
                                        quality = opt.quality,
                                        format = opt.format
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isCurrent) CinedorTintedSurface else ObsidianCard)
                                            .border(
                                                width = 1.dp,
                                                color = if (isCurrent) CinedorEmerald.copy(alpha = 0.65f) else ObsidianBorder,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                onSelectStream(opt)
                                                onDismiss()
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cleanLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isCurrent) CinedorPink else TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val meta = listOf(opt.format, opt.sizeText)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" • ")
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = TextMuted,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        if (isCurrent) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected stream",
                                                tint = CinedorEmerald,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Subtitles
                        if (captions.isNotEmpty()) {
                            SettingsSectionHeader(
                                icon = CinedorIcons.ClosedCaption,
                                title = "Subtitles",
                                badge = selectedCaption?.label ?: "Off"
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(end = 4.dp)
                            ) {
                                item {
                                    SmartSettingPill(
                                        text = "Off",
                                        selected = selectedCaption == null,
                                        onClick = { onSelectCaption(null) }
                                    )
                                }
                                items(captions, key = { it.url }) { track ->
                                    SmartSettingPill(
                                        text = track.label,
                                        selected = selectedCaption?.url == track.url,
                                        onClick = { onSelectCaption(track) }
                                    )
                                }
                            }
                        }

                        // 5. Display Aspect Ratio
                        SettingsSectionHeader(
                            icon = CinedorIcons.AspectRatio,
                            title = "Screen Fit",
                            badge = resizeOption.label
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VideoResizeOption.entries.forEach { mode ->
                                SmartSettingPill(
                                    text = mode.label,
                                    selected = resizeOption == mode,
                                    onClick = { onSelectResize(mode) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // 6. Sleep Timer
                        SettingsSectionHeader(
                            icon = CinedorIcons.Bedtime,
                            title = "Sleep Timer",
                            badge = if (sleepRemainingSec > 0) formatSleepTimer(sleepRemainingSec) else "Off"
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(sleepOptions) { mins ->
                                SmartSettingPill(
                                    text = if (mins == 0) "Off" else "${mins}m",
                                    selected = sleepTimerMinutes == mins,
                                    onClick = { onSelectSleepTimer(mins) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String,
    badge: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
        }
        Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = CinedorEmerald,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SmartSettingPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) CinedorTintedSurface else ObsidianSurface)
            .border(
                width = 1.dp,
                color = if (selected) CinedorEmerald.copy(alpha = 0.72f) else ObsidianBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = if (selected) CinedorPink else TextSecondary,
            maxLines = 1
        )
    }
}
