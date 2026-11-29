package io.github.leegoenhwi.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class VideoResolverTest {
    private class FakeHttp(private val routes: Map<String, () -> ProbeResponse>) : HttpProbe {
        val requested = mutableListOf<String>()
        override fun probe(url: String, referer: String?, rangeOnly: Boolean): ProbeResponse {
            requested += url
            return routes[url]?.invoke() ?: throw IOException("no route for $url")
        }
    }

    private fun response(
        url: String,
        type: String?,
        length: Long? = null,
        body: String? = null,
        status: Int = 200,
        disposition: String? = null,
    ) = ProbeResponse(url, status, type, length, disposition, body)

    private fun resolver(http: HttpProbe) = VideoResolver(http) { "20261129_120000" }

    @Test
    fun directVideoFile() {
        val url = "https://cdn.example/movie.mp4"
        val http = FakeHttp(mapOf(url to { response(url, "video/mp4", 1_000) }))
        val result = resolver(http).resolve(url)
        assertEquals(
            ResolveResult.Found(listOf(VideoCandidate(url, "movie.mp4", "video/mp4", 1_000, null))),
            result,
        )
    }

    @Test
    fun octetStreamWithVideoFilenameIsAccepted() {
        val url = "https://cdn.example/get?id=7"
        val http = FakeHttp(
            mapOf(url to { response(url, "application/octet-stream", disposition = "attachment; filename=talk.webm") }),
        )
        val result = resolver(http).resolve(url) as ResolveResult.Found
        assertEquals("video/webm", result.candidates.single().mimeType)
        assertEquals("talk.webm", result.candidates.single().fileName)
    }

    @Test
    fun youTubeIsRejectedWithoutAnyNetworkRequest() {
        val http = FakeHttp(emptyMap())
        val result = resolver(http).resolve("Watch https://youtu.be/abc123")
        assertEquals(ResolveResult.Failed(FailureReason.BLOCKED_SITE), result)
        assertTrue(http.requested.isEmpty())
    }

    @Test
    fun redirectToBlockedSiteIsRejected() {
        val url = "https://short.example/x"
        val http = HttpProbe { _, _, _ -> throw BlockedUrlException("https://www.youtube.com/watch?v=1") }
        assertEquals(ResolveResult.Failed(FailureReason.BLOCKED_SITE), resolver(http).resolve(url))
    }

    @Test
    fun pageWithVideosReturnsEachPlayableCandidate() {
        val page = "https://site.example/post"
        val html = """
            <meta property="og:video" content="https://www.youtube.com/embed/abc">
            <video src="/v/one.mp4"></video>
            <a href="/v/two.webm">two</a>
            <a href="/v/broken.mp4">broken</a>
        """.trimIndent()
        val http = FakeHttp(
            mapOf(
                page to { response(page, "text/html; charset=utf-8", body = html) },
                "https://site.example/v/one.mp4" to { response("https://site.example/v/one.mp4", "video/mp4", 10) },
                "https://site.example/v/two.webm" to { response("https://site.example/v/two.webm", "video/webm", 20) },
                "https://site.example/v/broken.mp4" to { response("https://site.example/v/broken.mp4", "text/html", status = 404) },
            ),
        )
        val result = resolver(http).resolve(page) as ResolveResult.Found
        assertEquals(listOf("one.mp4", "two.webm"), result.candidates.map { it.fileName })
        assertTrue(result.candidates.all { it.referer == page })
        assertTrue(http.requested.none { UrlPolicy.isBlocked(it) })
    }

    @Test
    fun pageWithOnlyBlockedEmbedsReportsBlockedSite() {
        val page = "https://site.example/post"
        val html = """<meta property="og:video" content="https://www.youtube.com/embed/abc">"""
        val http = FakeHttp(mapOf(page to { response(page, "text/html", body = html) }))
        assertEquals(ResolveResult.Failed(FailureReason.BLOCKED_SITE), resolver(http).resolve(page))
    }

    @Test
    fun streamingManifestsAreReported() {
        val http = FakeHttp(emptyMap())
        assertEquals(
            ResolveResult.Failed(FailureReason.STREAMING_NOT_SUPPORTED),
            resolver(http).resolve("https://cdn.example/live/index.m3u8"),
        )

        val url = "https://cdn.example/play"
        val http2 = FakeHttp(mapOf(url to { response(url, "application/vnd.apple.mpegurl") }))
        assertEquals(ResolveResult.Failed(FailureReason.STREAMING_NOT_SUPPORTED), resolver(http2).resolve(url))
    }

    @Test
    fun errorsAreClassified() {
        val url = "https://cdn.example/a.mp4"
        assertEquals(
            ResolveResult.Failed(FailureReason.HTTP_ERROR),
            resolver(FakeHttp(mapOf(url to { response(url, "text/html", status = 403) }))).resolve(url),
        )
        assertEquals(ResolveResult.Failed(FailureReason.NETWORK_ERROR), resolver(FakeHttp(emptyMap())).resolve(url))
        assertEquals(ResolveResult.Failed(FailureReason.INVALID_URL), resolver(FakeHttp(emptyMap())).resolve("hello"))

        val page = "https://site.example/"
        assertEquals(
            ResolveResult.Failed(FailureReason.NO_VIDEO_FOUND),
            resolver(FakeHttp(mapOf(page to { response(page, "text/html", body = "<p>hi</p>") }))).resolve(page),
        )
        val image = "https://site.example/a.png"
        assertEquals(
            ResolveResult.Failed(FailureReason.NO_VIDEO_FOUND),
            resolver(FakeHttp(mapOf(image to { response(image, "image/png") }))).resolve(image),
        )
    }
}
