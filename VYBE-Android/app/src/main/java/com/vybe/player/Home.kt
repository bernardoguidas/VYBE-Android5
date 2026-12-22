package com.vybe.player

import android.app.Application
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Um video/musica do feed. */
data class FeedItem(val id: String, val title: String, val channel: String, val thumb: String?, val durationSec: Long, val views: Long) {
    val url: String get() = "https://www.youtube.com/watch?v=$id"
}

/** Feed do Inicio: buscas por assunto no YouTube (sem login), com o "Tudo" baseado no que voce ouve. */
class HomeViewModel(app: Application) : AndroidViewModel(app) {
    val chips = listOf(
        "Tudo" to "", "Música" to "músicas em alta", "Jogos" to "gameplay jogos", "Mixes" to "mix de músicas",
        "Lo-fi" to "lofi para relaxar", "Rock" to "rock clássico", "Funk" to "funk brasil",
    )
    var selected by mutableStateOf("Tudo")
    var items by mutableStateOf<List<FeedItem>>(emptyList()); private set
    var trending by mutableStateOf<List<FeedItem>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var status by mutableStateOf(""); private set
    private val cache = HashMap<String, List<FeedItem>>()

    fun load(seeds: List<String>) {
        val chip = selected
        cache[chip]?.let { items = it; return }
        val query = if (chip == "Tudo") {
            if (seeds.isNotEmpty()) "${seeds.first()} músicas parecidas" else "músicas em alta"
        } else chips.first { it.first == chip }.second
        loading = true
        status = ""
        viewModelScope.launch {
            try {
                val list = withContext(Dispatchers.IO) { search(query) }
                cache[chip] = list
                if (selected == chip) items = list
                if (list.isEmpty()) status = "Nada encontrado agora. Puxe de novo tocando em outra categoria."
            } catch (e: Exception) {
                status = "Sem conexão com o YouTube: ${(e.message ?: e.toString()).take(160)}"
            }
            loading = false
        }
    }

    fun loadTrending() {
        if (trending.isNotEmpty()) return
        viewModelScope.launch {
            try { trending = withContext(Dispatchers.IO) { search("músicas em alta brasil") } } catch (_: Exception) {}
        }
    }

    private fun search(query: String): List<FeedItem> {
        while (!Boot.ready && Boot.error == null) Thread.sleep(200)
        val entries = Yt.fetch(getApplication(), "ytsearch14:$query").optJSONArray("entries") ?: return emptyList()
        val list = mutableListOf<FeedItem>()
        for (i in 0 until entries.length()) {
            val e = entries.optJSONObject(i) ?: continue
            val id = e.optString("id")
            val title = e.optString("title")
            if (id.isBlank() || title.isBlank()) continue
            list += FeedItem(id, title, Yt.owner(e), Yt.thumb(e), e.optDouble("duration", 0.0).toLong(), e.optLong("view_count", 0L))
        }
        return list
    }
}

/** Campo de busca arredondado: Enter abre a busca/previa de download. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchField(hint: String, modifier: Modifier = Modifier, onSearch: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    OutlinedTextField(
        value = text, onValueChange = { text = it }, singleLine = true,
        placeholder = { Text(hint, maxLines = 1) },
        leadingIcon = { Icon(VIcons.Search, null) },
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = panel(), unfocusedContainerColor = panel()),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { if (text.isNotBlank()) { onSearch(text.trim()); text = "" } }),
        modifier = modifier,
    )
}

/** Imagem larga (16:9) da internet. */
@Composable
fun WideThumb(url: String?, modifier: Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, url) {
        value = if (url == null) null else withContext(Dispatchers.IO) { Library.webImage(url, 640) }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val image = bitmap
        if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(VIcons.Movie, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun FeedCard(item: FeedItem, onOpen: () -> Unit, onDownload: (String) -> Unit) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().clickable { onOpen() }) {
        Box {
            WideThumb(item.thumb, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            if (item.durationSec > 0) {
                Text(
                    formatTime(item.durationSec * 1000), color = Color.White, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 14.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Text(
                    listOf(item.channel, if (item.views > 0) "${compactCount(item.views)} de views" else "").filter { it.isNotBlank() }.joinToString(" · "),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = dim,
                )
            }
            IconButton(onClick = { onDownload(Prefs.format(context)) }) { Icon(VIcons.Download, "Baixar", tint = MaterialTheme.colorScheme.primary) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Mais opções", tint = dim) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Baixar como MP3") }, onClick = { menu = false; onDownload("mp3") })
                    DropdownMenuItem(text = { Text("Baixar como MP4") }, onClick = { menu = false; onDownload("mp4") })
                    DropdownMenuItem(text = { Text("Ver detalhes e qualidade") }, onClick = { menu = false; onOpen() })
                }
            }
        }
    }
}

@Composable
fun HomeScreen(vm: MainViewModel, home: HomeViewModel, search: SearchViewModel) {
    val context = LocalContext.current
    LaunchedEffect(home.selected) { home.load(vm.topSeeds()) }
    fun openSearch(query: String) { search.query = query; vm.showSearch = true; search.search() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.vybe_logo), "VYBE", Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(8.dp))
            Text("VYBE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))
            SearchField("Pesquisar ou colar link", Modifier.weight(1f)) { openSearch(it) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(home.chips) { (name, _) ->
                FilterChip(selected = home.selected == name, onClick = { home.selected = name }, label = { Text(name) })
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(home.items, key = { it.id }) { item ->
                FeedCard(
                    item, onOpen = { openSearch(item.url) },
                    onDownload = { format -> enqueueDownload(context, item.url, item.title, format) },
                )
            }
            item {
                if (home.loading) Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                if (home.status.isNotBlank()) Text(home.status, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
