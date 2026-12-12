package com.transmission.remote.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class ReleaseUpdateInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val hasUpdate: Boolean
)

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

object UpdateChecker {
    const val REPO_URL = "https://github.com/celestial520/transmission-remote-android"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/celestial520/transmission-remote-android/releases/latest"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun checkLatestRelease(currentVersionName: String): Result<ReleaseUpdateInfo> =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(LATEST_RELEASE_API)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Transmission-Android/$currentVersionName")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("GitHub 返回 HTTP ${response.code}")
                    }
                    val body = response.body?.string().orEmpty()
                    Result.success(parseReleaseJson(body, currentVersionName))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun parseReleaseJson(rawJson: String, currentVersionName: String): ReleaseUpdateInfo {
        val dto = json.decodeFromString<GitHubReleaseDto>(rawJson)
        val preferredApk = dto.assets.firstOrNull {
            it.name.equals("Transmission-release.apk", ignoreCase = true)
        } ?: dto.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && !it.name.contains("debug", ignoreCase = true)
        } ?: dto.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true)
        }

        return ReleaseUpdateInfo(
            tagName = dto.tagName,
            title = dto.name.ifBlank { dto.tagName },
            releaseNotes = dto.body,
            htmlUrl = dto.htmlUrl.ifBlank { "$REPO_URL/releases" },
            apkDownloadUrl = preferredApk?.browserDownloadUrl?.takeIf { it.isNotBlank() },
            apkSizeBytes = preferredApk?.size ?: 0L,
            hasUpdate = isNewerVersion(dto.tagName, currentVersionName)
        )
    }

    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val remoteParts = parseSemVer(remoteVersion)
        val currentParts = parseSemVer(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseSemVer(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        if (cleaned.isEmpty()) return listOf(0)
        return cleaned.split(".").map { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }
}
