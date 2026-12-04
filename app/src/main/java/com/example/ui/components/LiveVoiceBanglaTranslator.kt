package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.remote.BanglaSubtitleEngine
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaPeach
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class VoiceSourceLanguage(val shortLabel: String, val displayLabel: String, val localeTag: String) {
    ENGLISH("EN", "English", "en-US"),
    HINDI("HI", "Hindi", "hi-IN"),
    TURKISH("TR", "Turkish", "tr-TR"),
    KOREAN("KO", "Korean", "ko-KR"),
    JAPANESE("JA", "Japanese", "ja-JP"),
    ARABIC("AR", "Arabic", "ar-SA"),
    SPANISH("ES", "Spanish", "es-ES")
}

@Composable
fun rememberLiveVoicePermissionRequester(
    onPermissionResult: (Boolean) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val latestCallback by rememberUpdatedState(onPermissionResult)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        latestCallback(granted)
    }
    return remember(context, launcher) {
        {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                latestCallback(true)
            } else {
                launcher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
}

/**
 * Real-time Speech-to-Bangla Subtitle Engine using Android [SpeechRecognizer]
 * and [BanglaSubtitleEngine.translateTextToBengali].
 * Renders live translated Bengali captions over the video player when enabled.
 */
@Composable
fun LiveVoiceBanglaSubtitleOverlay(
    enabled: Boolean,
    sourceLanguage: VoiceSourceLanguage,
    isFullscreen: Boolean,
    onDisable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestEnabled by rememberUpdatedState(enabled)
    val latestLanguage by rememberUpdatedState(sourceLanguage)
    val latestOnDisable by rememberUpdatedState(onDisable)

    var liveRawText by remember { mutableStateOf("") }
    var liveBanglaText by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf<String?>(null) }
    var lastTranslateMs by remember { mutableLongStateOf(0L) }
    var lastSpokenAtMs by remember { mutableLongStateOf(0L) }

    // Clear stale live subtitle text after 4.5s of silence
    LaunchedEffect(enabled, lastSpokenAtMs) {
        if (!enabled) {
            liveRawText = ""
            liveBanglaText = ""
            statusText = null
            return@LaunchedEffect
        }
        if (lastSpokenAtMs > 0L) {
            delay(4500L)
            if (System.currentTimeMillis() - lastSpokenAtMs >= 4400L) {
                liveBanglaText = ""
                liveRawText = ""
            }
        }
    }

    DisposableEffect(enabled, sourceLanguage, context) {
        if (!enabled) {
            return@DisposableEffect onDispose { }
        }
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            statusText = "মাইক্রোফোন অনুমতি প্রয়োজন"
            return@DisposableEffect onDispose { }
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            statusText = "এই ডিভাইসে ভয়েস রেকগনিশন উপলব্ধ নয়"
            return@DisposableEffect onDispose { }
        }

        var disposed = false
        val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (recognizer == null) {
            statusText = "ভয়েস অনুবাদ শুরু করা যায়নি"
            return@DisposableEffect onDispose { }
        }

        fun buildIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, latestLanguage.localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        fun scheduleRestart(delayMs: Long) {
            if (disposed || !latestEnabled) return
            scope.launch {
                delay(delayMs)
                if (!disposed && latestEnabled) {
                    runCatching { recognizer.startListening(buildIntent()) }
                }
            }
        }

        fun handleRecognizedText(text: String, isFinal: Boolean) {
            val clean = text.trim()
            if (clean.isBlank()) return
            liveRawText = clean
            lastSpokenAtMs = System.currentTimeMillis()
            statusText = null

            val now = System.currentTimeMillis()
            if (!isFinal && now - lastTranslateMs < 480L) return
            lastTranslateMs = now

            scope.launch {
                val bn = BanglaSubtitleEngine.translateTextToBengali(clean)
                if (!disposed && latestEnabled && bn.isNotBlank()) {
                    liveBanglaText = bn
                }
            }
        }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (!disposed && liveBanglaText.isBlank()) {
                    statusText = "শুনছি (${latestLanguage.displayLabel}) → বাংলা…"
                }
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                if (disposed || !latestEnabled) return
                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        statusText = "মাইক্রোফোন অনুমতি দেওয়া হয়নি"
                        latestOnDisable()
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> scheduleRestart(500L)
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> scheduleRestart(160L)
                    else -> scheduleRestart(650L)
                }
            }

            override fun onResults(results: Bundle?) {
                val best = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                handleRecognizedText(best, isFinal = true)
                scheduleRestart(120L)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                handleRecognizedText(partial, isFinal = false)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        runCatching { recognizer.startListening(buildIntent()) }

        onDispose {
            disposed = true
            runCatching { recognizer.cancel() }
            runCatching { recognizer.destroy() }
        }
    }

    AnimatedVisibility(
        visible = enabled && (liveBanglaText.isNotBlank() || !statusText.isNullOrBlank()),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .widthIn(max = if (isFullscreen) 560.dp else 330.dp)
                .padding(horizontal = 14.dp)
        ) {
            if (liveBanglaText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xD9090C12),
                    modifier = Modifier.border(
                        width = 0.85.dp,
                        color = CinemaCoral.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp)
                    )
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = liveBanglaText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isFullscreen) 17.sp else 14.5.sp,
                                lineHeight = if (isFullscreen) 22.sp else 19.sp
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        if (liveRawText.isNotBlank() && liveRawText != liveBanglaText) {
                            Text(
                                text = liveRawText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else if (!statusText.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC090C12),
                    modifier = Modifier
                        .border(0.8.dp, LiveEmerald.copy(alpha = 0.55f), CircleShape)
                        .clickable { onDisable() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(LiveEmerald)
                        )
                        Icon(
                            imageVector = CinedorIcons.Mic,
                            contentDescription = null,
                            tint = CinemaPeach,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = statusText.orEmpty(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}
