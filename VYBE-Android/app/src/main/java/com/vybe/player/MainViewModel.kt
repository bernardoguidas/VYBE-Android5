package com.vybe.player

import android.app.Application
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Collections
import java.util.UUID

/** Uma musica da fila de reproducao. */
data class QueueEntry(val index: Int, val path: String, val title: String, val artist: String)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val context: Application get() = getApplication()

    // ---------- navegacao e avisos ----------
    var tab by mutableIntStateOf(0)
    var showSearch by mutableStateOf(false)
    var showLibrary by mutableStateOf(false)
    var showSettings by mutableStateOf(false)
    var recentKeys by mutableStateOf(Prefs.recent(context)); private set
    var clipboardLink by mutableStateOf<String?>(null); private set
    var showQueue by mutableStateOf(false)
    var queue by mutableStateOf<List<QueueEntry>>(emptyList()); private set
    var queueIndex by mutableIntStateOf(0); private set
    var clipboardEnabled by mutableStateOf(Prefs.clipboard(context)); private set

    // ---------- favoritos ----------
    var favorites by mutableStateOf(Prefs.favorites(context)); private set
    private fun favKey(track: Track) = "${track.playlist}/${File(track.path).name}"
    fun playKey(track: Track): String = favKey(track)

    /** Ultimas musicas tocadas ("Ouvir de novo" e "Historico"). */
    val recentTracks: List<Track> get() = recentKeys.mapNotNull { key -> tracks.firstOrNull { favKey(it) == key } }

    private fun recordPlay(track: Track) {
        val key = favKey(track)
        Prefs.addPlay(context, key)
        recentKeys = (listOf(key) + recentKeys.filter { it != key }).take(30)
        Prefs.setRecent(context, recentKeys)
    }

    /** Buscas baseadas no que voce mais ouve (alimentam o feed do Inicio). */
    fun topSeeds(): List<String> {
        val plays = Prefs.plays(context)
        return tracks.filter { (plays[favKey(it)] ?: 0) > 0 }
            .sortedByDescending { plays[favKey(it)] ?: 0 }
            .take(2)
            .map { listOf(it.artist, it.title).filter { s -> s.isNotBlank() }.joinToString(" ") }
    }
    fun isFavorite(track: Track): Boolean = favKey(track) in favorites
    fun toggleFavorite(track: Track) {
        val key = favKey(track)
        favorites = if (key in favorites) favorites - key else favorites + key
        Prefs.setFavorites(context, favorites)
    }

    // ---------- musicas ----------
    var tracks by mutableStateOf<List<Track>>(emptyList()); private set
    var selectedPlaylist by mutableStateOf("Todas")
    val playlists: List<String> get() = tracks.map { it.playlist }.distinct()
    val shown: List<Track> get() = when (selectedPlaylist) {
        "Todas" -> tracks
        "Favoritas" -> tracks.filter { isFavorite(it) }
        else -> tracks.filter { it.playlist == selectedPlaylist }
    }
    private var sortVersion by mutableIntStateOf(0)
    val sortMode: String get() = if (selectedPlaylist == "Todas" || selectedPlaylist == "Favoritas") "original" else Prefs.sortMode(context, selectedPlaylist).also { sortVersion }

    // ---------- videos (aba separada) ----------
    var videos by mutableStateOf<List<VideoItem>>(emptyList()); private set
    var selectedVideoPlaylist by mutableStateOf("Todos")
    val videoPlaylists: List<String> get() = videos.map { it.playlist }.distinct()
    val shownVideos: List<VideoItem> get() =
        if (selectedVideoPlaylist == "Todos") videos else videos.filter { it.playlist == selectedVideoPlaylist }
    val videoSortMode: String get() =
        if (selectedVideoPlaylist == "Todos") "original" else Prefs.sortMode(context, "video/$selectedVideoPlaylist").also { sortVersion }

    // ---------- reproducao ----------
    var current by mutableStateOf<Track?>(null); private set
    var isPlaying by mutableStateOf(false); private set
    var shuffle by mutableStateOf(false); private set
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set
    var position by mutableLongStateOf(0L); private set
    var duration by mutableLongStateOf(0L); private set
    var volume by mutableIntStateOf(Prefs.volume(context)); private set
    var resume by mutableStateOf(Prefs.resume(context)); private set

    // ---------- temas, visualizador e video ----------

    fun applyTheme(theme: Theme) {
        look = look.copy(
            accent = Color(theme.accent), onAccent = Color(theme.onAccent), cmd = Color(theme.cmd),
            bg = Color(theme.bg), surface = Color(theme.surface), text = Color(theme.text), dim = Color(theme.dim),
            themeName = theme.name,
        )
        Prefs.setColor(context, "accent", look.accent.toArgb())
        Prefs.setColor(context, "on_accent", look.onAccent.toArgb())
        Prefs.setColor(context, "cmd", look.cmd.toArgb())
        Prefs.setColor(context, "bg", look.bg.toArgb())
        Prefs.setColor(context, "surface", look.surface.toArgb())
        Prefs.setColor(context, "text", look.text.toArgb())
        Prefs.setColor(context, "dim", look.dim.toArgb())
        Prefs.setThemeName(context, theme.name)
    }

    /** Tema atual (usado pelo botao "Padrao" de cada cor). */
    fun themeDefault(): Theme = THEMES.firstOrNull { it.name == look.themeName } ?: THEMES[0]

    fun changeVisualizer(mode: String) { visualizerMode = mode; Prefs.setVisualizer(context, mode) }

    fun cycleVisualizer() {
        val order = listOf("bars", "wave", "circle", "off")
        changeVisualizer(order[(order.indexOf(visualizerMode) + 1) % order.size])
    }

    fun openVideos(list: List<VideoItem>, index: Int) {
        pauseMusic()
        videoQueue = Pair(list, index)
    }

    fun closeVideos() { videoQueue = null }

    // ---------- aparencia ----------
    var wallpaperMode by mutableStateOf(Prefs.wallpaperMode(context)); private set
    var bgColor by mutableStateOf(Prefs.bgColor(context)?.let { Color(it) }); private set
    var photoVersion by mutableIntStateOf(0); private set
    var videoVersion by mutableIntStateOf(0); private set
    var wallpaperStatus by mutableStateOf(""); private set
    var look by mutableStateOf(
        Look(
            accent = Color(Prefs.color(context, "accent", DEFAULT_ACCENT)),
            onAccent = Color(Prefs.color(context, "on_accent", DEFAULT_ON_ACCENT)),
            cmd = Color(Prefs.color(context, "cmd", DEFAULT_CMD)),
            panelAlpha = Prefs.panelAlpha(context),
            bg = Color(Prefs.color(context, "bg", 0xFF0E0E0E.toInt())),
            surface = Color(Prefs.color(context, "surface", 0xFF181818.toInt())),
            text = Color(Prefs.color(context, "text", 0xFFFFFFFF.toInt())),
            dim = Color(Prefs.color(context, "dim", 0xFFB3B3B3.toInt())),
            themeName = Prefs.themeName(context),
        ),
    ); private set
    var visualizerMode by mutableStateOf(Prefs.visualizer(context)); private set
    var videoQueue by mutableStateOf<Pair<List<VideoItem>, Int>?>(null); private set
    var pipMode by mutableStateOf(false)

    // ---------- config ----------
    var ignoredFormats by mutableStateOf(Prefs.ignoredFormats(context)); private set
    var cookiesInstalled by mutableStateOf(cookiesFile().isFile); private set
    var updateStatus by mutableStateOf(""); private set
    var storageOk by mutableStateOf(Storage.hasAccess(context)); private set
    var subs by mutableStateOf(Subs.load(context)); private set
    var subStatus by mutableStateOf(""); private set
    var syncOnOpen by mutableStateOf(Prefs.syncOnOpen(context)); private set
    var autoSync by mutableStateOf(Prefs.autoSync(context)); private set
    var wifiOnly by mutableStateOf(Prefs.wifiOnly(context)); private set

    private var controller: MediaController? = null
    private var queueName = "Todas"
    private var restored = false

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@MainViewModel.isPlaying = isPlaying
            if (!isPlaying) saveLast()
        }
        override fun onTimelineChanged(timeline: Timeline, reason: Int) { refreshQueue() }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            refreshQueue()
            current = tracks.firstOrNull { it.path == mediaItem?.mediaId }
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
                current?.let { recordPlay(it) }
            }
            saveLast()
        }
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) { shuffle = shuffleModeEnabled }
        override fun onRepeatModeChanged(repeatMode: Int) { repeat = repeatMode }
    }

    init {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            controller = future.get().also { it.addListener(listener) }
            tryRestore()
        }, ContextCompat.getMainExecutor(context))

        migrateThenRefresh()
        viewModelScope.launch {
            DownloadState.running.collect { running -> if (!running) { refresh(); refreshVideos() } }
        }
        viewModelScope.launch {
            var tick = 0
            while (true) {
                controller?.let {
                    position = it.currentPosition.coerceAtLeast(0L)
                    duration = it.duration.takeIf { d -> d != C.TIME_UNSET } ?: 0L
                }
                if (++tick % 6 == 0 && isPlaying) saveLast()
                delay(500)
            }
        }
        SyncScheduler.update(context)
        if (syncOnOpen && subs.isNotEmpty()) syncNow()
    }

    /** Leva o que estava na pasta interna do app para Downloads/VYBE MUSICS e le as bibliotecas. */
    private fun migrateThenRefresh() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Storage.migrate(context) }
            refresh()
            refreshVideos()
        }
    }

    /** Chamado ao voltar para o app: se o acesso aos arquivos mudou, troca de pasta e recarrega. */
    fun checkStorage() {
        val now = Storage.hasAccess(context)
        if (now != storageOk) {
            storageOk = now
            migrateThenRefresh()
        }
    }

    fun refresh() {
        viewModelScope.launch {
            tracks = withContext(Dispatchers.IO) { Library.scan(context) }
            sortVersion++
            if (selectedPlaylist != "Todas" && selectedPlaylist != "Favoritas" && selectedPlaylist !in playlists) selectedPlaylist = "Todas"
            tryRestore()
        }
    }

    fun refreshVideos() {
        viewModelScope.launch {
            videos = withContext(Dispatchers.IO) { Library.scanVideos(context) }
            sortVersion++
            if (selectedVideoPlaylist != "Todos" && selectedVideoPlaylist !in videoPlaylists) selectedVideoPlaylist = "Todos"
        }
    }

    // ---------- fila de reproducao ----------

    private fun refreshQueue() {
        val c = controller ?: return
        queue = (0 until c.mediaItemCount).map { i ->
            val media = c.getMediaItemAt(i)
            QueueEntry(i, media.mediaId, media.mediaMetadata.title?.toString() ?: media.mediaId, media.mediaMetadata.artist?.toString() ?: "")
        }
        queueIndex = c.currentMediaItemIndex
    }

    fun jumpTo(index: Int) { controller?.let { it.seekToDefaultPosition(index); it.play() } }
    fun moveInQueue(from: Int, to: Int) { controller?.moveMediaItem(from, to) }
    fun removeFromQueueAt(index: Int) { controller?.removeMediaItem(index) }

    // ---------- reproducao ----------

    private fun item(track: Track) = MediaItem.Builder()
        .setMediaId(track.path)
        .setUri(Uri.fromFile(File(track.path)))
        .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).build())
        .build()

    fun play(list: List<Track>, index: Int, shuffleOn: Boolean? = null) {
        val c = controller ?: return
        if (list.isEmpty()) return
        shuffleOn?.let { c.shuffleModeEnabled = it }
        queueName = selectedPlaylist
        c.setMediaItems(list.map { item(it) }, index, 0L)
        c.prepare()
        c.play()
        current = list[index]
        recordPlay(list[index])
    }

    fun playAll(shuffleOn: Boolean) {
        val list = shown
        if (list.isEmpty()) return
        play(list, if (shuffleOn) list.indices.random() else 0, shuffleOn)
    }

    fun playNext(track: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) play(listOf(track), 0) else c.addMediaItem(c.currentMediaItemIndex + 1, item(track))
    }

    fun addToQueue(track: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) play(listOf(track), 0) else c.addMediaItem(item(track))
    }

    fun pauseMusic() { controller?.pause() }
    fun togglePlay() { controller?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }
    fun seekFraction(fraction: Float) { if (duration > 0) controller?.seekTo((fraction * duration).toLong()) }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    /** Volume do app de 0 a 200% (acima de 100% amplifica alem do volume do celular). */
    fun changeVolume(percent: Int) {
        volume = percent.coerceIn(0, 200)
        AudioBoost.set(context, volume)
    }

    // ---------- voltar de onde parou ----------

    private fun saveLast() {
        if (!resume) return
        val track = current ?: return
        Prefs.saveLast(context, track.path, queueName, controller?.currentPosition?.coerceAtLeast(0L) ?: position)
    }

    private fun tryRestore() {
        if (restored || !resume) return
        val c = controller ?: return
        if (tracks.isEmpty()) return
        restored = true
        if (c.mediaItemCount > 0) return
        val path = Prefs.lastPath(context) ?: return
        val queue = Prefs.lastQueue(context)
        val list = tracks.filter { it.playlist == queue }.ifEmpty { tracks }
        val index = list.indexOfFirst { it.path == path }
        if (index < 0) return
        queueName = queue
        c.setMediaItems(list.map { item(it) }, index, Prefs.lastPos(context))
        c.prepare() // fica pausado no mesmo ponto; e so tocar em play
        current = list[index]
    }

    fun changeResume(value: Boolean) {
        resume = value
        Prefs.setResume(context, value)
        if (value) saveLast()
    }

    // ---------- biblioteca de musicas ----------

    private fun removeFromQueue(path: String) {
        val c = controller ?: return
        for (i in c.mediaItemCount - 1 downTo 0) {
            if (c.getMediaItemAt(i).mediaId == path) c.removeMediaItem(i)
        }
        if (c.mediaItemCount == 0) current = null
    }

    fun deleteTrack(track: Track) {
        removeFromQueue(track.path)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Library.deleteTrack(track.path) }
            refresh()
        }
    }

    fun deletePlaylist(name: String) {
        tracks.filter { it.playlist == name }.forEach { removeFromQueue(it.path) }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Library.deletePlaylist(context, name) }
            selectedPlaylist = "Todas"
            refresh()
        }
    }

    fun renamePlaylist(old: String, new: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { Library.renamePlaylist(context, old, new) }
            if (ok) {
                selectedPlaylist = new.replace(Regex("[\\\\/:*?\"<>|]"), "").trim()
                refresh()
            }
            onResult(ok)
        }
    }

    fun setSort(playlist: String, mode: String) {
        Prefs.setSortMode(context, playlist, mode)
        refresh()
    }

    /** "Inverter ordem": alterna entre a ordem original e a invertida. */
    fun toggleReverse(playlist: String) {
        setSort(playlist, if (Prefs.sortMode(context, playlist) == "reverse") "original" else "reverse")
    }

    fun moveTrack(track: Track, delta: Int) {
        val names = tracks.filter { it.playlist == track.playlist }.map { File(it.path).name }.toMutableList()
        val from = names.indexOf(File(track.path).name)
        val to = from + delta
        if (from < 0 || to < 0 || to >= names.size) return
        Collections.swap(names, from, to)
        Prefs.setOrder(context, track.playlist, names)
        Prefs.setSortMode(context, track.playlist, "custom")
        refresh()
    }

    // ---------- biblioteca de videos ----------

    fun deleteVideo(video: VideoItem) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { File(video.path).delete() }
            refreshVideos()
        }
    }

    fun deleteVideoPlaylist(name: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Library.deleteVideoPlaylist(context, name) }
            selectedVideoPlaylist = "Todos"
            refreshVideos()
        }
    }

    fun setVideoSort(playlist: String, mode: String) {
        Prefs.setSortMode(context, "video/$playlist", mode)
        refreshVideos()
    }

    fun toggleVideoReverse(playlist: String) {
        setVideoSort(playlist, if (Prefs.sortMode(context, "video/$playlist") == "reverse") "original" else "reverse")
    }

    fun moveVideo(video: VideoItem, delta: Int) {
        val names = videos.filter { it.playlist == video.playlist }.map { File(it.path).name }.toMutableList()
        val from = names.indexOf(File(video.path).name)
        val to = from + delta
        if (from < 0 || to < 0 || to >= names.size) return
        Collections.swap(names, from, to)
        Prefs.setOrder(context, "video/${video.playlist}", names)
        Prefs.setSortMode(context, "video/${video.playlist}", "custom")
        refreshVideos()
    }

    // ---------- aparencia ----------

    fun changeWallpaperMode(mode: String) { wallpaperMode = mode; Prefs.setWallpaperMode(context, mode) }

    fun changeBgColor(color: Color?) { bgColor = color; Prefs.setBgColor(context, color?.toArgb()) }

    fun setAccent(color: Color) { look = look.copy(accent = color); Prefs.setColor(context, "accent", color.toArgb()) }
    fun setOnAccent(color: Color) { look = look.copy(onAccent = color); Prefs.setColor(context, "on_accent", color.toArgb()) }
    fun setCmd(color: Color) { look = look.copy(cmd = color); Prefs.setColor(context, "cmd", color.toArgb()) }
    fun setPanelAlpha(value: Float) { look = look.copy(panelAlpha = value); Prefs.setPanelAlpha(context, value) }

    /** Copia a foto/video escolhido na galeria (ou no Google Fotos) para dentro do app. */
    fun importWallpaper(uri: Uri, video: Boolean) {
        wallpaperStatus = "Copiando..."
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val destination = File(context.filesDir, if (video) "wallpaper_video" else "wallpaper_photo")
                    context.contentResolver.openInputStream(uri)?.use { input -> destination.outputStream().use { input.copyTo(it) } }
                    destination.length() > 0
                } catch (_: Exception) {
                    false
                }
            }
            if (ok) {
                if (video) videoVersion++ else photoVersion++
                changeWallpaperMode(if (video) "video" else "photo")
                wallpaperStatus = "Pronto! Papel de parede aplicado."
            } else {
                wallpaperStatus = "Não consegui abrir esse arquivo."
            }
        }
    }

    // ---------- configuracoes ----------

    fun setFormatEnabled(format: String, enabled: Boolean) {
        ignoredFormats = if (enabled) ignoredFormats - format else ignoredFormats + format
        Prefs.setIgnoredFormats(context, ignoredFormats)
        refresh()
    }

    private fun cookiesFile() = File(context.filesDir, "cookies.txt")

    fun importCookies(uri: Uri) {
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                cookiesFile().outputStream().use { input.copyTo(it) }
            }
            updateStatus = "cookies.txt importado."
        } catch (e: Exception) {
            updateStatus = "Nao consegui importar: ${e.message}"
        }
        cookiesInstalled = cookiesFile().isFile
    }

    fun removeCookies() {
        cookiesFile().delete()
        cookiesInstalled = false
        updateStatus = "cookies.txt removido."
    }

    fun updateYtDlp() {
        updateStatus = "Atualizando o yt-dlp..."
        viewModelScope.launch {
            updateStatus = withContext(Dispatchers.IO) {
                try {
                    val status = YoutubeDL.getInstance().updateYoutubeDL(context)
                    "yt-dlp: ${status ?: "ja esta na versao mais recente"}"
                } catch (e: Exception) {
                    "Falha ao atualizar: ${e.message}"
                }
            }
        }
    }

    // ---------- playlists que se atualizam sozinhas ----------

    fun addSubscription(url: String, format: String, quality: Int, title: String? = null) {
        val link = url.trim()
        if (!link.startsWith("http")) { subStatus = "Cole um link de playlist (começa com https://)."; return }
        if (subs.any { it.url == link }) { subStatus = "Essa playlist já está na lista."; return }
        subStatus = "Adicionando..."
        viewModelScope.launch {
            val name = title?.takeIf { it.isNotBlank() } ?: withContext(Dispatchers.IO) { fetchTitle(link) }
            val sub = Subscription(UUID.randomUUID().toString().take(8), link, name, format, quality)
            subs = subs + sub
            Subs.save(context, subs)
            SyncScheduler.update(context)
            subStatus = "Playlist \"$name\" adicionada. Toque em Sincronizar agora para baixar."
        }
    }

    private fun fetchTitle(link: String): String = try {
        while (!Boot.ready && Boot.error == null) Thread.sleep(200)
        val request = YoutubeDLRequest(link).apply {
            addOption("--flat-playlist")
            addOption("--dump-single-json")
            addOption("--playlist-end", "1")
            addOption("--no-warnings")
            cookiesFile().takeIf { it.isFile }?.let { addOption("--cookies", it.absolutePath) }
        }
        val out = YoutubeDL.getInstance().execute(request).out
        JSONObject(out.substring(out.indexOf('{'))).optString("title", "Playlist").ifBlank { "Playlist" }
    } catch (_: Exception) {
        "Playlist"
    }

    fun removeSubscription(sub: Subscription) {
        subs = subs - sub
        Subs.save(context, subs)
        Subs.archive(context, sub.id).delete()
        SyncScheduler.update(context)
    }

    fun syncNow() {
        ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java).setAction(DownloadService.ACTION_SYNC))
    }

    fun changeSyncOnOpen(value: Boolean) { syncOnOpen = value; Prefs.setSyncOnOpen(context, value) }
    fun changeAutoSync(value: Boolean) { autoSync = value; Prefs.setAutoSync(context, value); SyncScheduler.update(context) }
    fun changeWifiOnly(value: Boolean) { wifiOnly = value; Prefs.setWifiOnly(context, value); SyncScheduler.update(context) }

    // ---------- link copiado ----------

    /** Se o link copiado for do YouTube e ainda nao foi oferecido, mostra o aviso "Buscar?". */
    fun checkClipboard() {
        if (!clipboardEnabled) return
        try {
            val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip ?: return
            if (clip.itemCount == 0) return
            val text = clip.getItemAt(0).coerceToText(context)?.toString() ?: return
            val link = Regex("https?://\\S+").find(text)?.value ?: return
            val youtube = link.contains("youtube.com") || link.contains("youtu.be")
            if (youtube && link != Prefs.lastClip(context)) clipboardLink = link
        } catch (_: Exception) {
        }
    }

    fun dismissClipboard() {
        clipboardLink?.let { Prefs.setLastClip(context, it) }
        clipboardLink = null
    }

    fun changeClipboard(value: Boolean) { clipboardEnabled = value; Prefs.setClipboard(context, value) }

    override fun onCleared() {
        saveLast()
        controller?.removeListener(listener)
        controller?.release()
        super.onCleared()
    }

    companion object {
        val DEFAULT_ACCENT = 0xFF1ED760.toInt()
        val DEFAULT_ON_ACCENT = 0xFF000000.toInt()
        val DEFAULT_CMD = 0xFFB3B3B3.toInt()
    }
}
