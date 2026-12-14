package com.grabbly.downloader.baselineprofile

import android.content.Intent
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.io.ByteArrayOutputStream

/** The app under test (its ID keeps the double b, see app/build.gradle.kts) */
const val PACKAGE = "com.grabbly.downloader"

private const val TIMEOUT = 15_000L

/** How many links "Paste several links" takes at once (LinkDetector.MAX_LINKS) */
private const val LINKS = 30

/**
 * What a user does in Grably, driven with UI Automator: shared by the Baseline Profile generator and the
 * benchmarks. The links are answered by the stand-in server (ci/fake_server.py) on the CI machine.
 */
object Journeys {
    /**
     * Gets to Home from wherever the app opened: the welcome screen on the first run (its arrow), or a
     * screen left open last time (Back).
     */
    fun MacrobenchmarkScope.goHome() {
        // So Android's "Allow notifications?" box never covers the app during a run
        device.executeShellCommand("pm grant $PACKAGE android.permission.POST_NOTIFICATIONS")
        device.wait(Until.hasObject(By.pkg(PACKAGE).depth(0)), TIMEOUT)
        repeat(4) {
            device.findObject(By.desc("Get started"))?.click()
            if (device.wait(Until.hasObject(By.res("home")), 3_000)) return
            device.pressBack()
        }
        error("Home didn't open. On screen: ${onScreen()}")
    }

    /** Scrolls Home down and back up. */
    fun MacrobenchmarkScope.scrollHome() {
        val home = device.findObject(By.res("home")) ?: return
        home.setGestureMarginPercentage(0.2f)
        home.fling(Direction.DOWN)
        home.fling(Direction.UP)
    }

    /**
     * Opens Downloads from Home. If it's empty, first downloads 30 links at once with "Paste several
     * links", like a user saving a batch. Ends on Downloads with the list showing.
     */
    fun MacrobenchmarkScope.openFilledDownloads(): UiObject2 {
        downloadsList(0)?.let { return it }
        openDownloads()
        downloadsList(3_000)?.let { return it }

        device.pressBack()
        device.wait(Until.findObject(By.text("Paste several links")), TIMEOUT).click()
        val links = (1..LINKS).joinToString("\n") { sampleLink(it) }
        // The field is redrawn when it gets focus and the keyboard opens, so look it up again if needed
        retrying { device.wait(Until.findObject(By.clazz("android.widget.EditText")), TIMEOUT).text = links }
        device.wait(Until.hasObject(By.textStartsWith("$LINKS links found")), TIMEOUT)
        // The keyboard can cover the button: scroll the screen until it shows
        val button = By.textStartsWith("Download all (")
        retrying {
            val start = device.findObject(button)
                ?: device.findObject(By.scrollable(true))?.scrollUntil(Direction.DOWN, Until.findObject(button))
                ?: error("The Download all button didn't show")
            start.click()
        }
        check(device.wait(Until.hasObject(By.textStartsWith("Done:")), 120_000)) { "The links weren't added" }
        device.findObject(By.text("See downloads")).click()
        // Let the downloads (a few hundred KB each from the stand-in server) finish
        Thread.sleep(15_000)
        return downloadsList(TIMEOUT) ?: error("The Downloads list didn't show. On screen: ${onScreen()}")
    }

    /** The Downloads list: by its test tag, or else the screen's scrolling view. */
    private fun MacrobenchmarkScope.downloadsList(timeout: Long): UiObject2? =
        device.wait(Until.findObject(By.res("downloads-list")), timeout)
            ?: device.findObject(By.res(PACKAGE, "downloads-list"))
            ?: device.takeIf { it.hasObject(By.text("Complete")) }?.findObject(By.scrollable(true)) // the All / Complete / Failed tabs

    /** The texts, descriptions and IDs on screen, for error messages. */
    private fun MacrobenchmarkScope.onScreen(): String {
        val dump = ByteArrayOutputStream().also { device.dumpWindowHierarchy(it) }.toString()
        return Regex("""(?:text|resource-id|content-desc)="([^"]+)"""")
            .findAll(dump)
            .map { it.groupValues[1] }
            .distinct()
            .take(80)
            .joinToString(" | ")
    }

    private fun MacrobenchmarkScope.openDownloads() {
        device.wait(Until.findObject(By.desc("Downloads")), TIMEOUT).click()
        // The list, or the "No downloads yet" message when it's empty
        device.wait(Until.hasObject(By.text("Downloads")), TIMEOUT)
    }

    /** Flings the Downloads list to the end and back. */
    fun MacrobenchmarkScope.scrollDownloads(list: UiObject2? = null) {
        val target = list ?: downloadsList(TIMEOUT) ?: return
        target.setGestureMarginPercentage(0.2f)
        repeat(2) { target.fling(Direction.DOWN) }
        repeat(2) { target.fling(Direction.UP) }
    }

    /** Share → Grably from another app: the small download popup, closed with Back. */
    fun MacrobenchmarkScope.sharePopup() {
        val share = Intent(Intent.ACTION_SEND)
            .setClassName(PACKAGE, "$PACKAGE.ui.quick.QuickDownloadActivity")
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, sampleLink(3))
        startActivityAndWait(share)
        device.wait(Until.hasObject(By.text("Download")), TIMEOUT)
        device.pressBack()
    }

    /** Opens Settings from Home and comes back. */
    fun MacrobenchmarkScope.visitSettings() {
        device.wait(Until.findObject(By.desc("Settings")), TIMEOUT)?.click() ?: return
        device.wait(Until.hasObject(By.text("Video quality")), TIMEOUT)
        device.pressBack()
        device.wait(Until.hasObject(By.res("home")), TIMEOUT)
    }

    /** Runs [block] again when the view it found was replaced on screen in the meantime. */
    private fun <T> retrying(block: () -> T): T {
        repeat(4) {
            try {
                return block()
            } catch (_: StaleObjectException) {
                Thread.sleep(500)
            }
        }
        return block()
    }

    /** A mix of the stand-in server's samples: two with thumbnails, one without. */
    private fun sampleLink(n: Int): String {
        val id = "%02d".format(n)
        return when (n % 3) {
            0 -> "https://www.tiktok.com/@ava.travels/video/73012345678$id"
            1 -> "https://www.instagram.com/reel/Cstreetfood$id/"
            else -> "https://www.tiktok.com/@grably/video/12345678$id"
        }
    }
}
