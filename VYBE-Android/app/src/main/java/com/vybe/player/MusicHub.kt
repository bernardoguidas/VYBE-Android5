package com.vybe.player

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}

/** Carrossel de musicas que ja estao no celular (toque para ouvir). */
@Composable
private fun TrackCarousel(tracks: List<Track>, vm: MainViewModel) {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(tracks, key = { it.path }) { track ->
            Column(Modifier.width(140.dp).clickable { vm.play(tracks, tracks.indexOf(track)) }) {
                Cover(track.path, 140.dp, side = 400)
                Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                Text(track.artist.ifBlank { track.playlist }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = dim)
            }
        }
    }
}

/** Aba Musica: o que voce ouviu, favoritas, sugestoes parecidas e musicas em alta. */
@Composable
fun MusicHubScreen(vm: MainViewModel, home: HomeViewModel, disc: DiscoverViewModel, search: SearchViewModel) {
    val context = LocalContext.current
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    LaunchedEffect(Unit) { home.loadTrending() }
    val recent = vm.recentTracks
    val favorites = vm.tracks.filter { vm.isFavorite(it) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            SearchField("Pesquisar música aqui", Modifier.fillMaxWidth().padding(16.dp)) {
                search.searchPlaylists = false
                search.query = it
                vm.showSearch = true
                search.search()
            }
        }
        if (recent.isNotEmpty()) {
            item { SectionTitle("Ouvir de novo") }
            item { TrackCarousel(recent, vm) }
        }
        if (favorites.isNotEmpty()) {
            item { SectionTitle("Suas favoritas") }
            item { TrackCarousel(favorites, vm) }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Parecidas com o que você ouve", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (disc.seeds.isNotEmpty()) Text("Baseado em: ${disc.seeds.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = dim)
                }
                Button(onClick = { disc.load(vm.tracks) { vm.playKey(it) } }, enabled = !disc.loading) {
                    Text(if (disc.recs.isEmpty()) "Descobrir" else "Atualizar")
                }
            }
            if (disc.status.isNotBlank()) Text(disc.status, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = dim)
        }
        items(disc.recs.take(12), key = { "rec-" + it.id }) { rec ->
            CompactRow(rec.title, rec.channel, rec.thumb) { enqueueDownload(context, rec.url, rec.title) }
        }
        if (home.trending.isNotEmpty()) {
            item { SectionTitle("Músicas em alta") }
            items(home.trending.take(10), key = { "hot-" + it.id }) { item ->
                CompactRow(item.title, item.channel, item.thumb) { enqueueDownload(context, item.url, item.title) }
            }
        }
    }
}

@Composable
private fun CompactRow(title: String, subtitle: String, thumb: String?, onDownload: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        WebImage(thumb, 52.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onDownload) { Icon(VIcons.Download, "Baixar", tint = MaterialTheme.colorScheme.primary) }
    }
}
