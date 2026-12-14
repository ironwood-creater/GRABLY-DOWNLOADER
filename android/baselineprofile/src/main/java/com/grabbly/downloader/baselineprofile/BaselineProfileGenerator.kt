package com.grabbly.downloader.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grabbly.downloader.baselineprofile.Journeys.goHome
import com.grabbly.downloader.baselineprofile.Journeys.openFilledDownloads
import com.grabbly.downloader.baselineprofile.Journeys.scrollDownloads
import com.grabbly.downloader.baselineprofile.Journeys.scrollHome
import com.grabbly.downloader.baselineprofile.Journeys.sharePopup
import com.grabbly.downloader.baselineprofile.Journeys.visitSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Makes the app's Baseline Profile: the code that runs at startup and in the most used screens, which
 * Android then compiles ahead of time when the app is installed. Run with
 * `./gradlew :app:generateBaselineProfile` on an emulator (Android 13 or newer); the profile is saved in
 * app/src/release/generated/baselineProfiles.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        goHome()
        scrollHome()
        visitSettings()
        scrollDownloads(openFilledDownloads())
        device.pressBack()
        sharePopup()
    }
}
