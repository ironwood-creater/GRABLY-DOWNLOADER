package com.grabbly.downloader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabbly.downloader.ads.Ads
import com.grabbly.downloader.ui.GrablyAppContent
import com.grabbly.downloader.ui.theme.GrablyTheme
import com.grabbly.downloader.util.RefreshRate
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** A link shared to Grably from another app (Share → Grably) */
    private val sharedText = MutableStateFlow<String?>(null)

    /** Set when a download notification is tapped */
    private val openDownloads = MutableStateFlow(false)

    /** Set when a "Saved" notification is tapped: the download to open in the player */
    private val openPlayer = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Scroll and animate at the screen's full speed: 90 or 120 Hz where the phone has it
        RefreshRate.preferHighest(this)
        // Only handle the launch intent once, not again after rotation
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val shared by sharedText.collectAsStateWithLifecycle()
            val showDownloads by openDownloads.collectAsStateWithLifecycle()
            val playId by openPlayer.collectAsStateWithLifecycle()
            GrablyTheme {
                GrablyAppContent(
                    container = appContainer,
                    sharedText = shared,
                    onSharedTextHandled = { sharedText.value = null },
                    openDownloads = showDownloads,
                    onOpenDownloadsHandled = { openDownloads.value = false },
                    openPlayer = playId,
                    onOpenPlayerHandled = { openPlayer.value = null },
                )
            }
        }
        // Google's ad consent message where the law asks for it, then the ads start (see Ads)
        Ads.gatherConsent(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        when {
            intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                if (!text.isNullOrBlank()) sharedText.value = text
            }
            intent.getBooleanExtra(EXTRA_OPEN_DOWNLOADS, false) -> openDownloads.value = true
            intent.getLongExtra(EXTRA_PLAY_ID, -1L) >= 0 -> openPlayer.value = intent.getLongExtra(EXTRA_PLAY_ID, -1L)
        }
    }

    companion object {
        const val EXTRA_OPEN_DOWNLOADS = "open_downloads"
        const val EXTRA_PLAY_ID = "play_id"
    }
}
