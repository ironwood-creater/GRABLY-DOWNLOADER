package com.grabbly.downloader.ui.quick

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grabbly.downloader.AppContainer
import com.grabbly.downloader.data.ApiException
import com.grabbly.downloader.data.DownloadOption
import com.grabbly.downloader.data.GrablyApi
import com.grabbly.downloader.data.LinkCheck
import com.grabbly.downloader.data.LinkDetector
import com.grabbly.downloader.data.MediaItem
import com.grabbly.downloader.data.Platform
import com.grabbly.downloader.data.VideoInfo
import com.grabbly.downloader.util.QualityPicker
import com.grabbly.downloader.util.QualityPreference
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the quick download popup shows. */
sealed interface QuickState {
    /** Opened from the Quick Settings tile: reading the copied link once the popup is on screen */
    data object ReadingClipboard : QuickState

    data class Finding(val url: String, val platform: Platform) : QuickState

    /** Found: [picks] is what one tap on Download saves (the quality set in Settings, or the best). */
    data class Ready(val video: VideoInfo, val picks: List<Pair<MediaItem, DownloadOption>>) : QuickState {
        val isAlbum: Boolean get() = video.hasSeveral
    }

    data class Started(val title: String, val count: Int) : QuickState

    /** [link] is the link to open in the full app, when there is one */
    data class Problem(val message: String, val link: String? = null) : QuickState
}

object QuickPicks {
    /** One choice per video or photo of the post, in the quality the user set (best when "Ask every time"). */
    fun of(video: VideoInfo, preference: QualityPreference): List<Pair<MediaItem, DownloadOption>> =
        video.allItems.mapNotNull { item -> QualityPicker.pick(item.options, preference, canAsk = false)?.let { item to it } }
}

/**
 * The small popup that opens over TikTok, Instagram and the rest when a link is shared to Grably (or the
 * Quick Settings tile is tapped after copying one): finds the video and downloads it with one tap.
 */
class QuickDownloadViewModel(container: AppContainer) : ViewModel() {
    private val api = container.api
    private val downloads = container.downloads
    private val settings = container.settings

    private val _state = MutableStateFlow<QuickState?>(null)
    val state: StateFlow<QuickState?> = _state.asStateFlow()

    private var job: Job? = null

    fun waitForClipboard() {
        job?.cancel()
        _state.value = QuickState.ReadingClipboard
    }

    /** The copied text, read once the popup had focus (Android only lets the app on screen read it). */
    fun onClipboard(text: String?) {
        if (_state.value != QuickState.ReadingClipboard) return
        if (text.isNullOrBlank()) {
            _state.value = QuickState.Problem("Nothing is copied. In TikTok, Instagram or another app, tap Share, then Copy link, and try again.")
            return
        }
        onShared(text)
    }

    /** Text shared to Grably. Finds the first supported link in it and looks it up. */
    fun onShared(text: String) {
        job?.cancel()
        val url = when (val check = LinkDetector.check(text)) {
            LinkCheck.Empty, LinkCheck.Invalid -> {
                _state.value = QuickState.Problem("That isn't a video link. In the app, tap Share, then Copy link or Grably.")
                return
            }
            is LinkCheck.Unsupported -> {
                _state.value = QuickState.Problem("Grably doesn't support ${check.host} yet. It works with ${Platform.allNames}.")
                return
            }
            is LinkCheck.Supported -> {
                _state.value = QuickState.Finding(check.url, check.platform)
                check.url
            }
        }
        job = viewModelScope.launch {
            try {
                val video = api.info(url)
                val picks = QuickPicks.of(video, settings.quality.value)
                if (picks.isEmpty()) {
                    _state.value = QuickState.Problem("This video can't be downloaded. It may be private or removed.")
                } else if (settings.autoDownload.value) {
                    start(video, picks)
                } else {
                    _state.value = QuickState.Ready(video, picks)
                }
            } catch (e: ApiException) {
                _state.value = QuickState.Problem(e.message ?: GrablyApi.GENERIC_ERROR, link = url)
            }
        }
    }

    /** The Download button: what [QuickState.Ready.picks] holds. */
    fun download() {
        val ready = _state.value as? QuickState.Ready ?: return
        start(ready.video, ready.picks)
    }

    /** A quality chosen under "Other qualities" (a post with one video). */
    fun download(option: DownloadOption) {
        val ready = _state.value as? QuickState.Ready ?: return
        start(ready.video, listOf(ready.video.allItems.first() to option))
    }

    private fun start(video: VideoInfo, picks: List<Pair<MediaItem, DownloadOption>>) {
        _state.value = QuickState.Started(video.title, picks.size)
        // Not cancelled when the popup closes straight away: the download is queued either way
        viewModelScope.launch {
            withContext(NonCancellable) {
                picks.forEach { (item, option) -> downloads.start(video, option, item) }
            }
        }
    }

    /** Whether to ask for notifications once, so the user sees the download's progress and "Saved". */
    var askedForNotifications: Boolean
        get() = settings.askedForNotifications
        set(value) {
            settings.askedForNotifications = value
        }

    /** Remembers the copied link as seen, so Home doesn't offer it again when Grably is opened. */
    fun markClipboardSeen(stamp: Long) {
        settings.lastClipboardStamp = stamp
    }
}
