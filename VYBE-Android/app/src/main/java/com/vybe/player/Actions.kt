package com.vybe.player

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.ContextCompat

/** Coloca um video/musica na fila de downloads com o formato e a qualidade escolhidos na aba Baixar. */
fun enqueueDownload(context: Context, url: String, title: String, format: String = Prefs.format(context)) {
    val quality = if (format == "mp4") Prefs.mp4Height(context) else Prefs.mp3Kbps(context)
    val intent = Intent(context, DownloadService::class.java)
        .putExtra(DownloadService.EXTRA_URL, url)
        .putExtra(DownloadService.EXTRA_TITLE, title)
        .putExtra(DownloadService.EXTRA_WHOLE, false)
        .putExtra(DownloadService.EXTRA_SUBFOLDER, true)
        .putExtra(DownloadService.EXTRA_FORMAT, format)
        .putExtra(DownloadService.EXTRA_QUALITY, quality)
        .putExtra(DownloadService.EXTRA_SUBTITLES, Prefs.subtitles(context))
    ContextCompat.startForegroundService(context, intent)
    Toast.makeText(context, "Na fila de downloads (${format.uppercase()}).", Toast.LENGTH_SHORT).show()
}

fun compactCount(n: Long): String = when {
    n >= 1_000_000 -> "%.1f mi".format(n / 1_000_000.0)
    n >= 1_000 -> "${n / 1_000} mil"
    else -> "$n"
}

fun formatSize(bytes: Long): String =
    if (bytes >= 1_048_576) "%.1f MB".format(bytes / 1_048_576.0) else "%.0f KB".format(bytes / 1024.0)
