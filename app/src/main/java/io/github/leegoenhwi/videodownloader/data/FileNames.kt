package io.github.leegoenhwi.videodownloader.data

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.Charset
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object FileNames {
    private const val MAX_STEM_LENGTH = 100
    // '#' and '%' are also replaced: DownloadManager appends the name to a file URI without encoding it.
    private val illegalCharacters = Regex("""[\\/:*?"<>|#%\u0000-\u001F\u007F]""")
    private val whitespace = Regex("""\s+""")
    private val extendedFilename = Regex("""filename\*\s*=\s*([^']*)'[^']*'([^;]+)""", RegexOption.IGNORE_CASE)
    private val quotedFilename = Regex("""filename\s*=\s*"((?:[^"\\]|\\.)*)"""", RegexOption.IGNORE_CASE)
    private val plainFilename = Regex("""filename\s*=\s*([^;"]+)""", RegexOption.IGNORE_CASE)

    /** Extensions of server-side scripts that never describe the actual file type. */
    private val scriptExtensions = setOf("php", "asp", "aspx", "jsp", "html", "htm", "cgi", "do", "action", "py")

    private val timestampFormat = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    fun timestamp(): String = LocalDateTime.now().format(timestampFormat)

    /**
     * Picks a safe, readable file name for a download.
     * Order: Content-Disposition header, then the URL's last path segment, then "video_<timestamp>".
     * The extension always matches a video type so gallery and player apps recognise the file.
     */
    fun choose(
        url: String,
        contentDisposition: String?,
        mimeType: String?,
        timestamp: () -> String = ::timestamp,
    ): String {
        val raw = fromContentDisposition(contentDisposition) ?: fromUrl(url)
        val sanitized = raw?.let(::sanitize)?.takeIf { it.isNotEmpty() && it.trim('.', '_').isNotEmpty() }
        var name = sanitized ?: "video_${timestamp()}"

        val currentExtension = extensionOf(name)
        if (currentExtension == null || currentExtension !in MediaTypes.videoExtensions) {
            val extension = MediaTypes.extensionFor(mimeType) ?: "mp4"
            name = if (currentExtension != null && currentExtension in scriptExtensions) {
                "${name.substringBeforeLast('.')}.$extension"
            } else {
                "$name.$extension"
            }
        }
        return limitLength(name)
    }

    fun fromContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        extendedFilename.find(header)?.let { match ->
            val charset = runCatching { Charset.forName(match.groupValues[1].ifBlank { "UTF-8" }) }
                .getOrDefault(Charsets.UTF_8)
            val decoded = percentDecode(match.groupValues[2].trim(), charset)
            if (decoded != null) return lastPathPart(decoded)
        }
        quotedFilename.find(header)?.let { match ->
            return lastPathPart(match.groupValues[1].replace(Regex("""\\(.)"""), "$1"))
        }
        plainFilename.find(header)?.let { match -> return lastPathPart(match.groupValues[1].trim()) }
        return null
    }

    fun fromUrl(url: String): String? {
        val path = runCatching { URI(url).rawPath }.getOrNull() ?: return null
        val segment = path.trimEnd('/').substringAfterLast('/')
        if (segment.isEmpty()) return null
        return percentDecode(segment, Charsets.UTF_8) ?: segment
    }

    fun sanitize(name: String): String {
        val cleaned = name
            .replace(illegalCharacters, "_")
            .replace(whitespace, " ")
            .trim()
            .trim('.', ' ')
        return cleaned
    }

    fun extensionOf(name: String): String? {
        if (!name.contains('.')) return null
        val extension = name.substringAfterLast('.')
        return extension.lowercase().takeIf { it.isNotEmpty() && it.length <= 5 && it.all(Char::isLetterOrDigit) }
    }

    private fun limitLength(name: String): String {
        val extension = extensionOf(name) ?: return name.take(MAX_STEM_LENGTH)
        val stem = name.substringBeforeLast('.')
        if (stem.length <= MAX_STEM_LENGTH) return name
        return "${stem.take(MAX_STEM_LENGTH).trimEnd()}.$extension"
    }

    private fun lastPathPart(value: String): String = value.substringAfterLast('/').substringAfterLast('\\')

    // URLDecoder treats '+' as a space, which is only right for form data, not paths.
    private fun percentDecode(value: String, charset: Charset): String? =
        runCatching { URLDecoder.decode(value.replace("+", "%2B"), charset.name()) }.getOrNull()
}
