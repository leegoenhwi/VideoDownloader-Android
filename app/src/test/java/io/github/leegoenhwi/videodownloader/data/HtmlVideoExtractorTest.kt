package io.github.leegoenhwi.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlVideoExtractorTest {
    private val base = "https://site.example/articles/post.html"

    @Test
    fun findsOpenGraphAndTwitterVideos() {
        val html = """
            <meta property="og:video:secure_url" content="https://cdn.example/a.mp4?x=1&amp;y=2">
            <meta name='twitter:player:stream' content='/media/b.mp4'>
            <meta property="og:image" content="https://cdn.example/poster.jpg">
        """.trimIndent()
        assertEquals(
            listOf("https://cdn.example/a.mp4?x=1&y=2", "https://site.example/media/b.mp4"),
            HtmlVideoExtractor.extract(html, base),
        )
    }

    @Test
    fun findsVideoAndSourceTagsAndResolvesRelativeUrls() {
        val html = """
            <video controls src="clip.webm"></video>
            <video><source src="//cdn.example/c.mp4" type="video/mp4"><source src="audio.ogg" type="audio/ogg"></video>
            <picture><source srcset="x.webp" type="image/webp"></picture>
        """.trimIndent()
        assertEquals(
            listOf("https://site.example/articles/clip.webm", "https://cdn.example/c.mp4"),
            HtmlVideoExtractor.extract(html, base),
        )
    }

    @Test
    fun findsJsonLdContentUrlAndVideoLinks() {
        val html = """
            <script type="application/ld+json">{"@type":"VideoObject","contentUrl":"https:\/\/cdn.example\/d.mp4"}</script>
            <a href="/files/e.MOV">Download</a>
            <a href="/about">About</a>
        """.trimIndent()
        assertEquals(
            listOf("https://cdn.example/d.mp4", "https://site.example/files/e.MOV"),
            HtmlVideoExtractor.extract(html, base),
        )
    }

    @Test
    fun ignoresBlobDataAndDuplicates() {
        val html = """
            <video src="blob:https://site.example/123"></video>
            <video src="data:video/mp4;base64,AAAA"></video>
            <video src="https://cdn.example/f.mp4"></video>
            <a href="https://cdn.example/f.mp4">same</a>
        """.trimIndent()
        assertEquals(listOf("https://cdn.example/f.mp4"), HtmlVideoExtractor.extract(html, base))
    }

    @Test
    fun returnsNothingForPlainPage() {
        assertTrue(HtmlVideoExtractor.extract("<html><body><p>Hello</p></body></html>", base).isEmpty())
    }
}
