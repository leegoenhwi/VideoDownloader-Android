package io.github.leegoenhwi.videodownloader.data

import java.net.URI

/** Turns what the user typed or shared ("Look at this: http://…") into a clean HTTPS URL. */
object UrlInput {
    private val urlInText = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val trailingPunctuation = charArrayOf('.', ',', '!', '?', ';', ':', '"', '\'')

    /**
     * Returns the first web address in [text], or null if there is none.
     * Plain HTTP is upgraded to HTTPS: the app does not allow cleartext traffic.
     */
    fun normalize(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null

        var candidate = urlInText.find(trimmed)?.value
            ?: trimmed.takeIf { looksLikeBareAddress(it) }?.let { "https://$it" }
            ?: return null

        candidate = candidate.trimEnd(*trailingPunctuation)
        if (candidate.endsWith(')') && !candidate.contains('(')) candidate = candidate.dropLast(1)
        if (candidate.startsWith("http://", ignoreCase = true)) {
            candidate = "https://" + candidate.substring("http://".length)
        } else if (candidate.startsWith("https://", ignoreCase = true)) {
            candidate = "https://" + candidate.substring("https://".length)
        }

        val host = runCatching { URI(candidate).host }.getOrNull()
        return candidate.takeIf { !host.isNullOrBlank() && host.contains('.') }
    }

    private fun looksLikeBareAddress(text: String): Boolean =
        !text.contains(' ') && !text.contains("://") &&
            text.substringBefore('/').let { host -> host.contains('.') && !host.startsWith('.') }
}
