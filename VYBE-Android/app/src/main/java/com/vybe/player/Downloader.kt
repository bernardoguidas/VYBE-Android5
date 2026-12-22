package com.vybe.player

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Estado do download, observado pela tela "Baixar". */
object DownloadState {
    val log = MutableStateFlow<List<String>>(emptyList())
    val running = MutableStateFlow(false)
    val progress = MutableStateFlow(0f)
    fun add(line: String) = log.update { (it + line).takeLast(300) }
}

/** Playlist acompanhada: o app confere de tempos em tempos e baixa so o que e novo. */
data class Subscription(val id: String, val url: String, val title: String, val format: String, val quality: Int)

object Subs {
    fun load(ctx: Context): List<Subscription> = try {
        val array = JSONArray(Prefs.subsJson(ctx))
        (0 until array.length()).map {
            val o = array.getJSONObject(it)
            Subscription(o.getString("id"), o.getString("url"), o.optString("title", "Playlist"), o.optString("format", "mp3"), o.optInt("quality", 192))
        }
    } catch (_: Exception) {
        emptyList()
    }

    fun save(ctx: Context, list: List<Subscription>) {
        val array = JSONArray()
        list.forEach {
            array.put(JSONObject().put("id", it.id).put("url", it.url).put("title", it.title).put("format", it.format).put("quality", it.quality))
        }
        Prefs.setSubsJson(ctx, array.toString())
    }

    /** Lista do yt-dlp com o que ja foi baixado (--download-archive): assim so o novo e baixado. */
    fun archive(ctx: Context, id: String): File = File(File(ctx.filesDir, "archives").also { it.mkdirs() }, "$id.txt")
}

/** Um item da fila de downloads. */
data class DlJob(
    val id: String,
    val title: String,
    val url: String,
    val whole: Boolean,
    val subfolder: Boolean,
    val format: String,
    val quality: Int,
    val subtitles: Boolean,
    val sync: Boolean = false,
)

object Downloader {
    const val PROCESS_ID = "vybe-download"
    private val lock = Mutex()

    // ---- fila: varios downloads, um depois do outro ----
    val queue = MutableStateFlow<List<DlJob>>(emptyList())
    val current = MutableStateFlow<DlJob?>(null)

    fun enqueue(job: DlJob) { queue.update { it + job } }
    fun removeQueued(id: String) { queue.update { list -> list.filter { it.id != id } } }
    fun clearQueue() { queue.value = emptyList() }

    /** Baixa tudo o que estiver na fila, em ordem, ate esvaziar. */
    suspend fun processQueue(ctx: Context) {
        while (true) {
            val job = queue.value.firstOrNull() ?: break
            queue.update { it.drop(1) }
            current.value = job
            var finished = false
            while (!finished) {
                val result = exclusive {
                    if (job.sync) syncAll(ctx)
                    else download(ctx, job.url, job.whole, job.subfolder, job.format, job.quality, null, job.subtitles)
                }
                if (result == null) delay(3000) else finished = true // outro download (sincronizacao) em andamento
            }
        }
        current.value = null
    }

    /** Um download de cada vez. Devolve null se ja existe outro em andamento. */
    suspend fun <T> exclusive(block: suspend () -> T): T? {
        if (!lock.tryLock()) return null
        DownloadState.running.value = true
        DownloadState.progress.value = 0f
        try {
            return block()
        } finally {
            DownloadState.running.value = false
            lock.unlock()
        }
    }

    suspend fun syncAll(ctx: Context) {
        val subs = Subs.load(ctx)
        if (subs.isEmpty()) {
            DownloadState.add("Nenhuma playlist acompanhada. Adicione em Config.")
            return
        }
        subs.forEachIndexed { index, sub ->
            DownloadState.add("[${index + 1}/${subs.size}] Verificando novidades: ${sub.title}")
            download(ctx, sub.url, true, true, sub.format, sub.quality, Subs.archive(ctx, sub.id))
        }
        DownloadState.add("Sincronizacao terminada.")
    }

    suspend fun download(
        ctx: Context, target: String, whole: Boolean, subfolder: Boolean,
        format: String, quality: Int, archive: File? = null, subtitles: Boolean = false,
    ) {
        while (!Boot.ready && Boot.error == null) delay(200)
        Boot.error?.let { DownloadState.add("Erro ao iniciar o yt-dlp: $it"); return }

        val isVideo = format == "mp4"
        val base = (if (isVideo) Library.videoRoot(ctx) else Library.root(ctx)).absolutePath
        val template = when {
            whole && subfolder -> "$base/%(playlist_title)s/%(playlist_index)03d - %(title)s.%(ext)s"
            whole -> "$base/%(playlist_index)03d - %(title)s.%(ext)s"
            else -> "$base/%(title)s.%(ext)s"
        }
        try {
            val request = YoutubeDLRequest(target).apply {
                if (isVideo) {
                    addOption("-f", if (quality > 0) "bv*[height<=$quality]+ba/b[height<=$quality]/bv*+ba/b" else "bv*+ba/b")
                    addOption("-S", "res,vcodec:h264,acodec:m4a")
                    addOption("--merge-output-format", "mp4")
                    addOption("--add-metadata")
                } else {
                    addOption("-f", "bestaudio/best")
                    addOption("-x")
                    addOption("--audio-format", "mp3")
                    addOption("--audio-quality", "${quality}K")
                    addOption("--embed-thumbnail")
                    addOption("--convert-thumbnails", "jpg")
                    addOption("--add-metadata")
                }
                addOption("--ignore-errors")
                addOption("--no-mtime")
                if (subtitles) {
                    addOption("--write-subs")
                    addOption("--write-auto-subs")
                    addOption("--sub-langs", "pt,pt-BR,en,en-US")
                    addOption("--convert-subs", "srt")
                }
                addOption(if (whole) "--yes-playlist" else "--no-playlist")
                addOption("-o", template)
                archive?.let { addOption("--download-archive", it.absolutePath) }
                File(ctx.filesDir, "cookies.txt").takeIf { it.isFile }?.let { addOption("--cookies", it.absolutePath) }
            }
            val label = if (isVideo) (if (quality > 0) "MP4 ${quality}p" else "MP4 qualidade maxima") else "MP3 $quality kbps"
            DownloadState.add("Baixando ($label): $target")
            YoutubeDL.getInstance().execute(request, PROCESS_ID, callback = { progress, _, line ->
                if (progress >= 0f) DownloadState.progress.value = (progress / 100f).coerceIn(0f, 1f)
                if (line.isNotBlank()) DownloadState.add(line.trim())
            })
            DownloadState.progress.value = 1f
            DownloadState.add(if (isVideo) "Concluido. Veja na aba Videos." else "Concluido. Veja na aba Player.")
        } catch (e: Exception) {
            val message = e.message ?: e.toString()
            DownloadState.add("ERRO: ${message.take(600)}")
            if (message.contains("Sign in to confirm", true) || message.contains("not a bot", true)) {
                DownloadState.add(">>> O YouTube pediu login. Em Config, importe um cookies.txt do YouTube e tente de novo.")
            }
        }
    }
}
