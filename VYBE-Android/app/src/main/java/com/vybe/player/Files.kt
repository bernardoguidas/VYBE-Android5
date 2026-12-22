package com.vybe.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface FileEntry {
    val path: String
    val title: String
    val modified: Long
}

private class MusicEntry(val track: Track) : FileEntry {
    override val path get() = track.path
    override val title get() = track.title
    override val modified get() = track.modified
}

private class VideoEntry(val video: VideoItem) : FileEntry {
    override val path get() = video.path
    override val title get() = video.title
    override val modified get() = video.modified
}

/** Meus arquivos: tudo o que foi baixado (musicas e videos), com filtro, busca, selecao e apagar. */
@Composable
fun FilesScreen(vm: MainViewModel) {
    var filter by remember { mutableStateOf("Todos") }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf<List<FileEntry>?>(null) }
    val queued by Downloader.queue.collectAsState()
    val current by Downloader.current.collectAsState()
    val queueCount = queued.size + (if (current != null) 1 else 0)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant

    val music: List<FileEntry> = if (filter != "Vídeo") vm.tracks.map { MusicEntry(it) } else emptyList()
    val video: List<FileEntry> = if (filter != "Música") vm.videos.map { VideoEntry(it) } else emptyList()
    val entries = (music + video).filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }.sortedByDescending { it.modified }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selecting) {
                Text("${selected.size} selecionados", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(
                    enabled = selected.isNotEmpty(),
                    onClick = { confirmDelete = entries.filter { it.path in selected } },
                ) { Text("Apagar", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = { selecting = false; selected = emptySet() }) { Text("Cancelar") }
            } else {
                Text("Meus arquivos", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = { searching = !searching; if (!searching) query = "" }) { Icon(VIcons.Search, "Buscar nos arquivos") }
                IconButton(onClick = { selecting = true }) { Icon(VIcons.Checklist, "Selecionar") }
                IconButton(onClick = { vm.showSearch = true }) {
                    BadgedBox(badge = { if (queueCount > 0) Badge { Text("$queueCount") } }) { Icon(VIcons.Download, "Downloads") }
                }
            }
        }
        if (searching && !selecting) {
            SearchField("Buscar nos meus arquivos", Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) { query = it }
        }
        // cartao das playlists (leva para a biblioteca com todas as ferramentas)
        Card(
            colors = CardDefaults.cardColors(containerColor = panel()),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).clickable { vm.showLibrary = true },
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(VIcons.Queue, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Playlists", fontWeight = FontWeight.SemiBold)
                    Text("${vm.playlists.size} playlists · ${vm.tracks.size + vm.videos.size} arquivos salvos", style = MaterialTheme.typography.bodySmall, color = dim)
                }
                Text("›", style = MaterialTheme.typography.titleLarge, color = dim)
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Todos", "Vídeo", "Música")) { name ->
                FilterChip(selected = filter == name, onClick = { filter = name }, label = { Text(name) })
            }
        }
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Nada por aqui ainda.\nBaixe pelo Início ou pela busca.", color = dim)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp)) {
                items(entries, key = { it.path }) { entry ->
                    FileRow(
                        entry, vm, selecting, entry.path in selected,
                        onToggle = { selected = if (entry.path in selected) selected - entry.path else selected + entry.path },
                        onDelete = { confirmDelete = listOf(entry) },
                    )
                }
            }
        }
    }

    confirmDelete?.let { list ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(if (list.size == 1) "Apagar arquivo?" else "Apagar ${list.size} arquivos?") },
            text = { Text("Eles serão apagados do celular. Não dá para desfazer.") },
            confirmButton = {
                TextButton(onClick = {
                    list.forEach { entry ->
                        if (entry is MusicEntry) vm.deleteTrack(entry.track)
                        if (entry is VideoEntry) vm.deleteVideo(entry.video)
                    }
                    confirmDelete = null
                    selecting = false
                    selected = emptySet()
                }) { Text("Apagar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun FileRow(entry: FileEntry, vm: MainViewModel, selecting: Boolean, checked: Boolean, onToggle: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val meta = remember(entry.path) {
        val file = File(entry.path)
        val date = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(entry.modified))
        "${formatSize(file.length())}  |  ${file.extension.uppercase()}  |  $date"
    }
    val play = {
        if (entry is MusicEntry) vm.play(vm.tracks, vm.tracks.indexOfFirst { it.path == entry.path }.coerceAtLeast(0))
        if (entry is VideoEntry) vm.openVideos(vm.videos, vm.videos.indexOfFirst { it.path == entry.path }.coerceAtLeast(0))
    }
    Row(
        Modifier.fillMaxWidth().clickable { if (selecting) onToggle() else play() }.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) Checkbox(checked = checked, onCheckedChange = { onToggle() })
        if (entry is MusicEntry) Cover(entry.path, 56.dp) else VideoThumb(entry.path)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(meta, maxLines = 1, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!selecting) {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Opções") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(if (entry is VideoEntry) "Assistir" else "Tocar") }, onClick = { menu = false; play() })
                    if (entry is MusicEntry) {
                        DropdownMenuItem(
                            text = { Text(if (vm.isFavorite(entry.track)) "Remover dos favoritos" else "Adicionar aos favoritos") },
                            onClick = { menu = false; vm.toggleFavorite(entry.track) },
                        )
                    }
                    DropdownMenuItem(text = { Text("Apagar", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}
