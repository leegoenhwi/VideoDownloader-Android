package io.github.leegoenhwi.videodownloader.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException
import java.nio.charset.Charset

data class ProbeResponse(
    /** URL after following redirects. */
    val finalUrl: String,
    val statusCode: Int,
    val contentType: String?,
    /** Full size of the resource in bytes, when the server reports it. */
    val contentLength: Long?,
    val contentDisposition: String?,
    /** Page source, only read for HTML responses. */
    val body: String?,
)

/** Thrown when a redirect leads to a site in [UrlPolicy]. */
class BlockedUrlException(url: String) : IOException("Blocked URL: $url")

fun interface HttpProbe {
    /**
     * Requests [url] and returns its headers (and the body for HTML pages).
     * With [rangeOnly], asks for a single byte so probing a video does not start a full download.
     */
    @Throws(IOException::class)
    fun probe(url: String, referer: String?, rangeOnly: Boolean): ProbeResponse
}

class HttpUrlConnectionProbe(private val userAgent: String) : HttpProbe {

    override fun probe(url: String, referer: String?, rangeOnly: Boolean): ProbeResponse {
        // A malformed URL or redirect Location must surface as a network error, not crash the app.
        val result = runCatching { follow(url, referer, rangeOnly) }
        val error = result.exceptionOrNull()
        if (error is IllegalArgumentException || error is URISyntaxException) throw IOException("Invalid URL", error)
        return result.getOrThrow()
    }

    private fun follow(url: String, referer: String?, rangeOnly: Boolean): ProbeResponse {
        var current = url
        repeat(MAX_REDIRECTS + 1) {
            if (UrlPolicy.isBlocked(current)) throw BlockedUrlException(current)
            val connection = openConnection(current, referer, rangeOnly)
            try {
                val status = connection.responseCode
                if (status in 300..399 && status != HttpURLConnection.HTTP_NOT_MODIFIED) {
                    val location = connection.getHeaderField("Location")
                        ?: throw IOException("Redirect without Location header")
                    current = upgradeToHttps(URI(current).resolve(location.trim().replace(" ", "%20")).toString())
                    return@repeat
                }
                val contentType = connection.contentType
                val body = if (status in 200..299 && MediaTypes.isHtml(contentType)) {
                    readText(connection, contentType)
                } else {
                    null
                }
                return ProbeResponse(
                    finalUrl = current,
                    statusCode = status,
                    contentType = contentType,
                    contentLength = totalLength(connection, status),
                    contentDisposition = connection.getHeaderField("Content-Disposition"),
                    body = body,
                )
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    private fun openConnection(url: String, referer: String?, rangeOnly: Boolean): HttpURLConnection {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false // Followed manually so every hop is checked against UrlPolicy.
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.requestMethod = "GET"
        connection.setRequestProperty("User-Agent", userAgent)
        connection.setRequestProperty("Accept", "text/html,application/xhtml+xml,video/*;q=0.9,*/*;q=0.8")
        referer?.let { connection.setRequestProperty("Referer", it) }
        if (rangeOnly) connection.setRequestProperty("Range", "bytes=0-0")
        return connection
    }

    private fun totalLength(connection: HttpURLConnection, status: Int): Long? {
        if (status == HttpURLConnection.HTTP_PARTIAL) {
            // "Content-Range: bytes 0-0/12345"
            return connection.getHeaderField("Content-Range")?.substringAfterLast('/')?.trim()?.toLongOrNull()
        }
        return connection.contentLengthLong.takeIf { it >= 0 }
    }

    private fun readText(connection: HttpURLConnection, contentType: String?): String {
        val charset = contentType
            ?.split(';')
            ?.map { it.trim() }
            ?.firstOrNull { it.startsWith("charset=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.trim('"', ' ')
            ?.let { runCatching { Charset.forName(it) }.getOrNull() }
            ?: Charsets.UTF_8
        connection.inputStream.use { input ->
            val buffer = ByteArray(MAX_HTML_BYTES)
            var total = 0
            while (total < buffer.size) {
                val read = input.read(buffer, total, buffer.size - total)
                if (read < 0) break
                total += read
            }
            return String(buffer, 0, total, charset)
        }
    }

    private fun upgradeToHttps(url: String): String =
        if (url.startsWith("http://", ignoreCase = true)) "https://" + url.substring("http://".length) else url

    private companion object {
        const val MAX_REDIRECTS = 8
        const val TIMEOUT_MS = 15_000
        const val MAX_HTML_BYTES = 2 * 1024 * 1024
    }
}
