package com.vybe.player

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/** Toca em segundo plano, com notificacao e controles na tela de bloqueio. */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this, spectrumRenderers())
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        AudioBoost.attach(player, this)
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = pushWidget(player)
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = pushWidget(player)
        })
        session = MediaSession.Builder(this, player).build()
    }

    /** Mesmo player de sempre, mas com o analisador de espectro no caminho do audio (para o visualizador). */
    private fun spectrumRenderers() = object : DefaultRenderersFactory(this@PlaybackService) {
        override fun buildAudioSink(
            context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink? = DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(arrayOf<AudioProcessor>(SpectrumProcessor()))
            .build()
    }

    /** Atualiza o widget da tela inicial com a musica atual. */
    private fun pushWidget(player: Player) {
        val metadata = player.mediaMetadata
        VybeWidget.push(this, metadata.title?.toString() ?: "VYBE Player", metadata.artist?.toString() ?: "", player.isPlaying)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        AudioBoost.detach()
        super.onDestroy()
    }
}
