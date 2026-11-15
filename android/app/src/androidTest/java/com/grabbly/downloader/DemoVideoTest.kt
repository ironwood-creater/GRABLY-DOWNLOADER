package com.grabbly.downloader

import android.Manifest
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.grabbly.downloader.data.db.DownloadStatus
import com.grabbly.downloader.util.QualityPreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the video Google Play asks for in the "Foreground service permissions" declaration:
 * the user starts a download, leaves the app, and the download keeps going with a progress
 * notification until the file is saved.
 *
 * Saves /data/local/tmp/grabbly-demo/background-download.mp4 on the device; CI pulls it out
 * (see .github/workflows/android-demo-video.yml). Needs the stand-in server, whose
 * "sunny.trails" sample downloads slowly enough to watch.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DemoVideoTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext
    private val container get() = app.appContainer

    @Before
    fun prepare() {
        assumeTrue("needs the stand-in server", BuildConfig.API_BASE_URL.contains("10.0.2.2"))
        shell("mkdir -p $DIR")
        shell("rm -f $DIR/$FILE")
        shell("cmd uimode night no")
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        container.database.clearAllTables()
        container.settings.setQuality(QualityPreference.Ask)
        container.settings.setAutoDownload(false)
        container.settings.onboardingDone = true
    }

    @After
    fun cleanUp() {
        stopRecording()
        shell("cmd statusbar collapse")
        container.database.clearAllTables()
    }

    @Test
    fun downloadKeepsGoingInTheBackground() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitUntilExactlyOneExists(hasText("Download any video"), 15_000)
            // Not read on purpose: screenrecord runs until it is stopped (or its time limit)
            val recorder = instrumentation.uiAutomation.executeShellCommand(
                "screenrecord --size 720x1280 --bit-rate 2000000 --time-limit 100 $DIR/$FILE",
            )
            try {
                pause(2_500)

                // 1. Paste a link and look it up
                compose.onNode(hasSetTextAction()).performTextInput(LINK)
                scenario.onActivity {
                    WindowCompat.getInsetsController(it.window, it.window.decorView).hide(WindowInsetsCompat.Type.ime())
                }
                compose.waitUntilExactlyOneExists(hasText("TikTok link found", substring = true), 5_000)
                pause(2_000)
                compose.onNodeWithContentDescription("Find video").performClick()
                compose.waitUntilExactlyOneExists(hasText("Choose a quality"), 15_000)
                pause(2_500)

                // 2. The user starts the download
                compose.onNodeWithText("MP4 · 1080p").performClick()
                compose.waitUntil(5_000) { compose.onAllNodes(hasText("Choose a quality")).fetchSemanticsNodes().isEmpty() }
                pause(1_500)
                compose.onNodeWithContentDescription("Downloads").performClick()
                compose.waitUntilExactlyOneExists(hasText(TITLE), 10_000)
                pause(3_000)

                // 3. Leave the app: the download carries on, with its progress in the notifications
                shell("input keyevent 3")
                Thread.sleep(2_000)
                shell("cmd statusbar expand-notifications")
                waitUntilSaved(90_000)
                Thread.sleep(4_000) // "Saved to your phone"
                shell("cmd statusbar collapse")
                Thread.sleep(1_500)
            } finally {
                stopRecording()
                recorder.close()
            }
        }
    }

    private fun pause(millis: Long) {
        compose.waitForIdle()
        Thread.sleep(millis)
    }

    private fun waitUntilSaved(timeoutMillis: Long) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            val downloads = runBlocking { container.database.downloadDao().observeAll().first() }
            if (downloads.any { it.status == DownloadStatus.COMPLETE }) return
            downloads.firstOrNull { it.status == DownloadStatus.FAILED }?.let {
                throw AssertionError("The download failed: ${it.error}")
            }
            Thread.sleep(500)
        }
        throw AssertionError("The download didn't finish in ${timeoutMillis / 1000} seconds")
    }

    /** Asks screenrecord to finish the file, and waits until it has. */
    private fun stopRecording() {
        shell("pkill -INT screenrecord")
        repeat(40) {
            if (shell("pidof screenrecord").isBlank()) return
            Thread.sleep(500)
        }
    }

    private fun shell(command: String): String {
        val output = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }.decodeToString() // waits until it's done
    }

    private companion object {
        const val DIR = "/data/local/tmp/grabbly-demo"
        const val FILE = "background-download.mp4"
        const val LINK = "https://www.tiktok.com/@sunny.trails/video/7312345678901"
        const val TITLE = "Sunset road trip along the coast"
    }
}
