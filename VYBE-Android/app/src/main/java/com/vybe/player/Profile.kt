package com.vybe.player

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Pagina em tela cheia com botao de voltar (busca/downloads, biblioteca e configuracoes). */
@Composable
fun OverlayPage(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onClose)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(VIcons.Back, "Voltar") }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}

@Composable
private fun MenuLine(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Aba Eu: historico, favoritas, playlists e atalhos. */
@Composable
fun ProfileScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val recent = vm.recentTracks
    val favorites = vm.tracks.filter { vm.isFavorite(it) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.vybe_logo), null, Modifier.size(64.dp).clip(CircleShape))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Meu VYBE", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${vm.tracks.size} músicas · ${vm.videos.size} vídeos", style = MaterialTheme.typography.bodySmall, color = dim)
                }
                IconButton(onClick = { vm.showSettings = true }) { Icon(Icons.Filled.Settings, "Configurações") }
            }
        }
        if (recent.isNotEmpty()) {
            item { SectionHeader("Histórico") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { it.path }) { track ->
                        Column(Modifier.width(120.dp).clickable { vm.play(recent, recent.indexOf(track)) }) {
                            Cover(track.path, 120.dp, side = 300)
                            Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
        if (vm.playlists.isNotEmpty()) {
            item { SectionHeader("Playlists") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(vm.playlists, key = { it }) { name ->
                        val first = vm.tracks.firstOrNull { it.playlist == name }
                        Column(Modifier.width(120.dp).clickable { vm.selectedPlaylist = name; vm.showLibrary = true }) {
                            if (first != null) Cover(first.path, 120.dp, side = 300)
                            Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
        if (favorites.isNotEmpty()) {
            item { SectionHeader("Favoritas") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(favorites, key = { "fav-" + it.path }) { track ->
                        Column(Modifier.width(120.dp).clickable { vm.play(favorites, favorites.indexOf(track)) }) {
                            Cover(track.path, 120.dp, side = 300)
                            Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.size(8.dp)) }
        item { MenuLine("Minha biblioteca (playlists e ordem)") { vm.showLibrary = true } }
        item { MenuLine("Acompanhar playlist do YouTube") { vm.showSettings = true } }
        item { MenuLine("Configurações") { vm.showSettings = true } }
        item {
            MenuLine("Compartilhar o VYBE") {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Conheça o VYBE Player: baixe e ouça suas músicas e vídeos.")
                context.startActivity(Intent.createChooser(send, "Compartilhar"))
            }
        }
    }
}
