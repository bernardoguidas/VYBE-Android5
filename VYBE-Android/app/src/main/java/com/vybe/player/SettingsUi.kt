@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.vybe.player

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.io.File

private val PALETTE = listOf(
    0xFF1ED760, 0xFF00C853, 0xFF00E5FF, 0xFF2979FF, 0xFF7C4DFF, 0xFFE040FB, 0xFFFF4081,
    0xFFFF1744, 0xFFFF9100, 0xFFFFEA00, 0xFFFFFFFF, 0xFFB3B3B3, 0xFF404040, 0xFF000000,
)

/** Paleta de bolinhas + campo para escrever o nome (verde), #HEX ou R,G,B (255,136,0). */
@Composable
private fun ColorPalette(color: Color, onPick: (Color) -> Unit, onDefault: (() -> Unit)?) {
    var text by remember(color) { mutableStateOf(colorToHex(color)) }
    var invalid by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PALETTE.forEach { value ->
                val swatch = Color(value)
                Column(
                    Modifier.size(34.dp).clip(CircleShape).background(swatch)
                        .border(if (swatch == color) 3.dp else 1.dp, if (swatch == color) Color.White else Color.Gray, CircleShape)
                        .clickable { onPick(swatch) },
                ) {}
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text, onValueChange = { text = it; invalid = false }, singleLine = true, isError = invalid,
                label = { Text("Nome, #HEX ou R,G,B") }, modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { parseColor(text)?.let { onPick(it) } ?: run { invalid = true } }) { Text("Aplicar") }
            if (onDefault != null) TextButton(onClick = onDefault) { Text("Padrão") }
        }
        if (invalid) Text("Cor não reconhecida. Ex.: verde, #1ED760 ou 30,215,96", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * Linha discreta: nome do que a cor afeta, bolinha com a cor atual e uma engrenagem.
 * A paleta so aparece (e some) ao tocar na engrenagem.
 */
@Composable
fun ColorSetting(label: String, color: Color, onPick: (Color) -> Unit, onDefault: (() -> Unit)? = null) {
    var open by remember { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            Column(Modifier.size(20.dp).clip(CircleShape).background(color).border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)) {}
            IconButton(onClick = { open = !open }) {
                Icon(
                    Icons.Filled.Settings, "Configurar cor: $label", Modifier.size(20.dp),
                    tint = if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (open) ColorPalette(color, onPick, onDefault)
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onCheck: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onCheck() }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = { if (it) onCheck() })
        Text(label)
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel, storagePermission: androidx.activity.result.ActivityResultLauncher<String>) {
    val context = LocalContext.current
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val look = vm.look
    val running by DownloadState.running.collectAsState()
    val log by DownloadState.log.collectAsState()

    val cookiePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importCookies(uri)
    }
    // o seletor de fotos do Android mostra a galeria e o Google Fotos (quando o aparelho suporta)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importWallpaper(uri, video = false)
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importWallpaper(uri, video = true)
    }
    var newLink by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        Text(
            "Configurações", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        // ---------------- Temas e visualizador ----------------
        SectionCard("Aparência · tema") {
            Text("Temas prontos. Depois você ainda pode ajustar cada cor mais abaixo.", style = MaterialTheme.typography.bodySmall, color = dim)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                THEMES.forEach { theme ->
                    FilterChip(selected = look.themeName == theme.name, onClick = { vm.applyTheme(theme) }, label = { Text(theme.name) })
                }
            }
        }

        SectionCard("Visualizador de áudio") {
            Text(
                "Aparece na tela cheia do player e acompanha a batida. Toque nele no player para trocar o estilo.",
                style = MaterialTheme.typography.bodySmall, color = dim,
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("bars" to "Barras", "wave" to "Ondas", "circle" to "Círculo", "off" to "Desligado").forEach { (key, label) ->
                    FilterChip(selected = vm.visualizerMode == key, onClick = { vm.changeVisualizer(key) }, label = { Text(label) })
                }
            }
        }

        // ---------------- Aparencia ----------------
        SectionCard("Aparência · papel de parede") {
            CheckRow("Capa da música tocando", vm.wallpaperMode == "cover") { vm.changeWallpaperMode("cover") }

            CheckRow("Fotos", vm.wallpaperMode == "photo") {
                vm.changeWallpaperMode("photo")
                if (!File(context.filesDir, "wallpaper_photo").exists()) {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
            if (vm.wallpaperMode == "photo") {
                Button(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(if (File(context.filesDir, "wallpaper_photo").exists()) "Trocar foto (galeria ou Google Fotos)" else "Escolher foto (galeria ou Google Fotos)")
                }
            }

            CheckRow("Vídeos", vm.wallpaperMode == "video") {
                vm.changeWallpaperMode("video")
                if (!File(context.filesDir, "wallpaper_video").exists()) {
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                }
            }
            if (vm.wallpaperMode == "video") {
                Button(onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }) {
                    Text(if (File(context.filesDir, "wallpaper_video").exists()) "Trocar vídeo (galeria ou Google Fotos)" else "Escolher vídeo (galeria ou Google Fotos)")
                }
                Text("O vídeo toca sem som, em repetição, e pausa quando você sai do app.", style = MaterialTheme.typography.bodySmall, color = dim)
            }
            if (vm.wallpaperStatus.isNotBlank()) Text(vm.wallpaperStatus, style = MaterialTheme.typography.bodySmall)

            CheckRow("Sem fundo", vm.wallpaperMode == "none") { vm.changeWallpaperMode("none") }
            if (vm.wallpaperMode == "none") {
                CheckRow("Padrão (preto)", vm.bgColor == null) { vm.changeBgColor(null) }
                CheckRow("Cor personalizada", vm.bgColor != null) { vm.changeBgColor(vm.bgColor ?: Color(0xFF0E0E0E)) }
                vm.bgColor?.let { ColorSetting("Cor do fundo", it, onPick = { c -> vm.changeBgColor(c) }, onDefault = { vm.changeBgColor(null) }) }
            }
        }

        SectionCard("Aparência · cores e transparência") {
            ColorSetting("Textos verdes (destaques)", look.accent, onPick = { vm.setAccent(it) }, onDefault = { vm.setAccent(Color(vm.themeDefault().accent)) })
            ColorSetting("Textos pretos (sobre botões e destaques)", look.onAccent, onPick = { vm.setOnAccent(it) }, onDefault = { vm.setOnAccent(Color(vm.themeDefault().onAccent)) })
            ColorSetting("Textos do cmd (área de instalação)", look.cmd, onPick = { vm.setCmd(it) }, onDefault = { vm.setCmd(Color(vm.themeDefault().cmd)) })
            Text("Opacidade do fundo dos painéis: ${(look.panelAlpha * 100).toInt()}%", fontWeight = FontWeight.SemiBold)
            Slider(value = look.panelAlpha, onValueChange = { vm.setPanelAlpha(it) })
            Text("Em 0% o painel some e ficam só as letras sobre o papel de parede.", style = MaterialTheme.typography.bodySmall, color = dim)
        }

        // ---------------- Reproducao ----------------
        SectionCard("Reprodução") {
            CheckRow("Voltar na mesma música e no mesmo momento que parou", vm.resume) { vm.changeResume(!vm.resume) }
            Text("Ao abrir o app a música volta pausada no ponto onde você parou.", style = MaterialTheme.typography.bodySmall, color = dim)
            Text("Volume do app: ${vm.volume}%", fontWeight = FontWeight.SemiBold)
            Slider(value = vm.volume / 200f, onValueChange = { vm.changeVolume((it * 200).toInt()) })
            Text(
                "Até 100% é o volume normal do celular; de 100% a 200% o app amplifica o som além do máximo do celular " +
                    "(pode distorcer). Vale para músicas e vídeos.",
                style = MaterialTheme.typography.bodySmall, color = dim,
            )
        }

        SectionCard("Links") {
            CheckRow("Detectar link copiado do YouTube e sugerir baixar", vm.clipboardEnabled) { vm.changeClipboard(!vm.clipboardEnabled) }
            Text(
                "Você também pode tocar em Compartilhar no YouTube e escolher o VYBE: o link já abre na busca.",
                style = MaterialTheme.typography.bodySmall, color = dim,
            )
        }

        // ---------------- Playlists automaticas ----------------
        SectionCard("Playlists que se atualizam sozinhas") {
            Text(
                "Cole o link de uma playlist do YouTube. O app confere as novidades e baixa só as músicas/vídeos novos, " +
                    "usando o formato escolhido na aba Baixar (agora: ${Prefs.format(context).uppercase()}).",
                style = MaterialTheme.typography.bodySmall, color = dim,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newLink, onValueChange = { newLink = it }, singleLine = true,
                    label = { Text("Link da playlist") }, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    val format = Prefs.format(context)
                    val quality = if (format == "mp4") Prefs.mp4Height(context) else Prefs.mp3Kbps(context)
                    vm.addSubscription(newLink, format, quality)
                    newLink = ""
                }) { Text("Adicionar") }
            }
            if (vm.subStatus.isNotBlank()) Text(vm.subStatus, style = MaterialTheme.typography.bodySmall)
            vm.subs.forEach { sub ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(sub.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(
                            sub.format.uppercase() + " · " + (if (sub.format == "mp4") (if (sub.quality == 0) "máximo" else "${sub.quality}p") else "${sub.quality} kbps"),
                            style = MaterialTheme.typography.bodySmall, color = dim,
                        )
                    }
                    TextButton(onClick = { vm.removeSubscription(sub) }) { Text("Remover", color = MaterialTheme.colorScheme.error) }
                }
            }
            CheckRow("Sincronizar ao abrir o app", vm.syncOnOpen) { vm.changeSyncOnOpen(!vm.syncOnOpen) }
            CheckRow("Sincronizar sozinho a cada 6 horas", vm.autoSync) { vm.changeAutoSync(!vm.autoSync) }
            CheckRow("Só no Wi-Fi", vm.wifiOnly) { vm.changeWifiOnly(!vm.wifiOnly) }
            Button(onClick = { vm.syncNow() }, enabled = !running && vm.subs.isNotEmpty()) { Text(if (running) "Sincronizando..." else "Sincronizar agora") }
            if (running) Text(log.lastOrNull().orEmpty(), style = MaterialTheme.typography.bodySmall, color = look.cmd, maxLines = 2)
        }

        // ---------------- Armazenamento ----------------
        SectionCard("Armazenamento") {
            Text(
                "As músicas e os vídeos ficam em Downloads/${Storage.FOLDER}, separados nas pastas MP3 e MP4 " +
                    "(cada playlist vira uma subpasta).",
                style = MaterialTheme.typography.bodySmall, color = dim,
            )
            Text(
                if (vm.storageOk) "Acesso aos arquivos: liberado" else "Acesso aos arquivos: não liberado (usando a pasta interna do app)",
                fontWeight = FontWeight.SemiBold,
            )
            if (!vm.storageOk) {
                Button(onClick = { requestStorageAccess(context, storagePermission) }) { Text("Permitir acesso aos arquivos") }
                Text(
                    "Ao liberar, o que já foi baixado na pasta interna é movido para Downloads/${Storage.FOLDER}.",
                    style = MaterialTheme.typography.bodySmall, color = dim,
                )
            }
        }

        // ---------------- Biblioteca ----------------
        SectionCard("Biblioteca") {
            Text("Músicas em:", style = MaterialTheme.typography.bodySmall, color = dim)
            Text(Library.root(context).absolutePath, style = MaterialTheme.typography.bodySmall)
            Text("Vídeos em:", style = MaterialTheme.typography.bodySmall, color = dim)
            Text(Library.videoRoot(context).absolutePath, style = MaterialTheme.typography.bodySmall)
            Text("${vm.tracks.size} músicas em ${vm.playlists.size} playlists · ${vm.videos.size} vídeos", style = MaterialTheme.typography.bodySmall, color = dim)
            Text("Formatos de áudio que aparecem no player", fontWeight = FontWeight.SemiBold)
            Text("Os desmarcados não aparecem nem tocam.", style = MaterialTheme.typography.bodySmall, color = dim)
            Library.ALL_FORMATS.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { format ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = format !in vm.ignoredFormats, onCheckedChange = { vm.setFormatEnabled(format, it) })
                            Text(format.uppercase())
                        }
                    }
                }
            }
        }

        SectionCard("YouTube") {
            Text(
                "Se o YouTube pedir \"confirme que você não é um robô\", importe um cookies.txt do YouTube " +
                    "(exportado no navegador do computador com uma extensão como \"Get cookies.txt LOCALLY\").",
                style = MaterialTheme.typography.bodySmall, color = dim,
            )
            Text(if (vm.cookiesInstalled) "cookies.txt: instalado" else "cookies.txt: não instalado")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { cookiePicker.launch(arrayOf("*/*")) }) { Text("Importar cookies.txt") }
                if (vm.cookiesInstalled) OutlinedButton(onClick = { vm.removeCookies() }) { Text("Remover") }
            }
            Text("O YouTube muda com frequência. Se os downloads pararem, atualize o yt-dlp.", style = MaterialTheme.typography.bodySmall, color = dim)
            OutlinedButton(onClick = { vm.updateYtDlp() }) { Text("Atualizar yt-dlp") }
            if (vm.updateStatus.isNotBlank()) Text(vm.updateStatus, style = MaterialTheme.typography.bodySmall)
        }
    }
}
