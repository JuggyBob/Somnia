package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
internal data class GitHubAssetDto(
    val name: String = "",
    @SerialName("content_type") val contentType: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

data class AppReleaseInfo(
    val versionTag: String,
    val title: String,
    val releaseNotes: String,
    val installUrl: String,
    val hasDirectApkAsset: Boolean
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data object Failed : UpdateCheckResult
}

internal object AppVersionComparator {
    private val NON_ALPHANUMERIC_PREFIX = Regex("^[^0-9]+")

    data class ParsedVersion(
        val coreParts: List<Int>,
        val isPreRelease: Boolean
    )

    fun parse(rawVersion: String): ParsedVersion? {
        val cleaned = rawVersion.trim()
            .substringBefore('+')
            .replace(NON_ALPHANUMERIC_PREFIX, "")
        if (cleaned.isBlank()) return null

        val hyphenIndex = cleaned.indexOf('-')
        val coreSection = if (hyphenIndex >= 0) cleaned.substring(0, hyphenIndex) else cleaned
        val hasPreRelease = hyphenIndex >= 0 && cleaned.substring(hyphenIndex + 1).isNotBlank()

        val numericParts = coreSection
            .split('.')
            .mapNotNull { segment ->
                val digits = segment.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }
        if (numericParts.isEmpty()) return null

        return ParsedVersion(
            coreParts = numericParts,
            isPreRelease = hasPreRelease
        )
    }

    fun isNewer(candidateTag: String, currentVersionName: String): Boolean {
        val candidate = parse(candidateTag) ?: return false
        val current = parse(currentVersionName) ?: return false

        val maxLen = maxOf(candidate.coreParts.size, current.coreParts.size)
        for (i in 0 until maxLen) {
            val c = candidate.coreParts.getOrElse(i) { 0 }
            val cur = current.coreParts.getOrElse(i) { 0 }
            if (c != cur) return c > cur
        }

        // Same core numbers: stable release beats pre-release, never prompt for a pre-release of the same core version
        return !candidate.isPreRelease && current.isPreRelease
    }
}

class AppUpdateRepository(
    private val currentVersionName: String = BuildConfig.VERSION_NAME
) {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Somnia-Android/$currentVersionName")
            }

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                // Repository currently has no releases; treat 404 as "no update available".
                return@withContext UpdateCheckResult.UpToDate
            }
            if (responseCode !in 200..299) {
                return@withContext UpdateCheckResult.Failed
            }

            val payload = connection.inputStream.bufferedReader().use { it.readText() }
            evaluateReleasePayload(payload)
        } catch (_: Exception) {
            UpdateCheckResult.Failed
        } finally {
            connection?.disconnect()
        }
    }

    internal fun evaluateReleasePayload(payload: String): UpdateCheckResult {
        val dto = runCatching { json.decodeFromString<GitHubReleaseDto>(payload) }
            .getOrNull() ?: return UpdateCheckResult.Failed

        if (dto.draft || dto.prerelease) {
            return UpdateCheckResult.UpToDate
        }

        val rawTag = dto.tagName.ifBlank { dto.name }.trim()
        if (rawTag.isBlank() || !AppVersionComparator.isNewer(rawTag, currentVersionName)) {
            return UpdateCheckResult.UpToDate
        }

        val apkAsset = dto.assets.firstOrNull { asset ->
            val downloadUrl = asset.browserDownloadUrl.trim()
            isSafeHttpUrl(downloadUrl) && (
                asset.name.endsWith(".apk", ignoreCase = true) ||
                    asset.contentType.equals(APK_MIME_TYPE, ignoreCase = true)
                )
        }

        val fallbackPageUrl = dto.htmlUrl.trim().takeIf { isSafeHttpUrl(it) } ?: RELEASES_PAGE_URL
        val installUrl = apkAsset?.browserDownloadUrl?.trim() ?: fallbackPageUrl
        val displayTitle = dto.name.trim().ifBlank { rawTag }

        return UpdateCheckResult.UpdateAvailable(
            AppReleaseInfo(
                versionTag = rawTag,
                title = displayTitle,
                releaseNotes = dto.body.trim(),
                installUrl = installUrl,
                hasDirectApkAsset = apkAsset != null
            )
        )
    }

    private fun isSafeHttpUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)

    companion object {
        const val LATEST_RELEASE_URL = "https://api.github.com/repos/JuggyBob/Somnia/releases/latest"
        const val RELEASES_PAGE_URL = "https://github.com/JuggyBob/Somnia/releases"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val TIMEOUT_MS = 8_000
    }
}
