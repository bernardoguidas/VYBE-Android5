package com.vybe.player

import android.content.Context
import org.json.JSONObject

/** Preferencias do app (iguais em espirito ao ~/.vybe_settings.json do computador). */
object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("vybe", Context.MODE_PRIVATE)

    /** Formatos que o player NAO mostra (os desmarcados em Config). */
    fun ignoredFormats(ctx: Context): Set<String> = sp(ctx).getStringSet("ignored", emptySet())?.toSet() ?: emptySet()
    fun setIgnoredFormats(ctx: Context, value: Set<String>) = sp(ctx).edit().putStringSet("ignored", value).apply()

    // ---- aparencia ----
    /** cover (capa da musica), photo, video ou none (sem fundo). */
    fun wallpaperMode(ctx: Context) = sp(ctx).getString("wp_mode", "cover") ?: "cover"
    fun setWallpaperMode(ctx: Context, value: String) = sp(ctx).edit().putString("wp_mode", value).apply()
    fun bgColor(ctx: Context): Int? = if (sp(ctx).contains("bg_color")) sp(ctx).getInt("bg_color", 0) else null
    fun setBgColor(ctx: Context, value: Int?) {
        val edit = sp(ctx).edit()
        if (value == null) edit.remove("bg_color") else edit.putInt("bg_color", value)
        edit.apply()
    }
    fun color(ctx: Context, key: String, default: Int) = sp(ctx).getInt("c_$key", default)
    fun setColor(ctx: Context, key: String, value: Int) = sp(ctx).edit().putInt("c_$key", value).apply()
    fun panelAlpha(ctx: Context) = sp(ctx).getFloat("panel_alpha", 0.92f)
    fun setPanelAlpha(ctx: Context, value: Float) = sp(ctx).edit().putFloat("panel_alpha", value).apply()

    // ---- favoritos, link copiado, legendas ----
    fun favorites(ctx: Context): Set<String> = sp(ctx).getStringSet("favs", emptySet())?.toSet() ?: emptySet()
    fun setFavorites(ctx: Context, value: Set<String>) = sp(ctx).edit().putStringSet("favs", value).apply()
    fun clipboard(ctx: Context) = sp(ctx).getBoolean("clipboard", true)
    fun setClipboard(ctx: Context, value: Boolean) = sp(ctx).edit().putBoolean("clipboard", value).apply()
    fun lastClip(ctx: Context): String = sp(ctx).getString("last_clip", "") ?: ""
    fun setLastClip(ctx: Context, value: String) = sp(ctx).edit().putString("last_clip", value).apply()
    fun subtitles(ctx: Context) = sp(ctx).getBoolean("subtitles", false)
    fun setSubtitles(ctx: Context, value: Boolean) = sp(ctx).edit().putBoolean("subtitles", value).apply()

    fun visualizer(ctx: Context) = sp(ctx).getString("visualizer", "bars") ?: "bars"
    fun setVisualizer(ctx: Context, value: String) = sp(ctx).edit().putString("visualizer", value).apply()
    fun themeName(ctx: Context) = sp(ctx).getString("theme", "Escuro") ?: "Escuro"
    fun setThemeName(ctx: Context, value: String) = sp(ctx).edit().putString("theme", value).apply()

    // ---- historico de reproducao (alimenta o Discover) ----
    fun plays(ctx: Context): Map<String, Int> = try {
        val json = JSONObject(sp(ctx).getString("plays", "{}") ?: "{}")
        json.keys().asSequence().associateWith { json.optInt(it) }
    } catch (_: Exception) {
        emptyMap()
    }

    fun addPlay(ctx: Context, key: String) {
        val updated = plays(ctx).toMutableMap()
        updated[key] = (updated[key] ?: 0) + 1
        val json = JSONObject()
        updated.forEach { (k, v) -> json.put(k, v) }
        sp(ctx).edit().putString("plays", json.toString()).apply()
    }

    /** Musicas tocadas por ultimo (mais recente primeiro). */
    fun recent(ctx: Context): List<String> =
        (sp(ctx).getString("recent", "") ?: "").split("\n").filter { it.isNotBlank() }
    fun setRecent(ctx: Context, keys: List<String>) = sp(ctx).edit().putString("recent", keys.joinToString("\n")).apply()

    // ---- download ----
    fun format(ctx: Context) = sp(ctx).getString("format", "mp3") ?: "mp3"
    fun setFormat(ctx: Context, value: String) = sp(ctx).edit().putString("format", value).apply()
    fun mp3Kbps(ctx: Context) = sp(ctx).getInt("mp3_kbps", 192)
    fun setMp3Kbps(ctx: Context, value: Int) = sp(ctx).edit().putInt("mp3_kbps", value).apply()
    fun mp4Height(ctx: Context) = sp(ctx).getInt("mp4_height", 720)
    fun setMp4Height(ctx: Context, value: Int) = sp(ctx).edit().putInt("mp4_height", value).apply()

    // ---- reproducao ----
    fun resume(ctx: Context) = sp(ctx).getBoolean("resume", false)
    fun setResume(ctx: Context, value: Boolean) = sp(ctx).edit().putBoolean("resume", value).apply()
    fun saveLast(ctx: Context, path: String, queue: String, position: Long) =
        sp(ctx).edit().putString("last_path", path).putString("last_queue", queue).putLong("last_pos", position).apply()
    fun lastPath(ctx: Context): String? = sp(ctx).getString("last_path", null)
    fun lastQueue(ctx: Context): String = sp(ctx).getString("last_queue", "Todas") ?: "Todas"
    fun lastPos(ctx: Context) = sp(ctx).getLong("last_pos", 0L)
    /** Volume do app em %: ate 100 e o volume normal, de 100 a 200 amplifica alem do celular. */
    fun volume(ctx: Context) = sp(ctx).getInt("volume", 100)
    fun setVolume(ctx: Context, value: Int) = sp(ctx).edit().putInt("volume", value).apply()

    // ---- playlists que se atualizam sozinhas ----
    fun subsJson(ctx: Context): String = sp(ctx).getString("subs", "[]") ?: "[]"
    fun setSubsJson(ctx: Context, value: String) = sp(ctx).edit().putString("subs", value).apply()
    fun syncOnOpen(ctx: Context) = sp(ctx).getBoolean("sync_open", true)
    fun setSyncOnOpen(ctx: Context, value: Boolean) = sp(ctx).edit().putBoolean("sync_open", value).apply()
    fun autoSync(ctx: Context) = sp(ctx).getBoolean("sync_auto", true)
    fun setAutoSync(ctx: Context, value: Boolean) = sp(ctx).edit().putBoolean("sync_auto", value).apply()
    fun wifiOnly(ctx: Context) = sp(ctx).getBoolean("sync_wifi", true)
    fun setWifiOnly(ctx: Context, value: Boolean) = sp(ctx).edit().putBoolean("sync_wifi", value).apply()

    // ---- ordem das playlists (musicas: "Nome"; videos: "video/Nome") ----
    fun sortMode(ctx: Context, key: String) = sp(ctx).getString("sort:$key", "original") ?: "original"
    fun setSortMode(ctx: Context, key: String, mode: String) = sp(ctx).edit().putString("sort:$key", mode).apply()

    /** Ordem personalizada: nomes de arquivo (assim sobrevive a renomear a playlist). */
    fun order(ctx: Context, key: String): List<String> =
        (sp(ctx).getString("order:$key", "") ?: "").split("\n").filter { it.isNotBlank() }
    fun setOrder(ctx: Context, key: String, files: List<String>) =
        sp(ctx).edit().putString("order:$key", files.joinToString("\n")).apply()

    fun moveKeys(ctx: Context, old: String, new: String) {
        val p = sp(ctx)
        p.edit()
            .putString("sort:$new", p.getString("sort:$old", "original"))
            .putString("order:$new", p.getString("order:$old", ""))
            .remove("sort:$old").remove("order:$old").apply()
    }
}
