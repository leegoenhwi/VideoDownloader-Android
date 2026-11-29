package io.github.leegoenhwi.videodownloader.data

import java.io.IOException

data class VideoCandidate(
    val url: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long?,
    /** Page the link was found on; sent as Referer because many hosts require it. */
    val referer: String?,
)

enum class FailureReason {
    INVALID_URL,
    BLOCKED_SITE,
    STREAMING_NOT_SUPPORTED,
    NO_VIDEO_FOUND,
    HTTP_ERROR,
    NETWORK_ERROR,
}

sealed interface ResolveResult {
    data class Found(val candidates: List<VideoCandidate>) : ResolveResult
    data class Failed(val reason: FailureReason) : ResolveResult
}

/**
 * Works out what can be downloaded from a URL:
 * a direct video file, or the video files linked from a web page.
 */
class VideoResolver(
    private val http: HttpProbe,
    private val timestamp: () -> String = FileNames::timestamp,
) {
    fun resolve(input: String): ResolveResult {
        val url = UrlInput.normalize(input) ?: return ResolveResult.Failed(FailureReason.INVALID_URL)
        if (UrlPolicy.isBlocked(url)) return ResolveResult.Failed(FailureReason.BLOCKED_SITE)
        if (MediaTypes.isStreaming(null, url)) return ResolveResult.Failed(FailureReason.STREAMING_NOT_SUPPORTED)

        val response = try {
            http.probe(url, referer = null, rangeOnly = false)
        } catch (_: BlockedUrlException) {
            return ResolveResult.Failed(FailureReason.BLOCKED_SITE)
        } catch (_: IOException) {
            return ResolveResult.Failed(FailureReason.NETWORK_ERROR)
        }

        return when (val outcome = classify(response, referer = null)) {
            is Outcome.Direct -> ResolveResult.Found(listOf(outcome.candidate))
            is Outcome.Page -> resolvePage(response.finalUrl, outcome.html)
            is Outcome.Failure -> ResolveResult.Failed(outcome.reason)
        }
    }

    private fun resolvePage(pageUrl: String, html: String): ResolveResult {
        val links = HtmlVideoExtractor.extract(html, pageUrl)
        if (links.isEmpty()) return ResolveResult.Failed(FailureReason.NO_VIDEO_FOUND)

        val candidates = LinkedHashMap<String, VideoCandidate>()
        var sawBlocked = false
        var sawStreaming = false
        for (link in links.take(MAX_LINKS_TO_PROBE)) {
            if (UrlPolicy.isBlocked(link)) {
                sawBlocked = true
                continue
            }
            if (MediaTypes.isStreaming(null, link)) {
                sawStreaming = true
                continue
            }
            val response = try {
                http.probe(link, referer = pageUrl, rangeOnly = true)
            } catch (_: BlockedUrlException) {
                sawBlocked = true
                continue
            } catch (_: IOException) {
                continue
            }
            when (val outcome = classify(response, referer = pageUrl)) {
                is Outcome.Direct -> candidates.putIfAbsent(outcome.candidate.url, outcome.candidate)
                is Outcome.Failure -> if (outcome.reason == FailureReason.STREAMING_NOT_SUPPORTED) sawStreaming = true
                is Outcome.Page -> Unit // Only one level deep: a page linking to a page is not followed.
            }
        }
        return when {
            candidates.isNotEmpty() -> ResolveResult.Found(candidates.values.toList())
            sawBlocked -> ResolveResult.Failed(FailureReason.BLOCKED_SITE)
            sawStreaming -> ResolveResult.Failed(FailureReason.STREAMING_NOT_SUPPORTED)
            else -> ResolveResult.Failed(FailureReason.NO_VIDEO_FOUND)
        }
    }

    private fun classify(response: ProbeResponse, referer: String?): Outcome {
        if (response.statusCode !in 200..299) return Outcome.Failure(FailureReason.HTTP_ERROR)
        if (UrlPolicy.isBlocked(response.finalUrl)) return Outcome.Failure(FailureReason.BLOCKED_SITE)

        val mime = MediaTypes.normalize(response.contentType)
        if (MediaTypes.isStreaming(mime, response.finalUrl)) {
            return Outcome.Failure(FailureReason.STREAMING_NOT_SUPPORTED)
        }

        val dispositionName = FileNames.fromContentDisposition(response.contentDisposition)
        val extension = dispositionName?.let(FileNames::extensionOf) ?: MediaTypes.pathExtension(response.finalUrl)
        val videoMime = when {
            MediaTypes.isVideo(mime) -> mime
            MediaTypes.isGenericBinary(mime) -> MediaTypes.mimeForExtension(extension)
            else -> null
        }
        if (videoMime != null) {
            val fileName = FileNames.choose(response.finalUrl, response.contentDisposition, videoMime, timestamp)
            return Outcome.Direct(
                VideoCandidate(
                    url = response.finalUrl,
                    fileName = fileName,
                    mimeType = videoMime,
                    sizeBytes = response.contentLength?.takeIf { it > 0 },
                    referer = referer,
                ),
            )
        }
        if (MediaTypes.isHtml(mime) && response.body != null) return Outcome.Page(response.body)
        return Outcome.Failure(FailureReason.NO_VIDEO_FOUND)
    }

    private sealed interface Outcome {
        data class Direct(val candidate: VideoCandidate) : Outcome
        data class Page(val html: String) : Outcome
        data class Failure(val reason: FailureReason) : Outcome
    }

    private companion object {
        const val MAX_LINKS_TO_PROBE = 6
    }
}
