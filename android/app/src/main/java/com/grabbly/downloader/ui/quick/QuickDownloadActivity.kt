package com.grabbly.downloader.ui.quick

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.grabbly.downloader.MainActivity
import com.grabbly.downloader.appContainer
import com.grabbly.downloader.ui.theme.GrablyTheme
import com.grabbly.downloader.util.RefreshRate
import com.grabbly.downloader.util.SystemActions
import kotlinx.coroutines.CompletableDeferred

/**
 * "Share → Grably" in TikTok, Instagram and the other apps, and the Grably Quick Settings tile: a small
 * popup over the app the user is in, so they can download without leaving it. See [QuickDownloadPopup].
 */
class QuickDownloadActivity : ComponentActivity() {

    private val viewModel: QuickDownloadViewModel by viewModels {
        viewModelFactory { initializer { QuickDownloadViewModel(appContainer) } }
    }

    /** Opened from the tile: read the copied link as soon as the popup has focus */
    private var readClipboardOnFocus = false

    /** Completed when the notifications question (asked once, with the first download) is answered */
    private var permissionAnswer: CompletableDeferred<Unit>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        RefreshRate.preferHighest(this)
        if (savedInstanceState == null) {
            handle(intent)
        } else if (viewModel.state.value == QuickState.ReadingClipboard) {
            readClipboardOnFocus = true
        }

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                permissionAnswer?.complete(Unit)
            }
            GrablyTheme {
                QuickDownloadPopup(
                    state = state,
                    onDownload = viewModel::download,
                    onDownloadOption = viewModel::download,
                    onOpenApp = ::openApp,
                    onSeeDownloads = ::seeDownloads,
                    onStarted = { askForNotificationsOnce { askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) } },
                    onClose = ::finish,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && readClipboardOnFocus) readClipboard()
    }

    private fun handle(intent: Intent) {
        when {
            intent.getBooleanExtra(EXTRA_FROM_CLIPBOARD, false) -> {
                viewModel.waitForClipboard()
                readClipboardOnFocus = true
                if (hasWindowFocus()) readClipboard()
            }
            intent.action == Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                viewModel.onShared(text.orEmpty())
            }
            else -> finish()
        }
    }

    /** Android only lets the app on screen read the clipboard, so this waits until the popup has focus. */
    private fun readClipboard() {
        readClipboardOnFocus = false
        val copied = SystemActions.newClipboardText(this, lastStamp = Long.MIN_VALUE)
        copied?.let { viewModel.markClipboardSeen(it.second) }
        viewModel.onClipboard(copied?.first)
    }

    /** The first time something is downloaded, asks to show its progress and "Saved" notification. */
    private suspend fun askForNotificationsOnce(ask: () -> Unit) {
        if (Build.VERSION.SDK_INT < 33 || viewModel.askedForNotifications) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        viewModel.askedForNotifications = true
        val answer = CompletableDeferred<Unit>().also { permissionAnswer = it }
        ask()
        answer.await()
    }

    /** Opens the full app: with the link, so it can be looked at there, or on Home. */
    private fun openApp(link: String?) {
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (link != null) open.setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
        startActivity(open)
        finish()
    }

    private fun seeDownloads() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_DOWNLOADS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    companion object {
        private const val EXTRA_FROM_CLIPBOARD = "from_clipboard"

        /** Opens the popup for the link on the clipboard (the Quick Settings tile). */
        fun forCopiedLink(context: Context): Intent =
            Intent(context, QuickDownloadActivity::class.java)
                .putExtra(EXTRA_FROM_CLIPBOARD, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
