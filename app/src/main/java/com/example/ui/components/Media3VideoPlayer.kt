package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import java.io.File
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.example.R
import com.example.data.model.CaptionTrack
import com.example.data.model.StreamOption
import com.example.data.remote.BanglaSubtitleEngine
import com.example.data.remote.CinePulseApiClient
import com.example.data.remote.MovieBoxDirectClient
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaGradientColors
import com.example.ui.theme.CinemaPeach
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.GlassHairline
import com.example.ui.theme.GlassPillSurface
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.CipherSuite
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.TlsVersion
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val PLAYER_TAG = "CinePulsePlayer"

/**
 * Chrome-like TLS 1.2 cipher suite specification that avoids Android Conscrypt's default
 * TLS 1.3 + OkHttp JA3/HTTP2 fingerprint rejected with HTTP 426 on EdgeNext (enacdn.net) POPs.
 */
internal val chromeTls12Spec: ConnectionSpec by lazy {
    ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
        .tlsVersions(TlsVersion.TLS_1_2)
        .cipherSuites(
            CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,
            CipherSuite.TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,
            CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384,
            CipherSuite.TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384,
            CipherSuite.TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256,
            CipherSuite.TLS_ECDHE_RSA_WITH_CHACHA20_POLY1305_SHA256
        )
        .build()
}

@Volatile
internal var lastCdnErrorDiagnostic: String = ""

/**
 * Matches real Chrome <video> GET behavior on media CDNs:
 * - Always sends Range: bytes=0- when missing (ExoPlayer omits Range at position=0)
 * - Uses Chrome's Accept-Encoding: identity;q=1, *;q=0 instead of bare identity
 * - Strips unsolicited Origin header on video CDNs
 * - Captures exact CDN Server/Upgrade/Via headers on 4xx/5xx responses for clear diagnostics
 */
private val chromeVideoNetworkInterceptor = Interceptor { chain ->
    val original = chain.request()
    val host = original.url.host.lowercase()
    val isMediaCdn = host.contains("hakunaymatata.com") || host.contains("aoneroom.com")
    val builder = original.newBuilder()
    if (isMediaCdn) {
        if (original.header("Range") == null) {
            builder.header("Range", "bytes=0-")
        }
        builder.header("Accept-Encoding", "identity;q=1, *;q=0")
        builder.removeHeader("Origin")
    }
    val response = chain.proceed(builder.build())
    if (response.code >= 400) {
        val srv = response.header("Server").orEmpty().ifBlank { "unknown" }
        val upg = response.header("Upgrade").orEmpty()
        val via = response.header("Via").orEmpty()
        val snippet = runCatching {
            response.peekBody(256).string().replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim().take(90)
        }.getOrDefault("")
        val diag = buildString {
            append("HTTP ${response.code} ($host • Server: $srv")
            if (upg.isNotBlank()) append(" • Upgrade: $upg")
            if (via.isNotBlank()) append(" • Via: $via")
            append(")")
            if (snippet.isNotBlank()) append(" — $snippet")
        }
        lastCdnErrorDiagnostic = diag
        Log.w(PLAYER_TAG, "CDN error diagnostic: $diag")
    }
    response
}

private fun buildMediaOkHttpClient(
    dns: Dns,
    protocols: List<Protocol>,
    useChromeTls12: Boolean
): OkHttpClient {
    return OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .protocols(protocols)
        .apply {
            if (useChromeTls12) {
                connectionSpecs(listOf(chromeTls12Spec, ConnectionSpec.MODERN_TLS, ConnectionSpec.CLEARTEXT))
            }
        }
        .dns(dns)
        .addNetworkInterceptor(chromeVideoNetworkInterceptor)
        .build()
}

// Primary streaming OkHttp client: Chrome TLS 1.2 + HTTP/1.1 + Chrome <video> Range interceptor
internal val sharedMediaOkHttpClient: OkHttpClient by lazy {
    buildMediaOkHttpClient(
        dns = MovieBoxDirectClient.TENGINE_CDN_DNS,
        protocols = listOf(Protocol.HTTP_1_1),
        useChromeTls12 = true
    )
}

// Global EdgeNext POP failover OkHttp client (SG / US / BD / JP POPs with Chrome TLS 1.2 + HTTP/1.1)
internal val edgePopMediaOkHttpClient: OkHttpClient by lazy {
    buildMediaOkHttpClient(
        dns = MovieBoxDirectClient.EDGE_POP_FALLBACK_DNS,
        protocols = listOf(Protocol.HTTP_1_1),
        useChromeTls12 = true
    )
}

// HTTP/2 fallback OkHttp client for servers that prefer H2
internal val h2MediaOkHttpClient: OkHttpClient by lazy {
    buildMediaOkHttpClient(
        dns = MovieBoxDirectClient.TENGINE_CDN_DNS,
        protocols = listOf(Protocol.HTTP_2, Protocol.HTTP_1_1),
        useChromeTls12 = true
    )
}

private enum class TransportEngine {
    LOCAL_FILE,
    OKHTTP_CHROME_H1,
    NATIVE_HTTP_URL_CONN,
    OKHTTP_EDGE_POP_H1,
    OKHTTP_H2,
    CHROMIUM_WEBVIEW,
    YOUTUBE_EMBED
}

private data class PlaybackProfile(
    val name: String,
    val url: String,
    val referer: String?,
    val userAgent: String,
    val engine: TransportEngine
)

private fun isBlockedCdnReferer(ref: String?): Boolean {
    if (ref.isNullOrBlank()) return false
    return ref.contains("fmoviesunblocked", ignoreCase = true) ||
        ref.contains("aoneroom.com", ignoreCase = true) ||
        ref.contains("moviebox.ph", ignoreCase = true)
}

private fun buildPlaybackProfiles(stream: StreamOption): List<PlaybackProfile> {
    val trimmedUrl = stream.url.trim()
    if (stream.format.equals("YOUTUBE", ignoreCase = true) ||
        trimmedUrl.contains("youtube.com/embed/", ignoreCase = true) ||
        trimmedUrl.contains("youtube-nocookie.com/embed/", ignoreCase = true)
    ) {
        return listOf(
            PlaybackProfile(
                name = "YouTube Official",
                url = trimmedUrl,
                referer = "https://www.youtube.com/",
                userAgent = MovieBoxDirectClient.CHROME_USER_AGENT,
                engine = TransportEngine.YOUTUBE_EMBED
            )
        )
    }
    if (trimmedUrl.startsWith("file://", ignoreCase = true) || trimmedUrl.startsWith("/")) {
        val fileUri = if (trimmedUrl.startsWith("/")) Uri.fromFile(File(trimmedUrl)).toString() else trimmedUrl
        return listOf(
            PlaybackProfile(
                name = "Offline",
                url = fileUri,
                referer = null,
                userAgent = MovieBoxDirectClient.CHROME_USER_AGENT,
                engine = TransportEngine.LOCAL_FILE
            )
        )
    }

    val ua = stream.headers["User-Agent"] ?: MovieBoxDirectClient.CHROME_USER_AGENT
    val isHakunaCdn = stream.url.contains(".hakunaymatata.com", ignoreCase = true) ||
        stream.url.contains(".aoneroom.com", ignoreCase = true)
    val explicitReferer = stream.headers["Referer"]?.let { ref ->
        if (isHakunaCdn && isBlockedCdnReferer(ref)) null else ref
    }
    // Only inject MovieBox's movie-box.co Referer on MovieBox/Hakuna CDNs — NEVER corrupt MovieLinkBD streams!
    val primaryRef = if (isHakunaCdn) {
        explicitReferer ?: MovieBoxDirectClient.DEFAULT_REFERER
    } else {
        explicitReferer
    }
    val secondaryRef = if (isHakunaCdn) {
        MovieBoxDirectClient.WHITELISTED_STREAM_REFERERS
            .firstOrNull { !it.equals(primaryRef, ignoreCase = true) }
            ?: "https://movie-box.co/"
    } else {
        explicitReferer
    }
    val isLiveOrAdaptive = stream.format.equals("HLS", ignoreCase = true) ||
        stream.format.equals("DASH", ignoreCase = true) ||
        stream.format.equals("LIVE", ignoreCase = true) ||
        stream.url.contains(".m3u8", ignoreCase = true) ||
        stream.url.contains("/hls/", ignoreCase = true) ||
        stream.url.contains(".mpd", ignoreCase = true) ||
        stream.url.contains("/live/", ignoreCase = true)
    val isProgressiveMp4 = !isLiveOrAdaptive

    return buildList {
        // 1. Chrome TLS 1.2 + HTTP/1.1 + Range: bytes=0- via OkHttp (fastest & avoids Conscrypt TLS 1.3 426)
        add(
            PlaybackProfile(
                name = "Direct HD",
                url = stream.url,
                referer = primaryRef,
                userAgent = ua,
                engine = TransportEngine.OKHTTP_CHROME_H1
            )
        )
        // 2. Android native HttpsURLConnection (DefaultHttpDataSource — separate TLS stack)
        add(
            PlaybackProfile(
                name = "Standard Stream",
                url = stream.url,
                referer = secondaryRef,
                userAgent = ua,
                engine = TransportEngine.NATIVE_HTTP_URL_CONN
            )
        )
        // 3. Global EdgeNext POP failover (SG/US/BD/JP POPs) for hakunaymatata.com streams
        if (isHakunaCdn) {
            add(
                PlaybackProfile(
                    name = "Global CDN",
                    url = stream.url,
                    referer = primaryRef,
                    userAgent = ua,
                    engine = TransportEngine.OKHTTP_EDGE_POP_H1
                )
            )
        }
        // 4. HTTP/2 fallback
        add(
            PlaybackProfile(
                name = "Fast Mirror",
                url = stream.url,
                referer = if (isHakunaCdn) "https://123movienow.cc/" else primaryRef,
                userAgent = ua,
                engine = TransportEngine.OKHTTP_H2
            )
        )
        // 5. Real Chromium Blink HTML5 <video> fallback (genuine Chrome TLS/JA3/HTTP2 + Referer)
        if (isProgressiveMp4) {
            add(
                PlaybackProfile(
                    name = "Web Engine",
                    url = stream.url,
                    referer = primaryRef,
                    userAgent = ua,
                    engine = TransportEngine.CHROMIUM_WEBVIEW
                )
            )
        }
    }
}

/**
 * Prevents ExoPlayer from stalling on HTTP 426/428/429/401/403/404/410 CDN rejections,
 * handing control immediately to our multi-transport failover.
 */
@OptIn(UnstableApi::class)
class CinedorLoadErrorHandlingPolicy : DefaultLoadErrorHandlingPolicy(2) {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val httpCode = findHttpStatusCode(loadErrorInfo.exception)
        if (httpCode in setOf(426, 428, 429, 403, 401, 404, 410)) {
            return C.TIME_UNSET
        }
        return super.getRetryDelayMsFor(loadErrorInfo)
    }
}

@OptIn(UnstableApi::class)
internal fun findHttpStatusCode(throwable: Throwable?): Int? {
    var cause: Throwable? = throwable
    while (cause != null) {
        if (cause is HttpDataSource.InvalidResponseCodeException) {
            return cause.responseCode
        }
        cause = cause.cause
    }
    return null
}

@OptIn(UnstableApi::class)
private fun findFailedRequestUrl(throwable: Throwable?): String? {
    var cause: Throwable? = throwable
    while (cause != null) {
        if (cause is HttpDataSource.HttpDataSourceException) {
            return cause.dataSpec.uri.toString()
        }
        cause = cause.cause
    }
    return null
}

private fun describePlaybackError(error: PlaybackException): Triple<String, String, Int?> {
    val httpCode = findHttpStatusCode(error)
    return when (httpCode) {
        429, 428, 426 -> Triple(
            "CDN Mirror Rejected Link (HTTP $httpCode)",
            "This CDN edge requires a fresh signed link. Tap Refresh Stream or switch quality below.",
            httpCode
        )
        403, 401 -> Triple(
            "Stream Access Restricted (HTTP $httpCode)",
            "This CDN mirror rejected the signed link. Tap Refresh Stream to fetch a fresh mirror.",
            httpCode
        )
        else -> {
            val rootMsg = error.cause?.localizedMessage?.takeIf { it.isNotBlank() }
            val title = if (httpCode != null) "CDN returned HTTP $httpCode" else (error.localizedMessage ?: error.errorCodeName)
            val subtitle = rootMsg ?: "Try switching server/quality below or tap Refresh Stream."
            Triple(title, subtitle, httpCode)
        }
    }
}

private fun buildConfiguredMediaItem(
    activeProfile: PlaybackProfile,
    stream: StreamOption,
    caption: CaptionTrack?
): MediaItem {
    val itemBuilder = MediaItem.Builder().setUri(Uri.parse(activeProfile.url))
    when {
        stream.format.equals("HLS", ignoreCase = true) ||
            activeProfile.url.contains(".m3u8", ignoreCase = true) ||
            activeProfile.url.contains("/hls/", ignoreCase = true) -> {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        stream.format.equals("DASH", ignoreCase = true) ||
            activeProfile.url.contains(".mpd", ignoreCase = true) -> {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
        }
    }
    if (caption != null && caption.url.isNotBlank()) {
        val capUrl = caption.url.trim()
        val isSupportedUri = capUrl.startsWith("http", ignoreCase = true) ||
            capUrl.startsWith("file://", ignoreCase = true) ||
            capUrl.startsWith("content://", ignoreCase = true)
        if (isSupportedUri) {
            val cleanPath = capUrl.substringBefore('?').substringBefore('#')
            val mime = when {
                caption.id.startsWith("bn_auto_") ||
                    cleanPath.endsWith(".vtt", ignoreCase = true) ||
                    capUrl.contains(".vtt", ignoreCase = true) -> MimeTypes.TEXT_VTT
                cleanPath.endsWith(".ass", ignoreCase = true) ||
                    cleanPath.endsWith(".ssa", ignoreCase = true) ||
                    capUrl.contains(".ass", ignoreCase = true) ||
                    capUrl.contains(".ssa", ignoreCase = true) -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(capUrl))
                .setId("cinedor_sub_${caption.id}")
                .setMimeType(mime)
                .setLanguage(caption.language.ifBlank { "bn" })
                .setLabel(caption.label)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT or C.SELECTION_FLAG_FORCED)
                .build()
            itemBuilder.setSubtitleConfigurations(listOf(subtitleConfig))
        }
    }
    return itemBuilder.build()
}

@OptIn(UnstableApi::class)
private fun applyCaptionTrackSelection(
    player: ExoPlayer,
    caption: CaptionTrack?,
    streamDialogueTranslateEnabled: Boolean
) {
    val builder = player.trackSelectionParameters.buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
    when {
        caption != null -> {
            builder
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setPreferredTextLanguage(caption.language.ifBlank { "bn" })
                .setSelectUndeterminedTextLanguage(true)
        }
        streamDialogueTranslateEnabled -> {
            builder
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setPreferredTextLanguage(null)
                .setSelectUndeterminedTextLanguage(true)
        }
        else -> {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        }
    }
    player.trackSelectionParameters = builder.build()
}

@OptIn(UnstableApi::class)
@Composable
fun CinePulseVideoPlayer(
    title: String,
    stream: StreamOption,
    streams: List<StreamOption>,
    caption: CaptionTrack?,
    captions: List<CaptionTrack>,
    initialPositionMs: Long,
    isFullscreen: Boolean,
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSelectStream: (StreamOption) -> Unit,
    onSelectCaption: (CaptionTrack?) -> Unit,
    onOpenAddSubtitle: () -> Unit = {},
    onTranslateCaptionToBangla: (CaptionTrack) -> Unit = {},
    isTranslatingBangla: Boolean = false,
    streamDialogueTranslateEnabled: Boolean = true,
    onToggleStreamDialogueTranslate: () -> Unit = {},
    onTranslateMovieToBangla: () -> Unit = {},
    onProgressUpdate: (positionMs: Long, durationMs: Long, force: Boolean) -> Unit,
    onStreamExhausted: (StreamOption, Int?) -> Boolean = { _, _ -> false },
    onRefreshStream: () -> Unit = {},
    hasNextEpisode: Boolean = false,
    onNextEpisode: () -> Unit = {},
    subtitleScale: Float = 1.0f,
    autoPlayNextEpisode: Boolean = true,
    isInPipMode: Boolean = false,
    onEnterPip: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val latestOnStreamExhausted by rememberUpdatedState(onStreamExhausted)
    val latestOnRefreshStream by rememberUpdatedState(onRefreshStream)
    val latestOnProgressUpdate by rememberUpdatedState(onProgressUpdate)
    val latestOnNextEpisode by rememberUpdatedState(onNextEpisode)
    val latestIsInPipMode by rememberUpdatedState(isInPipMode)
    val latestStreamDialogueTranslateEnabled by rememberUpdatedState(streamDialogueTranslateEnabled)

    val profiles = remember(stream.url, stream.headers) { buildPlaybackProfiles(stream) }

    var profileIndex by remember(stream.url) { mutableIntStateOf(0) }
    var captionBypassed by remember(stream.url, caption?.url) { mutableStateOf(false) }
    var retryNonce by remember(stream.url) { mutableIntStateOf(0) }
    var isBuffering by remember(stream.url, profileIndex, retryNonce) { mutableStateOf(true) }
    var isPlaying by remember(stream.url, profileIndex, retryNonce) { mutableStateOf(true) }
    var isEnded by remember(stream.url, profileIndex, retryNonce) { mutableStateOf(false) }
    var nextEpisodeCountdownSec by remember(stream.url) { mutableIntStateOf(0) }
    var currentPositionMs by remember(stream.url) { mutableLongStateOf(initialPositionMs.coerceAtLeast(0L)) }
    var bufferedPositionMs by remember(stream.url) { mutableLongStateOf(0L) }
    var durationMs by remember(stream.url) { mutableLongStateOf(0L) }
    var playbackError by remember(stream.url, profileIndex, retryNonce) {
        mutableStateOf<Triple<String, String, Int?>?>(null)
    }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isTempBoosted by remember(stream.url) { mutableStateOf(false) }
    var resizeOption by remember { mutableStateOf(VideoResizeOption.FIT) }
    var sleepTimerMinutes by remember { mutableIntStateOf(0) }
    var sleepRemainingSec by remember { mutableIntStateOf(0) }
    var preservedPositionMs by remember(stream.url) { mutableLongStateOf(initialPositionMs.coerceAtLeast(0L)) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var liveStreamCueRaw by remember(stream.url) { mutableStateOf("") }
    var liveStreamCueBangla by remember(stream.url) { mutableStateOf("") }

    val speeds = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f) }
    val activeProfile = profiles[profileIndex.coerceIn(0, profiles.lastIndex)]
    val isWebViewMode = activeProfile.engine == TransportEngine.CHROMIUM_WEBVIEW
    val isYouTubeMode = activeProfile.engine == TransportEngine.YOUTUBE_EMBED
    val effectiveCaption = if (captionBypassed) null else caption
    val latestEffectiveCaption by rememberUpdatedState(effectiveCaption)
    val liveCueOverlayActive = streamDialogueTranslateEnabled &&
        (effectiveCaption == null || !BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(effectiveCaption))

    val exoPlayer = remember(stream.url, profileIndex, retryNonce, isWebViewMode, isYouTubeMode) {
        if (isWebViewMode || isYouTubeMode) {
            null
        } else {
            val isHakunaUrl = activeProfile.url.contains(".hakunaymatata.com", ignoreCase = true) ||
                activeProfile.url.contains(".aoneroom.com", ignoreCase = true)
            val requestHeaders = LinkedHashMap<String, String>().apply {
                if (isHakunaUrl) {
                    putAll(MovieBoxDirectClient.CHROME_VIDEO_HEADERS)
                }
                if (!activeProfile.referer.isNullOrBlank()) {
                    put("Referer", activeProfile.referer)
                }
                if (activeProfile.url.startsWith(CinePulseApiClient.BASE_URL, ignoreCase = true)) {
                    val activeKey = CinePulseApiClient.currentActiveApiKey
                    if (activeKey.isNotBlank()) {
                        put("x-api-key", activeKey)
                    }
                }
                stream.headers.forEach { (k, v) ->
                    val skipOrigin = isHakunaUrl && k.equals("Origin", ignoreCase = true)
                    if (!k.equals("User-Agent", ignoreCase = true) &&
                        !k.equals("Referer", ignoreCase = true) &&
                        !skipOrigin &&
                        v.isNotBlank()
                    ) {
                        put(k, v)
                    }
                }
            }

            // Wrap HTTP factories in DefaultDataSource.Factory so local file:// and content:// .vtt subtitles
            // always load alongside https:// video streams!
            val dataSourceFactory: DataSource.Factory = when (activeProfile.engine) {
                TransportEngine.LOCAL_FILE -> {
                    DefaultDataSource.Factory(context)
                }
                TransportEngine.NATIVE_HTTP_URL_CONN -> {
                    val httpFactory = DefaultHttpDataSource.Factory()
                        .setUserAgent(activeProfile.userAgent)
                        .setDefaultRequestProperties(requestHeaders)
                        .setAllowCrossProtocolRedirects(true)
                        .setConnectTimeoutMs(8_000)
                        .setReadTimeoutMs(18_000)
                    DefaultDataSource.Factory(context, httpFactory)
                }
                TransportEngine.OKHTTP_EDGE_POP_H1 -> {
                    val httpFactory = OkHttpDataSource.Factory(edgePopMediaOkHttpClient)
                        .setUserAgent(activeProfile.userAgent)
                        .setDefaultRequestProperties(requestHeaders)
                    DefaultDataSource.Factory(context, httpFactory)
                }
                TransportEngine.OKHTTP_H2 -> {
                    val httpFactory = OkHttpDataSource.Factory(h2MediaOkHttpClient)
                        .setUserAgent(activeProfile.userAgent)
                        .setDefaultRequestProperties(requestHeaders)
                    DefaultDataSource.Factory(context, httpFactory)
                }
                else -> {
                    val httpFactory = OkHttpDataSource.Factory(sharedMediaOkHttpClient)
                        .setUserAgent(activeProfile.userAgent)
                        .setDefaultRequestProperties(requestHeaders)
                    DefaultDataSource.Factory(context, httpFactory)
                }
            }

            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(CinedorLoadErrorHandlingPolicy())
            val fastLoadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    15_000,
                    50_000,
                    500,
                    1_200
                )
                .build()

            ExoPlayer.Builder(context)
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(fastLoadControl)
                .build()
                .apply {
                    applyCaptionTrackSelection(this, effectiveCaption, streamDialogueTranslateEnabled)
                    setMediaItem(buildConfiguredMediaItem(activeProfile, stream, effectiveCaption))
                    val seekTarget = preservedPositionMs
                    if (seekTarget > 0L) {
                        seekTo(seekTarget)
                    }
                    playbackParameters = PlaybackParameters(playbackSpeed)
                    playWhenReady = true
                    prepare()
                }
        }
    }

    // In-place caption switching without tearing down ExoPlayer
    var initialCaptionBound by remember(exoPlayer) { mutableStateOf(false) }
    LaunchedEffect(exoPlayer, effectiveCaption?.url, effectiveCaption?.id) {
        val player = exoPlayer ?: return@LaunchedEffect
        applyCaptionTrackSelection(player, effectiveCaption, latestStreamDialogueTranslateEnabled)
        if (!initialCaptionBound) {
            initialCaptionBound = true
            return@LaunchedEffect
        }
        val resumeAt = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        player.setMediaItem(buildConfiguredMediaItem(activeProfile, stream, effectiveCaption), resumeAt)
        player.playWhenReady = wasPlaying
        player.prepare()
    }

    LaunchedEffect(exoPlayer, streamDialogueTranslateEnabled, effectiveCaption?.id) {
        val player = exoPlayer ?: return@LaunchedEffect
        applyCaptionTrackSelection(player, effectiveCaption, streamDialogueTranslateEnabled)
        if (!liveCueOverlayActive) {
            liveStreamCueRaw = ""
            liveStreamCueBangla = ""
        }
    }

    // Clear temporary 2x hold boost if playback error interrupts gesture
    LaunchedEffect(playbackError) {
        if (playbackError != null && isTempBoosted) {
            isTempBoosted = false
            exoPlayer?.playbackParameters = PlaybackParameters(playbackSpeed)
        }
    }

    // Auto-Play Next Episode countdown when current episode ends
    LaunchedEffect(isEnded, hasNextEpisode, autoPlayNextEpisode) {
        if (isEnded && hasNextEpisode && autoPlayNextEpisode) {
            for (sec in 5 downTo 1) {
                nextEpisodeCountdownSec = sec
                delay(1000L)
            }
            nextEpisodeCountdownSec = 0
            latestOnNextEpisode()
        } else {
            nextEpisodeCountdownSec = 0
        }
    }

    DisposableEffect(exoPlayer) {
        if (exoPlayer == null) {
            return@DisposableEffect onDispose { }
        }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                isEnded = state == Player.STATE_ENDED
                if (state == Player.STATE_READY) {
                    playbackError = null
                    val dur = exoPlayer.duration
                    if (dur > 0L) durationMs = dur
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                val activeCap = latestEffectiveCaption ?: return
                val expectedId = "cinedor_sub_${activeCap.id}"
                for (group in tracks.groups) {
                    if (group.type != C.TRACK_TYPE_TEXT) continue
                    for (idx in 0 until group.length) {
                        val fmt = group.getTrackFormat(idx)
                        val isTargetExternal = fmt.id?.contains(expectedId) == true ||
                            (fmt.label == activeCap.label && fmt.language == activeCap.language.ifBlank { "bn" })
                        if (isTargetExternal) {
                            if (!group.isTrackSelected(idx)) {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, idx))
                                    .build()
                            }
                            return
                        }
                    }
                }
            }

            override fun onCues(cueGroup: CueGroup) {
                val activeCap = latestEffectiveCaption
                val shouldLiveTranslate = latestStreamDialogueTranslateEnabled &&
                    (activeCap == null || !BanglaSubtitleEngine.isVerifiedAutoBanglaTrack(activeCap))
                if (!shouldLiveTranslate) return

                val joined = cueGroup.cues
                    .mapNotNull { it.text?.toString()?.trim() }
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
                if (joined.isBlank()) {
                    liveStreamCueRaw = ""
                    liveStreamCueBangla = ""
                    return
                }
                if (BanglaSubtitleEngine.hasBengaliScript(joined)) {
                    liveStreamCueRaw = ""
                    liveStreamCueBangla = joined
                    return
                }
                liveStreamCueRaw = joined
                scope.launch {
                    val translated = BanglaSubtitleEngine.translateTextToBengali(joined)
                    if (liveStreamCueRaw == joined && translated.isNotBlank()) {
                        liveStreamCueBangla = translated
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val httpCode = findHttpStatusCode(error)
                val failedUrl = findFailedRequestUrl(error)
                val detailed = describePlaybackError(error)
                Log.w(PLAYER_TAG, "Playback error on ${activeProfile.name} (${stream.url}): HTTP=$httpCode ${detailed.first}")

                val currentCap = latestEffectiveCaption
                val failedOnCaption = currentCap != null &&
                    !failedUrl.isNullOrBlank() &&
                    failedUrl.equals(currentCap.url, ignoreCase = true)
                if (currentCap != null && !captionBypassed && failedOnCaption) {
                    captionBypassed = true
                    return
                }

                if ((httpCode == null || httpCode in setOf(426, 428, 429, 403, 401, 502, 503)) &&
                    profileIndex < profiles.lastIndex
                ) {
                    profileIndex += 1
                    return
                }

                if (latestOnStreamExhausted(stream, httpCode)) {
                    return
                }

                isBuffering = false
                isPlaying = false
                playbackError = detailed
            }
        }
        exoPlayer.addListener(listener)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !latestIsInPipMode) {
                val pos = exoPlayer.currentPosition
                val dur = exoPlayer.duration
                if (dur > 0L && pos > 0L) {
                    latestOnProgressUpdate(pos, dur, true)
                }
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            val pos = exoPlayer.currentPosition
            val dur = exoPlayer.duration
            if (pos > 0L) {
                preservedPositionMs = pos
            }
            if (dur > 0L && pos > 0L) {
                latestOnProgressUpdate(pos, dur, true)
            }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        if (exoPlayer == null) return@LaunchedEffect
        var lastSavedAtMs = System.currentTimeMillis()
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val buf = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            currentPositionMs = pos
            bufferedPositionMs = buf
            if (dur > 0L) durationMs = dur
            if (pos > 0L) preservedPositionMs = pos

            val now = System.currentTimeMillis()
            if (exoPlayer.isPlaying && dur > 0L && now - lastSavedAtMs >= 8_000L) {
                lastSavedAtMs = now
                latestOnProgressUpdate(pos, dur, false)
            }
            delay(250)
        }
    }

    // Independent Sleep Timer (survives caption/quality switches)
    val latestExoPlayer by rememberUpdatedState(exoPlayer)
    val latestWebView by rememberUpdatedState(webViewRef)
    LaunchedEffect(sleepTimerMinutes) {
        if (sleepTimerMinutes <= 0) {
            sleepRemainingSec = 0
            return@LaunchedEffect
        }
        sleepRemainingSec = sleepTimerMinutes * 60
        while (sleepRemainingSec > 0) {
            delay(1000L)
            if (isPlaying) {
                sleepRemainingSec = (sleepRemainingSec - 1).coerceAtLeast(0)
            }
        }
        latestExoPlayer?.pause()
        latestWebView?.evaluateJavascript("var v=document.getElementById('v');if(v){v.pause();}", null)
        sleepTimerMinutes = 0
    }

    Box(
        modifier = modifier
            .background(Color.Black)
    ) {
        if (isYouTubeMode) {
            YouTubeEmbedPlayerView(
                embedUrl = activeProfile.url,
                onReady = {
                    isPlaying = true
                    isBuffering = false
                    playbackError = null
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (isWebViewMode) {
            ChromiumFallbackVideoView(
                streamUrl = activeProfile.url,
                referer = activeProfile.referer ?: MovieBoxDirectClient.DEFAULT_REFERER,
                initialPositionMs = preservedPositionMs,
                playbackSpeed = playbackSpeed,
                onWebViewReady = { webViewRef = it },
                onPlaying = {
                    isPlaying = true
                    isBuffering = false
                    playbackError = null
                },
                onBuffering = { buffering ->
                    isBuffering = buffering
                },
                onProgress = { posMs, durMs ->
                    currentPositionMs = posMs
                    if (durMs > 0L) durationMs = durMs
                    if (posMs > 0L) preservedPositionMs = posMs
                    if (durMs > 0L && posMs > 0L) latestOnProgressUpdate(posMs, durMs, false)
                },
                onError = { errDetail ->
                    Log.w(PLAYER_TAG, "Chromium fallback player failed on ${stream.url}: $errDetail | lastDiag=$lastCdnErrorDiagnostic")
                    val isCdn426 = lastCdnErrorDiagnostic.contains("HTTP 426", ignoreCase = true)
                    val code = if (isCdn426) 426 else null
                    if (!latestOnStreamExhausted(stream, code)) {
                        isBuffering = false
                        val diagLine = lastCdnErrorDiagnostic.ifBlank { "Player error: $errDetail" }
                        playbackError = if (isCdn426) {
                            Triple(
                                "CDN Mirror Rejected Link (HTTP 426)",
                                "This video mirror rejected the current link. Tap Refresh Stream or switch quality/server below.\n$diagLine",
                                426
                            )
                        } else {
                            Triple(
                                "Stream Unavailable or Unsupported",
                                "This link could not be played right now. Tap Refresh Stream or pick another channel/quality.\n$diagLine",
                                403
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (exoPlayer != null) {
            val targetResizeMode = when (resizeOption) {
                VideoResizeOption.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                VideoResizeOption.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                VideoResizeOption.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            }
            val banglaCaptionStyle = remember {
                CaptionStyleCompat(
                    android.graphics.Color.WHITE,
                    0xE0090C12.toInt(),
                    android.graphics.Color.TRANSPARENT,
                    CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                    android.graphics.Color.BLACK,
                    Typeface.DEFAULT_BOLD
                )
            }
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.cinedor_player_view, null, false) as PlayerView).apply {
                        player = exoPlayer
                        keepScreenOn = true
                        useController = false
                        isClickable = false
                        isFocusable = false
                        resizeMode = targetResizeMode
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        subtitleView?.apply {
                            setApplyEmbeddedStyles(false)
                            setApplyEmbeddedFontSizes(false)
                            setStyle(banglaCaptionStyle)
                            setBottomPaddingFraction(0.08f)
                            setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subtitleScale)
                            visibility = if (liveCueOverlayActive) View.GONE else View.VISIBLE
                        }
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    if (view.player != exoPlayer) {
                        view.player = exoPlayer
                    }
                    view.keepScreenOn = playbackError == null
                    view.useController = false
                    if (view.resizeMode != targetResizeMode) {
                        view.resizeMode = targetResizeMode
                    }
                    view.subtitleView?.apply {
                        setApplyEmbeddedStyles(false)
                        setApplyEmbeddedFontSizes(false)
                        setStyle(banglaCaptionStyle)
                        setBottomPaddingFraction(0.08f)
                        setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subtitleScale)
                        visibility = if (liveCueOverlayActive) View.GONE else View.VISIBLE
                    }
                },
                onRelease = { view ->
                    view.player = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isBuffering && playbackError == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    color = CinemaCoral,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(38.dp)
                )
                if (profileIndex > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Connecting via ${activeProfile.name} (${profileIndex + 1}/${profiles.size})…",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }
        }

        val err = playbackError
        if (err != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.84f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBackground.copy(alpha = 0.95f),
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = err.first,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = err.second,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val needsFreshLink = err.third in setOf(429, 428, 426, 403, 401)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            onClick = {
                                if (needsFreshLink) {
                                    latestOnRefreshStream()
                                } else {
                                    profileIndex = 0
                                    captionBypassed = false
                                    retryNonce += 1
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(Brush.horizontalGradient(CinemaGradientColors))
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = if (needsFreshLink) "Refresh stream" else "Retry playback",
                                    tint = ObsidianBackground,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (needsFreshLink) "Refresh Stream" else "Retry",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ObsidianBackground
                                )
                            }
                        }
                    }
                }
            }
        }

        // Smart Cinema Controls Overlay (hidden automatically in Picture-in-Picture mode)
        if (!isWebViewMode && !isYouTubeMode && playbackError == null && exoPlayer != null && !isInPipMode) {
            CinedorPlayerControlsOverlay(
                title = title,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                currentPositionMs = currentPositionMs,
                bufferedPositionMs = bufferedPositionMs,
                durationMs = durationMs,
                isFullscreen = isFullscreen,
                playbackSpeed = playbackSpeed,
                resizeOption = resizeOption,
                sleepTimerMinutes = sleepTimerMinutes,
                sleepRemainingSec = sleepRemainingSec,
                hasNextEpisode = hasNextEpisode,
                streams = streams,
                selectedStream = stream,
                captions = captions,
                selectedCaption = effectiveCaption,
                onBack = onBack,
                onTogglePlayPause = {
                    if (exoPlayer.playbackState == Player.STATE_ENDED) {
                        isEnded = false
                        exoPlayer.seekTo(0L)
                        exoPlayer.play()
                    } else if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                    } else {
                        exoPlayer.play()
                    }
                },
                onSeekTo = { targetMs ->
                    val clamped = if (durationMs > 0L) targetMs.coerceIn(0L, durationMs) else targetMs.coerceAtLeast(0L)
                    exoPlayer.seekTo(clamped)
                    currentPositionMs = clamped
                },
                onSeekBy = { deltaMs ->
                    val target = (exoPlayer.currentPosition + deltaMs).coerceAtLeast(0L)
                    val clamped = if (durationMs > 0L) target.coerceAtMost(durationMs) else target
                    exoPlayer.seekTo(clamped)
                    currentPositionMs = clamped
                },
                onSelectSpeed = { newSpeed ->
                    playbackSpeed = newSpeed
                    if (!isTempBoosted) {
                        exoPlayer.playbackParameters = PlaybackParameters(newSpeed)
                    }
                },
                onTempSpeedBoost = { active ->
                    isTempBoosted = active
                    val targetSpeed = if (active) 2.0f else playbackSpeed
                    exoPlayer.playbackParameters = PlaybackParameters(targetSpeed)
                },
                onSelectResize = { mode ->
                    resizeOption = mode
                },
                onSelectSleepTimer = { mins ->
                    sleepTimerMinutes = mins
                    sleepRemainingSec = mins * 60
                },
                onNextEpisode = onNextEpisode,
                onToggleFullscreen = onToggleFullscreen,
                onSelectStream = onSelectStream,
                onSelectCaption = { track ->
                    captionBypassed = false
                    onSelectCaption(track)
                },
                onOpenAddSubtitle = onOpenAddSubtitle,
                onTranslateCaptionToBangla = onTranslateCaptionToBangla,
                isTranslatingBangla = isTranslatingBangla,
                streamDialogueTranslateEnabled = streamDialogueTranslateEnabled,
                onToggleStreamDialogueTranslate = onToggleStreamDialogueTranslate,
                onTranslateMovieToBangla = onTranslateMovieToBangla,
                onEnterPip = onEnterPip,
                modifier = Modifier.fillMaxSize()
            )
        } else if (isYouTubeMode && !isInPipMode) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.50f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = if (isFullscreen) "Exit fullscreen" else "Back",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = if (isFullscreen) CinedorIcons.FullscreenExit else CinedorIcons.Fullscreen,
                    contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else if (isWebViewMode && playbackError == null && !isInPipMode) {
            // Minimal unobtrusive back + speed + fullscreen bar when Chromium HTML5 fallback is active
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = if (isFullscreen) "Exit fullscreen" else "Back",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                    onClick = {
                        val nextIdx = (speeds.indexOf(playbackSpeed) + 1) % speeds.size
                        playbackSpeed = speeds[nextIdx]
                        webViewRef?.evaluateJavascript(
                            "var v=document.getElementById('v');if(v){v.playbackRate=$playbackSpeed;}",
                            null
                        )
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = CinedorIcons.Speed,
                            contentDescription = "Playback speed",
                            tint = TextPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${playbackSpeed}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = if (isFullscreen) CinedorIcons.FullscreenExit else CinedorIcons.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else if (playbackError != null) {
            // Ensure user can always exit cleanly when an error overlay is shown
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = if (isFullscreen) "Exit fullscreen" else "Back",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (nextEpisodeCountdownSec > 0 && !isInPipMode && playbackError == null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = if (isFullscreen) 64.dp else 54.dp)
                    .clip(CircleShape)
                    .background(GlassPillSurface)
                    .border(0.9.dp, CinemaCoral.copy(alpha = 0.75f), CircleShape)
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Next episode in ${nextEpisodeCountdownSec}s",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(CinemaGradientColors))
                        .clickable {
                            isEnded = false
                            nextEpisodeCountdownSec = 0
                            latestOnNextEpisode()
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Play Now",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianBackground
                    )
                }
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            isEnded = false
                            nextEpisodeCountdownSec = 0
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

            if (!isInPipMode && playbackError == null && liveCueOverlayActive) {
                MovieDialogueBanglaOverlay(
                    banglaText = liveStreamCueBangla,
                    sourceText = liveStreamCueRaw,
                    isFullscreen = isFullscreen,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = if (isFullscreen) 56.dp else 44.dp)
                )
            }
        }
    }

/**
 * Genuine Chromium Blink HTML5 <video> fallback player.
 * Used automatically when CDN WAFs (such as EdgeNext HTTP 426) reject non-browser TLS/JA3 stacks:
 * loading with baseUrl="https://moviebox01.com/" lets Android System WebView (real Chrome) send
 * authentic Chrome BoringSSL TLS/JA3, HTTP/2 frames, Referer, Sec-Fetch-Dest: video, and Range headers.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ChromiumFallbackVideoView(
    streamUrl: String,
    referer: String,
    initialPositionMs: Long,
    playbackSpeed: Float,
    onWebViewReady: (WebView?) -> Unit,
    onPlaying: () -> Unit,
    onBuffering: (Boolean) -> Unit,
    onProgress: (Long, Long) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val latestOnPlaying by rememberUpdatedState(onPlaying)
    val latestOnBuffering by rememberUpdatedState(onBuffering)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnError by rememberUpdatedState(onError)

    val holderRef = remember { arrayOfNulls<WebView>(1) }

    val safeBaseUrl = remember(referer) {
        val trimmed = referer.trim()
        if (trimmed.startsWith("https://")) trimmed else MovieBoxDirectClient.DEFAULT_REFERER
    }

    val htmlContent = remember(streamUrl, initialPositionMs, playbackSpeed) {
        val quotedUrl = JSONObject.quote(streamUrl)
        val startSeconds = (initialPositionMs / 1000.0).coerceAtLeast(0.0)
        """
        <!doctype html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
          <meta name="referrer" content="unsafe-url"/>
          <style>
            html,body{margin:0;padding:0;width:100%;height:100%;background:#000;overflow:hidden;display:flex;align-items:center;justify-content:center;}
            video{width:100%;height:100%;object-fit:contain;background:#000;}
          </style>
        </head>
        <body>
          <video id="v" controls autoplay playsinline preload="auto" controlsList="nodownload" referrerpolicy="unsafe-url"></video>
          <script>
            (function(){
              var v = document.getElementById('v');
              var started = false;
              var lastSent = 0;
              v.src = $quotedUrl;
              v.playbackRate = $playbackSpeed;
              v.addEventListener('loadedmetadata', function(){
                if ($startSeconds > 1 && v.duration > $startSeconds) {
                  try { v.currentTime = $startSeconds; } catch(e){}
                }
                v.play().catch(function(){});
              });
              v.addEventListener('playing', function(){
                started = true;
                if (window.CinedorBridge) CinedorBridge.onPlaying();
              });
              v.addEventListener('canplay', function(){
                if (window.CinedorBridge) CinedorBridge.onBuffering(false);
              });
              v.addEventListener('waiting', function(){
                if (window.CinedorBridge) CinedorBridge.onBuffering(true);
              });
              v.addEventListener('timeupdate', function(){
                var now = Date.now();
                if (now - lastSent > 8000 && v.duration > 0) {
                  lastSent = now;
                  if (window.CinedorBridge) CinedorBridge.onProgress(Math.floor(v.currentTime*1000), Math.floor(v.duration*1000));
                }
              });
              v.addEventListener('error', function(){
                var code = v.error ? v.error.code : 0;
                if (window.CinedorBridge) CinedorBridge.onError('media_err_' + code);
              });
              v.play().catch(function(){});
              setTimeout(function(){
                if (!started && v.readyState < 2 && window.CinedorBridge) {
                  CinedorBridge.onBuffering(false);
                }
              }, 12000);
            })();
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = holderRef[0] ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    wv.evaluateJavascript("var v=document.getElementById('v');if(v){v.pause();}", null)
                    wv.onPause()
                }
                Lifecycle.Event.ON_RESUME -> wv.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                keepScreenOn = true
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    allowFileAccess = false
                    allowContentAccess = false
                    userAgentString = MovieBoxDirectClient.CHROME_USER_AGENT
                }
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onPlaying() {
                            mainHandler.post { latestOnPlaying() }
                        }

                        @JavascriptInterface
                        fun onBuffering(buffering: Boolean) {
                            mainHandler.post { latestOnBuffering(buffering) }
                        }

                        @JavascriptInterface
                        fun onProgress(posMs: Long, durMs: Long) {
                            mainHandler.post { latestOnProgress(posMs, durMs) }
                        }

                        @JavascriptInterface
                        fun onError(detail: String) {
                            mainHandler.post { latestOnError(detail) }
                        }
                    },
                    "CinedorBridge"
                )
                tag = streamUrl
                loadDataWithBaseURL(safeBaseUrl, htmlContent, "text/html", "utf-8", null)
                holderRef[0] = this
                onWebViewReady(this)
            }
        },
        update = { wv ->
            holderRef[0] = wv
            if (wv.tag != streamUrl) {
                wv.tag = streamUrl
                wv.loadDataWithBaseURL(safeBaseUrl, htmlContent, "text/html", "utf-8", null)
            }
        },
        onRelease = { wv ->
            onWebViewReady(null)
            holderRef[0] = null
            wv.stopLoading()
            wv.removeJavascriptInterface("CinedorBridge")
            wv.loadUrl("about:blank")
            wv.destroy()
        },
        modifier = modifier
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeEmbedPlayerView(
    embedUrl: String,
    onReady: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val holderRef = remember { arrayOfNulls<WebView>(1) }
    val latestOnReady by rememberUpdatedState(onReady)

    val htmlPage = remember(embedUrl) {
        val quotedUrl = JSONObject.quote(embedUrl)
        """
        <!doctype html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
          <style>
            html,body{margin:0;padding:0;width:100%;height:100%;background:#000;overflow:hidden;}
            iframe{width:100%;height:100%;border:0;display:block;background:#000;}
          </style>
        </head>
        <body>
          <iframe id="yt"
            allow="autoplay; accelerometer; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
            allowfullscreen
            referrerpolicy="strict-origin-when-cross-origin"></iframe>
          <script>
            document.getElementById('yt').src = $quotedUrl;
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = holderRef[0] ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> wv.onPause()
                Lifecycle.Event.ON_RESUME -> wv.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                keepScreenOn = true
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    userAgentString = MovieBoxDirectClient.CHROME_USER_AGENT
                }
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        latestOnReady()
                    }

                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val target = request?.url ?: return false
                        val urlStr = target.toString()
                        if (urlStr.contains("youtube.com/embed/") || urlStr.contains("youtube-nocookie.com/embed/")) {
                            return false
                        }
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, target))
                        }
                        return true
                    }
                }
                tag = embedUrl
                loadDataWithBaseURL("https://www.youtube.com/", htmlPage, "text/html", "utf-8", null)
                holderRef[0] = this
            }
        },
        update = { wv ->
            holderRef[0] = wv
            if (wv.tag != embedUrl) {
                wv.tag = embedUrl
                wv.loadDataWithBaseURL("https://www.youtube.com/", htmlPage, "text/html", "utf-8", null)
            }
        },
        onRelease = { wv ->
            holderRef[0] = null
            wv.stopLoading()
            wv.loadUrl("about:blank")
            wv.destroy()
        },
        modifier = modifier
    )
}
