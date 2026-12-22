package com.vybe.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID

/** Roda a fila de downloads em primeiro plano para o Android nao matar tudo com a tela apagada. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var worker: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            // cancela so o download atual; a fila segue para o proximo
            try { YoutubeDL.getInstance().destroyProcessById(Downloader.PROCESS_ID) } catch (_: Exception) {}
            DownloadState.add("Download cancelado.")
            return START_NOT_STICKY
        }
        // quem usa startForegroundService precisa chamar startForeground logo, senao o Android derruba o app
        startAsForeground()
        jobFrom(intent)?.let { Downloader.enqueue(it) }
        if (worker?.isActive == true) return START_NOT_STICKY // a fila ja esta rodando: o item entra no fim dela
        if (Downloader.queue.value.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }
        worker = scope.launch {
            try {
                do {
                    Downloader.processQueue(this@DownloadService)
                } while (Downloader.queue.value.isNotEmpty())
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun jobFrom(intent: Intent?): DlJob? {
        if (intent == null) return null
        val sync = intent.action == ACTION_SYNC
        val url = intent.getStringExtra(EXTRA_URL)?.trim().orEmpty()
        if (!sync && url.isEmpty()) return null
        return DlJob(
            id = UUID.randomUUID().toString(),
            title = intent.getStringExtra(EXTRA_TITLE) ?: if (sync) "Sincronização das playlists" else url,
            url = url,
            whole = intent.getBooleanExtra(EXTRA_WHOLE, false),
            subfolder = intent.getBooleanExtra(EXTRA_SUBFOLDER, true),
            format = intent.getStringExtra(EXTRA_FORMAT) ?: "mp3",
            quality = intent.getIntExtra(EXTRA_QUALITY, 192),
            subtitles = intent.getBooleanExtra(EXTRA_SUBTITLES, false),
            sync = sync,
        )
    }

    private fun startAsForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW))
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("VYBE Player")
            .setContentText("Baixando...")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val ACTION_CANCEL = "com.vybe.player.CANCEL"
        const val ACTION_SYNC = "com.vybe.player.SYNC"
        const val EXTRA_URL = "url"
        const val EXTRA_TITLE = "title"
        const val EXTRA_WHOLE = "whole"
        const val EXTRA_SUBFOLDER = "subfolder"
        const val EXTRA_FORMAT = "format"
        const val EXTRA_QUALITY = "quality"
        const val EXTRA_SUBTITLES = "subtitles"
        const val CHANNEL = "downloads"
        private const val NOTIFICATION_ID = 7
    }
}
