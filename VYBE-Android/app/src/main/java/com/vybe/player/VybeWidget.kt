package com.vybe.player

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.view.KeyEvent
import android.widget.RemoteViews

/** Widget da tela inicial: nome da musica e botoes anterior, tocar/pausar e proxima. */
class VybeWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildViews(context)
        appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, views) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val key = when (intent.action) {
            ACTION_PLAY -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            ACTION_NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            ACTION_PREV -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> return
        }
        // o Android entrega a tecla de midia ao player ativo (o do VYBE, se estiver tocando)
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }

    companion object {
        const val ACTION_PLAY = "com.vybe.player.widget.PLAY"
        const val ACTION_NEXT = "com.vybe.player.widget.NEXT"
        const val ACTION_PREV = "com.vybe.player.widget.PREV"
        private const val PREFS = "vybe_widget"

        /** Chamado pelo player quando a musica ou o estado (tocando/pausado) muda. */
        fun push(context: Context, title: String, artist: String, playing: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("title", title).putString("artist", artist).putBoolean("playing", playing).apply()
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VybeWidget::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        private fun buildViews(context: Context): RemoteViews {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val playing = prefs.getBoolean("playing", false)
            val views = RemoteViews(context.packageName, R.layout.widget_player)
            views.setTextViewText(R.id.w_title, prefs.getString("title", null) ?: "VYBE Player")
            views.setTextViewText(R.id.w_artist, prefs.getString("artist", null)?.ifBlank { null } ?: "Toque para abrir")
            views.setImageViewResource(R.id.w_play, if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play)
            views.setOnClickPendingIntent(R.id.w_prev, action(context, ACTION_PREV, 1))
            views.setOnClickPendingIntent(R.id.w_play, action(context, ACTION_PLAY, 2))
            views.setOnClickPendingIntent(R.id.w_next, action(context, ACTION_NEXT, 3))
            val open = PendingIntent.getActivity(
                context, 4, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.w_open, open)
            return views
        }

        private fun action(context: Context, action: String, code: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, code, Intent(context, VybeWidget::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
