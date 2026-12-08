package com.grabbly.downloader.ads

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.grabbly.downloader.BuildConfig

/**
 * A Google AdMob banner as wide as the screen (an "anchored adaptive" banner), for the bottom of a screen.
 * Takes no space until the user's consent allows ads (see [Ads.gatherConsent]); from then on its height is
 * kept while the ad loads, so the screen doesn't jump under the user's finger.
 *
 * Put it below the content and give it the navigation bar padding, e.g. `AdBanner(Modifier.navigationBarsPadding())`.
 */
@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    if (!Ads.enabled || LocalInspectionMode.current) return
    val ready by Ads.ready.collectAsStateWithLifecycle()
    if (!ready) return

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val context = LocalContext.current
        val widthDp = maxWidth.value.toInt()
        val adSize = remember(widthDp) { AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp) }
        val adView = remember { AdView(context) }
        DisposableEffect(adView) { onDispose { adView.destroy() } }
        LaunchedEffect(adView, adSize) {
            adView.loadAd(
                BannerAdRequest.Builder(BuildConfig.ADMOB_BANNER_ID, adSize).build(),
                object : AdLoadCallback<BannerAd> {
                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        Log.i("GrablyAds", "No banner: ${adError.code} ${adError.message}")
                    }
                },
            )
        }
        AndroidView(
            factory = { adView },
            modifier = Modifier
                .fillMaxWidth()
                .height(adSize.height.dp),
        )
    }
}
