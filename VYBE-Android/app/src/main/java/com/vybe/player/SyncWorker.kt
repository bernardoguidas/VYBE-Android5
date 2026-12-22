package com.vybe.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Confere as playlists acompanhadas em segundo plano e baixa as musicas/videos novos. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (Subs.load(applicationContext).isEmpty()) return Result.success()
        try {
            setForeground(foregroundInfo())
        } catch (_: Exception) {
            // o Android pode nao deixar iniciar em primeiro plano; segue em segundo plano mesmo assim
        }
        Downloader.exclusive { Downloader.syncAll(applicationContext) }
        return Result.success()
    }

    private fun foregroundInfo(): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(DownloadService.CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = NotificationCompat.Builder(applicationContext, DownloadService.CHANNEL)
            .setContentTitle("VYBE Player")
            .setContentText("Procurando novidades nas playlists...")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .build()
        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(8, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(8, notification)
        }
    }
}

object SyncScheduler {
    /** Liga ou desliga a verificacao automatica (a cada 6 horas) conforme as configuracoes. */
    fun update(ctx: Context) {
        val manager = WorkManager.getInstance(ctx)
        if (Prefs.autoSync(ctx) && Subs.load(ctx).isNotEmpty()) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (Prefs.wifiOnly(ctx)) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setConstraints(constraints).build()
            manager.enqueueUniquePeriodicWork("vybe-sync", ExistingPeriodicWorkPolicy.UPDATE, request)
        } else {
            manager.cancelUniqueWork("vybe-sync")
        }
    }
}
