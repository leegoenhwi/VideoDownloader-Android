package io.github.leegoenhwi.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNamesTest {
    private val fixedTime = { "20261129_120000" }

    @Test
    fun prefersContentDispositionFilename() {
        assertEquals(
            "holiday clip.mp4",
            FileNames.choose("https://example.com/dl?id=1", "attachment; filename=\"holiday clip.mp4\"", "video/mp4", fixedTime),
        )
    }

    @Test
    fun decodesRfc5987Filename() {
        assertEquals(
            "여행 영상.mp4",
            FileNames.fromContentDisposition("attachment; filename*=UTF-8''%EC%97%AC%ED%96%89%20%EC%98%81%EC%83%81.mp4"),
        )
    }

    @Test
    fun usesDecodedUrlSegmentAndKeepsPlusSigns() {
        assertEquals(
            "a+b clip.webm",
            FileNames.choose("https://example.com/media/a+b%20clip.webm?token=x", null, "video/webm", fixedTime),
        )
    }

    @Test
    fun addsExtensionFromMimeType() {
        assertEquals("stream.mkv", FileNames.choose("https://example.com/stream", null, "video/x-matroska", fixedTime))
        assertEquals("watch.mp4", FileNames.choose("https://example.com/watch.php?v=1", null, "video/mp4", fixedTime))
        assertEquals("episode.1.mp4", FileNames.choose("https://example.com/episode.1", null, null, fixedTime))
    }

    @Test
    fun fallsBackToTimestamp() {
        assertEquals("video_20261129_120000.mp4", FileNames.choose("https://example.com/", null, "video/mp4", fixedTime))
    }

    @Test
    fun removesPathTraversalAndIllegalCharacters() {
        val name = FileNames.choose(
            "https://example.com/x",
            "attachment; filename=\"../../etc/pa:ss*wd?.mp4\"",
            "video/mp4",
            fixedTime,
        )
        assertEquals("pa_ss_wd_.mp4", name)
        assertEquals(
            "part_1 100_.mp4",
            FileNames.choose("https://example.com/x", "attachment; filename=\"part#1 100%.mp4\"", null, fixedTime),
        )
        assertEquals("video_20261129_120000.mp4", FileNames.choose("https://example.com/..", null, "video/mp4", fixedTime))
    }

    @Test
    fun limitsLengthButKeepsExtension() {
        val name = FileNames.choose("https://example.com/${"a".repeat(300)}.mp4", null, "video/mp4", fixedTime)
        assertTrue(name.endsWith(".mp4"))
        assertEquals(104, name.length)
    }
}
