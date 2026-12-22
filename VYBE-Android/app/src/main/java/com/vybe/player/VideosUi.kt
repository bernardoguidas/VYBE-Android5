@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.vybe.player

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Aba Videos: os MP4 baixados ficam aqui, separados da musica. */
@Composable
fun VideosScreen(vm: MainViewModel) {
    val shown = vm.shownVideos
    val name = vm.selectedVideoPlaylist
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    var toDelete by remember { mutableStateOf<VideoItem?>(null) }
    var deletingPlaylist by remember { mutableStateOf(false) }
    var headerMenu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        LazyRow(contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Todos") + vm.videoPlaylists) { chip ->
                FilterChip(selected = name == chip, onClick = { vm.selectedVideoPlaylist = chip }, label = { Text(chip) })
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (name == "Todos") "Todos os vídeos" else name,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text("${shown.size} vídeos", style = MaterialTheme.typography.bodySmall, color = dim)
            }
            TextButton(onClick = { if (shown.isNotEmpty()) vm.openVideos(shown, 0) }) {
                Icon(VIcons.Play, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tocar")
            }
            if (name != "Todos") {
                Box {
                    IconButton(onClick = { headerMenu = true }) { Icon(Icons.Filled.MoreVert, "Configurações da playlist") }
                    DropdownMenu(expanded = headerMenu, onDismissRequest = { headerMenu = false }) {
                        val modes = listOf(
                            "original" to "Ordem original", "az" to "A → Z", "za" to "Z → A",
                            "recent" to "Mais recentes primeiro", "old" to "Mais antigos primeiro",
                        )
                        modes.forEach { (key, label) ->
                            DropdownMenuItem(
                                text = { Text((if (vm.videoSortMode == key) "✓ " else "") + label) },
                                onClick = { vm.setVideoSort(name, key); headerMenu = false },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text((if (vm.videoSortMode == "reverse") "✓ " else "") + "↕ Inverter ordem") },
                            onClick = { vm.toggleVideoReverse(name); headerMenu = false },
                        )
                        if (name != Library.NO_PLAYLIST) {
                            DropdownMenuItem(
                                text = { Text("Apagar playlist", color = MaterialTheme.colorScheme.error) },
                                onClick = { headerMenu = false; deletingPlaylist = true },
                            )
                        }
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Nenhum vídeo ainda.\nNa aba Baixar escolha MP4.",
                    textAlign = TextAlign.Center, color = dim,
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(shown, key = { _, video -> video.path }) { index, video ->
                    VideoRow(
                        vm, video, canMove = name != "Todos",
                        onPlay = { vm.openVideos(shown, index) },
                        onDelete = { toDelete = video },
                    )
                }
            }
        }
    }

    toDelete?.let { video ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Apagar vídeo?") },
            text = { Text("\"${video.title}\" será apagado do celular. Não dá para desfazer.") },
            confirmButton = { TextButton(onClick = { vm.deleteVideo(video); toDelete = null }) { Text("Apagar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } },
        )
    }
    if (deletingPlaylist) {
        AlertDialog(
            onDismissRequest = { deletingPlaylist = false },
            title = { Text("Apagar playlist?") },
            text = { Text("A playlist \"$name\" e todos os ${shown.size} vídeos dela serão apagados do celular.") },
            confirmButton = { TextButton(onClick = { vm.deleteVideoPlaylist(name); deletingPlaylist = false }) { Text("Apagar tudo", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingPlaylist = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
fun VideoThumb(path: String) {
    val bitmap by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) { Library.videoThumb(path) }
    }
    Box(
        Modifier.width(96.dp).height(54.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) Image(image, null, Modifier.width(96.dp).height(54.dp), contentScale = ContentScale.Crop) else Icon(VIcons.Movie, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun VideoRow(vm: MainViewModel, video: VideoItem, canMove: Boolean, onPlay: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable { onPlay() }.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoThumb(video.path)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(
                formatTime(video.durationMs) + "  ·  " + video.playlist,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Opções do vídeo") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (canMove) {
                    DropdownMenuItem(text = { Text("↑ Mover para cima") }, onClick = { vm.moveVideo(video, -1); menu = false })
                    DropdownMenuItem(text = { Text("↓ Mover para baixo") }, onClick = { vm.moveVideo(video, 1); menu = false })
                }
                DropdownMenuItem(
                    text = { Text("Apagar vídeo", color = MaterialTheme.colorScheme.error) },
                    onClick = { menu = false; onDelete() },
                )
            }
        }
    }
}

/** Video + legendas .srt que estiverem na mesma pasta (baixadas com "Baixar legendas"). */
private fun videoMediaItem(item: VideoItem): MediaItem {
    val file = File(item.path)
    val base = file.nameWithoutExtension
    val subtitles = file.parentFile?.listFiles { f -> f.isFile && f.extension.equals("srt", true) && f.name.startsWith(base) }
        ?.map { f ->
            val language = f.nameWithoutExtension.removePrefix(base).removePrefix(".").ifBlank { null }
            MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(f))
                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                .setLanguage(language)
                .build()
        }.orEmpty()
    return MediaItem.Builder().setUri(Uri.fromFile(file)).setSubtitleConfigurations(subtitles).build()
}

/** Player de video em tela cheia (dentro do app, para funcionar em janela flutuante). */
@Composable
fun VideoOverlay(list: List<VideoItem>, start: Int, vm: MainViewModel) {
    val context = LocalContext.current
    BackHandler { vm.closeVideos() }
    val exo = remember(list) {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).setUsage(C.USAGE_MEDIA).build(),
                true,
            )
            .build().apply {
                setMediaItems(list.map { videoMediaItem(it) }, start, 0L)
                prepare()
                playWhenReady = true
            }
    }
    DisposableEffect(exo) {
        val boost = VideoBoost(exo, vm.volume)
        onDispose {
            boost.release()
            exo.release()
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx -> PlayerView(ctx).apply { player = exo; useController = true; setShowSubtitleButton(true) } },
            modifier = Modifier.fillMaxSize(),
        )
        if (!vm.pipMode) {
            Row(Modifier.align(Alignment.TopStart).padding(8.dp)) {
                TextButton(onClick = { vm.closeVideos() }) {
                    Icon(VIcons.ChevronDown, null, tint = Color.White)
                    Text("Fechar", color = Color.White)
                }
                if (Build.VERSION.SDK_INT >= 26) {
                    TextButton(onClick = { enterPip(context) }) {
                        Icon(VIcons.Pip, null, tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text("Janela", color = Color.White)
                    }
                }
            }
        }
    }
}
