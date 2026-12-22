package com.vybe.player

import android.app.Application
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL

/** Estado da inicializacao do yt-dlp/ffmpeg (acontece em segundo plano ao abrir o app). */
object Boot {
    @Volatile var ready = false
    @Volatile var error: String? = null
}

class VybeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Thread {
            try {
                YoutubeDL.getInstance().init(this)
                FFmpeg.getInstance().init(this)
                Boot.ready = true
            } catch (e: Exception) {
                Boot.error = e.message ?: e.toString()
            }
        }.start()
    }
}
