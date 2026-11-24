package com.example.data.local

import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.util.Log
import com.example.data.model.MediaItem
import com.example.data.model.StreamOption
import com.example.data.remote.CinePulseApiClient
import com.example.data.remote.MovieBoxDirectClient
import com.example.ui.components.edgePopMediaOkHttpClient
import com.example.ui.components.h2MediaOkHttpClient
import com.example.ui.components.sharedMediaOkHttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Zero-permission, Play-policy compliant offline video download manager.
 * Saves videos into app-private external Movies directory (fallback: internal filesDir),
 * supports HTTP Range resume, multi-transport CDN failover, and reactive Room progress updates.
 */
class VideoDownloadManager(
    context: Context,
    private val repository: LocalLibraryRepository
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val offlineDir: File
        get() {
            val base = appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: appContext.filesDir
            val dir = File(base, "cinedor_offline")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

    fun getAvailableDeviceBytes(): Long {
        return runCatching {
            val stat = StatFs(offlineDir.absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)
    }

    fun startDownload(
        media: MediaItem,
        stream: StreamOption,
        isMovie: Boolean,
        season: Int,
        episode: Int
    ): Result<String> {
        val cleanUrl = stream.url.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            return Result.failure(IllegalArgumentException("Only direct HTTP/HTTPS videos can be downloaded."))
        }
        if (stream.format.equals("HLS", ignoreCase = true) ||
            stream.format.equals("DASH", ignoreCase = true) ||
            cleanUrl.contains(".m3u8", ignoreCase = true) ||
            cleanUrl.contains(".mpd", ignoreCase = true)
        ) {
            return Result.failure(IllegalArgumentException("Live HLS/DASH streams cannot be saved directly. Choose an MP4 quality."))
        }

        val downloadId = buildDownloadId(media.id, media.title, isMovie, season, episode)
        val safeFileName = "${sanitizeLocalDocId(downloadId, "video")}.mp4"
        val finalFile = File(offlineDir, safeFileName)
        val referer = stream.headers["Referer"].orEmpty()

        val initialRecord = DownloadedMediaItem(
            id = downloadId,
            contentId = media.id.ifBlank { downloadId }.take(128),
            title = media.title.ifBlank { "Untitled Video" }.take(200),
            posterUrl = media.posterUrl.ifBlank { media.backdropUrl }.take(1024),
            mediaType = media.mediaType.wireValue,
            source = media.source.ifBlank { "moviebox" }.take(32),
            season = if (isMovie) 0 else season.coerceAtLeast(1),
            episode = if (isMovie) 0 else episode.coerceAtLeast(1),
            quality = stream.quality.ifBlank { "HD" }.take(32),
            format = stream.format.ifBlank { "MP4" }.take(16),
            streamUrl = cleanUrl,
            refererHeader = referer,
            localFilePath = finalFile.absolutePath,
            totalBytes = 0L,
            downloadedBytes = 0L,
            status = DownloadStatus.QUEUED,
            errorMessage = "",
            createdAtMillis = System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )

        launchDownloadJob(initialRecord, stream.headers)
        return Result.success(downloadId)
    }

    fun retryDownload(item: DownloadedMediaItem) {
        val headers = buildMap {
            if (item.refererHeader.isNotBlank()) put("Referer", item.refererHeader)
        }
        launchDownloadJob(
            item.copy(
                status = DownloadStatus.QUEUED,
                errorMessage = "",
                updatedAtMillis = System.currentTimeMillis()
            ),
            headers
        )
    }

    fun pauseDownload(downloadId: String) {
        activeJobs.remove(downloadId)?.cancel()
        scope.launch {
            val existing = repository.getDownloadById(downloadId) ?: return@launch
            if (existing.status != DownloadStatus.COMPLETED) {
                repository.updateDownloadProgress(
                    id = downloadId,
                    downloadedBytes = existing.downloadedBytes,
                    totalBytes = existing.totalBytes,
                    status = DownloadStatus.PAUSED,
                    errorMessage = ""
                )
            }
        }
    }

    fun deleteDownload(downloadId: String) {
        activeJobs.remove(downloadId)?.cancel()
        scope.launch {
            val existing = repository.getDownloadById(downloadId)
            if (existing != null && existing.localFilePath.isNotBlank()) {
                val target = File(existing.localFilePath)
                runCatching { target.delete() }
                runCatching { File("${existing.localFilePath}.part").delete() }
            }
            repository.deleteDownloadRecord(downloadId)
        }
    }

    fun deleteAllDownloads() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        scope.launch {
            runCatching {
                offlineDir.listFiles()?.forEach { file ->
                    if (file.isFile) file.delete()
                }
            }
            repository.clearDownloadRecords()
        }
    }

    private fun launchDownloadJob(
        record: DownloadedMediaItem,
        extraHeaders: Map<String, String>
    ) {
        activeJobs.remove(record.id)?.cancel()

        val job = scope.launch {
            repository.upsertDownload(record)
            val finalFile = File(record.localFilePath)
            val partFile = File("${record.localFilePath}.part")
            val existingPartBytes = if (partFile.exists()) partFile.length() else 0L

            val isHakunaCdn = record.streamUrl.contains(".hakunaymatata.com", ignoreCase = true) ||
                record.streamUrl.contains(".aoneroom.com", ignoreCase = true)

            val clients = if (isHakunaCdn) {
                listOf(sharedMediaOkHttpClient, edgePopMediaOkHttpClient, h2MediaOkHttpClient)
            } else {
                listOf(sharedMediaOkHttpClient, h2MediaOkHttpClient)
            }

            var lastError = "Unable to connect to video server"
            var succeeded = false

            for (client in clients) {
                if (!isActive) return@launch
                try {
                    val resumeOffset = if (partFile.exists()) partFile.length() else 0L
                    val reqBuilder = Request.Builder()
                        .url(record.streamUrl)
                        .header("User-Agent", extraHeaders["User-Agent"] ?: MovieBoxDirectClient.CHROME_USER_AGENT)
                        .header("Accept", "*/*")

                    if (isHakunaCdn) {
                        MovieBoxDirectClient.CHROME_VIDEO_HEADERS.forEach { (k, v) ->
                            reqBuilder.header(k, v)
                        }
                        val ref = record.refererHeader.takeIf {
                            it.isNotBlank() && !it.contains("aoneroom.com", ignoreCase = true)
                        } ?: MovieBoxDirectClient.DEFAULT_REFERER
                        reqBuilder.header("Referer", ref)
                    } else if (record.refererHeader.isNotBlank()) {
                        reqBuilder.header("Referer", record.refererHeader)
                    }

                    if (record.streamUrl.startsWith(CinePulseApiClient.BASE_URL, ignoreCase = true)) {
                        val activeKey = CinePulseApiClient.currentActiveApiKey
                        if (activeKey.isNotBlank()) {
                            reqBuilder.header("x-api-key", activeKey)
                        }
                    }

                    extraHeaders.forEach { (k, v) ->
                        if (!k.equals("User-Agent", ignoreCase = true) &&
                            !k.equals("Referer", ignoreCase = true) &&
                            !k.equals("Origin", ignoreCase = true) &&
                            v.isNotBlank()
                        ) {
                            reqBuilder.header(k, v)
                        }
                    }

                    if (resumeOffset > 0L) {
                        reqBuilder.header("Range", "bytes=$resumeOffset-")
                    }

                    client.newCall(reqBuilder.build()).execute().use { response ->
                        if (!response.isSuccessful && response.code != 206) {
                            lastError = "Server returned HTTP ${response.code}"
                            if (response.code == 416) {
                                // Range out of bounds; restart clean on next attempt
                                partFile.delete()
                            }
                            return@use
                        }

                        val body = response.body ?: run {
                            lastError = "Empty video response"
                            return@use
                        }

                        val isPartial = response.code == 206 && resumeOffset > 0L
                        val contentLen = body.contentLength()
                        val totalBytes = when {
                            isPartial && contentLen > 0L -> resumeOffset + contentLen
                            contentLen > 0L -> contentLen
                            else -> record.totalBytes
                        }
                        var downloaded = if (isPartial) resumeOffset else 0L

                        repository.updateDownloadProgress(
                            id = record.id,
                            downloadedBytes = downloaded,
                            totalBytes = totalBytes,
                            status = DownloadStatus.DOWNLOADING
                        )

                        finalFile.parentFile?.mkdirs()
                        FileOutputStream(partFile, isPartial).use { out ->
                            body.byteStream().use { input ->
                                val buffer = ByteArray(64 * 1024)
                                var lastDbEmitMs = System.currentTimeMillis()
                                while (isActive) {
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    out.write(buffer, 0, read)
                                    downloaded += read
                                    val now = System.currentTimeMillis()
                                    if (now - lastDbEmitMs >= 320L) {
                                        lastDbEmitMs = now
                                        repository.updateDownloadProgress(
                                            id = record.id,
                                            downloadedBytes = downloaded,
                                            totalBytes = totalBytes.coerceAtLeast(downloaded),
                                            status = DownloadStatus.DOWNLOADING
                                        )
                                    }
                                }
                                out.flush()
                            }
                        }

                        if (!isActive) return@launch

                        if (finalFile.exists()) finalFile.delete()
                        val renamed = partFile.renameTo(finalFile)
                        if (!renamed) {
                            partFile.copyTo(finalFile, overwrite = true)
                            partFile.delete()
                        }

                        val finalSize = finalFile.length().coerceAtLeast(downloaded)
                        repository.updateDownloadProgress(
                            id = record.id,
                            downloadedBytes = finalSize,
                            totalBytes = finalSize,
                            status = DownloadStatus.COMPLETED,
                            errorMessage = ""
                        )
                        succeeded = true
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e.localizedMessage ?: "Download interrupted"
                    Log.w(TAG, "Download attempt failed for ${record.title}: $lastError")
                }

                if (succeeded) break
            }

            if (!succeeded && isActive) {
                val partialBytes = if (partFile.exists()) partFile.length() else existingPartBytes
                repository.updateDownloadProgress(
                    id = record.id,
                    downloadedBytes = partialBytes,
                    totalBytes = record.totalBytes,
                    status = DownloadStatus.FAILED,
                    errorMessage = lastError.take(140)
                )
            }
            activeJobs.remove(record.id)
        }

        activeJobs[record.id] = job
    }

    private companion object {
        const val TAG = "VideoDownloadMgr"
    }
}
