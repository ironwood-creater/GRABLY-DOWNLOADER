package com.grabbly.downloader

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.grabbly.downloader.ui.quick.QuickDownloadActivity
import com.grabbly.downloader.util.QualityPreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "Share → Grably": the small popup that opens over the other app. Needs the stand-in server
 * (android/ci/fake_server.py), like the download tests in [AppTest].
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class QuickDownloadTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext
    private val container get() = app.appContainer
    private var scenario: ActivityScenario<QuickDownloadActivity>? = null

    @Before
    fun prepare() {
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        startClean()
    }

    @After
    fun cleanUp() {
        scenario?.close()
        startClean()
    }

    private fun startClean() {
        container.database.clearAllTables()
        container.settings.setQuality(QualityPreference.Ask)
        container.settings.setAutoDownload(false)
    }

    private fun share(text: String) {
        val intent = Intent(app, QuickDownloadActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
        scenario = ActivityScenario.launch(intent)
    }

    private fun waitFor(what: String, timeoutMs: Long = 15_000, text: String) {
        try {
            compose.waitUntilAtLeastOneExists(hasText(text, substring = true), timeoutMs)
        } catch (e: Throwable) {
            throw AssertionError("$what didn't appear. On screen:\n${compose.onAllNodes(isRoot()).printToString(maxDepth = 12)}", e)
        }
    }

    private fun downloadCount() = runBlocking { container.downloads.all.first().size }

    @Test
    fun sharedLinkDownloadsWithOneTap() {
        assumeTrue("needs the stand-in server", BuildConfig.API_BASE_URL.contains("10.0.2.2"))
        share("Look at this https://www.tiktok.com/@grably/video/1234567890 #fun")

        waitFor("the video", text = "Grably test clip")
        // "Ask every time" in Settings: one tap saves the best quality
        compose.onNodeWithText("MP4 · 720p").assertExists()
        compose.onNodeWithText("Download").performClick()
        waitFor("the confirmation", text = "Downloading")
        compose.waitUntil(10_000) { downloadCount() == 1 }

        // Then it gets out of the way, back to the app the link came from
        compose.waitUntil(10_000) { scenario?.state == Lifecycle.State.DESTROYED }
        assertEquals(1, downloadCount())
    }

    @Test
    fun otherQualitiesCanBeChosen() {
        assumeTrue("needs the stand-in server", BuildConfig.API_BASE_URL.contains("10.0.2.2"))
        share("https://www.tiktok.com/@grably/video/1234567890")

        waitFor("the video", text = "Grably test clip")
        compose.onNodeWithText("Other qualities").performClick()
        compose.onNodeWithText("MP3 · Audio only").performClick()
        waitFor("the confirmation", text = "Downloading")
        compose.waitUntil(10_000) { downloadCount() == 1 }
        val saved = runBlocking { container.downloads.all.first().single() }
        assertEquals("audio", saved.optionId)
    }

    @Test
    fun albumDownloadsEverything() {
        assumeTrue("needs the stand-in server", BuildConfig.API_BASE_URL.contains("10.0.2.2"))
        share("https://www.instagram.com/p/Ccarousel/")

        waitFor("the album", text = "Beach day album")
        compose.onNodeWithText("Download all 3").performClick()
        waitFor("the confirmation", text = "Downloading 3 files")
        compose.waitUntil(10_000) { downloadCount() == 3 }
    }

    @Test
    fun linksGrablyCantDownloadAreExplained() {
        share("https://youtube.com/watch?v=1")
        waitFor("the message", text = "doesn't support")
        compose.onNodeWithText("OK").performClick()
        compose.waitUntil(5_000) { scenario?.state == Lifecycle.State.DESTROYED }

        share("just some text")
        waitFor("the message", text = "isn't a video link")
    }
}
