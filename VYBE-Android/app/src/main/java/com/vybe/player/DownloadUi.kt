@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.vybe.player

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private val MP3_OPTIONS = listOf(48, 64, 96, 128, 160, 192, 256, 320)
private val MP4_OPTIONS = listOf(144 to "144p", 240 to "240p", 360 to "360p", 480 to "480p", 720 to "720p", 1080 to "1080p", 0 to "Máximo")

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun DownloadScreen(search: SearchViewModel, vm: MainViewModel) {
    val context = LocalContext.current
    val running by DownloadState.running.collectAsState()
    val queued by Downloader.queue.collectAsState()
    val currentJob by Downloader.current.collectAsState()
    val progress by DownloadState.progress.collectAsState()
    val log by DownloadState.log.collectAsState()
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val selected = search.selected

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // ---- busca ----
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = search.query, onValueChange = { search.query = it }, singleLine = true,
                        label = { Text("Link do YouTube ou nome") }, modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { search.search() }, enabled = !search.loading && search.query.isNotBlank()) {
                        Icon(Icons.Filled.Search, "Buscar")
                    }
                }
                SwitchRow("Buscar por nome de playlist", search.searchPlaylists) { search.searchPlaylists = it }
                Text(
                    "Toque na lupa, confira a capa e o nome e só então baixe.",
                    style = MaterialTheme.typography.bodySmall, color = dim,
                )
            }
        }
        if (search.loading) {
            item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        }
        if (search.error.isNotBlank()) {
            item { Text(search.error, color = MaterialTheme.colorScheme.error) }
        }

        // ---- resultados (varios: escolher) ----
        if (search.candidates.size > 1) {
            item { Text("Resultados (toque para conferir)", fontWeight = FontWeight.SemiBold) }
            items(search.candidates, key = { it.url }) { candidate ->
                val isSelected = selected?.url == candidate.url
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { search.select(candidate) },
                    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    colors = CardDefaults.cardColors(containerColor = panel()),
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        WebImage(candidate.thumb, 64.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(candidate.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text(candidate.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = dim)
                            Text(
                                if (candidate.isPlaylist) "Playlist" else "Música",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // ---- previa da selecao: capa, nome e musicas ----
        if (selected != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = panel())) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        WebImage(selected.thumb, 110.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(if (selected.isPlaylist) "PLAYLIST" else "MÚSICA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(selected.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            if (selected.subtitle.isNotBlank()) Text(selected.subtitle, style = MaterialTheme.typography.bodySmall, color = dim)
                            if (selected.isPlaylist && selected.count > 0) Text("${selected.count} músicas", style = MaterialTheme.typography.bodySmall, color = dim)
                        }
                    }
                }
            }
            if (selected.isPlaylist && search.tracks.isNotEmpty()) {
                item { Text("Músicas da playlist", fontWeight = FontWeight.SemiBold) }
                items(search.tracks.size) { index ->
                    val track = search.tracks[index]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", Modifier.width(28.dp), color = dim, style = MaterialTheme.typography.bodySmall)
                        WebImage(track.thumb, 44.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (track.subtitle.isNotBlank()) Text(track.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = dim)
                        }
                    }
                }
                if (selected.count > search.tracks.size) {
                    item { Text("e mais ${selected.count - search.tracks.size} músicas...", color = dim, style = MaterialTheme.typography.bodySmall) }
                }
            }

            // ---- formato e qualidade ----
            item {
                Card(colors = CardDefaults.cardColors(containerColor = panel())) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Formato", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = search.format == "mp3", onClick = { search.chooseFormat("mp3") }, label = { Text("MP3 (áudio)") })
                            FilterChip(selected = search.format == "mp4", onClick = { search.chooseFormat("mp4") }, label = { Text("MP4 (vídeo)") })
                        }
                        if (search.format == "mp3") {
                            Text("Qualidade do áudio: ${search.mp3Kbps} kbps", fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(MP3_OPTIONS) { kbps ->
                                    FilterChip(selected = search.mp3Kbps == kbps, onClick = { search.chooseMp3(kbps) }, label = { Text("$kbps") })
                                }
                            }
                            Text("Quanto maior, melhor o som e maior o arquivo.", style = MaterialTheme.typography.bodySmall, color = dim)
                        } else {
                            Text("Qualidade do vídeo", fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(MP4_OPTIONS) { (height, label) ->
                                    FilterChip(selected = search.mp4Height == height, onClick = { search.chooseMp4(height) }, label = { Text(label) })
                                }
                            }
                            Text("Os vídeos aparecem na aba Vídeos.", style = MaterialTheme.typography.bodySmall, color = dim)
                        }
                        if (selected.isPlaylist) SwitchRow("Salvar playlist em subpasta", search.subfolder) { search.subfolder = it }
                        SwitchRow("Baixar legendas (português e inglês, se houver)", search.subtitles) { search.chooseSubtitles(it) }
                        if (search.subtitles) {
                            Text("As legendas (.srt) ficam ao lado do arquivo e aparecem no botão CC do player de vídeos.", style = MaterialTheme.typography.bodySmall, color = dim)
                        }
                    }
                }
            }

            // ---- acompanhar playlist (atualiza sozinha) ----
            if (selected.isPlaylist) {
                item {
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { vm.addSubscription(selected.url, search.format, search.quality, selected.title) },
                    ) { Text("Acompanhar esta playlist (baixar sempre as novidades)") }
                    if (vm.subStatus.isNotBlank()) Text(vm.subStatus, style = MaterialTheme.typography.bodySmall, color = dim)
                }
            }

            // ---- baixar ----
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val intent = Intent(context, DownloadService::class.java)
                                .putExtra(DownloadService.EXTRA_URL, selected.url)
                                .putExtra(DownloadService.EXTRA_TITLE, selected.title)
                                .putExtra(DownloadService.EXTRA_WHOLE, selected.isPlaylist)
                                .putExtra(DownloadService.EXTRA_SUBFOLDER, search.subfolder)
                                .putExtra(DownloadService.EXTRA_FORMAT, search.format)
                                .putExtra(DownloadService.EXTRA_QUALITY, search.quality)
                                .putExtra(DownloadService.EXTRA_SUBTITLES, search.subtitles)
                            ContextCompat.startForegroundService(context, intent)
                        },
                    ) {
                        val quality = if (search.format == "mp4") (if (search.mp4Height == 0) "máximo" else "${search.mp4Height}p") else "${search.mp3Kbps} kbps"
                        Text((if (running || queued.isNotEmpty()) "Adicionar à fila" else "Baixar") + " ${search.format.uppercase()} · $quality")
                    }
                    if (running) {
                        OutlinedButton(onClick = {
                            context.startService(Intent(context, DownloadService::class.java).setAction(DownloadService.ACTION_CANCEL))
                        }) { Text("Cancelar") }
                    }
                }
            }
        }

        // ---- fila de downloads ----
        if (currentJob != null || queued.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = panel())) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Fila de downloads", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            if (queued.isNotEmpty()) TextButton(onClick = { Downloader.clearQueue() }) { Text("Limpar fila") }
                        }
                        currentJob?.let { job ->
                            Text("Baixando agora: ${job.title}", color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        queued.forEachIndexed { index, job ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${index + 1}. ${job.title}", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, color = dim)
                                TextButton(onClick = { Downloader.removeQueued(job.id) }) { Text("Tirar") }
                            }
                        }
                    }
                }
            }
        }

        // ---- andamento ----
        if (running) {
            item { LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth()) }
        }
        if (log.isNotEmpty()) {
            item { Text("Andamento", fontWeight = FontWeight.SemiBold) }
            items(log.takeLast(40)) { line ->
                Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = LocalLook.current.cmd)
            }
        }
    }
}
