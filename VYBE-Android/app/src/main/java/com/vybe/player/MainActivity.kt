@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.vybe.player

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.ContextWrapper
import android.content.res.Configuration
import android.util.Rational
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private val search: SearchViewModel by viewModels()
    private val discover: DiscoverViewModel by viewModels()
    private val home: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VybeTheme(vm.look) { Root(vm, search, discover, home) } }
        handleShare(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShare(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) vm.checkClipboard() // so o app em primeiro plano consegue ler a area de transferencia
    }

    /** Ao sair do app com um video tocando, ele vira uma janela flutuante (picture-in-picture). */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (vm.videoQueue != null) enterPip(this)
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        vm.pipMode = isInPictureInPictureMode
    }

    /** Link enviado pelo "Compartilhar" de outro app (ex.: YouTube): abre a busca ja preenchida. */
    private fun handleShare(intent: Intent?) {
        if (intent == null || intent.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val link = Regex("https?://\\S+").find(text)?.value ?: return
        intent.action = null // nao repetir ao girar a tela
        vm.showSearch = true
        search.query = link
        search.search()
    }
}

@Composable
fun VybeTheme(look: Look, content: @Composable () -> Unit) {
    val dark = look.bg.luminance() < 0.5f
    val variant = lerp(look.surface, look.text, 0.10f)
    val container = lerp(look.surface, look.accent, 0.25f)
    val error = Color(0xFFFF6B6B)
    val scheme = if (dark) {
        darkColorScheme(
            primary = look.accent, onPrimary = look.onAccent, secondary = look.accent,
            secondaryContainer = container, onSecondaryContainer = look.text,
            background = look.bg, surface = look.surface, surfaceVariant = variant,
            onBackground = look.text, onSurface = look.text, onSurfaceVariant = look.dim, error = error,
        )
    } else {
        lightColorScheme(
            primary = look.accent, onPrimary = look.onAccent, secondary = look.accent,
            secondaryContainer = container, onSecondaryContainer = look.text,
            background = look.bg, surface = look.surface, surfaceVariant = variant,
            onBackground = look.text, onSurface = look.text, onSurfaceVariant = look.dim, error = error,
        )
    }
    CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

@Composable
fun Root(vm: MainViewModel, search: SearchViewModel, discover: DiscoverViewModel, home: HomeViewModel) {
    val tab = vm.tab
    var showFull by remember { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val context = LocalContext.current
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.checkStorage() }
    var askStorage by remember { mutableStateOf(true) }
    // ao voltar das configuracoes do Android, confere se o acesso aos arquivos foi liberado
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) vm.checkStorage() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (!vm.storageOk && askStorage) {
        AlertDialog(
            onDismissRequest = { askStorage = false },
            title = { Text("Salvar em Downloads?") },
            text = {
                Text(
                    "Para guardar tudo em Downloads/VYBE MUSICS (com as pastas MP3 e MP4), o VYBE precisa de acesso aos arquivos. " +
                        "Sem isso, os arquivos ficam na pasta interna do app.",
                )
            },
            confirmButton = {
                TextButton(onClick = { askStorage = false; requestStorageAccess(context, storagePermission) }) { Text("Permitir") }
            },
            dismissButton = { TextButton(onClick = { askStorage = false }) { Text("Agora não") } },
        )
    }
    vm.clipboardLink?.let { link ->
        AlertDialog(
            onDismissRequest = { vm.dismissClipboard() },
            title = { Text("Link copiado") },
            text = { Text("Encontrei um link do YouTube copiado:\n$link\n\nQuer buscar para baixar?") },
            confirmButton = {
                TextButton(onClick = { vm.dismissClipboard(); vm.showSearch = true; search.query = link; search.search() }) { Text("Buscar") }
            },
            dismissButton = { TextButton(onClick = { vm.dismissClipboard() }) { Text("Ignorar") } },
        )
    }
    Box(Modifier.fillMaxSize()) {
        AppBackground(vm)
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                Column {
                    if (vm.current != null) MiniPlayer(vm) { showFull = true }
                    NavigationBar(containerColor = panel()) {
                        NavigationBarItem(selected = tab == 0, onClick = { vm.tab = 0 },
                            icon = { Icon(VIcons.Home, null) }, label = { Text("Início") })
                        NavigationBarItem(selected = tab == 1, onClick = { vm.tab = 1 },
                            icon = { Icon(VIcons.Music, null) }, label = { Text("Música") })
                        NavigationBarItem(selected = tab == 2, onClick = { vm.tab = 2 },
                            icon = { Icon(VIcons.Movie, null) }, label = { Text("Vídeos") })
                        NavigationBarItem(selected = tab == 3, onClick = { vm.tab = 3 },
                            icon = { Icon(VIcons.Folder, null) }, label = { Text("Arquivos") })
                        NavigationBarItem(selected = tab == 4, onClick = { vm.tab = 4 },
                            icon = { Icon(VIcons.Person, null) }, label = { Text("Eu") })
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (tab) {
                    0 -> HomeScreen(vm, home, search)
                    1 -> MusicHubScreen(vm, home, discover, search)
                    2 -> VideosScreen(vm)
                    3 -> FilesScreen(vm)
                    else -> ProfileScreen(vm)
                }
            }
        }
        if (vm.showLibrary) OverlayPage("Minha biblioteca", onClose = { vm.showLibrary = false }) { PlayerScreen(vm) }
        if (vm.showSettings) OverlayPage("Configurações", onClose = { vm.showSettings = false }) { SettingsScreen(vm, storagePermission) }
        if (vm.showSearch) OverlayPage("Buscar e baixar", onClose = { vm.showSearch = false }) { DownloadScreen(search, vm) }
        if (showFull) FullPlayer(vm) { showFull = false }
        if (vm.showQueue) QueueScreen(vm) { vm.showQueue = false }
        vm.videoQueue?.let { (list, start) -> VideoOverlay(list, start, vm) }
    }
}

/** Android 11+: abre a tela "Acesso a todos os arquivos"; Android 10 ou menos: pede a permissao de gravar. */
fun requestStorageAccess(context: Context, legacyLauncher: ActivityResultLauncher<String>) {
    if (Build.VERSION.SDK_INT >= 30) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Exception) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    } else {
        legacyLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
}

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** Janela flutuante (picture-in-picture) para o video; precisa do Android 8 ou mais novo. */
fun enterPip(context: Context) {
    if (Build.VERSION.SDK_INT < 26) return
    val activity = context.findActivity() ?: return
    try {
        activity.enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
    } catch (_: Exception) {
    }
}
