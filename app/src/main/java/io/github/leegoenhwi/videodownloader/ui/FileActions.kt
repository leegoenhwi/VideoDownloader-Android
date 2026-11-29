package io.github.leegoenhwi.videodownloader.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.net.toUri
import io.github.leegoenhwi.videodownloader.R

object AppLinks {
    /** Must stay reachable while the app is on Google Play (Play Console → App content → Privacy policy). */
    const val PRIVACY_POLICY = "https://leegoenhwi.github.io/VideoDownloader-Android/privacy-policy"
}

fun openFile(context: Context, uri: Uri, mimeType: String?) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mimeType ?: "video/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startOrToast(context, intent)
}

fun shareFile(context: Context, uri: Uri, mimeType: String?) {
    val send = Intent(Intent.ACTION_SEND)
        .setType(mimeType ?: "video/*")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startOrToast(context, Intent.createChooser(send, null))
}

fun openWebPage(context: Context, url: String) {
    startOrToast(context, Intent(Intent.ACTION_VIEW, url.toUri()))
}

private fun startOrToast(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
    }
}
