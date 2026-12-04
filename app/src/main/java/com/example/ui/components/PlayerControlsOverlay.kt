package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CaptionTrack
import com.example.data.model.StreamOption
import com.example.data.remote.BanglaSubtitleEngine
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaGradientColors
import com.example.ui.theme.CinemaPeach
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.ObsidianBackground
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class VideoResizeOption(val label: String) {
    FIT("Fit"),
    ZOOM("Fill"),
    FILL("Stretch")
}

private enum class ActiveDragMode {
    NONE,
    BRIGHTNESS,
    VOLUME,
    HORIZONTAL_SEEK
}

private tailrec fun Context.findPlayerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findPlayerActivity()
    else -> null
}

private fun readInitialBrightness(context: Context, activity: Activity?): Float {
    val winBrightness = activity?.window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    if (winBrightness in 0f..1f) return winBrightness
    val sysVal = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    }.getOrDefault(128)
    // Honor / Huawei / Xiaomi / OnePlus often use 0..1023, 0..2047, 0..4095 or 0..10000 instead of 0..255
    val configMax = runCatching {
        val resId = context.resources.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
        if (resId != 0) context.resources.getInteger(resId) else 255
    }.getOrDefault(255).coerceAtLeast(255)
    val effectiveMax = when {
        sysVal <= configMax -> configMax
        sysVal <= 1023 -> 1023
        sysVal <= 2047 -> 2047
        sysVal <= 4095 -> 4095
        sysVal <= 10000 -> 10000
        else -> sysVal.coerceAtLeast(255)
    }
    return (sysVal.toFloat() / effectiveMax.toFloat()).coerceIn(0.05f, 1f)
}

private fun applyWindowBrightness(activity: Activity?, level: Float) {
    val window = activity?.window ?: return
    val params = window.attributes
    params.screenBrightness = level.coerceIn(0.01f, 1f)
    window.attributes = params
}

private fun readNormalizedVolume(audioManager: AudioManager?): Float {
    if (audioManager == null) return 0.7f
    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
    return curVol.toFloat() / maxVol.toFloat()
}

private fun applyNormalizedVolume(audioManager: AudioManager?, level: Float) {
    if (audioManager == null) return
    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val target = (level.coerceIn(0f, 1f) * maxVol).roundToInt().coerceIn(0, maxVol)
    runCatching {
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }
}

internal fun formatPlayerTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

@Composable
internal fun CinedorPlayerControlsOverlay(
    title: String,
    isPlaying: Boolean,
    isBuffering: Boolean,
    currentPositionMs: Long,
    bufferedPositionMs: Long,
    durationMs: Long,
    isFullscreen: Boolean,
    playbackSpeed: Float,
    resizeOption: VideoResizeOption,
    sleepTimerMinutes: Int,
    sleepRemainingSec: Int,
    hasNextEpisode: Boolean,
    streams: List<StreamOption>,
    selectedStream: StreamOption,
    captions: List<CaptionTrack>,
    selectedCaption: CaptionTrack?,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onTempSpeedBoost: (Boolean) -> Unit,
    onSelectResize: (VideoResizeOption) -> Unit,
    onSelectSleepTimer: (Int) -> Unit,
    onNextEpisode: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSelectStream: (StreamOption) -> Unit,
    onSelectCaption: (CaptionTrack?) -> Unit,
    onOpenAddSubtitle: () -> Unit = {},
    onTranslateCaptionToBangla: (CaptionTrack) -> Unit = {},
    isTranslatingBangla: Boolean = false,
    streamDialogueTranslateEnabled: Boolean = true,
    onToggleStreamDialogueTranslate: () -> Unit = {},
    onTranslateMovieToBangla: () -> Unit = {},
    onEnterPip: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findPlayerActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var settingsDrawerOpen by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }

    // Seekbar & Gesture Seek state
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var gestureSeekActive by remember { mutableStateOf(false) }
    var gestureSeekStartMs by remember { mutableLongStateOf(0L) }
    var gestureSeekTargetMs by remember { mutableLongStateOf(0L) }

    // Brightness & Volume Smart State
    var brightnessLevel by remember { mutableFloatStateOf(readInitialBrightness(context, activity)) }
    var volumeLevel by remember { mutableFloatStateOf(readNormalizedVolume(audioManager)) }
    var lastNonZeroVolume by remember { mutableFloatStateOf(if (volumeLevel > 0.02f) volumeLevel else 0.45f) }
    var activeHudType by remember { mutableStateOf<GestureHudType?>(null) }
    var hudHideTick by remember { mutableIntStateOf(0) }
    var isDraggingVerticalHud by remember { mutableStateOf(false) }

    // Press-and-hold 2x Speed Boost
    var isSpeedBoostHolding by remember { mutableStateOf(false) }

    // Double-Tap Cumulative Seek Feedback
    var doubleTapVisible by remember { mutableStateOf(false) }
    var doubleTapForward by remember { mutableStateOf(true) }
    var doubleTapAccumSec by remember { mutableIntStateOf(0) }
    var doubleTapTick by remember { mutableIntStateOf(0) }

    // Status Toast Pill (Aspect Ratio / Sleep Timer / Lock)
    var statusToastText by remember { mutableStateOf<String?>(null) }
    var statusToastTick by remember { mutableIntStateOf(0) }

    var containerWidthPx by remember { mutableIntStateOf(1) }
    var containerHeightPx by remember { mutableIntStateOf(1) }

    val latestPositionMs by rememberUpdatedState(currentPositionMs)
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestIsLocked by rememberUpdatedState(isLocked)
    val latestSettingsOpen by rememberUpdatedState(settingsDrawerOpen)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)
    val latestOnSeekBy by rememberUpdatedState(onSeekBy)
    val latestOnTogglePlayPause by rememberUpdatedState(onTogglePlayPause)
    val latestOnTempSpeedBoost by rememberUpdatedState(onTempSpeedBoost)

    // Restore original system brightness control when leaving player
    DisposableEffect(activity) {
        val originalBrightness = activity?.window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        onDispose {
            val window = activity?.window ?: return@onDispose
            val lp = window.attributes
            lp.screenBrightness = originalBrightness
            window.attributes = lp
        }
    }

    // Auto-hide controls cleanly after 3.5s while playing
    LaunchedEffect(
        controlsVisible,
        isPlaying,
        isScrubbing,
        gestureSeekActive,
        settingsDrawerOpen,
        interactionTick,
        isLocked
    ) {
        if (controlsVisible && isPlaying && !isScrubbing && !gestureSeekActive && !settingsDrawerOpen) {
            delay(if (isLocked) 2200L else 3600L)
            controlsVisible = false
        }
    }

    // Auto-hide Brightness / Volume HUD smoothly after drag ends
    LaunchedEffect(hudHideTick, isDraggingVerticalHud) {
        if (!isDraggingVerticalHud && activeHudType != null) {
            delay(900L)
            activeHudType = null
        }
    }

    // Auto-hide Double-Tap seek overlay
    LaunchedEffect(doubleTapTick) {
        if (doubleTapTick > 0) {
            delay(800L)
            doubleTapVisible = false
            doubleTapAccumSec = 0
        }
    }

    // Auto-hide status toast pill
    LaunchedEffect(statusToastTick) {
        if (statusToastTick > 0) {
            delay(1300L)
            statusToastText = null
        }
    }

    val effectivePos = when {
        gestureSeekActive -> gestureSeekTargetMs
        isScrubbing -> scrubPositionMs
        else -> currentPositionMs
    }
    val safeDuration = durationMs.coerceAtLeast(0L)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged {
                containerWidthPx = it.width.coerceAtLeast(1)
                containerHeightPx = it.height.coerceAtLeast(1)
            }
            // Unified conflict-free gesture engine:
            // Left vertical swipe = Brightness • Right vertical swipe = Sound • Horizontal swipe = Seek
            // Single tap = Toggle controls • Double tap = -10s / Play-Pause / +10s • Hold = 2.0x Speed
            .pointerInput(Unit) {
                coroutineScope {
                    var lastTapTimeMs = 0L
                    var lastTapX = 0f
                    var pendingSingleTapJob: Job? = null

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        val pointerId = down.id
                        val startPos = down.position
                        val slopPx = (viewConfiguration.touchSlop * 0.5f).coerceIn(10f, 18f)

                        var dragMode = ActiveDragMode.NONE
                        var baseBrightness = 0.5f
                        var baseVolume = 0.5f
                        var lastAppliedVolStep = -1
                        var wasBoosted = false

                        val boostJob = launch {
                            delay(420L)
                            if (dragMode == ActiveDragMode.NONE && !latestIsLocked && !latestSettingsOpen) {
                                wasBoosted = true
                                isSpeedBoostHolding = true
                                latestOnTempSpeedBoost(true)
                            }
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                    break
                                }

                                val dx = change.position.x - startPos.x
                                val dy = change.position.y - startPos.y

                                if (dragMode == ActiveDragMode.NONE) {
                                    if (abs(dx) > slopPx || abs(dy) > slopPx) {
                                        boostJob.cancel()
                                        if (wasBoosted) {
                                            wasBoosted = false
                                            isSpeedBoostHolding = false
                                            latestOnTempSpeedBoost(false)
                                        }
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = null

                                        if (!latestIsLocked && !latestSettingsOpen) {
                                            if (abs(dy) >= abs(dx) * 0.85f) {
                                                isDraggingVerticalHud = true
                                                val isLeftHalf = startPos.x < containerWidthPx * 0.5f
                                                if (isLeftHalf) {
                                                    baseBrightness = readInitialBrightness(context, activity)
                                                    brightnessLevel = baseBrightness
                                                    activeHudType = GestureHudType.BRIGHTNESS
                                                    dragMode = ActiveDragMode.BRIGHTNESS
                                                } else {
                                                    baseVolume = readNormalizedVolume(audioManager)
                                                    volumeLevel = baseVolume
                                                    lastAppliedVolStep = runCatching {
                                                        audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: -1
                                                    }.getOrDefault(-1)
                                                    activeHudType = GestureHudType.VOLUME
                                                    dragMode = ActiveDragMode.VOLUME
                                                }
                                            } else if (latestDurationMs > 0L) {
                                                gestureSeekStartMs = latestPositionMs
                                                gestureSeekTargetMs = latestPositionMs
                                                gestureSeekActive = true
                                                dragMode = ActiveDragMode.HORIZONTAL_SEEK
                                            }
                                        }
                                    }
                                }

                                when (dragMode) {
                                    ActiveDragMode.BRIGHTNESS -> {
                                        change.consume()
                                        val sensitivityPx = (containerHeightPx * 0.55f).coerceIn(110f, 340f)
                                        val next = (baseBrightness - (dy / sensitivityPx)).coerceIn(0.01f, 1f)
                                        brightnessLevel = next
                                        applyWindowBrightness(activity, next)
                                        activeHudType = GestureHudType.BRIGHTNESS
                                    }
                                    ActiveDragMode.VOLUME -> {
                                        change.consume()
                                        val sensitivityPx = (containerHeightPx * 0.55f).coerceIn(110f, 340f)
                                        val next = (baseVolume - (dy / sensitivityPx)).coerceIn(0f, 1f)
                                        volumeLevel = next
                                        if (next > 0.02f) lastNonZeroVolume = next
                                        val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                                        val targetStep = (next * maxVol).roundToInt().coerceIn(0, maxVol)
                                        if (targetStep != lastAppliedVolStep) {
                                            lastAppliedVolStep = targetStep
                                            runCatching {
                                                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                                            }
                                        }
                                        activeHudType = GestureHudType.VOLUME
                                    }
                                    ActiveDragMode.HORIZONTAL_SEEK -> {
                                        change.consume()
                                        val spanMs = minOf(latestDurationMs.coerceAtLeast(60_000L), 120_000L)
                                        val fracDelta = dx / containerWidthPx.toFloat().coerceAtLeast(1f)
                                        val nextMs = (gestureSeekStartMs + (fracDelta * spanMs).toLong())
                                            .coerceIn(0L, latestDurationMs.coerceAtLeast(0L))
                                        gestureSeekTargetMs = nextMs
                                    }
                                    ActiveDragMode.NONE -> Unit
                                }
                            }
                        } finally {
                            boostJob.cancel()
                        }

                        if (wasBoosted) {
                            isSpeedBoostHolding = false
                            latestOnTempSpeedBoost(false)
                            return@awaitEachGesture
                        }

                        when (dragMode) {
                            ActiveDragMode.BRIGHTNESS, ActiveDragMode.VOLUME -> {
                                isDraggingVerticalHud = false
                                hudHideTick++
                            }
                            ActiveDragMode.HORIZONTAL_SEEK -> {
                                val target = gestureSeekTargetMs
                                gestureSeekActive = false
                                latestOnSeekTo(target)
                                interactionTick++
                            }
                            ActiveDragMode.NONE -> {
                                if (latestSettingsOpen) {
                                    settingsDrawerOpen = false
                                    return@awaitEachGesture
                                }
                                val now = System.currentTimeMillis()
                                val isDoubleTap = (now - lastTapTimeMs) <= 265L &&
                                    abs(startPos.x - lastTapX) < containerWidthPx * 0.35f
                                if (isDoubleTap) {
                                    pendingSingleTapJob?.cancel()
                                    pendingSingleTapJob = null
                                    lastTapTimeMs = now
                                    lastTapX = startPos.x

                                    if (latestIsLocked) {
                                        controlsVisible = true
                                        interactionTick++
                                    } else {
                                        val fraction = startPos.x / containerWidthPx.toFloat().coerceAtLeast(1f)
                                        when {
                                            fraction < 0.35f -> {
                                                val canRewind = latestPositionMs > 500L
                                                latestOnSeekBy(-10_000L)
                                                if (canRewind) {
                                                    if (doubleTapVisible && !doubleTapForward) {
                                                        doubleTapAccumSec += 10
                                                    } else {
                                                        doubleTapForward = false
                                                        doubleTapAccumSec = 10
                                                    }
                                                    doubleTapVisible = true
                                                    doubleTapTick++
                                                }
                                            }
                                            fraction > 0.65f -> {
                                                val dur = latestDurationMs
                                                val canAdvance = dur <= 0L || latestPositionMs < (dur - 500L)
                                                latestOnSeekBy(10_000L)
                                                if (canAdvance) {
                                                    if (doubleTapVisible && doubleTapForward) {
                                                        doubleTapAccumSec += 10
                                                    } else {
                                                        doubleTapForward = true
                                                        doubleTapAccumSec = 10
                                                    }
                                                    doubleTapVisible = true
                                                    doubleTapTick++
                                                }
                                            }
                                            else -> {
                                                latestOnTogglePlayPause()
                                                controlsVisible = true
                                                interactionTick++
                                            }
                                        }
                                    }
                                } else {
                                    lastTapTimeMs = now
                                    lastTapX = startPos.x
                                    pendingSingleTapJob?.cancel()
                                    pendingSingleTapJob = launch {
                                        delay(230L)
                                        controlsVisible = !controlsVisible
                                        interactionTick++
                                    }
                                }
                            }
                        }
                    }
                }
            }
    ) {
        // Center Horizontal Gesture Seek / Scrubbing Preview Card
        GestureSeekPreviewHud(
            visible = gestureSeekActive || isScrubbing,
            targetPositionMs = if (gestureSeekActive) gestureSeekTargetMs else scrubPositionMs,
            durationMs = safeDuration,
            deltaMs = if (gestureSeekActive) gestureSeekTargetMs - gestureSeekStartMs else 0L,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = if (isFullscreen) 48.dp else 20.dp)
        )

        // Top-Center 2x Speed Boost Hold Pill
        SpeedBoostHoldPill(
            visible = isSpeedBoostHolding,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (isFullscreen) 22.dp else 12.dp)
        )

        // Double-Tap Side Seek Arc Feedback (-10s / +10s)
        DoubleTapSeekOverlay(
            visible = doubleTapVisible && !doubleTapForward,
            isForward = false,
            accumulatedSeconds = doubleTapAccumSec,
            isFullscreen = isFullscreen,
            modifier = Modifier.align(Alignment.CenterStart)
        )
        DoubleTapSeekOverlay(
            visible = doubleTapVisible && doubleTapForward,
            isForward = true,
            accumulatedSeconds = doubleTapAccumSec,
            isFullscreen = isFullscreen,
            modifier = Modifier.align(Alignment.CenterEnd)
        )

        // Status Toast Pill (Display Mode / Sleep Timer / Lock Feedback)
        AnimatedVisibility(
            visible = statusToastText != null && !gestureSeekActive && !isScrubbing && !isSpeedBoostHolding,
            enter = fadeIn(tween(110)),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (isFullscreen) 64.dp else 44.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xDB0B0E14),
                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            ) {
                Text(
                    text = statusToastText.orEmpty(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Screen Locked Minimal Unlock Button (Works in both Portrait & Fullscreen)
        AnimatedVisibility(
            visible = controlsVisible && isLocked,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = if (isFullscreen) 26.dp else 14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xCC0B0E14),
                onClick = {
                    isLocked = false
                    controlsVisible = true
                    statusToastText = "Controls Unlocked"
                    statusToastTick++
                    interactionTick++
                },
                modifier = Modifier
                    .border(1.dp, CinemaCoral.copy(alpha = 0.55f), CircleShape)
                    .testTag("player_unlock_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Unlock screen",
                        tint = CinemaCoral,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Unlock",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        // Main Modern Cinema Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible && !isLocked && !settingsDrawerOpen && !gestureSeekActive && !isDraggingVerticalHud,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // TOP BAR: Cinema Scrim + Back + Title/Quality Badge + Smart Quick Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.80f),
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                        .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
                        .padding(
                            start = if (isFullscreen) 14.dp else 6.dp,
                            end = if (isFullscreen) 14.dp else 6.dp,
                            top = if (isFullscreen) 10.dp else 6.dp,
                            bottom = 18.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            interactionTick++
                            onBack()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.36f))
                            .testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = if (isFullscreen) "Exit fullscreen" else "Back",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Title + Quality Badge
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isFullscreen && title.isNotBlank()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }

                        if (sleepRemainingSec > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CinemaGold.copy(alpha = 0.18f),
                                onClick = {
                                    interactionTick++
                                    settingsDrawerOpen = true
                                },
                                modifier = Modifier.border(1.dp, CinemaGold.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = CinedorIcons.Bedtime,
                                        contentDescription = "Sleep timer active",
                                        tint = CinemaGold,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = formatSleepTimer(sleepRemainingSec),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = CinemaGold
                                    )
                                }
                            }
                        }
                    }

                    // Top-Right Smart Actions
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 8.dp else 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Quick Mute / Unmute Sound button
                        GlassTopIconButton(
                            icon = volumeIconFor(volumeLevel),
                            contentDescription = if (volumeLevel <= 0.01f) "Unmute" else "Mute",
                            active = volumeLevel <= 0.01f,
                            onClick = {
                                interactionTick++
                                val cur = readNormalizedVolume(audioManager)
                                if (cur > 0.01f) {
                                    lastNonZeroVolume = cur
                                    volumeLevel = 0f
                                    applyNormalizedVolume(audioManager, 0f)
                                } else {
                                    val restore = lastNonZeroVolume.coerceIn(0.35f, 1f)
                                    volumeLevel = restore
                                    applyNormalizedVolume(audioManager, restore)
                                }
                                activeHudType = GestureHudType.VOLUME
                                hudHideTick++
                            },
                            testTag = "player_mute_button"
                        )

                        if (isFullscreen) {
                            // Speed Quick Pill in Fullscreen
                            GlassTopPillButton(
                                icon = CinedorIcons.Speed,
                                label = if (playbackSpeed == 1.0f) "1.0x" else "${playbackSpeed}x",
                                active = playbackSpeed != 1.0f,
                                onClick = {
                                    interactionTick++
                                    settingsDrawerOpen = true
                                },
                                testTag = "player_speed_button"
                            )

                            // Subtitles Quick Pill (always shown so user can turn on/off or add custom .srt/.vtt)
                            GlassTopPillButton(
                                icon = CinedorIcons.ClosedCaption,
                                label = if (isTranslatingBangla) "বাংলা…" else "CC",
                                active = selectedCaption != null || isTranslatingBangla,
                                onClick = {
                                    interactionTick++
                                    settingsDrawerOpen = true
                                },
                                testTag = "player_caption_button"
                            )

                            // One-tap Movie Language -> Bangla Subtitle
                            GlassTopPillButton(
                                icon = CinedorIcons.Translate,
                                label = if (isTranslatingBangla) "বাংলা…" else "→ বাংলা",
                                active = BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(selectedCaption ?: CaptionTrack("", "", "", "")) || streamDialogueTranslateEnabled,
                                onClick = {
                                    interactionTick++
                                    onTranslateMovieToBangla()
                                },
                                testTag = "player_translate_bangla_button"
                            )
                        }

                        if (onEnterPip != null) {
                            GlassTopIconButton(
                                icon = CinedorIcons.PictureInPicture,
                                contentDescription = "Picture in Picture",
                                active = false,
                                onClick = {
                                    interactionTick++
                                    onEnterPip()
                                },
                                testTag = "player_pip_button"
                            )
                        }

                        // Lock Controls button
                        GlassTopIconButton(
                            icon = CinedorIcons.LockOpen,
                            contentDescription = "Lock screen",
                            active = false,
                            onClick = {
                                isLocked = true
                                controlsVisible = true
                                statusToastText = "Controls Locked"
                                statusToastTick++
                                interactionTick++
                            },
                            testTag = "player_lock_button"
                        )

                        // Smart Settings Drawer Trigger (Brightness/Sound Sliders, Speed, Quality, CC, Sleep Timer)
                        GlassTopIconButton(
                            icon = CinedorIcons.Tune,
                            contentDescription = "Smart player settings",
                            active = playbackSpeed != 1.0f || sleepRemainingSec > 0,
                            onClick = {
                                interactionTick++
                                settingsDrawerOpen = true
                            },
                            testTag = "player_settings_button"
                        )
                    }
                }

                // CENTER TRANSPORT: Luminous Cinema Controls (-10s • Play/Pause • +10s)
                if (!isBuffering || !isPlaying) {
                    val sideBtnSize = if (isFullscreen) 54.dp else 44.dp
                    val centerBtnSize = if (isFullscreen) 68.dp else 56.dp
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 42.dp else 26.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                interactionTick++
                                onSeekBy(-10_000L)
                            },
                            modifier = Modifier
                                .size(sideBtnSize)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .testTag("player_rewind_10")
                        ) {
                            Icon(
                                imageVector = CinedorIcons.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(if (isFullscreen) 28.dp else 23.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(centerBtnSize)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.65f),
                                            Color.Black.copy(alpha = 0.48f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.6.dp,
                                    brush = Brush.linearGradient(CinemaGradientColors),
                                    shape = CircleShape
                                )
                                .clickable {
                                    interactionTick++
                                    onTogglePlayPause()
                                }
                                .testTag("player_center_play_pause"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) CinedorIcons.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(if (isFullscreen) 38.dp else 32.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                interactionTick++
                                onSeekBy(10_000L)
                            },
                            modifier = Modifier
                                .size(sideBtnSize)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .testTag("player_forward_10")
                        ) {
                            Icon(
                                imageVector = CinedorIcons.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(if (isFullscreen) 28.dp else 23.dp)
                            )
                        }
                    }
                }

                // BOTTOM CONTROL DECK: Emerald Gradient Seekbar + Timestamps + Next Ep + Aspect + Fullscreen
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Black.copy(alpha = 0.88f)
                                )
                            )
                        )
                        .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
                        .padding(
                            start = if (isFullscreen) 18.dp else 8.dp,
                            end = if (isFullscreen) 14.dp else 6.dp,
                            top = 14.dp,
                            bottom = if (isFullscreen) 12.dp else 4.dp
                        )
                ) {
                    // Subtle Gesture Hint Strip in Fullscreen (Brightness left • Hold 2x • Sound right)
                    if (isFullscreen) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Swipe Left: Brightness • Hold: 2x Speed • Swipe Right: Sound",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White.copy(alpha = 0.56f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasNextEpisode) {
                                Surface(
                                    shape = CircleShape,
                                    color = CinemaCoral.copy(alpha = 0.20f),
                                    onClick = {
                                        interactionTick++
                                        onNextEpisode()
                                    },
                                    modifier = Modifier
                                        .border(1.dp, CinemaCoral.copy(alpha = 0.55f), CircleShape)
                                        .testTag("player_next_episode_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Next Ep",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = CinemaPeach
                                        )
                                        Icon(
                                            imageVector = CinedorIcons.SkipNext,
                                            contentDescription = "Next episode",
                                            tint = CinemaPeach,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                interactionTick++
                                onTogglePlayPause()
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("player_play_pause")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) CinedorIcons.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(25.dp)
                            )
                        }

                        SleekVideoSeekBar(
                            positionMs = effectivePos,
                            bufferedMs = bufferedPositionMs,
                            durationMs = safeDuration,
                            isScrubbing = isScrubbing,
                            onScrubStart = { targetMs ->
                                isScrubbing = true
                                scrubPositionMs = targetMs
                                interactionTick++
                            },
                            onScrubMove = { targetMs ->
                                scrubPositionMs = targetMs
                            },
                            onScrubEnd = { targetMs ->
                                isScrubbing = false
                                onSeekTo(targetMs)
                                interactionTick++
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        Text(
                            text = "${formatPlayerTime(effectivePos)} / ${formatPlayerTime(safeDuration)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.94f),
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.width(2.dp))

                        IconButton(
                            onClick = {
                                interactionTick++
                                val nextIdx = (resizeOption.ordinal + 1) % VideoResizeOption.entries.size
                                val nextMode = VideoResizeOption.entries[nextIdx]
                                statusToastText = "Display: ${nextMode.label}"
                                statusToastTick++
                                onSelectResize(nextMode)
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("player_resize_button")
                        ) {
                            Icon(
                                imageVector = CinedorIcons.AspectRatio,
                                contentDescription = "Change aspect ratio",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                interactionTick++
                                onToggleFullscreen()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("player_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) CinedorIcons.FullscreenExit else CinedorIcons.Fullscreen,
                                contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                                tint = Color.White,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            }
        }

        // Top-Center Brightness & Sound Pill HUD (always drawn cleanly above controls in Portrait & Landscape)
        SmartTopPillMeterHud(
            visible = activeHudType == GestureHudType.BRIGHTNESS && !settingsDrawerOpen,
            type = GestureHudType.BRIGHTNESS,
            level = brightnessLevel,
            isFullscreen = isFullscreen,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (isFullscreen) 24.dp else 14.dp)
        )

        SmartTopPillMeterHud(
            visible = activeHudType == GestureHudType.VOLUME && !settingsDrawerOpen,
            type = GestureHudType.VOLUME,
            level = volumeLevel,
            isFullscreen = isFullscreen,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (isFullscreen) 24.dp else 14.dp)
        )

        // In-Player Smart Settings Drawer (Brightness, Sound, Speed, Quality, CC, Fit, Sleep Timer)
        SmartPlayerSettingsDrawer(
            visible = settingsDrawerOpen && !isLocked,
            isFullscreen = isFullscreen,
            brightnessLevel = brightnessLevel,
            volumeLevel = volumeLevel,
            playbackSpeed = playbackSpeed,
            resizeOption = resizeOption,
            sleepTimerMinutes = sleepTimerMinutes,
            sleepRemainingSec = sleepRemainingSec,
            streams = streams,
            selectedStream = selectedStream,
            captions = captions,
            selectedCaption = selectedCaption,
            onBrightnessChange = { next ->
                brightnessLevel = next
                applyWindowBrightness(activity, next)
            },
            onVolumeChange = { next ->
                volumeLevel = next
                if (next > 0.02f) lastNonZeroVolume = next
                applyNormalizedVolume(audioManager, next)
            },
            onSelectSpeed = { spd ->
                onSelectSpeed(spd)
                statusToastText = "Speed: ${spd}x"
                statusToastTick++
            },
            onSelectResize = { mode ->
                onSelectResize(mode)
                statusToastText = "Display: ${mode.label}"
                statusToastTick++
            },
            onSelectSleepTimer = { mins ->
                onSelectSleepTimer(mins)
                statusToastText = if (mins == 0) "Sleep Timer: Off" else "Sleep Timer: ${mins}m"
                statusToastTick++
            },
            onSelectStream = onSelectStream,
            onSelectCaption = onSelectCaption,
            onOpenAddSubtitle = onOpenAddSubtitle,
            onTranslateCaptionToBangla = onTranslateCaptionToBangla,
            isTranslatingBangla = isTranslatingBangla,
            streamDialogueTranslateEnabled = streamDialogueTranslateEnabled,
            onToggleStreamDialogueTranslate = onToggleStreamDialogueTranslate,
            onTranslateMovieToBangla = onTranslateMovieToBangla,
            onDismiss = {
                settingsDrawerOpen = false
                interactionTick++
            }
        )
    }
}

@Composable
private fun GlassTopIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(
                if (active) CinemaCoral.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.36f)
            )
            .border(
                width = 1.dp,
                color = if (active) CinemaCoral.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                shape = CircleShape
            )
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) CinemaPeach else Color.White,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun GlassTopPillButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (active) CinemaCoral.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.36f),
        onClick = onClick,
        modifier = Modifier
            .border(
                width = 1.dp,
                color = if (active) CinemaCoral.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                shape = CircleShape
            )
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) CinemaPeach else Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                color = if (active) CinemaPeach else Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SleekVideoSeekBar(
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    isScrubbing: Boolean,
    onScrubStart: (Long) -> Unit,
    onScrubMove: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestOnScrubStart by rememberUpdatedState(onScrubStart)
    val latestOnScrubMove by rememberUpdatedState(onScrubMove)
    val latestOnScrubEnd by rememberUpdatedState(onScrubEnd)

    val progressFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val bufferedFraction = if (durationMs > 0L) {
        (bufferedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = modifier
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val dur = latestDurationMs
                    if (dur <= 0L) return@awaitEachGesture
                    down.consume()
                    dragFraction = (down.position.x / widthPx).coerceIn(0f, 1f)
                    latestOnScrubStart((dragFraction * dur).toLong())
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                break
                            }
                            change.consume()
                            dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                            latestOnScrubMove((dragFraction * latestDurationMs.coerceAtLeast(1L)).toLong())
                        }
                    } finally {
                        latestOnScrubEnd((dragFraction * latestDurationMs.coerceAtLeast(0L)).toLong())
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
        ) {
            val centerY = size.height / 2f
            val trackHeight = if (isScrubbing) 5.dp.toPx() else 3.2.dp.toPx()
            val thumbRadius = if (isScrubbing) 8.dp.toPx() else 5.8.dp.toPx()
            val trackTop = centerY - trackHeight / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            // Unplayed track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(0f, trackTop),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )

            // Buffered track
            val bufWidth = (size.width * bufferedFraction).coerceIn(0f, size.width)
            if (bufWidth > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.44f),
                    topLeft = Offset(0f, trackTop),
                    size = Size(bufWidth, trackHeight),
                    cornerRadius = corner
                )
            }

            // Played track (signature CineDrop Neon Emerald gradient)
            val playedWidth = (size.width * progressFraction).coerceIn(0f, size.width)
            if (playedWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(colors = CinemaGradientColors),
                    topLeft = Offset(0f, trackTop),
                    size = Size(playedWidth, trackHeight),
                    cornerRadius = corner
                )
            }

            // Luminous thumb with subtle emerald glow
            val thumbX = playedWidth.coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
            drawCircle(
                color = CinemaCoral.copy(alpha = if (isScrubbing) 0.42f else 0.24f),
                radius = thumbRadius * if (isScrubbing) 1.8f else 1.45f,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = ObsidianBackground.copy(alpha = 0.2f),
                radius = thumbRadius * 0.35f,
                center = Offset(thumbX, centerY)
            )
        }
    }
}
