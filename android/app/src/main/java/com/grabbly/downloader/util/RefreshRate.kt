package com.grabbly.downloader.util

import android.app.Activity
import android.os.Build
import android.view.Display

/**
 * Runs Grably at the screen's fastest refresh rate: 120 Hz on a 120 Hz phone, 90 Hz on a 90 Hz one,
 * 60 Hz otherwise. Many phones keep apps at 60 Hz unless they ask for more, which makes scrolling and
 * animations look less smooth than the phone can do.
 *
 * Only display modes with the current resolution are considered, so the switch is seamless. If the user
 * limited their phone to 60 Hz in its display settings, Android keeps that limit.
 */
object RefreshRate {
    fun preferHighest(activity: Activity) {
        val display = currentDisplay(activity) ?: return
        val best = fastestMode(display.mode, display.supportedModes.toList()) ?: return
        val window = activity.window
        val attributes = window.attributes
        if (attributes.preferredDisplayModeId != best.modeId) {
            attributes.preferredDisplayModeId = best.modeId
            window.attributes = attributes
        }
        // Android 15+: don't let the system drop the rate to save power while Grably is on screen
        if (Build.VERSION.SDK_INT >= 35) window.setFrameRatePowerSavingsBalanced(false)
    }

    /** The mode with the highest refresh rate at [current]'s resolution. */
    fun fastestMode(current: Display.Mode, modes: List<Display.Mode>): Display.Mode? =
        modes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate }

    private fun currentDisplay(activity: Activity): Display? =
        if (Build.VERSION.SDK_INT >= 30) {
            activity.display
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }
}
