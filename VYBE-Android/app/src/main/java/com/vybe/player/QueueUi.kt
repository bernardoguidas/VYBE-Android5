package com.vybe.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Fila de reproducao: ver o que vem a seguir, pular, reorganizar e remover. */
@Composable
fun QueueScreen(vm: MainViewModel, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val queue = vm.queue
    val listState = rememberLazyListState()
    LaunchedEffect(vm.queueIndex, queue.size) {
        if (queue.isNotEmpty() && vm.queueIndex in queue.indices) listState.animateScrollToItem(vm.queueIndex)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) {
                    Icon(VIcons.ChevronDown, null, tint = MaterialTheme.colorScheme.onSurface)
                    Text("Fechar", color = MaterialTheme.colorScheme.onSurface)
                }
                Text("Fila de reprodução · ${queue.size}", Modifier.weight(1f), textAlign = TextAlign.End, color = dim)
            }
            if (queue.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("A fila está vazia.\nToque em uma música para começar.", textAlign = TextAlign.Center, color = dim)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), state = listState) {
                    itemsIndexed(queue, key = { _, entry -> "${entry.index}-${entry.path}" }) { position, entry ->
                        val current = position == vm.queueIndex
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.jumpTo(position) }.padding(start = 12.dp, end = 0.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start,
                        ) {
                            Text("${position + 1}", Modifier.width(28.dp), color = if (current) MaterialTheme.colorScheme.primary else dim, style = MaterialTheme.typography.bodySmall)
                            Cover(entry.path, 44.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
                                    color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                if (entry.artist.isNotBlank()) Text(entry.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = dim)
                            }
                            IconButton(onClick = { vm.moveInQueue(position, position - 1) }, enabled = position > 0) { Icon(VIcons.ArrowUp, "Subir", tint = dim) }
                            IconButton(onClick = { vm.moveInQueue(position, position + 1) }, enabled = position < queue.size - 1) { Icon(VIcons.ArrowDown, "Descer", tint = dim) }
                            IconButton(onClick = { vm.removeFromQueueAt(position) }) { Icon(VIcons.Close, "Tirar da fila", tint = dim) }
                        }
                    }
                }
            }
        }
    }
}
