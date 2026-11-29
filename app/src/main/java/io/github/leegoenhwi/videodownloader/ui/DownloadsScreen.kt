package io.github.leegoenhwi.videodownloader.ui

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.leegoenhwi.videodownloader.R
import io.github.leegoenhwi.videodownloader.data.DownloadItem
import io.github.leegoenhwi.videodownloader.data.DownloadStatus

@Composable
fun DownloadsScreen(
    items: List<DownloadItem>,
    onOpen: (DownloadItem) -> Unit,
    onShare: (DownloadItem) -> Unit,
    onDelete: (DownloadItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<DownloadItem?>(null) }

    if (items.isEmpty()) {
        Box(modifier = modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.downloads_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    } else {
        LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(items, key = { it.id }) { item ->
                DownloadRow(
                    item = item,
                    onOpen = { onOpen(item) },
                    onShare = { onShare(item) },
                    onDelete = { pendingDelete = item },
                )
                HorizontalDivider()
            }
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_body, item.title)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(item)
                    pendingDelete = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun DownloadRow(
    item: DownloadItem,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val done = item.status == DownloadStatus.SUCCESSFUL
    fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)

    ListItem(
        modifier = if (done) Modifier.clickable(onClick = onOpen) else Modifier,
        leadingContent = {
            Icon(
                imageVector = if (item.status == DownloadStatus.FAILED) Icons.Outlined.ErrorOutline else Icons.Outlined.Movie,
                contentDescription = null,
                tint = if (item.status == DownloadStatus.FAILED) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val status = when (item.status) {
                    DownloadStatus.PENDING -> stringResource(R.string.status_pending)
                    DownloadStatus.PAUSED -> stringResource(R.string.status_paused)
                    DownloadStatus.FAILED -> stringResource(R.string.status_failed)
                    DownloadStatus.RUNNING -> {
                        val progress = item.totalBytes?.let { "${size(item.downloadedBytes)} / ${size(it)}" }
                            ?: size(item.downloadedBytes)
                        "${stringResource(R.string.status_running)} · $progress"
                    }
                    DownloadStatus.SUCCESSFUL -> {
                        val date = DateUtils.getRelativeTimeSpanString(
                            item.lastModified,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS,
                        )
                        listOfNotNull(
                            stringResource(R.string.status_done),
                            item.totalBytes?.let(::size),
                            date.toString(),
                        ).joinToString(" · ")
                    }
                }
                Text(status, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.PENDING) {
                    val total = item.totalBytes
                    if (total != null && item.status == DownloadStatus.RUNNING) {
                        LinearProgressIndicator(
                            progress = { (item.downloadedBytes.toFloat() / total).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        trailingContent = {
            Row {
                if (done) {
                    IconButton(onClick = onShare) {
                        Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.share))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete))
                    }
                } else {
                    IconButton(onClick = onDelete) {
                        val label = if (item.status == DownloadStatus.FAILED) R.string.delete else R.string.cancel
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(label))
                    }
                }
            }
        },
    ) {
        Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
