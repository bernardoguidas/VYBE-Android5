@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.vybe.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player

@Composable
fun PlayerScreen(vm: MainViewModel) {
    val shown = vm.shown
    var trackToDelete by remember { mutableStateOf<Track?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var deletingPlaylist by remember { mutableStateOf(false) }
    val playlistName = vm.selectedPlaylist
    val canMove = playlistName != "Todas" && playlistName != "Favoritas"

    Column(Modifier.fillMaxSize()) {
        LazyRow(contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Todas", "Favoritas") + vm.playlists) { name ->
                FilterChip(selected = playlistName == name, onClick = { vm.selectedPlaylist = name }, label = { Text(name) })
            }
        }
        PlaylistHeader(vm, onRename = { renaming = true }, onDelete = { deletingPlaylist = true })
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (playlistName == "Favoritas") "Nenhuma favorita ainda.\nToque no ⋮ de uma música e escolha favoritar." else "Nenhuma música ainda.\nBaixe na aba Baixar.",
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(shown, key = { _, track -> track.path }) { index, track ->
                    TrackRow(vm, track, active = track.path == vm.current?.path, canMove = canMove,
                        onPlay = { vm.play(shown, index) }, onDelete = { trackToDelete = track })
                }
            }
        }
    }

    trackToDelete?.let { track ->
        AlertDialog(
            onDismissRequest = { trackToDelete = null },
            title = { Text("Apagar música?") },
            text = { Text("\"${track.title}\" será apagada do celular. Não dá para desfazer.") },
            confirmButton = { TextButton(onClick = { vm.deleteTrack(track); trackToDelete = null }) { Text("Apagar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { trackToDelete = null }) { Text("Cancelar") } },
        )
    }
    if (deletingPlaylist) {
        AlertDialog(
            onDismissRequest = { deletingPlaylist = false },
            title = { Text("Apagar playlist?") },
            text = { Text("A playlist \"$playlistName\" e todas as ${shown.size} músicas dela serão apagadas do celular.") },
            confirmButton = { TextButton(onClick = { vm.deletePlaylist(playlistName); deletingPlaylist = false }) { Text("Apagar tudo", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingPlaylist = false }) { Text("Cancelar") } },
        )
    }
    if (renaming) {
        var newName by remember { mutableStateOf(playlistName) }
        var failed by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Renomear playlist") },
            text = {
                Column {
                    OutlinedTextField(value = newName, onValueChange = { newName = it; failed = false }, singleLine = true)
                    if (failed) Text("Nome inválido ou já existe.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.renamePlaylist(playlistName, newName) { ok -> if (ok) renaming = false else failed = true } }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
fun PlaylistHeader(vm: MainViewModel, onRename: () -> Unit, onDelete: () -> Unit) {
    val name = vm.selectedPlaylist
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                if (name == "Todas") "Todas as músicas" else name,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text("${vm.shown.size} músicas", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { vm.playAll(false) }) {
            Icon(VIcons.Play, null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Tocar")
        }
        IconButton(onClick = { vm.playAll(true) }) { Icon(VIcons.Shuffle, "Tocar em ordem aleatória") }
        if (name != "Todas" && name != "Favoritas") {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Configurações da playlist") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    val modes = listOf(
                        "original" to "Ordem original", "az" to "A → Z", "za" to "Z → A",
                        "recent" to "Mais recentes primeiro", "old" to "Mais antigas primeiro",
                    )
                    modes.forEach { (key, label) ->
                        DropdownMenuItem(
                            text = { Text((if (vm.sortMode == key) "✓ " else "") + label) },
                            onClick = { vm.setSort(name, key); menu = false },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text((if (vm.sortMode == "reverse") "✓ " else "") + "↕ Inverter ordem") },
                        onClick = { vm.toggleReverse(name); menu = false },
                    )
                    if (name != Library.NO_PLAYLIST) {
                        DropdownMenuItem(text = { Text("Renomear playlist") }, onClick = { menu = false; onRename() })
                        DropdownMenuItem(
                            text = { Text("Apagar playlist", color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; onDelete() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrackRow(vm: MainViewModel, track: Track, active: Boolean, canMove: Boolean, onPlay: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable { onPlay() }.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(track.path, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                track.artist.ifBlank { track.playlist }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (vm.isFavorite(track)) Icon(VIcons.Heart, "Favorita", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Opções da música") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Tocar em seguida") }, onClick = { vm.playNext(track); menu = false })
                DropdownMenuItem(text = { Text("Adicionar à fila") }, onClick = { vm.addToQueue(track); menu = false })
                DropdownMenuItem(
                    text = { Text(if (vm.isFavorite(track)) "Remover dos favoritos" else "Adicionar aos favoritos") },
                    onClick = { vm.toggleFavorite(track); menu = false },
                )
                if (canMove) {
                    DropdownMenuItem(text = { Text("↑ Mover para cima") }, onClick = { vm.moveTrack(track, -1); menu = false })
                    DropdownMenuItem(text = { Text("↓ Mover para baixo") }, onClick = { vm.moveTrack(track, 1); menu = false })
                }
                DropdownMenuItem(
                    text = { Text("Apagar música", color = MaterialTheme.colorScheme.error) },
                    onClick = { menu = false; onDelete() },
                )
            }
        }
    }
}

@Composable
fun MiniPlayer(vm: MainViewModel, onOpen: () -> Unit) {
    val track = vm.current ?: return
    Surface(color = panel(), tonalElevation = 0.dp) {
        Column {
            Slider(
                value = if (vm.duration > 0) (vm.position.toFloat() / vm.duration).coerceIn(0f, 1f) else 0f,
                onValueChange = { vm.seekFraction(it) },
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Row(
                Modifier.fillMaxWidth().clickable { onOpen() }.padding(start = 12.dp, end = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Crossfade(targetState = track.path, animationSpec = tween(400), label = "mini") { Cover(it, 44.dp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                    Text(
                        "${formatTime(vm.position)} / ${formatTime(vm.duration)}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { vm.previous() }) { Icon(VIcons.Previous, "Anterior") }
                Button(onClick = { vm.togglePlay() }) { Icon(if (vm.isPlaying) VIcons.Pause else VIcons.Play, if (vm.isPlaying) "Pausar" else "Tocar") }
                IconButton(onClick = { vm.next() }) { Icon(VIcons.Next, "Próxima") }
            }
        }
    }
}

@Composable
fun FullPlayer(vm: MainViewModel, onClose: () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onClose)
    val track = vm.current
    if (track == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onClose() }
        return
    }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            CoverWallpaper(track.path)
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onClose) {
                        Icon(VIcons.ChevronDown, null, tint = MaterialTheme.colorScheme.onSurface)
                        Text("Fechar", color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row {
                        IconButton(onClick = { vm.showQueue = true }) { Icon(VIcons.Queue, "Fila de reprodução", tint = dim) }
                        IconButton(onClick = { vm.toggleFavorite(track) }) {
                            Icon(
                                if (vm.isFavorite(track)) VIcons.Heart else VIcons.HeartOutline, "Favoritar",
                                tint = if (vm.isFavorite(track)) accent else dim,
                            )
                        }
                    }
                }
                val frame = rememberFrameState()
                Box(
                    Modifier.graphicsLayer {
                        frame.value // redesenha a cada quadro para acompanhar a batida
                        val live = System.nanoTime() - Spectrum.lastNanos < 250_000_000L
                        val pulse = 1f + 0.05f * (if (live) Spectrum.beat else 0f)
                        scaleX = pulse
                        scaleY = pulse
                    },
                ) {
                    Crossfade(targetState = track.path, animationSpec = tween(450), label = "cover") { Cover(it, 300.dp, side = 800) }
                }
                Box(
                    Modifier.fillMaxWidth().height(if (vm.visualizerMode == "off") 16.dp else 80.dp).clickable { vm.cycleVisualizer() },
                ) {
                    VisualizerView(vm.visualizerMode, Modifier.fillMaxSize(), accent)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Crossfade(targetState = track.title, animationSpec = tween(350), label = "title") {
                        Text(it, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
                    }
                    Text(track.artist.ifBlank { track.playlist }, color = dim, maxLines = 1)
                }
                Column {
                    Slider(
                        value = if (vm.duration > 0) (vm.position.toFloat() / vm.duration).coerceIn(0f, 1f) else 0f,
                        onValueChange = { vm.seekFraction(it) },
                    )
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTime(vm.position), style = MaterialTheme.typography.bodySmall, color = dim)
                        Text(formatTime(vm.duration), style = MaterialTheme.typography.bodySmall, color = dim)
                    }
                }
                Column {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(VIcons.Volume, "Volume", Modifier.padding(end = 8.dp), tint = dim)
                        Slider(
                            value = vm.volume / 200f,
                            onValueChange = { vm.changeVolume((it * 200).toInt()) },
                            modifier = Modifier.weight(1f),
                        )
                        Text("${vm.volume}%", Modifier.width(48.dp), textAlign = TextAlign.End, color = if (vm.volume > 100) accent else dim)
                    }
                    Text(
                        if (vm.volume > 100) "Acima de 100% amplifica além do volume do celular e pode distorcer."
                        else "Até 100% é o volume normal; de 100% a 200% amplifica além do celular.",
                        style = MaterialTheme.typography.bodySmall, color = dim,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.toggleShuffle() }) { Icon(VIcons.Shuffle, "Aleatório", tint = if (vm.shuffle) accent else dim) }
                    IconButton(onClick = { vm.previous() }) { Icon(VIcons.Previous, "Anterior") }
                    Button(onClick = { vm.togglePlay() }) { Icon(if (vm.isPlaying) VIcons.Pause else VIcons.Play, if (vm.isPlaying) "Pausar" else "Tocar") }
                    IconButton(onClick = { vm.next() }) { Icon(VIcons.Next, "Próxima") }
                    IconButton(onClick = { vm.cycleRepeat() }) {
                        Icon(
                            if (vm.repeat == Player.REPEAT_MODE_ONE) VIcons.RepeatOne else VIcons.Repeat, "Repetir",
                            tint = if (vm.repeat == Player.REPEAT_MODE_OFF) dim else accent,
                        )
                    }
                }
            }
        }
    }
}
