package com.vybe.player

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONObject
import java.io.File

/** Consultas ao YouTube (via yt-dlp) que devolvem JSON, sem baixar nada. */
object Yt {
    fun fetch(ctx: Context, url: String, extra: YoutubeDLRequest.() -> Unit = {}): JSONObject {
        val request = YoutubeDLRequest(url).apply {
            addOption("--flat-playlist")
            addOption("--dump-single-json")
            addOption("--no-warnings")
            addOption("--ignore-errors")
            File(ctx.filesDir, "cookies.txt").takeIf { it.isFile }?.let { addOption("--cookies", it.absolutePath) }
            extra()
        }
        val out = YoutubeDL.getInstance().execute(request).out
        val start = out.indexOf('{')
        if (start < 0) throw IllegalStateException("O YouTube nao devolveu resultados.")
        return JSONObject(out.substring(start))
    }

    fun owner(json: JSONObject): String = json.optString("uploader").ifBlank { json.optString("channel") }

    fun thumb(json: JSONObject): String? {
        json.optString("thumbnail").takeIf { it.startsWith("http") }?.let { return it }
        val thumbs = json.optJSONArray("thumbnails")
        if (thumbs != null) {
            for (i in thumbs.length() - 1 downTo 0) {
                val url = thumbs.optJSONObject(i)?.optString("url").orEmpty()
                if (url.startsWith("http")) return url
            }
        }
        val id = json.optString("id")
        return if (id.length == 11) "https://i.ytimg.com/vi/$id/mqdefault.jpg" else null
    }
}
