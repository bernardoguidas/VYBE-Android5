package com.vybe.player

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/** Um resultado da busca: uma playlist ou uma musica, com capa para conferir se e a certa. */
data class Candidate(
    val title: String,
    val subtitle: String,
    val url: String,
    val thumb: String?,
    val isPlaylist: Boolean,
    val count: Int,
)

data class PreviewTrack(val title: String, val subtitle: String, val thumb: String?)

private data class SearchResult(val candidates: List<Candidate>, val selected: Candidate?, val tracks: List<PreviewTrack>)

class SearchViewModel(app: Application) : AndroidViewModel(app) {
    var query by mutableStateOf("")
    var searchPlaylists by mutableStateOf(false)
    var subfolder by mutableStateOf(true)
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf(""); private set
    var candidates by mutableStateOf<List<Candidate>>(emptyList()); private set
    var selected by mutableStateOf<Candidate?>(null); private set
    var tracks by mutableStateOf<List<PreviewTrack>>(emptyList()); private set

    var format by mutableStateOf(Prefs.format(app)); private set
    var mp3Kbps by mutableStateOf(Prefs.mp3Kbps(app)); private set
    var mp4Height by mutableStateOf(Prefs.mp4Height(app)); private set

    var subtitles by mutableStateOf(Prefs.subtitles(app)); private set
    fun chooseSubtitles(value: Boolean) { subtitles = value; Prefs.setSubtitles(getApplication(), value) }

    fun chooseFormat(value: String) { format = value; Prefs.setFormat(getApplication(), value) }
    fun chooseMp3(value: Int) { mp3Kbps = value; Prefs.setMp3Kbps(getApplication(), value) }
    fun chooseMp4(value: Int) { mp4Height = value; Prefs.setMp4Height(getApplication(), value) }

    /** Qualidade escolhida para o formato atual (kbps no MP3, altura no MP4; 0 = maximo). */
    val quality: Int get() = if (format == "mp4") mp4Height else mp3Kbps

    fun search() {
        val text = query.trim()
        if (text.isEmpty() || loading) return
        loading = true
        error = ""
        candidates = emptyList()
        selected = null
        tracks = emptyList()
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    while (!Boot.ready && Boot.error == null) delay(200)
                    Boot.error?.let { throw IllegalStateException("yt-dlp nao iniciou: $it") }
                    doSearch(text)
                }
                candidates = result.candidates
                selected = result.selected
                tracks = result.tracks
                if (result.candidates.isEmpty()) error = "Nada encontrado."
            } catch (e: Exception) {
                error = friendly(e)
            }
            loading = false
        }
    }

    fun select(candidate: Candidate) {
        if (loading) return
        selected = candidate
        if (!candidate.isPlaylist) {
            tracks = listOf(PreviewTrack(candidate.title, candidate.subtitle, candidate.thumb))
            return
        }
        loading = true
        error = ""
        tracks = emptyList()
        viewModelScope.launch {
            try {
                val (count, list) = withContext(Dispatchers.IO) {
                    val json = fetch(candidate.url) { addOption("--playlist-end", "50") }
                    val entries = json.optJSONArray("entries")
                    val parsed = parseTracks(entries)
                    Pair(json.optInt("playlist_count", entries?.length() ?: 0), parsed)
                }
                tracks = list
                selected = candidate.copy(count = maxOf(count, list.size))
            } catch (e: Exception) {
                error = friendly(e)
            }
            loading = false
        }
    }

    private fun doSearch(text: String): SearchResult {
        val isUrl = text.startsWith("http://") || text.startsWith("https://")
        if (isUrl) {
            val json = fetch(text) { addOption("--playlist-end", "50") }
            val entries = json.optJSONArray("entries")
            return if (entries != null) {
                val list = parseTracks(entries)
                val candidate = Candidate(
                    title = json.optString("title", "Playlist"),
                    subtitle = owner(json),
                    url = json.optString("webpage_url", text).ifBlank { text },
                    thumb = bestThumb(json) ?: list.firstOrNull()?.thumb,
                    isPlaylist = true,
                    count = maxOf(json.optInt("playlist_count", 0), list.size),
                )
                SearchResult(listOf(candidate), candidate, list)
            } else {
                val candidate = videoCandidate(json, text)
                SearchResult(listOf(candidate), candidate, listOf(PreviewTrack(candidate.title, candidate.subtitle, candidate.thumb)))
            }
        }
        if (searchPlaylists) {
            val url = "https://www.youtube.com/results?search_query=${Uri.encode(text)}&sp=EgIQAw%3D%3D"
            val json = fetch(url) { addOption("--playlist-end", "6") }
            val list = mutableListOf<Candidate>()
            val entries = json.optJSONArray("entries")
            for (i in 0 until (entries?.length() ?: 0)) {
                val entry = entries!!.optJSONObject(i) ?: continue
                val link = entry.optString("url").ifBlank { entry.optString("webpage_url") }
                    .ifBlank { "https://www.youtube.com/playlist?list=${entry.optString("id")}" }
                if (!link.contains("list=") && !link.contains("/playlist")) continue
                list += Candidate(
                    title = entry.optString("title", "Playlist"),
                    subtitle = owner(entry),
                    url = link,
                    thumb = bestThumb(entry),
                    isPlaylist = true,
                    count = entry.optInt("playlist_count", 0),
                )
            }
            return SearchResult(list, null, emptyList())
        }
        val json = fetch("ytsearch5:$text") {}
        val list = mutableListOf<Candidate>()
        val entries = json.optJSONArray("entries")
        for (i in 0 until (entries?.length() ?: 0)) {
            val entry = entries!!.optJSONObject(i) ?: continue
            list += videoCandidate(entry, "")
        }
        return SearchResult(list, null, emptyList())
    }

    private fun videoCandidate(json: JSONObject, fallbackUrl: String): Candidate {
        val id = json.optString("id")
        val url = json.optString("webpage_url").ifBlank { json.optString("url") }
            .ifBlank { if (id.isNotBlank()) "https://www.youtube.com/watch?v=$id" else fallbackUrl }
        val duration = json.optDouble("duration", 0.0).toLong()
        val time = if (duration > 0) "  ·  %d:%02d".format(duration / 60, duration % 60) else ""
        return Candidate(json.optString("title", "Sem titulo"), owner(json) + time, url, bestThumb(json), false, 1)
    }

    private fun parseTracks(entries: org.json.JSONArray?): List<PreviewTrack> {
        val list = mutableListOf<PreviewTrack>()
        for (i in 0 until (entries?.length() ?: 0)) {
            val entry = entries!!.optJSONObject(i) ?: continue
            val title = entry.optString("title")
            if (title.isBlank() || title == "[Private video]" || title == "[Deleted video]") continue
            list += PreviewTrack(title, owner(entry), bestThumb(entry))
        }
        return list
    }

    private fun owner(json: JSONObject): String =
        json.optString("uploader").ifBlank { json.optString("channel") }.ifBlank { json.optString("playlist_uploader") }

    private fun bestThumb(json: JSONObject): String? {
        json.optString("thumbnail").takeIf { it.startsWith("http") }?.let { return it }
        val thumbs = json.optJSONArray("thumbnails")
        if (thumbs != null) {
            var chosen: String? = null
            for (i in 0 until thumbs.length()) {
                val url = thumbs.optJSONObject(i)?.optString("url").orEmpty()
                if (url.startsWith("http")) {
                    // pega uma imagem de tamanho medio (a primeira muito pequena fica ruim)
                    chosen = url
                    if (i >= 1) break
                }
            }
            if (chosen != null) return chosen
        }
        val id = json.optString("id")
        return if (id.length == 11) "https://i.ytimg.com/vi/$id/mqdefault.jpg" else null
    }

    private fun fetch(url: String, extra: YoutubeDLRequest.() -> Unit): JSONObject {
        val request = YoutubeDLRequest(url).apply {
            addOption("--flat-playlist")
            addOption("--dump-single-json")
            addOption("--no-warnings")
            addOption("--ignore-errors")
            File(getApplication<Application>().filesDir, "cookies.txt").takeIf { it.isFile }
                ?.let { addOption("--cookies", it.absolutePath) }
            extra()
        }
        val out = YoutubeDL.getInstance().execute(request).out
        val start = out.indexOf('{')
        if (start < 0) throw IllegalStateException("O YouTube nao devolveu resultados.")
        return JSONObject(out.substring(start))
    }

    private fun friendly(e: Exception): String {
        val message = e.message ?: e.toString()
        return if (message.contains("Sign in to confirm", true) || message.contains("not a bot", true)) {
            "O YouTube pediu login. Em Config, importe um cookies.txt do YouTube e busque de novo."
        } else {
            "Erro na busca: ${message.take(300)}"
        }
    }
}
