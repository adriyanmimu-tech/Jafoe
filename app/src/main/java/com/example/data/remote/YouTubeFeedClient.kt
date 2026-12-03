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
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Fetches official public YouTube channel Atom RSS feeds for Bangla Natok & Music channels
 * (zero API key required) and builds official YouTube Embed playback metadata.
 */
class YouTubeFeedClient {

    companion object {
        private const val TAG = "YouTubeFeedClient"
        private const val CACHE_TTL_MS = 5 * 60 * 1000L

        private data class ChannelSpec(
            val id: String,
            val name: String,
            val isMusic: Boolean
        )

        // Live-verified official YouTube channels with active Atom RSS feeds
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
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    @Volatile
    private var cachedNatoks: List<MediaItem> = emptyList()

    @Volatile
    private var cachedMusic: List<MediaItem> = emptyList()

    @Volatile
    private var cacheExpiresAtMs: Long = 0L

    suspend fun fetchFeeds(forceRefresh: Boolean = false): Pair<List<MediaItem>, List<MediaItem>> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (!forceRefresh && now < cacheExpiresAtMs && (cachedNatoks.isNotEmpty() || cachedMusic.isNotEmpty())) {
                return@withContext cachedNatoks to cachedMusic
            }

            coroutineScope {
                val natokJobs = NATOK_CHANNELS.map { ch ->
                    async { fetchChannelEntries(ch) }
                }
                val musicJobs = MUSIC_CHANNELS.map { ch ->
                    async { fetchChannelEntries(ch) }
                }

                val rawNatoks = natokJobs.awaitAll()
                val rawMusic = musicJobs.awaitAll()

                val natoks = interleaveLists(rawNatoks).distinctBy { it.id }
                val music = interleaveLists(rawMusic).distinctBy { it.id }

                if (natoks.isNotEmpty() || music.isNotEmpty()) {
                    cachedNatoks = natoks
                    cachedMusic = music
                    cacheExpiresAtMs = System.currentTimeMillis() + CACHE_TTL_MS
                }
                natoks to music
            }
        }

    suspend fun searchLoadedFeeds(query: String): List<MediaItem> {
        val clean = query.trim().lowercase()
        if (clean.length < 2) return emptyList()
        val (natoks, music) = runCatching { fetchFeeds(forceRefresh = false) }
            .getOrDefault(cachedNatoks to cachedMusic)
        val tokens = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        return (natoks + music)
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
        var thumb = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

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
                    thumb = obj.optString("thumbnail_url").ifBlank { thumb }
                }
            }
        }

        MediaItem(
            id = "yt_$videoId",
            title = title,
            posterUrl = thumb,
            backdropUrl = "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
            mediaType = MediaCategoryType.MOVIE,
            source = "youtube",
            languageBadge = "YouTube",
            qualityBadge = "HD",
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
            resourceTitle = "${item.title} (${item.country.ifBlank { "YouTube" }})"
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
