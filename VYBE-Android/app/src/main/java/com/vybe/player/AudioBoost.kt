package com.vybe.player

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.log10

/**
 * Volume do app de 0 a 200%. Ate 100% mexe so no volume do player; de 100% a 200% o
 * LoudnessEnhancer amplifica o som (ate +6 dB), alem do volume maximo do celular.
 */
object AudioBoost {
    @Volatile var percent = 100
    private var player: ExoPlayer? = null
    private var enhancer: LoudnessEnhancer? = null

    fun attach(exo: ExoPlayer, ctx: Context) {
        player = exo
        percent = Prefs.volume(ctx)
        rebuild(exo.audioSessionId)
        exo.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) { rebuild(audioSessionId) }
        })
    }

    fun detach() {
        try { enhancer?.release() } catch (_: Exception) {}
        enhancer = null
        player = null
    }

    fun set(ctx: Context, value: Int) {
        percent = value.coerceIn(0, 200)
        Prefs.setVolume(ctx, percent)
        apply()
    }

    private fun rebuild(session: Int) {
        try { enhancer?.release() } catch (_: Exception) {}
        enhancer = try {
            if (session != C.AUDIO_SESSION_ID_UNSET) LoudnessEnhancer(session) else null
        } catch (_: Exception) {
            null
        }
        apply()
    }

    private fun apply() {
        player?.volume = minOf(percent, 100) / 100f
        gain(enhancer, percent)
    }

    fun gain(effect: LoudnessEnhancer?, percent: Int) {
        try {
            if (effect == null) return
            if (percent > 100) {
                effect.setTargetGain((2000 * log10(percent / 100.0)).toInt())
                effect.setEnabled(true)
            } else {
                effect.setTargetGain(0)
                effect.setEnabled(false)
            }
        } catch (_: Exception) {
        }
    }
}

/** Mesma amplificacao para o player de videos. */
class VideoBoost(private val exo: ExoPlayer, private val percent: Int) {
    private var effect: LoudnessEnhancer? = null
    private val listener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) { rebuild(audioSessionId) }
    }

    init {
        exo.volume = minOf(percent, 100) / 100f
        exo.addListener(listener)
        rebuild(exo.audioSessionId)
    }

    private fun rebuild(session: Int) {
        try { effect?.release() } catch (_: Exception) {}
        effect = try {
            if (session != C.AUDIO_SESSION_ID_UNSET) LoudnessEnhancer(session) else null
        } catch (_: Exception) {
            null
        }
        AudioBoost.gain(effect, percent)
    }

    fun release() {
        exo.removeListener(listener)
        try { effect?.release() } catch (_: Exception) {}
        effect = null
    }
}
