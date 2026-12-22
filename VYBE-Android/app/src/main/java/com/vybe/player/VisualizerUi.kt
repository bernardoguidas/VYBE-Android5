package com.vybe.player

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Contador que muda a cada quadro da tela (para animar o visualizador). */
@Composable
fun rememberFrameState(): State<Long> {
    val frame = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { frame.longValue = it }
    }
    return frame
}

private fun isLive(): Boolean = System.nanoTime() - Spectrum.lastNanos < 250_000_000L

/** mode: bars (barras), wave (onda), circle (circulo pulsando) ou off. */
@Composable
fun VisualizerView(mode: String, modifier: Modifier, color: Color) {
    if (mode == "off") return
    val frame by rememberFrameState()
    val levels = remember { FloatArray(Spectrum.BANDS) }
    val wave = remember { FloatArray(Spectrum.WAVE) }
    Canvas(modifier) {
        val tick = frame // le o estado para redesenhar a cada quadro
        if (tick < 0L) return@Canvas
        val live = isLive()
        val bands = Spectrum.bands
        val samples = Spectrum.wave
        for (i in levels.indices) levels[i] += ((if (live) bands[i] else 0f) - levels[i]) * 0.4f
        for (i in wave.indices) wave[i] += ((if (live) samples[i] else 0f) - wave[i]) * 0.4f
        val beat = if (live) Spectrum.beat else 0f
        when (mode) {
            "wave" -> drawWave(wave, color)
            "circle" -> drawRadial(levels, beat, color)
            else -> drawBars(levels, color)
        }
    }
}

private fun DrawScope.drawBars(levels: FloatArray, color: Color) {
    val n = levels.size
    val slot = size.width / n
    val gap = slot * 0.25f
    val barWidth = slot - gap
    for (i in 0 until n) {
        val height = max(4f, levels[i] * size.height)
        drawRoundRect(
            color = color.copy(alpha = 0.55f + 0.45f * levels[i]),
            topLeft = Offset(i * slot + gap / 2, size.height - height),
            size = Size(barWidth, height),
            cornerRadius = CornerRadius(barWidth / 2),
        )
    }
}

private fun DrawScope.drawWave(wave: FloatArray, color: Color) {
    val n = wave.size
    val mid = size.height / 2
    val path = Path()
    for (i in 0 until n) {
        val x = size.width * i / (n - 1)
        val y = mid - wave[i].coerceIn(-1f, 1f) * mid * 0.9f
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawRadial(levels: FloatArray, beat: Float, color: Color) {
    val n = levels.size
    val side = min(size.width, size.height)
    val center = Offset(size.width / 2, size.height / 2)
    val radius = side * 0.28f * (1f + beat * 0.18f)
    drawCircle(color.copy(alpha = 0.25f + 0.4f * beat), radius = radius * 0.96f, center = center, style = Stroke(3.dp.toPx()))
    for (i in 0 until n) {
        val angle = (2.0 * PI * i / n - PI / 2).toFloat()
        val dx = cos(angle)
        val dy = sin(angle)
        val length = levels[i] * side * 0.22f + 4f
        drawLine(
            color = color.copy(alpha = 0.55f + 0.45f * levels[i]),
            start = Offset(center.x + dx * radius, center.y + dy * radius),
            end = Offset(center.x + dx * (radius + length), center.y + dy * (radius + length)),
            strokeWidth = 5.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}
