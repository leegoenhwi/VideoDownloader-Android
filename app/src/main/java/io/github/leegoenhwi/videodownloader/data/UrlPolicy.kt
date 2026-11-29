package io.github.leegoenhwi.videodownloader.data

import java.net.URI

/**
 * Sites whose terms of service forbid downloading.
 *
 * Google Play removes apps that download from YouTube (Intellectual Property policy),
 * so every URL the app touches — the one the user enters, every redirect hop and
 * every video link found on a page — is checked here first.
 */
object UrlPolicy {
    private val blockedDomains = setOf(
        "youtube.com",
        "youtu.be",
        "youtube-nocookie.com",
        "youtubekids.com",
        "googlevideo.com",
        "ytimg.com",
    )

    fun isBlocked(url: String): Boolean {
        val host = hostOf(url) ?: return false
        return blockedDomains.any { host == it || host.endsWith(".$it") }
    }

    fun hostOf(url: String): String? =
        runCatching { URI(url).host }.getOrNull()
            ?.lowercase()
            ?.trimEnd('.')
            ?.takeIf { it.isNotEmpty() }
}
