package com.vybe.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Cores e transparencia escolhidas em Config > Aparencia. */
data class Look(
    val accent: Color, val onAccent: Color, val cmd: Color, val panelAlpha: Float,
    val bg: Color, val surface: Color, val text: Color, val dim: Color, val themeName: String,
)

val LocalLook = compositionLocalOf {
    Look(
        Color(0xFF1ED760), Color.Black, Color(0xFFB3B3B3), 0.92f,
        Color(0xFF0E0E0E), Color(0xFF181818), Color.White, Color(0xFFB3B3B3), "Escuro",
    )
}

/** Cor de fundo dos paineis/cartoes; com opacidade 0 sobram so as letras sobre o papel de parede. */
@Composable
fun panel(): Color = MaterialTheme.colorScheme.surface.copy(alpha = LocalLook.current.panelAlpha)

private val NAMED_COLORS = mapOf(
    "preto" to 0xFF000000, "black" to 0xFF000000, "branco" to 0xFFFFFFFF, "white" to 0xFFFFFFFF,
    "verde" to 0xFF1ED760, "green" to 0xFF00C853, "vermelho" to 0xFFFF1744, "red" to 0xFFFF1744,
    "azul" to 0xFF2979FF, "blue" to 0xFF2979FF, "amarelo" to 0xFFFFEA00, "yellow" to 0xFFFFEA00,
    "laranja" to 0xFFFF9100, "orange" to 0xFFFF9100, "roxo" to 0xFF7C4DFF, "purple" to 0xFF7C4DFF,
    "rosa" to 0xFFFF4081, "pink" to 0xFFFF4081, "ciano" to 0xFF00E5FF, "cyan" to 0xFF00E5FF,
    "cinza" to 0xFF9E9E9E, "gray" to 0xFF9E9E9E, "grey" to 0xFF9E9E9E, "marrom" to 0xFF795548, "brown" to 0xFF795548,
)

/** Aceita o nome da cor (verde, azul...), #RRGGBB ou R,G,B (ex.: 255,136,0). */
fun parseColor(input: String): Color? {
    val text = input.trim().lowercase().removePrefix("rgb(").removeSuffix(")")
    if (text.isEmpty()) return null
    NAMED_COLORS[text]?.let { return Color(it) }
    val parts = text.split(",", " ").filter { it.isNotBlank() }
    if (parts.size == 3) {
        val n = parts.map { it.toIntOrNull() ?: return null }
        if (n.any { it !in 0..255 }) return null
        return Color(n[0], n[1], n[2])
    }
    var hex = text.removePrefix("#")
    if (hex.length == 3) hex = hex.map { "$it$it" }.joinToString("")
    if (hex.length == 6 && hex.all { it in "0123456789abcdef" }) return Color(0xFF000000 or hex.toLong(16))
    return null
}

fun colorToHex(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)

fun formatTime(ms: Long): String {
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

@Composable
fun CoverBox(image: ImageBitmap?, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(image, null, Modifier.size(size), contentScale = ContentScale.Crop)
        } else {
            Icon(VIcons.Music, null, Modifier.size(size / 2), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Capa embutida no arquivo de musica. */
@Composable
fun Cover(path: String, size: Dp, side: Int = 256) {
    val bitmap by produceState<ImageBitmap?>(null, path, side) {
        value = withContext(Dispatchers.IO) { Library.cover(path, side) }
    }
    CoverBox(bitmap, size)
}

/** Imagem da internet (miniaturas da busca). */
@Composable
fun WebImage(url: String?, size: Dp) {
    val bitmap by produceState<ImageBitmap?>(null, url) {
        value = if (url == null) null else withContext(Dispatchers.IO) { Library.webImage(url) }
    }
    CoverBox(bitmap, size)
}

/** Capa da musica que esta tocando, desfocada, como papel de parede (troca com fade). */
@Composable
fun CoverWallpaper(path: String?) {
    Crossfade(targetState = path, animationSpec = tween(600), label = "wallpaper") { CoverWallpaperLayer(it) }
}

@Composable
private fun CoverWallpaperLayer(path: String?) {
    val bitmap by produceState<ImageBitmap?>(null, path) {
        value = if (path == null) null else withContext(Dispatchers.IO) { Library.cover(path, 400) }
    }
    Box(Modifier.fillMaxSize()) {
        bitmap?.let { Image(it, null, Modifier.fillMaxSize().blur(36.dp), contentScale = ContentScale.Crop) }
        Box(Modifier.fillMaxSize().background(LocalLook.current.bg.copy(alpha = if (bitmap != null) 0.72f else 0f)))
    }
}

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = panel()),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}
