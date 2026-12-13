package com.astheral.bikedashboard.calc

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The newest release on GitHub: its version, its page and the APK to download (if it has one). */
data class LatestRelease(val version: String, val pageUrl: String, val apkUrl: String?)

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    @SerialName("html_url") val htmlUrl: String,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
private data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
)

private val ReleaseJson = Json { ignoreUnknownKeys = true }

/**
 * Reads GitHub's "latest release" reply. Null if it isn't one, or it's a draft or pre-release.
 * The tag's leading "v" is dropped, so "v1.0.7" becomes "1.0.7".
 */
fun parseLatestRelease(json: String): LatestRelease? {
    val release = runCatching { ReleaseJson.decodeFromString<GitHubRelease>(json) }.getOrNull() ?: return null
    if (release.draft || release.prerelease) return null
    return LatestRelease(
        version = release.tagName.trim().removePrefix("v").removePrefix("V"),
        pageUrl = release.htmlUrl,
        apkUrl = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }?.downloadUrl,
    )
}

/**
 * True when [latest] is a higher version than [current], comparing each number in turn, so
 * 1.0.10 is newer than 1.0.9 and 1.1 is newer than 1.0.6. A missing number counts as 0.
 */
fun isNewerVersion(latest: String, current: String): Boolean {
    fun parts(v: String) = v.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val a = parts(latest)
    val b = parts(current)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}
