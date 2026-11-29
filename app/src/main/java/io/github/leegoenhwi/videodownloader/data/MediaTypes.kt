package io.github.leegoenhwi.videodownloader.data

import java.net.URI

object MediaTypes {
    private val extensionByMime = mapOf(
        "video/mp4" to "mp4",
        "video/webm" to "webm",
        "video/x-matroska" to "mkv",
        "video/quicktime" to "mov",
        "video/3gpp" to "3gp",
        "video/3gpp2" to "3g2",
        "video/x-m4v" to "m4v",
        "video/x-msvideo" to "avi",
        "video/mpeg" to "mpg",
        "video/mp2t" to "ts",
        "video/x-flv" to "flv",
        "video/ogg" to "ogv",
        "video/x-ms-wmv" to "wmv",
    )
    private val mimeByExtension: Map<String, String> =
        extensionByMime.entries.associate { (mime, ext) -> ext to mime } +
            mapOf("mpeg" to "video/mpeg", "ogg" to "video/ogg")

    val videoExtensions: Set<String> = mimeByExtension.keys

    private val hlsTypes = setOf(
        "application/vnd.apple.mpegurl",
        "application/x-mpegurl",
        "audio/mpegurl",
        "audio/x-mpegurl",
    )
    private val genericBinaryTypes = setOf(
        "application/octet-stream",
        "binary/octet-stream",
        "application/force-download",
        "application/download",
    )

    /** "Video/MP4; codecs=avc1" -> "video/mp4". */
    fun normalize(contentType: String?): String? =
        contentType?.substringBefore(';')?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

    fun extensionFor(mimeType: String?): String? = extensionByMime[normalize(mimeType)]

    fun mimeForExtension(extension: String?): String? = extension?.lowercase()?.let(mimeByExtension::get)

    fun isVideo(mimeType: String?): Boolean = normalize(mimeType)?.startsWith("video/") == true

    fun isHtml(mimeType: String?): Boolean =
        normalize(mimeType).let { it == "text/html" || it == "application/xhtml+xml" }

    fun isGenericBinary(mimeType: String?): Boolean = normalize(mimeType).let { it == null || it in genericBinaryTypes }

    /** HLS/DASH manifests: the video is split into many segments and can't be saved as one file. */
    fun isStreaming(mimeType: String?, url: String): Boolean {
        val mime = normalize(mimeType)
        if (mime in hlsTypes || mime == "application/dash+xml") return true
        val extension = pathExtension(url)
        return extension == "m3u8" || extension == "mpd"
    }

    fun hasVideoExtension(url: String): Boolean = pathExtension(url) in videoExtensions

    /** Lower-case extension of the URL's last path segment, ignoring query and fragment. */
    fun pathExtension(url: String): String? {
        val path = runCatching { URI(url).rawPath }.getOrNull()
            ?: url.substringBefore('#').substringBefore('?')
        val lastSegment = path.substringAfterLast('/')
        if (!lastSegment.contains('.')) return null
        return lastSegment.substringAfterLast('.').lowercase().takeIf { it.isNotEmpty() }
    }
}
