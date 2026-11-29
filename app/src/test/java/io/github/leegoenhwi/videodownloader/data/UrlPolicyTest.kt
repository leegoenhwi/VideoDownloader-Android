package io.github.leegoenhwi.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlPolicyTest {
    @Test
    fun blocksYouTubeAndItsSubdomains() {
        listOf(
            "https://www.youtube.com/watch?v=abc",
            "https://m.youtube.com/shorts/abc",
            "https://music.youtube.com/watch?v=abc",
            "https://youtu.be/abc",
            "https://YOUTUBE.COM/",
            "https://www.youtube.com./watch?v=abc",
            "https://www.youtube-nocookie.com/embed/abc",
            "https://rr3---sn-abc.googlevideo.com/videoplayback?id=1",
            "https://i.ytimg.com/vi/abc/hq.jpg",
        ).forEach { assertTrue(it, UrlPolicy.isBlocked(it)) }
    }

    @Test
    fun doesNotBlockLookalikeOrUnrelatedDomains() {
        listOf(
            "https://notyoutube.com/video.mp4",
            "https://youtube.com.example.org/video.mp4",
            "https://example.com/youtube.com/video.mp4",
            "https://cdn.example.com/clip.mp4",
        ).forEach { assertFalse(it, UrlPolicy.isBlocked(it)) }
    }

    @Test
    fun hostOfHandlesBadInput() {
        assertEquals("example.com", UrlPolicy.hostOf("https://Example.COM/a"))
        assertNull(UrlPolicy.hostOf("not a url"))
    }
}
