package com.grabbly.downloader

import android.Manifest
import android.os.Build
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.grabbly.downloader.ads.Ads
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks Google AdMob in the real app on an emulator, with Google's test ads: the consent check passes,
 * the ads SDK starts, the Home banner loads and a full-screen ad shows after a download. Saves screenshots
 * to /data/local/tmp/grably-ads; .github/workflows/android-ads-check.yml commits them to android/ci/ads-check.
 *
 * Skipped when the app is built with -Pgrably.ads=off (the other device tests).
 */
@RunWith(AndroidJUnit4::class)
class AdsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext

    @Before
    fun prepare() {
        assumeTrue("the app was built without ads", BuildConfig.ADS_ENABLED)
        shell("mkdir -p $DIR")
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        app.appContainer.settings.onboardingDone = true
    }

    @Test
    fun bannerAndFullScreenAdShow() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitFor("the ads SDK to start", 90) { Ads.ready.value }
            waitFor("the Home banner to load", 90) {
                var loaded = false
                scenario.onActivity { activity -> loaded = findAdView(activity.window.decorView)?.getBannerAd() != null }
                loaded
            }
            Thread.sleep(2_000)
            shell("screencap -p $DIR/home-banner.png")

            // The first download after opening Grably never shows a full-screen ad; later ones may,
            // once Google's test ad has loaded
            var shown = false
            scenario.onActivity { activity -> Ads.onDownloadStarted(activity) }
            waitFor("a full-screen ad to show", 90) {
                scenario.onActivity { activity -> if (!shown) shown = Ads.onDownloadStarted(activity) }
                shown
            }
            Thread.sleep(5_000)
            shell("screencap -p $DIR/full-screen-ad.png")
            assertTrue(shown)
        }
    }

    private fun findAdView(view: View): AdView? {
        if (view is AdView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) findAdView(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun waitFor(what: String, seconds: Int, check: () -> Boolean) {
        val end = System.currentTimeMillis() + seconds * 1000L
        while (System.currentTimeMillis() < end) {
            if (check()) return
            Thread.sleep(1_000)
        }
        shell("screencap -p $DIR/timeout.png")
        throw AssertionError("Timed out waiting for $what")
    }

    private fun shell(command: String) {
        val output = instrumentation.uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private companion object {
        const val DIR = "/data/local/tmp/grably-ads"
    }
}
