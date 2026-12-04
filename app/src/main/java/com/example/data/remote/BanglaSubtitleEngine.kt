package com.example.data.remote

import android.net.Uri
import android.util.Log
import com.example.data.model.CaptionTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Resolves, prioritizes, and auto-generates Bengali (বাংলা) WebVTT subtitle tracks
 * when upstream movie/series streams only supply English or non-Bengali captions.
 */
object BanglaSubtitleEngine {

    private const val TAG = "BanglaSubEngine"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private data class SubtitleCue(
        val startVtt: String,
        val endVtt: String,
        val text: String
    )

    fun isBengaliTrack(track: CaptionTrack): Boolean {
        val lang = track.language.trim().lowercase()
        val label = track.label.trim().lowercase()
        return lang == "bn" ||
            lang == "ben" ||
            lang.startsWith("bn-") ||
            lang.startsWith("bn_") ||
            "bengali" in lang ||
            "bangla" in lang ||
            "bengali" in label ||
            "bangla" in label ||
            "বাংলা" in track.label ||
            track.id.startsWith("bn_auto_")
    }

    fun isEnglishTrack(track: CaptionTrack): Boolean {
        val lang = track.language.trim().lowercase()
        val label = track.label.trim().lowercase()
        return lang == "en" ||
            lang == "eng" ||
            lang.startsWith("en-") ||
            lang.startsWith("en_") ||
            "english" in label
    }

    fun orderCaptionsWithBengaliFirst(captions: List<CaptionTrack>): List<CaptionTrack> {
        return captions
            .filter { it.url.isNotBlank() }
            .distinctBy { it.url }
            .sortedWith(
                compareByDescending<CaptionTrack> { isBengaliTrack(it) && !it.id.startsWith("bn_auto_") }
                    .thenByDescending { isBengaliTrack(it) }
                    .thenByDescending { isEnglishTrack(it) }
            )
    }

    fun pickPreferredBanglaTrack(captions: List<CaptionTrack>): CaptionTrack? {
        return captions.firstOrNull { isBengaliTrack(it) && !it.id.startsWith("bn_auto_") }
            ?: captions.firstOrNull { isBengaliTrack(it) }
    }

    /**
     * Ensures a Bengali subtitle track is included in the returned list whenever possible:
     * 1) Keeps & promotes native Bengali tracks if already present.
     * 2) Otherwise translates the best available English (or first valid) .srt/.vtt caption track
     *    into cached local WebVTT (`বাংলা (Auto)`) preserving exact timestamps.
     */
    suspend fun ensureBanglaSubtitle(
        cacheDir: File,
        captions: List<CaptionTrack>,
        mediaTitle: String,
        season: Int,
        episode: Int
    ): List<CaptionTrack> = withContext(Dispatchers.IO) {
        val ordered = orderCaptionsWithBengaliFirst(captions)
        if (ordered.any { isBengaliTrack(it) }) {
            return@withContext ordered
        }

        val sourceTrack = ordered.firstOrNull { isEnglishTrack(it) }
            ?: ordered.firstOrNull()
            ?: return@withContext ordered

        val key = sha256Short("${sourceTrack.url}|$mediaTitle|$season|$episode")
        val subDir = File(cacheDir, "subs_bn").apply { mkdirs() }
        val cachedVtt = File(subDir, "$key.vtt")

        if (cachedVtt.exists() && cachedVtt.length() > 32L) {
            val bnTrack = CaptionTrack(
                id = "bn_auto_$key",
                language = "bn",
                label = "বাংলা (Auto)",
                url = Uri.fromFile(cachedVtt).toString()
            )
            return@withContext listOf(bnTrack) + ordered
        }

        val rawSubtitle = runCatching { downloadText(sourceTrack.url) }.getOrNull().orEmpty()
        if (rawSubtitle.isBlank()) return@withContext ordered

        // If the attached/custom subtitle file already contains Bengali script, keep it directly as native Bangla
        val bengaliCharCount = Regex("[\u0980-\u09FF]").findAll(rawSubtitle.take(3000)).count()
        if (bengaliCharCount >= 5) {
            val nativeBn = sourceTrack.copy(
                language = "bn",
                label = if ("বাংলা" in sourceTrack.label || "bn" in sourceTrack.label.lowercase()) {
                    sourceTrack.label
                } else {
                    "বাংলা • ${sourceTrack.label}".take(28)
                }
            )
            return@withContext listOf(nativeBn) + ordered.filterNot { it.url == sourceTrack.url }
        }

        val cues = parseSubtitleCues(rawSubtitle)
        if (cues.isEmpty()) return@withContext ordered

        val translatedCues = runCatching { translateCuesToBengali(cues) }.getOrNull()
            ?: return@withContext ordered

        val vttContent = buildWebVtt(translatedCues)
        if (vttContent.length <= 32) return@withContext ordered

        runCatching {
            val tmp = File(subDir, "$key.vtt.tmp")
            tmp.writeText(vttContent, Charsets.UTF_8)
            if (cachedVtt.exists()) cachedVtt.delete()
            tmp.renameTo(cachedVtt)
        }.onFailure {
            Log.w(TAG, "Failed writing cached Bangla VTT: ${it.message}")
            return@withContext ordered
        }

        val bnTrack = CaptionTrack(
            id = "bn_auto_$key",
            language = "bn",
            label = "বাংলা (Auto)",
            url = Uri.fromFile(cachedVtt).toString()
        )
        listOf(bnTrack) + ordered
    }

    private fun downloadText(url: String): String {
        if (url.startsWith("file://", ignoreCase = true)) {
            val path = Uri.parse(url).path ?: return ""
            val file = File(path)
            return if (file.exists()) file.readText(Charsets.UTF_8) else ""
        }
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", MovieBoxDirectClient.CHROME_USER_AGENT)
            .header("Referer", MovieBoxDirectClient.DEFAULT_REFERER)
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return ""
            return res.body?.string().orEmpty()
        }
    }

    private fun parseSubtitleCues(raw: String): List<SubtitleCue> {
        val normalized = raw.removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        val blocks = normalized.split(Regex("\n{2,}"))
        val cues = ArrayList<SubtitleCue>(blocks.size)
        val timeRegex = Regex(
            "^((?:\\d{1,2}:)?\\d{2}:\\d{2}[.,]\\d{3})\\s*-->\\s*((?:\\d{1,2}:)?\\d{2}:\\d{2}[.,]\\d{3})"
        )

        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val firstUpper = lines.first().uppercase()
            if (firstUpper.startsWith("WEBVTT") || firstUpper.startsWith("NOTE") || firstUpper.startsWith("STYLE")) {
                continue
            }

            var timeIdx = -1
            var match: MatchResult? = null
            for (i in lines.indices) {
                val m = timeRegex.find(lines[i].trim())
                if (m != null) {
                    timeIdx = i
                    match = m
                    break
                }
            }
            if (match == null || timeIdx + 1 >= lines.size) continue

            val startVtt = normalizeVttTimestamp(match.groupValues[1])
            val endVtt = normalizeVttTimestamp(match.groupValues[2])
            val text = lines.subList(timeIdx + 1, lines.size)
                .joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .replace(Regex("\\{\\\\[^}]*\\}"), "")
                .trim()
            if (text.isNotBlank()) {
                cues.add(SubtitleCue(startVtt = startVtt, endVtt = endVtt, text = text))
            }
        }
        return cues
    }

    private fun normalizeVttTimestamp(raw: String): String {
        val dotted = raw.replace(',', '.')
        val parts = dotted.split(':')
        return when (parts.size) {
            2 -> "00:${parts[0].padStart(2, '0')}:${parts[1]}"
            else -> "${parts[0].padStart(2, '0')}:${parts[1].padStart(2, '0')}:${parts[2]}"
        }
    }

    private suspend fun translateCuesToBengali(cues: List<SubtitleCue>): List<SubtitleCue> = coroutineScope {
        val batches = mutableListOf<List<IndexedValue<SubtitleCue>>>()
        var current = mutableListOf<IndexedValue<SubtitleCue>>()
        var charBudget = 0

        for ((idx, cue) in cues.withIndex()) {
            val itemCost = cue.text.length + 14
            if (current.isNotEmpty() && (current.size >= 18 || charBudget + itemCost > 1250)) {
                batches.add(current)
                current = mutableListOf()
                charBudget = 0
            }
            current.add(IndexedValue(idx, cue))
            charBudget += itemCost
        }
        if (current.isNotEmpty()) batches.add(current)

        val semaphore = Semaphore(3)
        val resultTexts = MutableList(cues.size) { cues[it].text }

        batches.map { batch ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val translatedMap = translateBatch(batch)
                    translatedMap.forEach { (idx, bnText) ->
                        if (bnText.isNotBlank()) {
                            resultTexts[idx] = bnText
                        }
                    }
                }
            }
        }.awaitAll()

        cues.mapIndexed { idx, cue ->
            cue.copy(text = resultTexts[idx])
        }
    }

    private fun translateBatch(batch: List<IndexedValue<SubtitleCue>>): Map<Int, String> {
        if (batch.isEmpty()) return emptyMap()
        if (batch.size == 1) {
            val only = batch.first()
            val tr = callGoogleTranslate(only.value.text)
            return if (tr.isNotBlank()) mapOf(only.index to tr) else emptyMap()
        }

        // Tag each cue with an unmistakable numeric token; parse both ASCII and Bengali digits back cleanly
        val joined = batch.joinToString("\n") { "@@${it.index}@@ ${it.value.text.replace('\n', ' ')}" }
        val translated = callGoogleTranslate(joined)
        if (translated.isBlank()) return emptyMap()

        val markerRegex = Regex("@@\\s*([0-9\u09E6-\u09EF]+)\\s*@@")
        val matches = markerRegex.findAll(translated).toList()
        if (matches.isEmpty()) return emptyMap()

        val out = LinkedHashMap<Int, String>(matches.size)
        for (i in matches.indices) {
            val m = matches[i]
            val idxStr = normalizeBengaliDigits(m.groupValues[1])
            val cueIdx = idxStr.toIntOrNull() ?: continue
            val contentStart = m.range.last + 1
            val contentEnd = if (i + 1 < matches.size) matches[i + 1].range.first else translated.length
            if (contentEnd >= contentStart) {
                val piece = translated.substring(contentStart, contentEnd).trim()
                if (piece.isNotBlank()) {
                    out[cueIdx] = piece
                }
            }
        }
        return out
    }

    private fun normalizeBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '\u09E6'..'\u09EF') {
                sb.append(('0'.code + (ch.code - '\u09E6'.code)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun callGoogleTranslate(text: String): String {
        val url = "https://translate.googleapis.com/translate_a/single"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("client", "gtx")
            .addQueryParameter("sl", "auto")
            .addQueryParameter("tl", "bn")
            .addQueryParameter("dt", "t")
            .addQueryParameter("q", text)
            .build()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", MovieBoxDirectClient.CHROME_USER_AGENT)
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return ""
            val body = res.body?.string().orEmpty()
            val arr = runCatching { JSONArray(body) }.getOrNull() ?: return ""
            val sentences = arr.optJSONArray(0) ?: return ""
            val sb = StringBuilder()
            for (i in 0 until sentences.length()) {
                val seg = sentences.optJSONArray(i) ?: continue
                sb.append(seg.optString(0))
            }
            return sb.toString().trim()
        }
    }

    private fun buildWebVtt(cues: List<SubtitleCue>): String {
        val sb = StringBuilder(cues.size * 48)
        sb.append("WEBVTT\n\n")
        for (cue in cues) {
            sb.append(cue.startVtt)
                .append(" --> ")
                .append(cue.endVtt)
                .append('\n')
                .append(cue.text)
                .append("\n\n")
        }
        return sb.toString()
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }
}
