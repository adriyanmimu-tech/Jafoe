package com.example.data.remote

import android.util.Log
import com.example.data.model.MediaCategoryType
import com.example.data.model.MediaDetail
import com.example.data.model.MediaItem
import com.example.data.model.StreamOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Fetches all YouTube videos (Bangla Natok, Bangla & Hindi Songs, and arbitrary live YouTube searches)
 * without requiring an API key:
 * - Uses public YouTube web search (`ytInitialData` `videoRenderer` items) for full YouTube coverage
 * - Combines official YouTube channel Atom RSS feeds as fast warm fallback/supplement
 * - Resolves pasted YouTube URLs via official YouTube oEmbed
 */
class YouTubeFeedClient {

    companion object {
        private const val TAG = "YouTubeFeedClient"
        private const val FEED_CACHE_TTL_MS = 5 * 60 * 1000L
        private const val SEARCH_CACHE_TTL_MS = 3 * 60 * 1000L

        private data class ChannelSpec(
            val id: String,
            val name: String,
            val isMusic: Boolean
        )

        private val NATOK_CHANNELS = listOf(
            ChannelSpec("UCdDFNL70nlMisJUYHjJF-YA", "Cinema Wala", isMusic = false),
            ChannelSpec("UCsjSRfeVFmJcps2Bki1dRCw", "NTV Natok", isMusic = false)
        )

        private val MUSIC_CHANNELS = listOf(
            ChannelSpec("UCEm3_CDVtH0uMtT5lrM5nTQ", "G Series Music", isMusic = true),
            ChannelSpec("UCSPE4hCJb9_V5aiTfdL2bRQ", "Sangeeta Music", isMusic = true),
            ChannelSpec("UC2GXNqco-k7fwg2SMM6SAzQ", "SVF Music", isMusic = true),
            ChannelSpec("UChz5aEi3dfrDVC8-YJsMUDA", "T-Series", isMusic = true)
        )

        fun extractVideoId(rawInput: String): String? {
            val trimmed = rawInput.trim()
            if (trimmed.isBlank()) return null
            val patterns = listOf(
                Regex("""(?:youtu\.be/|youtube\.com/(?:watch\?.*?v=|embed/|shorts/|live/))([A-Za-z0-9_-]{11})"""),
                Regex("""^([A-Za-z0-9_-]{11})$""")
            )
            for (pat in patterns) {
                val m = pat.find(trimmed)
                if (m != null) return m.groupValues[1]
            }
            return null
        }

        fun extractRawVideoIdFromMedia(item: MediaItem): String {
            return extractVideoId(item.detailPath)
                ?: extractVideoId(item.id.removePrefix("yt_"))
                ?: item.id.removePrefix("yt_")
        }
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private data class CachedSearch(val items: List<MediaItem>, val expiresAtMs: Long)

    private val searchCache = ConcurrentHashMap<String, CachedSearch>()

    @Volatile
    private var cachedNatoks: List<MediaItem> = emptyList()

    @Volatile
    private var cachedMusic: List<MediaItem> = emptyList()

    @Volatile
    private var cacheExpiresAtMs: Long = 0L

    /**
     * Fetches comprehensive Bangla Natok & Music catalogs across ALL YouTube channels/creators
     * (live YouTube search + verified channel RSS feeds).
     */
    suspend fun fetchFeeds(forceRefresh: Boolean = false): Pair<List<MediaItem>, List<MediaItem>> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (!forceRefresh && now < cacheExpiresAtMs && (cachedNatoks.isNotEmpty() || cachedMusic.isNotEmpty())) {
                return@withContext cachedNatoks to cachedMusic
            }

            coroutineScope {
                val natokSearchLatestDef = async {
                    searchYouTubeInternal("bangla new natok 2026 full", isMusicHint = false, badgeOverride = "Natok")
                }
                val natokSearchHitDef = async {
                    searchYouTubeInternal("popular bangla natok full drama", isMusicHint = false, badgeOverride = "Natok")
                }
                val musicBanglaDef = async {
                    searchYouTubeInternal("bangla new song 2026 official", isMusicHint = true, badgeOverride = "Song")
                }
                val musicHindiDef = async {
                    searchYouTubeInternal("hindi new hit song 2026 official", isMusicHint = true, badgeOverride = "Song")
                }
                val rssNatokJobs = NATOK_CHANNELS.map { ch -> async { fetchChannelEntries(ch) } }
                val rssMusicJobs = MUSIC_CHANNELS.map { ch -> async { fetchChannelEntries(ch) } }

                val natokSearchLatest = natokSearchLatestDef.await()
                val natokSearchHit = natokSearchHitDef.await()
                val rssNatoks = interleaveLists(rssNatokJobs.awaitAll())

                val musicBangla = musicBanglaDef.await()
                val musicHindi = musicHindiDef.await()
                val rssMusic = interleaveLists(rssMusicJobs.awaitAll())

                val natoks = interleaveLists(listOf(natokSearchLatest, rssNatoks, natokSearchHit))
                    .distinctBy { it.id }
                val music = interleaveLists(listOf(musicBangla, rssMusic, musicHindi))
                    .distinctBy { it.id }

                if (natoks.isNotEmpty() || music.isNotEmpty()) {
                    cachedNatoks = natoks
                    cachedMusic = music
                    cacheExpiresAtMs = System.currentTimeMillis() + FEED_CACHE_TTL_MS
                }
                natoks to music
            }
        }

    /**
     * Live full-YouTube search for ANY keyword (Bangla Natok, actors, songs, full movies, clips, etc.)
     * returning playable YouTube MediaItems without requiring any API key.
     */
    suspend fun searchYouTube(
        query: String,
        maxResults: Int = 18
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()

        val cacheKey = clean.lowercase()
        val cached = searchCache[cacheKey]
        if (cached != null && System.currentTimeMillis() < cached.expiresAtMs) {
            return@withContext cached.items.take(maxResults)
        }

        val lower = clean.lowercase()
        val isMusicQuery = "song" in lower || "music" in lower || "gan" in lower || "gaan" in lower || "audio" in lower
        val isNatokQuery = "natok" in lower || "drama" in lower || "telefilm" in lower

        val liveResults = searchYouTubeInternal(
            query = clean,
            isMusicHint = isMusicQuery,
            badgeOverride = when {
                isNatokQuery -> "Natok"
                isMusicQuery -> "Song"
                else -> "YouTube"
            }
        )

        val finalList = if (liveResults.isNotEmpty()) {
            liveResults
        } else {
            searchLoadedFeedsLocal(clean)
        }

        if (finalList.isNotEmpty()) {
            searchCache[cacheKey] = CachedSearch(finalList, System.currentTimeMillis() + SEARCH_CACHE_TTL_MS)
        }
        finalList.take(maxResults)
    }

    private fun searchLoadedFeedsLocal(query: String): List<MediaItem> {
        val clean = query.trim().lowercase()
        val tokens = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        return (cachedNatoks + cachedMusic)
            .filter { item ->
                val haystack = "${item.title} ${item.country} ${item.languageBadge}".lowercase()
                haystack.contains(clean) || (tokens.size > 1 && tokens.all { haystack.contains(it) })
            }
            .distinctBy { it.id }
    }

    suspend fun resolveDirectYouTubeUrl(rawUrl: String): MediaItem? = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(rawUrl) ?: return@withContext null
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val oembedUrl = "https://www.youtube.com/oembed?url=${URLEncoder.encode(watchUrl, "UTF-8")}&format=json"

        var title = "YouTube Video ($videoId)"
        var author = "YouTube"

        runCatching {
            val req = Request.Builder()
                .url(oembedUrl)
                .header("User-Agent", MovieBoxDirectClient.CHROME_USER_AGENT)
                .build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val obj = JSONObject(res.body?.string().orEmpty())
                    title = obj.optString("title").ifBlank { title }
                    author = obj.optString("author_name").ifBlank { author }
                }
            }
        }

        MediaItem(
            id = "yt_$videoId",
            title = title,
            posterUrl = "https://i.ytimg.com/vi/$videoId/mqdefault.jpg",
            backdropUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            mediaType = MediaCategoryType.MOVIE,
            source = "youtube",
            languageBadge = "YouTube",
            qualityBadge = "YT",
            genres = listOf("YouTube"),
            country = author,
            detailPath = "https://www.youtube.com/embed/$videoId"
        )
    }

    fun buildDetail(item: MediaItem): MediaDetail {
        val videoId = extractRawVideoIdFromMedia(item)
        val normalizedItem = item.copy(
            source = "youtube",
            detailPath = item.detailPath.ifBlank { "https://www.youtube.com/embed/$videoId" }
        )
        val streams = buildStreams(normalizedItem)
        val synopsisText = item.description.ifBlank {
            buildString {
                if (item.country.isNotBlank()) append("Channel: ${item.country} • ")
                append("Official YouTube online stream on CineNova.")
            }
        }
        return MediaDetail(
            item = normalizedItem,
            synopsis = synopsisText,
            streams = streams,
            resourceTitle = if (item.country.isNotBlank()) "${item.title} • ${item.country}" else item.title
        )
    }

    fun buildStreams(item: MediaItem): List<StreamOption> {
        val videoId = extractRawVideoIdFromMedia(item)
        if (videoId.isBlank()) return emptyList()
        val embedUrl = "https://www.youtube.com/embed/$videoId?autoplay=1&playsinline=1&rel=0&modestbranding=1&fs=1"
        return listOf(
            StreamOption(
                id = "yt_stream_$videoId",
                label = "YouTube Player • HD",
                quality = "HD",
                url = embedUrl,
                format = "YOUTUBE",
                headers = mapOf(
                    "Referer" to "https://www.youtube.com/",
                    "User-Agent" to MovieBoxDirectClient.CHROME_USER_AGENT
                )
            )
        )
    }

    private fun searchYouTubeInternal(
        query: String,
        isMusicHint: Boolean,
        badgeOverride: String
    ): List<MediaItem> {
        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrNull() ?: return emptyList()
        val url = "https://www.youtube.com/results?search_query=$encoded&sp=EgIQAQ%3D%3D"
        val html = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", MovieBoxDirectClient.CHROME_USER_AGENT)
                .header("Accept-Language", "en-US,en;q=0.9,bn;q=0.8")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) "" else res.body?.string().orEmpty()
            }
        }.getOrNull().orEmpty()

        if (html.isBlank()) return emptyList()
        val initialJson = extractYtInitialDataJson(html) ?: return emptyList()
        return runCatching {
            parseYtInitialDataVideos(initialJson, isMusicHint, badgeOverride)
        }.onFailure {
            Log.w(TAG, "Failed parsing ytInitialData for '$query': ${it.message}")
        }.getOrDefault(emptyList())
    }

    /**
     * Linear balanced-brace JSON extraction from YouTube search HTML (~2ms, zero regex backtracking risk).
     */
    private fun extractYtInitialDataJson(html: String): String? {
        val markers = listOf("var ytInitialData = ", "window[\"ytInitialData\"] = ", "ytInitialData\"] = ")
        var braceStart = -1
        for (marker in markers) {
            val idx = html.indexOf(marker)
            if (idx >= 0) {
                val openIdx = html.indexOf('{', idx + marker.length)
                if (openIdx >= 0) {
                    braceStart = openIdx
                    break
                }
            }
        }
        if (braceStart < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        val len = html.length
        for (i in braceStart until len) {
            val ch = html[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return html.substring(braceStart, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    private fun parseYtInitialDataVideos(
        jsonStr: String,
        isMusicHint: Boolean,
        badgeOverride: String
    ): List<MediaItem> {
        val root = JSONObject(jsonStr)
        val out = mutableListOf<MediaItem>()
        val seenIds = mutableSetOf<String>()

        fun extractRunsText(obj: JSONObject?): String {
            if (obj == null) return ""
            val simple = obj.optString("simpleText").trim()
            if (simple.isNotBlank()) return simple
            val runs = obj.optJSONArray("runs") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until runs.length()) {
                sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
            return sb.toString().trim()
        }

        fun walk(node: Any?, depth: Int) {
            if (node == null || depth > 14) return
            when (node) {
                is JSONObject -> {
                    val vr = node.optJSONObject("videoRenderer")
                    if (vr != null) {
                        val videoId = vr.optString("videoId").trim()
                        val title = extractRunsText(vr.optJSONObject("title"))
                        if (videoId.length == 11 && title.isNotBlank() && seenIds.add(videoId)) {
                            val channel = extractRunsText(vr.optJSONObject("ownerText"))
                                .ifBlank { extractRunsText(vr.optJSONObject("longBylineText")) }
                                .ifBlank { "YouTube" }
                            val durationText = extractRunsText(vr.optJSONObject("lengthText"))
                            val publishedText = extractRunsText(vr.optJSONObject("publishedTimeText"))
                            val lowerTitle = title.lowercase()
                            val isNatok = !isMusicHint && ("natok" in lowerTitle || "drama" in lowerTitle || "নাটক" in title)
                            val inferredBadge = when {
                                isNatok -> "Natok"
                                isMusicHint || "song" in lowerTitle || "music" in lowerTitle -> "Song"
                                durationText.isNotBlank() -> durationText
                                else -> badgeOverride
                            }
                            out.add(
                                MediaItem(
                                    id = "yt_$videoId",
                                    title = title,
                                    posterUrl = "https://i.ytimg.com/vi/$videoId/mqdefault.jpg",
                                    backdropUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                                    mediaType = if (isMusicHint && !isNatok) MediaCategoryType.MOVIE else MediaCategoryType.DRAMA,
                                    source = "youtube",
                                    year = Regex("(20\\d{2})").find(title)?.groupValues?.getOrNull(1).orEmpty(),
                                    languageBadge = inferredBadge,
                                    qualityBadge = durationText.ifBlank { "YT" },
                                    genres = listOf(if (isMusicHint) "Music" else "Bangla Natok", channel),
                                    country = channel,
                                    releaseDate = publishedText,
                                    detailPath = "https://www.youtube.com/embed/$videoId",
                                    description = buildString {
                                        append(channel)
                                        if (durationText.isNotBlank()) append(" • $durationText")
                                        if (publishedText.isNotBlank()) append(" • $publishedText")
                                    }
                                )
                            )
                        }
                        return
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        if (k == "promotedVideoRenderer" || k == "channelRenderer" || k == "shelfRenderer") continue
                        val child = node.opt(k)
                        if (child is JSONObject || child is JSONArray) {
                            walk(child, depth + 1)
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        walk(node.opt(i), depth + 1)
                    }
                }
            }
        }

        walk(root, 0)
        return out
    }

    private fun fetchChannelEntries(channel: ChannelSpec): List<MediaItem> {
        val url = "https://www.youtube.com/feeds/videos.xml?channel_id=${channel.id}"
        val xml = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", MovieBoxDirectClient.CHROME_USER_AGENT)
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) "" else res.body?.string().orEmpty()
            }
        }.getOrNull().orEmpty()

        if (xml.isBlank()) return emptyList()
        return runCatching { parseAtomFeed(xml, channel) }
            .onFailure { Log.w(TAG, "Failed parsing RSS for ${channel.name}: ${it.message}") }
            .getOrDefault(emptyList())
    }

    private fun parseAtomFeed(xml: String, channel: ChannelSpec): List<MediaItem> {
        val out = mutableListOf<MediaItem>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var inEntry = false
        var videoId = ""
        var title = ""
        var thumb = ""
        var published = ""
        var description = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty()
                    if (currentTag == "entry") {
                        inEntry = true
                        videoId = ""
                        title = ""
                        thumb = ""
                        published = ""
                        description = ""
                    } else if (inEntry && currentTag == "media:thumbnail") {
                        val attrUrl = parser.getAttributeValue(null, "url").orEmpty()
                        if (attrUrl.isNotBlank()) thumb = attrUrl
                    }
                }

                XmlPullParser.TEXT -> {
                    if (inEntry) {
                        val txt = parser.text.orEmpty()
                        when (currentTag) {
                            "yt:videoId" -> if (txt.isNotBlank()) videoId = txt.trim()
                            "title" -> if (txt.isNotBlank()) title += txt
                            "published" -> if (txt.isNotBlank()) published = txt.trim()
                            "media:description" -> if (description.length < 320) description += txt
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty()
                    if (tag == "entry" && inEntry) {
                        inEntry = false
                        val cleanTitle = title.trim()
                        val cleanId = videoId.trim()
                        if (cleanId.isNotBlank() && cleanTitle.isNotBlank() && !cleanTitle.contains("#shorts", ignoreCase = true)) {
                            val cleanThumb = "https://i.ytimg.com/vi/$cleanId/mqdefault.jpg"
                            val hqFallback = thumb.ifBlank { "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg" }
                            out.add(
                                MediaItem(
                                    id = "yt_$cleanId",
                                    title = cleanTitle,
                                    posterUrl = cleanThumb,
                                    backdropUrl = hqFallback,
                                    mediaType = if (channel.isMusic) MediaCategoryType.MOVIE else MediaCategoryType.DRAMA,
                                    source = "youtube",
                                    year = published.take(4).takeIf { it.all(Char::isDigit) && it.length == 4 }.orEmpty(),
                                    languageBadge = if (channel.isMusic) "Song" else "Natok",
                                    qualityBadge = "YT",
                                    genres = listOf(if (channel.isMusic) "Music" else "Bangla Natok", channel.name),
                                    country = channel.name,
                                    releaseDate = published.take(10),
                                    detailPath = "https://www.youtube.com/embed/$cleanId",
                                    description = description.trim().take(280)
                                )
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return out
    }

    private fun interleaveLists(lists: List<List<MediaItem>>): List<MediaItem> {
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        val merged = mutableListOf<MediaItem>()
        for (i in 0 until maxLen) {
            for (list in lists) {
                if (i < list.size) merged.add(list[i])
            }
        }
        return merged
    }
}
