package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class RemoteAppConfig(
    val appName: String = "CineDrop",
    val latestVersionCode: Int = BuildConfig.VERSION_CODE,
    val latestVersionName: String = BuildConfig.VERSION_NAME,
    val forceUpdate: Boolean = false,
    val updateTitle: String = "New Update Available",
    val updateMessage: String = "A newer version of CineDrop is ready with improvements.",
    val updateUrl: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceTitle: String = "Server Maintenance",
    val maintenanceMessage: String = "CineDrop is temporarily under maintenance. Please check back shortly.",
    val noticeEnabled: Boolean = false,
    val noticeTitle: String = "Announcement",
    val noticeMessage: String = "",
    val noticeActionLabel: String = "",
    val noticeActionUrl: String = "",
    val defaultSource: String = "",
    val supportUrl: String = "",
    val supportLabel: String = "Join Community"
) {
    val hasUpdateAvailable: Boolean
        get() = latestVersionCode > BuildConfig.VERSION_CODE && updateUrl.startsWith("https://")

    val hasActiveNotice: Boolean
        get() = noticeEnabled && noticeMessage.isNotBlank()
}

data class RemoteConfigFetchResult(
    val config: RemoteAppConfig,
    val resolvedUrl: String,
    val fetchedAtMs: Long,
    val isLiveSuccess: Boolean,
    val errorMessage: String? = null
)

class RemoteConfigRepository {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchConfig(customUrl: String): RemoteConfigFetchResult = withContext(Dispatchers.IO) {
        val baseUrl = sanitizeHttpsUrl(customUrl).ifBlank { DEFAULT_CONFIG_URL }
        val candidates = buildCandidateUrls(baseUrl)
        var lastError = "Could not reach remote config"

        for (candidate in candidates) {
            val cacheBustedUrl = appendCacheBuster(candidate)
            try {
                val request = Request.Builder()
                    .url(cacheBustedUrl)
                    .header("Accept", "application/json")
                    .header("User-Agent", "CineDrop-Android/${BuildConfig.VERSION_NAME}")
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = "HTTP ${response.code}"
                        return@use
                    }
                    val body = response.body?.string()?.trim().orEmpty()
                    if (body.isBlank() || !body.startsWith("{")) {
                        lastError = "Invalid JSON response"
                        return@use
                    }
                    val parsed = parseConfig(body)
                    return@withContext RemoteConfigFetchResult(
                        config = parsed,
                        resolvedUrl = candidate,
                        fetchedAtMs = System.currentTimeMillis(),
                        isLiveSuccess = true,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Remote config fetch failed for $candidate: ${e.message}")
                lastError = e.localizedMessage ?: "Network unavailable"
            }
        }

        RemoteConfigFetchResult(
            config = RemoteAppConfig(),
            resolvedUrl = baseUrl,
            fetchedAtMs = System.currentTimeMillis(),
            isLiveSuccess = false,
            errorMessage = lastError
        )
    }

    private fun buildCandidateUrls(primaryUrl: String): List<String> {
        val urls = mutableListOf(primaryUrl)
        if (primaryUrl.contains("/main/")) {
            urls.add(primaryUrl.replace("/main/", "/master/"))
        } else if (primaryUrl.contains("/master/")) {
            urls.add(primaryUrl.replace("/master/", "/main/"))
        }
        return urls.distinct()
    }

    private fun appendCacheBuster(url: String): String {
        val separator = if (url.contains("?")) "&" else "?"
        return "${url}${separator}ts=${System.currentTimeMillis() / 1000L}"
    }

    private fun parseConfig(rawJson: String): RemoteAppConfig {
        val obj = JSONObject(rawJson)
        val rawSource = obj.optString("defaultSource", "").trim().lowercase()
        val validSource = when (rawSource) {
            "all", "moviebox", "movielinkbd" -> rawSource
            else -> ""
        }
        return RemoteAppConfig(
            appName = obj.optString("appName", "CineDrop").trim().ifBlank { "CineDrop" },
            latestVersionCode = obj.optInt("latestVersionCode", BuildConfig.VERSION_CODE),
            latestVersionName = obj.optString("latestVersionName", BuildConfig.VERSION_NAME).trim()
                .ifBlank { BuildConfig.VERSION_NAME },
            forceUpdate = obj.optBoolean("forceUpdate", false),
            updateTitle = obj.optString("updateTitle", "New Update Available").trim()
                .ifBlank { "New Update Available" },
            updateMessage = obj.optString(
                "updateMessage",
                "A newer version of CineDrop is available."
            ).trim(),
            updateUrl = sanitizeHttpsUrl(obj.optString("updateUrl", "")),
            maintenanceMode = obj.optBoolean("maintenanceMode", false),
            maintenanceTitle = obj.optString("maintenanceTitle", "Server Maintenance").trim()
                .ifBlank { "Server Maintenance" },
            maintenanceMessage = obj.optString(
                "maintenanceMessage",
                "CineDrop is temporarily under maintenance. Please check back shortly."
            ).trim(),
            noticeEnabled = obj.optBoolean("noticeEnabled", false),
            noticeTitle = obj.optString("noticeTitle", "Announcement").trim()
                .ifBlank { "Announcement" },
            noticeMessage = obj.optString("noticeMessage", "").trim(),
            noticeActionLabel = obj.optString("noticeActionLabel", "").trim(),
            noticeActionUrl = sanitizeHttpsUrl(obj.optString("noticeActionUrl", "")),
            defaultSource = validSource,
            supportUrl = sanitizeHttpsUrl(obj.optString("supportUrl", "")),
            supportLabel = obj.optString("supportLabel", "Join Community").trim()
                .ifBlank { "Join Community" }
        )
    }

    companion object {
        private const val TAG = "RemoteConfigRepo"
        const val DEFAULT_CONFIG_URL =
            "https://raw.githubusercontent.com/contactbanglascreen-bit/Cinedor/main/config.json"

        fun sanitizeHttpsUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return ""
            return if (trimmed.startsWith("https://", ignoreCase = true)) trimmed else ""
        }
    }
}
