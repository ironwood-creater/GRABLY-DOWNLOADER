package com.grabbly.downloader.ui

import com.grabbly.downloader.data.DownloadOption
import com.grabbly.downloader.data.MediaItem
import com.grabbly.downloader.data.VideoInfo
import com.grabbly.downloader.ui.quick.QuickPicks
import com.grabbly.downloader.util.QualityPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What one tap on the popup's Download button saves. */
class QuickPicksTest {
    private val v1080 = DownloadOption("v1080", "video", "MP4", "1080p")
    private val v720 = DownloadOption("v720", "video", "MP4", "720p")
    private val audio = DownloadOption("audio", "audio", "MP3", "Audio only")
    private val photo = DownloadOption("photo", "photo", "JPG", "1080 × 1350")

    private val clip = VideoInfo(
        platform = "tiktok", platformName = "TikTok", url = "https://www.tiktok.com/@a/video/1", title = "Clip",
        options = listOf(v1080, v720, audio),
    )

    @Test
    fun aVideoIsSavedInTheBestQualityWhenTheUserWouldBeAsked() {
        val picks = QuickPicks.of(clip, QualityPreference.Ask)
        assertEquals(listOf("v1080"), picks.map { it.second.id })
    }

    @Test
    fun theQualityFromSettingsIsUsed() {
        assertEquals("v720", QuickPicks.of(clip, QualityPreference.P720).single().second.id)
        assertEquals("audio", QuickPicks.of(clip, QualityPreference.Audio).single().second.id)
    }

    @Test
    fun anAlbumSavesEveryVideoAndPhoto() {
        val album = clip.copy(
            items = listOf(
                MediaItem(1, "video", options = listOf(v720)),
                MediaItem(2, "photo", options = listOf(photo)),
                MediaItem(3, "photo", options = emptyList()), // nothing to save: skipped
            ),
        )
        val picks = QuickPicks.of(album, QualityPreference.Best)
        assertEquals(listOf(1 to "v720", 2 to "photo"), picks.map { it.first.index to it.second.id })
    }

    @Test
    fun aPostWithNothingToSaveGivesNothing() {
        assertTrue(QuickPicks.of(clip.copy(options = emptyList()), QualityPreference.Best).isEmpty())
    }
}
