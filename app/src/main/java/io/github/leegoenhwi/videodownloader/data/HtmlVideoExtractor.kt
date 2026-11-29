package io.github.leegoenhwi.videodownloader.data

import java.net.URI

/**
 * Finds links to video files in a web page without running any of its scripts:
 * Open Graph / Twitter meta tags, `<video>`/`<source>` elements, JSON-LD `contentUrl`
 * and plain `<a href>` links that end in a video extension.
 */
object HtmlVideoExtractor {
    private const val MAX_RESULTS = 10

    private val metaTag = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val mediaTag = Regex("""<(?:video|source)\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val anchorTag = Regex("""<a\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val attribute = Regex("""([a-zA-Z_:][-a-zA-Z0-9_:.]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+))""")
    private val jsonContentUrl = Regex(""""contentUrl"\s*:\s*"((?:[^"\\]|\\.)*)"""")
    private val numericEntity = Regex("""&#(x[0-9a-fA-F]+|[0-9]+);""")

    private val videoMetaKeys = setOf("og:video", "og:video:url", "og:video:secure_url", "twitter:player:stream")

    fun extract(html: String, baseUrl: String): List<String> {
        val found = LinkedHashSet<String>()
        fun add(raw: String?) {
            if (found.size < MAX_RESULTS) resolve(raw, baseUrl)?.let(found::add)
        }

        for (match in metaTag.findAll(html)) {
            val attrs = attributes(match.value)
            val key = (attrs["property"] ?: attrs["name"] ?: attrs["itemprop"])?.lowercase()
            if (key in videoMetaKeys || key == "contenturl") add(attrs["content"])
        }
        for (match in mediaTag.findAll(html)) {
            val attrs = attributes(match.value)
            val type = attrs["type"]?.lowercase()
            if (type == null || type.startsWith("video/") || type.contains("mpegurl") || type.contains("dash")) {
                add(attrs["src"] ?: attrs["data-src"])
            }
        }
        for (match in jsonContentUrl.findAll(html)) {
            add(unescapeJson(match.groupValues[1]))
        }
        for (match in anchorTag.findAll(html)) {
            val href = attributes(match.value)["href"] ?: continue
            if (MediaTypes.hasVideoExtension(decodeEntities(href).trim())) add(href)
        }
        return found.toList()
    }

    private fun attributes(tag: String): Map<String, String> =
        attribute.findAll(tag).associate { m ->
            val value = m.groupValues[2].ifEmpty { m.groupValues[3].ifEmpty { m.groupValues[4] } }
            m.groupValues[1].lowercase() to value
        }

    private fun resolve(raw: String?, baseUrl: String): String? {
        val value = raw?.let(::decodeEntities)?.trim()?.replace(" ", "%20") ?: return null
        if (value.isEmpty()) return null
        val scheme = value.substringBefore(':', "").lowercase()
        if (scheme in setOf("data", "blob", "javascript", "mailto", "about")) return null
        val resolved = runCatching { URI(baseUrl).resolve(value) }.getOrNull() ?: return null
        if (resolved.scheme?.lowercase() !in setOf("http", "https") || resolved.host.isNullOrEmpty()) return null
        return resolved.toString()
    }

    private fun decodeEntities(value: String): String =
        value
            .replace(numericEntity) { m ->
                val code = m.groupValues[1]
                val codePoint = if (code.startsWith("x")) code.drop(1).toIntOrNull(16) else code.toIntOrNull()
                codePoint?.takeIf(Character::isValidCodePoint)?.let { String(Character.toChars(it)) } ?: m.value
            }
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")

    private fun unescapeJson(value: String): String {
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (val next = value[i + 1]) {
                    'u' -> {
                        val hex = value.substring(i + 2, minOf(i + 6, value.length))
                        val code = hex.takeIf { it.length == 4 }?.toIntOrNull(16)
                        if (code != null) {
                            out.append(code.toChar())
                            i += 6
                            continue
                        }
                        out.append(next)
                    }
                    'n', 'r', 't' -> Unit
                    else -> out.append(next)
                }
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }
}
