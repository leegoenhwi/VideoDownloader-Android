package io.github.leegoenhwi.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlInputTest {
    @Test
    fun extractsUrlFromSharedText() {
        assertEquals(
            "https://example.com/v/clip.mp4",
            UrlInput.normalize("Check this out: https://example.com/v/clip.mp4. So good!"),
        )
    }

    @Test
    fun upgradesHttpToHttps() {
        assertEquals("https://example.com/a.mp4", UrlInput.normalize("http://example.com/a.mp4"))
        assertEquals("https://example.com/a.mp4", UrlInput.normalize("HTTP://example.com/a.mp4"))
    }

    @Test
    fun addsSchemeToBareAddress() {
        assertEquals("https://example.com/a.mp4", UrlInput.normalize("  example.com/a.mp4  "))
    }

    @Test
    fun stripsUnbalancedClosingParenthesis() {
        assertEquals("https://example.com/a.mp4", UrlInput.normalize("(see https://example.com/a.mp4)"))
        assertEquals(
            "https://en.example.org/wiki/Clip_(film)",
            UrlInput.normalize("https://en.example.org/wiki/Clip_(film)"),
        )
    }

    @Test
    fun rejectsTextWithoutAddress() {
        assertNull(UrlInput.normalize(""))
        assertNull(UrlInput.normalize("hello world"))
        assertNull(UrlInput.normalize("https://localhost/a.mp4"))
        assertNull(UrlInput.normalize("ftp://example.com/a.mp4"))
    }
}
