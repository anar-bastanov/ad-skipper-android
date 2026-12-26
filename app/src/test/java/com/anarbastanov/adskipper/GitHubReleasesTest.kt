package com.anarbastanov.adskipper

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLConnection
import java.net.URLStreamHandler
import java.net.UnknownHostException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GitHubReleasesTest {

    @Test
    fun `reads the version of the latest release`() {
        val answer = """{"tag_name": "v2.2.0", "name": "Ad Skipper v2.2.0", "draft": false}"""

        assertEquals(Version(2, 2, 0), latestVersion(FakeConnection(200, answer)))
    }

    @Test
    fun `says which app is asking, and nothing about the device`() {
        val connection = FakeConnection(200, """{"tag_name": "v2.2.0"}""")
        latestVersion(connection)

        val userAgent = connection.getRequestProperty("User-Agent")
        assertEquals("AdSkipper/${BuildConfig.VERSION_NAME}", userAgent)
    }

    @Test
    fun `reports answers it cannot use`() {
        val connections = listOf(
            FakeConnection(200, "<html>Sign in to this Wi-Fi</html>"),
            FakeConnection(200, "{}"),
            FakeConnection(200, """{"tag_name": "nightly"}"""),
            FakeConnection(404, """{"message": "Not Found"}"""),
            FakeConnection(500),
        )

        for (connection in connections) assertEquals(UpdateError.BAD_ANSWER, errorOf(connection))
    }

    @Test
    fun `reports when GitHub limits the requests`() {
        assertEquals(UpdateError.RATE_LIMITED, errorOf(FakeConnection(403)))
        assertEquals(UpdateError.RATE_LIMITED, errorOf(FakeConnection(429)))
    }

    @Test
    fun `reports when there is no connection`() {
        val connection = FakeConnection(failure = UnknownHostException("api.github.com"))

        assertEquals(UpdateError.OFFLINE, errorOf(connection))
    }

    private fun latestVersion(connection: FakeConnection) = runBlocking {
        val handler = object : URLStreamHandler() {
            override fun openConnection(url: URL): URLConnection = connection
        }
        GitHubReleases(URL(null, "https://example.com", handler)).latestVersion()
    }

    private fun errorOf(connection: FakeConnection) =
        assertThrows(UpdateException::class.java) { latestVersion(connection) }.error
}

private class FakeConnection(
    private val code: Int = 0,
    private val answer: String = "",
    private val failure: IOException? = null,
) : HttpURLConnection(URL("https://example.com")) {

    override fun getResponseCode() = failure?.let { throw it } ?: code

    override fun getInputStream() = answer.byteInputStream()

    override fun connect() = Unit

    override fun disconnect() = Unit

    override fun usingProxy() = false
}
