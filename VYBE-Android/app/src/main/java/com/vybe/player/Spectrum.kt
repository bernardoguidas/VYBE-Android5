package com.vybe.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Dados do visualizador (atualizados pelo audio que esta tocando; lidos pela tela). */
object Spectrum {
    const val BANDS = 32
    const val WAVE = 96
    @Volatile var bands = FloatArray(BANDS)
    @Volatile var wave = FloatArray(WAVE)
    @Volatile var beat = 0f
    @Volatile var lastNanos = 0L
}

/**
 * Passa o audio sem alterar e, no caminho, calcula as barras de frequencia, a onda e a batida.
 * Nao precisa de permissao de microfone porque le o audio do proprio player.
 */
class SpectrumProcessor : BaseAudioProcessor() {
    private val size = 1024
    private val window = FloatArray(size) { (0.5 - 0.5 * cos(2.0 * PI * it / (size - 1))).toFloat() }
    private val samples = FloatArray(size)
    private val re = FloatArray(size)
    private val im = FloatArray(size)
    private val smooth = FloatArray(Spectrum.BANDS)
    private var fill = 0
    private var channels = 2
    private var rate = 44100
    private var bassAverage = 0f
    private var lastBeat = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET
        channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        rate = inputAudioFormat.sampleRate
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val length = inputBuffer.remaining()
        if (length == 0) return
        val view = inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        var i = view.position()
        val end = view.limit()
        val frameBytes = 2 * channels
        while (i + frameBytes <= end) {
            var sum = 0
            for (c in 0 until channels) sum += view.getShort(i + 2 * c).toInt()
            samples[fill++] = sum / (channels * 32768f)
            if (fill == size) {
                analyze()
                fill = 0
            }
            i += frameBytes
        }
        val out = replaceOutputBuffer(length)
        out.put(inputBuffer)
        out.flip()
    }

    override fun onFlush() { fill = 0 }
    override fun onReset() { fill = 0 }

    private fun analyze() {
        for (k in 0 until size) {
            re[k] = samples[k] * window[k]
            im[k] = 0f
        }
        fft(re, im)
        val half = size / 2
        val mags = FloatArray(half) { sqrt(re[it] * re[it] + im[it] * im[it]) / half }
        val hz = rate.toFloat() / size
        for (b in 0 until Spectrum.BANDS) {
            val lo = 40.0 * (16000.0 / 40.0).pow(b.toDouble() / Spectrum.BANDS)
            val hi = 40.0 * (16000.0 / 40.0).pow((b + 1.0) / Spectrum.BANDS)
            val from = max(1, (lo / hz).toInt())
            val to = min(half - 1, max(from, (hi / hz).toInt()))
            var peak = 0f
            for (k in from..to) peak = max(peak, mags[k])
            val level = (log10(1f + 120f * peak) / log10(121f)).coerceIn(0f, 1f)
            smooth[b] = max(level, smooth[b] * 0.82f)
        }
        val step = size / Spectrum.WAVE
        val wave = FloatArray(Spectrum.WAVE) { (samples[it * step] * 2.5f).coerceIn(-1f, 1f) }

        // batida: energia dos graves (40 a 160 Hz) bem acima da media recente
        var bass = 0f
        val bassTo = max(2, (160f / hz).toInt())
        for (k in 1..bassTo) bass += mags[k]
        bassAverage = bassAverage * 0.95f + bass * 0.05f
        val now = System.nanoTime()
        var beat = Spectrum.beat * 0.88f
        if (bass > bassAverage * 1.4f && bass > 0.02f && now - lastBeat > 140_000_000L) {
            beat = 1f
            lastBeat = now
        }
        Spectrum.bands = smooth.copyOf()
        Spectrum.wave = wave
        Spectrum.beat = beat
        Spectrum.lastNanos = now
    }
}

/** FFT (radix-2) no proprio lugar; re e im devem ter tamanho potencia de 2. */
fun fft(re: FloatArray, im: FloatArray) {
    val n = re.size
    var j = 0
    for (i in 1 until n) {
        var bit = n shr 1
        while ((j and bit) != 0) {
            j = j xor bit
            bit = bit shr 1
        }
        j = j xor bit
        if (i < j) {
            val tr = re[i]; re[i] = re[j]; re[j] = tr
            val ti = im[i]; im[i] = im[j]; im[j] = ti
        }
    }
    var len = 2
    while (len <= n) {
        val angle = -2.0 * PI / len
        val wr = cos(angle).toFloat()
        val wi = sin(angle).toFloat()
        val halfLen = len / 2
        var i = 0
        while (i < n) {
            var cr = 1f
            var ci = 0f
            for (k in 0 until halfLen) {
                val ur = re[i + k]
                val ui = im[i + k]
                val vr = re[i + k + halfLen] * cr - im[i + k + halfLen] * ci
                val vi = re[i + k + halfLen] * ci + im[i + k + halfLen] * cr
                re[i + k] = ur + vr
                im[i + k] = ui + vi
                re[i + k + halfLen] = ur - vr
                im[i + k + halfLen] = ui - vi
                val nr = cr * wr - ci * wi
                ci = cr * wi + ci * wr
                cr = nr
            }
            i += len
        }
        len = len shl 1
    }
}
