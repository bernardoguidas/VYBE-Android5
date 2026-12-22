package com.vybe.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import java.io.File
import kotlin.io.OnErrorAction

/**
 * Onde ficam os arquivos: Downloads/VYBE MUSICS/MP3 (musicas) e Downloads/VYBE MUSICS/MP4 (videos).
 * Precisa do acesso aos arquivos (Android 11+: "Acesso a todos os arquivos"); sem ele usa a pasta interna do app.
 */
object Storage {
    const val FOLDER = "VYBE MUSICS"

    fun hasAccess(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }

    @Suppress("DEPRECATION")
    fun publicRoot(): File = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER)

    private fun internal(ctx: Context, type: String): File = File(ctx.getExternalFilesDir(type) ?: ctx.filesDir, "VYBE")

    /** kind = "MP3" ou "MP4". */
    fun dir(ctx: Context, kind: String): File {
        if (hasAccess(ctx)) {
            val dir = File(publicRoot(), kind)
            try { dir.mkdirs() } catch (_: Exception) {}
            if (dir.isDirectory && dir.canWrite()) return dir
        }
        return internal(ctx, if (kind == "MP3") Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES).also { it.mkdirs() }
    }

    /** Move o que foi baixado antes na pasta interna do app para Downloads/VYBE MUSICS. */
    fun migrate(ctx: Context) {
        if (!hasAccess(ctx)) return
        listOf("MP3" to Environment.DIRECTORY_MUSIC, "MP4" to Environment.DIRECTORY_MOVIES).forEach { (kind, type) ->
            val old = internal(ctx, type)
            val target = dir(ctx, kind)
            if (old.absolutePath == target.absolutePath || !old.isDirectory) return@forEach
            if (old.walkTopDown().none { it.isFile }) return@forEach
            try {
                val copied = old.copyRecursively(target, overwrite = false) { _, _ -> OnErrorAction.SKIP }
                if (copied) {
                    old.deleteRecursively()
                    old.mkdirs()
                }
            } catch (_: Exception) {
            }
        }
    }
}
