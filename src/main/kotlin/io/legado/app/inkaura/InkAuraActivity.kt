// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.shell.LegadoRoot
import io.legado.app.ui.login.SourceLoginActivity
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class InkAuraActivity : ComponentActivity() {
    private lateinit var services: InkAuraServices
    private lateinit var appState: LegadoAppState
    private val audioFiles by lazy { ChapterAudioFiles(applicationContext) }
    private val playback by lazy { ChapterPlayback(applicationContext, audioFiles) }

    private var pickResult: ((Uri?) -> Unit)? = null
    private var saveResult: ((Uri?) -> Unit)? = null
    private var loginResult: (() -> Unit)? = null

    private val files = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val callback = pickResult
        pickResult = null
        callback?.invoke(uri)
    }
    private val save = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        saveResult?.invoke(result.data?.data)
        saveResult = null
    }
    private val login = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        loginResult?.invoke()
        loginResult = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }

        services = InkAuraServices(applicationContext, ::loginWithUpstream)
        appState = LegadoAppState(
            context = applicationContext,
            scope = lifecycleScope,
            services = services,
            playbackEngine = playback,
            audioFiles = audioFiles,
            pickDocument = ::pickDocument,
            createDocument = ::createDocument,
            onThemeChanged = ::applyTheme,
            openOverlayPermission = ::openOverlayPermissionSettings,
        )
        appState.initialize()
        handleIncomingIntent(intent)

        setContent {
            LegadoRoot(appState = appState)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        intent ?: return
        val streams = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return
        }
        setIntent(Intent(Intent.ACTION_MAIN))
        val items = intent.clipData?.let { clip -> List(clip.itemCount, clip::getItemAt) }.orEmpty()
        val text = (intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            ?: items.firstNotNullOfOrNull { it.text })?.toString()?.trim().orEmpty()
        val files = streams.ifEmpty { items.mapNotNull { it.uri } }.distinct()
        if (files.size > 1) {
            appState.showToast("请一次分享一本 TXT 或 EPUB 书籍")
            return
        }
        val uri = files.singleOrNull() ?: intent.data
            ?: text.takeIf { it.startsWith("content://") && it.none(Char::isWhitespace) }?.let(Uri::parse)
        appState.openExternalBook(uri, intent.type, text)
    }

    override fun onStart() {
        super.onStart()
        DesktopSubtitleManager.setAppForeground(applicationContext, true)
        appState.onAppForegrounded()
    }

    override fun onStop() {
        DesktopSubtitleManager.setAppForeground(applicationContext, false)
        super.onStop()
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        runCatching { startActivity(intent) }
    }

    private fun applyTheme(dark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    private suspend fun loginWithUpstream(key: String) = suspendCancellableCoroutine { continuation ->
        check(loginResult == null) { "正在登录书源" }
        loginResult = { if (continuation.isActive) continuation.resume(Unit) }
        login.launch(
            Intent(this, SourceLoginActivity::class.java)
                .putExtra("key", key)
                .putExtra("type", "bookSource"),
        )
    }

    private suspend fun pickDocument(mimeTypes: Array<String>): Uri? = suspendCancellableCoroutine { cont ->
        check(pickResult == null) { "正在选择文件" }
        pickResult = { if (cont.isActive) cont.resume(it) }
        try {
            files.launch(mimeTypes)
        } catch (error: Exception) {
            pickResult = null
            throw error
        }
    }

    private suspend fun createDocument(filename: String, mimeType: String): Uri? = suspendCancellableCoroutine { cont ->
        check(saveResult == null) { "正在选择保存位置" }
        saveResult = { if (cont.isActive) cont.resume(it) }
        try {
            save.launch(
                Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = mimeType.ifBlank { "application/octet-stream" }
                    putExtra(Intent.EXTRA_TITLE, filename.take(240))
                },
            )
        } catch (error: Exception) {
            saveResult = null
            throw error
        }
    }

    override fun onDestroy() {
        appState.close()
        playback.close()
        ModelWorkService.stopKeeping(this)
        pickResult = null
        saveResult = null
        loginResult = null
        super.onDestroy()
    }
}
