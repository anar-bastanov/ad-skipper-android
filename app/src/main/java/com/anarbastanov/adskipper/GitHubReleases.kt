package com.anarbastanov.adskipper

import java.io.IOException
import java.net.HttpURLConnection
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.net.HttpURLConnection.HTTP_OK
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

class GitHubReleases(private val latestRelease: URL = URL(LATEST_RELEASE_API)) {

    /**
     * Asks GitHub for the latest release that is neither a draft nor a pre-release.
     *
     * @throws UpdateException if there is no usable answer
     */
    suspend fun latestVersion(): Version = withContext(Dispatchers.IO) {
        try {
            val answer = JSONObject(request())
            Version.parse(answer.getString("tag_name"))
                ?: throw UpdateException(UpdateError.BAD_ANSWER)
        } catch (e: JSONException) {
            throw UpdateException(UpdateError.BAD_ANSWER, e)
        } catch (e: IOException) {
            throw UpdateException(UpdateError.OFFLINE, e)
        }
    }

    private fun request(): String {
        val connection = latestRelease.openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "AdSkipper/${BuildConfig.VERSION_NAME}")

        try {
            when (connection.responseCode) {
                HTTP_OK -> return connection.inputStream.bufferedReader().readText()
                HTTP_FORBIDDEN, HTTP_LIMITED -> throw UpdateException(UpdateError.RATE_LIMITED)
                else -> throw UpdateException(UpdateError.BAD_ANSWER)
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val REPOSITORY = "anar-bastanov/ad-skipper-android"
        private const val LATEST_RELEASE_API =
            "https://api.github.com/repos/$REPOSITORY/releases/latest"
        private const val HTTP_LIMITED = 429
        private const val TIMEOUT_MS = 15_000

        const val REPOSITORY_PAGE = "https://github.com/$REPOSITORY"
        const val LICENSE_PAGE = "$REPOSITORY_PAGE/blob/main/LICENSE"
        const val LATEST_RELEASE_PAGE = "$REPOSITORY_PAGE/releases/latest"
    }
}
