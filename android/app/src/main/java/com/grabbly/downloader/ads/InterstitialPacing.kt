package com.grabbly.downloader.ads

/**
 * Decides when a full-screen ad may show, so ads stay rare: never on the first download after Grably
 * opens, and then at most once every [minGapMillis]. Times are from a monotonic clock
 * (SystemClock.elapsedRealtime in the app).
 */
class InterstitialPacing(
    private val skipFirst: Int = 1,
    private val minGapMillis: Long = 3 * 60 * 1000L,
) {
    private var downloads = 0
    private var lastShownAt: Long? = null

    /** A download the user started themselves. True if a full-screen ad may show now. */
    fun onDownloadStarted(now: Long): Boolean {
        downloads++
        if (downloads <= skipFirst) return false
        val last = lastShownAt ?: return true
        return now - last >= minGapMillis
    }

    /** Call when an ad actually showed. */
    fun onShown(now: Long) {
        lastShownAt = now
    }
}
