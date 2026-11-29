package io.github.leegoenhwi.videodownloader.data

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import androidx.core.net.toUri

enum class DownloadStatus { PENDING, RUNNING, PAUSED, SUCCESSFUL, FAILED }

data class DownloadItem(
    val id: Long,
    val title: String,
    val status: DownloadStatus,
    val downloadedBytes: Long,
    val totalBytes: Long?,
    val mimeType: String?,
    val lastModified: Long,
)

/**
 * Uses the system DownloadManager: it keeps downloading in the background, survives
 * process death, shows its own notification and needs no foreground service.
 * Files go to the shared Movies/VideoDownloader folder.
 */
class DownloadRepository(context: Context) {
    private val downloadManager = context.getSystemService(DownloadManager::class.java)

    fun enqueue(candidate: VideoCandidate, userAgent: String): Long {
        val request = DownloadManager.Request(candidate.url.toUri())
            .setTitle(candidate.fileName)
            .setDescription(UrlPolicy.hostOf(candidate.url).orEmpty())
            .setMimeType(candidate.mimeType)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "$FOLDER/${candidate.fileName}")
            .addRequestHeader("User-Agent", userAgent)
        candidate.referer?.let { request.addRequestHeader("Referer", it) }
        return downloadManager.enqueue(request)
    }

    /** Downloads started by this app (DownloadManager only returns the caller's own), newest first. */
    fun query(): List<DownloadItem> {
        val items = mutableListOf<DownloadItem>()
        downloadManager.query(DownloadManager.Query())?.use { cursor ->
            val columns = Columns(cursor)
            while (cursor.moveToNext()) items += columns.read(cursor)
        }
        return items.sortedByDescending { it.id }
    }

    /** Cancels the download if it is running and deletes the file if it finished. */
    fun remove(id: Long) {
        downloadManager.remove(id)
    }

    fun contentUri(id: Long): Uri? = downloadManager.getUriForDownloadedFile(id)

    private class Columns(cursor: Cursor) {
        private val id = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
        private val title = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)
        private val status = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
        private val downloaded = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
        private val total = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
        private val mediaType = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE)
        private val modified = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP)

        fun read(cursor: Cursor) = DownloadItem(
            id = cursor.getLong(id),
            title = cursor.getString(title).orEmpty(),
            status = when (cursor.getInt(status)) {
                DownloadManager.STATUS_RUNNING -> DownloadStatus.RUNNING
                DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
                DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.SUCCESSFUL
                DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
                else -> DownloadStatus.PENDING
            },
            downloadedBytes = cursor.getLong(downloaded).coerceAtLeast(0),
            totalBytes = cursor.getLong(total).takeIf { it > 0 },
            mimeType = cursor.getString(mediaType),
            lastModified = cursor.getLong(modified),
        )
    }

    companion object {
        const val FOLDER = "VideoDownloader"
    }
}
