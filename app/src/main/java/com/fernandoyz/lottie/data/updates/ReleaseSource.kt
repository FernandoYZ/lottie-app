package com.fernandoyz.lottie.data.updates

import com.fernandoyz.lottie.domain.AppVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The versions published so far. */
fun interface ReleaseSource {
    /** Throws [IOException] when they cannot be read. */
    suspend fun versions(): List<AppVersion>
}

/**
 * app-updates: the only connection Lottie makes. It reads the public list of releases and sends nothing about
 * the person or the phone. The list, not "latest": GitHub leaves pre-releases out of "latest".
 */
class GitHubReleaseSource : ReleaseSource {

    override suspend fun versions(): List<AppVersion> = withContext(Dispatchers.IO) {
        val connection = URL(RELEASES_API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.useCaches = false
            // Android's own User-Agent would tell the phone model and the Android version.
            connection.setRequestProperty("User-Agent", "Lottie")
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            parseReleaseVersions(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val RELEASES_API = "https://api.github.com/repos/FernandoYZ/lottie-app/releases?per_page=10"
        const val TIMEOUT_MS = 15_000
    }
}

private val TAG_NAME = Regex(""""tag_name"\s*:\s*"([^"\\]*)"""")

/** Inside the release notes quotes are escaped, so only the real field matches. */
internal fun parseReleaseVersions(json: String): List<AppVersion> = TAG_NAME.findAll(json).mapNotNull { AppVersion.parse(it.groupValues[1]) }.toList()

/** Where [version] is downloaded. Built here, so a reply can never choose which page opens. */
fun releasePage(version: AppVersion): String = "https://github.com/FernandoYZ/lottie-app/releases/tag/v$version"
