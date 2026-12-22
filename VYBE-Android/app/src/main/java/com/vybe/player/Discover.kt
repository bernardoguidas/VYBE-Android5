package com.vybe.player

import android.app.Application
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Uma sugestao do Discover. */
data class Rec(val id: String, val title: String, val channel: String, val thumb: String?, val url: String, val because: String)

/**
 * VYBE Discover: pega as musicas que voce mais ouve e pede ao YouTube o "mix" (radio) de cada uma,
 * tirando o que voce ja tem na biblioteca.
 */
class DiscoverViewModel(app: Application) : AndroidViewModel(app) {
    var recs by mutableStateOf<List<Rec>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var status by mutableStateOf(""); private set
    var seeds by mutableStateOf<List<String>>(emptyList()); private set

    fun load(tracks: List<Track>, key: (Track) -> String) {
        if (loading) return
        if (tracks.isEmpty()) {
            status = "Baixe algumas músicas primeiro: o Discover aprende com o que você escuta."
            return
        }
        val plays = Prefs.plays(getApplication())
        val chosen = tracks.sortedByDescending { plays[key(it)] ?: 0 }.take(3)
        val known = tracks.map { normalize(it.title) }.toSet()
        seeds = chosen.map { it.title }
        loading = true
        status = "Procurando músicas parecidas..."
        recs = emptyList()
        viewModelScope.launch {
            try {
                val found = withContext(Dispatchers.IO) { search(chosen, known) }
                recs = found
                status = if (found.isEmpty()) "Não achei sugestões agora. Tente de novo." else ""
            } catch (e: Exception) {
                status = "Erro na busca: ${(e.message ?: e.toString()).take(200)}"
            }
            loading = false
        }
    }

    private fun search(seedTracks: List<Track>, known: Set<String>): List<Rec> {
        while (!Boot.ready && Boot.error == null) Thread.sleep(200)
        val app = getApplication<Application>()
        val result = LinkedHashMap<String, Rec>()
        for (seed in seedTracks) {
            val query = listOf(seed.artist, seed.title).filter { it.isNotBlank() }.joinToString(" ")
            val first = Yt.fetch(app, "ytsearch1:$query").optJSONArray("entries")?.optJSONObject(0) ?: continue
            val id = first.optString("id")
            if (id.isBlank()) continue
            val mix = Yt.fetch(app, "https://www.youtube.com/watch?v=$id&list=RD$id") { addOption("--playlist-end", "16") }
            val entries = mix.optJSONArray("entries") ?: continue
            for (i in 0 until entries.length()) {
                val entry = entries.optJSONObject(i) ?: continue
                val videoId = entry.optString("id")
                val title = entry.optString("title")
                if (videoId.isBlank() || videoId == id || title.isBlank() || result.containsKey(videoId)) continue
                val name = normalize(title)
                if (name in known || known.any { it.length > 5 && name.contains(it) }) continue
                result[videoId] = Rec(videoId, title, Yt.owner(entry), Yt.thumb(entry), "https://www.youtube.com/watch?v=$videoId", seed.title)
            }
        }
        return result.values.take(30)
    }

    private fun normalize(text: String) = text.lowercase().filter { it.isLetterOrDigit() }
}

@Composable
fun DiscoverScreen(vm: MainViewModel, disc: DiscoverViewModel, search: SearchViewModel) {
    val context = LocalContext.current
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("VYBE Discover", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Músicas parecidas com as que você mais ouve.", style = MaterialTheme.typography.bodySmall, color = dim)
                Button(onClick = { disc.load(vm.tracks) { vm.playKey(it) } }, enabled = !disc.loading) {
                    Text(if (disc.recs.isEmpty()) "Descobrir músicas" else "Atualizar sugestões")
                }
                if (disc.seeds.isNotEmpty()) Text("Baseado em: ${disc.seeds.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = dim)
                if (disc.loading) CircularProgressIndicator()
                if (disc.status.isNotBlank()) Text(disc.status, style = MaterialTheme.typography.bodySmall)
            }
        }
        items(disc.recs, key = { it.id }) { rec ->
            Card(colors = CardDefaults.cardColors(containerColor = panel()), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    WebImage(rec.thumb, 64.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(rec.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(rec.channel, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = dim)
                        Text("Parecida com: ${rec.because}", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Column {
                        TextButton(onClick = {
                            val format = Prefs.format(context)
                            val quality = if (format == "mp4") Prefs.mp4Height(context) else Prefs.mp3Kbps(context)
                            val intent = Intent(context, DownloadService::class.java)
                                .putExtra(DownloadService.EXTRA_URL, rec.url)
                                .putExtra(DownloadService.EXTRA_TITLE, rec.title)
                                .putExtra(DownloadService.EXTRA_WHOLE, false)
                                .putExtra(DownloadService.EXTRA_SUBFOLDER, true)
                                .putExtra(DownloadService.EXTRA_FORMAT, format)
                                .putExtra(DownloadService.EXTRA_QUALITY, quality)
                                .putExtra(DownloadService.EXTRA_SUBTITLES, Prefs.subtitles(context))
                            ContextCompat.startForegroundService(context, intent)
                            Toast.makeText(context, "Adicionada à fila de downloads.", Toast.LENGTH_SHORT).show()
                        }) { Text("Baixar") }
                        TextButton(onClick = { vm.showSearch = true; search.query = rec.url; search.search() }) { Text("Ver") }
                    }
                }
            }
        }
    }
}
