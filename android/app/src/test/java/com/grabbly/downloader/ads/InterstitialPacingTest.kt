package com.grabbly.downloader.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterstitialPacingTest {
    private val minute = 60_000L

    @Test
    fun neverOnTheFirstDownload() {
        val pacing = InterstitialPacing()
        assertFalse(pacing.onDownloadStarted(now = 0))
        assertTrue(pacing.onDownloadStarted(now = 10_000))
    }

    @Test
    fun atMostOnceEveryThreeMinutes() {
        val pacing = InterstitialPacing()
        pacing.onDownloadStarted(now = 0)
        assertTrue(pacing.onDownloadStarted(now = minute))
        pacing.onShown(now = minute)
        assertFalse(pacing.onDownloadStarted(now = 2 * minute))
        assertFalse(pacing.onDownloadStarted(now = 4 * minute - 1))
        assertTrue(pacing.onDownloadStarted(now = 4 * minute))
    }

    @Test
    fun anAdThatDidNotShowDoesNotCount() {
        val pacing = InterstitialPacing()
        pacing.onDownloadStarted(now = 0)
        assertTrue(pacing.onDownloadStarted(now = minute))
        // No ad was ready, so onShown wasn't called: the next download may show one
        assertTrue(pacing.onDownloadStarted(now = minute + 1_000))
    }
}
