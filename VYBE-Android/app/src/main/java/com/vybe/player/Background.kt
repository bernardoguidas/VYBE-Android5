package com.vybe.player

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File


/** Fundo do app: capa da musica, foto, video em loop ou cor lisa (padrao ou escolhida). */
@Composable
fun AppBackground(vm: MainViewModel) {
    val base = if (vm.wallpaperMode == "none") (vm.bgColor ?: vm.look.bg) else vm.look.bg
    Box(Modifier.fillMaxSize().background(base)) {
        when (vm.wallpaperMode) {
            "cover" -> CoverWallpaper(vm.current?.path)
            "photo" -> PhotoWallpaper(vm.photoVersion)
            "video" -> VideoWallpaper(vm.videoVersion)
        }
    }
}

@Composable
private fun PhotoWallpaper(version: Int) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, version) {
        value = withContext(Dispatchers.IO) {
            val file = File(context.filesDir, "wallpaper_photo")
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 2000 || bounds.outHeight / sample > 2000) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }
    }
    Box(Modifier.fillMaxSize()) {
        bitmap?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Box(Modifier.fillMaxSize().background(LocalLook.current.bg.copy(alpha = 0.5f)))
    }
}

@Composable
private fun VideoWallpaper(version: Int) {
    val context = LocalContext.current
    val file = File(context.filesDir, "wallpaper_video")
    if (!file.exists()) return
    val exo = remember(version) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(exo) { onDispose { exo.release() } }
    // para o video quando o app sai da tela (economiza bateria) e volta sozinho
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, exo) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) exo.pause() else if (event == Lifecycle.Event.ON_START) exo.play()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    player = exo
                }
            },
            update = { it.player = exo },
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(LocalLook.current.bg.copy(alpha = 0.5f)))
    }
}
