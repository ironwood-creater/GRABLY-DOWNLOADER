package com.grabbly.downloader.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grabbly.downloader.baselineprofile.Journeys.goHome
import com.grabbly.downloader.baselineprofile.Journeys.openFilledDownloads
import com.grabbly.downloader.baselineprofile.Journeys.scrollDownloads
import com.grabbly.downloader.baselineprofile.Journeys.scrollHome
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * How fast Grably starts and how smoothly it scrolls, without and with the Baseline Profile.
 *
 * FrameTimingMetric reports, per frame, the CPU time the app needed (frameDurationCpuMs: under 16.7 ms
 * keeps up with 60 Hz, under 8.3 ms with 120 Hz) and by how much a frame missed its deadline
 * (frameOverrunMs: negative means it was on time). Run with
 * `./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest` on an emulator or phone.
 */
@RunWith(AndroidJUnit4::class)
class PerformanceBenchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun startupWithoutProfile() = startup(CompilationMode.None())

    @Test
    fun startupWithBaselineProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))

    @Test
    fun scrollDownloadsWithoutProfile() = scrollDownloads(CompilationMode.None())

    @Test
    fun scrollDownloadsWithBaselineProfile() = scrollDownloads(CompilationMode.Partial(BaselineProfileMode.Require))

    @Test
    fun scrollHomeWithBaselineProfile() = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = StartupMode.WARM,
        iterations = ITERATIONS,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            goHome()
        },
    ) {
        repeat(2) { scrollHome() }
    }

    private fun startup(mode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = ITERATIONS,
        setupBlock = { pressHome() },
    ) {
        startActivityAndWait()
    }

    private fun scrollDownloads(mode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.WARM,
        iterations = ITERATIONS,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            goHome()
            openFilledDownloads()
        },
    ) {
        scrollDownloads()
    }

    private companion object {
        const val ITERATIONS = 5
    }
}
